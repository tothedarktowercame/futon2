(ns futon2.aif.wm.mission-run-record-test
  (:require [clojure.edn :as edn]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.benefit-observations :as events]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-expanded-record-test :as fixture]
            [futon2.aif.wm.mission-inputs :as inputs]
            [futon2.aif.wm.mission-menu-test :as m]
            [futon2.aif.wm.mission-record-test :as f]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as click]))

;; SelectionRunRecord.Example.raw, one and two. The supplied slice in the
;; theorem has cutoff 1 even when empty. The live reader uses the maximum.
(def one (assoc fixture/first-input :relation (constantly :focus) :records [] :slice ["slice" 1] :unread-count 7))
(def two (assoc fixture/single-input :relation (constantly :focus) :records [{:mission "c" :about ["y"] :at 1 :state :started}]
                :slice ["slice" 1] :unread-count 7))
(def conflict [{:mission "a" :about ["x"] :at 1 :state :started}
               {:mission "a" :about ["x"] :at 1 :state :backlog}])
(defn checked [raw stage number]
  (let [result (run/run raw)
        decoded (edn/read-string (pr-str result))]
    (is (= stage (:stage result)))
    (is (= (= stage :finished) (contains? (:outside-lean-record result) :beliefs)))
    (is (= number (run/stage result)))
    (is (:lean-record? result))
    (is (= result decoded))
    (is (= {:stage stage :valid? true :failures #{}
            :full (if (some? (get-in result [:record :rows])) :passed :not-recorded)}
           (run/check raw decoded)))
    result))

(deftest first-and-second
  ;; SelectionRunRecord.Example.firstRun, chosenA, secondRun, chosenC,
  ;; contributed and readsDecoded. Unit 19 accepted and single.
  (let [first-run (checked one :finished 3)
        second-run (checked two :finished 3)
        a (:record first-run)
        c (:record second-run)]
    (is (= 1 (run/selected first-run)))
    (is (= 2 (run/selected second-run)))
    (is (= [["a" []] ["c" []]] (:contributors first-run)))
    (is (= [["a" []] ["c" ["c"]]] (:contributors second-run)))
    (is (= 7 (:unread-count second-run)))
    (is (= ["slice" 1] (:slice second-run)))
    (is (= {"a" [] "c" ["c"]} (get-in c [:outside-lean-record :sources])))
    (is (= 7 (get-in c [:outside-lean-record :unread-count])))
    (is (= [42 50 92] ((juxt :original :added :budget) a)))
    (is (= [fixture/ready-row] (:rows a)))
    (is (= f/first-account (:account a)))
    (is (= [2 1 0 0 0 0 2] (:counts a)))
    (is (= [[0 2] [1 0] [2 0] [3 0] [4 0]] (:support a)))
    (is (= [[[0] [1 2]]] (:profiles a)))
    (is (= [[0 1] [0 2]] (mapv :pair (:alternatives a))))
    (is (= [[:prior 3/5] [:set 3/5]] (mapv :reading (:alternatives a))))
    (is (= [[:prior 3/5] [[:updated 1] 5/7]] (mapv :reading (:alternatives c))))
    (is (= {:outcome :chosen :receipt [92 92] :alternative [1 [0]] :indices #{0}
            :tied #{[1 [0]] [2 [0]]} :used 0} (:outcome a)))
    (is (= {:outcome :chosen :receipt [92 92] :alternative [2 [0]] :indices #{1}
            :tied #{[2 [0]]} :used nil} (:outcome c)))
    (is (= [1 2 false false 2] (pop (:ranking a))))
    (is (= [1] (mapv first (peek (:ranking a)))))
    (f/encloses (:stop-g a) 203688192726104/100000000000000)
    (doseq [entry (:alternatives a)]
      (f/encloses (:g entry) 7737453852408709/10000000000000000)
      (f/encloses (:risk entry) 10237453852408709/10000000000000000)
      (is (= 1/4 (:novelty entry))))
    (is (= [{:lo 1/2 :hi 1/2} {:lo 1/2 :hi 1/2}] (get-in a [:comparison :masses])))
    (f/encloses (get-in c [:alternatives 1 :g]) 5744422896307707/10000000000000000)
    (f/encloses (get-in c [:comparison :masses 1]) 5496614959424719/10000000000000000)
    (is (= [] (run/obs two "a")))
    (is (= [true] (run/obs two "c")))
    (is (= second-run (run/run (assoc two :observations (constantly []) :kernel (constantly 0)
                                      :stop-g 0 :habit [10 1] :sources {"y" ["wrong"]}))))))

(deftest foreign-reading-and-once
  ;; SelectionRunRecord.Example.foreignReading, once, contributed.
  (let [foreign (assoc one :records [{:mission "0" :about ["x"] :at 1 :state :started}])
        own-start {:mission "a" :about ["x"] :at 1 :state :started}
        pending (assoc one :pending #{"a"} :records [own-start])
        later (update pending :records conj (assoc own-start :at 2 :state :backlog))
        set-start (assoc one :records [(assoc own-start :mission "c" :about ["y" "z"])])
        result (run/run set-start)]
    (is (= [] (run/obs foreign "a")))
    (is (= [:prior 3/5] (get-in (run/run foreign) [:record :alternatives 0 :reading])))
    (is (= 5/7 (choice/read-q (events/read-with (:records foreign) (:store foreign)
                                               (:promised foreign) [:single "x"]))))
    (is (= [true] (run/obs pending "a")))
    (is (= [] (run/obs later "a")))
    (is (= [true] (run/obs (assoc pending :records [(assoc own-start :about ["other"]
                                                          :state :backlog)]) "a")))
    (is (= [true] (run/obs set-start "c")))
    (is (= [["a" []] ["c" ["c"]]] (:contributors result)))
    (is (= [[:updated 1] 5/7] (get-in result [:record :alternatives 1 :reading])))
    (is (= 2 (run/selected result)))
    (is (:valid? (run/check set-start result)))
    (is (= [] (run/obs (assoc one :pending #{"b"}) "b")))
    (is (= [] (run/obs (assoc one :pending #{"unknown"}) "unknown")))))

(deftest relevant-and-ignored
  ;; SelectionRunRecord.relevant, ignored and failure. The label is the
  ;; member whose own records disagree, here the second.
  (let [foreign (mapv #(assoc % :mission "0") conflict)
        own-set (mapv #(assoc % :mission "c" :about ["z"]) conflict)
        raw (assoc one :records foreign)
        result (run/run raw)
        both (assoc one :records (into foreign own-set))]
    (is (= :finished (:stage result)))
    (is (= [["x" "0" 1 [:started :backlog]]] (:ignored result)))
    (is (= ["z" "c" 1 [:started :backlog]] (:why (run/run both))))
    (is (= (:ignored result) (get-in (run/run both) [:context :ignored])))
    (is (= ["y" "c" 1 [:started :backlog]]
           (:why (run/run (assoc one :records [(first own-set)
                                              (assoc (second own-set) :about ["y"])])))))))

(deftest conflict-labels
  ;; SelectionRunRecord.conflictLabel. Mission "c" names y, then z.
  (let [item (fn [about state] {:mission "c" :about about :at 1 :state state})
        why (fn [records] (:why (checked (assoc one :records records) :decoder 1)))
        label (comp first why)]
    ;; Example.splitBenefits: neither benefit disagrees with itself.
    (is (= ["y" "c" 1 [:started :backlog]] (why [(item ["y"] :started) (item ["z"] :backlog)])))
    ;; Example.threeRecords and conflictingBenefit: only z disagrees with
    ;; itself, although y is mentioned at the same time.
    (let [three [(item ["y"] :started) (item ["z"] :started) (item ["z"] :backlog)]]
      (is (= ["z" "c" 1 [:started :backlog]] (why three)))
      (is (= "z" (label (reverse three))))
      ;; A disagreement about y at another time, or on another mission,
      ;; does not take the label at this one.
      (is (= "z" (label (into three [(assoc (item ["y"] :backlog) :at 2)
                                     (assoc (item ["y"] :completed) :at 2)]))))
      (is (= "z" (label (conj three (assoc (item ["y"] :backlog) :mission "0"))))))
    ;; V-LEAN-71, answer 5: the mission's order decides, not the record's.
    (is (= "y" (label [(item ["z" "y"] :started) (item ["z" "y"] :backlog)])))
    (is (= "y" (label [(item ["z" "y"] :started) (item ["y"] :backlog)])))
    (is (= "z" (label [(item ["z" "y"] :started) (item ["z"] :backlog)])))))

(deftest rejects-benefit-keyed-record
  ;; SelectionRunRecord.Valid. The previous contributor list for this
  ;; otherwise identical quiet run contains only the single benefit.
  (let [old (-> (run/run one)
                (assoc :contributors [["x" []]])
                (assoc-in [:record :outside-lean-record :sources] {"x" []}))]
    (is (false? (:valid? (run/check one old))))
    (is (contains? (:failures (run/check one old)) :contributors))))

(deftest sealed-input-replay
  ;; SelectionSurvivors.Example.draw and missing, SelectionDraw.expectedOutput.
  ;; The same unit 12 inputs can replay the choice from the recorded draw
  ;; without consulting entropy. The original Raw anchors the edit check.
  (let [path [:outside-lean-record :provisional :draw :value]]
    (with-redefs [inputs/random-word (fn [] (throw (ex-info "Unexpected draw" {})))]
      (doseq [[source draw winner used] [[one 0 "a" 0] [one 1/2 "c" 1/2]
                                         [one nil nil nil] [two 1/2 "c" nil]]]
        (let [raw (assoc source :draw draw)
              stored (edn/read-string (pr-str (run/run raw)))
              outcome (get-in stored [:record :outcome])
              target (run/selected stored)
              candidates (filter #(= :candidate (:status %)) (get-in stored [:record :account]))
              replay (assoc (dissoc source :draw) :draw (get-in stored path))]
          (is (= winner (when target (get-in (nth candidates (dec target)) [:row :id]))))
          (is (= used (:used outcome)))
          (is (= draw (get-in stored path)))
          (is (= stored (run/run replay)))
          (is (:valid? (run/check replay stored)))
          (if (nil? draw)
            (is (= [:draw] (:refusal outcome)))
            (let [edited (assoc-in stored path 1/4)]
              (is (= #{:outside-lean-record} (:failures (run/check raw edited))))
              (is (false? (:valid? (run/check raw edited))))))
          (when used
            (is (false? (:valid? (run/check raw (assoc-in stored [:record :outcome :used] 1/4)))))))))))

(deftest publication
  ;; SelectionRunRecord.Example.duplicate and SelectionMissionField.check.
  (doseq [[raw cause] [[(assoc-in one [:pub :candidates] ["a" "a"]) [:duplicate "a"]]
                       [(update one :roster pop) [:missing "b"]]
                       [(update one :roster conj (assoc m/a :id "z")) [:unexpected "z"]]
                       [(assoc-in one [:roster 3 :pin] nil) [:pin "a"]]]]
    (let [result (checked raw :publication 0)]
      (is (= cause (:why result)))
      (is (= (:pub raw) (first (:evidence result))))
      (is (nil? (run/selected result)))))
  (is (= [["d" m/pin] ["c" m/pin] ["e" m/pin] ["a" m/pin] ["b" m/pin]]
         (second (run/evidence one)))))

(deftest decoder
  ;; SelectionRunRecord.Example.conflict and unrelated.
  (doseq [budget [92 0]]
    (let [result (checked (assoc one :records conflict :budget budget) :decoder 1)]
      (is (= ["x" "a" 1 [:started :backlog]] (:why result)))
      (is (= f/first-account (get-in result [:context :account])))
      (is (= [2 1 0 0 0 0 2] (get-in result [:context :counts])))
      (is (nil? (run/selected result)))))
  (doseq [b ["z" "y"]]
    (let [result (checked (assoc one :records (mapv #(assoc % :about [b]) conflict)) :finished 3)]
      (is (= [[b "a" 1 [:started :backlog]]] (:ignored result)))
      (is (= 1 (run/selected result)))))
  ;; The earliest conflicting stamp on the first candidate wins.
  (let [records [{:mission "a" :at 1 :about ["y"] :state :backlog}
                 {:mission "a" :at 1 :about ["y"] :state :started}
                 {:mission "b" :at 0 :about ["x"] :state :started}
                 {:mission "b" :at 0 :about ["x"] :state :backlog}
                 {:mission "a" :at 5 :about ["x"] :state :started}
                 {:mission "a" :at 5 :about ["x"] :state :completed}
                 {:mission "a" :at 2 :about ["x"] :state :completed}
                 {:mission "a" :at 2 :about ["x"] :state :not-in-run}
                 {:mission "a" :at 2 :about ["x"] :state :started}]
        raw (assoc two :records records :slice ["slice" 5])]
    (doseq [history [records (reverse records)]]
      (is (= ["x" "a" 2 [:started :not-in-run :completed]]
             (:why (checked (assoc raw :records history) :decoder 1)))))))

(deftest decoder-conflict-before-stop
  ;; SelectionRunRecord.run and WholeClickUnnamed.run skip stop on conflict.
  ;; A nil preference would fail the stop score's vector check.
  (let [raw (assoc one :records conflict :preference nil)
        result (run/run raw)]
    (is (= [:decoder ["x" "a" 1 [:started :backlog]]]
           ((juxt :stage :why) result)))))

(deftest stop-before-budget
  ;; SelectionRunRecord.Example.stopFailure and stopped. The same charge
  ;; appears in the finished over-budget explanation of unit 19.
  (doseq [budget [92 0]]
    (let [result (checked (assoc one :preference [1 0 0 0 0] :budget budget) :stop 2)]
      (is (= [:inadmissible-risk] (:why result)))
      (is (= [42 50 budget] ((juxt :original :added :budget) result)))
      (is (= [[0 2] [1 0] [2 0] [3 0] [4 0]] (:support result)))
      (is (= [[[0] [1 2]]] (:profiles result)))
      (is (not-any? #(contains? result %) [:record :stop-g :alternatives :comparison]))
      (is (nil? (run/selected result)))))
  (let [result (checked (assoc one :budget 91) :finished 3)]
    (is (= {:refusal [:over-budget 92 91]} (get-in result [:record :outcome])))
    (is (nil? (get-in result [:record :rows])))
    (is (nil? (run/selected result)))))

(deftest unpicked-and-ignored
  ;; SelectionRunRecord.failure checks every candidate, including one
  ;; that no row reaches. Ignored stamps are listed even on a decoder failure.
  (let [raw (assoc two :roster [m/empty-d (assoc fixture/single-c :facts [:not-ready 0 0])
                                m/e m/a m/empty-b])
        history (into (mapv #(assoc % :about ["z"]) conflict)
                      (map #(assoc % :mission "c" :about ["y"]) conflict))
        result (checked (assoc raw :records history) :decoder 1)]
    (is (= ["y" "c" 1 [:started :backlog]] (:why result)))
    (is (= [["z" "a" 1 [:started :backlog]]] (get-in result [:context :ignored]))))
  (let [reader (run/run {:refusal [:invalid-json 2]})]
    (is (= :reader (:stage reader)))
    (is (nil? (run/stage reader)))
    (is (false? (:lean-record? reader)))
    (is (nil? (run/selected reader)))))

(deftest validity
  ;; SelectionRunRecord.Valid, alteredSources and alteredTime. Change
  ;; each outer field individually, including the reached context.
  (doseq [raw [(assoc-in one [:pub :candidates] ["a" "a"])
               (assoc one :records conflict)
               (assoc one :preference [1 0 0 0 0]) two]]
    (let [result (run/run raw)]
      (doseq [field (keys result)]
        (let [changed (assoc result field nil)
              check (run/check raw changed)]
          (is (false? (:valid? check)))
          (is (= (:stage result) (:stage check)))
          (is (contains? (:failures check) field) (str field))))
      (doseq [field (keys (:context result))]
        (is (= #{:context}
               (:failures (run/check raw (assoc-in result [:context field] nil))))))))
  (is (= #{:contributors} (:failures (run/check two (assoc (run/run two) :contributors [])))))
  (let [raw (assoc one :records conflict)]
    (is (= #{:why} (:failures (run/check raw (assoc-in (run/run raw) [:why 2] 2))))))
  (is (= #{:outcome}
         (:record-failures (run/check one (assoc-in (run/run one) [:record :outcome :indices] #{}))))))

(deftest changed-relation
  ;; SelectionRunRecord.ending. Compare the recorded relation by id as well
  ;; as the resulting score. Even a change to an unscored row is visible.
  (let [raw (assoc one :relation {"a" :focus "b" :associated "c" :focus
                                  "d" [:other 0] "e" [:other 0]})
        stored (run/run raw)
        path [:outside-lean-record :provisional :relation :value]]
    (is (:valid? (run/check raw stored)))
    (is (= (:relation raw) (get-in stored path)))
    (is (= #{:outside-lean-record}
           (:failures (run/check raw (assoc-in stored (conj path "e") :focus)))))
    (is (= #{:outside-lean-record}
           (:failures (run/check (assoc-in raw [:relation "e"] :focus) stored))))
    (is (false? (:valid? (run/check (assoc-in raw [:relation "a"] :associated) stored))))))

(deftest supplied-inputs
  (let [settings (get-in (run/run one) [:outside-lean-record :provisional])]
    (is (= #{:readiness :cone :unblocks :rank :flags :reach :scope :delivery :needs
             :benefit-links :stated :slice-source :slice-cutoff :unread-count :store
             :promised :channel :calibration :focus :relation :preference :temperature
             :draw :budget :class-limit} (set (keys settings))))
    (is (every? :reason (vals settings)))
    (is (= 32 (get-in inputs/provisional [:class-limit :value])))
    (is (= 7 (get-in settings [:unread-count :value])))
    (is (= 92 (get-in settings [:budget :value])))))

(defn many-classes [n]
  ;; One ready row with distinct exact q values. The first 32 are
  ;; admissible, and a 33rd creates one more class before the trial.
  (let [ids (mapv str (range 1 (inc n)))]
    (assoc one :pub (assoc m/pub :candidates ids :sources (mapv #(vector % m/pin) ids))
           :roster (mapv #(assoc m/a :id % :link % :kind [:single %]) ids)
           :store (into {} (for [i (range 1 (inc n))]
                             [(str i) {[:pending false :none] (/ i 100)
                                       [:capability false :none] (- 1 (/ i 100))}]))
           :class-limit 32 :budget 1000000)))

(deftest build-endings
  (let [result (run/run (many-classes 32))]
    (is (= :finished (:stage result)))
    (is (= 32 (count (get-in result [:record :outside-lean-record :classes]))))
    (is (= :valid (get-in result [:record :outside-lean-record :certificate :run]))))
  ;; The x and y weights are exp(1/4)/5 each, z has twice that
  ;; weight. Class totals coincide although G differs by log 2.
  (let [coincident (assoc fixture/three-input :relation (constantly :focus) :records [] :slice ["slice" 0]
                          :preference [1/5 1/10 2/5 1/10 1/5]
                          :store {"x" {[:pending false :none] 1}
                                  "y" {[:pending false :none] 1}
                                  "z" {[:capability false :none] 1}})]
    (doseq [[raw cause reason] [[(many-classes 33) :class-limit "a limit of the build, not a Lean refusal"]
                               [coincident :uncertified-class-action
                                "the Lean decides this case; the build refuses because the engine cannot certify an action"]]]
      (let [result (run/run raw)
            check (run/check raw result)]
        (is (= cause (first (:refusal result))))
        (is (= reason (:reason result)))
        (is (false? (:lean-record? result)))
        (is (nil? (run/selected result)))
        (is (nil? (get-in result [:result :trial])))
        (is (false? (:valid? check)))
        (is (:build-ending? check))
        (is (:reproduced? check))
        (is (false? (:reproduced? (run/check raw (dissoc result :reason)))))))
    (is (= [:class-limit 33 32] (:refusal (run/run (many-classes 33)))))
    (is (= [:class-limit 33 32] (:refusal (run/run (dissoc (many-classes 33) :class-limit)))))))

(defn- beliefs [raw]
  (get-in (run/run raw) [:outside-lean-record :beliefs]))

(defn- uniform [origin members]
  {:origin origin :belief (zipmap choice/benefit-states (repeat 1/15))
   :members members :q 3/5})

(defn- pending [members]
  ;; SelectionMissionReading.pendingQ. Each of the three pending states
  ;; has mass (1/15 * 3/4) / (7/20). Each other state has mass 1/21.
  {:origin [:updated 1] :members members :q 5/7
   :belief (into {} (for [state choice/benefit-states]
                      [state (if (= :pending (first state)) 1/7 1/21)]))})

(deftest prior-and-ledger-order
  ;; priorQ and readFor. The submission order of the single-input fixture
  ;; puts c before a. The ledger puts a first and excludes the other rows.
  (is (= [{:id "a" :link [:single "x"] :start (uniform :prior ["x"])
           :end :same :reports [] :supplied-by {:kind :none}}
          {:id "c" :link [:set ["y" "z"]] :start (uniform :set ["y" "z"])
           :end :same :reports [] :supplied-by {:kind :none}}]
         (beliefs one)))
  (is (= ["a" "c"] (mapv :id (beliefs two)))))

(deftest typing-supplies-one-pending-report
  ;; WholeClickEvidence.undated, singlePending and Example.observed.
  (let [raw (whole/feed {"a" click/typed} click/raw)
        [a b] (beliefs raw)]
    (is (= {:id "a" :link [:single "x"] :start (uniform :prior ["x"])
            :end (pending ["x"]) :reports [true] :supplied-by {:kind :typing}} a))
    (is (= (second (beliefs click/raw)) b))))

(deftest own-record-wins-even-when-it-silences-typing
  (let [event (first (:records two))
        with-typing (assoc two :pending #{"c"})
        history [event (assoc event :at 2 :state :backlog)]
        quiet (second (beliefs (assoc with-typing :records history)))]
    (is (= {:id "c" :link [:single "y"] :start (uniform :prior ["y"])
            :end (pending ["y"]) :reports [true]
            :supplied-by {:kind :records :records [event]}}
           (second (beliefs two)) (second (beliefs with-typing))))
    (is (= [] (:reports quiet)))
    (is (= :same (:end quiet)))
    (is (= {:kind :records :records history} (:supplied-by quiet)))))

(deftest set-and-unnamed-readings
  ;; setPending, WholeClickUnnamed.prior. Preserve the original event
  ;; with both names, although the decoder sees one projected event.
  (let [event {:mission "c" :about ["y" "z"] :at 1 :state :started}
        set-row (second (beliefs (assoc one :records [event])))
        unnamed (get-in (run/run (assoc click/only-b :pending #{"b"}) :wide)
                        [:outside-lean-record :beliefs 0])]
    (is (= (uniform :set ["y" "z"]) (:start set-row)))
    (is (= (pending ["y" "z"]) (:end set-row)))
    (is (= [true] (:reports set-row)))
    (is (= {:kind :records :records [event]} (:supplied-by set-row)))
    (is (= {:id "b" :link :none :start (uniform :prior []) :end :same
            :reports [] :supplied-by {:kind :none}} unnamed))))

(deftest all-candidates-and-every-score
  (let [raw (assoc click/raw :roster [click/e click/a (assoc click/b :facts [:ready 0 0])])
        extra (assoc one :pending #{"a" "c"})]
    (doseq [input [one two extra click/raw click/only-b raw (many-classes 3)]]
      (let [result (run/run input)
            rows (get-in result [:outside-lean-record :beliefs])
            record (:record result)]
        (is (= (mapv (comp :id :row) (filter #(= :candidate (:status %)) (:account record)))
               (mapv :id rows)))
        (doseq [{:keys [pair reading link]} (:alternatives record)]
          (let [{:keys [start end] :as row} (nth rows (dec (second pair)))
                final (if (= :same end) start end)]
            (is (= link (:link row)))
            (is (= reading [(:origin final) (:q final)]))))))
    (is (= ["a"] (mapv :id (beliefs raw))))
    (is (= ["a" "b"] (mapv :id (get-in (run/run raw :wide) [:outside-lean-record :beliefs]))))
    ;; A budget ending still has a finished explanation with no alternatives.
    (let [short (run/run (assoc one :budget 91))]
      (is (empty? (get-in short [:record :alternatives])))
      (is (= (beliefs one) (get-in short [:outside-lean-record :beliefs]))))))

(deftest replay-rejects-edited-belief-and-source
  (let [raw (assoc one :pending #{"a"})
        result (run/run raw)
        path [:outside-lean-record :beliefs 0]]
    (doseq [[tail value] [[[:start :belief [:pending false :none]] 1/7]
                          [[:end :belief [:pending false :none]] 1/15]
                          [[:supplied-by :kind] :records]]]
      (is (= #{:outside-lean-record}
             (:failures (run/check raw (assoc-in result (into path tail) value))))))))

(deftest early-endings-have-no-beliefs
  (doseq [raw [{:refusal [:field :links-unread]} (assoc one :roster [])
               (assoc one :records conflict) (assoc one :preference [1 0 0 0 0])
               (many-classes 33)]]
    (let [result (run/run raw)]
      (is (not= :finished (:stage result)))
      (is (not (contains? (:outside-lean-record result) :beliefs))))))

(deftest evidence-follows-roster-order
  ;; SelectionRunRecord.evidence, including a nil pin on a refused roster row.
  (is (= [:publication [["z" :pin-z] ["a" nil] ["b" :pin-b]]]
         (run/evidence {:pub :publication
                        :roster [{:id "z" :pin :pin-z}
                                 {:id "a"}
                                 {:id "b" :pin :pin-b}]}))))
