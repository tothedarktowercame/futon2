(ns futon2.aif.chain-padding-test
  "R14 piece 1: a trial has T click epochs (T = outer-select/max-chain-depth),
  and a policy with fewer picks than T is padded with the empty action (Da
  Costa 2020 Table 1; SPM MDP.V): single X -> [X stop stop], chain [X Y] ->
  [X Y stop], stopping -> [stop stop stop]. Each empty epoch runs the
  scorer's stop candidate from the previous epoch's predicted belief."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.selection-canonical-g :as sg]))

(def T outer-select/max-chain-depth)

(def facts {"T-1" {:status :ready} "T-2" {:status :ready} "T-3" {:status :ready}})

(def single {:id :single :patterns ["only-what-can-start-now"] :pick "T-1"
             :relation-class :associated})

(def chain-2 {:id :chain-2 :patterns ["only-what-can-start-now"]
              :pick "T-1" :picks ["T-1" "T-2"]
              :relation-class :associated :relation-classes [:associated :focus]})

(def chain-3 {:id :chain-3 :patterns ["only-what-can-start-now"]
              :pick "T-1" :picks ["T-1" "T-2" "T-3"]
              :relation-class :associated
              :relation-classes [:associated :focus :associated]})

(def stop-q
  ;; H1 (e7cee6e29): the stop model's null outcome. The stopping policy, from
  ;; D, emits :ending/not-yet-evaluated at every epoch (was {:stop-the-line 1}).
  {:ending/not-yet-evaluated 1})

(def old-stop-q
  ;; The pre-H1 empty-epoch emission, kept as the bad case: a padded epoch
  ;; after a pick must no longer emit it.
  {:stop-the-line 1})

(defn- scored
  ([entries] (scored entries T))
  ([entries t] (sg/score entries facts sg/interpretations
                         (constantly {:status :unlinked}) t)))

(defn- unpadded [entries]
  (sg/score entries facts sg/interpretations (constantly {:status :unlinked})))

(deftest t-is-the-trial-length-the-caller-passes
  (is (= 3 T) "max-chain-depth, not the longest chain on a menu")
  (let [r (scored [single])]
    (is (= T (:trial-length r)))
    (is (= T (get-in r [:by-id :single :trial-length])))
    (is (= T (get-in r [:stopping :trial-length])))))

(deftest single-pick-pads-with-two-empty-epochs-from-epoch-1s-belief
  (let [row (get-in (scored [single]) [:by-id :single])
        [q1 q2 q3 :as qs] (:ending-predictions row)
        [b1 b2 b3 b4] (:epoch-beliefs row)]
    (is (= 3 (count qs)))
    (is (= {:related 1} q1) "epoch 1 is the pick's own prediction from D")
    ;; H1 held epoch (7bf98c71f): a padded epoch after a pick is the SPM held
    ;; state (B identity), emitting o = A.s of the carried state under the
    ;; pick's own model. The single pick's model is a point mass on :related
    ;; (q1 above), so q2 = q3 = q1 = {:related 1}.
    (is (= {:related 1} q2 q3) "epochs 2 and 3 emit the held pick's ending")
    (is (not-any? #{old-stop-q stop-q} [q2 q3])
        "not the stop candidate's ending, old or new")
    (testing "epoch 2 starts from the belief epoch 1 predicted, not from D"
      (is (= b2 (get-in row [:prediction :belief])))
      (is (not= b1 b2) "the stop candidate scored alone from a non-D belief"))
    (testing "an empty epoch leaves the belief unchanged"
      (is (= b2 b3 b4)))
    (testing "the empty epochs applied the stop unit, which fires nothing"
      (is (= 3 (count (:epoch-units row))))
      (is (every? #(= 1 (count %)) (rest (:epoch-units row))))
      (is (apply = (rest (:epoch-units row))))
      (is (not= (first (:epoch-units row)) (second (:epoch-units row)))))))

(deftest stopping-is-three-empty-epochs
  (let [row (:stopping (scored [single]))]
    (is (= [stop-q stop-q stop-q] (:ending-predictions row)))
    (is (apply = (:epoch-beliefs row)) "stopping never moves the belief")))

(deftest chain-of-two-pads-one-empty-epoch
  (let [row (get-in (scored [chain-2]) [:by-id :chain-2])
        old (get-in (unpadded [chain-2]) [:by-id :chain-2 :ending-predictions])
        [b1 b2 b3 b4] (:epoch-beliefs row)]
    (is (= 2 (count old)))
    ;; H1 held epoch: epoch 3 holds pick 2's state and emits under pick 2's
    ;; model, so q3 = q2 = {:focused 1} (was the stop ending).
    (is (= (conj old (peek old)) (:ending-predictions row)) "[q1 q2 q2]")
    (is (= [{:related 1} {:focused 1} {:focused 1}] (:ending-predictions row)))
    (is (not= b1 b2))
    (is (not= b2 b3) "epoch 2 applied pick 2")
    (is (= b3 b4) "the empty epoch 3 leaves epoch 2's belief")))

(deftest chain-of-three-is-not-padded
  (let [row (get-in (scored [chain-3]) [:by-id :chain-3])
        old (get-in (unpadded [chain-3]) [:by-id :chain-3 :ending-predictions])]
    (is (= 3 (count old)))
    (is (= old (:ending-predictions row)))
    (is (not= stop-q (last (:ending-predictions row))))))

(deftest q1-and-g-are-unchanged-by-padding
  (let [es [single chain-2 chain-3]
        new (scored es) old (unpadded es)]
    (doseq [id [:single :chain-2 :chain-3]]
      (is (= (first (get-in old [:by-id id :ending-predictions]))
             (first (get-in new [:by-id id :ending-predictions]))) (str id))
      (is (= (get-in old [:by-id id :G-cascade]) (get-in new [:by-id id :G-cascade])) (str id)))
    (is (= (first (get-in old [:stopping :ending-predictions]))
           (first (get-in new [:stopping :ending-predictions]))))))

(deftest without-t-the-rows-are-not-padded
  (let [r (unpadded [single chain-2])]
    (is (nil? (:trial-length r)))
    (is (= 1 (count (get-in r [:by-id :single :ending-predictions]))))
    (is (= 2 (count (get-in r [:by-id :chain-2 :ending-predictions]))))))

(deftest a-chain-longer-than-the-trial-refuses
  (let [e (try (scored [chain-3] 2) nil (catch clojure.lang.ExceptionInfo e (ex-data e)))]
    (is (= :chain-longer-than-trial (:kind e)))
    (is (= [:chain-3] (:entries e)))))
