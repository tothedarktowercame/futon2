(ns futon2.aif.want-scored-from-test
  "R8 piece 2: a want click's run record keeps, under [:want-selection
  :scored-from], what the want scorer read: the test history's source, the
  instant the pattern-trial store was read as of, and the per-pattern counts
  the scorer was given.

  Every case runs the real run-opportunity!, run-want-selection,
  want-test-history and want-execution/after-selection. click* is
  want-after-selection-click-test's click! with one difference: the test
  history is NOT stubbed (click! replaces want-test-history with
  {:test-history {}}). Recruitment, the mission inputs and cascade execution
  are stubbed as in click!. The pattern-trial store is
  want-trial-round-trip-test's stand-in (an atom of rows; its POST and GET
  stubbed), written by that test's click-test! (the real
  want-click-trial/run-click-test! over the fixture run record)."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.want-after-selection-click-test :as click-test]
            [futon2.aif.want-cascade-acceptance :as acceptance]
            [futon2.aif.want-reading-policies :as reading-policies]
            [futon2.aif.want-recruitment-reading :as recruitment]
            [futon2.aif.want-selection-census :as census]
            [futon2.aif.want-trial-round-trip-test :as round-trip]
            [futon2.aif.wm.cascade-decision :as wm-cascade-decision]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.test-support.runner-fixture :as fixture]
            [futon2.test-support.want-selection :as want-selection])
  (:import [java.time Instant]))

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

(def ^:private inputs @#'click-test/inputs)
(def ^:private manifest @#'click-test/manifest)
(def ^:private answer-fn @#'click-test/answer-fn)
(def ^:private canonical @#'click-test/canonical)
(def ^:private store @#'round-trip/store)
(def ^:private http-get @#'round-trip/http-get)
(def ^:private click-test! @#'round-trip/click-test!)

(defn- ready [entry] {:status :cascade-ready :cascade-digest (canonical entry)})

(defn- outer-selection
  "click-test's outer selection, with :decision-as-of when AS-OF is given
  (inside the base, so the enactment pin covers it)."
  [run-id as-of]
  (let [base (cond-> {:cascade-id "outer/c1"
                      :cascade-digest "outer-digest"
                      :chosen-class {:id "chosen"}
                      :selection {:selected {:target "M-test"}}
                      :run-id run-id
                      :completed-at (str (.minusSeconds (Instant/now) 5))}
               as-of (assoc :decision-as-of as-of))]
    (assoc base :enactment
           {:mode :implementation
            :outer-cascade-id "outer/c1"
            :selection-sha (outer-select/enactment-selection-sha base)})))

(defn- click*
  "click-test's click!, with the real want-test-history. EXTRA is merged into
  the click's opts; ::as-of goes on the outer selection."
  [run-id & [extra]]
  (let [in (inputs)
        as-of (::as-of extra)
        extra (dissoc extra ::as-of)
        executed (atom [])
        opts (merge (fixture/isolated-runner-opts)
                    {:run-id run-id
                     :outer/selection (outer-selection run-id as-of)
                     :dispatch-fn (fn [& _]
                                    (throw (ex-info "dispatch stops this test"
                                                    {:failure-kind :test/dispatch-stop})))}
                    extra)
        result (want-selection/with-lane-construction
                #(with-redefs [runner/want-mission-inputs (fn [_ _] (dissoc in :author :test-history))
                               runner/want-recruitment-inputs (fn [_] {})
                               runner/want-authoring-inputs
                               (fn [_] {:author (:author in) :answer-fn (answer-fn (atom 0))})
                               recruitment/read-recruitment!
                               (fn [_] (assoc-in manifest [:manifest :record :mission-sha256]
                                                 (identity/sha256 (.getBytes ^String (:mission-text in) "UTF-8"))))
                               wm-cascade-decision/execute-selected-cascade!
                               (fn [entry _] (swap! executed conj entry) (ready entry))]
                   (deref (future (try (runner/run-opportunity! opts)
                                       (catch Throwable t {:thrown (or (ex-data t) (str t))})))
                          120000 ::timeout)))]
    {:result result
     :record (when-let [p (:run-record result)]
               (edn/read-string {:default tagged-literal} (slurp p)))
     :executed @executed}))

(defn- scored-from [c] (get-in c [:record :want-selection :scored-from]))
(defn- action [c] (get-in c [:record :want-selection :after-selection :entry :action]))

(defn- store-opts [s]
  {:pattern-trial-store :read
   :substrate-url "http://store"
   :pattern-trial-store/http-get (http-get s (atom []))
   :pattern-trial-store/sleep-fn (fn [_])})

(def ^:private off (delay (click* "scored-from-off")))

(deftest t0-step-0-prints
  (println "P2 counts-of on a pattern with no history ->"
           (pr-str (@#'acceptance/counts-of {} "test/one"))
           "with {:stood 0 :refuted 1} ->"
           (pr-str (@#'acceptance/counts-of {"test/one" {:stood 0 :refuted 1}} "test/one")))
  (println "P2 store off: outer selection :decision-as-of ->"
           (pr-str (get-in (:record @off) [:outer/selection :decision-as-of])))
  (println "P2 store off: :scored-from ->" (pr-str (scored-from @off)))
  (println "P5 digests store off ->"
           (pr-str {:cascade-digest (:cascade-digest (action @off))
                    :canonical (canonical (get-in (:record @off) [:want-selection :after-selection :entry]))
                    :policy-key (census/policy-key (action @off))})))

(deftest t1-store-off-names-its-source-and-counts-every-pattern
  (let [sf (scored-from @off)]
    (is (= {:status :absent :reason :no-test-record-source :prior :beta-1-1}
           (:test-history-source sf)))
    (is (= {:status :absent :reason :pattern-trial-store-not-read}
           (:decision-as-of sf)))
    (is (= {"test/one" {:stood 0 :refuted 0} "test/two" {:stood 0 :refuted 0}}
           (:counts sf)))))

(def ^:private t-read @#'round-trip/t-read)

(deftest t2-round-trip-the-next-click-records-the-changed-count-and-g
  (let [s (store)
        _ (click-test! s)
        c (click* "scored-from-round-trip" (assoc (store-opts s) ::as-of t-read))
        sf (scored-from c)]
    (println "t2 :scored-from ->" (pr-str (update sf :test-history-source
                                                 select-keys [:status :source :system-as-of :edges :trials])))
    (println "t2 :score ->" (pr-str (:score (action c))))
    (is (= t-read (:decision-as-of sf)))
    (is (= :pattern-trial-store (get-in sf [:test-history-source :source])))
    (is (= t-read (get-in sf [:test-history-source :system-as-of])))
    (is (= {"test/one" {:stood 0 :refuted 1} "test/two" {:stood 0 :refuted 0}} (:counts sf)))
    ;; acceptance chance q = 2/3, novelty 5/12. Want chance under H1's C
    ;; (e7cee6e29; focused 11/23, stop-the-line 1/23) is
    ;; 1/23 + q (10/23) = 3/69 + 20/69 = 1/3, so G = ln 3 - 5/12 = 0.68195.
    ;; Before H1: 1/20 + q/2 = 23/60, G = ln(60/23) - 5/12 = 0.54218.
    (is (= 1/3 (get-in (action c) [:score :chance])))
    (is (= 0.681945622001443 (get-in (action c) [:score :G])))
    (is (not= (get-in (action @off) [:score :G]) (get-in (action c) [:score :G])))))

(deftest t3-bad-case-a-pattern-on-no-scored-policy-is-not-counted
  (let [s (store)
        _ (click-test! s)
        ;; the stand-in's rows say test/one only; add a history for a pattern
        ;; no policy recruits by wrapping the reader's result
        real-history runner/want-test-history
        c (with-redefs [runner/want-test-history
                        (fn [o] (update (real-history o) :test-history
                                        assoc "test/elsewhere" {:stood 3 :refuted 0}))]
            (click* "scored-from-elsewhere" (assoc (store-opts s) ::as-of t-read)))
        sf (scored-from c)]
    (println "t3 :counts ->" (pr-str (:counts sf)))
    (is (map? sf))
    (is (not (contains? (:counts sf) "test/elsewhere")))
    (is (= #{"test/one" "test/two"} (set (keys (:counts sf)))))))

(deftest t4-bad-case-a-refusal-before-scoring-has-no-scored-from
  ;; the REAL after-selection; the menu refuses (no want served), so no
  ;; policy is scored
  (let [c (with-redefs [reading-policies/policies
                        (fn [_] {:refusal :no-want-served :unserved [3]})]
            (click* "scored-from-refused"))
        ws (get-in c [:record :want-selection])]
    (println "t4 :want-selection ->" (pr-str (select-keys ws [:validated? :after-selection :scored-from])))
    (is (= :want-execution/no-want-served
           (get-in c [:result :morning-brief-ref :failure :kind])))
    (is (= :refused (get-in ws [:after-selection :status])))
    (is (not (contains? ws :scored-from)))))

(def before-digests
  "Printed by t0 on main 1341acf46 before the change."
  {:cascade-digest "9a1efb1fd6feb9dbfc093d7a1095f96f74b7b10772ebe43c4fee8c8cfeb29c47"
   :canonical "9a1efb1fd6feb9dbfc093d7a1095f96f74b7b10772ebe43c4fee8c8cfeb29c47"
   :policy-key "0e3fe5a3331dcaf688edfd3d31d57239aa62a86121210f70c56c193349579444"})

(deftest t5-digests-are-unchanged
  (let [e (get-in (:record @off) [:want-selection :after-selection :entry])]
    (is (= before-digests
           {:cascade-digest (:cascade-digest (action @off))
            :canonical (canonical e)
            :policy-key (census/policy-key (action @off))}))))

(deftest t6-the-census-classifies-the-new-record-as-the-old
  (let [p (get-in (:result @off) [:run-record])
        new-dir (.toFile (java.nio.file.Files/createTempDirectory
                          "scored-from-new" (make-array java.nio.file.attribute.FileAttribute 0)))
        old-dir (.toFile (java.nio.file.Files/createTempDirectory
                          "scored-from-old" (make-array java.nio.file.attribute.FileAttribute 0)))
        record (:record @off)
        name (.getName (io/file p))]
    (spit (io/file new-dir name) (pr-str record))
    (spit (io/file old-dir name) (pr-str (update record :want-selection dissoc :scored-from)))
    (let [summary (fn [c] (-> c (select-keys [:status :records :selections :not-selections
                                               :unattributed :unreadable])
                              (update :selections #(mapv (fn [s] (dissoc s :file)) %))))
          n (census/census (str new-dir))
          o (census/census (str old-dir))]
      (println "t6 census new ->" (pr-str (summary n)))
      (is (contains? (:want-selection record) :scored-from))
      (is (= (summary o) (summary n)))
      (is (= 1 (count (:selections n)))))))
