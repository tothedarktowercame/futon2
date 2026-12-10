(ns futon2.aif.task-a-replay-test
  "Fixtures: hand-built outer-state + tick-run records + selection records in
  a temp dir, with real sha256 pins.  Two terminal consumptions whose
  expected ĉ is known by hand — one where the enacted cascade's acceptance
  fires (ĉ = class-of-relation) and one where it does not (ĉ =
  :stop-the-line ≠ class-of-relation) — plus one non-terminal consumption
  that must be filtered out."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.task-a-replay :as replay])
  (:import [java.security MessageDigest]))

(defn- sha256-file [path]
  (let [digest (MessageDigest/getInstance "SHA-256")]
    (with-open [in (io/input-stream (io/file path))]
      (let [buf (byte-array 65536)]
        (loop []
          (let [n (.read in buf)]
            (when (pos? n)
              (.update digest buf 0 n)
              (recur))))))
    (apply str (map #(format "%02x" %) (.digest digest)))))

(defn- spit-pinned
  "Write EDN to dir/name and return the {:path :sha256} pin of what was written."
  [dir name edn]
  (let [f (io/file dir name)]
    (spit f (pr-str edn))
    {:path (.getAbsolutePath f) :sha256 (sha256-file (.getAbsolutePath f))}))

(def ^:private focus-cascade
  {:id :cascade-focus :patterns ["only-what-can-start-now"] :pick "T-alpha"
   :relation {:class :focus}})

(def ^:private undetermined-cascade
  ;; consumes :undetermined; a :ready pick never fires it, so [pick :can-begin]
  ;; is never produced and the horizon emission is :stop-the-line even though
  ;; class-of-relation of :focus is :focused.
  {:id :cascade-undetermined :patterns ["find-out-before-building"] :pick "T-beta"
   :relation {:class :focus}})

(defn- fixture!
  "A temp dir holding: two selection records, two tick-run records, and an
  outer-state with three consumptions (two terminal, one :not-yet-evaluated).
  Returns {:outer-state-path .. :sel-a .. :sel-b .. :sha-b ..}."
  []
  (let [dir (java.nio.file.Files/createTempDirectory "a-replay-test"
                                                     (into-array java.nio.file.attribute.FileAttribute []))
        sel-a {:outer/selection {:cascades [focus-cascade]
                                 :field-facts {:admitted {"T-alpha" {:status :ready}}}
                                 :cascade-id :cascade-focus}}
        sel-b {:outer/selection {:cascades [undetermined-cascade]
                                 :field-facts {:admitted {"T-beta" {:status :ready}}}
                                 :cascade-id :cascade-undetermined}}
        pin-sel-a (spit-pinned (.toFile dir) "selection-record-a.edn" sel-a)
        pin-sel-b (spit-pinned (.toFile dir) "selection-record-b.edn" sel-b)
        pin-trr-a (spit-pinned (.toFile dir) "tick-run-record-a.edn"
                               {:selection-record pin-sel-a})
        pin-trr-b (spit-pinned (.toFile dir) "tick-run-record-b.edn"
                               {:selection-record pin-sel-b})
        outer-state {:outer/consumptions
                     {"run-a" {:run-id "run-a" :click-count-before 0
                               :ending {:ending-class :focused
                                        :record-pin pin-trr-a}}
                      "run-b" {:run-id "run-b" :click-count-before 1
                               :ending {:ending-class :stop-the-line
                                        :record-pin pin-trr-b}}
                      "run-c" {:run-id "run-c" :click-count-before 2
                               :ending {:ending-class :not-yet-evaluated
                                        :record-pin pin-trr-a}}}}
        os-file (io/file (.toFile dir) "outer-state.edn")]
    (spit os-file (pr-str outer-state))
    {:dir (.toFile dir)
     :outer-state-path (.getAbsolutePath os-file)
     :sel-a-path (:path pin-sel-a) :sel-a-sha (:sha256 pin-sel-a)
     :sel-b-path (:path pin-sel-b) :sel-b-sha (:sha256 pin-sel-b)}))

(deftest replay-pairs-known-classes
  (let [{:keys [outer-state-path sel-a-path sel-a-sha]} (fixture!)
        rs (replay/replay-pairs outer-state-path)]
    (testing "one entry per TERMINAL consumption, in click order; the
      :not-yet-evaluated consumption is filtered"
      (is (= ["run-a" "run-b"] (mapv :run-id rs))))
    (testing "run-a: acceptance fires under only-what-can-start-now, so ĉ is
      the point mass on class-of-relation (:focus → :focused)"
      (is (= {:focused 1} (:predicted (first rs))))
      (is (= :focused (:ending-class (first rs)))))
    (testing "run-b: find-out-before-building never fires on a :ready pick, so
      acceptance is not reached and ĉ = :stop-the-line — NOT
      class-of-relation (:focused).  The replay read, not the relation, decides."
      (is (= {:stop-the-line 1} (:predicted (second rs))))
      (is (= :stop-the-line (:ending-class (second rs)))))
    (testing "the source names the selection record, its verified sha256, and
      the r1 stance (these fixtures carry no r1 results: the pre-E4 point mass)"
      (is (= {:selection-record sel-a-path :sha256 sel-a-sha
              :r1 :absent-pre-e4-point-mass}
             (:source (first rs)))))))

(deftest replay-pairs-refuses-pin-sha-mismatch
  (testing "a selection-record file that no longer matches its pin refuses
    with :pin-sha256-mismatch naming the run-id — never a silent skip, never
    a default class"
    (let [{:keys [outer-state-path sel-b-path]} (fixture!)]
      (spit sel-b-path (pr-str {:outer/selection {:cascades []}}))
      (let [data (try (replay/replay-pairs outer-state-path)
                      (catch Exception e (ex-data e)))]
        (is (= :pin-sha256-mismatch (:kind data)))
        (is (= "run-b" (:run-id data)))))))

(deftest replay-one-refuses-missing-pick-fact
  (testing "a menu pick with no fact in :field-facts :admitted refuses"
    (let [dir (java.nio.file.Files/createTempDirectory "a-replay-test2"
                                                       (into-array java.nio.file.attribute.FileAttribute []))
          sel {:outer/selection {:cascades [focus-cascade]
                                 :field-facts {:admitted {"T-other" {:status :ready}}}
                                 :cascade-id :cascade-focus}}
          pin-sel (spit-pinned (.toFile dir) "selection-record.edn" sel)
          pin-trr (spit-pinned (.toFile dir) "tick-run-record.edn"
                               {:selection-record pin-sel})
          data (try (replay/replay-one {:run-id "run-x"
                                        :ending {:ending-class :focused
                                                 :record-pin pin-trr}})
                    (catch Exception e (ex-data e)))]
      (is (= :missing-pick-fact (:kind data)))
      (is (= "run-x" (:run-id data))))))

(def ^:private pairs-a-counts
  "Hand-checkable A counts: A(:focused|:focused) = 2/7 and
  A(:focused|:stop-the-line) = 1/12 (column totals 7 and 12)."
  {:focused       {:focused 2 :related 1 :unrelated 1 :stop-the-line 3}
   :related       {:focused 1 :related 1 :unrelated 1 :stop-the-line 1}
   :unrelated     {:focused 1 :related 1 :unrelated 5 :stop-the-line 6}
   :stop-the-line {:focused 1 :related 2 :unrelated 4 :stop-the-line 5}})

(deftest pairs-for-a-weights
  (testing "a point-mass q(ĉ) yields one unweighted pair (posterior over one class is 1)"
    (is (= [{:predicted :focused :ending-class :focused}]
           (replay/pairs-for-a pairs-a-counts [{:run-id "r" :ending-class :focused
                                                :predicted {:focused 1}}]))))
  (testing "a mixed q(ĉ) is weighted by the POSTERIOR q(ĉ|o) ∝ A(o|ĉ)·q(ĉ), not the prior"
    ;; q(ĉ) = {:focused 1/2 :stop-the-line 1/2}, o = :focused.
    ;; unnorm: 2/7·1/2 = 1/7 and 1/12·1/2 = 1/24; total 31/168.
    ;; posterior: (1/7)/(31/168) = 24/31 and (1/24)/(31/168) = 7/31.
    ;; Weighting by the prior instead would give 1/2 and 1/2 (the plant).
    (is (= [{:predicted :focused :ending-class :focused :weight 24/31}
            {:predicted :stop-the-line :ending-class :focused :weight 7/31}]
           (replay/pairs-for-a pairs-a-counts [{:run-id "r" :ending-class :focused
                                                :predicted {:focused 1/2 :stop-the-line 1/2}}]))))
  (testing "zero posterior mass — o has no likelihood under any believed ĉ — refuses"
    (let [data (try (replay/pairs-for-a {:focused {:focused 1}}
                                        [{:run-id "r" :ending-class :unrelated
                                          :predicted {:focused 1}}])
                    (catch Exception e (ex-data e)))]
      (is (= :zero-posterior-mass (:kind data)))
      (is (= "r" (:run-id data))))))
