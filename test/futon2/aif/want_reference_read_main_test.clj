(ns futon2.aif.want-reference-read-main-test
  (:require [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.want-click-trial :as click-trial]
            [futon2.aif.want-history-f-main :as history-f-main]
            [futon2.aif.want-reader-rates :as rates]
            [futon2.aif.want-reference-read :as reference]
            [futon2.aif.want-reference-read-main :as sut]))

;; The committed test click (header of that file). Its mission is copied to a
;; real file in a temp dir and the record's path pointed at it, so the main
;; reads both with its own reader (slurp); only the seat and the clock are
;; injected.
(def fixture-record
  (edn/read-string (slurp "test/resources/wm/want-click-test/run-record.edn")))

(def mission-text (slurp "test/resources/wm/want-click-test/mission.md"))

(def row-id "M-test#48132f908621")

(def quote* "the want is served by running the test sentence")

(defn- temp-dir []
  (str (java.nio.file.Files/createTempDirectory
        "reference-main-" (make-array java.nio.file.attribute.FileAttribute 0))))

(defn- world
  "Temp dirs: a repo root with the mission and one evidence file, the run
   dir, the click-test dir and the out dir."
  []
  (let [root (temp-dir)
        mission (io/file root "futon-x" "holes" "missions" "M-test.md")
        evidence (io/file root "futon-x" "src" "serve.clj")]
    (io/make-parents mission) (spit mission mission-text)
    (io/make-parents evidence)
    (spit evidence (str "(defn serve [want] ;; " quote* "\n  (run want))\n"))
    {:root root :mission (str mission) :evidence (str evidence)
     :run-dir (str (io/file root "wm-runs")) :click-test-dir (str (io/file root "wm-click-tests"))
     :out-dir (str (io/file root "out"))}))

(defn- record-for
  "The fixture record as run RUN-ID, three nodes, mission path in W."
  [w run-id]
  (-> fixture-record
      (assoc :run/id run-id)
      (assoc-in [:outer/selection :selected-source :path] (:mission w))
      (assoc :participants {:roles {:author {:status :present :identity "wm-author"}}})
      (update-in [:want-selection :after-selection :entry :action :nodes]
                 (fn [nodes] (conj nodes (assoc (first nodes) :pattern "test/three"))))))

(defn- entry [w pattern in-effect predicted]
  (cond-> {:row-id row-id :pattern pattern :in-effect in-effect :predicted predicted
           :observation "looked"}
    (not-any? #{"unknown"} [in-effect predicted])
    (assoc :evidence [{:path (:evidence w) :quote quote*}])
    (some #{"unknown"} [in-effect predicted])
    (assoc :reason "nothing has run yet")))

(defn- reply [& entries] (json/generate-string {:tests (vec entries)}))

(defn- first-reply [w]
  (reply (entry w "test/one" "yes" "not-seen")
         (entry w "test/two" "yes" "not-seen")
         (entry w "test/three" "unknown" "unknown")))

(defn- ref-reply [w]
  (reply (entry w "test/one" "yes" "not-seen")
         (entry w "test/two" "yes" "seen")
         (entry w "test/three" "yes" "not-seen")))

(defn- click!
  "Write RUN-ID's run record into the run dir and run the real
   run-click-test! on it (first reader 猴-1); REPLY nil gives :no-reply."
  [w run-id reply-text]
  (let [record (record-for w run-id)
        f (io/file (:run-dir w) (str "tick-run-record-" run-id ".edn"))]
    (io/make-parents f) (spit f (pr-str record))
    (click-trial/run-click-test!
     record
     {:reader-seat "猴-1" :author-seat "wm-author"
      :ask-fn (fn [_ _] (if reply-text
                          {:status :ok :job-id "invoke-1796709885622-48387-9114f09d" :raw reply-text}
                          {:status :refused :reason :reader-not-dispatched}))
      :allowed-roots [(:root w)] :record-dir (:click-test-dir w)
      :write-edges-fn (fn [_ _] {:status :ok :edges 0 :posted? true})
      :now-fn (constantly "2026-12-09T10:00:00Z")})))

(defn- ask-fn
  "Counts calls; answers with REPLY-TEXT."
  [calls reply-text]
  (fn [seat prompt]
    (swap! calls conj {:seat seat :prompt prompt})
    {:status :ok :job-id (str "invoke-17968100000" (count @calls) "-1-aaaa") :raw reply-text}))

(defn- run-main! [w calls & {:keys [seat family first-family date reply-text]
                        :or {seat "codex-3" family "codex" first-family "kimi"
                             date "2026-12-09"}}]
  (sut/run {:run-dir (:run-dir w) :click-test-dir (:click-test-dir w)
            :first-family first-family :seat seat :family family :out-dir (:out-dir w)
            :ask-fn (ask-fn calls (or reply-text (ref-reply w)))
            :allowed-roots [(:root w)]
            :now-fn (constantly (str date "T11:00:00Z"))}))

(defn- three-clicks [w]
  (is (= :answered (:state (click! w "r1" (first-reply w)))))
  (is (= :answered (:state (click! w "r2" (first-reply w)))))
  (is (= :no-reply (:state (click! w "r3" nil)))))

;; (a) -----------------------------------------------------------------------

(deftest a-two-answered-clicks-two-asks-and-a-pairs-file
  (let [w (world) calls (atom [])
        _ (three-clicks w)
        result (run-main! w calls)
        pairs-file (io/file (:out-dir w) "pairs-2026-12-09.edn")]
    (is (= :ok (:status result)) (pr-str result))
    (is (= 2 (count @calls)) "one ask per answered run")
    (is (= #{"codex-3"} (set (map :seat @calls))))
    (is (= {:answered 2 :no-reply 1} (:click-tests-by-state result)))
    (is (= [:paired :paired] (mapv :status (:runs result))))
    (is (= 4 (:pairs result)))
    (is (= {:first-not-testable 2} (:unpaired result)))
    (let [pairs (edn/read-string (slurp pairs-file))]
      (println "4b2 (a) pairs file:" (pr-str pairs))
      (is (= [["r1" "test/one" :stood :stood] ["r1" "test/two" :stood :refuted]
              ["r2" "test/one" :stood :stood] ["r2" "test/two" :stood :refuted]]
             (mapv (juxt :run-id :pattern :verdict :reference) pairs)))
      (is (not= :refused (:status (rates/rates pairs))) "rates takes the file's pairs")
      (is (= pairs (history-f-main/read-pairs (str pairs-file))) "5c's reader reads it"))
    (testing "each marker holds its completed read"
      (let [m (edn/read-string (slurp (io/file (:out-dir w) "reads" "r1.edn")))]
        (is (= reference/schema (:schema m)))
        (is (= :read (:state m)))
        (is (= 1 (count (:asks m))))))
    (testing "the summary records the time of each read"
      (let [s (edn/read-string (slurp (io/file (:out-dir w) "pairs-2026-12-09.summary.edn")))]
        (is (= {:first {:seat "猴-1" :family "kimi" :at "2026-12-09T10:00:00Z"}
                :reference {:seat "codex-3" :family "codex"
                            :job-id "invoke-179681000001-1-aaaa" :at "2026-12-09T11:00:00Z"}}
               (:reads (first (:runs s)))))))))

;; (b) -----------------------------------------------------------------------

(deftest b-a-marker-means-no-second-ask
  (let [w (world) calls (atom [])]
    (three-clicks w)
    (run-main! w calls)
    (is (= 2 (count @calls)))
    (let [again (atom [])
          result (run-main! w again :date "2026-12-10")]
      (is (= 0 (count @again)) "no run whose marker exists is asked again")
      (is (= [:reference-already-read :reference-already-read] (mapv :reason (:runs result))))
      (is (= 4 (:pairs result)) "the completed reads in the markers are paired again"))))

;; (c) -----------------------------------------------------------------------

(deftest c-same-family-and-first-reader-are-refused-without-asking
  (let [w (world) calls (atom [])]
    (three-clicks w)
    (let [r (run-main! w calls :family "kimi")]
      (is (= {:status :refused :reason :same-family-as-first-reader :family "kimi"} r))
      (is (= 0 (count @calls)))
      (is (not (.exists (io/file (:out-dir w))))))
    (let [r (run-main! w calls :seat "猴-1")]
      (is (= [:reference-is-first-reader :reference-is-first-reader] (mapv :reason (:runs r))))
      (is (= 0 (count @calls)))
      (is (not (.exists (io/file (:out-dir w) "reads" "r1.edn"))) "no marker for a refused run"))
    (let [w2 (world) calls2 (atom [])]
      (three-clicks w2)
      (let [r (run-main! w2 calls2 :seat "wm-author")]
        (is (= [:reference-is-author :reference-is-author] (mapv :reason (:runs r))))
        (is (= 0 (count @calls2)))))
    (is (= {:status :refused :reason :blank-argument :argument :reference-seat}
           (run-main! w calls :seat " ")))))

;; (d) -----------------------------------------------------------------------

(deftest d-an-existing-pairs-file-is-refused-and-unchanged
  (let [w (world) calls (atom [])
        f (io/file (:out-dir w) "pairs-2026-12-09.edn")]
    (three-clicks w)
    (io/make-parents f)
    (spit f "[:already-here]\n")
    (is (= :pairs-file-exists (:reason (run-main! w calls))))
    (is (= 0 (count @calls)))
    (is (= "[:already-here]\n" (slurp f)))))

(deftest unparseable-gets-one-correction-and-absent-dir-is-typed
  (testing "an unparseable reply gets one format-correction round"
    (let [w (world) calls (atom [])]
      (is (= :answered (:state (click! w "r1" (first-reply w)))))
      (let [answers (atom ["not json" (ref-reply w)])
            r (sut/run {:run-dir (:run-dir w) :click-test-dir (:click-test-dir w)
                        :first-family "kimi" :seat "codex-3" :family "codex" :out-dir (:out-dir w)
                        :ask-fn (fn [seat prompt]
                                  (swap! calls conj {:seat seat :prompt prompt})
                                  (let [a (first @answers)]
                                    (swap! answers rest)
                                    {:status :ok :job-id (str "invoke-17968100000" (count @calls) "-1-b")
                                     :raw a}))
                        :allowed-roots [(:root w)]
                        :now-fn (constantly "2026-12-09T11:00:00Z")})]
        (is (= 2 (count @calls)))
        (is (= (str (:prompt (first @calls)) click-trial/format-correction) (:prompt (second @calls))))
        (is (= :paired (:status (first (:runs r)))))
        (is (= 2 (:pairs r))))))
  (testing "no click-test directory: a typed absence, no pairs file"
    (let [w (world) calls (atom [])
          r (run-main! w calls)]
      (is (= :not-applicable (:status r)))
      (is (= :no-click-tests (:reason r)))
      (is (= 0 (count @calls)))
      (is (not (.exists (io/file (:out-dir w) "pairs-2026-12-09.edn"))))
      (is (.exists (io/file (:out-dir w) "pairs-2026-12-09.summary.edn"))))))
