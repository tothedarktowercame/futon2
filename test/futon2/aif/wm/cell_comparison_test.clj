(ns futon2.aif.wm.cell-comparison-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.wm.cell-comparison :as cell]))

(def ^:private field-fixture
  {:status :ok
   :entries [{:id "M-b" :tag :refused} {:id "M-a" :tag :admitted}]
   :counts {:admitted 1 :selectable 1}
   :selectable #{"M-a"}
   :pins {:p1 {"M-a" {:status :ok}} :sources {"M-a" {:sha256 "fixture"}}}
   :futon0-sha "fixture-head"})

(deftest field-law-on-fixture
  (let [stop (cell/field-cell field-fixture)
        entry (get cell/lean-cells [1 2])
        result (cell/compare-cell stop entry)]
    (is (= {:layer 1 :cell 2 :phase :field :turn 0}
           (select-keys stop [:layer :cell :phase :turn])))
    (is (= ["M-b" "M-a"] (:order stop)))
    (is (= {:field (:pins field-fixture) :futon0-sha "fixture-head"} (:pins stop)))
    (is (= (identity/digest (get-in stop [:input :data])) (get-in stop [:input :digest])))
    (is (= {:ids 2 :admitted 1 :refused 1 :selectable 1 :selectable-with-p1 1}
           (get-in result [:runtime :counts])))
    (is (= {"M-b" :refused "M-a" :admitted} (get-in result [:runtime :tags])))
    (is (= :no-lean-value (:status result)))
    (is (= entry (:law result) (:lean result)))
    (is (= (:value stop) (:runtime result)))
    (is (not (contains? entry :value)))
    (is (not (contains? entry :input)))
    (is (= #{[1 2]} (set (keys cell/lean-cells))))))

(deftest field-projection-keeps-the-held-reading
  (let [held (dissoc field-fixture :futon0-sha)
        stop (cell/field-cell held)]
    (is (nil? (get-in stop [:input :digest])))
    (is (identical? (:pins held) (get-in stop [:pins :field])))
    (is (= :no-lean-value (:status (cell/compare-cell stop (get cell/lean-cells [1 2])))))
    (is (= {:status :refused :reason :links-unread}
           (:value (cell/field-cell {:status :refused :reason :links-unread}))))
    (is (not= (get-in (cell/field-cell field-fixture) [:input :digest])
              (get-in (cell/field-cell (update field-fixture :entries reverse)) [:input :digest])))))

;; These inputs exercise comparison mechanics only. They cite no Lean source.
(defn- synthetic-input [order]
  (let [data {:order order :pins {:source "synthetic"} :settings {:rate 1/2}}]
    {:data data :digest (identity/digest data)}))

(def ^:private synthetic-stop
  {:mathlib-sha "synthetic-revision" :input (synthetic-input [:a :b]) :value 1/3})

(def ^:private synthetic-entry
  (assoc synthetic-stop :path "synthetic" :declarations ["synthetic"]
         :hypotheses "Synthetic comparison fixture"))

(deftest synthetic-exact-values-not-live
  (doseq [[expected status] [[1/3 :match] [1/2 :mismatch] [0 :mismatch]]]
    (let [entry (assoc synthetic-entry :value expected)
          result (cell/compare-cell synthetic-stop entry)]
      (is (= status (:status result)))
      (is (= 1/3 (:runtime result)))
      (is (= entry (:lean result))))))

(deftest synthetic-enclosures-not-live
  (doseq [[bounds status] [[{:lo 1/4 :hi 1/2} :match]
                           [{:lo 1/3 :hi 1/2} :match]
                           [{:lo 0 :hi 1/3} :match]
                           [{:lo 1/2 :hi 3/4} :outside-enclosure]]]
    (is (= status (:status (cell/compare-cell synthetic-stop (assoc synthetic-entry :value bounds)))))
    (is (= status (:status (cell/compare-cell (assoc synthetic-stop :value bounds) synthetic-entry))))))

(deftest synthetic-input-and-revision-not-live
  (let [different (assoc synthetic-entry :input (synthetic-input [:b :a]))
        result (cell/compare-cell synthetic-stop different)]
    (is (= :input-mismatch (:status result)))
    (is (= (:value synthetic-stop) (:runtime result)))
    (is (= different (:lean result))))
  (is (= :input-mismatch
         (:status (cell/compare-cell (dissoc synthetic-stop :input)
                                     (dissoc synthetic-entry :input)))))
  (is (= :revision-mismatch
         (:status (cell/compare-cell synthetic-stop
                                     (assoc synthetic-entry :mathlib-sha "other-revision"))))))

(deftest synthetic-absent-value-not-live
  (let [entry (dissoc synthetic-entry :value)
        result (cell/compare-cell synthetic-stop entry)]
    (is (= :no-lean-value (:status result)))
    (is (= (:declarations entry) (get-in result [:law :declarations])))
    (is (= (:value synthetic-stop) (:runtime result)))))
