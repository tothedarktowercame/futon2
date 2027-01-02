(ns futon2.aif.wm.seat-jobs
  "Ask for a list of conditions, fits, a proposed pattern, an adequacy judgment, a split draft or review, or a partial fill observation.
   Agency handles transport. The request readers own reply content. The frame
   checks the worker's commit before asking for a judgment.
   Deadlines are elapsed milliseconds per job. A timed-out job remains
   available by ID. A POST of uncertain outcome is never retried.
   The frame measures uncached input plus output from Codex session totals.
   It runs no instrument of its own, so the instrument cost is zero."
  (:require [clojure.data.json :as json]
            [clojure.string :as str]
            [futon2.aif.wm.condition-requests :as conditions]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-part-refuted :as refuted]
            [futon2.aif.wm.naming-requests :as naming]
            [futon2.aif.wm.pattern-requests :as patterns]
            [futon2.aif.wm.seat-requests :as seats]
            [futon2.aif.wm.skim-requests :as skims]
            [futon2.aif.wm.split-requests :as splits]
            [futon2.aif.wm.step-cost :as cost])
  (:import [java.io File IOException]
           [java.nio.file Files]
           [java.lang ProcessBuilder$Redirect]
           [java.net InetAddress ProxySelector URI URLEncoder]
           [java.net.http HttpClient HttpClient$Redirect HttpClient$Version
            HttpRequest HttpRequest$BodyPublishers HttpResponse$BodyHandlers]
           [java.nio.charset StandardCharsets]
           [java.time Duration Instant]
           [java.time.format DateTimeParseException]
           [java.util.concurrent TimeUnit]))

(def default-base "http://localhost:7070")
(def default-deadline-ms 2700000)
(def default-pause-ms 5000)

;; futon3c.transport.http:392–424,3128–3154. The public view can still
;; report delivery in progress after the job's own work has finished.
(def ^:private waiting
  #{"held" "queued" "activating" "running" "overrun" "delivered" "delivering"})
(def ^:private terminal
  #{"done" "succeeded" "failed" "error" "timeout" "cancelled" "deduped"})

(defonce ^:private client
  (delay (-> (HttpClient/newBuilder)
             (.version HttpClient$Version/HTTP_1_1)
             (.followRedirects HttpClient$Redirect/NEVER)
             (.proxy (ProxySelector/of nil))
             (.build))))

(defn- loopback [base]
  (try
    (let [uri (URI/create base)
          host (.getHost uri)]
      (when (and (= "http" (.getScheme uri))
                 (nil? (.getUserInfo uri)) (nil? (.getQuery uri)) (nil? (.getFragment uri))
                 (#{"" "/"} (.getPath uri))
                 (or (= -1 (.getPort uri)) (<= 1 (.getPort uri) 65535))
                 (or (= "localhost" host)
                     (re-matches #"127(?:\.[0-9]{1,3}){3}|\[[0-9a-fA-F:]+\]" host))
                 (every? #(.isLoopbackAddress ^InetAddress %) (InetAddress/getAllByName host)))
        (str "http://" (.getRawAuthority uri))))
    (catch Exception _ nil)))

(defn- request [url timeout-ms]
  (-> (HttpRequest/newBuilder (URI/create url))
      (.timeout (Duration/ofMillis timeout-ms))
      (.header "Accept" "application/json")))

(defn- send-http [req]
  (.send ^HttpClient @client req (HttpResponse$BodyHandlers/ofString StandardCharsets/UTF_8)))

(defn- body [response]
  (json/read-str (.body response) :key-fn keyword))

(defn send!
  "Post once. Return the accepted job ID or a named refusal. The unregistered
   http-caller reads the job instead of receiving a completion bell."
  ([fit-or-judge] (send! fit-or-judge default-base default-deadline-ms))
  ([fit-or-judge base] (send! fit-or-judge base default-deadline-ms))
  ([{:keys [to prompt]} base timeout-ms]
   (if-let [origin (loopback base)]
     (try
       (let [payload (json/write-str {:agent-id to :prompt prompt :caller "http-caller" :mode "work"})
             req (-> (request (str origin "/api/alpha/bell") timeout-ms)
                     (.header "Content-Type" "application/json")
                     (.POST (HttpRequest$BodyPublishers/ofString payload StandardCharsets/UTF_8))
                     (.build))
             response (send-http req)]
         (case (.statusCode response)
           202 (let [id (:job-id (body response))]
                 (if (and (string? id) (not (empty? id))) id {:refusal :send-unknown}))
           400 {:refusal :bad-request}
           404 {:refusal :unregistered-seat}
           ;; Agency can allocate an ID before its executor rejects submission.
           503 (let [id (:job-id (body response))]
                 (cond-> {:refusal :send-unknown :http-status 503}
                   id (assoc :job-id id)))
           {:refusal :send-unknown :http-status (.statusCode response)}))
       (catch InterruptedException _
         (.interrupt (Thread/currentThread))
         {:refusal :send-unknown})
       (catch Exception _ {:refusal :send-unknown}))
     {:refusal :non-loopback})))

(defn- read-job [url timeout-ms]
  (try
    (let [response (send-http (-> (request url timeout-ms) (.GET) (.build)))]
      (when (= 200 (.statusCode response))
        (let [{:keys [ok job]} (body response)]
          (when (and ok (or (waiting (:state job)) (terminal (:state job))))
            (select-keys job [:job-id :agent-id :state :result :session-id
                              :started-at :finished-at :usage])))))
    (catch InterruptedException e (throw e))
    (catch Exception _ nil)))

(defn- remaining-ms [start deadline-ms]
  (- deadline-ms (quot (- (System/nanoTime) start) 1000000)))

(defn await-reply
  "Read until a terminal job or the deadline. The returned fields come from
   Agency. Keep the last available snapshot on timeout, without cancelling."
  ([job-id] (await-reply job-id default-base default-deadline-ms default-pause-ms))
  ([job-id base deadline-ms pause-ms]
   (if-let [origin (loopback base)]
     (let [url (str origin "/api/alpha/invoke/jobs/" (URLEncoder/encode job-id StandardCharsets/UTF_8))
           start (System/nanoTime)]
       (try
         (loop [last-job nil]
           (let [left (remaining-ms start deadline-ms)]
             (if (pos? left)
               (let [;; A read that hangs must not use up the whole deadline.
                     job (read-job url (min left (max 1000 (* 6 pause-ms))))]
                 (if (terminal (:state job))
                   job
                   (do
                     (Thread/sleep (max 0 (min pause-ms (remaining-ms start deadline-ms))))
                     (recur (or job last-job)))))
               {:refusal :deadline :job-id job-id :last-job last-job})))
         (catch InterruptedException _
           (.interrupt (Thread/currentThread))
           {:refusal :interrupted :job-id job-id})))
     {:refusal :non-loopback :job-id job-id})))

;; The newest jobs of one seat. On 2 January 2027 (P-A9-63's report) the
;; previous job of every measured Codex job was at most 6 places back in
;; its seat's own list when it finished; a list of 5 lost 5 of 448. 20
;; leaves room for more notes and cancelled jobs without reading a seat's past.
(def ^:private seat-window 20)
(def ^:private usage-timeout-ms 3000)

(defn- read-window [url]
  ;; Bound the body as well as the wait for headers.
  (let [req (-> (request url usage-timeout-ms) (.GET) (.build))
        pending (.sendAsync ^HttpClient @client req (HttpResponse$BodyHandlers/ofString StandardCharsets/UTF_8))]
    (try
      (.get pending usage-timeout-ms TimeUnit/MILLISECONDS)
      (finally (.cancel pending true)))))

(defn- seat-job? [seat job]
  (= seat (get job :agent-id)))

(defn- one-seat? [seat jobs]
  {:pre [(vector? jobs)]}
  (every? (fn [job] (seat-job? seat job)) jobs))

(defn recent-jobs
  "One bounded read of one seat's jobs, newest first, with no retry. Agency
   filters by `agent` (futon3c handle-invoke-jobs) and ignores `agent-id`.
   A list holding a job of another seat is unread, so no cost is read from it."
  [base seat limit]
  (if-let [origin (loopback base)]
    (if (and (string? seat) (not (str/blank? seat)))
      (try
        (let [url (str origin "/api/alpha/invoke/jobs?agent="
                       (URLEncoder/encode ^String seat StandardCharsets/UTF_8) "&limit=" limit)
              response (read-window url)]
          (if (= 200 (.statusCode response))
            (let [{:keys [ok jobs]} (body response)]
              (cond
                (not (and (true? ok) (vector? jobs) (every? map? jobs))) {:unread :malformed-list}
                (one-seat? seat jobs) jobs
                :else {:unread :another-seat}))
            {:unread :http-status :http-status (.statusCode response)}))
        (catch InterruptedException _
          (.interrupt (Thread/currentThread))
          {:unread :interrupted})
        (catch Exception _ {:unread :read-failed}))
      {:unread :no-seat})
    {:unread :non-loopback}))

(defn- instant [s]
  (when (string? s)
    (try
      (let [time (Instant/parse s)]
        (+' (*' (.getEpochSecond time) 1000000000) (.getNano time)))
      (catch DateTimeParseException _ nil))))

(defn- timed [job]
  (assoc job :start (instant (:started-at job)) :finish (instant (:finished-at job))
         :created (instant (:created-at job))))

(defn- listed-job? [jobs id]
  {:pre [(vector? jobs)]}
  (some? (some (fn [job] (= id (get job :job-id))) jobs)))

(defn- inside-turn? [jobs job]
  {:pre [(vector? jobs) (map? job)]}
  ;; futon3c attach-notes! and delivered-note: a held note is marked done
  ;; only when its text is put into the prompt of the turn it names, so its
  ;; tokens are in that turn's total. Agency never runs it as a turn of its own.
  (and (true? (get job :note?))
       (= "done" (get job :state))
       (nil? (get job :started-at))
       (string? (get-in job [:note-delivery :turn-job-id]))
       (not= (get job :job-id) (get-in job [:note-delivery :turn-job-id]))
       (listed-job? jobs (get-in job [:note-delivery :turn-job-id]))))

(defn- running-or-delivered? [event]
  (contains? #{"running" "delivered"} (get event :type)))

(defn- never-ran? [job]
  {:pre [(map? job)]}
  ;; futon3c mark-invoke-job-running! alone sets started-at and appends the
  ;; "running" event, and only from queued or activating; an inbox delivery
  ;; appends "delivered". A job with neither, in one of these states, never
  ;; began a turn. A compacted job has lost its events and is kept.
  (and (nil? (get job :started-at))
       (contains? #{"queued" "held" "activating" "cancelled" "failed" "deduped" "timeout"}
                  (get job :state))
       (nil? (get job :events-trimmed))
       (vector? (get job :events))
       (not (empty? (get job :events)))
       (not (some running-or-delivered? (get job :events)))))

(defn- turn-jobs [jobs]
  {:pre [(vector? jobs) (every? map? jobs)]}
  (filterv (fn [job] (not (or (inside-turn? jobs job) (never-ran? job)))) jobs))

(defn token-cost
  "Decode Agency times at the edge before comparing exact session totals.
   The list is one seat's jobs, nil, or an unread list with its reason.
   A note that arrived inside a listed turn, and a job that never began a
   turn, are not jobs between turns."
  [job jobs]
  (if (sequential? jobs)
    (cost/token-cost (timed job) (mapv timed (turn-jobs (vec jobs))))
    (let [cost (cost/token-cost (timed job) nil)]
      (if (and (map? jobs) (= :list-unread (:unknown cost)))
        (assoc cost :unread (:unread jobs))
        cost))))

(defn- ask-job! [request base deadline-ms pause-ms]
  (let [id (send! request base deadline-ms)]
    (if (:refusal id)
      (assoc id :exchange (assoc (select-keys id [:job-id]) :request request))
      (let [reply (await-reply id base deadline-ms pause-ms)]
        (if (:refusal reply)
          (let [last-job (:last-job reply)]
            (assoc reply :exchange {:request request :job-id id
                                    :agent-id (:agent-id last-job) :reply (:result last-job)}))
          {:job reply})))))

(defn- ask! [request read-answer base deadline-ms pause-ms]
  (let [{:keys [job] :as result} (ask-job! request base deadline-ms pause-ms)]
    (if job
      (assoc-in (read-answer request job) [:exchange :meter]
                (select-keys job [:job-id :agent-id :session-id :started-at :finished-at :usage]))
      result)))

(defn- stopped [outcome record]
  (assoc (dissoc outcome :exchange) :record record))

(defn- metered? [meter]
  (and (= "codex" (get-in meter [:usage :source]))
       (string? (:session-id meter)) (not (str/blank? (:session-id meter)))))

(defn- meter-window
  "One read of each metered seat's own list, in the order the seats were asked.
   A seat's cost is read only from its list; an unmetered job reads none."
  [base meters]
  (reduce (fn [lists meter]
            (let [seat (:agent-id meter)]
              (if (contains? lists seat) lists (assoc lists seat (recent-jobs base seat seat-window)))))
          {} (filter metered? meters)))

(defn- seat-cost [lists job]
  (token-cost job (get lists (:agent-id job))))

(defn- single-seat! [role request read-answer base deadline-ms pause-ms]
  (if (:refusal request)
    request
    (let [{:keys [job exchange] :as outcome} (ask-job! request base deadline-ms pause-ms)
          cost (seat-cost (meter-window base [job])
                          (or job (select-keys exchange [:job-id :agent-id])))
          result (if job (read-answer request job cost) outcome)
          measured (assoc (:exchange result) :cost cost)
          step (cost/single-cost role cost)]
      (assoc result :exchange measured :record {role measured :step-cost step}))))

(defn adequacy!
  "Ask one seat about an accepted fit's statement. Keep the judgment pieces
   and the exchange, including the sole judge's cost. Lean does not
   specify how a question reaches a seat."
  ([request]
   (adequacy! request default-base default-deadline-ms default-pause-ms))
  ([request base deadline-ms pause-ms]
   (single-seat! :judge request (fn [q job _cost] (seats/read-adequacy q job))
                 base deadline-ms pause-ms)))

(defn write-pattern!
  "Ask once for LifecycleClick.supply or noAnswer. Transport, tokens and file text are
   outside Lean. An unknown cost does not withhold the writer's answer."
  ([request date]
   (write-pattern! request date default-base default-deadline-ms default-pause-ms))
  ([request date base deadline-ms pause-ms]
   (if (:refusal request)
     request
     (let [result (single-seat! :writer request
                                (fn [q job _cost] (patterns/written-pattern q job date))
                                base deadline-ms pause-ms)
           exchange (update (:exchange result) :request dissoc :catalogue)]
       (assoc result :exchange exchange :record (assoc (:record result) :writer exchange))))))

(defn list-conditions!
  "Ask once for unjudged quotations. LifecycleClick.QuotedCondition and
   JudgedList.lister at b000c54228 describe the passages and their lister.
   Transport and token costs are outside Lean. A list supplies no observation,
   so unknown cost leaves it intact. Keep the reading and hash in the exchange
   without repeating the mission text."
  ([request]
   (list-conditions! request default-base default-deadline-ms default-pause-ms))
  ([request base deadline-ms pause-ms]
   (if (:refusal request)
     request
     (let [result (single-seat! :lister request
                                (fn [q job _cost] (conditions/read-conditions q job))
                                base deadline-ms pause-ms)
           exchange (update (:exchange result) :request dissoc :text)]
       (assoc result :exchange exchange :record (assoc (:record result) :lister exchange))))))

(defn- settled [returns rounds outcome]
  (assoc outcome :record {:rounds rounds :returns returns :returned (max 0 (dec (count rounds)))
                          :step-cost (cost/conditions-cost rounds)}))

(defn- conditions-round! [request judge n base deadline-ms pause-ms]
  (let [listing (list-conditions! request base deadline-ms pause-ms)
        lister (:exchange listing)
        round {:lister (if (:refusal listing) lister
                           (assoc lister :listing (dissoc listing :exchange :record)))}]
    (if (:refusal listing)
      {:round round :outcome (assoc (select-keys listing [:refusal]) :role :lister :round n)}
      (let [{:keys [mission-id benefits titles text reading]} request
            question (conditions/conditions-judge-request mission-id benefits titles text reading listing judge)
            judgment (single-seat! :judge question
                                   (fn [q job _cost] (conditions/read-conditions-judgment q job))
                                   base deadline-ms pause-ms)
            exchange (when-let [x (:exchange judgment)]
                       (-> x
                           (update :request dissoc :text :listing)
                           (assoc-in [:request :listing-round] n)
                           (merge (select-keys judgment [:kind :struck :left-out :receipt]))))]
        {:round (cond-> round exchange (assoc :judge exchange))
         :listing listing :judgment judgment
         :outcome (when (:refusal judgment)
                    {:refusal (:refusal judgment) :role :judge :round n})}))))

(defn settle-conditions!
  "Ask for and judge a list, returning named omissions to the lister at
   most returns times. LifecycleClick.JudgedList at b000c54228 determines
   the list's shape. The questions, returns and token costs are outside
   Lean under claude-67's provisional item 25 ruling of 2026-12-31 21:24 UTC.
   The caller supplies the limit. Unknown cost does not withhold a list.
   Record each listing once, referenced by
   its round from the judge's request. Cost keys are [round role]."
  ([request judge returns]
   (settle-conditions! request judge returns default-base default-deadline-ms default-pause-ms))
  ([request judge returns base deadline-ms pause-ms]
   (let [refusal (cond
                   (:refusal request) (:refusal request)
                   (not (and (integer? returns) (<= 0 returns))) :invalid-returns
                   (not (and (seats/written? (:to request)) (seats/written? judge))) :unnamed-seat
                   (= (:to request) judge) :same-seat)]
     (if refusal
       (settled returns [] {:refusal refusal})
       (loop [question request rounds []]
         (let [n (inc (count rounds))
               {:keys [round listing judgment outcome]}
               (conditions-round! question judge n base deadline-ms pause-ms)
               history (conj rounds round)]
           (cond
             outcome (settled returns history outcome)
             (= :judged-list (:kind judgment))
             (settled returns history (select-keys judgment [:kind :list]))
             (> n returns)
             (settled returns history {:refusal :still-left-out :left-out (:left-out judgment)})
             :else
             (let [again (conditions/conditions-again-request request listing judgment)]
               (if (:refusal again)
                 (settled returns history {:refusal (:refusal again) :role :lister :round (inc n)})
                 (recur again history))))))))))

(defn split-draft!
  "Ask the fitter for an unreviewed proposal. LifecycleSplit.Proposal and
   Fitted at 1a1bc4ca06 identify the proposer. Transport and token costs
   are outside Lean. A draft supplies no observation, so an unknown cost
   leaves the answer intact. No click calls this function yet."
  ([request]
   (split-draft! request default-base default-deadline-ms default-pause-ms))
  ([request base deadline-ms pause-ms]
   (single-seat! :draft request (fn [q job _cost] (splits/drafted-proposal q job))
                 base deadline-ms pause-ms)))

(defn split-review!
  "Ask one judge about a split. LifecycleSplit.approved at 1a1bc4ca06
   uses the assembly review, part votes and feasibility observations.
   Transport and token accounting are outside Lean. Only the reviewing
   job supplies the cost level. If it has none, keep the judgment and
   omit the level on all readings made by that job."
  ([request low medium]
   (split-review! request low medium default-base default-deadline-ms default-pause-ms))
  ([request low medium base deadline-ms pause-ms]
   (single-seat! :judge request
                 (fn [q job cost]
                   (splits/reviewed-proposal q (:proposal q) job
                                             (cost/cost-level (:tokens cost) low medium)))
                 base deadline-ms pause-ms)))

(defn- measure-exchange [jobs {:keys [meter] :as exchange}]
  (let [job (or meter (select-keys exchange [:job-id :agent-id]))]
    (assoc (dissoc exchange :meter) :cost (seat-cost jobs job))))

(defn- measure-fits [result base]
  (let [{:keys [fit judges]} (:record result)
        jobs (meter-window base (map :meter (cons fit judges)))
        author (measure-exchange jobs fit)
        reviews (mapv (partial measure-exchange jobs) judges)]
    (assoc result :record {:fit author :judges reviews
                           :step-cost (cost/fit-step-cost (:cost author) (mapv :cost reviews))})))

(defn- writer-conflict
  "LifecycleClick.mayJudge at 53effdc754 compares hashes. Check once
   the fitter has named the pattern, before posting any judgment. A
   refused comparison is handed back, so nothing is posted on it either."
  [view saved judge-id key]
  {:pre [(or (nil? view) (map? view)) (or (nil? saved) (map? saved))
         (vector? key)]}
  (when view
    (let [allowed (lifecycle/may-judge? view saved (get key 1) judge-id)]
      (cond
        (:refusal allowed) allowed
        allowed nil
        :else {:refusal :same-seat :writer-judged {:writer judge-id :pattern key}}))))

(defn- first-conflict
  ([view saved judge-id fits]
   {:pre [(vector? fits)]}
   (first-conflict view saved judge-id fits 0))
  ([view saved judge-id fits i]
   {:pre [(vector? fits) (<= 0 i (count fits))]
    :decreases (- (count fits) i)}
    (if (= i (count fits))
      nil
      (let [conflict (writer-conflict view saved judge-id (:pattern (get fits i)))]
        (if conflict conflict (recur view saved judge-id fits (inc' i)))))))

(defn- judge-fits! [fits judge-id base deadline-ms pause-ms]
  (let [record {:fit (update (:exchange fits) :request dissoc :catalogue)}]
    (loop [judgments []]
      (let [position (count judgments)]
        (if (= position (count (:fits fits)))
          (seats/fits-answer fits judgments)
          (let [request (seats/fit-judge-request fits position judge-id)
                judgment (if (:refusal request)
                           request
                           (ask! request seats/read-fit-judgment base deadline-ms pause-ms))
                answers (conj judgments judgment)]
            (if (:refusal judgment)
              (stopped (assoc judgment :position position)
                       (assoc record :judges (vec (keep :exchange answers))))
              (recur answers))))))))

(defn fits!
  "Ask for every fit once, then ask one independent judge about each fit in
   order. Stop at the first refusal, retaining every exchange so far. The
   answer is LifecycleClick.VerdictOn.fit or noneFits at f081619236. Lean
   does not specify transport, deadlines or lost replies. Costs use
   each seat's own job list and count only questions sent."
  ([fits-request judge-id]
   (fits! fits-request judge-id default-base default-deadline-ms default-pause-ms))
  ([fits-request judge-id base deadline-ms pause-ms]
   (fits! fits-request judge-id base deadline-ms pause-ms nil nil))
  ([fits-request judge-id base deadline-ms pause-ms view saved]
   (cond
     (:refusal fits-request) fits-request
     (= judge-id (:to fits-request)) {:refusal :same-seat}
     :else
     (let [fits (ask! fits-request seats/read-fits base deadline-ms pause-ms)
           refusal (or (when (:refusal fits) fits)
                       (first-conflict view saved judge-id (or (:fits fits) [])))]
       (measure-fits
        (if refusal
          (stopped refusal {:fit (update (:exchange fits) :request dissoc :catalogue) :judges []})
          (judge-fits! fits judge-id base deadline-ms pause-ms))
        base)))))

(defn- measure-first-split [result base]
  (let [record (:record result)
        window (meter-window base [(:meter (:draft record)) (:meter (:judge record))])
        exchanges (update-vals record (partial measure-exchange window))
        cost (cost/first-split-cost exchanges)]
    (assoc result :record (assoc exchanges :step-cost cost))))

(defn first-split!
  "Ask for a first split once, then ask a different seat once about its fit.
   LifecycleSplit.offeredDraft, draftFits and Fitted at dd80d94311 describe
   the proposal. A decline is noAnswer at 53effdc754. Transport, deadlines and
   tokens are outside Lean. Read each seat's list after the final question.
   A missing cost withholds nothing."
  ([request saved catalogue judge-id]
   (first-split! request saved catalogue judge-id default-base default-deadline-ms default-pause-ms))
  ([request saved catalogue judge-id base deadline-ms pause-ms]
   (first-split! request saved catalogue judge-id base deadline-ms pause-ms nil))
  ([request saved catalogue judge-id base deadline-ms pause-ms view]
   (cond
     (:refusal request) request
     (not (seats/written? judge-id)) {:refusal :unnamed-seat :record {:step-cost {:instrument 0 :tokens 0}}}
     (= judge-id (:to request)) {:refusal :same-seat :record {:step-cost {:instrument 0 :tokens 0}}}
     :else
     (let [drafted (ask! request splits/read-first-split base deadline-ms pause-ms)
           record {:draft (update (:exchange drafted) :request dissoc :patterns)}
           result (if (:draft drafted)
                    (let [key (get-in drafted [:draft :fit :pattern])
                          question (or (writer-conflict view saved judge-id key)
                                       (splits/first-fit-judge-request drafted saved catalogue judge-id))]
                      (if (:refusal question)
                        (stopped question record)
                        (splits/judged-draft drafted
                                             (ask! question seats/read-fit-judgment base deadline-ms pause-ms))))
                    (stopped drafted record))]
       (measure-first-split result base)))))

(defn- judge-seat-refusal [request judge]
  (let [reason (cond
                 (not (seats/written? judge)) :unnamed-seat
                 (= judge (:to request)) :same-seat
                 :else nil)]
    (when reason
      {:refusal reason :seat judge :record {:step-cost {:instrument 0 :tokens 0}}})))

(defn- without-request-text [exchange]
  (update exchange :request dissoc :text))

(defn- compact-judge-exchange [exchange]
  (update-in (without-request-text exchange) [:request :answer :exchange] without-request-text))

(defn- measure-reading [result base first-role]
  (let [record (:record result)
        first-exchange (get record first-role)
        judge (:judge record)
        window (meter-window base [(:meter first-exchange) (:meter judge)])
        measured-first (assoc record first-role (measure-exchange window first-exchange))
        exchanges (if judge
                    (assoc measured-first :judge (measure-exchange window judge))
                    (dissoc measured-first :judge))]
    (assoc result :record
           (assoc exchanges :step-cost (cost/two-seat-cost exchanges first-role)))))

(defn- record-reading [result base first-role]
  ;; Compact only the record, after the readers have joined the full answers.
  (let [measured (measure-reading result base first-role)
        first-compacted (update-in measured [:record first-role] without-request-text)]
    (if (get-in measured [:record :judge])
      (update-in first-compacted [:record :judge] compact-judge-exchange)
      first-compacted)))

(defn skim!
  "Ask for one reader's answer and one judgment, then give one SkimReply
   (WholeClickSkim.skim at f80f00d402, LifecycleClick.SkimReply at 27417f110c).
   Transport, deadlines, lost replies and tokens are the frame's, outside Lean."
  ([request judge-id]
   (skim! request judge-id default-base default-deadline-ms default-pause-ms))
  ([request judge-id base deadline-ms pause-ms]
   (if (:refusal request)
     request
     (or (judge-seat-refusal request judge-id)
         (let [answer (ask! request skims/read-skim base deadline-ms pause-ms)
               question (skims/skim-judge-request request answer judge-id)
               judgment (when-not (:refusal question)
                          (ask! question skims/read-skim-judgment base deadline-ms pause-ms))
               reply (if (:refusal question) question (skims/skim-reply answer judgment))
               seat (if (:refusal answer) (:to request) judge-id)
               result (if (:refusal reply)
                        {:refusal (:refusal reply) :seat seat}
                        {:reply reply})
               record {:reader (:exchange answer) :judge (:exchange judgment)}]
           (record-reading (assoc result :record record) base :reader))))))

(defn- naming-transport-seat [answer seat]
  (if (and (:refusal answer) (not (:seat answer)))
    (assoc answer :seat seat)
    answer))

(defn name!
  "Ask the proposer once, and judge only a usable, unbarred name. Give
   WholeClickNaming.asked its NamingProposal or nil (d05413fffe).
   Transport, deadlines, lost replies and tokens are outside Lean. A lost
   reply is a frame refusal, distinct from an arrived but unusable reply."
  ([request judge-id]
   (name! request judge-id default-base default-deadline-ms default-pause-ms))
  ([request judge-id base deadline-ms pause-ms]
   (if (:refusal request)
     request
     (or (judge-seat-refusal request judge-id)
         (let [answer (naming-transport-seat
                       (ask! request naming/read-naming base deadline-ms pause-ms) (:to request))
               question (naming/naming-judge-request request answer judge-id)
               judgment (when (= :naming-judgment (:kind question))
                          (naming-transport-seat
                           (ask! question naming/read-naming-judgment base deadline-ms pause-ms)
                           judge-id))]
           (record-reading (naming/naming-proposal answer judgment) base :proposer))))))

(def ^:private git-timeout-ms 10000)

(defn- start-git [repo args]
  (let [command (into ["git" "--no-pager" "--no-optional-locks" "--no-replace-objects" "-C" repo] args)
        builder (ProcessBuilder. ^java.util.List command)
        env (.environment builder)]
    ;; Only the repository check reads git's messages. Elsewhere a warning
    ;; would be taken for an answer, such as a branch name.
    (if (= "rev-parse" (first args))
      (.redirectErrorStream builder true)
      (.redirectError builder ProcessBuilder$Redirect/DISCARD))
    ;; Resolve the named repository, independent of the caller's Git context.
    (doseq [key ["GIT_DIR" "GIT_WORK_TREE" "GIT_COMMON_DIR" "GIT_OBJECT_DIRECTORY"
                 "GIT_ALTERNATE_OBJECT_DIRECTORIES" "GIT_NAMESPACE"]]
      (.remove env key))
    (.put env "LC_ALL" "C")
    (.put env "GIT_TERMINAL_PROMPT" "0")
    (.put env "GIT_NO_LAZY_FETCH" "1")
    (.start builder)))

(defn- git [repo args input]
  (try
    (let [process (start-git repo args)
          ;; Drain concurrently so a long list of branches cannot fill the pipe.
          output (future (slurp (.getInputStream process) :encoding "UTF-8"))]
      (try
        (with-open [in (.getOutputStream process)]
          (when input (.write in (.getBytes ^String input StandardCharsets/UTF_8))))
        (if (.waitFor process git-timeout-ms TimeUnit/MILLISECONDS)
          (if-let [text (deref output git-timeout-ms nil)]
            {:exit (.exitValue process) :text text}
            {:refusal :git-timeout})
          {:refusal :git-timeout})
        (finally
          (when (.isAlive process) (.destroyForcibly process))
          (future-cancel output))))
    (catch InterruptedException _
      (.interrupt (Thread/currentThread))
      {:refusal :interrupted})
    (catch IOException _ {:refusal :git-error})
    (catch java.util.concurrent.ExecutionException _ {:refusal :git-error})))

(defn- repository-error [repo]
  (if-not (.isDirectory (File. ^String repo))
    {:refusal :no-such-repo}
    (let [{:keys [exit text refusal]} (git repo ["rev-parse" "--is-inside-work-tree"
                                                 "--is-bare-repository" "--show-prefix"] nil)]
      (cond
        refusal {:refusal refusal}
        (and (= 128 exit) (str/includes? text "not a git repository")) {:refusal :no-such-repo}
        (not= 0 exit) {:refusal :git-error}
        ;; A subdirectory must not silently select its parent repository.
        (not (#{"true\nfalse\n\n" "false\ntrue\n\n"} text)) {:refusal :no-such-repo}))))

(defn- git-output [repo args]
  (let [{:keys [exit text refusal]} (git repo args nil)]
    (cond
      refusal {:unknown refusal}
      (not= 0 exit) {:unknown :git-error}
      :else text)))

(defn- containing-branches [repo commit]
  (let [result (git-output repo ["for-each-ref" (str "--contains=" commit)
                                 "--format=%(refname:strip=2)" "--" "refs/heads"])]
    (cond
      (empty? result) []
      (string? result) (str/split-lines result)
      :else result)))

(defn- main-tip [repo]
  (let [refs (git-output repo ["for-each-ref" "--format=%(refname) %(objectname)"
                               "--" "refs/heads/main" "refs/heads/master"])]
    (if (string? refs)
      (let [tips (into {} (map #(str/split % #" " 2)) (remove empty? (str/split-lines refs)))]
        (or (get tips "refs/heads/main") (get tips "refs/heads/master")
            {:unknown :no-main-branch}))
      refs)))

(defn- futon2-repo? [repo]
  ;; Linked worktrees share the primary repository's Git directory.
  (let [common (git-output repo ["rev-parse" "--path-format=absolute" "--git-common-dir"])]
    (if (string? common)
      (let [dir (File. (str/trim-newline common))]
        (if (= ".git" (.getName dir))
          (= "futon2" (.getName (.getParentFile dir)))
          (= "futon2.git" (.getName dir))))
      common)))

(defn- closed-source? [path]
  (or (str/starts-with? path "generic/src/futon2/")
      (str/starts-with? path "src/futon2/aif/wm/")))

(defn- work-location [repo commit]
  (let [branches (containing-branches repo commit)
        futon2? (futon2-repo? repo)
        tip (main-tip repo)
        base (if (string? tip)
               (git-output repo ["merge-base" "--end-of-options" commit tip])
               tip)
        paths (if (string? base)
                (git-output repo ["diff" "--no-ext-diff" "--no-textconv" "--no-renames" "--name-only" "-z"
                                  "--end-of-options" (str/trim-newline base) commit "--"])
                base)
        changed (if (string? paths)
                  (if (empty? paths) [] (str/split paths #"\u0000"))
                  paths)]
    ;; The merge base equals the commit exactly when the tip contains it.
    (cond-> {:branches branches :changed changed
             :merged (if (map? changed) changed (= commit (str/trim-newline base)))}
      futon2? (assoc :closed-set (cond
                                  (map? futon2?) futon2?
                                  (map? changed) changed
                                  :else (filterv closed-source? changed))))))

(defn read-commit
  "Check the exact object named by a validated work report. Batch mode
   reports a missing object separately from an error and does not peel tags.
   Once the commit is found, branch, diff and ancestry checks are evidence
   only. A failed lookup names its reason without refusing the work."
  [{:keys [repo commit]}]
  (or (repository-error repo)
      (let [{:keys [exit text refusal]}
            (git repo ["cat-file" "--batch-check=%(objectname) %(objecttype)" "--end-of-options"]
                 (str commit "\n"))]
        (cond
          refusal {:refusal refusal}
          (not= 0 exit) {:refusal :git-error}
          (= text (str commit " missing\n")) {:refusal :no-such-commit}
          (= text (str commit " commit\n")) (work-location repo commit)
          (some #(= text (str commit " " % "\n")) ["blob" "tree" "tag"]) {:refusal :not-a-commit}
          :else {:refusal :git-error}))))

(defn- measure-role [window record role]
  (if-let [meter (get-in record [role :meter])]
    (assoc record role (assoc (dissoc (get record role) :meter) :cost (seat-cost window meter)))
    record))

(defn- measured-fill
  "Each seat's own list for the work, its judge and any second reading. The
   worker's argument was measured when it came back."
  [result base]
  (let [record (:record result)
        roles [:work :judge :second-judge :part-judge]
        window (meter-window base (keep (fn [role] (get-in record [role :meter])) roles))
        exchanges (reduce (partial measure-role window) record roles)]
    (assoc result :record (assoc exchanges :step-cost (cost/fill-cost exchanges)))))

(defn- exchange-of
  "The exchange of one added question, with the reason a reply was refused."
  [result]
  (merge (:exchange result) (select-keys result [:kind :refusal :reason :keys :as-stated])))

(defn- repeat-answer?
  "LifecycleClick.seenFill and LifecycleSplit.repeatedRevision: the click
   would refuse this reading as a repeat, so an argument could change nothing."
  [saved first-fill]
  (let [observation (:observation first-fill)
        id (:hole-id observation)
        statement (:statement first-fill)
        revision (:artifact-revision observation)]
    (boolean (and (map? saved) (vector? (:trail saved))
                  (string? id) (string? statement) (string? revision)
                  (or (lifecycle/repeated-revision? saved id observation)
                      (lifecycle/seen-fill? saved id statement revision))))))

(defn- argue?
  [saved first-fill]
  (and (= :recorded-mismatch (get-in first-fill [:observation :value]))
       (not (repeat-answer? saved first-fill))))

(defn- rebuttal! [grounded judgment base deadline-ms pause-ms]
  (let [request (seats/rebuttal-request grounded judgment)]
    (if (:refusal request)
      request
      (ask! request seats/read-rebuttal base deadline-ms pause-ms))))

(defn- second-reading! [judgment argument base deadline-ms pause-ms]
  (let [request (seats/second-judge-request judgment argument)]
    (if (:refusal request)
      request
      (ask! request (partial seats/read-second-judgment judgment) base deadline-ms pause-ms))))

(defn- measured-now [base exchange]
  (let [meter (:meter exchange)
        job (or meter (select-keys exchange [:job-id :agent-id]))]
    (assoc (dissoc exchange :meter) :cost (seat-cost (meter-window base [meter]) job))))

(defn- added-questions!
  "The worker may argue once, then the same judge reads once more. The
   second judge is asked only when the argument came back with a readable
   cost. An argument that was not sent leaves no exchange."
  [grounded judgment base worker-deadline-ms judge-deadline-ms pause-ms]
  (let [argument (rebuttal! grounded judgment base worker-deadline-ms pause-ms)
        rebuttal (when (:exchange argument) (measured-now base (exchange-of argument)))
        second-answer (when (and (= :argument (:kind argument))
                                 (some? (get-in rebuttal [:cost :tokens])))
                        (second-reading! judgment argument base judge-deadline-ms pause-ms))]
    {:argument argument :second second-answer
     :record (cond-> {}
               rebuttal (assoc :rebuttal rebuttal)
               (:exchange second-answer) (assoc :second-judge (exchange-of second-answer)))}))

(defn- reviewed
  "LifecycleClick.finalVerdict reads the review fill-review gives. A
   second reading whose cost cannot be read is kept in the record only."
  [measured grounded judgment argument second-answer]
  (let [usable (when (some? (get-in measured [:record :second-judge :cost :tokens])) second-answer)
        review (get (seats/fill-review grounded judgment argument usable) 1)]
    (if review (assoc measured :review review) (dissoc measured :review))))

(defn- note-sha256
  "The SHA-256 of the judge's note, read at its receipt. Only an absolute
   path to a regular file is read; otherwise nil, and the answer is unusable."
  [judgment]
  (let [receipt (get-in judgment [:report :receipt])
        file (when (string? receipt) (File. ^String receipt))]
    (when (and file (.isAbsolute file) (.isFile file))
      (try (host/sha256 (Files/readAllBytes (.toPath file)))
           (catch IOException _ nil)))))

(defn- part-answer
  "seats/judge-answer of the judgment that was asked whether the part can be
   done as stated. A job that was sent but not measured gives no answer."
  [judgment exchange]
  (if (and (some? exchange) (nil? (get-in exchange [:cost :tokens])))
    {:refusal :unmeasured}
    (seats/judge-answer judgment (when (contains? (get judgment :as-stated) :answer)
                                   (note-sha256 judgment)))))

(defn- with-part-answer
  "Keep the split index and the answer beside the reading that stands, for
   the click's VerdictOn.withReading. Nothing is added without an index."
  [result split-index judgment role]
  (if (nil? split-index)
    result
    (assoc (assoc result :split-index split-index)
           :part-answer (part-answer judgment (get-in result [:record role])))))

(defn- part-index
  "LifecycleSplit.Refuted: the standing split in which the asked row is an
   open part, in the save before the step; nil when there is none."
  [saved work-request]
  (when (and (map? saved) (string? (:row-id work-request)))
    (refuted/standing-split saved (:row-id work-request))))

(defn- repeat-report?
  "LifecycleClick.seenReport: the click would refuse this report as a repeat."
  [saved work]
  (let [id (get-in work [:exchange :request :row-id])
        worker (get-in work [:exchange :agent-id])
        receipt (get-in work [:exchange :job-id])]
    (boolean (and (map? saved) (vector? (:trail saved))
                  (string? id) (string? worker) (string? receipt)
                  (lifecycle/seen-report? saved id worker receipt)))))

(defn- not-done-fill!
  "After a worker's not done on an open part of a standing split, one
   question to the click's work judge, never the worker; none for a report
   the click would refuse as a repeat. This timing is the frame's choice
   (claude-67, item 37), not a Lean statement."
  [work-request work judge-id saved split-index base deadline-ms pause-ms]
  (let [stopped-work (stopped work {:work (:exchange work)})]
    (if (or (nil? split-index) (repeat-report? saved work))
      (measured-fill stopped-work base)
      (let [request (seats/not-done-judge-request work-request work split-index judge-id)
            judgment (if (:refusal request)
                       request
                       (ask! request seats/read-not-done-judgment base deadline-ms pause-ms))
            record (cond-> (:record stopped-work)
                     (:exchange judgment) (assoc :part-judge (exchange-of judgment)))]
        (with-part-answer (measured-fill (assoc stopped-work :record record) base)
                          split-index judgment :part-judge)))))

(defn- first-reading! [work-request grounded judge-id split-index base deadline-ms pause-ms]
  (let [request (seats/as-stated-judge-request
                 (seats/work-judge-request work-request grounded judge-id) split-index)]
    (if (:refusal request)
      request
      (ask! request seats/read-work-judgment base deadline-ms pause-ms))))

(defn- standing-part-answer
  "The answer beside the reading that stands: the second judgment when
   fill-review used it, else the first."
  [result split-index judgment second-answer]
  (if (some? (get-in result [:review :rebuttal 1]))
    (with-part-answer result split-index second-answer :second-judge)
    (with-part-answer result split-index judgment :judge)))

(defn- judged-fill!
  "The first reading, and after a mismatch the added questions. Which
   questions are sent, and when, is the frame's choice, not a Lean statement."
  [work-request grounded judge-id saved split-index base worker-deadline-ms judge-deadline-ms pause-ms]
  (let [judgment (first-reading! work-request grounded judge-id split-index base judge-deadline-ms pause-ms)
        record (cond-> {:work (:exchange grounded)}
                 (:exchange judgment) (assoc :judge (:exchange judgment)))
        first-fill (if (:refusal judgment) judgment (seats/fill-observation grounded judgment))]
    (cond
      (:refusal first-fill) (measured-fill (stopped first-fill record) base)
      (not (argue? saved first-fill)) (with-part-answer (measured-fill first-fill base) split-index judgment :judge)
      :else
      (let [{argument :argument second-answer :second :as added}
            (added-questions! grounded judgment base worker-deadline-ms judge-deadline-ms pause-ms)
            combined (assoc first-fill :record (merge (:record first-fill) (:record added)))]
        (standing-part-answer (reviewed (measured-fill combined base) grounded judgment argument second-answer)
                              split-index judgment second-answer)))))

(defn fill!
  "Send the work question once, ground its commit, then ask a different
   seat to judge the work. After a mismatch only, offer the worker one
   argument and, if the worker argues, ask the first judge once more: at
   most four jobs. No added question for a reading the click would refuse
   as a repeat; saved is the mission as saved before this step, nil when
   there is none. Deadlines are separate elapsed milliseconds: the worker's
   for the work and the argument, the judge's for both readings. Keep the
   commit and its location with the work exchange. The observation has no
   cost label. The frame measures the step separately, every job counted.
   When the row is an open part of a standing split, the judge is also
   asked whether the part can be done as stated, and after a worker's not
   done one judge is asked that alone (the frame's choice, item 37)."
  ([work-request judge-id worker-deadline-ms judge-deadline-ms]
   (fill! work-request judge-id default-base worker-deadline-ms judge-deadline-ms default-pause-ms))
  ([work-request judge-id base worker-deadline-ms judge-deadline-ms pause-ms]
   (fill! work-request judge-id base worker-deadline-ms judge-deadline-ms pause-ms nil))
  ([work-request judge-id base worker-deadline-ms judge-deadline-ms pause-ms saved]
   (cond
     (:refusal work-request) work-request
     (= judge-id (:to work-request)) {:refusal :same-seat}
     :else
     (let [work (ask! work-request seats/read-work base worker-deadline-ms pause-ms)
           record {:work (:exchange work)}
           checked (when (= :work (:kind work)) (read-commit (get-in work [:report :artifact])))
           split-index (part-index saved work-request)]
       (cond
         (= :not-done (:kind work))
         (not-done-fill! work-request work judge-id saved split-index base judge-deadline-ms pause-ms)
         (not= :work (:kind work)) (measured-fill (stopped work record) base)
         (:refusal checked) (measured-fill (stopped checked record) base)
         :else
         (judged-fill! work-request
                       (assoc work :exchange (merge (:exchange work) checked
                                                    {:artifact (get-in work [:report :artifact])}))
                       judge-id saved split-index base worker-deadline-ms judge-deadline-ms pause-ms))))))
