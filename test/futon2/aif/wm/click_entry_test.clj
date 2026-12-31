(ns futon2.aif.wm.click-entry-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.click-entry :as entry]
            [futon2.aif.wm.click-steps :as steps]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-first-fit-test :as example]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.pattern-catalogue :as catalogue]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.saved-store-test :as disk]
            [futon2.aif.wm.seat-jobs :as jobs]
            [futon2.aif.wm.seat-jobs-test :as server]
            [futon2.aif.wm.seat-requests :as seats]
            [futon2.aif.wm.seat-requests-test :as replies]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as fixture])
  (:import [java.nio.file Files]))

;; Only the field and the catalogue are fixtures. The existing loopback
;; server stands in for both seats. The click reads and writes real files.
(defn- read-edn [ending file]
  (edn/read-string (slurp (io/file (:directory ending) file))))

(defn- filenames [dir]
  (set (.list (io/file dir))))

(defn- reply [agent report]
  (#'replies/job agent report))

(defn- work-handler [typing hash {:keys [artifact value]}]
  (let [worker (case value
                 :timeout (assoc (reply "worker" {}) :state "running")
                 :not-done (reply "worker" {:text-sha256 hash :not-done "No source."})
                 (reply "worker" {:text-sha256 hash :artifact artifact :what "Work recorded."}))
        judge (reply "judge" {:text-sha256 hash :value (if (= value :unmetered) :passing-witness value)
                              :evidence :external-judgment :receipt "note.md"})
        measured? (#{:passing-witness :recorded-mismatch} value)
        work (if measured? (#'server/answered worker @#'server/codex20) worker)
        review (if measured? (#'server/answered judge @#'server/codex60) judge)
        fill (#'server/with-window (#'server/work-agency work review) (#'server/measure-window work review))]
    (fn [[_ path :as call]]
      (if (or (str/ends-with? path "/job-worker") (str/ends-with? path "/job-judge")
              (str/ends-with? path "/invoke/jobs"))
        (fill call)
        (typing call)))))

(defn- with-click [judge-response test-fn]
  (let [fill (:fill judge-response)
        judge-response (if fill {} judge-response)]
  (#'disk/with-directory
   (fn [root]
     (let [source (io/file (str root) "a.txt")
           _ (spit source example/text)
           hash (host/sha256 (.getBytes ^String example/text "UTF-8"))
           pin {:path (str source) :sha256 hash}
           raw (-> fixture/raw
                   (assoc-in [:pub :sources 0 1] pin)
                   (assoc-in [:roster 1 :pin] pin))
           fit (case judge-response
                 :no-fit (reply "writer" {:text-sha256 hash :none-fits "Nothing fits."})
                 :bad-fit (assoc (reply "writer" {}) :result "No block")
                 (reply "writer" (assoc @#'replies/fit-report :text-sha256 hash)))
           judge (case judge-response
                   (:bad-fit :no-fit) nil
                   :running (assoc (reply "reader" {}) :state "running")
                   :bad-judge (assoc (reply "reader" {}) :result "No block")
                   (reply "reader" (merge @#'replies/judge-report {:text-sha256 hash} judge-response)))
           typing (#'server/agency fit judge)
           handler (if fill (work-handler typing hash fill) typing)
           reads (atom [])
           library (atom [])]
       (#'server/with-agency
        handler
        (fn [base calls]
          (let [options {:root (str root) :paths {:field :fixture} :fitter "writer" :judge "reader"
                         :worker "worker" :work-judge "judge" :worker-deadline-ms 400
                         :base base :deadline-ms 2000 :pause-ms 5 :library-root "test-library"
                         :length 1}
                data {:inputs raw :titles {"x" "Working press"}}]
            (with-redefs [whole/read-input! (fn [paths saved]
                                              (swap! reads conj [paths saved])
                                              (whole/click-input data saved))
                          catalogue/read-library (fn [path]
                                                   (swap! library conj path)
                                                   @#'replies/catalogue)]
              (test-fn {:options options :calls calls :reads reads :library library
                        :input (whole/click-input data {}) :source source}))))))))))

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
    (spit (io/file dir (str id ".edn")) (store/encode id state))))

(defn- posts [calls]
  (filter #(= "POST" (first %)) @calls))

(defn- move-file [ending n file]
  (read-edn ending (str "moves/" n "/" file)))

(defn- click-files [ending]
  (filenames (io/file (:directory ending) "moves" "1")))

(deftest accepted-and-resumed-from-disk
  ;; LifecycleClick.run_two and clickKeeps. The two saved beliefs are distinct.
  (with-run :passing-witness
    (fn [{:keys [options calls reads library input]}]
      (let [other (assoc-in fixture/fresh [:mission :entry :id] "e")
            _ (seed! options "e" other)
            file (io/file (saved-dir options) "e.edn")
            bytes (vec (Files/readAllBytes (.toPath file)))
            runs (atom 0)
            select run/run
            ending (with-redefs [run/run (fn [raw] (swap! runs inc) (select raw))]
                     (entry/click! (dissoc options :length)))
            first-move (move-file ending 1 "record.edn")
            second-move (move-file ending 2 "record.edn")
            first-click (whole/click (assoc input :saved {"e" other}) (:verdict first-move))
            separate (lifecycle/click (get-in first-click [:store "a"]) (:verdict second-move))
            after (saved options)]
        ;; One choice, and one replay of it by layer 1's own check.
        (is (= 2 @runs))
        (is (:valid? (read-edn ending "layer-1-check.edn")))
        (is (= [[(:paths options) {"e" other}]] @reads))
        (is (= :delivered (:kind ending)))
        (is (= ending (read-edn ending "ending.edn")))
        (is (= 2 (:moves ending)))
        (is (= [{:fit "job-writer" :judge "job-reader"} {:work "job-worker" :judge "job-judge"}]
               (:jobs ending)))
        (is (= "a.edn" (:saved ending)))
        (is (= [[:type-hole "initial"] [:attempt-fill "initial"]]
               (mapv :action [first-move second-move])))
        (is (= (get-in first-click [:record :after]) (:after first-move) (:before second-move)))
        (is (= (:saved separate) (:after second-move) (get after "a")))
        (is (= {"a" (:saved separate) "e" other} after))
        (is (= {:typing 9/10 :fill 1/2} (get-in first-move [:beliefs :after])))
        (is (= {:typing 9/10 :fill 9/10} (get-in second-move [:beliefs :after])))
        (is (= 1/2 (:prior (move-file ending 1 "next.edn")) (get-in second-move [:beliefs :used])))
        (is (= :done (:action (move-file ending 2 "next.edn"))))
        (is (= :filled (get-in after ["a" :mission :rows 0 :hole :typing :kind])))
        (is (= :low (get-in second-move [:verdict 2 :cost])))
        (is (= 31985 (get-in (move-file ending 2 "seats.edn") [:record :step-cost :tokens])))
        (is (= entry/provisional (read-edn ending "provisional.edn")))
        (doseq [n [1 2]]
          (is (= {:valid? true :failures #{}} (move-file ending n "check.edn")))
          (is (= {:status :written :file "a.edn"} (move-file ending n "write.edn"))))
        (is (= ["test-library"] @library))
        (is (str/includes? (get-in (first (posts calls)) [2 :prompt]) "Pattern library: test-library"))
        (is (= bytes (vec (Files/readAllBytes (.toPath file)))))
        (is (= ["writer" "reader" "worker" "judge"] (mapv #(get-in % [2 :agent-id]) (posts calls))))))))

(deftest rejected-fit-is-named-next-time
  (with-click {:verdict :does-not :joint {:tension true :ground false :result false}}
    (fn [{:keys [options calls]}]
      (let [ending (entry/click! options)
            state (get (saved options) "a")
            record (move-file ending 1 "record.edn")]
        (is (= :planned-length (:kind ending)))
        (is (= (:after record) state))
        (is (= [[:rejected [:type-hole "initial"] (:verdict record)]] (:trail state)))
        (is (= :untyped (get-in state [:mission :rows 0 :hole :typing :kind])))
        (entry/click! options)
        (is (= 4 (count (posts calls))))
        (is (str/includes? (get-in (nth (posts calls) 2) [2 :prompt])
                           "Already refused for this question: press\n"))))))

(deftest only-judgments-of-this-question-are-named
  (with-click {:adequacy :inadequate}
    (fn [{:keys [options calls]}]
      (let [ending (entry/click! options)
            state (get (saved options) "a")
            verdict (get-in (move-file ending 1 "record.edn") [:verdict])
            rejected (fn [id changes]
                       [:rejected [:type-hole "initial"]
                        (-> verdict (assoc-in [1 :fit :pattern] [id "v1"])
                            (assoc-in [1 :fit :verdict] :does-not)
                            (update-in [1 :fit] merge changes))])
            trail (into (:trail state)
                        [(rejected "self" {:judge "writer"})
                         (rejected "bad-span" {:cite {0 {:start-byte 0 :end-byte 0}
                                                       1 {:start-byte 12 :end-byte 23}}})
                         (rejected "old" {:reading (assoc (get-in verdict [1 :fit :reading])
                                                         :content-sha256 "old")})
                         (rejected "other-hole" {:row-id "other"})
                         (rejected "declined" {})])]
        (is (= :planned-length (:kind ending)))
        (seed! options "a" (assoc state :trail trail))
        (entry/click! options)
        (is (str/includes? (get-in (nth (posts calls) 2) [2 :prompt])
                           "Already refused for this question: declined, press\n"))))))

(deftest decision-and-page-precede-the-first-post
  (with-click {}
    (fn [{:keys [options reads]}]
      (let [decisions (atom 0)
            runs (atom 0)
            decide whole/decide
            select run/run
            check lifecycle/check
            before-check (atom nil)
            before-post (atom nil)
            ask jobs/typing!]
        (with-redefs [jobs/typing! (fn [& args]
                                    (reset! before-post (filenames (first (.listFiles (io/file (:root options) "clicks")))))
                                    (apply ask args))
                      whole/decide (fn [input] (swap! decisions inc) (decide input))
                      run/run (fn [raw] (swap! runs inc) (select raw))
                      lifecycle/check (fn [& args]
                                    (reset! before-check [@decisions @runs])
                                    (apply check args))]
          (let [ending (entry/click! options)
                decision (read-edn ending "decision.edn")]
            (is (= [1 2] @before-check))
            (is (= #{"decision.edn" "layer-1.txt" "layer-1-check.edn" "provisional.edn" "moves"} @before-post))
            (is (= 1 (count @reads)))
            (is (= (steps/page (steps/steps (:run decision)))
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
            (is (not (.exists (saved-dir options))))))))))

(deftest failed-check-never-saves
  (with-click {}
    (fn [{:keys [options]}]
      (with-redefs [lifecycle/check (constantly {:valid? false :failures #{:record}})]
        (let [ending (entry/click! options)]
          (is (= :invalid-check (:refusal ending)))
          (is (= {:valid? false :failures #{:record}} (move-file ending 1 "check.edn")))
          (is (= :work (:kind (move-file ending 1 "record.edn"))))
          (is (not (.exists (saved-dir options))))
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
            (is (= [#{"decision.edn" "seats.edn" "record.edn" "check.edn"}] @seen))
            (is (= :stale (:refusal ending)))
            (is (= (:after (move-file ending 1 "record.edn")) (:unsaved (move-file ending 1 "write.edn"))))
            (is (not (.exists (saved-dir options))))))))))

(deftest missing-arguments-and-same-seat-precede-all-io
  (with-click {}
    (fn [{:keys [options calls reads library]}]
      (let [read-store (atom 0)]
        (with-redefs [store/read-store (fn [_] (swap! read-store inc))]
          (doseq [key [:root :paths :fitter :judge :worker :work-judge]]
            (is (= {:kind :refused :refusal :missing-argument :key key}
                   (entry/click! (dissoc options key)))))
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
        (is (= [{:fit "job-writer" :judge "job-reader"}] (:jobs ending)))
        (is (= 2 (count (posts calls))))
        (is (= #{"decision.edn" "seats.edn"} (click-files ending)))
        (is (str/includes? (get-in seats [:record :fit :reply]) "Schedule the jobs"))
        (is (= :no-usage (get-in seats [:record :fit :cost :unknown])))
        (is (= ending (read-edn ending "ending.edn")))
        (is (not (.exists (saved-dir options))))))))

(deftest no-seats-for-damaged-store-or-unreadable-catalogue
  (with-click {}
    (fn [{:keys [options calls reads library]}]
      (with-redefs [catalogue/read-library (constantly {:refusal :library-unread})]
        (let [ending (entry/click! options)]
          (is (= :library-unread (:refusal ending)))
          (is (= #{"decision.edn" "seats.edn"} (click-files ending)))))
      (.mkdirs (saved-dir options))
      (spit (io/file (saved-dir options) "a.edn") "{")
      (let [ending (entry/click! options)]
        (is (= :saved-store (:refusal ending)))
        (is (= [{:file "a.edn" :refusal :edn}] (:failures ending)))
        (is (= #{"ending.edn" "ending.txt"} (filenames (:directory ending))))
        (is (= 1 (count @reads)))
        (is (empty? @library))
        (is (empty? @calls))))))

(deftest changed-bytes-are-refused-before-the-catalogue
  (with-click {}
    (fn [{:keys [options calls source library]}]
      (let [decide whole/decide]
        (with-redefs [whole/decide (fn [input]
                                    (let [decision (decide input)]
                                      (spit source "changed after selection")
                                      decision))]
          (is (= :text-hash (:refusal (entry/click! options))))
          (is (empty? @library))
          (is (empty? @calls)))))))

(deftest exceptions-name-the-step-and-escape
  (with-click {}
    (fn [{:keys [options calls]}]
      (let [failure (ex-info "read failed" {})]
        (with-redefs [catalogue/read-library (fn [_] (throw failure))]
          (is (identical? failure (try (entry/click! options) (catch Exception e e))))
          (let [dir (first (.listFiles (io/file (:root options) "clicks")))]
            (is (= {:kind :exception :step :catalogue :directory (str dir)
                    :class "clojure.lang.ExceptionInfo" :message "read failed"}
                   (read-edn {:directory dir} "ending.edn")))
            (is (empty? @calls))))))))

(deftest no-work-and-unnamed-endings
  (with-click {}
    (fn [{:keys [options calls library]}]
      (doseq [[input kind reason]
              [[(assoc fixture/input :raw fixture/only-b) :not-built :name-benefit]
               [(assoc fixture/input :raw (assoc fixture/raw :stated (constantly true)
                                                 :roster [fixture/e fixture/a fixture/empty-b]))
                :no-mission nil]
               [(assoc fixture/input :text (constantly (assoc fixture/reading :content-sha256 "old")))
                :error [:stale-reading "a"]]
               [{:raw {:refusal [:field :links-unread]} :saved {}} :outside-lean
                [:layer-1 :reader [:field :links-unread]]]]]
        (with-redefs [whole/read-input! (constantly input)]
          (let [ending (entry/click! options)]
            (is (= kind (:kind ending)))
            (is (= reason (or (:why ending) (:reason ending))))
            (is (= #{"decision.edn" "layer-1.txt" "provisional.edn" "ending.edn" "ending.txt"}
                   (filenames (:directory ending)))))))
      (is (empty? @library))
      (is (empty? @calls))
      (is (not (.exists (saved-dir options)))))))

(deftest seat-endings-retain-every-exchange
  (doseq [[response kind refusal count-posts] [[:bad-fit :no-verdict :no-block 1]
                                               [:bad-judge :no-verdict :no-block 2]]]
    (with-click response
      (fn [{:keys [options calls]}]
        (let [ending (entry/click! options)
              answer (move-file ending 1 "seats.edn")]
          (is (= [kind refusal] ((juxt :kind :refusal) ending)))
          (is (= count-posts (count (posts calls)) (count (first (:jobs ending)))))
          (is (= "job-writer" (get-in answer [:record :fit :job-id])))
          (is (= (= count-posts 2) (contains? (:record answer) :judge)))
          (is (= #{"decision.edn" "seats.edn"} (click-files ending)))
          (is (not (.exists (saved-dir options)))))))))

(deftest none-fits-is-one-rejected-entry-and-the-next-click-asks-again
  ;; LifecycleClick.apply with the verdict nothing. The row stays untyped.
  (with-click :no-fit
    (fn [{:keys [options calls]}]
      (let [ending (entry/click! options)
            state (get (saved options) "a")]
        (is (= [:planned-length "Nothing fits." "a.edn"] [(:kind ending) (:none-fits (move-file ending 1 "seats.edn")) (:saved ending)]))
        (is (= [[:rejected [:type-hole "initial"] :nothing]] (:trail state)))
        (is (= :untyped (get-in state [:mission :rows 0 :hole :typing :kind])))
        (is (= :planned-length (:kind (entry/click! options))))
        (is (= ["writer" "writer"] (mapv #(get-in % [2 :agent-id]) (posts calls))))
        (is (= 2 (count (:trail (get (saved options) "a")))))))))

(deftest an-edit-while-the-seats-work-does-not-fail-the-check
  (with-click {}
    (fn [{:keys [options input source]}]
      (let [ask jobs/typing!
            data (:raw input)]
        (with-redefs [whole/read-input! (fn [_ saved]
                                          (whole/click-input {:inputs data :titles (:titles input)} saved))
                      jobs/typing! (fn [& args]
                                     (let [answer (apply ask args)]
                                       (spit source "edited while the seats worked")
                                       answer))]
          (let [ending (entry/click! options)]
            (is (= :planned-length (:kind ending)))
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
    (let [answer {:statement "Statement" :observation {:value :passing-witness}
                  :record {:step-cost {:tokens tokens}}}]
      (is (= [:fill "Statement" {:value :passing-witness :cost level}]
             (seats/fill-verdict answer 60000 130000)))))
  (is (nil? (seats/fill-verdict {:record {:step-cost {:unknown #{:author}}}} 60000 130000))))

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
    (is (= [:planned-length length (str "ended at planned length " length)]
           ((juxt :kind :moves :reason) ending)))
    (is (= length (get-in (read-edn ending "provisional.edn") [:length :value])))
    (is (= length (count (:trail (get (saved options) "a")))))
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

(deftest failed-fill-stops-with-moves-left
  ;; WholeClick.Example.failedRun and bounded. At the limit the ending
  ;; is planned-length even though the next choice is already stop.
  (doseq [length [2 3 5]]
    (with-run :recorded-mismatch
      (fn [{:keys [options calls]}]
        (let [ending (entry/click! (assoc options :length length))
              mission (get (saved options) "a")]
          (is (= [(if (= length 2) :planned-length :stop) 2 :stop]
                 ((juxt :kind :moves :action) ending)))
          (is (= [[[:type-hole "initial"] {:typing 9/10 :fill 1/2} [:attempt-fill "initial"]]
                  [[:attempt-fill "initial"] {:typing 9/10 :fill 1/10} :stop]]
                 (mapv (fn [[action _ after next]] [action after next]) (trace ending))))
          (is (= 4 (count (posts calls))))
          (is (= 2 (count (:trail mission))))
          (is (= 1/10 (get-in mission [:mission :rows 0 :belief])))
          (is (= :typed (get-in mission [:mission :rows 0 :hole :typing :kind])))
          (is (= mission (:after (move-file ending 2 "record.edn"))))
          (is (= #{"1" "2"} (filenames (io/file (:directory ending) "moves")))))))))

(deftest not-done-and-negative-fit-repeat
  (doseq [length [2 3 5]]
    (with-run :not-done
      (fn [{:keys [options calls]}]
        (let [moves (length-check options calls length)]
          (is (= (inc length) (count (posts calls))))
          (is (every? #(= [:attempt-fill "initial"] (nth % 3)) moves))
          (is (every? #(= {:typing 9/10 :fill 1/2} (nth % 2)) moves))
          (is (= (repeat (dec length) [:rejected [:attempt-fill "initial"] :nothing])
                 (rest (get-in (saved options) ["a" :trail])))))))
    (with-click {:verdict :does-not :joint {:tension true :ground false :result false}}
      (fn [{:keys [options calls]}]
        (let [moves (length-check options calls length)]
          (is (= (* 2 length) (count (posts calls))))
          (is (every? #(= [:type-hole "initial"] (nth % 3)) moves))
          (is (every? #(= {:typing 1/2 :fill 1/2} (nth % 2)) moves))
          (is (= (repeat length :rejected) (map first (get-in (saved options) ["a" :trail]))))
          (doseq [post (rest (take-nth 2 (posts calls)))]
            (is (str/includes? (get-in post [2 :prompt]) "Already refused for this question: press\n"))))))))

(deftest worker-timeout-keeps-the-typing
  (with-run :timeout
    (fn [{:keys [options calls]}]
      (let [ending (entry/click! (dissoc options :length))]
        (is (= [:no-verdict :deadline true] ((juxt :kind :refusal :outside-lean) ending)))
        (is (= ["writer" "reader" "worker"] (mapv #(get-in % [2 :agent-id]) (posts calls))))
        (is (= "job-worker" (get-in (move-file ending 2 "seats.edn") [:record :work :job-id])))
        (is (= (get-in (move-file ending 1 "record.edn") [:after]) (get (saved options) "a")))
        (is (not (.exists (io/file (:directory ending) "moves/2/record.edn"))))))))

(deftest unknown-cost-preserves-the-commit-without-a-verdict
  (with-run :unmetered
    (fn [{:keys [options commit]}]
      (let [ending (entry/click! (dissoc options :length))]
        (is (= :unknown-cost (:kind ending)))
        (is (= {:author :no-usage :judge :no-usage} (:unknown ending)))
        (is (= commit (:commit ending)))
        (is (= ["main" "review/first"] (:branches ending)))
        (is (= :typed (get-in (saved options) ["a" :mission :rows 0 :hole :typing :kind])))
        (is (= 1 (count (get-in (saved options) ["a" :trail]))))
        (is (not (.exists (io/file (:directory ending) "moves/2/record.edn"))))))))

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
          (is (= ["writer" "reader" "worker" "judge"] (mapv #(get-in % [2 :agent-id]) (posts calls)))))))))

(deftest changed-text-stops-the-second-fit
  (with-click :no-fit
    (fn [{:keys [options calls source reads]}]
      (let [ask jobs/typing!]
        (with-redefs [jobs/typing! (fn [& args]
                                    (let [answer (apply ask args)]
                                      (spit source "Changed.")
                                      answer))]
          (let [ending (entry/click! (dissoc options :length))]
            (is (= :text-hash (:refusal ending)))
            (is (= 1 (count (posts calls)) (count @reads)))
            (is (= [[:rejected [:type-hole "initial"] :nothing]] (get-in (saved options) ["a" :trail])))))))))

(deftest a-stop-is-the-return-to-the-operator
  (with-click {}
    (fn [{:keys [options calls]}]
      (let [choose lifecycle/choose]
        (with-redefs [lifecycle/choose (fn [state]
                                        (if (seq (:trail state)) {:selected :stop} (choose state)))]
          (let [ending (entry/click! (dissoc options :length))]
            (is (= [:stop :stop :return-to-operator 1]
                   ((juxt :kind :action :channel :moves) ending)))
            (is (= 2 (count (posts calls)))))))))
  ;; WholeClick.bounded. With no move left the run ended at its length,
  ;; even when the next choice would be to stop.
  (with-click {}
    (fn [{:keys [options]}]
      (let [choose lifecycle/choose]
        (with-redefs [lifecycle/choose (fn [state]
                                        (if (seq (:trail state)) {:selected :stop} (choose state)))]
          (let [ending (entry/click! (assoc options :length 1))]
            (is (= [:planned-length 1 1] ((juxt :kind :length :moves) ending)))
            (is (= :stop (:action (move-file ending 1 "next.edn"))))))))))

(deftest limits-are-kept-and-used
  (with-run :passing-witness
    (fn [{:keys [options]}]
      (let [ending (entry/click! (assoc options :length 2 :low 1 :medium 31984))
            settings (read-edn ending "provisional.edn")]
        (is (= [2 1 31984] (mapv #(get-in settings [% :value]) [:length :low :medium])))
        (is (= :high (get-in (move-file ending 2 "record.edn") [:verdict 2 :cost])))
        (is (= :delivered (:kind ending)))))))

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
            (is (= [{} {"a" (:after (move-file ending 1 "record.edn"))}] @previous))))))))

(defn- ending-page [ending]
  (slurp (io/file (:directory ending) "ending.txt")))

(defn- says? [ending & parts]
  (let [page (ending-page ending)]
    (doseq [part parts] (is (str/includes? page part) page))))

(deftest a-click-without-a-move-says-so
  ;; Mathlib4 c4f17d0648. After WholeClick.Example.failedRun the next click
  ;; chooses the same mission, stops before any move and leaves the store.
  (with-run :recorded-mismatch
    (fn [{:keys [options calls]}]
      (let [first-ending (entry/click! (dissoc options :length))
            file (io/file (saved-dir options) "a.edn")
            bytes (vec (Files/readAllBytes (.toPath file)))
            asked (count (posts calls))]
        (is (= [:stop 2 "a"] ((juxt :kind :moves :mission) first-ending)))
        (dotimes [_ 2]
          (let [ending (entry/click! (dissoc options :length))]
            (is (= [:stop 0 "a"] ((juxt :kind :moves :mission) ending)))
            (is (= bytes (vec (Files/readAllBytes (.toPath file)))))
            (is (= asked (count (posts calls))))
            (says? ending "Mission chosen: a" "already saved 2 results for this mission"
                   "Chosen again, no move made, stopped." "Nothing was saved for this mission")))))))

(deftest the-ending-page-tells-each-result-apart
  (with-click {:adequacy :inadequate}
    (fn [{:keys [options]}]
      (says? (entry/click! options) "Pattern press was judged to fit. The statement was judged inadequate"
             "planned length of 1 move." "None of its holes changed.")))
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
               (str "Commit judged: " commit) "The mission is delivered")
        (is (not (str/includes? (ending-page ending) "None of its holes changed"))))))
  (with-run :recorded-mismatch
    (fn [{:keys [options]}]
      (says? (entry/click! (assoc options :length 2))
             "not to match the statement, so the hole is still unfilled." "now 1/10.")))
  (with-run :not-done
    (fn [{:keys [options]}]
      (says? (entry/click! (assoc options :length 2)) "the work was not done")))
  (with-run :unmetered
    (fn [{:keys [options commit]}]
      (says? (entry/click! (dissoc options :length)) "could not be measured" (str "commit " commit)
             "not one of the Lean's"))))

(deftest a-result-that-was-not-saved-is-not-called-saved
  (with-click {}
    (fn [{:keys [options]}]
      (with-redefs [store/write! (fn [& _] {:refusal :stale-previous})]
        (let [ending (entry/click! options)]
          (says? ending "This result is not recorded as saved." "The click refused to go on: :stale-previous"
                 "Nothing was saved for this mission")))
      (with-redefs [jobs/typing! (fn [& _] (throw (Error. "interrupted")))]
        (is (thrown? Error (entry/click! options))))
      (let [dir (last (sort (.listFiles (io/file (:root options) "clicks"))))]
        (says? {:directory dir} "Mission chosen: a" "failed at the step :typing")))))
