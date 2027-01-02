(ns futon2.aif.wm.reviewer-table-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.transcendental :as real]
            [futon2.aif.wm.pattern-use :as pattern]
            [futon2.aif.wm.reviewer-table :as table]))

(defn typing [word]
  (let [statement (if (= word :adequate) "first" "other")]
    [:typing {:before {:id "initial" :place {:reading {:content-sha256 "pin"}}}
              :observation {:proposal statement :verdict word :pattern ["pattern" "version"]
                            :evidence {:hole-id "initial" :artifact-revision "pin"
                                       :judge "first" :author "author"
                                       :evidence [:external-judgment "typing"]}}}
     #{} word #{} #{} ""]))

(defn fill [value judge]
  [:fill "first" {:hole-id "initial" :artifact-revision "artifact" :value value
                  :judge judge :author "author" :evidence [:external-judgment "work"]}
   1/2 9/10 []])

(defn diagnosis [kind]
  {:review {:rebuttal nil :diagnosis {:fault kind :judge "later" :receipt "diagnosis"
                                     :words "statement checked"}}
   :text-hash "pin"})

(defn saved [entry]
  {:mission {:entry {:id "mission"}} :trail [(typing :adequate) entry] :splits []})

(def pass-save (saved (fill :passing-witness "later")))
(def fault-save (saved (conj (fill :recorded-mismatch "later") (diagnosis :statement))))

(defn audited-case [i v]
  {:judgment {:id {:mission "audit" :row "row" :pin "pin" :statement "statement" :place i}
              :judge "first" :ticket "typing" :word v}
   :source [:reviewed] :later (inc i) :reader "second" :ticket "check"
   :result (if (= (< (mod i 6) 4) (= v :adequate)) :passing-witness :recorded-mismatch)})

(def audit-batch
  (into (mapv #(audited-case % :adequate) (range 6))
        (mapv #(audited-case % :inadequate) (range 6 12))))

(deftest start-law-posterior-and-fault
  ;; startLaw, startVerdict, startPosterior, startFault, estimateValues
  (is (= [[9/10 1/10] [1/10 9/10]]
         (mapv #(mapv (fn [v] (table/law table/seed % v)) [:adequate :inadequate]) [true false])))
  (is (= {:none-due 1 :adequate 0 :inadequate 0} (table/verdict-law table/seed nil nil)))
  (is (= {:none-due 0 :adequate 1/10 :inadequate 9/10}
         (table/verdict-law table/seed 0 [false])))
  (doseq [p [0 1/4 1/2 9/10 1] word [:adequate :inadequate]]
    (let [k (if (= word :adequate) 9/10 1/10)
          posterior (/ (* p k) (+ (* p k) (* (- 1 p) (- 1 k))))]
      (is (= posterior (table/posterior table/seed p word)))
      (is (= (/ posterior (+ posterior (* 9 (- 1 posterior))))
             (table/after-fault table/seed p word)))))
  (is (= [9/10 1/10 1/10 9/10]
         (for [o [:passing-witness :recorded-mismatch] b [true false]] (table/estimate o b)))))

(deftest linked-and-work-fault
  ;; linked, workFault, noSelf. The fixtures are original entries supplied to the reader.
  (let [p (first (table/from-save pass-save))
        m (first (table/from-save fault-save))
        id {:mission "mission" :row "initial" :pin "pin" :statement "first" :place 0}
        prev (first (:trail pass-save))
        work (second (:trail pass-save))]
    (is (= id (table/receipt-id p)))
    (is (= {:id id :judge "first" :ticket "typing" :word :adequate}
           (table/judgment-at pass-save 0)))
    (is (= [:passed "artifact"] (:source p)))
    (is (= [:fault "artifact"] (:source m)))
    (is (= [:passing-witness :recorded-mismatch] (mapv :result [p m])))
    (is (= "diagnosis" (:ticket m)))
    (is (false? (table/independent? (:judgment p) 1 "first" "different")))
    (is (= [] (table/from-save (assoc-in fault-save [:trail 1 6 :review :diagnosis :fault] :work))))
    (is (= [] (table/from-save (saved (fill :passing-witness "first")))))
    (is (= [] (table/from-save (assoc pass-save :trail [prev]))))
    (is (= :omission (:reason (table/judgment-at (assoc-in pass-save [:trail 0 4] #{:condition}) 0))))
    (is (= :changed-word (:reason (table/judgment-at (assoc-in pass-save [:trail 0 3] :inadequate) 0))))
    (is (= :wrong-pin (:reason (table/result-of (:judgment p) 1 (get-in fault-save [:trail 1 2])
                                                (assoc (diagnosis :statement) :text-hash "other")))))
    (let [d (assoc pass-save :trail [prev work work])
          l (pattern/read-ledger d)]
      (is (= [p] (table/from-save d)))
      (is (= :duplicate-fill (:reason (table/from-work d l [work 2])))))
    (let [split {:accepted true :original {:trail [prev]}
                 :proposal {:parent {:hole {:id "parent"}}
                            :parts [{:id "initial" :statement "first"}]}}]
      (is (= [] (table/from-save (assoc pass-save :splits [split])))))))

(deftest diagnosis-must-name-the-fill-judge
  (let [j (table/judgment-at fault-save 0)
        o (get-in fault-save [:trail 1 2])
        audit (assoc-in (diagnosis :statement) [:review :diagnosis :judge] "another-reviewer")]
    (is (= {:status :refused :reason :no-statement-diagnosis}
           (table/result-of j 1 o audit)))))

(deftest typing-evidence-must-name-the-row
  (let [s (assoc-in pass-save [:trail 0 1 :observation :evidence :hole-id] "another-row")]
    (is (= {:status :refused :reason :wrong-row} (table/judgment-at s 0)))))

(deftest seen-membership-handles-malformed-vectors
  (is (false? (table/seen? nil (:id (table/judgment-at pass-save 0)))))
  (is (false? (table/seen? {} (:id (table/judgment-at pass-save 0))))))

(deftest rejected-and-separate-check
  ;; The rejected typing may be independently checked, even without later work.
  (let [s (assoc pass-save :trail [(typing :inadequate)])
        j (table/judgment-at s 0)
        c {:id (:id j) :later 1 :reader "later" :ticket "review" :operator false :word :adequate}
        r (table/from-check s c)]
    (is (= [:inadequate :passing-witness] [(get-in r [:judgment :word]) (:result r)]))
    (is (= [:reviewed] (:source r)))
    (is (= [:operator] (:source (table/from-check s (assoc c :operator true)))))
    (is (= :not-independent (:reason (table/from-check s (assoc c :reader "first")))))
    (is (= :not-independent (:reason (table/from-check s (assoc c :later 0)))))
    (is (= :wrong-judgment (:reason (table/from-check s (assoc-in c [:id :statement] "different")))))
    (is (= :not-independent (:reason (table/from-check s (assoc c :ticket "typing")))))))

(deftest first-receipt-once-and-between-clicks
  (let [p (first (table/from-save pass-save))
        q (first (table/from-save fault-save))
        t (table/initial)
        once (table/update t p)]
    (is (= {:counts table/seed :seen []} t))
    (is (= {true {:adequate 99/10 :inadequate 1} false {:adequate 11/10 :inadequate 9}}
           (:counts once)))
    (is (= once (table/update once q)))
    (is (= once (table/update once p)))
    (is (= (table/carry t audit-batch)
           (table/carry (table/carry t (subvec audit-batch 0 6)) (subvec audit-batch 6))))))

(defn- run-batches [n]
  (let [once (concat (repeat 9 :passing-witness) [:recorded-mismatch])]
    (reduce #(table/add %1 :adequate %2) table/seed (apply concat (repeat n once)))))

(deftest drift-approvals-and-sample
  (doseq [n (range 6)]
    (let [c (run-batches n)
          a (+ 9 (* 41/5 n))
          b (+ 1 (* 9/5 n))]
      (is (= {true {:adequate a :inadequate 1} false {:adequate b :inadequate 9}} c))
      (is (= (/ a (inc a)) (table/law c true :adequate)))
      (is (= (/ b (+ 9 b)) (table/law c false :adequate)))))
  (is (= [2537/3174 637/1074 15751/30774]
         (mapv #(table/posterior (run-batches %) 1/2 :adequate) [1 10 100]))))

(defn audit-counts []
  (:counts (table/carry (table/initial) (table/audited (mapv table/receipt-id audit-batch) audit-batch))))

(deftest audited-law
  (let [ks (mapv table/receipt-id audit-batch)
        c (audit-counts)]
    (is (= audit-batch (table/audited (vec (reverse ks)) audit-batch)))
    (is (= [] (table/audited (pop ks) audit-batch)))
    (is (= [] (table/audited ks (pop audit-batch))))
    (is (= [] (table/audited [] audit-batch)))
    (is (= [4/5 1/5 1/5 4/5]
           (for [b [true false] w [:adequate :inadequate]] (table/law c b w))))
    (is (= 4/13 (table/after-fault c 1/2 :adequate)))))

(defn risk [p weight]
  (let [q (- 1 p)]
    (real/add-interval (real/scale-interval q (real/ln-interval 16 q))
                       (real/scale-interval p (real/ln-interval 16 (/ p weight))))))

(defn- chance [c prior]
  (/ (+ (* prior (table/law c true :adequate))
        (* (- 1 prior) (table/law c false :adequate))) 2))

(deftest first-choice-and-next-choice
  ;; The reading cost is common to the two scores at each fixed table.
  (let [audited (audit-counts)
        initial-short (chance table/seed 9/10)
        learned-short (chance audited 9/10)
        whole (risk 1/4 9)]
    (is (= [41/100 37/100 1/4 1/4]
           [initial-short learned-short (chance table/seed 1/2) (chance audited 1/2)]))
    (is (< (:hi (risk initial-short 3)) (:lo whole)))
    (is (< (:hi whole) (:lo (risk learned-short 3))))))

(def bad-values [nil false true 0 -1 1/3 1.0 "" "text" :bad [] [nil] {} #{:x}])

(deftest malformed-receipts-tables-and-reads
  (let [t (table/initial)
        r (first (table/from-save pass-save))]
    (doseq [v bad-values]
      (is (= :table (:reason (table/update v r))))
      (is (= :receipt (:reason (table/update t v)))))
    (doseq [[value reason] [[(table/update (assoc t :seen [0]) r) :table]
                            [(table/update t (assoc r :source [:fault "artifact"])) :receipt]
                            [(table/update t (assoc r :later 0)) :receipt]
                            [(table/update t (assoc-in r [:judgment :id :place] 1/2)) :receipt]
                            [(table/from-save (assoc pass-save :splits [{:original 0}])) :save]
                            [(table/from-save (assoc pass-save :trail [0])) :save]
                            [(table/from-check pass-save {:id 1}) :check]
                            [(table/from-work pass-save {:witnesses []} [[] 9000000000000000]) :trail-item]
                            [(table/judgment-at pass-save 4294967296N) :no-typing]
                            [(table/law (assoc-in table/seed [true :adequate] 0) true :adequate) :counts]
                            [(table/law table/seed :yes :adequate) :state]
                            [(table/law table/seed true :bad) :verdict]
                            [(table/verdict-law table/seed 3 []) :state]
                            [(table/verdict-law table/seed 4294967296N [true]) :state]
                            [(table/posterior table/seed 2 :adequate) :prior]
                            [(table/estimate :bad true) :result]
                            [(table/add table/seed :bad :passing-witness) :verdict]
                            [(table/carry t [r nil]) :receipts]
                            [(table/audited {:key 0} [r]) :schedule]]]
      (is (= :refused (:status value)))
      (is (= reason (:reason value))))))
