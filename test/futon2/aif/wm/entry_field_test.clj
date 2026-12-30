(ns futon2.aif.wm.entry-field-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.wm.mission-files :as registry]
            [futon2.aif.wm.entry-field :as entry]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.mission-inputs :as inputs]
            [futon2.aif.wm.mission-run-record :as run-record]
            [futon2.aif.wm.store-graph :as store]
            [futon2.aif.wm.lifecycle-hole-table :as p1]))

(defn- digest [value]
  (identity/sha256 (.getBytes ^String value "UTF-8")))

(defn- mission [id status]
  (let [path (str "/fixtures/" id ".md")]
    {:id id :status-class status :path path
     :source {:path path :sha256 (digest id)}}))

(defn- fixture []
  (let [text (slurp (io/resource "fixtures/wm-p1/M-mission-bookkeeping.md") :encoding "UTF-8")
        open (-> (mission "M-open" :open)
                 (assoc :mission/work-contract {:status :unknown})
                 (assoc-in [:source :sha256] (digest text)))
        closed (mission "M-closed" :complete)
        unlinked (mission "M-unlinked" :open)
        scan [open closed unlinked]]
    {:missions {:missions scan}
     :stored {:missions (conj scan (mission "M-gone" :active))}
     :p1 {"M-open" (p1/read-hole-table {:path (:path open) :text text})}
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
    (is (= 4 (count (:entries result))))
    (is (= {"M-open" :admitted "M-closed" :refused
            "M-unlinked" :admitted "M-gone" :missing-source}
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
    (is (= :ok (get-in result [:pins :p1 "M-open" :status])))
    (is (= :duplicate-id (:reason (entry/field-reading
                                  (update-in (fixture) [:missions :missions] conj
                                             (mission "M-closed" :complete))))))))

(deftest mismatched-source
  (let [inputs (assoc-in (fixture) [:p1 "M-open" :reading :content-sha256] (digest "changed"))
        result (entry/field-reading inputs)]
    (is (= {:tag :refused :reason :p1-source-mismatch}
           (select-keys (get (by-id result) "M-open") [:tag :reason])))
    (is (empty? (:selectable result)))
    (is (not (contains? (:links result) "M-open"))))
  (let [inputs (assoc-in (fixture) [:p1 "M-unlinked"]
                         {:status :refused :reason :missing-breadcrumbs
                          :reading {:content-sha256 (digest "changed")}})]
    (is (= :p1-source-mismatch
           (get-in (by-id (entry/field-reading inputs)) ["M-unlinked" :reason])))))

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
  (let [result (entry/field-reading (assoc (fixture) :missions [] :stored []))]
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
        tables (into {} (for [m (get-in inputs [:missions :missions])]
                          [(:path m) (get-in inputs [:p1 (:id m)])]))]
    (with-redefs-fn (assoc readers
                           #'registry/load-missions-from-files (constantly (:missions inputs))
                           #'registry/load-missions (constantly (:stored inputs))
                           #'entry/read-p1 tables)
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
                           #'registry/load-missions (constantly (:stored inputs))
                           #'entry/read-p1 tables
                           #'host/clusion-id (fn [r] (if (= :cascade/builds (first (:type-revision r)))
                                                       (str "arxana:clusion:sha256:" (digest "other"))
                                                       (:id r))))
      (fn []
        (let [result (entry/read-field!)]
          (is (= 1 @calls))
          (is (= :edge-without-digest (:reason result)))
          (is (= [["M-open" "B"]] (:edges result))))))))
