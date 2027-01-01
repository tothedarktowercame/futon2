(ns futon2.aif.wm.selection-naming-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.mission-survivors :as survivors]
            [futon2.aif.wm.selection-naming :as naming]
            [futon2.aif.wm.selection-skim :as skim]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as fixture]))

;; WholeClickNaming.Example.before and first, after A's delivered save.
(def benefit-text "The benefit is a reproducible check")
(def before (assoc fixture/input
                   :saved {"a" fixture/filled}
                   :view (fn [id]
                           (let [view ((:view fixture/input) id)]
                             (if (= "b" id) (assoc view :text benefit-text) view)))))
(def fresh-b (lifecycle/fresh (start/start-input "b" fixture/reading :none) "b"))
(def benefit "a reproducible check")
(def answer {:benefit benefit
             :passage {:reading fixture/reading
                       :span {:start-byte 0 :end-byte (count benefit-text)}}
             :proposer "author" :judge "judge" :receipt "naming receipt" :verdict :stated})
(def judged [:naming {:kind :judged :answer answer :accepted true
                      :asked-hash "hash" :reviewed true}])
(def link [:single benefit])
(def saved-b (-> fresh-b
                 (assoc-in [:mission :entry :link] link)
                 (assoc :trail [judged])))
(def named-b (assoc fixture/b :kind link :link benefit))
(def later (assoc-in before [:saved "b"] saved-b))

(deftest before-first
  (let [{:keys [decision naming? row]} (naming/naming-choice before)]
    (is (= before (naming/ready before)))
    (is (= :work (:kind decision)))
    (is (= 1 (:target decision)))
    (is (true? naming?))
    (is (= fixture/b row (:row decision)))))

(deftest saved-b-positive-second
  (let [{:keys [decision naming? row]} (naming/naming-choice later)
        read-input (naming/ready later)]
    (is (= {:row named-b :origin [:naming 0]} (naming/read-row fixture/b saved-b)))
    (is (= (assoc-in later [:raw :roster 2] named-b) read-input))
    (is (= read-input (naming/ready read-input)))
    (is (true? (naming/backs saved-b fixture/b benefit 0)))
    (is (= :work (:kind decision)))
    (is (= named-b (:row decision)))
    (is (= [:unrealised [benefit]] (second (start/starting-hole (:start decision)))))
    (is (false? naming?))
    (is (nil? row))))

(def changed-b (assoc-in fixture/b [:pin :sha256] "changed"))

(deftest changed-untyped
  (is (nil? (naming/origin changed-b saved-b)))
  (is (= changed-b (:row (naming/read-row changed-b saved-b)))))

(deftest changed-typed
  (doseq [kind [:typed :filled]]
    (let [typed-b (assoc-in saved-b [:mission :rows 0 :hole :typing] {:kind kind :statement "Check"})]
      (is (naming/retained typed-b "hash"))
      (is (= [:naming 0] (naming/origin changed-b typed-b)))
      (is (= link (get-in (naming/read-row changed-b typed-b) [:row :kind]))))))

(deftest refused-unnamed
  (let [refused (-> judged (assoc-in [1 :accepted] false) (assoc-in [1 :answer :verdict] :not-stated))
        save (assoc fresh-b :trail [refused])]
    (is (= {:row fixture/b :origin nil} (naming/read-row fixture/b save)))
    (is (= (assoc-in before [:saved "b"] save)
           (naming/ready (assoc-in before [:saved "b"] save))))))

(deftest accepted-flag-required
  (let [save (assoc-in saved-b [:trail 0 1 :accepted] false)]
    (is (= {:row fixture/b :origin nil} (naming/read-row fixture/b save)))))

(deftest reviewed-flag-required
  (let [save (assoc-in saved-b [:trail 0 1 :reviewed] false)]
    (is (= {:row fixture/b :origin nil} (naming/read-row fixture/b save)))))

(deftest asked-hash-must-match-the-citation
  (let [save (assoc-in saved-b [:trail 0 1 :answer :passage :reading :content-sha256] "other")]
    (is (= {:row fixture/b :origin nil} (naming/read-row fixture/b save)))))

(deftest unbacked
  (let [save (assoc saved-b :trail [])]
    (is (= {:row fixture/b :origin nil} (naming/read-row fixture/b save)))))

(deftest file-name-wins
  (let [file-b (assoc fixture/b :kind [:single "file benefit"] :link "file benefit")]
    (is (= {:row file-b :origin nil} (naming/read-row file-b saved-b)))
    (is (= :file (naming/origin named-b saved-b)))))

(deftest other-mission
  (is (= {:row fixture/a :origin nil} (naming/read-row fixture/a saved-b)))
  (let [input (assoc-in before [:saved "b"] (assoc-in saved-b [:mission :entry :id] "other"))]
    (is (= input (naming/ready input)))))

(deftest named-field
  (let [input (-> before
                  (assoc-in [:raw :roster 0 :kind] [:single "delivered"])
                  (assoc-in [:raw :roster 0 :link] "delivered")
                  (assoc-in [:raw :roster 2] named-b))]
    (is (= input (naming/ready input)))
    (is (= {:decision (whole/decide input) :naming? false :row nil}
           (naming/naming-choice input)))))

(def states-none [:naming {:kind :none-stated :reading fixture/reading
                           :proposer "author" :receipt "finding receipt"}])
(def purpose-return [:returned naming/purpose false])
(def purpose-save (assoc fresh-b :trail [states-none purpose-return]))
(def positive-answer [:operator-answer 1 benefit "owner receipt" true []])

(deftest purpose-answer-backs-link
  (let [save (-> purpose-save
                 (assoc-in [:mission :entry :link] link)
                 (update :trail conj positive-answer))]
    (is (= fixture/reading (naming/purpose-at save 1)))
    (is (= {:row named-b :origin [:operator 2]} (naming/read-row fixture/b save)))
    (is (= {:row changed-b :origin nil} (naming/read-row changed-b save)))
    (is (nil? (naming/origin fixture/b (assoc-in save [:trail 2 4] false))))
    (is (nil? (naming/origin fixture/b (assoc-in save [:trail 1 1] [["initial" [[:operator "other"]]]]))))
    (is (= [:operator 3] (naming/origin fixture/b (assoc save :trail [states-none purpose-return judged positive-answer]))))))

(deftest awaiting-purpose
  (let [again (assoc purpose-save :trail [states-none purpose-return states-none purpose-return])
        input (assoc-in before [:saved "b"] again)]
    (is (true? (naming/waiting fixture/b again)))
    (is (= 1 (naming/awaiting input)))
    (is (= 0 (naming/awaiting (assoc-in input [:raw :roster 2] changed-b))))
    (is (= 0 (naming/awaiting (assoc-in input [:raw :roster 2 :in-scope] false))))
    (is (= 0 (naming/awaiting (assoc-in input [:raw :roster 2 :delivered] true))))
    (is (= 0 (naming/awaiting later)))))

(deftest can-name-after-naming
  (let [later-refusal (assoc-in judged [1 :accepted] false)
        negative [:operator-answer 1 "" "not yet" false []]
        open (update purpose-save :trail into [later-refusal [:length-reached 1 false false [] false] negative])
        replaced (update open :trail into [states-none purpose-return])]
    (is (true? (naming/can-name fixture/b open 1 benefit "owner receipt")))
    (is (false? (naming/can-name changed-b open 1 benefit "owner receipt")))
    (is (false? (naming/can-name fixture/b open 1 " \t\r\n" "owner receipt")))
    (is (false? (naming/can-name fixture/b open 1 benefit " ")))
    (is (false? (naming/can-name fixture/b replaced 1 benefit "owner receipt")))
    (is (true? (naming/can-name fixture/b replaced 6 benefit "owner receipt")))
    (is (false? (naming/can-name fixture/b open 4294967297 benefit "owner receipt")))
    (doseq [closing [judged positive-answer [:returned [] false]
                     (assoc-in later-refusal [1 :asked-hash] "other")]]
      (is (false? (naming/can-name fixture/b (update open :trail conj closing)
                                   1 benefit "owner receipt"))))))

(deftest malformed-naming
  (doseq [bad ['(:naming) [:naming {:kind :unknown}] (update judged 1 dissoc :reviewed)
               (assoc-in judged [1 :answer :passage :span :start-byte] "zero")
               (assoc-in states-none [1 :reading :content-sha256] 0)]]
    (let [save (assoc saved-b :trail [judged bad])
          refusal {:status :refused :reason :malformed-naming :index 1}
          input (assoc-in before [:saved "b"] save)]
      (is (= refusal (naming/read-row fixture/b save)))
      (is (= refusal (naming/origin named-b save)))
      (is (= (assoc refusal :id "b") (naming/naming-choice input)))
      (is (= (assoc refusal :id "b") (naming/awaiting input))))))

(deftest malformed-operator-answer
  (doseq [bad [(assoc positive-answer 1 2) (assoc positive-answer 4 :yes)
               (assoc positive-answer 5 ["initial" "initial"])
               (assoc positive-answer 5 nil)]]
    (let [save (update purpose-save :trail conj bad)
          refusal {:status :refused :reason :malformed-operator-answer :index 2}]
      (is (= refusal (naming/read-row fixture/b save)))
      (is (= refusal (naming/can-name fixture/b save 1 benefit "owner receipt"))))))

(deftest ordinary-and-skim-use-the-wider-field-on-main
  (let [input (-> fixture/input
                  (assoc-in [:raw :pub :candidates] ["a" "b"])
                  (assoc-in [:raw :pub :sources] [["a" fixture/pin] ["b" fixture/pin]])
                  (assoc-in [:raw :roster] [fixture/a fixture/b]))
        account (:account (run/dispose (:raw (whole/ready input))))
        choice (naming/naming-choice input)]
    (is (= fixture/a (get-in choice [:decision :row])))
    (is (false? (:naming? choice)))
    (is (= [[1 "a"] [2 "b"]]
           (mapv (fn [target] [target (:id (menu/at-target (menu/intake account) target))]) [1 2])))
    (is (= #{"a" "b"} (skim/skim-pool input)))))

(deftest rank-example-different
  ;; WholeClickSkim.RankExample.different. Removing C here projects the
  ;; ordinary candidate ledger. The published field itself is never changed.
  (let [a (assoc fixture/a :rank nil :facts [:not-ready 0 1] :extra [false false true false])
        b (assoc fixture/b :rank 1 :kind [:single "y"] :link "y")
        c (assoc fixture/b :id "c" :rank 0)
        field (fn [rows]
                (assoc fixture/input :raw
                       (assoc fixture/raw :roster rows :pub
                              (assoc (:pub fixture/raw) :candidates (mapv :id rows)
                                     :sources (mapv (juxt :id :pin) rows)))))
        wide-field (field [a b c])
        budget (survivors/work (run/code (:account (run/dispose (:raw wide-field)))))
        wide (naming/naming-choice (assoc-in wide-field [:raw :budget] budget))
        ordinary-candidates (whole/decide (assoc-in (field [a b]) [:raw :budget] budget))]
    (is (= a (get-in wide [:decision :row])))
    (is (false? (:naming? wide)))
    (is (= [[0 1] [1 3]] (mapv :pair (get-in wide [:decision :run :record :alternatives]))))
    (is (= :no-mission (:kind ordinary-candidates)))
    (is (= [[0 1] [1 2]] (mapv :pair (get-in ordinary-candidates [:run :record :alternatives]))))
    (is (= [:draw] (get-in ordinary-candidates [:run :record :outcome :refusal])))))
