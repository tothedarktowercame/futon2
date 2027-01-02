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
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.pattern-requests :as patterns]
            [futon2.aif.wm.seat-requests :as seats]
            [futon2.aif.wm.split-requests :as splits])
  (:import [java.io File IOException]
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

;; About eight hours of jobs, shared by both seats. On 2026-12-31 this
;; measured 141 of 144 finished Codex jobs, 400 measured 125 and 3000 no more.
(def ^:private usage-window 1000)
(def ^:private usage-timeout-ms 3000)

(defn- read-window [url]
  ;; Bound the body as well as the wait for headers.
  (let [req (-> (request url usage-timeout-ms) (.GET) (.build))
        pending (.sendAsync ^HttpClient @client req (HttpResponse$BodyHandlers/ofString StandardCharsets/UTF_8))]
    (try
      (.get pending usage-timeout-ms TimeUnit/MILLISECONDS)
      (finally (.cancel pending true)))))

(defn recent-jobs
  "One bounded read of the shared job window. No agent filter or retry."
  [base limit]
  (when-let [origin (loopback base)]
    (try
      (let [url (str origin "/api/alpha/invoke/jobs?limit=" limit)
            response (read-window url)]
        (when (= 200 (.statusCode response))
          (let [{:keys [ok jobs]} (body response)]
            (when (and (true? ok) (vector? jobs) (every? map? jobs)) jobs))))
      (catch InterruptedException _
        (.interrupt (Thread/currentThread))
        nil)
      (catch Exception _ nil))))

(defn- instant [s]
  (when (string? s)
    (try (Instant/parse s)
         (catch DateTimeParseException _ nil))))

(defn- timed [job]
  (assoc job :start (instant (:started-at job)) :finish (instant (:finished-at job))))

(defn- before? [a b]
  (and a b (.isBefore ^Instant a b)))

(defn- total [{:keys [input_tokens cached_input_tokens output_tokens]}]
  (when (and (every? nat-int? [input_tokens cached_input_tokens output_tokens])
             (<= cached_input_tokens input_tokens))
    (+ (- input_tokens cached_input_tokens) output_tokens)))

(defn- difference [job previous]
  (let [now (:usage job)
        then (:usage previous)
        current (total now)
        prior (total then)
        evidence {:job-id (:job-id job) :previous-job-id (:job-id previous)
                  :usage now :previous-usage then :total current :previous-total prior}]
    (cond
      (nil? then) (assoc evidence :unknown :earlier-no-usage)
      (not= "codex" (:source then)) (assoc evidence :unknown :earlier-source)
      (or (nil? current) (nil? prior)) (assoc evidence :unknown :invalid-usage)
      (or (< current prior)
          (some #(< (get now %) (get then %)) [:input_tokens :cached_input_tokens :output_tokens])
          (< (- (:input_tokens now) (:cached_input_tokens now))
             (- (:input_tokens then) (:cached_input_tokens then))))
      (assoc evidence :unknown :total-decreased)
      :else (assoc evidence :tokens (- current prior)))))

(defn token-cost
  "Difference of running totals for one finished job and its immediately
   preceding session job. A nil window means the list read failed. Never
   skip an intervening job because of its state or missing usage. Agency
   lists running and some failed jobs without a session, so a job of this
   seat with none counts as this session's."
  [job jobs]
  (let [{:keys [job-id agent-id session-id usage start finish]} (timed job)
        others (->> jobs
                    (filter #(and (not= job-id (:job-id %))
                                  (if (str/blank? (:session-id %))
                                    (= agent-id (:agent-id %))
                                    (= session-id (:session-id %)))))
                    (mapv timed))
        previous (last (sort-by :finish (filter #(and (:finish %) (before? (:finish %) start)) others)))
        unknown (fn [reason] {:job-id job-id :unknown reason})]
    (cond
      (nil? usage) (unknown :no-usage)
      (or (not (string? session-id)) (str/blank? session-id)) (unknown :no-session)
      (not= "codex" (:source usage)) (unknown :unsupported-source)
      (nil? jobs) (unknown :list-unread)
      (or (nil? start) (nil? finish) (before? finish start)) (unknown :missing-times)
      (some #(and (:start %) (not (before? finish (:start %)))
                  (or (not (before? (:start %) start))
                      (not (before? (:finish previous) (:start %)))
                      (:finish %))
                  (not (before? (:finish %) start))) others)
      (unknown :overlap)
      (nil? previous) (unknown :no-earlier-job)
      (some #(and (not= (:job-id previous) (:job-id %))
                  (or (before? (:start %) start)
                      (and (nil? (:start %)) (not (before? finish (instant (:created-at %))))))
                  (or (nil? (:finish %)) (not (before? (:finish %) (:finish previous)))))
            others)
      (unknown :intervening-job)
      :else (difference job previous))))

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

(defn- step-cost [author judge]
  (let [terms {:author (:tokens author) :judge (:tokens judge) :instrument 0}
        unknown (set (keep (fn [[role n]] (when (nil? n) role)) terms))
        known (into {} (remove (comp nil? val)) terms)]
    (if (seq unknown)
      (assoc known :unknown unknown)
      (assoc known :tokens (reduce + (vals known))))))

(defn- meter-window [base meters]
  (when (some #(and (= "codex" (get-in % [:usage :source]))
                    (string? (:session-id %)) (not (str/blank? (:session-id %)))) meters)
    (recent-jobs base usage-window)))

(defn- measured [result base author-key]
  (let [record (:record result)
        roles [author-key :judge]
        meters (keep #(get-in record [% :meter]) roles)
        jobs (meter-window base meters)
        exchanges (reduce (fn [rec role]
                            (if-let [meter (get-in rec [role :meter])]
                              (update rec role #(assoc (dissoc % :meter) :cost (token-cost meter jobs)))
                              rec))
                          record roles)]
    (assoc result :record
           (assoc exchanges :step-cost (step-cost (get-in exchanges [author-key :cost])
                                                  (get-in exchanges [:judge :cost]))))))

(defn- single-seat! [role request read-answer base deadline-ms pause-ms]
  (if (:refusal request)
    request
    (let [{:keys [job exchange] :as outcome} (ask-job! request base deadline-ms pause-ms)
          cost (token-cost (or job (select-keys exchange [:job-id :agent-id]))
                           (meter-window base [job]))
          result (if job (read-answer request job cost) outcome)
          measured (assoc (:exchange result) :cost cost)
          step (if-let [tokens (:tokens cost)]
                 {role tokens :instrument 0 :tokens tokens}
                 {:unknown #{role} :instrument 0})]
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

(defn- conditions-cost [rounds]
  (let [costs (for [[index round] (map-indexed vector rounds)
                    [role exchange] round]
                [[(inc index) role] (:cost exchange)])
        known (into {} (keep (fn [[key cost]] (when (:tokens cost) [key (:tokens cost)]))) costs)
        unknown (into {} (keep (fn [[key cost]] (when (:unknown cost) [key (:unknown cost)]))) costs)]
    (if (seq unknown)
      {:known known :unknown unknown}
      {:tokens (reduce + (vals known))})))

(defn- settled [returns rounds outcome]
  (assoc outcome :record {:rounds rounds :returns returns :returned (max 0 (dec (count rounds)))
                          :step-cost (conditions-cost rounds)}))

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
   job supplies the cost level."
  ([request low medium]
   (split-review! request low medium default-base default-deadline-ms default-pause-ms))
  ([request low medium base deadline-ms pause-ms]
   (single-seat! :judge request
                 (fn [q job cost]
                   (splits/reviewed-proposal q (:proposal q) job
                                             (seats/cost-level (:tokens cost) low medium)))
                 base deadline-ms pause-ms)))

(defn- judge! [request first-answer record read-answer combine base deadline-ms pause-ms]
  (if (:refusal request)
    (stopped request record)
    (let [judgment (ask! request read-answer base deadline-ms pause-ms)
          result (combine first-answer judgment)]
      (if (:refusal result)
        (stopped result (assoc record :judge (:exchange judgment)))
        result))))

(defn- fit-step-cost [author judges]
  (let [missing (into #{} (keep-indexed (fn [position cost]
                                         (when (nil? (:tokens cost)) [:judge position]))
                                       judges))
        judge (when (empty? missing) {:tokens (reduce + (map :tokens judges))})
        total (step-cost author judge)]
    (if (seq missing)
      (update total :unknown #(into (disj % :judge) missing))
      total)))

(defn- measure-exchange [jobs {:keys [meter] :as exchange}]
  (let [job (or meter (select-keys exchange [:job-id :agent-id]))]
    (assoc (dissoc exchange :meter) :cost (token-cost job jobs))))

(defn- measure-fits [result base]
  (let [{:keys [fit judges]} (:record result)
        jobs (meter-window base (map :meter (cons fit judges)))
        author (measure-exchange jobs fit)
        reviews (mapv (partial measure-exchange jobs) judges)]
    (assoc result :record {:fit author :judges reviews
                           :step-cost (fit-step-cost (:cost author) (mapv :cost reviews))})))

(defn- writer-conflict
  "LifecycleClick.mayJudge at 53effdc754 compares hashes. Check once
   the fitter has named the pattern, before posting any judgment."
  [view saved judge-id key]
  {:pre [(or (nil? view) (map? view)) (or (nil? saved) (map? saved))
         (vector? key)]}
  (when (and view (not (lifecycle/may-judge? view saved (get key 1) judge-id)))
    {:refusal :same-seat :writer-judged {:writer judge-id :pattern key}}))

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
   does not specify transport, deadlines or lost replies. Costs use one
   shared job window and count only questions sent."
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
        window (meter-window base (map :meter (vals record)))
        exchanges (update-vals record (partial measure-exchange window))
        known (into {:instrument 0}
                    (keep (fn [[role exchange]]
                            (when-let [tokens (get-in exchange [:cost :tokens])]
                              [role tokens])))
                    exchanges)
        unknown (set (remove #(contains? known %) (keys exchanges)))
        cost (if (seq unknown)
               (assoc known :unknown unknown)
               (assoc known :tokens (reduce + (vals known))))]
    (assoc result :record (assoc exchanges :step-cost cost))))

(defn first-split!
  "Ask for a first split once, then ask a different seat once about its fit.
   LifecycleSplit.offeredDraft, draftFits and Fitted at dd80d94311 describe
   the proposal. A decline is noAnswer at 53effdc754. Transport, deadlines and
   tokens are outside Lean. Read one cost window after the final question.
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

(defn fill!
  "Send the work question once, ground its commit, then ask a different
   seat to judge the work. Deadlines are separate elapsed milliseconds.
   Keep the commit and its location with the work exchange. The observation
   has no cost label. The frame uses the measured exchanges to decide
   whether to give the click a fill verdict."
  ([work-request judge-id worker-deadline-ms judge-deadline-ms]
   (fill! work-request judge-id default-base worker-deadline-ms judge-deadline-ms default-pause-ms))
  ([work-request judge-id base worker-deadline-ms judge-deadline-ms pause-ms]
   (cond
     (:refusal work-request) work-request
     (= judge-id (:to work-request)) {:refusal :same-seat}
     :else
     (let [work (ask! work-request seats/read-work base worker-deadline-ms pause-ms)
           record {:work (:exchange work)}]
       (measured
        (if (not= :work (:kind work))
          (stopped work record)
          (let [checked (read-commit (get-in work [:report :artifact]))]
            (if (:refusal checked)
              (stopped checked record)
              (let [grounded (update work :exchange merge checked
                                     {:artifact (get-in work [:report :artifact])})]
                (judge! (seats/work-judge-request work-request grounded judge-id)
                        grounded {:work (:exchange grounded)}
                        seats/read-work-judgment seats/fill-observation
                        base judge-deadline-ms pause-ms)))))
        base :work)))))
