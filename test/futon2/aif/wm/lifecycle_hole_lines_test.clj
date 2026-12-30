(ns futon2.aif.wm.lifecycle-hole-lines-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-exit-order :as exits]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as fixture]
            [futon2.aif.wm.lifecycle-hole-lines :as lines]
            [futon2.aif.wm.lifecycle-hole-no-verdict-test :as failed]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-table :as p1]))

(def commit "c0e2b14865f1be65400c1d7796fecefa373e50e6")
(def path "holes/missions/M-mission-apparatus.md")
(def at "2026-12-29T16:31Z")
(def habit {#{"A9"} 1/3 #{"A4"} 2 #{} 1/2})
(def readers {:observation observation/read-observation
              :return observation/read-return
              :no-verdict observation/read-no-verdict})

(defn table [text]
  (p1/read-hole-table {:path path :text text}))

(defn inputs [kind]
  (let [text (fixture/example-text)
        t (table text)
        pin {:reading (:reading t) :owner (zipmap (map :id (:holes t)) (map :id (:holes t)))}
        unit (if (= kind :return) #{} #{"A9"})
        dispatch (assoc (dispatch/dispatch t pin habit unit "plan") :handed habit)
        receipt (case kind
                  :observation (-> fixture/passing
                                   (assoc-in [:evidence :receipt] "trace:replay:7")
                                   (assoc-in [:instrument :revision] "r@v#2"))
                  :no-verdict (assoc (failed/receipt "timeout" 2000000) :job-id "invoke:worker:7")
                  :return {:tokens {:total 60000}})
        checked ((readers kind) t pin dispatch receipt)]
    {:kind kind :text text :table t :pin pin :dispatch dispatch :receipt receipt :checked checked}))

(defn render-case [kind]
  (let [{:keys [checked dispatch]} (inputs kind)]
    (lines/render kind checked dispatch commit at)))

(defn round-trip [kind]
  (let [{:keys [text checked dispatch receipt]} (inputs kind)
        line (lines/render kind checked dispatch commit at)
        parsed (lines/parse-line line)
        placed (assoc parsed :hole-id (:hole-id receipt) :path path)
        pair (lines/line->inputs placed text)
        {:keys [table pin commit]} (meta pair)
        [record payload] (when (vector? pair) pair)
        replayed (if (vector? pair) ((readers kind) table pin record payload) pair)]
    {:line line :parsed parsed :commit commit :original checked :replayed replayed
     :dispatch dispatch :record record :receipt receipt :payload payload}))

(deftest round-trips-with-the-real-k10-readers
  (doseq [kind [:observation :no-verdict :return]]
    (testing (name kind)
      (let [{:keys [parsed original replayed record dispatch payload receipt] :as result} (round-trip kind)]
        (is (= :ok (:status original) (:status replayed)))
        (is (= original replayed))
        (is (= dispatch record))
        (is (= receipt payload))
        (is (= habit (get-in parsed [:fields :handed]) (:handed record)))
        (is (= commit (:commit result) (get-in parsed [:fields :pin :commit])))
        (is (= kind (:kind parsed))))))
  (let [obs (render-case :observation)
        failed (render-case :no-verdict)
        back (render-case :return)
        suffix (str " pin=" commit ":" (get-in (table (fixture/example-text)) [:reading :content-sha256])
                    " handed=A4:2,A9:1/3,return:1/2")]
    (is (= "trace:replay:7" (get-in (lines/parse-line obs) [:fields :evidence :receipt])))
    (is (= "invoke:worker:7" (get-in (lines/parse-line failed) [:fields :job-id])))
    (is (= (str "Observation: at=" at " value=passing-witness author=claude-67 judge=plan above=plan"
                " evidence=independent-replay:trace:replay:7 instrument=replay@r@v#2#fixture-code"
                " reliability=9/10 artifact=fixture-revision tokens=author:30000,judge:15000,instrument:5000"
                suffix) obs))
    (is (= (str "NoVerdict: at=" at " author=claude-67 judge=plan above=plan"
                " job=invoke:worker:7:timeout tokens=author:2000000,judge:0,instrument:0" suffix) failed))
    (is (= (str "Return: at=" at " above=plan tokens=60000" suffix) back))))

(deftest return-total-is-neither-a-default-nor-an-attempt-measurement
  (let [{:keys [table pin dispatch]} (inputs :return)
        attempt (inputs :observation)]
    (doseq [[n bucket index] [[0 :low 8] [60000 :medium 9] [200001 :high 10] [2000000 :over-budget 11]]]
      (let [tokens {:total n}
            checked (observation/read-return table pin dispatch {:tokens tokens})]
        (is (= [nil bucket] (:cell checked)))
        (is (= index (:index checked)))
        (is (= tokens (:tokens checked)))
        (is (nil? (observation/cost-class tokens)))
        (doseq [kind [:observation :no-verdict]]
          (let [{:keys [receipt]} (inputs kind)]
            (is (= :invalid-tokens (:reason ((readers kind) (:table attempt) (:pin attempt)
                                             (:dispatch attempt) (assoc receipt :tokens tokens)))))))))
    (doseq [tokens [nil {} {:total -1} {:total 1.0} {:total 1 :judge 0} {:total "1"}]]
      (is (= :invalid-tokens (:reason (observation/read-return table pin dispatch {:tokens tokens})))))
    (let [split (observation/read-return table pin dispatch {:tokens {:author 30000 :judge 15000 :instrument 15000}})
          wire (lines/render :return split dispatch commit at)]
      (is (= {:total 60000} (get-in (lines/parse-line wire) [:fields :tokens]))))))

(deftest aliases-translate-to-hole-ids-and-zero-weights-disappear
  (let [{:keys [text table pin receipt]} (inputs :observation)
        pin (assoc pin :owner {:nine "A9" :four "A4" :one "A1"})
        weights {#{:nine} 1/3 #{:four} 2 #{:one} 0 #{} 1/2}
        record (assoc (dispatch/dispatch table pin weights #{:nine} "plan") :handed weights)
        checked (observation/read-observation table pin record receipt)
        parsed (lines/parse-line (lines/render :observation checked record commit at))
        pair (lines/line->inputs (assoc parsed :hole-id "A9" :path path) text)
        [replayed payload] (when (vector? pair) pair)]
    (is (= habit (:handed replayed)))
    (is (= #{"A9"} (:unit replayed)))
    (is (= checked (observation/read-observation (:table (meta pair)) (:pin (meta pair)) replayed payload)))))

(def square-owners {"s1" "A4" "s2" "A4"})
(def square-habit {#{"s2"} 1/4 #{} 1/4 #{"s1"} 1/2})

(defn square-inputs [kind weights]
  (let [{:keys [table pin receipt]} (inputs kind)
        pin (assoc pin :owner square-owners)
        unit (if (= kind :return) #{} #{"s2"})
        record (assoc (dispatch/dispatch table pin weights unit "plan") :handed weights)
        receipt (cond-> receipt (seq unit) (assoc :hole-id "A4"))
        checked ((readers kind) table pin record receipt)]
    {:record record :receipt receipt :checked checked
     :wire (lines/render kind checked record commit at)}))

(defn square-line [kind weights]
  (:wire (square-inputs kind weights)))

(defn replay-square [kind wire]
  (let [placed (assoc (lines/parse-line wire) :path path
                      :hole-id (when-not (= kind :return) "A4"))]
    (lines/line->inputs placed (fixture/example-text) {:owners square-owners})))

(deftest square-habit-keeps-aliases-in-wire-order
  (let [wire (square-line :return square-habit)
        parsed (lines/parse-line wire)
        pair (replay-square :return wire)
        record (when (vector? pair) (first pair))]
    (is (str/ends-with? wire " handed=A4@s1:1/2,A4@s2:1/4,return:1/4"))
    (is (= wire (square-line :return (into (array-map) (reverse square-habit)))))
    (is (= square-habit (get-in parsed [:fields :handed]) (:handed record)))
    (is (= square-owners (get-in parsed [:fields :owners]) (get-in (meta pair) [:pin :owner])))
    (is (= #{} (:unit record)))
    (is (= :duplicate-unit (:reason (lines/parse-line (str wire ",A4@s1:1/2")))))
    (is (= :mixed-handed (:reason (lines/parse-line (str wire ",A9:1")))))
    (is (= :mixed-handed (:reason (lines/parse-line (str wire ",s1:1")))))
    (is (= :invalid-weight (:reason (lines/parse-line (str/replace wire "s1:1/2" "s1:x")))))))

(deftest square-delimiters-and-mixed-forms
  (doseq [id ["s:1" "s,1" "s@1" "s 1" "s=1" ""]]
    (is (= :invalid-handed
           (:reason (#'lines/render-handed {#{id} 1} {id "A4"})))))
  (is (= :mixed-handed
         (:reason (#'lines/render-handed {#{"A9"} 1 #{"s1"} 1}
                                         {"A9" "A9" "s1" "A4"}))))
  (is (= "A4@s1:1" (#'lines/render-handed {#{"s1"} 1 #{"A9"} 0}
                                           {"A9" "A9" "s1" "A4"})))
  ;; The final colon separates the numeric weight, leaving a bad square id.
  (is (= :invalid-handed (:reason (#'lines/parse-handed "A4@s1:extra:1"))))
  (is (= :invalid-handed (:reason (#'lines/parse-handed "A4@s1@extra:1")))))

(deftest explicit-square-round-trip
  (doseq [kind [:observation :no-verdict]]
    (doseq [weights [square-habit (dissoc square-habit #{"s1"})]]
      (let [{:keys [wire record receipt checked]} (square-inputs kind weights)
            pair (replay-square kind wire)
            [replayed payload] (when (vector? pair) pair)
            {:keys [table pin]} (meta pair)]
        (is (str/ends-with? wire "return:1/4 unit=s2"))
        (is (= "s2" (get-in (lines/parse-line wire) [:fields :unit])))
        (is (= record replayed))
        (is (= weights (:handed replayed)))
        (is (= #{"s2"} (:unit replayed) (:selected replayed)))
        (is (= receipt payload))
        (is (= (select-keys square-owners (mapcat identity (keys weights))) (:owner pin)))
        (is (= checked ((readers kind) table pin replayed payload)))))))

(deftest single-square-still-requires-unit
  (doseq [kind [:observation :no-verdict]]
    (let [wire (square-line kind (dissoc square-habit #{"s1"}))
          missing (str/replace wire " unit=s2" "")
          placed (assoc (lines/parse-line wire) :hole-id "A4" :path path)]
      (is (= :missing-unit (:reason (lines/parse-line missing))))
      (is (= :missing-unit
             (:reason (lines/line->inputs (update placed :fields dissoc :unit)
                                          (fixture/example-text) {:owners square-owners})))))))

(deftest return-and-bare-forbid-unit
  (doseq [wire [(square-line :return square-habit) (render-case :return)
                (render-case :observation) (render-case :no-verdict)]]
    (is (= :unexpected-unit (:reason (lines/parse-line (str wire " unit=s2")))))))

(deftest replay-checks-square-owner-and-placement
  (doseq [kind [:observation :no-verdict]]
    (let [wire (square-line kind square-habit)
          placed (assoc (lines/parse-line wire) :hole-id "A4" :path path)
          replay #(replay-square kind (str/replace wire %1 %2))]
      (is (= :unit-not-handed (:reason (replay "unit=s2" "unit=s3"))))
      (is (= :unit-wrong-hole (:reason (replay "A4@s2" "A9@s2"))))
      (is (= :unit-wrong-hole (:reason (replay "A4@" "A9@"))))
      (is (= :owner-mismatch (:reason (replay "A4@s1" "A9@s1"))))
      (is (= :unknown-hole (:reason (replay "A4@s1" "A99@s1"))))
      (is (= :field-order (:reason (replay #"handed=(\S+) unit=s2" "unit=s2 handed=$1"))))
      (is (= :pin-mismatch
             (:reason (lines/line->inputs placed (fixture/example-text)
                                          {:pin {:sha256 "different"} :owners square-owners})))))))

(deftest indexed-replay-requires-catalogue
  (doseq [kind [:observation :no-verdict :return]]
    (let [wire (square-line kind square-habit)
          placed (assoc (lines/parse-line wire) :path path
                        :hole-id (when-not (= kind :return) "A4"))]
      (is (= :missing-catalogue (:reason (lines/line->inputs placed (fixture/example-text)))))
      (is (= :missing-catalogue (:reason (lines/line->inputs placed (fixture/example-text) {})))))))

(deftest render-checks-the-enacted-square
  (let [{:keys [record checked]} (square-inputs :observation square-habit)
        render #(lines/render :observation checked % commit at)
        {:keys [table pin]} (inputs :observation)
        pin (assoc pin :owner (assoc square-owners "s3" "A9"))
        both (assoc-in record [:handed #{"s3"}] 1/4)
        bound (observation/read-observation table pin both (:observation checked))]
    (is (= :unit-not-handed (:reason (render (assoc record :unit #{"s3"})))))
    (is (= :unit-not-handed (:reason (render (assoc record :unit #{"s1" "s2"})))))
    (is (= :unit-not-handed (:reason (render (update record :handed dissoc #{"s2"})))))
    (is (= :dispatch-mismatch (:reason (render (assoc record :unit #{"s1"})))))
    (is (= :ok (:status bound)))
    (is (= :unit-wrong-hole
           (:reason (lines/render :observation bound (assoc both :unit #{"s3"}) commit at))))))

(defn refusals []
  (let [{:keys [checked dispatch text table pin receipt]} (inputs :observation)
        render-evidence (fn [value]
                          (let [raw (assoc-in receipt [:evidence :receipt] value)
                                result (observation/read-observation table pin dispatch raw)]
                            (lines/render :observation result dispatch commit at)))
        line (render-case :observation)
        back (render-case :return)
        render #(lines/render :observation checked % commit at)
        read #(lines/read-lines table %)]
    [[:space (render-evidence "trace with spaces")]
     [:equals (render-evidence "trace=7")]
     [:parse-space (lines/parse-line (str/replace line "trace:replay:7" "trace replay"))]
     [:parse-equals (lines/parse-line (str/replace line "trace:replay:7" "trace=7"))]
     [:grouped (render (assoc-in dispatch [:handed #{"A4" "A9"}] 1))]
     [:negative (render (assoc-in dispatch [:handed #{"A4"}] -1))]
     [:zero (lines/parse-line (str/replace line "A4:2" "A4:0"))]
     [:bad-at (lines/render :observation checked dispatch commit "2026-12-29T16:31+00:00")]
     [:bad-date (lines/parse-line (str/replace line at "2026-02-29T16:31Z"))]
     [:out-of-order (read (str text "\n## Step returns\n" back "\n" (str/replace back at "2026-12-29T16:30Z")))]
     [:outside-breadcrumb (read (str line "\n" text))]
     [:failed-outside (read (str text "\n" (render-case :no-verdict)))]
     [:outside-step-returns (read (str text "\n" back))]
     [:early-return (read (str "## Step returns\n" back "\n" text))]
     [:unknown-kind (lines/parse-line (str/replace line "Observation:" "Other:"))]
     [:missing (lines/parse-line (str/replace line " judge=plan" ""))]
     [:duplicate (lines/parse-line (str line " judge=plan"))]
     [:order (lines/parse-line (str/replace line "judge=plan above=plan" "above=plan judge=plan"))]
     [:unknown-field (lines/parse-line (str line " cost=low"))]
     [:bad-pin (lines/parse-line (str/replace line commit "not-a-commit"))]
     [:bad-tokens (lines/parse-line (str/replace back "tokens=60000" "tokens=author:60000"))]
     [:duplicate-unit (lines/parse-line (str line ",A9:1"))]
     [:pin-mismatch (lines/line->inputs (assoc (lines/parse-line line) :hole-id "A9") (str text "\n"))]
     [:unknown-hole (lines/line->inputs (assoc (lines/parse-line line) :hole-id "A99") text)]
     [:unchecked (lines/render :observation (with-meta checked nil) dispatch commit at)]
     [:wrong-kind (lines/render :return checked dispatch commit at)]
     [:wrong-dispatch (render (assoc dispatch :above "another-plan"))]]))

(deftest field-and-placement-refusals
  (let [expected {:space :invalid-field-value :equals :invalid-field-value
                  :parse-space :invalid-field-value :parse-equals :invalid-field-value
                  :grouped :grouped-unit :negative :invalid-weight :zero :invalid-weight
                  :bad-at :invalid-at :bad-date :invalid-at :out-of-order :out-of-order
                  :outside-breadcrumb :outside-breadcrumb :outside-step-returns :outside-step-returns
                  :failed-outside :outside-breadcrumb
                  :early-return :outside-step-returns
                  :unknown-kind :unknown-line-kind :missing :missing-field :duplicate :duplicate-field
                  :order :field-order :unknown-field :unknown-field :bad-pin :invalid-pin :bad-tokens :invalid-tokens
                  :duplicate-unit :duplicate-unit :pin-mismatch :pin-mismatch :unknown-hole :unknown-hole
                  :unchecked :unchecked-observation :wrong-kind :wrong-line-kind :wrong-dispatch :dispatch-mismatch}]
    (doseq [[label result] (refusals)]
      (testing (name label)
        (is (= :refused (:status result)))
        (is (= (expected label) (:reason result)))))))

(defn appended-text []
  (let [text (fixture/example-text)]
    (-> text
        (str/replace-first "### The first choice"
                           (str (render-case :observation) "\n" (render-case :no-verdict)
                                "\n\n### The first choice"))
        (str/replace-first "## Cascade" (str "## Step returns\n" (render-case :return) "\n\n## Cascade")))))

(deftest fit-rendering-round-trip
  (let [sha (apply str (repeat 64 "a"))
        span {:start 5 :end 17 :sha256 sha}
        judgment {:answer :yes :job-id "job:1"}
        fields {:at at :pattern {:path "library/example.flexiarg" :commit commit :content-sha256 sha}
                :if [span (assoc span :start 18 :end 21)] :however [span] :because [span]
                :fitter "worker" :judge "reader" :tension judgment :ground judgment
                :result (assoc judgment :answer :no) :pin {:commit commit :content-sha256 sha}}
        line (lines/render-fit fields)]
    (is (= {:kind :fit :fields fields} (lines/parse-fit-line line)))
    (is (str/starts-with? line (str "Fit: at=" at " pattern=library/example.flexiarg@")))
    (doseq [[key value reason] [[:however [] :empty-however] [:judge "a b" :invalid-field-value]
                                [:fitter "a=b" :invalid-field-value] [:at "bad" :invalid-at]]]
      (is (= reason (:reason (lines/render-fit (assoc fields key value))))))
    (doseq [path ["a@b" "a#b"]]
      (is (= :invalid-pattern (:reason (lines/render-fit (assoc-in fields [:pattern :path] path))))))))

(deftest fit-lines-share-the-file-order-with-receipts
  (let [text (appended-text)
        with-fit (str/replace-first text "### The first choice"
                                    "Fit: at=2026-12-29T16:30Z pattern=example\n### The first choice")
        result (lines/read-lines (table with-fit) with-fit)]
    (is (= :missing-field (:reason result)))
    (is (= :unknown-line-kind
           (:reason (lines/read-lines (table text) (str text "\nOther: at=2026-12-29T16:30Z")))))))

(deftest placed-lines-preserve-logical-rows-and-exits
  (let [original (fixture/example-text)
        appended (appended-text)
        before (table original)
        after (table appended)
        parsed (lines/read-lines after appended)]
    (is (= :ok (:status before) (:status after)))
    (is (not= (:reading before) (:reading after)))
    ;; P1 spans locate the new bytes, so compare the logical rows separately.
    (is (= (mapv #(dissoc % :span) (:holes before)) (mapv #(dissoc % :span) (:holes after))))
    (is (= (:exits (exits/read-exits original)) (:exits (exits/read-exits appended))))
    (is (= [:observation :no-verdict :return] (mapv :kind parsed)))
    (is (= :out-of-order
           (:reason (lines/read-lines after (str/replace appended (render-case :return)
                                                          (str/replace (render-case :return) at "2026-12-29T16:30Z"))))))
    (is (= ["A9" "A9" nil] (mapv :hole-id parsed)))
    (is (and (vector? parsed) (apply < (map :line parsed))))
    (doseq [{:keys [kind] :as entry} (when (vector? parsed) parsed)]
      (let [[record payload :as pair] (lines/line->inputs entry original)
            {:keys [table pin]} (meta pair)]
        (is (= (:reading before) (:reading table) (:reading pin)))
        (is (= (:checked (inputs kind)) ((readers kind) table pin record payload)))
        (is (= :pin-mismatch (:reason (lines/line->inputs entry appended))))))))
