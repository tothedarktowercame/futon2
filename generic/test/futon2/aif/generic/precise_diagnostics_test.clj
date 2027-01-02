(ns futon2.aif.generic.precise-diagnostics-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.generic.posterior :as posterior]
            [futon2.aif.generic.logcert :as logcert]
            [futon2.aif.generic.logcert-reuse :as log-reuse]
            [futon2.aif.generic.precise-diagnostics :as diagnostics]
            [futon2.aif.generic.precise-record :as precise-record]
            [futon2.aif.generic.precise-record-test :as fixtures]
            [futon2.aif.generic.test-source :as source]))

(def ^:private records
  (delay (conj @fixtures/fixture-records
               {:name :tight-arithmetic
                :record (deref (var-get #'fixtures/tight-arithmetic-record))})))

(def ^:private walk-indices
  {:counts-switching [1] :switching [] :switching-nothing []
   :arithmetic [1] :tight-arithmetic [1]})

(def ^:private fixture-fuel
  {:counts-switching 8 :switching 8 :switching-nothing 8
   :arithmetic 20 :tight-arithmetic 20})

(defn- point-enclosure [value]
  (if (nil? value) {:top true} {:lo value :hi value}))

(defn- endpoint-shifts [fuel step a b]
  (let [model {:E {:weights (mapv :value (:E step))}}
        f (mapv (comp point-enclosure :value) (:F step))
        g (mapv point-enclosure (:G step))
        at (fn [beta] (:posterior (posterior/policy-posterior fuel model beta f g)))
        pa (at a)
        pb (at b)]
    (mapv (fn [x y] (max (abs (- (:hi x) (:lo y))) (abs (- (:hi y) (:lo x))))) pa pb)))

(deftest only-walk-steps-have-a-diagnostic
  (doseq [{:keys [name record]} @records]
    (testing (str name)
      (let [rows (diagnostics/pi-shift-bound record)]
        (is (= (count (:step record)) (count rows)))
        (is (= (get walk-indices name) (vec (keep-indexed #(when (map? %2) %1) rows))))
        (is (every? nil? (remove map? rows)))))))

(deftest endpoint-posteriors-fit-the-hand-bound
  (doseq [{:keys [name record]} @records
          :let [rows (diagnostics/pi-shift-bound record)]
          idx (get walk-indices name)]
    (testing (str name " walk " idx)
      (let [step (get-in record [:step idx])
            [a b] (:bracket (precise-record/check-walk step (precise-record/walk-from-step step)))
            shifts (endpoint-shifts (get fixture-fuel name) step a b)
            bound (:value (get rows idx))]
        (is (= (count (:G step)) (count shifts)))
        (doseq [[policy shift] (map-indexed vector shifts)]
          (is (<= shift bound) (pr-str {:policy policy :shift shift :bound bound})))))))

(deftest exact-value-uses-the-walk-lower-endpoint-and-not-the-cache
  (let [record (:record (first @records))
        original (diagnostics/pi-shift-bound record)
        [a b] (get-in record [:step 1 :precision :beta-bracket])
        row (get original 1)
        planted (assoc-in record [:step 1 :precision :beta-bracket] [b b])]
    (is (< a b))
    (is (pos? (:dG row)))
    (is (= (* (:value row) a a) (* 2 (:dG row) (- b a))))
    (is (= original (diagnostics/pi-shift-bound planted)))))

(deftest diagnostics-use-the-plain-exponential
  (let [record (:record (first @records))
        expected (diagnostics/pi-shift-bound record)
        original logcert/exp-taylor
        seen (volatile! [])]
    (log-reuse/with-exp-taylor-cache
     (fn []
       (let [outer @#'log-reuse/*exp-taylor-cache*]
         (with-redefs [logcert/exp-taylor
                       (fn [m k p x]
                         (vswap! seen conj @#'log-reuse/*exp-taylor-cache*)
                         (original m k p x))]
           (with-redefs [log-reuse/exp-taylor
                         (fn [& _] (throw (AssertionError. "producer wrapper used by diagnostics")))]
             (is (= expected (diagnostics/pi-shift-bound record)))))
         (is (seq @seen))
         (is (every? #(identical? outer %) @seen))
         (is (= 1 (count (distinct @seen)))))))))

(deftest diagnostic-must-not-feed-generic-source
  (let [implementation (.getCanonicalFile (io/file (source/source-root) "precise_diagnostics.clj"))]
    (is (.isFile implementation))
    (is (empty? (for [file (source/source-files)
                      :when (and (not= implementation (.getCanonicalFile file))
                                 (re-find #"(?<![\w-])pi-shift-bound(?![\w-])" (slurp file)))]
                  (str file))))))
