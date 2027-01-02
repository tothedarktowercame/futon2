(ns futon2.aif.wm.whole-click-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.benefit-observations :as observations]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.learned-preferences :as pref]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-click-test :as local]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-cost-test :as cost-ex]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-test :as parts]
            [futon2.aif.wm.lifecycle-split-move :as split-move]
            [futon2.aif.wm.lifecycle-split-move-test :as division]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-inputs :as inputs]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.pattern-catalogue :as catalogue]
            [futon2.aif.wm.plan-move :as move]
            [futon2.aif.wm.plan-split-row :as split-plan]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.plan-typing-choice-test :as fixture]
            [futon2.aif.wm.selection-feasibility :as feasibility]
            [futon2.aif.wm.selection-naming :as naming]
            [futon2.aif.wm.click-readings :as readings]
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
(def named-b (assoc b :kind [:single "y"] :link "y"))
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
(def input {:raw raw :fact identity :text (constantly reading) :view (constantly local/view) :saved {}})
(def x {:id "a" :text reading :benefits [:single "x"]})
(def fresh
  {:mission {:entry {:id "a" :link [:single "x"] :needs [] :delivered false :in-scope true}
             :rows [{:hole {:id "initial" :place {:reading reading :span [0 0]}
                            :resolver {:kind :agent :identity "agent"} :typing {:kind :untyped}}
                     :scope :in-scope :needs [] :belief 1/2}]
             :stated #{} :want-of {"initial" #{"a"}}}
   :trail [] :splits []})

(defn encloses? [{:keys [lo hi]} expected]
  (and (<= (double lo) expected (double hi)) (< (double (- hi lo)) 1e-10)))

(defn- fed-values
  "Compare Raw.feasible extensionally across the roster."
  [raw]
  (update raw :feasible #(into {} (map (juxt :id (comp % :id))) (:roster raw))))

(deftest fixture-decision
  ;; accounts, costs, scoreMixed, resultMixed and lookup.
  (let [read-ids (atom [])
        wide (naming/naming-choice (assoc input :text #(do (swap! read-ids conj %) reading)))
        result (:decision wide)
        ordinary (whole/decide input)
        ordinary-record (get-in ordinary [:run :record])
        record (get-in result [:run :record])]
    (is (= ["a"] @read-ids))
    (is (= {:kind :work :target 1 :row a :start x :before fresh :action [:fit-row "initial"]}
           (select-keys result [:kind :target :row :start :before :action])))
    (is (= :valid (get-in result [:decision :decision :plan :certificate :run])))
    (is (= a (whole/lookup input 1)))
    (is (false? (:naming? wide)))
    (is (= a (:row ordinary)))
    (is (nil? (whole/lookup input 2)))
    (is (= [1 1 0 0 0 1 0] (:counts ordinary-record)))
    (is (= [[0 1]] (mapv :pair (:alternatives ordinary-record))))
    (is (= [24 15 120] ((juxt :original :added :budget) ordinary-record)))
    (is (= b (menu/at-target (menu/intake (:account record)) 2)))
    (is (= [{:row a :status :candidate :remaining ["x"]}
            {:row b :status :candidate :remaining []}
            {:row e :status :delivered :remaining []}] (:account record)))
    (is (= [2 1 0 0 0 0 0] (:counts record)))
    (is (= [[[0] [1]] [[3] [2]]] (:profiles record)))
    (is (= [[:only-what-can-start-now] [:find-out-before-building]] (mapv :patterns (:rows record))))
    (is (= [[0 1] [1 2]] (mapv :pair (:alternatives record))))
    (is (= [70 50 120] ((juxt :original :added :budget) record)))
    (is (= [:prior 3/5] (get-in record [:alternatives 0 :reading])))
    (is (encloses? (get-in record [:alternatives 0 :g]) 1.21156422448772))
    (is (= [:prior 3/5] (get-in record [:alternatives 1 :reading])))
    (is (= :none (get-in record [:alternatives 1 :link])))
    (is (encloses? (get-in record [:alternatives 1 :g]) 1.88698858583450))
    (is (= {:masses [{:lo 1 :hi 1} {:lo 0 :hi 0}] :eligible #{0 1}
            :tied #{[1 [0]]} :used nil} (:comparison record)))
    (is (encloses? (:stop-g record) (Math/log (/ 223.0 30))))
    (is (= {:outcome :chosen :receipt [120 120] :alternative [1 [0]] :indices #{0}
            :tied #{[1 [0]]} :used nil} (:outcome record)))
    (is (= 1 (run/selected (:run result))))))

(deftest ordered-failures
  ;; WholeClick.decide. Missing target is unreachable through a consistent run.
  (let [bad (assoc reading :content-sha256 "stale")
        empty-set (assoc a :kind [:set []])
        unpinned (assoc a :pin nil)
        wrong {"a" (assoc-in fresh [:mission :entry :id] "b")}
        result (run/run (whole/feed {} raw))]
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
      (is (= {:kind :error :why [failure "a"]} (whole/row-to-start row text store "a"))))
    (is (= {:kind :error :run result :why [:wrong-saved-id "a"]}
           (whole/decide (assoc input :saved wrong))))
    (is (= {:kind :error :run result :why [:stale-reading "a"]}
           (whole/decide (assoc input :text (constantly bad)))))
    (is (= :work (:kind (whole/row-to-start a (assoc reading :receipt "other") {} "a"))))))

;; WholeClick.Example.q, v₁, v₂. The statement and independent evidence
;; are supplied, as in LifecycleClick.evidence and proposal.
(def q "The checker rejects empty names and accepts x")
(def evidence
  {:hole-id "initial" :value :passing-witness
   :instrument {:modality "test" :revision "tool" :code-hash "code" :reliability 9/10}
   :artifact-revision "commit" :author "author" :judge "judge"
   :evidence [:independent-replay "proof"]})
(defn pattern-for [id]
  (assoc (local/pattern reading)
         :square {:if #{} :however #{id} :because #{} :then #{id}}
         :cite {id {:start-byte 0 :end-byte 14}}))

(defn note-for [id statement]
  (assoc local/note :reading reading :statement statement :then #{id}
         :spans {:if #{} :however #{[id 0 14]} :because #{}}))

(def v1 [:typing (pattern-for "a") q "adequacy-review" :adequate #{} ""])
(def fit-reply [:fit [[(pattern-for "a") q lifecycle/fit-yes]]])
(def fitted (assoc fresh :trail [[:fitted (note-for "a" q) :fits #{}]]))
(defn fit-first [i]
  (let [result (whole/click i (constantly fit-reply) 1)]
    (assoc i :saved (:store result) :patterns {"a" (get-in result [:record :trace :patterns])})))
(def v2 [:fill q evidence [] nil])
(def before-hole
  {:id "initial" :place {:reading reading :span [0 0]}
   :resolver {:kind :agent :identity "agent"} :typing {:kind :untyped}})
(def typed-hole (assoc before-hole :typing {:kind :typed :statement q}))
(def typed
  {:mission (assoc-in (:mission fresh) [:rows 0 :hole] typed-hole)
   :splits []
   :trail [[:fitted (note-for "a" q) :fits #{}]
           [:typing {:before before-hole :observation (local/expected-observation q :adequate ["name" "name-v1"])
                     :prior-adequate 1/2 :posterior-adequate 9/10
                     :threshold {:owner "joe" :value 4/5} :after typed-hole} #{} :adequate #{} #{} ""]]})
(def filled
  {:mission (-> (:mission fresh)
                (assoc-in [:rows 0 :hole] (assoc before-hole :typing {:kind :filled :statement q}))
                (assoc-in [:rows 0 :belief] 9/10))
   :splits []
   :trail (conj (:trail typed) [:fill q evidence 1/2 9/10 [] nil])})

(defn- saved-fit [state]
  (update state :trail conj [:length-reached 1 false false
                             [[:fitted "initial" "hash" ["name" "name-v1"]]] false]))

(defn- saved-typing [state previous]
  (update state :trail conj [:length-reached 1 true false [] previous]))

(defn- typed-in-two-clicks []
  (saved-typing (assoc typed :trail (conj (:trail (saved-fit fitted)) (peek (:trail typed)))) true))

(defn- filled-in-three-clicks []
  (assoc filled :trail (conj (:trail (typed-in-two-clicks)) (peek (:trail filled)))))

(deftest named-field
  ;; WholeClickUnnamed.named_field. Main's named-only record and store.
  (let [source (assoc raw :roster [a] :budget 39
                      :pub {:ref {:path "run" :sha256 "hash"}
                            :candidates ["a"] :sources [["a" pin]]})
        i (assoc input :raw source)
        result (whole/click i (constantly fit-reply) 1)
        record (get-in result [:record :run :record])
        g (get-in record [:alternatives 0 :g])]
    (is (encloses? g 1.21156422448772))
    (is (encloses? (:stop-g record) (Math/log (/ 223.0 30))))
    (is (= {:ref {:path "run" :sha256 "hash"}
            :account [{:row a :status :candidate :remaining ["x"]}]
            :counts [1 0 0 0 0 0 0] :support [[0 1] [1 0] [2 0] [3 0] [4 0]]
            :profiles [[[0] [1]]] :original 24 :added 15 :budget 39
            :stop-g (:stop-g record)
            :rows [{:index 0 :patterns [:only-what-can-start-now] :steps [:ready-gate]
                    :survivors [1] :tied [1] :ordered false :rank false}]
            :alternatives [{:pair [0 1] :link [:single "x"] :reading [:prior 3/5]
                            :chance 2/3 :key [3/5 :focused true 1] :preference feasibility/preference
                            :risk (update-vals g #(+ % 1/4))
                            :novelty 1/4 :g g}]
            :comparison {:masses [{:lo 1 :hi 1}] :eligible #{0} :tied #{[1 [0]]} :used nil}
            :outcome {:receipt [39 39] :outcome :chosen :alternative [1 [0]]
                      :indices #{0} :tied #{[1 [0]]} :used nil}
            :ranking [1 2 false false 1 [[0 g]]]}
           (dissoc record :outside-lean-record)))
    (is (= {"a" (saved-fit fitted)} (:store result)))
    (is (= [:work "a" [:fit-row "initial"]] (whole/kind (:record result))))
    (is (:valid? (whole/check i 1 result)))))

(deftest mixed-record-check
  ;; WholeClickUnnamed.weights, comparison and explain. An interval
  ;; touching zero is insufficient for a member with zero habit.
  (let [result (run/run raw :wide)
        uniform (assoc-in result [:record :outside-lean-record :trial :step 0 :E 1 :value] 1)
        positive (assoc-in result [:record :comparison :masses 1] {:lo 0 :hi 1/10000000000})
        ;; Reconstruct the old single-candidate run, restoring b's old
        ;; disposition in place of the empty-set control.
        old (-> (run/run (assoc raw :roster [e a empty-b]))
                (assoc :mission-list :wide)
                (assoc-in [:record :mission-list] :wide)
                (assoc-in [:record :account 1] {:row b :status :no-benefit-stated :remaining []})
                (assoc-in [:record :counts] [1 1 0 0 0 1 0]))]
    (is (:valid? (run/check raw result :wide)))
    (doseq [[forged field] [[uniform :live] [positive :trial] [old :account]]]
      (let [check (run/check raw forged :wide)]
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
        empty-feed (fed-values (whole/feed {} raw))
        expected (assoc empty-feed :roster [e finished-a b] :pending #{"a"}
                        :feasible {"a" 18/19 "b" 2/3 "e" 2/3}
                        :feasibility-readings {"a" [{:kind :fill :key [:fill "initial" (second (peek (:trail filled)))
                                                                     (:artifact-revision evidence)]
                                                  :value :passing-witness}]
                                               "b" [] "e" []})]
    (is (= {"a" 2/3 "b" 2/3 "e" 2/3} (:feasible empty-feed)))
    (is (= feasibility/preference (:preference empty-feed)))
    (is (= e (whole/mark {} e) (whole/mark store e)))
    (is (= a (whole/mark {"a" typed} a)))
    (is (= finished-a (whole/mark store a)))
    (is (= expected (fed-values (whole/feed store raw)) (fed-values (whole/feed store expected))))
    (is (= (assoc supplied :raw expected) (update (whole/ready supplied) :raw fed-values)))
    (is (= empty-feed (fed-values (:raw (whole/ready input)))))
    (let [second-input (assoc input :saved {"a" typed})]
      (is (= (assoc empty-feed :pending #{"a"}) (fed-values (:raw (whole/ready second-input))))))))

(defn replies [_ _ action]
  (case (first action)
    :fit-row fit-reply
    :type-hole v1
    :attempt-fill v2))

(defn misses [saved view action]
  (if (= :attempt-fill (first action))
    [:fill q (assoc evidence :value :recorded-mismatch) [] nil]
    (replies saved view action)))

(def alternative (assoc (pattern-for "a") :pattern (:pattern local/alt)))

(defn written-run [saved _ action]
  (case (first action)
    :fit-row (if (empty? (:trail saved)) local/none-answer [:fit [[alternative q lifecycle/fit-yes]]])
    :write-pattern [:supply [(local/draft alternative)]]
    :type-hole [:typing alternative q "adequacy-review" :adequate #{} ""]
    :attempt-fill v2))

(deftest fixture-clicks
  ;; WholeClick.Example.fixture_click1, fixture_click2 and checkpoint.
  (let [source (assoc raw :roster [e a empty-b] :budget 39)
        i (assoc input :raw source)
        result (round-trip (whole/click i replies))
        record (:record result)
        trace (:trace record)
        moves [{:action [:fit-row "initial"] :verdict fit-reply :before fresh :after fitted}
               {:action [:type-hole "initial" ["name" "name-v1"]] :verdict v1 :before fitted :after typed}
               {:action [:attempt-fill "initial"] :verdict v2 :before typed :after filled}]]
    (is (= {:value 4 :reason "Fit, type, attempt, one more move. Provisional."} whole/planned-length))
    (is (= {:kind :work :run (run/run (:raw (whole/ready i))) :id "a" :action [:fit-row "initial"] :length 4
            :plan-ties 0 :hole-ties 0 :tie-order :listed-order
            :trace {:moves (mapv #(assoc % :plan-ties [] :hole-ties []) moves)
                    :plan-ties 0 :hole-ties 0 :tie-order :listed-order
                    :last filled :view local/view :ending :delivered :list-issue :no-list
                    :patterns [(pattern-for "a")]}}
           (update record :trace dissoc :decisions)))
    (is (= (mapv :action moves) (mapv :action (:decisions trace))))
    (is (every? true? (map #(move/certificates-valid? local/view (:before %1) 4 %2)
                           moves (:decisions trace))))
    (is (= {"a" filled} (:store result) (whole/store' i replies)))
    (doseq [[k expected] (map-indexed vector [{} {"a" fitted} {"a" typed} {"a" filled} {"a" filled}])]
      (is (= expected (whole/store-at {} record k)))
      (is (= [expected (get expected "a" fresh) local/view]
             (whole/replay "a" (take k (map (juxt :action :verdict) moves)) {} fresh local/view))))
    (is (= {:valid? true :failures #{}} (whole/check i result)))
    (with-redefs [whole/plan (fn [& _] (throw (ex-info "Unexpected choice" {})))]
      (is (= [{"a" filled} filled local/view]
             (whole/replay "a" (map (juxt :action :verdict) moves) {} fresh local/view))))))

(deftest recorded-verdict-count-and-order
  ;; Failure sets recorded on 70bb780dd. The third move is the fill.
  (let [result (whole/click input replies)
        trace (get-in result [:record :trace])
        moves (:moves trace)
        interrupted #{:decisions :moves :last :outside-lean :ending}
        swapped (-> moves
                    (assoc-in [0 :verdict] (get-in moves [1 :verdict]))
                    (assoc-in [1 :verdict] (get-in moves [0 :verdict])))]
    (is (= 3 (count moves)))
    (doseq [[changed failures] [[(conj moves (assoc (last moves) :verdict :nothing)) #{:moves}]
                                [(pop moves) interrupted]
                                [swapped interrupted]]]
      (let [bad (assoc trace :moves changed)
            expected (if (= failures interrupted)
                       (into failures #{:store :trace :reason :kind :lean-record?})
                       (conj failures :trace))]
        (is (= {:valid? false :failures failures}
               (whole/check-trace 4 fresh local/view bad)))
        (is (= {:valid? false :failures expected}
               (whole/check input (assoc-in result [:record :trace] bad))))))))

(deftest recorded-answers-follow-the-prefix
  (let [moves [{:verdict fit-reply} {:verdict v1}]]
    (is (= v1 (#'whole/recorded-verdict moves 1)))
    (is (= fit-reply (#'whole/recorded-verdict moves 0)))
    (is (= v1 (#'whole/recorded-verdict moves 1)))
    (is (nil? (#'whole/recorded-verdict moves 2)))
    (is (nil? (#'whole/recorded-verdict moves 3)))))

(deftest already-delivered
  ;; WholeClick.Example.fixture_click3, before the next layer 1 feed.
  (let [d (assoc (whole/decide input) :before filled :action :done :decision {:kind :held-already})
        record (whole/complete d (fn [& _] (throw (ex-info "Unexpected reply" {}))))]
    (is (= :done (:action record)))
    (is (= {:moves [] :decisions [] :last filled :view local/view :ending :delivered :list-issue :no-list
            :patterns [] :plan-ties 0 :hole-ties 0 :tie-order :listed-order} (:trace record)))
    (is (= {"a" filled} (whole/store-at {"a" filled} record 4)))))

(def reason [["initial" [:not-better]]])
(def returned [:returned reason])

(defn- local-return
  "WholeClick.repeatedReturn and WorkerReport.resumed. Inspect the local
   plan separately from the next mission choice, then close that trace."
  [saved]
  (let [trace (whole/drive misses 4 saved local/view)]
    (is (= returned (:ending trace)))
    (is (= [] (:moves trace)))
    (is (:valid? (whole/check-trace 4 saved local/view trace)))
    (get (whole/close-store {"a" saved} "a" trace 4) "a")))

(defn- old-return-refused [saved]
  (let [old (assoc-in saved [:trail 3] returned)
        decision (whole/decide (assoc input :saved {"a" old}))]
    (is (= :outside-lean (:kind decision)))
    (is (= [:missing-held-result "a" 3] (get-in decision [:run :refusal])))
    (is (= decision (round-trip decision)))))

(deftest failed-run
  ;; failedRun, shortStop and repeatedReturn. A return consumes no move.
  (let [result (whole/click input misses)
        trace (get-in result [:record :trace])]
    (is (= [:fit-row :type-hole :attempt-fill] (mapv (comp first :action) (:moves trace))))
    (is (= [false false true] (mapv whole/held-result? (:moves trace))))
    (is (= returned (:ending trace)))
    (is (:valid? (whole/check-trace 4 fresh local/view trace)))
    (is (= :stop (get-in trace [:end-decision :decision :selected])))
    (is (= 1/10 (lifecycle/prior (:last trace) [:attempt-fill "initial"])))
    (is (= (lifecycle/append-return (:last trace) reason true) (get-in result [:store "a"])))
    (is (= [(pattern-for "a")] (:patterns trace)))
    (let [saved (get-in result [:store "a"])
          entry [:returned reason false]
          again (local-return saved)
          third (local-return again)]
      (is (= (conj (:trail (:last trace)) [:returned reason true] entry entry)
             (:trail third)))
      (is (= (conj (:trail saved) entry) (:trail again)))
      (old-return-refused saved))
    (doseq [bad [[:returned reason false] [:returned reason]]]
      (is (false? (:valid? (whole/check input (assoc-in result [:store "a" :trail 3] bad))))))
    (doseq [[k expected] [[0 {}] [1 {"a" fitted}] [2 {"a" typed}] [3 (:store result)] [4 (:store result)]]]
      (is (= expected (whole/store-at {} (:record result) k))))
    (is (false? (:valid? (whole/check input (assoc-in result [:store "a"] (:last trace))))))
    (is (:valid? (whole/check input result)))))

(deftest written-then-delivered
  ;; writtenThenDelivered. A fresh library lacks the supplied key.
  (let [trace (whole/drive written-run 4 fresh local/view)
        again (whole/drive written-run 4 (:last trace) (:view trace) (:patterns trace))
        before-type (get-in trace [:moves 2 :after])]
    (is (= [[:fit-row "initial"] [:write-pattern "initial"] [:fit-row "initial"]
            [:type-hole "initial" ["name-alt" "name-v2"]]] (mapv :action (:moves trace))))
    (is (= [:length-reached 4] (:ending trace)))
    (is (= [false false false false] (mapv whole/held-result? (:moves trace))))
    (is (= local/enlarged (:view trace)))
    (is (= [alternative alternative] (:patterns trace) (:patterns again)))
    (is (= [:fit-row "initial"] (:selected (lifecycle/choose local/view (get-in trace [:moves 1 :after])))))
    (is (= [[:attempt-fill "initial"]] (mapv :action (:moves again))))
    (is (= :delivered (:ending again)))
    (is (:valid? (whole/check-trace 4 fresh local/view trace)))
    (is (:valid? (whole/check-trace 4 (:last trace) (:view trace) (:patterns trace) again :no-list)))
    (is (= [[:fit-row "initial"] :stop] (lifecycle/actions local/view before-type)))
    (is (= [[:attempt-fill "initial"] :stop] (lifecycle/actions local/view (:last trace))))
    (let [result (whole/click input written-run)]
      (is (= [:length-reached 4 true false [] false] (peek (get-in result [:store "a" :trail]))))
      (is (:valid? (whole/check input result))))))

(deftest bounded
  ;; emptySupply, refusedRun, bounded, lengthExact and shortStop.
  (let [empty-view {:text "" :text-hash "hash" :library []}
        requested (assoc fresh :trail [[:none-fits (assoc (second local/none-answer) :row "initial")]])
        keys [["0" "0"] ["1" "1"] ["2" "2"] ["3" "3"]]
        four (assoc local/view :library (mapv local/listing keys))
        declines (fn [s _ _] [:fit [[(assoc (pattern-for "a") :pattern (keys (count (:trail s)))) q local/negative-fit]]])]
    (doseq [n (range 5)]
      (let [empty (whole/drive (constantly [:supply []]) n requested empty-view)
            declined (whole/drive declines n fresh four)]
        (is (= (repeat n [:write-pattern "initial"]) (map :action (:moves empty))))
        (is (= (inc n) (count (:trail (:last empty)))))
        (is (= (repeat n [:fit-row "initial"]) (map :action (:moves declined))))
        (is (= (take n keys) (map :pattern (:patterns declined))))
        (is (= (mapv second (take n keys)) (lifecycle/answered "initial" "hash" (:last declined))))
        (is (= [:length-reached n] (:ending empty) (:ending declined))))
      (doseq [[reply early] [[replies :delivered] [misses returned] [written-run nil]]]
        (let [result (whole/click input reply n)
              trace (get-in result [:record :trace])
              expected (cond
                         (and (= early :delivered) (>= n 3)) :delivered
                         (and (= early returned) (> n 3)) returned
                         :else [:length-reached n])]
          (is (= (if early (min n 3) n) (count (:moves trace))))
          (is (= expected (:ending trace)))
          (is (:valid? (whole/check input n result))))))))

(deftest choice-order
  ;; drive consults neither the chooser nor the reply at zero length.
  (let [choose move/decide-move
        choices (atom [])
        calls (atom [])]
    (with-redefs [lifecycle/choose (fn [& _] (throw (ex-info "Old chooser" {})))
                  move/decide-move (fn [view saved patterns horizon & [readings]]
                                     (swap! choices conj [(count (:trail saved)) horizon])
                                     (choose view saved patterns horizon readings))]
      (let [reply (fn [s v a] (swap! calls conj a) (replies s v a))]
        (is (= [:length-reached 0] (:ending (whole/drive reply 0 fresh local/view))))
        (is (= :delivered (:ending (whole/drive reply 0 filled local/view))))
        (is (= [] @choices @calls))
        (let [result (whole/click input reply)]
          (is (= :delivered (get-in result [:record :trace :ending])))
          (is (= [[0 4] [1 4] [2 4]] @choices))
          (reset! choices [])
          (is (:valid? (whole/check input result)))
          (is (= [[0 4] [1 4] [2 4]] @choices)))
        (is (= [[:fit-row "initial"] [:type-hole "initial" ["name" "name-v1"]]
                [:attempt-fill "initial"]] @calls))))))

(deftest three-passages-through-whole-click
  ;; LifecycleClick.SavedOn, clickKeeps and resume_run. A supplied
  ;; multi-fact fit on the ordinary whole-click start, with three citations.
  (let [v (-> v1
              (assoc-in [1 :square] {:if #{0} :however #{1} :because #{2} :then #{"a" 3 4}})
              (assoc-in [1 :cite] {0 {:start-byte 0 :end-byte 6}
                                        1 {:start-byte 7 :end-byte 14}
                                        2 {:start-byte 15 :end-byte 21}}))
        i (assoc input :view (constantly (assoc local/view :text "First.\nSecond.\nThird.")))
        fitted-input (assoc i :patterns {"a" [(second v)]}
                            :saved (:store (whole/click i (constantly [:fit [[(second v) q lifecycle/fit-yes]]]) 1)))
        one (whole/click fitted-input (constantly v) 1)
        store (:store one)
        restored (edn/read-string (pr-str store))
        next-input (assoc i :saved restored)
        two (whole/click next-input (constantly v2) 1)]
    (is (= {"initial" #{"a" 3 4}} (get-in store ["a" :mission :want-of])))
    (is (= :typed (get-in store ["a" :mission :rows 0 :hole :typing :kind])))
    (is (= v (get-in one [:record :trace :moves 0 :verdict])))
    (is (= store restored))
    (is (= two (whole/click (assoc i :saved store) (constantly v2) 1)))
    (is (= [:attempt-fill "initial"] (get-in two [:record :action])))
    (is (= :delivered (get-in two [:record :trace :ending])))
    (is (= {"initial" #{"a" 3 4}} (get-in two [:store "a" :mission :want-of])))
    (is (:valid? (whole/check fitted-input 1 one)))
    (is (:valid? (whole/check next-input 1 two)))))

(deftest fixture-click3
  ;; WholeClickUnnamed.Example.accounts, costs, resultLone, resultLast,
  ;; fixture_click3, only_b, unnamed_today and firstAction.
  (let [before (-> fresh (assoc-in [:mission :entry :id] "b")
                   (assoc-in [:mission :entry :link] nil)
                   (assoc-in [:mission :want-of "initial"] #{"b"}))
        lone [{:row b :status :candidate :remaining []}]
        last-account (into [{:row finished-a :status :delivered :remaining ["x"]}]
                           (conj lone {:row e :status :delivered :remaining []}))]
    (doseq [[i account]
            [[(assoc input :saved {"a" filled}) last-account]
             [(assoc input :raw only-b) lone]]]
      (let [result (round-trip (whole/click i (fn [& _] (throw (ex-info "Unexpected work" {}))) 1))
            ordinary (get-in result [:record :run :record])
            {:keys [decision naming? row]} (naming/naming-choice i)
            selection (:run decision)
            record (:record selection)]
        (is (= :no-mission (get-in result [:record :kind])))
        (is (nil? (whole/lookup i 1)))
        (is (= (mapv #(if (= b (:row %)) (assoc % :status :no-benefit-stated) %) account)
               (:account ordinary)))
        (is (empty? (:alternatives ordinary)))
        (is (= (:saved i) (:store result) (whole/store' i (constantly :nothing) 1)))
        (is (= {:valid? true :failures #{}} (whole/check i 1 result)))
        (is (true? naming?))
        (is (= b row (:row decision)))
        (is (= :work (:kind decision)))
        (is (= before (:before decision)))
        (is (= [:fit-row "initial"] (:action decision)))
        (is (= [(get-in before [:mission :rows 0]) :name-benefit]
               (start/starting-hole (:start decision))))
        (is (= account (:account record)))
        (is (= [39 120] (get-in record [:outcome :receipt])))
        (is (= {:masses [{:lo 1 :hi 1}] :eligible #{0} :tied #{[1 [3]]} :used nil}
               (:comparison record)))
        (is (= [[0 1]] (mapv :pair (:alternatives record))))
        (is (= 1 (run/selected selection)))
        (is (nil? (get-in record [:comparison :used])))))))

(deftest original-budget
  ;; WholeClickUnnamed.Example.originalBudget.
  (let [source (assoc raw :budget 39)
        result (run/run source :wide)
        ordinary (run/run source)]
    (is (= 1 (run/selected ordinary)))
    (is (= [39 39] (get-in ordinary [:record :outcome :receipt])))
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
        one (whole/click (fit-first i) (constantly v1) 1)
        second-input (assoc i :saved (:store one))
        two (whole/click second-input (constantly v2) 1)
        next-input (assoc i :saved (:store two))
        fed (:raw (whole/ready next-input))
        three (whole/click next-input (constantly fit-reply) 1)
        selection (get-in three [:record :run])
        record (:record selection)]
    (doseq [result [one two]]
      (is (= "a" (get-in result [:record :id])))
      (is (= {:row d :status [:waiting "x"] :remaining ["w"]}
             (get-in result [:record :run :record :account 2]))))
    (is (= {"a" (typed-in-two-clicks)} (:store one)))
    (is (= {"a" (filled-in-three-clicks)} (:store two)))
    (is (= [d e finished-a empty-b] (:roster fed)))
    (is (false? ((:stated fed) "x")))
    (is (menu/held? (:stated fed) (:roster fed) "x"))
    (is (= d (whole/lookup next-input 1) (:row (whole/decide next-input))))
    (is (= {:row d :status :candidate :remaining ["w"]} (get-in record [:account 2])))
    (is (= [[0 1]] (mapv :pair (:alternatives record))))
    (is (= [39 39] (get-in record [:outcome :receipt])))
    (is (= [:prior 3/5] (get-in record [:alternatives 0 :reading])))
    (is (encloses? (get-in record [:alternatives 0 :g]) 1.21156422448772))
    (is (= 1 (run/selected selection)))
    (is (= [:work "d" [:fit-row "initial"]] (whole/kind (:record three))))
    (is (= [] (get-in three [:record :trace :moves 0 :before :trail])))
    (is (= 1/2 (get-in three [:record :trace :moves 0 :before :mission :rows 0 :belief])))
    ;; The reply cites a's fact, so d has no usable new fit.
    (is (= {"a" (filled-in-three-clicks)
            "d" (update (get-in three [:record :trace :last]) :trail conj
                        [:length-reached 1 false false [] false])}
           (:store three)))
    (is (= {:valid? true :failures #{}} (whole/check next-input 1 three)))
    (is (= raw4 (:raw next-input)))
    (is (= {"a" (filled-in-three-clicks)} (:saved next-input)))))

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
  (let [one (whole/click (fit-first input) (constantly v1) 1)
        two (whole/click (assoc input :saved (:store one)) (constantly v2) 1)
        fed (:raw (whole/ready (assoc input :raw three :saved (:store two))))
        before (:account (run/dispose three))
        after (:account (run/dispose fed))
        permuted (update three :roster reverse)
        old (fn [_ target] (if (= target 2) :focus :useful-elsewhere))
        result (run/run fed)
        stale (with-redefs [run/numbered (fn [_ _] old)] (run/run fed))
        score #(get-in % [:record :alternatives 0 :g])]
    (is (= {"a" (filled-in-three-clicks)} (:store two)))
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
    (is (encloses? (score result) 1.21156422448772))
    ;; Both benefit branches are unrelated. The remaining third is stop-the-line.
    (is (encloses? (score stale) 2.619396778279906))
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
        one (whole/click (fit-first input) (constantly v1) 1)
        two (whole/click (assoc input :saved (:store one)) (constantly v2) 1)
        next-input (assoc i :saved (:store two))
        fed (:raw (whole/ready next-input))]
    (is (= before (:account (run/dispose raw-peer))))
    (is (= {"a" (filled-in-three-clicks)} (:store two)))
    (is (= [f e finished-a empty-b] (:roster fed)))
    (is (= after (:account (run/dispose fed))))
    (doseq [v [v1 v2 :nothing]]
      (let [result (whole/click next-input (constantly v) 1)
            selection (get-in result [:record :run])
            record (:record selection)]
        (is (= after (:account record)))
        (is (= [1 2 0 0 0 0 1] (:counts record)))
        (is (= [[0 1]] (mapv :pair (:alternatives record))))
        (is (= [39 39] (get-in record [:outcome :receipt])))
        (is (= 1 (run/selected selection)))
        (is (= [:work "f" [:fit-row "initial"]] (whole/kind (:record result))))
        (is (= [] (get-in result [:record :trace :moves 0 :before :trail])))
        (is (= (filled-in-three-clicks) (get-in result [:store "a"])))
        (is (:valid? (whole/check next-input 1 result)))))))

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
      (let [result (whole/click saved (constantly v) 1)]
        (is (= [:work "b" [:fit-row "initial"]] (whole/kind (:record result))))
        (is (= filled (get-in result [:store "a"])))
        (is (:valid? (whole/check saved 1 result)))))))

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
             [(assoc raw :budget 38) :finished [:over-budget 39 38]]
             [(assoc raw :roster [e a empty-b] :stated (constantly true)) :finished :abstain-empty-field]
             [(assoc raw :roster [e a empty-b] :store {"a" {[:capability false :none] 1}}) :finished :stop-epoch]
             [(assoc pair :pending #{"b"}) :finished [:draw]]]]
      (let [i (assoc input :raw source :saved store
                     :text (fn [_] (throw (ex-info "Unexpected text read" {}))))
            {:keys [record] :as result} (whole/click i (constantly v1) 1)
            selection (:run record)]
        (is (= {:kind :no-mission :run (run/run (whole/feed store source))} record))
        (is (= stage (:stage selection)))
        (is (= ending (or (:why selection) (get-in selection [:record :outcome :refusal])
                          (get-in selection [:record :outcome :outcome]))))
        (is (= store (:store result)))
        (is (= {:valid? true :failures #{}} (whole/check i 1 result)))))))

(deftest after-first-and-peers
  ;; WholeClickDelivered.Example.afterFirst, Peers.nextInput and readings.
  ;; WholeClickEvidence.Peers.value, scores, tiedMass, lower and nextChoice.
  (let [base (assoc raw-peer :relation (constantly [:other 0]) :budget 92)
        first-click (whole/click (fit-first input) (constantly v1) 1)
        changed (whole/feed (:store first-click) base)
        before (run/run (whole/feed {} base))
        after (run/run changed)
        initial (get-in before [:record :alternatives])
        next-rows (get-in after [:record :alternatives])
        value {3/5 1.7312774181398245 5/7 1.6974016770001583}]
    (is (= (assoc (fed-values (whole/feed {} base)) :pending #{"a"}) (fed-values changed)))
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
    (is (= (fed-values (whole/feed {} raw)) (fed-values (whole/feed {"a" fresh} raw))))
    (is (= (fed-values undated) (fed-values (whole/feed {"a" typed} undated))))))

(deftest refused-typing-failed-fill-and-partial-fill
  ;; WholeClickEvidence.refusedTyping, failedFill, partialFill, operatorAnswer.
  (let [refused (:saved (lifecycle/click local/view fitted (assoc v1 4 :inadequate)))
        failed (:saved (lifecycle/click local/view typed [:fill q (assoc evidence :value :recorded-mismatch) [] nil]))
        other (assoc-in (first (get-in fresh [:mission :rows])) [:hole :id] "other")
        two (-> typed (update-in [:mission :rows] conj other)
                (assoc-in [:mission :want-of "other"] #{"a"}))
        partial (:saved (lifecycle/click local/view two v2))]
    (is (= :inadequate (get-in refused [:trail 1 1 :observation :verdict])))
    (is (not= fresh refused))
    (is (= (fed-values (whole/feed {"a" fresh} raw)) (fed-values (whole/feed {"a" refused} raw))))
    (is (= :fill (first (peek (:trail failed)))))
    (is (not= typed failed))
    (is (= 2/3 ((:feasible (whole/feed {"a" typed} raw)) "a")))
    (is (= 2/11 ((:feasible (whole/feed {"a" failed} raw)) "a")))
    (is (= :filled (get-in partial [:mission :rows 0 :hole :typing :kind])))
    ;; LifecycleClick.sharedGoal. One fill settles both rows here.
    (is (lifecycle/delivered partial))
    (is (= finished-a (whole/mark {"a" partial} a)))
    (is (= :untyped (get-in partial [:mission :rows 1 :hole :typing :kind])))
    (let [i (assoc-in input [:raw :roster 2] named-b)]
      (is (= named-b (:row (whole/decide (assoc i :saved {"a" partial}))))))
    ;; A separate outstanding goal still gives WholeClickEvidence.partialFill.
    (let [distinct-goals (assoc-in two [:mission :want-of "other"] #{:other})
          open (:saved (lifecycle/click local/view distinct-goals v2))]
      (is (false? (lifecycle/delivered open)))
      (is (= 2/3 ((:feasible (whole/feed {"a" distinct-goals} raw)) "a")))
      (is (= 18/19 ((:feasible (whole/feed {"a" open} raw)) "a"))))
    (is (= (fed-values (whole/feed {"a" typed} raw))
           (fed-values (whole/feed {"a" (update typed :trail conj [:answer :accepted])} raw))))))

(deftest errors-preserve-store
  ;; Failure, complete and store'. Error cases retain their RunRecord.
  (let [store {"a" (assoc-in fresh [:mission :entry :id] "b")}
        stale (assoc input :saved store :text (constantly (assoc reading :content-sha256 "updated")))
        wrong (assoc input :saved store)]
    (doseq [[i why] [[stale [:stale-reading "a"]] [wrong [:wrong-saved-id "a"]]]]
      (let [result (whole/click i (constantly v1) 1)]
        (is (= {:kind :error :run (run/run (:raw (whole/ready i))) :why why} (:record result)))
        (is (= store (:store result) (whole/store' i (constantly v1) 1)))
        (is (= {:valid? true :failures #{}} (whole/check i 1 result)))))
    (let [selection (run/run raw)]
      (doseq [why [[:missing-target 2] [:empty-set "a"] [:missing-pin "a"]]]
        (let [d {:kind :error :run selection :why why}]
          (is (= d (whole/complete d (constantly v2) 1))))))))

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
        (let [result (whole/click i (constantly v) 1)]
          (is (= [:work "a" [:fit-row "initial"]] (whole/kind (:record result))))
          (is (= others (dissoc (:store result) "a"))))))
    (is (= [i i i] @seen))
    (is (= [:work "a" [:fit-row "initial"]] (whole/kind (whole/decide i))))
    (is (= (assoc others "a" (saved-fit fitted)) (:store (whole/click i (constantly fit-reply) 1))))))

(deftest outside-lean
  (let [store {"a" typed}]
    (doseq [[source reason] [[{:refusal [:reader "unreadable"]} [:layer-1 :reader [:reader "unreadable"]]]
                             [(assoc raw :class-limit 0) [:layer-1 :class-limit [:class-limit 1 0]]]]]
      (let [i (assoc input :raw source :saved store)
            result (whole/click i (constantly v1) 1)]
        (is (= {:kind :outside-lean :lean-record? false :reason reason}
               (dissoc (:record result) :run)))
        (is (= store (:store result)))
        (is (false? (:valid? (whole/check i 1 result))))))
    (let [i (assoc input :saved store)
          result (whole/click i (constantly [:typing {}]) 1)]
      (is (= {:kind :outside-lean :lean-record? false :reason :invalid-verdict}
             (select-keys (:record result) [:kind :lean-record? :reason])))
      (is (= store (:store result))))
    (with-redefs [step/run-trial (constantly {:refusal [:trial :invalid-certificate]})]
      (let [result (whole/click (assoc input :saved store) (constantly v2) 1)]
        (is (= {:kind :outside-lean :lean-record? false
                :reason [:plan-refusal [:plan [:attempt-trial [:trial :invalid-certificate]]]]}
               (dissoc (:record result) :run)))
        (is (= store (:store result)))))))

(deftest edited-record-and-store
  (let [result (whole/click input replies)]
    (doseq [[path value field] [[[:record :trace :moves 0 :verdict] :nothing :moves]
                                [[:record :trace :moves 1 :after] fresh :moves]
                                [[:record :trace :ending] returned :ending]
                                [[:record :trace :patterns] [] :patterns]
                                [[:record :trace :moves 0 :plan-ties] [local/fitting :hand-over] :moves]
                                [[:record :trace :decisions 0 :action] local/fill :decisions]
                                [[:record :trace :moves] (subvec (get-in result [:record :trace :moves]) 0 2) :moves]
                                [[:record :length] 5 :length]
                                [[:record :trace :last] typed :last]
                                [[:record :trace :view :library] [] :view]
                                [[:record :id] "b" :id]
                                [[:record :run :record :added] 16 :run]
                                [[:record :trace :decisions 0 :decision :plan :plans 0 :full-g :lo] 0 :decisions]
                                [[:record :trace :decisions 0 :decision :plan :certificate :run] :invalid :certificate]
                                [[:store "a" :mission :rows 0 :belief] 1/10 :store]]]
      (let [check (whole/check input (assoc-in result path value))]
        (is (false? (:valid? check)))
        (is (contains? (:failures check) field))))))

(deftest interrupted-run
  (let [malformed (fn [_ _ action] (if (= :fit-row (first action)) fit-reply [:typing {}]))
        result (whole/click input malformed)]
    (is (= :invalid-verdict (get-in result [:record :reason])))
    (is (= :outside-lean (get-in result [:record :kind])))
    (is (= 1 (count (get-in result [:record :trace :moves]))))
    (is (= {"a" fitted} (:store result)))
    (is (false? (:valid? (whole/check input result)))))
  (let [choose whole/plan]
    (with-redefs [whole/plan (fn [saved view patterns]
                               (if (empty? (:trail saved))
                                 (choose saved view patterns)
                                 {:refusal :uncertified}))]
      (let [result (whole/click input replies)]
        (is (= [:plan-refusal :uncertified] (get-in result [:record :reason])))
        (is (= {"a" fitted} (:store result)))
        (is (= 1 (count (get-in result [:record :trace :moves]))))))))

(deftest titles-pass-beside-raw
  (let [titles {"x" "The benefit"}
        i (with-redefs [inputs/read-inputs! (constantly {:inputs raw :titles titles})]
            (readings/read-input! {} {}))
        supplied (assoc i :text (constantly reading) :view (constantly local/view))]
    (is (= titles (:titles i)))
    (is (= raw (:raw i)))
    (is (= (whole/decide input) (whole/decide supplied)))
    (is (= (whole/click input (constantly v2) 1) (whole/click supplied (constantly v2) 1)))))

(deftest whole-click-keeps-file-readers-at-the-edge
  (let [header (edn/read-string (slurp "src/futon2/aif/wm/whole_click.clj"))
        clauses (remove string? (drop 2 header))
        libraries (map first (rest (first clauses)))]
    (is (= [:require] (mapv first clauses)))
    (is (not-any? '#{futon2.aif.wm.click-readings
                     futon2.aif.wm.host-reads
                     futon2.aif.wm.mission-inputs
                     futon2.aif.wm.pattern-catalogue}
                  libraries))))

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
        (let [i (readings/read-input! {} store)]
          (is (= {:source source :content-sha256 (:sha256 source) :receipt (get-in raw [:pub :ref])}
                 ((:text i) "a")))
          (is (= :work (:kind (whole/decide i))))
          (spit file "Status: OPEN\nchanged" :encoding "UTF-8")
          (let [changed (whole/click i (constantly v2) 1)]
            (is (= [:stale-reading "a"] (get-in changed [:record :why])))
            (is (= store (:store changed))))
          (Files/delete path)
          (let [refusal {:refusal [:mission-reading-unavailable "a"]}]
            (is (= refusal (readings/read-text "a" source (get-in raw [:pub :ref]))))
            (is (= refusal ((:text i) "a")))
            (is (= refusal ((:view i) "a"))))
          (let [missing (whole/click i (constantly v2) 1)]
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
                                             {:patterns [(assoc local/sample-parts :id "p" :hash "h")]})]
        (let [i (readings/click-input (assoc-in raw [:pub :sources] [["a" source] ["b" source]]) {})]
          (is (zero? @calls))
          (is (= [(local/listing ["p" "h"])] (:library ((:view i) "a")) (:library ((:view i) "b"))))
          (is (= 1 @calls))))
      (finally (.delete file)))))

(deftest reader-refusal
  (with-redefs [inputs/read-inputs! (constantly {:refusal [:field :links-unread]})]
    (let [i (readings/read-input! {} {"a" fresh})
          result (whole/click i (constantly v1) 1)]
      (is (= [:layer-1 :reader [:field :links-unread]] (get-in result [:record :reason])))
      (is (= {"a" fresh} (:store result)))
      (is (false? (get-in result [:record :lean-record?]))))))

(deftest two-facts
  ;; WholeClick.Example.TwoFacts.firstMove, secondMove, both, whole and
  ;; WholeClickDelivered.TwoFacts.once. The first row waits for "other".
  (let [other (-> (get-in typed [:mission :rows 0])
                  (assoc-in [:hole :id] "other")
                  (assoc-in [:hole :typing :statement] "Show the other fact"))
        initial (-> typed
                    (assoc :trail [])
                    (assoc-in [:mission :rows 0 :needs] ["other"])
                    (update-in [:mission :rows] conj other)
                    (assoc-in [:mission :want-of] {"initial" #{true} "other" #{false}}))
        i (assoc input :saved {"a" initial} :fact #(= "a" %)
                 :view (constantly (assoc local/view :library [])))
        reply (fn [_ _ action]
                (if (= [:attempt-fill "other"] action)
                  [:fill "Show the other fact" (assoc evidence :hole-id "other") [] nil]
                  v2))
        result (whole/click i reply 4)
        trace (get-in result [:record :trace])
        steps (:moves trace)
        last-state (:last trace)
        next-input (assoc (assoc-in i [:raw :roster 2] named-b) :saved (:store result))
        next-run (whole/click next-input (constantly :nothing) 1)]
    (is (= [[:attempt-fill "other"] :stop] (lifecycle/actions local/view initial)))
    (is (nil? (get-in trace [:decisions 0 :tied])))
    (is (= [[:attempt-fill "other"] [:attempt-fill "initial"]] (mapv :action steps)))
    (is (= [#{false} #{true false}] (mapv (comp lifecycle/finish :after) steps)))
    (is (= [false true] (mapv (comp lifecycle/delivered :after) steps)))
    (is (= :delivered (:ending trace)))
    (is (= {"a" last-state} (:store result) (whole/store' i reply 4)))
    (is (= {:valid? true :failures #{}} (whole/check i 4 result)))
    (is (= finished-a (whole/mark (:store result) a)))
    (is (= "b" (get-in next-run [:record :id])))
    (is (= last-state (get-in next-run [:store "a"])))))

(deftest distinct-starting-facts
  ;; ClickInputOn.fact and resumeOn. The reader supplies the id for each
  ;; mission. Filling a does not establish a fact in b's saved mission.
  (let [i (assoc (readings/click-input (assoc-in raw [:roster 2] named-b) {}) :text (constantly reading)
                 :view (constantly local/view))
        first-run (whole/click i replies)
        next-input (assoc i :saved (:store first-run))
        next-decision (whole/decide next-input)
        b-start (:before next-decision)]
    (is (= ["a" "b"] (mapv (:fact i) ["a" "b"])))
    (is (= {"initial" #{"a"}} (get-in first-run [:record :trace :moves 0 :before :mission :want-of])))
    (is (= #{"a"} (lifecycle/finish (get-in first-run [:store "a"]))))
    (is (= "b" (get-in next-decision [:row :id])))
    (is (= {"initial" #{"b"}} (get-in b-start [:mission :want-of])))
    (is (= #{} (lifecycle/finish b-start)))
    (is (= [:fit-row "initial"] (:action next-decision)))
    (is (= {:valid? true :failures #{}} (whole/check i first-run)))))

(deftest saved-fact-is-not-read
  ;; resumeOn uses the saved state even when its goals have grown.
  (let [saved (assoc-in typed [:mission :want-of "initial"] #{:one :two})
        fact (fn [id] (if (= id "a") (throw (ex-info "Saved fact read" {})) id))
        decision (whole/decide (assoc input :saved {"a" saved} :fact fact))]
    (is (= saved (:before decision)))
    (is (= saved (:saved (lifecycle/resume x :different saved))))
    (is (= saved (:saved (lifecycle/resume x nil saved))))
    (is (= {:refusal [:missing-fact "a"]} (lifecycle/resume x nil nil)))
    (is (= {"initial" #{false}} (get-in (lifecycle/resume x false nil) [:saved :mission :want-of])))))

(deftest only-the-chosen-mission-needs-a-fact
  ;; WholeClick.decide reads i.fact row.id for the chosen row alone. A fact
  ;; missing there is a build refusal, outside the total Lean input.
  (doseq [i [(dissoc input :fact) (assoc input :fact {"b" "b"})]]
    (let [calls (atom 0)
          result (whole/click i (fn [& _] (swap! calls inc) :nothing) 1)]
      (is (zero? @calls))
      (is (= :outside-lean (get-in result [:record :kind])))
      (is (= [:missing-fact "a"] (get-in result [:record :reason])))
      (is (= (:saved i) (:store result)))))
  ;; Another mission's fact, missing or the same as this one's, changes nothing.
  (let [expected (whole/click input replies)]
    (doseq [fact [{"a" "a"} (constantly "a")]]
      (is (= expected (whole/click (assoc input :fact fact) replies)))))
  (is (= :no-mission (get-in (whole/click (dissoc (assoc input :raw (assoc raw :roster [])) :fact)
                                          (constantly :nothing) 1)
                             [:record :kind]))))

(deftest counterexample
  ;; WholeClickStartingFact.Example.Conditions.counterexample. Supply
  ;; the list to a fresh mission. The tick remains a quotation.
  (let [start (assoc (lifecycle/fresh-for x #{0 1}) :trail [[:conditions local/judged-list]])
        pattern (pattern-for 0)
        answer (fn [_ _ action]
                 (case (first action)
                   :fit-row [:fit [[pattern "Name" lifecycle/fit-yes]]]
                   :type-hole [:typing pattern "Name" "review" :adequate #{} ""]
                   ;; Conditions.answer supplies pass to every other action.
                   [:fill "Name" evidence [] nil]))
        view (assoc local/view :text "Name required. Proof required. [x] Date recorded.")
        i (assoc input :conditions {"a" local/judged-list} :fact {"a" 0} :view (constantly view))
        result (whole/click i answer)
        trace (get-in result [:record :trace])
        moves (:moves trace)
        fitted (:after (first moves))
        typed (lifecycle/apply view fitted local/typing (answer fitted view local/typing))
        [_ crumb omitted said found covered] (peek (:trail typed))]
    (is (= :no-list (whole/start-issue input "a")))
    (is (= {"initial" #{0}} (get-in (whole/decide (dissoc i :conditions)) [:before :mission :want-of])))
    (is (= start (:before (whole/decide i)) (:before (first moves))))
    (is (= [[:conditions local/judged-list] [:fitted (note-for 0 "Name") :fits #{1}]]
           (get-in moves [0 :after :trail])))
    (is (= #{1} (lifecycle/missing (:after (first moves)) "initial" pattern)))
    (is (= #{0} (lifecycle/part-facts (:after (first moves)) "initial" pattern #{1})))
    (is (= [local/fitting :stop] (lifecycle/actions view fitted)))
    (is (= [#{0}] (mapv second (lifecycle/in-hand-parts view fitted (get-in fitted [:mission :rows 0])))))
    (is (= 1/2 (lifecycle/typing-belief (:last trace) "initial")))
    (is (= [#{} :adequate #{1} #{0}] [omitted said found covered]))
    (is (= :inadequate (get-in crumb [:observation :verdict])))
    (is (= #{0 1} (get-in typed [:mission :want-of "initial"])))
    (is (= 1/10 (lifecycle/typing-belief typed "initial")))
    (is (not (lifecycle/delivered typed)))
    (is (= [:length-reached 4] (:ending trace)))
    (let [ask [:ask-split "initial"]]
      (is (= [local/fitting ask ask ask] (mapv :action moves)))
      (is (= (repeat 3 [:rejected ask :wrong-action [:fill "Name" evidence [] nil]])
             (drop (count (:trail fitted)) (:trail (:last trace))))))
    (is (= #{} (lifecycle/finish (:last trace))))
    (is (not (lifecycle/delivered (:last trace))))
    (is (nil? (:list-issue trace)))
    (is (= (assoc trace :list-issue :no-list) (whole/drive answer 4 start view)))
    (is (:valid? (whole/check i result)))))

(deftest fallback
  ;; WholeClickStartingFact.fallback. The decision, all moves and the
  ;; saved state agree with the single-fact run for every list issue.
  (let [plain (whole/click input replies)
        decision (whole/decide input)]
    (doseq [[reason judged] local/list-issues]
      (let [i (assoc input :conditions {"a" judged})
            result (whole/click i replies)]
        (is (= reason (whole/start-issue i "a") (get-in result [:record :trace :list-issue])))
        (is (= decision (whole/decide i)))
        (is (= plain (assoc-in result [:record :trace :list-issue] :no-list)))
        (is (:valid? (whole/check i result)))))
    (let [bad (assoc input :conditions {"a" (dissoc local/judged-list :receipt)})
          result (whole/click bad replies)]
      (is (= [:outside-lean :invalid-conditions] ((juxt :kind :reason) (:record result))))
      (is (= {} (:store result))))))

(deftest resumed-with
  ;; resumedWith and startIssue. A new list is never examined for a
  ;; saved mission, even when its text or judges would fail the tests.
  (let [i (assoc input :saved {"a" fitted})
        plain (whole/click i replies)
        decision (whole/decide i)]
    (doseq [judged [local/judged-list (assoc local/judged-list :text-hash "bad")]]
      (let [with-list (assoc i :conditions {"a" judged} :fact #(throw (ex-info "Unexpected fact" {:id %})))]
        (with-redefs [lifecycle/list-issue (fn [& _] (throw (ex-info "Unexpected list test" {})))]
          (is (= decision (whole/decide with-list)))
          (is (= :already-saved (whole/start-issue with-list "a")))
          (is (= (assoc-in plain [:record :trace :list-issue] :already-saved)
                 (whole/click with-list replies))))))
    (is (= :no-list (whole/start-issue i "a")))
    ;; The current text can differ from the reading inside the save.
    (let [changed (assoc-in fitted [:mission :rows 0 :hole :place :reading :content-sha256] "old")
          latest (assoc i :saved {"a" changed} :conditions {"a" local/judged-list})]
      (is (= :already-saved (whole/start-issue latest "a")))
      (is (= fitted (:before (whole/decide latest)))))))

(deftest shared
  ;; selectedFact, sameClick and shared. The callbacks may only receive a.
  (let [seen (atom [])
        callback (fn [kind value]
                   (fn [id]
                     (swap! seen conj [kind id])
                     (when-not (= id "a") (throw (ex-info "Unexpected mission" {:id id})))
                     value))
        chosen (assoc input :fact (callback :fact "a") :conditions (callback :list nil))
        other (assoc input :fact {"a" "a" "b" 42} :conditions {"b" local/judged-list})]
    (is (= (whole/decide other) (whole/decide chosen)))
    (is (= (whole/click other replies) (whole/click chosen replies)))
    (is (= [[:list "a"] [:fact "a"] [:list "a"] [:fact "a"]] @seen))
    (is (= (whole/store' other replies) (whole/store' chosen replies)))
    (let [listed (assoc chosen :conditions (callback :list local/judged-list)
                        :fact #(throw (ex-info "Unexpected fact" {:id %})))]
      (is (= {"initial" #{0 1}} (get-in (whole/decide listed) [:before :mission :want-of]))))))

(deftest listed-delivery
  ;; listedDelivery. The passing fill supplies the two open facts only.
  (let [pattern (assoc-in (pattern-for 0) [:square :then] #{0 1})
        view (assoc local/view :text "Name required. Proof required. [x] Date recorded.")
        i (assoc input :conditions {"a" local/judged-list} :fact nil :view (constantly view))
        answer (fn [_ _ action]
                 (case (first action)
                   :fit-row [:fit [[pattern "Name" lifecycle/fit-yes]]]
                   :type-hole [:typing pattern "Name" "review" :adequate #{} ""]
                   :attempt-fill [:fill "Name" evidence [] nil]))
        result (round-trip (whole/click i answer))
        trace (get-in result [:record :trace])
        start (get-in trace [:moves 0 :before])
        changed (assoc-in trace [:moves 0 :before :trail 0 1 :receipt] "changed")]
    (is (= [local/fitting local/typing local/fill] (mapv :action (:moves trace))))
    (is (= :delivered (:ending trace)))
    (is (= #{0 1} (lifecycle/finish (:last trace))))
    (is (= [[:conditions local/judged-list]] (:trail start)))
    (is (= (:last trace) (get-in result [:store "a"])))
    (is (= [pattern] (:patterns trace)))
    (is (nil? (:list-issue trace)))
    (is (:valid? (whole/check i result)))
    (is (:valid? (whole/check-trace 4 start view trace nil)))
    (is (false? (:valid? (whole/check-trace 4 start view trace))))
    (doseq [bad [changed (assoc trace :list-issue :wrong-text) (dissoc trace :list-issue)]]
      (is (false? (:valid? (whole/check i (assoc-in result [:record :trace] bad)))))
      (is (false? (:valid? (whole/check-trace 4 start view bad nil)))))
    (is (false? (:valid? (whole/check (assoc i :conditions {"a" (assoc local/judged-list :receipt "other")})
                                      result))))))

(deftest conditions-are-not-typing-evidence
  ;; WholeClickDelivered.pending reads the breadcrumb, not the quotation.
  (doseq [s [fresh fitted typed]]
    (is (= (whole/pending s)
           (whole/pending (update s :trail #(into [[:conditions local/judged-list]] %)))))))

(deftest missing-fit
  ;; missingFit and predicateMatters. A matching key alone cannot
  ;; serve for a missing pattern, even when another row has work.
  (let [p (pattern-for "a")
        i (assoc input :saved {"a" fitted})
        missing [:missing-pattern "initial" (:pattern p)]
        reply (fn [& _] (throw (ex-info "Unexpected reply" {})))]
    (doseq [supply [[] [(assoc-in p [:joint :ground] false)]]]
      (let [with-supply (assoc i :patterns {"a" supply})
            result (whole/click with-supply reply)]
        (is (= missing (get-in result [:record :trace :ending])))
        (is (= [] (get-in result [:record :trace :moves])))
        (is (= (:saved i) (:store result)))
        (is (:valid? (whole/check with-supply result)))))
    (let [with-supply (assoc i :patterns {"a" [p]})
          result (whole/click with-supply replies 1)]
      (is (= {"a" (saved-typing typed false)} (:store result)))
      (is (= [:type-hole "initial" (:pattern p)] (get-in result [:record :action])))
      (is (:valid? (whole/check with-supply 1 result))))
    (let [s fixture/mixed-menu v fixture/fit-view
          t (whole/drive reply 4 s v)]
      (is (some #{[:fit-row "other"]} (lifecycle/actions v s)))
      (is (= [:missing-pattern "initial" ["press-alt" "press-v1"]] (:ending t)))
      (is (= [] (:moves t))))))

(deftest operator-return
  ;; operatorReturn, closeStore, savedLast and others_untouched.
  (let [s (assoc-in fresh [:mission :rows 0 :hole :resolver] {:kind :operator})
        i (assoc input :saved {"a" s "b" fresh})
        reasons [["initial" [:operator]]]
        result (whole/click i (fn [& _] (throw (ex-info "Unexpected reply" {}))))
        trace (get-in result [:record :trace])]
    (is (= [:returned reasons] (:ending trace)))
    (is (= [] (:moves trace)))
    (is (= s (:last trace)))
    (is (= (assoc (:saved i) "a" (lifecycle/append-return s reasons false)) (:store result)))
    (is (= (:store result) (whole/store-at (:saved i) (:record result) 0)))
    (is (:valid? (whole/check i result)))))

(deftest choice-after-failure-at-length
  ;; bounded and shortStop. Length wins on the last attempted fill.
  (let [result (whole/click input misses 3)
        trace (get-in result [:record :trace])
        next-input (assoc input :saved (:store result))
        again (whole/decide next-input)
        wide (naming/naming-choice next-input)]
    (is (= [:length-reached 3] (:ending trace)))
    (is (= (update (:last trace) :trail conj [:length-reached 3 true true [] false])
           (get-in result [:store "a"])))
    (is (= [:returned reason false]
           (peek (:trail (local-return (:last trace))))))
    ;; SelectionFeasibilityClicks.second. The failure counts even without
    ;; a return. Only the wider list includes the unnamed mission.
    (is (= :no-mission (:kind again)))
    (is (= :stop-epoch (get-in again [:run :record :outcome :outcome])))
    (is (= [2/11] (mapv :chance (get-in again [:run :record :alternatives]))))
    (is (true? (:naming? wide)))
    (is (= b (:row wide)))
    (is (= [2/11 2/3] (mapv :chance (get-in wide [:decision :run :record :alternatives]))))))

(def only-a
  (assoc raw :roster [a] :budget 39
         :pub (assoc (:pub raw) :candidates ["a"] :sources [["a" pin]])))

(deftest open-row
  ;; SelectionFeasibilityClicks.OpenRow. A pass at the limit is in the
  ;; preceding click only. Starting at before 3 puts it in this click.
  (let [operator (assoc-in (get-in fresh [:mission :rows 0]) [:hole :resolver] {:kind :operator})
        other (-> (get-in typed [:mission :rows 0])
                  (assoc-in [:hole :id] "other")
                  (assoc-in [:hole :typing :statement] "Show the other fact"))
        start (-> typed
                  (assoc :trail [])
                  (assoc-in [:mission :rows] [operator other])
                  (assoc-in [:mission :want-of] {"initial" #{true} "other" #{false}}))
        i (assoc input :raw only-a :saved {"a" start} :fact #(= "a" %)
                 :view (constantly (assoc local/view :library [])))
        action [:attempt-fill "other"]
        rejection [:rejected action :wrong-action :nothing]
        answer (fn [s _ _]
                 (if (< (count (:trail s)) 3)
                   :nothing
                   [:fill "Show the other fact" (assoc evidence :hole-id "other") [] nil]))
        run (whole/click i answer)
        trace (get-in run [:record :trace])
        before (whole/store-at (:saved i) (:record run) 3)
        finish (get-in run [:store "a"])
        immediate (whole/click (assoc i :saved (:store run)) answer)
        worked (whole/click (assoc i :saved before) answer)
        next-return (whole/click (assoc i :saved (:store immediate)) answer)
        stopped (whole/click (assoc i :saved (:store next-return)) answer)
        reasons [["initial" [:operator]]]]
    ;; OpenRow.histories, values and again. Each choice reads its own pre-click save.
    (is (= [2/3 18/19 2/3 2/11]
           (mapv #(get-in % [:record :run :record :alternatives 0 :chance])
                 [run immediate next-return stopped])))
    (is (= [:returned reasons] (get-in next-return [:record :trace :ending])))
    (is (= (conj (get-in immediate [:store "a" :trail]) [:returned reasons false])
           (get-in next-return [:store "a" :trail])))
    (is (= :no-mission (get-in stopped [:record :kind])))
    (is (= (:store next-return) (:store stopped)))
    (is (= 18/19 (:chance (feasibility/from-save (get-in worked [:store "a"])))))
    (is (= (repeat 4 action) (map :action (:moves trace))))
    (is (= (repeat 3 rejection) (get-in before ["a" :trail])))
    (is (= [:length-reached 4] (:ending trace)))
    (is (= finish (update (:last trace) :trail conj [:length-reached 4 false true [] false])))
    (is (= :fill (first (peek (get-in trace [:last :trail])))))
    (is (= [] (get-in immediate [:record :trace :moves])))
    (is (= [action] (mapv :action (get-in worked [:record :trace :moves]))))
    (doseq [[result held] [[immediate false] [worked true]]]
      (is (= [:returned reasons] (get-in result [:record :trace :ending])))
      (is (= (if held (:last trace) finish) (get-in result [:record :trace :last])))
      (is (= (conj (:trail (if held (:last trace) finish)) [:returned reasons held])
             (get-in result [:store "a" :trail]))))))

(deftest rejected-attempts-hold-no-result
  ;; A rejection leaves the attempt on offer. Close real steps with a
  ;; constructed return to test the store independently of plan termination.
  (let [s (:saved (split/split-row parts/initial parts/plan))
        decision (whole/plan s parts/view [])
        pass [:fill "Show true" (assoc local/pass :hole-id "A" :artifact-revision "fill") [] nil]]
    (doseq [[answer cause] [[:nothing :wrong-action]
                            [(assoc-in pass [2 :hole-id] "B") :wrong-row]
                            [(assoc pass 1 "other statement") :invalid-fill]
                            [(assoc pass 2 (dissoc (:feasibility parts/a) :cost)) :reused-revision]]]
      (let [move (:move (whole/step s parts/view decision answer))
            trace {:moves [move] :last (:after move) :ending returned}
            saved (get (whole/close-store {} "a" trace 1) "a")]
        (is (= [:rejected [:attempt-fill "A"] cause answer] (peek (:trail (:after move)))))
        (is (false? (whole/held-result? move)))
        (is (= [:returned reason false] (peek (:trail saved))))))))

(deftest earlier-result-survives-later-moves
  ;; As above, the last rejection would allow another attempt. The first
  ;; pass must still count when closing this prefix with a return.
  (let [s (:saved (split/split-row parts/initial parts/plan))
        pass [:fill "Show true" (assoc local/pass :hole-id "A" :artifact-revision "fill") [] nil]
        trace (whole/drive (fn [_ _ action] (if (= "A" (second action)) pass :nothing))
                           2 s parts/view)
        saved (get (whole/close-store {} "a" (assoc trace :ending returned) 2) "a")]
    (is (= [[:attempt-fill "A"] [:attempt-fill "B"]] (mapv :action (:moves trace))))
    (is (= [true false] (mapv whole/held-result? (:moves trace))))
    (is (= [:returned reason true] (peek (:trail saved))))))

(deftest restored-parent-keeps-the-result
  (let [operator (-> (get-in fresh [:mission :rows 0])
                     (assoc-in [:hole :id] "other")
                     (assoc-in [:hole :resolver] {:kind :operator}))
        s (-> (:saved (split/split-row parts/initial parts/plan))
              (update-in [:mission :rows] conj operator)
              (assoc-in [:mission :want-of "other"] #{:other}))
        reply (fn [_ _ [_ id]]
                (let [part ({"A" parts/a "B" parts/b} id)]
                  [:fill (:statement part) (assoc local/pass :hole-id id :artifact-revision "fill") [] nil]))
        trace (whole/drive reply 4 s parts/view)
        reasons [["other" [:operator]]]
        saved (get (whole/close-store {} "a" trace 4) "a")]
    (is (= [:returned reasons] (:ending trace)))
    (is (= ["initial" "A" "B" "other"]
           (mapv #(get-in % [:hole :id]) (get-in trace [:last :mission :rows]))))
    (is (= :fill (first (peek (get-in trace [:last :trail])))))
    (is (true? (whole/held-result? (peek (:moves trace)))))
    (is (= [:returned reasons true] (peek (:trail saved))))))

(deftest pattern-supply
  ;; extend. A response supplies all full objects in order, even a
  ;; refused fit for the wrong action. A write supplies only additions.
  (let [p (pattern-for "a")
        batch [:fit [[alternative q local/negative-fit] [p q lifecycle/fit-yes]]]
        requested (lifecycle/apply local/view fresh local/fitting local/none-answer)]
    (is (= [p alternative p] (whole/extend-patterns [p] fresh local/view local/fill batch)))
    (is (= [p alternative] (whole/extend-patterns [p] requested local/view local/writing
                                                 [:supply [(local/draft alternative) (local/draft (assoc p :row-id "other"))]])))
    (is (= [p] (whole/extend-patterns [p] fresh local/view local/fitting [:supply [(local/draft alternative)]])))
    (is (= [p] (whole/extend-patterns [p] fresh local/view local/fitting :nothing)))
    (let [seen (atom [])
          i (assoc input :patterns (fn [id] (swap! seen conj id) [alternative]))
          result (whole/click i (constantly fit-reply) 1)]
      (is (= ["a"] @seen))
      (is (= [alternative p] (get-in result [:record :trace :patterns]))))))

(deftest ties-by-trial
  ;; TraceOn.planTies and holeTies count moves, not the number of winners.
  (let [two (assoc fixture/mixed-menu :trail [])
        requests [[:fit-row "initial"] [:fit-row "other"]]
        other (assoc-in (get-in typed [:mission :rows 0]) [:hole :id] "other")
        both (-> typed (update-in [:mission :rows] conj other)
                 (assoc-in [:mission :want-of "other"] #{:other}))
        fills [local/fill [:attempt-fill "other"]]]
    (doseq [[saved view plan-ties hole-ties counts] [[two fixture/view requests [] [1 0]]
                                                      [both local/view [] fills [0 1]]]]
      (let [i (assoc input :saved {"a" saved} :view (constantly view))
            result (whole/click i (constantly :nothing) 1)
            record (:record result)
            trace (:trace record)
            first-move (first (:moves trace))]
        (is (= plan-ties (:plan-ties first-move)))
        (is (= hole-ties (:hole-ties first-move)))
        (is (= (first (concat plan-ties hole-ties)) (:action first-move)))
        (is (= counts ((juxt :plan-ties :hole-ties) trace) ((juxt :plan-ties :hole-ties) record)))
        (is (= "Tied, taken in listed order." (:tie-note record)))
        (is (:valid? (whole/check i 1 result)))))))

(deftest return-ordered
  ;; returnOrdered through savedPlan. A return cannot change the offered
  ;; moves, tie order or plan, though the retained save is longer.
  (let [p (pattern-for "a")
        failed (lifecycle/apply local/view typed local/fill [:fill q (assoc evidence :value :recorded-mismatch) [] nil])]
    (doseq [[saved supply] [[fresh []] [fitted [p]] [failed []]]
            held-result [false true]]
      (let [s (lifecycle/append-return saved reason held-result)
            a (whole/plan saved local/view supply)
            b (whole/plan s local/view supply)]
        (is (= (lifecycle/actions local/view saved) (lifecycle/actions local/view s)))
        (is (= (dissoc a :decision) (dissoc b :decision)))
        (is (= (get-in a [:decision :plan :tied]) (get-in b [:decision :plan :tied])))
        (is (= (get-in a [:decision :hole :tied]) (get-in b [:decision :hole :tied])))
        (is (= (get-in a [:decision :plan :plans]) (get-in b [:decision :plan :plans])))
        (is (= (whole/pending saved) (whole/pending s)))))))

(deftest singleton-mismatch
  ;; The sole owed fact is false. A fit giving true neither authorizes
  ;; a typing nor supplies a part, so the second move asks again.
  (let [pattern (pattern-for true)
        i (assoc input :fact {"a" false})
        answer (fn [s _ _]
                 (if (empty? (:trail s))
                   [:fit [[pattern "Name" lifecycle/fit-yes]]]
                   local/none-answer))
        result (whole/click i answer 2)
        saved (get-in result [:store "a"])]
    (is (= [local/fitting local/fitting] (mapv :action (get-in result [:record :trace :moves]))))
    (is (= #{false} (get-in saved [:mission :want-of "initial"])))
    (is (= 1/2 (lifecycle/typing-belief saved "initial")))
    (is (empty? (lifecycle/in-hand-parts local/view saved (get-in saved [:mission :rows 0]))))
    (is (= [:length-reached 2] (get-in result [:record :trace :ending])))
    (is (:valid? (whole/check i 2 result)))))

(def worker-report (assoc-in local/report [1 :statement] q))

(deftest one-receipt
  ;; SelectionFeasibilityClicks.Answer.oneReceipt, WholeClick.duplicateReport.
  (let [saved (lifecycle/apply local/view typed local/fill worker-report)
        decision (whole/plan typed local/view [])
        m (:move (whole/step saved local/view decision worker-report))
        after (:after m)]
    (is (= (:mission saved) (:mission after)))
    (is (= (:splits saved) (:splits after)))
    (is (= (conj (:trail saved) [:rejected local/fill :reused-receipt worker-report])
           (:trail after)))
    (is (= worker-report (:verdict m)))
    (is (not (whole/held-result? m)))
    (is (= 1/10 (lifecycle/prior after local/fill)))
    (is (= [:recorded-mismatch] (mapv :value (:readings (feasibility/readings after)))))))

(deftest after-reset
  ;; SelectionFeasibilityClicks.Answer.afterReset, WholeClick.duplicateFill.
  (let [failure (lifecycle/apply local/view typed local/fill (misses nil nil local/fill))
        saved (lifecycle/append-return failure reason true)
        again (lifecycle/answer saved 3 "Ready" "operator receipt" true)
        decision (whole/plan again local/view [])
        m (:move (whole/step again local/view decision v2))
        after (:after m)
        repaired (assoc-in v2 [2 :artifact-revision] "repaired")
        done (lifecycle/apply local/view after local/fill repaired)]
    (is (= local/fill (:action decision)))
    (is (= (:mission again) (:mission after)))
    (is (= (:splits again) (:splits after)))
    (is (= (conj (:trail again) [:rejected local/fill :reused-revision v2]) (:trail after)))
    (is (= v2 (:verdict m)))
    (is (not (whole/held-result? m)))
    (is (= (feasibility/readings again) (feasibility/readings after)))
    (is (= 1/2 (lifecycle/prior after local/fill)))
    (is (not (lifecycle/delivered after)))
    (is (= 9/10 (lifecycle/prior done local/fill)))
    (is (lifecycle/delivered done))))

(deftest statement-key
  ;; SelectionFeasibilityClicks.Answer.statementKey and WholeClick.Retype.reading.
  ;; The fill reader and layer 1 distinguish the statements in this supplied save.
  (let [failed [:fill "Earlier statement" (assoc evidence :value :recorded-mismatch) 1/2 1/10 [] nil]
        saved (assoc typed :trail [failed])
        result (lifecycle/apply local/view saved local/fill v2)
        reading (feasibility/from-save result)]
    (is (lifecycle/delivered result))
    (is (= [:fill :fill] (mapv first (:trail result))))
    (is (= [:recorded-mismatch :passing-witness] (mapv :value (:readings reading))))
    (is (= 2/3 (:chance reading)))))

(deftest endpoint-once-only-and-four-repeats
  ;; SelectionFeasibilityClicks.OpenRow.Endpoint.onceOnly and repeated.
  ;; The initial row has belief 1. The other row already holds a pass.
  (let [other (-> (get-in typed [:mission :rows 0])
                  (assoc-in [:hole :id] "other")
                  (assoc-in [:hole :typing] {:kind :filled :statement "Show the other fact"})
                  (assoc :belief 9/10))
        success [:fill "Show the other fact" (assoc evidence :hole-id "other") 1/2 9/10 [] nil]
        start (-> typed (assoc :trail [success])
                  (assoc-in [:mission :rows 0 :belief] 1)
                  (update-in [:mission :rows] conj other)
                  (assoc-in [:mission :want-of] {"initial" #{true} "other" #{false}}))
        reply (assoc worker-report 1 (assoc (second worker-report) :reason "blocked" :receipt "same"))
        decision (whole/plan start local/view [])
        first-move (:move (whole/step start local/view decision reply))
        seed (:after first-move)
        duplicate [:rejected local/fill :reused-receipt reply]
        second-move (:move (whole/step seed local/view decision reply))
        trace (whole/drive (constantly reply) 4 seed local/view)]
    (is (= local/fill (:action decision)))
    (is (whole/held-result? first-move))
    (is (= [success [:not-done (assoc (second reply) :prior 1 :posterior 1 :text-hash "hash")]]
           (:trail seed)))
    (is (= (conj (:trail seed) duplicate) (get-in second-move [:after :trail])))
    (is (not (whole/held-result? second-move)))
    (is (= 2/3 (:chance (feasibility/from-save seed))))
    (is (= [:length-reached 4] (:ending trace)))
    (is (= (repeat 4 local/fill) (mapv :action (:moves trace))))
    (is (not-any? whole/held-result? (:moves trace)))
    (is (= (into (:trail seed) (repeat 4 duplicate)) (get-in trace [:last :trail])))
    (is (= (:mission seed) (get-in trace [:last :mission])))
    (is (= (:splits seed) (get-in trace [:last :splits])))
    (is (= (feasibility/readings seed) (feasibility/readings (:last trace))))
    ;; SelectionFeasibilityClicks.OpenRow.Endpoint.dropped at 164c727567.
    (let [store (whole/close-store {"a" seed} "a" trace 4)
          next-input (assoc input :raw only-a :saved store)]
      (is (= [:length-reached 4 false false [] false] (peek (get-in store ["a" :trail]))))
      (is (= 2/11 ((:feasible (whole/feed store only-a)) "a")))
      (is (= :no-mission (:kind (whole/decide next-input)))))))

(defn- decline-division [saved view action]
  (case (first action)
    :attempt-fill worker-report
    :ask-split [:no-answer {:who "drafter" :words "No division"}]
    (replies saved view action)))

(deftest worker-report-whole
  ;; A singleton report now opens the split question. With no division
  ;; it is closed, and the next local plan returns without another move.
  (let [result (whole/click input decline-division)
        trace (get-in result [:record :trace])
        entry [:not-done (assoc (second worker-report) :prior 1/2 :posterior 1/10 :text-hash "hash")]
        decline [:no-answer {:row "initial" :request :split :text-hash "hash"
                             :who "drafter" :words "No division"}]
        reasons [["initial" [[:no-answer :split "hash" "drafter" "No division"] :not-better]]]
        saved (get-in result [:store "a"])
        resumed (whole/drive decline-division 4 (round-trip saved) local/view)
        again (get (whole/close-store {"a" saved} "a" resumed 4) "a")]
    (is (= [local/fitting local/typing local/fill division/ask] (mapv :action (:moves trace))))
    (is (= [:length-reached 4] (:ending trace)))
    (is (= (conj (:trail typed) entry decline) (get-in trace [:last :trail])))
    (is (= (conj (get-in trace [:last :trail]) [:length-reached 4 true true [] false]) (:trail saved)))
    (is (= 1/10 (lifecycle/prior saved local/fill)))
    (is (= {"a" typed} (whole/store-at {} (:record result) 2)))
    (is (= (conj (:trail typed) entry) (get-in (whole/store-at {} (:record result) 3) ["a" :trail])))
    (is (= (:store result) (whole/store-at {} (:record result) 4)))
    (is (= [entry] (lifecycle/worker-history saved (get-in saved [:mission :rows 0]))))
    (is (= [:returned reasons] (:ending resumed)))
    (is (= [] (:moves resumed)))
    (is (:valid? (whole/check-trace 4 saved local/view resumed)))
    (is (= (conj (:trail saved) [:returned reasons false]) (:trail again)))
    (is (= [entry] (lifecycle/worker-history again (get-in saved [:mission :rows 0]))))
    (is (:valid? (whole/check input (round-trip result))))
    (doseq [bad [[:returned reasons false] [:returned reasons]]]
      (is (false? (:valid? (whole/check input (assoc-in result [:store "a" :trail 3] bad))))))
    (doseq [[k value] [[:reason "changed"] [:posterior 1/2] [:assumptions ["other"]] [:text-hash "other"]]]
      (is (not (:valid? (whole/check input (assoc-in result [:record :trace :last :trail 2 1 k] value))))))))

(deftest next-click-after-result
  ;; SelectionFeasibility.Example.failedAgain and reportAgain. A genuine
  ;; second click on the only mission reads the saved result and stops.
  (doseq [[reply kind] [[misses :fill]
                        [decline-division :not-done]]]
    (let [i (assoc input :raw only-a)
          first-click (whole/click i reply)
          next-input (assoc i :saved (:store first-click))
          second-click (whole/click next-input reply)
          run (get-in second-click [:record :run])]
      (if (= :fill kind)
        (is (= [:returned reason true] (peek (get-in first-click [:store "a" :trail]))))
        (is (= :no-answer (first (peek (get-in first-click [:record :trace :last :trail]))))))
      (is (= :no-mission (get-in second-click [:record :kind])))
      (is (= :stop-epoch (get-in run [:record :outcome :outcome])))
      (is (= (:store first-click) (:store second-click)))
      (is (= 2/11 (get-in run [:record :alternatives 0 :chance])))
      (is (= [[kind :recorded-mismatch]]
             (mapv (juxt :kind :value) (get-in run [:outside-lean-record :feasibility 0 :readings]))))
      (is (:valid? (whole/check i first-click)))
      (is (:valid? (whole/check next-input second-click))))))
(deftest saved-words-and-reading
  ;; Compare the same decision on two trails. Only the recorded evidence
  ;; differs. Replay must still detect a change to that evidence.
  (let [words "  The check passed.\nÉpreuve.  "
        answer (fn [s v action]
                 (case (first action)
                   :type-hole (assoc v1 6 words)
                   (decline-division s v action)))
        result (whole/click input answer)
        saved (get-in result [:store "a"])
        other (-> saved (assoc-in [:trail 1 6] "different")
                  (assoc-in [:trail 2 1 :text-hash] "different"))
        row (get-in saved [:mission :rows 0])
        decision #(whole/plan % local/view [])
        a (decision saved)
        b (decision other)]
    (is (= words (get-in saved [:trail 1 6])))
    (is (= "hash" (get-in saved [:trail 2 1 :text-hash])))
    (is (= (lifecycle/typing-belief saved "initial") (lifecycle/typing-belief other "initial")))
    (is (= (lifecycle/actions local/view saved) (lifecycle/actions local/view other)))
    (is (= (lifecycle/fits-in-hand local/view saved row) (lifecycle/fits-in-hand local/view other row)))
    (is (= (lifecycle/refused "initial" "hash" saved) (lifecycle/refused "initial" "hash" other)))
    (is (= (split/used {:saved saved}) (split/used {:saved other})))
    (is (= [(get-in saved [:trail 2])] (lifecycle/worker-history saved row)))
    (is (= [(get-in other [:trail 2])] (lifecycle/worker-history other row)))
    (is (= (dissoc a :decision) (dissoc b :decision)))
    (is (= (dissoc (:decision a) :saved :plan) (dissoc (:decision b) :saved :plan)))
    (is (= (dissoc (get-in a [:decision :plan]) :saved)
           (dissoc (get-in b [:decision :plan]) :saved)))
    (is (:valid? (whole/check input (round-trip result))))
    (doseq [path [[:trail 1 6] [:trail 2 1 :text-hash]]]
      (is (= #{:store} (:failures (whole/check input (assoc-in result (into [:store "a"] path) "changed"))))))))

(deftest retry-at-half
  ;; WorkerReport.retryAtHalf uses a prepared open row at 9/10.
  (let [start (assoc-in typed [:mission :rows 0 :belief] 9/10)
        state (lifecycle/apply local/view start local/fill worker-report)
        entry [:not-done (assoc (second worker-report) :prior 9/10 :posterior 1/2 :text-hash "hash")]]
    (is (= 1/2 (lifecycle/prior state local/fill)))
    (is (= [entry] (lifecycle/worker-history state (get-in state [:mission :rows 0]))))
    (is (= local/fill (:action (whole/plan state local/view []))))))

(deftest other-work
  ;; TwoFacts.otherWork, oneLiveAttempt. Apply the report to other directly.
  (let [other (-> (get-in typed [:mission :rows 0])
                  (assoc-in [:hole :id] "other")
                  (assoc-in [:hole :typing :statement] "Show the other fact"))
        free (-> typed (assoc :trail [])
                 (update-in [:mission :rows] conj other)
                 (assoc-in [:mission :want-of] {"initial" #{true} "other" #{false}}))
        dependent (assoc-in free [:mission :rows 0 :needs] ["other"])
        action [:attempt-fill "other"]
        report [:not-done {:row "other" :statement "Show the other fact" :worker "worker"
                           :reason "Missing input" :receipt "receipt" :assumptions []}]
        after (:saved (move/step local/view free action report))
        waiting (:saved (move/step local/view dependent action report))]
    (is (= 1/10 (lifecycle/prior after action)))
    (is (= 1/2 (lifecycle/prior after local/fill)))
    (is (= (lifecycle/finish free) (lifecycle/finish after) #{}))
    (is (= (lifecycle/delivered free) (lifecycle/delivered after) false))
    (is (= (lifecycle/offer local/view free (get-in free [:mission :rows 0]))
           (lifecycle/offer local/view after (get-in after [:mission :rows 0]))))
    (is (= [:ask-split "other"] (:action (whole/plan after local/view []))
           (:action (whole/plan waiting local/view []))))
    (is (= ["other"] (lifecycle/waiting-needs waiting (get-in waiting [:mission :rows 0]))))
    (is (= [action :stop] (lifecycle/actions local/view waiting)))
    (is (= [local/fill action :stop] (lifecycle/actions local/view after)))
    (let [close (fn [s] (lifecycle/apply local/view s [:ask-split "other"]
                                        [:no-answer {:who "drafter" :words "No division"}]))]
      (is (= local/fill (:action (whole/plan (close after) local/view []))))
      (is (= [["initial" [[:waiting "other"]]]
              ["other" [[:no-answer :split "hash" "drafter" "No division"] :not-better]]]
             (:reasons (whole/plan (close waiting) local/view [])))))))

(defn- revised-click-input [store]
  ;; Changed.input₂. The passage is the same, with a new pin and receipt.
  (let [pin2 (assoc pin :sha256 "hash-2")
        reading2 {:source pin2 :content-sha256 "hash-2" :receipt "receipt-2"}
        raw2 (-> raw (assoc-in [:pub :sources 0 1] pin2)
                 (assoc-in [:roster 1 :pin] pin2))]
    (assoc input :raw raw2 :saved store
           :text {"a" reading2 "b" reading}
           :view {"a" (assoc local/view :text-hash "hash-2") "b" local/view})))

(deftest changed-text
  ;; Changed.refusedFirst, revisedStart, revisedFit, revisedTyping,
  ;; secondClick. The typing and claim beliefs are separate (V-LEAN-104 §9).
  (let [first-run (whole/click input (fn [s _ _]
                                       (if (empty? (:trail s))
                                         [:fit [[(pattern-for "a") q local/negative-fit]]]
                                         :nothing)))
        first-trace (get-in first-run [:record :trace])
        closed (round-trip (:store first-run))
        ;; The bare ending lowers a's chance. The operator then clears it.
        store (update closed "a" lifecycle/answer 4 "New text" "ready" true)
        old (get store "a")
        i (revised-click-input store)
        reading2 ((:text i) "a")
        new-view ((:view i) "a")
        new-pattern (assoc (pattern-for "a") :reading reading2)
        revised (assoc-in old [:mission :rows 0 :hole :place] {:reading reading2 :span [0 0]})
        reply (fn [_ _ action]
                (case (first action)
                  :fit-row [:fit [[new-pattern q lifecycle/fit-yes]]]
                  :type-hole (assoc v1 1 new-pattern)
                  :attempt-fill v2))
        second-run (whole/click i reply)
        trace (get-in second-run [:record :trace])
        moves (:moves trace)
        states (into [revised] (map :after moves))
        stale (assoc-in trace [:moves 0 :before] old)]
    (is (= 2/11 ((:feasible (whole/feed closed raw)) "a")))
    (is (= "b" (get-in (whole/decide (assoc-in (revised-click-input closed) [:raw :roster 2] named-b)) [:row :id])))
    (is (= (repeat 4 local/fitting) (map :action (:moves first-trace))))
    (is (= [:length-reached 4] (:ending first-trace)))
    (is (= [1/2 1/2 1/2 1/2 1/2] (mapv #(lifecycle/typing-belief % "initial")
                                           (into [fresh] (map :after (:moves first-trace))))))
    (is (= ["name-v1"] (lifecycle/refused "initial" "hash" old)))
    (is (= [] (lifecycle/answered "initial" "hash-2" revised)))
    (is (= revised (:before (whole/decide i)) (:before (first moves))))
    (is (= [local/fitting local/typing local/fill] (mapv :action moves)))
    (is (= [1/2 1/2 9/10 9/10] (mapv #(lifecycle/typing-belief % "initial") states)))
    (is (= [1/2 1/2 1/2 9/10] (mapv #(lifecycle/prior % local/fill) states)))
    (is (= :delivered (:ending trace)))
    (is (= (:last trace) (get-in second-run [:store "a"])))
    (is (:valid? (whole/check input first-run)))
    (is (:valid? (whole/check i second-run)))
    (is (:valid? (whole/check-trace 4 revised new-view trace)))
    (is (not (:valid? (whole/check-trace 4 revised new-view stale))))
    (is (not (:valid? (whole/check i (assoc-in second-run [:record :trace] stale)))))))

(deftest keep-statement
  ;; Changed.keepStatement. The old typed checkpoint takes just one move.
  (let [checkpoint (whole/click input replies 2)
        store (round-trip (:store checkpoint))
        i (revised-click-input store)
        result (whole/click i replies)
        trace (get-in result [:record :trace])]
    (is (= (update typed :trail conj [:length-reached 2 true false [] false])
           (get store "a") (:before (first (:moves trace)))))
    (is (= [local/fill] (mapv :action (:moves trace))))
    (is (= :delivered (:ending trace)))
    (is (= (assoc filled :trail (conj (:trail (get store "a")) (peek (:trail filled))))
           (get-in result [:store "a"])))
    (is (= 9/10 (lifecycle/typing-belief (:last trace) "initial")))
    (is (:valid? (whole/check i result)))
    (is (:valid? (whole/check-trace 4 (get store "a") ((:view i) "a") trace)))))

(deftest refreshed-store-boundary
  ;; noSaveOnMissing, closeStore, storeAt and delivered_next. An already
  ;; delivered save is excluded by ready, so test its bare handoff first.
  (let [saved (assoc-in fresh [:mission :stated] #{"a"})
        i (revised-click-input {"a" saved})
        row (get-in i [:raw :roster 1])
        view ((:view i) "a")
        handoff (whole/row-to-start row ((:text i) "a") (:saved i) "a")
        selection (assoc handoff :row row :action :done :view view :patterns []
                         :decision (whole/plan (:before handoff) view []))
        record (whole/complete selection replies)
        store (whole/store-at (:saved i) record 4)
        last-state (get-in record [:trace :last])]
    (is (= :delivered (get-in record [:trace :ending])))
    (is (= [] (get-in record [:trace :moves])))
    (is (= ((:text i) "a") (get-in last-state [:mission :rows 0 :hole :place :reading])))
    (is (= (pr-str (:saved i)) (pr-str store)))
    (is (= "b" (get-in (whole/click (assoc (assoc-in i [:raw :roster 2] named-b) :saved store)
                                     (constantly :nothing) 1) [:record :id])))
    (is (:valid? (whole/check-trace 4 last-state ((:view i) "a") (:trace record)))))
  (let [other (-> (get-in fresh [:mission :rows 0])
                  (assoc-in [:hole :id] "other")
                  (assoc-in [:hole :resolver] {:kind :operator}))
        saved (-> fresh (assoc-in [:mission :rows] [other])
                  (assoc-in [:mission :want-of] {"other" #{"a"}}))
        i (revised-click-input {"a" saved})
        result (whole/click i replies)
        trace (get-in result [:record :trace])]
    (is (= [] (:moves trace)))
    (is (= [:returned [["other" [:operator]]]] (:ending trace)))
    (is (= ((:text i) "a") (get-in trace [:last :mission :rows 0 :hole :place :reading])))
    (is (= (lifecycle/append-return (:last trace) [["other" [:operator]]] false) (get-in result [:store "a"])))
    (is (:valid? (whole/check i result))))
  (let [i (revised-click-input {})
        new-pattern (assoc (pattern-for "a") :reading ((:text i) "a"))
        new-fit (whole/click i (constantly [:fit [[new-pattern q lifecycle/fit-yes]]]) 1)
        other (assoc-in (get-in fresh [:mission :rows 0]) [:hole :id] "other")
        saved (-> (get-in new-fit [:store "a"]) (update-in [:mission :rows] conj other)
                  (assoc-in [:mission :want-of "other"] #{:other}))
        resume (assoc i :saved {"a" saved})
        result (whole/click resume replies)
        trace (get-in result [:record :trace])]
    (is (= [:missing-pattern "initial" (:pattern new-pattern)] (:ending trace)))
    (is (= [] (:moves trace)))
    (is (= ((:text i) "a") (get-in trace [:last :mission :rows 1 :hole :place :reading])))
    (is (= (pr-str (:saved resume)) (pr-str (:store result))))
    (is (:valid? (whole/check resume result)))
    (is (:valid? (whole/check-trace 4 (:last trace) ((:view i) "a") trace)))))

(deftest old-list-goal
  ;; WholeClickStartingFact.oldList (goal only) and alreadySaved.
  (let [saved (:saved (lifecycle/resume x nil nil local/judged-list))
        i (assoc (revised-click-input {"a" saved}) :conditions {"a" local/judged-list})
        result (whole/click i (constantly :nothing) 1)
        trace (get-in result [:record :trace])
        resumed (:before (first (:moves trace)))]
    (is (= :already-saved (:list-issue trace)))
    (is (= {"initial" #{0 1}} (get-in resumed [:mission :want-of])))
    (is (= (:trail saved) (:trail resumed)))
    (is (= ((:text i) "a") (get-in resumed [:mission :rows 0 :hole :place :reading])))
    (is (:valid? (whole/check i 1 result)))
    (is (:valid? (whole/check-trace 1 resumed ((:view i) "a") trace :already-saved)))))

(deftest reused-drive
  ;; reusedStep, reusedDrive, reusedReplay and driveSplits.
  (let [s (:saved (split/split-row parts/initial parts/plan))
        action [:attempt-fill "A"]
        reply [:fill "Show true" (dissoc (:feasibility parts/a) :cost) [] nil]
        expected (update s :trail conj [:rejected action :reused-revision reply])
        decision (whole/plan s parts/view [])
        trace (whole/drive (constantly reply) 1 s parts/view)]
    (is (= action (:action decision)))
    (is (= expected (:saved (move/step parts/view s action reply))))
    (is (= expected (get-in (whole/step s parts/view decision reply) [:move :after])))
    (is (= expected (:last trace) (get-in trace [:moves 0 :after])))
    (is (= (:splits s) (:splits expected)))
    (is (= [{"a" expected} expected parts/view]
           (whole/replay "a" [[action reply]] {} s parts/view)))
    (is (:valid? (whole/check-trace 1 s parts/view trace)))))

(deftest split-history-replay
  ;; An accepted split and a refused one, each retaining the prior save.
  (let [accepted (split/split-row parts/initial parts/plan)
        rejected (split/split-row accepted (assoc parts/plan :review nil))
        saved (round-trip (:saved rejected))
        i (assoc input :saved {"a" saved})
        answer (fn [_ _ [_ id]]
                 (let [part (if (= id "A") parts/a parts/b)]
                   [:fill (:statement part) (assoc (dissoc (:feasibility part) :cost) :artifact-revision "fill") [] nil]))
        result (round-trip (whole/click i answer))
        trace (get-in result [:record :trace])
        entries (:splits saved)]
    (is (= [:saved] (vec (keys rejected))))
    (is (= [true false] (mapv :accepted entries)))
    (is (= (:saved accepted) (:original (second entries))))
    (is (= saved (:saved (lifecycle/resume x nil saved))
           (:saved (lifecycle/resume local/revised-input nil saved))))
    (is (= :delivered (:ending trace)))
    (is (= ["initial" "A" "B"] (mapv #(get-in % [:hole :id]) (get-in trace [:last :mission :rows]))))
    (doseq [k (range 5)]
      (is (= entries (get-in (whole/store-at (:saved i) (:record result) k) ["a" :splits]))))
    (is (= entries (get-in result [:store "a" :splits])))
    (is (:valid? (whole/check i result)))
    (is (:valid? (whole/check-trace 4 saved local/view trace)))
    (doseq [bad [(pop entries) (vec (reverse entries)) (assoc-in entries [0 :posteriors 0] 1/10)]]
      (let [forged (assoc-in trace [:last :splits] bad)]
        (is (not (:valid? (whole/check-trace 4 saved local/view forged))))
        (is (not (:valid? (whole/check i (assoc-in result [:record :trace] forged)))))))))

(deftest without-splits
  ;; withoutSplits, applySplits, driveSplits. A legacy save gets only
  ;; the empty split history. A fresh judged start carries it as well.
  (let [legacy (dissoc typed :splits)
        resumed (:saved (lifecycle/resume x nil legacy))
        result (whole/click input replies)]
    (is (= typed resumed))
    (is (= [] (get-in (lifecycle/resume x nil nil local/judged-list) [:saved :splits])))
    (is (= [] (get-in result [:store "a" :splits])))
    (is (every? #(= [] (get-in % [:before :splits]) (get-in % [:after :splits]))
                (get-in result [:record :trace :moves])))
    (is (= (whole/click (assoc input :saved {"a" typed}) replies)
           (whole/click (assoc input :saved {"a" legacy}) replies)
           (whole/click (assoc input :saved {"a" resumed}) replies)))))

(deftest typing-changed
  ;; Changed.oldClick and typingChanged. Only the first move of the
  ;; revised click is fixed by the theorem. Use its ordinary replies.
  (let [old-reply (fn [s _ action]
                    (case (first action)
                      :fit-row (if (empty? (:trail s)) fit-reply :nothing)
                      :type-hole (assoc v1 4 :inadequate)
                      :nothing))
        old (round-trip (whole/click input old-reply))
        closed (get-in old [:store "a"])
        saved (lifecycle/answer closed 4 "New text" "ready" true)
        i (revised-click-input {"a" saved})
        current (round-trip (whole/click i replies))
        trace (get-in current [:record :trace])
        resumed (:before (first (:moves trace)))]
    (is (= [local/fitting local/typing local/fitting local/fitting]
           (mapv :action (get-in old [:record :trace :moves]))))
    (is (= [:length-reached 4] (get-in old [:record :trace :ending])))
    (is (= [:fitted :typing :rejected :rejected :length-reached] (mapv first (:trail closed))))
    (is (= 1/10 (lifecycle/typing-belief saved "initial")))
    (is (= 9/100 (plan/request-chance saved "initial")))
    (is (= 1/2 (lifecycle/typing-belief resumed "initial")))
    (is (= 1/4 (plan/request-chance resumed "initial")))
    (is (= 1/2 (lifecycle/prior saved local/fill) (lifecycle/prior resumed local/fill)))
    (is (= (:trail saved) (:trail resumed)))
    (is (= local/fitting (:action (first (:moves trace)))))
    (is (:valid? (whole/check input old)))
    (is (:valid? (whole/check i current)))))

(deftest moved-fit
  ;; WholeClick.Example.Changed.MovedFit.firstMove, worked and next.
  (let [old (pattern-for "a")
        moved-pin (assoc pin :path "elsewhere")
        moved-reading (assoc reading :source moved-pin :receipt "new")
        current (-> input
                    (assoc :saved {"a" fitted} :patterns {"a" [old]}
                           :text {"a" moved-reading "b" reading})
                    (assoc-in [:raw :pub :sources 0 1] moved-pin)
                    (assoc-in [:raw :roster 1 :pin] moved-pin))
        reply (fn [_ _ action] (if (= :type-hole (first action)) v1 v2))
        {:keys [before action decision]} (whole/decide current)
        result (whole/click current reply)
        trace (get-in result [:record :trace])
        done (:last trace)]
    (is (= (assoc-in fitted [:mission :rows 0 :hole :place :reading] moved-reading) before))
    (is (= local/typing action (:action decision)))
    (is (= [] (:plan-ties decision) (:hole-ties decision)))
    (is (= [local/typing local/fill] (mapv :action (:moves trace))))
    (is (= (:trail fitted) (take 1 (:trail done))))
    (is (= reading (get-in done [:trail 0 1 :reading])))
    (is (= 9/10 (get-in done [:mission :rows 0 :belief])))
    (is (= :delivered (:ending trace)))
    (is (lifecycle/delivered done))
    (is (:valid? (whole/check current result)))))

(deftest moved-file
  ;; Changed.moved and movedFile. Use the actual refusal from the first
  ;; click, then resume on the same bytes with a new source and receipt.
  (let [reply (fn [_ _ action]
                (case (first action)
                  :fit-row fit-reply
                  :type-hole (assoc v1 4 :inadequate)))
        first-run (round-trip (whole/click input reply 2))
        store (update (:store first-run) "a" lifecycle/answer 2 "File moved" "ready" true)
        old (get store "a")
        moved-pin (assoc pin :path "elsewhere")
        moved-reading (assoc reading :source moved-pin :receipt "new")
        moved-input (-> input
                        (assoc :saved store :text {"a" moved-reading "b" reading})
                        (assoc-in [:raw :pub :sources 0 1] moved-pin)
                        (assoc-in [:raw :roster 1 :pin] moved-pin))
        {:keys [before action decision]} (whole/decide moved-input)]
    (is (= [local/fitting local/typing] (mapv :action (get-in first-run [:record :trace :moves]))))
    (is (= (assoc-in old [:mission :rows 0 :hole :place :reading] moved-reading) before))
    (is (= before (lifecycle/refresh (assoc x :text moved-reading) before)))
    (is (= 1/10 (lifecycle/typing-belief before "initial")))
    (is (= 9/100 (plan/request-chance before "initial")))
    (is (= ["name-v1"] (lifecycle/refused "initial" "hash" before)))
    (is (= :act (:kind decision)))
    (is (= local/fitting action (:action decision)))
    (is (= [] (:plan-ties decision) (:hole-ties decision)))))


(deftest answer-on-return
  ;; SelectionFeasibilityClicks.Answer.answerOnce, againState and
  ;; twoOnRecord. These are row-level checks, before layer 1 reads answers.
  (let [words "The checker can now be run."
        receipt "operator receipt"
        saved (get-in (whole/click input misses) [:store "a"])
        again (lifecycle/answer saved 3 words receipt true)
        msg [:operator-answer 3 words receipt true ["initial"]]
        failure (get-in saved [:trail 2])
        retry (whole/drive (fn [s v action]
                             (assoc-in (misses s v action) [2 :artifact-revision] "second"))
                           4 again local/view)
        failed-again (get (whole/close-store {"a" again} "a" retry 4) "a")
        second-answer (lifecycle/answer failed-again 6 words receipt true)
        second-msg [:operator-answer 6 words receipt true ["initial"]]
        twice (lifecycle/apply local/view (get-in (whole/click input misses) [:record :trace :last])
                               local/fill (assoc-in (misses nil nil local/fill) [2 :artifact-revision] "second"))
        two-failures (lifecycle/append-return twice reason true)
        restored (lifecycle/answer two-failures 4 words receipt true)]
    (is (= 1/10 (lifecycle/prior saved local/fill)))
    (is (= 1/2 (lifecycle/prior again local/fill) (lifecycle/prior second-answer local/fill)))
    (is (= (conj (:trail saved) msg) (:trail again)))
    (is (= again (lifecycle/answer again 3 words receipt true)
           (lifecycle/answer again 3 "Other" "New" false)))
    (is (= [failure msg] (lifecycle/worker-history again (get-in again [:mission :rows 0]))))
    (is (= local/fill (:action (whole/plan again local/view []))))
    (is (= [local/fill] (mapv :action (:moves retry))))
    (is (= 1/10 (lifecycle/prior failed-again local/fill)))
    (is (= (conj (:trail failed-again) second-msg) (:trail second-answer)))
    (is (= [failure msg (get-in failed-again [:trail 5]) second-msg]
           (lifecycle/worker-history second-answer (get-in second-answer [:mission :rows 0]))))
    (is (= 1/82 (lifecycle/prior two-failures local/fill)))
    (is (= 1/2 (lifecycle/prior restored local/fill)))
    (is (= (conj (:trail two-failures) [:operator-answer 4 words receipt true ["initial"]])
           (:trail restored)))
    (is (= local/fill (:action (whole/plan restored local/view []))))))

(deftest answer-at-checkpoints
  ;; Answer.Checkpoint.cutOff and missingPattern. The second row has
  ;; requested a write. Its new key is offered but the supplied pattern
  ;; fails its joint judgment, leaving the first row's failure on record.
  (let [other (-> (get-in fresh [:mission :rows 0]) (assoc-in [:hole :id] "other"))
        ticket [:none-fits (assoc (second local/none-answer) :row "other")]
        start (-> typed (assoc :trail [ticket])
                  (update-in [:mission :rows] conj other)
                  (assoc-in [:mission :want-of "other"] #{false}))
        weak (-> (pattern-for false) (assoc :row-id "other")
                 (assoc-in [:joint :tension] false))
        reply (fn [_ _ action]
                (case (first action)
                  :attempt-fill (misses nil nil action)
                  :write-pattern [:supply [(local/draft weak)]]
                  :fit-row [:fit [[weak q lifecycle/fit-yes]]]))
        trace (whole/drive reply 4 start local/view)
        record {:id "a" :trace trace}
        cut (get (whole/store-at {"a" start} record 1) "a")
        ended (get (whole/store-at {"a" start} record 4) "a")]
    (is (= [local/fill [:write-pattern "other"] [:fit-row "other"]] (mapv :action (:moves trace))))
    (is (= [:missing-pattern "other" (:pattern weak)] (:ending trace)))
    (is (= [:none-fits :fill] (mapv first (:trail cut))))
    (is (= [:none-fits :fill :written :fitted] (mapv first (:trail ended))))
    (doseq [[s i] [[cut 1] [ended 3]]]
      (let [resumed (lifecycle/answer s i "Ready" "receipt" true)]
        (is (= 1/10 (lifecycle/prior s local/fill)))
        (is (= 1/2 (lifecycle/prior resumed local/fill)))
        (is (= (conj (:trail s) [:operator-answer i "Ready" "receipt" true ["initial"]])
               (:trail resumed)))
        (is (= (get-in s [:mission :rows 1]) (get-in resumed [:mission :rows 1])))))))

;; WholeClick.SplitExample.startInput and WholeClickSplitLayer.freshRaw.
;; The C50 fixture supplies the same list, reading and scripted judgments.
(defn- split-input []
  (let [reading (:reading parts/narrow-pattern)]
    (-> input
        (assoc :text (constantly reading) :fact (constantly true)
               :view (constantly division/view) :conditions (constantly parts/conditions)
               :patterns (constantly []))
        (assoc-in [:raw :pub :sources 0 1] (:source reading))
        (assoc-in [:raw :roster 1 :pin] (:source reading)))))

(def ^:private split-answer
  (-> division/answer
      (assoc :fit (:fit parts/plan) :source {true [:condition 0 0]})))

(def ^:private split-pattern (first (:fit split-answer)))
(def ^:private split-draft (split/draft split-answer))

(defn- split-reply [saved _ action]
  ;; WholeClickSplitMoves.reply. Only the first fit request finds a pattern.
  (let [n (count (:trail saved))]
    (case (first action)
      :fit-row (if (= n 1) [:fit [[parts/narrow-pattern "One fact" lifecycle/fit-yes]]]
                   local/none-answer)
      :ask-split (if (= n 2) local/none-answer [:proposals [split-draft]])
      :write-pattern (if (= n 3) [:supply [(local/draft split-pattern)]]
                         [:no-answer {:who "writer" :words "no other pattern"}])
      :split-by [:review split-answer]
      :attempt-fill (let [part (if (= "A" (second action)) parts/a parts/b)]
                      [:fill (:statement part) (assoc local/pass :hole-id (:id part) :artifact-revision "fill") [] nil])
      :nothing)))

(defn- split-scores [decisions expected]
  ;; Independent six-decimal calculations. Compare each score against
  ;; its own interval, in the recorded column order.
  (doseq [[decision scores] (map vector decisions expected)]
    (let [actual (mapv :full-g (get-in decision [:decision :plan :plans]))]
      (is (= (count scores) (count actual)))
      (doseq [[{:keys [lo hi]} rounded] (map vector actual scores)]
        (is (<= (- rounded 1e-6) (double lo) (double hi) (+ rounded 1e-6)))))))

(deftest split-through-three-clicks
  ;; firstFour, secondFour and third. Each input takes the last store.
  (let [start (split-input)
        first-run (round-trip (whole/click start split-reply))
        first-trace (get-in first-run [:record :trace])
        store (:store first-run)
        later (assoc start :saved store :view (constantly (:view first-trace))
                     :patterns (constantly (:patterns first-trace)))
        next-run (round-trip (whole/click later split-reply))
        next-trace (get-in next-run [:record :trace])
        third-input (assoc later :saved (:store next-run))
        third-run (round-trip (whole/click third-input split-reply))
        third-trace (get-in third-run [:record :trace])
        final (:last third-trace)
        [request write review fill-a] (:moves next-trace)
        [fill-b] (:moves third-trace)
        rows #(get-in % [:mission :rows])
        attempt-a [:attempt-fill "A"]
        attempt-b [:attempt-fill "B"]
        after-fit (get-in first-trace [:moves 0 :after])
        row (first (rows after-fit))]
    (is (= (fed-values (:raw (whole/ready start))) (fed-values (:raw (whole/ready later)))))
    (is (= (get-in first-run [:record :run]) (get-in next-run [:record :run])))
    (doseq [result [first-run next-run third-run]]
      (let [record (:record result)
            layer (get-in record [:run :record])]
        (is (= "a" (:id record)))
        (is (= 1 (run/selected (:run record))))
        (is (= ["a" "b" "e"] (mapv #(get-in % [:row :id]) (:account layer))))
        (is (= [:candidate :delivered] ((juxt first last) (mapv :status (:account layer)))))
        (is (< (Math/abs (- 2.005974 (double (get-in layer [:stop-g :lo])))) 1e-6))))
    (is (< (Math/abs (- 1.211564 (double (get-in first-run [:record :run :record :alternatives 0 :g :lo])))) 1e-6))
    (is (= parts/listed-start (get-in first-trace [:moves 0 :before])))
    ;; firstFitRecorded. The saved comparison belongs to the first fit,
    ;; even after the write and draft have been appended.
    (is (= [:fitted (lifecycle/note parts/narrow-pattern "One fact") :fits #{false}]
           (get-in first-trace [:last :trail 1]) (get-in store ["a" :trail 1])))
    (is (= [local/fitting division/ask local/writing division/ask] (mapv :action (:moves first-trace))))
    (is (= [local/fitting local/writing division/review attempt-a] (mapv :action (:moves next-trace))))
    (is (= [attempt-b] (mapv :action (:moves third-trace))))
    (is (= [:length-reached 4] (:ending first-trace) (:ending next-trace)))
    (is (= :delivered (:ending third-trace)))
    (is (nil? (:list-issue first-trace)))
    (is (= :already-saved (:list-issue next-trace) (:list-issue third-trace)))
    (is (= [[(lifecycle/note parts/narrow-pattern "One fact") #{true}]]
           (lifecycle/in-hand-parts division/view after-fit row)))
    (is (= [local/fitting :stop] (lifecycle/actions division/view after-fit)))
    (is (= [division/ask local/fitting] (get-in first-trace [:moves 1 :plan-ties])
           (get-in first-trace [:moves 3 :plan-ties])))
    (is (= 2 (:plan-ties first-trace)))
    ;; WholeClickSplit.firstWorkLeft, savedFirst and savedSecond.
    (is (= (update (:last first-trace) :trail conj
                   [:length-reached 4 false false
                    [[:written "initial" "hash" (:pattern split-pattern)]
                     [:draft "initial" "hash" (:name split-draft)]] false])
           (get store "a") (:before request)))
    (is (= (:view first-trace) (:view next-trace) (:view third-trace)))
    (is (= [parts/narrow-pattern split-pattern] (:patterns first-trace) (:patterns next-trace)
           (:patterns third-trace)))
    (is (= [split-draft] (split/pending (:view first-trace) (:last first-trace) "initial")))
    (is (= (:after write) (:before review)))
    (is (= (:after review) (:before fill-a)))
    (is (= [27/28 18/19] (mapv :belief (rows (:after review)))))
    (is (= [243/244 18/19] (mapv :belief (rows (:after fill-a)))))
    (is (= (update (:after fill-a) :trail conj [:length-reached 4 true true [] true])
           (get-in next-run [:store "a"]) (:before fill-b)))
    (is (= (:after fill-b) final (get-in third-run [:store "a"])))
    (doseq [state (map :after (concat (:moves first-trace) (:moves next-trace) (:moves third-trace)))]
      (is (empty? (lifecycle/judgments (:trail state))))
      (is (= 1/2 (lifecycle/typing-belief state "initial"))))
    (is (= ["initial" "A" "B"] (mapv #(get-in % [:hole :id]) (rows final))))
    (is (= [39366/39772 243/244 162/163] (mapv :belief (rows final))))
    (is (= [:filled :filled :filled] (mapv #(get-in % [:hole :typing :kind]) (rows final))))
    (is (= #{true false} (lifecycle/finish final)))
    (is (lifecycle/delivered final))
    (is (= (:splits (:after review)) (:splits final)))
    (is (= split-answer (get-in final [:splits 0 :proposal])))
    (is (= store (whole/store' start split-reply)))
    (is (= (:store next-run) (whole/store' later split-reply)))
    (is (= (:store third-run) (whole/store' third-input split-reply)))
    (split-scores [(first (:decisions first-trace))] [[33.923439 36.514786]])
    ;; The independent calculation uses one square. The actual trial has
    ;; a request and a draft. The second square triples the normalization
    ;; (2^n times n+1), once per turn. Check the original numbers and the
    ;; common difference separately from the choice.
    (let [trial (get-in next-trace [:decisions 0 :decision :plan])
          shift (* 4 (Math/log 3))]
      (is (= [:request :split] (mapv :kind (:entries trial))))
      (is (= 3 (count (:plans trial))))
      (doseq [[{:keys [full-g]} quoted] (map vector (:plans trial) [33.923439 33.945838 36.514786])]
        (is (<= (- quoted 1e-6) (- (double (:lo full-g)) shift)
                (- (double (:hi full-g)) shift) (+ quoted 1e-6)))))
    (doseq [[decision expected] [[(last (:decisions next-trace))
                                  [[attempt-a 1.625844] [attempt-b 1.628882] [:stop 2.803360]]]
                                 [(first (:decisions third-trace))
                                  [[attempt-b 1.628882] [:stop 2.803360]]]]]
      (let [actions (get-in decision [:decision :hole :actions])]
        (is (= (mapv first expected) (mapv :action actions)))
        (doseq [[{:keys [g]} [_ score]] (map vector actions expected)]
          (let [seeded (+ score (/ (Math/log 2) 42))]
            (is (<= (- seeded 1e-6) (double (:lo g)) (double (:hi g)) (+ seeded 1e-6)))))))
    (is (:valid? (whole/check start first-run)))
    (is (:valid? (whole/check later next-run)))
    (is (:valid? (whole/check third-input third-run)))
    (doseq [bad [(update-in next-run [:record :trace :moves] pop)
                 (assoc-in next-run [:record :trace :moves 2 :verdict]
                           [:review (assoc split-answer :assembly "Changed")])
                 (assoc-in next-run [:store "a" :mission :rows 0 :belief] 1/2)]]
      (is (false? (:valid? (whole/check later bad)))))
    (is (false? (:valid? (whole/check (assoc later :saved {}) next-run))))
    (let [full (lifecycle/apply (:view first-trace) (:last first-trace) local/fitting
                                [:fit [[split-pattern "Both facts" lifecycle/fit-yes]]])]
      (is (= [[:type-hole "initial" (:pattern split-pattern)] :stop]
             (lifecycle/actions (:view first-trace) full)))
      (is (= [division/review] (split/split-offers (:view first-trace) full (first (rows full))))))))

(deftest writer-answer
  ;; SelectionFeasibilityClicks.WithoutResult. The answer itself is silent
  ;; for layer 1. The immediate return supplies the mismatch.
  (let [v {:text "" :text-hash "hash" :library []}
        i (assoc input :raw only-a :view (constantly v))
        no [:no-answer {:who "writer" :words "the library already says it"}]
        reply (fn [_ _ action] (if (= local/fitting action) local/none-answer no))
        first-run (round-trip (whole/click i reply))
        trace (get-in first-run [:record :trace])
        saved (get-in first-run [:store "a"])
        reasons [["initial" [[:no-answer :write "hash" "writer" "the library already says it"]]]]
        later (assoc i :saved (:store first-run))
        again (whole/click later reply)
        changed (assoc later :text (constantly (assoc reading :content-sha256 "new"))
                       :view (constantly (assoc v :text-hash "new")))
        new-run (whole/click changed reply)
        refreshed (:saved (lifecycle/resume {:text ((:text changed) "a")} "a" saved))]
    (is (= [local/fitting local/writing] (mapv :action (:moves trace))))
    (is (= [:returned reasons] (:ending trace)))
    (is (= [:returned reasons false] (peek (:trail saved))))
    (is (= (lifecycle/append-return (:last trace) reasons false) saved))
    (is (= v (:view trace)))
    (is (= :no-mission (get-in again [:record :kind]) (get-in new-run [:record :kind])))
    (is (= (:store first-run) (:store again) (:store new-run)))
    (is (= 2/11 (get-in again [:record :run :record :alternatives 0 :chance])
           (get-in new-run [:record :run :record :alternatives 0 :chance])))
    (is (= [local/fitting :stop] (lifecycle/actions ((:view changed) "a") refreshed)))
    (is (= reasons (move/reasons refreshed)))
    (is (:valid? (whole/check i first-run)))
    (is (:valid? (whole/check later again)))
    (is (:valid? (whole/check changed new-run)))
    (is (false? (:valid? (whole/check i (assoc-in first-run [:store "a" :trail 1 1 :words] "changed")))))))

(deftest no-division
  ;; onlyNarrowRoute. The writer's reply reopens fitting, not the division.
  (let [i (split-input)
        no [:no-answer {:who "drafter" :words "no division follows"}]
        reply (fn [s v action]
                (case (first action)
                  :ask-split no
                  :write-pattern [:supply [(local/draft split-pattern)]]
                  (split-reply s v action)))
        result (round-trip (whole/click i reply))
        trace (get-in result [:record :trace])
        declined (get-in trace [:moves 1 :after])
        saved (get-in result [:store "a"])]
    (is (= [local/fitting division/ask local/fitting local/writing] (mapv :action (:moves trace))))
    (is (= [:length-reached 4] (:ending trace)))
    (is (= division/on-list (get-in trace [:moves 1 :before])))
    (is (= (:mission division/on-list) (:mission declined) (:mission saved)))
    (is (= [] (:splits declined) (:splits saved)))
    (is (= 1/2 (lifecycle/typing-belief declined "initial") (lifecycle/typing-belief saved "initial")))
    (is (= [local/fitting :stop] (lifecycle/actions (:view trace) saved)))
    (is (= local/fitting (:action (whole/plan saved (:view trace) (:patterns trace)))))
    (is (not (split/ask-now? (:view trace) saved (get-in saved [:mission :rows 0]))))
    (is (= (update (:last trace) :trail conj
                   [:length-reached 4 false false [[:written "initial" "hash" (:pattern split-pattern)]] false])
           saved))
    (is (:valid? (whole/check i result)))
    (is (false? (:valid? (whole/check i (assoc-in result [:store "a" :trail 2 1 :words] "changed")))))))

(deftest mixed-writing-replay
  (let [copy (assoc (local/draft (assoc alternative :pattern ["renamed" "other"])) :parts local/sample-parts)
        reply (fn [s v action]
                (if (= local/writing action)
                  [:supply [copy (local/draft alternative)]]
                  (written-run s v action)))
        result (round-trip (whole/click input reply))
        trace (get-in result [:record :trace])
        saved (get-in result [:store "a"])]
    (is (= [:none-fits :rejected :written :fitted :typing :length-reached] (mapv first (:trail saved))))
    (is (= [:rejected local/writing :copy [:supply [(lifecycle/citation (:pattern copy))]]]
           (get-in saved [:trail 1])))
    (is (= local/enlarged (:view trace)))
    (is (= [alternative alternative] (:patterns trace)))
    (is (:valid? (whole/check input result)))
    (is (false? (:valid? (whole/check input (assoc-in result [:store "a" :trail 2 1 :patterns 0 1] "other")))))))

;; WholeClick.SplitExample.Worker at 53effdc754.
(def ^:private both-facts
  (assoc parts/narrow-pattern :pattern ["both" "both-v1"]
         :square {:if #{} :however #{true} :because #{} :then #{true false}}))

(def ^:private worker-view
  (assoc division/view :library [(local/listing (:pattern both-facts))
                                 (local/listing (:pattern division/q))]))

(def ^:private worker-input (assoc (split-input) :view (constantly worker-view)))

(def ^:private worker-verdict
  [:not-done {:row "initial" :statement "Both facts" :worker "worker"
              :reason "One part at a time" :receipt "worker receipt" :assumptions []}])

(defn- worker-row [saved]
  (get-in saved [:mission :rows 0]))

(defn- worker-division [saved]
  (-> parts/plan
      (assoc :parent (worker-row saved) :name "divide" :text (:text worker-view)
             :source {true [:reason 3] false [:mission]})
      (assoc-in [:fit 0 :square] {:if #{true} :however #{false} :because #{true}
                                  :then #{true false}})
      (assoc-in [:fit 0 :cite false] {:start-byte 0 :end-byte 4})
      (assoc-in [:parts 0 :share] 11/20)
      (assoc-in [:parts 1 :share] 2/11)))

(defn- worker-reply [saved _ action]
  (case (first action)
    :fit-row [:fit [[both-facts "Both facts" lifecycle/fit-yes]]]
    :type-hole [:typing both-facts "Both facts" "receipt" :adequate #{} ""]
    :attempt-fill worker-verdict
    :ask-split [:proposals [(split/draft (worker-division saved))]]
    :nothing))

(deftest diagnosis-examples
  ;; SelectionFeasibilityClicks.DiagnosisExamples.workFault, failedAgain, passInstead.
  (let [first-reading (assoc evidence :value :recorded-mismatch)
        work {:fault :work :judge "judge" :receipt "second receipt"
              :words "The wrong thing was checked."}
        argument "Please check the replay."]
    (doseq [[review final posterior chance ending]
            [[{:diagnosis work :rebuttal nil} first-reading 1/10 2/11 [:returned reason]]
             [{:diagnosis nil :rebuttal [argument first-reading]} first-reading 1/10 2/11 [:returned reason]]
             [{:diagnosis nil :rebuttal [argument evidence]} evidence 9/10 18/19 :delivered]]]
      (let [reply [:fill q first-reading [] review]
            answer (fn [s v action] (if (= local/fill action) reply (replies s v action)))
            result (whole/click input answer)
            trace (get-in result [:record :trace])
            saved (get-in result [:store "a"])
            entry (get-in saved [:trail 2])
            audit {:first first-reading :review review :text-hash "hash" :typing-after nil}
            reading (feasibility/from-save saved)]
        (is (= [local/fitting local/typing local/fill] (mapv :action (:moves trace))))
        (is (= ending (:ending trace)))
        (is (= [:fill q final 1/2 posterior [] audit] entry))
        (is (= posterior (lifecycle/prior saved local/fill)))
        (is (= 9/10 (lifecycle/typing-belief saved "initial")))
        (is (= [(:value final)] (mapv :value (:readings reading))))
        (is (= chance (:chance reading)))
        (is (= [entry] (lifecycle/worker-history saved (worker-row typed))))
        (is (:valid? (whole/check input result)))))))

(deftest after-diagnosis
  ;; WholeClick.SplitExample.Worker.diagnosed, faultChoice and afterDiagnosis.
  (let [d {:fault :statement :judge "judge" :receipt "receipt 2"
           :words "The claim joins two independent facts."}
        reply [:fill "Both facts" local/mismatch [] {:rebuttal nil :diagnosis d}]
        answer (fn [s v action]
                 (case (first action)
                   :attempt-fill reply
                   :ask-split :nothing
                   (worker-reply s v action)))
        result (whole/click worker-input answer)
        trace (get-in result [:record :trace])
        [_ typing attempt question] (:moves trace)
        before (:after typing)
        saved (:after attempt)
        row (worker-row saved)
        entry (peek (:trail saved))
        changed (assoc worker-view :text-hash "changed")
        resumed (:saved (lifecycle/resume local/revised-input nil saved))
        read-back (feasibility/from-save (:last trace))]
    (is (= [local/fitting [:type-hole "initial" (:pattern both-facts)] local/fill division/ask]
           (mapv :action (:moves trace))))
    (is (= :nothing (:verdict question)))
    (is (= [:length-reached 4] (:ending trace)))
    (is (= [:fill "Both facts" local/mismatch 1/2 1/10 []
            {:first local/mismatch :review (get reply 4) :text-hash "hash" :typing-after 1/2}] entry))
    (is (= 1/10 (lifecycle/prior saved local/fill)))
    (is (= 9/10 (lifecycle/typing-belief before "initial")))
    (is (= 1/2 (lifecycle/typing-belief saved "initial")))
    (is (= [:recorded-mismatch] (mapv :value (:readings read-back))))
    (is (= 2/11 (:chance read-back)))
    (is (split/ask-now? worker-view saved row))
    (is (= division/ask (:action (whole/plan saved worker-view [both-facts]))))
    (is (= (:words d) (split/source-text saved row (:text worker-view) [:reason 3])))
    (is (= row (worker-row resumed)))
    (is (= 1/2 (lifecycle/typing-belief resumed "initial")))
    (is (not (split/ask-now? changed resumed (worker-row resumed))))
    (is (= (:words d) (split/source-text resumed row (:text changed) [:reason 3])))
    (is (= 9/10 (lifecycle/typing-belief (update saved :trail conj (peek (:trail before))) "initial")))
    (doseq [[path value] [[[1] "other"] [[2 :hole-id] "other"] [[2 :value] :passing-witness]
                          [[6 :text-hash] "other"] [[6 :review :diagnosis :fault] :work]]]
      (let [altered (assoc-in saved (into [:trail 3] path) value)]
        (is (nil? (split/source-text altered row (:text worker-view) [:reason 3])))))
    (is (= 9/10 (lifecycle/typing-belief (assoc-in saved [:trail 3 1] "other") "initial")))
    (is (= 9/10 (lifecycle/typing-belief (assoc-in saved [:trail 3 6 :text-hash] "other") "initial")))
    (is (:valid? (whole/check worker-input result)))))

(deftest only-a-statement-fault-opens-a-split
  ;; Start at the original two-fact typing, with no worker report.
  (let [checked (lifecycle/apply worker-view parts/listed-start local/fitting
                                 (worker-reply parts/listed-start worker-view local/fitting))
        before (lifecycle/apply worker-view checked [:type-hole "initial" (:pattern both-facts)]
                                (worker-reply checked worker-view local/typing))
        diagnosis {:fault :work :judge "judge" :receipt "second receipt" :words ""}
        reviews [{:diagnosis diagnosis :rebuttal nil}
                 {:diagnosis nil :rebuttal ["Only an argument" nil]}
                 {:diagnosis nil :rebuttal ["Replay" local/mismatch]}]]
    (doseq [review reviews]
      (let [saved (lifecycle/apply worker-view before local/fill [:fill "Both facts" local/mismatch [] review])]
        (is (= 1/10 (lifecycle/prior saved local/fill)))
        (is (= 9/10 (lifecycle/typing-belief saved "initial")))
        (is (not (split/can-ask? worker-view saved (worker-row saved))))))
    (let [bad (assoc diagnosis :fault :statement :receipt "")
          reply [:fill "Both facts" local/mismatch [] {:diagnosis bad :rebuttal nil}]
          result (whole/click worker-input
                              (fn [saved view action]
                                (if (= local/fill action)
                                  reply
                                  (worker-reply saved view action))))
          trace (get-in result [:record :trace])
          saved (:after (last (:moves trace)))
          persisted (get-in result [:store (get-in result [:record :id])])
          read-back (feasibility/from-save persisted)]
      (is (= [local/fitting [:type-hole "initial" (:pattern both-facts)] local/fill]
             (mapv :action (:moves trace))))
      (is (= [:fill "Both facts" local/mismatch 1/2 1/10 []
              {:first local/mismatch :review {:diagnosis nil :rebuttal nil}
               :text-hash "hash" :typing-after nil :omitted [bad :missing-receipt]}]
             (peek (:trail saved))))
      (is (= 9/10 (lifecycle/typing-belief saved "initial")))
      (is (not (split/can-ask? worker-view saved (worker-row saved))))
      (is (= [:recorded-mismatch] (mapv :value (:readings read-back))))
      (is (= 2/11 (:chance read-back)))
      (is (= :returned (first (peek (:trail persisted)))))
      (is (:valid? (whole/check worker-input result))))))

(deftest worker-first-work
  ;; firstWork, reportOpens, shareValues, validReview, stopped and resumeChoice.
  (let [result (round-trip (whole/click worker-input worker-reply))
        trace (get-in result [:record :trace])
        [fit typing attempt question] (:moves trace)
        before (:after typing)
        reported (:after attempt)
        row (worker-row reported)
        saved (:last trace)
        proposal (worker-division reported)
        draft (split/draft proposal)
        review [:split-by "initial" "divide"]
        resumed (whole/plan saved worker-view (:patterns trace))
        later (assoc worker-input :saved (:store result) :patterns (constantly [both-facts]))
        mixed (whole/click later worker-reply)
        ;; Both ordinary runs exclude b. WholeClickUnnamed admits it.
        ;; Exercise the single named candidate with the same saved work.
        pin-a (get-in both-facts [:reading :source])
        named (assoc later :raw (-> only-a
                                    (assoc-in [:pub :sources 0 1] pin-a)
                                    (assoc-in [:roster 0 :pin] pin-a)))
        stopped (whole/click named worker-reply)]
    (is (= [local/fitting [:type-hole "initial" (:pattern both-facts)] local/fill division/ask]
           (mapv :action (:moves trace))))
    (is (= parts/listed-start (:before fit)))
    (is (= [:length-reached 4] (:ending trace)))
    (is (= saved (:after question)))
    (is (= (update saved :trail conj [:length-reached 4 true true [[:draft "initial" "hash" "divide"]] false])
           (get-in result [:store "a"])))
    (is (not (lifecycle/delivered saved)))
    (is (= 1/2 (lifecycle/prior before local/fill)))
    (is (= 1/10 (lifecycle/prior reported local/fill)))
    (is (= "Both facts" (get-in row [:hole :typing :statement])))
    (is (= #{true false} (get-in reported [:mission :want-of "initial"])))
    (is (= #{} (lifecycle/finish reported)))
    (is (not (split/can-ask? worker-view before (worker-row before))))
    (is (lifecycle/worker-ready? worker-view reported row))
    (is (not (split/listed-ask? worker-view reported row)))
    (is (split/ask-now? worker-view reported row))
    (is (= [local/fill :stop division/ask] (get-in trace [:decisions 3 :decision :menu])))
    (is (= [local/fill :stop review] (get-in resumed [:decision :menu])))
    (is (= review (:action resumed)))
    ;; tryChoice has no extra entry. The cited 31.139507 uses one square,
    ;; which multiplies the full alphabet by 4 at each of the four turns.
    (is (empty? (get-in trace [:decisions 2 :decision :plan :entries])))
    (let [{:keys [lo hi]} (get-in trace [:decisions 2 :decision :plan :plans 0 :full-g])
          shift (* 4 (Math/log 4))]
      (is (<= (- 31.139507 1e-6) (+ (double lo) shift) (+ (double hi) shift)
              (+ 31.139507 1e-6))))
    (split-scores [(last (:decisions trace))] [[33.923439 36.514786]])
    (split-scores [resumed] [[35.350735 36.514786]])
    (is (= [11/20 2/11] (split/shares (lifecycle/prior reported local/fill) 2)
           (mapv :share (:parts proposal))))
    (is (= [draft] (split/pending worker-view saved "initial")))
    (is (= "One part at a time" (split/source-text saved row (:text worker-view) [:reason 3])))
    (is (split/parent-on? saved row (:parent proposal)))
    (is (not (split/parent-on? saved row (split/from-list row parts/conditions))))
    (is (split/accepts? {:saved saved} proposal))
    (let [reviewed (:saved (move/step worker-view saved review [:review proposal]))]
      (is (:accepted (peek (:splits reviewed)))))
    (is (= :no-mission (get-in stopped [:record :kind])))
    (is (= :stop-epoch (get-in stopped [:record :run :record :outcome :outcome])))
    (is (= :no-benefit-stated (get-in mixed [:record :run :record :account 1 :status])))
    (is (= 2/11 (get-in stopped [:record :run :record :alternatives 0 :chance])))
    (is (= [:not-done] (mapv :kind (:readings (feasibility/from-save saved)))))
    (is (= (:store result) (:store stopped)))
    (is (:valid? (whole/check worker-input result)))
    (is (:valid? (whole/check named stopped)))
    (let [restored (lifecycle/answer saved 4 "Ready" "receipt" true)
          choice (whole/plan restored worker-view [both-facts])]
      (is (= 1/2 (lifecycle/prior restored local/fill)))
      (is (= (:trail saved) (pop (:trail restored))))
      (is (empty? (split/pending worker-view restored "initial")))
      (is (split/ask-now? worker-view restored (worker-row restored)))
      (is (= [local/fill :stop division/ask] (get-in choice [:decision :menu])))
      (is (= local/fill (:action choice)))
      (split-scores [choice] [[33.923439 31.139507]]))))

(deftest worker-readiness
  (let [first-three (whole/click worker-input worker-reply 3)
        saved (get-in first-three [:store "a"])
        trail (:trail saved)
        before (get-in first-three [:record :trace :moves 2 :before])
        mismatch (lifecycle/apply worker-view before local/fill
                                  [:fill "Both facts" local/mismatch [] nil])
        without-list (assoc saved :trail (vec (rest trail)))
        waiting (-> saved
                    (assoc-in [:mission :rows 0 :needs] ["earlier"])
                    (update-in [:mission :rows] conj
                               (assoc-in (worker-row parts/listed-start) [:hole :id] "earlier"))
                    (assoc-in [:mission :want-of "earlier"] #{:earlier}))]
    (is (nil? (split/parent-statement without-list (worker-row without-list))))
    (is (split/ask-now? worker-view without-list (worker-row without-list)))
    (is (= [division/ask] (split/split-offers worker-view without-list (worker-row without-list))))
    (is (= [local/fill :stop] (lifecycle/actions worker-view saved)))
    (is (= :fill (first (peek (:trail mismatch)))))
    (doseq [state [(assoc-in saved [:mission :want-of "initial"] #{true})
                   (assoc-in saved [:mission :stated] #{true})]]
      (is (lifecycle/worker-ready? worker-view state (worker-row state)))
      (is (= [division/ask] (split/split-offers worker-view state (worker-row state)))))
    (doseq [[reason state]
            [[:fresh parts/listed-start]
             [:settled (assoc-in saved [:mission :stated] #{true false})]
             [:failed-fill mismatch]
             [:operator-answer (lifecycle/answer mismatch 3 "Ready" "receipt" true)]
             [:earlier-report (update saved :trail conj (nth trail 2))]
             [:old-report (assoc-in saved [:trail 3 1 :text-hash] "old")]
             [:old-row (assoc-in saved [:mission :rows 0 :hole :place :reading :content-sha256] "old")]
             [:other-statement (assoc-in saved [:trail 3 1 :statement] "Other facts")]
             [:operator (assoc-in saved [:mission :rows 0 :hole :resolver] {:kind :operator})]
             [:waiting waiting]]]
      (is (false? (lifecycle/worker-ready? worker-view state (worker-row state))) (name reason))
      (is (false? (split/can-ask? worker-view state (worker-row state))) (name reason))
      (is (= [] (split/split-offers worker-view state (worker-row state))) (name reason)))))

(deftest no-worker-report-keeps-plan
  (doseq [[view saved patterns] [[local/view local/fresh []]
                                 [local/view local/fitted [local/p]]
                                 [division/written-view division/drafted []]]]
    (let [old (with-redefs [split/can-ask? split/listed-ask?]
                (whole/plan saved view patterns))
          current (whole/plan saved view patterns)]
      (is (= (:action old) (:action current)))
      (is (= (get-in old [:decision :menu]) (get-in current [:decision :menu])))
      (is (= (get-in old [:decision :plan :plans]) (get-in current [:decision :plan :plans])))
      (is (= old current)))))

;; WholeClickLemma and WholeClickQuotedLemma at 717bc2ca81.
(defn- lemma-proposal [parent source shares]
  (let [statement "Use the lemma to show true"]
    (-> parts/plan
        (assoc :parent parent :name "lemma" :text (:text worker-view)
               :assembly statement :source {true source}
               :parts [(assoc parts/b :share (first shares))
                       (assoc parts/a :share (second shares) :needs ["B"])])
        (assoc-in [:review :proposal] statement)
        (assoc-in [:fit 0 :square :then] #{true})
        (assoc-in [:fit 0 :cite true :end-byte] 4))))

(defn- lemma-report [ticket]
  [:not-done {:row "initial" :statement "Show true" :worker "worker"
              :reason "Need the lemma" :receipt ticket :assumptions []}])

(defn- lemma-input []
  (let [reading (:reading parts/narrow-pattern)]
    (-> worker-input
        (assoc :conditions (constantly nil) :fact (constantly true)
               :view (constantly (assoc worker-view :library [(local/listing (:pattern parts/narrow-pattern))
                                                              (local/listing (:pattern division/q))])))
        (assoc-in [:raw :pub :sources 0 1] (:source reading))
        (assoc-in [:raw :roster 1 :pin] (:source reading)))))

(defn- lemma-reply [saved _ action]
  (case action
    [:fit-row "initial"] [:fit [[parts/narrow-pattern "Show true" lifecycle/fit-yes]]]
    [:type-hole "initial" ["name" "name-v1"]] [:typing parts/narrow-pattern "Show true" "type" :adequate #{} ""]
    [:attempt-fill "initial"] (lemma-report (if (= 2 (count (:trail saved))) "first" "second"))
    [:ask-split "initial"] [:proposals [(split/draft (lemma-proposal (worker-row saved) [:reason 2] [11/20 2/11]))]]
    [:split-by "initial" "lemma"] [:review (lemma-proposal (worker-row saved) [:reason 2] [11/20 2/11])]
    [:attempt-fill "B"] [:fill "Show false" (assoc local/pass :hole-id "B" :artifact-revision "fill") [] nil]
    [:attempt-fill "A"] [:fill "Show true" (assoc local/pass :hole-id "A" :artifact-revision "finish") [] nil]
    :nothing))

(deftest whole-click-lemma
  (let [i (lemma-input)
        first-run (whole/click i lemma-reply)
        trace (get-in first-run [:record :trace])
        asked (get-in first-run [:store "a"])
        restored (lifecycle/answer asked 4 "The missing input is ready." "answer" true)
        later (assoc i :saved {"a" restored} :patterns {"a" [parts/narrow-pattern]})
        next-run (whole/click later lemma-reply)
        next-trace (get-in next-run [:record :trace])
        moves (:moves next-trace)
        reviewed (get-in moves [1 :after])
        after-b (get-in moves [2 :after])
        finished (get-in next-run [:store "a"])
        proposal (get-in reviewed [:splits 0 :proposal])]
    (is (= [local/fitting local/typing local/fill division/ask] (mapv :action (:moves trace))))
    (is (= [:length-reached 4] (:ending trace)))
    ;; WholeClickLemma.savedFirstWork, nextReady and nextClick at 717bc2ca81.
    (is (= [:fitted :typing :not-done :proposals] (mapv first (get-in trace [:last :trail]))))
    (is (= (conj (get-in trace [:last :trail])
                 [:length-reached 4 true true [[:draft "initial" "hash" "lemma"]] false])
           (:trail asked)))
    (is (= 2/11 (:chance (feasibility/from-save asked))))
    (is (= 2/3 (:chance (feasibility/from-save restored))))
    (is (= (conj (:trail asked)
                 [:operator-answer 4 "The missing input is ready." "answer" true ["initial"]])
           (:trail restored)))
    (is (= 1/2 (:belief (lifecycle/find-row restored "initial"))))
    (is (= [local/fill [:split-by "initial" "lemma"] [:attempt-fill "B"] [:attempt-fill "A"]]
           (mapv :action moves)))
    (is (= [11/20 2/11] (mapv :share (:parts proposal))))
    (is (= 1/10 (split/before proposal)))
    (is (= 11/18 (split/after proposal)))
    (is (= [11/12 2/3] (mapv :belief (get-in reviewed [:mission :rows]))))
    (is (= 99/100 (:belief (lifecycle/find-row after-b "B"))))
    (is (= 891/950 (:belief (lifecycle/find-row finished "initial"))))
    (is (= ["initial" "B" "A"] (mapv #(get-in % [:hole :id]) (get-in finished [:mission :rows]))))
    (is (= :delivered (:ending next-trace)))
    (is (= #{true false} (lifecycle/finish finished)))
    (is (lifecycle/delivered finished))
    (is (:valid? (whole/check i first-run)))
    (is (:valid? (whole/check later next-run)))))

(defn- quoted-reply [saved _ action]
  (case (first action)
    :fit-row [:fit [[(pattern-for false) "One fact" lifecycle/fit-yes]]]
    :ask-split [:proposals [(split/draft
                             (lemma-proposal (split/from-list (worker-row saved) (get-in saved [:trail 0 1]))
                                             [:condition 0 0] [3/4 2/3]))]]
    :nothing))

(defn- score-difference [decision left right]
  (let [plans (get-in decision [:decision :plan :plans])
        a (:full-g (nth plans left))
        b (:full-g (nth plans right))]
    [(- (double (:lo a)) (double (:hi b))) (- (double (:hi a)) (double (:lo b)))]))

(defn- quoted-cost [law]
  ;; V-LEAN-140 §6. Subtract the sole fit's cost from the review.
  ;; The common alphabet and adequacy terms cancel.
  (let [cost (fn [dist]
               (reduce + (for [[facts mass] dist :when (pos? mass)]
                           (* mass (Math/log (double (/ mass (if (contains? facts true) 3 1))))))))]
    (* 2 (- (cost law) (cost {#{} 3/4 #{true} 1/4})))))

(deftest whole-click-quoted-lemma
  (let [judged (assoc parts/conditions :conditions [(first (:conditions parts/conditions))])
        v (assoc worker-view :library [(local/listing (:pattern (pattern-for false)))
                                       (local/listing (:pattern division/q))])
        i (assoc input :conditions {"a" judged} :fact {"a" true} :view (constantly v))
        result (whole/click i quoted-reply)
        trace (get-in result [:record :trace])
        [first-fit ask review] (:decisions trace)
        saved (get-in result [:store "a"])
        draft (get-in saved [:trail 2 3 0])
        parent (:parent draft)
        proposal (lemma-proposal parent [:condition 0 0] [3/4 2/3])]
    ;; WholeClickQuotedLemma.firstFour. The dependent last part has no
    ;; credit without the lemma, so another fit beats review.
    (is (= [local/fitting division/ask local/fitting local/fitting]
           (mapv :action (:moves trace))))
    (is (= [division/ask local/fitting] (:plan-ties ask)))
    (is (= 1 (:plan-ties trace)))
    (is (= #{true} (get-in saved [:trail 1 3])))
    (is (= "Name" (get-in parent [:hole :typing :statement])))
    (is (= [3/4 2/3] (mapv :share (:parts draft))))
    (is (= [27/28 18/19] (mapv split/posterior (:parts proposal))))
    (is (= [draft] (split/pending v saved "initial")))
    (is (= [:refused-before :refused-before] (mapv #(get % 2) (drop 3 (get-in trace [:last :trail])))))
    (is (= 1/2 (lifecycle/typing-belief saved "initial")))
    (is (not (lifecycle/delivered saved)))
    (is (= [:length-reached 4] (:ending trace)))
    (is (= [1/2304 1/6912 1/13824]
           (mapv #(get-in % [:decision :plan :price]) [first-fit ask review])))
    (doseq [[lo hi] [(score-difference first-fit 1 0) (score-difference ask 2 0)]]
      (is (<= (- 2.042041 1e-6) lo hi (+ 2.042041 1e-6))))
    (let [lean {#{} 48410/60000 #{false} 549/20000 #{true false} 9943/60000}
          current (split-plan/forecast v saved draft)
          [lo hi] (score-difference review 1 0)]
      (is (< (Math/abs (- 0.170375 (quoted-cost lean))) 1e-6))
      (is (= lean current))
      (is (<= (- 0.170375 1e-6) lo hi (+ 0.170375 1e-6))))
    (is (:valid? (whole/check i result)))))

(deftest live-name-limit
  ;; LifecycleLemmaNames.budgetRefusal, asksAgain. The prepared
  ;; ledger's next request is the same after the rejected batch.
  (let [start (parts/lemma-start #{0})
        missed (parts/lemma-miss start)
        p (parts/lemma-inner missed)
        v (parts/lemma-view p)
        request [:ask-split "L"]
        draft (split/draft p)
        refused (get-in (move/step v missed request [:proposals [draft]]) [:saved])
        entry (peek (:trail refused))
        next (whole/plan refused v [])
        review [:split-by "L" "inner"]
        staged (update missed :trail conj [:proposals "L" "hash" [draft]])
        rejected (:saved (move/step v staged review [:review p]))]
    (is (split/ask-now? v missed (lifecycle/find-row missed "L")))
    (is (= [:rejected request :too-many-names [:proposals [draft]]] entry))
    (is (= (update missed :trail conj entry) refused))
    (is (= 1 (split/over-limit-count refused)))
    (is (= [:too-many-names] (split/limit-words missed entry)))
    (is (= request (:action next)))
    (is (move/check v refused [] 4 next))
    (is (= [:rejected review :too-many-names [:review p]] (peek (:trail rejected))))
    (is (= 0 (split/over-limit-count rejected)))
    (is (= #{1} (split/reserved-names rejected)))
    (is (= [true false] (mapv :accepted (:splits rejected))))))

(deftest two-open-list-controls
  ;; Quoted.several. Compare with the previous listed route for a fresh
  ;; list, an in-hand part and a refused statement.
  (let [v division/view
        before (fn [view s row]
                 (and (lifecycle/may-split? view s row)
                      (step/can-work? (get-in s [:mission :rows]) row)
                      (some? (split/parent-statement s row))))]
    (doseq [s [parts/listed-start division/on-list division/refused-on-list]]
      (let [r (worker-row s)
            parent (split/from-list r parts/conditions)
            old (with-redefs [split/listed-ask? before] (whole/plan s v []))
            current (whole/plan s v [])]
        (is (= "Name\nrequired." (get-in parent [:hole :typing :statement])))
        (is (= (:action old) (:action current)))
        (is (= (:plan-ties old) (:plan-ties current)))
        (is (= (get-in old [:decision :menu]) (get-in current [:decision :menu])))
        (is (= (get-in old [:decision :plan :plans]) (get-in current [:decision :plan :plans])))))))

(deftest saved-length-and-grace
  ;; WholeClick.WithoutResult.emptyWrites, Reject, nextBare and oneInARow.
  (let [empty-replies (fn [_ _ action]
                        (if (= :fit-row (first action)) local/none-answer [:supply []]))
        writes (whole/click input empty-replies)
        rejected (whole/click (assoc input :saved {"a" typed}) (constantly :nothing))
        one (whole/click input (constantly fit-reply) 1)
        two (whole/click (fit-first input) (constantly v1) 1)
        save #(get-in % [:store "a"])
        ending #(peek (:trail (save %)))
        chance #((:feasible (whole/feed (:store %) raw)) "a")
        bare [:length-reached 4 false false [] false]
        useful [:length-reached 1 false false [[:fitted "initial" "hash" ["name" "name-v1"]]] false]]
    (is (= [local/fitting local/writing local/writing local/writing]
           (mapv :action (get-in writes [:record :trace :moves]))))
    (is (= (repeat 4 local/fill) (map :action (get-in rejected [:record :trace :moves]))))
    (is (= bare (ending writes) (ending rejected)))
    (is (= useful (ending one)))
    (is (= [:length-reached 1 true false [] true] (ending two)))
    (is (= [2/11 2/11 2/3 2/3] (mapv chance [writes rejected one two])))
    (is (= #{:store} (:failures (whole/check input 1 (assoc-in one [:store "a" :trail 1 5] true)))))
    (is (= (get-in one [:record :trace :last]) fitted))
    (is (= [:length-reached 0 false false [] false]
           (peek (get-in (whole/click input replies 0) [:store "a" :trail]))))
    (let [delivered (whole/click input replies 3)]
      (is (= :delivered (get-in delivered [:record :trace :ending])))
      (is (= filled (save delivered))))
    (is (= (:last (get-in one [:record :trace])) (get-in one [:record :trace :moves 0 :after])))
    (is (= {} (whole/store-at {} (:record one) 0)))
    (is (= (:store one) (whole/store-at {} (:record one) 2)))
    (let [ended (whole/click input misses 3)
          saved (save ended)
          no (lifecycle/answer saved 3 "No" "r" false)
          yes (lifecycle/answer no 3 "Yes" "r" true)]
      (is (= [["initial" [:not-better]]] (lifecycle/answer-target no 3)))
      (is (= 1/2 (lifecycle/prior yes local/fill)))
      (is (= yes (lifecycle/answer yes 3 "Again" "r2" true)))
      (is (some? (lifecycle/answer-target yes 3)))
      (is (= (lifecycle/answer-target (update yes :trail conj [:rejected local/fill :wrong-action :nothing]) 3)
             (lifecycle/answer-target yes 3))))
    (let [old (assoc input :saved {"a" (save one)} :patterns {"a" [(pattern-for "a")]})
          quiet (whole/click old (constantly :nothing) 1)]
      (is (= [:length-reached 1 false false [] true] (ending quiet)))
      (is (= 2/11 (chance quiet))))
    (let [first-trace (whole/drive written-run 2 fresh local/view)
          first-store (whole/close-store {} "a" first-trace 2)
          second-trace (whole/drive written-run 1 (get first-store "a") (:view first-trace)
                                    (:patterns first-trace))
          second-store (whole/close-store first-store "a" second-trace 1)]
      (is (= [:length-reached 2 false false [[:written "initial" "hash" (:pattern alternative)]] false]
             (peek (get-in first-store ["a" :trail]))))
      (is (= [:length-reached 1 false false [[:fitted "initial" "hash" (:pattern alternative)]] true]
             (peek (get-in second-store ["a" :trail]))))
      (is (= [2/3 2/11] (mapv #((:feasible (whole/feed % raw)) "a") [first-store second-store]))))
    ;; WholeClick.lengthPlan. Keep the complete decision, including ties.
    (doseq [result [writes rejected one two]]
      (let [{:keys [last view patterns]} (get-in result [:record :trace])]
        (let [before (whole/plan last view patterns)
              after (whole/plan (save result) view patterns)]
          ;; The Clojure record also carries the input twice for replay.
          (is (= (save result) (get-in after [:decision :saved]) (get-in after [:decision :plan :saved])))
          (is (= before (-> after
                            (assoc-in [:decision :saved] last)
                            (assoc-in [:decision :plan :saved] last)))))
        (is (= (split/used {:saved last}) (split/used {:saved (save result)})))))))

(deftest previous-ending
  ;; WholeClick.previousBare. A no is quiet, as are other non-endings.
  (let [bare [:length-reached 4 false false [] false]
        no [:operator-answer 0 "No" "r" false []]
        yes (assoc no 4 true)
        quiet [:rejected local/fill :wrong-action :nothing]
        prior #(lifecycle/previous-bare? (into [bare] %))]
    (is (false? (lifecycle/previous-bare? [])))
    (is (prior [quiet no quiet]))
    (is (prior [bare]))
    (doseq [reset [[:returned [] false] yes (assoc bare 2 true) (assoc bare 3 true)]]
      (is (false? (prior [reset quiet no]))))))

(deftest review-and-batch-at-length
  ;; WholeClickSplit.acceptedCounts and DeniedBatch. A different assembly
  ;; misses the draft. A matching draft can also fail at review.
  (let [first-run (whole/click (split-input) split-reply)
        trace (get-in first-run [:record :trace])
        view (:view trace)
        saved (:last trace)
        review (fn [answer]
                 (let [step (whole/step saved view {:action division/review} [:review answer])
                       after (get-in step [:move :after])]
                   [(mapv :accepted (:splits after))
                    (whole/length-entry {:last after :view (:view step) :moves [(:move step)]} 1)]))
        denied (whole/drive (fn [s v action]
                              (if (and (= division/ask action) (= 4 (count (:trail s))))
                                [:proposals [split-draft (assoc split-draft :name "second")]]
                                (split-reply s v action)))
                            4 parts/listed-start division/view)]
    (is (= [[true] [:length-reached 1 true false [] false]] (review split-answer)))
    (is (= [[] [:length-reached 1 false false [] false]] (review (assoc split-answer :assembly "different"))))
    (is (= [[false] [:length-reached 1 false false [] false]] (review (assoc split-answer :review nil))))
    (is (= :shared-part-ids (get-in denied [:last :trail 4 2])))
    (is (= [[:written "initial" "hash" (:pattern split-pattern)]] (whole/left denied)))
    (is (= [] (whole/remaining saved view (assoc (peek (:trail saved)) 2 "other"))))
    (is (= [[:draft "initial" "hash" (:name split-draft)]]
           (whole/remaining saved view (peek (:trail saved)))))))

(deftest new-work-only
  ;; A new supply leaves two keys in reply order. An earlier untested
  ;; write is still available but belongs to another click.
  (let [old (whole/drive written-run 2 fresh local/view)
        saved (get (whole/close-store {} "a" old 2) "a")
        pattern (fn [id]
                  (-> (local/draft (assoc alternative :pattern [id id]))
                      (assoc-in [:parts :then] id)))
        reply (fn [_ _ action]
                (if (= local/fitting action)
                  local/none-answer
                  [:supply [(pattern "z") (pattern "y")]]))
        trace (whole/drive reply 2 saved (:view old) (:patterns old))
        final (:last trace)
        view (:view trace)
        old-write (get-in old [:last :trail 1])]
    (is (= [local/fitting local/writing] (mapv :action (:moves trace))))
    (is (= [[:written "initial" "hash" (:pattern alternative)]]
           (whole/remaining final view old-write)))
    (is (= [[:written "initial" "hash" ["z" "z"]] [:written "initial" "hash" ["y" "y"]]]
           (whole/left trace))))
  (let [reply (fn [_ _ action]
                (if (= local/fitting action) fit-reply (assoc v1 4 :inadequate)))
        trace (whole/drive reply 2 fresh local/view)]
    (is (= [local/fitting local/typing] (mapv :action (:moves trace))))
    (is (= [:length-reached 2 false false [] false] (whole/length-entry trace 2)))))

(deftest no-length-entry-without-a-comparison
  ;; Made up: the Lean comparisons are total. A comparison that does not
  ;; separate, or a writing without a writer, met only after the last move.
  (let [refusal {:refusal [:unseparated-attempt "initial"]}
        reason [:plan-refusal (:refusal refusal)]
        actions lifecycle/actions
        late (fn [view saved] (if (empty? (:trail saved)) (actions view saved) refusal))]
    (with-redefs [lifecycle/actions late]
      (let [result (whole/click input (constantly fit-reply) 1)
            trace (get-in result [:record :trace])
            forged (assoc trace :ending [:length-reached 1])]
        (is (= [local/fitting] (mapv :action (:moves trace))))
        (is (= reason (get-in trace [:ending :reason])))
        (is (= [:outside-lean reason] ((juxt :kind :reason) (:record result))))
        ;; The move is saved and no ending is made up.
        (is (= fitted (:last trace) (get-in result [:store "a"])))
        ;; As for every outside-Lean record: replay agrees, no certificate.
        (is (= {:valid? false :failures #{:outside-lean}} (whole/check input 1 result)))
        (is (= {:refusal :outside-lean} (whole/preference-at input (:record result) 1)))
        (is (= refusal (whole/preference-at input {:kind :work :id "a" :trace forged} 1)))
        (is (= refusal (whole/left trace) (whole/length-entry forged 1)))
        (is (= {} (whole/close-store {} "a" forged 1)))
        (is (= refusal (whole/ending-class forged nil)))
        (is (false? (:valid? (whole/check-trace 1 fresh local/view forged))))))
    (is (= [[:fitted "initial" "hash" (:pattern local/p)]]
           (whole/remaining fitted local/view (peek (:trail fitted)))))
    (let [old [:written {:row "other" :text-hash "old" :patterns [(:pattern local/alt)]}]]
      (is (= {:refusal [:missing-pattern-writer 0]}
             (whole/remaining (assoc fitted :trail (into [old] (:trail fitted))) local/view
                              (peek (:trail fitted))))))
    (let [writing [:written {:row "initial" :text-hash "hash" :patterns [[(:pattern local/p) "w"]]}]]
      (with-redefs [split/can-ask? (constantly refusal)]
        (is (= refusal (whole/remaining typed local/view writing)))))
    ;; The first move's refusal stands when another move follows it.
    (let [trace (whole/drive (fn [_ _ action] (if (= local/fitting action) fit-reply v1))
                             2 fresh local/view)]
      (is (= [local/fitting local/typing] (mapv :action (:moves trace))))
      (with-redefs [lifecycle/actions (constantly refusal)]
        (is (= refusal (whole/left trace)))))
    ;; An undecided judge settles it: the menu is not asked for.
    (let [asked (atom 0)]
      (with-redefs [lifecycle/may-judge? (constantly refusal)
                    lifecycle/actions (fn [_ _] (swap! asked inc) [])]
        (is (= refusal (whole/remaining fitted local/view (peek (:trail fitted)))))
        (is (= 0 @asked))))))

(defn measured-frame [attempt wait]
  (fn [_ _ action]
    (case (if (vector? action) (first action) action)
      :fit-row ["fit" [:whole :medium]]
      :type-hole ["type" [:whole :high]]
      :attempt-fill ["attempt" attempt]
      :stop ["wait" wait])))

(deftest measured-click-and-checkpoints
  ;; WholeClick.Example.measuredRun and failedTrace at 10cdf1a1fb.
  (let [seed (cost/initial-costs)
        first-receipts [{:id "fit" :kind :fit-row :mark [:whole :medium]}
                        {:id "type" :kind :type-hole :mark [:whole :high]}]
        before-attempt (cost/carry-costs seed first-receipts)]
    (doseq [[mark wait] [[[:whole :high] [:whole :low]]
                        [[:whole :low] [:unknown []]]
                        [[:incomplete :medium ["judge"]] nil]
                        [[:unknown []] nil]]]
      (let [i (assoc input :costs seed :frame (measured-frame mark wait))
            {:keys [record store] :as result} (whole/click i misses)
            trace (:trace record)
            wait-receipt (when wait {:id "wait" :kind :stop :mark wait})
            marks (conj first-receipts {:id "attempt" :kind :attempt-fill :mark mark})
            marks (if wait (conj marks wait-receipt) marks)]
        (is (= [local/fitting local/typing local/fill] (mapv :action (:moves trace))))
        (is (= {:costs (:counts before-attempt) :learned nil}
               (get-in trace [:moves 2 :before :current])
               (get-in trace [:moves 2 :after :current])))
        (is (= wait-receipt (:wait trace)))
        (is (= (if wait :returned :unmeasured) (first (:ending trace))))
        (is (= (if wait (when (= :unknown (first wait)) wait) mark) (whole/cost-issue trace)))
        (is (= marks (whole/receipts trace) (whole/receipts-at trace 3)))
        (is (= first-receipts (whole/receipts-at trace 2)))
        (is (= (cost/carry-costs seed marks) (whole/costs-at seed record 4)))
        (is (= store (:store (whole/machine-at i record 4))))
        (is (every? #(not (contains? (get (whole/store-at {} record %) "a") :current)) (range 5)))
        (is (= {:valid? true :failures #{}} (whole/check i result)))
        (is (= #{:missing-cost-table} (:failures (whole/check (dissoc i :costs) result))))
        (is (= {:valid? true :failures #{}}
               (whole/check-trace 4 fresh local/view [] trace :no-list seed)))
        (is (= #{:missing-cost-table}
               (:failures (whole/check-trace 4 fresh local/view trace))))
        (is (not (:valid? (whole/check i
                           (assoc-in result [:record :trace :moves 2 :after :current] nil)))))
        (is (not (:valid? (whole/check i
                           (assoc-in result [:record :trace :moves 2 :receipt :kind] :fit-row)))))
        (when wait
          (is (not (:valid? (whole/check i
                             (update-in result [:record :trace] dissoc :wait))))))))))

(deftest unmeasured-delivery-still-saves
  ;; WholeClick.Example.unknownDelivery.
  (let [seed (cost/initial-costs)
        mark [:unknown ["judge"]]
        i (assoc input :costs seed :frame (measured-frame mark nil))
        result (whole/click i replies)
        trace (get-in result [:record :trace])]
    (is (= [:unmeasured mark] (:ending trace)))
    (is (= filled (get-in result [:store "a"])))
    (is (lifecycle/delivered (:last trace)))
    (is (= 3 (count (:moves trace))))
    (is (:valid? (whole/check i result)))))

(deftest learns-before-planning-again
  ;; nextMoveCosts; V-LEAN-146 §7's four high stops put retry just ahead.
  (let [previous (cost-ex/high :stop 4)
        i (assoc input :saved {"a" typed} :costs previous
                       :frame (measured-frame [:whole :high] [:whole :low]))
        r (whole/click i misses)
        trace (get-in r [:record :trace])
        after (get-in trace [:moves 0 :after])
        learned (cost/update-costs previous (first (whole/receipts trace)))
        partial (assoc i :frame (measured-frame [:incomplete :low ["judge"]] nil))
        other (get-in (whole/click partial misses) [:record :trace])]
    (is (= local/fill (:action (whole/plan after local/view []))))
    (is (= :returned (:kind (whole/plan (whole/working learned after) local/view []))))
    (is (= [local/fill] (mapv :action (:moves trace))))
    (is (= {:costs (:counts learned) :learned nil} (get-in trace [:last :current])))
    (is (= :returned (first (:ending trace))))
    (is (= {:costs (:counts previous) :learned nil} (get-in other [:last :current])))
    (is (= [:unmeasured [:incomplete :low ["judge"]]] (:ending other)))
    (is (:valid? (whole/check i r)))))

(deftest next-mission-and-operator-answer-read-the-table
  ;; WholeClick.carryTo and resetReads. A0 choices use the table on the next save.
  (let [seed (cost/initial-costs)
        i (assoc input :raw raw4 :costs seed :frame (measured-frame [:whole :high] nil))
        after (whole/carry-to i replies nil)
        second (whole/decide after)
        history (:store (whole/click input misses))
        current (cost-ex/high :stop 4)
        end (dec (count (get-in history ["a" :trail])))
        restored (whole/answer-machine (assoc input :saved history) "a" end "yes" "answer" true)
        learned (whole/answer-machine (assoc input :saved history :costs current)
                                      "a" end "yes" "answer" true)]
    (is (= "d" (get-in second [:row :id])))
    (is (= (pref/project (:counts (:costs after)) (:preferences after))
           (get-in second [:before :current])))
    (is (= 73/33 (get-in second [:before :current :learned :high])))
    (is (= (+' 1 (get-in seed [:counts :attempt-fill :high]))
           (get-in after [:costs :counts :attempt-fill :high])))
    (is (not-any? #(contains? % :current) (vals (:saved after))))
    (is (= 1/2 (lifecycle/prior (get-in restored [:saved "a"]) local/fill)))
    (is (= 1/10 (lifecycle/prior (get-in learned [:saved "a"]) local/fill)))
    (is (not (contains? (get-in learned [:saved "a"]) :current)))))

(deftest unmeasured-split-review-is-saved-before-the-cut
  ;; WholeClick.measuredStep, savedLast and checkpoint. Prepared review;
  ;; Lean's worked unmeasured-delivery example is a fill, not a split.
  (let [seed (cost/initial-costs)
        reply [:review (division/unlevelled-review division/answer)]
        saved {"a" division/drafted}
        after (split-move/apply division/written-view division/drafted division/review reply)]
    (doseq [mark [[:unknown ["assembly"]] [:incomplete :low ["assembly"]]]]
      (let [calls (atom [])
            answer (fn [_ _ action] (swap! calls conj action) reply)
            frame (constantly ["review" mark])
            trace (whole/drive answer 4 division/drafted division/written-view [] frame seed)
            record {:id "a" :trace trace}
            next-save (get (whole/store-at saved record 1) "a")]
        (is (= [division/review] @calls))
        (is (= [:unmeasured mark] (:ending trace)))
        (is (= after next-save (:last trace) (get-in trace [:moves 0 :after])))
        (is (= 1 (split/unlevelled-reviews next-save)))
        (is (empty? (split/pending division/written-view next-save "initial")))
        (is (= :attempt-fill (first (:action (whole/plan next-save division/written-view [])))))
        (is (:valid? (whole/check-trace 4 division/drafted division/written-view [] trace :no-list seed)))))
    (let [unframed (whole/drive (constantly reply) 1 division/drafted division/written-view)]
      (is (:valid? (whole/check-trace 1 division/drafted division/written-view unframed))))
    (doseq [[p mark expected] [[(second reply) [:whole :low] :split-review-requires-unmeasured-receipt]
                                [division/answer [:unknown []] :split-review-requires-whole-receipt]]]
      (let [trace (whole/drive (constantly [:review p]) 1 division/drafted division/written-view []
                              (constantly ["review" mark]) seed)
            check (whole/check-trace 1 division/drafted division/written-view [] trace :no-list seed)]
        (is (= {:valid? false :failures #{expected}} check))))))

(deftest frame-measures-only-completed-actions
  (let [seen (atom [])
        frame (fn [_ _ action] (swap! seen conj action) ["one" [:whole :low]])
        i (assoc input :costs (cost/initial-costs) :frame frame)]
    (whole/click i (constantly nil) 0)
    (whole/click i (constantly nil) 1)
    (is (empty? @seen))
    (let [result (whole/click i
                             (fn [s v action]
                               (swap! seen conj :reply)
                               (replies s v action)) 1)
          trace (get-in result [:record :trace])]
      (is (= [:reply local/fitting] @seen))
      (is (= [:length-reached 1] (:ending trace)))
      (is (= [[:fit-row :whole]]
             (mapv (juxt :kind (comp first :mark)) (whole/receipts trace))))
      (is (not (contains? (get-in result [:store "a"]) :current)))
      (is (:valid? (whole/check i 1 result))))))

(deftest saved-observations-have-no-cost-label
  ;; LifecycleFillCostLabel.fill, typingEntry, Same.choose and Same.actions.
  (let [typed-plan (whole/plan typed local/view [(pattern-for "a")])
        filled-plan (whole/plan filled local/view [(pattern-for "a")])
        labelled-entry (peek (:trail typed))]
    (doseq [level cost/levels]
      (let [fill-without-level (dissoc (assoc evidence :cost level) :cost)
            typing-without-level
            (update-in (assoc-in labelled-entry [1 :observation :evidence :cost] level)
                       [1 :observation :evidence] dissoc :cost)
            saved-typing (assoc typed :trail (conj (pop (:trail typed)) typing-without-level))
            actual-typing (lifecycle/apply local/view fitted local/typing v1)
            saved-fill (lifecycle/apply local/view saved-typing local/fill
                                        [:fill q fill-without-level [] nil])]
        (is (= typed actual-typing saved-typing))
        (is (= filled saved-fill))
        (is (= 9/10 (lifecycle/typing-belief saved-typing "initial")
               (lifecycle/prior saved-fill local/fill)))
        (is (lifecycle/delivered saved-fill))
        (is (= typed-plan (whole/plan saved-typing local/view [(pattern-for "a")])))
        (is (= filled-plan (whole/plan saved-fill local/view [(pattern-for "a")])))
        (is (= (feasibility/from-save typed) (feasibility/from-save saved-typing)))
        (is (= (feasibility/from-save filled) (feasibility/from-save saved-fill)))))))

(deftest cost-labels-refused-before-writing-a-fill
  ;; The carrier check names the old format even if the value is nil.
  (let [rebuttal (assoc evidence :value :passing-witness)
        missed (assoc evidence :value :recorded-mismatch)
        review [:fill q missed [] {:rebuttal ["Checked again" rebuttal] :diagnosis nil}]
        before (get-in (whole/decide (assoc input :saved {"a" typed})) [:before])]
    (is (lifecycle/delivered (lifecycle/apply local/view before local/fill review)))
    (doseq [reply [(assoc-in v2 [2 :cost] :low)
                    (assoc-in v2 [2 :cost] nil)
                    (assoc-in review [4 :rebuttal 1 :cost] :high)
                    (assoc-in review [4 :rebuttal 1 :cost] nil)]]
      (is (false? (boolean (lifecycle/verdict? reply))))
      (is (= {:error :observation-cost-label :saved before}
             (lifecycle/apply local/view before local/fill reply)
             (lifecycle/click local/view before reply)
             (split-move/apply local/view before local/fill reply)
             (move/step local/view before local/fill reply))))
    (let [table (cost/initial-costs)
          i (assoc input :costs table :frame (measured-frame [:whole :high] nil))
          result (whole/click i replies)
          record (:record result)
          final (get-in result [:store "a" :trail 2 2])]
      ;; LifecycleFillCostLabel.Example.high counts the receipt once.
      (is (= evidence final))
      (is (= (inc' (get-in table [:counts :attempt-fill :high]))
             (get-in (whole/costs-at table record 4) [:counts :attempt-fill :high])))
      (is (= 1 (count (filter #(= :attempt-fill (:kind %)) (whole/receipts (:trace record)))))))))

(deftest recorded-data-replays-each-ending
  (let [seed (cost/initial-costs)
        whole-mark (measured-frame [:whole :high] [:whole :low])
        cut-mark [:unknown ["judge"]]
        split-reply (constantly [:review (division/unlevelled-review division/answer)])
        cases [[:delivered 3 fresh local/view replies whole-mark :delivered]
               [:length 1 fresh local/view replies whole-mark [:length-reached 1]]
               [:measured-return 4 fresh local/view misses whole-mark returned]
               [:plain-return 4 fresh local/view misses nil returned]
               [:missing-pattern 4 fitted local/view replies whole-mark
                [:missing-pattern "initial" (:pattern (pattern-for "a"))]]
               [:unmeasured-fill 4 fresh local/view replies (measured-frame cut-mark nil)
                [:unmeasured cut-mark]]
               [:unmeasured-review 4 division/drafted division/written-view split-reply
                (constantly ["review" cut-mark]) [:unmeasured cut-mark]]
               [:refused-verdict 4 fresh local/view (constantly nil) whole-mark nil]]]
    (doseq [[label n saved view reply frame ending] cases]
      (let [trace (whole/drive reply n saved view [] frame seed)
            result (whole/recorded-trace n saved view [] nil (boolean frame) seed trace)]
        (if ending
          (is (= ending (:ending trace)) (name label))
          (is (= :outside-lean (get-in trace [:ending :kind])) (name label)))
        (is (= trace result) (name label))))
    ;; Old traces omit the attempted move and its invalid measurement.
    ;; Supply them explicitly when exercising the pure transition.
    (let [trace (whole/drive replies 1 fresh local/view [] (constantly nil) seed)
          empty-trace (#'whole/initial-trace fresh local/view [])
          request (#'whole/trace-request empty-trace 1 nil true)
          decision (:decision request)
          prepared (whole/step fresh local/view decision (replies fresh local/view (:action request)))
          result (#'whole/trace-after-step (:trace request) decision prepared true nil seed)]
      (is (= {:kind :outside-lean :lean-record? false :reason :invalid-receipt} (:ending trace)))
      (is (= trace (:trace result)))
      (is (= #{:ending :outside-lean}
             (:failures (whole/check-trace 1 fresh local/view [] trace :no-list seed)))))))

(deftest edge-uses-the-request-and-checked-ending
  (let [seed (cost/initial-costs)
        seen (atom [])
        frame (measured-frame [:whole :high] [:whole :low])
        reply (fn [prefix saved view action]
                (swap! seen conj [:reply prefix saved view action])
                (misses saved view action))
        measure (fn [prefix saved view action]
                  (swap! seen conj [:measure prefix saved view action])
                  (frame saved view action))
        drive #'whole/drive-indexed
        trace (drive reply 4 fresh local/view [] nil measure seed)
        moves (:moves trace)
        expected (loop [i 0 view local/view events []]
                   (if (= i (count moves))
                     (conj events [:measure moves (:last trace) view :stop])
                     (let [{:keys [before action verdict]} (get moves i)
                           args [(subvec moves 0 i) before view action]]
                       (recur (inc i) (lifecycle/next view before action verdict)
                              (conj events (into [:reply] args) (into [:measure] args))))))]
    (is (= returned (:ending trace)))
    (is (= expected @seen))
    (reset! seen [])
    (let [invalid (fn [prefix saved view action]
                    (swap! seen conj [:reply prefix saved view action])
                    nil)
          refused (drive invalid 4 fresh local/view [] nil measure seed)]
      (is (= [[:reply [] fresh local/view local/fitting]] @seen))
      (is (= :outside-lean (get-in refused [:ending :kind]))))
    (reset! seen [])
    (let [delivered (drive reply 4 filled local/view [] nil measure seed)
          limited (drive reply 0 fresh local/view [] nil measure seed)]
      (is (= :delivered (:ending delivered)))
      (is (= [:length-reached 0] (:ending limited)))
      (is (empty? @seen)))
    ;; The edge must preserve the checked result wherever the ending came from.
    (let [finished {:ending [:outside-fixture "preserve this value"]}]
      (with-redefs-fn {#'whole/trace-request (constantly {:kind :finished :trace finished})}
        #(is (= finished (drive reply 0 fresh local/view [] nil measure seed)))))))

(deftest recorded-step-missing-a-measurement-keeps-the-refusal-name
  (let [seed (cost/initial-costs)
        i (assoc input :costs seed :frame (measured-frame [:whole :high] [:whole :low]))
        result (whole/click i misses)
        trace (get-in result [:record :trace])
        changed (update-in trace [:moves 1] dissoc :receipt)
        replayed (whole/recorded-trace 4 fresh local/view [] nil true seed changed)]
    (is (= :invalid-receipt (get-in replayed [:ending :reason])))
    (is (= 1 (count (:moves replayed))))
    (is (= #{:moves :decisions :last :ending :end-decision :wait :outside-lean}
           (:failures (whole/check-trace 4 fresh local/view [] changed :no-list seed))))))

(defn- learning-frame [id]
  (fn [_ _ action]
    [(str id (case (first action) :fit-row "/fit" :type-hole "/type" "/attempt"))
     [:whole :low]]))

(defn- learning-failure []
  (let [opening (:before (whole/row-to-start d reading {} "d"))
        pattern (pattern-for "d")
        fit (lifecycle/apply local/view opening local/fitting [:fit [[pattern q lifecycle/fit-yes]]])
        first (lifecycle/apply local/view fit local/typing (assoc v1 1 pattern))]
    (lifecycle/apply local/view first local/fill (misses first local/view local/fill))))

(defn- taught-by-hand [book id click-id]
  (let [fit (pref/observe book {:id (str id "/fit") :kind :fit-row :mark [:whole :low]} :fit-row nil)
        typing (pref/observe fit {:id (str id "/type") :kind :type-hole :mark [:whole :low]} :type-hole nil)
        delivery (pref/observe typing {:id (str id "/attempt") :kind :attempt-fill :mark [:whole :low]}
                               :attempt-fill :passing-witness)]
    (pref/close-click delivery click-id :focused)))

(deftest click-learning-and-the-next-choice
  ;; WholeClickLearning.start, learned, classRead, secondChoice, second and waitCount.
  ;; Theorems for the prepared two-mission example with d already failed.
  (let [failed (learning-failure)
        i (assoc input :raw raw4 :saved {"d" failed} :frame (learning-frame "a") :click-id "first")
        following (whole/carry-to i replies nil "second")
        book (:preferences following)
        first-book (taught-by-hand (pref/initial-book) "a" "first")
        quiet (whole/drive replies 1 (lifecycle/apply local/view typed local/fill
                                                     (misses typed local/view local/fill))
                           local/view [] (constantly ["between" [:whole :low]]) (:costs following))
        between (whole/learn-wait quiet book)
        with-wait (assoc following :preferences between :costs
                         (cost/carry-costs (:costs following) (whole/receipts quiet)))]
    (is (= 2/11 (:chance (feasibility/from-save failed))))
    (is (= 1/10 (lifecycle/prior failed local/fill)))
    (is (= failed (get-in following [:saved "d"])))
    (is (lifecycle/delivered (get-in following [:saved "a"])))
    (is (= "second" (:click-id following)))
    (is (= first-book book))
    (is (= (+ 1100/223 1) (get-in book [:upper :counts :focused])))
    (is (= (+ 80/33 1) (get-in book [:lower :counts :low])))
    (is (= #{"a/fit" "a/type" "a/attempt"} (get-in book [:lower :seen])))
    (is (= [1323/2453 700/2453 100/2453 30/2453 300/2453]
           (get-in (whole/ready following) [:raw :preference])))
    (is (= [] (:moves quiet)))
    (is (= returned (:ending quiet)))
    (is (= (conj (get-in book [:lower :history]) {:id "between" :guarded true :outcome [nil :low]})
           (get-in between [:lower :history])))
    (is (= (:upper book) (:upper between)))
    (is (= (:saved following) (:saved with-wait)))
    (doseq [next-input [following with-wait]]
      (let [next-run (whole/click next-input replies)]
        (is (nil? (run/selected (get-in next-run [:record :run]))))
        (is (= :no-mission (get-in next-run [:record :kind])))
        (is (= (:saved next-input) (:store next-run)))))))

(deftest preference-checkpoints-and-ordered-learning
  ;; WholeClick.replayPreferences and finalPreferences, tested on a measured
  ;; failed attempt and wait. The call order is observed separately.
  (let [seed (pref/initial-book)
        i (assoc input :click-id "stop" :costs (cost/initial-costs)
                       :frame (measured-frame [:whole :high] [:whole :low]))
        record (:record (whole/click i misses))
        trace (:trace record)
        [fit typing attempt] (:moves trace)
        one (pref/observe seed (:receipt fit) :fit-row nil)
        two (pref/observe one (:receipt typing) :type-hole nil)
        three (pref/observe two (:receipt attempt) :attempt-fill :recorded-mismatch)
        waited (pref/observe three (:wait trace) :stop nil)
        closed (pref/close-click waited "stop" :stop-the-line)
        calls (atom [])
        observe pref/observe
        close pref/close-click]
    (is (= returned (:ending trace)))
    (is (= [false false false true true] (mapv #(whole/closed-at? record %) (range 5))))
    (is (= [seed one two closed closed] (mapv #(whole/preference-at i record %) (range 5))))
    (is (= closed (:preferences (whole/machine-at i record 4))))
    (is (= (get-in seed [:lower :counts]) (get-in closed [:lower :counts])))
    (is (= [{:id "attempt" :guarded true :outcome [:recorded-mismatch :high]}
            {:id "wait" :guarded true :outcome [nil :low]}] (get-in closed [:lower :history])))
    (with-redefs [pref/observe (fn [book receipt kind verdict]
                                 (swap! calls conj kind)
                                 (observe book receipt kind verdict))
                  pref/close-click (fn [book id ending]
                                     (swap! calls conj :close)
                                     (close book id ending))]
      (is (= closed (whole/preference-at i record 3))))
    (is (= [:fit-row :type-hole :attempt-fill :stop :close] @calls))
    (let [length (assoc trace :ending [:length-reached 3])]
      (is (= three (whole/learn-at length seed 3)))
      (is (= three (whole/learn-at (dissoc length :wait) seed 4))))
    (let [unmeasured (dissoc trace :wait)]
      (is (= (pref/observe three nil :stop nil) (whole/learn-at unmeasured seed 3))))))

(deftest wait-and-typed-return-teach-different-readings
  ;; WholeClickLearning.Wait.cheapWait and typedReturn. The latter prepares
  ;; the return after real fit and typing steps, as in the theorem.
  (let [seed (pref/initial-book)
        failed (lifecycle/apply local/view typed local/fill (misses typed local/view local/fill))
        quiet (whole/drive replies 1 failed local/view [] (constantly ["between" [:whole :low]])
                           (cost/initial-costs))
        book (whole/learn-wait quiet seed)
        progress (assoc (whole/drive replies 2 fresh local/view) :ending returned)
        record {:kind :work :id "a" :trace progress}
        saved (get (whole/store-at {} record 2) "a")
        learned (whole/preference-at (assoc input :click-id "progress") record 2)]
    (is (= [] (:moves quiet)))
    (is (= returned (:ending quiet)))
    (is (= (pref/observe seed (:wait quiet) :stop nil) book))
    (is (= [{:id "between" :outcome [nil :low] :guarded true}] (get-in book [:lower :history])))
    (is (= (get-in seed [:lower :counts]) (get-in book [:lower :counts])))
    (is (nil? (whole/record-class record :focus)))
    (is (= 2/11 (:chance (feasibility/from-save saved))))
    (is (= 1 (:unclassified learned)))
    (is (= 1 (:unmeasured-waits learned)))
    (is (empty? (get-in learned [:upper :history])))))

(deftest learning-the-counted-fill
  ;; WholeClickLearning.Audit.counted, auditMiss, rejected, replacement and approved.
  (let [seed (pref/initial-book)
        receipt {:id "trial" :kind :attempt-fill :mark [:whole :high]}
        mismatch (assoc evidence :value :recorded-mismatch)
        bad [:fill q mismatch [] nil]
        judged [:with-reading bad 0 mismatch]
        audited (whole/drive (constantly judged) 1 typed local/view []
                             (constantly ["trial" [:whole :high]]) (cost/initial-costs))
        tried (lifecycle/apply local/view typed local/fill bad)
        repeated (assoc (:move (whole/step tried local/view {:action local/fill} bad)) :receipt receipt)
        review {:diagnosis nil :rebuttal ["The witness was overlooked" evidence]}
        replacement (assoc (:move (whole/step typed local/view {:action local/fill} (assoc bad 4 review)))
                           :receipt receipt)
        split-save (:saved (split/split-row parts/initial parts/plan))
        first-a (lifecycle/apply parts/view split-save [:attempt-fill "A"] (#'parts/pass parts/a))
        failure (assoc mismatch :hole-id "B" :artifact-revision "worker-B")
        judgment (assoc failure :artifact-revision "judge-B")
        response [:with-reading [:fill (:statement parts/b) failure [] nil] 0 judgment]
        approved (assoc (:move (whole/step first-a parts/view {:action [:attempt-fill "B"]} response))
                        :receipt receipt)
        guarded (pref/observe seed receipt :attempt-fill :recorded-mismatch)
        passed (pref/observe seed receipt :attempt-fill :passing-witness)]
    (is (= [:fill :part-refuted] (mapv first (take-last 2 (get-in audited [:last :trail])))))
    (is (= :no-standing-split (get-in audited [:last :trail 3 1 :reason])))
    (is (= guarded (whole/learn-at audited seed 1) (whole/learn-at audited guarded 1)))
    (is (= :reused-revision (get-in repeated [:after :trail 3 2])))
    (is (nil? (whole/outcome repeated)))
    (is (= (pref/observe seed receipt :attempt-fill nil) (whole/learn-move seed repeated)))
    (is (= #{"trial"} (get-in (whole/learn-move seed repeated) [:lower :seen])))
    (is (= :passing-witness (whole/outcome replacement)))
    (is (= passed (whole/learn-move seed replacement) (whole/learn-move passed replacement)))
    (is (= :part-refuted (first (peek (get-in approved [:after :trail])))))
    (is (nil? (:reason (second (peek (get-in approved [:after :trail]))))))
    (is (= :recorded-mismatch (whole/outcome approved)))
    (is (= guarded (whole/learn-move seed approved) (whole/learn-move guarded approved)))
    (is (= [{:id "trial" :outcome [:recorded-mismatch :high] :guarded true}]
           (get-in guarded [:lower :history])))))

(deftest click-identity-and-the-worked-relation
  ;; Prepared cases for click ids, the raw relation and non-work records.
  (let [seed (pref/initial-book)
        i (assoc input :click-id "first" :frame (learning-frame "a"))
        record (:record (whole/click i replies))
        first-book (whole/preference-at i record 3)
        seen (atom [])
        by-id (assoc-in i [:raw :relation] (fn [id] (swap! seen conj id)
                                             (if (= "a" id) :associated :focus)))
        related (whole/preference-at by-id record 3)
        missing (whole/preference-at (dissoc i :click-id) record 3)
        invalid {:status :refused :reason :invalid-preference-book}]
    (is (= ["a"] @seen))
    (is (= :related (get-in related [:upper :history 0 :outcome])))
    (is (= 1 (:unclassified missing)))
    (is (= (:upper seed) (:upper missing)))
    (is (= missing (whole/preference-at (assoc i :click-id nil) record 3)))
    (is (= first-book (whole/preference-at (assoc i :preferences first-book) record 3)))
    (is (= seed (whole/preference-at i record 0)))
    (doseq [bad [nil {} (assoc seed :unclassified -1)]]
      (is (= invalid (whole/preference-at (assoc i :preferences bad) record 0))))
    (doseq [kind [:no-mission :error]]
      (let [empty-record {:kind kind}]
        (is (whole/closed-at? empty-record 0))
        (is (= (pref/close-click seed "first" nil)
               (whole/preference-at i empty-record 0) (whole/preference-at i empty-record 9)))))
    (doseq [outside [(assoc record :kind :outside-lean)
                     (assoc-in record [:trace :ending] {:kind :outside-lean})]]
      (is (= {:refusal :outside-lean} (whole/preference-at i outside 0)
             (whole/preference-at i outside 3))))))

(deftest carry-two-clicks-and-never-higher
  ;; Prepared deliveries of a and d. WholeClick.carriedPreferences,
  ;; nextClickPreference and neverHigher, with exact guarded/learned ratios.
  (let [seed (pref/initial-book)
        i (assoc input :raw raw4 :click-id "first" :frame (learning-frame "a") :extra :kept)
        following (whole/carry-to i replies (learning-frame "d") "second")
        d-pattern (pattern-for "d")
        answer (fn [_ _ action]
                 (case (first action)
                   :fit-row [:fit [[d-pattern q lifecycle/fit-yes]]]
                   :type-hole (assoc v1 1 d-pattern)
                   :attempt-fill v2))
        twice (whole/carry-to following answer nil)
        one (taught-by-hand seed "a" "first")
        two (taught-by-hand one "d" "second")
        ratios (fn [book]
                 (let [u (pref/upper-preference book) l (pref/lower-preference book)]
                   [(/ (get u 3) (get u 0)) (/ (get l 6) (get l 0))]))]
    (is (= one (:preferences following)))
    (is (= two (:preferences twice)))
    (is (= [30/1100 5/80] (ratios seed)))
    (is (= [30/1323 5/113] (ratios one)))
    (is (= [30/1546 5/146] (ratios two)))
    (is (= :kept (:extra twice)))
    (is (= (:raw i) (:raw twice)))
    (is (contains? twice :click-id))
    (is (nil? (:click-id twice)))
    (is (= (pref/selection-preference two) (get-in (whole/ready twice) [:raw :preference])))))

(deftest every-move-uses-its-receipt
  ;; Prepared write, unmeasured split review and unmeasured delivery.
  (let [seed (pref/initial-book)
        write (whole/drive written-run 2 fresh local/view []
                           (fn [_ _ action] [(name (first action)) [:whole :low]]) (cost/initial-costs))
        review (whole/drive (constantly [:review (division/unlevelled-review division/answer)])
                            4 division/drafted division/written-view []
                            (constantly ["review" [:unknown ["judge"]]]) (cost/initial-costs))
        cut (whole/drive replies 4 fresh local/view []
                         (measured-frame [:unknown ["judge"]] nil) (cost/initial-costs))]
    (is (= #{"fit-row" "write-pattern"} (get-in (whole/learn-at write seed 2) [:lower :seen])))
    (is (= #{"review"} (get-in (whole/learn-at review seed 1) [:lower :seen])))
    (is (= #{"fit" "type" "attempt"} (get-in (whole/learn-at cut seed 3) [:lower :seen])))
    (is (= 1 (:unmeasured-attempts (whole/learn-at cut seed 3))))
    (is (= 0 (:unmeasured-waits (whole/learn-at cut seed 3))))))

(defn- low-learning [n]
  (let [receipts (mapv (fn [id] {:id (str "cheap-" id) :kind :attempt-fill :mark [:whole :low]})
                       (range n))]
    {:costs (cost/carry-costs (cost/initial-costs) receipts)
     :preferences (reduce (fn [book receipt] (pref/observe book receipt :attempt-fill :passing-witness))
                          (pref/initial-book) receipts)}))

(defn- two-typed-rows [belief]
  (let [other (-> (get-in typed [:mission :rows 0])
                  (assoc-in [:hole :id] "other")
                  (assoc-in [:hole :typing :statement] "other statement")
                  (assoc :belief belief))]
    (-> typed
        (update-in [:mission :rows] conj other)
        (assoc-in [:mission :want-of "other"] #{:other}))))

(defn- two-answers [saved view action]
  (if (= "other" (second action))
    [:fill "other statement" (assoc evidence :hole-id "other" :artifact-revision "second") [] nil]
    (replies saved view action)))

(defn- low-frame [_ _ action]
  [(if (= :stop action) "wait" (str "try-" (second action))) [:whole :low]])

(defn- loop-observations [f]
  (let [history (atom [])
        learn whole/learn-move
        result (with-redefs [whole/learn-move (fn [book move]
                                                (let [after (learn book move)]
                                                  (swap! history conj after)
                                                  after))]
                 (f))]
    [result @history]))

(deftest working-uses-both-histories
  ;; WholeClick.workingPreference and a prepared guarded-only reading.
  (let [table (cost/initial-costs)
        seed (pref/initial-book)
        pass (:preferences (low-learning 1))
        guarded (pref/observe seed {:id "wait" :kind :stop :mark [:whole :low]} :stop nil)]
    (is (identical? typed (whole/working table seed typed)))
    (doseq [book [pass guarded]]
      (let [working (whole/working table book typed)]
        (is (= (pref/project (:counts table) book) (:current working)))
        (is (= typed (cost/persisted working)))))
    (let [step (whole/step typed local/view (whole/plan typed local/view []) v2)
          r {:id "trial" :kind :attempt-fill :mark [:whole :low]}
          after (whole/after-receipt table seed step r)]
      (is (= (whole/learn-move seed (:move after)) (:preferences after)))
      (is (= (pref/project (:counts (:costs after)) (:preferences after))
             (get-in after [:next-saved :current]))))))

(deftest measured-loop-and-checkpoint-agree
  ;; WholeClick.measuredRun, nextMoveCosts and nextMovePreference. The
  ;; extra delivery and two-row cases are prepared. The wait belongs to
  ;; the checkpoint, after the loop's last move.
  (let [seed (pref/initial-book)
        table (cost/initial-costs)
        frame (measured-frame [:whole :high] [:whole :low])
        i (assoc input :costs table :frame frame)
        two (assoc i :saved {"a" (two-typed-rows 1/2)} :frame low-frame)]
    (doseq [[source reply] [[i misses] [i replies] [two two-answers]]]
      (let [[result readings] (loop-observations #(whole/click source reply))
            trace (get-in result [:record :trace])
            moves (:moves trace)
            expected (vec (rest (reductions whole/learn-move seed moves)))]
        (is (= expected readings))
        (is (= (peek readings) (whole/learn-at (assoc trace :ending [:length-reached (count moves)])
                                              seed (count moves))))
        (is (= (count moves) (count readings)))
        (is (not (contains? trace :preferences)))
        (doseq [k (range 1 (inc (count moves)))]
          (let [costs (cost/carry-costs table (mapv :receipt (take k moves)))
                projected (pref/project (:counts costs) (get readings (dec k)))
                save (if (= k (count moves)) (:last trace) (get-in moves [k :before]))]
            (is (= projected (:current save)))))
        (is (:valid? (whole/check source result)))))))

(deftest second-row-reads-the-final-verdict
  ;; Prepared two-row clicks exercise nextMovePreference and Audit.replacement.
  (let [saved (two-typed-rows 1/2)
        table (cost/initial-costs)
        seed (pref/initial-book)
        failure (assoc evidence :value :recorded-mismatch)
        review {:diagnosis nil :rebuttal ["The witness was overlooked" evidence]}]
    (doseq [[reply outcome] [[v2 :passing-witness]
                             [[:fill q failure [] nil] :recorded-mismatch]
                             [[:fill q failure [] review] :passing-witness]]]
      (let [answer (fn [s v action] (if (= local/fill action) reply (two-answers s v action)))
            trace (whole/drive answer 2 saved local/view [] low-frame table seed)
            [first-move second-move] (:moves trace)
            book (whole/learn-move seed first-move)
            current (pref/project (:counts (cost/update-costs table (:receipt first-move))) book)
            hole (get-in trace [:decisions 1 :decision :hole])]
        (is (= [local/fill [:attempt-fill "other"]] (mapv :action (:moves trace))))
        (is (= outcome (whole/outcome first-move)))
        (is (= current (get-in second-move [:before :current])))
        (is (= (when (= :passing-witness outcome) (assoc (get-in seed [:lower :counts]) :low 113/33))
               (:learned current)))
        (is (= (pref/readout-preference current step/observations)
               (first (get-in hole [:trial :step 0 :C]))))
        (is (= 1 (count (get-in book [:lower :history]))))
        (is (:valid? (whole/check-trace 2 saved local/view [] trace :no-list table seed)))))))

(deftest loops-stop-learning-at-a-cut-or-without-a-frame
  ;; WholeClick.drive and TraceOn.learnAt have deliberately different domains.
  (let [seed (pref/initial-book)
        table (cost/initial-costs)
        [plain reads] (loop-observations #(whole/drive replies 4 fresh local/view))
        [cut used] (loop-observations
                    #(whole/drive replies 4 fresh local/view []
                                  (measured-frame [:unknown ["judge"]] nil) table seed))
        learned (whole/learn-at cut seed 3)]
    (is (empty? reads))
    (is (= 1 (:unmeasured-attempts (whole/learn-at plain seed 3))))
    (is (= 2 (count used)))
    (is (= (get-in cut [:moves 2 :after]) (:last cut)))
    (is (= [:unmeasured [:unknown ["judge"]]] (:ending cut)))
    (is (= #{"fit" "type"} (get-in (peek used) [:lower :seen])))
    (is (= #{"fit" "type" "attempt"} (get-in learned [:lower :seen])))
    (is (= 1 (:unmeasured-attempts learned)))
    (is (= 0 (:unmeasured-attempts (peek used))))))

(deftest fourth-pass-opens-the-second-row
  ;; Prepared crossing of the calculated C80 threshold during one click.
  (let [i (merge (assoc input :saved {"a" (two-typed-rows 1/10)} :frame low-frame)
                 (low-learning 3))
        result (whole/click i two-answers)
        trace (get-in result [:record :trace])]
    (is (= [local/fill [:attempt-fill "other"]] (mapv :action (:moves trace))))
    (is (= 212/33 (get-in trace [:moves 1 :before :current :learned :low])))
    (is (= :delivered (:ending trace)))
    (is (:valid? (whole/check i result)))))

(deftest receipt-identity-matters-even-when-scores-match
  ;; Prepared books with identical preferences but different seen ids.
  (let [seed (pref/initial-book)
        book (pref/observe seed {:id "earlier" :kind :fit-row :mark [:whole :low]} :fit-row nil)
        i (assoc input :preferences book)
        result (whole/click i replies)
        plain (whole/click input replies)
        trace (get-in result [:record :trace])
        without (get-in plain [:record :trace])]
    (is (= without (dissoc trace :starting-preferences)))
    (is (= book (:starting-preferences trace)))
    (is (:valid? (whole/check i result)))
    (is (false? (:valid? (whole/check input result))))
    (is (false? (:valid? (whole/check i plain))))
    (is (= #{:starting-preferences}
           (:failures (whole/check-trace 4 fresh local/view [] trace :no-list (cost/initial-costs) seed))
           (:failures (whole/check-trace 4 fresh local/view [] without :no-list (cost/initial-costs) book))))
    (let [idle (assoc input :raw (assoc raw :budget 38))
          marked (assoc idle :preferences book)
          stopped (whole/click marked replies)]
      (is (= :no-mission (get-in stopped [:record :kind])))
      (is (:valid? (whole/check marked stopped)))
      (is (contains? (:failures (whole/check idle stopped)) :starting-preferences)))))

(deftest rejected-attempt-uses-its-id
  ;; Audit.rejected, with the prepared four-pass book making a retry possible.
  (let [{:keys [costs preferences]} (low-learning 4)
        failed (lifecycle/apply local/view typed local/fill (misses typed local/view local/fill))
        [trace books] (loop-observations #(whole/drive misses 1 failed local/view [] low-frame
                                                        costs preferences))
        after (first books)]
    (is (= :reused-revision (get-in trace [:last :trail 3 2])))
    (is (nil? (whole/outcome (first (:moves trace)))))
    (is (= (get-in preferences [:lower :counts]) (get-in after [:lower :counts])))
    (is (= (get-in preferences [:lower :history]) (get-in after [:lower :history])))
    (is (contains? (get-in after [:lower :seen]) "try-initial"))
    (is (= after (whole/learn-at trace preferences 1)))))

(deftest three-and-four-passes-change-the-whole-click
  ;; C80's calculated threshold, exercised here through a prepared click
  ;; and an answer to a saved length ending. restoredIds tests beats.
  (let [ready (assoc-in typed [:mission :rows 0 :belief] 1/10)
        failed (lifecycle/apply local/view typed local/fill (misses typed local/view local/fill))
        saved (lifecycle/append-passive failed [:length-reached 1 false true [] false])]
    (doseq [[n action prior restored] [[3 nil 1/2 ["initial"]] [4 local/fill 1/10 []]]]
      (let [i (merge (assoc input :saved {"a" ready} :frame low-frame :click-id "first")
                     (low-learning n))
            result (whole/click i replies)
            trace (get-in result [:record :trace])
            carried (whole/carry-to i replies nil "next")
            before (whole/working (:costs i) (:preferences i) saved)
            answered (whole/answer-machine (assoc i :saved {"a" saved}) "a" 3 "yes" "answer" true)
            after (get-in answered [:saved "a"])]
        (is (= action (get-in trace [:moves 0 :action])))
        (is (= (if action :delivered :returned) (if (vector? (:ending trace))
                                                  (first (:ending trace)) (:ending trace))))
        (is (= (whole/preference-at i (:record result) 4) (:preferences carried)))
        (is (= (:store result) (:saved carried)))
        (is (= "next" (:click-id carried)))
        (is (= (= n 4) (lifecycle/beats before "initial")))
        (is (= prior (lifecycle/prior after local/fill)))
        (is (= restored (last (peek (:trail after)))))
        (is (not (contains? after :current)))
        (is (:valid? (whole/check i result)))))))

(deftest replay-uses-the-input-book
  ;; Prepared checks in both directions. A supplied book in a forged trace
  ;; cannot satisfy the missing starting input or repair a different choice.
  (let [table (cost/initial-costs)
        seed (pref/initial-book)
        learned (:preferences (low-learning 1))
        i (assoc input :saved {"a" typed} :costs table :frame low-frame)
        alternate (assoc i :preferences learned)
        base (whole/click i replies)
        other (whole/click alternate replies)]
    (is (= base (whole/click (assoc i :preferences seed) replies)))
    (doseq [[source book wrong wrong-book result] [[i seed alternate learned base]
                                                   [alternate learned i seed other]]]
      (let [trace (get-in result [:record :trace])
            checked (whole/check wrong result)
            replay (whole/check-trace 4 typed local/view [] trace :no-list table wrong-book)
            forged (assoc trace :preferences book)]
        (is (:valid? (whole/check source result)))
        (is (:valid? (whole/check-trace 4 typed local/view [] trace :no-list table book)))
        (is (false? (:valid? checked)))
        (is (contains? (:failures checked) :trace))
        (is (contains? (:failures replay) :moves))
        (is (contains? (:failures (whole/check-trace 4 typed local/view [] forged :no-list table wrong-book))
                       :moves))))
    (doseq [bad [nil {} (assoc seed :unclassified -1)]]
      (let [invalid (assoc i :preferences bad)
            error (pref/book-error bad)
            expected {:valid? false :failures #{:invalid-preference-book}}]
        (is (= error (whole/working table bad typed)))
        (is (= error (whole/drive replies 4 typed local/view [] low-frame table bad)))
        (is (= error (whole/answer-machine invalid "a" 0 "yes" "answer" true)))
        (is (= :outside-lean (get-in (whole/click invalid replies) [:record :kind])))
        (is (= expected (whole/check invalid base)))
        (is (= expected (whole/check-trace 4 typed local/view [] (get-in base [:record :trace])
                                           :no-list table bad)))))))
