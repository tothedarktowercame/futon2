(ns futon2.aif.want-precision-census-test
  "R14 B2b: a want click's precision reads the census of validated want
  selections. Every case runs the real run-opportunity!, run-want-selection
  and want-execution/after-selection through want-after-selection-click-test's
  click! (recruitment and cascade execution stubbed, as there).

  The two-policy menu: the click fixture scores one policy, so
  want-reading-policies/policies is wrapped to add a second, one-node policy
  (the first node of the real one, scored by the real want scorer) and to
  sort the menu by its own sort-policies. after-selection then scores, ties,
  binds and builds :policy-arrangements over both, with its own published
  reading and squares."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.occurrence-square-registry :as square-registry]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.want-after-selection-click-test :as click-test]
            [futon2.aif.want-cascade-acceptance :as acceptance]
            [futon2.aif.want-execution :as want-execution]
            [futon2.aif.want-reading-policies :as reading-policies]
            [futon2.aif.want-selection-census :as census]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.test-support.runner-fixture :as fixture]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)

(use-fixtures
 :each
 (fn [f]
   (debugger/detach!)
   (try
     (binding [runner/*wm-status-reporting?* false]
       (with-redefs [tripwire/observe! (fn [& _])
                     runner/refuse-on-runner-source-drift! (fn [] nil)]
         (f)))
     (finally (debugger/detach!)))))

(def ^:private click! @#'click-test/click!)
(def ^:private canonical @#'click-test/canonical)
(def ^:private sort-policies @#'reading-policies/sort-policies)
(defn- ready [entry] {:status :cascade-ready :cascade-digest (canonical entry)})

(defn- temp-dir [prefix]
  (.toFile (java.nio.file.Files/createTempDirectory
            prefix (make-array java.nio.file.attribute.FileAttribute 0))))

(def ^:private real-policies reading-policies/policies)
(def ^:private real-current square-registry/current)

(defn- one-node [p pattern suffix g+]
  (let [node (first (filter #(= pattern (:pattern %)) (:nodes p)))
        v {:id (str (:cascade-id p) suffix) :wants (:wants p) :nodes [node]}]
    {:cascade-id (:id v) :wants (:wants p) :nodes [node]
     ;; the producer's precedence, as validate-want-score! rebuilds it
     :precedence (reading-policies/precedence {:id (:id v) :nodes [node]} "M-test" {})
     :score (update (acceptance/score v {}) :G + g+)}))

(defn- with-second-policy
  "The real menu plus the one-node policy on its first pattern."
  [args]
  (let [r (real-policies args)]
    (if-let [p (first (:policies r))]
      (assoc r :policies (sort-policies (conj (:policies r)
                                              (one-node p "test/one" "-one-node" 0))))
      r)))

(defn- two-single-node-policies
  "Test 8's menu: test/one alone (bound) and test/two alone (G + 1), so a
  square only the unbound policy needs can be removed."
  [args]
  (let [r (real-policies args)]
    (if-let [p (first (:policies r))]
      (assoc r :policies (sort-policies [(one-node p "test/one" "-one" 0)
                                         (one-node p "test/two" "-two" 1)]))
      r)))

(defn- run-click
  "A ready click over MENU-FN, with EXTRA opts. Returns the click plus the
  after-selection result it saw and the census calls made."
  [run-id menu-fn extra & {:keys [current]}]
  (let [seen (atom nil)
        capture (fn [opts selection]
                  (let [r (want-execution/after-selection opts selection)]
                    (reset! seen r)
                    r))]
    (with-redefs [reading-policies/policies menu-fn
                  square-registry/current (or current real-current)]
      (let [c (click! run-id ready (merge {:want-execution-fn capture} extra))]
        (assoc c :after-selection @seen)))))

(defn- judgment [click] (get-in click [:result :checkpoints :selection :judgment]))
(defn- selection [click] (:outer-task-selection (judgment click)))
(defn- beta [click] (get-in (judgment click) [:controller-decision :beta]))
(defn- chosen-id [click] (get-in (judgment click) [:controller-decision :action :id]))

(defn- census-opts [dir cache-dir & [limit]]
  {:want-selection-census {:dir (str dir)
                           :cache-file (str (io/file cache-dir "census-cache.edn"))
                           :max-uncached-bytes (or limit (* 1024 1024 1024))}})

(def ^:private cold-prior-beta
  "affective-level/carried-valence-prior of the fixture's absent predecessor."
  1.25)

;; Case 1 runs first; its run record (written by the real runner) is the
;; validated selection the later cases put in their census directories.
(def ^:private case-1
  (delay (let [dir (temp-dir "census-empty-") cache (temp-dir "census-cache-")]
           (run-click "precision-census-1" with-second-policy (census-opts dir cache)))))

(defn- record-file [click] (io/file (str (get-in click [:result :run-record]))))

(deftest t1-an-empty-census-certifies-every-row-and-beta-is-computed
  (let [c @case-1
        b (beta c)
        pin (:f-census (selection c))]
    (println "t1 beta" (pr-str (dissoc b :menu)) "carried prior beta" cold-prior-beta)
    (println "t1 f-census" (pr-str pin))
    (is (nil? (get-in c [:result :thrown])) (pr-str (get-in c [:result :thrown])))
    (is (= 2 (count (get-in c [:after-selection :policies]))))
    (is (= :r20-computed (:status b)))
    (is (= cold-prior-beta (:value b)) "every row :not-applicable: beta is the carried prior")
    (is (= :uniform (get-in b [:habit :source])))
    (is (= {:status :complete :records 0 :certified 2 :with-history 0 :no-key 0
            :census-incomplete 0}
           (select-keys pin [:status :records :certified :with-history :no-key
                             :census-incomplete])))
    (is (= (:beta (selection c)) b) "the selection keeps the same beta as the decision")))

(deftest t2-a-validated-selection-of-the-chosen-cascade-is-history
  (let [dir (temp-dir "census-history-") cache (temp-dir "census-cache-")
        _ (io/copy (record-file @case-1) (io/file dir (.getName (record-file @case-1))))
        c (run-click "precision-census-2" with-second-policy (census-opts dir cache))
        b (beta c)
        pin (:f-census (selection c))]
    (println "t2 beta" (pr-str (dissoc b :menu)) "f-census" (pr-str pin))
    (is (= {:status :absent :reason :missing-f}
           (select-keys b [:status :reason])))
    (is (= {:not-supplied 1 :not-applicable 1} (:f-statuses b)))
    (is (= {:status :complete :records 1 :certified 1 :with-history 1 :no-key 0}
           (select-keys pin [:status :records :certified :with-history :no-key])))))

(deftest t3-bad-case-an-unparseable-record-certifies-nothing
  (let [dir (temp-dir "census-broken-") cache (temp-dir "census-cache-")
        _ (spit (io/file dir "tick-run-record-broken.edn") "{:run/id \"broken\" :want-sel")
        c (run-click "precision-census-3" with-second-policy (census-opts dir cache))
        b (beta c)
        pin (:f-census (selection c))]
    (println "t3 f-census" (pr-str pin))
    (is (= :incomplete (:status pin)))
    (is (= {:certified 0 :census-incomplete 2} (select-keys pin [:certified :census-incomplete])))
    (is (= {:status :absent :reason :missing-f :f-statuses {:not-supplied 2}}
           (select-keys b [:status :reason :f-statuses])))
    (is (not (str/includes? (pr-str (:record c)) "certified-zero-history"))
        "no certificate anywhere on the run record")
    (is (not (str/includes? (pr-str (judgment c)) "certified-zero-history")))))

(deftest t4-bad-case-a-cold-cache-over-the-limit-reads-nothing
  (let [dir (temp-dir "census-cold-") cache (temp-dir "census-cache-")
        _ (io/copy (record-file @case-1) (io/file dir (.getName (record-file @case-1))))
        c (run-click "precision-census-4" with-second-policy (census-opts dir cache 1))
        pin (:f-census (selection c))]
    (println "t4 f-census" (pr-str pin))
    (is (= [:incomplete :cache-cold] [(:status pin) (:reason pin)]))
    (is (= 0 (get-in pin [:cache :read])))
    (is (= {:files 1 :bytes (.length (record-file @case-1))} (:uncached pin)))
    (is (= :absent (:status (beta c))))
    (is (not (.exists (io/file cache "census-cache.edn"))))))

(deftest t5-bad-case-no-census-configured-runs-no-census
  (let [calls (atom 0)
        real census/census
        c (with-redefs [census/census (fn [& a] (swap! calls inc) (apply real a))]
            (run-click "precision-census-5" with-second-policy {}))]
    (is (= 0 @calls))
    (is (= {:status :absent :reason :census-not-configured} (:f-census (selection c))))
    (is (= {:status :absent :reason :missing-f :f-statuses {:not-supplied 2}}
           (select-keys (beta c) [:status :reason :f-statuses])))))

(deftest t6-the-census-does-not-change-the-choice
  ;; precision is recorded beside the choice; the bound policy is the
  ;; unique minimum G in every case above
  (let [ids (for [n [2 3 5]]
              (let [dir (temp-dir "census-same-") cache (temp-dir "census-cache-")]
                (when (= 2 n)
                  (io/copy (record-file @case-1) (io/file dir (.getName (record-file @case-1)))))
                (when (= 3 n) (spit (io/file dir "tick-run-record-broken.edn") "{"))
                (chosen-id (run-click (str "precision-census-6-" n) with-second-policy
                                      (if (= 5 n) {} (census-opts dir cache))))))]
    (is (string? (chosen-id @case-1)))
    (is (= #{(chosen-id @case-1)} (set ids)))
    (is (not (str/ends-with? (chosen-id @case-1) "-one-node")))))

(deftest t7-every-scored-policy-has-its-arrangement
  (let [c @case-1
        r (:after-selection c)
        arrangements (:policy-arrangements r)
        entry-action (get-in r [:entry :action])
        chosen (get arrangements (:cascade-id entry-action))]
    (is (= (set (map :cascade-id (:policies r))) (set (keys arrangements))))
    (is (every? :arrangement (vals arrangements)))
    (is (= (census/policy-key entry-action)
           (census/policy-key (merge {:cascade-id (:cascade-id entry-action)} chosen))))
    (is (= (census/policy-key entry-action)
           (census/policy-key (get-in c [:record :want-selection :after-selection :entry :action])))
        "and the run record's action has that key")
    (is (not= (census/policy-key (get arrangements (str (:cascade-id entry-action) "-one-node")))
              (census/policy-key entry-action)))))

(deftest t8-bad-case-a-square-missing-for-the-unbound-policy
  (let [dir (temp-dir "census-square-") cache (temp-dir "census-cache-")
        drop-two (fn [& args]
                   (let [v (apply real-current args)]
                     (if (map? (:entries v))
                       (update v :entries dissoc ["test/two" 0])
                       v)))
        whole (run-click "precision-census-8a" two-single-node-policies (census-opts dir cache))
        c (run-click "precision-census-8b" two-single-node-policies (census-opts dir cache)
                     :current drop-two)
        arrangements (get-in c [:after-selection :policy-arrangements])
        bound (get-in c [:after-selection :entry :action :cascade-id])
        pin (:f-census (selection c))]
    (println "t8 arrangements" (pr-str (update-vals arrangements #(dissoc % :arrangement))))
    (println "t8 f-census" (pr-str pin))
    (is (str/ends-with? bound "-one"))
    (is (= {:status :refused :reason :occurrence-without-square :missing [["test/two" 0]]}
           (get arrangements (str/replace bound #"-one$" "-two"))))
    (is (= (get-in whole [:after-selection :entry :action :cascade-digest])
           (get-in c [:after-selection :entry :action :cascade-digest]))
        "the bound entry is unchanged")
    (is (= {:certified 1 :no-key 1} (select-keys pin [:certified :no-key])))
    (is (= {:not-applicable 1 :not-supplied 1} (:f-statuses (beta c))))
    (is (= :absent (:status (beta c))))
    (is (= :r20-computed (:status (beta whole))) "with every square, both rows certify")))

(deftest t9-the-chosen-actions-digests-are-unchanged
  ;; Printed before this change (R14 B2b step 0, ~/notes/claude-8/r14-b2b/probe/p3.log):
  ;; the one-policy ready click's action :cascade-digest and canonical digest.
  (let [before "9a1efb1fd6feb9dbfc093d7a1095f96f74b7b10772ebe43c4fee8c8cfeb29c47"
        {:keys [executed record]} (click! "precision-census-9" ready)
        e (first executed)]
    (println "t9 digests" (pr-str [(get-in e [:action :cascade-digest]) (canonical e)]))
    (is (= before (get-in e [:action :cascade-digest]) (canonical e)))
    (is (= before (get-in record [:want-selection :after-selection :entry :action :cascade-digest])))))
