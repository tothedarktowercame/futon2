(ns futon2.aif.wm.plan-chances-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.closed-set-test :as closed-set]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as fixture]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-move-test :as split-move]
            [futon2.aif.wm.lifecycle-split-test :as division]
            [futon2.aif.wm.plan-chances :as chances]
            [futon2.aif.wm.plan-typing-choice :as plan]
            [futon2.aif.wm.request-table :as request]
            [futon2.aif.wm.start-table :as start]))

(def settings {:floor 1/5 :initial 1/2 :strength 10})
(def seed (start/seed settings))
(def request-seed {:full 10 :part 0 :none-fits 0})
(def low-counts {:yes 1 :no 9})

(defn- today [saved fits]
  (let [ids (mapv #(get-in % [:hole :id]) (get-in saved [:mission :rows]))]
    {:request (into {} (map #(vector % (plan/request-chance saved %))) ids)
     :typing (mapv #(plan/request-chance saved (:row-id %)) fits)
     :fill (into {} (map #(vector % (click/prior saved [:attempt-fill %]))) ids)
     :question (into {} (map #(vector % (plan/added))) ids)}))

(defn- failed []
  (click/apply fixture/view fixture/typed fixture/fill fixture/failing))

(defn- refused-split []
  (let [initial (division/lemma-start #{0})
        proposal (division/lemma-outer initial)]
    (:saved (split/split-row initial (assoc proposal :review nil)))))

(deftest both-seeds-read-today
  ;; LifecycleStartChoice.chancesAtSeed and LifecycleRequestChoice.learnedStart.
  (let [fits (->> (plan/mission-entries fixture/view fixture/fitted
                                        (click/actions fixture/view fixture/fitted))
                  (take-while #(not= :request (:kind %))) vec)
        refused (refused-split)]
    (is (seq fits))
    (is (= [true] (mapv :accepted (:splits split-move/accepted))))
    (is (= [false] (mapv :accepted (:splits refused))))
    (is (= request-seed (request/seed)))
    (doseq [[saved held] [[fixture/fresh []] [fixture/fitted fits] [fixture/typed []]
                          [(failed) []] [split-move/accepted []] [refused []]]]
      (is (= (today saved held)
             (chances/start-chances settings seed saved held)
             (chances/request-chances request-seed saved held))))))

(defn- offer-row [id belief]
  (-> (get-in fixture/typed [:mission :rows 0])
      (assoc-in [:hole :id] id)
      (assoc :belief belief)))

(defn- on-offer []
  ;; LifecycleStartChoice.twoOffers: initial, the stored quarter, and birth half.
  (assoc-in fixture/typed [:mission :rows]
            [(get-in fixture/fresh [:mission :rows 0])
             (offer-row "other" 1/4) (offer-row "another" 1/2)]))

(deftest fresh-and-old-rows-and-fit-order
  ;; LifecycleStartChoice.twoOffers and chanceAtFloor.
  (let [saved (on-offer)
        fits [{:row-id "other"} {:row-id "another"} {:row-id "other"}]
        result (chances/start-chances settings low-counts saved fits)]
    (is (= [false true] (mapv #(start/fresh? saved %) ["other" "another"])))
    (is (= {"initial" 1/5 "another" 1/5 "other" 1/4} (:fill result)))
    (is (= {"initial" 13/100 "another" 13/100 "other" 1/4} (:request result)))
    (is (= {"initial" 13/100 "another" 13/100 "other" 1/4} (:question result)))
    (is (= [1/4 13/100 1/4] (:typing result)))
    (is (= [13/100 1/4 1/4]
           (:typing (chances/start-chances settings low-counts saved
                                           [(get fits 1) (get fits 0) (get fits 2)]))))
    (is (= 5/4 (get-in (chances/start-chances settings low-counts
                                            (assoc-in saved [:mission :rows 1 :belief] 5/4) fits)
                       [:fill "other"])))))

(defn- miss [counts]
  (start/add settings counts :recorded-mismatch))

(deftest measured-plan-probabilities
  ;; LifecycleStartChoice.PlanExample.chance4 and chance5, verbatim.
  (let [histories (vec (take 6 (iterate miss seed)))
        result (fn [n] (chances/start-chances settings (get histories n) fixture/fresh
                                              [{:row-id "initial"}]))]
    (doseq [[n expected] [[4 4636325677109741/22900393954296100]
                          [5 151359400512612182958873268214597/780201685623744993419625646474500]]]
      (is (= expected (get-in (result n) [:request "initial"])
             (get-in (result n) [:typing 0]))))))

;; LifecycleStartLearning.grid, through the first floor crossing.
(def grid
  [[500000 500000] [463636 463637] [432302 432304] [405048 405051]
   [381139 381143] [359999 360004] [341175 341181] [324306 324313]
   [309101 309109] [295324 295333] [282782 282792] [271314 271325]
   [260787 260798] [251088 251100] [242122 242135] [233808 233821]
   [226076 226090] [218867 218881] [212128 212143] [205814 205830]
   [199886 199903]])

(defn- endpoint-counts [n endpoint]
  (let [q (/ endpoint 1000000) mass (+ 10 n)]
    {:yes (* mass q) :no (* mass (- 1 q))}))

(deftest first-turn
  ;; LifecycleStartChoice.firstTurn. Verify the pinned rational enclosure
  ;; using the table recurrence, then run each endpoint through the reader.
  (is (= seed (endpoint-counts 0 (ffirst grid))))
  (doseq [n (range 20)
          :let [[lo hi] (get grid n)
                [after-lo after-hi] (get grid (inc n))]]
    (is (<= (/ after-lo 1000000)
            (start/raw (miss (endpoint-counts n lo)))
            (start/raw (miss (endpoint-counts n hi)))
            (/ after-hi 1000000))))
  (doseq [[n endpoints] (map-indexed vector grid)
          endpoint endpoints
          :let [b (get-in (chances/start-chances settings (endpoint-counts n endpoint)
                                                  fixture/fresh []) [:fill "initial"])]]
    (is (= (< b 3/10) (<= 9 n)))
    (is (= (< b 1/4) (<= 14 n)))
    (is (= (= b 1/5) (<= 20 n)))
    (is (<= 1/5 b))))

(deftest partial-answers-only-change-requests
  ;; LifecycleRequestChoice.Example.reading and chances.
  (let [saved (on-offer)
        fits [{:row-id "other"} {:row-id "initial"}]
        baseline (today saved fits)]
    (doseq [n (range 12)
            :let [counts (assoc request-seed :part n)
                  result (chances/request-chances counts saved fits)]]
      (is (= (/ 10 (* 4 (+ 10 n))) (get-in result [:request "other"])))
      (is (= (/ 10 (+ 10 n)) (/ (get-in result [:request "other"]) 1/4)))
      (is (= (dissoc baseline :request) (dissoc result :request))))
    (is (= 1/4 (get-in (chances/request-chances (request/seed) saved fits)
                       [:request "other"])))
    (is (= 9/40 (get-in (chances/request-chances {:full 9 :part 1/2 :none-fits 1/2} saved fits)
                        [:request "other"])))
    (is (= 0 (get-in (chances/request-chances {:full 0 :part 2 :none-fits 0} saved fits)
                    [:request "other"])))))

(deftest own-results-and-accepted-splits-keep-their-values
  ;; LifecycleStartChoice.hasOwnResult, restoredParent and freshAfterRejectedSplit.
  (let [missed (assoc-in (failed) [:mission :rows 0 :belief] 1/2)
        accepted split-move/accepted
        rows (get-in accepted [:mission :rows])
        child (get-in rows [0 :hole :id])
        parent (get-in accepted [:splits 0 :proposal :parent])
        parent-id (get-in parent [:hole :id])
        ;; A prepared ledger with the parent present again at the birth half.
        restored (assoc-in accepted [:mission :rows]
                           (conj rows (assoc parent :belief 1/2)))
        child-at-half (assoc-in accepted [:mission :rows 0 :belief] 1/2)]
    (is (false? (start/fresh? missed "initial")))
    (is (= (today missed []) (chances/start-chances settings low-counts missed [])))
    (is (false? (start/fresh? restored parent-id)))
    (is (false? (start/fresh? child-at-half child)))
    (is (= (today restored []) (chances/start-chances settings low-counts restored [])))
    (is (= (today child-at-half []) (chances/start-chances settings low-counts child-at-half [])))
    (let [refused (assoc-in (refused-split) [:mission :rows 0 :belief] 1/2)]
      (is (true? (start/fresh? refused "initial")))
      (is (= 1/5 (get-in (chances/start-chances settings low-counts refused [])
                         [:fill "initial"]))))))

(deftest refusals-keep-the-table-reasons
  (let [saved fixture/fresh]
    (is (= (start/start nil seed) (chances/start-chances nil seed saved [])))
    (is (= (start/start settings {}) (chances/start-chances settings {} saved [])))
    (doseq [counts [nil {} {:full 0 :part 0 :none-fits 0}
                    {:full 10 :part -1 :none-fits 0} {:full 10 :part 0M :none-fits 0}]]
      (is (= (request/law counts :full) (chances/request-chances counts saved []))))
    (doseq [[bad reason] [[nil :invalid-saved-rows]
                          [(sorted-map 0 :bad) :invalid-saved-rows]
                          [(assoc saved :mission (sorted-map 0 :bad)) :invalid-saved-rows]
                          [(assoc-in saved [:mission :rows 0] (sorted-map 0 :bad)) :invalid-saved-rows]
                          [(assoc saved :trail [nil]) :invalid-saved-trail]
                          [(assoc saved :splits [{}]) :invalid-saved-splits]]]
      (is (= {:status :refused :reason reason}
             (chances/start-chances settings seed bad [])
             (chances/request-chances request-seed bad []))))
    (doseq [[fits reason] [[nil :invalid-fits] [[{}] :invalid-fit-entry]
                          [[(sorted-map 0 :bad)] :invalid-fit-entry]
                          [[{:row-id "initial" :kind :request}] :invalid-fit-entry]
                          [[{:row-id "missing"}] :fit-row-not-saved]]]
      (is (= {:status :refused :reason reason}
             (chances/start-chances settings seed saved fits)
             (chances/request-chances request-seed saved fits))))
    (let [bad (assoc-in saved [:mission :want-of] nil)]
      (is (= (request/request-chance bad "initial" 1)
             (chances/request-chances request-seed bad []))))
    (let [empty-save (assoc-in saved [:mission :rows] [])]
      (is (= {:request {} :typing [] :fill {} :question {}}
             (chances/start-chances settings seed empty-save [])
             (chances/request-chances request-seed empty-save []))))))

(deftest chance-readers-stay-in-the-closed-set
  (let [scan (closed-set/audit '[futon2.aif.wm.plan-chances] nil)]
    (is (contains? (:namespaces scan) 'futon2.aif.wm.plan-chances))
    (is (empty? (:edges scan)) (pr-str (:edges scan)))
    (is (empty? (:errors scan)) (pr-str (:errors scan)))))
