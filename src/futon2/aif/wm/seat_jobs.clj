(ns futon2.aif.wm.seat-jobs
  "Ask two independent seats for typing or a partial fill observation.
   Agency handles transport. Seat-requests owns reply content. The frame
   checks the worker's commit before asking for a judgment.
   Deadlines are elapsed milliseconds per job. A timed-out job remains
   available by ID. A POST of uncertain outcome is never retried."
  (:require [clojure.data.json :as json]
            [clojure.string :as str]
            [futon2.aif.wm.seat-requests :as seats])
  (:import [java.io File IOException]
           [java.lang ProcessBuilder$Redirect]
           [java.net InetAddress ProxySelector URI URLEncoder]
           [java.net.http HttpClient HttpClient$Redirect HttpClient$Version
            HttpRequest HttpRequest$BodyPublishers HttpResponse$BodyHandlers]
           [java.nio.charset StandardCharsets]
           [java.time Duration]
           [java.util.concurrent TimeUnit]))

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

(defn- judge! [request first-answer record read-answer combine base deadline-ms pause-ms]
  (if (:refusal request)
    (stopped request record)
    (let [judgment (ask! request read-answer base deadline-ms pause-ms)
          result (combine first-answer judgment)]
      (if (:refusal result)
        (stopped result (assoc record :judge (:exchange judgment)))
        result))))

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
         (judge! (seats/judge-request fit-request fit judge-id) fit record
                 seats/read-judgment seats/typing-verdict base deadline-ms pause-ms))))))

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

(defn- containing-branches [repo commit]
  (let [{:keys [exit text refusal]}
        (git repo ["for-each-ref" (str "--contains=" commit) "--format=%(refname:strip=2)"
                   "--" "refs/heads"] nil)]
    (cond
      refusal {:refusal refusal}
      (not= 0 exit) {:refusal :git-error}
      :else {:branches (if (empty? text) [] (str/split-lines text))})))

(defn read-commit
  "Check the exact object named by a validated work report. Batch mode
   reports a missing object separately from an error and does not peel tags.
   Local branch membership is evidence for the record, never a requirement."
  [{:keys [repo commit]}]
  (or (repository-error repo)
      (let [{:keys [exit text refusal]}
            (git repo ["cat-file" "--batch-check=%(objectname) %(objecttype)" "--end-of-options"]
                 (str commit "\n"))]
        (cond
          refusal {:refusal refusal}
          (not= 0 exit) {:refusal :git-error}
          (= text (str commit " missing\n")) {:refusal :no-such-commit}
          (= text (str commit " commit\n")) (containing-branches repo commit)
          (some #(= text (str commit " " % "\n")) ["blob" "tree" "tag"]) {:refusal :not-a-commit}
          :else {:refusal :git-error}))))

(defn fill!
  "Send the work question once, ground its commit, then ask a different
   seat to judge the work. Deadlines are separate elapsed milliseconds.
   Keep the containing branches with the work exchange. The observation
   still lacks cost, so this returns no fill verdict."
  ([work-request judge-id worker-deadline-ms judge-deadline-ms]
   (fill! work-request judge-id default-base worker-deadline-ms judge-deadline-ms default-pause-ms))
  ([work-request judge-id base worker-deadline-ms judge-deadline-ms pause-ms]
   (cond
     (:refusal work-request) work-request
     (= judge-id (:to work-request)) {:refusal :same-seat}
     :else
     (let [work (ask! work-request seats/read-work base worker-deadline-ms pause-ms)
           record {:work (:exchange work)}]
       (if (not= :work (:kind work))
         (stopped work record)
         (let [checked (read-commit (get-in work [:report :artifact]))]
           (if (:refusal checked)
             (stopped checked record)
             (let [grounded (update work :exchange merge checked)]
               (judge! (seats/work-judge-request work-request grounded judge-id)
                       grounded {:work (:exchange grounded)}
                       seats/read-work-judgment seats/fill-observation
                       base judge-deadline-ms pause-ms)))))))))
