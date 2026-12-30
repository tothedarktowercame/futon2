(ns futon2.aif.want-decision-judge-keys-census-test
  "Judge-key reader census labels and shared focus-input checks."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.choice-facts :as choice-facts]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.tripwire :as tripwire]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.test-support.runner-fixture :as fixture]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)

(use-fixtures
 :each
 (fn [f]
   (debugger/detach!)
   (try
     (binding [runner/*wm-status-reporting?* false]
       (with-redefs [tripwire/observe! (fn [& _])
                     runner/refuse-on-runner-source-drift! (fn [] nil)]
         (f)))
     (finally (debugger/detach!)))))

;; ---------------------------------------------------------------------------
;; The list

(def all-clicks #{:one :two :held})
(def ready-clicks #{:one :two})

(def readers
  {;; --- :names-the-want-case
   ;; reads [:selection-certificate …] before its want branch, then refuses
   ;; by name: {:status :refused :reason :prediction-input-unavailable
   ;;           :action-kind :want-cascade} (want_execution_test)
   "futon2.aif.token-outcome/freeze-prediction"
   {:keys #{:selection-certificate} :clicks ready-clicks :mark :names-the-want-case}
   ;; close-core's fallback reads [:controller-decision :selection-law
   ;; :enacted-steps] when the action has none (a want action has none);
   ;; enacted-step-pattern then answers by name: :enacted-step
   ;; {:status :absent :source :want-cascade
   ;;  :reason :want-cascade-asks-every-compiled-step :units …}
   "futon2.aif.full-loop-runner/run-opportunity-core!/close-core!"
   {:keys #{:selection-law} :clicks ready-clicks :mark :names-the-want-case}

   ;; --- :carrier
   ;; select-keys of the retained decision into the record's :decision
   "futon2.aif.full-loop-runner/persist-run-record!"
   {:keys #{:selection-law :selection-certificate} :clicks all-clicks :mark :carrier}
   ;; the trace's persisted decision
   "futon2.aif.trace/strip-decision"
   {:keys #{:selection-law} :clicks ready-clicks :mark :carrier}

   ;; --- :reads-nil
   ;; T2 (d-predecessor-task-authority/context) left the list in part 3f:
   ;; context answers a want decision before reading the judge's keys
   ;; T6 (full-loop-runner/retained-reading-frontiers) left the list in part
   ;; 3f2: a want checkpoint decision is answered before the certificate paths
   ;; T9 (full-loop-runner/terminal-run-ending-classification) left the list
   ;; in part 3e: run-ending-focus-input answers a want decision first
   ;; previous-run/terminal and previous-run/typed-outcome left the list in
   ;; part 3i: both answer a want decision before reading [:selection-certificate
   ;; :q6]; the terminal names why it has no input digest
   })
;; the four apparatus-certificates readers (class-preference-row,
;; consumed-target-classes, precision-row, strategic-focus-row) left the list in
;; part 3d: receipt takes the want rows before any reading of the judge's keys
;; loop-node-exercise/receipt left the list in part 3c: it takes its want
;; branch before reading either key

;; The number of :reads-nil entries. Part 3 ends here, at zero (part 3i): a
;; new reader that finds nil on a want decision is a regression.
(def reads-nil-ceiling 0)

;; ---------------------------------------------------------------------------
;; The census

(def ^:private watched #{:selection-law :selection-certificate})
(def ^:private this-ns "futon2.aif.want-decision-judge-keys-census-test")

(defn- frame-fn
  "The futon function (or wm-* script function, e.g. wm-report-card) a stack
  frame belongs to, or nil. Anonymous-fn and
  reify suffixes are dropped, and the gensym suffix of a named local fn
  (close-core!--45895) is stripped, since it moves with every edit above
  it in its file."
  [^StackTraceElement frame]
  (let [c (.getClassName frame)]
    (when (re-find #"^futon[0-9a-z]*\.|^wm_[a-z_]+\$" c)
      (-> c
          (str/replace #"\$fn__\d+.*|\$reify__\d+.*|\$proxy.*" "")
          (str/replace "$" "/")
          (str/replace "_QMARK_" "?")
          (str/replace "_BANG_" "!")
          (str/replace "_" "-")
          (str/replace #"--\d+" "")))))

(defn- census-frame? [f]
  (or (str/starts-with? f (str this-ns "/recording"))
      (str/starts-with? f (str this-ns "/reader"))
      (str/starts-with? f (str this-ns ".proxy"))))

(defn- reader []
  (->> (.getStackTrace (Throwable.))
       (keep frame-fn)
       (remove census-frame?)
       first))

(defn- recording
  "M wrapped so that every read of a watched key calls (NOTE reader key)."
  [m note]
  (letfn [(seen [k] (when (watched k) (note (reader) k)))
          (wrap [m]
            (proxy [clojure.lang.APersistentMap clojure.lang.IObj] []
              (valAt ([k] (seen k) (get m k)) ([k nf] (seen k) (get m k nf)))
              (entryAt [k] (seen k) (find m k))
              (containsKey [k] (seen k) (contains? m k))
              (assoc [k v] (wrap (assoc m k v)))
              (assocEx [k v] (wrap (assoc m k v)))
              (without [k] (wrap (dissoc m k)))
              (iterator [] (.iterator ^java.lang.Iterable m))
              (count [] (count m))
              (seq [] (seq m))
              (empty [] {})
              (meta [] (meta m))
              (withMeta [md] (wrap (with-meta m md)))))]
    (wrap m)))

(def ^:private focus-input @#'runner/run-ending-focus-input)

(deftest the-shared-focus-input-of-both-classifier-callers
  ;; terminal-run-ending-classification and the cohort-close
  ;; retain-run-ending! call both build the focus part here; no census click
  ;; reaches cohort close
  (let [want {:selection-boundary :outer-selection :action {:id "M-w#a"}}
        receipt {:schema :wm/focus-receipt-v1 :candidates []}
        judge {:selection-certificate {:focus-receipt receipt}}
        seen (atom {})
        note (fn [r k] (swap! seen update r (fnil conj #{}) k))]
    (is (= {:focus-receipt-absence {:status :not-applicable
                                    :reason choice-facts/want-selection-keeps-no-focus-receipt}}
           (focus-input (recording want note))))
    (is (= {} @seen) "a want decision's judge keys are not read")
    (is (= {:focus-receipt receipt} (focus-input judge)))
    (is (= {:focus-receipt nil} (focus-input {})))
    (is (= {:focus-receipt nil} (focus-input nil)))
    (is (contains? (focus-input (merge judge want)) :focus-receipt-absence)
        "a want decision with a stray certificate is still the want case")))

(deftest no-reader-of-nil-is-added
  (let [n (count (filter #(= :reads-nil (:mark %)) (vals readers)))]
    (is (<= n reads-nil-ceiling)
        (str n " :reads-nil readers; the ceiling is " reads-nil-ceiling
             " and may only go down"))
    (is (every? :packet (filter #(= :reads-nil (:mark %)) (vals readers)))
        "every :reads-nil reader names the packet that will change it")
    (is (every? #{:names-the-want-case :carrier :reads-nil} (map :mark (vals readers))))))
