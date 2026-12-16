(ns futon2.aif.task-trial-test
  "R14 piece 2: the trial carrier :outer/trial (task-trial) and its round
  trip through the outer state."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-select-test :as ost]
            [futon2.aif.outer-state :as state]
            [futon2.aif.outer-state-test :as state-test]
            [futon2.aif.task-policy-free-energy :as policy-f]
            [futon2.aif.task-trial :as trial]))

(use-fixtures :each menu-fixture/with-fixture-constructor)

(def T outer-select/max-chain-depth)

;; A and E rates are explicit because select reads both learned models and
;; deliberately supplies no defaults.  Keeping the complete authority pin in
;; this fixture makes it fail when a future learned-model contract is added.
(def chain-makeup
  {:a-kappa 100 :a-seed 1 :eta-a 1 :omega-a 1
   :eta-e 1 :omega-e 9/10 :e-seed 1
   :cascades [{:id :start :patterns ["only-what-can-start-now"] :steps [:ready-gate]}
              {:id :discover :patterns ["find-out-before-building"]
               :steps [{:gate-status :undetermined}]}]})

(defn- chain-obs [rank-08 rank-10]
  {:focus "M-focus"
   :relation (fn [_ _] :associated)
   :field [{:target "T-10" :reach 1/2 :reach-source :default-reach}
           {:target "T-08" :reach 1/2 :reach-source :default-reach}]
   :facts {"T-08" {:status :ready :unblocks 0 :cone 0 :rank rank-08}
           "T-10" {:status :ready :unblocks 0 :cone 0 :rank rank-10}}})

(defn- select
  "The fixture menu's selection, with the enactment pin the runtime's
  selection carries (outer-select attaches it only when the construction
  has :enactment-modes; its digest is enactment-selection-sha)."
  [obs]
  (let [sel (-> (outer-select/select chain-makeup ost/base-state obs)
                ;; R14 piece 5d: production menu cascades always carry
                ;; :enactment-mode (outer_menu.clj refuses one without);
                ;; this fixture makeup has none, so give each row one.
                (update :cascades (fn [cs] (mapv #(assoc % :enactment-mode :implementation) cs))))]
    (cond-> sel
      (get-in sel [:selection :selected :target])
      (assoc :enactment {:mode :implementation :outer-cascade-id (:cascade-id sel)
                         :selection-sha (outer-select/enactment-selection-sha sel)}))))

(defn- open [sel] (trial/open-trial sel {:T T :run-id "run-click-1"}))

(defn- policy [tr id] (some #(when (= id (:id %)) %) (:policies tr)))

(defn- chain-picks [sel id]
  (get-in (some #(when (= id (:id %)) %) (:cascades sel)) [:chain :picks]))

(deftest an-opened-trial-has-t-epochs-for-every-policy-and-stopping
  (let [sel (select (chain-obs 1 3))
        tr (open sel)]
    (println :r14-p2-fixture {:T (:T tr) :policies (mapv (juxt :id :actions) (:policies tr))})
    (is (nil? (trial/trial-refusal tr T)))
    (is (= 3 T (:T tr)))
    (is (= 1 (:epoch tr)))
    (is (= trial/likelihood-contract (:likelihood-contract tr)))
    (is (= (:likelihood-a-counts sel) (:a-counts tr)))
    (is (= [] (:observed tr)))
    (is (every? #(= 3 (count (:actions %)) (count (:q %))) (:policies tr)))
    (is (= [:stop :stop :stop] (:actions (policy tr policy-f/stopping-id))))
    (testing "one policy per posterior candidate, in its order, with its click-1 terms"
      (is (= (mapv :id (get-in sel [:policy-posterior :candidates])) (mapv :id (:policies tr))))
      (doseq [p (:policies tr)
              :let [terms (get-in sel [:policy-posterior :terms (:id p)])]]
        (is (= (select-keys terms [:G :ln-E :pi :pi-0]) (select-keys p [:G :ln-E :pi :pi-0])))))
    (testing ":q is the entry's padded :ending-predictions"
      (doseq [p (:policies tr) :when (not= policy-f/stopping-id (:id p))]
        (is (= (:ending-predictions (some #(when (= (:id p) (:entry-id %)) %) (:benefit-entries sel)))
               (:q p))))
      (is (= (get-in sel [:abstention :prediction :trajectory :ending-predictions])
             (:q (policy tr policy-f/stopping-id)))))
    (testing "an entry with no pick is stopping itself, recorded beside the policies"
      (is (= (get-in sel [:policy-posterior :same-as-stopping]) (:same-as-stopping tr)))
      (is (= [:discover] (:same-as-stopping tr))))
    (is (= (select-keys (:policy-posterior sel) [:beta-prior :beta :beta-source :gamma])
           (:precision tr)))
    (is (= :trial-epoch-1-common (:f-source tr)))
    (is (string? (get-in sel [:enactment :selection-sha])))
    (is (= {:run-id "run-click-1"
            :selection-id (str "outer-selection/" (get-in sel [:enactment :selection-sha]))
            :selection-sha (get-in sel [:enactment :selection-sha])
            :chosen-task (get-in sel [:selection :selected :target])}
           (:opened-by tr)))))

(deftest stale-likelihood-trials-are-retired-without-rewriting-them
  (let [current (open (select (chain-obs 1 3)))
        legacy (dissoc current :likelihood-contract)
        state {:schema :wm/outer-state-v1
               :makeup/sha256 (apply str (repeat 64 "a"))
               :click-count 7
               :outer/trial legacy}
        result (state/retire-stale-trial state)
        receipt (:receipt result)]
    (is (= :retired (:status result)))
    (is (nil? (get-in result [:state :outer/trial])))
    (is (= legacy (:retired-trial receipt))
        "the obsolete trial is evidence, not bytes to coerce")
    (is (= :absent (:pinned-likelihood-contract receipt)))
    (is (= trial/likelihood-contract (:current-likelihood-contract receipt)))
    (is (= receipt (get-in result [:state :outer/retired-trials (:trial-id legacy)])))
    (is (= :current (:status (state/retire-stale-trial
                              (assoc state :outer/trial current)))))
    (is (= :trial-model-superseded-pending
           (:kind (try
                    (state/retire-stale-trial
                     (assoc state :pending {:run-id "still-running"}))
                    nil
                    (catch clojure.lang.ExceptionInfo e (ex-data e))))))))

(deftest actions-are-the-click-1-picks-not-the-chain-id
  ;; The same chain id names different picks when the field's order
  ;; changes between two calls; the trial keeps the picks of click 1.
  (let [sel-1 (select (chain-obs 1 3))
        sel-2 (select (chain-obs 3 1))
        picks-1 (chain-picks sel-1 :start--chain-2)
        picks-2 (chain-picks sel-2 :start--chain-2)
        tr (open sel-1)
        chain-policies (filter #(= :start--chain-2 (:cascade-id %)) (:policies tr))]
    (println :r14-p2-chain-picks {:click-1 picks-1 :later picks-2
                                  :trial (mapv :actions chain-policies)})
    (is (= 2 (count picks-1)))
    (is (not= picks-1 picks-2) "the chain id maps to different picks in the two calls")
    (is (seq chain-policies))
    (doseq [p chain-policies]
      (is (= (conj picks-1 :stop) (:actions p))))
    (is (every? (fn [p] (every? #(or (= :stop %) (string? %)) (:actions p))) (:policies tr)))))

(deftest an-abstained-click-opens-no-trial
  (is (nil? (trial/open-trial {:outcome {:status :abstained :case :eq11-tie} :selection nil}
                              {:T T :run-id "r"}))))

(deftest every-malformed-trial-kind-is-refused
  (let [tr (open (select (chain-obs 1 3)))
        pid (:id (first (:policies tr)))
        upd (fn [f] (update tr :policies (fn [ps] (mapv #(if (= pid (:id %)) (f %) %) ps))))
        kind (fn [t & [expected]] (:kind (trial/trial-refusal t expected)))]
    (is (nil? (kind tr)))
    (is (= :trial-schema (kind (assoc tr :schema :other))))
    (is (= :trial-length-invalid (kind (assoc tr :T 0))))
    (is (= :trial-length-mismatch (kind tr 2)))
    (is (= :trial-actions-length (kind (upd #(update % :actions pop)))))
    (is (= :trial-q-length (kind (upd #(update % :q conj {:stop-the-line 1})))))
    (is (= :trial-unknown-action (kind (upd #(assoc-in % [:actions 1] :start--chain-2)))))
    (is (= :trial-action-after-stop (kind (upd #(assoc % :actions [:stop "T-08" :stop])))))
    (is (= :trial-q-not-a-map (kind (upd #(assoc-in % [:q 0] 1)))))
    (is (= :trial-g-absent (kind (upd #(dissoc % :G)))))
    (is (= :trial-pin-missing (kind (assoc-in tr [:opened-by :selection-sha] nil))))
    (is (= :trial-pin-missing (kind (dissoc tr :opened-by))))
    (is (= :trial-epoch-invalid (kind (assoc tr :epoch 4))))
    (is (= :trial-observed-not-a-vector (kind (assoc tr :observed nil))))
    (is (= :trial-policy-id-collision
           (kind (update tr :policies #(conj % (first %))))))
    (is (= :trial-stopping-absent
           (kind (update tr :policies (fn [ps] (filterv #(not= policy-f/stopping-id (:id %)) ps))))))
    (testing "open-trial refuses a selection with no pin or no posterior"
      (let [sel (select (chain-obs 1 3))]
        (let [refused (try (open (dissoc sel :enactment)) nil
                           (catch clojure.lang.ExceptionInfo e (ex-data e)))]
          (is (= :trial-pin-missing (:kind refused)))
          (is (= "run-click-1" (get-in refused [:opened-by :run-id]))
              "the refusal carries the trial's :opened-by")
          (is (nil? (get-in refused [:opened-by :selection-id]))
              "D8: no enactment sha, no id (never \"outer-selection/\" + nil)"))
        (is (= :trial-policy-posterior-absent
               (:kind (try (open (dissoc sel :policy-posterior)) nil
                           (catch clojure.lang.ExceptionInfo e (ex-data e))))))))))

(deftest the-trial-round-trips-through-the-outer-state
  (let [dir (state-test/temp-dir)
        makeup (state/load-makeup (state-test/write-edn! (io/file dir "makeup.edn")
                                                         state-test/valid-makeup))
        path (io/file dir "state.edn")
        tr (open (select (chain-obs 1 3)))
        s (assoc (state/init-state makeup) :outer/trial tr)]
    (state/write-state! path s)
    (let [back (state/read-state makeup path)]
      (is (= tr (:outer/trial back)))
      (is (= (assoc s :source :durable) back)))
    (testing "the state refuses a malformed trial on write"
      (is (= :invalid-state
             (:kind (try (state/write-state! path (assoc-in s [:outer/trial :T] 2)) nil
                         (catch clojure.lang.ExceptionInfo e (ex-data e)))))))
    (testing "and on read"
      (spit path (pr-str (assoc-in s [:outer/trial :policies 0 :actions] [])))
      (is (= :invalid-state
             (:kind (try (state/read-state makeup path) nil
                         (catch clojure.lang.ExceptionInfo e (ex-data e)))))))))

;;; R14 piece 5d: the click-1 pins and the :choices vector

(deftest an-opened-trial-pins-each-policys-row-and-click-1s-choice
  (let [sel (select (chain-obs 1 3))
        tr (open sel)
        pp (:policy-posterior sel)
        cascade (fn [id] (some #(when (= id (:id %)) %) (:cascades sel)))]
    (doseq [p (:policies tr) :when (not= policy-f/stopping-id (:id p))
            :let [c (cascade (:cascade-id p))]]
      (testing (str (:id p) ": the row, its mode and its scoring entry")
        (is (= (select-keys c trial/pinned-row-keys) (:row p)))
        (is (= (:digest c) (get-in p [:row :digest])))
        (is (= :implementation (:enactment-mode p)))
        (is (= (trial/scoring-entry c) (:scoring-entry p)))
        (is (= (first (:actions p)) (get-in p [:scoring-entry :pick])))))
    (is (not-any? #(contains? % :row) (filter #(= policy-f/stopping-id (:id %)) (:policies tr)))
        "stopping enacts nothing, so it pins no row")
    (is (= [{:epoch 1 :beta (:beta pp) :gamma (:gamma pp) :masses (:masses pp)
             :action (get-in pp [:action :task])
             :G-at-t (into {} (map (fn [p] [(:id p) (get-in pp [:terms (:id p) :G])])) (:policies tr))}]
           (:choices tr)))))

(deftest every-malformed-choice-or-pin-is-refused
  (let [tr (open (select (chain-obs 1 3)))
        c0 (first (:choices tr))
        pid (:id (first (:policies tr)))
        kind (fn [t] (:kind (trial/trial-refusal t)))
        with-choice (fn [f] (assoc tr :choices [(f c0)]))
        upd (fn [f] (update tr :policies (fn [ps] (mapv #(if (= pid (:id %)) (f %) %) ps))))]
    (is (nil? (kind tr)))
    (is (nil? (kind (assoc tr :choices []))) "no choice yet is a valid trial (choose-at-epoch refuses it)")
    (is (= :trial-choices-not-a-vector (kind (dissoc tr :choices))))
    (is (= :trial-choices-ahead-of-epoch (kind (assoc tr :choices [c0 (assoc c0 :epoch 2)]))))
    (is (= :trial-choice-not-a-map (kind (assoc tr :choices [[:beta 1.0]]))))
    (is (= :trial-choice-epoch (kind (with-choice #(assoc % :epoch 2)))))
    (is (= :trial-choice-beta (kind (with-choice #(assoc % :beta 0)))))
    (is (= :trial-choice-beta (kind (with-choice #(dissoc % :beta)))))
    (is (= :trial-choice-gamma (kind (with-choice #(assoc % :gamma (* 2 (:gamma %)))))))
    (is (= :trial-choice-masses (kind (with-choice #(update % :masses assoc :stop 2)))))
    (is (= :trial-choice-masses (kind (with-choice #(assoc % :masses {"T-08" 1/2})))))
    (is (= :trial-choice-masses (kind (with-choice #(assoc % :masses {:start--chain-2 1})))))
    (is (= :trial-choice-action (kind (with-choice #(assoc % :action "T-not-in-masses")))))
    (is (= :trial-choice-action (kind (with-choice #(dissoc % :action)))))
    (is (= :trial-choice-g-at-t (kind (with-choice #(update % :G-at-t dissoc pid)))))
    (is (= :trial-choice-g-at-t (kind (with-choice #(assoc-in % [:G-at-t pid] :infinite)))))
    (testing "the per-policy pin"
      (is (= :trial-row-pin-missing (kind (upd #(dissoc % :row)))))
      (is (= :trial-row-pin-missing (kind (upd #(update % :row dissoc :digest)))))
      (is (= :trial-row-pin-mismatch (kind (upd #(assoc-in % [:row :id] :other)))))
      (is (= :trial-enactment-mode-invalid (kind (upd #(dissoc % :enactment-mode)))))
      (is (= :trial-enactment-mode-invalid (kind (upd #(assoc % :enactment-mode :discovery)))))
      (is (= :trial-scoring-entry-invalid (kind (upd #(assoc-in % [:scoring-entry :pick] "T-other"))))))))
