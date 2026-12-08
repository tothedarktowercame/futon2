(ns futon2.aif.want-duplicate-row-test
  "Item 21 step 1b: a mission with two open rows sharing one row-id (same
  normal text, different list mark or spacing) closes the click :abstained
  with a typed :want-refusal naming both lines, and contacts no seat. The
  control (one row changed) runs past recruitment."
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runner-test :as fixture]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.meta-terminal-injury :as terminal-injury]
            [futon2.aif.mission-hole-wants :as mhw]
            [futon2.aif.want-recruitment-reading :as recruitment]
            [futon2.test-support.want-selection :as want-selection]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)
(use-fixtures :each (fn [f] (binding [runner/*wm-status-reporting?* false] (f))))

(def ^:private duplicate-text
  "# M-test\n\n- [ ] serve this want\n*   [ ]  serve this want\n")

(def ^:private distinct-text
  "# M-test\n\n- [ ] serve this want\n- [ ] serve another want\n")

(defn- click [run-id mission-text]
  (let [dispatches (atom [])
        phases (atom [])
        result
        (want-selection/with-ready-cascade
          {:mission-text mission-text}
          (fn []
            ;; recruitment's own open-row check on this text, then the
            ;; fixed manifest: no reader seat is contacted
            (with-redefs [recruitment/read-recruitment!
                          (let [fixed recruitment/read-recruitment!]
                            (fn [{:keys [target] :as o}]
                              (#'recruitment/open-rows!
                               target (mhw/checkbox-rows target (:mission-text o)))
                              ;; the fixed manifest, read from this text
                              (assoc-in (fixed o) [:manifest :record :mission-sha256]
                                        (identity/sha256
                                         (.getBytes ^String (:mission-text o) "UTF-8")))))]
              (runner/run-opportunity!
               (merge (fixture/isolated-runner-opts)
                      (want-selection/opts
                       {:run-id run-id
                        :phase-log-fn #(swap! phases conj %)
                        :dispatch-fn (fn [_ agent & _]
                                       (swap! dispatches conj agent)
                                       (throw (ex-info "stop after dispatch" {})))}))))))]
    {:result result :dispatches @dispatches
     :phases (set (keep #(when (= :end (:transition %)) (:phase %)) @phases))}))

(defn- run-record [result]
  (edn/read-string {:default tagged-literal} (slurp (:run-record result))))

(defn- classification
  "meta-terminal-injury/classify on the click's durable run record, as
  want-cut-test reads it (the fixture opts carry no click id)."
  [result]
  (terminal-injury/classify
   (assoc (run-record result) :click/id "wm-click-duplicate-row")
   {:path (:run-record result) :sha256 (apply str (repeat 64 "0"))}))

(deftest two-open-rows-with-one-row-id-close-abstained-typed
  (let [{:keys [result dispatches phases]} (click "dup-row" duplicate-text)
        refusal (get-in (run-record result) [:failure :detail :want-refusal])
        ;; the close data, and the run record's bounded copy of it (item 24)
        closed (get-in result [:data :error-data :want-refusal])]
    (is (= :abstained (:outcome result)) (pr-str (select-keys result [:outcome :data])))
    (is (= :want-execution/duplicate-want-row-text (:kind refusal)) (pr-str refusal))
    (is (= "M-test#48132f908621" (:row-id refusal)))
    (is (= [3 4] (:lines closed)) (str "both line numbers, as locators: " (pr-str closed)))
    (is (= [3 4] (:lines refusal))
        (str "the durable record keeps the lines the operator edits: " (pr-str refusal)))
    (is (= :want-execution/duplicate-want-row-text (:kind closed)))
    (is (= [] dispatches) "no author or reviewer is contacted")
    (is (not (contains? phases :cascade-execution)))
    (is (= :ordinary-selection-abstention (:non-injury-reason (classification result)))
        "an operating condition: no injury opens")))

(deftest one-row-changed-runs-past-recruitment
  (let [{:keys [result phases]} (click "distinct-row" distinct-text)]
    (is (nil? (get-in (run-record result) [:failure :detail :want-refusal]))
        (pr-str (:failure (run-record result))))
    (is (contains? phases :cascade-execution)
        "after-selection returned an entry and the click went on")))
