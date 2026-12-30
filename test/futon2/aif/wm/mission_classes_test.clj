(ns futon2.aif.wm.mission-classes-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.benefit-observations :as obs]
            [futon2.aif.wm.mission-classes :as lump]
            [futon2.aif.wm.mission-survivors :as survivors]
            [futon2.aif.wm.mission-survivors-test :as f]))

;; SelectionLumped.Example.trial and three.
(def three
  {:field [{:target 1 :reach 1} {:target 2 :reach 1} {:target 3 :reach 1}]
   :facts {1 f/ready 2 f/ready 3 f/ready}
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
   each unordered member pair in both directions. Equal exact terms
   establish equality. Otherwise require separated G and member masses."
  [{:keys [classes rows]}]
  (let [by-index (into {} (for [class classes, i (:members class)] [i class]))
        n (count rows)]
    (is (= (set (range n)) (set (keys by-index))))
    (doseq [i (range n) j (range i)]
      (let [a (by-index i) b (by-index j)
            x (:mass (rows i)) y (:mass (rows j))]
        (if (= (lump/terms-of (:key a)) (lump/terms-of (:key b)))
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
        records [{:mission "0" :about ["y"] :at 1 :state :started}]
        observed (obs/inputs-with-records f/inputs records)]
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
    (is (= [3/5 :focused true 1] (:key class)))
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
    (is (= [[3/5 :focused true 1] [5/7 :focused true 1]] (mapv :key (:classes result))))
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
  (let [observed (assoc f/inputs :observations {"y" [true]})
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

(deftest exact-terms
  ;; SelectionLumped.sameTerms. No can-begin, so both q values predict
  ;; not-yet-evaluated. One enabled occurrence makes both eligible.
  (let [menu (-> f/a
                 (assoc :kinds [[:single "x"] [:single "y"]])
                 (assoc :policies [{:patterns [:what-others-wait-on-first] :steps []}])
                 (assoc-in [:facts 1 :giraffe] [:ready 1 0])
                 (assoc-in [:facts 2 :giraffe] [:ready 1 0]))
        result (checked menu (assoc f/inputs :observations {"y" [true]}) 200)
        [x y] (:classes result)]
    (is (= [[3/5 :focused false 1] [5/7 :focused false 1]] (mapv :key [x y])))
    (is (= (:g x) (:g y)))
    (is (= #{[1 [2]] [2 [2]]} (:tied result)))
    (is (= [:draw] (:refusal result)))
    (is (= [0 0 1 0 0] (first (lump/terms-of [3/5 :unrelated true 1]))))
    (is (= 1 (:q (lump/label (assoc-in f/a [:kinds 0] :none) f/inputs 0 [0 1]))))))

(deftest all-admitted-enter-z
  ;; SelectionLumped.Z includes the stopped class. x has G = log(23) − 1/4,
  ;; y has the prior. The former still receives positive posterior mass.
  (let [args (assoc f/inputs :store {"x" (belief 0)})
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
        args (assoc f/inputs :store {"y" (belief q)})
        result (lump/run menu args 92)]
    (is (= [3/5 q] (mapv (comp first :key) (:classes result))))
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
    (is (= [2 1] (mapv (comp last :key) (:classes result))))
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
