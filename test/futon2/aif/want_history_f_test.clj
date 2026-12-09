(ns futon2.aif.want-history-f-test
  "R8 piece 5c: the summed F over every want verdict, off the click. Each
  case writes its run records and click-test files to a temp directory and
  runs the real census, the main's readers, want-step-record/steps,
  want-reader-rates/rates and want-prefix-f/prefix-f over them."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.want-history-f :as history-f]
            [futon2.aif.want-history-f-main :as main]
            [futon2.aif.want-reader-rates :as rates]
            [futon2.aif.want-selection-census :as census])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(defn- temp-dir [prefix]
  (str (Files/createTempDirectory prefix (make-array FileAttribute 0))))

(defn- action [target row patterns]
  {:target target
   :cascade-id (str target "#c-1")
   :nodes (mapv (fn [p] {:row-id row :pattern p}) patterns)
   :arrangement {:nodes (vec (map-indexed (fn [i p] {:occurrence-id (str "o" i) :pattern p}) patterns))
                 :precedence (mapv #(str "o" %) (range (count patterns)))
                 :edges []}})

;; key A: one click r1 over p/a and p/b; key B: one click r2 over p/c
(def act-a (action "M-x" "M-x#r1" ["p/a" "p/b"]))
(def act-b (action "M-y" "M-y#r1" ["p/c"]))

(def clicks
  {"r1" {:action act-a
         :counts {"p/a" {:stood 2 :refuted 1} "p/b" {:stood 0 :refuted 3}}
         :kept [{:row-id "M-x#r1" :pattern "p/a" :outcome "stood"}
                {:row-id "M-x#r1" :pattern "p/b" :outcome "refuted"}]}
   "r2" {:action act-b
         :counts {"p/c" {:stood 1 :refuted 1}}
         :kept [{:row-id "M-y#r1" :pattern "p/c" :outcome "stood"}]}})

(defn- run-record [run-id {:keys [action counts]}]
  {:run/id run-id
   :want-selection {:validated? true
                    :after-selection {:entry {:action action}}
                    :scored-from {:test-history-source {:status :present}
                                  :counts counts}}})

(defn- click-test [run-id {:keys [kept]}]
  {:schema :wm/click-test-v1 :run-id run-id :state :answered
   :record {:kept kept :dropped [] :reader-seat "猴-1" :job-id (str "invoke-" run-id)}})

(defn- fixture
  "Run records and click-test files for CLICKS in two temp dirs; the run ids
  in WITHOUT-TEST get no click-test file. EXTRA-FILES {name text} are put in
  the run directory as they are."
  [clicks & {:keys [without-test extra-files]}]
  (let [runs (temp-dir "history-f-runs-") tests (temp-dir "history-f-tests-")]
    (doseq [[run-id c] clicks]
      (spit (io/file runs (str "tick-run-record-" run-id ".edn")) (pr-str (run-record run-id c)))
      (when-not (contains? (set without-test) run-id)
        (spit (io/file tests (str run-id ".edn")) (pr-str (click-test run-id c)))))
    (doseq [[n text] extra-files] (spit (io/file runs n) text))
    {:runs runs :tests tests}))

(defn- history [{:keys [runs tests]} rates-result]
  (let [c (census/census runs)
        {:keys [read-record read-click-test]} (main/readers runs tests)]
    (history-f/history-f c read-record read-click-test rates-result)))

(defn- pair [i verdict reference]
  {:run-id (str "p" i) :row-id "M-z#r1" :pattern "p/z"
   :verdict verdict :reference reference :reference-source "fixture-blind-reader"})

(def measured-pairs
  ;; reference stood: 5 pairs, 1 refuted by the reader -> fn = 1/5
  ;; reference refuted: 5 pairs, 2 stood by the reader -> fp = 2/5
  (vec (concat (map #(pair % (if (zero? %) :refuted :stood) :stood) (range 5))
               (map #(pair (+ 5 %) (if (< % 2) :stood :refuted) :refuted) (range 5)))))

(deftest a-two-keys-every-step-observed-measured-rates-f-is-the-hand-sum
  (let [r (rates/rates measured-pairs)
        out (history (fixture clicks) r)
        ;; θ = (stood+1)/(stood+refuted+2): p/a 3/5, p/b 1/5, p/c 1/2
        ;; stood:   (1-fn)θ + fp(1-θ); refuted: fn θ + (1-fp)(1-θ)
        ;; p/a stood   (4/5)(3/5) + (2/5)(2/5) = 16/25
        ;; p/b refuted (1/5)(1/5) + (3/5)(4/5) = 13/25
        ;; p/c stood   (4/5)(1/2) + (2/5)(1/2) = 3/5
        chances [16/25 13/25 3/5]
        expected (reduce + (map #(- (Math/log (double %))) chances))]
    (println "5c (a):" (pr-str (dissoc out :per-step)))
    (is (not (contains? out :reason)) "a supplied F has no reason key")
    (is (= {:status :measured :false-neg 1/5 :false-pos 2/5}
           (select-keys r [:status :false-neg :false-pos])))
    (is (= :supplied (:status out)))
    (is (= 2 (:keys out)))
    (is (= 2 (:clicks out)))
    (is (= 3 (:steps out)))
    (is (= 0 (:without-observation out)))
    (is (= (sort chances) (sort (map :chance (:per-step out)))) "exact chances")
    (is (< (Math/abs (- expected (:F out))) 1e-12) (pr-str [expected (:F out)]))
    (is (< (Math/abs (- (- (Math/log (/ 624.0 3125.0))) (:F out))) 1e-12)
        "-log of the product 624/3125")
    (is (= :measured (:rates-status out)))
    (is (string? (:census-digest out)))))

(deftest b-the-same-with-no-pairs-is-not-supplied-rates-unmeasured
  (let [out (history (fixture clicks) (rates/rates (main/read-pairs nil)))]
    (is (= {:status :not-supplied :reason :reader-rates-unmeasured :rates-reason :no-pairs
            :rates-status :unmeasured :keys 2 :clicks 2 :steps 3 :without-observation 0}
           (select-keys out [:status :reason :rates-reason :rates-status :keys :clicks :steps
                             :without-observation])))
    (is (not (contains? out :F)))))

(deftest c-one-step-without-observation-is-not-computed-and-counted
  (let [out (history (fixture clicks :without-test ["r2"]) (rates/rates measured-pairs))]
    (is (= {:status :not-supplied :reason :steps-incomplete :keys 2 :clicks 2 :steps 2
            :without-observation 1 :whys {:no-click-test-file 1}}
           (select-keys out [:status :reason :keys :clicks :steps :without-observation :whys])))
    (is (not (contains? out :F)))))

(deftest d-an-incomplete-census-is-census-incomplete
  (let [out (history (fixture clicks :extra-files {"tick-run-record-broken.edn" "{:run/id"})
                     (rates/rates measured-pairs))]
    (is (= {:status :not-supplied :reason :census-incomplete :census-status :incomplete}
           (select-keys out [:status :reason :census-status])))
    (is (not (contains? out :F)))))

(deftest e-a-census-with-no-selections-is-no-history
  (let [out (history (fixture {} :extra-files {"tick-run-record-x.edn"
                                               (pr-str {:run/id "x" :want-selection nil})})
                     (rates/rates measured-pairs))]
    (is (= {:status :not-applicable :reason :no-history :keys 0 :clicks 0 :steps 0
            :without-observation 0}
           (select-keys out [:status :reason :keys :clicks :steps :without-observation])))
    (is (not (contains? out :F)))))

(deftest f-the-main-refuses-to-overwrite-and-writes-what-run-returns
  (let [{:keys [runs tests]} (fixture clicks)
        out-dir (temp-dir "history-f-out-")
        out (io/file out-dir "h.edn")
        cache (io/file out-dir "cache.edn")
        result (main/run runs (str cache) tests nil)]
    (is (nil? (main/write-new! out result)))
    (is (= :reader-rates-unmeasured
           (:reason (edn/read-string {:default tagged-literal} (slurp out)))))
    (is (= {:status :refused :reason :out-exists :file (str out)}
           (main/write-new! out {:other true})))
    (is (= :reader-rates-unmeasured
           (:reason (edn/read-string {:default tagged-literal} (slurp out))))
        "the existing file is unchanged")
    (is (.exists cache) "the census wrote its cache")
    (is (= {:dir runs :status :complete :records 2 :selections 2}
           (select-keys (get-in result [:inputs :census]) [:dir :status :records :selections])))))

(deftest g-not-a-census-is-refused-without-f
  (let [out (history-f/history-f {:status :complete} (constantly nil) (constantly nil)
                                 (rates/rates measured-pairs))]
    (is (= [:refused :not-a-census] [(:status out) (:reason out)]))
    (is (not (contains? out :F)))))
