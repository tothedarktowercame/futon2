(ns futon2.aif.wm.click-entry-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.click-entry :as entry]
            [futon2.aif.wm.click-steps :as steps]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.lifecycle-first-fit-test :as example]
            [futon2.aif.wm.mission-run-record :as run]
            [futon2.aif.wm.pattern-catalogue :as catalogue]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.saved-store-test :as disk]
            [futon2.aif.wm.seat-jobs :as jobs]
            [futon2.aif.wm.seat-jobs-test :as server]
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

(defn- with-click [judge-response test-fn]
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
           handler (#'server/agency fit judge)
           reads (atom [])
           library (atom [])]
       (#'server/with-agency
        handler
        (fn [base calls]
          (let [options {:root (str root) :paths {:field :fixture} :fitter "writer" :judge "reader"
                         :base base :deadline-ms 2000 :pause-ms 5 :library-root "test-library"}
                data {:inputs raw :titles {"x" "Working press"}}]
            (with-redefs [whole/read-input! (fn [paths saved]
                                              (swap! reads conj [paths saved])
                                              (whole/click-input data saved))
                          catalogue/read-library (fn [path]
                                                   (swap! library conj path)
                                                   @#'replies/catalogue)]
              (test-fn {:options options :calls calls :reads reads :library library
                        :input (whole/click-input data {}) :source source})))))))))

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

(defn- click-files [ending]
  (filenames (:directory ending)))

(deftest accepted-and-resumed-from-disk
  (with-click {}
    (fn [{:keys [options calls reads library input]}]
      (let [other (assoc-in fixture/fresh [:mission :entry :id] "e")
            _ (seed! options "e" other)
            file (io/file (saved-dir options) "e.edn")
            bytes (vec (Files/readAllBytes (.toPath file)))
            ending (entry/click! options)
            answer (read-edn ending "seats.edn")
            expected (whole/click (assoc input :saved {"e" other}) (:verdict answer))
            record (read-edn ending "record.edn")
            after (saved options)]
        (is (= :accepted (:kind ending)))
        (is (= ending (read-edn ending "ending.edn")))
        (is (= {:fit "job-writer" :judge "job-reader"} (:jobs ending)))
        (is (= "a.edn" (:saved ending)))
        (is (= (:record expected) record))
        (is (= (:store expected) after))
        (is (= {:valid? true :failures #{}} (read-edn ending "check.edn")))
        (is (= {:status :written :file "a.edn"} (read-edn ending "write.edn")))
        (is (= :typed (get-in after ["a" :mission :rows 0 :hole :typing :kind])))
        (is (= :adequate (get-in after ["a" :trail 0 1 :observation :verdict])))
        (is (= :no-usage (get-in answer [:record :fit :cost :unknown])))
        (is (= :no-usage (get-in answer [:record :judge :cost :unknown])))
        (is (= 0 (get-in answer [:record :step-cost :instrument])))
        (is (= ["test-library"] @library))
        (is (str/includes? (get-in (first (posts calls)) [2 :prompt]) "Pattern library: test-library"))
        (is (= bytes (vec (Files/readAllBytes (.toPath file)))))
        (is (= ["writer" "reader"] (mapv #(get-in % [2 :agent-id]) (posts calls))))
        (let [prior @calls
              files (into {} (for [f (.listFiles (saved-dir options))]
                               [(.getName f) (vec (Files/readAllBytes (.toPath f)))]))
              next (entry/click! options)]
          (is (= [:not-built :fill-cost-level [:attempt-fill "initial"]]
                 ((juxt :kind :reason :action) next)))
          (is (not= (:directory ending) (:directory next)))
          (is (= #{"decision.edn" "layer-1.txt" "ending.edn"} (click-files next)))
          (is (= prior @calls))
          (is (= [[(:paths options) {"e" other}] [(:paths options) after]] @reads))
          (is (= files (into {} (for [f (.listFiles (saved-dir options))]
                                  [(.getName f) (vec (Files/readAllBytes (.toPath f)))])))))))))

(deftest rejected-fit-is-named-next-time
  (with-click {:verdict :does-not :joint {:tension true :ground false :result false}}
    (fn [{:keys [options calls]}]
      (let [ending (entry/click! options)
            state (get (saved options) "a")
            record (read-edn ending "record.edn")]
        (is (= :rejected (:kind ending)))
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
            verdict (get-in (read-edn ending "record.edn") [:verdict])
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
        (is (= :inadequate (:kind ending)))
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
            check whole/check
            before-check (atom nil)
            before-post (atom nil)
            ask jobs/typing!]
        (with-redefs [jobs/typing! (fn [& args]
                                    (reset! before-post (filenames (first (.listFiles (io/file (:root options) "clicks")))))
                                    (apply ask args))
                      whole/decide (fn [input] (swap! decisions inc) (decide input))
                      run/run (fn [raw] (swap! runs inc) (select raw))
                      whole/check (fn [& args]
                                    (reset! before-check [@decisions @runs])
                                    (apply check args))]
          (let [ending (entry/click! options)
                decision (read-edn ending "decision.edn")]
            (is (= [1 1] @before-check))
            (is (= #{"decision.edn" "layer-1.txt"} @before-post))
            (is (= 1 (count @reads)))
            (is (= (steps/page (steps/steps (:run decision)))
                   (slurp (io/file (:directory ending) "layer-1.txt"))))
            (is (= (:action decision) (get-in (read-edn ending "record.edn") [:action])))))))))

(deftest failed-check-never-saves
  (with-click {}
    (fn [{:keys [options]}]
      (with-redefs [whole/check (constantly {:valid? false :failures #{:record}})]
        (let [ending (entry/click! options)]
          (is (= :invalid-check (:refusal ending)))
          (is (= {:valid? false :failures #{:record}} (read-edn ending "check.edn")))
          (is (= :work (:kind (read-edn ending "record.edn"))))
          (is (not (.exists (saved-dir options))))
          (is (not (contains? (click-files ending) "write.edn"))))))))

(deftest record-and-check-are-on-disk-before-writing
  (with-click {}
    (fn [{:keys [options]}]
      (let [seen (atom [])]
        (with-redefs [store/write! (fn [_ _ result]
                                    (let [dir (first (.listFiles (io/file (:root options) "clicks")))]
                                      (swap! seen conj (filenames dir)))
                                    {:status :refused :file "a.edn" :refusal :stale
                                     :unsaved (get-in result [:record :after])})]
          (let [ending (entry/click! options)]
            (is (= [#{"decision.edn" "layer-1.txt" "seats.edn" "record.edn" "check.edn"}] @seen))
            (is (= :stale (:refusal ending)))
            (is (= (:after (read-edn ending "record.edn")) (:unsaved (read-edn ending "write.edn"))))
            (is (not (.exists (saved-dir options))))))))))

(deftest missing-arguments-and-same-seat-precede-all-io
  (with-click {}
    (fn [{:keys [options calls reads library]}]
      (let [read-store (atom 0)]
        (with-redefs [store/read-store (fn [_] (swap! read-store inc))]
          (doseq [key [:root :paths :fitter :judge]]
            (is (= {:kind :refused :refusal :missing-argument :key key}
                   (entry/click! (dissoc options key)))))
          (is (= :same-seat (:refusal (entry/click! (assoc options :judge "writer")))))
          (is (= 0 @read-store))
          (is (empty? @reads))
          (is (empty? @library))
          (is (empty? @calls))
          (is (not (.exists (io/file (:root options) "clicks")))))))))

(deftest judge-timeout-keeps-the-question-and-first-answer
  (with-click :running
    (fn [{:keys [options calls]}]
      (let [ending (entry/click! (assoc options :deadline-ms 400))
            seats (read-edn ending "seats.edn")]
        (is (= :deadline (:refusal ending)))
        (is (= {:fit "job-writer" :judge "job-reader"} (:jobs ending)))
        (is (= 2 (count (posts calls))))
        (is (= #{"decision.edn" "layer-1.txt" "seats.edn" "ending.edn"} (click-files ending)))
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
          (is (= #{"decision.edn" "layer-1.txt" "ending.edn"} (click-files ending)))))
      (.mkdirs (saved-dir options))
      (spit (io/file (saved-dir options) "a.edn") "{")
      (let [ending (entry/click! options)]
        (is (= :saved-store (:refusal ending)))
        (is (= [{:file "a.edn" :refusal :edn}] (:failures ending)))
        (is (= #{"ending.edn"} (click-files ending)))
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
            (is (= #{"decision.edn" "layer-1.txt" "ending.edn"} (click-files ending))))))
      (is (empty? @library))
      (is (empty? @calls))
      (is (not (.exists (saved-dir options)))))))

(deftest seat-endings-retain-every-exchange
  (doseq [[response kind refusal count-posts] [[:bad-fit :refused :no-block 1]
                                               [:bad-judge :refused :no-block 2]]]
    (with-click response
      (fn [{:keys [options calls]}]
        (let [ending (entry/click! options)
              answer (read-edn ending "seats.edn")]
          (is (= [kind refusal] ((juxt :kind :refusal) ending)))
          (is (= count-posts (count (posts calls)) (count (:jobs ending))))
          (is (= "job-writer" (get-in answer [:record :fit :job-id])))
          (is (= (= count-posts 2) (contains? (:record answer) :judge)))
          (is (= #{"decision.edn" "layer-1.txt" "seats.edn" "ending.edn"} (click-files ending)))
          (is (not (.exists (saved-dir options)))))))))

(deftest none-fits-is-one-rejected-entry-and-the-next-click-asks-again
  ;; LifecycleClick.apply with the verdict nothing. The row stays untyped.
  (with-click :no-fit
    (fn [{:keys [options calls]}]
      (let [ending (entry/click! options)
            state (get (saved options) "a")]
        (is (= [:none-fits "Nothing fits." "a.edn"] ((juxt :kind :none-fits :saved) ending)))
        (is (= [[:rejected [:type-hole "initial"] :nothing]] (:trail state)))
        (is (= :untyped (get-in state [:mission :rows 0 :hole :typing :kind])))
        (is (= :none-fits (:kind (entry/click! options))))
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
            (is (= :accepted (:kind ending)))
            (is (= {:valid? true :failures #{}} (read-edn ending "check.edn")))))))))

(deftest an-error-also-leaves-an-ending
  (with-click {}
    (fn [{:keys [options]}]
      (with-redefs [whole/decide (fn [_] (throw (StackOverflowError.)))]
        (is (thrown? StackOverflowError (entry/click! options)))
        (is (= [:exception :decide "java.lang.StackOverflowError"]
               ((juxt :kind :step :class)
                (read-edn {:directory (first (.listFiles (io/file (:root options) "clicks")))} "ending.edn"))))))))
