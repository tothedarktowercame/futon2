(ns futon2.aif.generic.model-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.model :as model]))

(def valid-model
  {:states [:cold :warm]
   :observations [:dark :light]
   :actions [:wait :switch]
   :A [[0.8 0.2] [0.1 0.9]]
   :B [[[0.9 0.1] [0.2 0.8]]
       [[0.1 0.9] [0.8 0.2]]]
   :D [0.5 0.5]
   :C [[0.5 0.5] [0.4 0.6] [0.2 0.8]]
   :E [1.0 1.0 1.0 1.0]
   :beta-prior 1.0
   :horizon 2})

(deftest make-model-validates-the-generic-value
  (let [result (model/make-model valid-model)]
    (is (= :ok (:status result)))
    (is (= {:states 2 :observations 2 :actions 2 :policies 4}
           (:sizes result)))
    (is (= [[0.0 0.0] [0.0 0.0]] (:novelty result)))))

(deftest make-model-refuses-each-invalid-part
  (doseq [[label input reason]
          [[:support (assoc valid-model :states []) :invalid-support]
           [:a (assoc valid-model :A [[0.7 0.2] [0.1 0.9]]) :invalid-a]
           [:b (assoc-in valid-model [:B 0 0] [0.7 0.1]) :invalid-b]
           [:d (assoc valid-model :D [0.5 -0.5]) :invalid-d]
           [:c (assoc-in valid-model [:C 1] [0.2 0.2]) :invalid-c]
           [:e-negative (assoc valid-model :E [1.0 -1.0]) :invalid-e]
           [:e-zero (assoc valid-model :E [0.0 0.0]) :invalid-e]
           [:horizon (assoc valid-model :horizon 0) :invalid-horizon]
           [:beta (assoc valid-model :beta-prior 0) :invalid-beta-prior]
           [:novelty (assoc valid-model :novelty [[0.0 -0.1] [0.0 0.0]])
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
  (is (not (model/received? {:kind :nothing :value :invented}))))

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
    (require 'futon2.aif.adapter)
    (let [temp-sym (symbol (str "futon2.aif.generic.temp-" (gensym)))
          temp-ns (create-ns temp-sym)]
      (try
        (binding [*ns* temp-ns]
          (alias 'forbidden 'futon2.aif.adapter))
        (is (= #{'futon2.aif.adapter} (forbidden-requires temp-sym)))
        (finally
          (remove-ns temp-sym))))))
