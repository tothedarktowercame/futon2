(ns futon2.aif.wm.saved-name-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.saved-name :as name]
            [futon2.aif.wm.whole-click-test :as fixture]))

(def benefit-text "The benefit is a reproducible check")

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

(def changed-b (assoc-in fixture/b [:pin :sha256] "changed"))

(def states-none [:naming {:kind :none-stated :reading fixture/reading
                           :proposer "author" :receipt "finding receipt"}])

(def purpose-return [:returned name/purpose false])

(def purpose-save (assoc fresh-b :trail [states-none purpose-return]))

(def positive-answer [:operator-answer 1 benefit "owner receipt" true []])

(def rejected (-> judged (assoc-in [1 :accepted] false)
                  (assoc-in [1 :answer :verdict] :not-stated)))

(def rejected-on-changed-text
  (-> rejected (assoc-in [1 :asked-hash] "changed")
      (assoc-in [1 :answer :passage :reading :content-sha256] "changed")))

(deftest saved-b-positive
  (is (= {:row named-b :origin [:naming 0]} (name/read-row fixture/b saved-b)))
  (is (true? (name/backs saved-b fixture/b benefit 0))))

(deftest refused-unnamed
  (let [save (assoc fresh-b :trail [rejected])]
    (is (= {:row fixture/b :origin nil} (name/read-row fixture/b save)))))

(deftest judged-flags-and-hash
  (let [refusal {:status :refused :reason :malformed-naming :index 0}]
    (doseq [bad [(assoc-in judged [1 :accepted] false)
                 (assoc-in judged [1 :reviewed] false)
                 (assoc-in judged [1 :answer :verdict] :not-stated)
                 (assoc-in rejected [1 :accepted] true)
                 (assoc-in judged [1 :answer :passage :reading :content-sha256] "other")
                 (assoc-in rejected [1 :answer :passage :reading :content-sha256] "other")
                 (assoc-in rejected [1 :answer :receipt] " ")
                 (assoc-in rejected [1 :answer :judge] "author")]]
      (let [save (assoc saved-b :trail [bad])]
        (is (= refusal (name/read-row fixture/b save)))
        (is (= refusal (name/refused-on save "hash")))))))

(deftest other-mission
  (is (= {:row fixture/a :origin nil} (name/read-row fixture/a saved-b))))

(deftest waiting-for-purpose
  (let [again (assoc purpose-save :trail [states-none purpose-return states-none purpose-return])]
    (is (true? (name/waiting? fixture/b again)))
    (is (false? (name/waiting? changed-b again)))))

(deftest changed-untyped
  (is (nil? (name/origin changed-b saved-b)))
  (is (= changed-b (:row (name/read-row changed-b saved-b)))))

(deftest changed-typed
  (doseq [kind [:typed :filled]]
    (let [typed-b (assoc-in saved-b [:mission :rows 0 :hole :typing] {:kind kind :statement "Check"})]
      (is (name/retained typed-b "hash"))
      (is (= [:naming 0] (name/origin changed-b typed-b)))
      (is (= link (get-in (name/read-row changed-b typed-b) [:row :kind]))))))

(deftest unbacked
  (let [save (assoc saved-b :trail [])]
    (is (= {:row fixture/b :origin nil} (name/read-row fixture/b save)))))

(deftest file-name-wins
  (let [file-b (assoc fixture/b :kind [:single "file benefit"] :link "file benefit")]
    (is (= {:row file-b :origin nil} (name/read-row file-b saved-b)))
    (is (= :file (name/origin named-b saved-b)))))

(deftest purpose-answer-backs-link
  (let [save (-> purpose-save
                 (assoc-in [:mission :entry :link] link)
                 (update :trail conj positive-answer))]
    (is (= fixture/reading (name/purpose-at save 1)))
    (is (= {:row named-b :origin [:operator 2]} (name/read-row fixture/b save)))
    (is (= {:row changed-b :origin nil} (name/read-row changed-b save)))
    (is (nil? (name/origin fixture/b (assoc-in save [:trail 2 4] false))))
    (is (nil? (name/origin fixture/b (assoc-in save [:trail 1 1] [["initial" [[:operator "other"]]]]))))
    (is (= [:operator 3] (name/origin fixture/b (assoc save :trail [states-none purpose-return judged positive-answer]))))))

(deftest can-name-after-naming
  (let [later-refusal rejected
        negative [:operator-answer 1 "" "not yet" false []]
        open (update purpose-save :trail into [later-refusal [:length-reached 1 false false [] false] negative])
        replaced (update open :trail into [states-none purpose-return])]
    (is (true? (name/can-name? fixture/b open 1 benefit "owner receipt")))
    (is (false? (name/can-name? changed-b open 1 benefit "owner receipt")))
    (is (false? (name/can-name? fixture/b open 1 " \t\r\n" "owner receipt")))
    (is (false? (name/can-name? fixture/b open 1 benefit " ")))
    (is (false? (name/can-name? fixture/b replaced 1 benefit "owner receipt")))
    (is (true? (name/can-name? fixture/b replaced 6 benefit "owner receipt")))
    (is (false? (name/can-name? fixture/b open 4294967297 benefit "owner receipt")))
    (doseq [closing [judged positive-answer [:returned [] false]
                     rejected-on-changed-text]]
      (is (false? (name/can-name? fixture/b (update open :trail conj closing)
                                   1 benefit "owner receipt"))))))

(deftest malformed-operator-answer
  (doseq [bad [(assoc positive-answer 1 2) (assoc positive-answer 4 :yes)
               (assoc positive-answer 5 ["initial" "initial"])
               (assoc positive-answer 5 nil)]]
    (let [save (update purpose-save :trail conj bad)
          refusal {:status :refused :reason :malformed-operator-answer :index 2}]
      (is (= refusal (name/read-row fixture/b save)))
      (is (= refusal (name/can-name? fixture/b save 1 benefit "owner receipt"))))))

(deftest malformed-naming
  (doseq [bad ['(:naming) [:naming {:kind :unknown}] (update judged 1 dissoc :reviewed)
               (assoc-in judged [1 :answer :passage :span :start-byte] "zero")
               (assoc-in states-none [1 :reading :content-sha256] 0)]]
    (let [save (assoc saved-b :trail [judged bad])
          refusal {:status :refused :reason :malformed-naming :index 1}]
      (is (= refusal (name/read-row fixture/b save)))
      (is (= refusal (name/origin named-b save)))
      (is (= refusal (name/open-purpose fixture/b save))))))

(deftest refused-on-first-occurrence
  (let [first (assoc-in rejected [1 :answer :benefit] "z")
        second (assoc-in rejected [1 :answer :benefit] "a")
        save (assoc fresh-b :trail [first rejected-on-changed-text second first judged])]
    (is (= ["z" "a"] (name/refused-on save "hash")))
    (is (= [benefit] (name/refused-on save "changed")))
    (is (= [] (name/refused-on save "absent")))))

(deftest barred-only-after-review
  (let [fault (-> rejected (assoc-in [1 :reviewed] false)
                  (assoc-in [1 :answer :judge] "author")
                  (assoc-in [1 :answer :receipt] "")
                  (assoc-in [1 :answer :passage :reading :content-sha256] "other"))
        save (assoc fresh-b :trail [fault])]
    (is (= [] (name/refused-on save "hash")))
    (is (= {:row fixture/b :origin nil} (name/read-row fixture/b save)))))

(deftest open-purpose-stays-answerable
  (is (nil? (name/open-purpose fixture/b (assoc fresh-b :trail [states-none]))))
  (is (= 1 (name/open-purpose fixture/b purpose-save)))
  (let [no [:operator-answer 1 "" "no receipt" false []]]
    (is (= 1 (name/open-purpose fixture/b (update purpose-save :trail conj no)))))
  (is (nil? (name/open-purpose fixture/b (update purpose-save :trail conj positive-answer))))
  (is (nil? (name/open-purpose changed-b purpose-save))))

(deftest open-purpose-newest
  (let [again (update purpose-save :trail into [states-none purpose-return])]
    (is (= 3 (name/open-purpose fixture/b again)))
    (is (false? (name/can-name? fixture/b again 1 benefit "owner receipt")))
    (is (true? (name/can-name? fixture/b again 3 benefit "owner receipt")))))
