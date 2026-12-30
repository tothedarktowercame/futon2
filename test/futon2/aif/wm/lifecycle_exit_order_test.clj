(ns futon2.aif.wm.lifecycle-exit-order-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-exit-order :as exits]
            [futon2.aif.wm.lifecycle-hole-enaction :as enaction])
  (:import [java.nio.file Files]))

;; LifecycleExitOrder.Examples.start and beforeDocument.
(def start
  [[:IDENTIFY :not-started] [:MAP :not-started] [:DERIVE :not-started]
   [:ARGUE :not-started] [:VERIFY :not-started] [:INSTANTIATE :not-started]
   [:DOCUMENT :not-started]])
(def with-head
  [[:HEAD :not-started] [:IDENTIFY :not-started] [:MAP :not-started]
   [:DERIVE :not-started] [:ARGUE :not-started] [:VERIFY :not-started]
   [:INSTANTIATE :not-started] [:DOCUMENT :not-started]])
(def before-document
  [[:IDENTIFY :met] [:MAP :met] [:DERIVE :met] [:ARGUE :met] [:VERIFY :met]
   [:INSTANTIATE :met] [:DOCUMENT :not-started]])

(deftest stage-order
  ;; LifecycleExitOrder.order and order_nodup.
  (is (= [:IDENTIFY :MAP :DERIVE :ARGUE :VERIFY :INSTANTIATE :DOCUMENT]
         (exits/order false)))
  (is (= [:HEAD :IDENTIFY :MAP :DERIVE :ARGUE :VERIFY :INSTANTIATE :DOCUMENT]
         (exits/order true)))
  (is (apply distinct? (exits/order false)))
  (is (apply distinct? (exits/order true)))
  (is (= #{:not-started :not-met :met} exits/verdicts)))

(deftest examples
  ;; LifecycleExitOrder.Examples.with_head, without_head, stays_open.
  (is (= :HEAD (exits/first-open with-head)))
  (is (= :IDENTIFY (exits/first-open start)))
  (is (= :HEAD (:first-open (exits/update-exits with-head :HEAD :not-met))))
  ;; identify_to_map and complete.
  (is (= {:exits [[:IDENTIFY :met] [:MAP :not-started] [:DERIVE :not-started]
                  [:ARGUE :not-started] [:VERIFY :not-started] [:INSTANTIATE :not-started]
                  [:DOCUMENT :not-started]]
          :first-open :MAP}
         (exits/update-exits start :IDENTIFY :met)))
  (is (= :DOCUMENT (exits/first-open before-document)))
  (is (= {:exits [[:IDENTIFY :met] [:MAP :met] [:DERIVE :met] [:ARGUE :met]
                  [:VERIFY :met] [:INSTANTIATE :met] [:DOCUMENT :met]]
          :first-open nil}
         (exits/update-exits before-document :DOCUMENT :met)))
  ;; later_unchanged, later_notMet and earlier_reopened.
  (is (= :IDENTIFY (:first-open (exits/update-exits start :MAP :met))))
  (is (= :IDENTIFY (:first-open (exits/update-exits start :MAP :not-met))))
  (is (= :IDENTIFY (:first-open (exits/update-exits before-document :IDENTIFY :not-met)))))

(deftest local-laws
  ;; LifecycleExitOrder.firstOpen_cons and update_cons. The non-met head
  ;; stays open unless the update closes that very stage.
  (is (nil? (exits/first-open [])))
  (is (= :MAP (exits/first-open [[:IDENTIFY :met] [:MAP :not-met]])))
  (is (= :IDENTIFY (exits/first-open [[:IDENTIFY :not-met] [:MAP :not-started]])))
  (is (= :IDENTIFY (:first-open (exits/update-exits [[:IDENTIFY :not-started] [:MAP :met]]
                                                     :MAP :not-met))))
  (is (= :MAP (:first-open (exits/update-exits [[:IDENTIFY :not-met] [:MAP :not-started]]
                                               :IDENTIFY :met))))
  ;; firstOpen_notMet, firstOpen_met and firstOpen_other. Stages are
  ;; distinct. MAP is first open. DERIVE is outside the met prefix.
  (let [xs [[:IDENTIFY :met] [:MAP :not-started] [:DERIVE :not-met]]]
    (is (= :MAP (:first-open (exits/update-exits xs :MAP :not-met))))
    (is (= :DERIVE (:first-open (exits/update-exits xs :MAP :met))))
    (is (= :MAP (:first-open (exits/update-exits xs :DERIVE :not-met))))
    (is (= :MAP (:first-open (exits/update-exits xs :IDENTIFY :met))))
    (is (= {:exits xs :first-open :MAP} (exits/update-exits xs :HEAD :met)))))

(deftest text-form
  ;; LifecycleExitOrder.Exits and Examples.start. The document syntax
  ;; is the provisional reader convention.
  (doseq [text ["" "## Scope\nNo verdict." "### HEAD\n## A note on HEAD"]]
    (let [result (exits/read-exits text)]
      (is (= :ok (:status result)))
      (is (false? (:with-head? result)))
      (is (= start (:exits result)))))
  (doseq [heading ["## HEAD" "## 0. HEAD — intake" "## 1 HEAD"]]
    (let [result (exits/read-exits heading)]
      (is (true? (:head-heading? result)))
      (is (true? (:with-head? result)))
      (is (= with-head (:exits result)))))
  (let [result (exits/read-exits "  **HEAD exit: Met.**\n**IDENTIFY exit: Not met.** because\n**MAP exit: Not started.**: later")]
    (is (true? (:head-verdict? result)))
    (is (= [[:HEAD :met] [:IDENTIFY :not-met] [:MAP :not-started]
            [:DERIVE :not-started] [:ARGUE :not-started] [:VERIFY :not-started]
            [:INSTANTIATE :not-started] [:DOCUMENT :not-started]]
           (:exits result)))
    (is (= [1 2 3] (mapv :line (:verdict-lines result)))))
  (doseq [suffix ["" " text" ":note" "(note)" "{note}" "[note]" "\ttext"]]
    (is (= [:MAP :met] (get-in (exits/read-exits (str "**MAP exit: Met.**" suffix)) [:exits 1])))))

(deftest diagnostics
  (let [text (str "## 2. MAP\n**IDENTIFY exit: Met.** text\n"
                  "**INSTANTIATE exit: Met (2026-09-29).**\n"
                  "  **VERIFY exit: Met.**more\n## Other\n**ARGUE exit: Not met.**")
        result (exits/read-exits text)]
    (is (= [[:IDENTIFY :met] [:MAP :not-started] [:DERIVE :not-started]
            [:ARGUE :not-met] [:VERIFY :not-started] [:INSTANTIATE :met]
            [:DOCUMENT :not-started]] (:exits result)))
    (is (= [{:line 2 :heading :MAP :stage :IDENTIFY :verdict :met
             :text "**IDENTIFY exit: Met.** text"}
            {:line 3 :heading :MAP :stage :INSTANTIATE :verdict :met
             :text "**INSTANTIATE exit: Met (2026-09-29).**"}] (:misplaced result)))
    (is (= [{:line 4 :text "  **VERIFY exit: Met.**more"}] (:verdict-lines-not-read result)))))

(deftest parenthesis-before-full-stop
  (let [text (str "**IDENTIFY exit: Met (2026-09-29).**\n"
                  "**MAP exit: Not met (waiting).**: later\n"
                  "**DERIVE exit: Not started(next).**\n"
                  "**ARGUE exit: Met(after).** [review]")
        result (exits/read-exits text)]
    (is (= [[:IDENTIFY :met] [:MAP :not-met] [:DERIVE :not-started]
            [:ARGUE :met] [:VERIFY :not-started] [:INSTANTIATE :not-started]
            [:DOCUMENT :not-started]] (:exits result)))
    (is (= [1 2 3 4] (mapv :line (:verdict-lines result))))
    (is (empty? (:verdict-lines-not-read result))))
  (doseq [text ["**MAP exit: Met. (after)**"
                "**MAP exit: Met for this case.**"
                "**MAP exit: Met (one) (two).**"
                "**MAP exit: Met (one (two)).**"
                "**MAP exit: Met (one).**next"]]
    (let [result (exits/read-exits text)]
      (is (= start (:exits result)))
      (is (= [{:line 1 :text text}] (:verdict-lines-not-read result)))))
  (let [result (exits/read-exits "**MAP exit: Met.**\n**MAP exit: Not met (now).**")]
    (is (= :duplicate-exit-verdict (:reason result)))
    (is (= :MAP (:stage result)))
    (is (= [1 2] (:lines result)))))

(deftest duplicate-verdict
  ;; LifecycleExitOrder.order_nodup. A second verdict is a refusal even
  ;; when both agree. Snapshot must return the same named refusal.
  (let [path (Files/createTempFile "exit-order" ".md" (make-array java.nio.file.attribute.FileAttribute 0))]
    (try
      (doseq [last-line ["**MAP exit: Met.**" "**MAP exit: Not met.**"]]
        (let [text (str "## MAP\n**MAP exit: Met.**\ntext\n" last-line)
              result (exits/read-exits text)]
          (spit (.toFile path) text :encoding "UTF-8")
          (is (= {:status :refused :reason :duplicate-exit-verdict :stage :MAP :lines [2 4]}
                 (select-keys result [:status :reason :stage :lines])))
          (is (not (contains? result :exits)))
          (is (= result (enaction/snapshot (.toFile path))))))
      (finally (Files/deleteIfExists path)))))
