(ns futon2.aif.want-reference-read-test
  (:require [cheshire.core :as json]
            [clojure.edn :as edn]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.want-click-trial :as click-trial]
            [futon2.aif.want-reader-rates :as rates]
            [futon2.aif.want-reference-read :as sut]))

;; The committed test click (see the header of that file): a run record and
;; the mission text its :selected-source names.
(def run-record
  (edn/read-string (slurp "test/resources/wm/want-click-test/run-record.edn")))

(def mission-text (slurp "test/resources/wm/want-click-test/mission.md"))

(def mission-path (get-in run-record [:outer/selection :selected-source :path]))

(def row-id "M-test#48132f908621")

(def evidence-text
  "(defn serve [want] ;; the want is served by running the test sentence\n  (run want))\n")

(def quote* "the want is served by running the test sentence")

(def leaked-path "/fixture-repo/data/wm-click-tests/r1.edn")

(def files
  {mission-path mission-text
   "/fixture-repo/src/serve.clj" evidence-text
   leaked-path (str "{:record {:kept [] :note \"" quote* "\"}}")})

(defn- read-file-with [fs]
  (fn [path] (or (get fs (str path)) (throw (ex-info "no such file" {:path path})))))

(def read-file (read-file-with files))

(def roots ["/fixture-repo"])

;; A third node beside the record's two, so one run has three occurrences.
(def run-record-3
  (update-in run-record [:want-selection :after-selection :entry :action :nodes]
             (fn [nodes] (conj nodes (assoc (first nodes) :pattern "test/three")))))

(defn- entry [pattern in-effect predicted & {:keys [path] :or {path "/fixture-repo/src/serve.clj"}}]
  (cond-> {:row-id row-id :pattern pattern :in-effect in-effect :predicted predicted
           :observation "looked"}
    (not-any? #{"unknown"} [in-effect predicted])
    (assoc :evidence [{:path path :quote quote*}])
    (some #{"unknown"} [in-effect predicted])
    (assoc :reason "nothing has run yet")))

(defn- reply [& entries] (json/generate-string {:tests (vec entries)}))

(defn- temp-dir []
  (str (java.nio.file.Files/createTempDirectory
        "reference-read-" (make-array java.nio.file.attribute.FileAttribute 0))))

(defn- click-test!
  "Run the real run-click-test! on RECORD with the first reader's REPLY;
   ASKED collects the prompts it sends. Returns [result parsed-file]."
  [record first-reply asked]
  (let [dir (temp-dir)
        result (click-trial/run-click-test!
                record
                {:reader-seat "猴-1" :author-seat "wm-author"
                 :ask-fn (fn [seat prompt]
                           (swap! asked conj {:seat seat :prompt prompt})
                           (if first-reply
                             {:status :ok :job-id "invoke-1796709885622-48387-9114f09d" :raw first-reply}
                             {:status :refused :reason :reader-not-dispatched}))
                 :read-file read-file :allowed-roots roots :record-dir dir
                 :write-edges-fn (fn [_ _] {:status :ok :edges 0 :posted? true})
                 :now-fn (constantly "2026-12-09T10:00:00Z")})
        file (java.io.File. ^String dir (str (:run/id record) ".edn"))]
    [result (edn/read-string (slurp file))]))

(defn- reference! [record ref-reply & {:keys [seat family job-id]
                                      :or {seat "codex-3" family "codex"
                                           job-id "invoke-1796809000000-1-aaaa"}}]
  (let [p (sut/reference-prompt record read-file)
        in (:inputs p)]
    (sut/reference-record in ref-reply
                          (click-trial/check-options in (:mission-text p) read-file roots)
                          seat family job-id "2026-12-09T11:00:00Z")))

;; (a) -----------------------------------------------------------------------

(deftest a-the-reference-prompt-is-the-first-readers-prompt
  (let [asked (atom [])
        _ (click-test! run-record nil asked)
        p (sut/reference-prompt run-record read-file)]
    (is (= 1 (count @asked)) "run-click-test! asked its reader once")
    (is (= :ok (:status p)))
    (is (string? (:prompt p)))
    (is (= (:prompt (first @asked)) (:prompt p))
        "the prompt rebuilt from the run record alone equals, as a string, the one the click test sent")
    (testing "the bad case: one character of the mission changed"
      (let [changed (str/replace-first mission-text #"[a-z]" "Z")
            p2 (sut/reference-prompt run-record (read-file-with (assoc files mission-path changed)))]
        (is (not= changed mission-text))
        (is (= :refused (:status p2)))
        (is (= :mission-changed-since-click (:reason p2)))))
    (testing "test-inputs' refusals pass through"
      (is (= :not-a-want-click
             (:reason (sut/reference-prompt (dissoc run-record :want-selection) read-file)))))))

;; (b) -----------------------------------------------------------------------

(def first-reply
  (reply (entry "test/one" "yes" "not-seen")      ; stood
         (entry "test/two" "yes" "not-seen")      ; stood
         (entry "test/three" "unknown" "unknown"))) ; not-testable

(def ref-reply
  (reply (entry "test/one" "yes" "not-seen")      ; stood
         (entry "test/two" "yes" "seen")          ; refuted
         (entry "test/three" "yes" "not-seen")))  ; stood

(deftest b-the-join-gives-two-pairs-and-one-unpaired
  (let [[result click] (click-test! run-record-3 first-reply (atom []))
        ref (reference! run-record-3 ref-reply)
        joined (sut/pairs click ref "kimi")]
    (is (= :answered (:state result)) (pr-str result))
    (is (= sut/schema (:schema ref)) (pr-str ref))
    (is (= 3 (count (:kept ref))))
    (is (= :ok (:status joined)) (pr-str joined))
    (println "4b1 (b) pairs:" (pr-str (:pairs joined)))
    (is (= [{:run-id "probe-3a" :row-id row-id :pattern "test/one" :verdict :stood
             :reference :stood :reference-source "codex-3/codex/invoke-1796809000000-1-aaaa"}
            {:run-id "probe-3a" :row-id row-id :pattern "test/two" :verdict :stood
             :reference :refuted :reference-source "codex-3/codex/invoke-1796809000000-1-aaaa"}]
           (:pairs joined)))
    (is (= {:first-not-testable 1} (:unpaired joined)))
    (is (= {:first {:seat "猴-1" :family "kimi" :at "2026-12-09T10:00:00Z"}
            :reference {:seat "codex-3" :family "codex"
                        :job-id "invoke-1796809000000-1-aaaa" :at "2026-12-09T11:00:00Z"}}
           (:reads joined)))
    (testing "want-reader-rates/rates takes the pairs (no shape refusal)"
      (let [r (rates/rates (:pairs joined))]
        (is (not= :refused (:status r)) (pr-str r))
        (is (= :unmeasured (:status r)))
        (is (= {:reference-stood {:pairs 1 :errors 0} :reference-refuted {:pairs 1 :errors 1}}
               (:counts r)))))
    (testing "the reference side's whys"
      (let [ref2 (reference! run-record-3
                             (reply (entry "test/one" "unknown" "unknown")
                                    (entry "test/three" "yes" "not-seen")))
            first2 (reply (entry "test/one" "yes" "not-seen") (entry "test/two" "yes" "not-seen")
                          (entry "test/three" "yes" "not-seen"))
            [_ click2] (click-test! run-record-3 first2 (atom []))
            joined2 (sut/pairs click2 ref2 "kimi")]
        (is (= {:reference-not-testable 1 :reference-not-kept 1} (:unpaired joined2)))
        (is (= ["test/three"] (mapv :pattern (:pairs joined2))))))))

;; (c) -----------------------------------------------------------------------

(deftest c-refusals-of-the-join
  (let [[_ click] (click-test! run-record-3 first-reply (atom []))
        ref (reference! run-record-3 ref-reply)]
    (is (= :same-family-as-first-reader (:reason (sut/pairs click ref "codex"))))
    (is (= :reference-is-first-reader
           (:reason (sut/pairs click (reference! run-record-3 ref-reply :seat "猴-1") "kimi"))))
    (let [[_ pending] (click-test! run-record-3 nil (atom []))]
      (is (= :no-reply (:state pending)))
      (is (= {:status :refused :reason :click-test-not-answered :state :no-reply}
             (sut/pairs pending ref "kimi"))))
    (is (= :run-id-mismatch (:reason (sut/pairs click (assoc ref :run-id "other") "kimi"))))
    (is (= :no-first-family (:reason (sut/pairs click ref nil))))
    (is (= :not-a-click-test (:reason (sut/pairs (dissoc click :schema) ref "kimi"))))
    (is (= :not-a-reference-read (:reason (sut/pairs click (dissoc ref :schema) "kimi"))))))

;; (d) -----------------------------------------------------------------------

(deftest d-evidence-from-click-tests-is-refused
  (let [r (reference! run-record-3 (reply (entry "test/one" "yes" "not-seen" :path leaked-path)))]
    (is (= :evidence-from-click-tests (:reason r)) (pr-str r))
    (is (= [leaked-path] (:paths r))))
  (testing "the reference record's other refusals"
    (is (= :no-reply (:reason (reference! run-record-3 nil))))
    (is (= :no-reply (:reason (reference! run-record-3 "  "))))
    (is (= :unparseable (:reason (reference! run-record-3 "no json here"))))
    (is (= :no-reader-family (:reason (reference! run-record-3 ref-reply :family ""))))))
