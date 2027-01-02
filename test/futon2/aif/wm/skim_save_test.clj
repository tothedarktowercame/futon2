(ns futon2.aif.wm.skim-save-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [clojure.walk :as walk]
            [futon2.aif.wm.click-briefing :as briefing]
            [futon2.aif.wm.click-ending :as ending]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-click-test :as local]
            [futon2.aif.wm.lifecycle-skim :as skim]
            [futon2.aif.wm.lifecycle-skim-test :as fixtures]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-move-test :as division]
            [futon2.aif.wm.operator-answer :as operator]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.saved-store-test :as disk]
            [futon2.aif.wm.seat-requests :as seats]
            [futon2.aif.wm.skim-requests :as requests]
            [futon2.aif.wm.split-requests :as split-requests]
            [futon2.aif.wm.split-requests-test :as review]
            [futon2.aif.wm.whole-click-test :as whole]))

(def ^:private reader-words "The checker can now be run on this passage.")

(defn- failed []
  (click/apply local/view whole/typed local/fill (whole/misses nil nil local/fill)))

(defn- raised [before]
  (skim/save-reading before local/view
                     (assoc (fixtures/skim-reply "hash") :row "initial" :words reader-words)
                     fixtures/layer-one))

(defn- read-a [directory]
  (get-in (store/read-store directory) [:saved "a"]))

(deftest skim-before-conditions-keeps-their-actual-citation
  ;; WholeClickSplit.SkimCitation.firstList and takesDraft.
  (let [hash @#'review/list-hash
        view @#'review/list-view
        reading (skim/save-reading whole/fresh view (fixtures/skim-reply hash) fixtures/layer-one)
        started (update (walk/postwalk-replace {"hash" hash} division/sent)
                        :trail #(into (:trail reading) %))
        row (click/find-row started "initial")
        text (:text view)
        p (-> (walk/postwalk-replace {"hash" hash} division/answer)
              (assoc :source {true [:condition 1 0]})
              (assoc-in [:fit 0 :cite true] {:start-byte 0 :end-byte 4}))]
    (#'disk/with-directory
      (fn [directory]
        (is (= :written (:status (store/write! directory {} (#'disk/work started)))))
        (is (= started (read-a directory)))))
    (let [q (split-requests/first-split-request "a" [:single "x"] {} text {:saved started}
                                                "initial" view @#'review/draft-library "author")]
      (is (= [[:mission] [:condition 1 0] [:condition 1 1] [:statement 3] [:words 3]]
             (mapv :source (:texts q)))))
    (is (= "Name" (split/source-text started row text [:condition 1 0])))
    (is (nil? (split/source-text started row text [:condition 0 0])))
    (is (= :proposals (first (split/ask-reply view started "initial" [(split/draft p)]))))
    (let [page (ending/page {:mission "a" :kind :length-reached :length 0 :list-issue nil :view view}
                            started [])]
      (is (str/includes? page "This mission starts from a list of 2 conditions"))
      (is (str/includes? page "Passage:\nName"))
      (is (not (str/includes? page "Earlier clicks had already saved 5 results"))))))

(deftest an-answer-can-reach-a-return-through-a-skim
  ;; WholeClickSplit.SkimAnswer.atReturn.
  (#'disk/with-directory
    (fn [root]
      (let [directory (.resolve root "saved")
            stopped (-> whole/fresh
                        (assoc-in [:mission :rows 0 :hole :resolver] {:kind :operator})
                        (click/append-return [["initial" [:operator]]] false))
            saved (skim/save-reading stopped local/view (fixtures/skim-reply "hash") fixtures/layer-one)
            words "The operator has unlocked it."
            msg [:operator-answer 0 words "answer" true []]]
        (is (= :written (:status (store/write! directory {} (#'disk/work saved)))))
        (let [file (.resolve directory "a.edn")
              bytes (#'disk/bytes-of file)]
          (is (= {:status :not-answerable} (operator/write! root "a" 1 words "answer" true nil)))
          (is (= bytes (#'disk/bytes-of file))))
        (is (= {:status :written :file "a.edn" :restored []}
               (operator/write! root "a" 0 words "answer" true nil)))
        (let [after (read-a directory)]
          (is (= (conj (:trail saved) msg) (:trail after)))
          (is (= [msg] (click/worker-history after (click/find-row after "initial")))))))))

(deftest a-raised-row-keeps-the-failure-and-the-readers-words
  ;; SelectionFeasibilityClicks.Answer.recovered.
  (#'disk/with-directory
    (fn [directory]
      (let [before (failed)
            saved (raised before)]
        (is (= :written (:status (store/write! directory {} (#'disk/work saved)))))
        (let [after (read-a directory)
              reading (get-in after [:mission :rows 0 :hole :place :reading])
              q (seats/work-request "a" [:single "x"] {} (:text local/view) reading after "initial" "worker")
              prompt (:prompt q)
              finished (click/apply local/view after local/fill
                                    (assoc-in whole/v2 [2 :artifact-revision] "new work"))
              page (ending/page {:mission "a" :kind :delivered :view local/view}
                                after [{:record {:before after :after finished :action local/fill}
                                        :history (:history q) :saved? true}])]
          (is (= saved after))
          (is (= [2 1/10 1/2] (get-in after [:trail 3 1 :raised])))
          (is (= :work (:kind q)))
          (is (= [(peek (:trail before)) (peek (:trail after))] (:history q)))
          (is (< -1 (str/index-of prompt "The work did not match the statement.")
                    (str/index-of prompt reader-words)))
          (is (str/includes? page "The chance of success for \"initial\" rose from 1/10 to 1/2."))
          (is (str/includes? page "The reading followed this failure at entry 2:"))
          (is (str/includes? page "The worker was told about the reading before this work."))
          (is (str/includes? page "Earlier clicks had already saved 3 results"))
          (when-let [root (System/getProperty "skim.report")]
            (spit (io/file root "raised-page.txt") page)
            (spit (io/file root "worker-question.txt") prompt)
            (let [handoff (io/file root "handoff")]
              (is (#{:written :unchanged} (:status (store/write! handoff (store/read-store handoff) (#'disk/work saved)))))
              (spit (io/file root "expected.edn") (pr-str saved)))))))))

(deftest malformed-skim-forms-name-the-entry
  (let [before (failed)
        entry (peek (:trail (raised before)))
        bad-notes
        [(update entry 1 dissoc :rank)
         (assoc-in entry [1 :extra] nil)
         (assoc-in entry [1 :key 0] "other")
         (assoc-in entry [1 :key 1 0] :other)
         (assoc-in entry [1 :key 1 1] 3)
         (assoc-in entry [1 :key 2] 3)
         (assoc-in entry [1 :failure] 3)
         (assoc-in entry [1 :failure] -1)
         (assoc-in entry [1 :reply :passage :end-byte] 1/2)
         (update-in entry [1 :reply] dissoc :disagreed)
         (assoc-in entry [1 :refusal] :unknown)
         (assoc-in entry [1 :before] 0.6)
         (assoc-in entry [1 :if-yes] {:lo 1/2})
         (assoc-in entry [1 :if-no :hi] 0.4)
         (assoc-in entry [1 :price] {:lo 2 :hi 1})
         (assoc-in entry [1 :rank] -1)
         (assoc-in entry [1 :tied] [["a" -1]])
         (assoc-in entry [1 :tied] [["a"]])
         (assoc-in entry [1 :raised 0] 4)
         (assoc-in entry [1 :raised 0] 1)
         (assoc-in entry [1 :raised 1] 0.1)
         (assoc-in entry [1 :raised 2] 0.5)
         (assoc-in entry [1 :refusal] :wrong-hash)
         (assoc-in entry [1 :reply :row] "other")
         (assoc-in entry [1 :reply :row] nil)
         (assoc-in entry [1 :reply :answer] :no)
         (assoc-in entry [1 :reply :words] " \t")
         (assoc-in entry [1 :reply :disagreed] {:answer :yes :judge-words "No."})
         (-> entry (assoc-in [1 :raised] nil) (assoc-in [1 :refusal] :missing-explanation)
                   (assoc-in [1 :reply :row] nil))
         (-> entry (assoc-in [1 :raised] nil) (assoc-in [1 :refusal] :missing-explanation)
                   (assoc-in [1 :reply :answer] :no))
         (conj entry :extra)
         (apply list entry)]]
    (#'disk/with-directory
      (fn [directory]
        (doseq [bad bad-notes]
          (let [save (update before :trail conj bad)]
            (is (= {:file "a.edn" :entry 3 :refusal :skim} (store/decode "a.edn" (#'disk/envelope save))))
            (is (= [:refused :skim 3]
                   ((juxt :status :refusal :entry) (store/write! directory {} (#'disk/work save)))))))
        ;; Supply an actual matching failure at the later position. A
        ;; guard that merely checks the row and failure kind would pass it.
        (let [future (-> before
                         (update :trail conj (assoc-in entry [1 :raised 0] 4))
                         (update :trail conj (peek (:trail before))))]
          (is (= {:file "a.edn" :entry 3 :refusal :skim} (store/decode "a.edn" (#'disk/envelope future))))
          (is (= [:refused :skim 3]
                 ((juxt :status :refusal :entry) (store/write! directory {} (#'disk/work future))))))
        (is (empty? (#'disk/names-in directory)))))))

(defn- skim-only-click [before after]
  {:directory "2027-01-01T22:00:00Z"
   :decision {:kind :work :before before :row {:id "a"} :patterns [] :view local/view}
   :ending {:kind :returned}
   :moves [{:n 1 :record {:before before :after after}
            :decision {:view local/view} :write {:status :written}}]})

(deftest refused-readings-and-disagreements-are-counted-apart
  (#'disk/with-directory
    (fn [directory]
      (let [refused (skim/save-reading whole/fresh local/view (fixtures/skim-reply "other") fixtures/layer-one)
            disagreement (assoc (fixtures/skim-reply "hash")
                                :answer :cannot-tell :words "The passage says yes."
                                :disagreed {:answer :yes :judge-words "The passage does not say so."})
            save (skim/save-reading refused local/view disagreement fixtures/layer-one)
            note (peek (:trail save))
            bad (assoc-in save [:trail 1 1 :reply :answer] :yes)
            page (ending/page {:mission "a" :kind :length-reached :length 0 :view local/view} save [])
            ;; WholeClick.skimRefusal: the same question, asked once more on this save.
            twice (skim/save-reading save local/view disagreement fixtures/layer-one)
            twice-text (ending/skim-text (get (peek (:trail twice)) 1) local/view (:trail save))
            newer (skim-only-click whole/fresh save)
            older (assoc (skim-only-click whole/fresh refused) :directory "2027-01-01T21:59:00Z")
            brief (briefing/page {:clicks [older newer]})]
        (is (= :wrong-hash (get-in refused [:trail 0 1 :refusal])))
        (is (nil? (get-in note [1 :refusal])))
        (is (= :already-read (get-in twice [:trail 2 1 :refusal])))
        (is (str/includes? twice-text "It changed nothing, and the earlier answer stands."))
        (is (not (str/includes? twice-text "may be asked again")))
        (is (= :written (:status (store/write! directory {} (#'disk/work save)))))
        (is (= save (read-a directory)))
        (is (= {:file "a.edn" :entry 1 :refusal :skim} (store/decode "a.edn" (#'disk/envelope bad))))
        (doseq [text [page brief]]
          (is (str/includes? text "It changed nothing, and the question may be asked again."))
          (is (str/includes? text "The two seats did not agree, so this is saved as 'cannot tell'."))
          (is (str/includes? text "It changed nothing, and it uses up this reading."))
          (is (str/includes? text "The passage says yes."))
          (is (str/includes? text "The passage does not say so.")))
        (is (= ["a. Refused readings: 1. Readings on which the judge disagreed: 1. Read, with work still to begin."]
               (filterv #(str/starts-with? % "a. Refused readings:") (str/split-lines brief))))
        (is (str/includes? brief "0 clicks got nowhere."))
        (is (not (str/includes? brief "The mission came back to you.")))
        (is (not (str/includes? page "Earlier clicks had already saved")))
        (is (not (str/includes? page "[[\"a\" 1]]")))))))

(deftest an-unknown-entry-is-told-by-tag
  (let [entry [:unrecognized-reading "words"]
        text (ending/entry-text whole/fresh whole/fresh entry)
        page (ending/page {:mission "a" :kind :length-reached :length 0}
                          whole/fresh [{:history [entry] :record {:action local/fill}}])
        brief (briefing/page {:clicks [(skim-only-click whole/fresh (update whole/fresh :trail conj entry))]})]
    (doseq [words [text page brief (#'seats/history-text [entry])]]
      (is (str/includes? words "The saved entry :unrecognized-reading was not understood.")))))

(deftest the-skim-question-tells-the-audited-failure
  (let [first (peek (:trail (failed)))
        review {:diagnosis {:fault :statement :words "The statement omits the check."}
                :rebuttal ["The checker ran." nil]}
        audit (assoc first 6 {:first (get first 2) :review review :text-hash "hash" :typing-after 1/2})
        digest (host/sha256 (.getBytes "Name" "UTF-8"))
        q (requests/skim-request "a" "Name" {:source {:path "a" :sha256 digest} :content-sha256 digest}
                                 "reader" [2 audit] [])]
    (is (str/includes? (:prompt q) (seats/work-failure-text audit)))
    (is (str/includes? (:prompt q) "The statement omits the check."))
    (is (str/includes? (:prompt q) "The checker ran."))))
