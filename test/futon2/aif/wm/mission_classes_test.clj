(ns futon2.aif.wm.mission-classes-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-classes :as lump]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-record-test :as record-tests]
            [futon2.aif.wm.mission-menu-test :as fixture]
            [futon2.aif.wm.mission-survivors :as survivors]
            [futon2.aif.wm.mission-survivors-test :as f]))

;; SelectionLumped.Example.trial and three.
(def three
  {:field [{:target 1 :reach 1} {:target 2 :reach 1} {:target 3 :reach 1}]
   :facts {1 f/ready 2 f/ready 3 f/ready}
   :mission-ids ["x" "y" "z"]
   :kinds [[:single "x"] [:single "y"] [:single "z"]]
   :rank-keys [1 1 1] :policies [f/policy]})
(def reported (assoc f/inputs :observations {"z" [true]}))
(defn belief [q]
  {[:pending false :none] q [:capability false :none] (- 1 q)})

(defn checked [menu inputs budget]
  (let [result (lump/run menu inputs budget)]
    (when (:trial result) (f/certified result))
    (is (= {:valid? true :failures #{}} (lump/check menu inputs budget result)))
    result))

(defn- strict-order [a b]
  (cond
    (< (:hi a) (:lo b)) :less
    (< (:hi b) (:lo a)) :greater))

(defn mass-order
  "SelectionLiveInputs.massOrder and SelectionLumped.prefers. Check
   each pair with equal positive habit. WholeClickUnnamed.habit gives
   zero mass to unnamed alternatives under priority, even at equal G."
  [{:keys [classes rows eligible trial]}]
  (let [by-index (into {} (for [class classes, i (:members class)] [i class]))
        priority? (choice/priority? (map rows eligible))
        habits (mapv #(choice/weight priority? %) rows)
        n (count rows)]
    (is (= (set (range n)) (set (keys by-index))))
    (is (= (mapv (fn [{:keys [members size]}] (* size (habits (first members)))) classes)
           (mapv :value (get-in trial [:step 0 :E]))))
    (doseq [i (range n)]
      (if (zero? (habits i))
        (is (= {:lo 0 :hi 0} (:mass (rows i))))
        (is (pos? (get-in rows [i :mass :lo])))))
    (doseq [i (range n) j (range i) :when (= 1 (habits i) (habits j))]
      (let [a (by-index i) b (by-index j)
            x (:mass (rows i)) y (:mass (rows j))]
        (if (= (lump/terms-of (:label a) (:chance a))
               (lump/terms-of (:label b) (:chance b)))
          (is (= x y) (str "Equal terms at " i " and " j))
          (let [g-order (strict-order (:g a) (:g b))
                mass-order (strict-order y x)]
            (is (and g-order (= g-order mass-order))
                (str "G and member mass order at " i " and " j))))))))

(deftest temperature-order
  ;; SelectionLiveInputs.massOrder, SelectionExpandedExplanation.Example
  ;; single, masses and winner. At 1/2 and 2, the displayed values below
  ;; are the calculation exp(-G/t) divided by the two weights' sum.
  (let [single (assoc-in f/a [:kinds 1] [:single "y"])
        observed (assoc f/inputs :observations {"c" [true]})]
    (doseq [[t x y] [[1/2 40164726343949536/100000000000000000 5983527365605046/10000000000000000]
                     [1 4503385040575281/10000000000000000 5496614959424719/10000000000000000]
                     [2 4751077089051047/10000000000000000 5248922910948954/10000000000000000]]]
      (let [result (checked single (assoc observed :temperature t) 92)
            [a c] (:rows result)
            equal (checked f/a (assoc f/inputs :temperature t :draw 0) 92)
            three-way (checked three (assoc reported :temperature t) 200)]
        (f/encloses (:g a) 7737453852408709/10000000000000000)
        (f/encloses (:g c) 5744422896307707/10000000000000000)
        (f/encloses (:mass a) x)
        (f/encloses (:mass c) y)
        (is (= [2 [0]] (:alternative result)))
        (is (= [1 [0]] (:alternative equal)))
        (doseq [row (:rows equal)] (f/encloses (:mass row) 1/2))
        (is (= [3 [0]] (:alternative three-way)))
        (doseq [run [result equal three-way]] (mass-order run))))))

(deftest one-class
  ;; SelectionLumped.Example.oneClass, firstScore, half and firstDraw.
  (let [args (assoc f/inputs :draw 0)
        result (checked f/a args 92)
        class (first (:classes result))]
    (is (= 1 (count (:classes result))))
    (is (= [3/5 :focused true 1] (:label class)))
    (is (= [0 1] (:members class)))
    (is (= 2 (:size class)))
    (f/encloses (:g class) 7737453852408709/10000000000000000)
    (doseq [row (:rows result)] (f/encloses (:mass row) 1/2))
    (is (= [1 [0]] (:alternative result)))
    (is (= 0 (:used result)))
    (is (= [92 92] (:receipt result)))
    (is (= 68 (get-in result [:outside-lean-record :lumped-work])))
    (is (= [:draw] (:refusal (checked f/a f/inputs 92))))
    (doseq [budget [91 70]]
      (let [refused (lump/run f/a args budget)]
        (is (= [:over-budget 92 budget] (:refusal refused)))
        (is (not-any? #(contains? refused %) [:rows :classes :trial :stop-g]))))))

(deftest larger-total-loses
  ;; SelectionLumped.Example.twoClasses, Gs, lower, masses and picked.
  (let [result (checked three reported 200)
        [xy z] (:classes result)]
    (is (= [[0 1] [0 2] [0 3]] (:pairs result)))
    (is (= [[3/5 :focused true 1] [5/7 :focused true 1]] (mapv :label (:classes result))))
    (is (= [2 1] (mapv :size (:classes result))))
    (f/encloses (:g xy) 7737453852408709/10000000000000000)
    (f/encloses (:g z) 5744422896307707/10000000000000000)
    (is (< (get-in z [:g :hi]) (get-in xy [:g :lo])))
    (doseq [row (take 2 (:rows result))]
      (f/encloses (:mass row) 3105057907499815/10000000000000000))
    (f/encloses (:mass (last (:rows result))) 37898841850003695/100000000000000000)
    (f/encloses (:mass xy) 621011581499963/1000000000000000)
    (is (= 0 (:largest-class-total-not-the-layer-1-choice result)))
    (is (= [3 [0]] (:alternative result)))
    (is (= #{2} (:indices result)))
    (is (nil? (:used result)))))

(defn- agrees [menu inputs budget]
  ;; SelectionLumped.lumpedDecision and lumpedMass. Compare the two real
  ;; trials, including refusal data and every member's mass interval.
  (let [expanded (survivors/live-run menu inputs budget)
        result (checked menu inputs budget)
        fields [:outcome :alternative :indices :tied :used :eligible :receipt :refusal :pairs]]
    (is (= (select-keys expanded fields) (select-keys result fields)))
    (is (= (count (:rows expanded)) (count (:rows result))))
    (doseq [[a b] (map vector (:rows expanded) (:rows result))]
      (is (= (:pair a) (:pair b)))
      (when-let [mass (:mass a)]
        (is (<= (:lo mass) (get-in b [:mass :hi])))
        (is (<= (get-in b [:mass :lo]) (:hi mass)))))))

(deftest expanded-equivalence
  (doseq [menu [f/a (update f/a :field reverse)]
          draw [nil 0 1/2]]
    (agrees menu (assoc f/inputs :draw draw) 92))
  (doseq [budget [24 38 39]] (agrees f/c f/inputs budget))
  (let [observed (assoc f/inputs :observations {"c" [true]})
        empty-row (assoc f/policy :steps [[:gate :undetermined]])]
    (agrees f/a observed 92)
    (agrees (assoc-in f/a [:kinds 1] [:single "y"]) observed 92)
    (agrees (assoc f/a :policies [(assoc f/policy :steps [:ready-gate [:order :rank]])])
            f/inputs 92)
    (agrees (assoc f/c :policies [empty-row]) f/inputs 100)
    (agrees (assoc f/c :policies [empty-row f/policy]) f/inputs 39)
    (agrees (assoc f/c :field [] :policies []) f/inputs 0)
    (agrees f/a (assoc f/inputs :preference [1 0 0 0 0]) 92)
    (agrees f/ordered-menu f/inputs 1000)
    ;; Hand-built twin and multi-member lower-class cases.
    (agrees (assoc f/c :policies [f/policy f/policy]) f/inputs 54)
    (let [args (assoc f/inputs :observations {"y" [true] "z" [true]} :draw 1/2)]
      (agrees three args 200)
      (is (= [3 [0]] (:alternative (lump/run three args 200)))))))

(deftest predict-mass-promotes
  ;; SelectionLumped.predictMass takes q as a real. Exercise the exact
  ;; integer boundary before a caller narrows it to a probability.
  (is (= 9223372036854775809N
         (lump/predict-mass Long/MIN_VALUE :other true :unrelated)))
  (is (= 1 (lump/predict-mass Long/MIN_VALUE :unrelated true :unrelated))))

(deftest exact-terms
  ;; SelectionLumped.sameTerms. No can-begin, so both q values predict
  ;; not-yet-evaluated. One enabled occurrence makes both eligible.
  (let [menu (-> f/a
                 (assoc :kinds [[:single "x"] [:single "y"]])
                 (assoc :policies [{:patterns [:what-others-wait-on-first] :steps []}])
                 (assoc-in [:facts 1 :giraffe] [:ready 1 0])
                 (assoc-in [:facts 2 :giraffe] [:ready 1 0]))
        result (checked menu (assoc f/inputs :observations {"c" [true]}) 200)
        [x y] (:classes result)]
    (is (= [[3/5 :focused false 1] [5/7 :focused false 1]] (mapv :label [x y])))
    (is (= (:g x) (:g y)))
    (is (= #{[1 [2]] [2 [2]]} (:tied result)))
    (is (= [:draw] (:refusal result)))
    (is (= [0 0 1 0 0] (first (lump/terms-of [3/5 :unrelated true 1]))))
    (is (= 3/5 (:q (lump/label (assoc-in f/a [:kinds 0] :none) f/inputs 0 [0 1]))))))

(deftest all-admitted-enter-z
  ;; SelectionLumped.Z includes the stopped class. x has G = log(23) − 1/4,
  ;; y has the prior. The former still receives positive posterior mass.
  (let [args (assoc f/inputs :store {"a" (belief 0)})
        result (checked f/a args 92)
        [x y] (:rows result)]
    (is (= #{1} (:eligible result)))
    (is (= [2 [0]] (:alternative result)))
    (is (pos? (get-in x [:mass :lo])))
    (is (< (get-in y [:mass :hi]) 1))
    (agrees f/a args 92)))

(deftest first-fault
  ;; SelectionLumped.fault and choose. The first two members share one
  ;; valid class. The next member has expanded index 2, class index 1.
  (let [menu (-> three
                 (update :field conj {:target 4 :reach 1})
                 (assoc-in [:facts 4] f/ready)
                 (update :mission-ids conj "w")
                 (update :kinds conj [:single "w"]))
        base (assoc f/inputs :preference [0 0 1/2 0 1/2]
                    :store {"x" (belief 0) "y" (belief 0)})]
    (doseq [[missing expected] [["w" [:refused 2 :inadmissible-risk]] ["z" [:missing 2]]]]
      (let [args (assoc base :promised #{missing})
            result (checked menu args 500)]
        (is (= expected (:refusal result)))
        (is (nil? (:trial result)))
        (agrees menu args 500)))))

(deftest exact-key-and-uncertified-action
  ;; At beta 1 the two x,y weights are each exp(1/4)/5 and z's
  ;; is 2 exp(1/4)/5. Totals coincide but G differs by log 2.
  (let [args (assoc f/inputs :preference [1/5 1/10 2/5 1/10 1/5]
                    :store {"x" (belief 1) "y" (belief 1) "z" (belief 0)})
        result (lump/run three args 200)]
    (is (= :uncertified-class-action (first (:refusal result))))
    (is (= "the Lean decides this case; the build refuses because the engine cannot certify an action"
           (:reason result)))
    (is (= {:valid? false :build-ending? true :reproduced? true :failures #{}}
           (lump/check three args 200 result)))
    (is (false? (:reproduced? (lump/check three args 200 (dissoc result :reason)))))
    (is (nil? (:certificate result)))
    (is (= [3 [0]] (:alternative (survivors/live-run three args 200)))))
  ;; Distinct exact q values whose double representations coincide.
  (let [q (+ 3/5 1/1000000000000000000000)
        menu (assoc-in f/a [:kinds 1] [:single "y"])
        args (assoc f/inputs :store {"c" (belief q)})
        result (lump/run menu args 92)]
    (is (= [3/5 q] (mapv (comp first :label) (:classes result))))
    (is (= :uncertified-class-action (first (:refusal result))))
    (is (nil? (:certificate result)))
    (let [unequal (lump/run three (assoc args :store {"z" (belief q)}) 200)]
      (is (= [:unseparated :g [0 1]] (:refusal unequal)))
      (is (= 1 (:unseparated unequal)))))
  (let [menu (-> f/a
                 (assoc-in [:facts 1 :giraffe] [:ready 1 0])
                 (assoc :policies [{:patterns [:only-what-can-start-now :what-others-wait-on-first]
                                    :steps [:ready-gate]}]))
        result (checked menu f/inputs 200)]
    (is (= [2 1] (mapv (comp last :label) (:classes result))))
    (is (= [1 [0 2]] (:alternative result)))))

(deftest reject-altered-result
  (let [stored (lump/run three reported 200)]
    (doseq [[field changed] [[:membership (assoc-in stored [:classes 0 :members] [0 2])]
                             [:size (assoc-in stored [:classes 0 :size] 1)]
                             [:masses (assoc-in stored [:rows 0 :mass] {:lo 1 :hi 1})]
                             [:choice (assoc stored :alternative [1 [0]])]
                             [:certificate (assoc-in stored [:trial :step 0 :action] 1)]]]
      (is (contains? (:failures (lump/check three reported 200 changed)) field)))))

(defn- action-readers
  "Scan every WM source for direct reads of the trial step's action, the
   diagnostic label, or action selectors in a client of mission-classes.
   The sole permitted step read copies the index into the diagnostic."
  [source]
  (let [client? (str/includes? source "mission-classes")
        copies (str/replace source
                            "(assoc result :largest-class-total-not-the-layer-1-choice (get-in trial [:step 0 :action]))"
                            "")]
    (or (re-find #"\[(?::trial\s+)?:step\s+0\s+:(?:engine-)?action(?:\s+:action)?\s*\]" copies)
        (re-find #"\(:largest-class-total-not-the-layer-1-choice\b|\bget\s+\S+\s+:largest-class-total-not-the-layer-1-choice" copies)
        (and client? (re-find #"\(:action\b|:keys\s*\[[^\]]*\baction\b|\bget\s+\S+\s+:action\b" copies)))))

(deftest no-class-action-reader
  (doseq [file (file-seq (io/file "src/futon2/aif/wm"))
          :when (str/ends-with? (.getName file) ".clj")]
    (is (not (action-readers (slurp file))) (str file)))
  (is (action-readers "(defn decide [r] (get-in r [:trial :step 0 :action]))"))
  (is (action-readers "(defn decide [r] (:largest-class-total-not-the-layer-1-choice r))")))

;; WholeClickUnnamed.Example.both and lone. Supply accounts directly,
;; leaving the publication's current exclusion of b in place.
(def both [{:row fixture/a :status :candidate :remaining ["x"]}
           {:row fixture/b :status :candidate :remaining []}
           {:row fixture/e :status :delivered :remaining []}])
(def lone [{:row fixture/b :status :candidate :remaining []}])
(def mixed-menu (menu/build (menu/intake both) 120))
(def lone-menu (menu/build (menu/intake lone) 39))

(defn- weights [result]
  (mapv :value (get-in result [:trial :step 0 :E])))

(deftest mixed-and-lone
  ;; costs, originalBudget, scoreMixed, resultMixed, resultLone, comparison.
  (is (= 120 (survivors/work mixed-menu)))
  (is (= 39 (survivors/work lone-menu)))
  (is (= [:over-budget 120 39] (:refusal (lump/run mixed-menu f/inputs 39))))
  (let [result (checked mixed-menu f/inputs 120)
        [a b] (:rows result)
        stop (:stop-g result)]
    (is (= [[0 1] [1 2]] (:pairs result)))
    (is (= [120 120] (:receipt result)))
    (is (= [1 0] (weights result)))
    (mass-order result)
    (is (= #{0 1} (:eligible result)))
    (is (= #{[1 [0]]} (:tied result)))
    (is (= [1 [0]] (:alternative result)))
    (is (= #{0} (:indices result)))
    (is (nil? (:used result)))
    (is (= [3/5 0 2/5 0 0] (:law a)))
    (is (= [0 0 0 0 1] (:law b)))
    (is (= 1/4 (:novelty a) (:novelty b)))
    (f/encloses (:g a) 7737453852408709/10000000000000000)
    (is (= {:lo (- (:lo stop) 1/4) :hi (- (:hi stop) 1/4)} (:g b)))
    (is (= {:lo 1 :hi 1} (:mass a)))
    (is (= {:lo 0 :hi 0} (:mass b)))
    (agrees mixed-menu f/inputs 120))
  (let [result (checked lone-menu f/inputs 39)]
    (is (= [[0 1]] (:pairs result)))
    (is (= [39 39] (:receipt result)))
    (is (= [1] (weights result)))
    (is (= [1 [3]] (:alternative result)))
    (is (= #{0} (:eligible result)))
    (is (nil? (:used result)))
    (is (= {:lo 1 :hi 1} (get-in result [:rows 0 :mass])))
    (agrees lone-menu f/inputs 39)))

(deftest unnamed-prior
  ;; menu and prior. Even the empty set is a named link. Neither its
  ;; evidence nor the mission id may turn the private key into a lookup.
  (let [inputs (assoc f/inputs :observations {"b" [true]} :store {"b" (belief 0)}
                      :promised #{"b"})
        {:keys [link reading]} (choice/menu-inputs mixed-menu inputs)
        key (link 2)
        row (lump/label mixed-menu inputs 1 [1 2])
        empty-set (assoc-in mixed-menu [:kinds 1] [:set []])
        absent (choice/score-policy mixed-menu inputs {:patterns [] :steps [[:gate :target 3]]})]
    (is (some? key))
    (is (not= key (link 1)))
    (is (= {:origin :prior :belief choice/uniform :members []} (reading key) (:reading row)))
    (is (= 3/5 (:q row)))
    (is (nil? (:link row)))
    (is (= [:unlinked 1 nil] [(get-in absent [:reading :origin]) (:q absent) (:pick absent)]))
    (is (= ["b" [:set []]] ((:link (choice/menu-inputs empty-set inputs)) 2)))
    (is (choice/named? (lump/label empty-set inputs 1 [1 2])))
    (is (= [1 1] (weights (checked empty-set inputs 120))))
    (doseq [args [(assoc f/inputs :observations {"b" [true]})
                  (assoc f/inputs :store {"b" (belief 0)})
                  (assoc f/inputs :promised #{"b"})]]
      (is (= 3/5 (:q (lump/label mixed-menu args 1 [1 2])))))))

(deftest priority-and-ordinary
  ;; namedWins, unnamed_scores_lower, noUnnamed, unnamedWins and ordinary.
  ;; Our control uses q = 1/5 for a. Its G is between b's G and the stop.
  (let [args (assoc f/inputs :store {"a" (belief 1/5)})
        result (checked mixed-menu args 120)
        [a b] (:rows result)]
    (is (< (get-in b [:g :hi]) (get-in a [:g :lo])))
    (is (< (get-in a [:g :hi]) (get-in result [:stop-g :lo])))
    (is (= [1 0] (weights result)))
    (is (= #{0 1} (:eligible result)))
    (is (= #{[1 [0]]} (:tied result)))
    (is (= [1 [0]] (:alternative result)))
    (is (= #{0} (:indices result)))
    (agrees mixed-menu args 120))
  (let [args (assoc f/inputs :store {"a" (belief 0)})
        prepared (lump/prepare mixed-menu args 120)]
    (is (= [1 1] (weights (lump/class-trial prepared args)))))
  (let [args (assoc f/inputs :store {"a" (belief 0)})
        result (checked mixed-menu args 120)]
    (is (= [1 1] (weights result)))
    (is (= #{1} (:eligible result)))
    (is (= [2 [3]] (:alternative result)))
    (is (pos? (get-in result [:rows 0 :mass :lo])))
    (agrees mixed-menu args 120))
  ;; No priority can be inferred from a score overlapping the stop.
  (let [prepared (lump/prepare mixed-menu f/inputs 120)
        ambiguous (assoc-in prepared [:rows 0 :g] (:stop-g prepared))
        result (lump/class-trial ambiguous f/inputs)]
    (is (= [:unseparated :stop-g [0 :stop]] (:refusal result)))
    (is (nil? (:trial result)))))

(deftest shared-key
  ;; sameTarget, weights and comparison. Two named targets and an unnamed
  ;; one share the same exact score. The latter gets no part of their mass.
  (let [m (assoc-in three [:kinds 1] :none)
        args (assoc f/inputs :draw 1/2)
        result (checked m args 200)
        [named unnamed] (:classes result)
        per-pair (choice/trial (mapv #(dissoc % :mass) (:rows result))
                               (assoc args :habit [1 0 1]))]
    (is (= [[0 2] [1]] (mapv :members (:classes result))))
    (is (= [2 1] (mapv :size (:classes result))))
    (is (= [2 0] (weights result)))
    (is (= (:g named) (:g unnamed)))
    (is (= {:lo 0 :hi 0} (:mass unnamed)))
    (is (= #{0 1 2} (:eligible result)))
    (is (= #{[1 [0]] [3 [0]]} (:tied result)))
    (is (= [3 [0]] (:alternative result)))
    (is (= #{2} (:indices result)))
    (is (= 1/2 (:used result)))
    (is (= :valid (get-in per-pair [:certificate :run])))
    (doseq [[single grouped] (map vector (:rows per-pair) (:rows result))]
      (let [a (:mass single) b (:mass grouped)]
        (is (<= (:lo a) (:hi b)))
        (is (<= (:lo b) (:hi a)))))
    (agrees m args 200)
    (let [uniform (choice/trial (:classes result) (assoc args :habit [2 1]))
          forged (assoc result :trial (:record uniform) :certificate (:certificate uniform))]
      (is (= :valid (get-in uniform [:certificate :run])))
      (is (false? (:valid? (lump/check m args 200 forged))))
      (is (contains? (:failures (lump/check m args 200 forged)) :weights)))
    (doseq [changed [(assoc-in result [:rows 1 :mass] {:lo 1 :hi 1})
                     (assoc-in result [:rows 1 :mass] {:lo 0 :hi 1/10000000000})]]
      (is (contains? (:failures (lump/check m args 200 changed)) :masses)))))

(deftest named-field
  ;; ordinary and named_field. The values are those of main 99dcc977a,
  ;; before unnamed missions could be scored.
  (let [result (checked f/a (assoc f/inputs :draw 0) 92)]
    (is (= [2] (weights result)))
    (is (= [[3/5 :focused true 1]] (mapv :label (:classes result))))
    (is (= [[[3/5 :focused true 1] 1]] (mapv :key (:classes result))))
    (is (= [{:lo 1/2 :hi 1/2} {:lo 1/2 :hi 1/2}] (mapv :mass (:rows result))))
    (is (= {:lo 108894982145259/140737488355328 :hi 108894982145339/140737488355328}
           (get-in result [:rows 0 :g])))))

(deftest intended-trial-settings
  (let [original (lump/run three reported 200)
        other (lump/run three (assoc reported :temperature 2) 200)]
    (record-tests/check-intended-trial
     #(lump/check three reported 200 %) original
     (assoc original :trial (:trial other)) [:trial] :beta0 :certificate)))

(deftest class-fault-uses-the-label
  ;; SelectionLumped.fault: a missing label precedes a scoring refusal.
  (is (= [:missing 4] (lump/fault {:index 4 :key [nil 1] :score-refusal :bad-score})))
  (is (= [:refused 4 :bad-score]
         (lump/fault {:index 4 :key [[:label] 1] :score-refusal :bad-score})))
  (is (nil? (lump/fault {:index 4 :key [[:label] 1]}))))
