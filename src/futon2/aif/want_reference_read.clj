(ns futon2.aif.want-reference-read
  "The blind second reader of a want click's test, and the pairs its reading
  makes with the first reader's (R8 piece 4b, part 1). Pure: no seat is
  asked and nothing is written here.

  The reference reader is asked the same prompt as the first reader, rebuilt
  from the run record alone (reference-prompt). It is never given the
  click-test file: only pairs reads that, and only once the reference read
  exists. reference-record checks the reference reply exactly as the click
  test checks the first reply. pairs joins one answered click test and one
  reference read of the same run into the pairs want-reader-rates/rates
  takes.

  Families are arguments: nothing here looks one up or guesses one.
  Refusals are data; nothing throws."
  (:require [clojure.string :as str]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.want-cascade-testing :as testing]
            [futon2.aif.want-click-trial :as click-trial]))

(def schema :wm/want-reference-read-v1)

(def click-tests-dir-marker
  "A kept evidence path containing this names a click-test file, which holds
  the first reader's verdicts: the reference reader has seen them."
  "wm-click-tests/")

(defn- refused [reason & {:as detail}]
  (merge {:status :refused :reason reason} detail))

(defn- refused? [x] (and (map? x) (= :refused (:status x))))

(defn- named? [x] (and (string? x) (not (str/blank? x))))

(defn- node-key [node] [(:row-id node) (:pattern node)])

(defn reference-prompt
  "The first reader's prompt for RUN-RECORD, rebuilt from the run record
  alone: want-click-trial/test-inputs, then mission-text-at with READ-FILE
  (the mission must still be the revision the click measured), then
  want-cascade-testing/test-prompt with the same arguments run-click-test!
  gives it. {:status :ok :prompt :inputs :mission-text}, or test-inputs' or
  mission-text-at's refusal. Takes no click-test argument."
  [run-record read-file]
  (let [in (click-trial/test-inputs run-record)]
    (if (refused? in)
      in
      (let [mission (click-trial/mission-text-at in read-file)]
        (if (refused? mission)
          mission
          {:status :ok
           :prompt (testing/test-prompt (:target in) (:cascade in) (get-in in [:mission :path]))
           :inputs in
           :mission-text (:text mission)})))))

(defn- evidence-from-click-tests
  "The kept evidence paths of KEPT that name a click-test file."
  [kept]
  (vec (for [entry kept
             ev (:evidence entry)
             :let [p (str (:path ev))]
             :when (str/includes? p click-tests-dir-marker)]
         p)))

(defn reference-record
  "Check REPLY (the reference reader's raw text) against INPUTS (from
  reference-prompt) with want-cascade-testing/check-test-reply and OPTIONS
  (want-click-trial/check-options for the same inputs). Returns
  {:schema :run-id :target :mission-sha256 :nodes :reader-seat :reader-family
  :job-id :at :raw-sha256 :kept :dropped :status}, where :nodes are the
  [row-id pattern] occurrences the prompt asked about. Refusals: :no-reply
  (REPLY not a non-blank string), :unparseable, :evidence-from-click-tests
  (a kept evidence path containing wm-click-tests/, with the :paths),
  :no-reader-seat, :no-reader-family, :no-job-id."
  [inputs reply options seat family job-id at]
  (cond
    (not (named? seat)) (refused :no-reader-seat)
    (not (named? family)) (refused :no-reader-family)
    (not (named? job-id)) (refused :no-job-id)
    (not (named? reply)) (refused :no-reply :reader-seat seat :job-id job-id)
    :else
    (let [checked (testing/check-test-reply (:cascade inputs) reply options)
          leaked (evidence-from-click-tests (:kept checked))]
      (cond
        (= :unparseable (:status checked))
        (refused :unparseable :reader-seat seat :job-id job-id)

        (seq leaked)
        (refused :evidence-from-click-tests :reader-seat seat :job-id job-id :paths leaked)

        :else
        {:schema schema
         :run-id (:run-id inputs)
         :target (:target inputs)
         :mission-sha256 (get-in inputs [:mission :sha256])
         :nodes (vec (distinct (map node-key (get-in inputs [:cascade :nodes]))))
         :reader-seat seat
         :reader-family family
         :job-id job-id
         :at at
         :raw-sha256 (identity/sha256 reply)
         :kept (vec (:kept checked))
         :dropped (vec (:dropped checked))
         :status (or (:status checked) :checked)}))))

(defn- first-kept
  "The first reader's kept entries of CLICK-TEST by [row-id pattern]: from
  :record, or from every tied cascade's record in :records (an entry two
  cascades share is the same entry; the first is kept)."
  [click-test]
  (let [records (if (map? (:record click-test))
                  [(:record click-test)]
                  (filter map? (:records click-test)))]
    (reduce (fn [m entry]
              (let [k (node-key entry)]
                (if (contains? m k) m (assoc m k entry))))
            {} (mapcat :kept records))))

(def ^:private verdicts {"stood" :stood "refuted" :refuted})

(defn- occurrence
  "A pair, or {:why kw}, for one [row-id pattern] occurrence K."
  [k first-entry ref-entry run-id source]
  (let [fo (:outcome first-entry) ro (:outcome ref-entry)]
    (cond
      (nil? first-entry) {:why :first-not-kept}
      (= "not-testable" fo) {:why :first-not-testable}
      (nil? (verdicts fo)) {:why :first-not-kept}
      (nil? ref-entry) {:why :reference-not-kept}
      (= "not-testable" ro) {:why :reference-not-testable}
      (nil? (verdicts ro)) {:why :reference-not-kept}
      :else {:pair {:run-id run-id :row-id (first k) :pattern (second k)
                    :verdict (verdicts fo) :reference (verdicts ro)
                    :reference-source source}})))

(defn pairs
  "Join CLICK-TEST (one parsed :wm/click-test-v1 file) and REFERENCE-READ
  (reference-record's result) of the same run. FIRST-FAMILY is the model
  family of the click test's reader seat, given by the caller.

  {:status :ok :run-id :pairs [{:run-id :row-id :pattern :verdict :reference
  :reference-source \"<seat>/<family>/<job-id>\"}] :unpaired {why n}
  :reads {:first {:seat :family :at} :reference {:seat :family :job-id :at}}},
  one entry per occurrence the reference prompt asked about, in its order.
  :verdict is the click test's kept :outcome, :reference the reference's.
  Unpaired whys: :first-not-kept, :first-not-testable, :reference-not-kept,
  :reference-not-testable (the first reader's side is looked at first).

  Refusals: :not-a-click-test, :not-a-reference-read,
  :click-test-not-answered (with its :state), :run-id-mismatch,
  :no-first-family, :same-family-as-first-reader,
  :reference-is-first-reader."
  [click-test reference-read first-family]
  (cond
    (not (and (map? click-test) (= click-trial/click-test-schema (:schema click-test))))
    (refused :not-a-click-test)

    (not (and (map? reference-read) (= schema (:schema reference-read))))
    (refused :not-a-reference-read)

    (not= :answered (:state click-test))
    (refused :click-test-not-answered :state (:state click-test))

    (not= (:run-id click-test) (:run-id reference-read))
    (refused :run-id-mismatch :click-test (:run-id click-test)
             :reference (:run-id reference-read))

    (not (named? first-family))
    (refused :no-first-family)

    (= first-family (:reader-family reference-read))
    (refused :same-family-as-first-reader :family first-family)

    (= (:reader-seat click-test) (:reader-seat reference-read))
    (refused :reference-is-first-reader :reader-seat (:reader-seat click-test))

    :else
    (let [run-id (:run-id click-test)
          firsts (first-kept click-test)
          refs (into {} (map (juxt node-key identity)) (:kept reference-read))
          source (str (:reader-seat reference-read) "/" (:reader-family reference-read)
                      "/" (:job-id reference-read))
          results (map (fn [k] (occurrence k (get firsts k) (get refs k) run-id source))
                       (:nodes reference-read))]
      {:status :ok
       :run-id run-id
       :pairs (vec (keep :pair results))
       :unpaired (frequencies (keep :why results))
       :reads {:first {:seat (:reader-seat click-test) :family first-family
                       :at (or (:state-at click-test) (:at click-test))}
               :reference {:seat (:reader-seat reference-read)
                           :family (:reader-family reference-read)
                           :job-id (:job-id reference-read)
                           :at (:at reference-read)}}})))
