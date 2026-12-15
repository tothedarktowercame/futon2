(ns futon2.aif.handoff-contract-test
  (:require [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.handoff-contract :as sut]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.wm.debugger :as debugger]))

(def example
  {:id :wm/example :version 1
   :response {:required [:answer] :enums {:answer [:yes :no]}}
   :validator {:id :wm/example-validator :version 1}})

(deftest one-value-renders-and-identifies-the-consumer-contract
  (let [contract (sut/contract example)
        prompt (sut/prompt-block contract)]
    (is (= sut/schema (:schema contract)))
    (is (.contains prompt ":required [:answer]"))
    (is (.contains prompt ":answer [:yes :no]"))
    (is (= :validated (:state (sut/outcome contract "request-1" :validated {}))))))

(deftest malformed-contracts-and-collapsed-states-refuse
  (is (thrown? clojure.lang.ExceptionInfo
               (sut/contract (dissoc example :validator))))
  (is (thrown? clojure.lang.ExceptionInfo
               (sut/outcome example "request-1" :done {}))))

(deftest agency-terminal-result-and-legacy-text-normalize-identically
  (let [payload {:answer "yes"}
        encoded "{\"answer\":\"yes\"}"]
    (is (= payload (sut/response-map payload)))
    (is (= payload (sut/response-map {:analysis payload})))
    (is (= payload (sut/response-map {:state "done" :result encoded})))
    (is (= payload (sut/response-map {:state "done" :text encoded})))
    (is (nil? (sut/response-map {:state "done" :result "not json"})))))

(deftest one-strict-json-representation-rule-covers-all-handoffs
  (let [payload {:answer "yes"}
        fenced "```json\n{\"answer\":\"yes\"}\n```"]
    (is (= payload (sut/response-json-object payload)))
    (is (= payload (sut/response-json-object "{\"answer\":\"yes\"}")))
    (is (= payload (sut/response-json-object fenced)))
    (is (= payload (sut/response-map {:state "done" :result fenced})))
    ;; occ-c6325db5: prose before or after the one fence is accepted; the
    ;; fenced object is still unique.
    (is (= payload (sut/response-json-object (str "prose\n" fenced))))
    (is (= payload (sut/response-json-object
                    (str fenced "\nValidated; not published."))))
    (is (nil? (sut/response-json-object (str fenced "\n" fenced))))
    (is (nil? (sut/response-json-object "prose only, no fence")))
    (is (nil? (sut/response-json-object "[1,2]")))
    (is (nil? (sut/response-json-object nil)))))

(deftest leading-scalar-prose-before-one-unfenced-object-decodes
  ;; M-repl-circus 2026-11-15: cheshire stops at the leading "0" of
  ;; "0 problems — ..." and parsed the whole string as the scalar 0, so the
  ;; single balanced object after it was refused. The scalar whole-parse must
  ;; count as unparsed and the span rule decides.
  (is (= {:answer "yes"}
         (sut/response-json-object
          "0 problems — pin matches.\n\n{\"answer\":\"yes\"}")))
  (is (= {:answer "yes"}
         (sut/response-json-object "42\n\n{\"answer\":\"yes\"}")))
  ;; documented refusals unchanged
  (is (nil? (sut/response-json-object "0")))
  (is (nil? (sut/response-json-object "0 problems, no object")))
  (is (nil? (sut/response-json-object "0\n\n{\"a\":1}\n{\"b\":2}")))
  (is (nil? (sut/response-json-object "0 problems {\"a\":")))
  (is (nil? (sut/response-json-object "[{\"a\":1}]"))))

(deftest one-payload-rule-covers-current-legacy-event-and-direct-replies
  (is (= "full" (sut/response-payload
                   {:result "full" :result-summary "prefix" :text "legacy"})))
  (is (= "legacy" (sut/response-payload {:text "legacy"})))
  (is (= "one\ntwo" (sut/response-payload
                       {:events [{:type "text" :text "one"}
                                 {:type "tool_use" :text "ignored"}
                                 {:type "text" :text "two"}]})))
  (is (= {:direct true} (sut/response-payload {:direct true}))))

(deftest one-exchange-owns-contact-envelope-decoding-and-validation
  (let [decode #(json/parse-string % true)
        validate #(assoc % :checked true)
        run (fn [answer]
              (sut/exchange {:contact (fn [_] answer) :request {:id 1}
                             :decode decode :validate validate}))]
    (doseq [answer [{:state "done" :job-id "j-result"
                     :result "{\"answer\":\"yes\"}"}
                    {:state "done" :job-id "j-text"
                     :text "{\"answer\":\"yes\"}"}]]
      (let [got (run answer)]
        (is (= :validated (:status got)))
        (is (= {:answer "yes" :checked true} (:value got)))))
    (is (= :not-contacted
           (:status (sut/exchange {:contact nil :request {}}))))
    (is (= :designated-author-unavailable
           (:reason (run {:state :not-contacted
                          :reason :designated-author-unavailable}))))
    (is (= {:reason :job-not-done
            :job-id "j"
            :state "failed"
            :terminal-code "invoke-error"
            :terminal-message "HTTP 429"}
           (select-keys
            (run {:state "failed" :job-id "j"
                  :terminal-code "invoke-error"
                  :terminal-message "HTTP 429"})
            [:reason :job-id :state :terminal-code :terminal-message])))
    (is (= :response-decode-threw
           (:reason (run {:state "done" :result "not-json"}))))
    (is (= :contact-threw
           (:reason (sut/exchange {:contact #(throw (ex-info "boom" {}))
                                   :request {}}))))
    (is (= :response-validation-threw
           (:reason (sut/exchange {:contact (constantly {:ok true}) :request {}
                                   :validate #(throw (ex-info "bad" {}))}))))))

(defn- clock-store-busy []
  (ex-info "Agency clock store busy; dispatch not created"
           {:outcome :clock-store-busy
            :failure-kind :clock/store-busy
            :error/code :clock/store-busy
            :dispatch/not-created? true
            :status 503}))

(deftest exchange-preserves-pre-dispatch-clock-store-busy
  (let [busy (clock-store-busy)
        thrown (try
                 (sut/exchange {:contact (fn [_] (throw busy)) :request {}})
                 nil
                 (catch clojure.lang.ExceptionInfo e e))]
    (is (identical? busy thrown))
    (is (= (ex-data busy) (ex-data thrown)))))

(deftest exchange-keeps-ordinary-contact-throws-as-refusals
  (let [result (sut/exchange
                {:contact (fn [_]
                            (throw (ex-info "ordinary contact failure" {:kind :ordinary})))
                 :request {}})]
    (is (= {:status :refused :reason :contact-threw :contacted? true}
           (select-keys result [:status :reason :contacted?])))))

(deftest detached-clock-store-busy-keeps-its-explicit-failure-kind
  (debugger/detach!)
  (let [busy (clock-store-busy)
        thrown (try
                 (sut/exchange {:contact (fn [_] (throw busy)) :request {}})
                 (catch clojure.lang.ExceptionInfo e e))]
    (is (= :clock/store-busy (#'runner/failure-kind-from thrown)))
    (is (empty? (debugger/stopped)))))

(deftest clock-store-busy-stops-and-retries-the-containing-phase
  (debugger/attach!)
  (let [run-id "handoff-clock-store-busy"
        calls (atom 0)
        running (future
                  (binding [runner/*wm-status-reporting?* false]
                    (with-redefs [tripwire/observe! (fn [& _])]
                      (runner/run-phase!
                       {:run-id run-id} {} :occurrence-square-authoring
                       #(sut/exchange
                         {:contact (fn [_]
                                     (if (= 1 (swap! calls inc))
                                       (throw (clock-store-busy))
                                       {:ok true}))
                          :request {}})))))
        stop (loop [remaining 400]
               (if-let [stop (first (filter #(= run-id (:run-id %))
                                            (debugger/stopped)))]
                 stop
                 (when (pos? remaining)
                   (Thread/sleep 5)
                   (recur (dec remaining)))))]
    (try
      (is (= :occurrence-square-authoring (:phase stop)))
      (debugger/continue! run-id :retry)
      (is (= :validated (:status (deref running 2000 ::timeout))))
      (is (= 2 @calls))
      (finally
        (when (some #(= run-id (:run-id %)) (debugger/stopped))
          (debugger/continue! run-id :abort))
        (debugger/detach!)))))

(deftest live-handoffs-use-the-shared-boundary
  (let [source #(slurp (io/resource %))
        target (source "futon2/aif/selected_target_reading.clj")
        runner (source "futon2/aif/full_loop_runner.clj")
        flight (source "futon2/aif/flight_runner.clj")]
    (is (str/includes? target "handoff/exchange"))
    ;; 708a2bbc1 deleted the runner's judge-path handoff/exchange; the
    ;; runner's remaining shared-boundary use is handoff/prompt-block.
    (is (str/includes? runner "handoff/prompt-block"))
    (is (str/includes? flight "handoff/response-payload"))
    (is (not (str/includes? target "handoff/response-map")))
    (is (not (str/includes? runner "handoff/response-map")))
    (is (not (re-find #"wi/parse-reply(?: schema)? \(:text answer\)" flight)))))

(deftest whole-object-with-fence-marks-in-its-strings-decodes
  ;; D20, 2026-12-03: M-pattern-inference-engine's statements reply was one
  ;; valid object whose quotes of mission text held two fence marks, laid out
  ;; over several lines; the fence rule read the span between the marks as the
  ;; one fence and refused the reply.
  (let [reply (str "{\"wants\":[\n"
                   "{\"row\":1,\"quote\":\"### Chain\\n\\n```\\nGiven:\"},\n"
                   "{\"row\":2,\"quote\":\"done\\n```\"}]}\n")]
    (is (= [1 2] (mapv :row (:wants (sut/response-json-object reply)))))
    ;; prose before the same object: the fence rule still decides, and refuses
    (is (nil? (sut/response-json-object (str "Here it is:\n" reply))))
    ;; one real fence around an object is unchanged
    (is (= {:answer "yes"}
           (sut/response-json-object "Done.\n```json\n{\"answer\":\"yes\"}\n```\n")))))
