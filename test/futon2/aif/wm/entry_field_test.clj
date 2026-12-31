(ns futon2.aif.wm.entry-field-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.mission-files :as registry]
            [futon2.aif.wm.entry-field :as entry]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.mission-inputs :as inputs]
            [futon2.aif.wm.mission-run-record :as run-record]
            [futon2.aif.wm.store-graph :as store]
            [futon2.aif.wm.whole-click :as whole])
  (:import [java.nio.file Files OpenOption]))

(defn- digest [value]
  (host/sha256 (.getBytes ^String value "UTF-8")))

(defn- mission [id status]
  (let [path (str "/fixtures/" id ".md")]
    {:id id :status-class status :path path
     :source {:path path :sha256 (digest id)}}))

(defn- fixture []
  (let [open (mission "M-open" :open)
        closed (mission "M-closed" :closed)
        unlinked (mission "M-unlinked" :open)
        scan [open closed unlinked]]
    {:missions {:missions scan}
     :graph {:status :ok :targets #{"B"}
             :builds [{:item "m-open" :capability "C" :sha256 (digest "build")}]
             :enlarges [{:from "C" :to "B" :sign :plus :sha256 (digest "up")}]
             :of {"B" [(digest "of")]}}}))

(defn- by-id [result]
  (into {} (map (juxt :id identity)) (:entries result)))

(deftest conserved-field
  (let [result (entry/field-reading (fixture))
        entries (by-id result)]
    (is (= :ok (:status result)))
    (is (= 3 (count (:entries result))))
    (is (= {"M-open" :admitted "M-closed" :closed
            "M-unlinked" :admitted}
           (update-vals entries :tag)))
    (is (= #{"M-open"} (:selectable result)))
    (is (= ["M-unlinked"] (mapv :id (:unread result))))
    (is (= (set (keys (:links result)))
           (set (concat (map :id (:rows result)) (map :id (:unread result))))))
    (is (= 2 (+ (count (:rows result)) (count (:unread result)))))
    (is (= {"M-open" {:edges [{:benefit "B" :builds (digest "build")
                              :of (digest "of") :enlarges (digest "up")}]}
            "M-unlinked" {:edges []}} (:links result)))
    (is (not (contains? (:pins result) :log-hashes)))
    (is (= (get-in entries ["M-open" :source]) (get-in result [:pins :sources "M-open"])))
    (is (not (contains? (:pins result) :p1)))
    (is (= :duplicate-id (:reason (entry/field-reading
                                  (update-in (fixture) [:missions :missions] conj
                                             (mission "M-closed" :closed))))))))

(deftest files-without-table-dependency
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "wm-read" (make-array java.nio.file.attribute.FileAttribute 0)))
        repo (io/file root "repo")
        file (io/file repo "holes" "M-open.md")
        other (io/file repo "holes" "M-other.md")
        graph (:graph (fixture))]
    (try
      (.mkdirs (io/file repo ".git"))
      (io/make-parents file)
      (doseq [text ["Status: OPEN\n## Breadcrumbs\n### Breadcrumb H — filled — work\nResolver: agent a\nScope: in scope\nNeeds: none\nStatement: a fact\n"
                    "Status: OPEN\n## Breadcrumbs\n### Breadcrumb broken\n"]]
        (spit file text)
        (with-redefs-fn {#'entry/read-graph (constantly graph)}
          (fn []
            (let [field (entry/read-field! root)
                  data (inputs/assemble "root" field (inputs/giraffe-inputs [] []))]
              (is (= #{"M-open"} (:selectable field)))
              (is (false? (get-in data [:inputs :roster 0 :delivered])))
              (is (= [1 0 0 0 0 0 0] (get-in data [:outside-lean-record :counts])))
              (is (not (contains? field :input-tables)))))))
      (spit other "Status: OPEN")
      (with-redefs-fn {#'entry/read-graph (fn [] (spit file "changed") (io/delete-file other) graph)}
        (fn []
          (let [field (entry/read-field! root)
                data (inputs/assemble "root" field (inputs/giraffe-inputs [] []))
                ids ["M-open" "M-other"]]
            (is (= {:status :refused :reason :source-changed-during-read :ids ids} field))
            (is (= {:stage :reader :lean-record? false :refusal [:field :source-changed-during-read ids]}
                   (run-record/run data))))))
      (finally
        (doseq [path (reverse (file-seq root))] (io/delete-file path))))))

(deftest registry-independent
  (let [calls (atom 0)
        scan (:missions (fixture))
        digests (into {} (for [{:keys [source]} (:missions scan)]
                           [(:path source) (:sha256 source)]))
        loader (ns-resolve 'futon2.aif.wm.mission-files 'load-missions)
        readers {#'registry/load-missions-from-files (constantly scan)
                 #'entry/read-graph (constantly (:graph (fixture)))
                 #'entry/source-digest digests}]
    ;; Probe the old reader only if it reappears. No registry var should exist.
    (is (nil? loader))
    (doseq [answer [(constantly {:missions [(mission "M-extra" :open)]})
                    (constantly {:missions [(assoc-in (mission "M-open" :open) [:source :sha256] "old")]})
                    #(throw (ex-info "Registry unavailable" {}))]]
      (let [bindings (cond-> readers loader (assoc loader #(do (swap! calls inc) (answer))))
            field (with-redefs-fn bindings #(entry/read-field! "/fixtures"))]
        (is (= :ok (:status field)))
        (is (= ["M-closed" "M-open" "M-unlinked"] (mapv :id (:entries field))))
        (is (= #{"M-open"} (:selectable field)))))
    (let [extra (assoc (fixture) :stored {:missions [(mission "M-extra" :open)]})]
      (is (= (entry/field-reading (fixture)) (entry/field-reading extra))))
    (is (zero? @calls))))

(deftest file-pins-are-byte-digests
  (let [root (.toFile (Files/createTempDirectory "wm-bytes" (make-array java.nio.file.attribute.FileAttribute 0)))
        repo (io/file root "repo")
        documents {"M-open" (.getBytes "Status: OPEN" "UTF-8")
                   "M-closed" (.getBytes "Status: CLOSED" "UTF-8")
                   "M-unlabelled" (.getBytes "No label" "UTF-8")
                   "M-invalid" (byte-array (concat (.getBytes "Status: OPEN\n" "UTF-8") [-1]))}
        graph (assoc-in (:graph (fixture)) [:builds 0 :item] "m-invalid")]
    (try
      (.mkdirs (io/file repo ".git"))
      (doseq [[id bytes] documents]
        (let [file (io/file repo "holes" (str id ".md"))]
          (io/make-parents file)
          (Files/write (.toPath file) bytes (make-array OpenOption 0))))
      (with-redefs-fn {#'entry/read-graph (constantly graph)}
        (fn []
          (let [field (entry/read-field! root)
                data (inputs/assemble (str root) field (inputs/giraffe-inputs [] []))
                input (whole/click-input data {})
                roster (get-in data [:inputs :roster])
                row (first (filter #(= "M-invalid" (:id %)) roster))]
            (is (= :ok (:status field)))
            (is (= ["M-unlabelled"] (:unlabelled field)))
            (is (= {:files 4 :open 3 :closed 1} (select-keys (:counts field) [:files :open :closed])))
            (is (= [1 0 1 0 0 2 0] (get-in data [:outside-lean-record :counts])))
            (is (= 4 (count roster)))
            (doseq [{:keys [id pin]} roster]
              (is (= {:path (str (io/file repo "holes" (str id ".md")))
                      :sha256 (host/sha256 (documents id))} pin))
              (is (re-matches #"[0-9a-f]{64}" (:sha256 pin))))
            (is (= :work (:kind (whole/row-to-start row ((:text input) "M-invalid") {})))))))
      (finally
        (doseq [path (reverse (file-seq root))] (io/delete-file path))))))

(deftest skipped-files-are-counted
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "wm-skipped" (make-array java.nio.file.attribute.FileAttribute 0)))
        write (fn [& names]
                (let [file (apply io/file root names)]
                  (io/make-parents file)
                  (spit file "Status: OPEN")))]
    (try
      (.mkdirs (io/file root "a" ".git"))
      (write "a" "holes" "M-one.md")
      (write "a" "holes" "missions" "M-two.md")
      (write "a" "holes" "missions" "M-two.report.md")
      (write "a" "holes" "notes.md")
      (write "a" "holes" "missions" "evidence" "M-copy.md")
      (write "a" "holes" "labs" "runs" "holes" "missions" "M-copy.v2.md")
      (write "not-a-checkout" "holes" "deep" "M-ignored.md")
      (let [scan (registry/load-missions-from-files root)
            field (entry/field-reading {:missions scan :graph (:graph (fixture))})
            data (inputs/assemble "root" field (inputs/giraffe-inputs [] []))]
        (is (= ["M-one" "M-two"] (sort (map :id (:missions scan)))))
        (is (= {:dotted-id 1 :deeper 2} (:skipped scan) (:skipped field)
               (get-in data [:outside-lean-record :skipped])))
        ;; A count that cannot be taken is absent. The missions are still read.
        (with-redefs-fn {#'registry/deeper-count
                         (fn [_] (throw (java.io.UncheckedIOException.
                                         (java.nio.file.NoSuchFileException. "gone"))))}
          #(is (= [2 {:dotted-id 1 :deeper nil}]
                  ((juxt (comp count :missions) :skipped)
                   (registry/load-missions-from-files root))))))
      (finally
        (doseq [file (reverse (file-seq root))] (io/delete-file file))))))

(deftest labels-through-assembly
  (let [repo (.toFile (java.nio.file.Files/createTempDirectory
                       "wm-labels" (make-array java.nio.file.attribute.FileAttribute 0)))
        file (io/file repo "holes" "M-open.md")]
    (try
      (.mkdirs (io/file repo ".git"))
      (io/make-parents file)
      (doseq [[text label unlabelled?] [["Status: OPEN" :open false]
                                         ["Status: CLOSED" :closed false]
                                         ["Status: open" :open false]
                                         ["Status: OPEN — parked" :open false]
                                         ["Status: OPEN with CLOSED in prose" :open false]
                                         ["Status: OPENED" :open true]
                                         ["Status: COMPLETE" :open true]
                                         ["Status: MAP" :open true]
                                         ["No label" :open true]
                                         [(str (apply str (repeat 20 "x\n")) "Status: CLOSED") :open true]
                                         ["Status: OPEN\nNo checkbox or criteria" :open false]
                                         ["Status: OPEN\nGate: awaiting Joe" :open false]
                                         ["- **Status:** **closed** — OPEN" :closed false]
                                         ["## Status **Open**\nStatus: CLOSED" :open false]
                                         ["Status: DRAFT\nStatus: CLOSED" :open true]
                                         ["StatusExtra: CLOSED\nStatus: OPEN" :open false]
                                         [(str (apply str (repeat 19 "x\n")) "Status: CLOSED") :closed false]]]
        (spit file text)
        (let [scan (registry/load-missions-from-repos [repo])
              mission (first (:missions scan))
              field (entry/field-reading {:missions scan
                                          :graph (:graph (fixture))})
              report (:outside-lean-record (inputs/assemble "root" field (inputs/giraffe-inputs [] [])))
              open? (= label :open)]
          (is (= {:status-class label :unlabelled? unlabelled?}
                 (select-keys mission [:status-class :unlabelled?])) text)
          (is (= (if unlabelled? ["M-open"] []) (:unlabelled field)) text)
          (is (= (if open? :admitted :closed) (get-in field [:entries 0 :tag])) text)
          (is (= (if open? [1 0 0 0 0 0 0] [0 0 1 0 0 0 0]) (:counts report)) text)))
      (finally
        (doseq [path (reverse (file-seq repo))] (io/delete-file path))))))

(deftest edge-without-digest
  (doseq [changed [(assoc-in (fixture) [:graph :of "B"] ["bad"])
                   (assoc-in (fixture) [:graph :enlarges 0 :sha256] nil)
                   (assoc-in (fixture) [:graph :builds 0 :sha256] nil)]]
    (let [result (entry/field-reading changed)]
      (is (= {:status :refused :reason :edge-without-digest :edges [["M-open" "B"]]}
             (dissoc result :entries)))
      (is (= :admitted (get-in (by-id result) ["M-open" :tag])))
      (is (= {:refusal [:field :edge-without-digest [["M-open" "B"]]]}
             (inputs/assemble "/fixtures" result {})))
      (is (= {:stage :reader :lean-record? false
              :refusal [:field :edge-without-digest [["M-open" "B"]]]}
             (run-record/run (inputs/assemble "/fixtures" result {}))))))
  ;; A second, good path to the same benefit does not hide the bad edge.
  (let [result (entry/field-reading
                (update-in (fixture) [:graph :enlarges] conj
                           {:from "C" :to "B" :sign :plus :sha256 nil}))]
    (is (= [["M-open" "B"]] (:edges result))))
  (is (= 0 (get-in (entry/field-reading (fixture)) [:counts :edges-without-digest]))))

(deftest negative-edge
  (let [result (entry/field-reading (assoc-in (fixture) [:graph :enlarges 0 :sign] :minus))]
    (is (empty? (:selectable result)))
    (is (= :no-benefit-row (get-in result [:unread 0 :reason])))))

(deftest no-target-or-fallback
  (is (= '([inputs]) (:arglists (meta #'entry/field-reading))))
  (is (= '([] [code-root]) (:arglists (meta #'entry/read-field!))))
  (is (= :links-unread (:reason (entry/field-reading (assoc (fixture) :graph {:status :incomplete})))))
  (is (= :missing-population (:reason (entry/field-reading (dissoc (fixture) :missions)))))
  (let [result (entry/field-reading (assoc (fixture) :missions []))]
    (is (= :ok (:status result)))
    (is (= 0 (get-in result [:counts :selectable])))
    (is (= #{} (:selectable result)))))

(defn- record [id type content endpoints]
  {:id id :type-revision [type 1] :asserted-content content
   :endpoints (mapv (fn [[role target]] {:role role :target {:clusion/id target}}) endpoints)})

(deftest single-graph-read
  (let [calls (atom 0)
        id (fn [value] (str "arxana:clusion:sha256:" (digest value)))
        records [(record "item" :workplan/item {:item/id "M-open"} {})
                 (record "cap" :cascade/capability {:capability/id "B"} {})
                 (record "pop" :cascade/population {:population/id "P"} {})
                 (record (id "build") :cascade/builds {} {:item "item" :capability "cap"})
                 (record (id "of") :cascade/of {} {:capability "cap" :of "pop"})]
        graph {:status :ok :targets #{"B"} :counts {:cascade/builds 1 :cascade/of 1}}
        readers {#'store/http-ask (fn [_] {:records (take 3 records)
                                          :results (mapv #(hash-map :record %) (drop 3 records))})
                 #'store/read-graph (fn [ask]
                                     (ask {:query/type :records-by-type})
                                     (swap! calls inc)
                                     graph)
                 #'host/clusion-id :id}
        inputs (fixture)
        digests (into {} (for [{:keys [source]} (get-in inputs [:missions :missions])]
                           [(:path source) (:sha256 source)]))]
    (with-redefs-fn (assoc readers
                           #'registry/load-missions-from-files (constantly (:missions inputs))
                           #'entry/source-digest digests)
      (fn []
        (let [result (entry/read-field!)]
          (is (= 1 @calls))
          (is (= #{"M-open"} (:selectable result)))
          (is (= [{:benefit "B" :builds (digest "build") :of (digest "of")}]
                 (get-in result [:links "M-open" :edges]))))))
    ;; An edge whose content identity differs from its id carries no pin.
    (reset! calls 0)
    (with-redefs-fn (assoc readers
                           #'registry/load-missions-from-files (constantly (:missions inputs))
                           #'entry/source-digest digests
                           #'host/clusion-id (fn [r] (if (= :cascade/builds (first (:type-revision r)))
                                                       (str "arxana:clusion:sha256:" (digest "other"))
                                                       (:id r))))
      (fn []
        (let [result (entry/read-field!)]
          (is (= 1 @calls))
          (is (= :edge-without-digest (:reason result)))
          (is (= [["M-open" "B"]] (:edges result))))))))
