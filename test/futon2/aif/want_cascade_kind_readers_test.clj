(ns futon2.aif.want-cascade-kind-readers-test
  "Shot 3 (box S2, 2026-12-08): every reader of a want action's :kind that a
  want click reaches is a known one. The want action built by
  want-execution/build-entry is wrapped in a map that records the function
  reading :kind; two real want clicks from full-loop-runner-test run; the
  test fails if a function not listed below read it. Each function listed
  either branches on :want-cascade by name or copies :kind into an identity
  (select-keys). A new reader fails this test until it is looked at and
  listed, which is how a reader that would fall through to a default for a
  want action gets noticed."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner-test]
            [futon2.aif.want-execution]))

(def known-readers
  {;; branch on :want-cascade by name
   "futon2.aif.full-loop-runner/cascade-over-mission?" :named-branch
   "futon2.aif.token-outcome/freeze-prediction" :named-branch
   "futon2.aif.cascade-revision/revise-from-blocker" :named-branch
   "futon2.aif.cascade-habit-reinforcement/selection-event" :named-branch
   "futon2.aif.cascade-habit-store/policy-view" :named-branch
   "futon2.aif.full-loop-runner/construct-selected-action" :named-branch
   ;; on-prod-history checkpoint and cascade execution run for a want
   ;; cascade, named by kind (shot 4, box S3; was a test of the precedence
   ;; map's shape)
   "futon2.aif.full-loop-runner/run-opportunity-core!" :named-branch
   ;; a want cascade has no enacted step: a named absence, not the chain
   ;; head of a vector (shot 4, box S3, 2b)
   "futon2.aif.full-loop-runner/enacted-step-pattern" :named-branch
   ;; copy :kind into an identity; no branch
   "futon2.aif.cascade-revision/candidate-identity" :identity
   "futon2.aif.d-predecessor-task-authority/capture" :identity
   ;; copies the action's :kind into the run record's :chosen, for the
   ;; terminal receipt's action-kind row (shot 5, S1 part 2b); no branch
   "futon2.aif.full-loop-runner/chosen-summary" :identity
   ;; a guard against one other kind (:algorithm refuses, every other kind
   ;; proceeds); a :want-cascade branch would restate the default
   "futon2.aif.d-predecessor-task-authority/context" :guard-for-another-kind})

(defn- frame-fn
  "The futon function a stack frame belongs to, or nil."
  [^StackTraceElement frame]
  (let [c (.getClassName frame)]
    (when (re-find #"^futon[0-9a-z]*\." c)
      (-> c
          (str/replace #"\$fn__\d+.*|\$reify__\d+.*|\$proxy.*" "")
          (str/replace "$" "/")
          (str/replace "_QMARK_" "?")
          (str/replace "_BANG_" "!")
          (str/replace "_" "-")))))

(defn- reader []
  ;; the first futon frame that is neither this namespace nor clojure's
  ;; multimethod dispatch (which appears as the defmulti's name)
  (->> (.getStackTrace (Throwable.))
       (keep frame-fn)
       (remove #(str/starts-with? % "futon2.aif.want-cascade-kind-readers-test"))
       first))

(defn- recording [m reads]
  (letfn [(note [k] (when (= :kind k) (swap! reads conj (reader))))
          (wrap [m]
            (proxy [clojure.lang.APersistentMap clojure.lang.IObj] []
              (valAt ([k] (note k) (get m k)) ([k nf] (note k) (get m k nf)))
              (entryAt [k] (note k) (find m k))
              (containsKey [k] (note k) (contains? m k))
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

(def clicks
  ;; two want clicks: one through construction, close and the run record;
  ;; one through review, the revision round and re-review
  [#'futon2.aif.full-loop-runner-test/cascade-selection-carries-mission-through-readers
   #'futon2.aif.full-loop-runner-test/rejected-review-is-revised-and-approved-once])

(deftest every-reader-of-a-want-actions-kind-is-known
  (let [reads (atom [])
        build @#'futon2.aif.want-execution/build-entry]
    (with-redefs [futon2.aif.want-execution/build-entry
                  (fn [& args]
                    (let [r (apply build args)]
                      (cond-> r
                        (get-in r [:entry :action])
                        (update-in [:entry :action] recording reads))))]
      (clojure.test/test-vars clicks))
    (let [seen (set (remove #(str/starts-with? % "futon2.aif.full-loop-runner-test") @reads))]
      (is (seq seen) "the clicks reached the wrapped want action")
      (is (= #{} (set (remove known-readers seen)))
          (str "readers of a want action's :kind not yet looked at: "
               (pr-str (sort (remove known-readers seen)))))
      (is (= #{"futon2.aif.full-loop-runner/cascade-over-mission?"
               "futon2.aif.token-outcome/freeze-prediction"
               "futon2.aif.cascade-revision/revise-from-blocker"
               "futon2.aif.cascade-habit-reinforcement/selection-event"
               "futon2.aif.full-loop-runner/run-opportunity-core!"
               "futon2.aif.full-loop-runner/enacted-step-pattern"}
             (set (filter #(= :named-branch (known-readers %)) seen)))
          "the named branches these clicks reach"))))
