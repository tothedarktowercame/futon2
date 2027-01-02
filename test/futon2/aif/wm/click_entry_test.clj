(ns futon2.aif.wm.click-entry-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.set :as set]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [clojure.walk :as walk]
            [futon2.aif.wm.click-briefing :as briefing]
            [futon2.aif.wm.click-entry :as entry]
            [futon2.aif.wm.click-ending :as ending]
            [futon2.aif.wm.click-run :as runs]
            [futon2.aif.wm.click-steps :as steps]
            [futon2.aif.wm.condition-requests :as conditions]
            [futon2.aif.wm.cost-store :as ledger]
            [futon2.aif.wm.hole-steps :as hole-page]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-click-test :as local]
            [futon2.aif.wm.lifecycle-retype :as retype]
            [futon2.aif.wm.lifecycle-retype-test :as retype-example]
            [futon2.aif.wm.fuel-steps :as fuel-page]
            [futon2.aif.wm.learned-preferences :as preferences]
            [futon2.aif.wm.lifecycle-cost :as table]
            [futon2.aif.wm.lifecycle-first-fit :as fit]
            [futon2.aif.wm.lifecycle-first-fit-test :as example]
            [futon2.aif.wm.lifecycle-naming :as naming-turn]
            [futon2.aif.wm.lifecycle-naming-test :as name-fixture]
            [futon2.aif.wm.lifecycle-skim :as skim]
            [futon2.aif.wm.lifecycle-skim-test :as skim-example]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-move-test :as moves]
            [futon2.aif.wm.lifecycle-split-test :as split-example]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.occasion-log :as occasion-log]
            [futon2.aif.wm.occasion-record :as occasion-record]
            [futon2.aif.wm.occasion-store :as occasions]
            [futon2.aif.wm.operator-answer :as operator-answer]
            [futon2.aif.wm.pattern-catalogue :as catalogue]
            [futon2.aif.wm.pattern-offers :as offers]
            [futon2.aif.wm.plan-move :as plan]
            [futon2.aif.wm.plan-steps :as plan-page]
            [futon2.aif.wm.plan-replan :as replan]
            [futon2.aif.wm.selection-feasibility :as feasibility]
            [futon2.aif.wm.saved-name :as saved-name]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.saved-store-test :as disk]
            [futon2.aif.wm.seat-jobs :as jobs]
            [futon2.aif.wm.seat-jobs-test :as server]
            [futon2.aif.wm.seat-requests :as seats]
            [futon2.aif.wm.step-cost :as cost]
            [futon2.aif.wm.seat-requests-test :as replies]
            [futon2.aif.wm.split-requests-test :as review]
            [futon2.aif.wm.click-readings :as readings]
            [futon2.aif.wm.selection-naming :as naming]
            [futon2.aif.wm.mission-survivors :as survivors]
            [futon2.aif.wm.selection-skim-test :as skim-field]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as fixture])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

;; Only the field and the catalogue are fixtures. The existing loopback
;; server stands in for both seats. The click reads and writes real files.
(defn- read-edn [ending file]
  (edn/read-string (slurp (io/file (:directory ending) file))))

(defn- filenames [dir]
  (set (.list (io/file dir))))

(defn- reply [agent report]
  (#'replies/job agent report))

(defn- rebuttal? [payload]
  (and (= "worker" (:agent-id payload)) (str/includes? (str (:prompt payload)) "You may answer once.")))

(defn- review-handler
  "P-A9-46: the worker answers the work, then the argument; the judge the
   first reading, then the second. Each job has its own id. A report may
   be :silent (a failed job) or :unreadable (no edn block)."
  [typing hash {:keys [artifact first-report rebuttal second-report]}]
  (let [posted (atom {})
        asked (atom {"worker" 0 "judge" 0})]
    (fn [[method path payload :as call]]
      (let [agent (:agent-id payload)]
        (cond
          (and (= "POST" method) (contains? #{"worker" "judge"} agent))
          (let [n (get (swap! asked update agent inc) agent)
                report (get {["worker" 1] {:text-sha256 hash :artifact artifact :what "Work recorded."}
                             ["judge" 1] first-report ["worker" 2] rebuttal ["judge" 2] second-report}
                            [agent n])
                id (str "job-" agent "-" n)
                job (case report
                      :silent (assoc (reply agent {}) :state "failed")
                      :unreadable (assoc (reply agent {}) :result "No block")
                      (reply agent (assoc report :text-sha256 hash)))]
            (swap! posted assoc (str "/api/alpha/invoke/jobs/" id) (assoc job :job-id id))
            [202 {:job-id id}])
          (contains? @posted path) (#'server/completed (get @posted path))
          :else (typing call))))))

(defn- work-handler [typing hash {:keys [artifact value assumed] :or {assumed []}}]
  (let [worker (case value
                 :timeout (assoc (reply "worker" {}) :state "running")
                 :not-done (reply "worker" {:text-sha256 hash :not-done "No source."})
                 (reply "worker" {:text-sha256 hash :artifact artifact :what "Work recorded."}))
        judge (reply "judge" {:text-sha256 hash :value (if (= value :unmetered) :passing-witness value)
                              :evidence :external-judgment :receipt "note.md" :assumed assumed})
        measured? (#{:passing-witness :recorded-mismatch} value)
        work (if measured? (#'server/answered worker @#'server/codex20) worker)
        review (if measured? (#'server/answered judge @#'server/codex60) judge)
        fill (#'server/with-window (#'server/work-agency work review) (#'server/measure-window work review))
        ;; P-A9-46: after a mismatch this worker agrees with the judge.
        agreed (assoc (reply "worker" {:text-sha256 hash :accepted "The judge is right."}) :job-id "job-rebuttal")]
    (fn [[method path payload :as call]]
      (cond
        (and (= "POST" method) (rebuttal? payload)) [202 {:job-id "job-rebuttal"}]
        (str/ends-with? path "/job-rebuttal") (#'server/completed agreed)
        (or (#{"worker" "judge"} (get-in call [2 :agent-id]))
              (str/ends-with? path "/job-worker") (str/ends-with? path "/job-judge")
              (str/ends-with? path "/invoke/jobs"))
        (fill call)
        :else (typing call)))))

(defn- work-sequence [typing hash fills]
  (let [handlers (mapv #(work-handler typing hash %) fills)
        index (atom -1)]
    (fn [[method _ payload :as call]]
      (when (and (= method "POST") (= "worker" (:agent-id payload)) (not (rebuttal? payload)))
        (swap! index inc))
      ;; The first fit and typing can precede the first worker.
      ((if (neg? @index) typing (nth handlers @index)) call))))

(def ^:private judge-words "  The \"test\" is clear.\r\nÉpreuve.  ")

(defn- fit-handler [hash response]
  (let [votes (or (:votes response) [(or (:verdict response) :fits)])
        proposals (take (count votes)
                        (or (:proposals response)
                            (map #(assoc % :gives [1]) (:fits @#'replies/batch))))
        fit (case response
              :no-fit (reply "writer" {:text-sha256 hash :none-fits "Nothing fits."})
              :bad-fit (assoc (reply "writer" {}) :result "No block")
              (reply "writer" {:text-sha256 hash :fits (vec proposals)}))
        judgments (mapv (fn [n vote]
                          (let [report (merge @#'replies/fit-judgment
                                              (when (map? response) (select-keys response [:joint :words]))
                                              {:text-sha256 hash :verdict vote})
                                result (reply "reader" report)]
                            (assoc (case vote
                                     :running (assoc result :state "running")
                                     :bad-judge (assoc result :result "No block")
                                     :failed (assoc result :state "failed")
                                     result)
                                   :job-id (str "job-reader-" n))))
                        (range) (if (#{:running :bad-judge} response) [response] votes))
        review (fn [agent]
                 (reply agent (cond-> {:text-sha256 hash :receipt example/receipt
                                       :adequacy (or (:adequacy response) :adequate)
                                       :leaves-out (or (:leaves-out response) [])
                                       :words (get response :judge-words judge-words)}
                                (:missing-words response) (dissoc :words))))
        id (atom 0)
        alternate? (atom false)
        posted (atom {})]
    (fn [[method path payload]]
      (if (= "POST" method)
        (let [result (cond
                       ;; After a worker's "not done" the plan asks for a division.
                       (str/includes? (:prompt payload) "A worker reported \"not done\".")
                       (reply "writer" {:text-sha256 hash :no-split "No division."})
                       (and (:last-move response) (= "writer" (:agent-id payload)) (pos? @id))
                       (do (reset! alternate? true)
                           (reply "writer" {:text-sha256 hash
                                            :fits [(assoc @#'replies/second-proposal :gives [1])]}))
                       (= "writer" (:agent-id payload))
                       (if (and (:none-on-repeat response) (pos? @id))
                         (reply "writer" {:text-sha256 hash :none-fits "Nothing else fits."})
                         (do (reset! id 0) fit))
                       (str/includes? (:prompt payload) "Is the statement adequate?") (review (:agent-id payload))
                       @alternate? (reply "reader" (assoc @#'replies/fit-judgment :text-sha256 hash))
                       :else (nth judgments (dec (swap! id inc))))
              job-id (:job-id result)]
          (swap! posted assoc (str "/api/alpha/invoke/jobs/" job-id) result)
          [202 {:job-id job-id}])
        (if-let [result (get @posted path)]
          (#'server/completed result)
          [404 {:ok false}])))))

(defn- writing-handler [hash writer-reply]
  (let [fit (fit-handler hash {:proposals [(assoc @#'replies/first-proposal :pattern-id "press/new" :gives [1])]})
        posted (atom {})]
    (fn [[method path payload :as call]]
      (cond
        (and (= method "POST") (= "writer" (:agent-id payload))
             (or (empty? @posted) (str/includes? (:prompt payload) "Write one that does.")))
        (let [job (if (empty? @posted)
                    (reply "writer" {:text-sha256 hash :none-fits "Nothing fits."})
                    (writer-reply hash))
              id (str "job-" (count @posted))]
          (swap! posted assoc (str "/api/alpha/invoke/jobs/" id) (assoc job :job-id id))
          [202 {:job-id id}])
        (contains? @posted path) (#'server/completed (get @posted path))
        :else (fit call)))))

(defn- with-list-jobs [handler jobs]
  (let [lists (#'server/fit-agency (first jobs) (rest jobs))
        paths (set (map #(str "/api/alpha/invoke/jobs/" (:job-id %)) jobs))]
    (fn [[method path payload :as call]]
      (if (or (contains? paths path)
              (and (= method "POST")
                   (or (= "lister" (:agent-id payload))
                       (str/includes? (:prompt payload) "anything the list leaves out"))))
        (lists call)
        (handler call)))))

(defn- retype-handler
  "Loopback replies for two typings and two judgments of the same revision."
  [hash {:keys [artifact adequacy]}]
  (let [posted (atom {})
        next-id (atom 0)
        judged-work (atom 0)]
    (fn [[method path payload]]
      (if (= "POST" method)
        (let [agent (:agent-id payload)
              prompt (:prompt payload)
              n (swap! next-id inc)
              id (str "retype-job-" n)
              result (cond
                       (str/includes? prompt "Is the statement adequate?")
                       (if (and (= n 5) (= :unreadable adequacy))
                         (assoc (reply agent {}) :result "No EDN block.")
                         (reply agent {:text-sha256 hash :receipt (str "adequacy-" n)
                                       :adequacy (if (= n 5) adequacy :adequate)
                                       :leaves-out [] :words "My adequacy reading."}))
                       (rebuttal? payload)
                       (reply agent {:text-sha256 hash :accepted "The judge is right."})
                       (= "worker" agent)
                       (reply agent {:text-sha256 hash :artifact artifact :what "Work recorded."})
                       (= "judge" agent)
                       (let [failed? (= 1 (swap! judged-work inc))]
                         (reply agent (cond-> {:text-sha256 hash :evidence :external-judgment
                                              :receipt (str "work-reading-" n) :assumed []
                                              :value (if failed? :recorded-mismatch :passing-witness)}
                                       failed? (assoc :fault {:at :statement :words "The finding."}))))
                       :else (reply agent {:text-sha256 hash :none-fits "Nothing else fits."}))]
          (swap! posted assoc (str "/api/alpha/invoke/jobs/" id) (assoc result :job-id id))
          [202 {:job-id id}])
        (if-let [result (get @posted path)] (#'server/completed result) [404 {:ok false}])))))

(defn- with-click [judge-response test-fn]
  (let [fill (:fill judge-response)
        judge-response (if fill (dissoc judge-response :fill) judge-response)]
  (#'disk/with-directory
   (fn [root]
     (let [source (io/file (str root) "a.txt")
           text (or (:mission-text judge-response) example/text)
           _ (spit source text)
           hash (host/sha256 (.getBytes ^String text "UTF-8"))
           pin {:path (str source) :sha256 hash}
           raw (-> fixture/raw
                   (assoc-in [:pub :sources 0 1] pin)
                   (assoc-in [:roster 1 :pin] pin))
           typing (fit-handler hash judge-response)
           handler (cond
                     (:retype-replies judge-response) (retype-handler hash (:retype-replies judge-response))
                     (:writer-reply judge-response) (writing-handler hash (:writer-reply judge-response))
                     (:review judge-response) (review-handler typing hash (:review judge-response))
                     (vector? fill) (work-sequence typing hash fill)
                     fill (work-handler typing hash fill)
                     :else typing)
           reads (atom [])
           library (atom [])
           views (atom [])]
       (#'server/with-agency
        (server/measured-click-jobs
         (if-let [jobs (:list-jobs judge-response)] (with-list-jobs handler jobs) handler)
         (cond
           (= :unmetered (:value fill)) #{"job-worker" "job-judge"}
           (contains? #{:running :bad-judge} judge-response) #{"job-writer"}
           (or (:missing-words judge-response)
               (and (map? judge-response) (contains? judge-response :judge-words)
                    (str/blank? (:judge-words judge-response)))) #{"job-reader"}
           :else (or (:missing-jobs judge-response) #{})))
        (fn [base calls]
          (let [options {:root (str root) :paths {:field :fixture} :fitter "writer" :judge "reader"
                         :worker "worker" :work-judge "judge" :worker-deadline-ms 400
                         :base base :deadline-ms 2000 :pause-ms 5 :library-root "test-library"
                         :length 1}
                data {:inputs raw :titles {"x" "Working press"}}]
            (with-redefs [whole/decide (let [decide whole/decide]
                                         (fn [& args]
                                           (let [result (apply decide args)]
                                             (swap! views conj (:view result))
                                             result)))
                          readings/read-input! (fn [paths saved]
                                              (swap! reads conj [paths saved])
                                              (readings/click-input data saved))
                          catalogue/read-library (let [read-library catalogue/read-library]
                                                   (fn [& [path]]
                                                     (swap! library conj path)
                                                     (if (:writer-reply judge-response)
                                                       (read-library (or path catalogue/default-library-root))
                                                       (when (= "test-library" path) @#'replies/catalogue))))]
              (test-fn {:options options :calls calls :reads reads :library library :views views
                        :input (readings/click-input data {}) :source source}))))))))))

(defn- with-run [value test-fn]
  (#'server/with-repo
   (fn [repo]
     (with-click {:fill {:artifact (select-keys repo [:repo :commit]) :value value}}
       (fn [fixture]
         (test-fn (assoc fixture :commit (:commit repo))))))))

(defn- saved-dir [options]
  (io/file (:root options) "saved"))

(defn- saved [options]
  (:saved (store/read-store (saved-dir options))))

(defn- seed! [options id state]
  (let [dir (saved-dir options)]
    (.mkdirs dir)
    (spit (io/file dir (str id ".edn")) (store/encode id state []))))

(defn- posts [calls]
  (filter #(= "POST" (first %)) @calls))

(defn- move-file [ending n file]
  (read-edn ending (str "moves/" n "/" file)))

(defn- click-files [ending]
  (filenames (io/file (:directory ending) "moves" "1")))

(defn- fit-verdict [entry]
  (get entry 2))

(defn- fit-comparison [entry]
  (get entry 3))

(deftest accepted-and-resumed-from-disk
  ;; WholeClick.fixture_click1, with a second, negative fit on the first move.
  (#'server/with-repo
   (fn [repo]
     (with-click {:votes [:fits :does-not]
                  :fill {:artifact (select-keys repo [:repo :commit]) :value :passing-witness}}
       (fn [{:keys [options calls reads library input views]}]
         (let [other (assoc-in fixture/fresh [:mission :entry :id] "e")
               _ (seed! options "e" other)
               file (io/file (saved-dir options) "e.edn")
               bytes (vec (Files/readAllBytes (.toPath file)))
               runs (atom 0)
               select run/run
               ending (with-redefs [run/run (fn [raw] (swap! runs inc) (select raw))]
                        (entry/click! (dissoc options :length)))
               moves (mapv #(move-file ending % "record.edn") [1 2 3])
               [fit typing fill] moves
               after (saved options)
               replies (atom (mapv :verdict moves))
               replay (whole/click (assoc input :saved {"e" other} :view (constantly (first @views)))
                                   (fn [_ _ _] (let [answer (first @replies)]
                                                (swap! replies subvec 1)
                                                answer)))
               page (slurp (io/file (:directory ending) "ending.txt"))]
           ;; The two certificates each check layer 1 from the one field reading.
           (is (= 4 @runs))
           (is (:valid? (read-edn ending "layer-1-check.edn")))
           (is (= [[(:paths options) {"e" other}]] @reads))
           (is (= [0 0] ((juxt :plan-ties :hole-ties) ending)))
           (is (= :no-list (:list-issue ending)))
           (is (= [:delivered 3 "a.edn"] ((juxt :kind :moves :saved) ending)))
           (is (= ending (read-edn ending "ending.edn")))
           (is (= {:valid? true :failures #{}} (read-edn ending "run-check.edn")))
           (is (= [{:fit "job-writer" :judges ["job-reader-0" "job-reader-1"]}
                   {:judge "job-reader"} {:work "job-worker" :judge "job-judge"}] (:jobs ending)))
           (is (= [[:fit-row "initial"] [:type-hole "initial" ["press" "press-v1"]] [:attempt-fill "initial"]]
                  (mapv :action moves)))
           (is (= [:fitted :fitted :typing :fill] (mapv first (get-in after ["a" :trail]))))
           (is (= [:fits :does-not] (mapv fit-verdict (get-in fit [:after :trail]))))
           (is (= [#{} #{}] (mapv fit-comparison (get-in fit [:after :trail]))))
           (is (= (:after fit) (table/persisted (:before typing))))
           (is (= (table/persisted (:after typing)) (table/persisted (:before fill))))
           (is (= (:store replay) after))
           (doseq [[n move] (map vector [1 2 3] moves)]
             (is (= {"a" (table/persisted (:after move)) "e" other}
                    (whole/store-at {"e" other} (:record replay) n))))
           (is (not (contains? ending :length-entry)))
           (is (= {"a" (get-in replay [:record :trace :patterns])} (select-keys (:patterns (store/read-store (saved-dir options))) ["a"])))
           (is (= (table/persisted (:after fill)) (get after "a")))
           (is (= {:typing 9/10 :fill 1/2} (get-in typing [:beliefs :after])))
           (is (= {:typing 9/10 :fill 9/10} (get-in fill [:beliefs :after])))
           (is (= 1/2 (:prior (move-file ending 2 "next.edn")) (get-in fill [:beliefs :used])))
           (is (= :done (:action (move-file ending 3 "next.edn"))))
           (is (= :filled (get-in after ["a" :mission :rows 0 :hole :typing :kind])))
           (is (not (contains? (get-in fill [:verdict 2]) :cost)))
           (is (not (contains? (get-in after ["a" :trail 3 2]) :cost)))
           (is (= [#{} :adequate #{} #{} judge-words] (subvec (get-in after ["a" :trail 2]) 2)))
           (is (contains? (lifecycle/finish (get after "a")) "a"))
           (is (not (str/includes? page "No longer asked for")))
           (is (not (str/includes? page "does not yet check")))
           (is (= [] (get-in fill [:verdict 3]) (get-in after ["a" :trail 3 5])))
           (is (= 31985 (get-in (move-file ending 3 "seats.edn") [:record :step-cost :tokens])))
           (is (= (entry/provisional) (read-edn ending "provisional.edn")))
           (doseq [n [1 2 3]]
             (is (= {:valid? true :failures #{}} (move-file ending n "check.edn")))
             (is (= {:status :written :file "a.edn"} (move-file ending n "write.edn"))))
           (is (= ["test-library"] @library))
           (is (str/includes? (get-in (first (posts calls)) [2 :prompt]) "Pattern library: test-library"))
           (is (= bytes (vec (Files/readAllBytes (.toPath file)))))
           (is (= ["writer" "reader" "reader" "reader" "worker" "judge"]
                  (mapv #(get-in % [2 :agent-id]) (posts calls))))
           (is (str/includes? page "Pattern press was judged to fit."))
           (is (str/includes? page "Pattern other was judged not to fit."))
           (let [{:keys [exit out]} (shell/sh "java" "-cp" (System/getProperty "java.class.path")
                                             (str "-Dstore.dir=" (saved-dir options)) "clojure.main" "-e"
                                             "(require '[futon2.aif.wm.saved-store :as s]) (prn (:saved (s/read-store (System/getProperty \"store.dir\"))))")]
             (is (zero? exit))
             (is (= after (edn/read-string out))))
           (let [again (entry/click! (assoc options :length 0))]
             (is (= [(:paths options) after] (peek @reads)))
             (is (= (get after "a") (get (saved options) "a")))
             (is (not= "a" (:mission again))))))))))

(declare resume-local-work)

(deftest rejected-fit-is-named-next-time
  (with-click {:verdict :does-not :joint {:tension true :ground false :result false}}
    (fn [{:keys [options calls]}]
      (let [ending (entry/click! options)
            state (get (saved options) "a")
            record (move-file ending 1 "record.edn")]
        (is (= :length-reached (:kind ending)))
        (is (= (update (table/persisted (:after record)) :trail conj [:length-reached 1 false false [] false]) state))
        (let [[pattern statement reply] (get-in record [:verdict 1 0])]
          (is (= [[:fitted (assoc (lifecycle/note pattern statement reply)
                                  :asked {:unjudged [["press" "press-v1"] ["other" "other-v1"]]
                                          :fault nil})
                   :does-not #{}]
                  [:length-reached 1 false false [] false]] (:trail state))))
        (is (= :untyped (get-in state [:mission :rows 0 :hole :typing :kind])))
        (let [next (entry/click! options)
              record (get-in (read-edn next "decision.edn") [:run :record])]
          (is (= :no-mission (:kind next)))
          (is (= :stop-epoch (get-in record [:outcome :outcome])))
          (is (= [2/11] (mapv :chance (:alternatives record))))
          (is (= :no-benefit-stated (get-in record [:account 1 :status]))))
        (resume-local-work options)
        (is (= 4 (count (posts calls))))
        (is (str/includes? (get-in (nth (posts calls) 2) [2 :prompt])
                           "Already answered for this row and text: press\n"))))))

(deftest decision-and-page-precede-the-first-post
  (with-click {}
    (fn [{:keys [options reads]}]
      (let [decisions (atom 0)
            runs (atom 0)
            decide whole/decide
            select run/run
            check replan/check
            before-check (atom nil)
            before-post (atom nil)
            ask jobs/fits!]
        (with-redefs [jobs/fits! (fn [& args]
                                    (reset! before-post (filenames (first (.listFiles (io/file (:root options) "clicks")))))
                                    (apply ask args))
                      whole/decide (fn [input] (swap! decisions inc) (decide input))
                      run/run (fn [raw] (swap! runs inc) (select raw))
                      replan/check (fn [& args]
                                      (compare-and-set! before-check nil [@decisions @runs])
                                      (apply check args))]
          (let [ending (entry/click! options)
                decision (read-edn ending "decision.edn")]
            (is (= [1 2] @before-check))
            (is (= #{"decision.edn" "layer-1.txt" "layer-1-check.edn" "provisional.edn" "costs-before.edn" "preferences-before.edn" "moves"} @before-post))
            (is (= 1 (count @reads)))
            (is (= (str "No reader seat was given, so no question was asked before choosing.\n\n"
                        (steps/page (steps/steps (:run decision))))
                   (slurp (io/file (:directory ending) "layer-1.txt"))))
            (is (= (:action decision) (get-in (move-file ending 1 "record.edn") [:action])))))))))

(deftest an-altered-layer-1-record-stops-before-any-seat
  ;; SelectionRunRecord.Valid. The stored run has lost what each score came from.
  (with-click {}
    (fn [{:keys [options calls]}]
      (let [decide whole/decide]
        (with-redefs [whole/decide #(assoc-in (decide %) [:run :contributors] {})]
          (let [ending (entry/click! options)]
            (is (= [:refused :invalid-layer-1-check "a"] ((juxt :kind :refusal :mission) ending)))
            (is (false? (:valid? (read-edn ending "layer-1-check.edn"))))
            (is (empty? @calls))
            (is (not (.exists (io/file (:directory ending) "moves"))))
            (is (empty? (saved options)))))))))

(deftest failed-check-never-saves
  (with-click {}
    (fn [{:keys [options]}]
      (with-redefs [replan/check (constantly false)]
        (let [ending (entry/click! options)]
          (is (= :invalid-check (:refusal ending)))
          (is (= {:valid? false :failures #{:decision}} (move-file ending 1 "check.edn")))
          (is (= :work (:kind (move-file ending 1 "record.edn"))))
          (is (empty? (saved options)))
          (is (not (contains? (click-files ending) "write.edn"))))))))

(deftest record-and-check-are-on-disk-before-writing
  (with-click {}
    (fn [{:keys [options]}]
      (let [seen (atom [])]
        (with-redefs [store/write! (fn [_ _ result]
                                    (let [dir (first (.listFiles (io/file (:root options) "clicks")))]
                                      (swap! seen conj (filenames (io/file dir "moves" "1"))))
                                    {:status :refused :file "a.edn" :refusal :stale
                                     :unsaved (get-in result [:record :after])})]
          (let [ending (entry/click! options)]
            (is (= [#{"decision.edn" "comparison.edn" "layer-2.txt" "seats.edn" "record.edn" "check.edn" "occasions.edn"}] @seen))
            (is (= :stale (:refusal ending)))
            (is (= (:after (move-file ending 1 "record.edn")) (:unsaved (move-file ending 1 "write.edn"))))
            (is (empty? (saved options)))))))))

(deftest missing-arguments-and-same-seat-precede-all-io
  (with-click {}
    (fn [{:keys [options calls reads library]}]
      (let [read-store (atom 0)]
        (with-redefs [store/read-store (fn [_] (swap! read-store inc))]
          (doseq [key [:root :paths :fitter :judge :worker :work-judge]]
            (is (= {:kind :refused :refusal :missing-argument :key key}
                   (entry/click! (dissoc options key)))))
          (doseq [key [:fitter :judge :worker :work-judge]
                  name ["" " \t"]]
            (is (= {:kind :refused :refusal :unnamed-seat} (entry/click! (assoc options key name)))))
          (is (= :same-seat (:refusal (entry/click! (assoc options :judge "writer")))))
          (is (= :same-seat (:refusal (entry/click! (assoc options :work-judge "worker")))))
          (is (= 0 @read-store))
          (is (empty? @reads))
          (is (empty? @library))
          (is (empty? @calls))
          (is (not (.exists (io/file (:root options) "clicks")))))))))

(deftest judge-timeout-keeps-the-question-and-first-answer
  (with-click :running
    (fn [{:keys [options calls]}]
      (let [ending (entry/click! (assoc options :deadline-ms 400))
            seats (move-file ending 1 "seats.edn")]
        (is (= :deadline (:refusal ending)))
        (is (= [{:fit "job-writer" :judges ["job-reader-0"]}] (:jobs ending)))
        (is (= 2 (count (posts calls))))
        (is (= #{"decision.edn" "layer-2.txt" "comparison.edn" "seats.edn"} (click-files ending)))
        (is (str/includes? (get-in seats [:record :fit :reply]) "Schedule the jobs"))
        (is (= :no-usage (get-in seats [:record :fit :cost :unknown])))
        (is (= ending (read-edn ending "ending.edn")))
        (is (empty? (saved options)))))))

(deftest no-seats-for-damaged-store-or-unreadable-catalogue
  (with-click {}
    (fn [{:keys [options calls reads library]}]
      (with-redefs [catalogue/read-library (constantly {:refusal :library-unread})]
        (let [ending (entry/click! options)]
          (is (= :library-unread (:refusal ending)))
          (is (not (.exists (io/file (:directory ending) "moves"))))))
      (.mkdirs (saved-dir options))
      (spit (io/file (saved-dir options) "a.edn") "{")
      (let [ending (entry/click! options)]
        (is (= :saved-store (:refusal ending)))
        (is (= [{:file "a.edn" :refusal :edn}] (:failures ending)))
        (is (= #{"ending.edn" "ending.txt"} (filenames (:directory ending))))
        (is (= 1 (count @reads)))
        (is (empty? @library))
        (is (empty? @calls))))))

(deftest changed-bytes-are-refused-before-the-seats
  (with-click {}
    (fn [{:keys [options calls source library]}]
      (let [decide whole/decide]
        (with-redefs [whole/decide (fn [input]
                                    (let [decision (decide input)]
                                      (spit source "changed after selection")
                                      decision))]
          (is (= :text-hash (:refusal (entry/click! options))))
          (is (= ["test-library"] @library))
          (is (empty? @calls)))))))

(deftest exceptions-name-the-step-and-escape
  (with-click {}
    (fn [{:keys [options calls]}]
      (let [failure (ex-info "read failed" {})]
        (with-redefs [catalogue/read-library (fn [_] (throw failure))]
          (is (identical? failure (try (entry/click! options) (catch Exception e e))))
          (let [dir (first (.listFiles (io/file (:root options) "clicks")))]
            (is (= {:kind :exception :step :catalogue :directory (str dir) :plan-ties 0 :hole-ties 0
                    :class "clojure.lang.ExceptionInfo" :message "read failed"
                    :fuel 260 :plans-compared nil
                    :fuel-lines ["The number of plans allowed at each choice was 260."
                                 "No choice of this click searched plans."
                                 "No count yet comes from a mission really worked on, so the number 260 is provisional."
                                 "These counts cover the comparisons recorded before the click failed."]}
                   (read-edn {:directory dir} "ending.edn")))
            (is (empty? @calls))))))))

(deftest no-work-and-unnamed-endings
  (with-click {}
    (fn [{:keys [options calls library input]}]
      (doseq [[input kind reason]
              [[(assoc input :raw (-> fixture/only-b
                                      (assoc-in [:pub :sources 0 1] (get-in input [:raw :pub :sources 0 1]))
                                      (assoc-in [:roster 0 :pin] (get-in input [:raw :pub :sources 0 1])))
                             :text (constantly ((:text input) "a"))) :no-mission nil]
               [(assoc fixture/input :raw (assoc fixture/raw :stated (constantly true)
                                                 :roster [fixture/e fixture/a fixture/empty-b]))
                :no-mission nil]
               [(assoc fixture/input :text (constantly (assoc fixture/reading :content-sha256 "old")))
                :error [:stale-reading "a"]]
               [{:raw {:refusal [:field :links-unread]} :saved {}} :outside-lean
                [:layer-1 :reader [:field :links-unread]]]]]
        (with-redefs [readings/read-input! (constantly input)]
          (let [ending (entry/click! options)]
            (is (= kind (:kind ending)))
            (is (= reason (or (:why ending) (:reason ending))))
            (is (= (cond-> #{"decision.edn" "layer-1.txt" "provisional.edn" "costs-before.edn"
                              "preferences-before.edn" "ending.edn" "ending.txt"}
                     (= :no-mission kind) (conj "layer-1-check.edn" "close.edn"))
                   (filenames (:directory ending))))
            (when (= :no-mission kind)
              (is (= {:id (.getName (io/file (:directory ending))) :class nil :relation nil}
                     (read-edn ending "close.edn"))))
            ;; The ordinary click stops here. Joining the naming choice restores the naming turn.
            (when (= ["b"] (get-in input [:raw :pub :candidates]))
              (is (= :no-benefit-stated (get-in (read-edn ending "decision.edn") [:run :record :account 0 :status])))
              (is (empty? @library))
              (let [choice (naming/naming-choice (assoc input :view (constantly ((:view input) "a"))))]
                (is (= {:naming? true :row (first (get-in input [:raw :roster]))}
                       (select-keys choice [:naming? :row]))))))))
      (is (= [nil] @library))
      (is (empty? @calls))
      (is (empty? (saved options))))))

(deftest seat-endings-retain-every-exchange
  (doseq [[response kind refusal count-posts] [[:bad-fit :no-verdict :no-block 1]
                                               [:bad-judge :no-verdict :no-block 2]]]
    (with-click response
      (fn [{:keys [options calls]}]
        (let [ending (entry/click! options)
              answer (move-file ending 1 "seats.edn")]
          (is (= [kind refusal] ((juxt :kind :refusal) ending)))
          (is (= count-posts (count (posts calls)) (+ 1 (count (:judges (first (:jobs ending)))))))
          (is (= "job-writer" (get-in answer [:record :fit :job-id])))
          (is (= (= count-posts 2) (boolean (seq (get-in answer [:record :judges])))))
          (is (= #{"decision.edn" "layer-2.txt" "seats.edn" "comparison.edn"} (click-files ending)))
          (is (empty? (saved options))))))))

(deftest none-fits-leads-to-a-write-without-another-question
  (with-click :no-fit
    (fn [{:keys [options calls]}]
      (let [ending (entry/click! (dissoc options :length :library-root))
            state (get (saved options) "a")]
        (is (= [:not-built :write-pattern [:write-pattern "initial"] 1]
               ((juxt :kind :reason :action :moves) ending)))
        (is (= [:none-fits "Nothing fits."] [(ffirst (:trail state)) (get-in state [:trail 0 1 :tension])]))
        (is (= :untyped (get-in state [:mission :rows 0 :hole :typing :kind])))
        (is (= ["writer"] (mapv #(get-in % [2 :agent-id]) (posts calls))))))))

(deftest an-edit-while-the-seats-work-does-not-fail-the-check
  (with-click {}
    (fn [{:keys [options input source]}]
      (let [ask jobs/fits!
            data (:raw input)]
        (with-redefs [readings/read-input! (fn [_ saved]
                                          (readings/click-input {:inputs data :titles (:titles input)} saved))
                      jobs/fits! (fn [& args]
                                     (let [answer (apply ask args)]
                                       (spit source "edited while the seats worked")
                                       answer))]
          (let [ending (entry/click! options)]
            (is (= :length-reached (:kind ending)))
            (is (= {:valid? true :failures #{}} (move-file ending 1 "check.edn")))))))))

(deftest an-error-also-leaves-an-ending
  (with-click {}
    (fn [{:keys [options]}]
      (with-redefs [whole/decide (fn [_] (throw (StackOverflowError.)))]
        (is (thrown? StackOverflowError (entry/click! options)))
        (is (= [:exception :decide "java.lang.StackOverflowError"]
               ((juxt :kind :step :class)
                (read-edn {:directory (first (.listFiles (io/file (:root options) "clicks")))} "ending.edn"))))))))

(deftest measured-level-boundaries
  (doseq [[tokens level] [[60000 :low] [60001 :medium] [130000 :medium] [130001 :high]]]
    (let [answer {:statement "Statement" :observation {:value :passing-witness} :assumed []
                  :record {:step-cost {:tokens tokens}}}]
      (is (= level (cost/cost-level tokens 60000 130000)))
      (is (= [:fill "Statement" {:value :passing-witness} [] nil]
             (seats/fill-verdict answer)))))
  (is (= [:fill "Statement" {:value :passing-witness} [] nil]
         (seats/fill-verdict {:statement "Statement" :observation {:value :passing-witness}
                              :assumed [] :record {:step-cost {:unknown #{:author}}}}))))

(defn- trace [ending]
  (mapv (fn [n]
          (let [record (move-file ending n "record.edn")
                next (move-file ending n "next.edn")]
            [(:action record) (get-in record [:beliefs :before]) (get-in record [:beliefs :after])
             (:action next) (:prior next)]))
        (range 1 (inc (:moves ending)))))

(defn- length-check [options calls length]
  (let [ending (entry/click! (assoc options :length length))
        moves (trace ending)]
    (is (= [:length-reached length (str "ended at planned length " length)]
           ((juxt :kind :moves :reason) ending)))
    (is (= length (get-in (read-edn ending "provisional.edn") [:length :value])))
    (is (= (inc' length) (count (:trail (get (saved options) "a")))))
    (is (= (set (map str (range 1 (inc length)))) (filenames (io/file (:directory ending) "moves"))))
    (is (= (count (posts calls)) (reduce + (map count (:jobs ending)))))
    (doseq [n (range 1 length)]
      (let [next (move-file ending n "next.edn")
            record (move-file ending (inc n) "record.edn")]
        (is (= (:action next) (:action record)))
        (is (= (:prior next) (get-in record [:beliefs :used])))
        (is (= (get-in (move-file ending n "record.edn") [:beliefs :after])
               (get-in record [:beliefs :before])))))
    moves))

(defn- page-of [ending & path]
  (let [file (apply io/file (:directory ending) path)]
    (when (.exists file) (slurp file))))

(defn- fuel-page-prefix [ending place]
  (let [comparison (edn/read-string (apply page-of ending (conj place "comparison.edn")))]
    (str (str/join "\n" (fuel-page/decision-lines comparison (:fuel ending) nil))
         "\nNo count yet comes from a mission really worked on. The allowance is provisional.\n\n")))

(deftest every-choice-leaves-its-pages
  ;; The pages are read from the choice of the same move, before a seat is
  ;; asked. The choice the click ends on has its own directory.
  (doseq [length [3 4]]
    (with-run :recorded-mismatch
      (fn [{:keys [options calls]}]
        (let [unasked (atom 0)
              ask jobs/fits!
              ending (with-redefs [jobs/fits! (fn [& args]
                                                (let [dir (first (.listFiles (io/file (:root options) "clicks")))]
                                                  (is (contains? (filenames (io/file dir "moves" "1")) "layer-2.txt"))
                                                  (reset! unasked (count (posts calls))))
                                                (apply ask args))]
                       (entry/click! (assoc options :length length)))
              choices (into [(:decision (move-file ending 1 "decision.edn"))]
                            (map #(:decision (move-file ending % "next.edn")) [1 2 3]))
              places [["moves" "1"] ["moves" "2"] ["moves" "3"] ["last-choice"]]]
          (is (zero? @unasked))
          (doseq [[choice place] (map vector choices places)]
            (is (= (str (fuel-page-prefix ending place) (steps/page (plan-page/steps choice)))
                   (apply page-of ending (conj place "layer-2.txt"))))
            (is (= (let [parts (hole-page/steps choice)] (when (seq parts) (steps/page parts)))
                   (apply page-of ending (conj place "layer-3.txt")))))
          (is (= [nil nil] (map #(page-of ending "moves" % "layer-3.txt") ["1" "2"])))
          (is (str/includes? (page-of ending "moves" "3" "layer-3.txt")
                             "The trial chose to do the work for “initial”."))
          (is (str/includes? (page-of ending "last-choice" "layer-3.txt") "The trial chose to stop."))))))
  (with-run :recorded-mismatch
    (fn [{:keys [options]}]
      (let [ending (entry/click! (assoc options :length 2))
            choice (:decision (move-file ending 2 "next.edn"))]
        (is (= [:length-reached [:attempt-fill "initial"]] ((juxt :kind :action) ending)))
        (doseq [[file make] [["layer-2.txt" plan-page/steps] ["layer-3.txt" hole-page/steps]]]
          (is (= (str "The click ended here. It did not make the move chosen below.\n\n"
                      (when (= "layer-2.txt" file) (fuel-page-prefix ending ["last-choice"]))
                      (steps/page (make choice)))
                 (page-of ending "last-choice" file))))))))

(deftest a-page-that-fails-says-so-and-stops-no-work
  (with-run :recorded-mismatch
    (fn [{:keys [options]}]
      (with-redefs [plan-page/steps (fn [_] (throw (ex-info "bad field" {})))]
        (let [ending (entry/click! (assoc options :length 4))]
          (is (= [:returned 3] ((juxt :kind :moves) ending)))
          (doseq [place [["moves" "1"] ["last-choice"]]]
            (is (str/includes? (apply page-of ending (conj place "layer-2.txt"))
                               "This page could not be made from the record.")))
          (is (str/includes? (page-of ending "last-choice" "layer-3.txt") "The trial chose to stop.")))))))

(deftest failed-fill-stops-with-moves-left
  ;; WholeClick.Example.failedRun and bounded. At the limit the ending
  ;; is length-reached even though the next choice is already a return.
  (doseq [length [3 4 5]]
    (with-run :recorded-mismatch
      (fn [{:keys [options calls]}]
        (let [ending (entry/click! (assoc options :length length))
              mission (get (saved options) "a")]
          (is (= [(if (= length 3) :length-reached :returned) 3 [:returned [["initial" [:not-better]]]]]
                 ((juxt :kind :moves :action) ending)))
          (is (= (when (> length 3) [["initial" [:not-better]]]) (:reasons ending)))
          (is (= {:valid? true :failures #{}} (read-edn ending "run-check.edn")))
          (is (= [[[:fit-row "initial"] {:typing 1/2 :fill 1/2} [:type-hole "initial" ["press" "press-v1"]]]
                  [[:type-hole "initial" ["press" "press-v1"]] {:typing 9/10 :fill 1/2} [:attempt-fill "initial"]]
                  [[:attempt-fill "initial"] {:typing 9/10 :fill 1/10} [:returned [["initial" [:not-better]]]]]]
                 (mapv (fn [[action _ after next]] [action after next]) (trace ending))))
          ;; P-A9-46: the worker was also offered an argument, and agreed.
          (is (= 6 (count (posts calls))))
          (is (= 4 (count (:trail mission))))
          (is (= 1/10 (get-in mission [:mission :rows 0 :belief])))
          (is (= :typed (get-in mission [:mission :rows 0 :hole :typing :kind])))
          (let [last-state (table/persisted (:after (move-file ending 3 "record.edn")))]
            (is (= mission (if (= length 3) (update last-state :trail conj [:length-reached 3 true true [] false])
                               (lifecycle/append-return last-state [["initial" [:not-better]]] true)))))
          (is (= #{"1" "2" "3"} (filenames (io/file (:directory ending) "moves")))))))))

(deftest not-done-and-negative-fit-repeat
  ;; WholeClickSplitMoves.Worker.reportOpens, 0ddd4f56ba: this hole still
  ;; owes two facts, so the report opens the split question. The fitter sees
  ;; no division, and nothing is left that beats stopping.
  (doseq [length [2 3 4 5]]
    (with-run :not-done
      (fn [{:keys [options calls]}]
        (let [result (entry/click! (assoc options :length length))
              moves (trace result)
              trail (get-in (saved options) ["a" :trail])
              hash (get-in (saved options) ["a" :mission :rows 0 :hole :place :reading :content-sha256])
              returned [:returned [["initial" [[:no-answer :split hash "writer" "No division."] :not-better]]]]]
          (is (= (if (= length 5) :returned :length-reached) (:kind result)))
          (is (= (min 4 length) (count moves)))
          (is (= (inc (min 4 length)) (count (posts calls))))
          (is (= [:attempt-fill "initial"] (get-in moves [1 3])))
          (is (= {:typing 9/10 :fill 1/2} (get-in moves [1 2])))
          (is (= (case length 2 [:fitted :typing :length-reached] 3 [:fitted :typing :not-done :length-reached]
                       4 [:fitted :typing :not-done :no-answer :length-reached]
                       5 [:fitted :typing :not-done :no-answer :returned])
                 (mapv first trail)))
          (when (> length 2)
            (is (= [:ask-split "initial"] (get-in moves [2 3])))
            (is (= {:typing 9/10 :fill 1/10} (get-in moves [2 2]))))
          (when (> length 3)
            (is (= returned (get-in moves [3 3]))))
          (is (:valid? (read-edn result "run-check.edn")))))))
  ;; This part checks the old repeat trace. The finite comparison closes
  ;; a stamped fit request after the remaining keys have been exhausted.
  (let [provisional entry/provisional]
    (with-redefs [entry/provisional (fn [] (dissoc (provisional) :fuel))]
      (doseq [length [2 3 5]]
        (with-click {:verdict :does-not :joint {:tension true :ground false :result false}}
          (fn [{:keys [options calls]}]
            (let [moves (length-check options calls length)]
              (is (= (* 2 length) (count (posts calls))))
              (is (every? #(= [:fit-row "initial"] (nth % 3)) moves))
              (is (every? #(= {:typing 1/2 :fill 1/2} (nth % 2)) moves))
              (is (= (concat [:fitted] (repeat (dec length) :rejected) [:length-reached]) (map first (get-in (saved options) ["a" :trail]))))
              (doseq [post (rest (take-nth 2 (posts calls)))]
                (is (str/includes? (get-in post [2 :prompt]) "Already answered for this row and text: press\n"))))))))))

(deftest worker-timeout-keeps-the-typing
  (with-run :timeout
    (fn [{:keys [options calls]}]
      (let [ending (entry/click! (dissoc options :length))]
        (is (= [:no-verdict :deadline true] ((juxt :kind :refusal :outside-lean) ending)))
        (is (= ["writer" "reader" "reader" "worker"] (mapv #(get-in % [2 :agent-id]) (posts calls))))
        (is (= "job-worker" (get-in (move-file ending 3 "seats.edn") [:record :work :job-id])))
        (is (= (table/persisted (:after (move-file ending 2 "record.edn"))) (get (saved options) "a")))
        (is (not (.exists (io/file (:directory ending) "moves/3/record.edn"))))))))

(declare says?)

(deftest unknown-delivery-keeps-the-commit-and-the-fill
  (with-run :unmetered
    (fn [{:keys [options commit]}]
      (let [ending (entry/click! (dissoc options :length))]
        (is (= :unmeasured (:kind ending)))
        (is (= (move-file ending 3 "occasions.edn")
               (:value (occasions/read-occasion (:root options) "a"))))
        (is (= [:unknown ["job-worker" "job-judge"]] (:mark ending)))
        (is (= commit (get-in (move-file ending 3 "record.edn") [:verdict 2 :artifact-revision])))
        (is (= ["main" "review/first"] (get-in (move-file ending 3 "seats.edn") [:record :work :branches])))
        (is (true? (get-in (move-file ending 3 "seats.edn") [:record :work :merged])))
        (says? ending "The work is on branches main, review/first. 0 files changed."
               "Already merged at the time of the check.")
        (is (lifecycle/delivered (get (saved options) "a")))
        (is (= 3 (count (get-in (saved options) ["a" :trail]))))
        (is (:valid? (read-edn ending "run-check.edn")))
        (is (not (.exists (io/file (:directory ending) "moves/3/next.edn"))))
        (says? ending "The work was saved." "The mission is delivered.")))))

(deftest interruption-and-resume-from-files
  (with-run :passing-witness
    (fn [{:keys [options calls reads]}]
      (let [options (dissoc options :length)]
        (with-redefs [jobs/fill! (fn [& _] (throw (Error. "interrupted")))]
          (is (thrown? Error (entry/click! options))))
        (let [dir (first (.listFiles (io/file (:root options) "clicks")))
              ending (read-edn {:directory dir} "ending.edn")]
          (is (= [:exception :fill "interrupted"] ((juxt :kind :step :message) ending)))
          (is (= :typed (get-in (saved options) ["a" :mission :rows 0 :hole :typing :kind]))))
        (let [resumed (entry/click! options)]
          (is (= [:delivered 1] ((juxt :kind :moves) resumed)))
          (is (= [:attempt-fill "initial"] (:action (move-file resumed 1 "record.edn"))))
          (is (= 2 (count @reads)))
          (is (= ["writer" "reader" "reader" "worker" "judge"] (mapv #(get-in % [2 :agent-id]) (posts calls)))))))))

(deftest changed-text-stops-the-second-fit
  (with-click {:verdict :does-not}
    (fn [{:keys [options calls source reads]}]
      (let [ask jobs/fits!]
        (with-redefs [jobs/fits! (fn [& args]
                                    (let [answer (apply ask args)]
                                      (spit source "Changed.")
                                      answer))]
          (let [ending (entry/click! (dissoc options :length))]
            (is (= :text-hash (:refusal ending)))
            (is (not (contains? ending :text-changed)))
            (is (= 2 (count (posts calls))))
            (is (= 1 (count @reads)))
            (is (= [:fitted] (mapv first (get-in (saved options) ["a" :trail]))))))))))

(deftest a-run-that-does-not-replay-is-refused
  ;; WholeClick.replay. The run handed to the check has lost its first choice.
  (with-run :passing-witness
    (fn [{:keys [options]}]
      (let [check whole/check
            seen (atom nil)]
        (with-redefs [whole/check (fn [input n result]
                                    (reset! seen (check input n result))
                                    (check input n (update-in result [:record :trace :moves 0] dissoc :comparison)))]
          (let [ending (entry/click! (dissoc options :length))]
            (is (:valid? @seen))
            (is (= [:refused :invalid-run-check :delivered 3]
                   ((juxt :kind :refusal :ended :moves) ending)))
            (is (contains? (:failures (read-edn ending "run-check.edn")) :comparison))))))))

(deftest limits-are-kept-and-used
  (with-run :passing-witness
    (fn [{:keys [options]}]
      (let [ending (entry/click! (assoc options :length 3 :low 1 :medium 31984))
            settings (read-edn ending "provisional.edn")]
        (is (= [3 1 31984] (mapv #(get-in settings [% :value]) [:length :low :medium])))
        (let [tokens (get-in (move-file ending 3 "seats.edn") [:record :step-cost :tokens])]
          (is (= :high (cost/cost-level tokens (get-in settings [:low :value])
                                              (get-in settings [:medium :value]))))
          (is (not (contains? (get-in (move-file ending 3 "record.edn") [:verdict 2]) :cost))))
        (is (= :delivered (:kind ending)))
        (is (= (table/persisted (:after (move-file ending 3 "record.edn"))) (get (saved options) "a")))
        (is (not (contains? (read-edn ending "ending.edn") :length-entry)))))))

(deftest second-save-compares-with-the-first
  (with-run :passing-witness
    (fn [{:keys [options]}]
      (let [write store/write!
            previous (atom [])]
        (with-redefs [store/write! (fn [dir old result]
                                     (swap! previous conj old)
                                     (write dir old result))]
          (let [ending (entry/click! (dissoc options :length))]
            (is (= :delivered (:kind ending)))
            (is (= (into [{:saved {} :patterns {}}]
                         (for [n [1 2] :let [move (move-file ending n "record.edn")]]
                           {:saved {"a" (table/persisted (:after move))} :patterns {"a" (:patterns move)}}))
                   (mapv #(select-keys % [:saved :patterns]) @previous)))))))))

(defn- ending-page [ending]
  (slurp (io/file (:directory ending) "ending.txt")))

(defn- says? [ending & parts]
  (let [page (ending-page ending)]
    (doseq [part parts] (is (str/includes? page part) page))))

(defn- resume-local-work
  "WholeClick.drive and WorkerReport.retryAtHalf. A counted failure
   prevents a fresh choice of a. Exercise the seat and disk boundary
   below selection, using the real saved input and the local plan."
  [{:keys [root paths library-root conditions] :as options}]
  (let [dir (#'entry/new-directory root)
        phase (volatile! :read-store)
        ties (volatile! {:plan-ties 0 :hole-ties 0})
        previous (store/read-store (saved-dir options))
        recovery (ledger/start! root (:saved previous))
        input (cond-> (-> (readings/read-input! paths (:saved previous))
                          (#'entry/with-view phase library-root)
                          (assoc :costs (:costs recovery) :previous-costs (:previous-costs recovery)
                                 :preferences (:preferences recovery)
                                 :previous-preferences (:previous-preferences recovery)
                                 :click-id (str (.getFileName dir))
                                 :patterns (:patterns previous) :saved-dir (saved-dir options)))
                conditions (assoc :conditions (memoize conditions)))
        choice (whole/decision-for-target input nil 1)
        issue (whole/start-issue input "a")]
    (is (= "a" (get-in choice [:row :id])))
    (is (= :work (:kind choice)))
    (#'entry/write-edn! dir "decision.edn" choice)
    (#'entry/write-edn! dir "costs-before.edn" (:costs input))
    (#'entry/write-edn! dir "preferences-before.edn" (:preferences input))
    (let [result (#'entry/work! dir phase input choice options (#'entry/settings options) ties issue)
          finished (merge {:directory (str dir) :mission "a"} result @ties)]
      (#'entry/write-edn! dir "ending.edn" finished)
      (#'entry/write-text! dir "ending.txt" (ending/read-page (str dir)))
      finished)))

(deftest a-click-without-a-move-says-so-and-is-saved-each-time
  ;; WholeClick.close at 82cecabe99. Every returning click adds an entry.
  (with-run :recorded-mismatch
    (fn [{:keys [options calls]}]
      (let [first-ending (entry/click! (assoc options :length 4))
            file (io/file (saved-dir options) "a.edn")
            trail #(get-in (saved options) ["a" :trail])
            first-trail (trail)
            reasons [["initial" [:not-better]]]
            asked (count (posts calls))]
        (is (= [:returned 3 "a"] ((juxt :kind :moves :mission) first-ending)))
        (is (= [:returned reasons true] (peek first-trail)))
        (doseq [n [1 2]]
          (let [bytes (vec (Files/readAllBytes (.toPath file)))
                ending (resume-local-work (dissoc options :length))]
            (is (= [:returned 0 "a"] ((juxt :kind :moves :mission) ending)))
            (is (not= bytes (vec (Files/readAllBytes (.toPath file)))))
            (is (= (into first-trail (repeat n [:returned reasons false])) (trail)))
            (is (= asked (count (posts calls))))
            (is (= "a.edn" (:saved ending)))
            (is (= {:status :written :file "a.edn"} (read-edn ending "return.edn")))
            (says? ending "Mission chosen: a" "already saved 3 results for this mission"
                   "The click returned the mission to you." "another attempt is judged not better than stopping")))))))

(deftest the-ending-page-tells-each-result-apart
  (with-click {:adequacy :inadequate}
    (fn [{:keys [options]}]
      (says? (entry/click! (assoc options :length 2)) "Pattern press was judged to fit." "The statement was judged inadequate"
             "planned length of 2 moves." "None of its holes changed.")))
  (with-click {:verdict :does-not :joint {:tension true :ground false :result false}}
    (fn [{:keys [options]}]
      (says? (entry/click! options) "Pattern press was judged not to fit.")))
  (with-click :no-fit
    (fn [{:keys [options]}]
      (says? (entry/click! options) "The fitter found no pattern that fits.")))
  (with-run :passing-witness
    (fn [{:keys [options commit]}]
      (let [ending (entry/click! (dissoc options :length))]
        (says? ending "is now the hole's statement." "to match the statement, and the hole is filled."
               (str "Commit judged: " commit) "The mission is delivered."
               "The work is on branches main, review/first. 0 files changed."
               "Already merged at the time of the check." "No hole in it needs more work.")
        (is (not (str/includes? (ending-page ending) "None of its holes changed"))))))
  (with-run :recorded-mismatch
    (fn [{:keys [options]}]
      (says? (entry/click! (assoc options :length 3))
             "not to match the statement, so the hole is still unfilled." "now 1/10.")))
  (with-run :not-done
    (fn [{:keys [options]}]
      (let [ending (entry/click! (assoc options :length 3))]
        (says? ending "worker reported that the work was not done. In the worker's words:\nNo source."
               "Belief that this work can be done: now 1/10.")
        (is (= 1 (count (re-seq #"No source\." (ending-page ending)))))
        (is (not (str/includes? (ending-page ending) "not with the mission")))
        (is (not (str/includes? (ending-page ending) "different action"))))))
  (with-run :unmetered
    (fn [{:keys [options commit]}]
      (says? (entry/click! (dissoc options :length)) "could not be measured" (str "Commit judged: " commit)
             "The work was saved."))))

(deftest a-result-that-was-not-saved-is-not-called-saved
  (with-click {}
    (fn [{:keys [options]}]
      (with-redefs [store/write! (fn [& _] {:refusal :stale-previous})]
        (let [ending (entry/click! options)]
          (says? ending "This result is not recorded as saved." "The click refused to go on: :stale-previous"
                 "Nothing was saved for this mission")))
      (with-redefs [jobs/fits! (fn [& _] (throw (Error. "interrupted")))]
        (is (thrown? Error (entry/click! options))))
      (let [dir (last (sort (.listFiles (io/file (:root options) "clicks"))))]
        (says? {:directory dir} "Mission chosen: a" "failed at the step :fit")))))

(deftest typing-uses-this-clicks-judge-and-no-fitter
  ;; heldFit matches the note with its original judge, even when the
  ;; statement is judged by someone else on the next click.
  (with-click {}
    (fn [{:keys [options calls]}]
      (let [first (entry/click! options)
            saved-fit (get (saved options) "a")
            second (entry/click! (assoc options :judge "a-new-seat"))
            move (when (= :length-reached (:kind second)) (move-file second 1 "record.edn"))
            trail (get-in (saved options) ["a" :trail])]
        (is (= :length-reached (:kind second)))
        (is (= (update (table/persisted (:after (move-file first 1 "record.edn"))) :trail conj (:length-entry first))
               saved-fit (table/persisted (:before move))))
        (is (= (whole/working (read-edn second "costs-before.edn") (read-edn second "preferences-before.edn") saved-fit) (:before move)))
        (is (= [:type-hole "initial" ["press" "press-v1"]] (:action move)))
        (is (= ["writer" "reader" "a-new-seat"] (mapv #(get-in % [2 :agent-id]) (posts calls))))
        (is (= "a-new-seat" (get-in move [:verdict 1 :judge])
               (get-in trail [2 1 :observation :evidence :judge])))
        (is (= "reader" (get-in trail [0 1 :judge])))
        (is (= (:trail saved-fit) (subvec trail 0 2)))
        (is (= example/statement (get-in move [:verdict 2])))
        (is (= :typed (get-in move [:after :mission :rows 0 :hole :typing :kind])))
        (is (and (= :length-reached (:kind second)) (:valid? (read-edn second "run-check.edn"))))))))

(deftest typing-uses-the-judge-from-the-job
  ;; Isolate the entry's source of the name after the reply reader has
  ;; checked the seat. The real reader rejects a mismatched job.
  (with-click {}
    (fn [{:keys [options]}]
      (entry/click! options)
      (with-redefs [jobs/adequacy! (fn [request & _]
                                     (let [exchange {:request request :agent-id "answering-seat"}]
                                       {:kind :adequacy-judgment :judge (:agent-id exchange)
                                        :adequacy :adequate :receipt example/receipt :omitted #{} :words judge-words
                                        :exchange exchange :record {:judge exchange}}))]
        (let [second (entry/click! (assoc options :judge "requested-seat"))
              move (move-file second 1 "record.edn")]
          (is (= "answering-seat" (get-in move [:verdict 1 :judge])
                 (get-in move [:after :trail 2 1 :observation :evidence :judge]))))))))

(deftest the-earlier-fitter-cannot-judge-the-statement
  (with-click {}
    (fn [{:keys [options calls]}]
      (entry/click! options)
      (let [file (io/file (saved-dir options) "a.edn")
            bytes (vec (Files/readAllBytes (.toPath file)))
            sent @calls
            second (entry/click! (assoc options :fitter "reader" :judge "writer"))]
        (is (= [:no-verdict :same-seat] ((juxt :kind :refusal) second)))
        (is (= :same-seat (:refusal (move-file second 1 "seats.edn"))))
        (is (= sent @calls))
        (is (= bytes (vec (Files/readAllBytes (.toPath file)))))
        (is (not (.exists (io/file (:directory second) "moves/1/write.edn"))))
        (says? second "The judge for this click was the fitter of the saved pattern."
               "No question was sent." "Nothing was saved for this mission")))))

(defn- working-after [records]
  (let [costs (table/carry-costs (table/initial-costs) (mapv :receipt records))]
    (whole/working costs (:after (last records)))))

(deftest inadequate-statement-leaves-the-next-choice-to-the-click
  (with-click {:adequacy :inadequate}
    (fn [{:keys [options views]}]
      (let [ending (entry/click! (assoc options :length 2))
            move (move-file ending 2 "record.edn")
            view (first @views)
            decision (whole/plan (working-after [(move-file ending 1 "record.edn") move])
                                 view (:patterns move))]
        (is (= :inadequate (get-in move [:verdict 4])))
        (is (= #{} (get-in move [:verdict 5])))
        (is (= decision (:decision (move-file ending 2 "next.edn"))))
        (is (= (:action decision) (:action ending)))
        (is (= 1/10 (get-in move [:beliefs :after :typing])))))))

(deftest tied-fits-name-both-patterns-in-order
  (with-click {:votes [:fits :fits]}
    (fn [{:keys [options]}]
      (let [ending (entry/click! options)
            choice (:decision (move-file ending 1 "next.edn"))]
        (is (= [[:type-hole "initial" ["press" "press-v1"]]
                [:type-hole "initial" ["other" "other-v1"]]] (:plan-ties choice)))
        (is (= [:type-hole "initial" ["press" "press-v1"]] (:action choice)))
        (is (= :length-reached (:kind ending)))
        (is (= [0 0] ((juxt :plan-ties :hole-ties) ending)
               ((juxt :plan-ties :hole-ties) (read-edn ending "ending.edn"))))
        (is (:valid? (read-edn ending "run-check.edn")))))))

(deftest the-first-choice-counts-on-resume
  (with-click {:votes [:fits :fits]}
    (fn [{:keys [options]}]
      (entry/click! options)
      (let [ending (entry/click! options)
            first-choice (:decision (read-edn ending "decision.edn"))]
        (is (= 2 (count (:plan-ties first-choice))))
        (is (= [1 0] ((juxt :plan-ties :hole-ties) ending)
               ((juxt :plan-ties :hole-ties) (read-edn ending "ending.edn"))))
        (says? ending "The plan choice was tied, taken in listed order: press, other.")))))

(deftest interruption-after-a-tied-choice-keeps-the-count
  (with-click {:votes [:fits :fits]}
    (fn [{:keys [options]}]
      (with-redefs [jobs/adequacy! (fn [& _] (throw (Error. "interrupted")))]
        (is (thrown? Error (entry/click! (assoc options :length 2)))))
      (let [dir (first (.listFiles (io/file (:root options) "clicks")))
            result (read-edn {:directory dir} "ending.edn")]
        (is (= [:exception 0 0] ((juxt :kind :plan-ties :hole-ties) result)))))))

(deftest tie-uses-the-listed-order
  (let [actions (mapv #(vector :type-hole "initial" [% "v1"]) ["z" "b" "a"])
        move {:action (first actions) :plan-ties actions :before fixture/fresh :after fixture/fitted}
        page (ending/page {:kind :length-reached :length 1 :action (first actions)}
                          fixture/fresh [{:record move :saved? true}])]
    (is (str/includes? page "The plan choice was tied, taken in listed order: z, b, a."))))

(deftest a-fit-that-denies-its-own-grounds-is-never-typed
  ;; LifecycleClick.Example.denied and deniedThen. Put the judgment on
  ;; disk before checking which actions and questions the next click gets.
  (doseq [[part question] [[:tension "is there a tension here"]
                           [:ground "do the grounds explain it"]
                           [:result "does THEN follow"]]]
    (let [joint (assoc {:tension true :ground true :result true} part false)
          words "The evidence stops here.\nThe last step is not established."
          reply (assoc joint :said :fits :words words)]
      (with-click {:joint joint :words words :none-on-repeat true}
        (fn [{:keys [options calls views]}]
          (let [ending (entry/click! options)
                move (move-file ending 1 "record.edn")
                state (:after move)
                note (get-in state [:trail 0 1])
                view (first @views)
                row (get-in state [:mission :rows 0])
                actions (lifecycle/actions view state)]
            (is (= :length-reached (:kind ending)))
            (is (:valid? (read-edn ending "run-check.edn")))
            (is (= [{:fit "job-writer" :judges ["job-reader-0"]}] (:jobs ending)))
            (is (= [[:fitted (assoc (lifecycle/note (get-in move [:verdict 1 0 0]) example/statement reply)
                                    :asked {:unjudged [["press" "press-v1"] ["other" "other-v1"]]
                                            :fault nil})
                     :does-not #{}]] (:trail state)))
            (is (= reply (:judgment note)))
            (is (= :untyped (get-in row [:hole :typing :kind])))
            (is (= {"a" (update state :trail conj [:length-reached 1 false false [] false])} (saved options)
                   (:saved (#'disk/read-in-second-jvm (saved-dir options)))))
            (is (= ["press-v1"] (lifecycle/refused "initial" (:text-hash view) state)))
            (is (empty? (lifecycle/fits-in-hand view state row)))
            (is (not-any? #(= (:pattern note) (get % 2)) actions))
            (is (= [:fit-row "initial"] (:action (move-file ending 1 "next.edn"))))
            (says? ending "Pattern press was judged not to fit."
                   (str "The judge's reason: " words)
                   (str "The judge said it fits, but answered no to: " question ". It counts as not fitting."))
                (let [next (entry/click! options)
                  record (get-in (read-edn next "decision.edn") [:run :record])]
              (is (= :no-mission (:kind next)))
              (is (= :stop-epoch (get-in record [:outcome :outcome])))
              (is (= [2/11] (mapv :chance (:alternatives record))))
              (is (= :no-benefit-stated (get-in record [:account 1 :status]))))
            (let [next (resume-local-work options)
                  prompt (get-in (last (posts calls)) [2 :prompt])]
              (is (= [:fit-row "initial"] (:action (read-edn next "decision.edn"))))
              (is (= ["writer" "reader" "writer"] (mapv #(get-in % [2 :agent-id]) (posts calls))))
              (is (str/includes? prompt "Already answered for this row and text: press\n"))
              (is (= #{"press-v1"} (get-in (move-file next 1 "seats.edn")
                                           [:record :fit :request :answered-hashes]))))))))))

(deftest page-keeps-the-words-and-reports-both-directions-of-disagreement
  (let [words "  \"象\" is the reason.\nA second line.  "
        note {:pattern ["press" "v1"]}
        judgment (assoc lifecycle/fit-yes :words words)
        entries [[:fitted (assoc note :judgment (assoc judgment :said :does-not)) :does-not nil]
                 [:fitted (assoc note :judgment (assoc judgment :said :could-not-say)) :could-not-say nil]
                 [:fitted (assoc note :judgment (assoc lifecycle/fit-yes :tension false :ground false :result false))
                  :does-not nil]
                 [:rejected [:fit-row "initial"] :invalid-fit-judge [:fit (assoc note :judgment judgment) :fits]]]
        record {:action [:fit-row "initial"] :before {:trail []} :after {:trail entries}}
        page (ending/page {:kind :length-reached :length 1 :action [:fit-row "initial"]}
                          nil [{:record record :saved? true}])]
    (is (str/includes? page (str "The judge's reason: " words "\nThe judge answered yes to all three questions, but said that it does not fit.")))
    (is (str/includes? page "The judge answered yes to all three questions, but could not say whether it fits."))
    (is (str/includes? page "The judge said it fits, but answered no to: is there a tension here; do the grounds explain it; does THEN follow. It counts as not fitting."))
    (is (str/includes? page (str "the judge of the fit was not named, or was the seat that proposed it.\nThe judge's reason: " words)))
    (is (= 3 (count (re-seq #"The judge's reason: " page))))))

(deftest a-denial-by-an-invalid-judge-counts-for-nothing-on-the-page
  ;; invalidFitJudge: the reply is kept, but it is no judgment of the pattern.
  (let [judgment (assoc lifecycle/fit-yes :ground false)
        entry [:rejected [:fit-row "initial"] :invalid-fit-judge
               [:fit {:pattern ["press" "v1"] :judgment judgment} :does-not]]
        page (ending/page {:kind :length-reached :length 1 :action [:fit-row "initial"]} nil
                          [{:record {:action [:fit-row "initial"] :before {:trail []} :after {:trail [entry]}}
                            :saved? true}])]
    (is (str/includes? page "answered no to: do the grounds explain it."))
    (is (not (str/includes? page "It counts as not fitting")))))

(deftest failed-second-judge-keeps-every-exchange-without-saving
  (with-click {:votes [:fits :failed]}
    (fn [{:keys [options calls]}]
      (let [ending (entry/click! options)
            answer (move-file ending 1 "seats.edn")]
        (is (= [:no-verdict :job-not-done] ((juxt :kind :refusal) ending)))
        (is (= 1 (:position answer)))
        (is (nil? (:answer answer)))
        (is (= [{:fit "job-writer" :judges ["job-reader-0" "job-reader-1"]}] (:jobs ending)))
        (is (= ["job-reader-0" "job-reader-1"] (mapv :job-id (get-in answer [:record :judges]))))
        (is (= 3 (count (posts calls))))
        (is (empty? (saved options)))))))

(deftest the-next-view-is-used-by-the-next-decision
  (with-click {}
    (fn [{:keys [options]}]
      (let [advance lifecycle/next
            decide replan/decide
            called (atom [])]
        (with-redefs [lifecycle/next (fn [view & args]
                                     (update (apply advance view args) :marker (fnil inc 0)))
                      replan/decide (fn [view before patterns horizon fuel & [readings]]
                                      (swap! called conj [view before])
                                      (decide view before patterns horizon fuel readings))]
          (let [ending (entry/click! (assoc options :length 2))
                next-view (:view (move-file ending 2 "decision.edn"))
                before (:before (move-file ending 2 "record.edn"))
                planned (filter (fn [pair] (= before (second pair))) @called)]
            (is (= 1 (:marker next-view)))
            (is (some (fn [pair] (= next-view (:view (#'entry/disk-decision {:view (first pair)}))))
                      planned))
            (is (:valid? (read-edn ending "run-check.edn")))))))))

(deftest every-refusal-and-unsure-fit-is-readable
  (let [reasons [:wrong-action :outside-library :no-usable-pattern :wrong-row
                 :invalid-fill :refused-before :invalid-reading :no-fit-in-hand :empty-fit
                 :invalid-fit-judge :invalid-omission]
        trail (into [[:fitted {:pattern ["press" "v1"] :judgment (assoc lifecycle/fit-yes :said :could-not-say)} :could-not-say nil]]
                    (map #(vector :rejected [:fit-row "initial"] % :nothing))
                    (conj reasons :future-reason))
        record {:action [:fit-row "initial"] :before {:trail []} :after {:trail trail}}
        page (ending/page {:kind :length-reached :length 1 :action [:fit-row "initial"]}
                          nil [{:record record :saved? true}])]
    (is (str/includes? page "could not say whether it fits"))
    (is (str/includes? page ":future-reason"))
    (is (= 12 (count (re-seq #"The click refused the answer" page))))
    (doseq [reason reasons] (is (not (str/includes? page (str reason)))))))

(deftest custom-library-supplies-the-view-and-the-fitter
  (let [read-library catalogue/read-library]
    (with-click {}
      (fn [{:keys [options calls]}]
        (let [root (io/file (:root options) "custom")
              _ (.mkdir root)
              _ (spit (io/file root "press.flexiarg")
                      "@flexiarg press\n+ IF: A press\n+ HOWEVER: Jobs clash\n+ BECAUSE: One at a time\n+ THEN: Slots\n")
              library (read-library root)
              key ((juxt :id :hash) (first (:patterns library)))
              reads (atom [])]
          (with-redefs [catalogue/read-library (fn [& [path]]
                                                 (swap! reads conj path)
                                                 (if path (read-library path) {:patterns []}))]
            (let [ending (entry/click! (assoc options :library-root (str root)))
                  move (when (= :length-reached (:kind ending)) (move-file ending 1 "record.edn"))]
              (is (= :length-reached (:kind ending)))
              (is (= [(str root)] @reads))
              (is (= [[key nil]] (get-in (read-edn ending "decision.edn") [:view :library :listings])))
              (is (= [:fitted key :fits] [(ffirst (get-in move [:after :trail]))
                                         (get-in move [:after :trail 0 1 :pattern])
                                         (get-in move [:after :trail 0 2])]))
              (is (str/includes? (get-in (first (posts calls)) [2 :prompt])
                                 (str "Pattern library: " root))))))))))

(deftest page-names-unmerged-work-and-its-closed-files
  (#'server/with-repo
   (fn [{:keys [repo]}]
     (let [primary (str repo "/futon2")
           file "src/futon2/aif/wm/example.clj"
           git #'server/git!]
       (.mkdir (io/file primary))
       (git primary "init" "-b" "main")
       (git primary "commit" "--allow-empty" "-m" "Base")
       (git primary "switch" "-c" "work")
       (.mkdirs (.getParentFile (io/file primary file)))
       (spit (io/file primary file) "New code.")
       (spit (io/file primary "notes") "Outside.")
       (git primary "add" "--" ".")
       (git primary "commit" "-m" "Work")
       (let [artifact {:repo primary :commit (git primary "rev-parse" "HEAD")}]
         (doseq [value [:passing-witness :unmetered]]
           (with-click {:fill {:artifact artifact :value value}}
             (fn [{:keys [options]}]
               (let [ending (entry/click! (dissoc options :length))
                     work (get-in (move-file ending 3 "seats.edn") [:record :work])]
                 (is (= {:branches ["work"] :changed ["notes" file] :merged false :closed-set [file]}
                        (select-keys work [:branches :changed :merged :closed-set])))
                 (says? ending "The work is on branch work. 2 files changed."
                        "Not merged at the time of the check."
                        (str "This work changes the War Machine's own code: " file "."))
                 (if (= :passing-witness value)
                   (do (is (= :delivered (:kind ending)))
                       (says? ending "The mission is delivered on branch work, not merged."
                              "No hole in it needs more work."))
                   (is (= :unmeasured (:kind ending)))))))))))))

(deftest page-distinguishes-no-branch-from-unknown
  (let [unknown {:unknown :git-timeout}
        page (fn [fields]
               (ending/page (merge {:kind :no-verdict :refusal :deadline :commit "abc"} fields)
                            nil []))]
    (is (str/includes? (page {:branches [] :changed ["f"] :merged false})
                       "The work is on no local branch. 1 file changed. Not merged"))
    (let [text (page {:branches unknown :changed unknown :merged unknown :closed-set unknown})]
      (doseq [phrase ["branches could not be determined"
                      "The number of files changed could not be determined."
                      "Whether it was merged could not be determined."
                      "Whether this work changes the War Machine's own code could not be determined."]]
        (is (str/includes? text phrase)))
      (is (not (str/includes? text "0 files changed"))))))

(deftest a-delivery-does-not-hide-that-its-merge-is-unknown
  (let [page (fn [merged]
               (ending/page {:kind :delivered} nil
                            [{:record {:action [:attempt-fill "initial"] :before {:trail []}
                                       :after {:trail []} :verdict [:fill "initial" {:value :passing-witness} [] nil]}
                              :artifact {:repo "r" :commit "abc" :branches ["work"] :changed ["f"]
                                         :merged merged}
                              :saved? true}]))
        unsure "Whether all its work is merged could not be determined."]
    (is (str/includes? (page {:unknown :no-main-branch}) (str "The mission is delivered. " unsure)))
    (is (str/includes? (page false) "The mission is delivered on branch work, not merged."))
    (is (not-any? #(str/includes? (page %) unsure) [true false]))))

;; NeedsExample.overlap, using the loopback fixture's own reading and
;; mission id. The row statements come from LifecycleHoleRows.Apparatus.
;; The Lean example has both rows at 1/2, where the click takes A1 first.
;; A9 at 3/5 is this test's own choice, so that the click takes A9 first.
(defn- overlap [input a9-belief]
  (let [reading ((:text input) "a")
        rows (mapv #(assoc-in % [:hole :place :reading] reading) @#'replies/apparatus-rows)]
    (-> fixture/fresh
        (assoc-in [:mission :rows] (assoc-in rows [2 :belief] a9-belief))
        (assoc-in [:mission :want-of] {"A1" #{0} "A5" #{2} "A9" #{0 1}}))))

(defn- with-overlap [a9-belief answers test-fn]
  (#'server/with-repo
   (fn [repo]
     (with-click {:fill (mapv #(assoc % :artifact (select-keys repo [:repo :commit])) answers)}
       (fn [{:keys [options input] :as click}]
         (seed! options "a" (overlap input a9-belief))
         (test-fn options click))))))

(deftest overlap-open-and-done-across-a-second-jvm
  ;; overlapOpen in one click, overlapDone in the next, from disk.
  (with-overlap 3/5 [{:value :passing-witness :assumed ["A1"]} {:value :passing-witness}]
    (fn [options {:keys [calls]}]
      (let [first-click (entry/click! (assoc options :length 1))
            {:keys [action verdict after]} (move-file first-click 1 "record.edn")
            page (ending-page first-click)
            first-prompts (mapv #(get-in % [2 :prompt]) (posts calls))
            disk (get-in (#'disk/read-in-second-jvm (saved-dir options)) [:saved "a"])
            second-click (entry/click! (assoc options :length 3))
            released (move-file second-click 1 "record.edn")
            last-page (ending-page second-click)]
        (is (= [:length-reached 1] ((juxt :kind :moves) first-click)))
        (is (:valid? (read-edn first-click "run-check.edn")))
        (is (= [:attempt-fill "A9"] action))
        (is (= [:fill @#'replies/a9-statement (nth verdict 2) 3/5 27/29 ["A1"] nil] (peek (:trail after))))
        (is (= :filled (get-in after [:mission :rows 2 :hole :typing :kind])))
        (is (= (update (table/persisted after) :trail conj [:length-reached 1 false true [] false]) disk (table/persisted (:before released))))
        (is (= #{} (lifecycle/finish disk)))
        (is (not (lifecycle/delivered disk)))
        (is (= 2 (count first-prompts)))
        (doseq [prompt first-prompts]
          (is (str/includes? prompt (str "A1: " @#'replies/a1-statement))))
        (is (str/includes? page "It is done, and not counted yet: it takes the hole \"A1\" for granted, and that hole is not settled."))
        (is (not (str/includes? page "now counts as done")))
        (is (= [:delivered 1] ((juxt :kind :moves) second-click)))
        (is (:valid? (read-edn second-click "run-check.edn")))
        (is (= [:attempt-fill "A1"] (:action released)))
        (is (= [] (get (peek (:trail (:after released))) 5)))
        (is (nil? (get (peek (:trail (:after released))) 6)))
        (is (= #{0 1} (lifecycle/finish (get (saved options) "a"))))
        (is (str/includes? last-page "The hole \"A9\", filled earlier, now counts as done."))
        (is (not (str/includes? last-page "not counted yet")))))))

(deftest a-failed-need-stops-the-click-before-the-row-that-waits-for-it
  ;; failedMenu at 0fd1e0d027: A1 at 1/10 loses to stopping, so A9 may not
  ;; assume it, and no worker is asked about A9.
  (with-overlap 1/2 [{:value :recorded-mismatch} {:value :passing-witness :assumed ["A1"]}]
    (fn [options {:keys [calls]}]
      (let [result (entry/click! (assoc options :length 3))
            {:keys [action after]} (move-file result 1 "record.edn")
            view (:view (read-edn result "decision.edn"))]
        (is (= [:returned 1] ((juxt :kind :moves) result)))
        (is (:valid? (read-edn result "run-check.edn")))
        (is (= [:attempt-fill "A1"] action))
        (is (= 1/10 (lifecycle/prior after action)))
        (is (= [] (lifecycle/assumed after (get-in after [:mission :rows 2]))))
        (is (= [action :stop] (lifecycle/actions view after)))
        (is (= (lifecycle/append-return (table/persisted after) (:reasons result) true) (get (saved options) "a")))
        ;; The work, its judge, and the argument offered after the mismatch.
        (is (= 3 (count (posts calls))))))))

(deftest wrong-assumptions-keep-the-judges-answer
  (with-overlap 3/5 [{:value :passing-witness :assumed ["A5"]}]
    (fn [options _]
      (let [result (entry/click! (assoc options :length 1))
            {:keys [before after verdict action]} (move-file result 1 "record.edn")
            page (ending-page result)]
        (is (= [:attempt-fill "A9"] action))
        (is (= ["A5"] (nth verdict 3)))
        (is (= [:rejected action :invalid-fill verdict] (peek (:trail after))))
        (is (= (:mission before) (:mission after)))
        (is (= 3/5 (get-in after [:mission :rows 2 :belief])))
        (is (= (update (table/persisted after) :trail conj [:length-reached 1 false false [] false]) (get (saved options) "a")))
        (is (str/includes? page "the judge's answer did not fit the work: The judge was to name \"A1\" and named \"A5\"."))))))

(deftest page-names-only-distinct-open-needs
  (let [row (first (get-in fixture/typed [:mission :rows]))
        a1 (assoc-in row [:hole :id] "A1")
        a5 (assoc-in row [:hole :id] "A5")
        a9 (assoc (assoc-in row [:hole :id] "A9") :needs ["A5" "A1" "A5"])
        before (assoc fixture/fresh :mission (assoc (:mission fixture/fresh)
                                                   :rows [a1 a5 a9] :want-of {"A1" #{0} "A5" #{1} "A9" #{2}}))
        action [:attempt-fill "A9"]
        verdict [:fill fixture/q (assoc fixture/evidence :hole-id "A9") ["A5" "A1" "A5"] nil]
        after (lifecycle/apply {} before action verdict)
        page (fn [state]
               (ending/page {:kind :returned :mission "a"} before
                            [{:record {:action action :before before :after state :verdict verdict}
                              :saved? true}]))]
    (is (str/includes? (page after) "takes the holes \"A5\", \"A1\" for granted"))
    (is (str/includes? (page (assoc-in after [:mission :stated] #{1})) "takes the hole \"A1\" for granted"))
    (is (not (str/includes? (page (assoc-in after [:mission :stated] #{2})) "not counted yet")))))

(deftest a-hole-settled-by-another-row-is-not-credited-with-its-own-work
  ;; settled holds when the goal is held, whoever supplied it.
  (let [row (first (get-in fixture/typed [:mission :rows]))
        named (fn [id needs] (assoc (assoc-in row [:hole :id] id) :needs needs))
        before (assoc fixture/fresh :mission (assoc (:mission fixture/fresh)
                                                   :rows [(named "A1" []) (named "A5" []) (named "A9" ["A1"])]
                                                   :want-of {"A1" #{0} "A5" #{2} "A9" #{2}}))
        fill (fn [saved id assumptions]
               (lifecycle/apply {} saved [:attempt-fill id]
                                [:fill fixture/q (assoc fixture/evidence :hole-id id) assumptions nil]))
        pending (fill before "A9" ["A1"])
        after (fill pending "A5" [])
        page (ending/page {:kind :returned :mission "a"} before
                          [{:record {:action [:attempt-fill "A5"] :before pending :after after}
                            :saved? true}])
        a9 (last (get-in after [:mission :rows]))]
    (is (not (lifecycle/settled? pending a9)))
    (is (lifecycle/settled? after a9))
    (is (not (contains? (:credited (fit/credit (:mission after))) a9)))
    (is (str/includes? page "The hole \"A9\", filled earlier, now counts as done."))
    (is (not (str/includes? page "earlier work")))))

;; OmissionExample.startTwo, 011bd50417. No live mission starts with two
;; facts. Change the fixture's initial goal only, keeping its own reading.
;; The alternative fit lets a later click ask about the same goal again.
(defn- with-two-facts [response test-fn]
  (let [proposal (assoc @#'replies/first-proposal
                        :square {:if #{} :however #{true} :because #{} :then #{true}}
                        :cite {true {:start-byte 0 :end-byte 14}}
                        :gives (or (:gives response) [2])
                        :statement "Show true.")
        alternative (assoc proposal :pattern-id "other" :statement "Demonstrate true."
                           :gives (or (:alternative-gives response) (:gives proposal)))]
    (with-click (merge {:votes [:fits :fits] :proposals [proposal alternative]} response)
      (fn [{:keys [options input] :as fixture}]
        (let [start (lifecycle/fresh {:id "a" :text ((:text input) "a") :benefits [:single "x"]} true)]
          (seed! options "a" (assoc-in start [:mission :want-of "initial"] #{true false}))
          (test-fn fixture))))))

(deftest narrow-typing-and-contradiction-survive-the-click
  ;; LifecycleClick.OmissionExample.narrowTyping at b000c54228.
  (doseq [[said numbers omitted] [[:adequate [] #{}]
                                  [:inadequate [1] #{false}]
                                  [:adequate [1] #{false}]]]
    (with-two-facts {:alternative-gives [1 2] :adequacy said :leaves-out numbers}
      (fn [{:keys [options calls views]}]
        (let [result (entry/click! options)
              prior (store/read-store (saved-dir options))
              before (get-in prior [:saved "a"])
              pattern (get-in prior [:patterns "a" 0])
              action [:type-hole "initial" (:pattern pattern)]
              verdict [:typing pattern "Show true." example/receipt said omitted judge-words]
              ;; Supply the older typing directly. C62 no longer offers it.
              state (lifecycle/apply (first @views) before action verdict)
              move {:before before :after state :action action :verdict verdict}
              _ (is (= :written (:status (store/write! (saved-dir options) prior
                                                        (#'disk/work state (get-in prior [:patterns "a"]))))))
              [tag crumb :as entry] (peek (:trail state))
              page (ending/page {:kind :length-reached :length 1 :mission "a" :action action}
                                before [{:record move :saved? true}])
              named "The judge named as left out: false."
              found "Left out by comparison, because the pattern does not give it: false."
              disagreement "The judge said adequate, but named what is left out. It counts as inadequate."
              comparison "The judge said adequate. It counts as inadequate, because the hole still owes what was found by comparison."
              disk (#'disk/read-in-second-jvm (saved-dir options))]
          (is (= :length-reached (:kind result)))
          (is (= [:type-hole "initial" ["other" "other-v1"]] (:action result)))
          (is (= 3 (count (posts calls))))
          (is (:valid? (read-edn result "run-check.edn")))
          (is (= [said omitted judge-words] (subvec (:verdict move) 4)))
          (is (= :typing tag))
          (is (= [omitted said #{false} #{true} judge-words] (subvec entry 2)))
          (is (= :inadequate (get-in crumb [:observation :verdict])))
          (is (= 1/10 (lifecycle/typing-belief state "initial")))
          (is (= :untyped (get-in state [:mission :rows 0 :hole :typing :kind])))
          (is (= (:mission (:before move)) (:mission state)))
          (is (false? (lifecycle/delivered state)))
          (is (= {"a" state} (:saved disk) (saved options)))
          (is (str/includes? page "The statement was judged inadequate, so the hole still has no accepted statement."))
          (is (= (count omitted) (count (filter #{named} (str/split-lines page)))))
          (is (= 1 (count (filter #{found} (str/split-lines page)))))
          (is (str/includes? page "It would give: true."))
          (is (= (and (= :adequate said) (boolean (seq omitted))) (str/includes? page disagreement)))
          (is (= (and (= :adequate said) (empty? omitted)) (str/includes? page comparison)))
          (is (not (str/includes? page "No longer asked for")))
          (let [next (entry/click! options)
                question (get-in (last (posts calls)) [2 :prompt])]
            (is (= [:type-hole "initial" ["other" "other-v1"]] (:action (move-file next 1 "record.edn"))))
            (is (str/includes? question "What this hole has to deliver:\n1. false\n2. true\n"))))))))

(deftest the-complete-note-supplies-the-statement-for-a-shared-key
  (with-two-facts {:gives [1 2] :votes [:fits]}
    (fn [{:keys [options calls views]}]
      (let [fit (entry/click! options)
            prior (store/read-store (saved-dir options))
            state (get-in prior [:saved "a"])
            full (get-in prior [:patterns "a" 0])
            narrow (assoc-in full [:square :then] #{true})
            note (lifecycle/note narrow "Only one fact." (get-in state [:trail 0 1 :judgment]))
            supplied (update state :trail #(into [[:fitted note :fits #{false}]] %))
            row (get-in state [:mission :rows 0])]
        (is (= [[note #{true}]] (lifecycle/in-hand-parts (first @views) supplied row)))
        (is (= (get-in state [:trail 0 1]) (lifecycle/full-note (first @views) supplied row (:pattern full))))
        (is (= :written (:status (store/write! (saved-dir options) prior
                                              (#'disk/work supplied [narrow full])))))
        (let [result (entry/click! options)
              move (move-file result 1 "record.edn")
              question (get-in (last (posts calls)) [2 :prompt])]
          (is (= [:type-hole "initial" (:pattern full)] (:action move)))
          (is (= "Show true." (get-in move [:verdict 2])))
          (is (str/includes? question "Show true."))
          (is (not (str/includes? question "Only one fact.")))
          (is (= :typed (get-in move [:after :mission :rows 0 :hole :typing :kind])))
          (is (:valid? (read-edn fit "run-check.edn")))
          (is (:valid? (read-edn result "run-check.edn"))))))))

(deftest delivery-requires-both-facts
  (#'server/with-repo
   (fn [repo]
     (with-two-facts {:gives [1 2] :fill {:artifact (select-keys repo [:repo :commit]) :value :passing-witness}}
       (fn [{:keys [options]}]
         (let [result (entry/click! (assoc options :length 3))
               move (move-file result 2 "record.edn")
               page (ending-page result)]
           (is (= :delivered (:kind result)))
           (is (= #{true false} (get-in move [:before :mission :want-of "initial"])
                  (get-in move [:after :mission :want-of "initial"])
                  (get-in move [:verdict 1 :square :then])
                  (lifecycle/finish (get (saved options) "a"))))
           (is (= [#{} :adequate #{} #{} judge-words] (subvec (peek (get-in move [:after :trail])) 2)))
           (is (not (str/includes? page "No longer asked for")))
           (is (not (str/includes? page "does not yet check")))
           (is (not (str/includes? page "earlier click")))
           (is (not (str/includes? page "It leaves out:")))))))))

(deftest an-earlier-click-cannot-narrow-the-goal
  (with-two-facts {:none-on-repeat true}
    (fn [{:keys [options]}]
      (let [first-click (entry/click! (assoc options :length 1))
            first-page (ending-page first-click)
            result (resume-local-work (assoc options :length 1))
            move (move-file result 1 "record.edn")
            page (ending-page result)]
        (is (= [:length-reached :length-reached] (mapv :kind [first-click result])))
        (is (= #{true false} (get-in move [:before :mission :want-of "initial"])
               (get-in move [:after :mission :want-of "initial"])))
        (is (= [:fit-row "initial"] (:action move)))
        (is (= [#{false} #{false}] (mapv fit-comparison (take 2 (get-in move [:after :trail])))))
        (is (= [:fitted :fitted :length-reached :none-fits] (mapv first (get-in move [:after :trail]))))
        (is (= 1/2 (lifecycle/typing-belief (:after move) "initial")))
        (is (:valid? (read-edn first-click "run-check.edn")))
        (is (:valid? (read-edn result "run-check.edn")))
        (is (false? (lifecycle/delivered (:after move))))
        (doseq [text [first-page page]]
          (is (not (str/includes? text "The statement was judged")))
          (is (not (str/includes? text "No longer asked for")))
          (is (not (str/includes? text "does not yet check")))
          (is (not (str/includes? text "A statement was accepted in an earlier click"))))))))

(deftest invalid-omission-retains-the-rendered-answer
  ;; The reader would refuse an out-of-range number. Give the click the
  ;; outside fact directly, as in LifecycleClick.invalidOmission.
  (with-two-facts {:gives [1 2]}
    (fn [{:keys [options views]}]
      (let [result (entry/click! (assoc options :length 2))
            {:keys [before action verdict] :as record} (move-file result 2 "record.edn")
            view (first @views)
            answer (assoc verdict 5 #{:outside})
            after (lifecycle/apply view before action answer)
            page (ending/page {:mission "a" :kind :length-reached :length 1 :action action} before
                              [{:record (assoc record :verdict answer :after after) :saved? true}])]
        (is (= (update before :trail conj [:rejected action :invalid-omission (lifecycle/describe answer)])
               after))
        (is (= 1/2 (lifecycle/typing-belief before "initial") (lifecycle/typing-belief after "initial")))
        (is (str/includes? page "the judge named something this hole does not have to deliver."))))))

(deftest typing-page-uses-the-same-fact-words-as-the-question
  (let [initial (assoc-in fixture/fitted [:mission :want-of "initial"] #{"a" :z :b})
        action [:type-hole "initial" (get-in fixture/v1 [1 :pattern])]
        view ((:view fixture/input) "a")
        page (fn [answer]
               (let [before (assoc-in initial [:trail 0 1 :then] (get-in answer [1 :square :then]))
                     after (lifecycle/apply view before action answer)]
                 (is (= :typing (first (peek (:trail after)))))
                 (ending/page {:kind :length-reached :length 1 :action action :mission "a"} before
                              [{:record {:action action :before before :after after :verdict answer} :saved? true}])))]
    (is (str/includes? (page (assoc fixture/v1 5 #{"a" :z :b}))
                       "The judge named as left out: the whole of this mission, as its file states it; :b; :z."))
    (is (str/includes? (page fixture/v1)
                       "Left out by comparison, because the pattern does not give it: :b; :z."))
    (is (not (str/includes? (page (assoc-in fixture/v1 [1 :square :then] #{"a" :z :b}))
                            "Left out by comparison")))))

(defn- pattern-file [id]
  (str "@flexiarg " id "\n  + IF: work\n  + HOWEVER: delay\n"
       "  + THEN: plan\n  + BECAUSE: clashes\n"))

(defn- writer-reply [hash]
  (reply "writer" (merge (select-keys example/pattern [:square :cite])
                         {:text-sha256 hash :pattern-id "press/new" :title "Plan the work"
                          :if "Work is needed." :however "Jobs clash."
                          :because "Only one press." :then "Use different slots."})))

(defn- with-writing [answer test-fn]
  (with-click {:writer-reply answer :missing-jobs (:missing-jobs (meta answer))}
    (fn [{:keys [options] :as fixture}]
      (let [root (io/file (:root options) "library")
            old (io/file root "press/old.flexiarg")]
        (io/make-parents old)
        (spit old (pattern-file "press/old"))
        (test-fn (assoc fixture :options (assoc options :library-root (str root) :length 4)
                        :target (io/file root "press/new.flexiarg")))))))

(deftest a-written-pattern-is-judged-before-typing
  (with-writing writer-reply
    (fn [{:keys [options calls reads target library]}]
      (let [decide whole/decide
            decisions (atom 0)
            fit jobs/fits!
            questions (atom [])
            other (io/file (:library-root options) "press/other.flexiarg")]
        (with-redefs [whole/decide (fn [input] (swap! decisions inc) (decide input))
                      jobs/fits! (fn [request & args]
                                   (swap! questions conj request)
                                   (apply fit request args))
                      jobs/write-pattern! (let [write jobs/write-pattern!]
                                            (fn [& args]
                                              (let [result (apply write args)]
                                                (spit other (pattern-file "press/other"))
                                                result)))]
          (let [ending (entry/click! options)
                state (get (saved options) "a")
                trail (:trail state)
                answer (move-file ending 2 "seats.edn")
                key ["press/new" (host/sha256 (Files/readAllBytes (.toPath target)))]
                question (second @questions)
                view (:view (move-file ending 3 "decision.edn"))]
            (is (= [:length-reached 4] ((juxt :kind :moves) ending)))
            (is (= [:none-fits :written :fitted :typing :length-reached] (mapv first trail)))
            (says? ending (str "A pattern was written for the hole \"initial\" in this click. The hole has an accepted "
                               "statement, but its work is still pending: no attempt was made."))
            (is (= [[key "writer"]] (get-in trail [1 1 :patterns])))
            (is (= key (get-in trail [2 1 :pattern])))
            (is (= "reader" (get-in trail [2 1 :judge])))
            (is (= [:fit-row "initial"] (:action (move-file ending 3 "decision.edn"))))
            (is (= [:type-hole "initial" key] (:action (move-file ending 4 "decision.edn"))))
            (is (= [[key "writer"]] (take 1 (get-in view [:library :listings]))))
            (is (= ["press/old" "press/new"] (mapv :id (get-in question [:catalogue :patterns]))))
            (is (= #{} (:answered-hashes question)))
            (is (= 2 (count @library)))
            (is (= 2 @decisions))
            (is (= 1 (count @reads)))
            (is (= ["writer" "writer" "writer" "reader" "reader"]
                   (mapv #(get-in % [2 :agent-id]) (posts calls))))
            (doseq [post (take 3 (posts calls))]
              (is (str/includes? (get-in post [2 :prompt]) (str "Pattern library: " (:library-root options)))))
            (is (= {:writer "job-1"} (get-in ending [:jobs 1])))
            (is (= 100 (get-in answer [:record :writer :cost :tokens])))
            (is (= 100 (get-in answer [:record :step-cost :tokens])))
            (is (str/includes? (slurp target) (str "@status proposed ("
                                                  (subs (.getName (io/file (:directory ending))) 0 10))))
            (is (= (slurp target) (get-in answer [:file :text])))
            (is (:valid? (read-edn ending "run-check.edn")))
            (is (= (saved options) (:saved (#'disk/read-in-second-jvm (saved-dir options)))))
            (says? ending "writer wrote pattern press/new" (str target) "Nobody has judged it yet.")
            (is (not (str/includes? (ending-page ending) "press/other")))))))))

(def ^:private decline-words "  The \"test\" is too narrow.\r\nÉpreuve.  ")

(deftest a-declined-write-is-saved-and-the-planner-returns
  (with-writing (fn [hash] (reply "writer" {:text-sha256 hash :not-written decline-words}))
    (fn [{:keys [options target calls input]}]
      (let [raw (-> fixture/only-a
                    (assoc :roster [(get-in input [:raw :roster 1])])
                    (assoc-in [:pub :sources] [(get-in input [:raw :pub :sources 0])]))
            read-field (fn [_ saved] (assoc input :raw raw :saved saved))
            result (with-redefs [readings/read-input! read-field] (entry/click! options))
            hash (get-in (read-edn result "decision.edn") [:view :text-hash])
            decline [:no-answer {:request :write :row "initial" :text-hash hash
                                 :who "writer" :words decline-words}]
            reasons [["initial" [[:no-answer :write hash "writer" decline-words]]]]
            record (move-file result 2 "record.edn")
            state (get (saved options) "a")
            page (ending-page result)
            brief (briefing/page (briefing/read-clicks [(:directory result)]))
            again (with-redefs [readings/read-input! read-field] (entry/click! options))]
        (is (= [:returned 2 [:returned reasons]] ((juxt :kind :moves :action) result)))
        (is (= [:no-answer {:who "writer" :words decline-words}] (:verdict record)))
        (is (= decline (peek (get-in record [:after :trail]))))
        (is (= (lifecycle/append-return (table/persisted (:after record)) reasons false) state))
        (is (= [:returned reasons false] (peek (:trail state))))
        (is (= :no-mission (:kind again)) (:reason again))
        (is (= state (get (saved options) "a")))
        (is (= 2 (count (posts calls))))
        (is (= 100 (get-in (move-file result 2 "seats.edn") [:record :step-cost :tokens])))
        (is (not (.exists target)))
        (is (:valid? (read-edn result "run-check.edn")))
        (is (= page (ending/read-page (:directory result))))
        (doseq [text [page brief (slurp (io/file (:directory result) "last-choice/layer-2.txt"))]]
          (is (str/includes? text (str "writer declined to write a pattern. In the seat's words: “" decline-words "”")))
          (is (not (str/includes? text "earlier text"))))
        (is (str/includes? brief "0 clicks got nowhere."))
        (when-let [dir (System/getProperty "decline.pages")]
          (spit (io/file dir "writer.txt") page))))))

(deftest live-library-is-never-a-writing-target
  (with-writing writer-reply
    (fn [{:keys [options target calls]}]
      (let [root (io/file (:library-root options))
            link (io/file (:root options) "link")
            sub (io/file root "sub")]
        (.mkdir sub)
        (Files/createSymbolicLink (.toPath link) (.toPath root) (make-array FileAttribute 0))
        (try
          (with-redefs [catalogue/default-library-root root]
            (let [first-click (entry/click! (assoc options :length 1))
                  before (saved options)]
              (is (= [:write-pattern "initial"] (:action first-click)))
              (doseq [path [nil (str root) (str sub) (str link)]]
                (let [ending (resume-local-work (assoc options :library-root path))]
                  (is (= [:not-built :write-pattern 0] ((juxt :kind :reason :moves) ending)))
                  (is (= before (saved options)))
                  (is (= #{"layer-2.txt" "layer-3.txt"}
                         (filenames (io/file (:directory ending) "last-choice"))))
                  (says? ending "A written pattern may not go into the live library yet.")))
              (is (= 1 (count (posts calls))))
              (is (not (.exists target)))))
          (finally (Files/delete (.toPath link))))))))

(deftest competing-pattern-files-are-never-replaced
  (doseq [same-path? [true false]]
    (with-writing writer-reply
      (fn [{:keys [options target]}]
        (let [write jobs/write-pattern!
              other (if same-path? target (io/file (:library-root options) "press/other.flexiarg"))
              competing (pattern-file "press/new")]
          (with-redefs [jobs/write-pattern! (fn [& args]
                                              (let [result (apply write args)]
                                                (spit other competing)
                                                result))]
            (let [ending (entry/click! options)
                  answer (move-file ending 2 "seats.edn")]
              (is (= [:refused (if same-path? :pattern-exists :pattern-not-readable) (str target)]
                     ((juxt :kind :refusal :pattern-file) ending)))
              (is (= competing (slurp other)))
              (is (= (if same-path? competing (get-in answer [:file :text])) (slurp target)))
              (is (= [:none-fits] (mapv first (get-in (saved options) ["a" :trail]))))
              (is (not (.exists (io/file (:directory ending) "moves/2/record.edn"))))
              (says? ending (str target)))))))))

(deftest writer-failures-keep-the-job-and-write-nothing
  (doseq [[reason change] [[:wrong-seat #(assoc % :agent-id "other")]
                           [:deadline #(assoc % :state "running")]
                           [:no-block #(assoc % :result "No answer.")]]]
    (with-writing #(change (writer-reply %))
      (fn [{:keys [options target calls]}]
        (let [ending (entry/click! (cond-> options (= reason :deadline) (assoc :deadline-ms 350)))
              answer (move-file ending 2 "seats.edn")
              exchange (get-in answer [:record :writer])]
          (is (= [:no-verdict reason] ((juxt :kind :refusal) ending)))
          (is (= "job-1" (:job-id exchange) (get-in ending [:jobs 1 :writer])))
          (is (= exchange (:exchange answer)))
          (is (not (contains? (:request exchange) :catalogue)))
          (is (string? (:reply exchange)))
          (is (= 2 (count (posts calls))))
          (is (not (.exists target))))))))

(deftest a-refused-step-never-publishes-the-file
  (with-writing writer-reply
    (fn [{:keys [options target]}]
      (let [complete whole/complete]
        (with-redefs [whole/complete (fn [choice answer length preferences fuel]
                                      (if (= :write-pattern (first (:action choice)))
                                        {:kind :outside-lean :reason :invalid-verdict}
                                        (complete choice answer length preferences fuel)))]
          (let [ending (entry/click! options)]
            (is (= :invalid-verdict (:refusal ending)))
            (is (not (.exists target)))
            (is (= [:none-fits] (mapv first (get-in (saved options) ["a" :trail]))))))))))

;; LifecycleClick.additions drops a pattern whose hash was already answered.
(deftest a-rejected-pattern-is-not-called-written
  (with-writing writer-reply
    (fn [{:keys [options target]}]
      (with-redefs [lifecycle/additions (constantly [])]
        (let [ending (entry/click! (assoc options :length 2))]
          (is (= :no-usable-pattern (get-in (saved options) ["a" :trail 1 2])))
          (is (not (.exists target)))
          (is (nil? (:pattern-file ending)))
          (says? ending "The click refused the answer because no usable pattern was supplied.")
          (is (not (str/includes? (ending-page ending) "wrote pattern"))))))))

(deftest a-failed-check-leaves-the-proposed-file-named
  (with-writing writer-reply
    (fn [{:keys [options target]}]
      (let [check replan/check]
        (with-redefs [replan/check (fn [view before patterns horizon fuel result & [readings]]
                                     (and (not= :write-pattern (get-in result [:move :action 0]))
                                          (check view before patterns horizon fuel result readings)))]
          (let [ending (entry/click! options)]
            (is (= [:refused :invalid-check (str target)]
                   ((juxt :kind :refusal :pattern-file) ending)))
            (is (= (get-in (move-file ending 2 "seats.edn") [:file :text]) (slurp target)))
            (is (= [:none-fits] (mapv first (get-in (saved options) ["a" :trail]))))
            (says? ending (str target) "Nobody has judged it yet." "not recorded as saved")))))))

(deftest a-numbered-claim-survives-fit-and-typing
  (with-click {:proposals [(assoc @#'replies/first-proposal :gives [1])]}
    (fn [{:keys [options calls]}]
      (let [ending (entry/click! (assoc options :length 2))
            {:keys [before after verdict]} (move-file ending 2 "record.edn")
            then (get-in verdict [1 :square :then])
            claim "The fitter says THEN gives: the whole of this mission, as its file states it"]
        (is (= #{2 "a"} then (get-in before [:trail 0 1 :then])
               (get-in after [:mission :want-of "initial"])))
        (is (= #{} (set/difference (get-in before [:mission :want-of "initial"])
                                   (lifecycle/finish before) then)))
        (is (= [:adequate #{} judge-words] (subvec verdict 4)))
        (is (= :typed (get-in after [:mission :rows 0 :hole :typing :kind])))
        (is (= [#{} :adequate #{} #{} judge-words] (subvec (peek (:trail after)) 2)))
        (is (= 9/10 (lifecycle/typing-belief after "initial")))
        (is (:valid? (read-edn ending "run-check.edn")))
        (doseq [post (rest (posts calls))]
          (is (str/includes? (get-in post [2 :prompt]) claim)))))))

(deftest an-empty-claim-leaves-the-mission-owed
  (with-click {:proposals [@#'replies/first-proposal] :none-on-repeat true}
    (fn [{:keys [options views]}]
      (let [ending (entry/click! (assoc options :length 2))
            fit (move-file ending 1 "record.edn")
            retry (move-file ending 2 "record.edn")
            before (:after fit)
            [pattern statement] (get-in fit [:verdict 1 0])
            then (get-in pattern [:square :then])
            action [:type-hole "initial" (:pattern pattern)]
            verdict [:typing pattern statement example/receipt :adequate #{} judge-words]
            ;; The comparison and its page still describe a supplied old typing.
            after (lifecycle/apply (first @views) before action verdict)
            page (ending/page {:kind :length-reached :length 1 :mission "a" :action action}
                              before [{:record {:action action :before before :after after :verdict verdict}
                                       :saved? true}])]
        (is (= [:fit-row "initial"] (:action fit) (:action retry)))
        (is (= :none-fits (first (:verdict retry))))
        (is (= 1/2 (lifecycle/typing-belief (:after retry) "initial")))
        (is (:valid? (read-edn ending "run-check.edn")))
        (is (= #{2} then))
        (is (= #{"a"} (get-in before [:trail 0 3])))
        (is (str/includes? (ending/entry-text (:before fit) after (first (:trail before)))
                           "It leaves out: the whole of this mission, as its file states it."))
        (is (= [#{} :adequate #{"a"} #{} judge-words] (subvec (peek (:trail after)) 2)))
        (is (= :inadequate (get-in after [:trail 1 1 :observation :verdict])))
        (is (= (:mission before) (:mission after)))
        (is (str/includes? page "Left out by comparison, because the pattern does not give it: the whole of this mission, as its file states it."))
        (is (= #{"a"} (set/difference (get-in before [:mission :want-of "initial"])
                                      (lifecycle/finish before) then)))))))

(deftest the-fit-list-excludes-held-facts
  ;; The same missing calculation as LifecycleClick.missing, over three
  ;; facts with one already stated. The existing Bool example has two.
  (let [proposal (-> @#'replies/first-proposal
                     (assoc-in [:square :then] #{"Seat's words"})
                     (assoc :gives [2]))]
    (with-click {:proposals [proposal]}
      (fn [{:keys [options input calls]}]
        (let [start (lifecycle/fresh {:id "a" :text ((:text input) "a") :benefits [:single "x"]} 0)
              state (-> start
                        (assoc-in [:mission :want-of "initial"] #{0 1 2})
                        (assoc-in [:mission :stated] #{1}))]
          (seed! options "a" state)
          (let [ending (entry/click! options)
                move (move-file ending 1 "record.edn")
                question (get-in (move-file ending 1 "seats.edn") [:record :fit :request])]
            (is (= [0 2] (:owed question)))
            (is (str/includes? (get-in (first (posts calls)) [2 :prompt])
                               "What this hole has to deliver:\n1. 0\n2. 2\n"))
            (is (= #{"Seat's words" 2} (get-in move [:after :trail 0 1 :then])))))))))

(deftest the-page-reads-the-recorded-sets-even-if-the-goal-differs
  (let [before fixture/fitted
        crumb (assoc-in (get-in fixture/typed [:trail 1 1]) [:observation :verdict] :inadequate)
        entry [:typing crumb #{:named} :inadequate #{:found} #{:given} judge-words]
        after (-> before (assoc-in [:mission :want-of "initial"] #{:different}) (update :trail conj entry))
        action [:type-hole "initial" (get-in fixture/v1 [1 :pattern])]
        page (ending/page {:kind :length-reached :length 1 :action action :mission "a"} before
                          [{:record {:action action :before before :after after :verdict fixture/v1} :saved? true}])]
    (is (str/includes? page (str "The judge named as left out: :named.\n"
                                 "Left out by comparison, because the pattern does not give it: :found.\n"
                                 "It would give: :given.")))
    (is (not (str/includes? page ":different")))))

;; WholeClickStartingFact.Conditions.list. The stand-in lister quotes the
;; three passages, with a list marker on the ticked line. Only the test
;; adds the name of the judge and the receipt to the reader's answer.
(def conditions-text "Name required. Proof required.\n- [x] Date recorded.")
(def open-conditions #{"Name required." "Proof required."})

(defn- judged-list [input]
  (let [reading ((:text input) "a")
        request (conditions/conditions-request "a" [:single "x"] {} conditions-text reading "lister")
        report {:text-sha256 (:content-sha256 reading)
                :conditions [{:words "Name required." :place {:start-byte 0 :end-byte 14}}
                             {:words "Proof required." :place {:start-byte 15 :end-byte 30}}
                             {:words "- [x] Date recorded." :place {:start-byte 31 :end-byte 51}}]}
        result (conditions/read-conditions request (reply "lister" report))]
    (is (= :conditions (:kind result)))
    (assoc (select-keys result [:text-hash :lister :conditions]) :judge "reviewer" :receipt "list receipt")))

(defn- with-conditions [numbers response test-fn]
  (let [proposal (assoc @#'replies/first-proposal :gives numbers
                        :square {:if #{} :however #{"Name required."} :because #{} :then #{"Name required."}}
                        :cite {"Name required." {:start-byte 0 :end-byte 14}})
        alternative (assoc proposal :pattern-id "other" :statement "Show both.")
        response (merge {:mission-text conditions-text :proposals [proposal alternative]} response)]
    (with-click response
      (fn [{:keys [input options] :as fixture}]
        (let [judged (judged-list input)]
          (test-fn (assoc fixture :judged judged :options (assoc options :conditions {"a" judged}))))))))

(deftest a-judged-list-starts-once-and-survives-delivery
  (#'server/with-repo
   (fn [repo]
     (with-conditions [1 2] {:fill {:artifact (select-keys repo [:repo :commit]) :value :passing-witness}}
       (fn [{:keys [options calls judged]}]
         (let [asked (atom [])
               supply (fn [id] (when (= [id] (swap! asked conj id)) judged))
               result (entry/click! (assoc options :length 3 :conditions supply))
               state (get (saved options) "a")
               first-move (move-file result 1 "record.edn")
               question (get-in (first (posts calls)) [2 :prompt])
               page (ending-page result)]
           (is (= ["a"] @asked))
           (is (= [:delivered 3] ((juxt :kind :moves) result)))
           (is (= result (read-edn result "ending.edn")))
           (is (= [:list-issue nil] (find result :list-issue)))
           (is (= {:valid? true :failures #{}} (read-edn result "run-check.edn")))
           (is (= [[:conditions judged]] (get-in first-move [:before :trail])))
           (is (= [[:conditions judged]] (subvec (:trail state) 0 1)))
           (is (= open-conditions (get-in first-move [:before :mission :want-of "initial"])
                  (lifecycle/finish state)))
           (is (= {"a" state} (:saved (#'disk/read-in-second-jvm (saved-dir options)))))
           (is (str/includes? question "What this hole has to deliver:\n1. \"Name required.\"\n2. \"Proof required.\"\n"))
           (is (not (str/includes? question "the whole of this mission")))
           (is (not (str/includes? question "Date recorded.")))
           (is (str/starts-with? page
                 (str "Mission chosen: a\n\nThis mission starts from a list of 3 conditions quoted "
                      "from its file by lister and judged by reviewer. 2 are still to be met."
                      " The file marks 1 as done; nobody has checked that.\n"
                      "1. Name required.\n2. Proof required.\n\n")))
           (is (not (str/includes? page "Earlier clicks")))
           (is (not (str/includes? page "Date recorded.")))))))))

(deftest the-saved-list-wins-over-a-different-list
  (with-conditions [1] {:votes [:fits :fits]}
    (fn [{:keys [options calls judged]}]
      (let [first-click (entry/click! (assoc options :length 1))
            state (get (saved options) "a")
            different (assoc-in judged [:conditions 1 :fact] "New fact")
            second-click (resume-local-work (assoc options :conditions {"a" different}))
            page (ending-page second-click)
            question (get-in (last (posts calls)) [2 :prompt])]
        (is (= [:conditions :fitted :fitted :length-reached] (mapv first (:trail state))))
        (is (= [#{"Name required."} #{"Name required."}] (mapv #(get-in % [1 :then]) (subvec (:trail state) 1 3))))
        (is (= 1/2 (lifecycle/typing-belief state "initial")))
        (is (:valid? (read-edn first-click "run-check.edn")))
        (is (false? (lifecycle/delivered state)))
        (is (str/includes? question "Still owed and left out: \"Proof required.\"."))
        (is (= :already-saved (:list-issue second-click)))
        ;; A partial fit opens the split
        ;; question. This agency has no answer to it, so nothing is saved.
        (is (= [:no-verdict [:ask-split "initial"]] ((juxt :kind :action) second-click)))
        (is (= state (table/persisted (:before (read-edn second-click "decision.edn"))) (get (saved options) "a")))
        (is (str/includes? question "1. \"Name required.\"\n2. \"Proof required.\""))
        (is (not (str/includes? question "New fact")))
        (is (str/includes? page "Earlier clicks had already saved 2 results for this mission."))
        (is (not (str/includes? page "list of conditions")))
        (is (not (str/includes? page "starts from a list")))))))

(deftest unusable-lists-name-the-reason-and-start-with-one-fact
  (doseq [[issue change words]
          [[:wrong-text #(assoc % :text-hash "old") "it was made for a different version of the file"]
           [:unnamed-lister #(assoc % :lister "") "the seat that listed the conditions was not named"]
           [:unnamed-judge #(assoc % :judge "") "the judge was not named"]
           [:same-seat #(assoc % :judge "lister") "the same seat listed and judged the conditions"]
           [:duplicate-fact #(assoc-in % [:conditions 2 :fact] "Name required.") "two conditions name the same fact"]
           [:no-open-condition #(-> % (assoc-in [:conditions 0 :ticked] true)
                                    (assoc-in [:conditions 1 :ticked] true)) "no condition is still open"]]]
    (with-conditions [1] {}
      (fn [{:keys [options judged]}]
        (let [result (entry/click! (assoc options :conditions {"a" (change judged)}))
              before (:before (move-file result 1 "record.edn"))]
          (is (= issue (:list-issue result) (:list-issue (read-edn result "ending.edn"))))
          (is (= {"initial" #{"a"}} (get-in before [:mission :want-of])))
          (is (= [] (:trail before)))
          (is (:valid? (read-edn result "run-check.edn")))
          (says? result (str "The list of conditions given for this mission was not used: " words
                             ". It starts as one thing to deliver, the whole of the mission.")))))))

(deftest a-malformed-list-stops-before-the-seats
  (with-conditions [1] {}
    (fn [{:keys [options calls judged]}]
      (let [result (entry/click! (assoc options :conditions {"a" (dissoc judged :receipt)}))]
        (is (= [:outside-lean :invalid-conditions] ((juxt :kind :reason) result)))
        (is (= [] @calls))
        (is (= {} (saved options)))))))

(deftest the-original-issue-is-checked-against-the-trace
  (with-conditions [1] {}
    (fn [{:keys [options]}]
      (let [check whole/check
            seen (atom [])]
        (with-redefs [whole/check
                      (fn [input n result]
                        (reset! seen [(find (get-in result [:record :trace]) :list-issue) (whole/start-issue input "a")])
                        (check input n (assoc-in result [:record :trace :list-issue] :already-saved)))]
          (let [result (entry/click! options)]
            (is (= [[:list-issue nil] nil] @seen))
            (is (= [:refused :invalid-run-check] ((juxt :kind :refusal) result)))
            (is (= {:valid? false :failures #{:trace :list-issue}} (read-edn result "run-check.edn")))))))))

(deftest a-list-alone-is-not-earlier-work
  (with-conditions [1] {}
    (fn [{:keys [options judged]}]
      (let [result (entry/click! (assoc options :length 0))
            before (:before (read-edn result "decision.edn"))
            ending {:kind :returned :moves 0 :mission "a"}
            page (ending/page ending before [])
            changed (assoc-in before [:trail 0 1 :conditions 0 :words] "One\r\nbrief\nline.")]
        (is (= {"a" (update before :trail conj [:length-reached 0 false false [] false])} (saved options)))
        (is (= [[:conditions judged]] (:trail before)))
        (says? result "This mission starts from a list" "This ending counts as one failed click of this mission.")
        (is (not (str/includes? page "Chosen again")))
        (is (not (str/includes? page "Earlier clicks")))
        (is (not (str/includes? page "starts from a list")))
        (is (str/includes? (ending/page (assoc ending :list-issue nil) changed []) "1. One brief line."))
        (doseq [words ["- [ ] One\n  brief line." "2. One\n   brief line." "* One brief line."]]
          (is (str/includes? (ending/page (assoc ending :list-issue nil)
                                          (assoc-in changed [:trail 0 1 :conditions 0 :words] words) [])
                             "\n1. One brief line.\n")))))))

(deftest a-missing-full-pattern-ends-before-any-question
  (with-click {}
    (fn [{:keys [options calls]}]
      (let [one (entry/click! options)
            file (io/file (saved-dir options) "a.edn")
            disk (#'disk/read-in-second-jvm (saved-dir options))
            supply (get-in disk [:patterns "a"])
            key ["press" "press-v1"]
            state (get-in disk [:saved "a"])]
        (is (= [:length-reached 1] ((juxt :kind :moves) one)))
        (is (= [(get-in (move-file one 1 "record.edn") [:verdict 1 0 0])] supply))
        (spit file (store/encode "a" state []))
        (let [bytes (vec (Files/readAllBytes (.toPath file)))
              asked @calls
              two (entry/click! options)]
          (is (= [:missing-pattern "initial" key 0] ((juxt :kind :row :key :moves) two)))
          (is (= {:valid? true :failures #{}} (read-edn two "run-check.edn")))
          (is (= asked @calls))
          (is (= bytes (vec (Files/readAllBytes (.toPath file)))))
          (is (= {"a" state} (saved options)))
          (says? two "The mission has an accepted fit whose full pattern was not kept"))
        ;; The right name with a different THEN is not the pattern judged.
        (spit file (store/encode "a" state [(assoc-in (first supply) [:square :then] #{:changed})]))
        (let [asked @calls
              three (entry/click! options)]
          (is (= [:missing-pattern "initial" key 0] ((juxt :kind :row :key :moves) three)))
          (is (= asked @calls))
          (is (= {"a" state} (saved options))))))))

(deftest a-written-and-fitted-pattern-is-typed-from-disk
  (with-writing writer-reply
    (fn [{:keys [options calls]}]
      (let [one (entry/click! (assoc options :length 3))
            disk (store/read-store (saved-dir options))
            patterns (get-in disk [:patterns "a"])
            two (entry/click! (assoc options :length 1))
            move (move-file two 1 "record.edn")]
        (is (= [:length-reached 3] ((juxt :kind :moves) one)))
        (is (= [(get-in (move-file one 2 "record.edn") [:verdict 1 0 :pattern])
                (get-in (move-file one 3 "record.edn") [:verdict 1 0 0])] patterns))
        (is (= [:type-hole "initial" (:pattern (first patterns))] (:action move)))
        (is (= :typed (get-in move [:after :mission :rows 0 :hole :typing :kind])))
        (is (= patterns (:patterns move)))
        (is (= ["writer" "writer" "writer" "reader" "reader"]
               (mapv #(get-in % [2 :agent-id]) (posts calls))))
        (is (:valid? (read-edn two "run-check.edn")))))))

(deftest return-without-a-move-creates-the-first-file
  ;; WholeClick.Example.operatorReturn, with the operator assigned by
  ;; the fixture at the handoff, before planning a fresh mission.
  (with-click {}
    (fn [{:keys [options calls]}]
      (let [start whole/row-to-start]
        (with-redefs [whole/row-to-start
                      (fn [& args]
                        (assoc-in (apply start args) [:before :mission :rows 0 :hole :resolver]
                                  {:kind :operator}))]
          (let [result (entry/click! options)
                reasons [["initial" [:operator]]]
                before (:before (read-edn result "decision.edn"))]
            (is (= [:returned 0 reasons "a.edn"] ((juxt :kind :moves :reasons :saved) result)))
            (is (= {"a" (lifecycle/append-return before reasons false)} (saved options)))
            (is (= {"a" []} (:patterns (store/read-store (saved-dir options)))))
            (is (:valid? (read-edn result "run-check.edn")))
            (is (= :stop-the-line (:class (read-edn result "close.edn"))))
            (is (empty? @calls))
            (says? result "The hole \"initial\": it needs you.")))))))

(deftest a-failed-run-check-never-saves-a-return
  (with-run :recorded-mismatch
    (fn [{:keys [options]}]
      (let [seen (atom nil)]
        (with-redefs [whole/check
                      (fn [input _ result]
                        (reset! seen [(get (saved options) "a") (get-in input [:patterns "a"] [])
                                      (get-in result [:record :trace])])
                        {:valid? false :failures #{:ending}})]
          (let [result (entry/click! (assoc options :length 4))
                [at-check supply trace] @seen]
            (is (= [:refused :invalid-run-check :returned] ((juxt :kind :refusal :ended) result)))
            (is (= [] supply))
            (is (= (get-in (store/read-store (saved-dir options)) [:patterns "a"]) (:patterns trace)))
            (is (= (table/persisted (:last trace)) at-check (get (saved options) "a")))
            (is (= [:fitted :typing :fill] (mapv first (:trail at-check))))
            (is (not (.exists (io/file (:directory result) "return.edn"))))))))))

(deftest the-run-limit-does-not-change-the-plan
  (with-click {:verdict :does-not}
    (fn [{:keys [options]}]
      (let [decisions (fn [root length]
                        (let [result (entry/click! (assoc options :root (str root) :length length))]
                          (is (:valid? (read-edn result "run-check.edn")))
                          (mapv (fn [n]
                                  (let [decision (:decision (move-file result n "decision.edn"))]
                                    (is (= 4 (get-in decision [:decision :horizon])))
                                    decision))
                                [1 2])))
            short (decisions (:root options) 2)]
        ;; Use the same source, pins and library, with a second empty store
        ;; and the same starting counts.
        (#'disk/with-directory
         (fn [root] (is (= short (decisions root 4)))))))))

(deftest the-hole-tie-is-counted-separately
  ;; SituatedMove, plan-move-test/ties-and-write. Two equally ready
  ;; typed rows, with the fixture's current mission reading.
  (with-run :passing-witness
    (fn [{:keys [options input]}]
      (let [row (assoc-in (get-in fixture/typed [:mission :rows 0])
                          [:hole :place :reading] ((:text input) "a"))
            other (assoc-in row [:hole :id] "other")
            state (-> fixture/typed
                      (assoc :trail [])
                      (assoc-in [:mission :rows] [row other])
                      (assoc-in [:mission :want-of "other"] #{:other}))]
        (seed! options "a" state)
        (let [result (entry/click! options)
              move (move-file result 1 "record.edn")]
          (is (= [0 1] ((juxt :plan-ties :hole-ties) result)
                 ((juxt :plan-ties :hole-ties) (read-edn result "ending.edn"))))
          (is (= [[:attempt-fill "initial"] [:attempt-fill "other"]] (:hole-ties move)))
          (is (= [] (:plan-ties move)))
          (is (:valid? (read-edn result "run-check.edn")))
          (says? result "The hole choice was tied, taken in listed order: do the work for the hole \"initial\", do the work for the hole \"other\"."))))))

(deftest the-supply-is-extended-from-the-pre-move-state
  (with-click {}
    (fn [{:keys [options]}]
      (let [extend whole/extend-patterns
            seen (atom [])]
        (with-redefs [whole/extend-patterns (fn [supply before view action verdict]
                                              (swap! seen conj [supply before view action verdict])
                                              (extend supply before view action verdict))]
          (let [result (entry/click! options)
                move (move-file result 1 "record.edn")
                choice (read-edn result "decision.edn")]
            (is (= [[] (:before move) (:view choice) (:action move) (:verdict move)]
                   (update (first @seen) 2 #(->> {:view %} (#'entry/disk-decision) :view))))
            (is (= (:patterns move) (get-in (store/read-store (saved-dir options)) [:patterns "a"])))
            (is (:valid? (read-edn result "run-check.edn")))))))))

(deftest a-fresh-mission-without-a-list-says-so-once
  (with-click {}
    (fn [{:keys [options]}]
      (let [words "No list of this mission's conditions was supplied"
            [one two] [(entry/click! options) (entry/click! options)]]
        (is (= [:no-list :no-list] (mapv :list-issue [one two])))
        (says? one words)
        (is (not (str/includes? (ending-page two) words)))
        (is (not-any? #(str/includes? (ending-page %) "A pattern was written for the hole") [one two]))))))

(deftest a-return-page-names-each-open-hole-and-cause
  (let [page (ending/page {:kind :returned :mission "a" :saved "a.edn"
                           :reasons [["A" [:operator [:waiting "X"]]]
                                     ["B" [:not-better]] ["C" [:nothing-to-ask]]]}
                          fixture/fresh [])]
    (is (str/includes? page "The hole \"A\": it needs you; it waits for the hole \"X\"."))
    (is (str/includes? page "The hole \"B\": another attempt is judged not better than stopping."))
    (is (str/includes? page "The hole \"C\": there is nothing to ask about it."))))

(deftest a-refused-return-write-keeps-the-checked-prefix
  (with-run :recorded-mismatch
    (fn [{:keys [options]}]
      (let [write store/write!]
        (with-redefs [store/write!
                      (fn [dir previous result]
                        (if (= :returned (first (peek (get-in result [:record :after :trail]))))
                          {:status :refused :refusal :stale :file "a.edn"
                           :unsaved (get-in result [:record :after])}
                          (write dir previous result)))]
          (let [result (entry/click! (assoc options :length 4))
                state (get (saved options) "a")]
            (is (= [:refused :returned :stale "a.edn"] ((juxt :kind :ended :refusal :file) result)))
            (is (= (table/persisted (:after (move-file result 3 "record.edn"))) state))
            (is (= (lifecycle/append-return state (:reasons result) true)
                   (:unsaved (read-edn result "return.edn"))))
            (says? result ":stale" "another attempt is judged not better than stopping"
                   "This return is not recorded as saved.")
            (is (:valid? (read-edn result "run-check.edn")))))))))

(deftest a-different-replayed-step-is-refused-before-saving
  (with-click {}
    (fn [{:keys [options]}]
      (let [step whole/complete
            calls (atom 0)]
        (with-redefs [whole/complete (fn [& args]
                                       (cond-> (apply step args)
                                         (= 2 (swap! calls inc)) (assoc-in [:trace :moves 0 :after :trail] [])))]
          (let [result (entry/click! options)]
            (is (= [:refused :invalid-check] ((juxt :kind :refusal) result)))
            (is (= {:valid? false :failures #{:step}} (move-file result 1 "check.edn")))
            (is (= {} (saved options)))))))))

(deftest not-done-is-a-saved-report-even-without-a-cost
  (with-run :not-done
    (fn [{:keys [options calls]}]
      (let [result (entry/click! (assoc options :length 5))
            move (move-file result 3 "record.edn")
            seats (move-file result 3 "seats.edn")
            state (get (saved options) "a")
            report {:row "initial" :statement (get-in move [:before :mission :rows 0 :hole :typing :statement])
                    :worker "worker" :reason "No source." :receipt "job-worker" :assumptions []}
            hash (get-in move [:before :mission :rows 0 :hole :place :reading :content-sha256])
            reasons [["initial" [[:no-answer :split hash "writer" "No division."] :not-better]]]]
        (is (= [:not-done report] (:verdict move)))
        (is (= [:not-done (assoc report :prior 1/2 :posterior 1/10
                                              :text-hash (get-in move [:before :mission :rows 0 :hole :place :reading :content-sha256]))] (get-in state [:trail 2])))
        (is (= [:returned reasons true] (peek (:trail state))))
        (is (= [:returned 4 reasons] ((juxt :kind :moves :reasons) result)))
        (is (= [:typed (:statement report)]
               ((juxt :kind :statement) (get-in state [:mission :rows 0 :hole :typing]))))
        (is (= 100 (get-in seats [:record :work :cost :tokens])))
        (is (= ["writer" "reader" "reader" "worker" "writer"] (mapv #(get-in % [2 :agent-id]) (posts calls))))
        (is (= (store/read-store (saved-dir options)) (#'disk/read-in-second-jvm (saved-dir options))))
        (is (:valid? (read-edn result "run-check.edn")))
        (says? result "worker reported that the work was not done" "No source." "now 1/10."
               "another attempt is judged not better than stopping")))))

(defn- with-retry [answers test-fn]
  ;; WorkerReport.retryAtHalf. Use the actual mission reading for the
  ;; fixture's typed row, starting with 9/10 instead of the default half.
  (#'server/with-repo
   (fn [repo]
     (with-click {:fill (mapv (fn [answer]
                                (assoc answer :artifact
                                       {:repo (:repo repo)
                                        :commit (if (:new-commit? answer) (:detached repo) (:commit repo))}))
                              answers)}
       (fn [{:keys [options input] :as click}]
         (let [state (-> fixture/typed
                         (assoc-in [:mission :rows 0 :belief] 9/10)
                         (assoc-in [:mission :rows 0 :hole :place :reading] ((:text input) "a")))]
           (seed! options "a" state)
           (test-fn click)))))))

(deftest the-next-worker-sees-the-reason-and-the-judge-does-not
  (doseq [separate? [false true]]
    (with-retry [{:value :not-done} {:value :passing-witness}]
      (fn [{:keys [options calls]}]
        (let [one (entry/click! (assoc options :length (if separate? 1 2)))
              two (if separate? (resume-local-work options) one)
              n (if separate? 1 2)
              entry (peek (:trail (:after (move-file one 1 "record.edn"))))
              record (:record (move-file two n "seats.edn"))
              [first-worker retry judge] (mapv #(get-in % [2 :prompt]) (posts calls))]
          (is (= [9/10 1/2] ((juxt :prior :posterior) (second entry))))
          (is (= [:attempt-fill "initial"] (:action (move-file two n "record.edn"))))
          (is (= [entry] (get-in record [:work :request :history])))
          (is (not (str/includes? first-worker "No source.")))
          (is (str/includes? retry "In that worker's words:\nNo source."))
          (is (not (str/includes? judge "No source.")))
          (is (not (contains? (get-in record [:judge :request]) :history)))
          (is (= :delivered (:kind two)))
          (is (:valid? (read-edn one "run-check.edn")))
          (is (:valid? (read-edn two "run-check.edn")))
          (says? two "This attempt follows a \"not done\". The worker was told the earlier reason:\nNo source."))))))

(deftest a-failed-fill-is-told-as-a-commit-and-note
  (with-retry [{:value :recorded-mismatch} {:value :passing-witness :new-commit? true}]
    (fn [{:keys [options calls]}]
      (let [result (entry/click! (assoc options :length 2))
            commit (get-in (move-file result 1 "record.edn") [:verdict 2 :artifact-revision])
            retry (get-in (nth (remove #(rebuttal? (get % 2)) (posts calls)) 2) [2 :prompt])]
        (is (= :delivered (:kind result)))
        (is (not= commit (get-in (move-file result 2 "record.edn") [:verdict 2 :artifact-revision])))
        (is (str/includes? retry (str "Commit " commit ". Judge's note: note.md")))
        (is (:valid? (read-edn result "run-check.edn")))
        (says? result "This attempt follows a failed attempt." (str "with commit " commit)
               "the judge's note note.md.")))))

(defn- check-repeated-attempt [options first-move result n reason words]
  (let [{:keys [before after action verdict] :as move} (move-file result n "record.edn")
        page (ending-page result)
        brief (briefing/page (briefing/read-clicks [(:directory result)]))]
    (is (= [:attempt-fill "initial"] action))
    (is (= (cond-> (table/persisted (:after first-move))
             (= 1 n) (update :trail conj [:length-reached 1 false true [] false]))
           (table/persisted before)))
    (is (= (:mission before) (:mission after)))
    (is (= 1/2 (get-in after [:mission :rows 0 :belief])))
    (is (= (conj (:trail before) [:rejected action reason verdict]) (:trail after)))
    (is (= (update (table/persisted after) :trail conj [:length-reached (:length result) false (= 2 n) [] false])
           (get (saved options) "a")))
    (is (= :written (:status (move-file result n "write.edn"))))
    (is (:valid? (read-edn result "run-check.edn")))
    (is (= action (:action (move-file result n "next.edn"))))
    (doseq [text [page brief]]
      (is (str/includes? text words))
      (is (not (str/includes? text (str reason)))))
    move))

(deftest a-repeated-job-cannot-lower-belief-twice
  (doseq [separate? [false true]]
    (with-retry [{:value :not-done} {:value :not-done}]
      (fn [{:keys [options calls]}]
        (let [one (entry/click! (assoc options :length (if separate? 1 2)))
              two (if separate? (resume-local-work options) one)
              first-move (move-file one 1 "record.edn")
              report (peek (get-in first-move [:after :trail]))
              move (when (is (= :length-reached (:kind two)))
                     (check-repeated-attempt options first-move two (if separate? 1 2)
                                             :reused-receipt
                                             "this worker's report had already been counted for this hole"))
              trail (get-in move [:after :trail])]
          (is (= [:not-done 9/10 1/2] [(first report) (get-in report [1 :prior]) (get-in report [1 :posterior])]))
          (is (= (:verdict first-move) (:verdict move)))
          (is (= "job-worker" (get-in move [:verdict 1 :receipt])))
          (is (= 1 (count (filter #(= :not-done (first %)) trail))))
          (is (= 2 (count (posts calls))))
          (when (is (= :length-reached (:kind one)))
            (is (:valid? (read-edn one "run-check.edn"))))
          (says? two "This attempt follows a \"not done\". The worker was told the earlier reason:\nNo source.")
          (when separate?
            (let [page (briefing/page (briefing/read-clicks [(:directory one) (:directory two)]))]
              (is (str/includes? page "this worker's report had already been counted for this hole"))
              (when-let [dir (System/getProperty "receipt.report")]
                (spit (io/file dir "page.txt") page)))))))))

(deftest a-refused-report-does-not-spend-the-receipt
  (with-retry [{:value :not-done} {:value :not-done}]
    (fn [{:keys [options]}]
      (let [reader seats/not-done-verdict
            first-result (with-redefs [seats/not-done-verdict
                                       (fn [work] (assoc-in (reader work) [1 :assumptions] ["unexpected"]))]
                           (entry/click! options))
            first-move (move-file first-result 1 "record.edn")
            second-result (resume-local-work options)
            second-move (when (is (= :length-reached (:kind second-result)))
                          (move-file second-result 1 "record.edn"))
            report (peek (get-in second-move [:after :trail]))]
        (is (= [:rejected [:attempt-fill "initial"] :invalid-fill (:verdict first-move)]
               (peek (get-in first-move [:after :trail]))))
        (is (= (get-in first-move [:verdict 1 :receipt]) (get-in second-move [:verdict 1 :receipt])))
        (is (= [:not-done 9/10 1/2] [(first report) (get-in report [1 :prior]) (get-in report [1 :posterior])]))
        (is (= (update (table/persisted (:after first-move)) :trail conj [:length-reached 1 false false [] false]) (table/persisted (:before second-move))))
        (is (= (update (table/persisted (:after second-move)) :trail conj [:length-reached 1 false true [] true]) (get (saved options) "a")))
        (is (:valid? (read-edn first-result "run-check.edn")))
        (when second-move
          (is (:valid? (read-edn second-result "run-check.edn"))))))))

(deftest a-receipt-belongs-to-the-worker
  (with-retry [{:value :not-done} {:value :not-done}]
    (fn [{:keys [options]}]
      ;; Supply the first report from another worker with the same receipt.
      (let [reader seats/not-done-verdict
            one (with-redefs [seats/not-done-verdict (fn [work] (assoc-in (reader work) [1 :worker] "other"))]
                  (entry/click! options))
            two (resume-local-work options)
            reports (filterv #(= :not-done (first %)) (:trail (get (saved options) "a")))]
        (is (= [:not-done :not-done] (mapv first reports)))
        (is (= ["other" "worker"] (mapv #(get-in % [1 :worker]) reports)))
        (is (= ["job-worker" "job-worker"] (mapv #(get-in % [1 :receipt]) reports)))
        (is (= [1/2 1/10] (mapv #(get-in % [1 :posterior]) reports)))
        (is (:valid? (read-edn one "run-check.edn")))
        (is (:valid? (read-edn two "run-check.edn")))))))

(deftest a-commit-repeated-on-one-statement-is-refused
  (with-retry [{:value :recorded-mismatch} {:value :passing-witness}]
    (fn [{:keys [options]}]
      (let [result (entry/click! (assoc options :length 2))
            first-move (move-file result 1 "record.edn")
            move (when (is (= :length-reached (:kind result)))
                   (check-repeated-attempt options first-move result 2 :reused-revision
                                           "this commit had already been counted for this hole"))]
        (is (= (get-in first-move [:verdict 1]) (get-in move [:verdict 1])))
        (is (= (get-in first-move [:verdict 2 :artifact-revision])
               (get-in move [:verdict 2 :artifact-revision])))
        (is (= :passing-witness (get-in move [:verdict 2 :value])))))))

(deftest a-commit-is-still-counted-after-the-operators-yes
  (with-run :recorded-mismatch
    (fn [{:keys [options]}]
      (let [one (entry/click! (assoc options :length 4))
            dir (saved-dir options)
            prior (store/read-store dir)
            state (get-in prior [:saved "a"])
            answered (lifecycle/answer state (dec (count (:trail state))) "Ready" "operator-note" true)]
        (is (= :returned (:kind one)))
        (is (= 1/10 (get-in state [:mission :rows 0 :belief])))
        (is (= 1/2 (get-in answered [:mission :rows 0 :belief])))
        (is (= :written (:status (store/write! dir prior (#'disk/work answered (get-in prior [:patterns "a"]))))))
        (let [two (resume-local-work options)
              move (move-file two 1 "record.edn")]
          (is (= :length-reached (:kind two)))
          (is (= answered (table/persisted (:before move))))
          (is (= [:rejected [:attempt-fill "initial"] :reused-revision (:verdict move)]
                 (peek (get-in move [:after :trail]))))
          (is (= (:mission answered) (get-in move [:after :mission])))
          (is (= (update (table/persisted (:after move)) :trail conj [:length-reached 1 false false [] false]) (get (saved options) "a")))
          (is (:valid? (read-edn one "run-check.edn")))
          (is (:valid? (read-edn two "run-check.edn"))))))))

(deftest a-job-repeated-within-one-click-and-an-interrupted-page-names-the-attempt
  (with-retry [{:value :not-done} {:value :not-done}]
    (fn [{:keys [options]}]
      (let [result (entry/click! (assoc options :length 2))
            state (get (saved options) "a")
            passed-on "Move 2: do the work for the hole \"initial\".\nThis attempt follows a \"not done\"."]
        (is (= [:length-reached 2] ((juxt :kind :moves) result)))
        (is (= :reused-receipt (get (peek (pop (:trail state))) 2)))
        (is (= 1/2 (get-in state [:mission :rows 0 :belief])))
        (is (= 1 (count (filter #(= :not-done (first %)) (:trail state)))))
        (says? result passed-on)
        ;; An exception's ending names no action. The move's own file does.
        (spit (io/file (:directory result) "ending.edn")
              (pr-str {:kind :exception :step :complete :directory (:directory result)
                       :class "java.lang.RuntimeException" :message "stopped"}))
        (is (str/includes? (ending/read-page (:directory result)) passed-on))))))

(deftest assumptions-come-from-the-sent-question-even-when-the-state-would-differ
  (doseq [changed? [false true]]
    (with-overlap 3/5 [{:value :not-done}]
      (fn [options _]
        (let [reader seats/not-done-verdict
              result (with-redefs [seats/not-done-verdict
                                   (fn [work]
                                     (cond-> (reader work)
                                       changed? (assoc-in [1 :assumptions] ["A5"])))]
                       (entry/click! options))
              move (move-file result 1 "record.edn")
              asked (get-in (move-file result 1 "seats.edn") [:record :work :request :assumed])
              verdict (:verdict move)
              entry (peek (:trail (:after move)))]
          (is (= ["A1"] (mapv :id asked)))
          (is (= (if changed? ["A5"] ["A1"]) (get-in verdict [1 :assumptions])))
          (is (= :length-reached (:kind result)))
          (is (:valid? (read-edn result "run-check.edn")))
          (if changed?
            (do (is (= [:rejected [:attempt-fill "A9"] :invalid-fill verdict] entry))
                (is (= (:mission (:before move)) (:mission (:after move))))
                (says? result "The click refused the worker's report" "No source." "now 3/5."))
            (is (= [:not-done (assoc (second verdict) :prior 3/5 :posterior 1/7
                                                   :text-hash (get-in move [:before :mission :rows 2 :hole :place :reading :content-sha256]))] entry))))))))

(deftest a-new-accepted-statement-cuts-off-earlier-reasons
  (with-click {}
    (fn [{:keys [input]}]
      (let [state (-> fixture/typed
                      (assoc-in [:mission :rows 0 :hole :place :reading] ((:text input) "a")))
            row (get-in state [:mission :rows 0])
            old [:not-done {:row "initial" :statement (get-in row [:hole :typing :statement])
                            :worker "old" :reason "Old reason." :receipt "old-job"
                            :assumptions [] :prior 9/10 :posterior 1/2
                            :text-hash (get-in row [:hole :place :reading :content-sha256])}]
            fresh (update state :trail #(into [old] %))
            question (seats/work-request "a" [:single "x"] {} example/text ((:text input) "a")
                                         fresh "initial" "worker")]
        (is (= :work (:kind question)))
        (is (= [] (:history question)))
        (is (not (str/includes? (:prompt question) "Old reason.")))))))

(defn- with-new-text
  "Change only the fixture file between clicks. Refresh the field pins and
   let the second loopback server answer for the new hash."
  [{:keys [source input options]} response test-fn]
  (let [old ((:text input) "a")
        text (str (slurp source) "\n")
        _ (spit source text)
        hash (host/sha256 (.getBytes ^String text "UTF-8"))
        pin (assoc (:source old) :sha256 hash)
        raw (-> (:raw input)
                (assoc-in [:pub :sources 0 1] pin)
                (assoc-in [:roster 1 :pin] pin))
        data {:inputs raw :titles (:titles input)}
        typing (fit-handler hash response)
        handler (cond
                  (:writer-reply response) (writing-handler hash (:writer-reply response))
                  (:fill response) (work-handler typing (or (:echo response) hash) (:fill response))
                  :else typing)]
    (#'server/with-agency (server/measured-click-jobs handler #{})
      (fn [base calls]
        (with-redefs [readings/read-input! (fn [_ saved] (readings/click-input data saved))]
          (test-fn (assoc options :base base) calls old hash))))))

(defn- changed-row [reading id kind]
  {:row id :kind kind :hash (:content-sha256 reading)})

(deftest a-refused-statement-can-be-fitted-again-on-new-text
  ;; Changed.secondClick. Here the first refusal was of the statement,
  ;; so the old typing belief is 1/10. On the new text it is 1/2 again
  ;; (LifecycleClick.typingBelief, c0a6b30a25). Each new judgment uses its own 1/2 prior.
  (#'server/with-repo
    (fn [repo]
      (with-click {:adequacy :inadequate}
        (fn [{:keys [options] :as fixture}]
          (let [first-click (entry/click! (assoc options :length 2))
                prior (get (saved options) "a")]
            (is (= :length-reached (:kind first-click)))
            (is (= 1/10 (lifecycle/typing-belief prior "initial")))
            (is (= :untyped (get-in prior [:mission :rows 0 :hole :typing :kind])))
            (is (:valid? (read-edn first-click "run-check.edn")))
            ;; The bare ending lowered the chance of selection. The
            ;; operator's yes clears that reading before the text changes.
            (let [dir (saved-dir options)
                  disk (store/read-store dir)
                  answered (lifecycle/answer prior 2 "The new reading is ready." "new-reading" true)]
              (is (= 2/3 (:chance (feasibility/from-save answered))))
              (is (= :written (:status (store/write! dir disk (#'disk/work answered (get-in disk [:patterns "a"])))))))
            (with-new-text fixture {:fill {:artifact (select-keys repo [:repo :commit]) :value :passing-witness}}
              (fn [opts calls old hash]
                (let [result (entry/click! (dissoc opts :length))
                      moves (mapv #(move-file result % "record.edn") [1 2 3])
                      before (:before (first moves))
                      current (get-in before [:mission :rows 0 :hole :place :reading])
                      q (get-in (move-file result 1 "seats.edn") [:record :fit :request])]
                  (let [journal (:log (move-file result 1 "occasions.edn"))
                        openings (occasion-record/openings journal)
                        changed (filterv #(= [:superseded "The row's text changed."]
                                              (get-in % [1 :disposition])) journal)]
                    (is (seq changed))
                    (is (some #(= [:text hash] (get-in % [:need :version])) openings)))
                  (is (= [:delivered 3] ((juxt :kind :moves) result)))
                  (is (= {:now hash :rows [(changed-row old "initial" :untyped)]}
                         (:text-changed result) (:text-changed (read-edn result "ending.edn"))))
                  (is (= hash (:content-sha256 current)))
                  (is (= current (:reading q)))
                  (is (= #{} (:answered-hashes q)))
                  (is (= [:fit-row "initial"] (:action (first moves))))
                  (is (= [:type-hole "initial" ["press" "press-v1"]] (:action (second moves))))
                  (is (= [:attempt-fill "initial"] (:action (last moves))))
                  (is (= [1/2 1/2 9/10 9/10]
                         (mapv #(lifecycle/typing-belief % "initial") (into [before] (map :after moves)))))
                  (is (= [1/2 1/2 1/2 9/10]
                         (mapv #(lifecycle/prior % [:attempt-fill "initial"]) (into [before] (map :after moves)))))
                  (is (= [:fitted :typing :length-reached :operator-answer :fitted :typing :fill] (mapv first (get-in (saved opts) ["a" :trail]))))
                  (is (= 5 (count (posts calls))))
                  (is (:valid? (read-edn result "run-check.edn")))
                  (says? result "The mission's file has changed" "The hole \"initial\" is read again"
                         "Patterns judged on the old text are not used for it."))))))))))

(deftest a-typed-row-keeps-its-statement-and-reading-after-a-new-text
  ;; Changed.keepStatement. The old statement is the one the work must meet.
  (#'server/with-repo
    (fn [repo]
      (with-click {}
        (fn [{:keys [options] :as fixture}]
          (let [first-click (entry/click! (assoc options :length 2))
                row (get-in (saved options) ["a" :mission :rows 0])]
            (is (:valid? (read-edn first-click "run-check.edn")))
            (with-new-text fixture {:fill {:artifact (select-keys repo [:repo :commit]) :value :passing-witness}}
              (fn [opts calls old hash]
                (let [result (entry/click! opts)
                      seats (move-file result 1 "seats.edn")
                      actual (get-in (saved opts) ["a" :mission :rows 0])
                      expected (-> row (assoc :belief 9/10) (assoc-in [:hole :typing :kind] :filled))]
                  (is (= [:delivered 1] ((juxt :kind :moves) result)))
                  (is (= {:now hash :rows [(changed-row old "initial" :typed)]} (:text-changed result)))
                  (is (= expected actual))
                  (is (= ["worker" "judge"] (mapv #(get-in % [2 :agent-id]) (posts calls))))
                  (doseq [role [:work :judge]]
                    (let [q (get-in seats [:record role :request])]
                      (is (= old (:statement-reading q)))
                      (is (= hash (get-in q [:reading :content-sha256])))
                      (is (str/includes? (:prompt q) (str "SHA-256 " (:content-sha256 old)
                                                         ". The file has changed since.")))))
                  (is (:valid? (read-edn result "run-check.edn")))
                  (says? result "The hole \"initial\" keeps its accepted statement.")
                  (is (not (str/includes? (ending-page result) hash))))))))))))

(deftest old-hash-echo-is-refused-after-a-change
  (with-click {}
    (fn [{:keys [options input] :as fixture}]
      (entry/click! (assoc options :length 2))
      (let [old (:content-sha256 ((:text input) "a"))
            file (io/file (saved-dir options) "a.edn")
            bytes (vec (Files/readAllBytes (.toPath file)))]
        (with-new-text fixture {:echo old :fill {:value :not-done}}
          (fn [opts calls _ hash]
            (let [result (entry/click! opts)]
              (is (= [:no-verdict :text-hash] ((juxt :kind :refusal) result)))
              (is (= hash (get-in result [:text-changed :now])))
              (is (= 1 (count (posts calls))))
              (is (= bytes (vec (Files/readAllBytes (.toPath file)))))
              (is (= :text-hash (:refusal (move-file result 1 "seats.edn")))))))))))

(deftest a-retry-on-changed-text-keeps-the-reason-and-the-old-statement
  (with-click {}
    (fn [{:keys [options input] :as fixture}]
      (let [old ((:text input) "a")
            state (-> fixture/typed (assoc-in [:mission :rows 0 :hole :place :reading] old)
                      (assoc-in [:mission :rows 0 :belief] 9/10))]
        (seed! options "a" state)
        (with-new-text fixture {:fill {:value :not-done}}
          (fn [opts calls _ hash]
            (let [result (entry/click! opts)
                  state-after (get (saved opts) "a")
                  report (peek (:trail (:after (move-file result 1 "record.edn"))))
                  question (get-in (move-file result 1 "seats.edn") [:record :work :request])]
              (is (= [:not-done "No source." 1/2] [(first report) (get-in report [1 :reason])
                                                   (get-in report [1 :posterior])]))
              (is (= [:attempt-fill "initial"] (:action result)))
              (is (= old (get-in state-after [:mission :rows 0 :hole :place :reading])))
              (is (= 1 (count (posts calls))))
              (is (:valid? (read-edn result "run-check.edn")))
              ;; The stand-in repeats the job ID, so the second report is
              ;; refused. Inspect the question that actually reached it.
              (let [second-click (resume-local-work opts)
                    retry (get-in (move-file second-click 1 "seats.edn") [:record :work :request])]
                (is (= :length-reached (:kind second-click)))
                (is (:valid? (read-edn second-click "run-check.edn")))
                (is (= (:reading question) (:reading retry)))
                (is (= (:prompt retry) (get-in (last (posts calls)) [2 :prompt])))
                (is (= (update state-after :trail conj
                               [:rejected [:attempt-fill "initial"] :reused-receipt
                                (:verdict (move-file second-click 1 "record.edn"))]
                               (:length-entry second-click))
                       (get (saved opts) "a")))
                (is (= hash (get-in retry [:reading :content-sha256])))
                (is (= [report] (:history retry)))
                (is (str/includes? (:prompt retry) "The file has changed since."))
                (is (str/includes? (:prompt retry) "In that worker's words:\nNo source."))))))))))

(deftest changed-rows-are-reported-from-disk-before-refresh
  (with-click {}
    (fn [{:keys [options input] :as fixture}]
      (let [old ((:text input) "a")
            typed (assoc-in (get-in fixture/typed [:mission :rows 0]) [:hole :place :reading] old)
            untyped (-> (get-in fixture/fresh [:mission :rows 0])
                        (assoc-in [:hole :id] "other") (assoc-in [:hole :place :reading] old))
            state (-> fixture/typed (assoc-in [:mission :rows] [untyped typed])
                      (assoc-in [:mission :want-of "other"] #{"other"}))]
        (seed! options "a" state)
        (with-new-text fixture {}
          (fn [opts calls _ hash]
            (let [before (get (saved opts) "a")
                  result (entry/click! (assoc opts :length 0))
                  rows (get-in (read-edn result "decision.edn") [:before :mission :rows])]
              (is (= {:now hash :rows [(changed-row old "other" :untyped) (changed-row old "initial" :typed)]}
                     (:text-changed result)))
              (is (= hash (get-in rows [0 :hole :place :reading :content-sha256])))
              (is (= typed (second rows)))
              (is (= (-> before (assoc-in [:mission :rows] rows) (update :trail conj (:length-entry result)))
                     (get (saved opts) "a")))
              (is (empty? @calls))
              (is (:valid? (read-edn result "run-check.edn")))
              (says? result "The hole \"other\" is read again" "The hole \"initial\" keeps its accepted statement.")
              (is (not (str/includes? (ending-page result) (:content-sha256 old)))))))))))

(deftest a-moved-file-is-reported-when-its-text-is-the-same
  ;; LifecycleClick.reanchorMoved (76b03d7271). An untyped row takes the
  ;; new place, a typed row keeps its own. New bytes are a changed text
  ;; and not a move, whatever the path.
  (doseq [changed? [false true]]
    (with-click {}
      (fn [{:keys [options calls input]}]
        (let [now ((:text input) "a")
              old (cond-> (assoc-in now [:source :path] "/earlier/a.txt")
                    changed? (assoc :content-sha256 "old"))
              typed (assoc-in (get-in fixture/typed [:mission :rows 0]) [:hole :place :reading] old)
              untyped (-> (get-in fixture/fresh [:mission :rows 0])
                          (assoc-in [:hole :id] "other") (assoc-in [:hole :place :reading] old))
              state (-> fixture/typed (assoc-in [:mission :rows] [untyped typed])
                        (assoc-in [:mission :want-of "other"] #{"other"}))
              _ (seed! options "a" state)
              result (entry/click! (assoc options :length 0))
              path (get-in now [:source :path])
              rows (get-in (read-edn result "decision.edn") [:before :mission :rows])]
          (is (= (when-not changed?
                   {:now path :rows [{:row "other" :kind :untyped :path "/earlier/a.txt"}
                                     {:row "initial" :kind :typed :path "/earlier/a.txt"}]})
                 (:text-moved result) (:text-moved (read-edn result "ending.edn"))))
          (is (= changed? (contains? result :text-changed)))
          (is (= path (get-in rows [0 :hole :place :reading :source :path])))
          (is (= typed (second rows)))
          (is (empty? @calls))
          (is (:valid? (read-edn result "run-check.edn")))
          (if changed?
            (is (not (str/includes? (ending-page result) "The mission's file is now at")))
            (says? result (str "The mission's file is now at " path ". Its text is the same.")
                   "The hole \"other\", last read at /earlier/a.txt, is now read at the new place."
                   "The hole \"initial\", last read at /earlier/a.txt, keeps its accepted statement.")))))))

(deftest each-zero-move-return-is-published-with-the-refreshed-state
  (with-click {}
    (fn [{:keys [options input] :as fixture}]
      (let [old ((:text input) "a")
            state (-> fixture/fresh (assoc-in [:mission :rows 0 :hole :place :reading] old)
                      (assoc-in [:mission :rows 0 :hole :resolver] {:kind :operator}))]
        (seed! options "a" state)
        (with-new-text fixture {}
          (fn [opts calls _ hash]
            (let [result (entry/click! opts)
                  disk (#'disk/read-in-second-jvm (saved-dir opts))
                  after (get-in disk [:saved "a"])
                  again (resume-local-work opts)
                  entry [:returned [["initial" [:operator]]] false]]
              (is (= [:returned 0 [["initial" [:operator]]]] ((juxt :kind :moves :reasons) result)))
              (is (= hash (get-in after [:mission :rows 0 :hole :place :reading :content-sha256])))
              (is (= [entry] (:trail after)))
              (is (= (assoc-in disk [:saved "a" :trail] [entry entry]) (store/read-store (saved-dir opts))))
              (is (= :written (:status (read-edn again "return.edn"))))
              (is (not (contains? again :text-changed)))
              (is (empty? @calls))
              (is (:valid? (read-edn result "run-check.edn")))
              (is (:valid? (read-edn again "run-check.edn"))))))))))

(deftest zero-move-endings-do-not-publish-refreshed-rows
  (doseq [delivered? [true false]]
    (with-click {}
      (fn [{:keys [options calls input]}]
        ;; The accepted fit is on the current text. Another untyped row
        ;; carries the earlier hash. Only the decision may refresh it.
        (let [first-click (entry/click! options)
              initial (get (saved options) "a")
              other (-> (get-in initial [:mission :rows 0])
                        (assoc-in [:hole :id] "other")
                        (assoc-in [:hole :place :reading :content-sha256] "old"))
              state (cond-> (-> initial (update-in [:mission :rows] conj other)
                                (assoc-in [:mission :want-of "other"] #{"other"}))
                      delivered? (assoc-in [:mission :stated] #{"a" "other"}))
              file (io/file (saved-dir options) "a.edn")
              _ (seed! options "a" state)
              bytes (vec (Files/readAllBytes (.toPath file)))
              sent @calls
              ;; C39's bare handoff, before WholeClickDelivered.ready
              ;; excludes a delivered save from layer 1.
              result (if delivered?
                       (with-redefs [whole/ready identity] (entry/click! options))
                       (entry/click! options))]
          (is (:valid? (read-edn first-click "run-check.edn")))
          (is (= (if delivered? :delivered :missing-pattern) (:kind result)))
          (is (= 0 (:moves result)))
          (is (= bytes (vec (Files/readAllBytes (.toPath file)))))
          (is (= sent @calls))
          (is (= {"a" state} (saved options)))
          (is (= {:now (:content-sha256 ((:text input) "a"))
                  :rows [{:row "other" :kind :untyped :hash "old"}]} (:text-changed result)))
          (is (:valid? (read-edn result "run-check.edn"))))))))

(deftest a-filled-row-keeps-its-work-on-the-page
  (let [page (ending/page {:kind :length-reached :length 0 :action [:fit-row "a"] :mission "a"
                           :text-changed {:now "today" :rows [{:row "A" :hash "old" :kind :filled}]}}
                          fixture/filled [])]
    (is (str/includes? page "The hole \"A\" keeps its finished work."))
    (is (not (str/includes? page "today")))
    (is (not (str/includes? page "old")))))

(deftest changed-refused-first-and-second-click
  ;; Changed.refusedFirst and secondClick. The fixture repeats a negative
  ;; fit on the old text. The new text admits the same key afresh.
  ;; This theorem predates the finite stamped question. Keep its four
  ;; negative fits on the legacy route, independently of the new default.
  (let [settings entry/provisional]
    (with-redefs [entry/provisional #(dissoc (settings) :fuel)]
  (#'server/with-repo
    (fn [repo]
      (with-click {:verdict :does-not}
        (fn [{:keys [options] :as fixture}]
          (let [one (entry/click! (dissoc options :length))
                first-moves (trace one)]
            (is (= [:length-reached 4] ((juxt :kind :moves) one)))
            (is (= (repeat 4 [:fit-row "initial"]) (map first first-moves)))
            (is (= (repeat 4 {:typing 1/2 :fill 1/2}) (map #(nth % 2) first-moves)))
            (is (:valid? (read-edn one "run-check.edn")))
            (with-new-text fixture {:fill {:artifact (select-keys repo [:repo :commit]) :value :passing-witness}}
              (fn [opts _ _ _]
                (let [two (resume-local-work (dissoc opts :length))
                      moves (trace two)]
                  (is (= [:delivered 3] ((juxt :kind :moves) two)))
                  (is (= [[:fit-row "initial"] [:type-hole "initial" ["press" "press-v1"]]
                          [:attempt-fill "initial"]] (mapv first moves)))
                  (is (= [{:typing 1/2 :fill 1/2} {:typing 9/10 :fill 1/2} {:typing 9/10 :fill 9/10}]
                         (mapv #(nth % 2) moves)))
                  (is (:valid? (read-edn two "run-check.edn"))))))))))))))

(deftest the-new-pin-still-guards-an-old-statement
  (with-click {}
    (fn [{:keys [source options] :as fixture}]
      (entry/click! (assoc options :length 2))
      (with-new-text fixture {:fill {:value :not-done}}
        (fn [opts calls _ hash]
          (let [decide whole/decide
                before (saved opts)]
            (with-redefs [whole/decide (fn [input]
                                        (let [decision (decide input)]
                                          (spit source "A third version.")
                                          decision))]
              (let [result (entry/click! opts)]
                (is (= [:no-verdict :text-hash] ((juxt :kind :refusal) result)))
                (is (= hash (get-in result [:text-changed :now])))
                (is (empty? @calls))
                (is (= before (saved opts)))))))))))

(deftest the-judges-words-survive-the-click-and-both-pages
  (doseq [verdict [:adequate :inadequate]]
    (with-click {:adequacy verdict}
      (fn [{:keys [options]}]
        (let [result (entry/click! (assoc options :length 2))
              seats (move-file result 2 "seats.edn")
              move (move-file result 2 "record.edn")
              disk (#'disk/read-in-second-jvm (saved-dir options))
              trail (get-in disk [:saved "a" :trail])
              line (str "The judge's reason: " judge-words)
              page (briefing/page (briefing/read-clicks [(:directory result)]))]
          (is (= verdict (get-in trail [1 1 :observation :verdict])))
          (is (= judge-words (:words seats) (last (:verdict move)) (last (get trail 1))))
          (is (= (vec (.getBytes judge-words "UTF-8")) (vec (.getBytes ^String (last (get trail 1)) "UTF-8"))))
          (is (= (update (table/persisted (:after move)) :trail into (keep :length-entry [result])) (get-in disk [:saved "a"])))
          (doseq [text [(ending-page result) page]]
            (is (= 1 (count (re-seq (re-pattern (java.util.regex.Pattern/quote line)) text))))))))))

(deftest rejected-typing-keeps-the-judges-words-on-disk
  ;; These answers cannot come from an offered move. Use a real stand-in
  ;; reply, then apply it outside the menu, as in LifecycleClick.invalidOmission.
  (with-click {:adequacy :inadequate}
    (fn [{:keys [options views]}]
      (let [result (entry/click! (assoc options :length 2))
            {:keys [before after verdict action]} (move-file result 2 "record.edn")
            view (first @views)
            dir (saved-dir options)
            supply (get-in (store/read-store dir) [:patterns "a"])]
        (doseq [[reason start answer] [[:invalid-omission before (assoc verdict 5 #{:outside})]
                                       [:refused-before after verdict]]]
          (let [next (table/persisted (lifecycle/apply view start action answer))
                entry (peek (:trail next))
                write (store/write! dir (store/read-store dir)
                                    {:record {:kind :work :id "a" :after next :patterns supply}})
                read-back (get-in (#'disk/read-in-second-jvm dir) [:saved "a"])
                text (ending/entry-text start next entry)]
            (is (= [:rejected action reason (lifecycle/describe answer)] entry))
            (is (= :written (:status write)))
            (is (= next read-back))
            (is (= judge-words (get-in (peek (:trail read-back)) [3 8])))
            (is (str/includes? text (str "The judge's reason: " judge-words)))))))))

(deftest no-words-give-no-typing
  (doseq [[opts reason] [[{:judge-words " \t\r\n"} :blank-words]
                         [{:missing-words true} :missing-key]]]
    (with-click opts
      (fn [{:keys [options]}]
        (let [first-click (entry/click! options)
              initial (store/read-store (saved-dir options))
              result (entry/click! options)
              seats (move-file result 1 "seats.edn")]
          (is (= :length-reached (:kind first-click)))
          (is (= [:no-verdict reason] ((juxt :kind :refusal) result)))
          (is (= reason (:refusal seats)))
          (is (= "job-reader" (get-in seats [:record :judge :job-id])))
          (is (= :no-usage (get-in seats [:record :judge :cost :unknown])))
          (is (string? (get-in seats [:record :judge :reply])))
          (is (= initial (store/read-store (saved-dir options))))
          (is (not (.exists (io/file (:directory result) "moves" "1" "write.edn")))))))))

;; The planner does not yet offer these actions. Use the actual entry up to
;; seats.edn, then apply its verdict with SituatedMove.step, without pretending
;; the planner made a choice that would pass the full decision check.
(defn- split-fixture [dir]
  (let [source (io/file (str dir) "a.txt")
        text (:text moves/view)
        _ (spit source text :encoding "UTF-8")
        hash (host/sha256 (Files/readAllBytes (.toPath source)))
        pin (fn [value] (walk/postwalk-replace {"hash" hash} value))
        saved (-> (pin moves/sent)
                  (assoc-in [:mission :rows 0 :hole :place :reading :source :path] (str source)))]
    {:before saved :view (pin moves/written-view)
     :drafted (-> (pin moves/drafted)
                  (assoc-in [:mission :rows 0 :hole :place :reading :source :path] (str source)))
     :row {:id "a" :kind [:single "x"]}
     :input {:titles {"x" "Both facts"} :catalogue (delay @#'review/draft-library)}}))

(defn- review-job [answer]
  ;; A second job in the same session, after the fit judge. Its running
  ;; total adds 23,992 tokens, between the caller's two limits.
  (-> (#'server/answered (reply "judge" (assoc answer :text-sha256 @#'review/list-hash)) @#'server/codex60)
      (assoc :job-id "job-review" :started-at "2026-12-31T14:12:00Z" :finished-at "2026-12-31T14:13:00Z")
      (update-in [:usage :input_tokens] + 23992)))

(defn- with-split-seats [jobs options test-fn]
  (#'disk/with-directory
   (fn [dir]
     (let [fixture (split-fixture dir)
           window (into [@#'server/author-previous @#'server/split-previous] jobs)
           handler (#'server/with-window (#'server/fit-agency (first jobs) (rest jobs))
                                         (#'server/list-response window))]
       (#'server/with-agency
        handler
        (fn [base calls]
          (let [settings (merge {:base base :deadline-ms 2000 :pause-ms 5 :fitter "author" :judge "judge"
                                 :library-root "test-library" :low 8000 :medium 24000} options)
                n (atom 0)
                ask (fn [saved action]
                      (let [choice (assoc (select-keys fixture [:row :view]) :before saved :action action)
                            index (swap! n inc)
                            result (with-redefs-fn
                                     {#'entry/apply-verdict!
                                      (fn [_ _ _ _ _ _ verdict]
                                        (plan/step (:view choice) saved action verdict))}
                                     #(#'entry/move! dir (volatile! nil) (:input fixture) choice settings index))
                            answer (move-file {:directory (str dir)} index "seats.edn")]
                        (is (= (#'entry/job-ids (:record answer)) (:jobs result)))
                        {:answer answer :result result :saved (:saved result)}))]
            (test-fn fixture ask calls))))))))

(defn- split-posts [calls]
  (mapv #(nth % 2) (posts calls)))

(deftest a-split-question-and-review-reach-the-move
  (doseq [[report accepted] [[@#'review/report true]
                             [(assoc-in @#'review/report [:parts 0 :adequacy] :inadequate) false]]]
    (with-split-seats
      [@#'server/first-draft-job @#'server/first-judge-job (review-job report)] {}
      (fn [{:keys [before view]} ask calls]
        (let [{drafted :saved draft-result :result draft-answer :answer} (ask before moves/ask)
              proposal (:proposal draft-answer)
              waiting (split/pending view drafted moves/id)
              {reviewed :saved review-result :result review-answer :answer} (ask drafted moves/review)
              reviewed-proposal (:proposal review-answer)
              entry (peek (:splits reviewed))
              questions (split-posts calls)]
          (is (= [:proposals [proposal]] (:answer draft-answer)))
          (is (= [:proposals moves/id (:text-hash view) [proposal]] (peek (:trail drafted))))
          (is (= [proposal] waiting))
          (is (= [:review reviewed-proposal] (:answer review-answer)))
          (is (= proposal (split/draft reviewed-proposal)))
          (is (= {:draft "job-author" :judge "job-judge"} (:jobs draft-result)))
          (is (= {:judge "job-review"} (:jobs review-result)))
          (is (= ["author" "judge" "judge"] (mapv :agent-id questions)))
          (is (= (mapv :prompt questions)
                 (mapv #(get-in % [:request :prompt])
                       [(get-in draft-answer [:record :draft]) (get-in draft-answer [:record :judge])
                        (get-in review-answer [:record :judge])])))
          (is (= 2 (count (re-seq #"Pattern library: test-library" (:prompt (first questions))))))
          (is (str/includes? (:prompt (last questions)) "Pattern library: test-library"))
          (is (not (str/includes? (:prompt (first questions)) "already reviewed")))
          (is (= 23992 (get-in review-answer [:record :judge :cost :tokens])))
          (is (= :medium (get-in reviewed-proposal [:review :evidence :cost])))
          (is (= accepted (:accepted entry)))
          (is (= reviewed-proposal (:proposal entry)))
          (is (= 1 (count (:splits reviewed))))
          (is (empty? (split/pending view reviewed moves/id)))
          (is (split/reviewed-name? reviewed moves/id "two facts"))
          (if accepted
            (is (= ["A" "B"] (mapv #(get-in % [:hole :id]) (get-in reviewed [:mission :rows]))))
            (do
              (is (= [:rejected moves/review :split-review [:review reviewed-proposal]]
                     (peek (:trail reviewed))))
              (ask reviewed moves/ask)
              (is (= ["author" "judge" "judge" "author"] (mapv :agent-id (split-posts calls))))
              (is (str/includes? (:prompt (nth (split-posts calls) 3))
                                 "Do not reuse these names of divisions already reviewed for this hole: \"two facts\".")))))))))

(deftest a-negative-fit-is-still-a-draft
  (let [negative (reply "judge" (assoc @#'review/first-judgment :verdict :does-not))]
    (with-split-seats [(dissoc @#'server/first-draft-job :usage) negative] {}
      (fn [{:keys [before view]} ask calls]
        (let [{:keys [answer saved]} (ask before moves/ask)
              p (:proposal answer)]
          (is (= :does-not (second (:fit p))))
          (is (= [:proposals [p]] (:answer answer)))
          (is (= [:rejected moves/ask :invalid-drafts [:proposals [p]]] (peek (:trail saved))))
          (is (split/ask-now? view saved (get-in saved [:mission :rows 0])))
          (is (= #{:draft :judge} (get-in answer [:record :step-cost :unknown])))
          (is (= ["author" "judge"] (mapv :agent-id (split-posts calls)))))))))

(deftest a-declined-division-is-a-verdict
  (let [words "  Both facts need the same check.\nThere is no division.  "
        job (reply "author" {:text-sha256 @#'review/list-hash :no-split words})]
    (with-split-seats [job] {}
      (fn [{:keys [before]} ask calls]
        (let [{:keys [answer result saved]} (ask before moves/ask)]
          (is (= {:draft "job-author"} (:jobs result)))
          (is (= [:no-answer {:who "author" :words words}] (:answer answer)))
          (is (= [:no-answer {:request :split :row "initial" :text-hash @#'review/list-hash
                              :who "author" :words words}] (peek (:trail saved))))
          (is (= (:result job) (get-in answer [:record :draft :reply])))
          (is (= ["author"] (mapv :agent-id (split-posts calls)))))))))

(deftest no-split-question-is-sent-on-a-refusal-before-posting
  (doseq [[action options reason] [[moves/review {} :no-draft]
                                   [moves/review {:judge "author"} :same-seat]
                                   [moves/review {:judge " "} :unnamed-seat]
                                   [moves/ask {:judge "author"} :same-seat]
                                   [moves/ask {:judge ""} :unnamed-seat]
                                   [moves/ask {:fitter " "} :unnamed-seat]
                                   [moves/ask {} :text-hash]]]
    (with-split-seats [] options
      (fn [{:keys [before drafted]} ask calls]
        (let [state (cond
                      (= :text-hash reason)
                      (assoc-in before [:mission :rows 0 :hole :place :reading :content-sha256] "old")
                      (and (= action moves/review) (not= :no-draft reason)) drafted
                      :else before)
              {:keys [answer result]} (ask state action)]
          (is (= reason (:refusal answer) (:refusal result)))
          (is (= {} (:jobs result)))
          (is (nil? (:answer answer)))
          (is (empty? @calls)))))))

(deftest split-refusals-keep-each-exchange-once
  (let [draft @#'server/first-draft-job
        judge @#'server/first-judge-job
        review (review-job @#'review/report)]
    (doseq [[action role jobs reason] [[moves/ask :draft [(assoc draft :result "no answer")] :no-block]
                                       [moves/ask :judge [draft (assoc judge :agent-id "other")] :wrong-seat]
                                       [moves/ask :judge [draft (assoc judge :state "running")] :deadline]
                                       [moves/review :judge [(assoc review :result "no answer")] :no-block]
                                       [moves/review :judge [(assoc review :state "running")] :deadline]
                                       [moves/review :judge [(reply "judge" @#'review/report)] :text-hash]]]
      (with-split-seats jobs {:deadline-ms 450}
        (fn [{:keys [before drafted]} ask calls]
          (let [state (if (= action moves/ask) before drafted)
                {:keys [answer result]} (ask state action)
                exchange (get-in answer [:record role])]
            (is (= reason (:refusal answer) (:refusal result)))
            (is (= (mapv :job-id jobs) (mapv (:jobs result) (if (= 2 (count jobs)) [:draft :judge] [role]))))
            (is (= (:result (last jobs)) (:reply exchange)))
            (is (= (count jobs) (count (posts calls))))
            (is (nil? (:answer answer)))))))))

(deftest a-review-with-unknown-cost-gives-the-verdict
  (let [job (dissoc (review-job @#'review/report) :usage)]
    (with-split-seats [@#'server/first-draft-job @#'server/first-judge-job job] {}
      (fn [{:keys [before]} ask calls]
        (let [drafted (:saved (ask before moves/ask))
              {:keys [answer result]} (ask drafted moves/review)]
          (is (nil? (:refusal answer)))
          (is (= {:judge "job-review"} (:jobs result)))
          (is (= (:result job) (get-in answer [:record :judge :reply])))
          (is (= [:review (:proposal answer)] (:answer answer)))
          (is (= :unlevelled (split/review-level-form (:proposal answer))))
          (is (true? (get-in result [:saved :splits 0 :accepted])))
          (is (= ["author" "judge" "judge"] (mapv :agent-id (split-posts calls)))))))))

(deftest a-question-names-only-the-divisions-closed-for-its-own-row
  ;; reviewedName also closes a name by an unjudged review in the trail.
  (with-split-seats [(reply "author" {:text-sha256 @#'review/list-hash :no-split "No division."})] {}
    (fn [{:keys [drafted]} ask calls]
      (let [draft (-> drafted :trail peek peek first)
            [_ id _] moves/review
            closed (update drafted :trail conj
                           [:rejected moves/review :wrong-draft [:review draft]]
                           [:rejected [:split-by id "never reviewed"] :no-draft nil]
                           [:rejected [:split-by "elsewhere" "another row's"] :wrong-draft [:review draft]])]
        (is (= [:no-answer {:who "author" :words "No division."}]
               (get-in (ask closed moves/ask) [:answer :answer])))
        (is (str/includes? (:prompt (first (split-posts calls)))
                           "already reviewed for this hole: \"two facts\".\n"))))))

(deftest the-review-is-of-the-named-draft-among-several
  (with-split-seats [(review-job @#'review/report)] {}
    (fn [{:keys [drafted]} ask calls]
      (let [draft (-> drafted :trail peek peek first)
            other (assoc draft :name "first in line" :assembly "Another reason")
            several (update drafted :trail #(conj (pop %) (assoc (peek %) 3 [other draft])))
            {:keys [answer]} (ask several moves/review)]
        (is (= draft (split/draft (:proposal answer))))
        (is (not (str/includes? (:prompt (first (split-posts calls))) "Another reason")))))))

;; The same passages as Conditions.list. The first list may omit the
;; proof. Both replies travel through the ordinary readers and seat jobs.
(defn- list-jobs [rounds]
  (let [hash (host/sha256 (.getBytes ^String conditions-text "UTF-8"))
        passages [{:words "Name required." :place {:start-byte 0 :end-byte 14}}
                  {:words "Proof required." :place {:start-byte 15 :end-byte 30}}
                  {:words "- [x] Date recorded." :place {:start-byte 31 :end-byte 51}}]
        proof (assoc (second passages) :reason "The proof is required.")]
    (vec (mapcat (fn [n outcome]
                   (let [omitted? (= :omitted outcome)
                         listing {:text-sha256 hash :conditions (if (= :short outcome)
                                                                 [(first passages)]
                                                                 (if omitted? [(first passages) (last passages)]
                                                                     passages))}
                         judgment {:text-sha256 hash :strikes [] :left-out (if omitted? [proof] [])
                                   :receipt "list.md"}]
                     [(assoc (reply "lister" listing) :job-id (str "list-" n))
                      (assoc (reply "reader" judgment) :job-id (str "judgment-" n))]))
                 (range 1 (inc (count rounds))) rounds))))

(defn- with-list-click
  ([jobs test-fn] (with-list-click [1] jobs test-fn))
  ([numbers jobs test-fn]
   (with-conditions numbers {:list-jobs jobs}
     (fn [{:keys [options] :as fixture}]
       (test-fn (assoc fixture :options (assoc (dissoc options :conditions) :lister "lister")))))))

(defn- list-posts [calls]
  (mapv #(get-in % [2 :agent-id]) (posts calls)))

(deftest a-click-asks-once-for-the-chosen-fresh-mission
  (doseq [rounds [[:settled] [:omitted :settled]]]
    (with-list-click [1 2] (list-jobs rounds)
      (fn [{:keys [options calls]}]
        (let [settle jobs/settle-conditions!
              asked (atom 0)
              result (with-redefs [jobs/settle-conditions! (fn [& args]
                                                             (is (= 1 (swap! asked inc)))
                                                             (apply settle args))]
                       (entry/click! options))
              settled (read-edn result "conditions.edn")
              state (get (saved options) "a")
              first-move (move-file result 1 "record.edn")
              expected (vec (concat (mapcat (constantly ["lister" "reader"]) rounds) ["writer" "reader"]))]
          (is (= :length-reached (:kind result)))
          (is (= result (read-edn result "ending.edn")))
          (is (= [:list-issue nil] (find result :list-issue)))
          (is (= 1 @asked))
          (is (= :judged-list (get-in result [:conditions :kind]) (:kind settled)))
          (is (= [[:conditions (:list settled)]] (get-in first-move [:before :trail])))
          (is (= [:conditions (:list settled)] (first (:trail state))))
          (is (= open-conditions (get-in state [:mission :want-of "initial"])))
          (is (= {:valid? true :failures #{}} (read-edn result "run-check.edn")))
          (is (= expected (list-posts calls)))
          (is (= (mapv #(hash-map :lister (str "list-" %) :judge (str "judgment-" %))
                       (range 1 (inc (count rounds))))
                 (get-in result [:conditions :jobs])))
          (is (= 1 (get-in (read-edn result "provisional.edn") [:returns :value])))
          (is (= (dec (count rounds)) (get-in settled [:record :returned])))
          (is (= "a" (get-in settled [:record :rounds 0 :lister :request :mission-id])))
          (is (= (get-in settled [:list :text-hash])
                 (get-in settled [:record :rounds 0 :lister :request :reading :content-sha256])))
          (is (str/includes? (ending-page result) "This mission starts from a list of 3 conditions"))
          (when (= 2 (count rounds))
            (is (str/includes? (get-in (nth (vec (posts calls)) 2) [2 :prompt]) "The proof is required.")))
          (let [second-click (entry/click! options)]
            (is (= (conj expected "reader") (list-posts calls)))
            (is (nil? (:conditions second-click)))
            (is (not (contains? (filenames (:directory second-click)) "conditions.edn")))))))))

(deftest an-unsettled-list-starts-with-one-fact-after-the-limit
  (doseq [limit [0 1]]
    (with-list-click (list-jobs [:omitted :omitted])
      (fn [{:keys [options calls]}]
        (let [result (entry/click! (assoc options :returns limit))
              settled (read-edn result "conditions.edn")
              first-move (move-file result 1 "record.edn")
              page (ending-page result)]
          (is (= :length-reached (:kind result)))
          (is (= :no-list (:list-issue result)))
          (is (= :still-left-out (:refusal settled) (get-in result [:conditions :kind])))
          (is (= limit (get-in (read-edn result "provisional.edn") [:returns :value])
                 (get-in settled [:record :returned])))
          (is (= (vec (concat (repeat (inc limit) ["lister" "reader"]) [["writer" "reader"]]))
                 (mapv vec (partition 2 (list-posts calls)))))
          (is (= #{"a"} (get-in first-move [:before :mission :want-of "initial"])))
          (is (= [] (get-in first-move [:before :trail])))
          (is (= {:valid? true :failures #{}} (read-edn result "run-check.edn")))
          (is (str/includes? page "Two seats were asked, but no list was settled."))
          (is (str/includes? page "“Proof required.”"))
          (is (not (str/includes? page "No list of this mission's conditions was supplied"))))))))

(deftest a-settled-but-short-list-keeps-the-lean-issue
  (with-list-click (list-jobs [:short])
    (fn [{:keys [options calls]}]
      (let [result (entry/click! options)]
        (is (nil? (:list-issue result)))
        (is (= :judged-list (get-in result [:conditions :kind])))
        (is (= #{"Name required."} (get-in (move-file result 1 "record.edn") [:before :mission :want-of "initial"])))
        (is (= ["lister" "reader" "writer" "reader"] (list-posts calls)))
        (is (str/includes? (ending-page result) "Name required."))
        (is (not (str/includes? (ending-page result) "was not used")))))))

(deftest a-failed-list-question-stops-before-the-first-move
  (doseq [position [0 1]
          [reason alter] [[:deadline #(assoc % :state "running")]
                          [:no-block #(assoc % :result "No answer block")]
                          [:wrong-seat #(assoc % :agent-id "another")]
                          [:text-hash #(update % :result str/replace #"[a-f0-9]{64}" "old")]
                          [:missing-key #(assoc % :result "```edn\n{}\n```")]]]
    (let [jobs (update (list-jobs [:settled]) position alter)]
      (with-list-click jobs
        (fn [{:keys [options calls]}]
          (let [result (entry/click! (assoc options :deadline-ms 400))
                record (when (is (contains? (filenames (:directory result)) "conditions.edn"))
                         (read-edn result "conditions.edn"))
                role (nth [:lister :judge] position)
                exchange (get-in record [:record :rounds 0 role])]
            (is (= [:no-verdict true reason role 1 0]
                   ((juxt :kind :outside-lean :refusal :role :round :moves) result)))
            (is (= [reason role 1] ((juxt :refusal :role :round) record)))
            (is (= (:result (nth jobs position)) (:reply exchange)))
            (is (= (:job-id exchange) (get-in result [:conditions :jobs 0 role])))
            (is (= (subvec ["lister" "reader"] 0 (inc position)) (list-posts calls)))
            (is (not (contains? result :list-issue)))
            (is (empty? (saved options)))
            (is (not (contains? (filenames (:directory result)) "moves")))
            (is (str/includes? (ending-page result) "round 1"))
            (is (str/includes? (ending-page result) (str reason)))))))))

(deftest a-list-needs-a-chosen-readable-mission-with-a-benefit
  (with-list-click (list-jobs [:settled])
    (fn [{:keys [options calls input source]}]
      (let [pin (get-in input [:raw :pub :sources 0 1])
            unnamed (assoc input :raw (-> fixture/only-b
                                          (assoc-in [:pub :sources 0 1] pin)
                                          (assoc-in [:roster 0 :pin] pin))
                           :text (constantly ((:text input) "a")))
            no-choice (assoc fixture/input :raw (assoc fixture/raw :stated (constantly true)
                                                      :roster [fixture/e fixture/a fixture/empty-b]))
            stale (assoc input :text (constantly (assoc ((:text input) "a") :content-sha256 "old")))]
        ;; The ordinary click stops without a list. Joining the naming choice restores the naming turn.
        (is (true? (:naming? (naming/naming-choice (assoc unnamed :view (constantly ((:view input) "a")))))))
        (doseq [[case-input expected] [[unnamed :no-mission] [no-choice :no-mission] [stale :error]]]
          (with-redefs [readings/read-input! (constantly case-input)]
            (let [result (entry/click! options)]
              (is (= expected (:kind result)))
              (is (not (contains? (filenames (:directory result)) "conditions.edn"))))))
        (let [reading ((:text input) "a")]
          (Files/delete (.toPath source))
          (with-redefs [readings/read-input! (constantly (assoc input :text (constantly reading)))]
            (is (= :outside-lean (:kind (entry/click! options))))))
        (is (empty? @calls))
        (is (empty? (saved options)))))))

(deftest list-arguments-are-checked-before-io
  (#'disk/with-directory
   (fn [root]
     (let [options {:root (str root) :paths {} :fitter "writer" :judge "reader"
                    :worker "worker" :work-judge "work-judge" :lister "lister"}]
       (doseq [[overrides reason] [[{:lister " "} :unnamed-seat]
                                   [{:lister "reader"} :same-seat]
                                   [{:conditions (constantly nil)} :conflicting-conditions]
                                   [{:returns -1} :invalid-returns]]]
         (is (= {:kind :refused :refusal reason} (entry/click! (merge options overrides))))
         (is (empty? (filenames (str root)))))))))

(deftest a-silence-in-the-second-round-does-not-start-on-the-single-fact
  ;; The judge has already named an omission. Only the same finding after the
  ;; last return starts the mission on one fact; a silent seat never does.
  (doseq [[position role] [[2 :lister] [3 :judge]]]
    (with-list-click (update (list-jobs [:omitted :omitted]) position assoc :state "running")
      (fn [{:keys [options calls]}]
        (let [result (entry/click! (assoc options :deadline-ms 400))
              page (ending-page result)]
          (is (= [:no-verdict :deadline role 2 0]
                 ((juxt :kind :refusal :role :round :moves) result)))
          (is (= (subvec ["lister" "reader" "lister" "reader"] 0 (inc position)) (list-posts calls)))
          (is (empty? (saved options)))
          (is (str/includes? page "failed in round 2"))
          (is (not (str/includes? page "The mission starts as one thing")))
          (is (str/includes? (briefing/page {:clicks [{:directory "one" :ending result}]})
                             "No usable answer came back about the mission's list of conditions.")))))))

(deftest a-silent-fitter-after-a-settled-list-is-not-a-failed-list
  (with-list-click (list-jobs [:settled])
    (fn [{:keys [options]}]
      (with-redefs [jobs/fits! (constantly {:refusal :deadline})]
        (let [result (entry/click! options)
              page (ending-page result)]
          (is (= [:no-verdict :deadline nil] ((juxt :kind :refusal :role) result)))
          (is (= :judged-list (get-in result [:conditions :kind])))
          (is (not (str/includes? page "question about the list of conditions failed")))
          (is (true? (:list-not-saved result)))
          (is (str/includes? page "A settled list was not saved because the click saved nothing."))
          (let [brief (briefing/page (briefing/read-clicks [(:directory result)]))]
            (is (str/includes? brief "1 settled list not saved because the click saved nothing."))
            (is (str/includes? brief "A settled list was not saved because the click saved nothing.")))
          (is (empty? (saved options))))))))

(deftest a-lost-list-is-named-after-an-exception-and-only-when-lost
  (with-list-click (list-jobs [:settled])
    (fn [{:keys [options]}]
      (with-redefs [jobs/fits! (fn [& _] (throw (ex-info "stop here" {})))]
        (is (thrown-with-msg? Exception #"stop here" (entry/click! options))))
      (let [[dir] (.listFiles (io/file (:root options) "clicks"))]
        (is (true? (:list-not-saved (edn/read-string (slurp (io/file dir "ending.edn"))))))
        (is (str/includes? (slurp (io/file dir "ending.txt"))
                           "A settled list was not saved because the click saved nothing.")))))
  (with-list-click (list-jobs [:settled])
    (fn [{:keys [options]}]
      (let [result (entry/click! options)]
        (is (contains? (saved options) "a"))
        (is (not (contains? result :list-not-saved)))
        (is (not (str/includes? (ending-page result) "settled list was not saved"))))))
  (with-list-click (list-jobs [:omitted :omitted])
    (fn [{:keys [options]}]
      (with-redefs [jobs/fits! (constantly {:refusal :deadline})]
        ;; No list was settled, so none was lost.
        (is (not (contains? (entry/click! options) :list-not-saved)))))))

;; WholeClickSplitMoves.choices at 6eb3288f90. Supply the saved narrow
;; refusal and its pattern. The plan chooses all the actions itself.
(defn- split-work-jobs [{:keys [repo commit detached]}]
  (mapcat
   (fn [n revision]
     (let [hash @#'review/list-hash
           worker (reply "worker" {:text-sha256 hash :artifact {:repo repo :commit revision}
                                   :what "Work recorded."})
           judge (reply "work-judge" {:text-sha256 hash :value :passing-witness
                                     :evidence :external-judgment :receipt "note.md" :assumed []})
           measured (fn [job meter]
                      (-> (#'server/answered job meter)
                          (update :job-id str "-" n)
                          (assoc :started-at (str "2026-12-31T14:2" n ":00Z")
                                 :finished-at (str "2026-12-31T14:2" n ":30Z"))
                          (update-in [:usage :input_tokens] + (* 24000 n))))]
       [(measured worker @#'server/codex20) (measured judge @#'server/codex60)]))
   [2 3] [commit detached]))

(defn- with-planned-split [jobs test-fn]
  (#'disk/with-directory
   (fn [dir]
     (let [source (io/file (str dir) "a.txt")
           _ (spit source (:text moves/view) :encoding "UTF-8")
           hash (host/sha256 (Files/readAllBytes (.toPath source)))
           pin {:path (str source) :sha256 hash}
           raw (-> fixture/raw (assoc-in [:pub :sources 0 1] pin) (assoc-in [:roster 1 :pin] pin))
           data {:inputs raw :titles {"x" "Both facts"}}
           reading ((:text (readings/click-input data {})) "a")
           old (get-in moves/refused-on-list [:mission :rows 0 :hole :place :reading])
           pin-state #(walk/postwalk-replace {"hash" hash} (walk/postwalk-replace {old reading} %))
           initial (pin-state moves/refused-on-list)
           jobs (if (fn? jobs) (jobs hash) jobs)
           library (update @#'review/draft-library :patterns conj
                           {:id "name" :hash "name-v1" :path "name.flexiarg"})
           window (into [@#'server/author-previous @#'server/split-previous] jobs)
           handler (#'server/with-window (#'server/fit-agency (first jobs) (rest jobs))
                                         (#'server/list-response window))]
       (#'server/with-agency
        (server/measured-click-jobs handler (set (map :job-id (filter #(and (:session-id %) (not (:usage %))) jobs))))
        (fn [base calls]
          (let [options {:root (str dir) :paths {} :base base :length 1 :deadline-ms 2000 :pause-ms 5
                         :library-root "test-library" :fitter "author" :judge "judge"
                         :worker "worker" :work-judge "work-judge"}]
            (with-redefs [readings/read-input! (fn [_ saved] (readings/click-input data saved))
                          catalogue/read-library (constantly library)]
              (is (= :written (:status (store/write! (saved-dir options) {}
                                                    (#'disk/work initial [(pin-state split-example/narrow-pattern)])))))
              (test-fn options calls)))))))))

(defn- split-pages [result]
  (let [directory (:directory result)
        page (ending-page result)
        brief (briefing/page (briefing/read-clicks [directory]))]
    (is (= page (ending/read-page directory)))
    [page brief]))

(defn- split-answers [report]
  [@#'server/first-draft-job @#'server/first-judge-job (review-job report)])

(defn- three-click-jobs [hash repo]
  ;; WholeClickSplitMoves.reply. A lack of a fitting pattern and a
  ;; refusal to divide are different answers to the split question.
  (let [fit {:text-sha256 hash :fits [{:pattern-id "press/old" :statement "One fact"
                                       :square (:square split-example/narrow-pattern)
                                       :cite (:cite split-example/narrow-pattern) :gives [2]}]}
        none {:text-sha256 hash :none-fits "no fit"}
        written {:text-sha256 hash :pattern-id "press/split" :title "Two facts"
                 :if "Two facts." :however "Both are needed."
                 :because "Each needs its own check." :then "Show both facts."
                 :square (get-in split-example/plan [:fit 0 :square])
                 :cite (get-in split-example/plan [:fit 0 :cite])}
        proposal (assoc @#'review/first-answer :pattern-id "press/split"
                        :cite {true {:text 2 :words "Name"}})
        draft (#'server/answered (reply "author" proposal) @#'server/codex20)
        judge @#'server/first-judge-job
        review (review-job @#'review/report)
        jobs [(reply "author" fit) (reply "judge" @#'review/first-judgment)
              (reply "author" none) (reply "author" written) draft judge
              (reply "author" none) (reply "author" {:text-sha256 hash :not-written "no other pattern"})
              review]
        jobs (mapv (fn [n job] (assoc job :job-id (str "split-job-" n))) (range) jobs)]
    (into jobs (split-work-jobs repo))))

(defn- with-three-clicks
  ([test-fn] (with-three-clicks {:jobs (fn [hash repo _] (three-click-jobs hash repo)) :missing #{}} test-fn))
  ([{:keys [jobs missing]} test-fn]
  (#'server/with-repo
   (fn [repo]
     (#'disk/with-directory
      (fn [dir]
        (let [source (io/file (str dir) "a.txt")
              _ (spit source (:text moves/view))
              hash (host/sha256 (Files/readAllBytes (.toPath source)))
              pin {:path (str source) :sha256 hash}
              raw (-> fixture/raw (assoc-in [:pub :sources 0 1] pin) (assoc-in [:roster 1 :pin] pin))
              data {:inputs raw :titles {"x" "Both facts"}}
              conditions (assoc split-example/conditions :text-hash hash)
              library (io/file (str dir) "library")
              old (io/file library "press/old.flexiarg")
              _ (io/make-parents old)
              _ (spit old (pattern-file "press/old"))
              replies (jobs hash repo dir)
              window (into [@#'server/author-previous @#'server/split-previous]
                           (filter :usage replies))
              handler (#'server/with-window (#'server/fit-agency (first replies) (rest replies))
                                            (#'server/list-response window))]
          (#'server/with-agency
           (server/measured-click-jobs handler missing)
           (fn [base calls]
             (let [options {:root (str dir) :paths {} :base base :length 4 :deadline-ms 2000 :pause-ms 5
                            :library-root (str library) :fitter "author" :judge "judge"
                            :worker "worker" :work-judge "work-judge" :conditions {"a" conditions}}]
               (with-redefs [readings/read-input! (fn [_ saved] (readings/click-input data saved))]
                 (test-fn options calls))))))))))))

(deftest three-clicks-start-with-a-partial-fit
  ;; WholeClick.SplitExample.firstFour, secondFour and third. Only the
  ;; actions and saved results are used, not the old length ending.
  (with-three-clicks
    (fn [options calls]
      (let [expected [[[:fit-row "initial"] moves/ask [:write-pattern "initial"] moves/ask]
                      [[:fit-row "initial"] [:write-pattern "initial"] moves/review [:attempt-fill "A"]]
                      [[:attempt-fill "B"]]]
            results (mapv (fn [actions]
                            (let [prior (get (saved options) "a")
                                  result (entry/click! options)
                                  records (mapv #(move-file result % "record.edn")
                                                (range 1 (inc (count actions))))]
                              (is (= actions (mapv :action records)))
                              (doseq [[i action] (map-indexed vector actions)]
                                (is (= (= :fit-row (first action))
                                       (.isFile (io/file (:directory result) "moves" (str (inc i)) "offers.edn")))))
                              (is (:valid? (read-edn result "run-check.edn")))
                              (when prior (is (= (whole/working (read-edn result "costs-before.edn") (read-edn result "preferences-before.edn") prior) (:before (first records)))))
                              (is (= (get (saved options) "a") (update (table/persisted (:after (last records))) :trail into (keep :length-entry [result]))))
                              (doseq [record records]
                                (is (= 1/2 (lifecycle/typing-belief (:after record) "initial")))
                                (is (empty? (lifecycle/judgments (get-in record [:after :trail])))))
                              result))
                          expected)
            [one two three] results
            request (get-in (move-file one 2 "seats.edn") [:record :draft :request])
            question (:prompt request)
            note (get-in (move-file one 1 "record.edn") [:after :trail 1 1])
            final (get (saved options) "a")]
        (is (= [:length-reached :length-reached :delivered] (mapv :kind results)))
        (let [before (move-file one 1 "occasions.edn")
              after (move-file two 3 "occasions.edn")
              initial (first (occasion-record/openings (:log before)))
              at (ledger/instant-number (.getName (io/file (:directory two))))]
          (is (= [:row "initial"] (get-in initial [:need :scope])))
          (is (some #(= initial %) (occasion-log/open-occasions (:log after) at))))
        (is (= [nil :already-saved :already-saved] (mapv :list-issue results)))
        (is (= #{false} (get-in final [:trail 1 3])))
        (doseq [page (split-pages one)]
          (is (str/includes? page "It leaves out: false."))
          (is (str/includes? page "Its statement is not put to a judge while something is left out.")))
        (is (= [[note #{true}]] (:in-hand request)))
        (is (= [[:mission] [:condition 0 0] [:condition 0 1]] (mapv :source (:texts request))))
        (is (= question (get-in (nth (vec (posts calls)) 2) [2 :prompt])))
        (is (str/includes? question "Pattern press/old\nProposed statement: One fact"))
        (is (str/includes? question "It would give: true.\nStill owed and left out: false."))
        (is (str/includes? question "Nobody has judged the statement."))
        (is (= [:conditions :fitted :none-fits :written :proposals :length-reached
                :none-fits :no-answer :fill :length-reached :fill]
               (mapv first (:trail final))))
        (is (= [39366/39772 243/244 162/163] (mapv :belief (get-in final [:mission :rows]))))
        (is (= #{true false} (lifecycle/finish final)))
        (is (lifecycle/delivered final))
        (doseq [[result words] [[one "author drafted the division"] [two "was accepted."]
                                [three "The hole \"initial\" is done through its parts."]]
                page (split-pages result)]
          (is (str/includes? page words)))
        (when-let [dir (System/getProperty "split.report")]
          (spit (io/file dir "question.txt") question))))))

(deftest a-pass-changes-the-weights-of-the-next-choice-in-the-same-click
  ;; WholeClick.drive with LifecyclePreferenceTable.project at 58c9dbb474:
  ;; only a passing result activates the learned weights. Loopback seats.
  (#'server/with-repo
   (fn [repo]
     (with-planned-split (into (split-answers @#'review/report) (split-work-jobs repo))
       (fn [options _]
         (let [result (entry/click! (assoc options :length 4))
               records (mapv #(move-file result % "record.edn") [1 2 3 4])
               learned (mapv #(get-in % [:before :current :learned]) records)
               page (slurp (io/file (:directory result) "moves/4/layer-3.txt"))]
           (is (= [moves/ask moves/review [:attempt-fill "A"] [:attempt-fill "B"]] (mapv :action records)))
           (is (= [true true true false] (mapv nil? learned)))
           (is (= :delivered (:kind result)))
           (is (= {:valid? true :failures #{}} (read-edn result "run-check.edn")))
           (is (str/includes? page "These weights were learned."))
           (is (not (str/includes? page "The preference is provisional.")))))))))

(deftest the-planner-asks-reviews-and-works-on-both-parts
  (#'server/with-repo
   (fn [repo]
     (let [report (assoc @#'review/report :fails [{:pattern "blueprints/a" :words "  Check the edge.\nAgain.  "}])
           jobs (into (split-answers report) (split-work-jobs repo))]
       (with-planned-split jobs
         (fn [options calls]
           (let [results (mapv (fn [action]
                                 (let [before (get (saved options) "a")
                                       result (entry/click! options)
                                       record (move-file result 1 "record.edn")]
                                   (is (= action (:action record)))
                                   (is (= (whole/working (read-edn result "costs-before.edn") (read-edn result "preferences-before.edn") before) (:before record)))
                                   (is (= (get (saved options) "a") (update (table/persisted (:after record)) :trail into (keep :length-entry [result]))))
                                   (is (= {:valid? true :failures #{}} (read-edn result "run-check.edn")))
                                   result))
                               [moves/ask moves/review [:attempt-fill "A"] [:attempt-fill "B"]])
                 [drafted accepted _ done] results]
             (is (= [:length-reached :length-reached :length-reached :delivered] (mapv :kind results)))
             (is (= ["author" "judge" "judge" "worker" "work-judge" "worker" "work-judge"]
                    (list-posts calls)))
             (doseq [page (split-pages drafted)]
               (is (str/includes? page "get a division of the hole \"initial\" into parts"))
               (is (str/includes? page "author drafted the division \"two facts\" using pattern split."))
               (is (str/includes? page "Nobody has approved it yet."))
               (is (str/includes? page "Part \"A\": Show true\nIt is to deliver: true."))
               (is (str/includes? page "Part \"B\": Show false\nIt is to deliver: false.")))
             (doseq [page (split-pages accepted)]
               (is (str/includes? page "judge the division \"two facts\" of the hole \"initial\""))
               (is (str/includes? page "The division \"two facts\" was accepted."))
               (is (str/includes? page "The judge was judge."))
               (is (str/includes? page "blueprints/a:   Check the edge.\nAgain.  "))
               (is (str/includes? page "Part \"A\": Show true Chance of success: 27/28."))
               (is (str/includes? page "Part \"B\": Show false Chance of success: 18/19."))
               (is (not (str/includes? page "No result is recorded"))))
             (doseq [page (split-pages done)]
               (is (str/includes? page "The hole \"initial\" is done through its parts.")))
             (is (str/includes? (second (split-pages drafted))
                                "0 missions delivered. 1 click left a division waiting for review.\n0 clicks got nowhere."))
             (is (str/includes? (second (split-pages accepted))
                                "0 missions delivered. 1 hole divided into parts.\n0 clicks got nowhere."))
             (is (lifecycle/delivered (get (saved options) "a"))))))))))

(defn- split-run [answers length test-fn]
  (with-planned-split answers
    (fn [options _]
      (let [result (entry/click! (assoc options :length length))]
        (test-fn result (saved options) (split-pages result))))))

(deftest a-declined-division-is-told-in-the-drafters-words
  (with-planned-split
    (fn [hash] [(reply "author" {:text-sha256 hash :no-split decline-words})
                (reply "author" {:text-sha256 hash :none-fits "Nothing else fits."})])
    (fn [options calls]
      (let [result (entry/click! (assoc options :length 2))
            state (get (saved options) "a")
            first-move (move-file result 1 "record.edn")
            second-move (move-file result 2 "record.edn")
            hash (get-in (read-edn result "decision.edn") [:view :text-hash])
            pages (split-pages result)]
        (is (= [:length-reached 2 [:write-pattern "initial"]] ((juxt :kind :moves :action) result)))
        (is (= [moves/ask [:fit-row "initial"]] (mapv :action [first-move second-move])))
        (is (= [:no-answer {:request :split :row "initial" :text-hash hash
                            :who "author" :words decline-words}] (peek (get-in first-move [:after :trail]))))
        (is (= state (update (table/persisted (:after second-move)) :trail into (keep :length-entry [result]))))
        (is (= [] (:splits state)))
        (is (not-any? #(= :proposals (first %)) (:trail state)))
        (is (false? (split/ask-now? (:view (read-edn result "decision.edn")) state (get-in state [:mission :rows 0]))))
        (is (= ["author" "author"] (list-posts calls)))
        (is (:valid? (read-edn result "run-check.edn")))
        (doseq [text pages]
          (is (str/includes? text (str "author saw no division of the hole into parts. In the seat's words: “" decline-words "”")))
          (is (not (str/includes? text "Question refused"))))
        (is (str/includes? (second pages) "0 clicks got nowhere."))
        (when-let [dir (System/getProperty "decline.pages")]
          (spit (io/file dir "drafter.txt") (first pages)))))))

(defn- unmeasured-review-jobs [report]
  [@#'server/first-draft-job @#'server/first-judge-job (dissoc (review-job report) :usage)])

(deftest unmeasured-review-saves-before-cut-and-resumes-on-a-part
  ;; WholeClick.measuredStep, savedLast and checkpoint at 3335d493f1.
  ;; Loopback seats. The review case is supplied, using the split example.
  (#'server/with-repo
    (fn [repo]
      (with-planned-split (into (unmeasured-review-jobs @#'review/report) (split-work-jobs repo))
        (fn [options calls]
          (let [result (entry/click! (assoc options :length 4))
                state (get (saved options) "a")
                record (move-file result 2 "record.edn")
                view (:view (read-edn result "decision.edn"))
                pages (split-pages result)
                mark [:unknown ["job-review"]]]
            (is (= [:unmeasured 2 mark] ((juxt :kind :moves :mark) result)))
            (is (= moves/review (:action record)))
            (is (= [:split-by mark] ((juxt :kind :mark) (:receipt record))))
            (is (= :written (:status (move-file result 2 "write.edn"))))
            (is (= (table/persisted (:after record)) state))
            (is (true? (get-in state [:splits 0 :accepted])))
            (is (= :unlevelled (split/review-level-form (get-in state [:splits 0 :proposal]))))
            (is (empty? (split/pending view state "initial")))
            (is (empty? (:pending-drafts result)))
            (is (not (.exists (io/file (:directory result) "moves/2/next.edn"))))
            (is (= ["author" "judge" "judge"] (list-posts calls)))
            (is (:valid? (read-edn result "run-check.edn")))
            (doseq [text pages]
              (is (str/includes? text "The division \"two facts\" was accepted."))
              (is (str/includes? text "The review was saved. The click stopped because the cost of job-review could not be measured."))
              (is (str/includes? text "1 saved review has no cost level."))
              (is (not (str/includes? text "The work was saved")))
              (is (not (str/includes? text "ommit"))))
            (let [next (entry/click! options)
                  step (move-file next 1 "record.edn")
                  combined (briefing/page (briefing/read-clicks [(:directory result) (:directory next)]))]
              (is (= [:attempt-fill "A"] (:action step)))
              (is (= (whole/working (read-edn next "costs-before.edn") (read-edn next "preferences-before.edn") state) (:before step)))
              (is (= ["author" "judge" "judge" "worker" "work-judge"] (list-posts calls)))
              (is (:valid? (read-edn next "run-check.edn")))
              (is (= 1 (count (re-seq #"1 saved review has no cost level[.]" combined)))))))))))

(deftest unmeasured-negative-review-is-saved-as-refused
  (let [answer (assoc-in @#'review/report [:parts 0 :adequacy] :inadequate)]
    (split-run (unmeasured-review-jobs answer) 4
      (fn [result states pages]
        (let [state (get states "a")
              review (peek (:splits state))]
          (is (= [:unmeasured 2 [:unknown ["job-review"]]] ((juxt :kind :moves :mark) result)))
          (is (false? (:accepted review)))
          (is (= :unlevelled (split/review-level-form (:proposal review))))
          (is (= [:rejected moves/review :split-review [:review (:proposal review)]] (peek (:trail state))))
          (is (= 1 (split/unlevelled-reviews state)))
          (is (:valid? (read-edn result "run-check.edn")))
          (doseq [text pages]
            (is (str/includes? text "The review was saved."))
            (is (str/includes? text "1 saved review has no cost level."))
            (is (str/includes? text "The judge found the statement for part \"A\" inadequate."))
            (is (not (str/includes? text "was accepted")))))))))

(deftest malformed-unmeasured-review-is-no-verdict
  (let [bad (assoc-in @#'review/report [:parts 0 :can-be-done] "yes")]
    (split-run (unmeasured-review-jobs bad) 4
      (fn [result states _]
        (let [state (get states "a")]
          (is (= [:no-verdict :invalid-can-be-done] ((juxt :kind :refusal) result)))
          (is (= (table/persisted (:after (move-file result 1 "record.edn"))) state))
          (is (empty? (:splits state)))
          (is (= :proposals (first (peek (:trail state)))))
          (is (not (.exists (io/file (:directory result) "moves/2/record.edn"))))
          (is (not (.exists (io/file (:directory result) "moves/2/write.edn")))))))))

(deftest changing-the-review-levels-breaks-replay
  (with-planned-split (unmeasured-review-jobs @#'review/report)
    (fn [options _]
      (let [check whole/check]
        (with-redefs [whole/check
                      (fn [input n result]
                        (let [path [:record :trace :moves 1 :verdict 1]
                              plan (get-in result path)
                              labelled (-> plan
                                           (assoc-in [:review :evidence :cost] :low)
                                           (update :parts #(mapv (fn [part]
                                                                  (-> part
                                                                      (assoc-in [:vote :evidence :cost] :low)
                                                                      (assoc-in [:feasibility :cost] :low))) %)))]
                          (check input n (assoc-in result path labelled))))]
          (let [result (entry/click! (assoc options :length 4))
                checked (read-edn result "run-check.edn")]
            (is (= [:refused :invalid-run-check] ((juxt :kind :refusal) result)))
            (is (false? (:valid? checked)))
            (is (contains? (:failures checked) :split-review-requires-whole-receipt))))))))

(deftest a-refused-division-gives-its-reasons-once
  (split-run [@#'server/first-draft-job @#'server/first-judge-job
              (review-job (-> @#'review/report
                              (assoc-in [:parts 0 :adequacy] :inadequate)
                              (assoc-in [:parts 1 :can-be-done] false)))] 2
    (fn [_ store pages]
      (is (false? (:accepted (peek (:splits (get store "a"))))))
      (doseq [page pages
              words ["the review did not approve the whole division or all its parts"
                     "The judge found the statement for part \"A\" inadequate."
                     "The judge said part \"B\" cannot be done now."]]
        (is (= 1 (count (re-seq (re-pattern (java.util.regex.Pattern/quote words)) page))) words))
      (is (not (str/includes? (second pages) "divided into parts."))))))

(deftest no-rise-is-the-clicks-reason-not-the-judges
  (let [text (ending/entry-text moves/refused-on-list moves/refused-on-list
                                [:rejected moves/review :no-rise [:review moves/answer]])]
    (is (str/includes? text "The click refused the division because the division did not improve the chance of success."))
    (is (not (str/includes? text "The judge found")))
    (is (not (str/includes? text "The judge said")))))

(deftest a-worker-is-told-the-operators-answer-after-a-return
  ;; The answer is made only in this test's scratch store. Layer 1 does
  ;; not yet restore its chance, so resume at the local work boundary.
  (#'server/with-repo
   (fn [repo]
     (with-click {:fill [{:value :not-done}
                         {:value :passing-witness :artifact (select-keys repo [:repo :commit])}]}
       (fn [{:keys [options calls]}]
         (let [first-click (entry/click! (assoc options :length 5))
               dir (saved-dir options)
               previous (store/read-store dir)
               state (get-in previous [:saved "a"])
               words "  The \"checker\" is ready.\r\nÉpreuve.  "
               answered (lifecycle/answer state (dec (count (:trail state))) words "operator-note" true)
               message (peek (:trail answered))]
           (is (= :returned (:kind first-click)))
           (is (= [:operator-answer 4 words "operator-note" true ["initial"]] message))
           (is (= :written (:status (store/write! dir previous (#'disk/work answered (get-in previous [:patterns "a"]))))))
           (is (= answered (get-in (store/read-store dir) [:saved "a"])))
           (let [retry (resume-local-work options)
                 sent (:record (move-file retry 1 "seats.edn"))
                 history (get-in sent [:work :request :history])
                 worker (get-in sent [:work :request :prompt])
                 judge (get-in sent [:judge :request :prompt])
                 page (ending-page retry)
                 brief (briefing/page (briefing/read-clicks [(:directory retry)]))
                 passage (str "The operator said the work can be done now.\n"
                              "The chance of success was put back for \"initial\".\n"
                              "In the operator's words:\n" words)]
             (is (= :delivered (:kind retry)))
             (is (:valid? (read-edn retry "run-check.edn")))
             (is (= [(get-in state [:trail 2]) message] history))
             (is (= worker (get-in (nth (vec (posts calls)) 5) [2 :prompt])))
             (is (str/includes? worker (str "No source.\n" passage)))
             (is (not (str/includes? judge words)))
             (is (not (contains? (get-in sent [:judge :request]) :history)))
             (is (str/includes? page (str "No source.\nThe worker was told the operator's answer.\n" passage)))
             (is (str/includes? page "Earlier clicks had already saved 4 results"))
             (is (str/includes? brief passage))
             (is (= passage (ending/entry-text state answered message)))
             (is (= page (ending/read-page (:directory retry)))))))))))

(deftest a-closed-write-still-leaves-the-earned-split
  (with-planned-split
    (fn [hash] [(reply "author" {:text-sha256 hash :no-split "No division."})
                (reply "author" {:text-sha256 hash :none-fits "Nothing else fits."})
                (reply "author" {:text-sha256 hash :not-written "No pattern."})])
    (fn [options calls]
      ;; A separate click starts with the narrow typing and a pending write.
      (let [first-click (entry/click! (assoc options :length 2))
            second-click (resume-local-work (assoc options :length 2))
            state (get (saved options) "a")
            hash (get-in (read-edn first-click "decision.edn") [:view :text-hash])]
        (is (= :length-reached (:kind first-click)))
        (is (= [:write-pattern "initial"] (:action first-click)))
        (is (= :returned (:kind second-click)))
        (is (= [:write-pattern "initial"] (:action (move-file second-click 1 "record.edn"))))
        (is (= [["initial" [[:no-answer :split hash "author" "No division."]
                            [:no-answer :write hash "author" "No pattern."]]]]
               (:reasons second-click)))
        (is (= [:returned (:reasons second-click) false] (peek (:trail state))))
        (is (= 3 (count (posts calls))))
        (is (every? #(:valid? (read-edn % "run-check.edn")) [first-click second-click]))))))

(deftest a-write-decline-leaves-the-split-to-be-asked-next
  (with-planned-split
    (fn [hash] [(reply "author" {:text-sha256 hash :not-written decline-words})
                (reply "author" {:text-sha256 hash :no-split "No division."})])
    (fn [options calls]
      ;; Start at the saved narrow typing followed by none-fits, as in
      ;; LifecycleClick.closed. The planner makes both choices itself.
      (let [dir (saved-dir options)
            disk (store/read-store dir)
            input (readings/read-input! {} (:saved disk))
            view ((:view input) "a")
            before (get-in disk [:saved "a"])
            none [:none-fits {:text-hash (:text-hash view) :fitter "author" :tension "No other pattern."}]
            pending (lifecycle/apply view before [:fit-row "initial"] none)]
        (is (= :written (:status (store/write! dir disk (#'disk/work pending (get-in disk [:patterns "a"]))))))
        (let [result (entry/click! (assoc options :length 4))
              records (mapv #(move-file result % "record.edn") [1 2])
              state (get (saved options) "a")]
          (is (= [[:write-pattern "initial"] moves/ask] (mapv :action records)))
          (is (= [:write :split] (mapv #(-> % :after :trail peek second :request) records)))
          (is (= :returned (:kind result)))
          (is (= [:returned (:reasons result) false] (peek (:trail state))))
          (is (= 2 (count (posts calls))))
          (is (:valid? (read-edn result "run-check.edn"))))))))

(deftest blank-declines-stop-before-a-save
  (with-writing (fn [hash] (reply "writer" {:text-sha256 hash :not-written " "}))
    (fn [{:keys [options]}]
      (let [result (entry/click! options)]
        (is (= [:no-verdict :blank-not-written] ((juxt :kind :refusal) result)))
        (is (= [:none-fits] (mapv first (get-in (saved options) ["a" :trail])))))))
  (with-planned-split
    (fn [hash] [(reply "author" {:text-sha256 hash :no-split "\n "})])
    (fn [options calls]
      (let [before (saved options)
            result (entry/click! options)]
        (is (= [:no-verdict :blank-no-split] ((juxt :kind :refusal) result)))
        (is (= before (saved options)))
        (is (= 1 (count (posts calls))))))))

(deftest a-new-reading-reopens-writing-and-keeps-the-older-reason
  (let [decline (fn [hash] (reply "writer" {:text-sha256 hash :not-written decline-words}))]
    (with-writing decline
      (fn [{:keys [options] :as fixture}]
        ;; The bare ending lowers the chance. Resume at the local work
        ;; boundary to check what the changed text opens.
        (let [first-click (entry/click! (assoc options :length 2))]
          (is (= :length-reached (:kind first-click)))
          (is (:valid? (read-edn first-click "run-check.edn")))
          (with-new-text fixture {:writer-reply decline}
            (fn [opts calls old hash]
              (let [result (resume-local-work opts)
                    state (get (saved opts) "a")
                    reasons [["initial" [[:no-answer :write (:content-sha256 old) "writer" decline-words]
                                         [:no-answer :write hash "writer" decline-words]]]]
                    layer (slurp (io/file (:directory result) "last-choice/layer-2.txt"))]
                (is (= [:returned 2 reasons] ((juxt :kind :moves :reasons) result)))
                (is (= [:returned reasons false] (peek (:trail state))))
                (is (= 2 (count (posts calls))))
                (is (:valid? (read-edn result "run-check.edn")))
                (doseq [text (conj (split-pages result) layer)]
                  (is (= 1 (count (re-seq #"This answer was about an earlier text" text))))
                  (is (str/includes? text (str decline-words "”. This answer was about an earlier text"))))))))))))

(deftest worker-report-opens-a-planned-split-and-the-draft-survives-the-save
  ;; WholeClickSplitMoves.Worker. Only the two seats use the loopback fixture.
  (let [pin {"hash" @#'review/list-hash}
        original @#'fixture/worker-input
        input (-> original
                  (update :raw #(walk/postwalk-replace pin %))
                  (assoc :text (comp (partial walk/postwalk-replace pin) (:text original))
                         :conditions (comp (partial walk/postwalk-replace pin) (:conditions original))
                         :view (constantly (walk/postwalk-replace pin @#'fixture/worker-view))
                         :catalogue (delay @#'review/draft-library)
                         :titles {"x" "Both facts"}))
        row (:row (whole/decide input))
        answer (#'review/worker-answer 4)
        draft (#'server/answered (#'server/job "author" answer) @#'server/first-draft-job)]
    (#'server/with-agency
     (#'server/first-agency draft @#'server/first-judge-job)
     (fn [base calls]
       (let [reply (fn [saved view action]
                     (if (= moves/ask action)
                       (:answer (#'entry/ask-split! input {:row row :before saved :action action :view view}
                                                   (:text view) {:base base :fitter "author" :judge "judge"}))
                       (walk/postwalk-replace pin (#'fixture/worker-reply saved view action))))
             result (whole/click input reply 4)
             trace (get-in result [:record :trace])
             [fit typing attempt question] (:moves trace)
             saved (:last trace)
             proposal (get-in question [:verdict 1 0])]
         (is (= [:fit-row :type-hole :attempt-fill :ask-split]
                (mapv (comp first :action) [fit typing attempt question])))
         (is (= "One part at a time" (get-in attempt [:verdict 1 :reason])))
         (is (= (get-in attempt [:after :mission :rows 0]) (:parent proposal)))
         (is (= [:reason 3] (get-in proposal [:source true])))
         (is (= [:proposals "initial" @#'review/list-hash [proposal]] (peek (:trail saved))))
         (is (= 2 (count (posts calls))))
         (#'disk/with-directory
          (fn [dir]
            (is (= :written (:status (store/write! dir (store/read-store dir)
                                                  (#'disk/work saved (:patterns trace))))))
            (let [restored (get-in (store/read-store dir) [:saved "a"])]
              (is (= saved restored))
              (is (= [proposal] (split/pending (:view trace) restored "initial")))))))))))

(defn- written-by [key writer]
  [:written {:row "initial" :text-hash "prior" :patterns [[key writer]]}])

(defn- save-writer! [options id key writer]
  (seed! options id (-> fixture/fresh
                        (assoc-in [:mission :entry :id] id)
                        (update :trail conj (written-by key writer)))))

(deftest a-copy-is-refused-and-named-on-the-next-question
  (let [n (atom 0)
        copy (fn [hash]
               (if (= 1 (swap! n inc))
                 (reply "writer" (merge (select-keys example/pattern [:square :cite])
                                        {:text-sha256 hash :pattern-id "press/copy" :title "A copy"
                                         :if "work" :however "delay" :because "clashes" :then "plan"}))
                 (writer-reply hash)))]
    (with-writing copy
      (fn [{:keys [options target calls]}]
        (let [result (entry/click! options)
              trail (get-in (saved options) ["a" :trail])
              first-answer (:answer (move-file result 2 "seats.edn"))
              question (get-in (nth (vec (posts calls)) 2) [2 :prompt])
              page (ending-page result)
              brief (briefing/page (briefing/read-clicks [(:directory result)]))
              layer (slurp (io/file (:directory result) "moves/3/layer-2.txt"))
              copy-file (io/file (:library-root options) "press/copy.flexiarg")]
          (is (= [:length-reached 4] ((juxt :kind :moves) result)))
          (is (= [:none-fits :rejected :written :fitted :length-reached] (mapv first trail)))
          (is (= [:rejected [:write-pattern "initial"] :copy (lifecycle/describe first-answer)]
                 (get trail 1)))
          (is (not (.exists copy-file)))
          (is (.isFile target))
          (is (= ["press/new" "press/old"] (mapv :id (:patterns (catalogue/read-library (:library-root options))))))
          (is (= [[:fit-row "initial"] [:write-pattern "initial"] [:write-pattern "initial"] [:fit-row "initial"]]
                 (mapv #(:action (move-file result % "record.edn")) [1 2 3 4])))
          (is (= "press/new" (get-in trail [3 1 :pattern 0])))
          (is (str/includes? question "press/copy. Their four parts equalled those of a pattern already in the library."))
          (is (not (str/includes? (get-in (second (posts calls)) [2 :prompt]) "press/copy")))
          (doseq [text [page brief layer]]
            (is (str/includes? text "the four parts of press/copy equalled those of a pattern already in the library"))
            (is (not (str/includes? text "wrote pattern press/copy"))))
          (is (:valid? (read-edn result "run-check.edn")))
          (when-let [dir (System/getProperty "copy.pages")]
            (spit (io/file dir "copy.txt") page)
            (spit (io/file dir "question.txt") question)))))))

(deftest the-view-uses-the-entire-key-and-every-saved-mission
  (with-click {}
    (fn [{:keys [options views]}]
      (save-writer! options "e" ["press" "older"] "reader")
      (save-writer! options "b" ["other" "other-v1"] "other-writer")
      (let [result (entry/click! options)
            library (:library (first @views))]
        (is (= :length-reached (:kind result)))
        (is (= [{:key ["press" "press-v1"] :writer nil
                 :parts {:if "A press is needed." :however "Jobs clash."
                         :because "Only one job can run at a time." :then "Arrange separate slots."}}
                {:key ["other" "other-v1"] :writer "other-writer" :parts {:if "Not in the prompt."}}]
               library))
        (is (= [[["press" "press-v1"] nil] [["other" "other-v1"] "other-writer"]]
               (get-in (read-edn result "decision.edn") [:view :library :listings])))))))

(deftest a-patterns-writer-cannot-judge-its-fit
  (doseq [id ["a" "e"]]
    (with-click {}
      (fn [{:keys [options calls]}]
        (let [key ["press" "press-v1"]
              _ (save-writer! options id key "reader")
              before (saved options)
              result (entry/click! options)
              conflict {:writer "reader" :pattern key}]
          (is (= [:no-verdict :same-seat conflict] ((juxt :kind :refusal :writer-judged) result)))
          (is (= ["writer"] (mapv #(get-in % [2 :agent-id]) (posts calls))))
          (is (= before (saved options)))
          (is (= conflict (:writer-judged (move-file result 1 "seats.edn"))))
          (doseq [text [(ending-page result) (briefing/page (briefing/read-clicks [(:directory result)]))
                        (slurp (io/file (:directory result) "moves/1/layer-2.txt"))]]
            (is (str/includes? text "reader wrote pattern press. The writer cannot judge its fit."))))))))

(deftest an-unknown-writer-stops-before-the-judge
  ;; C83: an old save that names no writer leaves mayJudge without an answer.
  (with-click {}
    (fn [{:keys [options calls]}]
      (let [missing [:missing-pattern-writer 0]
            result (with-redefs [lifecycle/may-judge? (constantly {:refusal missing})]
                     (entry/click! options))]
        (is (= [:no-verdict missing] ((juxt :kind :refusal) result)))
        (is (= ["writer"] (mapv #(get-in % [2 :agent-id]) (posts calls))))
        (is (empty? (saved options)))
        (is (str/includes? (ending-page result) "missing-pattern-writer"))))))

(deftest no-adequacy-question-on-a-refused-reader
  (let [missing {:refusal [:missing-pattern-writer 0]}
        key ["press" "press-v1"]
        place {:view {} :before {} :row {:id "a"} :action [:type-hole "a" key] :patterns []}
        ask (fn [] (#'entry/ask-adequacy! {} place {} "" {:judge "reader"}))]
    (with-redefs [jobs/adequacy! (fn [& _] (throw (AssertionError. "A seat was asked")))]
      (with-redefs [plan/catalogue (constantly missing)]
        (is (= missing (ask))))
      (with-redefs [plan/catalogue (constantly [[{:row-id "a" :pattern key} 1]])
                    lifecycle/full-note (constantly missing)]
        (is (= missing (ask))))
      (with-redefs [plan/catalogue (constantly [])]
        (is (= {:refusal :no-fit-in-hand} (ask)))))))

(deftest the-page-does-not-blame-the-judge-for-an-undecided-comparison
  (let [before {:mission {:rows [{:hole {:id "A9"}}]}}
        answer [:fill "Done" {} ["A1"] nil]
        say (fn [] (#'ending/assumption-error before [:attempt-fill "A9"] answer))]
    (with-redefs [lifecycle/assumed (constantly {:refusal [:unseparated-attempt "A1"]})]
      (is (= "Which holes this work may take for granted could not be told: [:unseparated-attempt \"A1\"]." (say))))
    (with-redefs [lifecycle/assumed (constantly [])]
      (is (= "The judge was to name no holes and named \"A1\"." (say))))
    (with-redefs [lifecycle/assumed (constantly ["A1"])]
      (is (nil? (say))))))

(deftest the-writer-cannot-judge-a-first-splits-fit
  (with-planned-split
    (fn [hash] [(reply "author" (assoc @#'review/first-answer :text-sha256 hash))])
    (fn [options calls]
      (save-writer! options "e" ["split" "split-v1"] "judge")
      (let [result (entry/click! options)]
        (is (= [:no-verdict :same-seat {:writer "judge" :pattern ["split" "split-v1"]}]
               ((juxt :kind :refusal :writer-judged) result)))
        (is (= ["author"] (list-posts calls)))
        (says? result "judge wrote pattern split. The writer cannot judge its fit.")))))

(deftest conflicting-writers-stop-before-any-seat
  (doseq [second-writer ["alice" "bob"]]
    (with-click {}
      (fn [{:keys [options calls]}]
        (let [key ["press" "press-v1"]
              _ (save-writer! options "e" key second-writer)
              _ (save-writer! options "b" key "alice")
              before (saved options)
              result (entry/click! (cond-> options (= second-writer "bob") (assoc :lister "lister")))
              brief (briefing/page (briefing/read-clicks [(:directory result)]))
              counted "1 click refused because saved missions name two writers for one pattern."]
          (is (= (= second-writer "bob") (str/includes? brief counted)))
          (if (= second-writer "alice")
            (do (is (= :length-reached (:kind result)))
                (is (= [key "alice"] (get-in (read-edn result "decision.edn") [:view :library :listings 0]))))
            (do (is (= [:no-verdict :two-writers key ["alice" "bob"]]
                       ((juxt :kind :refusal :pattern :writers) result)))
                (is (empty? (posts calls)))
                (is (= before (saved options)))
                (says? result "alice" "bob" "pattern press" "before asking any seat"))))))))

(deftest conflicting-writers-stop-before-a-question
  (with-click {}
    (fn [{:keys [options calls]}]
      (let [key ["press" "press-v1"]
            _ (save-writer! options "e" key "bob")
            _ (save-writer! options "b" key "alice")
            before (saved options)
            result (entry/click! (assoc options :reader "skimmer"))]
        (is (= [:no-verdict :two-writers key ["alice" "bob"]]
               ((juxt :kind :refusal :pattern :writers) result)))
        (is (empty? (posts calls)))
        (is (= before (saved options)))
        (is (not (.exists (io/file (:directory result) "skim.edn"))))
        (is (map? (read-edn result "costs-before.edn")))
        (is (str/starts-with? (page-of result "layer-1.txt") "Before choosing, the click asked 0 questions."))
        (says? result "alice" "bob" "pattern press" "before asking any seat")))))

(deftest a-saved-fit-by-the-writer-is-no-longer-in-hand
  (with-click {}
    (fn [{:keys [options views calls]}]
      (let [first-click (entry/click! options)
            fit (move-file first-click 1 "record.edn")
            [pattern statement] (get-in fit [:verdict 1 0])
            _ (save-writer! options "e" (:pattern pattern) "reader")
            again (entry/click! options)
            disk-view (:view (read-edn again "decision.edn"))
            view (first (filter (fn [v] (= disk-view (:view (#'entry/disk-decision {:view v})))) @views))]
        (is (some? view))
        (is (lifecycle/held-fit? (first @views) (:after fit) "initial" pattern statement))
        (is (not (lifecycle/held-fit? view (:after fit) "initial" pattern statement)))
        (is (= [] (lifecycle/fits-in-hand view (:after fit) (get-in fit [:after :mission :rows 0]))))
        (is (= [:fit-row "initial"] (:action (read-edn again "decision.edn"))))
        (is (= ["writer" "reader" "writer"] (mapv #(get-in % [2 :agent-id]) (posts calls))))))))

(deftest only-the-digest-of-ordered-parts-reaches-the-decision
  (with-click {}
    (fn [{:keys [options views]}]
      (let [result (entry/click! options)
            view (first @views)
            parts [["A press is needed." "Jobs clash." "Only one job can run at a time." "Arrange separate slots."]
                   ["Not in the prompt." nil nil nil]]
            expected {:listings [[["press" "press-v1"] nil] [["other" "other-v1"] nil]]
                      :parts-sha256 (host/sha256 (.getBytes (pr-str parts) "UTF-8"))}
            next (move-file result 1 "next.edn")]
        (is (= expected (get-in (read-edn result "decision.edn") [:view :library])
               (get-in (move-file result 1 "decision.edn") [:view :library])))
        (is (= (dissoc view :library) (dissoc (:view (read-edn result "decision.edn")) :library)))
        (is (not (contains? next :view)))
        (is (not (contains? (:decision next) :view)))
        (is (not (str/includes? (pr-str next) "A press is needed.")))
        (is (:valid? (read-edn result "run-check.edn")))))))


(deftest comparisons-are-historical-and-do-not-choose-a-move
  (with-two-facts {}
    (fn [{:keys [options input views]}]
      (let [result (entry/click! options)
            record (move-file result 1 "record.edn")
            state (:after record)
            fit (first (:trail state))
            note (get fit 1)
            row (lifecycle/find-row state "initial")
            disk (store/read-store (saved-dir options))
            view (first @views)
            supply (get-in disk [:patterns "a"])
            choices (for [comparison [#{false} #{} nil]
                          :let [saved (assoc-in state [:trail 0 3] comparison)]]
                      (do
                        (is (= [[note #{true}] [(get-in state [:trail 1 1]) #{true}]]
                               (lifecycle/in-hand-parts view saved row)))
                        (let [choice (whole/decide (assoc input :saved {"a" saved}
                                                         :view (constantly view)
                                                         :patterns (constantly supply)))
                              decision (get-in choice [:decision :decision])]
                          ;; The planner keeps two copies of its inputs for replay.
                          (is (= saved (:before choice) (:saved decision) (get-in decision [:plan :saved])))
                          (-> choice
                              (dissoc :before)
                              (assoc-in [:decision :decision :saved] state)
                              (assoc-in [:decision :decision :plan :saved] state)))))
            later (assoc-in state [:mission :stated] #{false})
            text (ending/entry-text (:before record) later fit)]
        (is (= (update state :trail into (keep :length-entry [result])) (get-in disk [:saved "a"])))
        (is (= [#{false} #{false}] (mapv fit-comparison (:trail state))))
        (is (= [:fit-row "initial"] (:action (first choices))))
        (is (apply = choices))
        (is (= #{true} (lifecycle/owed later row)))
        (is (str/includes? text "It leaves out: false."))
        (is (not (str/includes? text "Its statement is not put to a judge")))
        (doseq [page (split-pages result)]
          (is (= 2 (count (re-seq #"It leaves out: false\." page)))))))))

(deftest fit-comparison-lines
  (with-two-facts {:votes [:fits :fits] :alternative-gives [1 2]}
    (fn [{:keys [options]}]
      (let [result (entry/click! options)
            {:keys [before after]} (move-file result 1 "record.edn")
            fit (first (:trail after))
            unseen (assoc fit 3 nil)
            unknown-record (assoc-in (move-file result 1 "record.edn") [:after :trail 0] unseen)
            unknown (ending/page result before [{:record unknown-record :saved? true}])
            left "It leaves out: false. The click found this by comparing what the hole still owes with what the pattern gives. The judge was not asked. Its statement is not put to a judge while something is left out."
            full "Nothing the hole still owes is left out."]
        (is (= [#{false} #{}] (mapv fit-comparison (:trail after))))
        (is (str/includes? unknown "Not compared."))
        (is (= 1 (count (filter #{full} (str/split-lines unknown)))))
        (is (not (str/includes? unknown "It leaves out:")))
        (doseq [page (split-pages result)]
          (is (str/includes? page left))
          (is (str/includes? page full))
          (is (not (str/includes? page "The judge named as left out:"))))
        (when-let [dir (System/getProperty "fit.report")]
          (spit (io/file dir "lines.txt")
                (str/join "\n" [(last (str/split-lines (ending/entry-text before after fit)))
                                (last (str/split-lines (ending/entry-text before after (second (:trail after)))))
                                (last (str/split-lines (ending/entry-text before after unseen)))])))))))

(deftest negative-fits-do-not-announce-omissions
  (with-two-facts {:votes [:does-not :could-not-say]}
    (fn [{:keys [options]}]
      (let [result (entry/click! options)
            state (get (saved options) "a")]
        (is (= [#{false} #{false}] (mapv fit-comparison (butlast (:trail state)))))
        (is (= [:does-not :could-not-say] (mapv fit-verdict (butlast (:trail state)))))
        (doseq [page (split-pages result)]
          (is (str/includes? page "was judged not to fit."))
          (is (str/includes? page "the judge could not say whether it fits."))
          (is (not (str/includes? page "It leaves out:")))
          (is (not (str/includes? page "Nothing the hole still owes is left out."))))
        (when-let [dir (System/getProperty "fit.report")]
          (spit (io/file dir "negative.txt") (ending/entry-text nil state (first (butlast (:trail state))))))))))

(deftest checked-last-move-saves-length-without-changing-the-plan
  ;; SelectionFeasibilityClicks.LastMove.firstRun at 944b9ed128.
  (#'server/with-repo
   (fn [repo]
     (with-click {:last-move true :verdict :does-not
                  :fill {:artifact (select-keys repo [:repo :commit]) :value :recorded-mismatch}}
       (fn [{:keys [options views]}]
         (let [result (entry/click! (assoc options :length 4))
               records (mapv #(move-file result % "record.edn") [1 2 3 4])
               final (last records)
               before-end (working-after records)
               length-end [:length-reached 4 true true [] false]
               disk (get (saved options) "a")
               next-choice (:decision (move-file result 4 "next.edn"))]
           (is (= [[:fit-row "initial"] [:fit-row "initial"] [:type-hole "initial" ["other" "other-v1"]]
                   [:attempt-fill "initial"]] (mapv :action records)))
           (is (:valid? (read-edn result "run-check.edn")))
           (is (= length-end (:length-entry result) (:length-entry (read-edn result "ending.edn"))))
           (is (= (update (table/persisted before-end) :trail conj length-end) disk))
           (is (not-any? #(= :length-reached (first %)) (:trail before-end)))
           (is (= (mapv (comp table/persisted :after) (butlast records))
                  (mapv (comp table/persisted :before) (rest records))))
           (is (= next-choice (whole/plan before-end (first @views) (:patterns final))))
           (let [after-end (assoc disk :current (:current before-end))
                 planned (whole/plan after-end (first @views) (:patterns final))]
             (is (= after-end (get-in planned [:decision :saved]) (get-in planned [:decision :plan :saved])))
             (is (= next-choice (-> planned
                                    (assoc-in [:decision :saved] before-end)
                                    (assoc-in [:decision :plan :saved] before-end)))))
           (let [page (page-of result "last-choice" "layer-2.txt")]
             (is (str/includes? page "Every plan was compared"))
             (is (str/ends-with? page (steps/page (plan-page/steps next-choice)))))
           (doseq [text (split-pages result)]
             (is (str/includes? text "This ending does not count as a failure of the mission.")))))))))

(deftest an-empty-length-counts-and-no-mission-is-chosen-next
  ;; WithoutResult.emptyWrites at 944b9ed128.
  (with-writing writer-reply
    (fn [{:keys [options calls]}]
      (let [read-field readings/read-input!]
        (with-redefs [readings/read-input!
                      (fn [paths saves]
                        (assoc-in (read-field paths saves) [:raw :roster 2 :in-scope] false))
                      lifecycle/additions (constantly [])]
          (let [result (entry/click! (assoc options :length 4))
                entry [:length-reached 4 false false [] false]
                state (get (saved options) "a")
                sent (count (posts calls))
                again (entry/click! options)]
            (is (= [:none-fits :rejected :rejected :rejected :length-reached] (mapv first (:trail state))))
            (is (= entry (peek (:trail state)) (:length-entry result)))
            (is (= 2/11 (:chance (feasibility/from-save state))))
            (is (= :no-mission (:kind again)))
            (is (= :stop-the-line (:class (read-edn result "close.edn"))))
            (is (nil? (:class (read-edn again "close.edn"))))
            (is (= sent (count (posts calls))))
            (doseq [text (split-pages result)]
              (is (str/includes? text "This ending counts as one failed click of this mission.")))
            (when-let [dir (System/getProperty "length.report")]
              (spit (io/file dir "counted.txt") (ending-page result)))))))))

(deftest the-written-pattern-gives-one-free-ending
  ;; WholeClick.oneInARow. Writing leaves work for the next click. Its fit
  ;; leaves work too, but the prior bare ending has already spent the grace.
  (with-writing writer-reply
    (fn [{:keys [options]}]
      (let [written (entry/click! (assoc options :length 2))
            first-end (:length-entry written)
            after-write (get (saved options) "a")
            fitted (entry/click! (assoc options :length 1))
            second-end (:length-entry fitted)
            after-fit (get (saved options) "a")]
        (is (= [:length-reached 2 false false] (vec (take 4 first-end))))
        (is (= [:length-reached 1 false false] (vec (take 4 second-end))))
        (is (= :written (get-in first-end [4 0 0])))
        (is (= :fitted (get-in second-end [4 0 0])))
        (is (= [false true] [(get first-end 5) (get second-end 5)]))
        (is (nil? (:class (read-edn written "close.edn"))))
        (is (= :stop-the-line (:class (read-edn fitted "close.edn"))))
        (is (= [2/3 2/11] (mapv (comp :chance feasibility/from-save) [after-write after-fit])))
        (doseq [text (split-pages written)]
          (is (str/includes? text "The one free ending is a provisional rule."))
          (is (str/includes? text "was written for the hole")))
        (doseq [text (split-pages fitted)]
          (is (str/includes? text "The one free ending was already used.")))
        (when-let [dir (System/getProperty "length.report")]
          (spit (io/file dir "free.txt") (ending-page written)))))))

(deftest refused-length-save-is-never-told-as-counted
  (doseq [bad-check? [true false]]
    (with-click {}
      (fn [{:keys [options]}]
        (let [write store/write!
              result (if bad-check?
                       (with-redefs [whole/check (constantly {:valid? false :failures #{:test}})]
                         (entry/click! options))
                       (with-redefs [store/write!
                                     (fn [dir previous result]
                                       (if (= :length-reached (get-in result [:record :after :trail
                                                                            (count (get-in previous [:saved "a" :trail])) 0]))
                                         {:refusal :test :status :refused :file "a.edn" :entry 1}
                                         (write dir previous result)))]
                         (entry/click! options)))]
          (is (= [:refused :length-reached] ((juxt :kind :ended) result)))
          (is (= (when-not bad-check? 1) (:entry result)))
          (is (= (:after (move-file result 1 "record.edn")) (get (saved options) "a")))
          (is (contains? result :length-entry))
          (is (nil? (:length-entry result)))
          (doseq [text (split-pages result)]
            (is (str/includes? text "This ending was not saved."))
            (is (not (str/includes? text "counts as")))))))))

(deftest operator-answers-reset-only-the-next-previous-flag-on-yes
  (doseq [yes? [false true]]
    (with-click {}
      (fn [{:keys [options calls]}]
        (let [initial (entry/click! (assoc options :length 0))
              state (get (saved options) "a")
              answered (lifecycle/answer state 0 "Answer" "note" yes?)
              dir (saved-dir options)]
          (is (= [[:length-reached 0 false false [] false]] (:trail state)))
          (is (= (:length-entry initial) (peek (:trail state))))
          (is (= :operator-answer (first (peek (:trail answered)))))
          (is (= :written (:status (store/write! dir (store/read-store dir) (#'disk/work answered)))))
          (let [again (resume-local-work (assoc options :length 0))
                last-entry (peek (get-in (saved options) ["a" :trail]))]
            (is (= [:length-reached 0 false false [] (not yes?)] last-entry (:length-entry again)))
            (is (empty? @calls))))))))

(deftest typing-alone-makes-the-length-ending-neutral
  (with-click {}
    (fn [{:keys [options]}]
      (let [result (entry/click! (assoc options :length 2))]
        (is (= [:length-reached 2 true false [] false] (:length-entry result)))
        (doseq [text (split-pages result)]
          (is (str/includes? text "This ending does not count as a failure of the mission.")))))))

(def ^:private budget-sentence
  "The mission has used its spare items. This draft needs more, so it was refused.")

(def ^:private ancestor-sentence
  "A part would deliver exactly what a hole above it was to deliver. That is not allowed.")

(deftest budget-refusal-is-recorded-and-the-planner-asks-again
  ;; LifecycleLemmaNames.budgetRefusal, asksAgain. Use the planner and the
  ;; actual move writer with the supplied Lean reply.
  (#'disk/with-directory
    (fn [root]
      (let [saved-dir (io/file (str root) "saved")
            missed (split-example/lemma-miss (split-example/lemma-start #{0}))
            proposal (split-example/lemma-inner missed)
            reply [:proposals [(split/draft proposal)]]
            view (split-example/lemma-view proposal)
            decision (whole/plan missed view [])
            action [:ask-split "L"]
            choice {:before missed :action action :decision decision :row {:id "a"} :view view :patterns []}
            stepped (whole/step missed view decision reply)
            move-path (.resolve root "moves/1")
            ending {:kind :length-reached :length 1 :mission "a" :action action :directory (str root)}]
        (is (= action (:action decision)))
        (is (= :written (:status (store/write! saved-dir {} (#'disk/work missed)))))
        (.mkdirs (.toFile move-path))
        (let [receipt (whole/receipt-for action ["budget/1" [:whole :low]])
              measured (whole/after-receipt (table/initial-costs) stepped receipt)]
          (#'entry/save-step! move-path (volatile! nil)
                             (assoc (store/read-store saved-dir) :saved-dir saved-dir)
                             choice reply stepped measured))
        (#'entry/write-edn! root "ending.edn" ending)
        (#'entry/write-edn! root "decision.edn" (dissoc choice :view))
        (let [actual (get-in (store/read-store saved-dir) [:saved "a"])
              move (move-file ending 1 "record.edn")
              page (ending/read-page (str root))
              morning (briefing/page (briefing/read-clicks [(str root)]))]
          (is (= {:valid? true :failures #{}} (move-file ending 1 "check.edn")))
          (is (= [:too-many-names] (:limit-words move)))
          (is (= [:rejected action :too-many-names reply] (peek (:trail actual))))
          (is (= (:after move) actual))
          (is (= action (:action (whole/plan actual view []))))
          (doseq [text [page morning]]
            (is (= 1 (count (filter #{budget-sentence} (str/split-lines text)))))
            (is (not (str/includes? text "the division adds more new items"))))
          (is (str/includes? morning "a had 1 draft refused for adding too many new items."))
          (when-let [dir (System/getProperty "limits.report")]
            (spit (io/file dir "refused.txt") page)))))))

(deftest division-refusals-use-all-the-limits-at-the-move
  (let [start (split-example/lemma-start #{0})
        missed (split-example/lemma-miss start)
        draft (split/draft (split-example/lemma-inner missed))
        action [:ask-split "L"]
        ancestor (assoc-in draft [:parts 1 :goal] #{0})
        without-extra (assoc-in ancestor [:parts 0 :goal] #{1})
        original (:saved start)
        outer (split-example/lemma-outer start)
        earlier-draft (-> draft
                          (assoc :parent (lifecycle/find-row original "initial"))
                          (assoc-in [:parts 1 :goal] #{0}))
        earlier-ask [:ask-split "initial"]
        entry (split/ask-reply (split-example/lemma-view outer) original "initial" [earlier-draft])
        rejected-save (update original :trail conj entry)
        later (:saved (split/split-row {:saved rejected-save} outer))
        record {:action earlier-ask :before original :after rejected-save
                :limit-words (split/limit-words original entry)}
        text (ending/page {:mission "a" :kind :length-reached :length 2 :action action}
                          original [{:record record :saved? true}
                                    {:record {:action [:split-by "initial" (:name outer)]
                                              :before (:after record) :after later}
                                     :saved? true}])]
    (doseq [[p want] [[ancestor [budget-sentence ancestor-sentence]]
                      [without-extra [ancestor-sentence]]]]
      (let [rejected [:rejected action :invalid-drafts [:proposals [p]]]
            text (ending/entry-text missed (update missed :trail conj rejected) rejected)]
        (is (= want (filterv #{budget-sentence ancestor-sentence} (str/split-lines text))))))
    (let [review [:rejected [:split-by "L" "inner"] :invalid-split
                  [:review (assoc-in (split-example/lemma-inner missed) [:parts 1 :goal] #{0})]]]
      (is (= [budget-sentence ancestor-sentence]
             (filterv #{budget-sentence ancestor-sentence}
                      (str/split-lines (ending/entry-text missed missed review))))))
    (is (= [:rejected earlier-ask :invalid-drafts [:proposals [earlier-draft]]] entry))
    (is (:accepted (peek (:splits later))))
    (is (= [] (:limit-words record)))
    (is (= [:too-many-names] (split/limit-words later entry)))
    (is (not (str/includes? (ending/entry-text original later entry) budget-sentence)))
    (is (str/includes? text "The click refused the draft because"))
    (is (not (str/includes? text budget-sentence)))
    (is (not (str/includes? text ancestor-sentence)))))

(deftest pending-drafts-are-told-once-at-the-ending
  (let [drafts (split/pending moves/written-view moves/drafted "initial")
        hash (:text-hash moves/written-view)
        items (mapv (fn [draft] [:draft "initial" hash (:name draft)]) drafts)
        waiting (str "The division " (pr-str (:name (first drafts))) " of the hole \"initial\" has not been reviewed.")
        state {:last moves/drafted :view moves/written-view}
        endings [{:mission "a" :kind :returned :reasons []}
                 {:mission "a" :kind :length-reached :action moves/review :length 1
                  :length-entry [:length-reached 1 false false items false]}
                 {:mission "a" :kind :length-reached :action moves/review :length 1
                  :length-entry [:length-reached 1 false false items true]}]]
    (is (= 1 (count drafts)))
    (doseq [result endings]
      (let [result (#'entry/with-waiting-drafts result state)
            page (ending/page result moves/drafted [])
            morning (briefing/page {:clicks [{:directory "example" :ending result}]})]
        (is (= items (:pending-drafts result)))
        (doseq [text [page morning]]
          (is (= 1 (count (filter #{waiting} (str/split-lines text))))))))
    (is (nil? (:pending-drafts (#'entry/with-waiting-drafts (first endings)
                                                        (assoc state :last moves/accepted)))))
    (let [move {:record {:before moves/sent :after moves/drafted}
                :write {:status :written}}
          click {:decision {:row {:id "a"}} :moves [move]}]
      (is (:drafted? (briefing/changes (assoc click :ending {:pending-drafts items}))))
      (is (false? (:drafted? (briefing/changes (assoc click :ending {:pending-drafts []}))))))))

(deftest a-budget-refusal-asks-the-seat-again
  (let [answer (assoc @#'review/first-answer
                      :name "inner"
                      :square {:if #{"L"} :however #{"L"} :because #{"L"}}
                      :cite {"L" {:text 1 :words "Name"}}
                      :parts [{:id "L1" :statement "L1" :delivers :new :who :seat :needs []}
                              {:id "stepL" :statement "L using L1" :delivers [1] :who :seat :needs ["L1"]}])
        drafter (assoc (reply "author" answer) :job-id "limit-draft")
        judge (assoc @#'server/first-judge-job :job-id "limit-judge")
        again (assoc drafter :job-id "limit-draft-again")]
    (with-split-seats [drafter judge again (assoc judge :job-id "limit-judge-again")] {}
      (fn [{:keys [before view]} ask calls]
        (let [start (split-example/lemma-start #{"T"})
              outer (assoc-in (split-example/lemma-outer start) [:parts 0 :goal] #{"L"})
              installed (:saved (split/split-row start outer))
              old-reading (get-in start [:saved :mission :rows 0 :hole :place :reading])
              reading (get-in before [:mission :rows 0 :hole :place :reading])
              pinned (->> installed
                          (walk/postwalk-replace {old-reading reading})
                          (walk/postwalk-replace {"hash" (:text-hash view)}))
              missed (lifecycle/apply view pinned [:attempt-fill "L"]
                                      [:not-done {:row "L" :worker "worker" :receipt "first"
                                                  :statement "L" :reason "Need L1" :assumptions []}])
              request [:ask-split "L"]
              first-ask (ask missed request)
              after (:saved first-ask)]
          (is (= #{"L"} (split/reserved-names missed)))
          (when (is (map? after) (pr-str (select-keys (:answer first-ask) [:kind :role :refusal :reason])))
            (is (split/ask-now? view after (lifecycle/find-row after "L")))
            (let [second-ask (ask after request)
                  questions (split-posts calls)]
              (doseq [result [first-ask second-ask]]
                (let [proposal (get-in result [:answer :proposal])]
                  (is (split/proposal? proposal))
                  (is (= [:rejected request :too-many-names [:proposals [proposal]]]
                         (peek (get-in result [:saved :trail]))))))
              (is (= ["author" "judge" "author" "judge"] (mapv :agent-id questions)))
              (is (= (:prompt (first questions)) (:prompt (nth questions 2)))))))))))

(deftest an-answer-after-length-restarts-the-same-typed-work
  ;; SelectionFeasibilityClicks.Answer.LastMove.afterLength and attemptAgain.
  ;; An answer's help is recorded once, also when its first write was lost.
  (doseq [lost? [false true]]
    (#'server/with-repo
      (fn [{:keys [repo commit detached]}]
        (with-click {:last-move true :verdict :does-not
                     :fill [{:artifact {:repo repo :commit commit} :value :recorded-mismatch}
                            {:artifact {:repo repo :commit detached} :value :passing-witness}]}
          (fn [{:keys [options]}]
            (let [first-click (entry/click! (assoc options :length 4))
                  before (get (saved options) "a")
                  words "The checker can now be run."
                  receipt "operator receipt"
                  msg [:operator-answer 4 words receipt true ["initial"]]
                  root (:root options)
                  machine {:costs (:value (ledger/read-costs root))
                           :preferences (:value (ledger/read-preferences root))}
                  page (briefing/page (assoc (briefing/read-clicks [(:directory first-click)])
                                             :machine machine))
                  notice (str "a, saved entry 4. A yes would restore \"initial\" from 1/10 to 1/2. "
                              "The mission's chance of useful work is 2/11 now and would be 2/3 after a yes.")]
              (is (= [:length-reached 4 true true [] false] (peek (:trail before))))
              (is (= 1/10 (lifecycle/prior before [:attempt-fill "initial"])))
              (is (= 2/11 (:chance (feasibility/from-save before))))
              (is (str/includes? page (str "The machine goes on without an answer.\n\n" notice)))
              (when-let [dir (System/getProperty "answer.report")]
                (spit (io/file dir "paragraph.txt") (str "The machine goes on without an answer.\n\n" notice "\n")))
              (is (= (cond-> {:status :written :file "a.edn" :restored ["initial"]}
                       lost? (assoc :occasion-refusal :fixture))
                     (if lost?
                       (with-redefs [occasions/write-occasion! (constantly {:status :refused :refusal :fixture})]
                         (operator-answer/write! (:root options) "a" 4 words receipt true nil))
                       (operator-answer/write! (:root options) "a" 4 words receipt true nil))))
              (let [after (get (saved options) "a")]
                (is (= msg (peek (:trail after))))
                (is (= 1/2 (lifecycle/prior after [:attempt-fill "initial"])))
                (is (= 2/3 (:chance (feasibility/from-save after))))
                (let [initial (move-file first-click 4 "occasions.edn")
                      again (entry/click! options)
                      log (:log (move-file again 1 "occasions.edn"))
                      work (filterv #(= :work (get-in % [:need :kind])) (occasion-record/openings log))
                      helped (filterv #(= :helped (first %)) log)
                      clicked (ledger/instant-number (.getName (io/file (:directory again))))
                      request (get-in (move-file again 1 "seats.edn") [:record :work :request])]
                  (is (= :delivered (:kind again)))
                  (is (= 1 (count work)))
                  (is (= [[receipt :unknown (get (first work) :id)]]
                         (mapv (fn [e] ((juxt :receipt :use :id) (get e 1))) helped)))
                  (is (= lost? (= clicked (get-in helped [0 1 :date]))))
                  (is (= 7 (:trail (move-file again 1 "occasions.edn"))))
                  (is (= (first work)
                         (last (occasion-record/openings (:log initial)))))
                  (is (= [:done :unknown]
                         ((juxt first last) (get-in (peek log) [1 :disposition]))))
                  (is (= [:attempt-fill "initial"] (:action (move-file again 1 "record.edn"))))
                  (is (= [(get-in before [:trail 3]) msg] (:history request)))
                  (is (< -1 (str/index-of (:prompt request) commit)
                            (str/index-of (:prompt request) words)))
                  (is (:valid? (read-edn again "run-check.edn"))))))))))))

(deftest a-skim-preamble-still-allows-the-first-list
  ;; LifecycleClick.begun and resumeOn at 27417f110c.
  (doseq [kind [:skim :skim-and-answer :empty]]
    (with-list-click (list-jobs [:settled])
      (fn [{:keys [options calls input]}]
        (let [reading ((:text input) "a")
              hash (:content-sha256 reading)
              fresh (assoc-in fixture/fresh [:mission :rows 0 :hole :place :reading] reading)
              view {:text example/text :text-hash hash}
              pre-read (skim/save-reading fresh view (skim-example/skim-reply hash) skim-example/layer-one)
              before (case kind
                       :skim pre-read
                       :skim-and-answer (lifecycle/append-passive pre-read [:operator-answer 0 "No" "operator" false []])
                       :empty fresh)]
          (is (= (= :empty kind) (lifecycle/begun? before)))
          (is (= :written (:status (store/write! (saved-dir options) {} (#'disk/work before)))))
          (let [result (entry/click! options)
                state (get (saved options) "a")
                first-move (move-file result 1 "record.edn")
                list-index (count (:trail before))]
            (is (= :length-reached (:kind result)))
            (is (= {:valid? true :failures #{}} (read-edn result "run-check.edn")))
            (if (= :empty kind)
              (do (is (= ["writer" "reader"] (list-posts calls)))
                  (is (= :no-list (:list-issue result)))
                  (is (not (contains? (filenames (:directory result)) "conditions.edn"))))
              (do (is (= ["lister" "reader" "writer" "reader"] (list-posts calls)))
                  (is (= [:judged-list nil] [(get-in result [:conditions :kind]) (:list-issue result)]))
                  (is (= :conditions (get-in state [:trail list-index 0])))
                  (is (= :conditions (get-in first-move [:before :trail list-index 0])))
                  (is (= (:trail before) (vec (take list-index (:trail state)))))
                  (is (str/includes? (ending-page result) "This mission starts from a list of 3 conditions"))
                  (is (not (str/includes? (ending-page result) "Earlier clicks had already saved")))))))))))

(deftest measured-first-click-saves-the-mission-and-the-table
  ;; WholeClickDelivered.Example.Measured.actualFirst. The loopback worker
  ;; and judge use the existing 31,985-token example with caller limits.
  (with-run :passing-witness
    (fn [{:keys [options]}]
      (let [result (entry/click! (assoc options :length 4 :low 8000 :medium 24000))
            directory (.getName (io/file (:directory result)))
            records (mapv #(move-file result % "record.edn") [1 2 3])
            receipts (mapv :receipt records)
            seed (table/initial-costs)
            expected (-> seed
                         (assoc :seen (set (map #(str directory "/" %) [1 2 3])))
                         (update-in [:counts :fit-row :low] inc)
                         (update-in [:counts :type-hole :low] inc)
                         (update-in [:counts :attempt-fill :high] inc))
            after (get (saved options) "a")]
        (is (= [:delivered 3] ((juxt :kind :moves) result)))
        (is (= seed (read-edn result "costs-before.edn")))
        (is (= [{:id (str directory "/1") :kind :fit-row :mark [:whole :low]}
                {:id (str directory "/2") :kind :type-hole :mark [:whole :low]}
                {:id (str directory "/3") :kind :attempt-fill :mark [:whole :high]}] receipts))
        (is (= expected (table/carry-costs seed receipts) (:value (ledger/read-costs (:root options)))))
        (is (not (contains? (:before (first records)) :current)))
        (is (= {:costs (:counts (table/update-costs seed (first receipts))) :learned nil} (get-in records [1 :before :current])))
        (is (= {:costs (:counts (table/carry-costs seed (subvec receipts 0 2))) :learned nil} (get-in records [2 :before :current])))
        (is (= (table/persisted (:after (last records))) after))
        (is (not (contains? after :current)))
        (is (lifecycle/delivered after))
        (is (not (contains? result :wait)))
        (is (:valid? (read-edn result "run-check.edn")))
        (doseq [text (split-pages result)]
          (is (str/includes? text "This step cost 31985 tokens (high).")))))))

(deftest a-partially-measured-delivery-stops-after-saving
  (#'server/with-repo
    (fn [repo]
      (with-click {:fill {:artifact (select-keys repo [:repo :commit]) :value :passing-witness}
                   :missing-jobs #{"job-judge"}}
        (fn [{:keys [options]}]
          (let [result (entry/click! (assoc options :length 4))
                state (get (saved options) "a")
                records (mapv #(move-file result % "record.edn") [1 2 3])
                receipts (mapv :receipt records)
                seed (table/initial-costs)
                before (table/carry-costs seed (subvec receipts 0 2))
                after (table/carry-costs seed receipts)
                book (:value (ledger/read-preferences (:root options)))]
            (is (= [:unmeasured 3 [:incomplete :low ["job-judge"]]]
                   ((juxt :kind :moves :mark) result)))
            (is (= (:mark result) (get-in receipts [2 :mark])))
            (is (= (:counts before) (:counts after)))
            (is (= [1 0] ((juxt :partial :unknown) after)))
            (is (lifecycle/delivered state))
            (is (= 1 (:unmeasured-attempts book)))
            (is (= (set (map :id receipts)) (get-in book [:lower :seen])))
            (is (empty? (get-in book [:lower :history])))
            (is (some? (:class (read-edn result "close.edn"))))
            (is (= (table/persisted (:after (last records))) state))
            (is (= :written (:status (move-file result 3 "write.edn"))))
            (is (not (contains? result :wait)))
            (is (:valid? (read-edn result "run-check.edn")))
            (doseq [text (split-pages result)]
              (is (str/includes? text "7993 tokens were counted; the cost of job-judge could not be measured."))
              (is (str/includes? text "The work was saved. The click stopped because the cost of job-judge could not be measured.")))
            (is (str/includes? (second (split-pages result)) "1 of those delivered the mission."))
            (is (str/includes? (second (split-pages result)) "Tokens: at least 8293."))
            (is (str/includes? (second (split-pages result)) "Part is unknown: the seat reported no token count"))))))))

(deftest a-cut-saves-the-answered-step-only
  (doseq [[missing n action tag] [[#{"job-writer" "job-reader-0"} 1 :fit-row :fitted]
                                  [#{"job-reader"} 2 :type-hole :typing]]]
    (with-click {:missing-jobs missing}
      (fn [{:keys [options]}]
        (let [result (entry/click! (assoc options :length 4))
              record (move-file result n "record.edn")
              state (get (saved options) "a")
              receipt (:receipt record)
              costs (table/update-costs (table/initial-costs) receipt)]
          (is (= [:unmeasured n] ((juxt :kind :moves) result)))
          (is (= action (:kind receipt)))
          (is (= :unknown (first (:mark receipt))))
          (is (= 1 (:unknown costs)))
          (is (= (:counts (table/initial-costs)) (:counts costs)))
          (is (= tag (first (peek (:trail state)))))
          (is (= (table/persisted (:after record)) state))
          (is (not (contains? result :wait)))
          (is (:valid? (read-edn result "run-check.edn")))))))
  (with-writing (with-meta writer-reply {:missing-jobs #{"job-1"}})
    (fn [{:keys [options target]}]
      (let [result (entry/click! options)]
        (is (= [:unmeasured 2] ((juxt :kind :moves) result)))
        (is (= :written (first (peek (get-in (saved options) ["a" :trail])))))
        (is (.isFile target))
        (is (:valid? (read-edn result "run-check.edn"))))))
  (with-planned-split [(dissoc @#'server/first-draft-job :usage) @#'server/first-judge-job]
    (fn [options _]
      (let [result (entry/click! (assoc options :length 4))]
        (is (= [:unmeasured 1] ((juxt :kind :moves) result)))
        (is (= :proposals (first (peek (get-in (saved options) ["a" :trail])))))
        (is (:valid? (read-edn result "run-check.edn")))))))

(deftest only-a-return-has-a-wait-receipt
  (with-run :not-done
    (fn [{:keys [options]}]
      (let [result (entry/click! (assoc options :length 5))
            worker (move-file result 3 "record.edn")]
        (is (= :returned (:kind result)))
        (is (= [:whole :low] (get-in worker [:receipt :mark])))
        (is (= {:id (str (.getName (io/file (:directory result))) "/wait")
                :kind :stop :mark [:whole :low]} (:wait result)))
        (is (= (:wait result) (:wait (read-edn result "ending.edn"))
               (:receipt (read-edn result "wait.edn"))))
        (is (= (get (saved options) "a") (:after (read-edn result "wait.edn"))))
        (is (contains? (:seen (:value (ledger/read-costs (:root options)))) (get-in result [:wait :id])))
        (is (:valid? (read-edn result "run-check.edn"))))))
  (with-click {}
    (fn [{:keys [options]}]
      (let [result (entry/click! options)]
        (is (= :length-reached (:kind result)))
        (is (not (contains? result :wait)))))))

(deftest malformed-measurements-refuse-before-any-write
  (with-click {}
    (fn [{:keys [options]}]
      (with-redefs [cost/mark (constantly [:whole :invalid])]
        (let [result (entry/click! options)]
          (is (= [:outside-lean :invalid-receipt] ((juxt :kind :reason) result)))
          (is (empty? (saved options)))
          (is (not (.exists (io/file (:directory result) "moves/1/write.edn")))))))))

(deftest changing-the-first-receipt-breaks-replay
  (with-click {}
    (fn [{:keys [options]}]
      (let [check whole/check]
        (with-redefs [whole/check
                      (fn [input n result]
                        (check input n (assoc-in result [:record :trace :moves 0 :receipt :mark] [:whole :high])))]
          (let [result (entry/click! (assoc options :length 2))]
            (is (= [:refused :invalid-run-check] ((juxt :kind :refusal) result)))
            (is (false? (:valid? (read-edn result "run-check.edn"))))))))))

(deftest a-high-attempt-changes-the-next-hole-score
  ;; A9 starts at 3/5 and needs A1. Its high-cost pass leaves A1 at
  ;; 1/2, so the two scores are for the same hole and the same belief.
  ;; 2.105226 and 2.166739 are the scores under the starting preference.
  ;; The pass also teaches: LifecyclePreferenceShift.scores at 58c9dbb474 adds
  ;; log(11/10) - m log(73/40), with m = 1/2 * (5/42 + 1)/11 the predicted
  ;; mass of a pass at high cost and 40/33 that cell's starting count.
  (with-overlap 3/5 [{:value :passing-witness :assumed ["A1"]}]
    (fn [options _]
      (let [result (entry/click! (assoc options :length 1 :low 8000 :medium 24000))
            choice (read-edn result "decision.edn")
            next (move-file result 1 "next.edn")
            record (move-file result 1 "record.edn")
            trial (fn [decision] (get-in decision [:decision :decision :hole]))
            score (fn [decision] (some #(when (= [:attempt-fill "A1"] (:action %)) (:g %))
                                       (:actions (trial decision))))]
        (is (= [:attempt-fill "A9"] (:action record)))
        (is (= [:whole :high] (get-in record [:receipt :mark])))
        (is (= [:attempt-fill "A1"] (:action next)))
        (is (= 1/2 (:prior next)))
        (doseq [[decision expected] [[choice 2.105226]
                                     [next (+ 2.166739 (- (Math/log 11/10) (* 47/924 (Math/log 73/40))))]]]
          (let [{:keys [lo hi]} (score decision)]
            (is (and lo hi (<= (- expected 1e-6) (double lo) (double hi) (+ expected 1e-6))))))
        (is (:valid? (read-edn result "run-check.edn")))))))

(deftest a-cut-follows-the-write
  (with-click {:missing-jobs #{"job-writer" "job-reader-0"}}
    (fn [{:keys [options]}]
      (let [result (entry/click! options)
            state (get (saved options) "a")]
        (is (= :unmeasured (:kind result)))
        (is (= [:fitted] (mapv first (:trail state))))
        (is (.isFile (io/file (:directory result) "moves/1/write.edn")))))))

(deftest two-moves-never-save-the-current-table
  (with-click {}
    (fn [{:keys [options]}]
      (let [result (entry/click! (assoc options :length 2))
            state (get (saved options) "a")
            record (move-file result 2 "record.edn")]
        (is (= :length-reached (:kind result)))
        (is (= [:fitted :typing :length-reached] (mapv first (:trail state))))
        (is (contains? (:before record) :current))
        (is (not (contains? state :current)))
        (is (= :written (:status (move-file result 2 "write.edn"))))))))

(deftest a-review-cut-keeps-the-save-and-asks-nothing-more
  ;; The loopback seats have no answer for any move beyond the review.
  (with-planned-split (unmeasured-review-jobs @#'review/report)
    (fn [options calls]
      (let [result (entry/click! (assoc options :length 4))
            state (get (saved options) "a")]
        (is (= [:unmeasured 2] ((juxt :kind :moves) result)))
        (is (true? (get-in state [:splits 0 :accepted])))
        (is (.isFile (io/file (:directory result) "moves/2/write.edn")))
        (is (not (.exists (io/file (:directory result) "moves/3"))))
        (is (= ["author" "judge" "judge"] (list-posts calls)))))))

(defn- cost-path [options]
  (io/file (:root options) "costs.edn"))

(defn- recorded-costs [options]
  (:value (ledger/read-costs (:root options))))

(deftest a-written-mission-precedes-its-costs
  (with-click {}
    (fn [{:keys [options]}]
      (let [publish ledger/write-costs!
            seen (atom [])]
        (with-redefs [ledger/write-costs! (fn [root previous next]
                                           (when previous
                                             (let [dir (first (.listFiles (io/file root "clicks")))]
                                             (swap! seen conj [(mapv first (get-in (saved options) ["a" :trail]))
                                                               (.isFile (io/file dir "moves/1/record.edn"))
                                                               (.isFile (io/file dir "moves/1/write.edn"))
                                                               previous])))
                                           (publish root previous next))]
          (let [result (entry/click! options)]
            (is (= :length-reached (:kind result)))
            (is (= [[[:fitted] true true (table/initial-costs)]] @seen))
            (is (= (table/update-costs (table/initial-costs) (:receipt (move-file result 1 "record.edn")))
                   (recorded-costs options)))))))))

(deftest a-rejected-move-still-counts
  (with-retry [{:value :not-done} {:value :not-done}]
    (fn [{:keys [options]}]
      (let [result (entry/click! (assoc options :length 2))
            receipts (mapv #(:receipt (move-file result % "record.edn")) [1 2])
            saved-costs (recorded-costs options)
            book (:value (ledger/read-preferences (:root options)))]
        (is (= :reused-receipt (get (peek (pop (get-in (saved options) ["a" :trail]))) 2)))
        (is (= [:attempt-fill :attempt-fill] (mapv :kind receipts)))
        (is (= (table/carry-costs (table/initial-costs) receipts) saved-costs))
        (is (= 2 (count (:seen saved-costs))))
        (is (= (set (map :id receipts)) (get-in book [:lower :seen])))
        (is (empty? (get-in book [:lower :history])))))))

(deftest a-cost-refusal-precedes-the-field-and-seats
  (doseq [[text reason] [["{" :edn] ["{}" :invalid-cost-table]]]
    (with-click {}
      (fn [{:keys [options reads calls]}]
        (spit (cost-path options) text)
        (let [result (entry/click! options)]
          (is (= [:refused :costs reason] ((juxt :kind :refusal :reason) result)))
          (is (empty? @reads))
          (is (empty? @calls))
          (is (not (.exists (io/file (:directory result) "decision.edn"))))
          (is (= text (slurp (cost-path options))))
          (says? result "cost table could not be read")))))
  (with-click {}
    (fn [{:keys [options reads calls]}]
      (let [one (entry/click! options)
            prior (saved options)
            sent (count @calls)]
        (is (= :length-reached (:kind one)))
        (is (.delete (cost-path options)))
        (let [result (entry/click! options)]
          (is (= [:refused :costs :missing] ((juxt :kind :refusal :reason) result)))
          (is (= 1 (count @reads)))
          (is (= sent (count @calls)))
          (is (= prior (saved options)))
          (is (not (.exists (cost-path options))))
          (is (not (.exists (io/file (:directory result) "decision.edn")))))))))

(deftest a-refused-table-write-leaves-the-mission-for-recovery
  (with-click {}
    (fn [{:keys [options calls]}]
      (let [publish ledger/write-costs!
            other (table/update-costs (table/initial-costs) {:id "other" :kind :stop :mark [:whole :low]})
            result (with-redefs [ledger/write-costs!
                                 (fn [root previous next]
                                   (when previous
                                     (is (= :written (:status (publish root previous other)))))
                                   (publish root previous next))]
                     (entry/click! options))
            record (move-file result 1 "record.edn")
            prior (saved options)]
        (is (= [:refused :costs :stale "a.edn"] ((juxt :kind :refusal :reason :saved) result)))
        (is (= :written (:status (move-file result 1 "write.edn"))))
        (is (= (table/persisted (:after record)) (get prior "a")))
        (is (= other (recorded-costs options)))
        (is (= 2 (count (posts calls))))
        (says? result "The mission was saved.")
        (let [next (entry/click! options)]
          (is (= (table/update-costs other (:receipt record)) (read-edn next "costs-before.edn")))
          (is (= [:type-hole "initial" ["press" "press-v1"]] (:action (move-file next 1 "record.edn"))))
          (is (:valid? (read-edn next "run-check.edn"))))))))

(deftest returning-writes-its-receipt-before-the-save
  (with-run :recorded-mismatch
    (fn [{:keys [options]}]
      (let [write store/write!
            witnessed (atom nil)
            result (with-redefs [store/write!
                                 (fn [dir previous record]
                                   (when (= :returned (first (peek (get-in record [:record :after :trail]))))
                                     (let [click (first (.listFiles (io/file (:root options) "clicks")))
                                           wait (io/file click "wait.edn")]
                                       (reset! witnessed (when (.isFile wait) (edn/read-string (slurp wait))))))
                                   (write dir previous record))]
                     (entry/click! (assoc options :length 4)))]
        (is (= :returned (:kind result)))
        (is (= {:id "a" :receipt (:wait result) :after (get (saved options) "a")} @witnessed))
        (is (= (:wait result) (:receipt (read-edn result "wait.edn"))))
        (is (contains? (:seen (recorded-costs options)) (get-in result [:wait :id])))))))

(defn- interrupted-click [options stage]
  ;; Terminate a scratch click at a publication boundary, keeping just
  ;; what its files reveal at that point. A real crash has no ending.
  (let [write store/write!
        publish ledger/write-costs!
        publish-book ledger/write-preferences!
        calls (atom 0)
        stop (fn [] (throw (ex-info "simulated crash" {})))
        crash (fn [dir previous record]
                (let [n (swap! calls inc)
                      returning (= :returned (first (peek (get-in record [:record :after :trail]))))]
                  (when (and (= :record stage) (= n 2)) (stop))
                  (let [result (write dir previous record)]
                    (when (or (and (= :mission stage) (= n 2))
                              (and (= :first stage) (= n 1))
                              (and (= :return stage) returning)) (stop))
                    result)))
        crash-table (fn [root previous next]
                      (let [result (publish root previous next)]
                        (when (and (= :table stage) (= 2 @calls)) (stop))
                        result))
        crash-book (fn [root previous next]
                     (when (and (= :close stage) previous (not= (get-in previous [:upper :seen])
                                                        (get-in next [:upper :seen])))
                       (stop))
                     (let [result (publish-book root previous next)]
                       (when (and (= :book stage) (= 2 @calls)) (stop))
                       result))]
    (with-redefs [store/write! crash ledger/write-costs! crash-table ledger/write-preferences! crash-book]
      (is (thrown-with-msg? clojure.lang.ExceptionInfo #"simulated crash"
                            (entry/click! (assoc options :length 4)))))
    (let [dir (first (.listFiles (io/file (:root options) "clicks")))]
      (doseq [name ["ending.edn" "ending.txt"]]
        (Files/deleteIfExists (.toPath (io/file dir name))))
      {:directory (str dir) :mission "a"})))

(deftest the-next-start-recovers-the-last-saved-checkpoint
  (doseq [stage [:record :mission :table :book :first]]
    (with-run :passing-witness
      (fn [{:keys [options]}]
        (let [crashed (interrupted-click options stage)
              n (if (#{:record :first} stage) 1 2)
              records (mapv #(move-file crashed % "record.edn") (if (= stage :first) [1] [1 2]))
              second-id (get-in records [1 :receipt :id])
              trace {:moves (conj records {}) :last (:after (peek records)) :ending :interrupted}
              input {:raw fixture/raw :saved {} :costs (table/initial-costs)}
              ;; The interrupted prefix was not closed at its length.
              ;; Keep the two moves and use the unclosed trace checkpoint.
              record {:kind :work :id "a" :trace trace}
              expected (whole/machine-at input record n)
              next (entry/click! (assoc options :length 0))
              before (read-edn next "costs-before.edn")]
          ;; A zero-length click can itself append a length entry. Use
          ;; the pre-choice state to compare the recovered pair.
          (is (= (table/persisted (:before (read-edn next "decision.edn")))
                 (get-in expected [:store "a"])))
          (is (= before (:costs expected)))
          (is (= (:preferences expected) (read-edn next "preferences-before.edn")))
          (is (= (when (= stage :record) [second-id]) (:not-carried next)))
          (is (= before (recorded-costs options))))))))

(deftest a-return-recovers-from-its-intended-save
  (with-run :recorded-mismatch
    (fn [{:keys [options]}]
      (let [crashed (interrupted-click options :return)
            wait (read-edn crashed "wait.edn")
            previous (recorded-costs options)
            saved (get (saved options) "a")
            records (mapv #(move-file crashed % "record.edn") [1 2 3])
            action (:action (move-file crashed 3 "next.edn"))
            trace {:moves records :last (:after (peek records)) :ending action :wait (:receipt wait)}
            record {:kind :work :id "a" :trace trace}
            expected (whole/machine-at {:raw fixture/raw :saved {} :costs (table/initial-costs)} record 3)
            recovered (ledger/start! (:root options) {"a" saved})]
        (is (= :returned (first action)))
        (is (= saved (:after wait) (get-in expected [:store "a"])))
        (is (not (.exists (io/file (:directory crashed) "return.edn"))))
        (is (= (table/update-costs previous (:receipt wait)) (:costs recovered) (:costs expected)))
        (is (= (whole/learn-at trace (preferences/initial-book) 3) (:preferences recovered)))
        (is (= (:costs recovered) (recorded-costs options)))))))

(defn second-measured-mission [root]
  ;; A new JVM supplies only mission d and reads the root's real files.
  (#'server/with-repo
    (fn [repo]
      (with-click {:fill {:artifact (select-keys repo [:repo :commit]) :value :passing-witness}
                   :missing-jobs #{"job-judge"}}
        (fn [{:keys [options input]}]
          (let [raw (walk/postwalk-replace {"a" "d"} (:raw input))
                data {:inputs raw :titles (:titles input)}]
            (with-redefs [readings/read-input! (fn [_ saved] (readings/click-input data saved))]
              (select-keys (entry/click! (assoc options :root root :length 4 :low 5000 :medium 24000))
                           [:kind :mission :mark :directory]))))))))

(deftest counted-across-two-jvms
  ;; WholeClickDelivered.Example.Measured.counted, 10cdf1a1fb.
  ;; The two loopback jobs use caller limits to make 31,985 high
  ;; and the known 7,993 tokens of the second attempt medium.
  (with-run :passing-witness
    (fn [{:keys [options]}]
      (let [one (entry/click! (assoc options :length 4 :low 8000 :medium 24000))
            first-table (recorded-costs options)
            first-file (io/file (saved-dir options) "a.edn")
            original (vec (Files/readAllBytes (.toPath first-file)))
            root (:root options)
            cp (System/getProperty "java.class.path")
            code (str "(require 'futon2.aif.wm.click-entry-test) "
                      "(prn (futon2.aif.wm.click-entry-test/second-measured-mission "
                      "(System/getProperty \"test.root\"))) (shutdown-agents)")]
        (is (= [:delivered "a"] ((juxt :kind :mission) one)))
        (is (= [:whole :high] (get-in (move-file one 3 "record.edn") [:receipt :mark])))
        (let [{:keys [exit out err]} (shell/sh "java" "-XX:ActiveProcessorCount=2"
                                              (str "-Djava.io.tmpdir=" (System/getProperty "java.io.tmpdir"))
                                              "-Dfuton2.test-run=true" "-Dfuton2.data-root.test=true"
                                              (str "-Dtest.root=" root) "-cp" cp "clojure.main" "-e" code)]
          (is (= 0 exit) err)
          (when (zero? exit)
            (let [two (edn/read-string out)
                  final (recorded-costs options)
                  seed (table/initial-costs)
                  count-at (fn [t level] (get-in t [:counts :attempt-fill level]))]
              (is (= [:unmeasured "d" [:incomplete :medium ["job-judge"]]]
                     ((juxt :kind :mission :mark) two)))
              (is (= first-table (read-edn two "costs-before.edn")))
              (is (= (:counts first-table) (get-in (move-file two 1 "record.edn") [:before :current :costs])))
              (is (= (inc (count-at seed :high)) (count-at final :high)))
              (is (= (count-at seed :medium) (count-at final :medium)))
              (is (= [1 0] ((juxt :partial :unknown) final)))
              (is (= 6 (count (:seen final))))
              (is (= original (vec (Files/readAllBytes (.toPath first-file)))))
              (is (lifecycle/delivered (get (saved options) "d")))
              (is (:valid? (read-edn two "run-check.edn"))))))))))

(defn- book-on-disk [options]
  (:value (ledger/read-preferences (:root options))))

(defn- close-file [result]
  (io/file (:directory result) "close.edn"))

(defn- click-id [result]
  (.getName (io/file (:directory result))))

(deftest every-saved-move-follows-the-mission-and-costs
  (with-click {}
    (fn [{:keys [options]}]
      (let [write ledger/write-preferences!
            witnessed (atom [])
            result (with-redefs [ledger/write-preferences!
                                 (fn [root previous next]
                                   (when (and previous (not= (get-in previous [:lower :seen])
                                                             (get-in next [:lower :seen])))
                                     (swap! witnessed conj [(mapv first (get-in (saved options) ["a" :trail]))
                                                            (:seen (recorded-costs options))
                                                            (get-in next [:lower :seen])]))
                                   (write root previous next))]
                     (entry/click! options))
            id (get-in (move-file result 1 "record.edn") [:receipt :id])
            book (book-on-disk options)]
        (is (= :length-reached (:kind result)))
        (is (= [[[:fitted] #{id} #{id}]] @witnessed))
        (is (= #{id} (get-in book [:lower :seen])))
        (is (empty? (get-in book [:lower :history])))
        (is (= (preferences/initial-book) (read-edn result "preferences-before.edn")))
        (when (is (.isFile (close-file result)))
          (is (nil? (:class (read-edn result "close.edn")))))
        (is (= #{(click-id result)} (get-in book [:upper :seen])))))))

(deftest an-interrupted-click-keeps-its-moves-but-does-not-close
  (with-click {}
    (fn [{:keys [options]}]
      (let [ask @#'entry/ask-seats!
            result (with-redefs [entry/ask-seats!
                                 (fn [& args]
                                   (if (= :type-hole (get-in (nth args 2) [:action 0]))
                                     {:refusal :bad-answer}
                                     (apply ask args)))]
                     (entry/click! (assoc options :length 2)))
            book (book-on-disk options)]
        (is (= :no-verdict (:kind result)))
        (is (not (.exists (close-file result))))
        (is (= #{(get-in (move-file result 1 "record.edn") [:receipt :id])}
               (get-in book [:lower :seen])))
        (is (empty? (get-in book [:upper :seen])))))))

(deftest a-failure-and-wait-are-guarded-on-disk
  (with-run :recorded-mismatch
    (fn [{:keys [options]}]
      (let [result (entry/click! (assoc options :length 4))
            book (book-on-disk options)
            seed (preferences/initial-book)
            lower (get book :lower)
            upper (get book :upper)]
        (is (= :returned (:kind result)))
        (is (= :stop-the-line (:class (read-edn result "close.edn"))))
        (is (= [{:id (get-in (move-file result 3 "record.edn") [:receipt :id])
                 :outcome [:recorded-mismatch :low] :guarded true}
                {:id (get-in result [:wait :id]) :outcome [nil :low] :guarded true}]
               (:history lower)))
        (is (= (:counts (:lower seed)) (:counts lower)))
        (is (= [{:id (click-id result) :outcome :stop-the-line :guarded true}] (:history upper)))
        (is (= (:counts (:upper seed)) (:counts upper)))))))

(deftest preference-refusals-precede-field-and-seats
  (doseq [[broken reason] [["{" :edn] ["{}" :invalid-preference-book]
                           [(pr-str (update-in (preferences/initial-book) [:lower :counts :high] inc'))
                            :preference-history]
                           [nil :missing]]]
    (with-click {}
      (fn [{:keys [options calls reads]}]
        (let [first (entry/click! options)
              cost-file (cost-path options)
              file (io/file (:root options) "preferences.edn")
              cost-bytes (slurp cost-file)
              prior (saved options)
              sent (count @calls)]
          (is (= :length-reached (:kind first)))
          (if broken (spit file broken) (is (.delete file)))
          (let [result (entry/click! options)]
            (is (= [:refused :preferences reason] ((juxt :kind :refusal :reason) result)))
            (is (= 1 (count @reads)))
            (is (= sent (count @calls)))
            (is (= cost-bytes (slurp cost-file)))
            (is (= prior (saved options)))
            (is (= broken (when (.exists file) (slurp file))))
            (is (not (.exists (io/file (:directory result) "decision.edn"))))
            (says? result "preference book was refused")))))))

(deftest a-refused-book-write-leaves-the-mission-and-costs
  (with-click {}
    (fn [{:keys [options]}]
      (let [write ledger/write-preferences!
            result (with-redefs [ledger/write-preferences!
                                 (fn [root previous next]
                                   (if previous {:status :refused :refusal :stale}
                                       (write root previous next)))]
                     (entry/click! options))
            move (move-file result 1 "record.edn")
            id (get-in move [:receipt :id])
            before (book-on-disk options)]
        (is (= [:refused :preferences :stale "a.edn"] ((juxt :kind :refusal :reason :saved) result)))
        (says? result "The mission was saved.")
        (is (= (:after move) (get (saved options) "a")))
        (is (contains? (:seen (recorded-costs options)) id))
        (is (not (.exists (close-file result))))
        (is (= (preferences/initial-book) before))
        (let [next (entry/click! options)]
          (is (= (whole/learn-move before move) (read-edn next "preferences-before.edn")))
          (is (:valid? (read-edn next "run-check.edn"))))))))

(deftest a-mismatched-book-replay-does-not-publish-a-close
  (with-click {}
    (fn [{:keys [options]}]
      (let [result (with-redefs [whole/preference-at (constantly (preferences/initial-book))]
                     (entry/click! options))
            move (move-file result 1 "record.edn")]
        (is (= [:refused :preferences :preference-replay] ((juxt :kind :refusal :reason) result)))
        (is (not (.exists (close-file result))))
        (is (= (whole/learn-move (preferences/initial-book) move) (book-on-disk options)))))))

(deftest a-close-recovers-the-whole-machine-checkpoint
  (with-run :passing-witness
    (fn [{:keys [options input]}]
      (let [crashed (interrupted-click options :close)
            store (saved options)
            records (mapv #(move-file crashed % "record.edn") [1 2 3])
            record {:kind :work :id "a" :trace {:moves records :last (:after (peek records)) :ending :delivered}}
            checkpoint (whole/machine-at (assoc input :saved {} :click-id (click-id crashed)) record 3)
            close (read-edn crashed "close.edn")
            recovered (ledger/start! (:root options) store)]
        (is (lifecycle/delivered (get store "a")))
        (is (= (click-id crashed) (:id close)))
        (is (some? (:class close)))
        (is (= checkpoint {:store store :costs (:costs recovered) :preferences (:preferences recovered)}))
        (is (= (:preferences recovered) (book-on-disk options)))))))

(defn preference-peer [root]
  (with-click {:fill {:value :not-done}}
    (fn [{:keys [options input]}]
      (let [raw (walk/postwalk-replace {"a" "d"} (:raw input))
            data {:inputs raw :titles (:titles input)}
            a1 (get-in (overlap input 1/2) [:mission :rows 0])
            state (-> fixture/fresh
                      (assoc-in [:mission :entry :id] "d")
                      (assoc-in [:mission :rows] [a1])
                      (assoc-in [:mission :want-of] {"A1" #{0}}))
            opts (assoc options :root root :length 1)]
        (seed! opts "d" state)
        (with-redefs [readings/read-input! (fn [_ saved] (readings/click-input data saved))]
          (select-keys (entry/click! opts) [:directory :mission :kind]))))))

(deftest learned-weights-across-two-jvms
  ;; Same cost and preference shift as a-high-attempt-changes-the-next-hole-score.
  ;; The peer starts with a typed A1 at 1/2, but belongs to mission d.
  (with-overlap 3/5 [{:value :passing-witness :assumed ["A1"]}]
    (fn [options _]
      (let [one (entry/click! (assoc options :length 1 :low 8000 :medium 24000))
            one-book (book-on-disk options)
            record (move-file one 1 "record.edn")
            cp (System/getProperty "java.class.path")
            code (str "(require 'futon2.aif.wm.click-entry-test) "
                      "(prn (futon2.aif.wm.click-entry-test/preference-peer "
                      "(System/getProperty \"test.root\"))) (shutdown-agents)")]
        (is (= [:attempt-fill "A9"] (:action record)))
        (is (= [:whole :high] (get-in record [:receipt :mark])))
        (is (= nil (:class (read-edn one "close.edn"))))
        (is (= [{:id (get-in record [:receipt :id]) :outcome [:passing-witness :high] :guarded false}]
               (get-in one-book [:lower :history])))
        (let [{:keys [exit out err]} (shell/sh "java" "-XX:ActiveProcessorCount=2"
                                              (str "-Djava.io.tmpdir=" (System/getProperty "java.io.tmpdir"))
                                              "-Dfuton2.test-run=true" "-Dfuton2.data-root.test=true"
                                              (str "-Dtest.root=" (:root options)) "-cp" cp "clojure.main" "-e" code)]
          (is (= 0 exit) err)
          (when (zero? exit)
            (let [two (edn/read-string out)
                  move (move-file two 1 "record.edn")
                  actions (get-in (read-edn two "decision.edn") [:decision :decision :hole :actions])
                  {:keys [lo hi]} (:g (some #(when (= [:attempt-fill "A1"] (:action %)) %) actions))
                  expected (+ 2.166739 (- (Math/log 11/10) (* 47/924 (Math/log 73/40))))]
              (is (= "d" (:mission two)))
              (is (= [:attempt-fill "A1"] (:action move)))
              (is (= one-book (read-edn two "preferences-before.edn")))
              (is (= (get-in one-book [:lower :counts]) (get-in move [:before :current :learned])))
              (is (and lo hi (<= (- expected 1e-6) (double lo) (double hi) (+ expected 1e-6))))
              (is (:valid? (read-edn two "run-check.edn"))))))))))

(deftest a-missing-pattern-closes-with-no-class
  (with-click {}
    (fn [{:keys [options calls]}]
      (let [one (entry/click! options)
            prior (saved options)
            n (count @calls)]
        (seed! options "a" (get prior "a"))
        (let [result (entry/click! options)
              close (read-edn result "close.edn")]
          (is (= :length-reached (:kind one)))
          (is (= :missing-pattern (:kind result)))
          (is (= (click-id result) (:id close)))
          (is (nil? (:class close)))
          (is (= n (count @calls)))
          (is (= prior (saved options))))))))

(defn- skim-post? [payload]
  (let [prompt (or (:prompt payload) "")]
    (or (str/includes? prompt "Skim the title")
        (str/includes? prompt "Does the cited passage support this answer?"))))

(defn- naming-transport [text hash outcome fallback]
  ;; The same loopback Agency stand-in handles the two naming questions.
  (let [posted (atom {})
        next-job (atom -1)]
    (fn [[method path payload :as call]]
      (let [prompt (or (:prompt payload) "")
            proposer? (str/includes? prompt "Read the mission and say what benefit")
            judge? (str/includes? prompt "Does this mission's text state that")]
        (cond
          (and (= method "POST") (or proposer? judge?))
          (let [id (str "name-" (swap! next-job inc))
                report (cond
                         judge? {:text-sha256 hash :verdict (if (= :not-stated outcome) :not-stated :stated)
                                 :words "The judgment." :receipt "naming receipt"}
                         (or (nil? outcome) (= :none-stated outcome))
                         {:text-sha256 hash :none "There is no stated benefit." :receipt "finding"}
                         :else {:text-sha256 hash :benefit "a reproducible check" :words text
                                :place {:start-byte 0 :end-byte (count text)} :receipt "proposal"})
                job (assoc (reply (:agent-id payload) report) :job-id id)
                response (cond
                           (or (and proposer? (= :silent-proposer outcome))
                               (and judge? (= :silent-judge outcome))) (assoc job :state "running")
                           (and proposer? (= :unreadable outcome)) (assoc job :result "No answer block")
                           :else job)]
            (swap! posted assoc (str "/api/alpha/invoke/jobs/" id) response)
            [202 {:ok true :job-id id}])

          (contains? @posted path) (#'server/completed (get @posted path))
          :else (fallback call))))))

(defn- skim-transport [text hash answers fallback on-post]
  (let [posted (atom {})
        next-job (atom -1)]
    (fn [[method path payload :as call]]
      (cond
        (and (= method "POST") (skim-post? payload))
        (let [n (swap! next-job inc)
              da (get answers (quot n 2) :cannot-tell)
              answer (if (contains? #{:wrong-hash :silent :unknown :disagree} da) :no da)
              reader? (even? n)
              report (if reader?
                       {:text-hash (if (= da :wrong-hash) "old" hash)
                        :place {:start-byte 0 :end-byte 1} :quote (subs text 0 1)
                        :answer answer :row (when (= :yes answer) "initial") :words "Loopback reading."}
                       {:text-hash hash :verdict (if (= :disagree da) :not-supported :supported)
                        :words "Loopback judgment." :receipt "skim.md"})
              id (str "skim-" n)
              job (assoc (reply (:agent-id payload) report) :job-id id)
              job (if (and (not reader?) (= da :silent)) (assoc job :state "running") job)]
          (when on-post (on-post n))
          (swap! posted assoc (str "/api/alpha/invoke/jobs/" id) job)
          [202 {:ok true :job-id id}])

        (contains? @posted path)
        (#'server/completed (get @posted path))

        :else (fallback call)))))

(defn- with-skim-click [raw setup test-fn]
  ;; The same loopback server as the other click tests, with actual source
  ;; bytes and a real store. Only the field and the catalogue are supplied.
  (#'disk/with-directory
    (fn [root]
      (let [text (or (:text setup) example/text)
            hash (host/sha256 (.getBytes ^String text "UTF-8"))
            pin (fn [id] {:path (str (io/file (str root) (str id ".md"))) :sha256 hash})
            _ (doseq [{:keys [id]} (:roster raw) :when (not= id (:missing setup))]
                (spit (:path (pin id)) text :encoding "UTF-8"))
            field (-> raw
                      (update :roster #(mapv (fn [row] (assoc row :pin (pin (:id row)))) %))
                      (assoc-in [:pub :sources] (mapv (fn [id] [id (pin id)]) (get-in raw [:pub :candidates]))))
            fit (fit-handler hash (:fit setup))
            base (if (:list? setup) (with-list-jobs fit (list-jobs [:settled])) fit)
            skims (skim-transport text hash (:answers setup) base
                                  (when-let [verify (:on-post setup)] #(verify root %)))
            handler (naming-transport text hash (:name setup) skims)]
        (#'server/with-agency
          (server/measured-click-jobs handler (set (:missing-jobs setup)))
          (fn [base calls]
            (let [options {:root (str root) :paths {:field :skim-fixture}
                           :fitter "writer" :judge "reader" :reader "skimmer"
                           :worker "worker" :work-judge "judge" :library-root "test-library"
                           :base base :length 1 :deadline-ms 700 :pause-ms 10}]
              (with-redefs [readings/read-input! (fn [_ saved]
                                                (readings/click-input {:inputs field :titles (or (:titles setup) {"a" "A"})} saved))
                            catalogue/read-library (constantly @#'replies/catalogue)]
                (test-fn options calls)))))))))

(defn- skim-posts [calls]
  (filterv #(skim-post? (get % 2)) (vec (posts calls))))

(defn- skim-trail [options id]
  (get-in (saved options) [id :trail]))

(def ^:private three-skims (:raw skim-field/three))
(def ^:private ranked-skims (-> three-skims (assoc-in [:roster 1 :rank] 1) (assoc-in [:roster 2 :rank] 2)))
(def ^:private one-skim (:raw (skim-field/field [fixture/a])))

(deftest three-skims-handoff-yes-and-no
  ;; WholeClickSkim.Example.Three.yesWorks and noWorks, at the entry edge.
  (doseq [answer [:yes :no :cannot-tell]]
    (with-skim-click three-skims {:answers [answer]}
      (fn [options calls]
        (let [result (entry/click! options)
              skim (read-edn result "skim.edn")
              item (get-in skim [:questions 0])
              trail (skim-trail options "a")]
          (is (= ["a"] (mapv :mission (:questions skim))))
          (is (= ["skimmer" "reader"] (mapv #(get-in % [2 :agent-id]) (skim-posts calls))))
          (is (= :skim (get-in trail [0 0])))
          (is (= answer (get-in trail [0 1 :reply :answer])))
          (is (= [2/3 (case answer :yes 18/19 :no 2/11 :cannot-tell 2/3)]
                 ((juxt :before :after) item)))
          (is (str/includes? (page-of result "layer-1.txt") "Before choosing, the click asked 1 question."))
          (case answer
            :yes (do (is (= "a" (:mission result)))
                     (is (= ["skimmer" "reader" "writer" "reader"] (list-posts calls)))
                     (is (= [:skim :fitted :length-reached] (mapv first trail)))
                     (is (= [:skim] (mapv first (get-in (move-file result 1 "record.edn") [:before :trail]))))
                     (is (= {:valid? true :failures #{}} (read-edn result "run-check.edn"))))
            :no (do (is (= :no-mission (:kind result)))
                    (is (= ["b" "c"] (mapv :id (:tie skim))))
                    (is (= 1 (count trail)))
                    (is (= ["skimmer" "reader"] (list-posts calls)))
                    (is (str/includes? (page-of result "layer-1.txt") "These questions were equally good")))
            :cannot-tell
            (is (= (count (:questions skim)) (count (set (map :mission (:questions skim))))))))))))

(deftest a-refused-skim-uses-the-mission-for-this-click
  ;; WholeClickSkim.Example.badHash with a table that permits a question again.
  (with-skim-click one-skim {:answers [:wrong-hash :yes] :missing-jobs #{"skim-1"}}
    (fn [options calls]
      (let [first (entry/click! options)
            before (skim-trail options "a")
            second (entry/click! options)]
        (is (= ["a"] (mapv :mission (:questions (read-edn first "skim.edn")))))
        (is (= :unmeasured (:kind first)))
        (is (= :wrong-hash (get-in before [0 1 :refusal])))
        (is (= ["a"] (mapv :mission (:questions (read-edn second "skim.edn")))))
        (is (= 4 (count (skim-posts calls))))))))

(deftest a-silent-second-skim-keeps-the-first-reading-on-disk
  (let [before-second (atom nil)]
    (with-skim-click ranked-skims
      {:answers [:no :silent]
       :on-post (fn [root job]
                  (when (= 2 job)
                    (reset! before-second (skim-trail {:root (str root)} "a"))))}
      (fn [options calls]
        (let [result (entry/click! options)
              skim (read-edn result "skim.edn")]
          (is (= [:no-verdict :deadline "reader" "b" :skim]
                 ((juxt :kind :refusal :seat :mission :phase) result)))
          (is (= ["a" "b"] (mapv :mission (:questions skim))))
          (is (= (get-in skim [:questions 0 :note :if-no]) (get-in skim [:questions 1 :best])))
          (is (= [:skim] (mapv first @before-second)))
          (is (= @before-second (skim-trail options "a")))
          (is (nil? (skim-trail options "b")))
          (is (= ["skimmer" "reader" "skimmer" "reader"] (list-posts calls)))
          (is (str/includes? (ending-page result) "reader gave no usable answer about b"))
          (is (str/includes? (briefing/page (briefing/read-clicks [(:directory result)]))
                             "reader gave no usable answer about b")))))))

(deftest an-unmeasured-second-skim-is-saved-before-the-cut
  (with-skim-click ranked-skims {:answers [:no :no] :missing-jobs #{"skim-3"}}
    (fn [options calls]
      (let [result (entry/click! options)]
        (is (= [:unmeasured :skim ["skim-3"]] ((juxt :kind :phase :unknown-jobs) result)))
        (is (= ["skimmer" "reader" "skimmer" "reader"] (list-posts calls)))
        (is (=  #{"a" "b"} (set (keys (saved options)))))
        (is (every? #(= [:skim] (mapv first (skim-trail options %))) ["a" "b"]))
        (is (= (table/initial-costs) (edn/read-string (slurp (io/file (:root options) "costs.edn")))))
        (is (str/includes? (ending-page result) "The reading of b was saved."))))))

(deftest a-changed-reply-on-disk-stops-the-skim-handoff
  (with-skim-click one-skim {:answers [:yes]}
    (fn [options calls]
      (let [write entry/replace-text!
            result (with-redefs [entry/replace-text!
                                 (fn [path text]
                                   (let [record (when (= "skim.edn" (.getName (io/file path)))
                                                  (edn/read-string text))]
                                     (write path
                                            (if (:kind record)
                                              (pr-str (assoc-in record [:questions 0 :reply :words] "changed"))
                                              text))))]
                     (entry/click! options))]
        (is (= [:refused :invalid-skim-check] ((juxt :kind :refusal) result)))
        (is (= ["skimmer" "reader"] (list-posts calls)))
        (is (= [:skim] (mapv first (skim-trail options "a"))))
        (is (not (.exists (io/file (:directory result) "decision.edn"))))))))

(defn- naming-page [result]
  (briefing/page (briefing/read-clicks [(:directory result)])))

(deftest an-unnamed-wide-winner-does-not-send-work-or-list-questions
  (with-skim-click fixture/only-b {}
    (fn [options calls]
      (let [result (entry/click! (assoc options :lister "lister"))]
        (is (= [:naming nil "b" "b.edn"] ((juxt :kind :why :mission :saved) result)))
        (is (= :naming (get-in (read-edn result "skim.edn") [:kind])))
        (is (= ["skimmer"] (list-posts calls)))
        (is (= [[:naming {:kind :none-stated :reading (get-in (read-edn result "decision.edn") [:start :text])
                          :proposer "skimmer" :receipt "finding"}]
                [:returned saved-name/purpose false]] (skim-trail options "b")))
        (is (= 1 (:awaiting-purpose (read-edn result "naming.edn"))))
        (is (= 2/11 (:chance (feasibility/from-save (get (saved options) "b")))))
        (is (str/includes? (naming-page result) "0 clicks got nowhere."))
        (is (str/includes? (ending-page result) "what is this mission for?"))
        (is (str/includes? (briefing/page (briefing/read-clicks [(:directory result)])) "1 returned for a name."))))))

(deftest a-skim-alone-does-not-save-the-list
  (doseq [response [:bad-fit :fits]]
    (with-skim-click one-skim {:answers [:yes] :list? true :text conditions-text :fit response}
      (fn [options calls]
        (let [result (entry/click! (assoc options :lister "lister"))
              trail (skim-trail options "a")]
          (is (= "a" (:mission result)))
          (is (= 1 (count (filter #{"lister"} (list-posts calls)))))
          (is (= :skim (ffirst trail)))
          (is (= (= :bad-fit response) (boolean (:list-not-saved result))))
          (if (= :bad-fit response)
            (do (is (= ["skimmer" "reader" "lister" "reader" "writer"] (list-posts calls)))
                (is (= [:skim] (mapv first trail))))
            (do (is (= ["skimmer" "reader" "lister" "reader" "writer" "reader"] (list-posts calls)))
                (is (= [:skim :conditions] (mapv first (take 2 trail))))
                (is (= {:valid? true :failures #{}} (read-edn result "run-check.edn"))))))))))

(deftest a-missing-peer-view-does-not-stop-the-skim-and-work
  (with-skim-click three-skims {:answers [:yes] :missing "b"}
    (fn [options calls]
      (let [result (entry/click! options)]
        (is (= "a" (:mission result)))
        (is (= [[:stale-reading "b"]] (get-in (read-edn result "skim.edn") [:skipped])))
        (is (= ["skimmer" "reader" "writer" "reader"] (list-posts calls)))))))

(deftest a-skim-and-work-can-be-read-by-a-second-jvm
  (with-skim-click one-skim {:answers [:yes]}
    (fn [options calls]
      (let [result (entry/click! options)
            store (store/read-store (saved-dir options))]
        (is (= ["skimmer" "reader" "writer" "reader"] (list-posts calls)))
        (is (= {:valid? true :failures #{}} (read-edn result "run-check.edn")))
        (is (= [:skim :fitted :length-reached] (mapv first (get-in store [:saved "a" :trail]))))
        (is (= store (#'disk/read-in-second-jvm (saved-dir options))))))))

(deftest the-reader-seat-is-checked-before-the-click-directory
  (with-skim-click one-skim {}
    (fn [options calls]
      (doseq [[reader reason] [[" " :unnamed-seat] ["reader" :same-seat]]]
        (is (= {:kind :refused :refusal reason}
               (entry/click! (assoc options :reader reader)))))
      (is (empty? @calls))
      (is (not (.exists (io/file (:root options) "clicks")))))))

(deftest no-question-left-uses-the-ordinary-choice
  ;; WholeClickSkim.noQuestion. Spend the question in an earlier click and
  ;; leave the mission unbegun. Both later clicks stop at the unreadable fit.
  (with-skim-click one-skim {:answers [:yes] :missing-jobs #{"skim-1"} :fit :bad-fit}
    (fn [options calls]
      (let [old (entry/click! options)
            next (entry/click! options)
            ordinary (entry/click! (dissoc options :reader))
            skim (read-edn next "skim.edn")
            run (:run (read-edn next "decision.edn"))]
        (is (= :unmeasured (:kind old)))
        (is (= [] (:questions (read-edn next "skim.edn"))))
        (is (= ["skimmer" "reader" "writer" "writer"] (list-posts calls)))
        (is (= (read-edn next "decision.edn") (read-edn ordinary "decision.edn")))
        (is (= (dissoc next :directory) (dissoc ordinary :directory)))
        (is (= (ending-page next)
               (str (steps/skim-opening skim run) "\n\n" (ending-page ordinary))))
        (is (str/starts-with? (page-of next "layer-1.txt") "Before choosing, the click asked 0 questions."))
        (is (str/starts-with? (page-of ordinary "layer-1.txt")
                              "No reader seat was given, so no question was asked before choosing."))))))

(deftest cannot-tell-does-not-ask-a-mission-twice
  ;; WholeClickSkim.onePerMission. Ranks resolve the otherwise tied peers.
  (with-skim-click ranked-skims {:answers [:cannot-tell :cannot-tell :cannot-tell]}
    (fn [options calls]
      (let [result (entry/click! options)
            ids (mapv :mission (:questions (read-edn result "skim.edn")))]
        (is (= ["a" "b" "c"] ids))
        (is (= (count ids) (count (set ids))))
        (is (<= (count ids) (count (:roster ranked-skims))))
        (is (= ["skimmer" "reader" "skimmer" "reader" "skimmer" "reader"]
               (mapv #(get-in % [2 :agent-id]) (skim-posts calls))))))))

(deftest a-naming-handoff-keeps-the-reading-that-preceded-it
  (with-skim-click fixture/raw {:answers [:no]}
    (fn [options calls]
      (let [result (entry/click! (assoc options :lister "lister"))]
        (is (= [:naming nil "b"] ((juxt :kind :why :mission) result)))
        (is (= ["skimmer" "reader" "skimmer"] (list-posts calls)))
        (is (= [:skim] (mapv first (skim-trail options "a"))))
        (is (= [:naming :returned] (mapv first (skim-trail options "b"))))))))

(deftest work-after-a-list-must-match-the-replayed-choice
  (with-skim-click one-skim {:answers [:yes] :list? true :text conditions-text}
    (fn [options calls]
      (let [choose whole/decision-for-target
            result (with-redefs [whole/decision-for-target
                                 (fn [input run target]
                                   (let [decision (choose input run target)]
                                     (if (map? (:conditions input))
                                       (assoc decision :action [:ask-split "initial"])
                                       decision)))]
                     (entry/click! (assoc options :lister "lister")))]
        (is (= [:refused :invalid-skim-check] ((juxt :kind :refusal) result)))
        (is (= ["skimmer" "reader" "lister" "reader"] (list-posts calls)))
        (is (= [:skim] (mapv first (skim-trail options "a"))))
        (is (true? (:list-not-saved result)))
        (is (str/includes? (ending-page result) "A settled list was not saved with the mission."))))))

(defn- with-naming [outcome test-fn]
  (with-skim-click fixture/only-b {:text name-fixture/text :name outcome
                                    :titles {"z" "Last title" "a" "First title"}}
    (fn [options calls]
      (test-fn (assoc options :reader "author" :judge "judge" :lister "lister") calls))))

(defn- table-bytes [options]
  (mapv (fn [filename] (vec (Files/readAllBytes (.toPath (io/file (:root options) filename)))))
        ["costs.edn" "preferences.edn"]))

(deftest named-click-saved-b-and-charged-naming
  ;; WholeClickNaming.Example.namedClick, savedB and chargedNaming.
  ;; The frame uses the synthetic text with a pin of its actual bytes.
  (with-naming :stated
    (fn [options calls]
      (let [root (:root options)
            first (ledger/start! root {})
            high (table/update-costs (:costs first) {:id "old" :kind :attempt-fill :mark [:whole :high]})
            _ (is (= :written (:status (ledger/write-costs! root (:costs first) high))))
            before (table-bytes options)
            result (entry/click! options)
            decision (read-edn result "decision.edn")
            log (read-edn result "naming.edn")
            answer (assoc-in name-fixture/answer [:passage :reading] (get-in decision [:start :text]))
            state (get (saved options) "b")
            page (ending-page result)]
        (is (= [:naming "b" nil "a reproducible check" "b.edn"]
               ((juxt :kind :mission :why :benefit :saved) result)))
        (is (= ["author" "judge"] (list-posts calls)))
        (is (= [["a" "First title"] ["z" "Last title"]]
               (get-in log [:record :proposer :request :benefits])))
        (is (= [:propose answer] (:proposal log)))
        (is (= [[:naming {:kind :judged :answer answer :accepted true :reviewed true
                          :asked-hash (get-in decision [:start :text :content-sha256])}]]
               (:trail state)))
        (is (= [:single "a reproducible check"] (get-in state [:mission :entry :link])))
        (is (= [:naming 0] (saved-name/origin (:row decision) state)))
        (is (= 2/3 (:chance (feasibility/from-save state))))
        (is (not (contains? state :current)))
        (is (= before (table-bytes options)))
        (is (= high (read-edn result "costs-before.edn")))
        (is (not-any? (filenames (:directory result)) ["close.edn" "wait.edn" "moves" "return.edn"]))
        (is (not (contains? result :outside-lean)))
        (is (true? (:cost-known? log)))
        (is (= 0 (:awaiting-purpose log)))
        (is (not (contains? log :store)))
        (is (nil? (get-in log [:record :proposer :request :text])))
        (is (str/starts-with? page "Mission chosen for a name: b"))
        (is (str/includes? page "proposed by author and judged by judge"))
        (is (str/includes? page (str "author cited “" (get-in log [:record :proposer-words]) "”.")))
        (is (str/includes? page (str "judge said “" (get-in log [:record :judge-words]) "”.")))
        (is (str/includes? (naming-page result) "1 named, 0 not named, 0 returned for a name."))
        (is (str/includes? (naming-page result) "0 clicks got nowhere."))))))

(deftest second-click-reads-the-saved-name
  ;; WholeClickNaming.Example.second on the remaining row, with the
  ;; reader still available for the ordinary skim before work.
  (with-naming :stated
    (fn [options calls]
      (let [first (entry/click! options)
            second (entry/click! (assoc (dissoc options :lister) :judge "reader"))
            decision (read-edn second "decision.edn")
            skims (read-edn second "skim.edn")]
        (is (= [:naming 0] (:origin skims)))
        (is (str/includes? (ending-page second) "benefit came from a naming turn at trail entry 0."))
        (is (= :naming (:kind first)))
        (is (= [:work "b" [:single "a reproducible check"]]
               [(:kind decision) (get-in decision [:row :id]) (get-in decision [:row :kind])]))
        (is (= [:fit-row "initial"] (:action decision)))
        (is (= :naming (ffirst (get-in decision [:before :trail]))))
        (is (= (vec (concat ["author" "judge"]
                            (mapcat (constantly ["author" "reader"]) (:questions skims))
                            ["writer" "reader"]))
               (list-posts calls)))
        (is (= {:valid? true :failures #{}} (read-edn second "run-check.edn")))))))

(deftest no-gain-has-one-ending
  ;; WholeClickNaming.oneReason, refusedReading and noGain. The Clojure
  ;; layer gives :fault both for a bad judgment and for a nil proposal.
  (doseq [[outcome why tags seats phrase]
          [[:not-stated :not-stated [:naming :length-reached] ["author" "judge"] "did not find"]
           [:unreadable :fault [:length-reached] ["author"] "could not be used"]
           [:mechanical :fault [:naming :length-reached] ["author" "judge"] "failed the click's own checks"]]]
    (with-naming outcome
      (fn [options calls]
        (let [ask jobs/name!
              result (with-redefs [jobs/name! (fn [& args]
                                                (let [answer (apply ask args)]
                                                  ;; Supplied mechanical fault after the reader.
                                                  (if (= :mechanical outcome)
                                                    (assoc-in answer [:proposal 1 :receipt] " ")
                                                    answer)))]
                       (entry/click! options))
              state (get (saved options) "b")
              record (read-edn result "naming.edn")]
          (is (= [:naming why nil] ((juxt :kind :why :benefit) result)))
          (is (= seats (list-posts calls)))
          (is (= tags (mapv first (:trail state))))
          (is (= [:length-reached 1 false false [] false] (peek (:trail state))))
          (is (= 2/11 (:chance (feasibility/from-save state))))
          (is (contains? record :proposal))
          (is (= (= outcome :unreadable) (nil? (:proposal record))))
          (is (str/includes? (ending-page result) phrase))
          (is (str/includes? (naming-page result) phrase))
          (is (str/includes? (naming-page result) "1 not named"))
          (is (str/includes? (naming-page result)
                             (if (= :unreadable outcome) "0 of those still saved judgments."
                                 "1 of those still saved judgments."))))))))

(deftest a-barred-name-is-not-sent-again
  ;; WholeClickNaming.noRepeat on a saved negative judgment before its ending.
  (with-naming :stated
    (fn [options calls]
      (let [input (readings/read-input! (:paths options) {})
            reading ((:text input) "b")
            start (assoc name-fixture/input :text reading)
            view (assoc name-fixture/view :text-hash (:content-sha256 reading))
            rejected (-> name-fixture/rejected
                         (assoc-in [:passage :reading] reading)
                         (update-in [:passage :span :end-byte] long))
            before (:last (naming-turn/turn start (lifecycle/fresh start :unit) view [:propose rejected]))
            _ (seed! options "b" before)
            result (entry/click! options)
            state (get (saved options) "b")]
        (is (= [:naming :repeat-name] ((juxt :kind :why) result)))
        (is (= ["author"] (list-posts calls)))
        (is (= [:naming :length-reached] (mapv first (:trail state))))
        (is (= 2/3 (:chance (feasibility/from-save before))))
        (is (= 2/11 (:chance (feasibility/from-save state))))
        (is (str/includes? (ending-page result) "refused before on this text"))
        (is (str/includes? (naming-page result) "refused before on this text"))))))

(deftest silent-naming-seats-leave-the-earlier-reading
  (doseq [[outcome seat posts] [[:silent-proposer "skimmer" ["skimmer" "reader" "skimmer"]]
                                [:silent-judge "reader" ["skimmer" "reader" "skimmer" "reader"]]]]
    (with-skim-click fixture/raw {:answers [:no] :text name-fixture/text :name outcome}
      (fn [options calls]
        (let [result (entry/click! options)]
          (is (= [:no-verdict :naming true "b" :deadline seat]
                 ((juxt :kind :phase :outside-lean :mission :refusal :seat) result)))
          (is (= posts (list-posts calls)))
          (is (= [:skim] (mapv first (skim-trail options "a"))))
          (is (nil? (skim-trail options "b")))
          (is (not (contains? (read-edn result "naming.edn") :proposal)))
          (is (str/includes? (ending-page result) (str seat " gave no usable answer")))
          (is (str/includes? (naming-page result) (str seat " gave no usable answer"))))))))

(deftest edited-naming-verdict-is-refused-before-the-save
  (with-naming :stated
    (fn [options calls]
      (let [before (assoc name-fixture/fresh :trail [])
            _ (seed! options "b" before)
            file (io/file (saved-dir options) "b.edn")
            bytes (vec (Files/readAllBytes (.toPath file)))
            write @#'entry/write-edn!
            result (with-redefs [entry/write-edn! (fn [dir filename data]
                                                    (write dir filename data)
                                                    (when (= "naming.edn" filename)
                                                      (spit (io/file (str dir) filename)
                                                            (pr-str (assoc-in data [:proposal 1 :verdict]
                                                                              :not-stated)))))]
                     (entry/click! options))]
        (is (= [:refused :invalid-naming-check] ((juxt :kind :refusal) result)))
        (is (= bytes (vec (Files/readAllBytes (.toPath file)))))
        (is (= ["author" "judge"] (list-posts calls)))
        (is (= :not-stated (get-in (read-edn result "naming.edn") [:proposal 1 :verdict])))))))

(deftest a-naming-with-unknown-cost-still-saves-the-link
  (with-skim-click fixture/only-b {:text name-fixture/text :name :stated :missing-jobs #{"name-1"}}
    (fn [options calls]
      (let [result (entry/click! options)]
        (is (= ["skimmer" "reader"] (list-posts calls)))
        (is (= [:naming ["name-1"]] ((juxt :kind :unknown-jobs) result)))
        (is (= [:single "a reproducible check"] (get-in (saved options) ["b" :mission :entry :link])))
        (is (false? (:cost-known? (read-edn result "naming.edn"))))
        (is (str/includes? (ending-page result) "cost of name-1 could not be measured"))
        (is (str/includes? (naming-page result) "cost of name-1 could not be measured"))))))

(deftest a-lapsed-link-is-cleared-on-the-next-turn
  (with-naming :unreadable
    (fn [options calls]
      (let [old (:closed (naming-turn/turn name-fixture/input name-fixture/fresh name-fixture/view
                                          [:propose (update-in name-fixture/answer [:passage :span :end-byte] long)]))
            _ (seed! options "b" old)
            result (entry/click! options)]
        (is (= ["author"] (list-posts calls)))
        (is (= [:naming :fault] ((juxt :kind :why) result)))
        (is (nil? (get-in (saved options) ["b" :mission :entry :link])))
        (is (= [:naming :length-reached] (mapv first (skim-trail options "b"))))
        (is (str/includes? (ending-page result) "earlier saved name “a reproducible check” was cleared"))
        (is (str/includes? (naming-page result) "earlier saved name “a reproducible check” was cleared"))))))

(deftest naming-interruptions-do-not-teach-either-table
  (with-naming :stated
    (fn [options calls]
      (let [root (:root options)
            interrupted (with-redefs [store/write! (fn [_ _ _] {:status :refused :file "b.edn" :refusal :stale})]
                          (entry/click! options))
            before (table-bytes options)
            _ (is (= [:refused :stale "b.edn"] ((juxt :kind :refusal :file) interrupted)))
            _ (is (nil? (skim-trail options "b")))
            _ (is (= :propose (first (:proposal (read-edn interrupted "naming.edn")))))
            _ (is (.delete (io/file (:directory interrupted) "ending.edn")))
            next (entry/click! options)
            _ (is (= :naming (:kind next)))
            _ (is (= before (table-bytes options)))
            _ (is (.delete (io/file (:directory next) "ending.edn")))
            _ (is (= before (do (ledger/start! root (saved options)) (table-bytes options))))
            again (entry/click! (assoc (dissoc options :lister) :judge "reader"))]
        (is (= :work (:kind (read-edn again "decision.edn"))))
        (is (= :naming (ffirst (skim-trail options "b"))))
        (is (= ["author" "judge" "author" "judge"]
               (take 4 (list-posts calls))))
        (is (= (vec (concat ["author" "judge" "author" "judge"]
                            (mapcat (constantly ["author" "reader"]) (:questions (read-edn again "skim.edn")))
                            ["writer" "reader"]))
               (list-posts calls)))))))

(deftest a-naming-save-is-readable-in-a-second-jvm
  (with-naming :stated
    (fn [options calls]
      (let [result (entry/click! options)]
        (is (= :naming (:kind result)))
        (is (= ["author" "judge"] (list-posts calls)))
        (is (= (store/read-store (saved-dir options))
               (#'disk/read-in-second-jvm (saved-dir options))))))))


(deftest a-run-briefing-reads-the-name-before-any-further-questions
  (with-naming :stated
    (fn [options calls]
      (let [result (runs/run! (assoc options :count 1))
            page (:text result)]
        (is (= ["author" "judge"] (list-posts calls)))
        (is (= [:naming] (mapv :kind (get-in result [:run :clicks]))))
        (is (str/includes? page "The ordinary list before further readings points to b."))
        (is (str/includes? page "The benefit “a reproducible check” proposed by author"))
        (is (not (str/includes? page "The next click would choose")))))))

(deftest naming-refusals-never-write-the-turn
  (doseq [[proposal reason] [[[:repeat-name {:benefit "unbarred"}] :not-barred]
                             [:bad-shape :malformed-naming-proposal]]]
    (with-naming :stated
      (fn [options calls]
        (let [ask jobs/name!
              result (with-redefs [jobs/name! (fn [& args] (assoc (apply ask args) :proposal proposal))]
                       (entry/click! options))]
          (is (= [:refused :naming reason] ((juxt :kind :phase :refusal) result)))
          (is (= ["author" "judge"] (list-posts calls)))
          (is (empty? (saved options))))))))


(deftest named-b-keeps-the-other-mission-and-its-patterns
  ;; WholeClickNaming.Example.before and namedClick. A is already delivered.
  (with-skim-click fixture/raw {:text name-fixture/text :name :stated}
    (fn [options calls]
      (let [dir (saved-dir options)
            a fixture/filled
            b name-fixture/fresh
            patterns [(fixture/pattern-for "a")]
            _ (is (= :written (:status (store/write! dir {} (#'disk/work a patterns)))))
            _ (is (= :written (:status (store/write! dir {} (#'disk/work b patterns)))))
            before (store/read-store dir)
            result (entry/click! (assoc options :reader "author" :judge "judge"))
            after (store/read-store dir)]
        (is (= ["author" "judge"] (list-posts calls)))
        (is (= [:naming "b" "a reproducible check"] ((juxt :kind :mission :benefit) result)))
        (is (= (get-in before [:saved "a"]) (get-in after [:saved "a"])))
        (is (= (:patterns before) (:patterns after)))
        (is (= [:naming] (mapv first (get-in after [:saved "b" :trail]))))))))


(deftest skim-page-uses-the-recorded-scores-and-chance
  (with-skim-click three-skims {:answers [:yes]}
    (fn [options calls]
      (let [result (entry/click! options)
            skim (read-edn result "skim.edn")
            item (first (:questions skim))
            note (:note item)
            run (:run (read-edn result "decision.edn"))
            scores (get-in run [:record :alternatives])
            index (first (get-in run [:record :outcome :indices]))
            page (ending-page result)]
        (is (= ["skimmer" "reader" "writer" "reader"] (list-posts calls)))
        (is (str/includes? page
                           (str "Expected best score after asking " (steps/number-text (:price note))
                                ", best score without asking " (steps/number-text (:best item))
                                ". Lower is better.")))
        (is (str/includes? page
                           (str "The best score with yes was " (steps/number-text (:if-yes note))
                                " and with no " (steps/number-text (:if-no note)) ".")))
        (is (not (str/includes? page "missing")))
        (is (str/includes? page (str "Its chance went from " (:before item) " to " (:after item) ".")))
        (is (str/includes? page (str "chosen for work scored " (steps/number-text (:g (get scores index))) ".")))
        (is (= :file (:origin skim)))
        (is (str/includes? page "The benefit came from the mission file."))))))

(deftest skim-page-tells-rank-and-tie
  (doseq [[raw text] [[ranked-skims "The operator’s ranking decided among b, c"]
                     [three-skims "These questions were equally good, so none was asked."]]]
    (with-skim-click raw {:answers [:no :cannot-tell :cannot-tell]}
      (fn [options calls]
        (let [result (entry/click! options)
              skim (read-edn result "skim.edn")
              page (ending-page result)]
          (is (= (* 2 (count (:questions skim))) (count (skim-posts calls))))
          (is (str/includes? page text))
          (doseq [{:keys [id price]} (:tie skim)]
            (is (str/includes? page (str id " (" (steps/number-text price) ")")))))))))

(deftest skim-page-tells-the-reader-and-the-judges-disagreement
  (with-skim-click one-skim {:answers [:disagree]}
    (fn [options calls]
      (let [result (entry/click! options)
            item (first (:questions (read-edn result "skim.edn")))
            page (ending-page result)]
        (is (= ["skimmer" "reader"] (take 2 (list-posts calls))))
        (is (= [:cannot-tell :no] [(get-in item [:reply :answer])
                                    (get-in item [:reply :disagreed :answer])]))
        (is (str/includes? page "The reader answered “no”. The judge disagreed and said “Loopback judgment.”"))
        (is (str/includes? page "kept the answer as “cannot tell”."))))))

(deftest skim-page-does-not-invent-scores-for-a-silent-seat
  (with-skim-click ranked-skims {:answers [:no :silent]}
    (fn [options calls]
      (let [result (entry/click! options)
            questions (:questions (read-edn result "skim.edn"))
            item (peek questions)
            page (ending-page result)]
        (is (= ["skimmer" "reader" "skimmer" "reader"] (list-posts calls)))
        (is (nil? (:note item)))
        (is (str/includes? page
                           (str "Expected best score after asking missing, best score without asking "
                                (steps/number-text (:best item)) ".")))
        (is (str/includes? page (str "No reading was saved for that question. Its chance before the question was "
                                     (:before item) ".")))
        (is (str/includes? page "reader was asked to judge."))))))

(deftest seven-questions-keep-the-middle-question-in-brief
  ;; Seven equal-cost peers, a pending mission first, then rank breaks ties.
  (let [ids ["a" "b" "c" "d" "e" "f" "g"]
        raw (assoc (:raw (skim-field/field (mapv skim-field/peer ids (range 7)))) :pending #{"a"})]
    (with-skim-click raw {:answers (vec (repeat 7 :cannot-tell))}
      (fn [options calls]
        (let [result (entry/click! options)
              skim (read-edn result "skim.edn")
              lines (str/split-lines (ending-page result))]
          (is (= ids (mapv :mission (:questions skim))))
          (is (= 14 (count (skim-posts calls))))
          (is (some #{"1 question is shown in brief."} lines))
          (is (= 6 (count (filter #(str/includes? % "Expected best score after asking") lines))))
          (is (some #{"f was read. The saved answer was “cannot tell”. Its chance went from 2/3 to 2/3."} lines))
          (is (some #(and (str/starts-with? % "g was read.")
                          (str/includes? % "Expected best score after asking")) lines)))))))

(deftest skim-page-does-not-credit-an-unbacked-link-to-the-file
  (with-skim-click one-skim {:answers [:yes]}
    (fn [options _]
      ;; A hand-made save with a link, no backing entry and a different file benefit.
      (seed! options "a" (assoc-in fixture/fresh [:mission :entry :link] [:single "unbacked"]))
      (let [result (entry/click! options)
            page (ending-page result)
            skim (read-edn result "skim.edn")]
        (is (= "a" (get-in skim [:ordinary :mission])))
        (is (contains? skim :origin))
        (is (nil? (:origin skim)))
        (is (str/includes? page "The benefit is a saved name with nothing to back it."))
        (is (not (str/includes? page "benefit came from the mission file")))))))

(deftest skim-page-tells-the-operators-name
  (with-naming :none-stated
    (fn [options calls]
      (let [first (entry/click! options)
            decision (read-edn first "decision.edn")
            first-sent (list-posts calls)
            returned (read-edn first "naming.edn")
            index (dec (count (:entries returned)))
            answer (operator-answer/write! (:root options) "b" index
                                           "check the result" "operator note" true (:row decision))
            second (entry/click! (assoc (dissoc options :lister) :judge "reader"))]
        (is (= :naming (:kind first)))
        (is (= :written (:status answer)))
        (is (= [:operator (inc index)] (:origin (read-edn second "skim.edn"))))
        (is (str/includes? (ending-page second) "The benefit came from the operator’s answer at trail entry 2."))
        (is (= ["author"] first-sent))))))

(deftest skim-briefing-totals-the-recorded-jobs
  (let [recorded (fn [result] (first (:clicks (briefing/read-clicks [(:directory result)]))))
        clicks (atom [])]
    (with-skim-click three-skims {:answers [:yes]}
      (fn [options _] (swap! clicks conj (recorded (entry/click! options)))))
    (with-skim-click ranked-skims {:answers [:no :no] :missing-jobs #{"skim-3"}}
      (fn [options _] (swap! clicks conj (recorded (entry/click! options)))))
    (doseq [outcome [:stated :none-stated]]
      (with-naming outcome (fn [options _] (swap! clicks conj (recorded (entry/click! options))))))
    (let [page (briefing/page {:clicks @clicks})
          skims (mapcat #(get-in % [:skim :questions]) @clicks)
          names (keep :naming @clicks)
          tokens (fn [questions role]
                   (reduce +' 0 (mapcat (fn [{:keys [record]}]
                                          (keep :tokens [(get-in record [role :cost]) (get-in record [:judge :cost])]))
                                        questions)))
          returned (peek @clicks)]
      (is (str/includes? page (str "3 skim questions, 6 seat jobs, at least " (tokens skims :reader) " tokens. 1 job not counted.")))
      (is (str/includes? page (str "2 naming questions, 3 seat jobs, " (tokens names :proposer) " tokens. 0 jobs not counted.")))
      (is (str/includes? page "0 without an answer, 1 with unmeasured cost, 0 with a refused check."))
      (is (str/includes? page "1 named, 0 not named, 1 returned for a name."))
      (is (str/includes? page (str "recorded " (get-in returned [:naming :awaiting-purpose]) " mission")))
      (is (str/includes? page (str " at " (.getName (io/file (:directory returned))) "."))))))


(deftest skim-page-distinguishes-the-two-lists
  ;; The same budget and rank arms as click-dispatch/budget-and-candidate-lists.
  (let [a (assoc fixture/a :rank nil :facts [:not-ready 0 1] :extra [false false true false])
        b (assoc fixture/b :rank 1 :kind [:single "y"] :link "y")
        c (assoc fixture/b :id "c" :rank 0)
        mixed (assoc (:raw (skim-field/field [a b c])) :relation (constantly :focus))
        budget (survivors/work (run/code (:account (run/dispose mixed :wide))))
        cases [[(assoc fixture/raw :budget 39) :work nil "a"
                "With unnamed missions in the list, no mission was chosen. Among the named missions a came first, so a was chosen for work."]
               [(assoc mixed :budget budget) :no-mission "a" nil
                "With unnamed missions in the list, a came first. Among the named missions no mission could be chosen"]]]
    (doseq [[raw ordinary-kind wide-id ordinary-id text] cases]
      (with-skim-click raw {}
        (fn [options calls]
          (let [result (entry/click! options)
                skim (read-edn result "skim.edn")]
            (is (= ordinary-kind (get-in skim [:ordinary :kind])))
            (is (= wide-id (get-in skim [:wide :mission])))
            (is (= ordinary-id (get-in skim [:ordinary :mission])))
            (is (= (* 2 (count (:questions skim))) (count (skim-posts calls))))
            (is (str/includes? (ending-page result) text))
            (is (str/includes? (naming-page result) "The two mission lists differed in 1 click."))))))))

;; P-A9-46. SelectionFeasibilityClicks.DiagnosisExamples at 164c727567:
;; workFault, the statement's fault, passInstead and failedAgain, as whole
;; clicks through the loopback seats, the save read back from disk.
(def ^:private first-fail
  {:value :recorded-mismatch :evidence :external-judgment :receipt "first-note.md" :assumed []})
(def ^:private fault-words "The wrong thing was checked.")
(defn- faulted [at] (assoc first-fail :fault {:at at :words fault-words}))
(def ^:private argues {:argument "Please check the replay."})
(def ^:private agrees {:accepted "The judge is right."})
(def ^:private second-pass (assoc first-fail :value :passing-witness :receipt "second-note.md"))
(def ^:private second-fail (assoc first-fail :receipt "second-note.md"))

(defn- with-review [review test-fn]
  (#'server/with-repo
   (fn [repo]
     (with-click {:review (assoc review :artifact (select-keys repo [:repo :commit]))
                  :missing-jobs (or (:missing-jobs review) #{})}
       (fn [fixture] (test-fn (assoc fixture :commit (:commit repo))))))))

(defn- fill-entry [state]
  (some #(when (= :fill (first %)) %) (:trail state)))

(defn- beliefs-read-back [options]
  (let [state (get (saved options) "a")]
    [(lifecycle/prior state [:attempt-fill "initial"]) (lifecycle/typing-belief state "initial")
     (:chance (feasibility/from-save state))]))

(defn- fill-posts [calls]
  (mapv #(get-in % [2 :agent-id]) (filter #(contains? #{"worker" "judge"} (get-in % [2 :agent-id])) (posts calls))))

(def ^:private diagnosis
  {:fault :work :judge "judge" :receipt "first-note.md" :words fault-words})

(deftest diagnosis-examples-as-whole-clicks
  (doseq [[label review numbers kind asked expected]
          [["work at fault" {:first-report (faulted :work) :rebuttal agrees}
            [1/10 9/10 2/11] :returned ["worker" "judge" "worker"] {:rebuttal nil :diagnosis diagnosis}]
           ;; The loopback seats have no split answer: stop after the fill.
           ["statement at fault" {:first-report (faulted :statement) :rebuttal agrees}
            [1/10 1/2 2/11] :length-reached ["worker" "judge" "worker"]
            {:rebuttal nil :diagnosis (assoc diagnosis :fault :statement)}]
           ["passed after the argument" {:first-report first-fail :rebuttal argues :second-report second-pass}
            [9/10 9/10 18/19] :delivered ["worker" "judge" "worker" "judge"] :pass]
           ["failed again" {:first-report first-fail :rebuttal argues :second-report second-fail}
            [1/10 9/10 2/11] :returned ["worker" "judge" "worker" "judge"] :fail]]]
    (with-review review
      (fn [{:keys [options calls commit]}]
        (let [ending (entry/click! (if (= label "statement at fault") (assoc options :length 3)
                                       (dissoc options :length)))
              entry (fill-entry (get (saved options) "a"))
              audit (get entry 6)
              page (ending-page ending)
              jobs (peek (filterv :work (:jobs ending)))]
          (testing label
            (is (= numbers (beliefs-read-back options)))
            (when kind (is (= kind (:kind ending))))
            (is (= asked (fill-posts calls)))
            (is (= :recorded-mismatch (get-in audit [:first :value])))
            (is (= commit (get-in audit [:first :artifact-revision])))
            (is (= (when (= label "statement at fault") 1/2) (:typing-after audit)))
            (is (= {:job-id "job-worker-2" :seat "worker"} (:rebuttal jobs)))
            (is (= (when (= 4 (count asked)) {:job-id "job-judge-2" :seat "judge"}) (:second-judge jobs)))
            (case expected
              :pass (do (is (= ["Please check the replay." :passing-witness nil]
                               [(get-in audit [:review :rebuttal 0]) (get-in audit [:review :rebuttal 1 :value])
                                (get-in audit [:review :diagnosis])]))
                        (is (= :passing-witness (get-in entry [2 :value])))
                        (is (str/includes? page "The work was judged to match the statement, and the hole is filled."))
                        (is (str/includes? page "The second reading replaces the first.")))
              :fail (do (is (= ["Please check the replay." :recorded-mismatch]
                               [(get-in audit [:review :rebuttal 0]) (get-in audit [:review :rebuttal 1 :value])]))
                        (is (= :recorded-mismatch (get-in entry [2 :value]))))
              (is (= expected (:review audit))))
            (is (:valid? (read-edn ending "run-check.edn")))))))))

(deftest a-repeated-commit-gets-no-added-question
  (with-retry [{:value :recorded-mismatch} {:value :recorded-mismatch}]
    (fn [{:keys [options calls]}]
      (let [result (entry/click! (assoc options :length 2))
            {:keys [before after verdict]} (move-file result 2 "record.edn")]
        (is (= [:length-reached 2] ((juxt :kind :moves) result)))
        (is (= [:rejected [:attempt-fill "initial"] :reused-revision verdict] (peek (:trail after))))
        (is (= (:mission before) (:mission after)))
        (is (= 1 (count (filter #(rebuttal? (get % 2)) (posts calls)))))
        (is (contains? (:record (move-file result 1 "seats.edn")) :rebuttal))
        (is (not (contains? (:record (move-file result 2 "seats.edn")) :rebuttal)))))))

(deftest a-silent-or-unreadable-added-answer-keeps-the-failure
  (let [failure {:rebuttal nil :diagnosis diagnosis}]
    (doseq [[label review expected]
            [["worker silent" {:first-report (faulted :work) :rebuttal :silent} failure]
             ["worker agrees" {:first-report (faulted :work) :rebuttal agrees} failure]
             ["second judge silent" {:first-report (faulted :work) :rebuttal argues :second-report :silent}
              (assoc failure :rebuttal ["Please check the replay." nil])]
             ["second answer unreadable" {:first-report (faulted :work) :rebuttal argues :second-report :unreadable}
              (assoc failure :rebuttal ["Please check the replay." nil])]]]
      (with-review review
        (fn [{:keys [options]}]
          (let [ending (entry/click! (dissoc options :length))
                entry (fill-entry (get (saved options) "a"))]
            (testing label
              (is (= :returned (:kind ending)))
              (is (= [1/10 9/10 2/11] (beliefs-read-back options)))
              (is (= :recorded-mismatch (get-in entry [2 :value])))
              (is (= expected (get-in entry [6 :review]))))))))))

(deftest an-added-job-without-a-readable-cost-ends-the-click-after-saving
  (doseq [[label review asked job]
          [["argument" {:first-report first-fail :rebuttal argues :second-report second-pass
                        :missing-jobs #{"job-worker-2"}} ["worker" "judge" "worker"] "job-worker-2"]
           ["second reading" {:first-report first-fail :rebuttal argues :second-report second-pass
                              :missing-jobs #{"job-judge-2"}} ["worker" "judge" "worker" "judge"] "job-judge-2"]]]
    (with-review review
      (fn [{:keys [options calls]}]
        (let [ending (entry/click! (dissoc options :length))
              entry (fill-entry (get (saved options) "a"))
              seats (move-file ending 3 "seats.edn")
              record (move-file ending 3 "record.edn")
              brief (briefing/page (briefing/read-clicks [(:directory ending)]))
              page (ending-page ending)]
          (testing label
            (is (= asked (fill-posts calls)))
            (is (= [:unmeasured "a.edn"] [(:kind ending) (:saved ending)]))
            (is (= [1/10 9/10] (subvec (beliefs-read-back options) 0 2)))
            (is (= {:rebuttal ["Please check the replay." nil] :diagnosis nil} (get-in entry [6 :review])))
            (is (= :incomplete (get-in record [:receipt :mark 0])))
            (is (= [job] (get-in record [:receipt :mark 2])))
            (is (contains? (get-in seats [:record :step-cost :unknown])
                           (if (= label "argument") :rebuttal :second-judge)))
            (is (not (contains? (get-in seats [:record :step-cost]) :tokens)))
            (doseq [text [page brief]]
              (is (str/includes? text "partly measured"))
              (is (str/includes? text job)))
            (is (str/includes? brief "asked the worker for 1 argument and the judge for "))))))))

(deftest an-unreadable-first-fault-is-not-counted
  (with-review {:first-report (assoc first-fail :fault {:at :elsewhere :words fault-words}) :rebuttal argues}
    (fn [{:keys [options calls]}]
      (let [ending (entry/click! (dissoc options :length))
            state (get (saved options) "a")
            page (ending-page ending)]
        (is (= [:no-verdict :invalid-fault] ((juxt :kind :refusal) ending)))
        (is (= ["worker" "judge"] (fill-posts calls)))
        (is (nil? (fill-entry state)))
        (is (= 1/2 (lifecycle/prior state [:attempt-fill "initial"])))
        (is (str/includes? page "answered :recorded-mismatch with the note first-note.md"))
        (is (str/includes? page (pr-str {:at :elsewhere :words fault-words})))
        (is (str/includes? page "(unknown fault)"))
        (is (str/includes? page "The reading was not counted."))))))

;; P-A9-55C. PartRefutedClick at 6c69a2b116: the first two clicks of the
;; split example, then B through the loopback seats. The judge's note is a
;; real file; its SHA-256 is the reading's revision.
(defn- note! [dir name]
  (let [file (io/file (str dir) "notes" name)]
    (io/make-parents file)
    (spit file (str "Judgment note " name ".\n"))
    (str (.getCanonicalPath file))))

(defn- part-jobs
  "The nine split jobs and A's work of three-click-jobs, then third-jobs."
  [third-jobs]
  (fn [hash repo dir]
    (into (vec (take 11 (three-click-jobs hash repo))) (third-jobs repo dir))))

(def ^:private b-not-done
  (assoc (reply "worker" {:text-sha256 @#'review/list-hash :not-done "cannot produce this part"}) :job-id "b-work"))

(defn- part-judge [report]
  (assoc (reply "work-judge" (merge {:text-sha256 @#'review/list-hash :evidence :external-judgment} report))
         :job-id "b-part"))

(defn- impossible-after-not-done [_ dir]
  [b-not-done (part-judge {:as-stated :cannot-be-done :receipt (note! dir "b.md")})])

(defn- run-clicks [options n]
  (mapv (fn [_] (entry/click! options)) (range n)))

(defn- notes-in [state]
  (filterv #(= :part-refuted (first %)) (:trail state)))

(deftest three-clicks-and-a-part-found-impossible
  (with-three-clicks {:jobs (part-jobs impossible-after-not-done) :missing #{}}
    (fn [options calls]
      (let [before-one (:chance (feasibility/from-save nil))
            [one two] (run-clicks options 2)
            before-three (get (saved options) "a")
            three (entry/click! options)
            after-three (get (saved options) "a")
            record (move-file three 1 "record.edn")
            seats (move-file three 1 "seats.edn")
            trail (:trail after-three)
            at (.indexOf ^java.util.List trail (last (notes-in after-three)))
            note (get-in trail [at 1])
            attempt (get trail (dec at))
            brief (briefing/page (briefing/read-clicks [(:directory three)]))
            four (entry/click! options)
            after-four (get (saved options) "a")
            five (entry/click! options)]
        (is (= [:length-reached :length-reached] (mapv :kind [one two])))
        (doseq [page (split-pages two)]
          (is (str/includes? page "Chance of success: 27/28."))
          (is (str/includes? page "Chance of success: 18/19.")))
        (is (= [[:attempt-fill "B"]] [(:action record)]))
        (is (= :returned (:kind three)))
        (is (= ["worker" "work-judge"] (take-last 2 (list-posts calls))))
        (is (= [:not-done 18/19 2/3] [(first attempt) (get-in attempt [1 :prior]) (get-in attempt [1 :posterior])]))
        (is (= [nil "initial" ["A"] ["B"] [0] ["A"]]
               ((juxt :reason :parent :stayed :removed :ended :credited) note)))
        (is (= (host/sha256 (Files/readAllBytes (.toPath (io/file (str (:root options)) "notes" "b.md"))))
               (get-in note [:reading :artifact-revision])))
        (is (= ["initial" "A"] (mapv #(get-in % [:hole :id]) (get-in after-three [:mission :rows]))))
        (is (= [81/122 243/244] (mapv :belief (get-in after-three [:mission :rows]))))
        (is (= [:passing-witness :recorded-mismatch] (mapv :value (:readings (feasibility/from-save after-three)))))
        (is (= [2/3 18/19 2/3] [before-one (:chance (feasibility/from-save before-three))
                                (:chance (feasibility/from-save after-three))]))
        (is (= 1 (count (notes-in after-three))))
        (is (= {:index 0 :answer :cannot-be-done :effect :attached} (:question seats)))
        (is (= {:job-id "b-part" :seat "work-judge"} (get-in three [:jobs 0 :part-judge])))
        (is (= "work-judge" (get-in seats [:record :part-judge :agent-id])))
        (is (:valid? (read-edn three "run-check.edn")))
        (is (str/includes? brief (str "Asked whether a part can be done as stated: 1. Answered \"cannot be done\": 1. "
                                      "Unusable or unanswered: 0. Sent with the failed attempt but not taken by the click: 0.")))
        (is (= [:returned 0] [(:kind four) (:moves four)]))
        (is (= 2/11 (:chance (feasibility/from-save after-four))))
        (is (not= "a" (:mission five)))))))

(deftest a-reading-the-click-refuses-moves-no-row
  ;; Refuted.refusal, each reason reached through the click by bending the
  ;; reading the frame would send. The record still says what was sent.
  (doseq [[reason bend] [[:no-standing-split (fn [v] (assoc v 2 7))]
                         [:not-open (fn [v] (assoc-in v [3 :hole-id] "A"))]
                         [:not-independent (fn [v] (assoc-in v [3 :judge] (get-in v [3 :author])))]
                         [:not-mismatch (fn [v] (assoc-in v [3 :value] :passing-witness))]
                         [:used-revision (fn [v] (assoc-in v [3 :artifact-revision] ""))]]]
    (with-three-clicks {:jobs (part-jobs impossible-after-not-done) :missing #{}}
      (fn [options _]
        (run-clicks options 2)
        (let [send seats/with-reading
              three (with-redefs [seats/with-reading
                                  (fn [reply index answer]
                                    (let [sent (send reply index answer)]
                                      (if (= :with-reading (get-in sent [:reply 0])) (update sent :reply bend) sent)))]
                      (entry/click! options))
              state (get (saved options) "a")
              [_ note] (last (notes-in state))
              brief (briefing/page (briefing/read-clicks [(:directory three)]))]
          (is (= reason (:reason note)) (name reason))
          (is (= [nil [] [] [] []] ((juxt :parent :stayed :removed :ended :credited) note)))
          (is (= ["A" "B"] (mapv #(get-in % [:hole :id]) (get-in state [:mission :rows]))))
          (is (= [243/244 2/3] (mapv :belief (get-in state [:mission :rows]))))
          (is (= :attached (get-in (move-file three 1 "seats.edn") [:question :effect])))
          (is (str/includes? brief "Sent with the failed attempt but not taken by the click: 1.")))))))

(deftest part-questions-that-attach-nothing
  (doseq [[label third missing reason kind]
          [["can be done" (fn [_ dir] [b-not-done (part-judge {:as-stated :can-be-done :receipt (note! dir "b.md")})])
            #{} :can-be-done nil]
           ["silent judge" (fn [_ _] [b-not-done (assoc (part-judge {}) :state "failed")]) #{} :unusable nil]
           ["unusable answer" (fn [_ dir] [b-not-done (part-judge {:as-stated :maybe :receipt (note! dir "b.md")})])
            #{} :unusable nil]
           ["missing note" (fn [_ dir] [b-not-done (part-judge {:as-stated :cannot-be-done
                                                               :receipt (str (io/file (str dir) "no-such-note.md"))})])
            #{} :unusable nil]
           ["unmeasured job" impossible-after-not-done #{"b-part"} :unusable :unmeasured]]]
    (with-three-clicks {:jobs (part-jobs third) :missing missing}
      (fn [options _]
        (run-clicks options 2)
        (let [three (entry/click! options)
              state (get (saved options) "a")
              seats (move-file three 1 "seats.edn")]
          (testing label
            (when kind (is (= kind (:kind three))))
            (is (empty? (notes-in state)))
            (is (= ["A" "B"] (mapv #(get-in % [:hole :id]) (get-in state [:mission :rows]))))
            (is (= 2/3 (get-in state [:mission :rows 1 :belief])))
            (is (= :not-done (first (peek (get-in (move-file three 1 "record.edn") [:after :trail])))))
            (is (= reason (get-in seats [:question :reason])))
            (is (= :none (get-in seats [:question :effect])))
            (when (= label "unmeasured job")
              (is (= [:incomplete ["b-part"]] ((juxt first last) (get-in (move-file three 1 "record.edn") [:receipt :mark]))))
              (is (str/includes? (ending-page three) "partly measured")))))))))

(deftest a-pass-on-a-part-asks-no-further-question
  (with-three-clicks
    (fn [options calls]
      (let [results (run-clicks options 3)
            seats (move-file (peek results) 1 "seats.edn")
            prompt (get-in seats [:record :judge :request :prompt])]
        (is (= :delivered (:kind (peek results))))
        (is (= ["worker" "work-judge"] (take-last 2 (list-posts calls))))
        (is (str/includes? prompt "one part of a divided hole"))
        (is (= {:index 0 :effect :none :reason :unusable :refusal :missing-as-stated} (:question seats)))
        (is (empty? (notes-in (get (saved options) "a"))))))))

(defn- reviewed-b [second-report]
  (fn [{:keys [repo detached]} dir]
    (let [hash @#'review/list-hash
          judged (fn [report id] (assoc (reply "work-judge" (merge {:text-sha256 hash :evidence :external-judgment
                                                                    :assumed []} report)) :job-id id))]
      [(assoc (reply "worker" {:text-sha256 hash :artifact {:repo repo :commit detached} :what "Work recorded."})
              :job-id "b-work")
       (judged {:value :recorded-mismatch :as-stated :cannot-be-done :receipt (note! dir "first.md")} "b-first")
       (assoc (reply "worker" {:text-sha256 hash :argument "Please read the commit again."}) :job-id "b-argument")
       (judged (assoc second-report :receipt (note! dir "second.md")) "b-second")])))

(deftest only-the-answer-beside-the-standing-reading-counts
  (doseq [[label second-report reason]
          [["second reading passes" {:value :passing-witness :as-stated :cannot-be-done} :not-a-failure]
           ["second reading fails, can be done" {:value :recorded-mismatch :as-stated :can-be-done} :can-be-done]]]
    (with-three-clicks {:jobs (part-jobs (reviewed-b second-report)) :missing #{}}
      (fn [options calls]
        (run-clicks options 2)
        (let [asked (count (list-posts calls))
              three (entry/click! options)
              state (get (saved options) "a")
              seats (move-file three 1 "seats.edn")]
          (testing label
            (is (= ["worker" "work-judge" "worker" "work-judge"] (take 4 (drop asked (list-posts calls)))))
            (is (empty? (notes-in state)))
            (is (= reason (get-in seats [:question :reason])))
            (is (= :none (get-in seats [:question :effect])))
            (is (str/includes? (get-in seats [:record :second-judge :request :prompt]) "one part of a divided hole"))))))))

(deftest without-a-split-nothing-is-asked
  (with-run :recorded-mismatch
    (fn [{:keys [options calls]}]
      (let [ending (entry/click! (dissoc options :length))
            seats (move-file ending 3 "seats.edn")]
        (is (not (contains? seats :question)))
        (is (not (contains? seats :split-index)))
        (is (not (contains? (:record seats) :part-judge)))
        (is (not-any? #(str/includes? (str (get-in % [2 :prompt])) "divided hole") (posts calls)))
        (is (not (str/includes? (briefing/page (briefing/read-clicks [(:directory ending)])) "can be done as stated")))))))


(deftest fuel-complete-first-choices-match-the-ordinary-click
  ;; WholeClick.enoughRun and SituatedPlanFuel.completeChoice at 761fc87acf.
  ;; Both clicks use the same source, revision and loopback replies.
  (with-run :passing-witness
    (fn [{:keys [options]}]
      (let [ordinary-options (assoc options :root (str (io/file (:root options) "ordinary")))
            bounded-options (assoc options :root (str (io/file (:root options) "bounded")))
            settings entry/provisional
            ordinary (with-redefs [entry/provisional #(dissoc (settings) :fuel)]
                       (entry/click! (assoc ordinary-options :length 4)))
            result (entry/click! (assoc bounded-options :length 4))
            actions (fn [click] (mapv #(get (move-file click % "record.edn") :action) [1 2 3]))
            counts (fn [opts] (:counts (recorded-costs opts)))
            learned (fn [opts] (mapv #(get-in (book-on-disk opts) [% :counts]) [:upper :lower]))]
        (is (= :delivered (:kind ordinary) (:kind result)))
        (is (= {:valid? true :failures #{}}
               (read-edn ordinary "run-check.edn") (read-edn result "run-check.edn")))
        (is (= (actions ordinary) (actions result)))
        (is (= (saved ordinary-options) (saved bounded-options)))
        (is (= (counts ordinary-options) (counts bounded-options)))
        (is (= (learned ordinary-options) (learned bounded-options)))
        (is (= [260 2] ((juxt :fuel :plans-compared) result)))
        (is (= 260 (get-in (read-edn result "provisional.edn") [:fuel :value])))
        (is (= [2 2 1] (mapv #(count (get-in (move-file result % "comparison.edn") [:record :looked])) [1 2 3])))
        (is (= {:move {:kind :held-already}}
               (:terminal (read-edn result "trace.edn"))))
        (is (str/includes? (page-of result "moves" "1" "layer-2.txt") "Every plan was compared"))
        (is (str/includes? (ending-page result) "No count yet comes from a mission really worked on"))
        (is (str/includes? (briefing/page (briefing/read-clicks [(:directory result)]))
                           "The most plans any choice in these clicks compared was 2."))))))

(deftest fuel-zero-takes-the-typed-attempt-and-fresh-return
  ;; SituatedPlanFuel.atHalf and atZero. Prepare the typed state with the
  ;; two ordinary replies, as atHalf's first i q.
  (with-run :passing-witness
    (fn [{:keys [options calls]}]
      (let [typed (entry/click! (assoc options :length 2))
            state (get (saved options) "a")
            start (count (posts calls))
            result (entry/click! (assoc options :fuel 0 :length 1))
            step (move-file result 1 "record.edn")
            comparison (move-file result 1 "comparison.edn")]
        (is (= :length-reached (:kind typed)))
        (is (= 1/2 (get-in state [:mission :rows 0 :belief])))
        (is (= [["worker" "judge"] 0 0] [(vec (drop start (list-posts calls))) (:fuel result) (:plans-compared result)]))
        (is (= [:attempt-fill "initial"] (:action step)))
        (is (= [:nothing-looked-at 0 1] (get-in comparison [:record :label])))
        (is (= :delivered (:kind result)))
        (is (lifecycle/delivered (get (saved options) "a")))
        (is (str/includes? (ending-page result) "because attempting beats stopping."))
        (is (= {:valid? true :failures #{}} (read-edn result "run-check.edn"))))))
  (with-click nil
    (fn [{:keys [options calls]}]
      (let [result (entry/click! (assoc options :fuel 0))
            trace (read-edn result "trace.edn")]
        (is (empty? (posts calls)))
        (is (= [:returned 0 0] ((juxt :kind :fuel :plans-compared) result)))
        (is (= [:nothing-looked-at 0 2] (get-in trace [:terminal :record :label])))
        (is (= :returned (first (peek (get-in (saved options) ["a" :trail])))))
        (is (str/includes? (ending-page result) "Instead it returns to the operator."))
        (is (= {:valid? true :failures #{}} (read-edn result "run-check.edn")))))))

(deftest fuel-partial-leader-is-evidence-in-a-fresh-return
  (with-click nil
    (fn [{:keys [options calls]}]
      (let [result (entry/click! (assoc options :fuel 1))
            terminal (:terminal (read-edn result "trace.edn"))
            page (ending-page result)]
        (is (empty? (posts calls)))
        (is (= [:returned 1 1] ((juxt :kind :fuel :plans-compared) result)))
        (is (= [:best-found-within 1 1 1] (get-in terminal [:record :label])))
        (is (str/includes? page "This is evidence; it is not what the machine chose."))
        (is (str/includes? (page-of result "last-choice" "layer-2.txt") "Instead it returns to the operator."))
        (is (= {:valid? true :failures #{}} (read-edn result "run-check.edn")))))))

(deftest fuel-reaches-the-choice-after-a-skim
  (with-skim-click one-skim {:answers [:yes]}
    (fn [options calls]
      (let [result (entry/click! (assoc options :fuel 1))
            terminal (when (.exists (io/file (:directory result) "trace.edn"))
                       (:terminal (read-edn result "trace.edn")))]
        (is (= ["skimmer" "reader"] (list-posts calls)))
        (is (= [:returned 1 1] ((juxt :kind :fuel :plans-compared) result)))
        (is (= [:best-found-within 1 1 1] (get-in terminal [:record :label])))
        (is (= [:skim :returned] (mapv first (skim-trail options "a"))))
        (is (= {:valid? true :failures #{}} (read-edn result "run-check.edn")))))))

(deftest fuel-the-run-check-compares-the-supplied-number
  (with-click nil
    (fn [{:keys [options]}]
      (let [check whole/check
            numbers (atom [])
            checked (with-redefs [whole/check
                                  (fn [input length result]
                                    (let [same (check input length result)
                                          changed (check (assoc input :fuel 259) length result)]
                                      (swap! numbers conj [(:fuel input) same changed
                                                           (get-in result [:record :trace :moves 0 :comparison])])
                                      same))]
                      (entry/click! options))
            [[fuel same changed comparison]] @numbers]
        (is (= [:length-reached 260 2] ((juxt :kind :fuel :plans-compared) checked)))
        (is (= 260 fuel))
        (is (:valid? same))
        (is (= comparison (move-file checked 1 "comparison.edn")))
        (is (not (:valid? changed)))
        (is (contains? (:failures changed) :fuel))))))

(deftest fuel-refused-numbers-do-not-start-a-click
  (with-skim-click one-skim {:answers [:yes]}
    (fn [options calls]
      (doseq [fuel [-1 1/2 "two" nil]]
        (is (= {:kind :refused :refusal :invalid-plan-fuel}
               (entry/click! (assoc options :fuel fuel)))))
      (is (empty? (posts calls)))
      (is (not (.exists (io/file (:root options) "clicks"))))
      (is (not (.exists (saved-dir options)))))))


(defn- with-retype-run [answer fitter missing test-fn]
  (#'server/with-repo
   (fn [repo]
     (with-click {:mission-text (:text retype-example/view)
                  :missing-jobs missing
                  :retype-replies {:artifact (select-keys repo [:repo :commit]) :adequacy answer}}
       (fn [{:keys [options input calls]}]
         (let [reading ((:text input) "a")
               start (assoc-in local/fresh [:mission :rows 0 :hole :place :reading] reading)
               view (assoc retype-example/view :text-hash (:content-sha256 reading))
               [first-fit alternate] retype-example/supply
               supply [(assoc first-fit :reading reading)
                       (assoc alternate :reading reading :fitter fitter)]
               fits [:fit (mapv (fn [p q] [p q lifecycle/fit-yes]) supply
                                [retype-example/old retype-example/new-statement])]
               ready (lifecycle/apply view start [:fit-row "initial"] fits)
               file (io/file (saved-dir options) "a.edn")
               library {:patterns (mapv (fn [{[id hash] :key parts :parts}]
                                          (assoc parts :id id :hash hash))
                                        (:library view))
                        :unread []}
               encoded (store/encode "a" ready supply)]
           (is (string? encoded) (pr-str encoded))
           (.mkdirs (saved-dir options))
           (spit file encoded)
           (with-redefs [catalogue/read-library (constantly library)]
             (test-fn (assoc options :fuel 3 :length 4) calls ready supply view))))))))

(defn- replacement-question [result]
  (get-in (move-file result 3 "seats.edn") [:record :judge :request]))

(deftest retype-replacement-is-judged-and-attempted
  ;; WholeClickRetype.whole, counted and facts at 761fc87acf.
  (with-retype-run :adequate "author" #{}
    (fn [options calls ready supply view]
      (let [result (entry/click! options)
            moves (mapv #(move-file result % "record.edn") [1 2 3 4])
            [_ fault rewrite attempt] moves
            after (get (saved options) "a")
            request (replacement-question result)
            prompt (:prompt request)
            actions [local/typing local/fill local/typing-alt local/fill]]
        (is (= [:delivered 4 3 3] ((juxt :kind :moves :fuel :plans-compared) result)))
        (is (= actions (mapv :action moves)))
        (is (= [nil nil retype-example/expected nil] (mapv :withdrawal moves)))
        (is (= [nil nil :by-convention nil] (mapv :convention moves)))
        (is (= 1 (:conventions (read-edn result "trace.edn"))))
        (is (= [1/2 1/10 1/2 9/10] (mapv #(lifecycle/prior (:after %) local/fill) moves)))
        (is (= [9/10 1/2 9/10 9/10] (mapv #(lifecycle/typing-belief (:after %) "initial") moves)))
        (is (= [:fitted :fitted :typing :fill :typing :fill] (mapv first (:trail after))))
        (is (= (:trail ready) (subvec (:trail after) 0 2)))
        (let [journal (:log (move-file result 3 "occasions.edn"))]
          (is (= [:superseded "The row's statement changed or was taken off."]
                 (get-in journal [(- (count journal) 2) 1 :disposition])))
          (is (= retype-example/new-statement (get-in (peek journal) [1 :need :version 2]))))
        (is (= (table/persisted (:after fault))
               (table/persisted (lifecycle/apply view (:before fault) local/fill (:verdict fault)))))
        (is (= (table/persisted (:after rewrite))
               (table/persisted (:saved (retype/write view (:before rewrite) retype-example/expected
                                                     local/typing-alt (:verdict rewrite))))))
        (is (= after (table/persisted (lifecycle/apply view (:before attempt) local/fill (:verdict attempt)))))
        (is (= "The finding." (get-in fault [:after :trail 3 6 :review :diagnosis :words])))
        (is (= {:kind :typed :statement retype-example/old}
               (get-in fault [:after :mission :rows 0 :hole :typing])))
        (is (= {:kind :typed :statement retype-example/new-statement}
               (get-in rewrite [:after :mission :rows 0 :hole :typing])))
        (is (= (table/persisted (:after attempt)) after))
        (is (= supply (get-in (store/read-store (saved-dir options)) [:patterns "a"])))
        (is (= "reader" (:to request)))
        (is (= retype-example/new-statement (:statement request) (get-in rewrite [:verdict 2])))
        (is (str/includes? prompt (str "The previous statement was:\n" retype-example/old)))
        (is (str/includes? prompt "found that statement at fault and wrote:\nThe finding."))
        (is (str/includes? prompt (str "Proposed statement: " retype-example/new-statement)))
        (is (= ["reader" "worker" "judge" "worker" "reader" "worker" "judge"]
               (mapv #(get-in % [2 :agent-id]) (posts calls))))
        (is (= {:valid? true :failures #{}} (read-edn result "run-check.edn")))
        (doseq [page [(ending-page result) (briefing/page (briefing/read-clicks [(:directory result)]))]]
          (is (str/includes? page "The old statement was taken off the row."))
          (is (str/includes? page "By convention")))
        (let [n (count (posts calls))
              again (entry/click! options)]
          (is (= :no-mission (:kind again)))
          (is (= n (count (posts calls))))
          (is (= after (get (saved options) "a"))))))))

(deftest retype-inadequate-keeps-the-failed-chance
  (with-retype-run :inadequate "author" #{}
    (fn [options calls _ _ _]
      (let [result (entry/click! options)
            move (move-file result 3 "record.edn")
            after (:after move)
            next (move-file result 3 "next.edn")
            n (count (posts calls))]
        (is (= retype-example/expected (:withdrawal move)))
        (is (= :inadequate (get-in move [:verdict 4])))
        (is (= {:kind :untyped} (get-in after [:mission :rows 0 :hole :typing])))
        (is (= 1/10 (lifecycle/prior after local/fill)))
        (is (= :inadequate (get-in after [:trail 4 1 :observation :verdict])))
        (is (not= local/typing-alt (:action next)))
        (is (= 5 n))
        (is (= {:valid? true :failures #{}} (read-edn result "run-check.edn")))
        (let [again (entry/click! options)]
          (is (not= local/typing-alt (:action again)))
          (is (= n (count (posts calls)))))))))

(deftest retype-no-usable-answer-keeps-the-faulted-row
  ;; TypingVerdict at this pin has only adequate and inadequate.
  (doseq [[answer reason] [[:unreadable :no-block] [:cannot-tell :invalid-adequacy]]]
    (with-retype-run answer "author" #{}
      (fn [options calls _ _ _]
        (let [result (entry/click! options)
              failed (:after (move-file result 2 "record.edn"))]
          (is (= [:no-verdict reason] ((juxt :kind :refusal) result)))
          (is (= (table/persisted failed) (get (saved options) "a")))
          (is (= 1/10 (lifecycle/prior failed local/fill)))
          (is (= 5 (count (posts calls))))
          (is (not (.exists (io/file (:directory result) "moves" "3" "record.edn")))))))))

(deftest retype-unmeasured-answer-is-saved
  (with-retype-run :adequate "author" #{"retype-job-5"}
    (fn [options calls _ _ _]
      (let [result (entry/click! options)
            move (move-file result 3 "record.edn")
            after (get (saved options) "a")]
        (is (= [:unmeasured [:unknown ["retype-job-5"]]] ((juxt :kind :mark) result)))
        (is (= retype-example/expected (:withdrawal move)))
        (is (= (table/persisted (:after move)) after))
        (is (= 1/2 (lifecycle/prior after local/fill)))
        (is (= 5 (count (posts calls))))
        (is (= {:valid? true :failures #{}} (read-edn result "run-check.edn")))))))

(deftest retype-fitter-cannot-judge-the-replacement
  (with-retype-run :adequate "reader" #{}
    (fn [options calls _ _ _]
      (let [result (entry/click! options)]
        (is (= [:no-verdict :same-seat] ((juxt :kind :refusal) result)))
        (is (= ["reader" "worker" "judge" "worker"] (mapv #(get-in % [2 :agent-id]) (posts calls))))
        (is (= (table/persisted (:after (move-file result 2 "record.edn")))
               (get (saved options) "a")))
        (says? result "A different seat must judge the statement. No question was sent.")))))

(deftest retype-withdrawal-refusal-ends-before-asking
  (with-retype-run :adequate "author" #{}
    (fn [options calls _ _ _]
      (let [withdrawal retype/withdrawal
            result (with-redefs [retype/withdrawal (fn [view before patterns action]
                                                   (if (= local/typing-alt action)
                                                     {:refusal :unreadable}
                                                     (withdrawal view before patterns action)))]
                     (entry/click! options))]
        (is (= [:outside-lean [:withdrawal-refusal :unreadable]]
               ((juxt :kind :reason) result)))
        (is (= 4 (count (posts calls))))
        (is (= (table/persisted (:after (move-file result 2 "record.edn")))
               (get (saved options) "a")))))))

(deftest fuel-later-plan-refusal-keeps-the-prefix-maximum
  (with-click nil
    (fn [{:keys [options]}]
      (let [decide replan/decide
            result (with-redefs [replan/decide
                                 (fn [view state supply length fuel & [readings]]
                                   (if (= :fitted (first (peek (:trail state))))
                                     {:refusal :fixture}
                                     (decide view state supply length fuel readings)))]
                     (entry/click! (assoc options :length 2)))]
        (is (= [:outside-lean 260 2] ((juxt :kind :fuel :plans-compared) result)))
        (is (= [:plan-refusal :fixture] (:reason result)))
        (is (= [:fitted] (mapv first (get-in (saved options) ["a" :trail]))))))))

(defn- occasion-of [options]
  (:value (occasions/read-occasion (:root options) "a")))

(defn- click-name-of [ending]
  (.getName (io/file (:directory ending))))

(deftest click-occasions-fit-typing-and-fill
  (with-run :passing-witness
    (fn [{:keys [options]}]
      (let [ending (entry/click! (assoc options :length 3))
            click (click-name-of ending)
            at (ledger/instant-number click)
            file (occasion-of options)
            log (:log file)
            closing (filterv #(= :closed (first %)) log)]
        (is (= :delivered (:kind ending)))
        (is (= file (move-file ending 3 "occasions.edn")))
        (is (= [3 {:click click :move 2}] ((juxt :trail :through) file)))
        (is (= [:opened :closed :opened :closed :opened :closed] (mapv first log)))
        (is (= [:fit :typing :work] (mapv #(get-in % [:need :kind]) (occasion-record/openings log))))
        (is (= [at at at] (mapv #(get-in % [:at-boundary :date]) (occasion-record/openings log))))
        (is (= [nil 0 1] (mapv #(get-in % [:at-boundary :place :move]) (occasion-record/openings log))))
        (is (= [[0 0] [1 1] [2 2]]
               (mapv (fn [e] ((juxt :move :trail) (get-in e [1 :disposition 1 :result :place]))) closing)))
        (is (= [:unknown :unknown :unknown] (mapv #(get-in % [1 :disposition 2]) closing)))
        (is (= {:needed 3 :alone 0 :with-help 0 :still-open 0 :withdrawn-or-superseded 0 :help-unknown 3}
               (occasion-record/counts log {:start at :end-exclusive (inc' at) :cutoff at})))
        (is (:valid? (read-edn ending "run-check.edn")))))))

(deftest click-occasions-start-even-with-zero-moves
  (with-click {}
    (fn [{:keys [options calls]}]
      (let [ending (entry/click! (assoc options :length 0))
            file (occasion-of options)]
        (is (= :length-reached (:kind ending)))
        (is (empty? (posts calls)))
        (is (= {:click (click-name-of ending) :move nil} (:through file)))
        (is (= 0 (:trail file)))
        (is (= 1 (count (:log file))))))))

(deftest click-occasions-a-boundary-refusal-keeps-the-result-pending
  (with-click {}
    (fn [{:keys [options]}]
      (let [boundary occasion-log/at-boundary
            result (with-redefs [occasion-log/at-boundary
                                (fn [state view saved at prefix trigger coverage]
                                  (if (some? (get-in at [:place :move]))
                                    {:status :refused :reason :fixture :state state}
                                    (boundary state view saved at prefix trigger coverage)))]
                     (entry/click! options))
            file (occasion-of options)]
        (is (= [:refused :occasions :boundary :fixture]
               ((juxt :kind :refusal :occasion-stage :reason) result)))
        (is (string? (:saved result)))
        (is (= 1 (count (:log file)) (count (:pending file))))
        (is (= file (move-file result 1 "occasions.edn")))
        (says? result "The occasion boundary refused this save" "The move was saved.")))))

(deftest click-occasions-an-unread-move-is-named-by-recovery
  (with-click {}
    (fn [{:keys [options]}]
      (let [result (with-redefs [occasion-log/after-move (constantly {:status :refused :reason :fixture})]
                     (entry/click! options))
            restarted (ledger/start! (:root options) (saved options))]
        (is (= [:occasions :after-move :fixture]
               ((juxt :refusal :occasion-stage :reason) result)))
        (is (= {:refusal :fixture} (move-file result 1 "occasions.edn")))
        (is (some? (get (saved options) "a")))
        (is (= {:reason :fixture :place {:click (click-name-of result) :move 0}}
               (get-in restarted [:occasion-refusals "a"])))
        (is (nil? (get-in (occasion-of options) [:through :move])))))))

(deftest click-occasions-other-mission-refusals-are-said-without-stopping
  (with-click {}
    (fn [{:keys [options calls]}]
      (let [first-click (entry/click! options)
            corrupt (io/file (:root options) "occasions" "a.edn")
            read-input readings/read-input!
            n (count (posts calls))]
        (is (= :length-reached (:kind first-click)))
        (spit corrupt "{")
        (let [result (with-redefs [readings/read-input!
                                  (fn [paths saves]
                                    (let [input (read-input paths saves)
                                          read-text (:text input)]
                                      (-> input
                                          (assoc :raw (walk/postwalk-replace {"a" "z"} (:raw input)))
                                          (assoc :text (fn [id] (read-text (if (= id "z") "a" id)))))))]
                       (entry/click! options))]
          (is (= [:length-reached "z"] ((juxt :kind :mission) result)))
          (is (= :edn (get-in result [:occasion-refusals "a" :reason])))
          (is (< n (count (posts calls))))
          (is (= "{" (slurp corrupt)))
          (says? result "The occasion record for a could not be recovered"))))))

(deftest click-occasions-chosen-file-refuses-before-a-move
  (with-click {}
    (fn [{:keys [options calls]}]
      (let [path (io/file (:root options) "occasions" "a.edn")]
        (io/make-parents path)
        (spit path "{")
        (let [ending (entry/click! options)]
          (is (= [:refused :occasions :read :edn]
                 ((juxt :kind :refusal :occasion-stage :reason) ending)))
          (is (empty? (posts calls)))
          (says? ending "could not read this mission's occasion file"))))))

(defn- stop-occasion-click [options move order]
  (let [files (atom nil)
        seen (atom 0)
        saved-index (atom 0)
        original-write store/write!
        original-edn @#'entry/write-edn!
        original-cost ledger/write-costs!
        original-book ledger/write-preferences!
        crash (ex-info "Interrupted fixture" {})]
    (with-redefs [store/write! (fn [dir previous result]
                                 (let [i (swap! saved-index inc)]
                                   (when (and (= i move) (= order :before-mission)) (throw crash))
                                   (let [out (original-write dir previous result)]
                                     (when (and (= i move) (= order :mission)) (throw crash))
                                     out)))
                  entry/write-edn! (fn [dir name value]
                                     (let [out (original-edn dir name value)]
                                       (when (and (= name "write.edn") (= move (swap! seen inc)) (= order :write-note))
                                         (throw crash))
                                       out))
                  ledger/write-costs! (fn [root previous next]
                                        (let [out (original-cost root previous next)]
                                          (when (and (= move @saved-index) (= order :costs)) (throw crash))
                                          out))
                  ledger/write-preferences! (fn [root previous next]
                                              (let [out (original-book root previous next)]
                                                (when (and (= move @saved-index) (= order :preferences))
                                                  (throw crash))
                                                out))]
      (is (identical? crash
                      (try (entry/click! (assoc options :length 2 :on-start #(reset! files %)))
                           (catch clojure.lang.ExceptionInfo e e)))))
    {:directory @files}))

(deftest click-occasions-recover-only-a-saved-move
  (doseq [move [1 2] order [:before-mission :mission :write-note :costs :preferences]]
    (testing (str move " " order)
      (with-click {}
        (fn [{:keys [options]}]
          (let [ending (stop-occasion-click options move order)
                prospect (move-file ending move "occasions.edn")
                before (occasion-of options)
                expected (if (= order :before-mission) before prospect)]
            (is (not= before prospect))
            (is (nil? (:occasion-refusals (ledger/start! (:root options) (saved options)))))
            (is (= expected (occasion-of options)))
            (let [file (io/file (:root options) "occasions" "a.edn")
                  snapshot (slurp file)]
              (is (nil? (:occasion-refusals (ledger/start! (:root options) (saved options)))))
              (is (= snapshot (slurp file))))))))))

(deftest click-occasions-recover-before-a-skim-changes-the-mission
  (let [at-post (atom nil)]
    (with-skim-click one-skim {:answers [:yes]
                              :on-post (fn [root n]
                                         (when (zero? n)
                                           (reset! at-post (occasion-of {:root (str root)}))))}
      (fn [options calls]
        (let [interrupted (stop-occasion-click (dissoc options :reader) 1 :mission)
              prospect (move-file interrupted 1 "occasions.edn")
              result (entry/click! options)]
          (is (seq (skim-posts calls)))
          (is (= prospect @at-post))
          (is (= :skim (get-in (saved options) ["a" :trail 1 0])))
          (is (some? (read-edn result "skim.edn"))))))))

(deftest click-occasions-a-divergent-log-is-not-published
  (with-click {}
    (fn [{:keys [options]}]
      (let [ending (stop-occasion-click options 1 :mission)
            root (:root options)
            file (io/file root "occasions" "a.edn")
            observed (occasion-of options)
            changed (assoc-in observed [:log 0 1 :trigger] "A different opening.")]
        (is (= :written (:status (occasions/write-occasion! root "a" observed changed))))
        (let [bytes (slurp file)
              restarted (ledger/start! root (saved options))]
          (is (= :occasion-log-prefix (get-in restarted [:occasion-refusals "a" :reason])))
          (is (= bytes (slurp file)))
          (is (not= (move-file ending 1 "occasions.edn") (occasion-of options))))))))

(deftest click-occasions-a-refused-last-write-leaves-a-recoverable-move
  (with-click {}
    (fn [{:keys [options]}]
      (let [publish occasions/write-occasion!
            ending (with-redefs [occasions/write-occasion!
                                (fn [root id previous next]
                                  (if (some? (get-in next [:through :move]))
                                    {:status :refused :refusal :fixture}
                                    (publish root id previous next)))]
                     (entry/click! options))
            expected (move-file ending 1 "occasions.edn")]
        (is (= [:occasions :write :fixture] ((juxt :refusal :occasion-stage :reason) ending)))
        (is (= :written (:status (move-file ending 1 "write.edn"))))
        (is (nil? (get-in (occasion-of options) [:through :move])))
        (is (nil? (:occasion-refusals (ledger/start! (:root options) (saved options)))))
        (is (= expected (occasion-of options)))
        (says? ending "could not write this mission's occasion file" "The move was saved.")))))

(defn- offers-path [result n]
  (io/file (:directory result) "moves" (str n) "offers.edn"))

(deftest fit-offers-match-the-moves-own-view-and-saves
  ;; PatternOffers.fromMove, entryAt and offeredStatus.
  (with-click {}
    (fn [{:keys [options views]}]
      (let [result (entry/click! options)
            record (move-file result 1 "record.edn")
            file (offers-path result 1)
            raw (edn/read-string (slurp file :encoding "UTF-8"))
            restored (ending/read-offers file)
            expected (offers/from-move (click-id result) 1 (first @views)
                                       (:before record) (:after record) (:action record))]
        (is (= :length-reached (:kind result)))
        (is (instance? Long (:move raw)))
        (is (= (dissoc expected :not-judged) raw))
        (is (= expected restored))
        (is (= [["press" "press-v1"] ["other" "other-v1"]] (:offered restored)))
        (is (= [["other" "other-v1"]] (:not-judged restored)))
        (is (= 0 (get-in restored [:judged 0 :place])))
        (is (= ["press" "press-v1"]
               (get-in record [:after :trail (get-in restored [:judged 0 :place]) 1 :pattern])))
        (says? result "This fit request offered 2 patterns."
               "1 offered pattern was not judged. That says nothing against any of them.")
        (is (= 1 (count (re-seq #"Pattern press was judged to fit\." (ending-page result)))))
        (when-let [dir (System/getProperty "pattern.offers.report")]
          (spit (io/file dir "ending.txt") (ending-page result) :encoding "UTF-8"))))))

(deftest offers-write-follows-the-save-and-machine-publications
  (with-click {}
    (fn [{:keys [options]}]
      (let [write @#'entry/write-edn!
            seen (atom [])
            result (with-redefs [entry/write-edn!
                                 (fn [dir filename value]
                                   (when (= "offers.edn" filename)
                                     (let [move-dir (str dir)
                                           write-file (io/file move-dir "write.edn")
                                           receipt (get (edn/read-string (slurp (io/file move-dir "record.edn"))) :receipt)
                                           oid (get-in (occasions/read-occasion (:root options) "a") [:value :through :move])]
                                       (swap! seen conj
                                              [(when (.isFile write-file) (:status (edn/read-string (slurp write-file))))
                                               (mapv first (get-in (saved options) ["a" :trail]))
                                               (contains? (:seen (recorded-costs options)) (:id receipt))
                                               (contains? (get-in (book-on-disk options) [:lower :seen]) (:id receipt))
                                               oid])))
                                   (write dir filename value))]
                     (entry/click! options))]
        (is (= :length-reached (:kind result)))
        (is (= [[:written [:fitted] true true 0]] @seen))
        (is (.isFile (offers-path result 1)))))))

(deftest offers-survive-each-downstream-refusal-and-follow-only-a-saved-mission
  (doseq [failure [:costs :preferences :occasions :mission]]
    (with-click {}
      (fn [{:keys [options]}]
        (let [costs ledger/write-costs!
              prefs ledger/write-preferences!
              occasion occasions/write-occasion!
              mission store/write!
              refused {:status :refused :refusal :stale}
              result (with-redefs [ledger/write-costs!
                                   (fn [root old value]
                                     (if (and (= :costs failure) old) refused (costs root old value)))
                                   ledger/write-preferences!
                                   (fn [root old value]
                                     (if (and (= :preferences failure) old) refused (prefs root old value)))
                                   occasions/write-occasion!
                                   (fn [root id old value]
                                     (if (and (= :occasions failure) (some? (get-in value [:through :move])))
                                       refused (occasion root id old value)))
                                   store/write! (fn [dir old value]
                                                  (if (= :mission failure) refused (mission dir old value)))]
                       (entry/click! options))
              file (offers-path result 1)]
          (is (= :refused (:kind result)))
          (if (= :mission failure)
            (do (is (= :stale (:refusal result)))
                (is (not (.exists file))))
            (do (is (= failure (:refusal result)))
                (is (= :written (:status (move-file result 1 "write.edn"))))
                (is (= [["press" "press-v1"] ["other" "other-v1"]]
                       (:offered (ending/read-offers file)))))))))))

(deftest an-offers-reader-refusal-leaves-the-click-ending
  (with-click {}
    (fn [{:keys [options]}]
      (let [refusal {:status :refused :reason :prepared-refusal :place 0}
            result (with-redefs [offers/from-move (constantly refusal)] (entry/click! options))]
        (is (= :length-reached (:kind result)))
        (is (and (.isFile (io/file (:directory result) "run-check.edn"))
                 (:valid? (read-edn result "run-check.edn"))))
        (is (= refusal (move-file result 1 "offers.edn")))
        (says? result "The pattern offers record could not be read: :prepared-refusal."
               "Pattern press was judged to fit.")))))

(deftest only-fit-moves-write-offers
  (with-run :passing-witness
    (fn [{:keys [options]}]
      (let [result (entry/click! (assoc options :length 3))]
        (is (= [[:fit-row "initial"] :type-hole :attempt-fill]
               (mapv (fn [n]
                       (let [action (:action (move-file result n "record.edn"))]
                         (if (= 1 n) action (first action))))
                     [1 2 3])))
        (is (= [true false false] (mapv #(.isFile (offers-path result %)) [1 2 3])))))))

(deftest whole-fit-answer-does-not-judge-an-offer
  (with-click :no-fit
    (fn [{:keys [options]}]
      (let [result (entry/click! options)
            record (ending/read-offers (offers-path result 1))
            page (ending-page result)]
        (is (= [] (:judged record)))
        (is (= (:offered record) (:not-judged record)))
        (is (= {:fitter "writer" :tension "Nothing fits."} (:answer record)))
        (is (= 1 (count (re-seq #"The fitter found no pattern that fits\." page))))
        (is (str/includes? page "This answers the whole request."))
        (is (str/includes? page "2 offered patterns were not judged. That says nothing against any of them."))
        (is (not (re-find #"offered patterns (were judged not to fit|were a no|failed|missed)\." page)))))))

(deftest observing-offers-keeps-the-saved-machine-files-byte-for-byte
  (with-click {}
    (fn [{:keys [options]}]
      (let [root (:root options)
            path (io/file root "clicks" "2027-01-02T10:30:00Z")
            fixed-directory (fn [_] (.mkdirs path) (.toPath path))
            outputs ["saved/a.edn" "costs.edn" "preferences.edn" "occasions/a.edn"
                     "clicks/2027-01-02T10:30:00Z/moves/1/next.edn"]
            read-bytes (fn [] (mapv #(vec (Files/readAllBytes (.toPath (io/file root %)))) outputs))]
        (with-redefs [entry/new-directory fixed-directory]
          (let [first (entry/click! options)
                bytes (read-bytes)]
            (is (= :length-reached (:kind first)))
            (is (.isFile (offers-path first 1)))
            (doseq [piece ["clicks" "saved" "occasions" "costs.edn" "preferences.edn"]
                    file (reverse (file-seq (io/file root piece)))]
              (io/delete-file file))
            (let [second (with-redefs [entry/write-offers! (constantly nil)] (entry/click! options))]
              (is (= (:kind first) (:kind second)))
              (is (= bytes (read-bytes)))
              (is (not (.exists (offers-path second 1)))))))))))
