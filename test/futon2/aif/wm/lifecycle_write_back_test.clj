(ns futon2.aif.wm.lifecycle-write-back-test
  (:require [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.wm.lifecycle-exit-order :as exits]
            [futon2.aif.wm.lifecycle-hole-context :as context]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-fit-lines :as fit]
            [futon2.aif.wm.lifecycle-hole-lines :as lines]
            [futon2.aif.wm.lifecycle-hole-quotes :as quotes]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-hole-observation :as reader]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.lifecycle-write-back :as write]
            [futon2.aif.wm.plan-squares :as squares])
  (:import [java.nio.charset StandardCharsets]
           [java.nio.file Files LinkOption Path]
           [java.nio.file.attribute FileAttribute]
           [java.util Arrays]))

(def live-dir (io/file "/home/joe/code/futon0/holes/missions"))

(defn git [repo & args]
  (let [result (apply shell/sh "git" "-C" (str repo) args)]
    (if (zero? (:exit result))
      (:out result)
      (throw (ex-info "Git command failed" (assoc result :args args))))))

(defn- live-hashes []
  (into (sorted-map)
        (for [file (.listFiles live-dir)
              :when (and (.isFile file) (str/ends-with? (.getName file) ".md"))]
          [(.getName file) (identity/sha256 (Files/readAllBytes (.toPath file)))])))

(use-fixtures :once
  (fn [run]
    (let [before (live-hashes)
          head (git live-dir "rev-parse" "HEAD")
          library-head (git "/home/joe/code/futon3" "rev-parse" "HEAD")]
      (is (= 28 (count before)))
      (try (run)
           (finally (is (= before (live-hashes)) "Live mission bytes unchanged")
                    (is (= head (git live-dir "rev-parse" "HEAD")))
                    (is (= library-head (git "/home/joe/code/futon3" "rev-parse" "HEAD"))))))))

(def fixture-path (io/resource "fixtures/wm-p1/M-mission-apparatus.md"))
(def stamped "2026-12-29T15:00Z independent replay passed")
(def handed {#{:one} 1 #{:two} 1 #{:nine} 1})
(def observation {:hole-id "A1" :author "claude-67" :judge "plan"
                  :evidence {:tag :independent-replay :receipt "fixture"}
                  :instrument {:modality "replay" :revision "r1" :code-hash "code" :reliability 9/10}
                  :artifact-revision "r1" :tokens {:author 0 :judge 0 :instrument 0}
                  :value :passing-witness})

(defn- contents [path]
  (Files/readAllBytes (Path/of path (make-array String 0))))

(defn with-copy [text f]
  (let [root (io/file (or (System/getenv "K6_TEST_ROOT") (System/getProperty "java.io.tmpdir")))
        dir (.toRealPath (.toPath root) (make-array LinkOption 0))]
    (when (.startsWith dir (.toPath (io/file "/home/joe/code/futon0")))
      (throw (ex-info "Temporary files must be outside futon0" {})))
    (let [file (Files/createTempFile dir "apparatus-" ".md" (make-array FileAttribute 0))]
      (try
        (Files/writeString file text StandardCharsets/UTF_8 (make-array java.nio.file.OpenOption 0))
        (f (str file))
        (finally (Files/deleteIfExists file))))))

(defn- with-file-repo [filename text f]
  (let [root (.toRealPath (.toPath (io/file (System/getenv "K6_TEST_ROOT"))) (make-array LinkOption 0))]
    (when-not (.startsWith root (Path/of "/tmp" (make-array String 0)))
      (throw (ex-info "Git fixtures must be under /tmp" {})))
    (let [repo (Files/createTempDirectory root "mission-" (make-array FileAttribute 0))
          path (.resolve repo filename)]
      (try
        (git repo "init" "-q")
        (git repo "config" "user.name" "WM fixture")
        (git repo "config" "user.email" "wm@example.invalid")
        (spit (str path) text :encoding "UTF-8")
        (spit (str (.resolve repo "other.md")) "original\n")
        (git repo "add" "--" filename "other.md")
        (git repo "commit" "-qm" "Fixture" "--" filename "other.md")
        (f (str path))
        (finally
          (doseq [file (reverse (file-seq (.toFile repo)))]
            (Files/deleteIfExists (.toPath file))))))))

(defn with-repo [text f]
  (with-file-repo "apparatus.md" text f))

(defn fixture-text []
  (let [text (slurp fixture-path :encoding "UTF-8")]
    (is (= "b995a10f9dcbf06a32f78ced897834408b437ac823b9912ca74611d7a230afc7"
           (identity/sha256 (.getBytes text StandardCharsets/UTF_8))))
    text))

(defn inputs [path]
  (let [table (p1/read-hole-file path)
        pin {:reading (:reading table)
             :owner {:one "A1" :two "A2" :three "A3" :four "A4" :five "A5" :nine "A9"}}]
    {:table table :pin pin :record (dispatch/dispatch table pin handed #{:one} "plan")}))

(defn- expected-fill [rows]
  (assoc-in rows [0 :typing :kind] :filled))

(defn- waiting [rows]
  (set (map :id (filter #(context/waiting? rows %) rows))))

(deftest three-and-nine-fill
  (with-copy (fixture-text)
    (fn [path]
      (let [{:keys [table pin record]} (inputs path)
            rows (:holes table)
            three (mapv rows [0 4 8])
            next (expected-fill rows)
            a1 (first rows)]
        (is (write/write-fill? three a1 (expected-fill three)))
        (is (write/write-fill? rows a1 next))
        (is (write/fill-by-dispatch? table pin handed record observation a1 next))
        (is (= #{"A9"} (waiting three)))
        (is (= #{} (waiting (expected-fill three))))
        (is (= #{"A3" "A6" "A7" "A8"} (waiting next)))
        (is (= #{"A1" "A2" "A4" "A9"}
               (set (map :id (remove #(context/waiting? next %)
                                     (filter #(= :in-scope (:scope %)) next))))))
        (is (not (write/write-fill? rows a1 (assoc-in next [1 :scope] :set-aside))))
        (is (not (write/write-fill? rows a1 (assoc-in next [0 :typing :statement] "other"))))
        (is (not (write/write-fill? rows a1 (vec (reverse next)))))
        (is (not (write/write-fill? rows (assoc a1 :name "absent") rows)))
        (is (not (write/write-fill? rows (first next) next)))
        (is (not (write/fill-by-dispatch? table pin handed record nil a1 next)))
        (is (not (write/fill-by-dispatch? table pin handed
                                          (dispatch/dispatch table pin handed #{} "plan")
                                          observation a1 next)))))))

(deftest exact-bytes-and-reread
  (let [text (fixture-text)]
    (with-repo text
      (fn [path]
        (let [{:keys [table pin record]} (inputs path)
              rows (:holes table)
              start (get-in rows [0 :span :start-byte])
              end (get-in rows [0 :span :end-byte])
              original (contents path)
              result (write/write-fill! path pin handed record observation stamped)
              expected (-> text
                           (str/replace-first "### Breadcrumb A1 — typed —" "### Breadcrumb A1 — filled —")
                           (str/replace-first "\n\n### Breadcrumb A2"
                                              (str "\nRecord: " stamped "\n" (:line result) "\n\n### Breadcrumb A2")))
              actual (contents path)
              delta (- (alength actual) (alength original))
              after (:holes (:table result))]
          (is (= :ok (:status result)))
          (is (= (:table result) (p1/read-hole-file path)))
          (is (= (str/replace expected (str "\n" (:line result)) "") (write/fill-text text table "A1" stamped)))
          (is (= :ok (get-in result [:commit :status])))
          (is (Arrays/equals (.getBytes expected StandardCharsets/UTF_8) actual))
          (is (Arrays/equals (Arrays/copyOfRange original 0 (int start))
                             (Arrays/copyOfRange actual 0 (int start))))
          (is (Arrays/equals (Arrays/copyOfRange original (int end) (alength original))
                             (Arrays/copyOfRange actual (int (+ end delta)) (alength actual))))
          (is (= (mapv #(dissoc % :span) (expected-fill rows)) (mapv #(dissoc % :span) after)))
          (is (= #{"A3" "A6" "A7" "A8"} (waiting after)))
          (is (= :file-changed (:reason (write/write-fill! path pin handed record observation stamped))))
          (is (Arrays/equals actual (contents path))))))))

(def synthetic
  (str "## DERIVE\nExit: unchanged\n## Breadcrumbs\n"
       "### Breadcrumb A1 — typed — typed in a name\n"
       "Resolver: agent claude-67\nScope: in scope\nStatement: typed in the body\n"
       "Record: earlier"))

(deftest byte-spans-keep-line-endings-and-exits
  (doseq [eol ["\n" "\r\n" "\r"] suffix ["" "\n\n## MAP\nExit: unchanged\n"]]
    (let [text (str/replace (str "π — " synthetic suffix) "\n" eol)
          table (p1/read-hole-table {:path "fixture" :text text})
          expected (-> text
                       (str/replace-first " — typed — " " — filled — ")
                       (str/replace-first "Record: earlier" (str "Record: earlier" eol "Record: " stamped)))]
      (is (= expected (write/fill-text text table "A1" stamped)))
      (is (= :file-changed (:reason (write/fill-text (str text "new") table "A1" stamped)))))))

(defn- refused! [path pin record obs line reason]
  (let [before (contents path)]
    (is (= reason (:reason (write/write-fill! path pin handed record obs line))))
    (is (Arrays/equals before (contents path)) "Refusal leaves the file unchanged")))

(deftest ineligible-rows-and-duplicate-ids
  (let [text (fixture-text)]
    (doseq [[label edited index] [[:set-aside (str/replace-first text "Scope: in scope" "Scope: set aside") 0]
                                  [:untyped (str/replace-first text "### Breadcrumb A1 — typed" "### Breadcrumb A1 — filled") 1]
                                  [:waiting text 8]]]
      (testing (name label)
        (with-copy edited
          (fn [path]
            (let [{:keys [table pin]} (inputs path)
                  rows (:holes table)
                  row (nth rows index)
                  unit #{(case index 0 :one 1 :two 8 :nine)}
                  record {:selected unit :unit unit :above "plan" :worker "claude-67"
                          :judge "plan" :recipient [:worker "claude-67"]}
                  proposed (assoc-in rows [index :typing :kind] :filled)]
              (is (not (write/write-fill? rows row proposed)))
              (is (not (dispatch/dispatch-ok? table pin handed record)))
              (refused! path pin record (assoc observation :hole-id (:id row))
                        stamped :not-fill-by-dispatch))))))
    (with-copy (str/replace-first text "### Breadcrumb A2" "### Breadcrumb A1")
      (fn [path]
        (let [pin {:reading {:path path :content-sha256 (identity/sha256 (contents path))}}]
          (refused! path pin nil observation stamped :duplicate-id))))
    (let [rows (:holes (p1/read-hole-table {:path "fixture" :text text}))
          duplicate (conj rows (assoc (first rows) :name "other"))]
      (is (not (write/write-fill? duplicate (first rows) (expected-fill duplicate)))))))

(deftest assigned-row-must-be-the-one-filled
  (with-copy (fixture-text)
    (fn [path]
      (let [{:keys [table pin]} (inputs path)
            post (update table :holes expected-fill)
            rows (:holes post)
            habit {#{:four} 1 #{:nine} 1}
            four (dispatch/dispatch post pin habit #{:four} "plan")
            nine (nth rows 8)
            next (assoc-in rows [8 :typing :kind] :filled)
            obs (assoc observation :hole-id "A9")]
        (is (write/write-fill? rows nine next))
        (is (dispatch/dispatch-ok? post pin habit four))
        (is (dispatch/receipt-ok? four obs))
        (is (not (write/fill-by-dispatch? post pin habit four obs nine next)))))))

(deftest wrong-dispatch-or-observation
  (with-copy (fixture-text)
    (fn [path]
      (let [{:keys [table pin record]} (inputs path)
            rows (:holes table)
            valid? #(write/fill-by-dispatch? table pin handed %1 %2 (first rows) (expected-fill rows))]
        (doseq [[label d obs] [[:wrong-worker (assoc record :worker "other") observation]
                               [:wrong-selection (assoc record :selected #{:nine}) observation]
                               [:self-judgment record (assoc observation :author "plan")]
                               [:absent record nil]
                               [:wrong-hole record (assoc observation :hole-id "A9")]
                               [:mismatch record (assoc observation :value :recorded-mismatch)]]]
          (testing (name label)
            (is (not (valid? d obs)))
            (refused! path pin d obs stamped :not-fill-by-dispatch)))))))

(deftest edited-since-read
  (with-copy synthetic
    (fn [path]
      (let [{:keys [pin record]} (inputs path)]
        (spit path (str synthetic "\nNew information") :encoding "UTF-8")
        (refused! path pin record observation stamped :file-changed)))))

(deftest invalid-records
  (with-copy synthetic
    (fn [path]
      (let [{:keys [pin record]} (inputs path)]
        (doseq [[line reason] [[(str stamped "\nExit: changed") :multiline-record]
                              [(str stamped "\rExtra") :multiline-record]
                              ["" :empty-record] ["no date" :missing-date-stamp]]]
          (refused! path pin record observation line reason))))))

(deftest failed-reread-restores-original-bytes
  (with-repo (fixture-text)
    (fn [path]
      (let [{:keys [pin record]} (inputs path)
            read-file p1/read-hole-file
            before (contents path)]
        (with-redefs [p1/read-hole-file
                      (fn [file]
                        (let [actual (read-file file)]
                          (is (= :filled (get-in actual [:holes 0 :typing :kind])))
                          (assoc-in actual [:holes 1 :name] "unexpected")))]
          (is (= :verification-failed
                 (:reason (write/write-fill! path pin handed record observation stamped)))))
        (is (Arrays/equals before (contents path)))))))

(defn- citation [text quote]
  (let [bytes (.getBytes ^String text StandardCharsets/UTF_8)
        {:keys [start end]} (quotes/resolve-quote bytes quote)]
    {:start start :end end :sha256 (identity/sha256 (Arrays/copyOfRange bytes start end))}))

(defn- pinned-file [path]
  {:commit (str/trim (git (.getParent (io/file path)) "rev-parse" "HEAD"))
   :content-sha256 (identity/sha256 (contents path))})

(defn- with-fit-repos [text f]
  (with-file-repo "example.flexiarg" "IF: example\nHOWEVER: a gap\nTHEN: a test\nBECAUSE: evidence\n"
    (fn [pattern]
      (with-repo text
        (fn [path]
          (let [library (.getParent (io/file pattern))
                record {:hole-id "A9" :at "2026-12-29T16:31Z" :pin (pinned-file path)
                        :pattern (assoc (pinned-file pattern) :path "example.flexiarg")
                        :if [(citation text "### The gap")]
                        :however [(citation text "### What HOWEVER is for")]
                        :because [(citation text "### The six features")]
                        :fitter "worker" :judge "reader"
                        :tension {:answer :yes :job-id "job:1"}
                        :ground {:answer :yes :job-id "job:2"}
                        :result {:answer :yes :job-id "job:3"}}]
            (f (.getParent (io/file path)) path record library)))))))

(defn with-indexed-repo [f]
  (let [text (str "### The gap\n### What HOWEVER is for\n### The six features\n\n"
                  "## Breadcrumbs\n"
                  "### Breadcrumb A1 — filled — first\n"
                  "Resolver: agent claude-67\nScope: in scope\nStatement: First fact\nNeeds: none\n\n"
                  "### Breadcrumb A9 — typed — ninth\n"
                  "Resolver: agent claude-67\nScope: in scope\nStatement: Ninth fact\n"
                  "Needs: A1\nBelief: 1/2\n\n### End\n")]
    (with-fit-repos text
      (fn [repo path record library]
        (let [fit (write/write-fit! repo path record library)
              table (assoc (p1/read-hole-file path) :commit (get-in fit [:commit :commit]))
              entries (lines/read-lines table (slurp path :encoding "UTF-8"))
              catalogue (squares/catalogue table (contents path) entries settings/settings)]
          (is (= :fit (get-in fit [:fit-status :status])))
          (is (= :ok (:status catalogue)))
          (is (= ["A9"] (vec (vals (:owners catalogue)))))
          (f repo path catalogue))))))

(deftest indexed-writer-checks-dispatch-catalogue
  (with-indexed-repo
    (fn [repo path catalogue]
      (let [table (p1/read-hole-file path)
            pin {:reading (:reading table) :owner (:owners catalogue)}
            square (first (:order catalogue))
            unit #{square}
            habit {unit 1}
            record (assoc (dispatch/dispatch table pin habit unit "plan")
                          :handed habit :commit (get-in catalogue [:pin :commit]))
            receipt (assoc observation :hole-id "A9" :value :recorded-mismatch)
            checked (reader/read-observation table pin record receipt)
            before (contents path)
            head (git repo "rev-parse" "HEAD")]
        (is (= :ok (:status checked)))
        (doseq [[input reason] [[(assoc-in catalogue [:pin :sha256] (apply str (repeat 64 "0")))
                                 :pin-mismatch]
                                [(assoc-in catalogue [:owners square] "A1") :owner-mismatch]]]
          (let [result (write/write-step! table pin record checked nil "2026-12-29T16:32Z" input)]
            (is (= {:status :refused :reason reason} (:write result)))
            (is (nil? (:commit result)))
            (is (Arrays/equals before (contents path)))
            (is (= head (git repo "rev-parse" "HEAD")))))))))

(defn- refused-fit! [repo path record library reason]
  (let [before (contents path)
        head (git repo "rev-parse" "HEAD")
        result (write/write-fit! repo path record library)]
    (is (= [:refused reason] ((juxt :status :reason) result)) (str reason))
    (is (Arrays/equals before (contents path)) (str reason))
    (is (= head (git repo "rev-parse" "HEAD")) (str reason))))

(deftest fit-append-and-commit
  (let [text (fixture-text)]
    (with-fit-repos text
      (fn [repo path record library]
        (doseq [[input expectation] [[record {:status :fit}]
                                     [(assoc-in record [:ground :answer] :no)
                                      {:status :not-fit :reason :judged-no :judgments [:ground]}]]]
          (let [before (slurp path :encoding "UTF-8")
                table (p1/read-hole-file path)
                calls (atom 0)
                replace! write/replace-bytes!
                result (with-redefs [write/replace-bytes! (fn [& args]
                                                           (swap! calls inc)
                                                           (apply replace! args))]
                         (write/write-fit! repo path input library))
                after (slurp path :encoding "UTF-8")
                current (p1/read-hole-file path)
                entries (lines/read-lines current after)
                entry (last entries)]
            (is (= :ok (:status result)) (str (:reason result)))
            (is (= 1 @calls))
            (is (= expectation (:fit-status result)
                   (fit/fit-status current (contents path) entries entry)))
            (is (= "A9" (:hole-id entry)))
            (is (= (dissoc input :hole-id) (:fields entry)))
            (is (= (str/replace-first before "\n\n### The first choice"
                                      (str "\n" (:line result) "\n\n### The first choice")) after))
            (is (= (mapv #(dissoc % :span) (:holes table))
                   (mapv #(dissoc % :span) (:holes current))))
            (is (= (:exits (exits/read-exits before)) (:exits (exits/read-exits after))))
            (is (= "WM fit A9 at 2026-12-29T16:31Z" (str/trim (git repo "log" "-1" "--format=%s"))))
            (is (= (:commit result) {:status :ok :commit (str/trim (git repo "rev-parse" "HEAD"))}))
            (is (= "" (git repo "status" "--porcelain")))))
        (refused-fit! repo path (assoc record :at "2026-12-29T16:30Z") library :out-of-order)))))

(defn- flip-digit [sha]
  (str (if (= \0 (first sha)) "1" "0") (subs sha 1)))

(deftest invalid-fit-inputs
  (let [text (fixture-text)]
    (with-fit-repos text
      (fn [repo path record library]
        (doseq [[change reason] [[(assoc record :hole-id "A0") :unknown-hole]
                                 [(assoc record :hole-id "A2") :no-statement]
                                 [(assoc record :judge "worker") :same-seat]
                                 [(assoc record :however []) :empty-however]
                                 [(assoc record :judge "a b") :invalid-field-value]
                                 [(assoc record :fitter "a=b") :invalid-field-value]
                                 [(assoc record :at "bad") :invalid-at]
                                 [(assoc-in record [:pattern :path] "bad#path") :invalid-pattern]
                                 [(assoc-in record [:pattern :path] "bad@path") :invalid-pattern]
                                 [(assoc-in record [:pattern :path] "absent.flexiarg") :pattern-not-found]
                                 [(update-in record [:pattern :content-sha256] flip-digit) :pattern-sha-mismatch]
                                 [(update-in record [:pin :content-sha256] flip-digit) :pin-sha-mismatch]
                                 [(assoc-in record [:pin :commit] (get-in record [:pattern :commit])) :pin-not-ancestor]
                                 [(update-in record [:if 0 :sha256] flip-digit) :span-digest-mismatch]
                                 [(assoc-in record [:if 0 :end] 999999) :span-digest-mismatch]
                                 [(assoc record :if [(citation text "Statement: one command takes")]) :cites-own-want]]]
          (refused-fit! repo path change library reason))
        (refused-fit! library path record library :not-in-repo)
        (spit path (str text "dirty") :encoding "UTF-8")
        (refused-fit! repo path record library :uncommitted-mission-file)))))

(deftest duplicate-at-pin
  (let [original (fixture-text)
        text (str original "\nunique marker\nunique marker\n")]
    (with-fit-repos text
      (fn [repo path record library]
        ;; The citation is unique today, but was duplicated in the pinned blob.
        (let [current (str original "\nunique marker\n")]
          (spit path current :encoding "UTF-8")
          (git repo "commit" "-qm" "Remove duplicate" "--" "apparatus.md")
          (refused-fit! repo path (assoc record :if [(citation current "unique marker")])
                        library :span-not-unique-at-pin))))))

(deftest older-fit-pin
  (let [text (fixture-text)]
    (with-fit-repos text
      (fn [repo path record library]
        (spit path (str "π moved\n" text) :encoding "UTF-8")
        (git repo "commit" "-qm" "Move the citation" "--" "apparatus.md")
        (let [result (write/write-fit! repo path record library)]
          (is (= :fit (get-in result [:fit-status :status])))
          (is (= (dissoc record :hole-id) (some-> (:line result) lines/parse-fit-line :fields))))
        (spit path (str/replace-first (slurp path :encoding "UTF-8") "### The gap" "### Edited gap")
              :encoding "UTF-8")
        (git repo "commit" "-qm" "Edit the citation" "--" "apparatus.md")
        (refused-fit! repo path record library :stale-span)))))

(deftest appended-line-must-not-duplicate-a-span
  (let [text (str "worker\n" (fixture-text))]
    (with-fit-repos text
      (fn [repo path record library]
        (refused-fit! repo path (assoc record :if [(citation text "worker")]) library :stale-span)))))
