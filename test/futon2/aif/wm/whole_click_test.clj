(ns futon2.aif.wm.whole-click-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.benefit-observations :as observations]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-click-test :as local]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-inputs :as inputs]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.pattern-catalogue :as catalogue]
            [futon2.aif.wm.whole-click :as whole])
  (:import [java.nio.file Files]))

;; WholeClickUnnamed.Example.mixed, onlyB, after and WholeClick.Example.x.
(def pin {:path "file" :sha256 "hash"})
(def a {:id "a" :link "x" :needs [] :delivered false :in-scope true
        :pin pin :facts [:ready 0 0] :rank 2 :kind [:single "x"]
        :extra [false false false false] :reach 1})
(def b {:id "b" :link nil :needs [] :delivered false :in-scope true
        :pin pin :facts nil :rank nil :kind :none
        :extra [false false false false] :reach 1})
(def empty-b (assoc b :kind [:set []]))
(def e {:id "e" :link nil :needs [] :delivered true :in-scope true
        :pin pin :facts [:ready 0 0] :rank 4 :kind :none
        :extra [false false false false] :reach 1})
(def raw
  {:pub {:ref {:path "run" :sha256 "hash"} :candidates ["e" "a" "b"]
         :sources [["a" pin] ["b" pin] ["e" pin]]}
   :roster [e a b] :stated (constantly false) :records [] :slice ["slice" 1] :unread-count 7
   :store (constantly nil) :promised (constantly false) :kernel observations/pending-reading
   :focus 1 :relation (constantly :focus) :preference [11/23 7/23 1/23 1/23 3/23]
   :temperature 1 :draw nil :budget 120})
(def only-b (-> raw
                (assoc-in [:pub :candidates] ["b"])
                (assoc-in [:pub :sources] [["b" pin]])
                (assoc :roster [b])))
(def after (assoc raw :roster [e (assoc a :delivered true) b]))
(def reading {:source pin :content-sha256 "hash" :receipt "receipt"})
(def input {:raw raw :text (constantly reading) :view (constantly local/view) :saved {}})
(def x {:id "a" :text reading :benefits [:single "x"]})
(def fresh
  {:mission {:entry {:id "a" :link [:single "x"] :needs [] :delivered false :in-scope true}
             :rows [{:hole {:id "initial" :place {:reading reading :span [0 0]}
                            :resolver {:kind :agent :identity "agent"} :typing {:kind :untyped}}
                     :scope :in-scope :needs [] :belief 1/2}]
             :stated #{} :want-of {"initial" #{:unit}}}
   :trail []})

(defn encloses? [{:keys [lo hi]} expected]
  (and (<= (double lo) expected (double hi)) (< (double (- hi lo)) 1e-10)))

(deftest fixture-decision
  ;; accounts, costs, scoreMixed, resultMixed and lookup.
  (let [read-ids (atom [])
        result (whole/decide (assoc input :text #(do (swap! read-ids conj %) reading)))
        record (get-in result [:run :record])]
    (is (= ["a"] @read-ids))
    (is (= {:kind :work :target 1 :row a :start x :before fresh :action [:fit-row "initial"]}
           (select-keys result [:kind :target :row :start :before :action])))
    (is (= :valid (get-in result [:decision :certificate :run])))
    (is (= a (whole/lookup input 1)))
    (is (= b (whole/lookup input 2)))
    (is (= [{:row a :status :candidate :remaining ["x"]}
            {:row b :status :candidate :remaining []}
            {:row e :status :delivered :remaining []}] (:account record)))
    (is (= [2 1 0 0 0 0 0] (:counts record)))
    (is (= [[[0] [1]] [[3] [2]]] (:profiles record)))
    (is (= [[:only-what-can-start-now] [:find-out-before-building]] (mapv :patterns (:rows record))))
    (is (= [[0 1] [1 2]] (mapv :pair (:alternatives record))))
    (is (= [70 50 120] ((juxt :original :added :budget) record)))
    (is (= [:prior 3/5] (get-in record [:alternatives 0 :reading])))
    (is (encloses? (get-in record [:alternatives 0 :g]) 0.7737453852408709))
    (is (= [:prior 3/5] (get-in record [:alternatives 1 :reading])))
    (is (= :none (get-in record [:alternatives 1 :link])))
    (is (encloses? (get-in record [:alternatives 1 :g]) 1.78688192726104))
    (is (= {:masses [{:lo 1 :hi 1} {:lo 0 :hi 0}] :eligible #{0 1}
            :tied #{[1 [0]]} :used nil} (:comparison record)))
    (is (encloses? (:stop-g record) 2.03688192726104))
    (is (= {:outcome :chosen :receipt [120 120] :alternative [1 [0]] :indices #{0}
            :tied #{[1 [0]]} :used nil} (:outcome record)))
    (is (= 1 (run/selected (:run result))))))

(deftest ordered-failures
  ;; WholeClick.decide. Missing target is unreachable through a consistent run.
  (let [bad (assoc reading :content-sha256 "stale")
        empty-set (assoc a :kind [:set []])
        unpinned (assoc a :pin nil)
        wrong {"a" (assoc-in fresh [:mission :entry :id] "b")}
        result (run/run raw)]
    (is (= {:kind :error :run result :why [:missing-target 3]}
           (whole/decision-for-target input result 3)))
    (doseq [[row text store failure]
            [[empty-set reading {} :empty-set]
             [unpinned reading {} :missing-pin]
             [a bad {} :stale-reading]
             [a (assoc-in reading [:source :path] "elsewhere") {} :stale-reading]
             [a reading wrong :wrong-saved-id]
             [(assoc empty-set :pin nil) bad wrong :empty-set]
             [unpinned bad wrong :missing-pin]
             [a bad wrong :stale-reading]]]
      (is (= {:kind :error :why [failure "a"]} (whole/row-to-start row text store))))
    (is (= {:kind :error :run result :why [:wrong-saved-id "a"]}
           (whole/decide (assoc input :saved wrong))))
    (is (= {:kind :error :run result :why [:stale-reading "a"]}
           (whole/decide (assoc input :text (constantly bad)))))
    (is (= :work (:kind (whole/row-to-start a (assoc reading :receipt "other") {}))))))

;; WholeClick.Example.q, v₁, v₂. The statement and independent evidence
;; are supplied, as in LifecycleClick.evidence and proposal.
(def q "The checker rejects empty names and accepts x")
(def evidence
  {:hole-id "initial" :value :passing-witness :cost :low
   :instrument {:modality "test" :revision "tool" :code-hash "code" :reliability 9/10}
   :artifact-revision "commit" :author "author" :judge "judge"
   :evidence [:independent-replay "proof"]})
(def v1 (local/typing-verdict reading q :adequate))
(def fit-reply [:fit [[(local/pattern reading) q :fits]]])
(def fitted (assoc fresh :trail [[:fitted (assoc local/note :statement q) :fits]]))
(defn fit-first [i]
  (assoc i :saved (:store (whole/click i fit-reply))))
(def v2 [:fill q evidence])
(def before-hole
  {:id "initial" :place {:reading reading :span [0 0]}
   :resolver {:kind :agent :identity "agent"} :typing {:kind :untyped}})
(def typed-hole (assoc before-hole :typing {:kind :typed :statement q}))
(def typed
  {:mission (assoc-in (:mission fresh) [:rows 0 :hole] typed-hole)
   :trail [[:fitted (assoc local/note :statement q) :fits]
           [:typing {:before before-hole :observation (local/expected-observation q :adequate ["name" "name-v1"])
                     :prior-adequate 1/2 :posterior-adequate 9/10
                     :threshold {:owner "joe" :value 4/5} :after typed-hole}]]})
(def filled
  {:mission (-> (:mission fresh)
                (assoc-in [:rows 0 :hole] (assoc before-hole :typing {:kind :filled :statement q}))
                (assoc-in [:rows 0 :belief] 9/10))
   :trail (conj (:trail typed) [:fill q evidence 1/2 9/10])})

(deftest named-field
  ;; WholeClickUnnamed.named_field. Main's named-only record and store.
  (let [source (assoc raw :roster [a] :budget 39
                      :pub {:ref {:path "run" :sha256 "hash"}
                            :candidates ["a"] :sources [["a" pin]]})
        i (assoc input :raw source)
        result (whole/click i fit-reply)
        record (get-in result [:record :run :record])
        g {:lo 108894982145259/140737488355328 :hi 108894982145339/140737488355328}]
    (is (= {:ref {:path "run" :sha256 "hash"}
            :account [{:row a :status :candidate :remaining ["x"]}]
            :counts [1 0 0 0 0 0 0] :support [[0 1] [1 0] [2 0] [3 0] [4 0]]
            :profiles [[[0] [1]]] :original 24 :added 15 :budget 39
            :stop-g {:lo 71666411629753/35184372088832 :hi 35833205814885/17592186044416}
            :rows [{:index 0 :patterns [:only-what-can-start-now] :steps [:ready-gate]
                    :survivors [1] :tied [1] :ordered false :rank false}]
            :alternatives [{:pair [0 1] :link [:single "x"] :reading [:prior 3/5]
                            :risk {:lo 144079354234091/140737488355328 :hi 144079354234171/140737488355328}
                            :novelty 1/4 :g g}]
            :comparison {:masses [{:lo 1 :hi 1}] :eligible #{0} :tied #{[1 [0]]} :used nil}
            :outcome {:receipt [39 39] :outcome :chosen :alternative [1 [0]]
                      :indices #{0} :tied #{[1 [0]]} :used nil}
            :ranking [1 2 false false 1 [[0 g]]]}
           (dissoc record :outside-lean-record)))
    (is (= {"a" fitted} (:store result)))
    (is (= [:work "a" [:fit-row "initial"]] (whole/kind (:record result))))
    (is (:valid? (whole/check i fit-reply result)))))

(deftest mixed-record-check
  ;; WholeClickUnnamed.weights, comparison and explain. An interval
  ;; touching zero is insufficient for a member with zero habit.
  (let [result (run/run raw)
        uniform (assoc-in result [:record :outside-lean-record :trial :step 0 :E 1 :value] 1)
        positive (assoc-in result [:record :comparison :masses 1] {:lo 0 :hi 1/10000000000})
        ;; Reconstruct the old single-candidate run, restoring b's old
        ;; disposition in place of the empty-set control.
        old (-> (run/run (assoc raw :roster [e a empty-b]))
                (assoc-in [:record :account 1] {:row b :status :no-benefit-stated :remaining []})
                (assoc-in [:record :counts] [1 1 0 0 0 1 0]))]
    (is (:valid? (run/check raw result)))
    (doseq [[forged field] [[uniform :live] [positive :trial] [old :account]]]
      (let [check (run/check raw forged)]
        (is (false? (:valid? check)))
        (is (contains? (:record-failures check) field))))))

(defn round-trip [x]
  (let [decoded (edn/read-string (pr-str x))]
    (is (= x decoded))
    decoded))

(def finished-a (assoc a :delivered true))

(deftest saved-delivery-feed
  ;; feed_idem, feed_keeps, feed_none, feed_only_delivered, ready1, ready2, feed3.
  (let [store {"a" filled "e" fresh}
        supplied (assoc input :saved store)
        expected (assoc raw :roster [e finished-a b] :pending #{"a"})]
    (is (= raw (whole/feed {} raw)))
    (is (= e (whole/mark {} e) (whole/mark store e)))
    (is (= a (whole/mark {"a" typed} a)))
    (is (= finished-a (whole/mark store a)))
    (is (= expected (whole/feed store raw) (whole/feed store expected)))
    (is (= (assoc supplied :raw expected) (whole/ready supplied)))
    (is (= input (whole/ready input)))
    (let [second-input (assoc input :saved {"a" typed})]
      (is (= (assoc-in second-input [:raw :pending] #{"a"}) (whole/ready second-input))))))

(deftest fixture-clicks
  ;; WholeClickUnnamed.Example.fixture_click1, fixture_click2 and resultAfter.
  (let [selection (run/run raw)
        fitted-input (fit-first input)
        one (round-trip (whole/click fitted-input v1))
        i2 (assoc input :saved (:store one))
        two (round-trip (whole/click i2 v2))]
    (is (= {:kind :work :run selection :id "a" :action [:type-hole "initial" ["name" "name-v1"]] :verdict v1
            :before fitted :after typed :delivered false} (:record one)))
    (is (= {"a" typed} (:store one) (whole/store' fitted-input v1)))
    (is (= {:kind :work :run (run/run (assoc raw :pending #{"a"})) :id "a" :action [:attempt-fill "initial"] :verdict v2
            :before typed :after filled :delivered true} (:record two)))
    (is (= {"a" filled} (:store two) (whole/store' i2 v2)))
    (is (= 1 (run/selected (get-in two [:record :run]))))
    (is (= [120 120] (get-in two [:record :run :record :outcome :receipt])))
    (is (nil? (get-in two [:record :run :record :comparison :used])))
    (is (= {:valid? true :failures #{}} (whole/check fitted-input v1 one) (whole/check i2 v2 two)))))

(deftest three-passages-through-whole-click
  ;; LifecycleClick.SavedOn, clickKeeps and resume_run. A supplied
  ;; multi-fact fit on the ordinary whole-click start, with three citations.
  (let [v (-> v1
              (assoc-in [1 :square] {:if #{0} :however #{1} :because #{2} :then #{3 4}})
              (assoc-in [1 :cite] {0 {:start-byte 0 :end-byte 6}
                                        1 {:start-byte 7 :end-byte 14}
                                        2 {:start-byte 15 :end-byte 21}}))
        i (assoc input :view (constantly (assoc local/view :text "First.\nSecond.\nThird.")))
        fitted-input (assoc i :saved (:store (whole/click i [:fit [[(second v) q :fits]]])))
        one (whole/click fitted-input v)
        store (:store one)
        restored (edn/read-string (pr-str store))
        next-input (assoc i :saved restored)
        two (whole/click next-input v2)]
    (is (= {"initial" #{3 4}} (get-in store ["a" :mission :want-of])))
    (is (= :typed (get-in store ["a" :mission :rows 0 :hole :typing :kind])))
    (is (= v (get-in one [:record :verdict])))
    (is (= store restored))
    (is (= two (whole/click (assoc i :saved store) v2)))
    (is (= [:attempt-fill "initial"] (get-in two [:record :action])))
    (is (true? (get-in two [:record :delivered])))
    (is (= {"initial" #{3 4}} (get-in two [:store "a" :mission :want-of])))
    (is (:valid? (whole/check fitted-input v one)))
    (is (:valid? (whole/check next-input v2 two)))))

(deftest fixture-click3
  ;; WholeClickUnnamed.Example.accounts, costs, resultLone, resultLast,
  ;; fixture_click3, only_b, unnamed_today and firstAction.
  (let [statement "The benefit is a reproducible check"
        v [:fit [[(local/pattern reading) statement :fits]]]
        before (-> fresh (assoc-in [:mission :entry :id] "b")
                   (assoc-in [:mission :entry :link] nil))
        saved (assoc before :trail [[:fitted (assoc local/note :statement statement) :fits]])
        lone [{:row b :status :candidate :remaining []}]
        last-account (into [{:row finished-a :status :delivered :remaining ["x"]}]
                           (conj lone {:row e :status :delivered :remaining []}))]
    (doseq [[i source account]
            [[(assoc input :saved {"a" filled}) after last-account]
             [(assoc input :raw only-b) only-b lone]]]
      (let [result (round-trip (whole/click i v))
            selection (get-in result [:record :run])
            record (:record selection)]
        (is (= b (whole/lookup i 1)))
        (is (= [(get-in before [:mission :rows 0]) :name-benefit]
               (start/starting-hole (:start (whole/decide i)))))
        (is (= account (:account record)))
        (is (= [39 120] (get-in record [:outcome :receipt])))
        (is (= {:masses [{:lo 1 :hi 1}] :eligible #{0} :tied #{[1 [3]]} :used nil}
               (:comparison record)))
        (is (= [[0 1]] (mapv :pair (:alternatives record))))
        (is (= 1 (run/selected selection)))
        (is (nil? (get-in record [:comparison :used])))
        (is (= {:kind :work :run (run/run source) :id "b" :action [:fit-row "initial"]
                :verdict v :before before :after saved :delivered false} (:record result)))
        (is (= (assoc (:saved i) "b" saved) (:store result) (whole/store' i v)))
        (is (= {:valid? true :failures #{}} (whole/check i v result)))))))

(deftest original-budget
  ;; WholeClickUnnamed.Example.originalBudget.
  (let [result (run/run (assoc raw :budget 39))]
    (is (= [:over-budget 120 39] (get-in result [:record :outcome :refusal])))
    (is (nil? (run/selected result)))))

(def d (assoc a :id "d" :link "w" :kind [:single "w"] :needs ["x"] :rank 3))
(def raw4 (-> raw
              (assoc-in [:pub :candidates] ["d" "e" "a" "b"])
              (assoc-in [:pub :sources] [["d" pin] ["a" pin] ["b" pin] ["e" pin]])
              (assoc :roster [d e a empty-b] :budget 39)))

(deftest released-need
  ;; waiting, preChoice, store4, available, xAvailable, released, pair4,
  ;; cost4, score4, selected4 and freshD. Target 1 is assigned afresh.
  (let [i (assoc input :raw raw4)
        one (whole/click (fit-first i) v1)
        second-input (assoc i :saved (:store one))
        two (whole/click second-input v2)
        next-input (assoc i :saved (:store two))
        fed (:raw (whole/ready next-input))
        three (whole/click next-input fit-reply)
        selection (get-in three [:record :run])
        record (:record selection)]
    (doseq [result [one two]]
      (is (= "a" (get-in result [:record :id])))
      (is (= {:row d :status [:waiting "x"] :remaining ["w"]}
             (get-in result [:record :run :record :account 2]))))
    (is (= {"a" typed} (:store one)))
    (is (= {"a" filled} (:store two)))
    (is (= [d e finished-a empty-b] (:roster fed)))
    (is (false? ((:stated fed) "x")))
    (is (menu/held? (:stated fed) (:roster fed) "x"))
    (is (= d (whole/lookup next-input 1) (:row (whole/decide next-input))))
    (is (= {:row d :status :candidate :remaining ["w"]} (get-in record [:account 2])))
    (is (= [[0 1]] (mapv :pair (:alternatives record))))
    (is (= [39 39] (get-in record [:outcome :receipt])))
    (is (= [:prior 3/5] (get-in record [:alternatives 0 :reading])))
    (is (encloses? (get-in record [:alternatives 0 :g]) 0.7737453852408709))
    (is (= 1 (run/selected selection)))
    (is (= [:work "d" [:fit-row "initial"]] (whole/kind (:record three))))
    (is (= [] (get-in three [:record :before :trail])))
    (is (= 1/2 (get-in three [:record :before :mission :rows 0 :belief])))
    (is (= {"a" filled "d" (get-in three [:record :after])} (:store three)))
    (is (= {:valid? true :failures #{}} (whole/check next-input fit-reply three)))
    (is (= raw4 (:raw next-input)))
    (is (= {"a" filled} (:saved next-input)))))

(def f (assoc a :id "f" :rank 3))
(def raw-peer (-> raw
                  (assoc-in [:pub :candidates] ["f" "e" "a" "b"])
                  (assoc-in [:pub :sources] [["f" pin] ["a" pin] ["b" pin] ["e" pin]])
                  (assoc :roster [f e a empty-b] :budget 39)))

;; WholeClickDelivered.Example.three. The two clicks that deliver a use
;; the original one-mission choice, as in the Lean's saved1 and saved2.
(def third (assoc a :id "g" :link "z" :kind [:single "z"] :rank 4))
(def three
  (assoc raw :pub (assoc (:pub raw) :candidates ["g" "a" "f"]
                         :sources [["a" pin] ["f" pin] ["g" pin]])
         :roster [third a f] :budget 1000000
         :relation (fn [id] (if (= id "f") :focus :useful-elsewhere))))

(defn- endings [raw account]
  (let [numbered (run/numbered raw account)]
    (mapv #(choice/pick-ending (:focus raw) numbered {:target %})
          (range 1 (inc (count (menu/candidates (menu/intake account))))))))

(deftest renumbered
  ;; renumbered, feedEnding, SelectionRunRecord.sameEnding and reordered.
  (let [one (whole/click (fit-first input) v1)
        two (whole/click (assoc input :saved (:store one)) v2)
        fed (:raw (whole/ready (assoc input :raw three :saved (:store two))))
        before (:account (run/dispose three))
        after (:account (run/dispose fed))
        permuted (update three :roster reverse)
        old (fn [_ target] (if (= target 2) :focus :useful-elsewhere))
        result (run/run fed)
        stale (with-redefs [run/numbered (fn [_ _] old)] (run/run fed))
        score #(get-in % [:record :alternatives 0 :g])]
    (is (= {"a" filled} (:store two)))
    (is (= [{:row a :status :candidate :remaining ["x"]}
            {:row f :status :candidate :remaining ["x"]}
            {:row third :status :candidate :remaining ["z"]}] before))
    (is (= (assoc before 0 {:row finished-a :status :delivered :remaining ["x"]}) after))
    (is (= f (menu/at-target (menu/intake before) 2) (menu/at-target (menu/intake after) 1)))
    (is (= :focus ((run/numbered three before) 1 2) ((run/numbered fed after) 1 1)))
    (is (= [:unrelated :focused :unrelated] (endings three before)))
    (is (= [:focused :unrelated] (endings fed after) (subvec (endings three before) 1)))
    (is (= :unrelated (choice/pick-ending 1 old {:target 1})))
    (is (= before (:account (run/dispose permuted))))
    (is (= (endings three before) (endings permuted before)))
    (is (= 1 (run/selected result)))
    (is (= [0 1] (get-in result [:record :alternatives 0 :pair])))
    (is (encloses? (score result) 0.7737453852408709))
    ;; With both branches ending unrelated, the law is a point at
    ;; preference 1/23. Subtract the same novelty of 1/4.
    (is (encloses? (score stale) (- (Math/log 23) 1/4)))
    (is (< (:hi (score result)) (:lo (score stale))))
    (is (:valid? (run/check fed result)))
    (is (false? (:valid? (run/check fed stale))))))

(deftest fresh-peer
  ;; WholeClickDelivered.Example.rawPeer, peersBefore, peersAfter,
  ;; pairPeer, costPeer, selectedPeer and freshPeer.
  (let [i (assoc input :raw raw-peer)
        before [{:row a :status :candidate :remaining ["x"]}
                {:row empty-b :status [:benefit-realised []] :remaining []}
                {:row e :status :delivered :remaining []}
                {:row f :status :candidate :remaining ["x"]}]
        after [{:row finished-a :status :delivered :remaining ["x"]}
               {:row empty-b :status [:benefit-realised []] :remaining []}
               {:row e :status :delivered :remaining []}
               {:row f :status :candidate :remaining ["x"]}]
        one (whole/click (fit-first input) v1)
        two (whole/click (assoc input :saved (:store one)) v2)
        next-input (assoc i :saved (:store two))
        fed (:raw (whole/ready next-input))]
    (is (= before (:account (run/dispose raw-peer))))
    (is (= {"a" filled} (:store two)))
    (is (= [f e finished-a empty-b] (:roster fed)))
    (is (= after (:account (run/dispose fed))))
    (doseq [v [v1 v2 :nothing]]
      (let [result (whole/click next-input v)
            selection (get-in result [:record :run])
            record (:record selection)]
        (is (= after (:account record)))
        (is (= [1 2 0 0 0 0 1] (:counts record)))
        (is (= [[0 1]] (mapv :pair (:alternatives record))))
        (is (= [39 39] (get-in record [:outcome :receipt])))
        (is (= 1 (run/selected selection)))
        (is (= [:work "f" [:fit-row "initial"]] (whole/kind (:record result))))
        (is (= [] (get-in result [:record :before :trail])))
        (is (= filled (get-in result [:store "a"])))
        (is (:valid? (whole/check next-input v result)))))))

(deftest rejects-retired-peer
  ;; WholeClickDelivered.Example.peersAfter and SelectionRunRecord.Valid.
  ;; The old account retired f by a's delivery despite the empty register.
  (let [fed (whole/feed {"a" filled} raw-peer)
        result (run/run fed)
        old-account [{:row finished-a :status :delivered :remaining []}
                     {:row empty-b :status [:benefit-realised []] :remaining []}
                     {:row e :status :delivered :remaining []}
                     {:row f :status [:benefit-realised ["x"]] :remaining []}]
        stale (assoc-in result [:record :account] old-account)
        checked (run/check fed stale)]
    (is (false? (:valid? checked)))
    (is (contains? (:record-failures checked) :account))))

(deftest delivered-never-chosen
  ;; delivered_never_chosen. A report on x gives a the best score before
  ;; delivery. The other ready mission has an independent single link.
  (let [other (assoc a :id "b" :kind [:single "y"] :link "y")
        source (assoc raw :roster [e a other] :budget 92
                      :records [{:mission "a" :at 1 :about ["x"] :state :started}])
        i (assoc input :raw source)
        saved (assoc i :saved {"a" filled})]
    (is (= "a" (get-in (whole/decide i) [:row :id])))
    (doseq [v [v1 v2 :nothing]]
      (let [result (whole/click saved v)]
        (is (= [:work "b" [:fit-row "initial"]] (whole/kind (:record result))))
        (is (= filled (get-in result [:store "a"])))
        (is (:valid? (whole/check saved v result)))))))

(deftest set-delivery-does-not-supply-members
  ;; SelectionBenefitUnrealised.held_iff. A set has no single mission link.
  (let [pair (assoc a :kind [:set ["x" "y"]] :link nil)
        saved (assoc-in filled [:mission :entry :link] [:set ["x" "y"]])
        source (assoc raw4 :roster [d e pair empty-b])
        fed (whole/feed {"a" saved} source)]
    (is (true? (get-in fed [:roster 2 :delivered])))
    (doseq [name ["x" "y"]]
      (is (false? (menu/held? (:stated fed) (:roster fed) name))))
    (is (= [:waiting "x"] (get-in (run/dispose fed) [:account 2 :status])))))

(deftest no-mission
  ;; WholeClick.noMission on each SelectionRunRecord stage and the finished
  ;; SelectionDecision endings. The two ready rows have identical scores.
  (let [store {"a" typed}
        conflict [{:mission "a" :at 1 :about ["x"] :state :started}
                  {:mission "a" :at 1 :about ["x"] :state :backlog}]
        pair (-> raw (assoc :budget 92)
                 (assoc-in [:roster 2] (assoc b :kind [:single "y"] :link "y" :facts [:ready 0 0])))]
    (doseq [[source stage ending]
            [[(assoc-in raw [:pub :candidates] ["a" "a"]) :publication [:duplicate "a"]]
             [(assoc raw :records conflict) :decoder ["x" "a" 1 [:started :backlog]]]
             [(assoc raw :preference [1 0 0 0 0]) :stop [:inadmissible-risk]]
             [(assoc raw :budget 38) :finished [:over-budget 120 38]]
             [(assoc raw :roster [e a empty-b] :stated (constantly true)) :finished :abstain-empty-field]
             [(assoc raw :roster [e a empty-b] :store {"a" {[:capability false :none] 1}}) :finished :stop-epoch]
             [(assoc pair :pending #{"b"}) :finished [:draw]]]]
      (let [i (assoc input :raw source :saved store
                     :text (fn [_] (throw (ex-info "Unexpected text read" {}))))
            {:keys [record] :as result} (whole/click i v1)
            selection (:run record)]
        (is (= {:kind :no-mission :run (run/run (whole/feed store source))} record))
        (is (= stage (:stage selection)))
        (is (= ending (or (:why selection) (get-in selection [:record :outcome :refusal])
                          (get-in selection [:record :outcome :outcome]))))
        (is (= store (:store result)))
        (is (= {:valid? true :failures #{}} (whole/check i v1 result)))))))

(deftest after-first-and-peers
  ;; WholeClickDelivered.Example.afterFirst, Peers.nextInput and readings.
  ;; WholeClickEvidence.Peers.value, scores, tiedMass, lower and nextChoice.
  (let [base (assoc raw-peer :relation (constantly [:other 0]) :budget 92)
        first-click (whole/click (fit-first input) v1)
        changed (whole/feed (:store first-click) base)
        before (run/run base)
        after (run/run changed)
        initial (get-in before [:record :alternatives])
        next-rows (get-in after [:record :alternatives])
        value (fn [q] (- (+ (* q (Math/log (double (/ q 3/23))))
                            (* (- 1 q) (Math/log (double (/ (- 1 q) 1/23)))))
                         1/4))]
    (is (= (assoc base :pending #{"a"}) changed))
    (is (= [[:prior 3/5] [:prior 3/5]] (mapv :reading initial)))
    (is (= [[[:updated 1] 5/7] [:prior 3/5]] (mapv :reading next-rows)))
    (is (= (second initial) (second next-rows)))
    (is (= [{:lo 1/2 :hi 1/2} {:lo 1/2 :hi 1/2}]
           (get-in before [:record :comparison :masses])))
    (is (= #{[1 [0]] [2 [0]]} (get-in before [:record :comparison :tied])))
    (is (= [:draw] (get-in before [:record :outcome :refusal])))
    (doseq [[row q] (map vector (concat initial next-rows) [3/5 3/5 5/7 3/5])]
      (is (encloses? (:g row) (value q))))
    (is (< (value 5/7) (value 3/5)))
    (is (= 1 (run/selected after)))
    (is (= #{[1 [0]]} (get-in after [:record :comparison :tied])))
    (is (nil? (get-in after [:record :outcome :used])))
    (is (:valid? (run/check changed after)))))

(deftest dated-and-undated
  ;; WholeClickEvidence.dated and undated. One adequate typing is enough.
  (let [undated (whole/feed {"a" typed} raw)
        dated (assoc raw :records [{:mission "a" :about ["x"] :at 1 :state :backlog}])]
    (is (= [] (run/reports raw a)))
    (is (= [true] (run/reports undated a)))
    (is (= [true] (run/reports (whole/feed {"a" (update typed :trail into (:trail typed))} raw) a)))
    (is (= [] (run/reports dated a) (run/reports (whole/feed {"a" typed} dated) a)))
    (is (= [true true false]
           (mapv (:pending (whole/feed {"a" typed} (assoc raw :pending #(= % "f"))))
                 ["a" "f" "b"])))
    (is (= raw (whole/feed {} raw) (whole/feed {"a" fresh} raw)))
    (is (= undated (whole/feed {"a" typed} undated)))))

(deftest refused-typing-failed-fill-and-partial-fill
  ;; WholeClickEvidence.refusedTyping, failedFill, partialFill, operatorAnswer.
  (let [refused (:saved (lifecycle/click local/view fitted (local/typing-verdict reading q :inadequate)))
        failed (:saved (lifecycle/click local/view typed [:fill q (assoc evidence :value :recorded-mismatch)]))
        other (assoc-in (first (get-in fresh [:mission :rows])) [:hole :id] "other")
        two (-> typed (update-in [:mission :rows] conj other)
                (assoc-in [:mission :want-of "other"] #{:unit}))
        partial (:saved (lifecycle/click local/view two v2))]
    (is (= :inadequate (get-in refused [:trail 1 1 :observation :verdict])))
    (is (not= fresh refused))
    (is (= (whole/feed {"a" fresh} raw) (whole/feed {"a" refused} raw)))
    (is (= :fill (first (peek (:trail failed)))))
    (is (not= typed failed))
    (is (= (whole/feed {"a" typed} raw) (whole/feed {"a" failed} raw)))
    (is (= :filled (get-in partial [:mission :rows 0 :hole :typing :kind])))
    ;; LifecycleClick.sharedGoal. One fill settles both rows here.
    (is (lifecycle/delivered partial))
    (is (= finished-a (whole/mark {"a" partial} a)))
    (is (= :untyped (get-in partial [:mission :rows 1 :hole :typing :kind])))
    (is (= b (:row (whole/decide (assoc input :saved {"a" partial})))))
    ;; A separate outstanding goal still gives WholeClickEvidence.partialFill.
    (let [distinct-goals (assoc-in two [:mission :want-of "other"] #{:other})
          open (:saved (lifecycle/click local/view distinct-goals v2))]
      (is (false? (lifecycle/delivered open)))
      (is (= (whole/feed {"a" distinct-goals} raw) (whole/feed {"a" open} raw))))
    (is (= (whole/feed {"a" typed} raw)
           (whole/feed {"a" (update typed :trail conj [:answer :accepted])} raw)))))

(deftest errors-preserve-store
  ;; Failure, complete and store'. Error cases retain their RunRecord.
  (let [store {"a" (assoc-in fresh [:mission :entry :id] "b")}
        stale (assoc input :saved store :text (constantly (assoc reading :content-sha256 "updated")))
        wrong (assoc input :saved store)]
    (doseq [[i why] [[stale [:stale-reading "a"]] [wrong [:wrong-saved-id "a"]]]]
      (let [result (whole/click i v1)]
        (is (= {:kind :error :run (run/run raw) :why why} (:record result)))
        (is (= store (:store result) (whole/store' i v1)))
        (is (= {:valid? true :failures #{}} (whole/check i v1 result)))))
    (let [selection (run/run raw)]
      (doseq [why [[:missing-target 2] [:empty-set "a"] [:missing-pin "a"]]]
        (let [d {:kind :error :run selection :why why}]
          (is (= d (whole/complete d v2))))))))

(deftest others-and-verdict-independence
  ;; others_untouched and exactly_one. The saved ids outside the chosen
  ;; mission are opaque to the decision.
  (let [others (into {} (for [id ["b" "e" "unknown"]]
                          [id (assoc-in fresh [:mission :entry :id] id)]))
        i (assoc input :saved others)
        decide whole/decide
        seen (atom [])]
    (with-redefs [whole/decide (fn [value] (swap! seen conj value) (decide value))]
      (doseq [v [v1 v2 :nothing]]
        (let [result (whole/click i v)]
          (is (= [:work "a" [:fit-row "initial"]] (whole/kind (:record result))))
          (is (= others (dissoc (:store result) "a"))))))
    (is (= [i i i] @seen))
    (is (= [:work "a" [:fit-row "initial"]] (whole/kind (whole/decide i))))
    (is (= (assoc others "a" fitted) (:store (whole/click i fit-reply))))))

(deftest outside-lean
  (let [store {"a" typed}]
    (doseq [[source reason] [[{:refusal [:reader "unreadable"]} [:layer-1 :reader [:reader "unreadable"]]]
                             [(assoc raw :class-limit 0) [:layer-1 :class-limit [:class-limit 2 0]]]]]
      (let [i (assoc input :raw source :saved store)
            result (whole/click i v1)]
        (is (= {:kind :outside-lean :lean-record? false :reason reason}
               (dissoc (:record result) :run)))
        (is (= store (:store result)))
        (is (false? (:valid? (whole/check i v1 result))))))
    (let [i (assoc input :saved store)
          result (whole/click i [:typing {}])]
      (is (= {:kind :outside-lean :lean-record? false :reason :invalid-verdict}
             (dissoc (:record result) :run)))
      (is (= store (:store result))))
    (with-redefs [step/run-trial (constantly {:refusal [:trial :invalid-certificate]})]
      (let [result (whole/click (assoc input :saved store) v2)]
        (is (= {:kind :outside-lean :lean-record? false
                :reason [:lifecycle-build-error [:trial :invalid-certificate]]}
               (dissoc (:record result) :run)))
        (is (= store (:store result)))))))

(deftest edited-record-and-store
  (let [result (whole/click input v1)]
    (doseq [[path value field] [[[:record :after :mission :rows 0 :belief] 1/10 :after]
                                [[:record :delivered] true :delivered]
                                [[:record :id] "b" :id]
                                [[:record :run :record :added] 16 :run]
                                [[:decision :actions 0 :g :lo] 0 :decision]
                                [[:store "a" :mission :rows 0 :belief] 1/10 :store]]]
      (let [check (whole/check input v1 (assoc-in result path value))]
        (is (false? (:valid? check)))
        (is (contains? (:failures check) field))))))

(deftest titles-pass-beside-raw
  (let [titles {"x" "The benefit"}
        i (with-redefs [inputs/read-inputs! (constantly {:inputs raw :titles titles})]
            (whole/read-input! {} {}))
        supplied (assoc i :text (constantly reading) :view (constantly local/view))]
    (is (= titles (:titles i)))
    (is (= raw (:raw i)))
    (is (= (whole/decide input) (whole/decide supplied)))
    (is (= (whole/click input v2) (whole/click supplied v2)))))

(deftest live-reading-boundary
  ;; WholeClick.ClickInput.text and decide. The same pinned input is used
  ;; before the edit, after the edit and after the file disappears.
  (let [path (Files/createTempFile "whole-click" ".md" (make-array java.nio.file.attribute.FileAttribute 0))
        file (.toFile path)
        bytes (.getBytes "Status: OPEN\n" "UTF-8")
        source {:path (str path) :sha256 (host/sha256 bytes)}
        submitted (-> raw (assoc-in [:pub :sources 0 1] source)
                      (assoc-in [:roster 1 :pin] source))
        store {"a" typed}]
    (try
      (Files/write path bytes (make-array java.nio.file.OpenOption 0))
      (with-redefs [inputs/read-inputs! (constantly {:inputs submitted})
                    catalogue/read-library (constantly {:patterns []})]
        (let [i (whole/read-input! {} store)]
          (is (= {:source source :content-sha256 (:sha256 source) :receipt (get-in raw [:pub :ref])}
                 ((:text i) "a")))
          (is (= :work (:kind (whole/decide i))))
          (spit file "Status: OPEN\nchanged" :encoding "UTF-8")
          (let [changed (whole/click i v2)]
            (is (= [:stale-reading "a"] (get-in changed [:record :why])))
            (is (= store (:store changed))))
          (Files/delete path)
          (let [missing (whole/click i v2)]
            (is (= {:kind :outside-lean :lean-record? false :reason [:mission-reading-unavailable "a"]}
                   (dissoc (:record missing) :run)))
            (is (= store (:store missing))))))
      (finally (Files/deleteIfExists path)))))

(deftest one-library-per-input
  (let [calls (atom 0)
        source (assoc pin :path (str (Files/createTempFile "view" ".md"
                                                  (make-array java.nio.file.attribute.FileAttribute 0))))
        file (java.io.File. (:path source))]
    (try
      (spit file "text")
      (with-redefs [catalogue/read-library (fn [] (swap! calls inc)
                                             {:patterns [{:id "p" :hash "h"}]})]
        (let [i (whole/click-input (assoc-in raw [:pub :sources] [["a" source] ["b" source]]) {})]
          (is (zero? @calls))
          (is (= [["p" "h"]] (:library ((:view i) "a")) (:library ((:view i) "b"))))
          (is (= 1 @calls))))
      (finally (.delete file)))))

(deftest reader-refusal
  (with-redefs [inputs/read-inputs! (constantly {:refusal [:field :links-unread]})]
    (let [i (whole/read-input! {} {"a" fresh})
          result (whole/click i v1)]
      (is (= [:layer-1 :reader [:field :links-unread]] (get-in result [:record :reason])))
      (is (= {"a" fresh} (:store result)))
      (is (false? (get-in result [:record :lean-record?]))))))
