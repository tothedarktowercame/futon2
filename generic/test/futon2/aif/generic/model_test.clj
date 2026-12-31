(ns futon2.aif.generic.model-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.test-source :as source]))

(deftest preference-at-requires-vector-rows
  (let [model {:preference-extension :repeat-last}]
    (is (thrown-with-msg? AssertionError #"every\? vector\?" (model/preference-at (assoc model :C [7]) 0)))
    (doseq [c [3 "abc"]]
      (is (thrown-with-msg? AssertionError #"vector\? \(:C model\)" (model/preference-at (assoc model :C c) 0))))
    (is (= [0 1] (model/preference-at (assoc model :C [[1 0] [0 1]]) 3)))
    (is (nil? (model/preference-at (assoc model :C []) 0)))))

(def valid-model
  {:states [:cold :warm]
   :observations [:dark :light]
   :actions [:wait :switch]
   :A [[4/5 1/5] [1/10 9/10]]
   :B [[[9/10 1/10] [1/5 4/5]]
       [[1/10 9/10] [4/5 1/5]]]
   :D [1/2 1/2]
   :C [[1/2 1/2] [2/5 3/5] [1/5 4/5]]
   :preference-extension :repeat-last
   :E {:policies [[0 0] [0 1] [1 0] [1 1]]
       :weights [1 1 1 1]}
   :beta-prior 1
   :horizon 2})

(deftest make-model-validates-the-generic-value
  (let [result (model/make-model valid-model)]
    (is (= :ok (:status result)))
    (is (= {:states 2 :observations 2 :actions 2 :policies 4}
           (:sizes result)))
    (is (= [[0 0] [0 0]] (:novelty result)))))

(deftest double-entry-is-refused
  (let [result (model/make-model (assoc-in valid-model [:A 0 0] 0.8))]
    (is (= :refused (:status result)))
    (is (= :inexact-number (:reason result)))
    (is (= :A (get-in result [:detail :field])))
    (is (= [0 0] (get-in result [:detail :index])))))

(deftest bigdecimal-entries-are-refused
  ;; rational? is true of BigDecimal; the core admits integers and ratios only.
  (let [row (model/make-model (assoc valid-model :D [0.75M 0.25M]))
        beta (model/make-model (assoc valid-model :beta-prior 1.5M))]
    (is (= [:inexact-number :D] [(:reason row) (get-in row [:detail :field])]))
    (is (= :inexact-number (:reason beta)))))

(deftest preference-extension-is-total-and-explicit
  (let [admitted (model/make-model valid-model)]
    (is (= [1/2 1/2] (model/preference-at admitted 0)))
    (is (= [1/5 4/5] (model/preference-at admitted 2)))
    (is (= [1/5 4/5] (model/preference-at admitted 200))))
  (is (= :invalid-c
         (:reason (model/make-model (dissoc valid-model :preference-extension)))))
  (is (= :invalid-c
         (:reason (model/make-model (update valid-model :C pop))))))

(deftest canonical-policy-order-binds-the-habit
  (is (= [[0 0] [0 1] [1 0] [1 1]]
         (model/enumerate-policies [:left :right] 2)))
  (is (= :invalid-e
         (:reason (model/make-model
                   (update-in valid-model [:E :policies] #(vec (reverse %)))))))
  (is (= :invalid-e
         (:reason (model/make-model
                   (assoc-in valid-model [:E :policies]
                             [[0 0] [0 0] [1 0] [1 1]]))))))

(deftest almost-one-is-not-one
  (let [short-by-one-trillionth (- 1 1/1000000000000)
        result (model/make-model
                (assoc-in valid-model [:A 0] [1/2 (- short-by-one-trillionth 1/2)]))]
    (is (= :invalid-a (:reason result)))))

(deftest make-model-refuses-each-invalid-part
  (doseq [[label input reason]
          [[:support (assoc valid-model :states []) :invalid-support]
           [:a (assoc valid-model :A [[7/10 1/5] [1/10 9/10]]) :invalid-a]
           [:b (assoc-in valid-model [:B 0 0] [7/10 1/10]) :invalid-b]
           [:d (assoc valid-model :D [1/2 -1/2]) :invalid-d]
           [:c (assoc-in valid-model [:C 1] [1/5 1/5]) :invalid-c]
           [:e-negative (assoc-in valid-model [:E :weights] [1 -1 1 1]) :invalid-e]
           [:e-zero (assoc-in valid-model [:E :weights] [0 0 0 0]) :invalid-e]
           [:horizon (assoc valid-model :horizon 0) :invalid-horizon]
           [:beta (assoc valid-model :beta-prior 0) :invalid-beta-prior]
           [:novelty (assoc valid-model :novelty [[0 -1/10] [0 0]])
            :invalid-novelty]
           [:not-a-map [] :invalid-model]]]
    (testing (name label)
      (let [result (model/make-model input)]
        (is (= :refused (:status result)))
        (is (= reason (:reason result)))))))

(deftest received-values-round-trip
  (doseq [x [(model/received :said 1)
             (model/received :could-not-say)
             (model/received :nothing)]]
    (is (model/received? x)))
  (is (= :invalid-received (:reason (model/received :said))))
  (is (= :invalid-received (:reason (model/received :said :label))))
  (is (not (model/received? {:kind :nothing :value :invented}))))

(deftest soft-likelihood-shape
  (let [received (model/received :soft (source/point-receipt [1 1/10 0] 2))]
    (is (= {:kind :soft :K [[1] [1/10] [0]] :xi [1] :likelihood [1 1/10 0] :l [0 0]} received))
    (is (model/received? received))
    (is (nil? (model/soft-error received 3)))
    (is (= :length (:detail (model/soft-error received 2)))))
  (doseq [[value detail] [[nil :not-vector] ['(1 0) :not-vector] [[] :length]
                          [[nil 1] :missing-entry] [[1 0.5] :inexact-entry]
                          [[1 -1/2] :negative-entry]]]
    (is (= {:status :refused :reason :invalid-soft-likelihood :detail detail}
           (model/received :soft {:likelihood value :K [] :xi [1] :l [0]})))
    (is (not (model/received? {:kind :soft :likelihood value}))))
  (is (= :invalid-soft-likelihood (:reason (model/received :soft [1]))))
  (is (not (model/received? {:kind :soft :likelihood [1]})))
  (is (not (model/received? {:kind :soft})))
  (is (not (model/received? {:kind :soft :likelihood [1] :value 0}))))

(defn- namespace-dependencies [sym]
  (set (map ns-name (vals (ns-aliases (the-ns sym))))))

(defn- forbidden-namespace? [sym]
  (let [s (str sym)]
    (or (and (.startsWith s "futon2.aif.")
             (not (.startsWith s "futon2.aif.generic.")))
        (.startsWith s "futon3c.")
        (.startsWith s "agency.")
        (.contains s ".http"))))

(defn- forbidden-requires [root]
  (loop [pending [root] seen #{} bad #{}]
    (if-let [sym (peek pending)]
      (if (seen sym)
        (recur (pop pending) seen bad)
        (let [deps (namespace-dependencies sym)]
          (recur (into (pop pending) (remove seen deps))
                 (conj seen sym)
                 (into bad (filter forbidden-namespace? deps)))))
      bad)))

(deftest generic-tree-has-no-upward-requires
  (is (empty? (forbidden-requires 'futon2.aif.generic.model)))
  (testing "the guard catches a constructed namespace violation"
    (let [suffix (gensym)
          temp-sym (symbol (str "futon2.aif.generic.temp-" suffix))
          forbidden-sym (symbol (str "futon2.aif.test-adapter-" suffix))
          temp-ns (create-ns temp-sym)]
      (try
        ;; A test-only stand-in above the generic boundary; no adapter code is needed.
        (create-ns forbidden-sym)
        (binding [*ns* temp-ns]
          (alias 'forbidden forbidden-sym))
        (is (= #{forbidden-sym} (forbidden-requires temp-sym)))
        (finally
          (remove-ns temp-sym)
          (remove-ns forbidden-sym))))))

(def forbidden-loader-pattern
  ;; Any use of a loader symbol, called or passed as a value, bare or
  ;; qualified with clojure.core/, or through a var quote. `:require` in the
  ;; ns form is a keyword and is excluded by the lookbehind.
  #"(?<![\w\-:.*/>!?])(?:#')?(?:clojure\.core/)?(requiring-resolve|resolve|require|load|load-file|load-string|load-reader)(?![\w\-*?!>])")

(defn- dynamic-loader-violations [file]
  (mapv second (re-seq forbidden-loader-pattern (slurp file))))

(deftest generic-sources-have-no-hidden-load-edges
  (let [sources (source/source-files)]
    (is (seq sources))
    (is (empty? (mapcat dynamic-loader-violations sources))))
  (testing "every forbidden lazy/dynamic loading form is caught"
    (doseq [form ["(requiring-resolve 'x/y)"
                  "(resolve 'x/y)"
                  "(require 'x.y)"
                  "(load \"x/y\")"
                  "(load-file \"x.clj\")"
                  "(clojure.core/requiring-resolve 'x/y)"
                  "(#'clojure.core/require 'x.y)"
                  "(apply require ['x.y])"
                  "(load-string \"(require 'x.y)\")"]]
      (let [file (java.io.File/createTempFile "generic-hidden-edge-" ".clj")]
        (try
          (spit file (str "(ns sample)\n(defn hidden [] " form ")\n"))
          (is (seq (dynamic-loader-violations file)) form)
          (finally
            (.delete file)))))))

(def inexact-core-pattern
  #"\bdouble\b|\bfloat\b|\bbigdec\b|BigDecimal|Double/|Float/|Math/|\brationalize\b|(?<![A-Za-z0-9_])\d+\.\d+|(?<![A-Za-z0-9_])\d+[eE][-+]?\d+|(?<![A-Za-z0-9_/])\d+M\b")

(defn- inexact-core-forms [file]
  (re-seq inexact-core-pattern (slurp file)))

(defn- shell-source? [file]
  (str/includes? (.getPath file) (str java.io.File/separator "generic"
                                       java.io.File/separator "shell"
                                       java.io.File/separator)))

(deftest generic-core-has-no-floating-point-escape
  (let [sources (remove shell-source? (source/source-files))]
    (is (seq sources))
    (is (empty? (mapcat inexact-core-forms sources))))
  (doseq [form ["(double 1)" "Math/log" "(rationalize x)" "0.25"
                "(float 1)" "(bigdec 1)" "Double/MAX_VALUE" "1e-9" "3M"]]
    (let [file (java.io.File/createTempFile "generic-inexact-" ".clj")]
      (try
        (spit file form)
        (is (seq (inexact-core-forms file)) form)
        (finally (.delete file))))))

(def shell-require-pattern #"futon2\.aif\.generic\.shell\.")

(defn- shell-require-violations [file]
  (re-seq shell-require-pattern (slurp file)))

(deftest core-must-not-require-shell
  (let [core-sources (remove shell-source? (source/source-files))]
    (is (seq core-sources))
    (is (empty? (mapcat shell-require-violations core-sources))))
  (let [file (java.io.File/createTempFile "generic-core-shell-edge-" ".clj")]
    (try
      (spit file "(ns planted (:require [futon2.aif.generic.shell.convert]))")
      (is (seq (shell-require-violations file)))
      (finally (.delete file)))))

(def forbidden-obsolete-provenance "declared-reduction")

(defn- obsolete-provenance-violations [file]
  (when (str/includes? (slurp file) forbidden-obsolete-provenance)
    [(.getPath file)]))

(deftest generic-source-has-no-obsolete-declared-reduction-provenance
  (let [sources (source/source-files)]
    (is (empty? (mapcat obsolete-provenance-violations sources))))
  (let [file (java.io.File/createTempFile "generic-obsolete-provenance-" ".clj")]
    (try
      (spit file forbidden-obsolete-provenance)
      (is (= [(.getPath file)] (obsolete-provenance-violations file)))
      (finally (.delete file)))))

(deftest explicitly-short-habit
  (let [e {:policies [[1 0] [0 0]] :weights [3/4 1] :left-out 2}
        admit #(model/make-model (assoc valid-model :E %))]
    (with-redefs [model/enumerate-policies (fn [& _] (throw (ex-info "Full enumeration" {})))]
      (is (= (:policies e) (:policy-order (admit e))))
      (is (= 2 (get-in (admit e) [:sizes :policies])))
      (is (= :ok (:status (model/make-model
                           (assoc valid-model :horizon 100
                                  :C (vec (repeat 101 [1/2 1/2]))
                                  :E {:policies [(vec (repeat 100 0))] :weights [1]
                                      :left-out (dec (.pow (biginteger 2) 100))}))))))
    (doseq [bad [(assoc e :policies [] :weights [] :left-out 4)
                 (assoc e :policies [[0 0] [0 0]])
                 (assoc e :policies [[0] [1 0]])
                 (assoc e :policies [[0 1 0] [1 0]])
                 (assoc e :policies [[0 -1] [1 0]])
                 (assoc e :policies [[0 2] [1 0]])
                 (assoc e :policies [[0 1/2] [1 0]])
                 (assoc e :weights [1])
                 (assoc e :weights [1 2 3])
                 (assoc e :weights [1 0])
                 (assoc e :weights [-1 1])
                 (assoc e :weights [1 0.5])
                 (assoc e :weights [1 nil])
                 (assoc e :left-out 1)
                 (assoc e :left-out 2.0)
                 (assoc e :left-out nil)
                 (dissoc e :left-out)]]
      (is (= :invalid-e (:reason (admit bad))) (pr-str bad)))
    (is (= (get-in valid-model [:E :policies]) (:policy-order (admit (:E valid-model)))))
    (is (= :ok (:status (admit (assoc (:E valid-model) :weights [0 1 1 0])))))))
