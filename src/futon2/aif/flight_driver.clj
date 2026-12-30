(ns futon2.aif.flight-driver
  "Inspect a chosen mission or request its readings with --read.
  Supply --chosen-target, --seat, --repo and --path. The read step publishes
  validated readings. The default prints the inspection only."
  (:require [clojure.edn]
            [clojure.pprint :as pp]
            [clojure.string :as str]
            [futon2.aif.live-cascade-values :as live-values]
            [futon2.aif.flight :as flight]
            [futon2.aif.flight-runner :as fr]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.mission-reading :as reading]
            [futon2.aif.want-interpretation :as wi]
            [futon2.aif.wm.construction-inputs :as wm-inputs])
  (:import [java.util UUID])
  (:gen-class))

(def refused-seats
  "Seats that must never answer a flight's requests: kimi-1 is claude-1's
  turn-analysis delegate."
  #{"kimi-1"})

(defn parse-args [args]
  (loop [xs args out {}]
    (if-let [[x & more] (seq xs)]
      (cond
        (or (#{"--run" "--target"} x) (not (str/starts-with? x "--")))
        (throw (ex-info "Unsupported flight argument" {:arg x}))
        (= "--read" x) (recur more (assoc out :read? true))
        :else (let [[v & rest] more]
                (when-not v (throw (ex-info (str x " needs a value") {:arg x})))
                (recur rest (assoc out (keyword (subs x 2)) v))))
      out)))

(defn resolve-target
  "Read the operator-supplied target for inspection. No selector supplies it
  since K73, so it is labelled :operator-supplied, not :chosen."
  [{:keys [chosen-target draw-seed field-entry target-selection]}]
  (when-not (and (string? chosen-target) (not (str/blank? chosen-target)))
    (throw (ex-info "missing target" {:missing :target})))
  (cond-> {:target chosen-target :target-source :operator-supplied
           :draw-seed (if (some? draw-seed) draw-seed {:absent :no-draw-seed})}
    (some? target-selection) (assoc :target-selection target-selection)
    field-entry (assoc :field-entry field-entry)))

(defn- check-args! [{:keys [seat repo path] :as opts}]
  (resolve-target opts)
  (doseq [[k v] {:seat seat :repo repo :path path}]
    (when (str/blank? v) (throw (ex-info (str "missing " (name k)) {:missing k}))))
  (when (refused-seats seat)
    (throw (ex-info (str seat " may not answer flight requests (claude-1's delegate)")
                    {:refused-seat seat}))))

(defn- flight-for [{:keys [repo path lifecycle-repo lifecycle-path read-text code-root observe id store] :as opts}]
  (flight/start (resolve-target opts)
                (cond-> {:kind :a-exits :repo repo :path path :store (or store wi/default-store)}
                  lifecycle-path (assoc :lifecycle {:repo (or lifecycle-repo repo) :path lifecycle-path})
                  read-text (assoc :read-text read-text)
                  code-root (assoc :code-root code-root)
                  observe (assoc :observe observe))
                {:id id}))

(defn resolved-steps
  "Inspect the configured steps (M-wm-wiring WM-DRIVER-I),
  from the parsed OPTS; a flag not given is a typed absence, never a default
  standing in for it."
  [{:keys [checker bb library-root field-entry cascades dispatch-seat step-deadline-ms] :as opts}]
  {:checker (or checker {:absent :no-wc-checker-configured})
   :bb (or bb {:absent :not-given :runs "bb"})
   :library-root (or library-root {:absent :not-in-flight-opts})
   :field-entry (or field-entry {:absent :no-field-entry})
   :cascades (or cascades {:absent :no-cascades-dir})
   :quotes {:absent :no-quotes}
   :dispatch-step (if dispatch-seat
                    {:via "flight-runner/agency-dispatch-step!" :seat dispatch-seat
                     :deadline (if step-deadline-ms
                                 {:ms step-deadline-ms :source :flight-option}
                                 {:absent :no-step-deadline})}
                    {:absent :no-dispatch-configured})
   ;; WM-CAST-I: inspect supplied seats
   :cast (fr/click-cast opts)
   :enact "flight-runner/enact-fn over the click's run record (observe-publication-fn inside it)"
   :wc "flight-runner/wc-verdict-fn with the checker and bb"})

(defn plan
  "Inspect the chosen mission as data. OPTS: parsed args plus
  :sources (the tick's declared sources) and, for tests, :read-text,
  :observe and :id."
  [opts]
  (let [{:keys [seat store sources id]} opts
        target (:target (resolve-target opts))
        store (or store wi/default-store)
        id (or id (str "flight-" (subs (str (UUID/randomUUID)) 0 8)))
        f (flight-for (assoc opts :id id))
        cw (flight/click-wants f sources)
        src (:source cw)
        view (fr/target-view store f cw sources)
        universe (get-in view [:universes target])
        unproduced (wi/unproduced-wants (:wants cw) universe (get-in view [:interpretations target :patterns]))
        horizon (wm-inputs/resolve-cascade-horizon view [target])]
    {:flight-id id
     :requisition target
     :answering-seat seat
     :answer-path "Agency bell (mode work, requisition = target), poll to terminal, reply grammar :wm/want-interpretation-response-v1"
     :want-source (select-keys src [:kind :repo :path :lifecycle :text-read?])
     :wants {:in-view (vec (for [t (:wants cw)]
                             (let [c (get-in src [:criteria-by-token t])]
                               {:token t :phase (first (str/split (str (:phase c)) #" "))
                                :met? (get universe t)})))
             :out-of-view (:out-of-view src)
             :unlocated (:unlocated src)}
     :criteria-from (:criteria-from src)
     :machine-located (:machine-located src)
     ;; D11 part 5: what the mission does not state, and the reading step
     ;; would compute before the first click instead of refusing
     :readings-it-would-request
     {:coverage (when (get-in src [:readings-needed :coverage?])
                  {:found (count (:criteria-by-token src))})
      :constraints (when (get-in src [:readings-needed :constraints?])
                     {:mission-sha (get-in src [:readings-needed :mission-sha])
                      :tokens-an-edge-may-join (count (:known-tokens src))})
      :criteria (when (get-in src [:readings-needed :criteria?])
                  {:sections-read (get-in src [:readings-needed :sections-read])})
      :locators (vec (for [t (get-in src [:readings-needed :locators])
                           :let [c (get-in src [:criteria-by-token t])]]
                       {:want t :line (:line c) :criterion (first (str/split-lines (str (:stated c))))}))}
     ;; questions an earlier criteria reading raised, and who they go to
     :owner-questions (reading/published-questions store target)
     :open-wants (vec (remove #(true? (get universe %)) (:wants cw)))
     :constraints (mapv #(select-keys % [:want :requires :phase :through :line :by :quote])
                        (get-in src [:constraints :requires]))
     :constraint-questions (get-in src [:constraint-questions])
     :coverage-questions (get-in src [:coverage-questions])
     :unlocated (mapv #(select-keys % [:token :line :reason :decline]) (:unlocated src))
     :requests-it-would-issue
     (vec (for [t unproduced
                :let [c (get-in src [:criteria-by-token t])]]
            {:want t :phase (first (str/split (str (:phase c)) #" ")) :line (:line c)
             :criterion (first (str/split-lines (str (:stated c))))}))
     :published-already (get-in view [:machine-interpretations target] [])
     :store store
     :horizon horizon
     :construction-parameters {:budget (wm-inputs/construction-budget sources)
                               :move-cost wm-inputs/construction-move-cost}
     :placement (select-keys (resolve-target opts) [:target :target-source :draw-seed :target-selection])
     :target-selection (or (:target-selection f) {:absent :no-selection-record})
     :resolved-steps (resolved-steps opts)
     ;; RUNNER-DRIFT-I: the serving JVM's displaced namespaces at its last
     ;; click (fr/latest-displacement), read before this flight's click
     :serving-jvm-displacement (fr/latest-displacement (or (:run-record-dir opts) runner/default-run-record-dir))
     :run? false}))

(defn read-only!
  "The read step alone (D11 part 5): ask the seat for the readings the plan
  lists, publish the valid ones, and return them with the plan as it stands
  afterwards. No interpretation request, no click."
  [{:keys [seat store sources] :as opts} planned]
  (let [store (or store wi/default-store)
        f (flight-for (assoc opts :id (:flight-id planned)))
        answer (fr/agency-answer-fn {:seat seat :caller "wm-flight" :opts (runner/config {})})
        notify! (fn [owner tgt prompt] (runner/dispatch! (runner/config {}) owner "wm-flight" tgt
                                                  (str "Requisition: " tgt " — War Machine questions for the mission owner\n\n" prompt)))
        read ((fr/read-fn {:store store :answer-fn answer :notify! notify! :caller "joe"}) f sources)
        published (wi/read-published store (:target (resolve-target opts)))]
    {:readings (:asked read)
     :needs (:needs read)
     :published-locators (into {} (for [[t {:keys [locator receipt]}] (:locators published)]
                                    [t {:locator locator :cue (:cue receipt) :reading (:reading receipt)
                                        :observed-at-validation (:observed-at-validation receipt)
                                        :answered-by (:answered-by receipt)}]))
     :plan-after (plan (assoc opts :id (:flight-id planned)))}))

(defn main*
  "Inspect the supplied choice, optionally requesting readings."
  [args & [{:keys [load-sources] :or {load-sources #(live-values/with-context-fn {})}}]]
  (let [opts (parse-args args)
        _ (check-args! opts)
        opts (cond-> opts
               (:step-deadline-ms opts) (update :step-deadline-ms parse-long)
               (:field-entry opts) (update :field-entry clojure.edn/read-string))
        opts (assoc opts :sources (load-sources))
        planned (plan opts)]
    {:plan planned
     :read (when (:read? opts) (read-only! opts planned))}))

(defn -main [& args]
  (let [{:keys [plan read]} (main* args)]
    (pp/pprint plan)
    (if read
      (pp/pprint read)
      (println "Inspection only. Add --read to request and publish readings.")))
  (shutdown-agents))
