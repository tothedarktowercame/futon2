(ns futon2.aif.wm.operator-answer-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.click-briefing :as briefing]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-click-test :as local]
            [futon2.aif.wm.operator-answer :as answer]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.saved-store-test :as disk]
            [futon2.aif.wm.selection-feasibility :as feasibility]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as example]))

(def ^:private failed-run
  (delay (whole/click example/input example/misses)))

(def ^:private words "The checker can now be run.")
(def ^:private receipt "operator receipt")

(defn- with-return [test-fn]
  (#'disk/with-directory
    (fn [directory]
      (let [saved (get-in @failed-run [:store "a"])
            patterns [(ffirst (second example/fit-reply))]
            written (store/write! directory {} (#'disk/work saved patterns))]
        (is (= :written (:status written)))
        (test-fn directory saved patterns)))))

(defn- read-a [directory]
  (get-in (store/read-store directory) [:saved "a"]))

(defn- chances [saved]
  [(lifecycle/prior saved local/fill) (:chance (feasibility/from-save saved))])

(deftest answer-on-return-uses-the-layer-restorations-and-keeps-the-supply
  ;; SelectionFeasibilityClicks.Answer.answerOnce.
  (with-return
    (fn [directory before patterns]
      (let [peer (assoc-in example/fresh [:mission :entry :id] "e")
            peer-file (.resolve directory "e.edn")]
        (is (= :written (:status (store/write! directory (store/read-store directory) (#'disk/work peer)))))
        (let [peer-bytes (#'disk/bytes-of peer-file)
              result (answer/write! directory "a" 3 words receipt true)
              after (read-a directory)
              msg [:operator-answer 3 words receipt true ["initial"]]]
          (is (= {:status :written :file "a.edn" :restored ["initial"]} result))
          (is (= [1/10 2/11] (chances before)))
          (is (= [1/2 2/3] (chances after)))
          (is (= (conj (:trail before) msg) (:trail after)))
          (is (seq patterns))
          (is (= patterns (get-in (store/read-store directory) [:patterns "a"])))
          (is (= peer-bytes (#'disk/bytes-of peer-file)))
          (let [bytes (#'disk/bytes-of (.resolve directory "a.edn"))]
            (is (= {:status :not-answerable} (answer/write! directory "a" 3 words receipt true)))
            (is (= bytes (#'disk/bytes-of (.resolve directory "a.edn"))))))))))

(deftest no-then-yes-on-a-return-length-and-bare-entry
  ;; LifecycleClick.afterNo and SelectionFeasibilityClicks.Checkpoint.noThenYes.
  (let [returned (get-in @failed-run [:store "a"])
        bare (get-in @failed-run [:record :trace :last])
        length (lifecycle/append-passive bare [:length-reached 3 true true [] false])]
    (doseq [[initial index] [[returned 3] [length 3] [bare 2]]]
      (#'disk/with-directory
        (fn [directory]
          (is (= :written (:status (store/write! directory {} (#'disk/work initial)))))
          (is (= {:status :written :file "a.edn" :restored []}
                 (answer/write! directory "a" index "Still blocked" "n1" false)))
          (let [first-no (read-a directory)]
            (is (= (update initial :trail conj [:operator-answer index "Still blocked" "n1" false []]) first-no))
            (is (= [1/10 2/11] (chances first-no)))
            (is (= :not-answerable (:status (answer/write! directory "a" index "Still blocked" "n1" false))))
            (is (= :written (:status (answer/write! directory "a" index "Still no" "n2" false))))
            (let [second-no (read-a directory)]
              (is (= (update first-no :trail conj [:operator-answer index "Still no" "n2" false []]) second-no))
              (is (= [1/10 2/11] (chances second-no)))
              (is (= :written (:status (answer/write! directory "a" index words receipt true))))
              (is (= [1/2 2/3] (chances (read-a directory))))
              (let [bytes (#'disk/bytes-of (.resolve directory "a.edn"))]
                (is (= :not-answerable (:status (answer/write! directory "a" index "Another answer" "fresh" false))))
                (is (= bytes (#'disk/bytes-of (.resolve directory "a.edn"))))))))))))

(deftest a-later-work-entry-closes-the-older-ending
  (with-return
    (fn [directory before patterns]
      (let [fit (first (:trail before))
            later (update before :trail conj fit)
            path (.resolve directory "a.edn")]
        (is (= :written (:status (store/write! directory (store/read-store directory) (#'disk/work later patterns)))))
        (let [bytes (#'disk/bytes-of path)]
          (is (= :not-answerable (:status (answer/write! directory "a" 3 words receipt true))))
          (is (= bytes (#'disk/bytes-of path))))))))

(deftest a-newer-click-makes-the-answer-stale
  (with-return
    (fn [directory before patterns]
      (let [write store/write!
            newer (update before :trail conj (first (:trail before)))
            result (with-redefs [store/write!
                                 (fn [dir previous record]
                                   (is (= :written (:status (write dir previous (#'disk/work newer patterns)))))
                                   (write dir previous record))]
                     (answer/write! directory "a" 3 words receipt true))]
        (is (= [:refused :stale] ((juxt :status :refusal) result)))
        (is (= newer (read-a directory)))))))

(deftest inputs-are-refused-before-the-store-is-read
  (with-redefs [store/read-store (fn [& _] (throw (AssertionError. "store was read")))]
    (doseq [[index words ticket yes reason]
            [[0 " " receipt true :blank-words] [0 words nil true :blank-receipt]
             [-1 words receipt true :invalid-index] [1/2 words receipt true :invalid-index]
             [1.0 words receipt true :invalid-index] [0 words receipt :yes :invalid-answer]]]
      (is (= {:status :refused :refusal reason}
             (answer/write! nil "a" index words ticket yes))))))

(deftest no-save-and-read-or-comparison-refusals
  (#'disk/with-directory
    (fn [directory]
      (is (= {:status :no-save} (answer/write! directory "absent" 0 words receipt true)))
      (is (empty? (#'disk/names-in directory)))
      (with-redefs [store/read-store (constantly {:refusal :saved-store :failures [{:file "x.edn"}]})]
        (is (= {:status :refused :refusal :saved-store :failures [{:file "x.edn"}]}
               (answer/write! directory "a" 0 words receipt true))))))
  (with-return
    (fn [directory before _]
      (let [failure {:refusal [:comparison :unseparated]}]
        (with-redefs [lifecycle/answer (constantly failure)
                      store/write! (fn [& _] (throw (AssertionError. "refusal was written")))]
          (is (= (assoc failure :status :refused) (answer/write! directory "a" 3 words receipt true))))
        (is (= before (read-a directory)))))))

(defn- recorded-click [directory after ending]
  {:directory directory
   :decision {:kind :work :row {:id "a"} :patterns []}
   :ending ending
   :moves [{:n 1 :record {:after after :before after} :write {:status :written}}]})

(deftest the-briefing-previews-only-the-latest-save
  (let [bare (get-in @failed-run [:record :trace :last])
        old (recorded-click "2027-01-01T10:00:00Z" bare
                            {:kind :length-reached :length 3 :moves 1 :saved "a.edn"
                             :length-entry [:length-reached 3 true true [] false]})
        low (get-in @failed-run [:store "a"])
        yes (lifecycle/answer low 3 words receipt true)
        newer (recorded-click "2027-01-01T11:00:00Z" yes nil)
        no (lifecycle/answer low 3 "Still blocked" "later" false)
        latest (recorded-click "2027-01-01T11:00:00Z" no nil)
        page (briefing/page {:clicks [old]})
        one (briefing/page {:clicks [old latest]})
        closed (briefing/page {:clicks [newer old]})
        no-change (briefing/page {:clicks [(recorded-click "2027-01-01T09:00:00Z" example/typed nil)]})
        notice "a, saved entry 3. A yes would restore \"initial\" from 1/10 to 1/2. The mission's chance of useful work is 2/11 now and would be 2/3 after a yes."]
    (is (str/includes? page notice))
    (is (= 1 (count (filter #{notice} (str/split-lines one)))))
    (is (= one (briefing/page {:clicks [latest old]})))
    (is (not (str/includes? closed "The machine goes on without an answer.")))
    (is (not (str/includes? no-change "The machine goes on without an answer.")))))
