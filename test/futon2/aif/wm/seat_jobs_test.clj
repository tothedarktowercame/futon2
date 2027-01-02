(ns futon2.aif.wm.seat-jobs-test
  (:require [clojure.data.json :as json]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.condition-requests :as questions]
            [futon2.aif.wm.condition-requests-test :as conditions]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-first-fit-test :as example]
            [futon2.aif.wm.lifecycle-first-step :as step]
            [futon2.aif.wm.lifecycle-naming :as naming-turn]
            [futon2.aif.wm.lifecycle-naming-test :as naming-case]
            [futon2.aif.wm.lifecycle-skim :as skim-turn]
            [futon2.aif.wm.lifecycle-skim-test :as skim-case]
            [futon2.aif.wm.lifecycle-start :as start]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-test :as plan]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.naming-requests :as naming]
            [futon2.aif.wm.seat-jobs :as jobs]
            [futon2.aif.wm.seat-requests :as seats]
            [futon2.aif.wm.seat-requests-test :as replies]
            [futon2.aif.wm.skim-requests-test :as skim-replies]
            [futon2.aif.wm.split-requests :as splits]
            [futon2.aif.wm.split-requests-test :as review]
            [futon2.aif.wm.step-cost :as step-cost])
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
                                ;; The query is kept beside the call, so recorded
                                ;; calls compare as before.
                                call (with-meta [method path payload]
                                       {:query (.getRawQuery (.getRequestURI exchange))})]
                            (swap! calls conj call)
                            (respond! exchange (answer call)))
                          (finally (.close exchange))))))
    (.start server)
    (try
      (test-fn (str "http://127.0.0.1:" (.getPort (.getAddress server))) calls)
      (finally (.stop server 0)))))

(defn- job [agent report]
  (@#'replies/job agent report))

(def ^:private request @#'replies/batch-request)
(def ^:private fit-reply (job "writer" @#'replies/batch))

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

(defn- ask-fits [base]
  (jobs/fits! request "reader" base 2000 5))

(deftest wrong-seat-is-reported-from-the-job
  (with-agency (agency (assoc fit-reply :agent-id "another") nil)
    (fn [base calls]
      (let [result (ask-fits base)]
        (is (= :wrong-seat (:refusal result)))
        (is (= "another" (get-in result [:record :fit :agent-id])))
        (is (= 2 (count @calls)))))))

(deftest failed-job-is-terminal
  (let [failed (assoc fit-reply :state "failed" :failure-kind "runner" :terminal-code "failed")]
    (with-agency (agency failed nil)
      (fn [base calls]
        (let [result (ask-fits base)]
          (is (= :job-not-done (:refusal result)))
          (is (= "job-writer" (get-in result [:record :fit :job-id])))
          (is (= 2 (count @calls))))))))

(deftest unregistered-seat-and-bad-request
  (doseq [[status refusal] [[404 :unregistered-seat] [400 :bad-request]]]
    (with-agency (constantly [status {:ok false}])
      (fn [base calls]
        (is (= refusal (:refusal (ask-fits base))))
        (is (= ["POST"] (mapv first @calls)))))))

(deftest dropped-post-is-never-retried
  (with-agency (constantly nil)
    (fn [base calls]
      (is (= :send-unknown (:refusal (ask-fits base))))
      (is (= ["POST"] (mapv first @calls))))))

(deftest failed-submission-retains-the-assigned-job
  ;; http.clj:7545–7549 returns an ID even when submission fails.
  (with-agency (constantly [503 {:ok false :job-id "assigned" :error "invoke-submit-failed"}])
    (fn [base calls]
      (let [result (ask-fits base)]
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

(deftest non-loopback-is-refused
  (doseq [origin ["http://192.0.2.1:7070" "http://localhost.example:7070"
                  "http://127.0.0.1@192.0.2.1" "http://[::]:7070" "file:///tmp"]]
    (testing origin
      (is (= :non-loopback (:refusal (jobs/send! request origin 100))))
      (is (= :non-loopback (:refusal (jobs/await-reply "job-writer" origin 100 1))))
      (is (= :non-loopback (:refusal (jobs/fits! request "reader" origin 100 1)))))))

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
  (let [work (seats/read-work work-question reply)]
    (update work :exchange assoc :branches branches :artifact (get-in work [:report :artifact])
            :changed [] :merged (boolean (seq branches)))))

(defn- unmeasured [reply]
  {:job-id (:job-id reply) :unknown :no-usage})

(deftest fill-sends-in-order-and-uses-separate-deadlines
  (with-repo
    (fn [{:keys [repo commit detached]}]
      (doseq [[sha branches] [[commit ["main" "review/first"]] [detached []]]]
        (let [reply (work-reply repo sha)
              work (grounded-work reply branches)
              question (seats/work-judge-request work-question work "judge")
              judgment (seats/read-work-judgment question judge-answer)
              expected (-> (seats/fill-observation work judgment)
                           (assoc-in [:record :work :cost] (unmeasured reply))
                           (assoc-in [:record :judge :cost] (unmeasured judge-answer))
                           (assoc-in [:record :step-cost] {:instrument 0 :unknown #{:author :judge}}))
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
                  (is (not (contains? result :missing)))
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
          (is (= {:work (assoc (:exchange (seats/read-work work-question reply)) :cost (unmeasured reply))
                  :step-cost {:instrument 0 :unknown #{:author :judge}}} (:record result)))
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
                  (is (= {:work (assoc (:exchange (seats/read-work work-question reply)) :cost (unmeasured reply))
                          :step-cost {:instrument 0 :unknown #{:author :judge}}} (:record result)))
                  (is (= work-calls @calls)))))))))))

(deftest a-git-warning-is-not-a-branch
  (with-repo
    (fn [{:keys [repo commit]}]
      (spit (str repo "/.git/refs/heads/broken") "not a sha\n")
      (is (str/includes? (:err (shell/sh "git" "-C" repo "for-each-ref" "refs/heads")) "broken"))
      (is (= {:branches ["main" "review/first"] :changed [] :merged true}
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
              (is (= (assoc (:exchange work) :cost (unmeasured reply)) (get-in result [:record :work])))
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

;; Agency GETs on 2026-12-31. The counters are session totals. The job
;; list is deliberately neither chronological nor grouped by session.
(defn- metered [id agent session start end input cached output]
  {:job-id id :agent-id agent :session-id session :state "done"
   :started-at (str "2026-12-31T" start "Z") :finished-at (str "2026-12-31T" end "Z")
   :usage {:source "codex" :input_tokens input :cached_input_tokens cached :output_tokens output}})

(def ^:private codex20
  (metered "invoke-1798726272862-82232-d714ed13" "codex-20" "01a2711c-20ec-7703-8107-fddc19a43e23"
           "14:11:14.445214503" "14:11:44.722255103" 1174171538 1161587130 2356711))
(def ^:private previous20
  (metered "invoke-1798723591828-82143-49f2bee2" "codex-20" "01a2711c-20ec-7703-8107-fddc19a43e23"
           "13:26:32.684398235" "13:27:06.059478332" 1173854541 1161277203 2355788))
(def ^:private codex60
  (metered "invoke-1798726200488-82224-8107268b" "codex-60" "01a29b7d-e216-7030-98b7-83df54be6327"
           "14:10:03.419678556" "14:11:04.753127947" 66755804 65869061 115059))
(def ^:private previous60
  (metered "invoke-1798723729163-82148-1c664714" "codex-60" "01a29b7d-e216-7030-98b7-83df54be6327"
           "13:28:50.423876381" "13:29:55.340135721" 65102255 64237696 113251))

(defn- raw-list-response [jobs]
  [200 {:ok true :count (count jobs) :jobs jobs}])

(defn- session-seats [jobs]
  (reduce (fn [seats job]
            (update seats (:session-id job) (fnil conj #{}) (:agent-id job)))
          {} (filter :session-id jobs)))

;; A Codex session belongs to one seat live. These fixtures reuse the
;; recorded 2026-12-31 sessions for seats named by role (the click-entry
;; fixtures give codex-20's session to both author and worker), so each job
;; is also listed under every other seat that has a job in its session.
;; Tests of the seat check itself use raw-list-response.
(defn- list-response [jobs]
  (let [seats (session-seats jobs)]
    (raw-list-response
     (into [] (mapcat (fn [job]
                        (cons job (for [seat (sort (disj (get seats (:session-id job) #{}) (:agent-id job)))]
                                    (assoc job :agent-id seat)))))
           jobs))))

(defn- query-param [call key]
  (some (fn [pair]
          (let [[k v] (str/split pair #"=" 2)]
            (when (= k key) (java.net.URLDecoder/decode (str v) "UTF-8"))))
        (some-> (:query (meta call)) (str/split #"&"))))

;; futon3c handle-invoke-jobs and recent-invoke-jobs: `agent` selects that
;; seat's jobs; without it, or with `agent-id`, every seat's jobs come back.
(defn- seat-response [[status body] seat]
  (if (and seat (= 200 status) (vector? (:jobs body)))
    (let [jobs (filterv #(= seat (:agent-id %)) (:jobs body))]
      [status (assoc body :jobs jobs :count (count jobs))])
    [status body]))

(defn- with-window [handler response]
  (fn [[method path :as call]]
    (if (= ["GET" "/api/alpha/invoke/jobs"] [method path])
      (seat-response response (query-param call "agent"))
      (handler call))))

(deftest measured-session-differences
  (let [history [previous60 codex20 codex60 previous20]]
    (with-agency (with-window (constantly nil) (list-response history))
      (fn [base calls]
        (doseq [[current prior tokens total prior-total]
                [[codex20 previous20 7993 14941119 14933126]
                 [codex60 previous60 23992 1001802 977810]]]
          (is (= {:tokens tokens :job-id (:job-id current) :previous-job-id (:job-id prior)
                  :total total :previous-total prior-total
                  :usage (:usage current) :previous-usage (:usage prior)}
                 (jobs/token-cost current (jobs/recent-jobs base (:agent-id current) 400)))))
        (is (= [["GET" "/api/alpha/invoke/jobs" nil] ["GET" "/api/alpha/invoke/jobs" nil]] @calls))
        (is (= ["agent=codex-20&limit=400" "agent=codex-60&limit=400"]
               (mapv #(:query (meta %)) @calls)))))))

(deftest unknown-costs-have-names
  (let [other-session (assoc previous20 :session-id "another")
        running (assoc previous20 :job-id "running" :state "running" :finished-at nil)
        overlap (assoc previous20 :job-id "late" :state "failed" :finished-at "2026-12-31T14:11:20Z")
        intervening (assoc running :started-at "2026-12-31T14:00:00Z")
        older (assoc previous20 :job-id "older" :finished-at "2026-12-31T13:26:50Z")]
    (doseq [[current history reason]
            [[(dissoc codex20 :usage) [previous20] :no-usage]
             [(dissoc codex20 :session-id) [previous20] :no-session]
             [(assoc-in codex20 [:usage :source] "other") [previous20] :unsupported-source]
             [codex20 nil :list-unread]
             [codex20 [] :no-earlier-job]
             [codex20 [other-session codex20] :no-earlier-job]
             [codex20 [older (dissoc previous20 :usage)] :earlier-no-usage]
             [codex20 [(assoc-in previous20 [:usage :source] "other")] :earlier-source]
             [codex20 [previous20 overlap] :overlap]
             [codex20 [previous20 running] :overlap]
             [codex20 [previous20 intervening] :intervening-job]
             [codex20 [previous20 (assoc intervening :state "cancelled" :finished-at nil
                                         :started-at nil)] :intervening-job]
             [codex20 [previous20 (assoc previous20 :job-id "other")] :intervening-job]
             [(assoc-in codex20 [:usage :output_tokens] 1) [previous20] :total-decreased]
             [(assoc-in codex20 [:usage :cached_input_tokens] 0) [previous20] :total-decreased]
             [(update codex20 :usage dissoc :cached_input_tokens) [previous20] :invalid-usage]
             [(dissoc codex20 :started-at) [previous20] :missing-times]]]
      (testing (name reason)
        (let [cost (jobs/token-cost current history)]
          (is (= reason (:unknown cost)))
          (is (not (contains? cost :tokens))))))))

(deftest older-jobs-outside-the-window-are-not-assumed
  (let [unrelated (mapv #(assoc codex60 :job-id (str %)) (range 399))
        history (into [codex20] (conj unrelated previous20))]
    (is (= :no-earlier-job (:unknown (jobs/token-cost codex20 (take 400 history)))))
    (is (= 7993 (:tokens (jobs/token-cost codex20 history))))
    (is (= 7993 (:tokens (jobs/token-cost codex20
                                         [previous20 {:session-id (:session-id codex20)
                                                      :created-at "2026-12-31T15:00:00Z"}]))))))

(deftest a-failed-job-in-the-gap-is-the-predecessor
  (let [failed (-> previous20
                   (assoc :job-id "failed" :state "failed" :started-at "2026-12-31T14:00:00Z"
                          :finished-at "2026-12-31T14:01:00Z")
                   (dissoc :usage))
        cost (jobs/token-cost codex20 [failed previous20])]
    (is (= "failed" (:previous-job-id cost)))
    (is (= :earlier-no-usage (:unknown cost)))
    (is (not (contains? cost :tokens)))))

;; Agency lists running and some failed jobs without a session.
(deftest a-job-without-a-session-is-not-overlooked
  (let [between {:job-id "between" :agent-id "codex-20" :state "failed"
                 :started-at "2026-12-31T14:00:00Z" :finished-at "2026-12-31T14:01:00Z"}
        running {:job-id "running" :agent-id "codex-20" :state "running"
                 :started-at "2026-12-31T14:11:20Z"}]
    (is (= :earlier-no-usage (:unknown (jobs/token-cost codex20 [previous20 between]))))
    (is (= :overlap (:unknown (jobs/token-cost codex20 [previous20 running]))))
    (is (= 7993 (:tokens (jobs/token-cost codex20 [previous20 (assoc between :agent-id "codex-60")]))))))

(defn- answered [reply current]
  (merge reply (select-keys current [:session-id :started-at :finished-at :usage])))

(defn- measure-window [first-reply second-reply]
  (list-response [previous60 second-reply first-reply previous20]))

(deftest a9-pass-carries-a1-through-the-loopback-server
  (with-repo
    (fn [{:keys [repo commit]}]
      (let [question @#'replies/a9-question
            worker (answered (job "worker" (assoc @#'replies/a9-work :artifact {:repo repo :commit commit})) codex20)
            judge (answered (job "judge" @#'replies/a9-judgment) codex60)]
        (with-agency (with-window (work-agency worker judge) (measure-window worker judge))
          (fn [base calls]
            (let [result (jobs/fill! question "judge" base 3000 1500 5)
                  verdict (seats/fill-verdict result)
                  prompts (mapv #(get-in % [2 :prompt]) (filter #(= "POST" (first %)) @calls))]
              (is (= ["POST" "GET" "POST" "GET" "GET" "GET"] (mapv first @calls)))
              (is (= 2 (count prompts)))
              (doseq [prompt prompts]
                (is (str/includes? prompt (str "A1: " @#'replies/a1-statement))))
              (is (= ["A1"] (:assumed result)))
              (is (= [:fill @#'replies/a9-statement
                      {:hole-id "A9" :instrument (:instrument step/provisional)
                       :value :passing-witness :artifact-revision commit
                       :author "worker" :judge "judge" :evidence [:external-judgment "note.md"]
                       } ["A1"] nil] verdict)))))))))

(deftest fill-measures-without-making-a-verdict
  (with-repo
    (fn [{:keys [repo commit]}]
      (let [worker (answered (work-reply repo commit) codex20)
            judge (answered judge-answer codex60)]
        (with-agency (with-window (work-agency worker judge) (measure-window worker judge))
          (fn [base calls]
            (let [result (fill base)]
              (is (= 7993 (get-in result [:record :work :cost :tokens])))
              (is (= 23992 (get-in result [:record :judge :cost :tokens])))
              (is (= {:author 7993 :judge 23992 :instrument 0 :tokens 31985}
                     (get-in result [:record :step-cost])))
              (is (not (contains? result :missing)))
              (is (not (contains? (:observation result) :cost)))
              (is (not (contains? result :verdict)))
              (is (= ["POST" "GET" "POST" "GET" "GET" "GET"] (mapv first @calls))))))))))

(deftest early-answer-keeps-the-measured-cost
  (let [reply (answered (job "worker" {:text-sha256 @#'replies/exercise-hash :not-done "No source."})
                        codex20)]
    (with-agency (with-window (work-agency reply nil) (list-response [reply previous20]))
      (fn [base calls]
        (let [result (fill base)]
          (is (= [:not-done "No source."] ((juxt :kind :not-done) result)))
          (is (= 7993 (get-in result [:record :work :cost :tokens])))
          (is (= {:author 7993 :instrument 0 :unknown #{:judge}} (get-in result [:record :step-cost])))
          (is (= (conj work-calls ["GET" "/api/alpha/invoke/jobs" nil]) @calls)))))))

;; P-A9-63. A job's cost is read from its own seat's list of jobs.
(def ^:private seat-reply
  (answered (job "reader" (assoc @#'replies/adequacy-report :adequacy :adequate)) codex60))

(defn- adequacy-cost [handler]
  (with-agency handler
    (fn [base calls]
      (let [result (jobs/adequacy! (@#'replies/ask-adequacy "reader") base 2000 5)]
        {:adequacy (:adequacy result) :cost (get-in result [:record :judge :cost])
         :step-cost (get-in result [:record :step-cost])
         :lists (vec (keep #(when (= "/api/alpha/invoke/jobs" (second %)) (:query (meta %))) @calls))}))))

(def ^:private measured-reply
  {:tokens 23992 :job-id "job-reader" :previous-job-id (:job-id previous60)
   :total 1001802 :previous-total 977810 :usage (:usage seat-reply) :previous-usage (:usage previous60)})

(deftest a-seat-idle-for-long-is-measured-from-its-own-list
  (let [busy (mapv #(assoc codex20 :job-id (str "busy-" %)) (range 1500))
        everybody (into [seat-reply] (conj busy (assoc previous60 :agent-id "reader")))
        {:keys [cost lists]} (adequacy-cost (with-window (agency nil seat-reply) (list-response everybody)))]
    (is (= :no-earlier-job (:unknown (jobs/token-cost seat-reply (take 1000 everybody)))))
    (is (= measured-reply cost))
    (is (= ["agent=reader&limit=20"] lists))))

(deftest a-list-with-another-seat-is-unread
  ;; A server that ignores `agent` returns every seat's jobs. The only
  ;; earlier job of the session is listed under another seat.
  (let [everybody [seat-reply previous60]
        list-path? #(= ["GET" "/api/alpha/invoke/jobs"] (subvec (vec %) 0 2))
        {:keys [adequacy cost step-cost lists]}
        (adequacy-cost (fn [call] (if (list-path? call) (raw-list-response everybody)
                                      ((agency nil seat-reply) call))))]
    (is (= 23992 (:tokens (jobs/token-cost seat-reply everybody))))
    (is (= :adequate adequacy))
    (is (= {:job-id "job-reader" :unknown :list-unread :unread :another-seat} cost))
    (is (= {:unknown #{:judge} :instrument 0} step-cost))
    (is (= ["agent=reader&limit=20"] lists))))

(deftest the-earlier-job-of-another-session-is-not-used
  (let [other (assoc previous60 :agent-id "reader" :session-id "another-session")
        {:keys [cost]} (adequacy-cost (with-window (agency nil seat-reply)
                                        (raw-list-response [seat-reply other])))]
    (is (= {:job-id "job-reader" :unknown :no-earlier-job} cost))))

;; futon3c attach-notes! and delivered-note; the shape is live job
;; invoke-1798839701174-85263-e498a774 (codex-23), read 2 January 2027.
(defn- note [turn]
  {:job-id "note" :agent-id "reader" :caller "claude-77" :surface "bell" :mode "brief"
   :note? true :state "done" :session-id nil :started-at nil :usage nil
   :created-at "2026-12-31T14:00:00Z" :finished-at "2026-12-31T14:10:10Z"
   :note-delivery {:as "attached" :turn-job-id turn :at "2026-12-31T14:10:10Z"}
   :delivery {:status "delivered" :surface "note" :destination turn}
   :events [{:seq 1 :type "accepted"} {:seq 2 :type "done"}]})

(def ^:private cancelled-queued
  {:job-id "cancelled" :agent-id "reader" :state "cancelled" :terminal-code "operator-cancelled"
   :session-id nil :started-at nil :created-at "2026-12-31T14:00:00Z" :finished-at "2026-12-31T14:01:00Z"
   :events [{:seq 1 :type "accepted"} {:seq 2 :type "cancelled"} {:seq 3 :type "delivery-recorded"}]})

(deftest jobs-without-usage-between-two-turns
  (let [seated (assoc previous60 :agent-id "reader")
        ran {:job-id "ran" :agent-id "reader" :state "failed" :terminal-code "invoke-error"
             :session-id nil :started-at "2026-12-31T14:00:00Z" :finished-at "2026-12-31T14:01:00Z"
             :events [{:seq 1 :type "accepted"} {:seq 2 :type "running"} {:seq 3 :type "failed"}]}
        inbox (assoc cancelled-queued :job-id "inbox"
                     :events [{:seq 1 :type "accepted"} {:seq 2 :type "delivered"} {:seq 3 :type "cancelled"}])]
    (doseq [[label between expected]
            [["a note inside the measured turn" (note "job-reader") 23992]
             ["a note inside the previous turn" (assoc (note (:job-id previous60)) :finished-at "2026-12-31T13:29:00Z") 23992]
             ["a note held, not yet delivered" (assoc (note nil) :state "held" :finished-at nil :note-delivery nil
                                                      :events [{:seq 1 :type "accepted"}]) 23992]
             ["a queued job cancelled before it ran" cancelled-queued 23992]
             ["a note inside a turn not listed" (note "elsewhere") :intervening-job]
             ["a cancelled job whose events were compacted"
              (assoc cancelled-queued :events-trimmed "d13/rolling-expiry") :earlier-no-usage]
             ["a job delivered to an inbox, then cancelled" inbox :earlier-no-usage]
             ["a failed job that ran" ran :earlier-no-usage]]]
      (testing label
        (let [{:keys [cost]} (adequacy-cost (with-window (agency nil seat-reply)
                                              (raw-list-response [seat-reply between seated])))]
          (is (= expected (or (:tokens cost) (:unknown cost)))))))))

(deftest two-seats-in-one-step-each-read-their-own-list
  (with-repo
    (fn [{:keys [repo commit]}]
      (let [worker (answered (work-reply repo commit) codex20)
            judge (answered judge-answer codex60)]
        (with-agency (with-window (work-agency worker judge) (measure-window worker judge))
          (fn [base calls]
            (let [result (fill base)]
              (is (= [:passing-witness 7993 23992]
                     [(get-in result [:observation :value])
                      (get-in result [:record :work :cost :tokens])
                      (get-in result [:record :judge :cost :tokens])]))
              (is (= ["agent=worker&limit=20" "agent=judge&limit=20"]
                     (vec (keep #(when (= "/api/alpha/invoke/jobs" (second %)) (:query (meta %))) @calls)))))))))))

(deftest a-silent-list-leaves-the-cost-unknown-and-keeps-the-work
  (with-repo
    (fn [{:keys [repo commit]}]
      (let [worker (answered (work-reply repo commit) codex20)
            judge (answered judge-answer codex60)]
        (with-agency (with-window (work-agency worker judge) nil)
          (fn [base _calls]
            (let [result (fill base)]
              (is (= :passing-witness (get-in result [:observation :value])))
              (is (= {:job-id "job-worker" :unknown :list-unread :unread :read-failed}
                     (get-in result [:record :work :cost])))
              (is (= {:job-id "job-judge" :unknown :list-unread :unread :read-failed}
                     (get-in result [:record :judge :cost])))
              (is (= {:instrument 0 :unknown #{:author :judge}} (get-in result [:record :step-cost]))))))))))

(def ^:private batch-question request)
(def ^:private proposals @#'replies/batch)
(def ^:private batch-reply fit-reply)

(defn- fit-vote [position verdict]
  (assoc (job "reader" (assoc @#'replies/fit-judgment :verdict verdict))
         :job-id (str "job-reader-" position)))

(def ^:private yes-vote (fit-vote 0 :fits))
(def ^:private no-vote (fit-vote 1 :does-not))
(def ^:private unsure-vote (fit-vote 2 :could-not-say))

(defn- fit-agency [writer votes]
  ;; Each POST gets a new ID, even if the same seat judges the same pattern twice.
  (let [remaining (atom (into [writer] votes))
        posted (atom {})]
    (fn [[method path]]
      (cond
        (= ["POST" "/api/alpha/bell"] [method path])
        (if-let [reply (first @remaining)]
          (let [id (:job-id reply)]
            (swap! remaining rest)
            (swap! posted assoc (str "/api/alpha/invoke/jobs/" id) reply)
            [202 {:ok true :job-id id}])
          [400 {:ok false}])
        (contains? @posted path) (completed (get @posted path))
        :else [404 {:ok false}]))))

(defn- fit-calls [writer positions]
  (let [fits (seats/read-fits batch-question writer)]
    (into [(post batch-question) (read-call "writer")]
          (mapcat (fn [position]
                    [(post (seats/fit-judge-request fits position "reader"))
                     (read-call (str "reader-" position))])
                  positions))))

(deftest two-fits-go-to-one-judge-in-order
  (with-agency (fit-agency batch-reply [yes-vote no-vote])
    (fn [base calls]
      (let [{:keys [answer record]} (ask-fits base)
            fitted (dissoc example/pattern :statement :verdict)
            other (assoc fitted :pattern ["other" "other-v1"])]
        (let [reply {:tension true :ground true :result true :words "The passages address the question."
                     :said :fits}]
          (is (= [:fit [[fitted example/statement reply]
                        [other "Put the jobs in a queue." (assoc reply :said :does-not)]]] answer)))
        (is (= (fit-calls batch-reply [0 1]) @calls))
        (is (= ["job-reader-0" "job-reader-1"] (mapv :job-id (:judges record))))
        (is (= (mapv :result [yes-vote no-vote]) (mapv :reply (:judges record))))
        (is (= (:result batch-reply) (get-in record [:fit :reply])))
        (is (not (contains? (get-in record [:fit :request]) :catalogue)))
        (is (= {:instrument 0 :unknown #{:author [:judge 0] [:judge 1]}} (:step-cost record)))
        (doseq [[position id] [[0 "press"] [1 "other"]]]
          (is (str/includes? (get-in record [:judges position :request :prompt])
                             (str "Pattern " id "\n"))))))))

(deftest three-judgments-keep-their-words-and-stated-verdicts
  ;; LifecycleClick.Example.deniedThen: the second judge says fits but
  ;; denies the result. The click alone interprets that disagreement.
  (let [third (assoc (first (:fits proposals)) :statement "Check the schedule.")
        writer (job "writer" (update proposals :fits conj third))
        replies [{:tension true :ground true :result true :words "The slots follow." :said :fits}
                 {:tension true :ground true :result false :words "  象 says no.\nThe result does not follow.  " :said :fits}
                 {:tension true :ground true :result true :words "I cannot say." :said :could-not-say}]
        votes (mapv (fn [position {:keys [words said] :as reply}]
                      (assoc (job "reader" {:text-sha256 "hash" :verdict said :words words
                                            :joint (select-keys reply [:tension :ground :result])
                                            :receipt example/receipt})
                             :job-id (str "job-reader-" position)))
                    (range) replies)]
    (with-agency (fit-agency writer votes)
      (fn [base calls]
        (let [{:keys [answer record refusal]} (ask-fits base)
              entries (second answer)]
          (is (nil? refusal))
          (is (= (fit-calls writer [0 1 2]) @calls))
          (is (= :fit (first answer)))
          (is (= ["press" "other" "press"] (mapv #(get-in % [0 :pattern 0]) entries)))
          (is (= [example/statement "Put the jobs in a queue." "Check the schedule."]
                 (mapv second entries)))
          (is (= replies (mapv last entries)))
          (is (= (mapv #(select-keys % [:tension :ground :result]) replies)
                 (mapv #(get-in % [0 :joint]) entries)))
          (is (= (mapv :result votes) (mapv :reply (:judges record)))))))))

(deftest repeated-patterns-and-unsure-answers-continue
  (let [writer (job "writer" (update proposals :fits conj (first (:fits proposals))))
        votes [(fit-vote 0 :could-not-say) no-vote (fit-vote 2 :fits)]]
    (with-agency (fit-agency writer votes)
      (fn [base calls]
        (let [result (ask-fits base)]
          (is (= (fit-calls writer [0 1 2]) @calls))
          (is (= [:could-not-say :does-not :fits] (mapv #(get-in % [2 :said]) (get-in result [:answer 1]))))
          (is (= ["press" "other" "press"] (mapv #(get-in % [0 :pattern 0]) (get-in result [:answer 1])))))))))

(deftest no-fit-sends-only-the-fitter-question
  (let [writer (job "writer" {:text-sha256 "hash" :none-fits "no matching tension"})]
    (with-agency (fit-agency writer [])
      (fn [base calls]
        (let [{:keys [answer record]} (ask-fits base)]
          (is (= [:none-fits {:tension "no matching tension" :fitter "writer" :text-hash "hash"}] answer))
          (is (= (fit-calls writer []) @calls))
          (is (= [] (:judges record)))
          (is (= (:result writer) (get-in record [:fit :reply])))
          (is (= {:instrument 0 :judge 0 :unknown #{:author}} (:step-cost record))))))))

(deftest fits-same-seat-sends-nothing
  (with-agency (constantly nil)
    (fn [base calls]
      (is (= {:refusal :same-seat} (jobs/fits! batch-question "writer" base 500 1)))
      (is (empty? @calls)))))

(deftest malformed-second-fit-stops-before-any-judge
  (let [writer (job "writer" (assoc-in proposals [:fits 1 :square] "bad"))]
    (with-agency (fit-agency writer [])
      (fn [base calls]
        (let [{:keys [record] :as result} (ask-fits base)]
          (is (= [:malformed-fit 1 "other"] ((juxt :refusal :position :pattern-id) result)))
          (is (nil? (:answer result)))
          (is (= (fit-calls writer []) @calls))
          (is (= (:result writer) (get-in record [:fit :reply])))
          (is (not (contains? (get-in record [:fit :request]) :catalogue)))
          (is (= [] (:judges record))))))))

(deftest failed-second-judge-stops-without-a-partial-answer
  (let [writer (job "writer" (update proposals :fits conj (first (:fits proposals))))]
    (doseq [[reason bad] [[:job-not-done (assoc no-vote :state "failed" :result "No answer.")]
                          [:no-block (assoc no-vote :result "No block.")]
                          [:missing-key (assoc (job "reader" (dissoc @#'replies/fit-judgment :joint))
                                               :job-id (:job-id no-vote))]
                          [:wrong-seat (assoc no-vote :agent-id "other")]]]
      (with-agency (fit-agency writer [yes-vote bad unsure-vote])
        (fn [base calls]
          (let [{:keys [record] :as result} (ask-fits base)]
            (is (= [reason 1] ((juxt :refusal :position) result)))
            (is (not (contains? result :answer)))
            (is (= (fit-calls writer [0 1]) @calls))
            (is (= ["job-writer" "job-reader-0" "job-reader-1"]
                   (mapv :job-id (into [(:fit record)] (:judges record)))))
            (is (= (mapv :result [writer yes-vote bad])
                   (mapv :reply (into [(:fit record)] (:judges record)))))
            (is (= (unmeasured bad) (get-in record [:judges 1 :cost])))
            (is (not (contains? (get-in record [:fit :request]) :catalogue)))))))))

(deftest timed-out-judge-keeps-the-job-id
  (let [running (assoc no-vote :state "running" :result "Still working.")]
    (with-agency (fit-agency batch-reply [yes-vote running])
      (fn [base calls]
        (let [result (jobs/fits! batch-question "reader" base 250 10)]
          (is (= [:deadline 1] ((juxt :refusal :position) result)))
          (is (nil? (:answer result)))
          (is (= "job-reader-1" (get-in result [:record :judges 1 :job-id])))
          (is (= (unmeasured running) (get-in result [:record :judges 1 :cost])))
          (is (= 3 (count (filter #(= "POST" (first %)) @calls)))))))))

(deftest fit-judge-post-is-never-retried
  (let [serve (fit-agency batch-reply [])
        posts (atom 0)]
    (with-agency (fn [[method :as call]]
                   (if (and (= method "POST") (= 2 (swap! posts inc)))
                     [503 {:ok false :job-id "assigned"}]
                     (serve call)))
      (fn [base calls]
        (let [result (ask-fits base)]
          (is (= [:send-unknown 0] ((juxt :refusal :position) result)))
          (is (= "assigned" (get-in result [:record :judges 0 :job-id])))
          (is (not (contains? result :answer)))
          (is (= {:instrument 0 :unknown #{:author [:judge 0]}} (get-in result [:record :step-cost])))
          (is (= ["POST" "GET" "POST"] (mapv first @calls))))))))

(deftest fit-costs-read-one-list-per-seat
  (let [writer (answered batch-reply codex20)
        a (answered yes-vote codex60)
        b (answered no-vote (metered "job-reader-1" "reader" (:session-id codex60)
                                     "14:12:00" "14:13:00" 66755904 65869061 115159))
        history [b previous60 writer a previous20]]
    (with-agency (with-window (fit-agency writer [a b]) (list-response history))
      (fn [base calls]
        (let [record (:record (ask-fits base))]
          (is (= 7993 (get-in record [:fit :cost :tokens])))
          (is (= [23992 200] (mapv #(get-in % [:cost :tokens]) (:judges record))))
          (is (= {:author 7993 :judge 24192 :instrument 0 :tokens 32185} (:step-cost record)))
          (is (= (into (fit-calls writer [0 1]) (repeat 2 ["GET" "/api/alpha/invoke/jobs" nil])) @calls))
          (is (not-any? :meter (into [(:fit record)] (:judges record)))))))))

(deftest unknown-fit-cost-names-the-judge-position
  (let [writer (answered batch-reply codex20)
        a (answered yes-vote codex60)
        history [writer a previous60 previous20]]
    (with-agency (with-window (fit-agency writer [a no-vote]) (list-response history))
      (fn [base calls]
        (let [{:keys [answer record]} (ask-fits base)]
          (is (= :fit (first answer)))
          (is (= {:author 7993 :instrument 0 :unknown #{[:judge 1]}} (:step-cost record)))
          (is (= 23992 (get-in record [:judges 0 :cost :tokens])))
          (is (= (unmeasured no-vote) (get-in record [:judges 1 :cost])))
          (is (= (into (fit-calls writer [0 1]) (repeat 2 ["GET" "/api/alpha/invoke/jobs" nil])) @calls)))))))

(def ^:private adequacy-question (@#'replies/ask-adequacy "reader"))
(def ^:private adequacy-report @#'replies/adequacy-report)

(deftest adequacy-is-one-question-with-one-measured-judge
  (doseq [answer [:inadequate :adequate]]
    (let [reply (answered (job "reader" (assoc adequacy-report :adequacy answer)) codex60)]
      (with-agency (with-window (agency nil reply) (list-response [previous60 reply]))
        (fn [base calls]
          (let [{:keys [record exchange] :as result} (jobs/adequacy! adequacy-question base 2000 5)]
            (is (= {:kind :adequacy-judgment :adequacy answer :receipt example/receipt :judge "reader" :omitted #{}
                    :words (:words adequacy-report)}
                   (dissoc result :record :exchange)))
            (is (= exchange (:judge record)))
            (is (= (:result reply) (:reply exchange)))
            (is (= "job-reader" (:job-id exchange)))
            (is (= 23992 (get-in exchange [:cost :tokens])))
            (is (= {:judge 23992 :instrument 0 :tokens 23992} (:step-cost record)))
            (is (not (contains? (:request exchange) :catalogue)))
            (is (= [(post adequacy-question) (read-call "reader")
                    ["GET" "/api/alpha/invoke/jobs" nil]] @calls))))))))

(deftest adequacy-keeps-the-omitted-fact-over-loopback
  (let [question @#'replies/two-facts
        report (assoc adequacy-report :text-sha256 (get-in question [:reading :content-sha256])
                      :leaves-out [1])]
    (doseq [verdict [:inadequate :adequate]]
      (let [reply (job "reader" (assoc report :adequacy verdict))]
        (with-agency (agency nil reply)
          (fn [base calls]
            (let [result (jobs/adequacy! question base 2000 5)]
              (is (= [verdict #{false}] ((juxt :adequacy :omitted) result)))
              (is (= [false true] (get-in result [:record :judge :request :wanted])))
              (is (= (:result reply) (get-in result [:record :judge :reply])))
              (is (= [(post question) (read-call "reader")] @calls)))))))))

(deftest adequacy-refusals-keep-the-job-and-unknown-cost
  (let [reply (job "reader" adequacy-report)]
    (doseq [[reason bad] [[:invalid-adequacy (job "reader" (assoc adequacy-report :adequacy :could-not-say))]
                          [:blank-words (job "reader" (assoc adequacy-report :words " \r\n"))]
                          [:blank-words (job "reader" (assoc adequacy-report :words 1))]
                          [:missing-key (job "reader" (dissoc adequacy-report :words))]
                          [:missing-key (job "reader" (dissoc adequacy-report :receipt))]
                          [:blank-receipt (job "reader" (assoc adequacy-report :receipt " \t"))]
                          [:text-hash (job "reader" (assoc adequacy-report :text-sha256 "other"))]
                          [:wrong-seat (assoc reply :agent-id "another")]
                          [:job-not-done (assoc reply :state "failed")]]]
      (with-agency (agency nil bad)
        (fn [base calls]
          (let [{:keys [record] :as result} (jobs/adequacy! adequacy-question base 2000 5)]
            (is (= reason (:refusal result)))
            (is (nil? (:adequacy result)))
            (is (= (:agent-id bad) (get-in record [:judge :agent-id])))
            (is (= (:result bad) (get-in record [:judge :reply])))
            (is (= "job-reader" (get-in record [:judge :job-id])))
            (is (= (unmeasured bad) (get-in record [:judge :cost])))
            (is (= {:unknown #{:judge} :instrument 0} (:step-cost record)))
            (is (= [(post adequacy-question) (read-call "reader")] @calls))))))))

(deftest rejected-adequacy-requests-never-reach-agency
  (let [[fitted statement] (@#'replies/accepted-statement)
        args ["a" [:single "Jobs"] {} example/text example/row #{"a"} @#'replies/catalogue
              fitted statement "reader"]]
    (with-agency (constantly nil)
      (fn [base calls]
        (doseq [[reason bad] [[:same-seat (assoc args 9 "writer")]
                              [:blank-statement (assoc args 8 "  ")]
                              [:no-wanted-facts (assoc args 5 #{})]
                              [:wrong-row (assoc args 4 example/other)]
                              [:text-hash (assoc args 3 (str example/text "\n"))]
                              [:unknown-pattern (assoc-in args [7 :pattern 1] "old-hash")]
                              [:unknown-pattern (assoc-in args [7 :pattern 0] "missing")]]]
          (let [refused (apply seats/adequacy-request bad)]
            (is (= {:refusal reason} refused))
            (is (= refused (jobs/adequacy! refused base 2000 5)))))
        (is (empty? @calls))))))

(deftest branch-diff-and-ancestry-follow-the-common-repository
  (with-repo
    (fn [{:keys [repo]}]
      (let [primary (str repo "/futon2")
            linked (str repo "/worker")
            inside ["generic/src/futon2/a.clj" "src/futon2/aif/wm/b.clj"]
            files (into inside ["generic/src/futon2x/a.clj" "src/futon2/aif/wm-old/b.clj"
                                "test/other.clj" "two\nlines"])]
        (.mkdir (java.io.File. primary))
        (git! primary "init" "-b" "main")
        (git! primary "commit" "--allow-empty" "-m" "Base")
        (git! primary "worktree" "add" "-b" "worker" "--" linked "main")
        (doseq [path files]
          (let [file (java.io.File. linked path)]
            (.mkdirs (.getParentFile file))
            (spit file "New work.")))
        (git! linked "add" "--" ".")
        (git! linked "commit" "-m" "Work on a linked branch")
        (let [sha (git! linked "rev-parse" "HEAD")
              read-location #(jobs/read-commit {:repo % :commit sha})]
          (git! primary "branch" "also" sha)
          (doseq [dir [primary linked]]
            (is (= {:branches ["also" "worker"] :changed (vec (sort files))
                    :closed-set inside :merged false}
                   (read-location dir))))
          (git! primary "branch" "-m" "main" "master")
          (is (false? (:merged (read-location linked))))
          (git! primary "update-ref" "refs/heads/master" sha)
          (is (= {:branches ["also" "master" "worker"] :changed [] :closed-set [] :merged true}
                 (read-location linked))))))))

(deftest no-main-is-unknown-not-an-empty-diff
  (with-repo
    (fn [{:keys [repo commit]}]
      (git! repo "branch" "-m" "main" "release")
      (let [unknown {:unknown :no-main-branch}]
        (is (= {:branches ["release" "review/first"] :changed unknown :merged unknown}
               (jobs/read-commit {:repo repo :commit commit})))))))

(deftest failed-location-checks-keep-the-commit-and-ask-the-judge
  (with-repo
    (fn [{:keys [repo commit]}]
      (let [start @#'jobs/start-git
            reply (work-reply repo commit)]
        (doseq [[operation command reason] [["merge-base" ["false"] :git-error]
                                            ["diff" ["false"] :git-error]
                                            ["merge-base" ["sleep" "2"] :git-timeout]]]
          (with-agency (work-agency reply judge-answer)
            (fn [base calls]
              (with-redefs [jobs/git-timeout-ms 200
                            jobs/start-git (fn [repo args]
                                             (if (= operation (first args))
                                               (.start (ProcessBuilder. ^java.util.List command))
                                               (start repo args)))]
                (let [result (fill base)
                      work (get-in result [:record :work])]
                  (is (= commit (get-in work [:artifact :commit])))
                  (is (= ["main" "review/first"] (:branches work)))
                  (is (= {:unknown reason} (:changed work) (:merged work)))
                  (is (= commit (get-in result [:observation :artifact-revision])))
                  (is (= ["POST" "GET" "POST" "GET"] (mapv first @calls))))))))))))

(deftest a-file-moved-out-of-the-closed-set-is-still-named
  ;; With rename detection git would name only the new place.
  (with-repo
    (fn [{:keys [repo]}]
      (let [primary (str repo "/futon2")
            old "src/futon2/aif/wm/step.clj"
            source (java.io.File. primary old)]
        (.mkdirs (.getParentFile source))
        (spit source "One line.\nAnother line.\n")
        (git! primary "init" "-b" "main")
        (git! primary "add" "--" ".")
        (git! primary "commit" "-m" "Base")
        (git! primary "switch" "-c" "worker")
        (git! primary "mv" old "step.clj")
        (git! primary "commit" "-m" "Move a file out")
        (is (= {:branches ["worker"] :changed [old "step.clj"] :closed-set [old] :merged false}
               (jobs/read-commit {:repo primary :commit (git! primary "rev-parse" "HEAD")})))))))

;; LifecycleSplit.Example.plan, mixedPlan and votesOnly at 1a1bc4ca06.
;; The loopback server stands in for Agency. The draft has no meter here.
(def ^:private split-question @#'review/with-reading)
(def ^:private draft (:proposal split-question))
(def ^:private split-report (assoc @#'review/report :fails @#'review/failures))
(def ^:private split-previous (assoc previous60 :agent-id "judge"))

(defn- split-job [report]
  (answered (job "judge" report) codex60))

(defn- review-split [base]
  (jobs/split-review! split-question 60000 130000 base 2000 5))

(deftest split-review-measures-only-the-judge-at-both-limits
  (doseq [[tokens level] [[60000 :low] [60001 :medium] [130000 :medium] [130001 :high]]]
    (let [reply (assoc (split-job split-report) :usage
                       (update (:usage split-previous) :output_tokens + tokens))
          window [reply split-previous]]
      (with-agency (with-window (work-agency nil reply) (list-response window))
        (fn [base calls]
          (let [{:keys [proposal exchange record blueprints]} (review-split base)
                observations (into [(get-in proposal [:review :evidence])]
                                   (mapcat #(vector (get-in % [:vote :evidence]) (:feasibility %))
                                           (:parts proposal)))]
            (is (= [(post split-question) (read-call "judge") ["GET" "/api/alpha/invoke/jobs" nil]] @calls))
            (is (= {:request split-question :job-id (:job-id reply) :agent-id (:agent-id reply)
                    :reply (:result reply) :cost (jobs/token-cost reply window)}
                   exchange))
            (is (= {:judge exchange :step-cost {:judge tokens :instrument 0 :tokens tokens}} record))
            (is (= {:given (mapv #(select-keys % [:id :hash]) (:blueprints split-question))
                    :fails (:fails split-report)} blueprints))
            (is (= ["initial" "A" "A" "B" "B"] (mapv :hole-id observations)))
            (is (= (repeat 5 level) (map :cost observations)))
            (is (= (repeat 5 (:agent-id reply)) (map :judge observations)))
            (is (= (repeat 5 (:proposer draft)) (map :author observations)))
            (is (= true (split/accepts? plan/initial plan/plan) (split/accepts? plan/initial proposal)))))))))

(deftest negative-split-answers-reach-the-checker
  (doseq [[report expected] [[(assoc-in split-report [:parts 1 :can-be-done] false) #{:feasibility}]
                             [(assoc split-report :assembly :inadequate) #{:review}]
                             [(assoc-in split-report [:parts 0 :adequacy] :inadequate) #{:votes}]
                             [(update split-report :parts #(mapv (fn [p] (assoc p :can-be-done false)) %))
                              #{:feasibility}]]]
    (let [reply (split-job report)]
      (with-agency (with-window (work-agency nil reply) (list-response [split-previous reply]))
        (fn [base calls]
          (let [{:keys [proposal refusal]} (review-split base)
                checks (split/eligibility plan/initial proposal)]
            (is (nil? refusal))
            (is (= expected (:failed checks)))
            (is (false? (split/accepts? plan/initial proposal)))
            (is (= [(post split-question) (read-call "judge") ["GET" "/api/alpha/invoke/jobs" nil]] @calls))
            (is (= (mapv :can-be-done (:parts report))
                   (mapv #(= :passing-witness (get-in % [:feasibility :value])) (:parts proposal))))
            ;; votesOnly has absent feasibility. The wire format always asks
            ;; for a boolean, so test that control by taking just the votes.
            (let [votes-only (update proposal :parts #(mapv (fn [p] (assoc p :feasibility nil)) %))]
              (is (= 1/100 (split/after votes-only)))
              (is (false? (split/accepts? plan/initial votes-only))))))))))

(deftest unknown-split-cost-keeps-the-whole-answer-or-its-own-refusal
  (let [reply (job "judge" split-report)]
    (doseq [[reason bad] [[nil reply]
                          [:wrong-parts (job "judge" (update split-report :parts pop))]
                          [:invalid-can-be-done (job "judge" (assoc-in split-report [:parts 0 :can-be-done] "yes"))]
                          [:blank-words (job "judge" (assoc-in split-report [:fails 0 :words] " "))]
                          [:missing-key (job "judge" (dissoc split-report :receipt))]
                          [:blank-receipt (job "judge" (assoc split-report :receipt ""))]
                          [:text-hash (job "judge" (assoc split-report :text-sha256 "other"))]
                          [:wrong-seat (assoc reply :agent-id "another")]
                          [:job-not-done (assoc reply :state "failed")]
                          [:unreadable (assoc reply :result "~~~edn\n{\n~~~")]]]
      (with-agency (work-agency nil bad)
        (fn [base calls]
          (let [result (review-split base)
                exchange {:request split-question :reply (:result bad) :job-id (:job-id bad)
                          :agent-id (:agent-id bad) :cost (unmeasured bad)}]
            (is (= reason (:refusal result)))
            (if reason
              (is (nil? (:proposal result)))
              (do
                (is (= :unlevelled (split/review-level-form (:proposal result))))
                (is (split/accepts? plan/initial (:proposal result)))))
            (is (= exchange (:exchange result)))
            (is (= {:judge exchange :step-cost {:unknown #{:judge} :instrument 0}} (:record result)))
            (is (= [(post split-question) (read-call "judge")] @calls))))))))

(deftest split-review-never-reposts-after-a-send-failure
  (doseq [[response reason id] [[nil :send-unknown nil]
                               [[503 {:job-id "assigned"}] :send-unknown "assigned"]
                               [[400 {}] :bad-request nil]
                               [[404 {}] :unregistered-seat nil]]]
    (with-agency (constantly response)
      (fn [base calls]
        (let [result (review-split base)]
          (is (= reason (:refusal result)))
          (is (= id (get-in result [:record :judge :job-id])))
          (is (= split-question (get-in result [:record :judge :request])))
          (is (= :no-usage (get-in result [:record :judge :cost :unknown])))
          (is (= [(post split-question)] @calls)))))))

(deftest split-review-deadline-keeps-the-job-and-last-reply
  (let [running (assoc (job "judge" split-report) :state "running")]
    (with-agency (work-agency nil running)
      (fn [base calls]
        (let [result (jobs/split-review! split-question 60000 130000 base 350 10)
              exchange (get-in result [:record :judge])]
          (is (= :deadline (:refusal result)))
          (is (= "job-judge" (:job-id exchange)))
          (is (= (:result running) (:reply exchange)))
          (is (= (unmeasured running) (:cost exchange)))
          (is (= [(post split-question)] (filterv #(= "POST" (first %)) @calls)))
          (is (every? #(= (read-call "judge") %) (rest @calls))))))))

(deftest split-review-refused-before-sending
  (with-agency (constantly nil)
    (fn [base calls]
      (let [refused (@#'review/ask draft (:proposer draft))]
        (is (= {:refusal :same-seat} refused))
        (is (= refused (jobs/split-review! refused 60000 130000 base 2000 5)))
        (is (empty? @calls))))))

;; LifecycleSplit.Example.initial, with the byte pin from split-requests-test.
;; Only this loopback server stands in for Agency.
(def ^:private draft-question @#'review/draft-request)
(def ^:private draft-answer @#'review/draft-report)
(def ^:private author-previous (assoc previous20 :agent-id "author"))

(defn- draft-agency [author judge]
  (let [handler (work-agency nil judge)]
    (fn [call]
      (if (= call (read-call "author"))
        (completed author)
        (handler call)))))

(defn- ask-draft [base]
  (jobs/split-draft! draft-question base 2000 5))

(deftest draft-and-review-are-two-independent-questions
  (let [author (answered (job "author" draft-answer) codex20)
        judge (split-job (assoc @#'review/report :text-sha256 @#'review/draft-hash))
        window [author judge author-previous split-previous]]
    (with-agency (with-window (draft-agency author judge) (list-response window))
      (fn [base calls]
        (let [{:keys [proposal exchange record]} (ask-draft base)
              question (@#'review/ask proposal "judge")
              result (jobs/split-review! question 60000 130000 base 2000 5)
              window-call ["GET" "/api/alpha/invoke/jobs" nil]]
          (is (= [(post draft-question) (read-call "author") window-call
                  (post question) (read-call "judge") window-call] @calls))
          (is (= (:agent-id author) (:proposer proposal) (:agent-id exchange)))
          (is (= (:job-id author) (:job-id exchange)))
          (is (= (jobs/token-cost author window) (:cost exchange)))
          (is (= {:draft exchange :step-cost {:draft 7993 :instrument 0 :tokens 7993}} record))
          (is (= (:proposal (splits/drafted-proposal draft-question author)) proposal))
          (is (nil? (:review proposal)))
          (is (every? #(and (nil? (:vote %)) (nil? (:feasibility %))) (:parts proposal)))
          (is (= {:judge (:exchange result) :step-cost {:judge 23992 :instrument 0 :tokens 23992}}
                 (:record result)))
          (is (split/accepts? @#'review/first-ledger (:proposal result))))))))

(deftest draft-cannot-be-reviewed-by-its-proposer
  (with-agency (draft-agency (job "author" draft-answer) nil)
    (fn [base calls]
      (let [proposal (:proposal (ask-draft base))
            refused (@#'review/ask proposal (:proposer proposal))]
        (is (= {:refusal :same-seat} refused))
        (is (= refused (jobs/split-review! refused 60000 130000 base 2000 5)))
        (is (= [(post draft-question) (read-call "author")] @calls))))))

(deftest unknown-cost-preserves-the-whole-draft
  (let [author (job "author" draft-answer)]
    (with-agency (draft-agency author nil)
      (fn [base calls]
        (let [result (ask-draft base)
              exchange (assoc (:exchange (splits/drafted-proposal draft-question author))
                              :cost (unmeasured author))]
          (is (= (assoc (splits/drafted-proposal draft-question author)
                        :exchange exchange :record {:draft exchange :step-cost {:unknown #{:draft} :instrument 0}})
                 result))
          (is (= [(post draft-question) (read-call "author")] @calls)))))))

(deftest no-split-keeps-the-words-and-the-measured-job
  (let [words "  Both checks need the same witness.\nThey cannot be separated. "
        author (answered (job "author" {:text-sha256 @#'review/draft-hash :no-split words}) codex20)
        window [author author-previous]]
    (with-agency (with-window (draft-agency author nil) (list-response window))
      (fn [base calls]
        (let [result (ask-draft base)
              exchange {:request draft-question :job-id (:job-id author) :agent-id "author"
                        :reply (:result author) :cost (jobs/token-cost author window)}]
          (is (= {:no-split words :exchange exchange
                  :record {:draft exchange :step-cost {:draft 7993 :instrument 0 :tokens 7993}}}
                 result))
          (is (= [(post draft-question) (read-call "author") ["GET" "/api/alpha/invoke/jobs" nil]]
                 @calls)))))))

(deftest draft-refusals-retain-the-actual-job
  (let [author (job "author" draft-answer)]
    (doseq [[reason reply] [[:wrong-seat (assoc author :agent-id "another")]
                            [:job-not-done (assoc author :state "failed")]
                            [:no-block (assoc author :result "No answer block")]
                            [:invalid-delivers (job "author" (assoc-in draft-answer [:parts 1 :delivers] [0]))]]]
      (with-agency (draft-agency reply nil)
        (fn [base calls]
          (let [result (ask-draft base)
                exchange {:request draft-question :job-id (:job-id reply) :agent-id (:agent-id reply)
                          :reply (:result reply) :cost (unmeasured reply)}]
            (is (= reason (:refusal result)))
            (is (nil? (:proposal result)))
            (is (= exchange (:exchange result)))
            (is (= {:draft exchange :step-cost {:unknown #{:draft} :instrument 0}} (:record result)))
            (is (= [(post draft-question) (read-call "author")] @calls))))))))

(deftest draft-deadline-keeps-the-last-reply
  (let [running (assoc (job "author" draft-answer) :state "running")]
    (with-agency (draft-agency running nil)
      (fn [base calls]
        (let [result (jobs/split-draft! draft-question base 350 10)
              exchange (get-in result [:record :draft])]
          (is (= :deadline (:refusal result)))
          (is (= (:job-id running) (:job-id result) (:job-id exchange)))
          (is (= (:result running) (:reply exchange)))
          (is (= (unmeasured running) (:cost exchange)))
          (is (= [(post draft-question)] (filterv #(= "POST" (first %)) @calls)))
          (is (every? #(= (read-call "author") %) (rest @calls))))))))

(deftest draft-send-failures-never-repeat-the-post
  (doseq [[response reason id] [[nil :send-unknown nil]
                               [[503 {:job-id "assigned"}] :send-unknown "assigned"]
                               [[400 {}] :bad-request nil]
                               [[404 {}] :unregistered-seat nil]]]
    (with-agency (constantly response)
      (fn [base calls]
        (let [result (ask-draft base)]
          (is (= reason (:refusal result)))
          (is (= id (get-in result [:record :draft :job-id])))
          (is (= draft-question (get-in result [:record :draft :request])))
          (is (= :no-usage (get-in result [:record :draft :cost :unknown])))
          (is (= [(post draft-question)] @calls)))))))

(deftest refused-draft-is-never-sent
  (let [refused (@#'review/ask-draft @#'review/first-ledger "initial" nil)]
    (with-agency (constantly nil)
      (fn [base calls]
        (is (= {:refusal :no-fit} refused))
        (is (= refused (jobs/split-draft! refused base 2000 5)))
        (is (empty? @calls))))))

(defn- listing-agency [reply]
  (with-window
    (fn [[method]]
      (if (= "POST" method)
        [202 {:job-id (:job-id reply)}]
        (completed reply)))
    (list-response [(assoc previous20 :agent-id "lister") reply])))

(defn- list-with-reply [reply]
  (with-agency (listing-agency reply)
    (fn [base calls]
      (let [result (jobs/list-conditions! conditions/request base 2000 5)
            cost (get-in result [:exchange :cost])
            step (if (:usage reply)
                   {:lister 7993 :tokens 7993 :instrument 0}
                   {:unknown #{:lister} :instrument 0})]
        (is (= [(post conditions/request) (read-call "lister")]
               (take 2 @calls)))
        (is (= (if (:usage reply) [["GET" "/api/alpha/invoke/jobs" nil]] [])
               (drop 2 @calls)))
        (is (= {:request (dissoc conditions/request :text)
                :agent-id (:agent-id reply) :job-id (:job-id reply)
                :reply (:result reply) :cost cost}
               (:exchange result)))
        (is (= {:lister (:exchange result) :step-cost step} (:record result)))
        (is (= (if (:usage reply) 7993 :no-usage) (or (:tokens cost) (:unknown cost))))
        result))))

(deftest listing-keeps-the-listers-cost-and-needs-a-judge
  (let [report (update conditions/answer :conditions (comp vec reverse))
        reply (answered (job "lister" report) codex20)
        result (list-with-reply reply)
        hash (:text-sha256 report)
        list (select-keys result [:lister :text-hash :conditions])]
    (is (= {:kind :conditions :lister (:agent-id reply) :text-hash hash
            :conditions [{:words "Name required." :place [0 14] :ticked false :fact "Name required."}
                         {:words "Proof required." :place [15 30] :ticked false :fact "Proof required."}
                         {:words "- [x] Date recorded." :place [31 51] :ticked true
                          :fact "- [x] Date recorded."}]}
           (dissoc result :exchange :record)))
    (is (= :invalid-conditions (lifecycle/list-issue list hash)))
    (is (nil? (lifecycle/list-issue (assoc list :judge "reviewer" :receipt "note") hash)))))

(deftest unknown-cost-keeps-the-whole-list
  (let [reply (job "lister" conditions/answer)
        result (list-with-reply reply)]
    (is (= (mapv :words conditions/entries) (mapv :words (:conditions result))))
    (is (= (unmeasured reply) (get-in result [:exchange :cost])))))

(deftest empty-list-requires-a-reason
  (let [empty-report (assoc conditions/answer :conditions [])
        words "  No conditions stated.\nOnly questions.  "
        result (list-with-reply (answered (job "lister" (assoc empty-report :none words)) codex20))]
    (is (= {:kind :conditions :lister "lister" :text-hash (:text-sha256 empty-report)
            :conditions [] :none words}
           (dissoc result :exchange :record)))
    (is (= :missing-key (:refusal (list-with-reply (job "lister" empty-report)))))))

(deftest bad-quotations-keep-the-reply-and-cost
  (let [report conditions/answer]
    (doseq [[reason bad] [[:words-not-at-place (assoc-in report [:conditions 0 :words] "Other passage.")]
                          [:repeated-words (update report :conditions conj (first conditions/entries))]
                          [:box-not-at-start (assoc-in report [:conditions 2]
                                                      {:words "Date recorded."
                                                       :place {:start-byte 37 :end-byte 51}})]]]
      (let [result (list-with-reply (answered (job "lister" bad) codex20))]
        (is (= reason (:refusal result)))
        (is (nil? (:conditions result)))))))

(deftest listing-refuses-malformed-and-unattributed-replies
  (let [reply (job "lister" conditions/answer)]
    (doseq [[reason bad] [[:no-block (assoc reply :result "No answer block")]
                          [:job-not-done (assoc reply :state "failed")]
                          [:wrong-seat (assoc reply :agent-id "other")]
                          [:wrong-seat (dissoc reply :agent-id)]]]
      (let [result (list-with-reply bad)]
        (is (= reason (:refusal result)))
        (is (nil? (:lister result)))))))

(deftest listing-deadline-keeps-the-last-reply
  (let [reply (assoc (job "lister" conditions/answer) :state "running")]
    (with-agency (listing-agency reply)
      (fn [base calls]
        (let [result (jobs/list-conditions! conditions/request base 350 10)
              exchange {:request (dissoc conditions/request :text)
                        :job-id (:job-id reply) :agent-id "lister"
                        :reply (:result reply) :cost (unmeasured reply)}]
          (is (= :deadline (:refusal result)))
          (is (= exchange (:exchange result)))
          (is (= {:lister exchange :step-cost {:unknown #{:lister} :instrument 0}}
                 (:record result)))
          (is (= [(post conditions/request)] (filterv #(= "POST" (first %)) @calls)))
          (is (every? #(= (read-call "lister") %) (rest @calls))))))))

(deftest listing-never-reposts-after-a-send-failure
  (doseq [[response id] [[nil nil] [[503 {:job-id "assigned"}] "assigned"]]]
    (with-agency (constantly response)
      (fn [base calls]
        (let [result (jobs/list-conditions! conditions/request base 2000 5)]
          (is (= :send-unknown (:refusal result)))
          (is (= id (get-in result [:exchange :job-id])))
          (is (= (dissoc conditions/request :text) (get-in result [:exchange :request])))
          (is (= :no-usage (get-in result [:exchange :cost :unknown])))
          (is (= {:lister (:exchange result) :step-cost {:unknown #{:lister} :instrument 0}}
                 (:record result)))
          (is (= [(post conditions/request)] @calls)))))))

(deftest refused-listing-stays-unsent
  (with-agency (constantly nil)
    (fn [base calls]
      (let [refused {:refusal :text-hash}]
        (is (= refused (jobs/list-conditions! refused base 2000 5)))
        (is (empty? @calls))))))

(def ^:private initial-list (assoc conditions/answer :conditions (subvec conditions/entries 0 2)))
(def ^:private strike {:number 2 :why :not-a-condition :reason "  It is only a step.\n象  "})
(def ^:private omission (assoc (last conditions/entries) :reason "  The date is required.\nCheck the box.  "))
(def ^:private first-judgment
  {:text-sha256 (:text-sha256 initial-list) :strikes [strike] :left-out [omission] :receipt "first.md"})
(def ^:private final-judgment
  (assoc first-judgment :strikes [] :left-out [] :receipt "final.md"))
(def ^:private two-rounds [initial-list first-judgment conditions/answer final-judgment])

(defn- question-job [i report]
  (let [seat (if (even? i) "lister" "reviewer")
        id (str "job-" i)
        meter (metered id seat seat (format "14:0%d:00" (inc i)) (format "14:0%d:30" (inc i))
                       (* 100 (inc i)) 0 (* 10 (inc i)))]
    (answered (assoc (job seat report) :job-id id) meter)))

(defn- conditions-agency [reports failure position]
  (let [jobs (mapv question-job (range) reports)
        previous (mapv #(metered (str "earlier-" %) % % "13:00:00" "13:00:30" 0 0 0)
                       ["lister" "reviewer"])
        index (atom -1)]
    (with-window
      (fn [[method path]]
        (if (= "POST" method)
          (let [i (swap! index inc)
                id (str "job-" i)]
            (if (and (= i position) (= failure :send-unknown))
              [503 {:job-id id}]
              [202 {:job-id id}]))
          (let [i @index
                reply (get jobs i)]
            (if (= path (str "/api/alpha/invoke/jobs/job-" i))
              (completed (if (= i position)
                           (case failure
                             :deadline (assoc reply :state "running")
                             :wrong-seat (assoc reply :agent-id "another")
                             :no-block (assoc reply :result "No answer block")
                             :unknown (dissoc reply :usage)
                             reply)
                           reply))
              [404 {}]))))
      (list-response (into previous jobs)))))

(defn- settle [reports limit failure position]
  (with-agency (conditions-agency reports failure position)
    (fn [base calls]
      (let [result (jobs/settle-conditions! conditions/request "reviewer" limit base 450 10)
            posts (filterv #(= "POST" (first %)) @calls)
            exchanges (mapcat #(keep % [:lister :judge]) (get-in result [:record :rounds]))]
        (is (= (count posts) (count exchanges)))
        (is (= (mapv #(str "job-" %) (range (count posts))) (mapv :job-id exchanges)))
        (is (= (mapv #(get-in % [2 :prompt]) posts) (mapv #(get-in % [:request :prompt]) exchanges)))
        (doseq [exchange exchanges]
          (is (not (contains? (:request exchange) :text)))
          (is (= (:reading conditions/request) (get-in exchange [:request :reading]))))
        (is (not (str/includes? (pr-str (:record result)) conditions/text)))
        [result posts]))))

(deftest a-list-is-judged-in-one-round
  (let [[result posts] (settle [conditions/answer final-judgment] 1 nil nil)
        listing (questions/read-conditions conditions/request (question-job 0 conditions/answer))
        q (questions/conditions-judge-request "a" [:single "x"] (:titles conditions/request)
                                               conditions/text (:reading conditions/request) listing "reviewer")
        expected (questions/read-conditions-judgment q (question-job 1 final-judgment))
        record (:record result)]
    (is (= [(post conditions/request) (post q)] posts))
    (is (= {:kind :judged-list :list (:list expected)} (dissoc result :record)))
    (is (= [1 0 {:tokens 330}] ((juxt :returns :returned :step-cost) record)))
    (is (= (dissoc listing :exchange) (get-in record [:rounds 0 :lister :listing])))
    (is (= {:listing-round 1} (select-keys (get-in record [:rounds 0 :judge :request]) [:listing-round :listing])))
    (is (nil? (lifecycle/list-issue (:list result) (:text-sha256 initial-list))))))

(deftest the-second-list-alone-is-judged-with-both-rounds-kept
  (let [[result posts] (settle two-rounds 1 nil nil)
        {:keys [rounds returns returned step-cost]} (:record result)
        [a b] rounds
        again (get-in posts [2 2 :prompt])
        second-judge (get-in posts [3 2 :prompt])]
    (is (= ["lister" "reviewer" "lister" "reviewer"] (mapv #(get-in % [2 :agent-id]) posts)))
    (is (= [1 1 {:tokens 770}] [returns returned step-cost]))
    (is (= 2 (count rounds)))
    (is (= [1 2] (mapv #(get-in % [:judge :request :listing-round]) rounds)))
    (is (= [2 3] (mapv #(count (get-in % [:lister :listing :conditions])) rounds)))
    (is (= (get-in b [:lister :listing :conditions]) (get-in result [:list :conditions])))
    (is (= "final.md" (get-in result [:list :receipt])))
    (is (= [(:reason strike)] (mapv :reason (get-in a [:judge :struck]))))
    (is (= [(:reason omission)] (mapv :reason (get-in a [:judge :left-out]))))
    (doseq [piece [(:words omission) (:reason omission) (:reason strike) "Proof required."
                   "Give the whole list again, not only the changes."]]
      (is (str/includes? again piece)))
    (is (str/includes? second-judge "Passage 3, marked done in the file:"))
    (is (not (str/includes? second-judge (:reason strike))))
    (is (= :judged-list (:kind result)))))

(deftest the-return-limit-stops-at-the-last-omission
  (let [second (assoc first-judgment :left-out [(assoc omission :reason "Still missing.")])
        reports [initial-list first-judgment initial-list second]]
    (doseq [limit [0 1]]
      (let [[result posts] (settle reports limit nil nil)
            record (:record result)
            rounds (:rounds record)]
        (is (= (* 2 (inc limit)) (count posts)))
        (is (= :still-left-out (:refusal result)))
        (is (not (contains? result :list)))
        (is (= [limit limit (inc limit)] [(:returns record) (:returned record) (count rounds)]))
        (is (= (:left-out result) (get-in (last rounds) [:judge :left-out])))
        (is (= (if (zero? limit) (:reason omission) "Still missing.")
               (get-in result [:left-out 0 :reason])))))))

(deftest a-second-empty-list-is-still-judged
  (let [empty (assoc initial-list :conditions [] :none "No criteria after all.")
        [result posts] (settle [initial-list first-judgment empty final-judgment] 1 nil nil)]
    (is (= 4 (count posts)))
    (is (= :judged-list (:kind result)))
    (is (= [] (get-in result [:list :conditions])))
    (is (= "No criteria after all." (get-in result [:record :rounds 1 :lister :listing :none])))
    (is (str/includes? (get-in posts [3 2 :prompt]) "No criteria after all."))
    (is (= :no-open-condition (lifecycle/list-issue (:list result) (:text-sha256 initial-list))))))

(deftest every-failed-question-stops-with-its-role-and-round
  (doseq [i (range 4) reason [:send-unknown :deadline :no-block :wrong-seat]]
    (let [[result posts] (settle two-rounds 1 reason i)
          n (inc (quot i 2))
          role (if (even? i) :lister :judge)
          rounds (get-in result [:record :rounds])
          exchange (get-in (last rounds) [role])]
      (is (= [reason role n] ((juxt :refusal :role :round) result)))
      (is (= (inc i) (count posts)))
      (is (= n (count rounds)))
      (is (= (dec n) (get-in result [:record :returned])))
      (is (not (contains? result :list)))
      (is (= (str "job-" i) (:job-id exchange)))
      (is (= (if (= reason :send-unknown) nil
                 (if (= reason :no-block) "No answer block" (:result (question-job i (two-rounds i)))))
             (:reply exchange)))
      (is (every? :listing (map :lister (butlast rounds))))
      (is (every? :left-out (map :judge (butlast rounds))))
      (when (even? i) (is (not (contains? (last rounds) :judge)))))))

(deftest bad-seats-and-bad-limits-are-refused-before-the-first-post
  (with-agency (constantly nil)
    (fn [base calls]
      (doseq [[q judge limit reason] [[conditions/request "lister" 1 :same-seat]
                                     [conditions/request " " 1 :unnamed-seat]
                                     [(assoc conditions/request :to "") "reviewer" 1 :unnamed-seat]
                                     [conditions/request "reviewer" nil :invalid-returns]
                                     [conditions/request "reviewer" -1 :invalid-returns]
                                     [conditions/request "reviewer" 1.5 :invalid-returns]
                                     [{:refusal :text-hash} "reviewer" 1 :text-hash]]]
        (let [result (jobs/settle-conditions! q judge limit base 500 5)]
          (is (= reason (:refusal result)))
          (is (= [] (get-in result [:record :rounds])))
          (is (= 0 (get-in result [:record :returned])))))
      (is (empty? @calls)))))

(deftest unknown-cost-does-not-withhold-a-judged-list
  (let [[result posts] (settle two-rounds 1 :unknown 3)]
    (is (= 4 (count posts)))
    (is (= :judged-list (:kind result)))
    (is (= 3 (count (get-in result [:list :conditions]))))
    (is (= {:known {[1 :lister] 110 [1 :judge] 220 [2 :lister] 220}
            :unknown {[2 :judge] :no-usage}}
           (get-in result [:record :step-cost])))))

(deftest each-return-uses-the-first-question-and-the-latest-judgment
  (let [next (assoc first-judgment :left-out [(assoc omission :reason "Second reason.")])
        [result posts] (settle [initial-list first-judgment initial-list next conditions/answer final-judgment]
                               2 nil nil)
        prompt (get-in posts [4 2 :prompt])]
    (is (= [:judged-list 2 3] [(:kind result) (get-in result [:record :returned])
                                (count (get-in result [:record :rounds]))]))
    (is (= 6 (count posts)))
    (is (= 1 (count (re-seq #"A different seat judged your list" prompt))))
    (is (str/includes? prompt "Second reason."))
    (is (not (str/includes? prompt (:reason omission))))))

;; LifecycleSplit.Refusal.offeredDraft at dd80d94311. Use the same
;; refused statement and quoted words as the pure request tests.
(def ^:private first-ledger (#'review/list-ledger))
(def ^:private first-question (#'review/ask-first first-ledger))
(def ^:private first-draft-job (answered (job "author" @#'review/first-answer) codex20))
(def ^:private first-judge-job (answered (job "judge" @#'review/first-judgment) codex60))
(def ^:private first-window [author-previous split-previous first-draft-job first-judge-job])
(def ^:private first-window-call ["GET" "/api/alpha/invoke/jobs" nil])

(defn- first-split [base]
  (jobs/first-split! first-question (:saved first-ledger) @#'review/draft-library "judge" base 2000 5))

(defn- first-agency [draft judge]
  (with-window (fit-agency draft [judge]) (list-response (conj (pop first-window) judge))))

(defn- first-calls [draft]
  (let [drafted (splits/read-first-split first-question draft)
        q (splits/first-fit-judge-request drafted (:saved first-ledger) @#'review/draft-library "judge")]
    [(post first-question) (read-call "author") (post q) (read-call "judge") first-window-call first-window-call]))

(deftest a-first-split-has-two-questions-before-the-separate-review
  (let [reviewer (answered (job "reviewer" (assoc @#'review/report :text-sha256 @#'review/list-hash))
                           (assoc codex60 :session-id "review"))
        previous (assoc previous60 :session-id "review" :agent-id "reviewer" :job-id "earlier-review")
        window (conj first-window previous reviewer)
        handler (with-window (fit-agency first-draft-job [first-judge-job reviewer]) (list-response window))]
    (with-agency handler
      (fn [base calls]
        (let [{:keys [proposal record]} (first-split base)
              questions (first-calls first-draft-job)
              q (splits/split-review-request "a" [:single "x"] {"x" "Both facts"}
                                             (:reading first-question) (:saved first-ledger)
                                             proposal @#'review/draft-library "reviewer")
              reviewed (jobs/split-review! q 60000 130000 base 2000 5)]
          (is (= (conj questions (post q) (read-call "reviewer") first-window-call) @calls))
          (is (= ["job-author" "job-judge" "job-reviewer"]
                 (mapv :job-id [(:draft record) (:judge record) (:exchange reviewed)])))
          (is (= {:draft 7993 :judge 23992 :instrument 0 :tokens 31985} (:step-cost record)))
          (is (= [7993 23992] (mapv #(get-in record [% :cost :tokens]) [:draft :judge])))
          (is (= [(:result first-draft-job) (:result first-judge-job)]
                 (mapv #(get-in record [% :reply]) [:draft :judge])))
          (is (= (dissoc first-question :patterns) (get-in record [:draft :request])))
          (is (not-any? :meter [(:draft record) (:judge record)]))
          (is (split/proposal? proposal))
          (is (= #{:review :votes :feasibility} (:failed (split/eligibility first-ledger proposal))))
          (is (= #{} (:failed (split/eligibility first-ledger (:proposal reviewed)))))
          (is (split/accepts? first-ledger (:proposal reviewed))))))))

(deftest a-negative-fit-is-an-answer
  (let [no (answered (job "judge" (assoc @#'review/first-judgment :verdict :does-not)) codex60)]
    (with-agency (first-agency first-draft-job no)
      (fn [base calls]
        (let [{:keys [proposal refusal record]} (first-split base)]
          (is (nil? refusal))
          (is (= :does-not (second (:fit proposal))))
          (is (= #{:fits} (:fitted (split/eligibility first-ledger proposal))))
          (is (= (:result no) (get-in record [:judge :reply])))
          (is (= (first-calls first-draft-job) @calls)))))))

(deftest no-draft-means-no-judge
  (let [words "  These checks need to run together.\n"
        declined (answered (job "author" {:text-sha256 @#'review/list-hash :no-split words}) codex20)
        malformed (answered (job "author" (assoc @#'review/first-answer :name " ")) codex20)
        failed (assoc (dissoc first-draft-job :usage) :state "failed")]
    (doseq [[draft reason cost] [[declined nil {:draft 7993 :instrument 0 :tokens 7993}]
                                 [malformed :blank-name {:draft 7993 :instrument 0 :tokens 7993}]
                                 [failed :job-not-done {:instrument 0 :unknown #{:draft}}]]]
      (with-agency (first-agency draft first-judge-job)
        (fn [base calls]
          (let [{:keys [refusal answer proposal record]} (first-split base)]
            (is (= reason refusal))
            (is (= (when-not reason [:no-answer {:who "author" :words words}]) answer))
            (is (nil? proposal))
            (is (= #{:draft :step-cost} (set (keys record))))
            (is (= cost (:step-cost record)))
            (is (= "job-author" (get-in record [:draft :job-id])))
            (is (= (:result draft) (get-in record [:draft :reply])))
            (is (= (dissoc first-question :patterns) (get-in record [:draft :request])))
            (is (= (if (:usage draft) 7993 :no-usage)
                   (or (get-in record [:draft :cost :tokens]) (get-in record [:draft :cost :unknown]))))
            (is (= (cond-> [(post first-question) (read-call "author")]
                     (:usage draft) (conj first-window-call)) @calls))))))))

(deftest the-fit-judge-must-be-named-and-independent-before-posting
  (with-agency (first-agency first-draft-job first-judge-job)
    (fn [base calls]
      (doseq [[seat reason] [["author" :same-seat] [nil :unnamed-seat] [" " :unnamed-seat]]]
        (is (= {:refusal reason :record {:step-cost {:instrument 0 :tokens 0}}}
               (jobs/first-split! first-question (:saved first-ledger) @#'review/draft-library seat base 500 5))))
      (let [refused {:refusal :cannot-ask}]
        (is (= refused (jobs/first-split! refused nil nil "author" base 500 5))))
      (is (empty? @calls)))))

(deftest a-failed-judge-keeps-the-draft-and-the-last-reply
  (doseq [[judge reason] [[(assoc first-judge-job :result "No block.") :no-block]
                          [(assoc first-judge-job :agent-id "other") :wrong-seat]
                          [(assoc first-judge-job :state "running") :deadline]]]
    (with-agency (first-agency first-draft-job judge)
      (fn [base calls]
        (let [{:keys [refusal record proposal]}
              (jobs/first-split! first-question (:saved first-ledger) @#'review/draft-library "judge" base 350 10)
              timeout? (= :deadline reason)]
          (is (= reason refusal))
          (is (nil? proposal))
          (is (= ["job-author" "job-judge"] (mapv #(get-in record [% :job-id]) [:draft :judge])))
          (is (= [(:result first-draft-job) (:result judge)] (mapv #(get-in record [% :reply]) [:draft :judge])))
          (is (= (if timeout?
                   {:draft 7993 :instrument 0 :unknown #{:judge}}
                   {:draft 7993 :judge 23992 :instrument 0 :tokens 31985})
                 (:step-cost record)))
          (is (= (if timeout? :no-usage 23992)
                 (or (get-in record [:judge :cost :tokens]) (get-in record [:judge :cost :unknown]))))
          (is (= ["author" "judge"] (mapv #(get-in % [2 :agent-id]) (filter #(= "POST" (first %)) @calls))))
          (is (= (repeat (if timeout? 1 2) first-window-call) (filterv #(= first-window-call %) @calls))))))))

(deftest a-lost-or-refused-post-is-never-repeated
  (doseq [[response reason id] [[nil :send-unknown nil]
                               [[400 {}] :bad-request nil]
                               [[503 {:job-id "assigned"}] :send-unknown "assigned"]]]
    (with-agency (constantly response)
      (fn [base calls]
        (let [{:keys [refusal record]} (first-split base)]
          (is (= reason refusal))
          (is (= [(:draft record) (:step-cost record)]
                 [(cond-> {:request (dissoc first-question :patterns) :cost {:job-id id :unknown :no-usage}}
                    id (assoc :job-id id))
                  {:instrument 0 :unknown #{:draft}}]))
          (is (nil? (:judge record)))
          (is (= [(post first-question)] @calls)))))))

(deftest unknown-cost-does-not-withhold-a-first-split
  (doseq [[draft judge cost] [[(dissoc first-draft-job :usage) first-judge-job
                               {:judge 23992 :instrument 0 :unknown #{:draft}}]
                              [first-draft-job (dissoc first-judge-job :usage)
                               {:draft 7993 :instrument 0 :unknown #{:judge}}]
                              [(dissoc first-draft-job :usage) (dissoc first-judge-job :usage)
                               {:instrument 0 :unknown #{:draft :judge}}]]]
    (with-agency (first-agency draft judge)
      (fn [base calls]
        (let [{:keys [proposal record]} (first-split base)]
          (is (split/proposal? proposal))
          (is (= cost (:step-cost record)))
          (is (not (contains? (:step-cost record) :tokens)))
          (doseq [role (:unknown cost)]
            (is (= :no-usage (get-in record [role :cost :unknown]))))
          ;; One list read for each seat whose job has usage.
          (is (= (vec (drop-last (count (:unknown cost)) (first-calls draft))) @calls)))))))

(deftest a-missing-pattern-stops-before-the-judge
  (with-agency (first-agency first-draft-job first-judge-job)
    (fn [base calls]
      (let [result (jobs/first-split! first-question (:saved first-ledger) {:patterns []}
                                      "judge" base 2000 5)]
        (is (= :unknown-pattern (:refusal result)))
        (is (= {:draft 7993 :instrument 0 :tokens 7993} (get-in result [:record :step-cost])))
        (is (= [(post first-question) (read-call "author") first-window-call] @calls))))))

(defn measured-click-jobs
  "Loopback replies without supplied usage get a distinct measured session.
   Keep the supplied real-shaped counters, and any deliberately missing jobs."
  [handler missing]
  (let [window (atom {})]
    (fn [[method path :as call]]
      (let [[status body :as result] (handler call)
            job (:job body)
            id (:job-id job)]
        (cond
          (= ["GET" "/api/alpha/invoke/jobs"] [method path])
          (seat-response (list-response (into (vec (:jobs body)) (mapcat identity (vals @window))))
                         (query-param call "agent"))

          (and job (contains? missing id))
          [status (assoc body :job (dissoc job :usage))]

          (and job (not (:usage job)))
          (let [session (str "fixture-" id)
                start {:job-id (str id "-before") :agent-id (:agent-id job)
                       :session-id session :started-at "2026-12-31T12:00:00Z"
                       :finished-at "2026-12-31T12:01:00Z"
                       :usage {:source "codex" :input_tokens 0 :cached_input_tokens 0 :output_tokens 0}}
                current (assoc job :session-id session :started-at "2026-12-31T12:02:00Z"
                               :finished-at "2026-12-31T12:03:00Z"
                               :usage (assoc (:usage start) :output_tokens 100))]
            (swap! window assoc id [start current])
            [status (assoc body :job current)])

          :else result)))))

;; The loopback server stands in for Agency. The readers and turns are real.
(defn- two-questions-agency [replies]
  (fn [[method path payload]]
    (cond
      (= ["POST" "/api/alpha/bell"] [method path])
      [202 {:ok true :job-id (str "job-" (:agent-id payload))}]

      (= ["GET" "/api/alpha/invoke/jobs"] [method path])
      (list-response [])

      :else
      (if-let [reply (get replies path)]
        [200 {:ok true :job reply}]
        [404 {:ok false}]))))

(defn- turns-over-loopback [send request judge first-job second-job missing deadline]
  (let [replies {(get (read-call (:to request)) 1) first-job
                 (get (read-call "judge") 1) second-job}
        results (atom nil)]
    (with-agency (measured-click-jobs (two-questions-agency replies) missing)
      (fn [base calls]
        (let [result (send request judge base deadline 10)]
          (reset! results [result @calls]))))
    @results))

(defn- posted-seats [calls]
  (mapv #(get-in % [2 :agent-id]) (filterv #(= "POST" (first %)) calls)))

(defn- no-text-in-record [record role]
  (not-any? #(contains? % :text)
            [(get-in record [role :request])
             (get-in record [:judge :request])
             (get-in record [:judge :request :answer :exchange :request])]))

(deftest skim-keeps-the-judged-answer-even-for-another-hash
  ;; Supplied text, following WholeClickSkim.beforeStart and Example.badHash.
  ;; The disagreement carrier follows the frame's ruling, not a Lean verdict.
  (let [request skim-replies/first-request
        reading (:reading request)
        input (start/start-input (:mission-id request) reading :none)
        saved (lifecycle/fresh input :unit)
        view {:text (:text request) :text-hash (:content-sha256 reading)}]
    (doseq [[answer presented-hash verdict expected refusal]
            [[:yes skim-replies/digest :supported :yes nil]
             [:no skim-replies/digest :supported :no nil]
             [:cannot-tell skim-replies/digest :supported :cannot-tell nil]
             [:yes skim-replies/digest :not-supported :cannot-tell nil]
             [:yes "another text" :supported :yes :wrong-hash]]]
      (let [report (assoc skim-replies/report :answer answer :text-hash presented-hash
                          :row (when (= :yes answer) "initial"))
            review (assoc skim-replies/judgment :verdict verdict)
            [{:keys [reply record]} calls]
            (turns-over-loopback jobs/skim! request "judge" (job "reader" report)
                                 (job "judge" review) #{} 2000)
            recorded (skim-turn/save-reading saved view reply skim-case/layer-one)
            [tag note] (peek (:trail recorded))]
        (is (false? (lifecycle/begun? recorded)))
        (is (= (:mission saved) (:mission recorded)))
        (is (= ["reader" "judge"] (posted-seats calls)))
        (is (= [first-window-call first-window-call] (filterv #{first-window-call} calls)))
        (is (skim-turn/skim-reply? reply))
        (is (= [:skim refusal reply] [tag (:refusal note) (:reply note)]))
        (is (= expected (:answer reply)))
        (is (= (when (= :not-supported verdict) {:answer answer :judge-words (:words review)})
               (:disagreed reply)))
        (is (= {:instrument 0 :reader 100 :judge 100 :tokens 200} (:step-cost record)))
        (is (no-text-in-record record :reader))))))

(def ^:private name-reading
  (let [id (host/sha256 (.getBytes ^String naming-case/text "UTF-8"))]
    (assoc naming-case/reading :source {:path "b" :sha256 id} :content-sha256 id)))

(def ^:private name-row (assoc naming-case/file-row :pin (:source name-reading)))
(def ^:private name-input (start/start-input "b" name-reading :none))
(def ^:private name-fresh (lifecycle/fresh name-input :unit))
(def ^:private name-view (assoc naming-case/view :text-hash (:content-sha256 name-reading)))
(def ^:private name-report
  {:benefit "a reproducible check" :place {:start-byte 0 :end-byte (count naming-case/text)}
   :text-sha256 (:content-sha256 name-reading) :words naming-case/text :receipt "proposing note"})
(def ^:private name-review
  {:text-sha256 (:content-sha256 name-reading) :verdict :stated
   :words "The text states it." :receipt "naming receipt"})

(defn- naming-question [saved]
  (naming/naming-request name-row naming-case/text name-reading [] saved "author"))

(defn- send-naming [saved first-job second-job]
  (turns-over-loopback jobs/name! (naming-question saved) "judge" first-job second-job #{} 2000))

(deftest naming-judgments-join-before-the-record-is-compacted
  ;; WholeClickNaming.Example.positive, namedClick and refusedReading.
  (doseq [[verdict why accepted ending]
          [[:stated nil true :naming] [:not-stated :not-stated false :length-reached]]]
    (let [review (assoc name-review :verdict verdict)
          author (job "author" name-report)
          judge (job "judge" review)
          [{:keys [proposal record]} calls] (send-naming nil author judge)
          turn (naming-turn/turn name-input name-fresh name-view proposal)]
      (is (= ["author" "judge"] (posted-seats calls)))
      (is (= [first-window-call first-window-call] (filterv #{first-window-call} calls)))
      (is (= [:propose (assoc naming-case/answer :verdict verdict
                              :passage {:reading name-reading :span (:place name-report)})]
             proposal))
      (is (= [why accepted ending]
             [(:why turn) (get-in turn [:answer 1 :accepted]) (first (peek (:trail (:closed turn))))]))
      (is (= (when accepted [:single (:benefit name-report)])
             (get-in turn [:closed :mission :entry :link])))
      (is (= (if accepted [(:answer turn)]
                 [(:answer turn) [:length-reached 1 false false [] false]])
             (:trail (:closed turn))))
      (is (no-text-in-record record :proposer))
      (is (= [(:words name-report) (:words review) nil false]
             ((juxt :proposer-words :judge-words :none :listed?) record)))
      (is (= [(:result author) (:result judge)]
             [(get-in record [:proposer :reply]) (get-in record [:judge :reply])]))
      (is (= [(:prompt (naming-question nil)) ["b" (:content-sha256 name-reading)]]
             [(get-in record [:proposer :request :prompt])
              [(get-in record [:judge :request :reading :source :path])
               (get-in record [:judge :request :reading :content-sha256])]]))
      (is (= {:instrument 0 :proposer 100 :judge 100 :tokens 200} (:step-cost record))))))

(deftest naming-does-not-send-barred-none-or-unreadable-to-the-judge
  ;; WholeClickNaming.noRepeat, missingReading and asked with no proposal.
  (let [rejected (assoc naming-case/answer :verdict :not-stated
                        :passage {:reading name-reading :span (:place name-report)})
        old (:closed (naming-turn/turn name-input name-fresh name-view [:propose rejected]))
        none (dissoc (assoc name-report :none "No benefit is stated.") :benefit :place :words)
        author (job "author" name-report)]
    (doseq [[saved report kind why last-tag]
            [[old author :repeat-name :repeat-name :length-reached]
             [nil (job "author" none) :none-stated nil :returned]
             [nil (assoc author :result "not an EDN answer") nil :fault :length-reached]]]
      (let [[{:keys [proposal record] :as result} calls] (send-naming saved report nil)
            turn (naming-turn/turn name-input (or saved name-fresh) name-view proposal)]
        (is (= ["author"] (posted-seats calls)))
        (is (contains? result :proposal))
        (is (= kind (first proposal)))
        (is (= why (:why turn)))
        (is (= last-tag (first (peek (:trail (:closed turn))))))
        (is (= (:none (when (= kind :none-stated) none)) (:none record)))
        (is (not (contains? record :judge)))
        (is (= {:instrument 0 :proposer 100 :tokens 100} (:step-cost record)))))))

(deftest naming-without-a-job-reply-is-not-an-unusable-proposal
  (doseq [failure ["failed" "running" "wrong seat" "no reply"]
          role [:proposer :judge]]
    (let [seat (if (= role :proposer) "author" "judge")
          author (job "author" name-report)
          judge (job "judge" name-review)
          target (if (= role :proposer) author judge)
          bad (case failure
                "wrong seat" (assoc target :agent-id "another")
                "no reply" (assoc target :result nil)
                (assoc target :state failure))
          [result calls] (turns-over-loopback jobs/name! (naming-question nil) "judge"
                                              (if (= role :proposer) bad author)
                                              (if (= role :judge) bad judge) #{} 400)]
      (is (= (if (= role :proposer) ["author"] ["author" "judge"]) (posted-seats calls)))
      (is (not (contains? result :proposal)))
      (is (= [(case failure "failed" :job-not-done "running" :deadline
                            "wrong seat" :wrong-seat "no reply" :no-reply)
              seat]
             ((juxt :refusal :seat) result)))
      (when (= role :judge)
        (is (= (:result author) (get-in result [:record :proposer :reply])))))))

(deftest skim-keeps-the-first-exchange-when-the-judge-gives-no-reply
  (doseq [failure ["failed" "running" "unreadable"]
          role [:reader :judge]]
    (let [reader (job "reader" skim-replies/report)
          judge (job "judge" skim-replies/judgment)
          target (if (= role :reader) reader judge)
          bad (if (= "unreadable" failure)
                (assoc target :result "not an EDN answer")
                (assoc target :state failure))
          [result calls] (turns-over-loopback jobs/skim! skim-replies/first-request "judge"
                                              (if (= role :reader) bad reader)
                                              (if (= role :judge) bad judge) #{} 400)]
      (is (= (if (= role :reader) ["reader"] ["reader" "judge"]) (posted-seats calls)))
      (is (not (contains? result :reply)))
      (is (= [(case failure "failed" :job-not-done "running" :deadline "unreadable" :no-block)
              (if (= role :reader) "reader" "judge")]
             ((juxt :refusal :seat) result)))
      (when (= role :judge)
        (is (= (:result reader) (get-in result [:record :reader :reply])))))))

(deftest skim-and-naming-validate-the-seats-before-sending
  (with-agency (constantly nil)
    (fn [base calls]
      (doseq [[send request] [[jobs/skim! skim-replies/first-request]
                              [jobs/name! (naming-question nil)]]]
        (doseq [[judge reason] [[" " :unnamed-seat] [(:to request) :same-seat]]]
          (is (= {:seat judge :refusal reason :record {:step-cost {:instrument 0 :tokens 0}}}
                 (send request judge base 400 5))))
        (let [refused {:refusal :text-hash}]
          (is (= refused (send refused "judge" base 400 5)))))
      (is (empty? @calls)))))

(deftest a-missing-judge-cost-withholds-neither-a-skim-nor-a-name
  (doseq [[send request role first-job second-job key]
          [[jobs/skim! skim-replies/first-request :reader (job "reader" skim-replies/report)
            (job "judge" skim-replies/judgment) :reply]
           [jobs/name! (naming-question nil) :proposer (job "author" name-report)
            (job "judge" name-review) :proposal]]]
    (let [[result calls] (turns-over-loopback send request "judge" first-job second-job
                                              #{(:job-id second-job)} 2000)]
      (is (= [(:to request) "judge"] (posted-seats calls)))
      (is (= [first-window-call] (filterv #{first-window-call} calls)))
      (is (some? (get result key)))
      (is (= {:instrument 0 role 100 :unknown #{:judge}} (get-in result [:record :step-cost])))
      (is (= {:job-id (:job-id second-job) :unknown :no-usage} (get-in result [:record :judge :cost]))))))

(deftest an-unreadable-naming-judgment-is-an-arrived-answer
  ;; WholeClickNaming.asked with no proposal. This time both jobs answered.
  (let [raw "The judge answered without a report block."
        [result calls] (send-naming nil (job "author" name-report)
                                    (assoc (job "judge" name-review) :result raw))
        turn (naming-turn/turn name-input name-fresh name-view (:proposal result))]
    (is (= ["author" "judge"] (posted-seats calls)))
    (is (= {:proposal nil :reason :no-block} (dissoc result :record)))
    (is (= raw (get-in result [:record :judge :reply])))
    (is (= :fault (:why turn)))
    (is (= [[:length-reached 1 false false [] false]] (:trail (:closed turn))))))

;; P-A9-46: after a mismatch the worker may argue once and the first judge
;; reads once more. The loopback jobs are numbered in the order posted.
(def ^:private argument20
  (metered "job-3" "codex-20" "01a2711c-20ec-7703-8107-fddc19a43e23"
           "14:12:00" "14:12:30" 1174181538 1161587130 2357711))
(def ^:private second60
  (metered "job-4" "codex-60" "01a29b7d-e216-7030-98b7-83df54be6327"
           "14:13:00" "14:13:40" 66765804 65869061 116059))

(defn- numbered-agency [replies]
  (let [posted (atom 0)
        numbered (mapv (fn [n reply] (assoc reply :job-id (str "job-" n))) (range 1 9) replies)]
    (fn [[method path :as call]]
      (cond
        (= ["POST" "/api/alpha/bell"] [method path])
        [202 {:ok true :job-id (str "job-" (swap! posted inc))}]
        (= ["GET" "/api/alpha/invoke/jobs"] [method path])
        (seat-response (list-response (into [previous20 previous60] (filter :usage numbered)))
                       (query-param call "agent"))
        :else
        (if-let [reply (some #(when (= path (str "/api/alpha/invoke/jobs/" (:job-id %))) %) numbered)]
          (completed reply)
          [404 {:ok false}])))))

(def ^:private fault {:at :work :words "The replay was not run."})
(def ^:private mismatch-report
  (assoc @#'replies/work-judgment :value :recorded-mismatch :fault fault))

(defn- reviewed-replies [repo commit argument second-report]
  (vec (remove nil?
               [(answered (work-reply repo commit) codex20)
                (answered (job "judge" mismatch-report) codex60)
                (when argument (answered (job "worker" argument) argument20))
                (when second-report (answered (job "judge" second-report) second60))])))

(def ^:private argued {:text-sha256 @#'replies/exercise-hash :argument "Please check the replay."})

(defn- seats-posted [calls]
  (mapv #(get-in % [2 :agent-id]) (filter #(= "POST" (first %)) @calls)))

(deftest a-mismatch-asks-the-worker-then-the-same-judge-once
  (with-repo
    (fn [{:keys [repo commit]}]
      (let [second-report (assoc @#'replies/work-judgment :receipt "second note")]
        (with-agency (numbered-agency (reviewed-replies repo commit argued second-report))
          (fn [base calls]
            (let [result (jobs/fill! work-question "judge" base 3000 1500 5 {:trail []})
                  [_ statement first-reading assumed review] (seats/fill-verdict result)
                  record (:record result)]
              (is (= ["worker" "judge" "worker" "judge"] (seats-posted calls)))
              (is (= ["job-1" "job-2" "job-3" "job-4"]
                     (mapv #(get-in record [% :job-id]) [:work :judge :rebuttal :second-judge])))
              (is (= :argument (get-in record [:rebuttal :kind])))
              (is (str/includes? (get-in record [:rebuttal :request :prompt]) "You may answer once."))
              (is (= (get-in work-question [:typing :statement]) statement))
              (is (= [] assumed))
              (is (= :recorded-mismatch (:value first-reading)))
              (is (= ["Please check the replay." :passing-witness [:external-judgment "second note"]]
                     [(get-in review [:rebuttal 0]) (get-in review [:rebuttal 1 :value])
                      (get-in review [:rebuttal 1 :evidence])]))
              (is (nil? (:diagnosis review)))
              (is (= {:instrument 0 :author 7993 :judge 23992 :rebuttal 11000 :second-judge 11000
                      :tokens 53985} (:step-cost record)))
              (is (= [:whole :high] (step-cost/mark record 100 1000))))))))))

(deftest nothing-is-added-after-a-pass-an-agreement-or-a-repeat
  (with-repo
    (fn [{:keys [repo commit]}]
      (let [statement (get-in work-question [:typing :statement])
            seen {:trail [[:fill statement {:hole-id (:row-id work-question) :artifact-revision commit}]]}
            agreed {:text-sha256 @#'replies/exercise-hash :accepted "The replay was not run."}]
        (doseq [[label replies saved posted review]
                [["pass" [(answered (work-reply repo commit) codex20) (answered judge-answer codex60)]
                  {:trail []} ["worker" "judge"] nil]
                 ["agrees" (reviewed-replies repo commit agreed nil) {:trail []} ["worker" "judge" "worker"]
                  {:rebuttal nil :diagnosis {:fault :work :judge "judge" :receipt "note.md"
                                             :words "The replay was not run."}}]
                 ["repeat" (reviewed-replies repo commit argued nil) seen ["worker" "judge"]
                  {:rebuttal nil :diagnosis {:fault :work :judge "judge" :receipt "note.md"
                                             :words "The replay was not run."}}]]]
          (testing label
            (with-agency (numbered-agency replies)
              (fn [base calls]
                (let [result (jobs/fill! work-question "judge" base 3000 1500 5 saved)]
                  (is (= posted (seats-posted calls)))
                  (is (= review (:review result)))
                  (is (= (= label "agrees") (contains? (:record result) :rebuttal)))
                  (is (not (contains? (:record result) :second-judge))))))))))))

(deftest an-argument-without-a-readable-cost-is-not-read-again
  (with-repo
    (fn [{:keys [repo commit]}]
      (let [replies (update (reviewed-replies repo commit argued (assoc @#'replies/work-judgment :receipt "2"))
                            2 dissoc :usage)]
        (with-agency (numbered-agency replies)
          (fn [base calls]
            (let [result (jobs/fill! work-question "judge" base 3000 1500 5 {:trail []})
                  record (:record result)]
              (is (= ["worker" "judge" "worker"] (seats-posted calls)))
              (is (= {:rebuttal ["Please check the replay." nil]
                      :diagnosis {:fault :work :judge "judge" :receipt "note.md" :words "The replay was not run."}}
                     (:review result)))
              (is (= {:instrument 0 :author 7993 :judge 23992 :unknown #{:rebuttal}} (:step-cost record)))
              (is (= [:incomplete :high ["job-3"]] (step-cost/mark record 100 1000))))))))))

(deftest a-second-reading-is-used-only-with-its-cost
  (with-repo
    (fn [{:keys [repo commit]}]
      (let [pass (assoc @#'replies/work-judgment :receipt "second note")
            unmetered (update (reviewed-replies repo commit argued pass) 3 dissoc :usage)
            silent (assoc-in (reviewed-replies repo commit argued pass) [3 :state] "failed")]
        (doseq [[label replies step] [["unmetered" unmetered [:incomplete :high ["job-4"]]]
                                      ["silent" silent [:whole :high]]]]
          (testing label
            (with-agency (numbered-agency replies)
              (fn [base calls]
                (let [result (jobs/fill! work-question "judge" base 3000 1500 5 {:trail []})
                      record (:record result)]
                  (is (= ["worker" "judge" "worker" "judge"] (seats-posted calls)))
                  (is (= :recorded-mismatch (get-in result [:observation :value])))
                  (is (= {:rebuttal ["Please check the replay." nil]
                          :diagnosis {:fault :work :judge "judge" :receipt "note.md" :words "The replay was not run."}}
                         (:review result)))
                  (is (= "job-4" (get-in record [:second-judge :job-id])))
                  (is (= (when (= label "silent") :job-not-done) (get-in record [:second-judge :refusal])))
                  (is (= step (step-cost/mark record 100 1000))))))))))))
