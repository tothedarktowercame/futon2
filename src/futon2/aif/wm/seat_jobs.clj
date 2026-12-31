(ns futon2.aif.wm.seat-jobs
  "Ask two independent seats for LifecycleClick.VerdictOn.typing. Agency
   handles transport. Seat-requests owns reply content and the verdict.
   Deadlines are elapsed milliseconds per job. A timed-out job remains
   available by ID. A POST of uncertain outcome is never retried."
  (:require [clojure.data.json :as json]
            [futon2.aif.wm.seat-requests :as seats])
  (:import [java.net InetAddress ProxySelector URI URLEncoder]
           [java.net.http HttpClient HttpClient$Redirect HttpClient$Version
            HttpRequest HttpRequest$BodyPublishers HttpResponse$BodyHandlers]
           [java.nio.charset StandardCharsets]
           [java.time Duration]))

(def ^:private default-base "http://localhost:7070")
(def ^:private default-deadline-ms (* 45 60 1000))
(def ^:private default-pause-ms 5000)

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
            (select-keys job [:job-id :agent-id :state :result])))))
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

(defn- ask! [request read-answer base deadline-ms pause-ms]
  (let [id (send! request base deadline-ms)]
    (if (:refusal id)
      (assoc id :exchange (assoc (select-keys id [:job-id]) :request request))
      (let [reply (await-reply id base deadline-ms pause-ms)]
        (if (:refusal reply)
          (let [last-job (:last-job reply)]
            (assoc reply :exchange {:request request :job-id id
                                    :agent-id (:agent-id last-job) :reply (:result last-job)}))
          (read-answer request reply))))))

(defn- stopped [outcome record]
  (assoc (dissoc outcome :exchange) :record record))

(defn typing!
  "Send the fit, then the independent judgment. Return the verdict and both
   exchanges, or stop at the first refusal or no-fit answer with the exchanges
   so far. The catalogue is only needed while fitting."
  ([fit-request judge-id]
   (typing! fit-request judge-id default-base default-deadline-ms default-pause-ms))
  ([fit-request judge-id base deadline-ms pause-ms]
   (if (= judge-id (:to fit-request))
     {:refusal :same-seat}
     (let [fit (ask! fit-request seats/read-fit base deadline-ms pause-ms)
           record {:fit (update (:exchange fit) :request dissoc :catalogue)}]
       (if (not= :fit (:kind fit))
         (stopped fit record)
         (let [request (seats/judge-request fit-request fit judge-id)]
           (if (:refusal request)
             (stopped request record)
             (let [judgment (ask! request seats/read-judgment base deadline-ms pause-ms)
                   result (seats/typing-verdict fit judgment)]
               (if (:refusal result)
                 (stopped result (assoc record :judge (:exchange judgment)))
                 result)))))))))
