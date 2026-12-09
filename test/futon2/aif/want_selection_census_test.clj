(ns futon2.aif.want-selection-census-test
  "R8 step 1 / R14 B1: the census of validated want selections.

  The run records here are built by hand, not by the runner: a real click
  needs the hermetic stores and the private click fixture of
  want-after-selection-click-test. Their want-selection shape (validated?,
  after-selection entry action with :target, :arrangement and a co-apply
  :precedence carrying theta and row-ids) is copied from three records that
  fixture wrote to disk in R8 step 0 (ready, held, score-refused). Each record
  is printed to a file and read back, so the EDN round trip is real; one
  carries a tagged literal, as real records do."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [clojure.edn :as edn]
            [futon2.aif.want-selection-census :as census]
            [futon2.aif.want-selection-census-main :as census-main]))

(defn- temp-dir []
  (.toFile (java.nio.file.Files/createTempDirectory
            "want-selection-census-" (make-array java.nio.file.attribute.FileAttribute 0))))

(defn- delete-tree! [^java.io.File f]
  (when (.isDirectory f) (run! delete-tree! (.listFiles f)))
  (io/delete-file f true))

(defn- with-dir
  "Call F with a fresh temp directory, and delete it afterwards."
  [f]
  (let [dir (temp-dir)]
    (try (f dir) (finally (delete-tree! dir)))))

(defn- action
  "A want action of TARGET whose cascade orders PATTERNS one after another.
  ROW and THETA go only where the runner puts them: the co-apply units and
  the cascade id, not the arrangement."
  [{:keys [target patterns row theta theta-source cascade-id]
    :or {target "M-test" row "M-test#48132f908621" theta 1/2
         theta-source :test-history-mean}}]
  (let [occ (mapv #(vector % 0) patterns)]
    {:kind :want-cascade
     :target target
     :id (or cascade-id (str target "#c-" (hash [row patterns])))
     :cascade-id (or cascade-id (str target "#c-" (hash [row patterns])))
     :wants [row]
     :nodes (mapv (fn [p] {:row-id row :row 3 :pattern p}) patterns)
     :precedence {:co-apply
                  {:units (mapv #(vector row %) patterns)
                   :descent []
                   :patterns (into {} (map (fn [p] [[row p] {:id [row p] :pattern-id p
                                                              :target target :theta theta
                                                              :theta-source theta-source}]))
                                   patterns)}}
     :arrangement {:nodes (mapv (fn [o] {:occurrence-id o :pattern (first o)
                                         :fragment-index 0}) occ)
                   :edges (mapv (fn [[a b]] {:from a :to b :kind :precedes})
                                (partition 2 1 occ))
                   :precedence occ}}))

(def cascade-a (action {:patterns ["test/one" "test/two"]}))
(def cascade-b (action {:patterns ["test/three" "test/four"]}))

(defn- record [run-id validated? act]
  {:run/id run-id
   :startedAt (tagged-literal 'wm/opaque {:at "2026-12-09"})
   :want-selection {:schema :wm/want-selection-v1
                    :selection-id (str run-id "-sel")
                    :validated? validated?
                    :after-selection {:entry {:action act}}}})

(defn- write! [dir file value]
  (binding [*print-namespace-maps* true *print-length* nil *print-level* nil]
    (spit (io/file dir file) (pr-str value))))

(defn- write-record! [dir run-id value]
  (write! dir (str "tick-run-record-" run-id ".edn") value))

(deftest t1-an-empty-directory-is-a-complete-census-of-nothing
  (with-dir (fn [dir]
    (let [c (census/census dir)
          cert (census/certified-zero-history c cascade-a)]
      (is (= :complete (:status c)))
      (is (= 0 (:records c)))
      (is (= {:status :not-applicable :reason :certified-zero-history
              :basis :no-validated-selection-in-complete-census
              :policy-key (census/policy-key cascade-a) :history-count 0
              :ledger {:digest (:digest c) :dir (:dir c) :records 0}}
             cert))))))


(deftest t2-a-selected-cascade-has-history-and-another-does-not
  (with-dir (fn [dir]
    (write-record! dir "ready" (record "ready" true cascade-a))
    (let [c (census/census dir)]
      (is (= :complete (:status c)))
      (is (= 1 (count (:selections c))))
      (is (= 1 (census/history-count c (census/policy-key cascade-a))))
      (is (nil? (census/certified-zero-history c cascade-a)))
      (is (= 0 (census/history-count c (census/policy-key cascade-b))))
      (is (= :certified-zero-history
             (:reason (census/certified-zero-history c cascade-b))))))))


(deftest t3-bad-case-same-rows-different-patterns-are-different-keys
  (let [x (action {:patterns ["test/one" "test/two"] :cascade-id "M-test#c-same"})
        y (action {:patterns ["test/one" "test/three"] :cascade-id "M-test#c-same"})]
    (is (= (:cascade-id x) (:cascade-id y)) "the bad case: one cascade id, one row")
    (is (= (get-in x [:precedence :co-apply :units 0 0])
           (get-in y [:precedence :co-apply :units 0 0])))
    (is (not= (census/policy-key x) (census/policy-key y))))
  (testing "order is part of the key"
    (is (not= (census/policy-key (action {:patterns ["test/one" "test/two"]}))
              (census/policy-key (action {:patterns ["test/two" "test/one"]}))))))

(deftest t3b-same-structure-moved-theta-is-the-same-key
  (let [before (action {:patterns ["test/one" "test/two"] :theta 1/2})
        after (action {:patterns ["test/one" "test/two"] :theta 3/4
                       :theta-source :other-source
                       :row "M-test#ffffffffffff"})]
    (is (not= (:precedence before) (:precedence after)))
    (is (not= (:cascade-id before) (:cascade-id after)))
    (is (string? (census/policy-key before)))
    (is (= (census/policy-key before) (census/policy-key after)))))

(deftest t4-bad-case-a-refused-selection-is-read-and-not-counted
  (with-dir (fn [dir]
    (write-record! dir "score-refused" (record "score-refused" false cascade-a))
    (write-record! dir "no-want" {:run/id "no-want" :route :reading})
    (let [c (census/census dir)]
      (is (= :complete (:status c)))
      (is (= 2 (:records c)))
      (is (= [] (:selections c)))
      (is (= #{["no-want" :no-want-selection] ["score-refused" :selection-not-validated]}
             (set (map (juxt :run-id :why) (:not-selections c)))))
      (is (some? (census/certified-zero-history c cascade-a)))))))


(deftest t4b-a-held-click-counts-by-the-superset-rule
  ;; A held click was validly selected; whether its cascade finished is not
  ;; in the record. Selections are a superset of steps, so it counts as
  ;; history: the safe error is a cascade with no steps going uncertified.
  (with-dir (fn [dir]
    (write-record! dir "held" (-> (record "held" true cascade-a)
                                  (assoc :failure {:stage :cascade-execution})))
    (let [c (census/census dir)]
      (is (= :complete (:status c)))
      (is (= 1 (census/history-count c (census/policy-key cascade-a))))
      (is (nil? (census/certified-zero-history c cascade-a)))))))


(deftest t5-bad-case-one-unparseable-file-certifies-nothing
  (with-dir (fn [dir]
    (write-record! dir "ready" (record "ready" true cascade-a))
    (spit (io/file dir "tick-run-record-broken.edn") "{:run/id \"broken\" :want-selection")
    (let [c (census/census dir)]
      (is (= :incomplete (:status c)))
      (is (= ["tick-run-record-broken.edn"] (mapv :file (:unreadable c))))
      (is (= :parse-error (:why (first (:unreadable c)))))
      (is (nil? (census/history-count c (census/policy-key cascade-b))))
      (is (nil? (census/certified-zero-history c cascade-a)))
      (is (nil? (census/certified-zero-history c cascade-b)))))))


(deftest t5b-a-validated-selection-with-no-key-certifies-nothing
  (with-dir (fn [dir]
    (write-record! dir "keyless" (record "keyless" true (dissoc cascade-a :arrangement)))
    (let [c (census/census dir)]
      (is (= :incomplete (:status c)))
      (is (= [:no-arrangement] (mapv (comp :reason :why) (:unattributed c))))
      (is (nil? (census/certified-zero-history c cascade-b)))))))


(deftest t6-bad-case-an-absent-directory-certifies-nothing
  (let [dir (io/file (temp-dir) "absent")
        c (census/census dir)]
    (delete-tree! (.getParentFile dir))
    (is (= :incomplete (:status c)))
    (is (= :dir-absent (:reason c)))
    (is (nil? (census/certified-zero-history c cascade-a))))
  (is (= :dir-absent (:reason (census/census nil)))))

(deftest t7-the-digest-covers-the-matching-files-only
  (with-dir (fn [dir]
    (write-record! dir "ready" (record "ready" true cascade-a))
    (let [one (census/census dir)
          again (census/census dir)]
      (is (string? (:digest one)))
      (is (= (:digest one) (:digest again)) "stable across two reads")
      (.mkdirs (io/file dir "sub"))
      (write-record! (io/file dir "sub") "nested" (record "nested" true cascade-b))
      (write! dir "other.edn" (record "other" true cascade-b))
      (write! dir "tick-run-record-x.edn.bak" (record "bak" true cascade-b))
      (let [ignored (census/census dir)]
        (is (= (:digest one) (:digest ignored)))
        (is (= 1 (:records ignored)))
        (is (some? (census/certified-zero-history ignored cascade-b))))
      (write-record! dir "held" (record "held" true cascade-b))
      (let [two (census/census dir)]
        (is (= 2 (:records two)))
        (is (not= (:digest one) (:digest two))))))))


(deftest t8-an-action-with-no-arrangement-or-target-is-refused
  (with-dir (fn [dir]
    (let [c (census/census dir)]
      (is (= {:status :refused :reason :no-arrangement}
             (census/policy-key (dissoc cascade-a :arrangement))))
      (is (= {:status :refused :reason :no-target}
             (census/policy-key (dissoc cascade-a :target))))
      (is (= :complete (:status c)))
      (is (nil? (census/certified-zero-history c (dissoc cascade-a :arrangement))))
      (is (nil? (census/certified-zero-history c (dissoc cascade-a :target))))))))

;; ---------------------------------------------------------------------------
;; R14 B2a: the cache. "Not read" is shown two ways: the census's own
;; [:cache :read] count, and by making every cached record unreadable to this
;; process (File.setReadable false) before the warm call: a file read anyway
;; would come back as a :read-error and change the census.

(def ^:private generous (* 1024 1024 1024))

(defn- cached [dir cache-file & [limit]]
  (census/census dir {:cache-file cache-file :max-uncached-bytes (or limit generous)}))

(defn- lock! [dir]
  (doseq [^java.io.File f (.listFiles (io/file dir))
          :when (.startsWith (.getName f) "tick-run-record-")]
    (.setReadable f false false)
    (assert (not (.canRead f)) "this process can still read a locked file")))

(defn- the-census [c] (select-keys c [:status :records :selections :not-selections
                                      :unreadable :unattributed :digest]))

(defn- cache-names [cache-file]
  (set (map (comp first :key)
            (:entries (edn/read-string {:default tagged-literal}
                                               (slurp cache-file))))))

(defn- three-records! [dir]
  (write-record! dir "ready" (record "ready" true cascade-a))
  (write-record! dir "refused" (record "refused" false cascade-a))
  (write-record! dir "no-want" {:run/id "no-want" :route :reading}))

(deftest b1-a-warm-cache-reads-no-file-and-gives-the-same-census
  (with-dir (fn [dir]
    (with-dir (fn [cdir]
      (three-records! dir)
      (let [cache-file (io/file cdir "cache.edn")
            plain (census/census dir)
            cold (cached dir cache-file)
            _ (lock! dir)
            warm (cached dir cache-file)]
        (is (= :complete (:status plain)))
        (is (= (the-census plain) (the-census cold) (the-census warm)))
        (is (= {:status :absent :hit 0 :read 3 :written true}
               (select-keys (:cache cold) [:status :hit :read :written])))
        (is (= {:status :loaded :hit 3 :read 0 :written false}
               (select-keys (:cache warm) [:status :hit :read :written])))
        (is (nil? (census/certified-zero-history warm cascade-a)))
        (is (some? (census/certified-zero-history warm cascade-b)))))))))

(deftest b2-a-new-record-is-the-only-file-read
  (with-dir (fn [dir]
    (with-dir (fn [cdir]
      (three-records! dir)
      (let [cache-file (io/file cdir "cache.edn")
            before (cached dir cache-file)]
        (lock! dir)
        (write-record! dir "held" (record "held" true cascade-b))
        (let [after (cached dir cache-file)]
          (is (= {:hit 3 :read 1} (select-keys (:cache after) [:hit :read])))
          (is (= 4 (:records after)))
          (is (= :complete (:status after)) "a locked cached file read anyway is a :read-error")
          (is (not= (:digest before) (:digest after)))
          (is (nil? (census/certified-zero-history after cascade-b))))))))))

(deftest b3-bad-case-a-replaced-file-is-read-again
  (with-dir (fn [dir]
    (with-dir (fn [cdir]
      (three-records! dir)
      (let [cache-file (io/file cdir "cache.edn")
            before (cached dir cache-file)]
        (is (nil? (census/certified-zero-history before cascade-a)))
        (write-record! dir "ready" (assoc (record "ready" false cascade-a)
                                          :padding (apply str (repeat 64 "x"))))
        (let [after (cached dir cache-file)]
          (is (= {:hit 2 :read 1} (select-keys (:cache after) [:hit :read])))
          (is (= (the-census (census/census dir)) (the-census after)))
          (is (some #(= ["ready" :selection-not-validated] [(:run-id %) (:why %)])
                    (:not-selections after)))
          (is (not= (:digest before) (:digest after)))
          (is (some? (census/certified-zero-history after cascade-a))))))))))

(deftest b4-bad-case-a-deleted-file-leaves-census-digest-and-cache
  (with-dir (fn [dir]
    (with-dir (fn [cdir]
      (three-records! dir)
      (let [cache-file (io/file cdir "cache.edn")
            before (cached dir cache-file)
            _ (io/delete-file (io/file dir "tick-run-record-ready.edn"))
            after (cached dir cache-file)]
        (is (= 3 (:records before)))
        (is (= 2 (:records after)))
        (is (= (the-census (census/census dir)) (the-census after)))
        (is (not= (:digest before) (:digest after)))
        (is (= {:hit 2 :read 0 :written true} (select-keys (:cache after) [:hit :read :written])))
        (is (= #{"tick-run-record-refused.edn" "tick-run-record-no-want.edn"}
               (cache-names cache-file)))
        (is (some? (census/certified-zero-history after cascade-a)))))))))

(deftest b5-bad-case-a-cold-cache-over-the-limit-reads-nothing
  (with-dir (fn [dir]
    (with-dir (fn [cdir]
      (three-records! dir)
      (lock! dir)
      (let [cache-file (io/file cdir "cache.edn")
            bytes (reduce + (map #(.length ^java.io.File %) (.listFiles (io/file dir))))
            c (cached dir cache-file (dec bytes))]
        (is (= :incomplete (:status c)))
        (is (= :cache-cold (:reason c)))
        (is (= {:files 3 :bytes bytes} (:uncached c)))
        (is (= {:read 0 :written false} (select-keys (:cache c) [:read :written])))
        (is (empty? (:unreadable c)) "a locked file read anyway would be a :read-error here")
        (is (nil? (census/certified-zero-history c cascade-b)))
        (is (not (.exists cache-file)))))))))

(deftest b6-bad-case-a-corrupt-cache-is-empty-reported-and-rewritten
  (with-dir (fn [dir]
    (with-dir (fn [cdir]
      (three-records! dir)
      (let [cache-file (io/file cdir "cache.edn")
            plain (census/census dir)]
        (doseq [[label text why] [["truncated" "{:schema :wm/want" :parse-error]
                                  ["other schema" "{:schema :wm/other :entries []}" :not-a-cache]]]
          (testing label
            (spit cache-file text)
            (let [c (cached dir cache-file)]
              (is (= {:status :unreadable :why why :read 3 :written true}
                     (select-keys (:cache c) [:status :why :read :written])))
              (is (= (the-census plain) (the-census c)))
              (is (= :loaded (:status (:cache (cached dir cache-file))))))))
        (testing "a cache of another directory"
          (with-dir (fn [other]
            (let [c (cached other cache-file)]
              (is (= {:status :unreadable :why :other-dir}
                     (select-keys (:cache c) [:status :why])))
              (is (= :complete (:status c)))))))))))))

(deftest b7-bad-case-a-cache-file-needs-a-byte-limit
  (with-dir (fn [dir]
    (three-records! dir)
    (doseq [limit [nil -1 "100"]]
      (let [c (census/census dir {:cache-file (io/file dir "cache.edn")
                                  :max-uncached-bytes limit})]
        (is (= [:refused :max-uncached-bytes-required] [(:status c) (:reason c)]))
        (is (nil? (census/certified-zero-history c cascade-b)))))
    (is (not (.exists (io/file dir "cache.edn")))))))

(deftest b8-an-unparseable-record-is-cached-and-stays-incomplete
  (with-dir (fn [dir]
    (with-dir (fn [cdir]
      (write-record! dir "ready" (record "ready" true cascade-a))
      (spit (io/file dir "tick-run-record-broken.edn") "{:run/id \"broken\" :want-selection")
      (let [cache-file (io/file cdir "cache.edn")
            cold (cached dir cache-file)
            _ (lock! dir)
            warm (cached dir cache-file)]
        (is (= :incomplete (:status cold) (:status warm)))
        (is (= {:hit 2 :read 0} (select-keys (:cache warm) [:hit :read])))
        (is (= [["tick-run-record-broken.edn" :parse-error]]
               (mapv (juxt :file :why) (:unreadable warm))))
        (is (= (:digest cold) (:digest warm) (:digest (do (doseq [^java.io.File f (.listFiles (io/file dir))]
                                                             (.setReadable f true false))
                                                           (census/census dir)))))
        (is (nil? (census/certified-zero-history warm cascade-b)))))))))

(deftest b9-the-main-warms-the-cache
  (with-dir (fn [dir]
    (with-dir (fn [cdir]
      (three-records! dir)
      (let [cache-file (io/file cdir "cache.edn")
            first-run (census-main/run (str dir) (str cache-file))
            second-run (census-main/run (str dir) (str cache-file))]
        (is (= :complete (:status first-run) (:status second-run)))
        (is (= [3 0] [(get-in first-run [:cache :read]) (get-in second-run [:cache :read])]))
        (is (= (:digest first-run) (:digest second-run) (:digest (census/census dir))))))))))

;; Review additions (claude-27, 2026-12-09).

(deftest c1-a-cache-from-another-classifier-version-is-read-again
  (with-dir (fn [dir]
    (with-dir (fn [cdir]
      (three-records! dir)
      (let [cache-file (io/file cdir "cache.edn")
            _ (cached dir cache-file)
            v (edn/read-string {:default tagged-literal} (slurp cache-file))
            ;; a cache that says the chosen cascade's record was no selection,
            ;; written under an older classifier
            forged (-> v
                       (assoc :classifier-version (dec census/classifier-version))
                       (update :entries
                               (fn [es] (mapv #(if (= :selections (:kind %))
                                                 (assoc % :kind :not-selections
                                                        :item {:file (first (:key %))
                                                               :why :no-want-selection})
                                                 %)
                                              es))))
            _ (spit cache-file (pr-str forged))
            again (cached dir cache-file)]
        (is (= census/classifier-version (:classifier-version v)))
        (is (= {:status :unreadable :why :other-classifier-version :read 3}
               (select-keys (:cache again) [:status :why :read])))
        (is (nil? (census/certified-zero-history again cascade-a))
            "the stale classification is not used")))))))

(deftest c2-cold-over-the-limit-certifies-nothing-and-reads-nothing
  (with-dir (fn [dir]
    (with-dir (fn [cdir]
      (three-records! dir)
      (lock! dir)
      (let [cache-file (io/file cdir "cache.edn")
            cold (cached dir cache-file 10)]
        (is (= [:incomplete :cache-cold] [(:status cold) (:reason cold)]))
        (is (= 3 (get-in cold [:uncached :files])))
        (is (= [] (:unreadable cold)) "no locked file was touched")
        (is (nil? (census/certified-zero-history cold cascade-b)))
        (is (not (.exists cache-file)))))))))

;; ---------------------------------------------------------------------------
;; Sidecars written beside a run record under its name are not run records:
;; <record>.learning.edn (outer-learning-manifest), <record>.edn.requirements.edn
;; (scripts/wm_click.sh) and <record>.scan.md (scan-report).

(def old-record-file-pattern
  "The pattern before this change, kept here as the bad case."
  #"tick-run-record-.*\.edn")

(defn- record-and-sidecars! [dir]
  (write-record! dir "2026-12-09-r1" (record "2026-12-09-r1" true cascade-a))
  ;; the sidecars carry a validated selection too: the worst case, a second count
  (write! dir "tick-run-record-2026-12-09-r1.learning.edn" (record "2026-12-09-r1" true cascade-a))
  (write! dir "tick-run-record-2026-12-09-r1.edn.requirements.edn" {:verdict :pass})
  (spit (io/file dir "tick-run-record-2026-12-09-r1.scan.md") "# scan\n"))

(deftest s1-a-run-record-and-its-sidecars-are-one-record
  (with-dir (fn [dir]
    (record-and-sidecars! dir)
    (let [c (census/census dir)
          names (map #(.getName ^java.io.File %) (.listFiles ^java.io.File dir))]
      (is (= :complete (:status c)) (pr-str (select-keys c [:status :unreadable :unattributed])))
      (is (= 1 (:records c)))
      (is (= 1 (count (:selections c))))
      (is (= 1 (census/history-count c (census/policy-key cascade-a))))
      (testing "the bad case: the old pattern lists the record and two sidecars"
        (is (= 3 (count (filter #(re-matches old-record-file-pattern %) names))))
        (is (= 1 (count (filter #(re-matches census/record-file-pattern %) names)))))))))

(deftest s2-a-cached-sidecar-entry-is-no-longer-listed
  (with-dir (fn [dir]
    (with-dir (fn [cdir]
      (record-and-sidecars! dir)
      (let [cache-file (io/file cdir "cache.edn")
            first-run (cached dir cache-file)
            sidecar (io/file dir "tick-run-record-2026-12-09-r1.learning.edn")
            ;; a cache written under the old pattern held an entry for the sidecar
            v (edn/read-string {:default tagged-literal} (slurp cache-file))
            stale {:key [(.getName sidecar) (.length sidecar) (.lastModified sidecar)]
                   :sha256 "0000" :kind :selections
                   :item {:file (.getName sidecar) :run-id "2026-12-09-r1"
                          :cascade-id "x" :policy-key "stale"}}
            _ (binding [*print-namespace-maps* true]
                (spit cache-file (pr-str (update v :entries conj stale))))
            second-run (cached dir cache-file)]
        (is (= 1 (:records first-run)))
        (is (= (the-census first-run) (the-census second-run)) "the stale entry is not listed")
        (is (= {:status :loaded :hit 1 :read 0 :written true}
               (select-keys (:cache second-run) [:status :hit :read :written])))
        (is (= #{"tick-run-record-2026-12-09-r1.edn"} (cache-names cache-file))
            "the rewritten cache drops it")))))))
