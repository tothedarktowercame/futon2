(ns futon2.aif.wm.plan-turn-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.generic.rollout-record :as rollout]
            [futon2.aif.generic.trial :as engine]
            [futon2.aif.wm.lifecycle-hole-enaction :as enaction]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as receipts]
            [futon2.aif.wm.lifecycle-hole-lines :as lines]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.lifecycle-write-back :as write]
            [futon2.aif.wm.lifecycle-write-back-test :as copies]
            [futon2.aif.wm.plan-ascent :as ascent]
            [futon2.aif.wm.plan-ascent-test :as fixture]
            [futon2.aif.wm.plan-prediction :as prediction]
            [futon2.aif.wm.plan-trial :as plan]
            [futon2.aif.wm.plan-trial-test :as scores]
            [futon2.aif.wm.plan-turn :as turn])
  (:import [java.nio.charset StandardCharsets]
           [java.nio.file Files]
           [java.util Arrays]))

;; Each scratch repository has its own pin. Repeated identical upper
;; model, record and evidence inputs share only the pure assembly result.
(use-fixtures :once
  (fn [run]
    (with-redefs [rollout/assemble-step (memoize rollout/assemble-step)]
      (run))))

(defn bytes-of [path]
  (Files/readAllBytes (.toPath (io/file path))))

(defn head [repo]
  (str/trim (copies/git repo "rev-parse" "HEAD")))

(defn inputs [path receipt]
  {:path path :above "plan" :receipt receipt :record-text copies/stamped
   :at "2026-12-29T16:31Z"})

(defn- with-owner-trial [owner text plan-settings f]
  (copies/with-repo text
    (fn [path]
      (let [repo (.getParent (io/file path))
            table (assoc (enaction/snapshot path) :commit (head repo))
            catalogue (fixture/catalogue table text)
            kept (plan/plan-trial (assoc catalogue :capacity 384 :settings plan-settings
                                         :finishes []))]
        (is (= :ok (:status kept)))
        (is (= [owner] (vec (vals (:owners catalogue)))))
        (f repo path table catalogue kept)))))

(defn with-trial [belief f]
  (with-owner-trial "A9" (str/replace (fixture/mission #{"A9"}) "Belief: 1/4" (str "Belief: " belief))
                    settings/settings f))

(defn check-readouts [before result]
  (let [advanced (:trial result)
        after (:belief-after result)]
    (is (= before (:belief-before result)))
    (is (= (plan/plan-belief advanced) after))
    (doseq [[policy bounds] (map vector (:menu advanced)
                                 (get-in advanced [:posterior-enclosure :posterior]))]
      (is (identical? bounds (get-in after [:posterior policy]))))))

(defn first-turn [repo path table catalogue kept]
  (let [original (bytes-of path)
        commit (head repo)
        before (plan/plan-belief kept)
        down (prediction/turn-hand-down catalogue table kept 0 settings/settings)
        result (turn/joined-turn kept catalogue table (inputs path receipts/return-receipt))
        trial (:trial result)]
    (is (= {#{} 1 #{(first (:order catalogue))} 0} (:handed down)))
    (is (= :ok (:status result)))
    (check-readouts before result)
    (is (nil? (:posterior before)))
    (is (= (:beliefs before) (get-in result [:belief-after :beliefs])))
    (doseq [belief (vals (:beliefs before))]
      (is (= [1/2 1/2] (vec (vals belief))))
      (is (= #{(:sigma0 catalogue)} (set (map :finish (keys belief))))))
    (is (= {:status :stopped-at-zero :written nil} (:lower result)))
    (is (= (:sigma0 catalogue) (:finish result)))
    (is (= [(:sigma0 catalogue)] (:finishes trial)))
    (is (= 1 (:t trial)))
    (is (= (:pin catalogue) (:pin result)))
    (is (= commit (head repo)))
    (is (Arrays/equals original (bytes-of path)))
    (is (= [:fit] (mapv :kind (lines/read-lines table (slurp path)))))
    trial))

(defn bound-sign [x]
  ;; The two allowed policies have equal habits and F = 0. Adding the
  ;; square gains log 2 from the second rollout's two possible starts
  ;; and half log 3 from the one visible wanted fact (factWeight).
  ;; Thus the mass is 2√3/(1+2√3), the root of 11x²-24x+12 in [0,1].
  (+ (* 11 x x) (* -24 x) 12))

(defn check-hand-down [catalogue table trial]
  (let [id (first (:order catalogue))
        index (.indexOf (:menu trial) [[:add-square id] [:hand-over]])
        {:keys [lo hi]} (get-in trial [:posterior-enclosure :posterior index])
        down (prediction/turn-hand-down catalogue table trial 1 settings/settings)
        weight (get (:handed down) #{id})]
    (is (= :ok (:status down)))
    (is (= 1 (get (:handed down) #{})))
    (is (pos? weight))
    (is (<= 0 lo weight hi 1))
    (is (<= (bound-sign hi) 0 (bound-sign lo)))))

(defn check-commit [repo path lower]
  (let [commit (get-in lower [:commit :commit])
        bytes (get-in lower [:write :bytes])
        blob (copies/git repo "show" (str commit ":apparatus.md"))]
    (is (= :ok (get-in lower [:commit :status])))
    (is (Arrays/equals bytes (.getBytes blob StandardCharsets/UTF_8)))
    (is (= "apparatus.md" (str/trim (copies/git repo "diff-tree" "--no-commit-id" "--name-only"
                                                "-r" commit))))
    (is (= "" (copies/git repo "status" "--porcelain")))
    (is (= (:reading (:after lower)) (get-in lower [:write :table :reading])))
    (is (= (str path) (get-in lower [:after :reading :path])))))

(defn finish-mass [belief]
  (reduce-kv (fn [mass state weight] (update mass (:finish state) (fnil + 0) weight))
             {} belief))

(defn check-turn [repo path catalogue kept before result kind finish]
  (let [{:keys [trial lower pin]} result
        entries (lines/read-lines (enaction/snapshot path) (slurp path))]
    (is (= :ok (:status result)) (pr-str (select-keys result [:reason :status])))
    (is (= finish (:finish result)))
    (check-readouts before result)
    (let [start (:sigma0 catalogue)
          filled (conj start fixture/ninth)
          add [:add-square (first (:order catalogue))]
          adding [add [:hand-over]]
          handing [[:hand-over] [:hand-over]]
          beliefs (get-in result [:belief-after :beliefs])]
      ;; SituatedBuildJoin.softLikelihood_softEndKernel_point. The add move
      ;; predicts both finishes equally. The message weights them 1 and 1/10.
      ;; Hand-over predicts only the start, even after a passing receipt.
      (is (= {finish 10/11 (if (= start finish) filled start) 1/11}
             (finish-mass (beliefs adding))))
      (is (= {start 1} (finish-mass (beliefs handing))))
      (is (= #{1/22 5/11} (set (vals (beliefs adding)))))
      (is (= #{1/2} (set (vals (beliefs handing)))))
      (is (= #{start} (set (map :start (keys (beliefs adding)))))))
    (is (= [(:sigma0 catalogue) finish] (:finishes trial)))
    (is (= 2 (:t trial)))
    (is (identical? (get-in kept [:record :step 0]) (get-in trial [:record :step 0])))
    (is (identical? (:model kept) (:model trial)))
    (is (= [:fit kind] (mapv :kind entries)))
    (is (= (if (= finish (:sigma0 catalogue)) :typed :filled)
           (get-in lower [:after :holes 1 :typing :kind])))
    (is (= (if (= finish (:sigma0 catalogue)) 0 1)
           (count (re-seq #"(?m)^Record:" (slurp path)))))
    (is (= (head repo) (:commit pin)))
    (is (= pin (:pin trial)))
    (is (= (:owners catalogue) (:owners pin)))
    (is (= (:reading pin) (:reading (write/committed-reading repo path))))
    (is (= (get-in pin [:reading :content-sha256]) (:sha256 pin)))
    (is (Arrays/equals (bytes-of path) (get-in lower [:write :bytes])))
    (check-commit repo path lower)))

(deftest k60-closed-scores
  ;; ClosedTrialScores.same on the K60 catalogue and its pinned start.
  (with-trial "1/4"
    (fn [_ _ _ catalogue kept]
      (let [args (assoc catalogue :capacity 384 :settings settings/settings)
            full (scores/full-trial args)
            reduced (assoc kept :finishes [(:sigma0 catalogue)])]
        (scores/compare-steps (:state (plan/score-step full))
                              (:state (plan/score-step reduced)))))))

(deftest zero-writes-nothing
  (with-trial 1/4 first-turn))

;; Under LifecycleHoleStartRisk.values and the handed mass 2√3/(1+2√3),
;; the 1/4 fixture now returns. Its risk advantage over return is about
;; 0.233, less than the habit penalty log(1 + 1/(2√3)). At 1/2 the
;; advantage is about 0.788. Use 1/2 for the steps that need an attempt.
(deftest zero-and-pass
  (with-trial 1/2
    (fn [repo path table catalogue kept]
      (let [trial (first-turn repo path table catalogue kept)
            before (plan/plan-belief trial)
            _ (check-hand-down catalogue table trial)
            result (turn/joined-turn trial catalogue table (inputs path receipts/passing))]
        (check-turn repo path catalogue trial before result :observation (conj fixture/start fixture/ninth))
        (is (= :passing-witness (get-in result [:lower :up :value])))
        (is (= 9/10 (get-in result [:lower :claim :posterior])))))))

(deftest later-no-change
  (doseq [[belief receipt kind up] [[1/2 receipts/mismatch :observation :verdict]
                                    [1/2 fixture/no-verdict :no-verdict :no-verdict]
                                    [1/4 receipts/return-receipt :return :returned]
                                    [1/100 receipts/return-receipt :return :returned]]]
    (with-trial belief
      (fn [repo path table catalogue kept]
        (let [trial (first-turn repo path table catalogue kept)
              before (plan/plan-belief trial)
              result (turn/joined-turn trial catalogue table (inputs path receipt))]
          (check-turn repo path catalogue trial before result kind fixture/start)
          (is (= up (get-in result [:lower :up :kind])))
          (when (= kind :no-verdict)
            (is (seq (get-in result [:lower :counts])))))))))

(deftest pin-mismatch-before-write
  (with-trial 1/2
    (fn [repo path table catalogue kept]
      (let [before (bytes-of path)
            commit (head repo)
            stale (assoc-in kept [:pin :sha256] "wrong")
            result (turn/joined-turn stale catalogue table (inputs path receipts/passing))]
        (is (= [:refused :plan-pin-mismatch] ((juxt :status :reason) result)))
        (is (= commit (head repo)))
        (is (Arrays/equals before (bytes-of path)))))))

(defn add-foreign-fit! [repo path table]
  ;; A separate writer appends a negative judgment to A1, using the
  ;; original cited spans and a pattern committed in a scratch library.
  ;; A1 precedes A9, so both writes use the fixture's minute.
  (copies/with-repo "Scratch pattern"
    (fn [pattern]
      (let [library (.getParent (io/file pattern))
            pinned (write/committed-reading library pattern)
            first-fit (first (lines/read-lines table (slurp path)))
            record (-> (:fields first-fit)
                       (assoc :hole-id "A1"
                              :pin (select-keys (write/committed-reading repo path) [:commit])
                              :pattern {:path "apparatus.md" :commit (:commit pinned)
                                        :content-sha256 (get-in pinned [:reading :content-sha256])})
                       (assoc-in [:pin :content-sha256]
                                 (get-in table [:reading :content-sha256]))
                       (assoc-in [:result :answer] :no))]
        (is (= :ok (get-in (write/write-fit! repo path record library) [:commit :status])))))))

(defn intervening-commit [change]
  (with-trial 1/2
    (fn [repo path table catalogue kept]
      (let [trial (first-turn repo path table catalogue kept)
            continue enaction/continue-chain!
            result (with-redefs [enaction/continue-chain!
                                 (fn [& args]
                                   (let [lower (apply continue args)]
                                     (is (= :ok (get-in lower [:commit :status])))
                                     (change repo path (:after lower))
                                     lower))]
                     (turn/joined-turn trial catalogue table (inputs path receipts/mismatch)))]
        (check-commit repo path (:lower result))
        (is (not= (head repo) (get-in result [:lower :commit :commit])))
        (is (str/includes? (slurp path) (get-in result [:lower :write :line])))
        result))))

(deftest foreign-commit-ends-trial
  (let [result (intervening-commit add-foreign-fit!)]
    (is (= [:ended :plan-pin-foreign-change] ((juxt :status :reason) result)))
    (is (= (:write result) (get-in result [:lower :write])))
    (is (= (:commit result) (get-in result [:lower :commit])))))

(deftest empty-commit-advances-pin
  (let [latest (atom nil)
        result (intervening-commit
                (fn [repo _ _]
                  (copies/git repo "commit" "--allow-empty" "-qm" "Same mission bytes")
                  (reset! latest (head repo))))]
    (is (= :ok (:status result)))
    (is (= @latest (get-in result [:pin :commit])))
    (is (= (:pin result) (get-in result [:trial :pin])))
    (is (= (plan/plan-belief (:trial result)) (:belief-after result)))
    (is (= 1 (get-in result [:belief-before :t])))
    (is (= fixture/start (:finish result)))))

(deftest refusal-after-write-keeps-commit
  (with-trial 1/2
    (fn [repo path table catalogue kept]
      (let [trial (first-turn repo path table catalogue kept)
            ascend ascent/ascend
            result (with-redefs [ascent/ascend
                                 (fn [cat before after lower]
                                   (let [text (String. ^bytes (:bytes after) StandardCharsets/UTF_8)
                                         extra (fixture/after-text after
                                                                  (str/replace text "A9 — typed" "A9 — filled"))]
                                     (ascend cat before extra lower)))]
                     (turn/joined-turn trial catalogue table (inputs path receipts/mismatch)))]
        (is (= [:ended :finish-mismatch] ((juxt :status :reason) result)))
        (is (= (:write result) (get-in result [:lower :write])))
        (is (= (:commit result) (get-in result [:lower :commit])))
        (is (= (head repo) (get-in result [:commit :commit])))
        (is (Arrays/equals (bytes-of path) (get-in result [:write :bytes])))
        (check-commit repo path (:lower result))))))


(defn- check-plan-certificate [result stop]
  ;; RationalCheckTrial.lean:528 checkRun_sound and RationalFirstStateStop.lean:58–63
  ;; checkFirstRun_sound. The direct plan certifies a run with QFirstStop.
  (let [{:keys [trial record verdict certificate]} result]
    (is (= :ok (:status result)))
    (is (= :stopped-by-test (:phase trial)))
    (is (= stop (:stop trial) (:stop record)))
    (is (= :valid (:run verdict)))
    (is (= :model-not-from-counts (get-in verdict [:counts :reason])))
    (is (= "RunValid at 3δ with FirstStop, soft receipts checked at δ/12" (:reads-as verdict)))
    (is (= "DarkTower.AIF.QTrialRecord.checkFirstRun_sound" (:soundness verdict)))
    (is (= (select-keys verdict [:reads-as :soundness]) certificate))
    (is (and (map? record)
             (= verdict (engine/check-record record (engine/intended-settings trial)))))))

(deftest return-only-stop-is-certified
  (let [text (fixture/mission #{})]
    (copies/with-repo text
      (fn [path]
        (let [repo (.getParent (io/file path))
              table (assoc (enaction/snapshot path) :commit (head repo))
              catalogue (fixture/catalogue table text)
              kept (plan/plan-trial (assoc catalogue :capacity 384 :settings settings/settings
                                           :finishes []))
              commit (head repo)
              result (turn/joined-turn kept catalogue table (inputs path receipts/return-receipt))]
          (is (= :stopped-at-zero (get-in result [:lower :status])))
          (is (= commit (head repo)))
          (is (= text (slurp path)))
          (check-plan-certificate result 0))))))

(defn- separating-trial [kept fact]
  ;; Synthetic control on the K60 support. The second finish distinguishes
  ;; the initial hidden bit. Uniform K47 readers leave it at 1/2 on both turns.
  (let [{:keys [states actions D B] :as model} (:model kept)
        move (.indexOf actions [:add-square (first (keys (:hidden (first states))))])
        sources (keep-indexed (fn [i mass] (when (pos? mass) i)) D)
        row (fn [i finish]
              (let [p (get-in B [move i])
                    dest (first (keep-indexed (fn [j mass]
                                               (when (and (pos? mass) (= finish (:finish (states j))))
                                                 j)) p))]
                (assoc (vec (repeat (count p) 0)) dest 1)))
        [a b] sources
        changed (-> model
                    (assoc-in [:B move a] (row a fixture/start))
                    (assoc-in [:B move b] (row b (conj fixture/start fact))))]
    (assoc kept :model changed)))

(deftest enacted-stop-is-certified
  (with-trial 1/2
    (fn [repo path table catalogue kept]
      (let [trial (first-turn repo path table catalogue (separating-trial kept fixture/ninth))
            result (turn/joined-turn trial catalogue table (inputs path receipts/passing))]
        (is (= :active (:phase trial)))
        (check-commit repo path (:lower result))
        (check-plan-certificate result 1)))))

(deftest invalid-plan-run-keeps-write-but-withholds-learning
  ;; The A4 fixture's first-state minimum crosses 1/4 on the second turn.
  (with-owner-trial "A4" (fixture/mission #{"A4"})
    (assoc-in settings/settings [:plan :stop-bound] 1/4)
    (fn [repo path table catalogue kept]
      (let [trial (first-turn repo path table catalogue (separating-trial kept fixture/fourth))
            before (update-keys (:columns (choice/replay table catalogue)) first)
            prefix (:finishes trial)
            finish engine/finish
            receipt (assoc receipts/passing :hole-id "A4")
            result (with-redefs [engine/finish
                                 (fn [state]
                                   (let [finished (finish state)]
                                     (if (= :first-state-uncertainty (get-in state [:stop-test :statistic]))
                                       (let [record (assoc-in (:record finished) [:testValue 0] 0)]
                                         (assoc finished :record record :verdict (engine/check-record record)))
                                       finished)))]
                     (turn/joined-turn trial catalogue table (inputs path receipt)))
            lower (:lower result)
            replay (choice/replay (enaction/snapshot path) catalogue)]
        (is (= [:ended :run-invalid] ((juxt :status :reason) result)))
        (is (= :invalid (get-in result [:verdict :run])))
        (is (and (map? (:record result))
                 (= (:verdict result) (engine/check-record (:record result)))))
        (is (some #(= :test_value (:part %)) (get-in result [:verdict :errors])))
        (is (= [:carry :continuation :plan-up] (:withheld result)))
        (is (= [:write :commit :lower-counts :lower-claim :lower-up :lower-certificate]
               (:kept result)))
        ;; A direct plan has no learned counts or separate carry. Its
        ;; input prefix stays at turn zero and no new plan state escapes.
        (is (nil? (:counts-source trial)))
        (is (= (:counts-source trial) (:counts-source result)))
        (is (= (select-keys trial [:carry]) (select-keys result [:carry])))
        (is (= [(:sigma0 catalogue)] prefix (:finishes trial)))
        (is (empty? (select-keys result [:trial :certificate :finish :belief-after :up])))
        (is (= :valid (get-in lower [:verdict :run])))
        (is (= (:verdict lower)
               (assoc (engine/check-record (:finish lower)) :settings-source :supplied)))
        (is (= "DarkTower.AIF.QTrialRecord.checkRun_sound" (get-in lower [:certificate :soundness])))
        (is (= {:kind :verdict :hole-id "A4" :value :passing-witness} (:up lower)))
        (is (= {:status :ok :prior 3/4 :posterior 27/28 :hole-id "A4"} (:claim lower)))
        (is (= :ok (:status replay)))
        (is (= 1 (get-in replay [:per-unit #{"A4"}])))
        (is (= 23/2 (reduce + (get before "A4"))))
        (is (= 25/2 (reduce + (get-in lower [:counts "A4"]))
               (reduce + (get-in replay [:columns #{"A4"}]))))
        (is (= (:counts lower) (update-keys (:columns replay) first)))
        (is (= (:write lower) (:write result)))
        (is (= (:commit lower) (:commit result)))
        (is (= (head repo) (get-in result [:commit :commit])))
        (check-commit repo path lower)))))
