(ns futon2.aif.selected-target-reading-failure-retention-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner :as runner]))

(def reading-record
  {:schema :wm/selected-target-reading-request-v1
   :status :published
   :published true
   :target "M-selected"
   :records [{:target "M-a" :status :attempted}
             {:target "M-b" :status :refused}]
   :pending [{:target "M-c" :reason :awaiting-author}]})

(def retained-r28-observation
  ;; Copied from the retained production record below.  The record is live
  ;; evidence and intentionally untracked, so the regression keeps its exact
  ;; discriminating projection rather than depending on the operator checkout.
  ;; data/wm-runs/tick-run-record-2026-10-26-46f8cac7-1541-4f1f-83f5-aa8f6bac2a2a.edn
  {:selected-target-reading
   {:status :not-applicable
    :reason :selected-target-reading-not-required}
   :reading-frontiers
   {:selection-frontier
    {:status :unavailable :reason :target-policy-field-not-retained}
    :preparation-backlog
    {:status :not-applicable
     :reason :selected-target-reading-not-required}}})

(deftest reading-observer-distinguishes-not-started-from-missing-result
  (let [no-checkpoint {:checkpoints {}}]
    (is (= {:status :not-applicable
            :reason :selected-target-reading-not-required}
           (#'runner/retained-selected-target-reading
            (atom {:status :not-started}) no-checkpoint)))
    (is (= {:status :absent
            :reason :selected-target-reading-started-without-result}
           (#'runner/retained-selected-target-reading
            (atom {:status :started}) no-checkpoint)))
    (is (= {:status :absent
            :reason :selection-checkpoint-without-request}
           (#'runner/retained-selected-target-reading nil no-checkpoint)))))

;; shot 5, S1 part 3f2: retained-reading-frontiers on a want click

(def ^:private families
  [{:target-id "M-a" :status :computed}
   {:target-id "M-b" :status :failed :failures [{:kind :no-current-target-reading}]}])

(def ^:private field {:source-pin {:sha "f"} :families families})

(def ^:private want-decision
  {:action {:id "M-w#p" :target "M-w"} :selection-boundary :outer-selection
   :want-selection/scored-menu {:target "M-w" :policies []}})

(def ^:private not-applicable
  {:status :not-applicable :reason :want-selection-reads-no-target-policy-field})

(defn- checkpoint [arm k decision] {:checkpoints {:selection {arm {k decision}}}})

(defn- frontier [result outer]
  (:selection-frontier (#'runner/retained-reading-frontiers nil result outer)))

(deftest a-want-checkpoint-has-a-not-applicable-selection-frontier
  (doseq [[arm k] [[:judgment :controller-decision] [:judgment :decision] [:sorry :decision]]]
    (is (= not-applicable (frontier (checkpoint arm k want-decision) nil)) (str arm " " k)))
  ;; the outer selection's own field still gives the frontier
  (is (= ["M-a" "M-b"]
         (:eligible-ids (frontier (checkpoint :judgment :controller-decision want-decision)
                                  {:policy {:policy-field field}})))))

(deftest bad-case-a-judge-checkpoint-with-no-field-is-still-not-retained
  (let [judge {:action {:id :C0 :target "M-a"} :selection-law {:kind :x}}]
    (doseq [result [(checkpoint :judgment :decision judge)
                    (checkpoint :sorry :decision (assoc judge :selection-certificate {}))
                    {} {:checkpoints nil}]]
      (is (= {:status :unavailable :reason :target-policy-field-not-retained}
             (frontier result nil))))
    ;; and a judge certificate's field is still read
    (is (= ["M-a" "M-b"]
           (:eligible-ids (frontier (checkpoint :judgment :decision
                                                (assoc judge :selection-certificate
                                                       {:target-policy-field field}))
                                    nil))))))

(deftest bad-case-a-want-checkpoint-with-a-stray-certificate-takes-the-want-branch
  (let [read (atom [])
        stray (proxy [clojure.lang.APersistentMap] []
                (valAt ([k] (swap! read conj k) (get {:target-policy-field field} k))
                       ([k nf] (swap! read conj k) (get {:target-policy-field field} k nf)))
                (entryAt [k] (swap! read conj k) (find {:target-policy-field field} k))
                (containsKey [k] (contains? {:target-policy-field field} k))
                (iterator [] (.iterator ^Iterable (seq {:target-policy-field field})))
                (count [] 1)
                (seq [] (seq {:target-policy-field field}))
                (assoc [k v] (assoc {:target-policy-field field} k v))
                (without [k] {}))]
    (doseq [[arm k] [[:judgment :decision] [:sorry :decision]]]
      (is (= not-applicable
             (frontier (checkpoint arm k (assoc want-decision :selection-certificate stray)) nil))))
    (is (empty? @read))))

(deftest bad-case-a-want-click-with-a-preparation-frontier-keeps-it
  (let [prep {:status :published :field-source-pin {:sha "p"}
              :frontier {:eligible-target-ids ["M-p"] :assessed-target-ids ["M-p"]
                         :reading-absent-ids []}}
        result (assoc-in (checkpoint :judgment :controller-decision want-decision)
                         [:checkpoints :selection :judgment :selected-target-reading-request]
                         prep)]
    (is (= {:field-source-pin {:sha "p"} :eligible-ids ["M-p"] :assessed-ids ["M-p"]
            :reading-absent-ids [] :other-exclusions nil}
           (frontier result nil)))))
