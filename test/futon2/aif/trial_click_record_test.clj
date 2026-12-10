(ns futon2.aif.trial-click-record-test
  "D2 piece 1 (claude-11, 8ec37cb2f): the click-t :outer/selection section
  keeps what the click already holds -- the observation's :field-facts, the
  predecessor read onto it (:previous-selection, written as :previous, as
  click 1 writes it) and the chosen task's relation receipt -- copied, not
  recomputed. A click-1 write is unchanged. Hermetic, on
  trial-click-t-test's two-click harness."
  (:require [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.outer-menu-fixture :as menu-fixture]
            [futon2.aif.previous-run :as previous-run]
            [futon2.aif.trial-click-t-test :as tct]))

(use-fixtures :each menu-fixture/with-fixture-constructor)

(def ^:private click! @#'tct/click!)
(def ^:private env @#'tct/env)
(def ^:private chain-obs @#'tct/chain-obs)
(def ^:private fixture-selection @#'tct/fixture-selection)
(def ^:private read-state @#'tct/read-state)
(def ^:private ready @#'tct/ready)

(defn- receipt [target]
  {:class :associated :reader "fixture-reader" :target target
   :evidence (str "why " target " serves M-focus")})

(def ^:private field-facts
  ;; the shape outer-observation/giraffe-field builds (outer_observation.clj:379)
  {:open-tasks ["T-10" "T-08"]
   :enumerated ["T-10" "T-08"]
   :admitted {"T-10" {:status :ready :pin "p-10"
                      :reach {:value 1/2 :source :default-reach :inputs {:pin "p-10"}}}
              "T-08" {:status :ready :pin "p-08"
                      :reach {:value 1/2 :source :default-reach :inputs {:pin "p-08"}}}}
   :excluded []
   :giraffe/pass-sha256 (apply str (repeat 64 "d"))})

(defn- obs []
  (-> (chain-obs)
      (assoc :field-facts field-facts)
      (update :facts (fn [fs] (into {} (map (fn [[t f]] [t (assoc f :relation {:receipt (receipt t)})])) fs)))))

;; The click-1 pending selection's keys, printed on main 8ec37cb2f before
;; piece 1 (trial-click! is not on the click-1 path, so they must not move).
(def ^:private click-1-keys
  #{:abstention :argmin-g-choice :argument :benefit :benefit-entries
    :cascade-digest :cascade-id :cascade-index :cascade-pick-relations
    :cascade-picks :cascade-scores :cascades :choice-input-digest
    :chosen-class :chosen-policy :classes :completed-at :construction
    :decision-as-of :default-reach-ignored :enactment :field-facts :focus
    :forbidden :knowledge-producer-requests :library :named-later-items
    :outcome :policy-posterior :policy-scoring-inputs :prediction :previous
    :q6 :r1 :representative-rule :selected-relation :selected-source
    :selection :stopping-equivalent :unlinked-picks :why :world-census
    :focus/source :giraffe/manifest-sha256 :giraffe/pass-sha256
    :giraffe/run-id :makeup/sha256 :outer/learning :outer-field/admitted
    :outer-field/excluded :outer-score/admitted :outer-score/excluded
    :placement/source})

(deftest click-t-section-keeps-field-facts-previous-and-the-relation-receipt
  (let [e (env)
        o (obs)
        sel (fixture-selection o)
        predecessors (atom [])
        real-predecessor previous-run/selection-predecessor
        capture {#'previous-run/selection-predecessor
                 (fn [& args]
                   (let [p (apply real-predecessor args)]
                     (swap! predecessors conj p)
                     p))}
        _ (click! e {:obs o :select-fn (constantly sel) :redefs capture})
        st1 (read-state e)
        psel-1 (get-in st1 [:pending :selection])]
    (println "D2 piece 1, click-1 pending keys:" (pr-str (sort (keys psel-1))))
    (testing "a click-1 write is unchanged"
      (is (= click-1-keys (set (keys psel-1)))))
    (let [_ (click! e {:obs o :ending (ready :related) :redefs capture})
          st2 (read-state e)
          psel (get-in st2 [:pending :selection])
          u (get-in psel [:selection :selected :target])
          previous-at-2 (second @predecessors)]
      (println "D2 piece 1, click-2 :previous:" (pr-str (:previous psel)))
      (is (= 2 (get-in psel [:trial-click :epoch])) "this is the click-t section")
      (is (string? u))
      (is (= 2 (count @predecessors)) "one predecessor read per click")
      (testing "the three carriers are present and equal to the observation's values"
        (is (contains? psel :field-facts))
        (is (= field-facts (:field-facts psel)))
        (is (contains? psel :previous))
        (is (map? previous-at-2))
        (is (= previous-at-2 (:previous psel)))
        (is (contains? psel :selected-relation-receipt))
        (is (= (receipt u) (:selected-relation-receipt psel)))))))
