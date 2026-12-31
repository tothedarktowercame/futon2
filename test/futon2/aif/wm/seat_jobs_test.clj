(ns futon2.aif.wm.seat-jobs-test
  (:require [clojure.data.json :as json]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-first-fit-test :as example]
            [futon2.aif.wm.seat-jobs :as jobs]
            [futon2.aif.wm.seat-requests :as seats]
            [futon2.aif.wm.seat-requests-test :as replies])
  (:import [com.sun.net.httpserver HttpExchange HttpHandler HttpServer]
           [java.net InetSocketAddress]
           [java.nio.charset StandardCharsets]
           [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

;; futon3c/src/futon3c/transport/http.clj:7334–7352,7387–7406,7536–7544
;; and :8422–8430,3128–3154,14722–14738. A nil response drops the connection.
(defn- respond! [^HttpExchange exchange [status data]]
  (when status
    (let [bytes (.getBytes (json/write-str data) StandardCharsets/UTF_8)]
      (.set (.getResponseHeaders exchange) "Content-Type" "application/json")
      (.sendResponseHeaders exchange status (alength bytes))
      (with-open [out (.getResponseBody exchange)]
        (.write out bytes)))))

(defn- with-agency [answer test-fn]
  (let [server (HttpServer/create (InetSocketAddress. "127.0.0.1" 0) 0)
        calls (atom [])]
    (.createContext server "/"
                    (reify HttpHandler
                      (handle [_ exchange]
                        (try
                          (let [method (.getRequestMethod exchange)
                                path (.getPath (.getRequestURI exchange))
                                payload (when (= method "POST")
                                          (json/read-str (slurp (.getRequestBody exchange)
                                                                :encoding "UTF-8") :key-fn keyword))
                                call [method path payload]]
                            (swap! calls conj call)
                            (respond! exchange (answer call)))
                          (finally (.close exchange))))))
    (.start server)
    (try
      (test-fn (str "http://127.0.0.1:" (.getPort (.getAddress server))) calls)
      (finally (.stop server 0)))))

(def ^:private request @#'replies/request)
(def ^:private fit-reply @#'replies/fit-reply)
(def ^:private judge-report @#'replies/judge-report)

(defn- job [agent report]
  (@#'replies/job agent report))

(defn- completed [reply]
  [200 {:ok true :job (assoc reply :result-summary (subs (:result reply) 0 (min 220 (count (:result reply)))))}])

(defn- agency [fit judge]
  (fn [[method path payload]]
    (cond
      (and (= method "POST") (= path "/api/alpha/bell"))
      [202 {:ok true :accepted true :job-id (str "job-" (:agent-id payload)) :state "queued"}]
      (= ["GET" "/api/alpha/invoke/jobs/job-writer"] [method path]) (completed fit)
      (= ["GET" "/api/alpha/invoke/jobs/job-reader"] [method path]) (completed judge)
      :else [404 {:ok false :error "invoke-job-not-found"}])))

(defn- typing [base]
  (jobs/typing! request "reader" base 2000 5))

(deftest both-answers-give-the-example-verdict
  (doseq [answer [:adequate :inadequate]]
    (let [judgment (job "reader" (assoc judge-report :adequacy answer))]
      (with-agency (agency fit-reply judgment)
        (fn [base calls]
          (let [result (typing base)
                judge-request (get-in result [:record :judge :request])]
            (is (= (example/verdict answer) (:verdict result)))
            (is (= (:result fit-reply) (get-in result [:record :fit :reply])))
            (is (= (:result judgment) (get-in result [:record :judge :reply])))
            (is (not (contains? (get-in result [:record :fit :request]) :catalogue)))
            (is (= [["POST" "/api/alpha/bell"
                     {:agent-id "writer" :prompt (:prompt request) :caller "http-caller" :mode "work"}]
                    ["GET" "/api/alpha/invoke/jobs/job-writer" nil]
                    ["POST" "/api/alpha/bell"
                     {:agent-id "reader" :prompt (:prompt judge-request) :caller "http-caller" :mode "work"}]
                    ["GET" "/api/alpha/invoke/jobs/job-reader" nil]]
                   @calls))))))))

(deftest same-seat-twice-sends-nothing
  (with-agency (agency fit-reply nil)
    (fn [base calls]
      (is (= {:refusal :same-seat} (jobs/typing! request "writer" base 500 1)))
      (is (empty? @calls)))))

(deftest wrong-seat-is-reported-from-the-job
  (with-agency (agency (assoc fit-reply :agent-id "another") nil)
    (fn [base calls]
      (let [result (typing base)]
        (is (= :wrong-seat (:refusal result)))
        (is (= "another" (get-in result [:record :fit :agent-id])))
        (is (= 2 (count @calls)))))))

(deftest failed-job-is-terminal
  (let [failed (assoc fit-reply :state "failed" :failure-kind "runner" :terminal-code "failed")]
    (with-agency (agency failed nil)
      (fn [base calls]
        (let [result (typing base)]
          (is (= :job-not-done (:refusal result)))
          (is (= "job-writer" (get-in result [:record :fit :job-id])))
          (is (= 2 (count @calls))))))))

(deftest unregistered-seat-and-bad-request
  (doseq [[status refusal] [[404 :unregistered-seat] [400 :bad-request]]]
    (with-agency (constantly [status {:ok false}])
      (fn [base calls]
        (is (= refusal (:refusal (typing base))))
        (is (= ["POST"] (mapv first @calls)))))))

(deftest dropped-post-is-never-retried
  (with-agency (constantly nil)
    (fn [base calls]
      (is (= :send-unknown (:refusal (typing base))))
      (is (= ["POST"] (mapv first @calls))))))

(deftest failed-submission-retains-the-assigned-job
  ;; http.clj:7545–7549 returns an ID even when submission fails.
  (with-agency (constantly [503 {:ok false :job-id "assigned" :error "invoke-submit-failed"}])
    (fn [base calls]
      (let [result (typing base)]
        (is (= :send-unknown (:refusal result)))
        (is (= "assigned" (get-in result [:record :fit :job-id])))
        (is (= ["POST"] (mapv first @calls)))))))

(deftest deadline-leaves-the-job-available
  (let [finished (atom false)]
    (with-agency (fn [_] (completed (assoc fit-reply :state (if @finished "done" "running"))))
      (fn [base calls]
        (let [id (:job-id fit-reply)
              pending (future (jobs/await-reply id base 150 10))]
          (try
            (let [result (deref pending 1500 :still-waiting)]
              (is (= :deadline (:refusal result)))
              (is (= id (:job-id result)))
              (is (= "running" (get-in result [:last-job :state]))))
            (finally (reset! finished true)))
          (is (= fit-reply (jobs/await-reply id base 1000 5)))
          (is (every? #(= ["GET" "/api/alpha/invoke/jobs/job-writer" nil] %) @calls)))))))

(deftest failed-reads-stop-at-the-deadline
  (with-agency (constantly [503 {:ok false}])
    (fn [base calls]
      (let [result (jobs/await-reply "job-writer" base 100 5)]
        (is (= [:deadline "job-writer"] ((juxt :refusal :job-id) result)))
        (is (seq @calls))
        (is (every? #(= "GET" (first %)) @calls))))))

(deftest failed-read-between-good-reads
  (let [steps (atom [(completed (assoc fit-reply :state "activating"))
                     [503 {:ok false}]
                     (completed fit-reply)])]
    (with-agency (fn [_] (let [value (first @steps)] (swap! steps rest) value))
      (fn [base calls]
        (is (= fit-reply (jobs/await-reply "job-writer" base 1000 5)))
        (is (= ["GET" "GET" "GET"] (mapv first @calls)))))))

(deftest a-hung-read-does-not-use-up-the-deadline
  (let [first-read (atom true)]
    (with-agency (fn [_]
                   (when (compare-and-set! first-read true false) (Thread/sleep 1500))
                   (completed fit-reply))
      (fn [base calls]
        (is (= fit-reply (jobs/await-reply "job-writer" base 10000 5)))
        (is (= 2 (count @calls)))))))

(deftest every-public-waiting-and-terminal-state
  (let [states ["held" "queued" "activating" "running" "overrun" "delivered" "delivering"
                "done" "succeeded" "failed" "error" "timeout" "cancelled" "deduped"]
        remaining (atom states)]
    (with-agency (fn [_] (let [state (first @remaining)]
                           (swap! remaining rest)
                           (completed (assoc fit-reply :state state))))
      (fn [base calls]
        (doseq [state (drop 7 states)]
          (is (= state (:state (jobs/await-reply "job-writer" base 1000 1)))))
        (is (= (count states) (count @calls)))))))

(deftest whole-result-not-the-summary
  (let [long-reply (update fit-reply :result #(str (apply str (repeat 400 "象")) "\n" %))]
    (with-agency (constantly (completed long-reply))
      (fn [base _]
        (is (= long-reply (jobs/await-reply "job-writer" base 1000 1)))))))

(deftest malformed-fit-stops-before-the-judge
  (let [reply (job "writer" (assoc @#'replies/fit-report :square "bad"))]
    (with-agency (agency reply nil)
      (fn [base calls]
        (let [result (typing base)]
          (is (= :malformed-fit (:refusal result)))
          (is (contains? (:fields result) [:fit :square]))
          (is (= (:result reply) (get-in result [:record :fit :reply])))
          (is (= "job-writer" (get-in result [:record :fit :job-id])))
          (is (= 2 (count @calls))))))))

(deftest no-fit-stops-before-the-judge
  (let [reason "Two jobs need the same press."
        reply (job "writer" {:text-sha256 "hash" :none-fits reason})]
    (with-agency (agency reply nil)
      (fn [base calls]
        (let [result (typing base)]
          (is (= [:none-fits reason nil] ((juxt :kind :none-fits :refusal) result)))
          (is (= (:result reply) (get-in result [:record :fit :reply])))
          (is (= "job-writer" (get-in result [:record :fit :job-id])))
          (is (= 2 (count @calls))))))))

(deftest failed-judge-keeps-both-exchanges
  (let [reply (assoc (job "reader" judge-report) :state "failed" :result "No answer.")]
    (with-agency (agency fit-reply reply)
      (fn [base calls]
        (let [result (typing base)]
          (is (= :job-not-done (:refusal result)))
          (is (= ["job-writer" "job-reader"] (mapv #(get-in result [:record % :job-id]) [:fit :judge])))
          (is (= (:result fit-reply) (get-in result [:record :fit :reply])))
          (is (= (:result reply) (get-in result [:record :judge :reply])))
          (is (= 4 (count @calls))))))))

(deftest non-loopback-is-refused
  (doseq [origin ["http://192.0.2.1:7070" "http://localhost.example:7070"
                  "http://127.0.0.1@192.0.2.1" "http://[::]:7070" "file:///tmp"]]
    (testing origin
      (is (= :non-loopback (:refusal (jobs/send! request origin 100))))
      (is (= :non-loopback (:refusal (jobs/await-reply "job-writer" origin 100 1))))
      (is (= :non-loopback (:refusal (jobs/typing! request "reader" origin 100 1)))))))

(def ^:private work-question @#'replies/work-question)
(def ^:private judge-answer (job "judge" @#'replies/work-judgment))
(def ^:private missing-sha (apply str (repeat 40 "0")))

(defn- git! [repo & args]
  (let [{:keys [exit out err]} (apply shell/sh "git" "-C" repo
                                      "-c" "user.name=Test" "-c" "user.email=test@example.invalid"
                                      "-c" "commit.gpgsign=false" "-c" "tag.gpgsign=false" args)]
    (when-not (zero? exit) (throw (ex-info err {:args args})))
    (str/trim out)))

(defn- with-repo [test-fn]
  (let [dir (Files/createTempDirectory "work repo " (make-array FileAttribute 0))
        repo (str dir)]
    (try
      (git! repo "init" "-b" "main")
      (spit (str repo "/example") "One file.")
      (git! repo "add" "--" "example")
      (git! repo "commit" "-m" "First")
      (git! repo "branch" "review/first")
      (git! repo "tag" "-a" "annotated" "-m" "A tag")
      (git! repo "switch" "--detach")
      (git! repo "commit" "--allow-empty" "-m" "Detached")
      (let [sha #(git! repo "rev-parse" "--verify" "--end-of-options" %)]
        (test-fn {:repo repo :commit (sha "main") :tree (sha "main^{tree}")
                  :blob (sha "main:example") :tag (sha "annotated") :detached (sha "HEAD")}))
      (finally
        (doseq [file (reverse (file-seq (.toFile dir)))]
          (Files/delete (.toPath file)))))))

(defn- work-reply [repo commit]
  (job "worker" (assoc @#'replies/work-report :artifact {:repo repo :commit commit})))

(defn- post [question]
  ["POST" "/api/alpha/bell"
   {:agent-id (:to question) :prompt (:prompt question) :caller "http-caller" :mode "work"}])

(defn- read-call [seat]
  ["GET" (str "/api/alpha/invoke/jobs/job-" seat) nil])

(def ^:private work-calls [(post work-question) (read-call "worker")])

(defn- work-agency [worker judge]
  (fn [[method path payload :as call]]
    (cond
      (and (= method "POST") (= path "/api/alpha/bell"))
      [202 {:ok true :accepted true :job-id (str "job-" (:agent-id payload)) :state "queued"}]
      (= call (read-call "worker")) (completed worker)
      (= call (read-call "judge")) (completed judge)
      :else [404 {:ok false}])))

(defn- fill [base]
  (jobs/fill! work-question "judge" base 3000 1500 5))

(defn- grounded-work [reply branches]
  (assoc-in (seats/read-work work-question reply) [:exchange :branches] branches))

(deftest fill-sends-in-order-and-uses-separate-deadlines
  (with-repo
    (fn [{:keys [repo commit detached]}]
      (doseq [[sha branches] [[commit ["main" "review/first"]] [detached []]]]
        (let [reply (work-reply repo sha)
              work (grounded-work reply branches)
              question (seats/work-judge-request work-question work "judge")
              judgment (seats/read-work-judgment question judge-answer)
              expected (seats/fill-observation work judgment)
              deadlines (atom [])
              await jobs/await-reply]
          (with-agency (work-agency reply judge-answer)
            (fn [base calls]
              (with-redefs [jobs/await-reply (fn [id origin deadline pause]
                                               (swap! deadlines conj [id deadline])
                                               (await id origin deadline pause))]
                (let [result (fill base)
                      prompt (get-in result [:record :judge :request :prompt])]
                  (is (= expected result))
                  (is (= branches (get-in result [:record :work :branches])))
                  (is (= #{:cost} (:missing result)))
                  (is (not (contains? result :verdict)))
                  (is (not (contains? (:observation result) :cost)))
                  (is (= [["job-worker" 3000] ["job-judge" 1500]] @deadlines))
                  (is (= (conj work-calls (post question) (read-call "judge")) @calls))
                  (doseq [text [repo sha (get-in work-question [:typing :statement])]]
                    (is (str/includes? prompt text)))
                  (is (not (str/includes? prompt (:what @#'replies/work-report)))))))))))))

(deftest fill-same-seat-sends-nothing
  (with-agency (constantly nil)
    (fn [base calls]
      (is (= {:refusal :same-seat} (jobs/fill! work-question "worker" base 500 1000 1)))
      (is (= [] @calls)))))

(deftest not-done-keeps-the-reason
  (let [reason "The source is unavailable."
        reply (job "worker" {:text-sha256 @#'replies/exercise-hash :not-done reason})]
    (with-agency (work-agency reply nil)
      (fn [base calls]
        (let [result (fill base)]
          (is (= [:not-done reason nil] ((juxt :kind :not-done :refusal) result)))
          (is (= {:work (:exchange (seats/read-work work-question reply))} (:record result)))
          (is (= work-calls @calls)))))))

(deftest bad-objects-stop-before-judgment
  (with-repo
    (fn [{:keys [repo commit tree tag blob]}]
      (doseq [[path sha reason] [[repo missing-sha :no-such-commit]
                                 [repo tree :not-a-commit] [repo tag :not-a-commit]
                                 [repo blob :not-a-commit]
                                 [(str repo "/absent") commit :no-such-repo]
                                 [(str repo "/.git") commit :no-such-repo]]]
        (testing (str reason " " sha)
          (let [reply (work-reply path sha)]
            (with-agency (work-agency reply judge-answer)
              (fn [base calls]
                (let [result (fill base)]
                  (is (= reason (:refusal result)))
                  (is (= {:work (:exchange (seats/read-work work-question reply))} (:record result)))
                  (is (= work-calls @calls)))))))))))

(deftest a-git-warning-is-not-a-branch
  (with-repo
    (fn [{:keys [repo commit]}]
      (spit (str repo "/.git/refs/heads/broken") "not a sha\n")
      (is (str/includes? (:err (shell/sh "git" "-C" repo "for-each-ref" "refs/heads")) "broken"))
      (is (= {:branches ["main" "review/first"]}
             (jobs/read-commit {:repo repo :commit commit}))))))

(deftest git-errors-and-hangs-stop-before-judgment
  (with-repo
    (fn [{:keys [repo commit]}]
      (let [reply (work-reply repo commit)]
        (doseq [[command reason] [[["false"] :git-error] [["sleep" "2"] :git-timeout]]]
          (with-agency (work-agency reply judge-answer)
            (fn [base calls]
              (with-redefs [jobs/git-timeout-ms 50
                            jobs/start-git (fn [_ _] (.start (ProcessBuilder. ^java.util.List command)))]
                (let [result (fill base)]
                  (is (= reason (:refusal result)))
                  (is (= "job-worker" (get-in result [:record :work :job-id])))
                  (is (= (:result reply) (get-in result [:record :work :reply])))
                  (is (= work-calls @calls)))))))))))

(deftest worker-deadline-leaves-the-job-alone
  (let [running (assoc (job "worker" {}) :state "running")]
    (with-agency (work-agency running nil)
      (fn [base calls]
        ;; The pause covers the entire remaining deadline, so exactly one read.
        (let [result (jobs/fill! work-question "judge" base 300 1500 300)]
          (is (= :deadline (:refusal result)))
          (is (= "job-worker" (get-in result [:record :work :job-id])))
          (is (= (:result running) (get-in result [:record :work :reply])))
          (is (= work-calls @calls)))))))

(deftest dropped-judge-post-keeps-the-worker
  (with-repo
    (fn [{:keys [repo commit]}]
      (let [reply (work-reply repo commit)
            answer (work-agency reply nil)
            work (grounded-work reply ["main" "review/first"])
            question (seats/work-judge-request work-question work "judge")]
        (with-agency (fn [call] (when-not (= (post question) call) (answer call)))
          (fn [base calls]
            (let [result (fill base)]
              (is (= :send-unknown (:refusal result)))
              (is (= (:exchange work) (get-in result [:record :work])))
              (is (= {:request question} (get-in result [:record :judge])))
              (is (= (conj work-calls (post question)) @calls)))))))))

(deftest fill-uses-the-job-seat
  (with-repo
    (fn [{:keys [repo commit]}]
      (let [reply (work-reply repo commit)
            work (grounded-work reply ["main" "review/first"])
            question (seats/work-judge-request work-question work "judge")]
        (doseq [[worker judge key expected] [[(assoc reply :agent-id "other") judge-answer :work work-calls]
                                              [reply (assoc judge-answer :agent-id "other") :judge
                                               (conj work-calls (post question) (read-call "judge"))]]]
          (with-agency (work-agency worker judge)
            (fn [base calls]
              (let [result (fill base)]
                (is (= :wrong-seat (:refusal result)))
                (is (= "other" (get-in result [:record key :agent-id])))
                (is (= expected @calls))))))))))
