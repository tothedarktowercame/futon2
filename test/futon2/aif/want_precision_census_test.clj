(ns futon2.aif.want-precision-census-test
  "A want click's precision runs no census (R8 piece 5b; R14 B2b read the
  census here until then): at the choice F is common to every candidate and
  cancels, so beta is the carried prior and no F status is needed. The
  census itself (want-selection-census) is kept for use off the click.
  Every case runs the real run-opportunity!, run-want-selection and
  want-execution/after-selection through want-after-selection-click-test's
  click! (recruitment and cascade execution stubbed, as there).

  The two-policy menu: the click fixture scores one policy, so
  want-reading-policies/policies is wrapped to add a second, one-node policy
  (the first node of the real one, scored by the real want scorer) and to
  sort the menu by its own sort-policies. after-selection then scores, ties,
  binds and builds :policy-arrangements over both, with its own published
  reading and squares."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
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

(defn- run-click
  "A ready click over MENU-FN, with EXTRA opts. Returns the click plus the
  after-selection result it saw."
  [run-id menu-fn extra]
  (let [seen (atom nil)
        capture (fn [opts selection]
                  (let [r (want-execution/after-selection opts selection)]
                    (reset! seen r)
                    r))]
    (with-redefs [reading-policies/policies menu-fn]
      (let [c (click! run-id ready (merge {:want-execution-fn capture} extra))]
        (assoc c :after-selection @seen)))))

(defn- judgment [click] (get-in click [:result :checkpoints :selection :judgment]))
(defn- selection [click] (:outer-task-selection (judgment click)))
(defn- beta [click] (get-in (judgment click) [:controller-decision :beta]))

(def ^:private cold-prior-beta
  "affective-level/carried-valence-prior of the fixture's absent predecessor."
  1.25)

(def ^:private case-1
  (delay (run-click "precision-census-1" with-second-policy {})))

(deftest t10-a-click-runs-no-census-even-when-one-is-configured
  ;; R8 piece 5b: the census is not run on the click, whether or not opts
  ;; configure it; beta over the two-policy menu is the carried prior
  (let [calls (atom 0)
        real census/census
        dir (temp-dir "census-empty-") cache (temp-dir "census-cache-")
        c (with-redefs [census/census (fn [& a] (swap! calls inc) (apply real a))]
            (run-click "precision-census-10" with-second-policy
                       {:want-selection-census {:dir (str dir)
                                                :cache-file (str (io/file cache "census-cache.edn"))
                                                :max-uncached-bytes (* 1024 1024 1024)}}))
        b (beta c)]
    (println "t10 beta" (pr-str (dissoc b :menu)))
    (is (nil? (get-in c [:result :thrown])) (pr-str (get-in c [:result :thrown])))
    (is (= 0 @calls) "no census is run")
    (is (= 2 (count (get-in c [:after-selection :policies]))))
    (is (= :r20-computed (:status b)))
    (is (= cold-prior-beta (:value b)) "F common at the choice: beta is the carried prior")
    (is (= :f-common-at-choice (get-in b [:f-term :reason])))
    (is (not (contains? (selection c) :f-census)))
    (is (not (contains? b :f-statuses)))
    (is (= (:beta (selection c)) b) "the selection keeps the same beta as the decision")))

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

(deftest t9-the-chosen-actions-digests-are-unchanged
  ;; Printed before this change (R14 B2b step 0, ~/notes/claude-8/r14-b2b/probe/p3.log):
  ;; the one-policy ready click's action :cascade-digest and canonical digest.
  (let [before "9a1efb1fd6feb9dbfc093d7a1095f96f74b7b10772ebe43c4fee8c8cfeb29c47"
        {:keys [executed record]} (click! "precision-census-9" ready)
        e (first executed)]
    (println "t9 digests" (pr-str [(get-in e [:action :cascade-digest]) (canonical e)]))
    (is (= before (get-in e [:action :cascade-digest]) (canonical e)))
    (is (= before (get-in record [:want-selection :after-selection :entry :action :cascade-digest])))))
