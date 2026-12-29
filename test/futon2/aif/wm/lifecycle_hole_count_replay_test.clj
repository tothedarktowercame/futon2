(ns futon2.aif.wm.lifecycle-hole-count-replay-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-count-replay :as replay]
            [futon2.aif.wm.lifecycle-hole-counts :as counts]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as fixture]
            [futon2.aif.wm.lifecycle-hole-fit-lines-test :as fit]
            [futon2.aif.wm.lifecycle-hole-lines :as lines]
            [futon2.aif.wm.lifecycle-hole-lines-test :as codec]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]))

(defn read-counts
  ([text] (read-counts text nil))
  ([text catalogue] (replay/replayed-columns (codec/table text) text catalogue)))

(defn seed [belief]
  (let [{:keys [start-strength start-floor cost-mass]} settings/settings]
    (counts/start-column start-strength start-floor
                         (if belief (counts/seed-attempt belief cost-mass)
                             (counts/seed-return cost-mass)))))

(defn expected-seeds []
  {#{} (seed nil) #{"A4"} (seed 3/4) #{"A9"} (seed 1/4)})

(defn passing-line [cost]
  (let [{:keys [table pin receipt]} (codec/inputs :observation)
        record (assoc (dispatch/dispatch table pin codec/habit #{"A4"} "plan") :handed codec/habit)
        checked (observation/read-observation table pin record
                                              (assoc receipt :hole-id "A4"
                                                     :tokens (fixture/tokens-by-cost cost)))]
    (lines/render :observation checked record codec/commit codec/at)))

(defn under [hole line]
  (fit/append-under (fixture/example-text) hole line))

(deftest zero-lines-match-choice
  (let [text (fixture/example-text)
        table (codec/table text)
        result (read-counts text)
        pin {:reading (:reading table) :owner identity}]
    (is (= {:status :ok :columns (expected-seeds)
            :lines {:observation 0 :return 0 :no-verdict 0}
            :per-unit {#{} 0 #{"A4"} 0 #{"A9"} 0}}
           result))
    (doseq [[unit column] (:columns result)]
      (is (= 23/2 (reduce + column)))
      (is (= (:predicted (choice/model table pin codec/habit unit (:columns result)))
             (counts/column-forecast column))))))

(deftest passing-count-once
  (let [result (read-counts (under "A4" (passing-line :medium)))
        unit #{"A4"}
        column (get-in result [:columns unit])]
    (is (= :ok (:status result)))
    (is (= (update-in (expected-seeds) [unit 1] inc) (:columns result)))
    (is (= 25/2 (reduce + column)))
    (is (= 3 (column 1)))
    (is (= {:observation 1 :return 0 :no-verdict 0} (:lines result)))
    (is (= {#{} 0 #{"A4"} 1 #{"A9"} 0} (:per-unit result)))
    (let [low (read-counts (under "A4" (passing-line :low)))]
      (is (= 11/25 (/ 11 (* 2 (reduce + (get-in low [:columns unit])))))))))

(deftest return-is-a-column-of-its-own
  (let [text (str/replace-first (fixture/example-text) "## Cascade"
                                (str "## Step returns\n" (codec/render-case :return) "\n\n## Cascade"))
        result (read-counts text)]
    (is (= (update-in (expected-seeds) [#{} 9] inc) (:columns result)))
    (is (= {:observation 0 :return 1 :no-verdict 0} (:lines result)))
    (is (= 1 (get-in result [:per-unit #{}])))))

(deftest no-verdict-is-attributed-to-a9
  (let [result (read-counts (under "A9" (codec/render-case :no-verdict)))]
    (is (= (update-in (expected-seeds) [#{"A9"} 11] inc) (:columns result)))
    (is (= 9/8 (get-in result [:columns #{"A9"} 11])))
    (is (= 9/100 (get (counts/column-forecast (get-in result [:columns #{"A9"}])) 11)))
    (is (= {:observation 0 :return 0 :no-verdict 1} (:lines result)))
    (is (= 1 (get-in result [:per-unit #{"A9"}])))))

(deftest indexed-replay-uses-the-enacted-owner
  (let [line (codec/square-line :observation codec/square-habit)
        text (under "A4" line)
        catalogue {:owners codec/square-owners}]
    (is (str/ends-with? line "unit=s2"))
    (is (= (update-in (expected-seeds) [#{"A4"} 0] inc) (:columns (read-counts text catalogue))))
    (is (= :missing-catalogue (:reason (read-counts text))))
    (is (= :owner-mismatch (:reason (read-counts text (assoc-in catalogue [:owners "s2"] "A9")))))
    (is (= :unit-wrong-hole (:reason (read-counts (under "A9" line) catalogue))))
    (is (= :missing-unit (:reason (read-counts (under "A4" (str/replace line " unit=s2" "")) catalogue))))))

(deftest replay-refuses-unseeded-or-unreadable-lines
  (let [wire (passing-line :medium)
        text (under "A4" wire)
        no-belief (str/replace text "Belief: 3/4" "")
        bad-owner (str/replace text "handed=A4:2" "handed=unknown:2")]
    (is (= :no-hole-belief (:reason (read-counts no-belief))))
    (is (= :unknown-hole (:reason (read-counts bad-owner))))
    (is (= :invalid-tokens (:reason (read-counts (str/replace text "author:50001" "author:x")))))
    (is (= :pin-mismatch (:reason (replay/replayed-columns (codec/table text) no-belief nil))))
    (with-redefs [settings/settings (update settings/settings :observations
                                           #(vec (remove #{[:passing-witness :medium]} %)))]
      (is (= :invalid-cell (:reason (read-counts text)))))))

(deftest fit-is-not-a-step
  (let [text (fixture/example-text)
        with-fit (under "A9" (fit/fit-line text))]
    (is (= (read-counts text) (read-counts with-fit)))))

(deftest counts-commute-at-the-same-minute
  (let [a (codec/render-case :observation)
        b (codec/render-case :no-verdict)
        ab (read-counts (under "A9" (str a "\n" b)))
        ba (read-counts (under "A9" (str b "\n" a)))]
    (is (= :ok (:status ab)))
    (is (= ab ba))
    (is (= 2 (get-in ab [:per-unit #{"A9"}])))
    (is (= 27/2 (reduce + (get-in ab [:columns #{"A9"}]))))))

(deftest written-belief-and-historical-fill
  (let [text (-> (under "A4" (passing-line :medium))
                 (str/replace "A4 — typed" "A4 — filled")
                 (str/replace "Belief: 3/4" "Belief: 1/2"))
        result (read-counts text)]
    (is (= :ok (:status result)))
    (is (= (update (seed 1/2) 1 inc) (get-in result [:columns #{"A4"}])))
    (is (= 1 (get-in result [:per-unit #{"A4"}])))))
