(ns futon2.aif.wm.plan-ascent-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.generic.trial :as trial]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-enaction :as enaction]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-step :as step]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as fixture]
            [futon2.aif.wm.lifecycle-hole-fit-lines-test :as fit]
            [futon2.aif.wm.lifecycle-hole-lines :as lines]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.lifecycle-write-back-test :as copies]
            [futon2.aif.wm.plan-ascent :as ascent]
            [futon2.aif.wm.plan-squares :as squares]
            [futon2.aif.wm.plan-squares-test :as sample]
            [futon2.aif.wm.plan-trial :as plan]))

(defn row [id state statement belief]
  (str "### Breadcrumb " id " — " state " — example\n"
       "Resolver: agent claude-67\nScope: in scope\n"
       "Statement: " statement "\nNeeds: " (if (= id "A1") "none" "A1")
       "\nBelief: " belief "\n\n"))

(defn mission [ids]
  (let [text (str sample/context
                  (row "A1" "filled" "First fact" 1/2)
                  (when (ids "A4") (row "A4" "typed" "Fourth fact" 3/4))
                  (row "A9" "typed" "Ninth fact" 1/4)
                  "### End\n")]
    (reduce (fn [body id]
              (fit/append-under body id (sample/line text sample/outside (str "job:" id))))
            text ids)))

(defn catalogue [table text]
  (let [entries (lines/read-lines table text)]
    (squares/catalogue table (fit/bytes-of text) (filterv #(= :fit (:kind %)) entries)
                       settings/settings)))

(defn after-text [table text]
  (assoc (p1/read-hole-table {:path (get-in table [:reading :path]) :text text})
         :bytes (fit/bytes-of text)))

(defn run-lower [ids receipt]
  ;; The indexed writer needs a catalogue at replay. Supply the row effect
  ;; independently and run the actual decision, receipt checks and finish.
  (let [text (mission ids)
        before (assoc (choice/read-before "fixture.md" text) :exits [])
        catalogue (catalogue before text)
        pin {:reading (:reading before) :owner (:owners catalogue)}
        habit (zipmap (conj (mapv hash-set (:order catalogue)) #{}) (repeat 1))
        decision (choice/choice before pin habit (:columns (choice/replay before catalogue)))
        record (assoc (dispatch/dispatch before pin habit decision "plan") :handed habit)
        reader (cond
                 (empty? ids) observation/read-return
                 (:job-id receipt) observation/read-no-verdict
                 :else observation/read-observation)
        checked (reader before pin record receipt)
        result (step/observe-and-finish decision checked)
        id (:hole-id receipt)
        up (cond
             (empty? ids) {:kind :returned}
             (:job-id receipt) {:kind :no-verdict :hole id :cost (second (:cell checked))}
             :else {:kind :verdict :hole-id id :value (:value receipt)})
        edited (if (= :passing-witness (:value receipt))
                 (str/replace text (str id " — typed") (str id " — filled"))
                 text)
        after (after-text before edited)]
    (is (= :ok (:status checked)) (pr-str checked))
    (is (= 1 (get-in result [:record :stop])))
    [catalogue before after {:decision decision :checked checked :up up
                             :finish (:record result) :enacted (:enacted result)}]))

(deftest committed-return
  (copies/with-repo (mission #{})
    (fn [path]
      (let [before (enaction/snapshot path)
            catalogue (catalogue before (slurp path))
            pin {:reading (:reading before) :owner (:owners catalogue)}
            lower (enaction/enact! path pin {#{} 1} "plan" fixture/return-receipt copies/stamped)
            after (assoc (:after lower) :bytes (fit/bytes-of (slurp path)))]
        (is (= :ok (get-in lower [:commit :status])))
        (is (= (:sigma0 catalogue) (:finish (ascent/ascend catalogue before after lower))))))))

(def start #{(sample/statement "First fact")})
(def fourth (sample/statement "Fourth fact"))
(def ninth (sample/statement "Ninth fact"))

(defn prior-posterior
  "LifecycleHoleAscentNothing.posterior and numbers. At t=1 G is zero
  and exp(-F) is the likelihood. Use the actual K3 habit and columns."
  [{:keys [actions B E observations]} index]
  (let [weights (mapv (fn [i weight]
                        (* weight (get-in B [i 0 (+ (* i (count observations)) index)])))
                      (range) (:weights E))
        total (reduce + weights)]
    (zipmap actions (map #(/ % total) weights))))

(deftest example-up-and-numbers
  (let [receipt (assoc fixture/passing :hole-id "A4" :tokens (:medium fixture/tokens-by-cost))
        [catalogue _ _ lower :as inputs] (run-lower #{"A4" "A9"} receipt)
        model (get-in lower [:decision :trial :model])
        index (get-in lower [:checked :index])
        by-owner (fn [[unit mass]] [(get (:owners catalogue) (first unit)) mass])
        result (apply ascent/ascend inputs)
        finished (trial/step (:fuel settings/settings) (get-in lower [:decision :trial])
                             {:kind :said :value index})
        posterior (get-in finished [:state :posterior-enclosure :posterior])
        estimate (get-in lower [:finish :step 1 :stateEstimate])
        expected {"A4" 16/23 "A9" 6/23 nil 1/23}]
    (is (= [:passing-witness :medium] (get-in lower [:checked :cell])))
    (is (= 1 index))
    (is (= (ascent/cell-marginal model (:D model)) (get-in lower [:decision :models #{} :predicted])))
    (is (= 36 (count estimate)))
    (is (= (assoc (vec (repeat 12 0)) index 1) (ascent/cell-marginal model estimate)))
    (is (= (get-in lower [:finish :step 1 :posterior])
           (mapv #(reduce + %) (partition 12 estimate))))
    (is (= 3 (count posterior)))
    (doseq [[unit {:keys [lo hi]}] (map vector (:actions model) posterior)]
      (is (<= lo (expected (get (:owners catalogue) (first unit))) hi)))
    (is (= [1 1 1] (get-in model [:E :weights])))
    (is (= expected (into {} (map by-owner) (prior-posterior model index))))
    (is (= {:kind :point :finish (conj start fourth)} (:message result)))
    (is (= [:passing-witness :medium] (get-in result [:checks :point-cell])))))

(def no-verdict
  (assoc fixture/return-receipt :hole-id "A9" :author "claude-67" :judge "plan"
         :job-id "invoke:fixture:1" :state "timeout"))

(deftest nine-and-no-change
  (doseq [[ids receipt expected kind] [[#{"A9"} fixture/passing (conj start ninth) :verdict]
                                       [#{"A9"} fixture/mismatch start :verdict]
                                       [#{"A9"} no-verdict start :no-verdict]
                                       [#{} fixture/return-receipt start :returned]]]
    (let [[catalogue _ _ lower :as inputs] (run-lower ids receipt)
          result (apply ascent/ascend inputs)]
      (is (= start (:sigma0 catalogue)))
      (is (= kind (get-in lower [:up :kind])))
      (is (= :ok (:status result)) (pr-str result))
      (is (= expected (:finish result)))
      (is (= {:kind :point :finish expected} (:message result))))))

(deftest support-and-point-refusals
  (let [[catalogue before after lower] (run-lower #{"A9"} fixture/mismatch)
        reason #(-> (ascent/ascend catalogue before after %) :reason)
        trial [:decision :trial]
        model (conj trial :model)
        mixed {[:passing-witness :high] 1/2 [:recorded-mismatch :high] 1/2}]
    (is (= :nonpositive-forecast (reason (assoc-in lower (into model [:B 0 0 11]) 0))))
    (is (= :no-positive-habit (reason (assoc-in lower (into model [:E :weights]) [0 0]))))
    (is (= :turn-zero-not-nothing
           (reason (assoc-in lower (into trial [:observations 0]) {:kind :said :value 0}))))
    (is (= :turn-zero-not-nothing
           (reason (assoc-in lower [:finish :rcv 0] {:kind :said :value 0}))))
    (is (= :non-point-estimate (reason (assoc lower :estimate mixed))))
    (is (= :non-point-estimate
           (reason (assoc-in lower [:finish :step 1 :stateEstimate]
                             (assoc (vec (repeat 24 0)) 2 1/2 18 1/2)))))
    (is (= :unchecked-cell (reason (assoc-in lower [:checked :index] 0))))
    (is (= :missing-after-bytes
           (:reason (ascent/ascend catalogue before (dissoc after :bytes) lower))))
    (is (= :after-reading-mismatch
           (:reason (ascent/ascend catalogue before (assoc after :bytes (fit/bytes-of "changed")) lower))))))

(deftest mismatch-uses-the-before-start
  (let [[catalogue before after lower] (run-lower #{"A9"} fixture/mismatch)
        text (String. ^bytes (:bytes after) "UTF-8")
        extra (after-text after (str/replace text "A9 — typed" "A9 — filled"))
        result (ascent/ascend catalogue before extra lower)]
    (is (= :finish-mismatch (:reason result)))
    (is (= start (:expected result)))
    (is (= (conj start ninth) (:held result)))))

(deftest cited-want-is-held-even-when-typed
  (let [[catalogue before after lower] (run-lower #{"A9"} fixture/mismatch)
        text (String. ^bytes (:bytes after) "UTF-8")
        cited (str/replace-first text #"if=\S+" (str "if=" (fit/span text "Ninth fact")))
        result (ascent/ascend catalogue before (after-text after cited) lower)]
    (is (= :finish-mismatch (:reason result)))
    (is (= (conj start ninth) (:held result)))))

(deftest messages-start-at-zero
  (let [[catalogue _ _ _ :as inputs] (run-lower #{"A9"} fixture/passing)
        first-message (apply ascent/ascend inputs)
        trial (plan/plan-trial (assoc catalogue :capacity 384 :settings settings/settings))
        refused {:status :refused :reason :finish-mismatch}]
    (is (= :ok (:status trial)))
    (is (= [] (ascent/next-finishes trial [])))
    (is (= [(conj start ninth)] (ascent/next-finishes trial [first-message])))
    (is (= refused (ascent/next-finishes trial [first-message refused])))
    (is (= :invalid-finish
           (:reason (ascent/next-finishes trial [{:status :ok :finish #{:unknown}
                                                  :message {:kind :point :finish #{:unknown}}}]))))))
