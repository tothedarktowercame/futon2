(ns futon2.aif.wm.learned-readings-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.closed-set-test :as closed-set]
            [futon2.aif.wm.learned-readings :as learned]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as fixture]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-move-test :as split-move]
            [futon2.aif.wm.lifecycle-split-test :as division]
            [futon2.aif.wm.plan-chances :as chances]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.request-table :as request]
            [futon2.aif.wm.reviewer-choice :as choice]
            [futon2.aif.wm.reviewer-record :as reviewer]
            [futon2.aif.wm.start-table :as start]))

(def settings {:floor 1/5 :initial 1/2 :strength 10})
(def starts (start/initial settings))
(def request-seed (request/seed))
(def reviewer-seed (reviewer/initial))
(def guarded (assoc-in reviewer-seed [:table :rate] {:lo 2 :hi 2}))
(def first-miss
  (start/update-table settings starts
                      {:key ["constructed" "initial"]
                       :mark {:id "miss" :kind :attempt-fill :mark [:whole :high]}
                       :verdict :recorded-mismatch}))

(defn- failed []
  (click/apply fixture/view fixture/typed fixture/fill fixture/failing))

(defn- typed-well []
  (click/apply fixture/view fixture/fitted fixture/typing fixture/accept))

(defn- refused-split []
  (let [initial (division/lemma-start #{0})
        proposal (division/lemma-outer initial)]
    (:saved (split/split-row initial (assoc proposal :review nil)))))

(defn- row-id [row]
  (get-in row [:hole :id]))

(defn- require-row-readings [saved result]
  (let [ids (set (map row-id (get-in saved [:mission :rows])))]
    (doseq [column [:request :typing-row :fill :question]]
      (is (= ids (set (keys (get result column))))))))

(deftest starting-tables-read-today
  ;; WholeClickLearnedReadings.chancesAtStart.
  (let [entries (plan/mission-entries fixture/view fixture/fitted
                                      (click/actions fixture/view fixture/fitted))]
    (is (some plan/fit-entry? entries))
    (doseq [[saved entries] [[fixture/fresh []] [fixture/fitted entries]
                             [fixture/typed []] [(typed-well) []] [(failed) []]
                             [split-move/accepted []] [(refused-split) []]]]
      (let [result (learned/readings saved starts request-seed reviewer-seed)]
        (require-row-readings saved result)
        (is (contains? result :review))
        (is (nil? (:review result)))
        (is (= (:request result) (:typing-row result)))
        (is (= (plan/today saved entries)
               (plan/chances-from-readings saved entries result)))))))

(deftest covering-answer-only-changes-the-request
  ;; WholeClickLearnedReadings.requestOnly. Fit order is the plan's own.
  (let [saved fixture/fitted
        entries (plan/mission-entries fixture/view saved (click/actions fixture/view saved))
        fits (filterv plan/fit-entry? entries)
        counts (assoc request-seed :part 2)
        result (learned/readings saved starts counts reviewer-seed)]
    (is (seq fits))
    (is (= (chances/request-chances counts saved fits)
           (plan/chances-from-readings saved entries result)))
    (is (= 5/24 (get-in result [:request "initial"])))
    (is (= 1/4 (get-in result [:typing-row "initial"])))))

(deftest after-the-first-miss
  ;; WholeClickLearnedReadings.firstFailureChangesReading. The birth row
  ;; reads 51/110; an attempted row still reads its recorded result.
  (let [old (failed)
        new-row (assoc-in (get-in fixture/fresh [:mission :rows 0]) [:hole :id] "other")
        saved (update-in old [:mission :rows] conj new-row)
        result (learned/readings saved first-miss request-seed reviewer-seed)
        default (plan/today saved [])]
    (is (= {"initial" 1/10 "other" 51/110} (:fill result)))
    (is (= 1/2 (get-in default [:fill "other"])))
    (is (= {"initial" 1/4 "other" (* 1/2 (plan/pass 51/110))}
           (:typing-row result) (:question result)))
    ;; Own work keeps the row non-fresh even when its stored belief is one half.
    (let [at-half (assoc-in saved [:mission :rows 0 :belief] 1/2)]
      (is (= 1/2 (get-in (learned/readings at-half first-miss request-seed reviewer-seed)
                         [:fill "initial"]))))))

(deftest guarded-trust-keeps-the-question
  ;; WholeClickLearnedReadings.questionIgnoresTrust and approval.
  (let [saved (typed-well)
        row "initial"
        normal (learned/readings saved starts request-seed reviewer-seed)
        lower (learned/readings saved starts request-seed guarded)
        half (learned/readings fixture/fresh starts request-seed guarded)]
    (is (= 9/10 (click/typing-belief saved row)))
    (is (= 41/100 (get-in normal [:typing-row row])))
    (is (= 37/100 (get-in lower [:typing-row row]) (get-in lower [:request row])))
    (is (= 1/4 (get-in half [:typing-row row])))
    (is (= {row 1/4} (:question normal) (:question lower) (:question half)))
    (is (= {true 4/5 false 1/5} (:review lower)))
    (is (= lower (learned/readings saved starts request-seed (assoc guarded :named true))))))

(deftest reads-both-tables-and-certifies-agreement-once
  (let [other (assoc-in (get-in fixture/fresh [:mission :rows 0]) [:hole :id] "other")
        saved (update-in (typed-well) [:mission :rows] conj other)
        counts (assoc request-seed :part 2)
        calls (atom [])
        read-agreement choice/read-agreement
        start-only (learned/readings saved first-miss request-seed reviewer-seed)
        request-only (learned/readings saved starts counts reviewer-seed)
        both (with-redefs [choice/read-agreement (fn [z] (swap! calls conj z) (read-agreement z))]
               (learned/readings saved first-miss counts reviewer-seed))
        row "initial"
        typing (* 41/50 (plan/pass 51/110))]
    (is (= [{:lo 1 :hi 1}] @calls))
    (is (= typing (get-in both [:typing-row row]) (get-in start-only [:request row])))
    (is (= (* 5/6 typing) (get-in both [:request row])))
    (is (not= (get-in both [:request row]) (get-in request-only [:request row])))
    (is (not= (get-in both [:request row]) (get-in start-only [:request row])))))

(deftest refusals-keep-their-names
  (let [saved fixture/fresh
        wide (assoc-in reviewer-seed [:table :rate] {:lo 1 :hi 3/2})
        straddle (choice/read-agreement (reviewer/learned wide))]
    (is (= :reading-straddled (:reason straddle)))
    (is (= straddle (learned/readings saved starts request-seed wide)))
    (is (= {:status :refused :reason :invalid-start-table}
           (learned/readings saved (assoc starts :counts {}) request-seed reviewer-seed)))
    (is (= (request/law {} :full)
           (learned/readings saved starts {} reviewer-seed)))
    (is (= (reviewer/learned {})
           (learned/readings saved starts request-seed {})))
    (doseq [[bad reason] [[nil :invalid-saved-rows]
                          [(assoc saved :trail [nil]) :invalid-saved-trail]
                          [(assoc saved :splits [{}]) :invalid-saved-splits]
                          [(update-in saved [:mission :rows] concat []) :invalid-saved-rows]
                          [(update-in saved [:mission :rows] #(into % %)) :duplicate-row-id]]]
      (is (= {:status :refused :reason reason}
             (learned/readings bad starts request-seed reviewer-seed))))
    (let [rowless (assoc-in saved [:mission :rows] [])]
      (is (= {:request {} :typing-row {} :fill {} :question {} :review nil}
             (learned/readings rowless starts request-seed reviewer-seed))))))

(deftest learned-readings-stay-in-the-closed-set
  (let [scan (closed-set/audit '[futon2.aif.wm.learned-readings] nil)]
    (is (contains? (:namespaces scan) 'futon2.aif.wm.learned-readings))
    (is (empty? (:edges scan)) (pr-str (:edges scan)))
    (is (empty? (:errors scan)) (pr-str (:errors scan)))))
