(ns futon2.aif.want-scored-from-test
  "Selection census identity and classification on records with and without scored-from."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.want-after-selection-click-test :as click-test]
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
(def ^:private http-get @#'round-trip/http-get)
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

(defn- action [c] (get-in c [:record :want-selection :after-selection :entry :action]))

(defn- store-opts [s]
  {:pattern-trial-store :read
   :substrate-url "http://store"
   :pattern-trial-store/http-get (http-get s (atom []))
   :pattern-trial-store/sleep-fn (fn [_])})

(def ^:private off (delay (click* "scored-from-off")))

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
