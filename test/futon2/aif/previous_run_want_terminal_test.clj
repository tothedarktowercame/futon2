(ns futon2.aif.previous-run-want-terminal-test
  "Shot 5, S1 part 3i: the Q6 terminal and typed outcome of a want decision.
  A want decision (choice-facts/want-decision?) is answered before its
  [:selection-certificate :q6] is read. Its terminal keeps :input-digest nil,
  says why under :input-digest-absence, and has no :q6-refusal; its focus,
  when none is supplied, is not-applicable. Judge terminals are unchanged."
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.previous-run :as previous-run]))

(def ^:private want
  {:action {:kind :want-cascade :id "M-w#p" :target "M-w"}
   :selection-boundary :outer-selection
   :want-selection/scored-menu {:target "M-w" :policies []}})

(def ^:private reading-action
  {:id :C0 :target "M-a" :policy-key [:wm/reading-policy-v1 "k"]})

(def ^:private q6-refused
  (previous-run/seal {:status :refused :kind :repeat-choice-after-refusal
                      :input-digest "d-1"
                      :rearm {:excluded-key [:wm/reading-policy-v1 "k"]}}))

(def ^:private input-digest-absence
  {:status :not-applicable :reason :want-repeat-rule-reads-outer-repeat-inputs})

(defn- terminal [decision & [extra]]
  (previous-run/terminal (merge {:run-id "r1" :started-at "2026-12-01T00:00:00Z"
                                 :decision decision :outcome :changed}
                                extra)))

(defn- predecessor [t]
  (previous-run/seal {:schema previous-run/predecessor-schema :status :present :previous t}))

(defn- decided [t]
  (select-keys (:carrier (previous-run/exclusion (predecessor t) [] {} nil nil))
               [:status :reason]))

(deftest a-want-terminal-names-why-it-has-no-input-digest
  (let [t (terminal want)]
    (println "want terminal ->" (pr-str (dissoc t :sha256 :enactment)))
    (is (previous-run/intact? t))
    (is (nil? (:input-digest t)))
    (is (= input-digest-absence (:input-digest-absence t)))
    (is (= {:status :not-applicable :reason :want-selection-keeps-no-focus-receipt} (:focus t)))
    (is (= :foreign (get-in t [:choice :status])))
    (is (not (contains? t :q6-refusal)))
    ;; a supplied focus is kept as given
    (is (= {:status :present :focus "F"}
           (:focus (terminal want {:focus {:status :present :focus "F"}}))))))

(deftest a-previous-want-run-through-q6-is-as-before
  (let [not-refused (decided (terminal want))
        refused (decided (terminal want {:outcome :refused :downstream {:kind :x}}))]
    (println "previous want run ->" (pr-str {:not-refused not-refused :refused refused}))
    (is (= {:status :not-triggered :reason :previous-outcome-not-refused} not-refused))
    (is (= {:status :not-recomputable :reason :previous-choice-foreign} refused))))

(deftest bad-case-a-tampered-judge-q6-gives-no-digest-and-no-want-key
  (let [t (terminal {:action reading-action
                     :selection-certificate {:q6 (assoc q6-refused :input-digest "changed")}})]
    (println "tampered judge q6 ->" (pr-str (select-keys t [:input-digest :input-digest-absence :focus])))
    (is (nil? (:input-digest t)))
    (is (not (contains? t :input-digest-absence)))
    (is (not (contains? t :q6-refusal)))
    (is (= {:status :absent :reason :focus-not-retained} (:focus t))))
  (testing "an intact judge q6 refusal is still written"
    (let [d {:action reading-action :selection-certificate {:q6 q6-refused}}
          t (terminal d)]
      (is (= "d-1" (:input-digest t)))
      (is (= {:input-digest "d-1" :excluded-key [:wm/reading-policy-v1 "k"]} (:q6-refusal t)))
      (is (= :repeat-choice-after-refusal
             (get-in (previous-run/typed-outcome :changed nil d) [:kind]))))))

(deftest bad-case-a-want-decision-with-a-stray-refused-q6-takes-the-want-branch
  (let [d (assoc want :selection-certificate {:q6 q6-refused})
        t (terminal d)
        outcome (previous-run/typed-outcome :changed nil d)]
    (println "want with stray q6 ->" (pr-str (select-keys t [:input-digest :input-digest-absence :outcome])))
    (is (nil? (:input-digest t)))
    (is (= input-digest-absence (:input-digest-absence t)))
    (is (not (contains? t :q6-refusal)))
    (is (= {:status :present :outcome :changed :raw :changed} outcome))
    (is (not= :repeat-choice-after-refusal (:kind (:outcome t))))))

(deftest bad-case-a-changed-sibling-key-breaks-the-want-terminal-seal
  (let [t (terminal want)]
    (is (previous-run/intact? t))
    (is (not (previous-run/intact? (assoc-in t [:input-digest-absence :reason] :other))))
    (is (not (previous-run/intact? (dissoc t :input-digest-absence))))))
