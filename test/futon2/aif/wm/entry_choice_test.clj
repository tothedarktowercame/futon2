(ns futon2.aif.wm.entry-choice-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.flight]
            [futon2.aif.flight-driver]
            [futon2.aif.flight-runner]
            [futon2.aif.progress-read]
            [futon2.aif.token-belief-predecessor]
            [futon2.aif.mission-registry :as registry]
            [futon2.aif.substrate :as substrate]
            [futon2.aif.wm.mission-field :as mission-field]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.outer-select :as outer]
            [futon2.aif.task-execution-evidence :as evidence]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.aif.wm.entry-choice :as choice]
            [futon2.aif.wm.entry-field :as field]))

;; Synthetic K64 result for the mechanism tests only.
(def pins {:mission-sha256 "fixture-mission"
           :edges [{:benefit "fixture-benefit" :builds "fixture-build" :of "fixture-of"}]})
(def fixture
  {:status :ok :entries [{:id "M-x" :tag :admitted} {:id "M-y" :tag :admitted}]
   :counts {:admitted 2 :selectable 1}
   :rows [{:id "M-x" :pins pins} {:id "M-y" :pins pins :delivered true}]
   :selectable #{"M-x"} :pins {:p1 {"M-x" {:status :ok} "M-y" {:status :ok}}}})

(def matching {:mission "M-x" :mission-sha (:mission-sha256 pins)
               :benefit-pins (:edges pins) :field-run fixture})

(deftest synthetic-choice-check
  (is (= {:status :ok} (choice/choice-ok? fixture matching)))
  (let [other-read (into {} fixture)]
    (is (= fixture other-read))
    (is (not (identical? fixture other-read)))
    (doseq [[detail candidate] [[:no-choice nil]
                                [:not-selectable (assoc matching :mission "M-y")]
                                [:mission-sha-mismatch (assoc matching :mission-sha "different")]
                                [:benefit-pins-mismatch (assoc-in matching [:benefit-pins 0 :of] "different")]
                                [:other-field-read (assoc matching :field-run other-read)]]]
      (is (= {:status :refused :reason :no-entry-field-choice :detail detail}
             (choice/choice-ok? fixture candidate))))))

(def expected-details
  {:detail :no-layer-1-chooser :futon0-sha "fixture-head"
   :counts {:ids 2 :admitted 2 :selectable 1 :selectable-with-p1 1}})

(defn- check-ingress [opts invoke reason]
  (let [calls (atom [])
        record (fn [key value]
                 (fn [& _] (swap! calls conj key) value))
        result (with-redefs-fn
                 {#'runner/emit-phase! (constantly nil)
                  #'registry/refresh-mission-substrate! (record :refresh {:status :established})
                  #'field/read-field! (fn [] (swap! calls conj :read) fixture)
                  #'evidence/observe-repo-head (record :head {:head "fixture-head"})
                  #'runtime/select-outer-action (record :old-selection {:task {:id "M-x"}})
                  #'outer/select (record :outer-select {:task {:id "M-x"}})
                  #'runtime/trial-click! (record :continuation {})
                  #'runtime/find-giraffe-run (record :giraffe nil)
                  #'runtime/run-ordinary-opportunity-with-task! (record :task-runner {})
                  #'runner/run-opportunity! (record :runner {})
                  #'runtime/retain-selection! (record :retained {})}
                 #(invoke opts))]
    (is (= {:status :refused :reason reason
            :details (if (= reason :layer-1-handoff-unbuilt)
                       (dissoc expected-details :detail)
                       expected-details)}
           result))
    (is (= [:refresh :read :head] @calls))))

(deftest ordinary-ingress-refuses-every-source
  (doseq [[label opts] [["caller task" {:task {:id "M-x"}}]
                        ["hand-placed flight" {:flight {:target "M-x"}}]
                        ["old selection" {:outer/selection {:task "M-x" :status :chosen}}]
                        ["forged choice" {:entry-field/choice matching}]
                        ["open trial" {:outer/trial {:epoch 2 :trial-id "trial-x"}}]
                        ["caller cannot suppress refresh" {:preclick/preview? true
                                                           :refresh-fn (constantly nil)}]]]
    (testing label
      (check-ingress opts #'runtime/run-ordinary-opportunity-impl! :no-entry-field-choice))))

(deftest flight-route-removed
  (is (nil? (io/resource "futon2/aif/mission_wants_view.clj")))
  (doseq [sym '[futon2.aif.flight-driver/run-flight!
                futon2.aif.flight-driver/read-only!
                futon2.aif.flight-runner/read-fn
                futon2.aif.flight-runner/read-one
                futon2.aif.flight-runner/answered
                futon2.aif.flight-runner/evidence-sha
                futon2.aif.flight-runner/click-summary
                futon2.aif.flight-runner/record-summary
                futon2.aif.flight-runner/run-record-failure
                futon2.aif.flight-runner/latest-displacement
                futon2.aif.flight-runner/http-click-availability-fn
                futon2.aif.mission-wants-view/mission-wants-view
                futon2.aif.mission-wants-view/seam-path-for
                futon2.aif.mission-wants-view/recording-observe
                futon2.aif.mission-wants-view/stated-of
                futon2.aif.token-belief-predecessor/inspect-trace
                futon2.aif.progress-read/flight-clicks
                futon2.aif.progress-read/check-flight-file
                futon2.aif.progress-read/produced-for
                futon2.aif.progress-read/malformed!
                futon2.aif.flight-runner/http-click-fn
                futon2.aif.flight-runner/click-fn
                futon2.aif.flight/choose-target
                futon2.aif.flight/concrete-repair-proposal?
                futon2.aif.flight/run!
                futon2.aif.flight/judge-opts
                futon2.aif.flight/aborted-flight]]
    (is (nil? (resolve sym)) (str sym)))
  (check-ingress {:flight {:target "M-x" :wants [:w]}}
                 #'runtime/run-ordinary-opportunity-impl! :no-entry-field-choice))

(deftest direct-task-route-removed
  (is (nil? (resolve 'futon2.aif.full-loop-runtime/direct-task-entry)))
  (is (not (contains? runner/want-operating-conditions :direct-task-has-no-outer-selection)))
  (check-ingress {:task {:id "M-x"}} #'runtime/run-ordinary-opportunity-impl!
                 :no-entry-field-choice))

(deftest valid-choice-stops-before-handoff
  (with-redefs [choice/layer-1-choice (fn [field] (assoc matching :field-run field))]
    (check-ingress {:task {:id "M-x"}} #'runtime/run-ordinary-opportunity-impl!
                   :layer-1-handoff-unbuilt)))

(deftest retry-reads-the-field-again
  (with-redefs [debugger/attached? (constantly true)
                debugger/stoppable-failure? (constantly true)
                debugger/await-restart! (constantly {:action :retry})]
    (check-ingress {:task {:id "M-x"}}
                   #(#'runtime/outer-selection-failure % (ex-info "retry" {}))
                   :no-entry-field-choice)))

(deftest chooser-must-return-a-choice-from-this-read
  (with-redefs [field/read-field! #(into {} fixture)
                evidence/observe-repo-head (constantly {:head "fixture-head"})
                choice/layer-1-choice (constantly matching)]
    (is (= :other-field-read (:detail (choice/entry-choice! {}))))))

(defn- with-stale-mission [check]
  ;; Exercise the real file scanner, upsert, read-back verification and K31.
  ;; The only store is this atom. The graph and HEAD are fixture readings.
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "k72b-registry" (make-array java.nio.file.attribute.FileAttribute 0)))
        repo (io/file root "primary")
        file (io/file repo "holes" "M-stale.md")
        store (atom nil)
        refresh registry/refresh-mission-substrate!
        read-field field/read-field!
        calls (atom [])
        phases (atom [])
        stored-sha #(get-in @store [:entity/props :provenance/sha256])]
    (try
      (.mkdirs (io/file repo ".git"))
      (io/make-parents file)
      (spit file "# Stale\n\nStatus: ACTIVE\n\n- [ ] residual work\n")
      (with-redefs-fn
        {#'registry/default-code-root (str root)
         #'substrate/entities-by-type (fn [& _] (if @store [@store] []))
         #'substrate/put-doc! (fn [doc & _] (reset! store doc))
         #'field/read-graph (constantly {:status :ok :readings {}})
         #'evidence/observe-repo-head (constantly {:head "fixture-head"})
         #'runner/emit-phase! (fn [_ _ event] (swap! phases conj ((juxt :phase :transition) event)))
         #'registry/refresh-mission-substrate!
         (fn []
           (swap! calls conj :refresh)
           (refresh {:code-root (str root)}))
         #'field/read-field!
         (fn []
           (let [sha (stored-sha)
                 field (read-field)]
             (swap! calls conj [:field sha (get-in field [:entries 0 :tag])])
             field))}
        (fn []
          (refresh {:code-root (str root)})
          (spit file "\n- [ ] new work\n" :append true)
          (let [projection (mission-field/project-field
                            (registry/load-missions-from-files (str root))
                            (registry/load-missions))
                entry (first (:entries projection))]
            (is (= ["M-stale" :stored-differs] ((juxt :id :tag) entry)))
            (check {:calls calls :phases phases :store store
                    :old-sha (stored-sha) :new-sha (get-in entry [:source :sha256])}))))
      (finally
        (doseq [path (reverse (file-seq root))]
          (io/delete-file path))))))

(deftest stale-row-refreshed-before-field
  (with-stale-mission
    (fn [{:keys [calls phases old-sha new-sha]}]
      (is (not= old-sha new-sha))
      (let [result (#'runtime/run-ordinary-opportunity-impl! {})]
        (is (= :no-entry-field-choice (:reason result)))
        (is (= [:refresh [:field new-sha :admitted]] @calls))
        (is (= [[:refresh :start] [:refresh :end] [:field :start] [:field :end]]
               @phases))))))

(deftest failed-refresh-refuses-without-field
  (with-stale-mission
    (fn [{:keys [calls phases new-sha]}]
      ;; A store that acknowledges writes but retains the old revision fails
      ;; the real registry's two-pass verification.
      (with-redefs [substrate/put-doc! (fn [doc & _] doc)]
        (let [result (#'runtime/run-ordinary-opportunity-impl! {})
              details (:details result)]
          (is (= :refused (:status result)))
          (is (= :mission-substrate-freshness-unestablished (:reason result) (:kind details)))
          (is (= 1 (:scanned details)))
          (is (= new-sha (get-in details [:stale 0 :expected :sha256])))
          (is (= [:refresh] @calls))
          (is (= [[:refresh :start] [:refresh :end]] @phases)))))))

(deftest retry-refreshes-once-per-attempt
  (with-stale-mission
    (fn [{:keys [calls new-sha]}]
      (let [opts {:run-id "fixture-run"}]
        (#'runtime/run-ordinary-opportunity-impl! opts)
        (with-redefs [debugger/attached? (constantly true)
                      debugger/stoppable-failure? (constantly true)
                      debugger/await-restart! (constantly {:action :retry})]
          (#'runtime/outer-selection-failure opts (ex-info "retry" {})))
        (is (= [:refresh [:field new-sha :admitted]
                :refresh [:field new-sha :admitted]] @calls))))))

(deftest preview-reports-stale-ids-without-writing
  (with-stale-mission
    (fn [{:keys [calls phases store old-sha]}]
      (let [before @store
            result (runtime/preview-author-reach {})]
        (is (= {:status :not-run :reason :preview-does-not-write
                :stored-differs-ids ["M-stale"]}
               (:registry-refresh result)))
        (is (= [[:field old-sha :stored-differs]] @calls))
        (is (empty? @phases))
        (is (identical? before @store))))))

(deftest preview-retains-k31-tags-when-links-are-unread
  (with-stale-mission
    (fn [{:keys [calls old-sha]}]
      (with-redefs-fn {#'field/read-graph (constantly {:status :incomplete})}
        (fn []
          (let [result (runtime/preview-author-reach {})]
            (is (= ["M-stale"] (get-in result [:registry-refresh :stored-differs-ids])))
            (is (= [[:field old-sha :stored-differs]] @calls))))))))
