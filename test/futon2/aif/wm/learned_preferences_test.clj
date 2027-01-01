(ns futon2.aif.wm.learned-preferences-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.learned-preferences :as pref]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.mission-choice :as mission]
            [futon2.aif.wm.selection-feasibility :as feasibility]))

(defn whole [id kind level]
  {:id id :kind kind :mark [:whole level]})

(deftest starting-tables
  (let [book (pref/initial-book)]
    (is (nil? (pref/book-error book)))
    (is (= [:focused :related :unrelated :stop-the-line :not-yet-evaluated] mission/endings))
    (is (= feasibility/preference (pref/selection-preference book) (pref/upper-preference book)))
    (is (= (settings/preference) (pref/lower-preference book)))
    (is (= {:upper (vec (repeat 5 0)) :lower (vec (repeat 12 0))} (pref/drift book)))))

(deftest focused-delivery-and-low-pass
  (testing "WholeClickLearning.learned and Skim.liveMass"
    (let [book (-> (pref/initial-book)
                   (pref/observe (whole "pass" :attempt-fill :low) :attempt-fill :passing-witness)
                   (pref/close-click "delivery" :focused))]
      (is (= [{:id "pass" :outcome [:passing-witness :low] :guarded false}] (get-in book [:lower :history])))
      (is (= 113/33 (get-in book [:lower :counts :low])))
      (is (= 113/363 (first (pref/lower-preference book))))
      (is (= [1323/2453 700/2453 100/2453 30/2453 300/2453] (pref/selection-preference book)))
      (is (= 113/2453 (get-in (pref/drift book) [:upper 0])))
      (is (= 25/363 (get-in (pref/drift book) [:lower 0])))
      (is (= 0 (reduce +' (get (pref/drift book) :upper))))
      (is (= 0 (reduce +' (get (pref/drift book) :lower)))))))

(deftest failures-guarded
  (testing "LifecycleGuardedPreference.readings and WholeClickLearning.Audit.auditMiss"
    (doseq [level cost/levels]
      (let [start (pref/initial-book)
            book (pref/observe start (whole "bad" :attempt-fill level) :attempt-fill :recorded-mismatch)]
        (is (= (get-in start [:lower :counts]) (get-in book [:lower :counts])))
        (is (= (pref/lower-preference start) (pref/lower-preference book)))
        (is (= #{"bad"} (get-in book [:lower :seen])))
        (is (= [{:id "bad" :outcome [:recorded-mismatch level] :guarded true}] (get-in book [:lower :history])))))))

(deftest waits-guarded
  (testing "LifecyclePreferenceTable.waitEntry and WholeClickLearning.Wait.cheapWait"
    (doseq [level cost/levels]
      (let [start (pref/initial-book)
            book (pref/observe start (whole "wait" :stop level) :stop nil)]
        (is (= (get-in start [:lower :counts]) (get-in book [:lower :counts])))
        (is (= (pref/lower-preference start) (pref/lower-preference book)))
        (is (= #{"wait"} (get-in book [:lower :seen])))
        (is (= [{:id "wait" :outcome [nil level] :guarded true}] (get-in book [:lower :history])))
        (is (= 0 (:unmeasured-waits book)))))))

(deftest one-reading-per-id
  (let [start (pref/initial-book)
        receipt (whole "same" :attempt-fill :low)
        passed (pref/observe start receipt :attempt-fill :passing-witness)
        refused (pref/observe start receipt :attempt-fill nil)
        ended (pref/close-click start "same" nil)]
    (is (= passed (pref/observe passed receipt :attempt-fill :passing-witness)))
    (is (= refused (pref/observe refused receipt :attempt-fill :passing-witness)))
    (is (empty? (get-in refused [:lower :history])))
    (is (= ended (pref/close-click ended "same" :focused)))
    (is (= #{"same"} (get-in ended [:upper :seen])))
    (is (= 1 (:unclassified ended)))
    (is (= 113/363 (first (pref/lower-preference
                           (pref/observe ended receipt :attempt-fill :passing-witness)))))))

(deftest partial-reserves-receipt
  (let [partial {:id "partial" :kind :attempt-fill :mark [:incomplete :low ["judge"]]}
        book (pref/observe (pref/initial-book) partial :attempt-fill :passing-witness)]
    (is (= #{"partial"} (get-in book [:lower :seen])))
    (is (= book (pref/observe book (whole "partial" :attempt-fill :low) :attempt-fill :passing-witness)))
    (is (empty? (get-in book [:lower :history])))))

(deftest stop-class-guarded
  (testing "LifecycleGuardedPreference.guardedFailure"
    (let [start (pref/initial-book)
          book (pref/close-click start "none" :stop-the-line)]
      (is (= (get-in start [:upper :counts]) (get-in book [:upper :counts])))
      (is (= feasibility/preference (pref/selection-preference book)))
      (is (= [{:id "none" :outcome :stop-the-line :guarded true}] (get-in book [:upper :history]))))))

(deftest omission-tallies
  (let [unknown {:id "unknown" :kind :stop :mark [:unknown ["worker"]]}
        book (-> (pref/initial-book)
                 (pref/observe nil :attempt-fill :passing-witness)
                 (pref/observe nil :attempt-fill nil)
                 (pref/observe unknown :stop nil)
                 (pref/observe unknown :stop nil)
                 (pref/observe nil :stop nil)
                 (pref/observe nil :fit-row nil)
                 (pref/close-click nil :focused))]
    (is (= [1 2 2] ((juxt :unclassified :unmeasured-attempts :unmeasured-waits) book)))
    (is (= #{"unknown"} (get-in book [:lower :seen])))
    (is (empty? (get-in book [:upper :seen])))
    (is (= feasibility/preference (pref/selection-preference book)))
    (is (= (settings/preference) (pref/lower-preference book)))))

(deftest replay-across-clicks
  (testing "WholeClick.replayPreferences and LifecyclePreferenceTable.moveOnce"
    (let [start (pref/initial-book)
          pass (whole "first" :attempt-fill :high)
          wait (whole "second" :stop :medium)
          click-a [[:move pass :attempt-fill :passing-witness] [:close "a" :focused]]
          click-b [[:move wait :stop nil] [:close "b" nil]]
          stepped (-> start
                      (pref/observe pass :attempt-fill :passing-witness)
                      (pref/close-click "a" :focused)
                      (pref/observe wait :stop nil)
                      (pref/close-click "b" nil))]
      (is (= stepped (pref/carry start (into click-a click-b))
             (pref/carry (pref/carry start click-a) click-b)))
      (is (= 73/363 (get (pref/lower-preference stepped) 2))))))

(deftest damaged-book-and-events-refused
  (let [start (pref/initial-book)
        invalid {:status :refused :reason :invalid-preference-book}]
    (doseq [book [nil :unknown {} (assoc start :version 2)
                  (assoc-in start [:lower :counts :low] 0)
                  (assoc-in start [:upper :counts] {:focused 1 :related 1 :unrelated 1 :stop-the-line 1})
                  (assoc-in start [:lower :history] [{:id "bad" :outcome [nil :invalid] :guarded true}])
                  (assoc-in start [:upper :seen] #{[:invalid]})
                  (assoc start :unclassified -1)]]
      (is (= invalid (pref/book-error book) (pref/observe book nil :stop nil)
             (pref/close-click book "x" :focused) (pref/selection-preference book)
             (pref/lower-preference book) (pref/carry book []) (pref/drift book))))
    (is (= {:status :refused :reason :invalid-receipt}
           (pref/observe start {:id "bad"} :stop nil)))
    (is (= {:status :refused :reason :invalid-preference-event}
           (pref/carry start [[:unknown]])))))
