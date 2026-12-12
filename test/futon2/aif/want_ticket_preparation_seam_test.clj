(ns futon2.aif.want-ticket-preparation-seam-test
  "Ticket preparation build 2 (claude-11, 2026-12-12): the seam in
  run-want-selection. A selected ticket with one suitable :preparation row is
  read through its derived text (the ticket's prose, every checkbox row
  removed, the increment-want as the one open row); after-selection runs
  unchanged over that text and binds; the bound policy is checked against
  want-ticket-preparation/preparation-policy and the action carries the
  readiness row and its locator.

  Real here: run-want-selection, ticket-preparation-inputs, the readiness
  manifest read (a fixture manifest at :ticket-readiness-manifest-path, in a
  temp dir), want-execution/after-selection (publication, square authoring
  by the answer function, scoring, binding), want-test-history over the
  checked-in records file test/resources/wm/want-test-history/records.edn,
  validate-want-score! and validate-want-execution!. Stubbed: the
  live-source input builders (given directly, as
  want-after-selection-click-test does), the recruitment read (a reader
  seat) and the current readiness inputs (the build-1 fixture).

  Build 4 (claude-11's ruling, E-final-plop): a ticket with no suitable
  :preparation row takes the ordinary path only when the manifest holds a
  current suitable :implementation row for it; otherwise it refuses typed,
  :ticket-not-ready (carrying its entries' classification and reason, or
  :unassessed) or :ticket-readiness-manifest-absent."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.action-identity :as action-identity]
            [futon2.aif.hermetic-repair-fixture :as hermetic]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.mission-hole-wants :as mission-hole-wants]
            [futon2.aif.outer-select :as outer-select]
            [futon2.aif.row-id :as row-id]
            [futon2.aif.ticket-readiness :as readiness]
            [futon2.aif.want-execution :as want-execution]
            [futon2.aif.want-recruitment-reading :as recruitment]
            [futon2.aif.want-ticket-preparation :as prep]
            [futon2.aif.want-ticket-preparation-test :as build-1]
            [futon2.aif.wm.selection-cascade-identity :as cascade-identity]
            [futon2.test-support.runner-fixture :as fixture])
  (:import [java.time Instant]))

(use-fixtures :once hermetic/with-hermetic-stores fixture/with-hermetic-traces)

(def target "T-fixture-1")

;; The ticket's own text: prose, two checkbox rows (one open, one ticked), a
;; plain bullet and an indented checkbox. Only the two column-0 checkbox
;; lines are rows (mission-hole-wants/checkbox-rows).
(def ticket-text
  (str "# T-fixture-1\n\n"
       "Make the fixture ticket's contract explicit.\n\n"
       "- [ ] implement the fixture change\n"
       "- [x] read the fixture source\n"
       "- a plain bullet, kept\n"
       "  - [ ] an indented checkbox, kept\n\n"
       "## Scope\n\nOnly the fixture.\n"))

;; Patterns recruited for the increment-want. Two appear in records.edn's
;; history (snatch/... stood once, apparatus/... refuted once), so the
;; history moves G.
(def patterns ["snatch/mark-without-force" "apparatus/derived-views-cached-by-sidecar"])

(def history-records
  (edn/read-string (slurp "test/resources/wm/want-test-history/records.edn")))

(defn- temp-dir [name]
  (.toFile (java.nio.file.Files/createTempDirectory
            name (make-array java.nio.file.attribute.FileAttribute 0))))

(defn- pattern-text [id]
  (str "@flexiarg " id "\n@title " id "\n! conclusion: test\n"
       "  + IF: the ticket is open\n"
       "  + HOWEVER: its contract is not written\n"
       "  + THEN: write the contract\n"
       "  + BECAUSE: preparation comes first\n"))

(defn- inputs [text & [manifest]]
  (let [root (temp-dir "ticket-prep-seam-")
        library (io/file root "library")
        proposals (io/file root "proposals")
        ticket (io/file root "T-fixture-1.md")
        manifest-file (io/file root "wm-ticket-readiness" "manifest.edn")
        script (io/file root "because_search.py")]
    (.mkdirs proposals)
    (spit ticket text)
    (spit script "# stub\n")
    (io/make-parents manifest-file)
    (spit manifest-file (pr-str (or manifest (build-1/staged-manifest))))
    (doseq [p patterns]
      (let [f (io/file library (str p ".flexiarg"))]
        (.mkdirs (.getParentFile f))
        (spit f (pattern-text p))))
    {:mission-id target :mission-text text
     :source-path (str ticket) :library-commit "fixture"
     :library-root library :proposal-dirs [proposals]
     :manifest-dir (io/file root "manifests") :proposals-dir proposals
     :target-reading-root (io/file root "readings")
     :occurrence-square-root (io/file root "squares")
     :search {:script script :library-root library :proposal-dirs [proposals]}
     :author "test-author"
     :ticket-readiness-manifest-path (str manifest-file)
     :ticket-readiness-inputs-fn (fn [_] build-1/inputs-by-id)
     :ticket-readiness-contact-resolver @#'build-1/contact-resolver
     :test-history-records history-records
     :q6/predecessor {:status :absent :reason :no-earlier-started-run}
     :r20/makeup {:precision-iterations 1 :makeup/sha256 "fixture"}}))

(defn- recruitment-for
  "The reader seat's recruitment of PATTERNS on every open row of the text it
  is given, keyed by row-id, as want-recruitment-reading returns it."
  [{:keys [mission-text]}]
  (let [open (filterv #(= :open (:stated %))
                      (mission-hole-wants/checkbox-rows target mission-text))]
    {:manifest
     {:record {:schema :wm/want-recruitment-v1 :target target
               :mission-sha256 (identity/sha256 (.getBytes ^String mission-text "UTF-8"))
               :library-commit "fixture"
               :wants (mapv (fn [{:keys [line text]}]
                              {:row line :row-id (row-id/row-id target text)
                               :recruited (mapv (fn [p] {:pattern p :relation "explains-why-open"
                                                         :judgement "strong"
                                                         :because "preparation comes first"
                                                         :why "open" :test "run it"})
                                                patterns)})
                            open)}
      :candidates (into {} (map (fn [{:keys [text]}]
                                  [(row-id/row-id target text)
                                   (mapv (fn [p] {:pattern p :pool "library"
                                                  :because "preparation comes first"})
                                         patterns)]))
                        open)}}))

(defn- answer-fn [{:keys [target analysis-digest occurrences]}]
  {:schema "wm/occurrence-square-maps-v2" :target target
   :analysis_digest analysis-digest
   :entries
   (mapv (fn [{:keys [occurrence-id]}]
           {:occurrence_id occurrence-id
            :I1 {:element "open ticket" :source "ticket prose"}
            :I2 {:element "no contract" :source "readiness row"}
            :G {:element "write the contract" :source "pattern ground"}
            :B {:element "contract present" :source "pattern then"}})
         occurrences)})

(defn- outer-selection [run-id]
  (let [base {:cascade-id "outer/c1"
              :cascade-digest "outer-digest"
              :chosen-class {:id "chosen"}
              :selection {:selected {:target target}}
              :run-id run-id
              :completed-at (str (.minusSeconds (Instant/now) 5))}]
    (assoc base :enactment
           {:mode :implementation
            :outer-cascade-id "outer/c1"
            :selection-sha (outer-select/enactment-selection-sha base)})))

(defn- run-seam!
  "run-want-selection over IN with the reader stubbed; returns the result
  (or {:thrown ex-data}) and the texts recruitment was given."
  [in & [extra-redefs]]
  (let [read-texts (atom [])
        run-id "ticket-prep-seam"
        opts {:run-id run-id}]
    (with-redefs-fn
      (merge {#'runner/want-mission-inputs (fn [_ _] (dissoc in :author))
              #'runner/want-recruitment-inputs (fn [_] {})
              #'runner/want-authoring-inputs (fn [_] {:author (:author in) :answer-fn answer-fn})
              #'recruitment/read-recruitment!
              (fn [ropts]
                (swap! read-texts conj (:mission-text ropts))
                (recruitment-for ropts))}
             extra-redefs)
      (fn []
        {:result (try (runner/run-want-selection
                       (merge opts (select-keys in [:test-history-records]))
                       (outer-selection run-id))
                      (catch clojure.lang.ExceptionInfo e {:thrown (ex-data e)}))
         :read-texts @read-texts}))))

(deftest the-derived-text-keeps-the-prose-and-has-one-row
  (let [manifest (build-1/staged-manifest)
        row (:row (prep/preparation-row {:id target} manifest
                                        {:current-inputs build-1/inputs-by-id
                                         :contact-resolver @#'build-1/contact-resolver}))
        want (:increment-want row)
        text (runner/ticket-preparation-text target ticket-text want)
        rows (mission-hole-wants/checkbox-rows target text)]
    (is (= 1 (count rows)) "exactly one row, open or ticked")
    (is (= :open (:stated (first rows))))
    (is (= (prep/want-row-id target want) (row-id/row-id target (:text (first rows))))
        "its row-id is build 1's want-row-id")
    (is (= ["# T-fixture-1" "Make the fixture ticket's contract explicit."
            "- a plain bullet, kept" "  - [ ] an indented checkbox, kept" "## Scope"
            "Only the fixture."]
           (filterv #(and (seq %) (not= (:text (first rows)) %)) (str/split-lines text)))
        "the prose, the plain bullet and the indented checkbox stay; both checkbox rows go")))

(deftest a-ticket-with-a-preparation-row-binds-the-preparation-policy
  (let [in (inputs ticket-text)
        {:keys [result read-texts]} (run-seam! in)
        entry (:entry result)
        action (:action entry)
        manifest (edn/read-string (slurp (:ticket-readiness-manifest-path in)))
        row (:row (prep/preparation-row {:id target} manifest
                                        {:current-inputs build-1/inputs-by-id
                                         :contact-resolver @#'build-1/contact-resolver}))
        want (:increment-want row)
        derived (runner/ticket-preparation-text target ticket-text want)
        history (:test-history (runner/want-test-history {:test-history-records history-records}))]
    (is (nil? (:thrown result)) (pr-str (:thrown result)))
    (testing "the seats read the derived text"
      (is (= [derived] read-texts)))
    (testing "the bound entry is the preparation policy over the recruited patterns"
      (let [policy (prep/preparation-policy {:id target} manifest
                                            {:current-inputs build-1/inputs-by-id
                                             :contact-resolver @#'build-1/contact-resolver
                                             :regularities (mapv :pattern (:nodes action))
                                             :test-history history})]
        (is (= (set patterns) (set (map :pattern (:nodes action)))))
        (is (= (get-in policy [:cascade :id]) (:id action)))
        (is (= (get-in policy [:score :G]) (:controller-score entry)))
        (is (seq history) "the history is the records file's, not empty")))
    (testing "the action carries the readiness row and its locator"
      (is (= row (:ticket-readiness action)))
      (is (= [want] (:want action)))
      (is (= {want (:increment-locator row)} (:observation-locators action))))
    (testing "the derived text's pin sits beside the excerpt digest"
      (is (= {:sha256 (action-identity/sha256 derived) :source-path (:source-path in)
              :source-sha256 (action-identity/sha256 ticket-text)}
             (get-in entry [:reading-pin :derived-text])))
      (is (string? (get-in entry [:reading-pin :excerpt-digest]))))
    (testing "the runner's validators pass"
      (is (= entry (runner/validate-want-score! {:test-history history} entry)))
      (let [ready {:status :cascade-ready
                   :cascade-digest (get-in entry [:canonical-cascade :digest])}]
        (is (= ready (runner/validate-want-execution! entry ready)))))
    (testing ":ticket-readiness, :want and :observation-locators are outside the canonical digest"
      ;; bind-entry rebuilds the digest from the decorated entry and refuses
      ;; :identity-forged if it differs from the one the action carries
      (let [rebound (cascade-identity/bind-entry
                     entry #(@#'want-execution/readings % (:reading-pin entry)))]
        (is (nil? (:refusal rebound)) (pr-str (:refusal rebound)))
        (is (= (get-in entry [:canonical-cascade :digest]) (:digest rebound)))))))

(deftest a-non-ticket-target-is-untouched
  (is (= {} (runner/ticket-preparation-inputs
             {:mission-id "M-test" :mission-text "# M-test\n\n- [ ] a row\n"
              :ticket-readiness-inputs-fn (fn [_] (throw (ex-info "must not read" {})))}))))

;; build 4: a ticket with no suitable :preparation row

(defn- update-entry
  "MANIFEST with TICKET-ID's entry passed through F (nil drops it)."
  [manifest ticket-id f]
  (update manifest :entries
          (fn [es] (into [] (keep #(if (= ticket-id (:ticket-id %)) (f %) %)) es))))

(defn- implementation-ready-manifest
  "The staged manifest with T-fixture-1's entry restated as a current
  suitable :implementation row: its assessment record is re-staged with
  :increment :implementation and the entry pinned to it, so suitable-section
  admits it as current."
  []
  (let [manifest (build-1/staged-manifest)
        entry (first (filter #(= target (:ticket-id %)) (:entries manifest)))
        record (-> (edn/read-string (slurp (get-in entry [:assessment-pin :path])))
                   (assoc :increment :implementation)
                   (assoc-in [:assessment :increment] :implementation))
        f (io/file (temp-dir "ticket-impl-ready-") "assessment-implementation.edn")]
    (spit f (str (pr-str record) "\n"))
    (update-entry manifest target
                  #(assoc % :increment :implementation
                          :assessment (:assessment record)
                          :assessment-pin (readiness/file-pin f)))))

(def ^:private prep-inputs
  {:current-inputs build-1/inputs-by-id
   :contact-resolver @#'build-1/contact-resolver})

(deftest an-implementation-ready-ticket-takes-the-ordinary-path
  (let [manifest (implementation-ready-manifest)
        {:keys [result read-texts]} (run-seam! (inputs ticket-text manifest))
        action (get-in result [:entry :action])]
    (is (= :no-suitable-row (:kind (prep/preparation-row {:id target} manifest prep-inputs)))
        "premise: no suitable :preparation row")
    (is (= [{:ticket-id target :increment :implementation}]
           (into [] (comp (filter #(= target (:ticket-id %)))
                          (map #(select-keys % [:ticket-id :increment])))
                 (:items (readiness/suitable-section
                          manifest build-1/inputs-by-id @#'build-1/contact-resolver))))
        "premise: the ticket's one current suitable row is :implementation")
    (is (nil? (:thrown result)) (pr-str (:thrown result)))
    (is (= [ticket-text] read-texts) "the seats read the ticket's own text")
    (is (map? action))
    (is (not (contains? action :ticket-readiness)))))

(deftest an-unknown-entry-refuses-not-ready-with-its-classification-and-reason
  (let [manifest (update-entry (build-1/staged-manifest) target
                               #(assoc % :assessment
                                       {:classification :unknown
                                        :reason :inputs-changed-during-contact}))
        {:keys [result read-texts]} (run-seam! (inputs ticket-text manifest))
        thrown (:thrown result)]
    (is (= :want-execution/ticket-not-ready (:failure-kind thrown)) (pr-str thrown))
    (is (= target (:ticket-id thrown)))
    (is (= [{:increment :preparation :increment-id :p1
             :classification :unknown :reason :inputs-changed-during-contact}]
           (:assessments thrown))
        ":unknown is carried as it stands, with its reason")
    (is (= :inputs-changed-during-contact (get-in thrown [:assessments 0 :reason])))
    (is (= [] read-texts) "no seat reads a ticket that is not ready")))

(deftest a-not-suitable-entry-refuses-not-ready
  ;; T-fixture-2's row is :not-suitable (operator gate)
  (let [in (assoc (inputs ticket-text) :mission-id "T-fixture-2")
        thrown (try (runner/ticket-preparation-inputs in) nil
                    (catch clojure.lang.ExceptionInfo e (ex-data e)))]
    (is (= :no-suitable-row
           (:kind (prep/preparation-row {:id "T-fixture-2"} (build-1/staged-manifest)
                                        prep-inputs))))
    (is (= :want-execution/ticket-not-ready (:failure-kind thrown)))
    (is (= [{:increment :preparation :increment-id :p1
             :classification :not-suitable :reason :operator-gate}]
           (:assessments thrown)))))

(deftest a-ticket-with-no-entry-refuses-unassessed
  (let [manifest (update-entry (build-1/staged-manifest) target (constantly nil))
        {:keys [result read-texts]} (run-seam! (inputs ticket-text manifest))
        thrown (:thrown result)]
    (is (= :want-execution/ticket-not-ready (:failure-kind thrown)) (pr-str thrown))
    (is (= :unassessed (:assessments thrown)))
    (is (= [] read-texts))))

(deftest an-absent-manifest-refuses-typed-with-its-path
  (let [in (inputs ticket-text)
        absent (str (io/file (temp-dir "ticket-no-manifest-") "manifest.edn"))
        {:keys [result read-texts]} (run-seam! (assoc in :ticket-readiness-manifest-path absent))
        thrown (:thrown result)]
    (is (= :want-execution/ticket-readiness-manifest-absent (:failure-kind thrown))
        (pr-str thrown))
    (is (= absent (:path thrown)))
    (is (= [] read-texts))))

(deftest a-bound-policy-that-differs-refuses-typed
  ;; G altered after binding: the check against the policy refuses
  (let [in (inputs ticket-text)
        real-after want-execution/after-selection
        {:keys [result]} (run-seam! in {#'want-execution/after-selection
                                   (fn [o s]
                                     (let [r (real-after o s)]
                                       (cond-> r (:entry r)
                                               (update-in [:entry :controller-score] + 0.5))))})]
    (is (= :want-execution/ticket-preparation-policy-mismatch
           (get-in result [:thrown :failure-kind])))
    (is (= {:status true :id true :nodes true :G false}
           (get-in result [:thrown :checks])))))
