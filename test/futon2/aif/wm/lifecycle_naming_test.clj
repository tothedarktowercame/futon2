(ns futon2.aif.wm.lifecycle-naming-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as fixture]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-naming :as naming]
            [futon2.aif.wm.lifecycle-skim :as skim]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-test :as example]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.saved-name :as saved-name]
            [futon2.aif.wm.selection-feasibility :as feasibility]
            [futon2.aif.wm.whole-click :as whole]))

(def text "The benefit is a reproducible check")
(def reading {:source {:path "b" :sha256 "hash"} :content-sha256 "hash" :receipt "receipt"})
(def input (start/start-input "b" reading :none))
(def file-row {:id "b" :pin (:source reading) :kind :none :link nil})
(def view {:text text :text-hash "hash" :library []})
(def fresh (click/fresh input :unit))
(def answer {:benefit "a reproducible check"
             :passage {:reading reading :span {:start-byte 0 :end-byte (count text)}}
             :proposer "author" :judge "judge" :receipt "naming receipt" :verdict :stated})
(def finding [:none-stated {:reading reading :proposer "author" :receipt "finding"}])
(def rejected (assoc answer :verdict :not-stated))
(def repeat-name [:repeat-name {:benefit (:benefit answer) :reading reading
                               :span (get-in answer [:passage :span]) :proposer "author"
                               :receipt "again"}])

(defn- turn [saved proposal]
  (naming/turn input saved view proposal))

(defn- link [saved]
  (get-in saved [:mission :entry :link]))

(defn- chance [saved]
  (:chance (feasibility/from-save saved)))

(deftest named-click
  ;; Lean namedClick, savedTrail, and chargedNaming.
  (let [result (turn fresh [:propose answer])
        entry [:naming {:kind :judged :answer answer :accepted true :reviewed true :asked-hash "hash"}]
        saved (:closed result)
        charged (turn (assoc fresh :current (cost/initial-costs)) [:propose answer])]
    (is (= {:answer entry :last saved :closed saved :why nil} result))
    (is (= [entry] (:trail saved)))
    (is (= [:single "a reproducible check"] (link saved)))
    (is (= (assoc-in fresh [:mission :entry :link] [:single "a reproducible check"])
           (assoc saved :trail [])))
    (is (= {:origin [:naming 0] :row (assoc file-row :kind (link saved) :link (:benefit answer))}
           (saved-name/read-row file-row saved)))
    (is (contains? (:last charged) :current))
    (is (not (contains? (:closed charged) :current)))
    (is (= saved (:closed charged)))
    (is (= 2/3 (chance saved)))))

(deftest each-acceptance-condition
  ;; Lean accepts, eleven independent counterexamples and selfJudgment.
  (let [short-view (assoc view :text "é")
        a (assoc-in answer [:passage :span] {:start-byte 0 :end-byte 2})
        args [input fresh short-view a]]
    (is (true? (apply naming/accepts? args)))
    (doseq [[label path bad]
            [[:file-already-names [0 :benefits] [:single "other"]]
             [:mission-id [1 :mission :entry :id] "other"]
             [:saved-link [1 :mission :entry :link] [:single "old"]]
             [:read-text [3 :passage :reading :receipt] "other"]
             [:shown-hash [2 :text-hash] "different"]
             [:span-start [3 :passage :span :start-byte] 2]
             [:span-end [3 :passage :span :end-byte] 3]
             [:seats [3 :judge] ""]
             [:verdict [3 :verdict] :not-stated]
             [:benefit [3 :benefit] " \t"]
             [:receipt [3 :receipt] "\r\n"]]]
      (is (false? (apply naming/accepts? (assoc-in args path bad))) (str label)))
    (is (false? (apply naming/accepts? (assoc-in args [3 :judge] "author"))))
    (is (= :fault (:why (naming/turn input fresh short-view
                                     [:propose (assoc-in a [:passage :span :end-byte] 3)]))))
    (let [fault (turn fresh [:propose (assoc answer :receipt "\t ")])]
      (is (= false (get-in fault [:answer 1 :reviewed])))
      (is (= {:origin nil :row file-row} (saved-name/read-row file-row (:closed fault)))))))

(deftest a-turn-teaches-at-most-one-reading
  ;; Lean refusedReading, noGain, acceptedReading, missingReading, namingScores.
  (let [negative (turn fresh [:propose rejected])
        old (:closed negative)
        repeated (turn old repeat-name)
        silence (turn old nil)
        fault (turn fresh [:propose (assoc answer :judge "author")])
        missing (turn fresh finding)]
    (is (= [2/3 2/11 2/83] (mapv chance [fresh old (:closed repeated)])))
    (is (= [:naming :length-reached] (mapv first (:trail old))))
    (is (= [[:length-reached 1 false false [] true]] (subvec (:trail (:closed repeated)) 2)))
    (is (= :not-stated (:why negative)))
    (is (= :repeat-name (:why repeated)))
    (is (= :fault (:why fault) (:why silence)))
    (is (nil? (:why missing)))
    (is (= (:last repeated) (:last silence) old))
    (is (= (:closed repeated) (:closed silence)))
    (is (= [:returned saved-name/purpose false] (peek (:trail (:closed missing)))))
    (is (saved-name/waiting? file-row (:closed missing)))
    (doseq [result [negative fault missing (turn fresh nil)]]
      (is (= [:recorded-mismatch]
             (mapv :value (:readings (feasibility/from-save (:closed result)))))))))

(deftest repeats-and-superseded-links
  ;; Lean noRepeat, mechanical, unname, and the agreed repeat carrier.
  (let [barred (:closed (turn fresh [:propose rejected]))
        lapsed (assoc-in barred [:mission :entry :link] [:single "old"])
        bad (assoc answer :benefit "different" :judge "author")
        other-reading (assoc reading :content-sha256 "new" :source {:path "b" :sha256 "new"})
        other-input (assoc input :text other-reading)
        other-view (assoc view :text-hash "new")]
    (is (= [(:benefit answer)] (saved-name/refused-on barred "hash")))
    (is (= :repeat-name (:why (turn barred [:propose answer]))))
    (is (= {:refusal :not-barred} (turn fresh repeat-name)))
    (is (= {:refusal :not-barred} (naming/turn other-input barred other-view repeat-name)))
    (is (= [:single (:benefit answer)]
           (link (:closed (naming/turn other-input lapsed other-view
                                       [:propose (assoc-in answer [:passage :reading] other-reading)])))))
    (doseq [proposal [[:propose (assoc rejected :benefit "different")] [:propose bad]
                      nil repeat-name finding]]
      (is (nil? (link (:last (turn lapsed proposal)))))
      (is (nil? (link (:closed (turn lapsed proposal))))))
    (is (= :stated (get-in (turn (:closed (turn fresh [:propose (assoc answer :judge "author")]))
                               [:propose answer]) [:answer 1 :answer :verdict])))
    (is (= [:single (:benefit answer)]
           (link (:closed (turn (:closed (turn fresh [:propose (assoc answer :judge "author")]))
                                [:propose answer])))))))

(deftest malformed-history-refuses-before-writing
  (let [bad (assoc fresh :trail [[:naming {:kind :judged}]])
        expected {:status :refused :reason :malformed-naming :index 0}]
    (doseq [proposal [[:propose answer] finding nil repeat-name]]
      (is (= expected (turn bad proposal))))
    (is (= expected (naming/answer-purpose file-row bad 0 "benefit" "receipt")))))

(def skim-entry [:skim {:reply {:answer :cannot-tell} :refusal nil}])

(deftest the-preamble-and-the-parent
  ;; Lean started, afterName and endingAlone.
  (let [named (:closed (turn fresh [:propose answer]))
        only-name (:trail named)
        purposeful (:closed (turn fresh finding))
        bare [:length-reached 1 false false [] false]
        after-name (assoc input :benefits [:single (:benefit answer)])]
    (doseq [[saved next-input] [[named after-name]
                                [(assoc named :trail (into [skim-entry] only-name)) after-name]
                                [purposeful input]
                                [(assoc fresh :trail [bare]) input]
                                [(assoc fresh :trail [skim-entry]) input]]]
      (is (not (click/begun? saved)))
      (let [result (:saved (click/resume next-input :unit saved example/conditions))
            index (count (:trail saved))
            row (click/find-row result "initial")]
        (is (= index (click/preamble-size (:trail result))))
        (is (= example/conditions (split/parent-statement result row)))
        (is (= "Name" (split/source-text result row text [:condition index 0])))
        (is (= [[:conditions example/conditions]] (subvec (:trail result) index)))
        (is (= #{true false} (get-in result [:mission :want-of "initial"])))))
    (doseq [entry [[:returned saved-name/purpose false] (assoc bare 1 2)
                   (assoc bare 4 [[:fitted "initial" "hash" ["p" "h"]]])
                   (assoc bare 2 true) (assoc bare 3 true)]]
      (is (click/begun? (assoc fresh :trail [skim-entry entry]))))
    (is (click/begun? fresh))))

(deftest an-operator-can-name-through-an-open-purpose
  ;; Lean openAfter, closedPurpose, and purposeAnswer.
  (let [initial (:closed (turn fresh finding))
        no (click/answer initial 1 "later" "negative" false)
        later (:closed (turn initial [:propose rejected]))
        later (-> later (update :trail conj skim-entry)
                  (update :trail conj (peek (:trail no))))
        decision (naming/answer-purpose file-row later 1 "words from the operator" "receipt")
        next-finding (:closed (turn later finding))
        accepted (:closed (turn initial [:propose answer]))
        ordinary (click/answer initial 1 "words from the operator" "receipt" true)]
    (is (= [:single "words from the operator"] (link decision)))
    (is (= (conj (:trail later) [:operator-answer 1 "words from the operator" "receipt" true []])
           (:trail decision)))
    (is (= [:operator 6] (saved-name/origin file-row decision)))
    (is (= ordinary (assoc-in (naming/answer-purpose file-row initial 1 "words from the operator" "receipt")
                              [:mission :entry :link] nil)))
    (is (nil? (link ordinary)))
    (is (nil? (naming/answer-purpose file-row nil 1 "other" "receipt")))
    (doseq [[row saved index words receipt]
            [[file-row later 0 "other" "r"]
             [file-row later 1 " " "r"]
             [file-row accepted 1 "other" "r"]
             [file-row ordinary 1 "other" "r"]
             [file-row decision 1 "other" "r"]
             [file-row next-finding 1 "other" "r"]
             [(assoc file-row :kind [:single "file name"]) later 1 "other" "r"]
             [(assoc-in file-row [:pin :sha256] "new") later 1 "other" "r"]]]
      (is (identical? saved (naming/answer-purpose row saved index words receipt))))))

;; Lean purposeAnswer, putsBack and restoredIds, with a made-up earlier failed
;; fill. The purpose reasons hold no notBetter, so no row is put back.
(deftest a-purpose-answer-restores-no-failed-row
  (let [failed (click/apply fixture/view fixture/typed fixture/fill fixture/failing)
        row (assoc file-row :id (get-in failed [:mission :entry :id]))
        asked (-> (assoc-in failed [:mission :entry :link] nil)
                  (click/append-passive [:naming {:kind :none-stated :reading reading
                                                  :proposer "author" :receipt "finding"}])
                  (click/append-return saved-name/purpose false))
        index (dec (count (:trail asked)))
        decision (naming/answer-purpose row asked index "benefit" "receipt")]
    (is (= 1/10 (get-in asked [:mission :rows 0 :belief])))
    (is (= 1/10 (get-in decision [:mission :rows 0 :belief])))
    (is (= [:operator-answer index "benefit" "receipt" true []] (peek (:trail decision))))
    (is (= [:single "benefit"] (link decision)))))

(deftest naming-is-passive-work-and-no-answer-target
  ;; Lean passive and namingTarget, with a made-up preceding failed fill.
  (let [failed (click/apply fixture/view fixture/typed fixture/fill fixture/failing)
        entry (:answer (turn fresh [:propose rejected]))
        saved (click/append-passive failed entry)
        plan (fn [s] (-> (whole/plan s fixture/view []) (update :decision dissoc :saved) (update-in [:decision :plan] dissoc :saved)))]
    (is (= (click/actions fixture/view failed) (click/actions fixture/view saved)))
    (is (= (click/delivered failed) (click/delivered saved)))
    (is (= (click/typing-belief failed "initial") (click/typing-belief saved "initial")))
    (is (= (click/finish failed) (click/finish saved)))
    (is (= (feasibility/from-save failed) (feasibility/from-save saved)))
    (is (= (plan failed) (plan saved)))
    (is (nil? (click/answer-target saved 1)))
    (is (empty? (split/mentioned entry)))
    (is (= saved (click/answer saved 0 "retry" "receipt" true)))
    (is (= saved (click/answer saved 1 "retry" "receipt" true)))))

(deftest lean-whitespace
  ;; Made-up checks of the common whitespace set, including JVM whitespace
  ;; that Lean counts as words, and a supplementary character.
  (let [opened (:closed (turn fresh finding))]
    (doseq [words ["" " " "\t\r\n " "\u000B" "\u000C" "\u00A0" "\u2003" "é" "🦎"]]
      (is (= (not (skim/lean-blank? words))
             (saved-name/can-name? file-row opened 1 words "receipt"))))))

(deftest citations-and-findings-use-this-reading
  ;; Lean asked and turn why, with a made-up citation on a different file.
  (let [other (assoc reading :content-sha256 "other")
        judged (assoc-in rejected [:passage :reading] other)
        fault (turn fresh [:propose judged])]
    (is (= [:naming {:kind :judged :answer judged :accepted false
                     :asked-hash "hash" :reviewed false}] (:answer fault)))
    (is (= :fault (:why fault)))
    (is (= [] (saved-name/refused-on (:closed fault) "hash")))
    (doseq [[view reply] [[view (assoc-in finding [1 :reading] other)]
                          [(assoc view :text-hash "other") finding]
                          [view (assoc-in finding [1 :proposer] "\r\n")]
                          [view (assoc-in finding [1 :receipt] "\t ")]]]
      (is (= (turn fresh nil) (naming/turn input fresh view reply))))))
