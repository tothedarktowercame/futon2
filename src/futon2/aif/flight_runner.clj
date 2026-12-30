(ns futon2.aif.flight-runner
  "Flight record readers, observation and interpretation adapters."
  (:import [java.util.concurrent Executors])
  (:require [clojure.edn]
            [clojure.java.io :as io]
            [clojure.pprint]
            [clojure.string :as str]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.handoff-contract :as handoff]
            [futon2.aif.grain-gate :as gate]
            [futon2.aif.enactment-habit :as enactment-habit]
            [futon2.aif.cascade-prior :as cascade-prior]
            [clojure.java.shell]
            [futon2.aif.interpretation-construction :as ic]
            [futon2.aif.observation-checks :as checks]
            [futon2.aif.task-execution-evidence]
            [futon2.aif.flight :as flight]
            [futon2.aif.temporal-input :as temporal]
            [futon2.aif.temporal-update :as temporal-update]
            [futon2.aif.zeta-posterior :as zeta]
            [futon2.aif.mission-reading :as reading]
            [futon2.aif.want-interpretation :as wi]
            [futon2.aif.wm.cascade-decision :as wm-cd]
            [futon2.aif.wm.construction-inputs :as wm-inputs]))

(defn observe-fn
  "A flight observe function: check each want's locator. A refused check
  is :unknown, never false and never true, so it cannot count as a want
  advanced or met."
  ([] (observe-fn checks/observe))
  ([observe]
   (fn [_target locators]
     (let [{:keys [observed results refused]} (observe locators)]
       (merge (into {} (map (fn [t] [t (contains? observed t)])) (keys results))
              (into {} (map (fn [t] [t :unknown])) (keys refused)))))))

;; ---------------------------------------------------------------------------
;; D11 part 4: the flight asks for the interpretations its wants lack

(def reading-kinds
  "Request kinds answered in mission-reading's grammar; any other kind is a
  want interpretation."
  #{:locator :criteria :coverage :constraints})

(defn requisition-line
  "The prompt's first line naming TARGET as the requisition, or nil when
  there is no target to name. Kimi seats refuse a call without it (Agency:
  \"You can't use a Kimi seat without a requisition\")."
  [target what]
  (when (and (string? target) (not (str/blank? target)))
    (str "Requisition: " target " — War Machine " what "\n\n")))

(defn reply-text
  "The seat's reply in an Agency JOB, once: :result (the full response) when
  present, else the job's text events joined. Never :result-summary (a
  prefix of the same reply). task-execution-evidence/job-text joins all of
  them, which a review-verdict search needs and a one-block reply parser
  cannot take: the spike's single-block replies arrived as two copies and
  were discarded as {:forms 2} (WM-SPIKE-FIX-I B)."
  [job]
  (or (handoff/response-payload job) ""))

(defn agency-answer-fn
  "An answer function that asks SEAT through Agency: a bell (mode brief —
  an interpretation/reading answer is a reply with no tool use, so the
  work-mode no-execution check would fail it; see futon3c
  codex-task-no-execution?, which only fires for mode work — carrying the
  flight's target as the requisition), then a poll to a terminal state (a
  whistle would block the flight for the minutes an answer takes; a bellback
  has no return path to the machine's persona). Returns {:seat :job-id
  :state :text :library-root}. OPTS are the runner's (:agency-base, poll
  settings).

  poll! is runner/poll-job!, which waits until the job reaches a terminal
  state (it records stalls and keeps waiting), so a real answer is settled
  before the flight's click posts. LIBRARY-ROOT (M-wm-wiring row 3) is
  passed to the want-interpretation prompt, which names it as the library
  the seat may search; when the flight's opts carry none, the prompt's own
  pinned default applies and the answer records that as
  {:absent :not-in-flight-opts}."
  [{:keys [seat caller opts dispatch! poll! job-text prompt-fn library-root]
    :or {caller "wm-flight" dispatch! runner/dispatch! poll! runner/poll-job!
         job-text reply-text}}]
  (fn [issued]
    (let [issued (if (or (:acceptance-contract issued)
                         (reading-kinds (:kind issued)))
                   issued
                   (assoc issued :acceptance-contract
                          (wi/acceptance-contract issued)))
          prompt-fn (or prompt-fn
                        (cond (reading-kinds (:kind issued)) reading/prompt
                              library-root #(wi/prompt % {:library-root library-root})
                              :else wi/prompt))
          root (or library-root {:absent :not-in-flight-opts})
          requisition (requisition-line (:target issued)
                                        (str (name (or (:kind issued) :interpretation)) " request "
                                             (:request-id issued)))
          sent (dispatch! (assoc opts :invoke-mode
                                 (or (:invoke-mode opts) "brief"))
                          seat caller (:target issued)
                          (str requisition (prompt-fn issued)))
          job-id (:job-id sent)]
      (if-not job-id
        {:seat seat :state :not-dispatched :text nil :dispatch sent :library-root root}
        (let [job (try (poll! opts job-id)
                       (catch Throwable e
                         ;; the job exists; say which, so the reply can be read
                         (throw (ex-info (str "polling " job-id " failed: " (ex-message e))
                                         {::answer-failed true ::job-id job-id ::seat seat} e))))]
          ;; PROVIDER-FAIL-3: a non-done terminal state carries the job's own
          ;; terminal-code/terminal-message through to the caller (absent when
          ;; the job has none -- e.g. :not-contacted -- never invented), so
          ;; the contact-failed refusal can classify the provider failure.
          (cond-> {:seat seat :job-id job-id :state (:state job) :text (job-text job)
                   :library-root root}
            (not= "done" (some-> (:state job) name))
            (merge (select-keys job [:terminal-code :terminal-message]))))))))

(def step-response-schema :wm/enactment-step-response-v1)

(defn step-prompt
  "What the seat is asked for one pattern STEP of the chosen candidate
  (enact-fn's step map): the pattern, its interpretation, the phase, and the
  reply grammar enact-fn reads."
  [{:keys [target candidate pattern n interpretation phase]}]
  (str "The War Machine chose candidate " (pr-str candidate) " for " target
       ". Carry out step " n ", pattern " (pr-str pattern) ", phase " (name phase) ".\n\n"
       "The pattern's interpretation:\n\n```edn\n" (with-out-str (clojure.pprint/pprint interpretation)) "```\n\n"
       "Reply with exactly one fenced edn block of schema " step-response-schema ":\n"
       (if (= :plan phase)
         "  {:schema ... :grain {...the grain your attempt will build...}}\n"
         "  {:schema ... :commit \"<sha>\" :produced <token> :check {...check locator...}}\n")
       "or, if you will not do it, {:schema ... :decline {:reason \"...\"}}.\n"))

(defn agency-dispatch-step!
  "enact-fn's :dispatch-step! over the Agency (M-wm-wiring WM-DISPATCH-STEP-I):
  for one pattern step, read the roster, bell SEAT by requisition (the flight
  target; mode work, runner/dispatch!), poll the job to a terminal state
  within DEADLINE-MS, and return the answer enact-fn records, each carrying
  :job-id and :deadline (the deadline that applied):
    the seat's reply               {:commit .. :produced .. :check ..} or {:grain ..}
    the seat declines              {:declined {:reason <the seat's words>}}
    seat not on the roster         {:failed {:reason :seat-not-on-roster :seat ..}}
    no requisition to name         {:failed {:reason :requisition-missing}}
    still running at the deadline  {:failed {:reason :job-not-terminal-by-deadline
                                             :job-id .. :deadline-ms ..}}
    terminal but not done          {:failed {:reason :not-answered :state ..}}
    reply not in the grammar       {:failed {:reason :unparseable-response ..}}
    the bell not accepted          {:failed {:reason :not-dispatched ..}}
  Nothing escapes as an exception. DEADLINE-MS not given is
  {:absent :no-step-deadline}: the job is polled to terminal, as
  runner/poll-job! does. Ports (:roster-fn :dispatch! :read-job! :now-ms
  :sleep!) are injectable for tests."
  [{:keys [seat caller opts deadline-ms poll-ms roster-fn dispatch! read-job! now-ms sleep!]
    :or {caller "wm-flight" poll-ms 5000
         now-ms #(System/currentTimeMillis) sleep! #(Thread/sleep (long %))}}]
  (let [opts (or opts (runner/config {}))
        roster-fn (or roster-fn #((var-get #'runner/agent-roster) (:agency-base opts)))
        dispatch! (or dispatch! runner/dispatch!)
        read-job! (or read-job! #(runner/read-job! opts %))
        deadline (if deadline-ms {:ms deadline-ms :source :flight-option} {:absent :no-step-deadline})]
    (fn [step]
      (try
        (let [roster (roster-fn)
              requisition (requisition-line (:target step) (str "enactment step " (:n step)))]
          (cond
            (not (or (get roster (keyword seat)) (get roster seat)))
            {:failed {:reason :seat-not-on-roster :seat seat} :deadline deadline}
            (nil? requisition)
            {:failed {:reason :requisition-missing} :deadline deadline}
            :else
            (let [sent (dispatch! opts seat caller (:target step) (str requisition (step-prompt step)))
                  job-id (:job-id sent)]
              (if-not job-id
                {:failed {:reason :not-dispatched :response sent} :deadline deadline}
                (let [start (now-ms)
                      job (loop []
                            (let [j (read-job! job-id)]
                              (cond
                                (contains? runner/terminal-states (:state j)) j
                                (and deadline-ms (>= (- (now-ms) start) deadline-ms)) nil
                                :else (do (sleep! poll-ms) (recur)))))
                      base {:job-id job-id :deadline deadline}]
                  (cond
                    (nil? job)
                    (assoc base :failed {:reason :job-not-terminal-by-deadline
                                         :job-id job-id :deadline-ms deadline-ms})
                    (not= "done" (:state job))
                    (assoc base :failed {:reason :not-answered :state (:state job)})
                    :else
                    (let [parsed (wi/parse-reply step-response-schema (reply-text job))]
                      (cond
                        (:decline parsed) (assoc base :declined (:decline parsed))
                        (:response parsed) (merge base (:response parsed))
                        :else (assoc base :failed (assoc (:unparseable-response parsed)
                                                         :reason :unparseable-response))))))))))
        (catch Exception e
          {:failed {:reason :dispatch-threw :class (.getName (class e)) :message (ex-message e)}
           :deadline deadline})))))

(defn target-view
  "The flight target's sources as the tick would see them: the flight's
  wants, locators and observations, and the published interpretations."
  [store flight wants sources]
  (let [target (:target flight)]
    (-> (wm-inputs/flight-assembly-input {:target target :wants (:wants wants)
                                   :locators (:locators wants) :universe (:universe wants)}
                                  {:targets [target] :sources sources})
        :sources
        (wi/merge-published store [target])
        (assoc :construction {:construct ic/construct
                              :budget (:value (wm-inputs/construction-budget sources))
                              :move-cost (:value wm-inputs/construction-move-cost)
                              :evaluate-g wm-cd/constructed-candidate-g}))))

(defn- issue-request
  "Issue the request for WANT, or return {::refused refusal}: the
  construction's :interpretation/refusal, or, when the exception carries
  none, {:kind :construction-threw :class :message :data-keys}, with the
  exception's own :kind as :ex-kind when its ex-data has one, and :cause,
  the chain of causes beneath it as {:class :message}, at most 5 (the second
  flight's refusal said \"substrate-2 mission registry unreachable\" and not
  the futon1b read timeout beneath it; WM-SPIKE-FIX-II E). Never nil: a nil
  refusal once fell through ask-one and went to the seat as the request (the
  spike, three wants; WM-SPIKE-FIX-I C)."
  [store view target want criterion request-options]
  (try (wi/issue! store (wi/request! {:target target :want want :criterion criterion
                                      :facts (get-in view [:universes target])
                                      :patterns (get-in view [:interpretations target :patterns])}
                                     (io/file store "evidence" target)
                                     (or request-options {})))
       (catch Exception e
         {::refused (or (:interpretation/refusal (ex-data e))
                        (merge {:kind :construction-threw}
                               (flight/throwable-summary e)
                               {:data-keys (vec (sort-by str (keys (ex-data e))))}))})))

(defn- ask-threw
  "The entry for an ask whose answer or settle path threw (WM-SPIKE-FIX-III):
  the want's BASE with :outcome :ask-threw and the Throwable as a refusal.
  An exception agency-answer-fn raised after the job was issued carries the
  job id (::answer-failed), so the seat's reply stays findable; the refusal
  then describes the underlying failure (the third flight's poll timeout,
  flight-74325007), not the wrapper."
  [base e]
  (let [{job-id ::job-id seat ::seat} (ex-data e)
        cause (if (::answer-failed (ex-data e)) (ex-cause e) e)]
    (cond-> (assoc base :outcome :ask-threw
                   :refusal (merge {:kind :ask-threw} (flight/throwable-summary cause)))
      job-id (assoc :job-id job-id)
      seat (assoc :seat seat))))

(defn- settle
  "Parse, validate and publish ANSWER to ISSUED; the outcome entry."
  [{:keys [store constraints admit code-root]} view issued answer base]
  (let [who (select-keys answer [:seat :job-id])
        base (merge base {:request-id (:request-id issued)} who
                    (select-keys answer [:library-root]))
        parsed (when (= "done" (:state answer))
                 (wi/parse-reply (handoff/response-payload answer)))]
    (cond
      ;; an answer still in flight when the step settles (the job exists and
      ;; is not terminal) is pending, not unanswered: the click cannot see it
      ;; yet, and the record says so (M-wm-wiring row 3)
      (and (nil? parsed) (string? (:state answer))
           (not (contains? runner/terminal-states (:state answer))))
      (assoc base :outcome :pending :state (:state answer))

      (nil? parsed)
      (assoc base :outcome :not-answered :state (:state answer))

      (:unparseable-response parsed)
      (assoc base :outcome :unparseable-response :detail (:unparseable-response parsed))

      (:decline parsed)
      (assoc base :outcome :declined :decline (:decline parsed))

      :else
      (let [base (assoc base :retrieval
                        (if-let [runs (seq (get-in parsed [:response :retrieval :runs]))]
                          {:appended-runs (count runs)}
                          {:absent :no-appended-runs}))
            v (wi/validate-response issued (:response parsed)
                                    {:sources view :constraints constraints :admit admit
                                     :code-root (or code-root "/home/joe/code")})]
        (if (= :valid (:status v))
          (do (wi/publish! store issued (:response parsed) v {:answered-by who})
              (assoc base :outcome :published :pattern (ffirst (:interpretation v))))
          (assoc base :outcome :rejected :reasons (:reasons v)
                 ::retry {:issued issued :response (:response parsed) :who who}))))))

(defn- revalidate
  "Validate a rejected entry's answer again against the current VIEW (after
  another want's publication); the same answer, never a new request."
  [{:keys [store constraints admit code-root]} view {::keys [retry] :as entry}]
  (let [{:keys [issued response who]} retry
        v (wi/validate-response issued response
                                {:sources view :constraints constraints :admit admit
                                 :code-root (or code-root "/home/joe/code")})]
    (if (= :valid (:status v))
      (do (wi/publish! store issued response v {:answered-by who})
          (-> entry (dissoc ::retry :reasons)
              (assoc :outcome :published :pattern (ffirst (:interpretation v))
                     :published-on :revalidation)))
      entry)))

(defn- ask-one
  [{:keys [store answer-fn request-options] :as opts} flight wants sources want]  (let [target (:target flight)
        view (target-view store flight wants sources)
        criterion (get-in wants [:source :criteria-by-token want])
        base {:want want}]
    (if-not criterion
      (assoc base :outcome :no-criterion)
      (let [issued (issue-request store view target want criterion request-options)]
        (if (contains? issued ::refused)
          (assoc base :outcome :request-refused :refusal (::refused issued))
          (try (settle opts view issued (answer-fn issued) base)
               (catch Throwable e (ask-threw (assoc base :request-id (:request-id issued)) e))))))))

(defn- constraints-for
  "The owner constraints validation applies: those the want source read from
  the mission text. A DECLARED constraint (opts :constraints) is accepted
  only if the text states the same edge; one the text does not state
  refuses, so a hand declaration can never override or add to the mission's
  own words."
  [{declared :constraints} wants]
  (let [read (get-in wants [:source :constraints :requires])
        edge (juxt :want :requires)
        stated (set (map edge read))
        extra (remove (comp stated edge) declared)]
    (when (seq extra)
      (throw (ex-info "a declared constraint is not stated in the mission text"
                      {:interpretation/refusal :want/declared-constraint-not-in-text
                       :declared (vec extra) :read (vec read)})))
    (vec read)))

(def ^:private default-interpretation-seats
  "Seats the ask step draws from when the flight's opts name none. One seat
  is a correct default: the asks still run concurrently and Agency queues
  them per seat."
  ["codex-proof2c"])

(def ^:private default-interpretation-ask-parallelism 3)

(defn- answer-fn-for
  "The answer fn one want's ask uses: the flight's per-seat :answer-fns map
  first, else its single :answer-fn (every want to that one seat), else an
  Agency ask for SEAT built here."
  [{:keys [answer-fns answer-fn agency-opts]} seat]
  (or (get answer-fns seat)
      answer-fn
      (agency-answer-fn {:seat seat :caller "wm-flight"
                         :opts (or agency-opts (runner/config {}))})))

(defn- ask-batch!
  "Ask TODO wants CONCURRENTLY, bounded by :interpretation-ask-parallelism
  (default 3); want i draws seat (nth SEATS (mod i (count SEATS))), SEATS
  from :interpretation-seats (default [\"codex-proof2c\"]). Results keep want
  order. Click 17 measured six sequential asks at 25-43 s seat time each
  while the local work between them is ~10 s: parallel, one target's ask
  step is about one seat round trip. The chain-settling revalidation loop in
  ask-fn still runs afterwards, sequentially, over the ordered outcomes."
  [opts flight wants sources todo]
  (if (or (empty? todo) (= 1 (count todo)))
    (mapv #(ask-one (assoc opts :answer-fn
                           (answer-fn-for opts (first (or (seq (:interpretation-seats opts))
                                                          default-interpretation-seats))))
                    flight wants sources %)
          todo)
    (let [seats (vec (or (:interpretation-seats opts) default-interpretation-seats))
          parallelism (max 1 (long (or (:interpretation-ask-parallelism opts)
                                       default-interpretation-ask-parallelism)))
          pool (Executors/newFixedThreadPool
                (min (long parallelism) (count todo)))
          indexed (map-indexed vector todo)
          futures (into {}
                        (for [[i want] indexed]
                          [i (.submit pool ^java.util.concurrent.Callable
                                      (fn []
                                        (ask-one (assoc opts :answer-fn
                                                        (answer-fn-for opts (nth seats
                                                                                 (mod i (count seats)))))
                                                 flight wants sources want)))]))]
      (try
        (mapv (fn [[i _]] (deref (get futures i))) indexed)
        (finally
          (.shutdownNow pool))))))

(defn ask-fn
  "The flight's ask step: for each want no admitted or published
  interpretation produces, issue a request (want-interpretation/issue! and
  request!), get an answer (ANSWER-FN, e.g. agency-answer-fn), parse it
  against the reply grammar, validate it, and publish it when valid. The
  first pass asks the wants CONCURRENTLY, bounded by opts
  :interpretation-ask-parallelism (default 3), each want to a seat drawn
  round-robin from opts :interpretation-seats (default [\"codex-proof2c\"]);
  publishes for one target are serialised by want-interpretation (a
  per-target lock), so parallel asks cannot lose each other's
  interpretations. After the first pass, answers rejected earlier are
  validated again against the view the others' publications produced (the
  same answers, no new request) until nothing changes, so a chain whose
  wants are listed out of order (ARGUE before DOCUMENT) settles in one
  step. Results keep want order in :asked.
  Owner constraints are those the want source read from the mission text
  (mission-criteria/constraints); a declared one must match a read one.
  Everything that is not a publication is also a flight :need with the job
  id, never retried silently: :no-criterion, :request-refused,
  :not-answered, :unparseable-response, :declined, :rejected."
  [{:keys [store admit] :as opts}]
  (let [opts (assoc opts :admit (or admit (var-get #'wm-cd/admit-cascade-problem)))]
    (fn [flight wants sources]
      (let [opts (assoc opts :constraints (constraints-for opts wants))
            target (:target flight)
            view (target-view store flight wants sources)
            todo (wi/unproduced-wants (:wants wants) (get-in view [:universes target])
                                      (get-in view [:interpretations target :patterns]))
            first-pass (ask-batch! opts flight wants sources todo)
            asked (loop [entries first-pass]
                    (let [view (target-view (:store opts) flight wants sources)
                          after (mapv #(if (::retry %) (revalidate opts view %) %) entries)]
                      (if (= (map :outcome after) (map :outcome entries))
                        (mapv #(dissoc % ::retry) after)
                        (recur after))))]
        {:asked asked
         :needs (vec (for [a asked :when (not= :published (:outcome a))]
                       (merge {:kind (:outcome a) :missing :interpretation}
                              (select-keys a [:want :request-id :seat :job-id :state :refusal]))))}))))

(defn click-cast
  "WM-CAST-I: the tick's cast as the flight sends it in the click. Each of
  :author/:reviewer/:repair-reviewer in OPTS that is a nonblank string (the
  click endpoint's own rule, handle-wm-click-start's nonblank-string?), else
  a typed absence ({:absent :no-author-given} …). No default, no env read."
  [opts]
  (let [seat (fn [k absent]
               (let [v (get opts k)]
                 (if (and (string? v) (not (str/blank? v))) v {:absent absent})))]
    {:author (seat :author :no-author-given)
     :reviewer (seat :reviewer :no-reviewer-given)
     :repair-reviewer (seat :repair-reviewer :no-repair-reviewer-given)}))

;; ---------------------------------------------------------------------------
;; The enactment step (M-wm-wiring row 0, with rows 5 and 10's read side)

(defn- admit-observation
  "The writer's rule: :observed true must carry its evidence, or it is a
  value standing in for an observation, refused with its reason."
  [obs]
  (if (and (true? (:observed obs)) (empty? (:evidence obs)))
    {:absent :observation-refused :reason :observed-true-without-evidence}
    obs))

(defn observe-publication-fn
  "Row 10 (H-publish): did the click's chosen action publish? Publication, in
  PROOF-2a's H-publish, is a repair obligation's discharge receipt reaching
  the store: the tick's catch-up! (repair-discharge-receipt/catch-up!) runs
  publication-result! for every resolution and the run record carries the
  results under :repair/publication, one per :repair/id, :status
  :receipt-committed when it published (else :publication-refused or
  :publication-unreachable).

  Returns (fn [flight click] -> {:publication-observed observation}); the
  enactment step records that value (one authority: this function writes
  it, enact-fn reads it):
    {:observed true :at click-id :evidence entry}      the target's receipt committed
    {:observed false :checked {...}}                   its entry, not committed, or none
    {:absent :no-repair-obligation-for-target ...}     the chosen action discharges no
                                                       repair obligation (publication
                                                       does not apply)
    {:absent :no-publication-observation-source ...}   the run record carries no
                                                       :repair/publication
  OPTS: :fetch-run-record (fn [click-id] -> run record); :repair-id-fn (fn
  [flight click] -> the repair id the chosen action discharges, or nil);
  :observation-fn replaces the reading (tests only). An :observed true with
  no evidence is refused by the writer."
  [{:keys [fetch-run-record repair-id-fn observation-fn]}]
  (fn [flight click]
    {:publication-observed
    (admit-observation
     (if observation-fn
       (observation-fn flight click)
       (let [repair-id (when repair-id-fn (repair-id-fn flight click))
             record (when fetch-run-record (fetch-run-record (:click-id click)))
             entries (:repair/publication record)]
         (cond
           (nil? repair-id)
           {:absent :no-repair-obligation-for-target :target (:target flight)}
           (not (sequential? entries))
           {:absent :no-publication-observation-source
            :missing "[:repair/publication] on the click's run record" :click-id (:click-id click)}
           :else
           (let [mine (filterv #(= repair-id (:repair/id %)) entries)
                 committed (first (filter #(= :receipt-committed (:status %)) mine))]
             (if committed
               {:observed true :at (:click-id click) :evidence committed}
               {:observed false
                :checked {:repair/id repair-id :click-id (:click-id click)
                          :entries (count entries)
                          :statuses (mapv :status mine)}}))))))}))

(defn- grain-pattern
  "The chosen candidate's pattern whose interpretation declares :grain."
  [precedence interpretations]
  (first (filter #(get-in interpretations [% :grain]) precedence)))

(defn- run-check [check-fn check]
  (if (map? check)
    (let [r (try (check-fn check) (catch Exception e {:status :refused :reason :check-threw
                                                      :detail (.getMessage e)}))]
      (assoc check :result r))
    {:absent :no-check-from-seat}))

(defn- step-attempt
  "The attempt at pattern P from the seat's commit answer C: failed or
  declined as the seat's step said (a decline is the seat's own words, not a
  failure), else the commit with its check observed. The job id and the
  deadline that applied are kept when the answer carries them."
  [check-fn n p c]
  (merge {:n n :pattern p}
         (select-keys c [:job-id :deadline])
         (cond
           (:failed c) {:success false :failed (:failed c)}
           (:declined c) {:success false :declined (:declined c)}
           :else (let [chk (run-check check-fn (:check c))]
                   {:commit (:commit c) :produced (:produced c)
                    :check chk :success (true? (:observed (:result chk)))}))))

(defn enact-fn
  "The flight's enactment step: after a click that chose one of the flight
  target's candidates, have a seat carry out the candidate's pattern steps
  in precedence order and write the enactment record (the
  click-001-enactment.edn shape: attempts, checks, grain, deviations).

  OPTS:
    :dispatch-step!  (fn [step] ...) -> the seat's answer for one step. STEP
                     is {:target :candidate :pattern :n :interpretation
                     :phase :plan|:commit}. A :plan answer (asked only for the
                     grain attempt) is {:grain {...}}, the grain the attempt
                     will build. A :commit answer is {:commit sha :produced
                     token :check {..check locator..}}, or {:failed {:reason
                     kw ...}}.
    :check-fn        (fn [check] -> {:observed bool ...} or a refusal):
                     observes the attempt's check (default the observation
                     check for the locator's :class).
    :interpretations (fn [flight] -> {pattern-id interpretation}), the
                     interpretations the candidate's patterns carry.
    :fetch-run-record (fn [click-id] -> run record or nil), the click's run
                     record, referenced by id for the W_c checker.
    :publication-observation (fn [flight click] -> observation); default
                     observe-publication-fn over :fetch-run-record and
                     :repair-id-fn (fn [flight click] -> the repair id the
                     chosen action discharges, or nil).
    :record-dir      where the record is written: <store>/flights/enactments.
    :trace-dir       the selection publisher's trace/index lock directory.
                     Defaults to the existing lane-futility trace directory.
                     Temporal absence never changes enactment success or gates it.
    :zeta-prior      {:beta-prior positive-number :authority declaration};
                     defaults to zeta/default-prior. Learning annotates the
                     token-rates lane only and never gates enactment.
    :repo-root       for the grain gate's evidence files.

  Attempts retain the dispatched interpretation, its transition reading and
  explicitly declared model/domain, plus click/target linkage. Missing model
  declarations are typed absences; these annotations never gate enactment.

  The grain attempt is the step at the pattern whose interpretation declares
  :grain; grain-gate (candidate grain vs the grain the seat plans) runs
  before its commit is asked for, and a refusal is recorded on the attempt
  with no commit asked. With no such pattern the record says
  {:absent :candidate-names-no-grain-pattern} and the gate's own refusal
  (:grain-not-declared) is recorded; the flight continues either way.
  A click whose summary names no chosen action at all (neither :id nor
  :candidate) writes no record: {:absent :no-decision}. A summary that names
  one but carries no :candidate records :decision-candidate
  {:absent :no-candidate-on-run-record} and enacts (WM-CHOSEN-CANDIDATE-I):
  a missing decision candidate is an absence on the record, not a refusal,
  and never the action id standing in for it."
  [{:keys [dispatch-step! check-fn interpretations fetch-run-record
           publication-observation repair-id-fn record-dir repo-root trace-dir zeta-prior]
    :or {check-fn (fn [check]
                     (let [observation (checks/observe {::attempt check})]
                       (or (get-in observation [:results ::attempt])
                           (get-in observation [:refused ::attempt]))))
         repo-root "/home/joe/code/futon3c"}}]
  (fn [flight click]
    (let [chosen (:chosen click)
          ;; WM-CHOSEN-CANDIDATE-I. The chosen summary carries two ids now:
          ;; :id, the chosen ACTION's, and :candidate, the SELECTION LAW's —
          ;; which is the one Clause C joins an enactment on. A summary
          ;; written before this change carries only :candidate, holding the
          ;; ACTION id; `action-id` reads it from there so the enactment
          ;; record's own :candidate (enactment-habit/policy-key-for's join
          ;; key, looked up in :candidate-derivations) keeps exactly the value
          ;; it has today.
          action-id (if (contains? chosen :id) (:id chosen) (:candidate chosen))
          ;; The decision's candidate, or a typed absence — never the action
          ;; id standing in for it. Reached when a decision's selection law
          ;; named no candidate (chosen-summary then omits the key).
          decision-candidate (if (contains? chosen :candidate)
                               (:candidate chosen)
                               {:absent :no-candidate-on-run-record})]
      (cond
        (not (and chosen (or (:candidate chosen) (:id chosen))))
        {:absent :no-decision :click-id (:click-id click)}
        ;; a decision with no seat to carry it out: recorded, no record
        ;; written, never a throw (WM-DRIVER-I)
        (nil? dispatch-step!)
        {:absent :no-dispatch-configured :click-id (:click-id click)}
        :else
        (let [precedence (vec (:precedence chosen))
              interps (if interpretations (interpretations flight) {})
              grain-p (grain-pattern precedence interps)
              cand-grain (when grain-p (get-in interps [grain-p :grain]))
              base-step {:target (:target flight) :candidate action-id}
              attempts
              (mapv #(assoc % :executed (temporal/executed? %))
               (for [[i p] (map-indexed vector precedence)
                     :let [step (assoc base-step :pattern p :n (inc i)
                                       :interpretation (get interps p))]]
                 (merge (temporal/attempt-context click step)
                  (if (= p grain-p)
                   (let [plan (dispatch-step! (assoc step :phase :plan))]
                     (if (or (:failed plan) (:declined plan))
                       (merge {:n (inc i) :pattern p :success false :phase :plan}
                              (select-keys plan [:failed :declined :job-id :deadline]))
                       (let [g (gate/grain-gate {:grain cand-grain} {:grain (:grain plan)} repo-root)]
                         (if (= :pass (:status g))
                           (merge (step-attempt check-fn (inc i) p (dispatch-step! (assoc step :phase :commit)))
                                  {:grain (:grain plan) :grain-gate g})
                           {:n (inc i) :pattern p :success false :grain (:grain plan) :grain-gate g
                            :not-committed :grain-gate-refused}))))
                   (step-attempt check-fn (inc i) p (dispatch-step! (assoc step :phase :commit)))))))
              deviations (vec (concat
                               (for [a attempts :when (:failed a)]
                                 {:kind :step-failed :pattern (:pattern a) :failed (:failed a)})
                               (for [a attempts :when (:declined a)]
                                 {:kind :step-declined :pattern (:pattern a) :declined (:declined a)})
                               (for [a attempts :when (:not-committed a)]
                                 {:kind :grain-gate-refused :pattern (:pattern a)
                                  :reason (get-in a [:grain-gate :reason])})))
              run-record (when fetch-run-record (fetch-run-record (:click-id click)))
              ;; row 10's read side: the observation's writer is
              ;; observe-publication-fn (step 12); this record copies it
              pub (:publication-observed
                   ((or publication-observation
                        (observe-publication-fn {:fetch-run-record fetch-run-record
                                                 :repair-id-fn repair-id-fn}))
                    flight click))
              record (cond-> {:schema :wm/enactment-v1
                              :flight (:flight/id flight)
                              :click (:click-id click)
                              :candidate action-id
                              ;; the DECISION's candidate (the selection law's),
                              ;; so W_c's join is checkable; typed absent when
                              ;; the run record carries none
                              :decision-candidate decision-candidate
                              :run-record (if run-record
                                            {:click-id (:click-id click) :present true}
                                            {:click-id (:click-id click) :absent :run-record-not-fetched})
                              :grain (or cand-grain {:absent :candidate-names-no-grain-pattern})
                              :grain-attempt (if grain-p
                                               {:pattern grain-p}
                                               {:absent :candidate-names-no-grain-pattern})
                              :attempts attempts
                              :zeta-prior (or zeta-prior zeta/default-prior)
                              :zeta-likelihood (zeta/retain-lane run-record (:target flight) attempts)
                              :precision-family (or (get-in run-record [:decision :selection-certificate :precision-family])
                                                    {:absent :joint-precision-family-missing})
                              :conformance {:deviations deviations}
                              :publication-observed pub}
                       (nil? grain-p)
                       (assoc :grain-gate (gate/grain-gate {:grain nil} {:grain nil} repo-root)))
              path (when record-dir
                     (io/file record-dir (str (:flight/id flight) "-" (:click-id click) ".edn")))
              previous (temporal-update/previous-for-click flight click run-record (first attempts))
              publication (when path (temporal-update/publish! path record previous trace-dir))]
          {:enactment (or (:record publication) record)
           :temporal-receipt (or (:receipt publication)
                                 (temporal-update/absent :no-enactment-record-path))
           :record-path (some-> path .getCanonicalPath)})))))

(defn wc-verdict-fn
  "The flight's W_c call (M-wm-wiring step 11): after enact-fn writes the
  enactment record, run the W_c checker (futon3c proof2a_check.clj, one
  checker for hand and machine records) on the click's run record and the
  enactment record with --wc --edn, read its EDN verdict, and hand it to
  enactment-habit/increment UNCHANGED (a vector of failures, [] a pass, or
  the typed {:status :join-unverifiable ...}; 531cfaaa passes that status
  through as delta 0).

  OPTS: :checker (path to proof2a_check.clj) and :bb (the binary, default
  \"bb\"); :click-record-path (fn [click-id] -> path); :identity-fn (fn
  [flight enactment] -> policy key; default the target and the attempts'
  patterns in order, :semilattice {}); :increment! (default
  enactment-habit/increment). No :checker: {:wc {:absent
  :no-wc-checker-configured}} and increment is not called (never a default
  pass). A non-zero exit or output that is not one EDN form is {:wc
  {:refused :checker-failed :exit n :stderr s}}, never a verdict."
  [{:keys [checker bb click-record-path identity-fn increment!]
    :or {bb "bb" increment! enactment-habit/increment}}]
  (fn [flight {:keys [enactment record-path]}]
    (cond
      (nil? enactment) nil
      (nil? checker) {:wc {:absent :no-wc-checker-configured}}
      :else
      (let [click-path (when click-record-path (click-record-path (:click enactment)))
            {:keys [exit out err]} (clojure.java.shell/sh bb (str checker) (str click-path) (str record-path)
                                                          "--wc" "--edn")
            verdict (when (zero? exit)
                      (try (let [v (clojure.edn/read-string out)]
                             (when (or (vector? v) (map? v)) v))
                           (catch Exception _ nil)))]
        (if (nil? verdict)
          {:wc {:refused :checker-failed :exit exit :stderr (str err)}}
          (let [identity ((or identity-fn
                              (fn [f e] (cascade-prior/policy-key {:mission (:target f)
                                                                   :shown (mapv :pattern (:attempts e))
                                                                   :semilattice {}})))
                          flight enactment)]
            {:wc {:verdict verdict :click-record click-path}
             :increment (increment! enactment identity verdict)}))))))
