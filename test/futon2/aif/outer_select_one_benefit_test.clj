(ns futon2.aif.outer-select-one-benefit-test
  "PC-C2b (Joe, 2026-12-04: \"focus on one benefit at a time\"): a pick is
  scored against ONE named benefit of the entry's first pick; co-benefits
  are recorded, not scored. Fixtures mirror outer-select-test's small-menu
  style with the fixture constructor's \"test\" pattern interpretation."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.outer-state :as outer-state]
            [futon2.aif.selection-canonical-g :as selection-g]
            [futon2.aif.selection-shared-prediction :as shared-prediction]))

(clojure.test/use-fixtures :each menu-fixture/with-fixture-constructor)

(def base-state
  {:c {:focused 55 :related 35 :unrelated 5 :stop-the-line 5
       :not-yet-evaluated 0}
   :state-counts {:ready {:doable 3 :blocked 1}
                  :not-ready {:doable 1 :blocked 3}
                  :undetermined {:doable 1 :blocked 1}}
   :gain-counts {:none 1 :one 2 :several 3}})

(defn base-observation
  ([] (base-observation ["M-ready" "M-unknown"]))
  ([targets]
   {:focus "M-focus"
    :relation (fn [_ target] (if (= target "M-ready") :focus :associated))
    :field (mapv (fn [t] {:target t :reach 1/2 :reach-source :default-reach}) targets)
    :facts {"M-ready" {:status :ready :unblocks 1 :cone 2}
            "M-p2" {:status :ready :unblocks 1 :cone 1}
            "M-p3" {:status :ready :unblocks 0 :cone 0}
            "M-unknown" {:status :undetermined :unblocks 0 :cone 1}}}))

;; :eta-e :omega-e :e-seed: select reads the learned E from them since
;; E-kimi-task-587 (5bd42d917); there is no default rate.
(def one-makeup
  {:eta-e 1 :omega-e 9/10 :e-seed 1
   :cascades [{:id :one :patterns ["test"] :steps [:ready-gate]}]})

(defn linked-stub
  "item-r1-shaped results per pick: {pick {:benefits .. :below combined ..}}.
  :by-benefit is built from per-benefit figures."
  [results]
  (fn [pick]
    (or (get results pick) {:status :unlinked})))

(defn r
  "A linked item-r1 result: PICK names the pick in the fixture (unused --
  the stub is per-pick already); BELOW is either the combined figure or a
  {benefit figure} map, from which :below is the product complement and
  :by-benefit is built in :benefits order."
  [_pick below benefits]
  {:status :linked
   :benefits (vec benefits)
   :below (if (map? below)
            (- 1 (reduce * (map (fn [b] (- 1 (get below b))) benefits)))
            below)
   :by-benefit (mapv (fn [b] {:benefit b :below (get below b)}) benefits)
   :log-hash "h" :calibration #{:joe}})

(deftest one-entry-per-benefit-of-the-first-pick
  (testing "(a) B1 0.9 and B2 0.2: two entries, different G, neither the
  combined figure's G, and the chosen entry names its benefit"
    (binding [outer-select/*r1-of*
              (linked-stub {"M-ready" (r "M-ready" {"B1" 9/10 "B2" 2/10} ["B1" "B2"])})]
      (let [result (outer-select/select one-makeup base-state (base-observation))
            classes (:classes result)
            entries (:benefit-entries result)]
        (is (= 2 (count entries))
            "one scored entry per linked benefit of the first pick")
        (is (= #{"B1" "B2"} (set (map :benefit entries))))
        (is (= 1 (count (:cascades result)))
            "the record grain stays the cascade")
        (is (= 2 (count classes)) "different figures, different beliefs")
        (is (not= (get-in classes [0 :G]) (get-in classes [1 :G])))
        (is (contains? #{"B1" "B2"} (:benefit result))
            "the chosen entry names its benefit")
        (is (= (:benefit result) (get-in result [:selection :benefit])))))))

(deftest two-benefits-never-score-the-combined-figure
  (testing "(a, second half) neither entry's G equals the combined figure's:
  the combined :below is 1 - (1/10)(8/10) = 23/25; a single-benefit entry
  at 23/25 pins what the combined reading would score"
    (let [combined-below 23/25
          combined (binding [outer-select/*r1-of*
                             (linked-stub {"M-ready" (r "M-ready" {"B1" combined-below}
                                                        ["B1"])})]
                     (outer-select/select one-makeup base-state (base-observation)))
          split (binding [outer-select/*r1-of*
                          (linked-stub {"M-ready" (r "M-ready" {"B1" 9/10 "B2" 2/10}
                                                     ["B1" "B2"])})]
                  (outer-select/select one-makeup base-state (base-observation)))
          combined-g (first (:cascade-scores combined))]
      (is (every? #(not= combined-g %) (mapv :G (:classes split)))
          "no split entry scores the combined figure's G"))))

(deftest single-benefit-entry-keeps-the-pre-change-g
  (testing "(b) one benefit: one entry, and its G equals the G this fixture
  gave before the change (pinned from main, 90565e0fd, 2026-12-05;
  re-derived for H1+H2 on 2026-12-10, see the comments below)"
    (binding [outer-select/*r1-of*
              (linked-stub {"M-ready" (r "M-ready" {"B1" 1/3} ["B1"])})]
      (let [result (outer-select/select one-makeup base-state (base-observation))]
        (is (= 1 (count (:benefit-entries result))))
        (is (= [:one] (mapv :entry-id (:benefit-entries result)))
            "a single benefit keeps the menu id as the entry id")
        ;; Re-pinned for H1+H2 (e7cee6e29, 7bf98c71f, 8a291438c); the
        ;; pre-change value was 1.2793952047605637 = -ln(13/60) - 1/4 (one
        ;; epoch, C over 100, novelty 1/4). Now:
        ;; - C over 115 scales each class by 20/23, so the epoch's chance is
        ;;   13/60 * 20/23 = 13/69 and its want term is ln(69/13) = 1.66916;
        ;; - epochs 2 and 3 hold the pick (same q, ambiguity 0) and earn no
        ;;   novelty again;
        ;; - click-1 G is the epoch sum: 3 ln(69/13) - 1/4 = 4.75747.
        ;; Q9 build 3: q {focused 1/3 unrelated 2/3} against the seeds'
        ;; joint (focused 12/61, unrelated 4/61; completion is certain, so
        ;; the per-modality product is the joint): chance 20/183, G
        ;; 3 ln(183/20) - 1/4 = 6.39126 (was 3 ln(69/13) - 1/4 = 4.75747).
        (is (= 6.39126163786229 (first (:cascade-scores result))))
        (is (< (Math/abs (- (first (:cascade-scores result))
                            (- (* 3 (Math/log 183/20)) 1/4)))
               1e-12))
        ;; Stopping: each epoch emits :ending/not-yet-evaluated at C 3/23, so
        ;; each epoch's G is ln(23/3) and the sum is 3 ln(23/3) = 6.11065
        ;; (was ln 20 = 2.99573, one epoch at :stop-the-line 1/20).
        ;; The printed epoch sum is one ulp from (* 3 (Math/log 23/3)); the
        ;; print pins the summation, the close? pins the formula.
        ;; Q9 build 3: each null epoch pays -ln(11/61) - ln(1/2), so the
        ;; sum is 3 ln(122/11) = 7.21838 (was 3 ln(23/3) = 6.11065).
        (is (= 7.218377315804658 (get-in result [:abstention :G])))
        (is (< (Math/abs (- (get-in result [:abstention :G]) (* 3 (Math/log 122/11))))
               1e-12)
            "stopping's epoch sum is 3 ln(122/11)")))))

(deftest chain-reads-every-pick-against-the-named-benefit
  (testing "(c) chain [p1 (B1), p2 (B1 and B2), p3 (B3 only)] focused on B1:
  p2 answers at B1's own figure, p3 answers unlinked (a co-benefit pick
  does not count toward B1); the focused r1-of is pinned directly"
    (let [p2 (r "M-p2" {"B1" 1/2 "B2" 4/5} ["B1" "B2"])
          p3 (r "M-p3" {"B3" 1/4} ["B3"])
          focused (#'outer-select/r1-of-one-benefit
                   (linked-stub {"M-p2" p2 "M-p3" p3}) "B1")]
      (is (= {:status :linked :benefits ["B1"] :below 1/2
              :co-benefits ["B2"] :log-hash "h" :calibration #{:joe}}
             (select-keys (focused "M-p2")
                          [:status :benefits :below :co-benefits :log-hash :calibration])))
      (is (= :unlinked (:status (focused "M-p3"))))
      (is (= ["B3"] (:linked-to-other-benefits (focused "M-p3")))))
    (testing "exactly one entry when the first pick has one benefit"
      (binding [outer-select/*r1-of*
                (linked-stub {"M-ready" (r "M-ready" {"B1" 1/3} ["B1"])
                              "M-p2" (r "M-p2" {"B1" 1/2 "B2" 4/5} ["B1" "B2"])
                              "M-p3" (r "M-p3" {"B3" 1/4} ["B3"])})]
        (let [result (outer-select/select one-makeup base-state
                                          (base-observation ["M-ready" "M-p2" "M-p3"]))
              chain (filterv #(re-find #"--chain-2" (str (:entry-id %)))
                             (:benefit-entries result))]
          (is (= 1 (count chain))
              "the chain's first pick has one benefit, so one entry -- no
              product over the later picks' benefits")
          (is (= ["M-ready" "M-p2"] (get-in result [:cascades 1 :chain :picks]))))))))

(deftest equal-figures-share-one-class-and-are-not-a-tie
  (testing "(d) two benefits with the same figure: one prediction class,
  no :tie-at-minimum, and the class lists both benefits"
    (binding [outer-select/*r1-of*
              (linked-stub {"M-ready" (r "M-ready" {"B1" 1/2 "B2" 1/2} ["B1" "B2"])})]
      (let [result (outer-select/select one-makeup base-state (base-observation))]
        (is (= 1 (count (:classes result))))
        (is (= ["B1" "B2"] (get-in result [:classes 0 :benefit])))
        (is (= {:status :chosen} (:outcome result))
            "grouping, not a tie: the class is the unique minimum")
        (is (= ["B1" "B2"] (:benefit result)))))))

(deftest linked-without-by-benefit-refuses-and-never-uses-the-combined-figure
  (testing "(e) a linked result without :by-benefit refuses typed; the
  combined :below (0.999, absurd) never reaches a score"
    (binding [outer-select/*r1-of*
              (fn [pick]
                (if (= "M-ready" pick)
                  {:status :linked :below 0.999 :benefits ["B1"]
                   :log-hash "h" :calibration #{:joe}}
                  {:status :unlinked}))]
      (let [refusal (try (outer-select/select one-makeup base-state (base-observation))
                         (catch clojure.lang.ExceptionInfo e (ex-data e)))]
        (is (= :r1-refused (:kind refusal)))
        (is (= :by-benefit-absent (:detail refusal)))
        (is (= "M-ready" (:pick refusal)))
        (is (nil? (:classes refusal))
            "refused before any class or score exists -- no score depends
            on the combined figure")))))

(deftest chosen-entry-keeps-the-menu-cascade-identity
  (testing "(f) the chosen entry's :cascade-id and :cascade-digest are the
  menu cascade's (construction receipt), and outer-state's replay still
  resolves exactly one cascade"
    (binding [outer-select/*r1-of*
              (linked-stub {"M-ready" (r "M-ready" {"B1" 9/10 "B2" 2/10} ["B1" "B2"])})]
      (let [result (outer-select/select one-makeup base-state (base-observation))
            menu-row (first (get-in result [:construction :cascades]))]
        (is (= (:id menu-row) (:cascade-id result)))
        (is (= (:digest menu-row) (:cascade-digest result)))
        (is (= 1 (count (:cascades result)))
            "one record row even though two entries were scored")
        (is (vector? (#'outer-state/chosen-cascade {} result))
            "the pinned digest resolves exactly one replay row")))))

(deftest why-rows-name-the-benefit
  (testing "(g) the class and decision rows say which benefit the pick is for"
    (binding [outer-select/*r1-of*
              (linked-stub {"M-ready" (r "M-ready" {"B1" 1/2 "B2" 1/2} ["B1" "B2"])})]
      (let [result (outer-select/select one-makeup base-state (base-observation))]
        (is (re-find #"for B1, B2" (get-in result [:why :classes 0 :rendered])))
        (is (re-find #"for B1, B2" (get-in result [:why :decision :rendered])))))))

(deftest stopping-figure-reads-no-picks-benefit
  (testing "the abstention is the stopping of the first benefit group's
  call: no task-selection pattern consumes a benefit-below token, so the
  stopping G is the same whatever pick set or q a call reads"
    (let [facts {"M-ready" {:status :ready :unblocks 1 :cone 2}
                 "M-p2" {:status :ready :unblocks 1 :cone 1}
                 "M-p3" {:status :ready :unblocks 0 :cone 0}}
          interps (merge selection-g/interpretations
                         {"test" {:consumes #{:ready} :forbids #{}
                                  :produces #{:can-begin}}})
          entry (fn [id pick] {:id id :patterns ["test"] :pick pick
                               :relation-class :associated})
          stop-g (fn [entries r1-of]
                   (get-in (selection-g/score entries facts interps r1-of)
                           [:stopping :G-cascade]))]
      (is (= (stop-g [(entry :a "M-ready")]
                     (constantly (r "M-ready" {"B1" 9/10} ["B1"])))
             (stop-g [(entry :a "M-ready")]
                     (constantly (r "M-ready" {"B2" 2/10} ["B2"])))
             (stop-g [(entry :a "M-ready") (entry :b "M-p2")]
                     (constantly (r "M-ready" {"B1" 9/10} ["B1"])))
             (stop-g [(entry :a "M-p3")]
                     (constantly {:status :unlinked})))))))

(deftest an-entrys-g-does-not-depend-on-which-other-entries-share-its-call
  (testing "entries of different benefit groups are scored in different
  calls and then compared; that comparison is sound only if an entry's G is
  the same whichever other picks the call's belief ranges over (claude-27,
  PC-C2b review)"
    (let [facts {"M-ready" {:status :ready :unblocks 1 :cone 2}
                 "M-p2" {:status :ready :unblocks 1 :cone 1}
                 "M-p3" {:status :ready :unblocks 0 :cone 0}}
          interps (merge selection-g/interpretations
                         {"test" {:consumes #{:ready} :forbids #{}
                                  :produces #{:can-begin}}})
          entry (fn [id pick] {:id id :patterns ["test"] :pick pick
                               :relation-class :associated})
          r1-of (linked-stub {"M-ready" (r "M-ready" {"B1" 9/10} ["B1"])
                              "M-p2" (r "M-p2" {"B1" 1/5} ["B1"])
                              "M-p3" (r "M-p3" {"B1" 1/2} ["B1"])})
          g-of (fn [entries]
                 (let [scored (selection-g/score entries facts interps r1-of)
                       row (get-in scored [:by-id :a])]
                   (is (map? row) (pr-str (keys scored)))
                   (select-keys row [:G-cascade :G :risk :ambiguity])))
          alone (g-of [(entry :a "M-ready")])]
      (is (seq alone))
      (is (= alone (g-of [(entry :a "M-ready") (entry :b "M-p2")])))
      (is (= alone (g-of [(entry :a "M-ready") (entry :b "M-p2") (entry :c "M-p3")]))))))

(deftest every-benefits-why-row-carries-the-cascades-trace
  (testing "two benefits with different figures make two classes of one
  cascade; the second benefit's row has the same gate/order trace as the
  first (on the live field 2026-12-05 it printed empty)"
    (binding [outer-select/*r1-of*
              (linked-stub {"M-ready" (r "M-ready" {"B1" 9/10 "B2" 2/10} ["B1" "B2"])})]
      (let [rows (get-in (outer-select/select one-makeup base-state (base-observation))
                         [:why :classes])]
        (is (= 2 (count rows)))
        (is (seq (:steps (first rows))))
        (is (= (:steps (first rows)) (:steps (second rows))))))))

(deftest one-cascade-one-pick-at-equal-g-for-two-benefits-is-not-a-tie
  (testing "two classes at the minimum G that are entries of one cascade on
  one pick, differing only in the named benefit, do not refuse
  :tie-at-minimum; the first benefit in link order is taken and the other
  is recorded. The classes are forced apart by splitting the class the
  equal figures would share (the live case had equal G with distinct
  prediction digests); G itself is the real scorer's."
    (let [original shared-prediction/canonical-prediction-classes
          split (fn [& args]
                  (vec (mapcat (fn [c]
                                 (if (< 1 (count (:members c)))
                                   (map-indexed
                                    (fn [i m]
                                      (assoc c :id (str (:id c) "/" i)
                                             :members [m] :representative m
                                             :shared-prediction-digest
                                             (str (:shared-prediction-digest c) "/" i)))
                                    (:members c))
                                   [c]))
                               (apply original args))))]
      (with-redefs [shared-prediction/canonical-prediction-classes split]
        (binding [outer-select/*r1-of*
                  (linked-stub {"M-ready" (r "M-ready" {"B1" 1/2 "B2" 1/2} ["B1" "B2"])})]
          (let [result (outer-select/select one-makeup base-state (base-observation))]
            (is (= 2 (count (:classes result))) "the split took effect")
            (is (= (get-in result [:classes 0 :G]) (get-in result [:classes 1 :G])))
            (is (= {:status :chosen} (:outcome result)))
            (is (= "B1" (:benefit result)) "one named benefit, the first in link order")
            ;; R14 piece 0: the least-G rule and its one-action record now
            ;; sit under :argmin-g-choice; eq. 11 sums both entries' mass on
            ;; M-ready, so there is no tie to resolve.
            (is (= [["B1"] ["B2"]]
                   (mapv :benefit (get-in result [:argmin-g-choice :equal-G-benefit-classes :classes]))))
            (is (= "M-ready" (get-in result [:policy-posterior :action :task])))))))))

(deftest benefit-order-follows-by-benefit-above-eight-benefits
  (testing "ten linked benefits (a hash map above eight entries does not keep
  insertion order): entries, and the benefits of an equal-figure class, stay
  in :by-benefit order"
    (let [benefits (mapv #(str "B" %) (range 10))]
      (is (not= benefits (vec (keys (into {} (map (fn [b] [b 1/2])) benefits))))
          "the bad case is real: the figures map does not keep link order")
      (binding [outer-select/*r1-of*
                (linked-stub {"M-ready" (r "M-ready" (zipmap benefits (repeat 1/2)) benefits)})]
        (let [result (outer-select/select one-makeup base-state (base-observation))]
          (is (= benefits (mapv :benefit (:benefit-entries result))))
          (is (= 1 (count (:classes result))))
          (is (= benefits (get-in result [:classes 0 :benefit])))
          (is (= benefits (:benefit result)))
          (is (= "B0" (first (:benefit result)))
              "the first benefit in link order leads"))))))

(deftest repeated-benefit-in-by-benefit-refuses
  (testing "a benefit listed twice would lose one figure in a map; refused typed"
    (binding [outer-select/*r1-of*
              (fn [pick]
                (if (= "M-ready" pick)
                  {:status :linked :below 1/2 :benefits ["B1" "B1"]
                   :by-benefit [{:benefit "B1" :below 9/10} {:benefit "B1" :below 1/10}]
                   :log-hash "h" :calibration #{:joe}}
                  {:status :unlinked}))]
      (let [refusal (try (outer-select/select one-makeup base-state (base-observation))
                         (catch clojure.lang.ExceptionInfo e (ex-data e)))]
        (is (= :r1-refused (:kind refusal)))
        (is (= :by-benefit-duplicate (:detail refusal)))
        (is (= ["B1" "B1"] (:benefits refusal)))))))
