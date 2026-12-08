(ns futon2.aif.want-cascade-precedence-readers-test
  "Shot 4 (box S3, 2026-12-08): no function iterates a want action's
  precedence map unless it is listed below. The co-apply map built by
  want-execution/build-entry is wrapped in a map that records the function
  calling seq (or iterating) on it; the two real want clicks of
  want-cascade-kind-readers-test run; the test fails if a function not
  listed iterated it. A function that iterates the map as if it were the
  legacy vector of patterns reads either nothing or the map entry
  [:co-apply {...}] as one pattern, so a new one fails here until it reads
  through learning-trial/patterns-of or is listed. The list is the record of
  what still iterates the map, and why."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner-test]
            [futon2.aif.want-cascade-kind-readers-test :as kind-readers]
            [futon2.aif.want-execution]))

(def known-iterators
  {;; learning-trial/patterns-of's own validation (token-outcome/co-apply-input
   ;; reads (keys precedence)): the one reader of the patterns
   "futon2.aif.token-outcome/co-apply-input" :patterns-of
   ;; whole-value walks: print, hash, compare or tree-seq the value; correct
   ;; for any shape
   "futon2.aif.action-identity/canonical" :whole-value
   "futon2.aif.full-loop-runner/sha256" :whole-value
   "futon2.aif.interpretation-evidence/stable" :whole-value
   "futon2.aif.full-loop-cohort/printed-edn" :whole-value
   "futon2.aif.full-loop-cohort/assert-bounded-print!" :whole-value
   "futon2.aif.run-record-io/write-run-record-stream!" :whole-value
   "futon2.aif.route-attestation/retain!" :whole-value
   "futon2.aif.morning-brief/write-new!" :whole-value
   "futon2.aif.lane-futility/append-indexed-trace!" :whole-value
   "futon2.aif.repair-obligation/within-finding-node-budget?" :whole-value
   "futon2.aif.repair-obligation/bounded-finding-entry" :whole-value
   "futon2.aif.repair-discharge/finalize-run!" :whole-value
   "futon2.aif.run-ending-classification/classify*" :whole-value
   "futon2.aif.full-loop-runner/run-opportunity-core!" :whole-value
   "futon2.aif.full-loop-runner/retain-token-outcome!" :whole-value
   "futon2.aif.full-loop-runner/retain-kernel-example!" :whole-value
   "futon2.aif.full-loop-runner/retain-run-ending!" :whole-value
   "futon2.aif.full-loop-runner/storable-grounding-value" :whole-value
   "futon2.aif.wm.on-prod-history/checkpoint!" :whole-value
   ;; still reads the map as a vector; its result decides :declared-tokens
   ;; at the close and so conjunct (b) of the acceptance check (shot 4, 2b)
   "futon2.aif.full-loop-runner/enacted-step-pattern" :shot-2b})

(defn- frame-fn
  "The futon function a stack frame belongs to, or nil."
  [^StackTraceElement frame]
  (let [c (.getClassName frame)]
    (when (re-find #"^futon[0-9a-z]*\." c)
      (-> c
          (str/replace #"\$fn__\d+.*|\$reify__\d+.*|\$proxy.*" "")
          (str/replace #"\$[a-z_]+__\d+.*" "")
          (str/replace "$" "/")
          (str/replace "_QMARK_" "?")
          (str/replace "_BANG_" "!")
          (str/replace "_STAR_" "*")
          (str/replace "_" "-")))))

(defn- reader []
  (->> (.getStackTrace (Throwable.))
       (keep frame-fn)
       (remove #(str/starts-with? % "futon2.aif.want-cascade-precedence-readers-test"))
       first))

(defn- recording [m reads]
  (letfn [(note [] (swap! reads conj (reader)))
          (wrap [m]
            (proxy [clojure.lang.APersistentMap clojure.lang.IObj] []
              (valAt ([k] (get m k)) ([k nf] (get m k nf)))
              (entryAt [k] (find m k))
              (containsKey [k] (contains? m k))
              (assoc [k v] (wrap (assoc m k v)))
              (assocEx [k v] (wrap (assoc m k v)))
              (without [k] (wrap (dissoc m k)))
              (iterator [] (note) (.iterator ^java.lang.Iterable m))
              (count [] (count m))
              (seq [] (note) (seq m))
              (empty [] {})
              (meta [] (meta m))
              (withMeta [md] (wrap (with-meta m md)))))]
    (wrap m)))

(deftest every-iterator-of-a-want-actions-precedence-is-known
  (let [reads (atom [])
        build @#'futon2.aif.want-execution/build-entry]
    (with-redefs [futon2.aif.want-execution/build-entry
                  (fn [& args]
                    (let [r (apply build args)]
                      (cond-> r
                        (map? (get-in r [:entry :action :precedence]))
                        (update-in [:entry :action :precedence] recording reads))))]
      (clojure.test/test-vars kind-readers/clicks))
    (let [seen (set (remove #(or (nil? %) (str/starts-with? % "futon2.aif.full-loop-runner-test"))
                            @reads))]
      (is (seq seen) "the clicks iterated the wrapped precedence")
      (is (= #{} (set (remove known-iterators seen)))
          (str "functions iterating a want action's precedence map, not yet looked at: "
               (pr-str (sort (remove known-iterators seen))))))))
