(ns futon2.aif.ticket-readiness-inputs-test
  "Ownership inputs pin who owns the ticket; the roster's byte pin is
  provenance, retained on the record and never compared."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.load-identity :as load-identity]
            [futon2.aif.ticket-readiness :as readiness]
            [futon2.aif.ticket-readiness-inputs :as inputs]))

(def ticket {:id "T-owned" :source {:path "tickets/T-owned.md"
                                    :sha256 (apply str (repeat 64 "a"))}
             :status-class :live :requisition {:absent true}})

(defn- snapshot
  "A pipeline snapshot whose Agency roster is AGENTS, byte-pinned the way
  fetch-pipeline-snapshot pins it (sha256 of the body)."
  [agents]
  (let [body (pr-str {:agents agents})]
    {:agency-source {:path "http://agency/api/alpha/agents"
                     :sha256 (load-identity/sha256 (.getBytes body "UTF-8"))}
     :agency {:agents agents}}))

(defn- read-inputs [agents]
  (inputs/ticket-readiness-input ticket (snapshot agents) {:ids #{}}))

(defn- roster
  "An owner of T-owned plus an idle bystander; N moves the activity counters
  and the owner's busy/idle status, nothing about ownership."
  [n]
  {:claude-4 {:ticket-id "T-owned" :session-id "s-4"
              :status (if (even? n) "busy" "idle")
              :invoke-quiet-ms (* 1000 n) :last-active (str "2026-12-12T20:00:0" n "Z")}
   :codex-9 {:session-id "s-9" :status "idle"
             :invoke-quiet-ms (+ 50000 n) :oldest-unconsumed-age-ms (* 7 n)
             :last-active (str "2026-12-12T19:00:0" n "Z")}})

(defn- provenance [value] (:observation-provenance (meta value)))

(deftest counters-and-status-do-not-move-the-inputs
  (let [a (read-inputs (roster 0)) b (read-inputs (roster 1))]
    (is (= {:state :active :owner {:agent-id "claude-4" :session-id "s-4"}}
           (:ownership-evidence a)))
    (is (= a b))
    (is (= (readiness/value-digest a) (readiness/value-digest b)))
    (testing "the roster pins are retained beside the inputs, and they differ"
      (is (string? (get-in (provenance a) [:agency-source :sha256])))
      (is (not= (provenance a) (provenance b))))))

(deftest a-change-of-owner-moves-the-inputs
  (testing ":unowned -> :active"
    (let [unowned (read-inputs (update (roster 0) :claude-4 dissoc :ticket-id))]
      (is (= {:state :unowned} (:ownership-evidence unowned)))
      (is (not= unowned (read-inputs (roster 0))))))
  (testing "another agent, same (absent) session: only :agent-id tells them apart"
    (let [owner (fn [id] {id {:ticket-id "T-owned" :session-id nil :status "idle"}})]
      (is (not= (read-inputs (owner :codex-1)) (read-inputs (owner :codex-2)))))))

(deftest an-unavailable-roster-is-not-unowned
  (let [unavailable (inputs/ticket-readiness-input
                     ticket {:agency-source nil :agency nil} {:ids #{}})
        unowned (read-inputs {})]
    (is (= {:state :unknown :reason :agency-evidence-unavailable}
           (:ownership-evidence unavailable)))
    (is (= {:state :unowned} (:ownership-evidence unowned)))
    (is (not= unavailable unowned))))

(deftest a-refresh-over-a-moving-roster-keeps-the-validator-assessment
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory
                      "ticket-readiness-inputs"
                      (make-array java.nio.file.attribute.FileAttribute 0)))
        manifest (.getPath (io/file dir "manifest.edn"))
        reads (atom 0)
        ;; Every read sees the counters moved; nothing about ownership changes.
        input-fn (fn [_t] (read-inputs (roster (swap! reads inc))))
        jobs (atom {})
        resolver #(get @jobs %)
        contacted (atom [])
        opts {:tickets [ticket] :manifest-path manifest :input-fn input-fn
              :contact-resolver resolver
              :prepare-fn (fn [t] {:target (:id t) :source (:source t)})
              ;; Stand-in contact: records the call, contacts no agent.
              :answer-fn (fn [proposal]
                           (swap! contacted conj (:target proposal))
                           (let [response {:job-id "job-T-owned" :seat "stand-in"
                                           :text "answer"}]
                             (swap! jobs assoc "job-T-owned"
                                    {:job-id "job-T-owned" :seat "stand-in"
                                     :result "answer"})
                             (assoc response :result-pin
                                    (readiness/retain-contact-result! manifest response))))
              :validate-fn (fn [t _ response]
                             {:increment :preparation
                              :increment-want [(:id t) :contract-present]
                              :contact-provenance (select-keys response
                                                               [:job-id :seat :result-pin])
                              :assessment {:classification :suitable}})
              :now-fn (constantly "2026-12-12T20:00:00Z")}
        result (readiness/refresh-one! opts)
        record (edn/read-string (slurp (get-in result [:record-pin :path])))
        later (read-inputs (roster 9))]
    (is (= ["T-owned"] @contacted))
    (is (= {:classification :suitable} (:assessment result)))
    (testing "the record retains the roster pin outside :inputs"
      (is (string? (get-in record [:observation-provenance :agency-source :sha256])))
      (is (not (contains? (:ownership-evidence (:inputs record)) :source))))
    (testing "a later read with changed counters still finds the entry current"
      (is (not= (provenance later) (:observation-provenance record)))
      (is (= ["T-owned"]
             (mapv :ticket-id
                   (:items (readiness/suitable-section
                            (readiness/read-manifest manifest)
                            {"T-owned" later} resolver))))))))

(defn- refresh-over
  "One refresh-one! of T-owned with a stand-in contact (no agent called) and
  INPUT-FN; ON-CONTACT runs inside the stand-in contact.  Returns the result,
  the retained record and the manifest entry."
  [input-fn on-contact]
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory
                      "ticket-readiness-override"
                      (make-array java.nio.file.attribute.FileAttribute 0)))
        manifest (.getPath (io/file dir "manifest.edn"))
        jobs (atom {})
        result (readiness/refresh-one!
                {:tickets [ticket] :manifest-path manifest :input-fn input-fn
                 :contact-resolver #(get @jobs %)
                 :prepare-fn (fn [t] {:target (:id t) :source (:source t)})
                 :answer-fn (fn [_proposal]
                              (on-contact)
                              (let [response {:job-id "job-T-owned" :seat "stand-in"
                                              :text "answer"}]
                                (swap! jobs assoc "job-T-owned"
                                       {:job-id "job-T-owned" :seat "stand-in"
                                        :result "answer"})
                                (assoc response :result-pin
                                       (readiness/retain-contact-result!
                                        manifest response))))
                 :validate-fn (fn [t _ response]
                                {:increment :preparation
                                 :increment-want [(:id t) :contract-present]
                                 :contact-provenance (select-keys
                                                      response [:job-id :seat :result-pin])
                                 :assessment {:classification :suitable}})
                 :now-fn (constantly "2026-12-12T21:00:00Z")})]
    {:result result
     :record (edn/read-string (slurp (get-in result [:record-pin :path])))
     :entry (first (:entries (readiness/read-manifest manifest)))}))

(deftest an-inputs-changed-override-keeps-what-moved-and-what-it-replaced
  (let [contacted? (atom false)
        reads (atom [])
        ;; The requisition moves during the contact; the roster counters move
        ;; on every read, which is provenance only.
        input-fn (fn [_t]
                   (let [requisition (if @contacted? {:state :in-progress} {:absent true})
                         value (inputs/ticket-readiness-input
                                (assoc ticket :requisition requisition)
                                (snapshot (roster (count @reads))) {:ids #{}})]
                     (swap! reads conj value)
                     value))
        {:keys [record entry]} (refresh-over input-fn #(reset! contacted? true))
        ;; The last two reads are refresh-one!'s before and after.
        [before after] (take-last 2 @reads)
        change (:inputs-change record)]
    (is (= {:classification :unknown :reason :inputs-changed-during-contact}
           (:assessment record) (:assessment entry)))
    (is (= [:operator-evidence] (:changed-keys change)))
    (is (= (readiness/value-digest before) (:before-identity change)))
    (is (= before (:before-inputs change)))
    (is (= (provenance before) (:before-provenance change)))
    (is (= after (:inputs record)))
    (is (= {:classification :suitable} (:overridden-assessment record)))
    (testing "the manifest entry gains nothing; its identity is the after read"
      (is (not-any? #(contains? entry %) [:inputs-change :overridden-assessment]))
      (is (= (readiness/value-digest after) (:input-identity entry))))))

(deftest equal-reads-keep-todays-record-shape
  (let [{:keys [record entry]} (refresh-over (fn [_t] (read-inputs (roster 0)))
                                                (constantly nil))]
    (is (= {:classification :suitable} (:assessment record) (:assessment entry)))
    (is (not-any? #(contains? record %) [:inputs-change :overridden-assessment]))))
