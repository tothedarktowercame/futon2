(ns futon2.aif.wm.lifecycle-hole-chain-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.generic.run-record :as run-record]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.wm.lifecycle-claim-belief :as claim]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-choice-test :as choice-fixture]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-enaction :as enaction]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as fixture]
            [futon2.aif.wm.lifecycle-hole-lines :as lines]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-step :as step]
            [futon2.aif.wm.lifecycle-write-back :as write]
            [futon2.aif.wm.lifecycle-write-back-test :as copies]
            [futon2.aif.wm.plan-ascent :as ascent])
  (:import [java.nio.file Files]
           [java.util Arrays]))

(defn- live-hashes []
  (into (sorted-map)
        (for [file (.listFiles copies/live-dir)
              :when (and (.isFile file) (str/ends-with? (.getName file) ".md"))]
          [(.getName file) (identity/sha256 (Files/readAllBytes (.toPath file)))])))

(use-fixtures :once
  (fn [run]
    (let [before (live-hashes)]
      (is (seq before))
      (try (run)
           (finally (is (= before (live-hashes))))))))

(defn with-inputs [habit f]
  (copies/with-repo (fixture/post-text)
    (fn [path]
      (let [before (enaction/snapshot path)
            pin (fixture/pin-for path)
            {:keys [decision dispatch]} (enaction/select-dispatch before pin habit "plan" nil)]
        (f path before pin decision dispatch)))))

(defn run-chain [habit seen]
  (with-inputs habit
    (fn [path before pin decision record]
      (let [text (slurp path)
            writer write/replace-bytes!
            reader observation/read-observation
            return-reader observation/read-return
            finish step/observe-and-finish
            posterior claim/claim-posterior
            unchanged claim/claim-unchanged
            writes (atom 0)
            first-check (atom nil)
            step-input (atom nil)
            claim-input (atom nil)
            result (with-redefs [write/replace-bytes! (fn [& args]
                                                     (swap! writes inc)
                                                     (apply writer args))
                                 observation/read-observation (fn [& args]
                                                                (let [r (apply reader args)]
                                                                  (compare-and-set! first-check nil r)
                                                                  r))
                                 observation/read-return (fn [& args]
                                                           (let [r (apply return-reader args)]
                                                             (compare-and-set! first-check nil r)
                                                             r))
                                 step/observe-and-finish (fn [d checked]
                                                           (is (nil? @step-input))
                                                           (is (zero? @writes))
                                                           (reset! step-input [d checked])
                                                           (finish d checked))
                                 claim/claim-unchanged (fn [priors checked]
                                                         (reset! claim-input [priors checked])
                                                         (unchanged priors checked))
                                 claim/claim-posterior (fn [q checked]
                                                         (reset! claim-input [q checked])
                                                         (posterior q checked))]
                     (enaction/continue-chain! before pin habit decision record seen copies/stamped))
            after (slurp path)]
        (is (identical? before (:snapshot result)))
        (is (identical? decision (:decision result)))
        (is (identical? (:trial decision) (get-in result [:choice :trial])))
        (is (identical? record (:dispatch result)))
        (is (identical? @first-check (:checked result)))
        (is (identical? decision (first @step-input)))
        (is (identical? (:checked result) (second @step-input)))
        (is (= :valid (get-in result [:verdict :run])))
        (is (= "RunValid at 3δ" (get-in result [:certificate :reads-as])))
        (is (= (enaction/snapshot path) (:after result)))
        (is (enaction/enaction-ok? result))
        (is (= (if (:value seen) 1/2 {"A1" 1/2 "A4" 1/2 "A9" 1/2}) (first @claim-input)))
        (is (identical? (:checked result) (second @claim-input)))
        (is (= 1 @writes))
        (is (= :ok (get-in result [:write :status]) (get-in result [:commit :status])))
        (is (= 1 (count (lines/read-lines (:after result) after))))
        (if (= :passing-witness (:value seen))
          (do
              (is (= 1 (count (re-seq #"(?m)^Record: 2026-12-29T15:00Z" after))))
              (is (str/includes? after "### Breadcrumb A9 — filled —"))
              (is (= (re-seq #"(?m)^Belief:.*" text) (re-seq #"(?m)^Belief:.*" after))))
          (do (is (= (mapv #(dissoc % :span) (:holes before))
                     (mapv #(dissoc % :span) (get-in result [:after :holes]))))
              (is (= (:exits before) (get-in result [:after :exits])))))
        result))))

(defn last-cell-mass [result]
  (ascent/cell-marginal (get-in result [:decision :trial :model])
                        (get-in result [:finish :step 1 :stateEstimate])))

(deftest observed-chain-uses-one-decision-and-one-receipt
  (doseq [[seen index posterior] [[fixture/passing 0 9/10] [fixture/mismatch 6 1/10]]]
    (let [result (run-chain fixture/nine seen)]
      (is (= {:kind :verdict :hole-id "A9" :value (:value seen)} (:up result)))
      (is (= index (get-in result [:checked :index]) (get-in result [:finish :rcv 1 :value])))
      (is (= (assoc (vec (repeat 12 0)) index 1) (last-cell-mass result)))
      (is (= {:status :ok :hole-id "A9" :prior 1/2 :posterior posterior} (:claim result))))))

(defn tied-chain [text]
  (copies/with-repo text
    (fn [path]
      (let [before (enaction/snapshot path)
            pin (fixture/pin-for path)
            habit choice-fixture/equal
            {:keys [decision dispatch]} (enaction/select-dispatch before pin habit "plan" nil)
            record dispatch
            seen (assoc fixture/passing :hole-id (get-in decision [:models (:unit decision) :hole]))
            result (enaction/continue-chain! before pin habit decision record seen copies/stamped)]
        (is (identical? decision (:decision result)))
        (is (= (:unit decision) (:unit record) (:enacted result)))
        (is (= :ok (get-in result [:write :status])))
        (is (= 1 (first (last-cell-mass result))))
        (is (= {:status :ok :prior 3/4 :posterior 27/28 :hole-id (:hole-id seen)}
               (:claim result)))
        (is (= (get-in decision [:trial :action])
               (get-in result [:finish :step 0 :engine-action])))
        result))))

(deftest file-order-is-independent-of-the-engine-action-projection
  (let [original (tied-chain (choice-fixture/tied-text))
        swapped (tied-chain (choice-fixture/swapped-text))
        actions (get-in swapped [:decision :trial :model :actions])
        first-step (get-in swapped [:finish :step 0])]
    (is (= #{:four} (:enacted original)))
    (is (= #{:nine} (:enacted swapped)))
    (is (= #{:four} (get actions (:action first-step))))
    (is (= (:action first-step) (first (get-in first-step [:engine-action :actions]))))
    (is (= #{#{:four} #{:nine}} (set (map actions (get-in first-step [:engine-action :actions])))))
    (is (= (select-keys (:decision original) [:masses :risks])
           (select-keys (:decision swapped) [:masses :risks])))))

(deftest return-and-medium-cost
  (doseq [[total index] [[0 8] [60000 9] [2000000 11]]]
    (let [receipt (assoc-in fixture/return-receipt [:tokens :author] total)
          returned (run-chain fixture/only-return receipt)
          priors {"A1" 1/2 "A4" 1/2 "A9" 1/2}]
      (is (= {:kind :returned} (:up returned)))
      (is (nil? (:seen returned)))
      (is (= #{} (:enacted returned)))
      (is (= receipt (get-in returned [:checked :receipt])))
      (is (= index (get-in returned [:finish :rcv 1 :value])))
      (is (= 1 (get (last-cell-mass returned) index)))
      (is (= {:status :ok :prior priors :posterior priors} (:claim returned)))
      (is (= (get-in returned [:before :holes]) (get-in returned [:after :holes])))
      (is (= (get-in returned [:before :exits]) (get-in returned [:after :exits])))))
  (let [medium (run-chain fixture/nine (assoc fixture/passing :tokens (:medium fixture/tokens-by-cost)))]
    (is (= #{:nine} (:enacted medium)))
    (is (= 1 (get-in medium [:finish :rcv 1 :value])))
    (is (= [0 1 0 0 0 0 0 0 0 0 0 0] (last-cell-mass medium)))
    (is (= 9/10 (get-in medium [:claim :posterior])))
    (is (= :filled (get-in medium [:after :holes 8 :typing :kind])))))

(deftest stale-inputs-stop-before-the-writer
  (with-inputs fixture/nine
    (fn [path before pin decision record]
      (let [different-pin (update pin :owner dissoc :two)
            different-table (update-in before [:holes 0 :name] str " changed")
            stale [(choice/mission-step before different-pin fixture/nine (:columns decision))
                   (choice/mission-step different-table pin fixture/nine (:columns decision))
                   (assoc decision :trial (:trial (choice/mission-step before pin fixture/nine (:columns decision))))
                   (assoc-in decision [:models #{:nine} :hole] "A4")]
            bytes (slurp path)]
        (with-redefs [write/write-step! (fn [& _] (throw (ex-info "Unexpected write" {})))]
          (doseq [old stale]
            (let [result (enaction/continue-chain! before pin fixture/nine old record
                                                   fixture/passing copies/stamped)]
              (is (= :stale-decision (:reason result)))
              (is (nil? (:write result)))
              (is (= bytes (slurp path))))))))))

(deftest enact-delegates-and-does-not-retry-a-committed-fill
  (with-inputs fixture/nine
    (fn [path _ pin _ _]
      (let [continue enaction/continue-chain!
            calls (atom 0)
            result (with-redefs [enaction/continue-chain! (fn [& args]
                                                            (swap! calls inc)
                                                            (apply continue args))]
                     (enaction/enact! path pin fixture/nine "plan" fixture/passing copies/stamped))
            filled (slurp path)
            retry (enaction/continue-chain! (:snapshot result) pin fixture/nine
                                            (:decision result) (:dispatch result)
                                            fixture/passing copies/stamped)]
        (is (= 1 @calls))
        (is (= 9/10 (get-in result [:claim :posterior])))
        (is (= :file-changed (:reason retry)))
        (is (= filled (slurp path)))))))

(defn committed-step [kind]
  (let [[habit receipt] (case kind
                          :pass [fixture/nine fixture/passing]
                          :mismatch [fixture/nine fixture/mismatch]
                          :return [fixture/only-return {:tokens {:total 60000}}]
                          :no-verdict [fixture/nine (assoc fixture/return-receipt
                                                         :hole-id "A9" :author "claude-67" :judge "plan"
                                                         :job-id "invoke:fixture:1" :state "timeout")])]
    (with-inputs habit
      (fn [path before pin decision record]
        (let [repo (.getParent (java.io.File. path))
              initial (slurp path)
              at "2026-12-29T16:31Z"
              replaces (atom 0)
              replace write/replace-bytes!
              result (with-redefs [write/replace-bytes! (fn [& args]
                                                         (swap! replaces inc)
                                                         (apply replace args))]
                       (enaction/continue-chain! before pin habit decision record receipt copies/stamped at))
              after (slurp path)
              line (get-in result [:write :line])
              entries (lines/read-lines (:after result) after)
              entry (first entries)
              commit (get-in entry [:fields :pin :commit])
              pinned (copies/git repo "show" (str commit ":apparatus.md"))
              pair (lines/line->inputs entry pinned)
              {:keys [table pin]} (meta pair)
              [replayed input] pair
              reader (case kind
                       (:pass :mismatch) observation/read-observation
                       :no-verdict observation/read-no-verdict
                       :return observation/read-return)
              checked (reader table pin replayed input)
              message (copies/git repo "log" "-1" "--format=%s")
              expected (if (= kind :return)
                         (str/replace-first initial "## Cascade"
                                            (str "## Step returns\n" line "\n\n## Cascade"))
                         (cond-> initial
                           (= kind :pass) (str/replace-first "### Breadcrumb A9 — typed —"
                                                             "### Breadcrumb A9 — filled —")
                           true (str/replace-first "\n\n### The first choice"
                                                   (str (when (= kind :pass) (str "\nRecord: " copies/stamped))
                                                        "\n" line "\n\n### The first choice"))))
              status (copies/git repo "status" "--porcelain")]
          (is (= 1 @replaces))
          (is (= :ok (get-in result [:write :status]) (get-in result [:commit :status])))
          (is (= initial pinned))
          (is (= (:commit record) commit))
          (is (= expected after))
          (is (= 1 (count entries)))
          (is (= (:checked result) checked))
          (is (= (get-in result [:commit :commit]) (str/trim (copies/git repo "rev-parse" "HEAD"))))
          (is (= (str "WM step " (if (= kind :return) "return" "A9") " "
                      (name (:kind entry)) " at " at) (str/trim message)))
          (is (= "" status))
          (is (= (if (= kind :pass)
                   (assoc-in (mapv #(dissoc % :span) (:holes before)) [8 :typing :kind] :filled)
                   (mapv #(dissoc % :span) (:holes before)))
                 (mapv #(dissoc % :span) (get-in result [:after :holes]))))
          (is (= (:exits before) (get-in result [:after :exits])))
          {:kind kind :before-sha (get-in before [:reading :content-sha256])
           :after-sha (get-in result [:after :reading :content-sha256])
           :before-commit commit :commit (:commit result) :line line :replaces @replaces
           :log (str/trim message) :status status :checked checked
           :diff (copies/git repo "diff" commit "HEAD" "--" "apparatus.md")})))))

(deftest every-checked-step-produces-one-committed-line
  (doseq [kind [:pass :mismatch :return :no-verdict]]
    (committed-step kind)))

(deftest uncommitted-files-stop-before-selection
  (with-inputs fixture/nine
    (fn [path before pin _ _]
      (let [repo (.getParent (java.io.File. path))
            head (str/trim (copies/git repo "rev-parse" "HEAD"))
            calls (atom [])]
        (is (= {:commit head :reading (:reading before)} (write/committed-reading repo path)))
        (is (= :not-in-repo (:reason (write/committed-reading repo "/home/joe/code/futon0/CLAUDE.md"))))
        (spit path "x" :append true)
        (is (= :uncommitted-mission-file (:reason (write/committed-reading repo path))))
        (with-redefs [choice/mission-step (fn [& _] (swap! calls conj :choice))
                      dispatch/dispatch (fn [& _] (swap! calls conj :dispatch))]
          (is (= :uncommitted-mission-file
                 (:reason (enaction/enact! path pin fixture/nine "plan" fixture/passing copies/stamped))))
          (is (empty? @calls)))))))

(deftest only-the-mission-is-committed
  (with-inputs fixture/nine
    (fn [path before pin decision record]
      (let [repo (.getParent (java.io.File. path))
            other (java.io.File. repo "other.md")]
        (spit other "dirty\n")
        (let [result (enaction/continue-chain! before pin fixture/nine decision record fixture/mismatch nil)]
          (is (= :ok (get-in result [:commit :status])))
          (is (= "original\n" (copies/git repo "show" "HEAD:other.md")))
          (is (= " M other.md\n" (copies/git repo "status" "--porcelain")))
          (is (= "apparatus.md\n" (copies/git repo "diff" "--name-only" "HEAD^" "HEAD"))))))))

(deftest a-changed-published-file-is-not-committed
  (with-inputs fixture/nine
    (fn [path before pin decision record]
      (let [repo (.getParent (java.io.File. path))
            head (copies/git repo "rev-parse" "HEAD")
            commit write/commit-mission-file!
            result (with-redefs [write/commit-mission-file!
                                 (fn [& args]
                                   (spit path "concurrent edit\n" :append true)
                                   (apply commit args))]
                     (enaction/continue-chain! before pin fixture/nine decision record fixture/mismatch nil))]
        (is (= :ok (get-in result [:write :status])))
        (is (= :file-changed (get-in result [:commit :reason])))
        (is (= head (copies/git repo "rev-parse" "HEAD")))
        (is (str/ends-with? (slurp path) "concurrent edit\n"))))))

(deftest the-dispatch-commit-is-bound-to-the-decision
  (with-inputs fixture/nine
    (fn [path before pin decision record]
      (let [text (slurp path)
            changed (assoc record :commit (str (repeat 40 "0")))
            result (enaction/continue-chain! before pin fixture/nine decision changed fixture/mismatch nil)]
        (is (= :stale-decision (:reason result)))
        (is (= text (slurp path)))))))

(deftest out-of-order-and-existing-return-section
  (with-inputs fixture/only-return
    (fn [path before pin decision record]
      (let [receipt {:tokens {:total 0}}
            at "2026-12-29T16:31Z"
            first-step (enaction/continue-chain! before pin fixture/only-return decision record receipt nil at)
            next (:after first-step)
            next-pin (fixture/pin-for path)
            selection (enaction/select-dispatch next next-pin fixture/only-return "plan" nil)
            bytes (slurp path)
            again #(enaction/continue-chain! next next-pin fixture/only-return (:decision selection)
                                             (:dispatch selection) receipt nil %)
            refused (again "2026-12-29T16:30Z")]
        (is (= :out-of-order (:reason refused)))
        (is (nil? (:commit refused)))
        (is (= bytes (slurp path)))
        (let [second-step (again "2026-12-29T16:32Z")
              text (slurp path)]
          (is (= :ok (get-in second-step [:commit :status])))
          (is (= 1 (count (re-seq #"(?m)^## Step returns$" text))))
          (is (= [at "2026-12-29T16:32Z"]
                 (mapv #(get-in % [:fields :at]) (lines/read-lines (:after second-step) text)))))))))

(defn locked-step []
  (with-inputs fixture/nine
    (fn [path before pin decision record]
      (let [repo (.getParent (java.io.File. path))
            lock (java.io.File. repo ".git/index.lock")
            head (copies/git repo "rev-parse" "HEAD")]
        (is (.createNewFile lock))
        (try
          (let [started (System/nanoTime)
                result (enaction/continue-chain! before pin fixture/nine decision record fixture/mismatch nil)
                elapsed (/ (- (System/nanoTime) started) 1000000)
                next (enaction/select-dispatch (enaction/snapshot path) (fixture/pin-for path)
                                               fixture/nine "plan" nil)]
            (is (<= 29000 elapsed 36000))
            (is (.exists lock))
            (is (= :ok (get-in result [:write :status])))
            (is (= :index-locked (:reason result) (get-in result [:commit :reason])))
            (is (= head (copies/git repo "rev-parse" "HEAD")))
            (is (str/includes? (slurp path) (get-in result [:write :line])))
            (is (= :uncommitted-mission-file (:reason next)))
            {:elapsed-ms elapsed :lock-present (.exists lock) :write (:status (:write result))
             :commit (:commit result) :next next})
          (finally (java.nio.file.Files/deleteIfExists (.toPath lock))))))))

(deftest lock-is-owned-by-another-process
  (locked-step))

(deftest failed-commit-leaves-the-write-and-blocks-the-next-dispatch
  (with-inputs fixture/nine
    (fn [path before pin decision record]
      (let [repo (.getParent (java.io.File. path))
            hook (java.io.File. repo ".git/hooks/pre-commit")]
        (spit hook "#!/bin/sh\necho 'fixture refusal' >&2\nexit 1\n")
        (is (.setExecutable hook true))
        (let [result (enaction/continue-chain! before pin fixture/nine decision record fixture/mismatch nil)]
          (is (= :commit-failed (:reason result)))
          (is (pos? (get-in result [:commit :exit])))
          (is (str/includes? (get-in result [:commit :stderr]) "fixture refusal"))
          (is (str/includes? (slurp path) (get-in result [:write :line])))
          (is (= :uncommitted-mission-file
                 (:reason (enaction/select-dispatch (enaction/snapshot path) (fixture/pin-for path)
                                                    fixture/nine "plan" nil)))))))))

(defn- refused-before-write [reason perturb]
  (with-inputs fixture/nine
    (fn [path before pin decision dispatch]
      (let [file (.toPath (java.io.File. path))
            repo (.getParent file)
            bytes (Files/readAllBytes file)
            head (copies/git repo "rev-parse" "HEAD")
            writes (atom 0)
            counts (atom 0)
            assemble run-record/assemble-run
            writer write/write-step!
            learn @#'enaction/learned-counts
            result (with-redefs [run-record/assemble-run (fn [state] (perturb (assemble state)))
                                 write/write-step! (fn [& args]
                                                     (swap! writes inc)
                                                     (apply writer args))
                                 enaction/learned-counts (fn [& args]
                                                           (swap! counts inc)
                                                           (apply learn args))]
                     (enaction/continue-chain! before pin fixture/nine decision dispatch
                                               fixture/passing copies/stamped))]
        (is (= [:refused reason] ((juxt :status :reason) result)))
        (is (zero? @writes))
        (is (zero? @counts))
        (is (nil? (:counts result)))
        (is (nil? (:write result)))
        (is (nil? (:commit result)))
        (is (Arrays/equals bytes (Files/readAllBytes file)))
        (is (= head (copies/git repo "rev-parse" "HEAD")))
        (is (= (:columns decision) (:columns (choice/replay (enaction/snapshot path) nil))))
        result))))

(deftest invalid-run-preserves-bytes-head-and-counts
  (let [result (refused-before-write :run-invalid #(assoc % :delta -1))]
    (is (= :invalid (get-in result [:verdict :run])))
    (is (some #{:delta_nonneg} (map :part (get-in result [:verdict :errors]))))))

(deftest missing-tolerances-preserve-bytes-head-and-counts
  (doseq [keys [[:delta] [:delta-l] [:delta :delta-l]]]
    (let [result (refused-before-write :missing-record-tolerance #(apply dissoc % keys))]
      (is (nil? (get-in result [:verdict :run]))))))

(deftest invalid-counts-and-failed-finish-refuse-before-write
  ;; What a run says of its starting counts is a setting: without it the run
  ;; is not the one asked for, and is refused before its counts are checked.
  (let [result (refused-before-write :run-invalid #(dissoc % :wholeCounts))]
    (is (= [:aBefore :cBefore] (mapv :field (get-in result [:verdict :errors])))))
  (let [result (refused-before-write :counts-invalid
                                     #(assoc % :wholeCounts {:aBefore nil :cBefore nil}))]
    (is (= :valid (get-in result [:verdict :run])))
    (is (= :invalid (get-in result [:verdict :counts :QCountsValid]))))
  (let [result (refused-before-write :finish-refused
                                     (constantly {:status :refused :reason :run-incomplete}))]
    (is (= :run-incomplete (get-in result [:cause :reason])))))

(deftest carry-once-and-recheck-before-publication
  (copies/with-repo (fixture/example-text)
    (fn [path]
      (let [before (enaction/snapshot path)
            pin (fixture/pin-for path)
            {:keys [decision dispatch]} (enaction/select-dispatch before pin fixture/both "plan" nil)
            receipt (assoc fixture/passing :hole-id "A4" :tokens (:medium fixture/tokens-by-cost))
            result (enaction/continue-chain! before pin fixture/both decision dispatch
                                           receipt copies/stamped "2026-12-29T16:32Z")
            after (:after result)
            next-pin (assoc pin :reading (:reading after))
            next-choice (:decision (enaction/select-dispatch after next-pin fixture/both "plan" nil))
            next-columns (:columns next-choice)
            changed (assoc-in result [:choice :columns] next-columns)]
        (is (= :ok (get-in result [:commit :status])))
        (is (= #{:four} (:enacted result)))
        (is (= 23/2 (reduce + (get-in decision [:columns #{"A4"}]))))
        (is (= 25/2 (reduce + (get-in result [:counts "A4"]))
               (reduce + (get next-columns #{"A4"}))))
        (is (= (:counts result) (update-keys next-columns first)))
        (is (= #{:nine} (:unit next-choice)))
        (is (enaction/enaction-ok? result))
        (is (not (enaction/enaction-ok? changed)))))))
