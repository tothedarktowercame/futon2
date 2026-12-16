(ns futon2.aif.want-recruitment-search-test
  "PC-C1g: the recruitment search function. A stub :run runner and temp
  files only; no model is loaded and no real subprocess runs."
  (:require [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.want-recruitment-search :as search])
  (:import [java.nio.file Files]))

(defn- temp-dir []
  (doto (.toFile (Files/createTempDirectory "pc-c1g" (make-array java.nio.file.attribute.FileAttribute 0)))
    (.deleteOnExit)))

(defn- stub-runner
  "A :run stub that records every invocation and always replies with
  REPLY (a map, JSON-encoded on the way out)."
  [{:keys [reply exit out]}]
  (let [calls (atom [])]
    {:calls calls
     :run (fn [argv stdin]
            (swap! calls conj {:argv (vec argv) :stdin stdin})
            {:exit (or exit 0)
             :out (cond out out
                        reply (json/generate-string reply)
                        :else "")
             :err "boom: simulated stderr"})}))

(def base-opts
  {:python "/py/python3"
   :script "/scripts/because_search.py"
   :library-root "/lib/library"
   :proposal-dirs ["/dir/one" "/dir/two"]
   :cache "/cache/dir"})

(defn- f-with [run]
  (let [f (search/search-fn (assoc base-opts :run run))]
    (f "text" 5)))

(deftest real-runner-bounds-the-external-search
  (let [called (atom nil)
        default-run (ns-resolve 'futon2.aif.want-recruitment-search
                                'default-run)]
    (with-redefs [clojure.java.shell/sh
                  (fn [& args]
                    (reset! called args)
                    {:exit 124 :out "" :err "timed out"})]
      (is (= 124 (:exit (default-run ["python3" "because_search.py"] "{}"))))
      (is (= ["timeout" "--kill-after=5s" "120s"
              "python3" "because_search.py" :in "{}"]
             @called)))))

(deftest argv-and-stdin-shape
  ;; (a): python, script, --library, --cache, one --proposals per
  ;; directory in the order given; stdin JSON has the text, the top and
  ;; per-pool true.
  (let [{:keys [run calls]} (stub-runner {:reply {:results []}})
        f (search/search-fn (assoc base-opts :run run))]
    (is (= [] (f "a record is written twice" 5)))
    (is (= 1 (count @calls)) "one subprocess per statement")
    (let [{:keys [argv stdin]} (first @calls)]
      (is (= ["/py/python3" "/scripts/because_search.py"
              "--library" "/lib/library"
              "--cache" "/cache/dir"
              "--proposals" "/dir/one"
              "--proposals" "/dir/two"]
             argv))
      (is (= {"queries" ["a record is written twice"] "top" 5 "per-pool" true}
             (json/parse-string stdin))))))

(deftest no-proposals-flags-when-no-directories
  (let [{:keys [run calls]} (stub-runner {:reply {:results []}})
        f (search/search-fn (assoc (dissoc base-opts :proposal-dirs) :run run))]
    (is (= [] (f "text" 3)))
    (is (= ["/py/python3" "/scripts/because_search.py"
            "--library" "/lib/library" "--cache" "/cache/dir"]
           (:argv (first @calls))))))

(def two-pool-reply
  {:results [[{:pattern "task/one" :score 0.9 :because "b1" :pool "library"}
              {:pattern "task/two" :score 0.7 :because "b2" :pool "proposed"
               :proposed-in-turns 4}]
             []]})

(deftest results-come-back-as-keyword-keyed-maps
  ;; (b): results[0] of the reply as a vector of maps with keyword keys.
  (let [{:keys [run]} (stub-runner {:reply two-pool-reply})
        f (search/search-fn (assoc base-opts :run run))]
    (is (= [{:pattern "task/one" :score 0.9 :because "b1" :pool "library"}
            {:pattern "task/two" :score 0.7 :because "b2" :pool "proposed"
             :proposed-in-turns 4}]
           (f "text" 5)))))

(deftest non-zero-exit-throws-search-failed
  ;; (c)
  (let [{:keys [run]} (stub-runner {:exit 2 :reply {:results []}})
        e (try (f-with run) (catch clojure.lang.ExceptionInfo e e))]
    (is (thrown-with-msg?
         clojure.lang.ExceptionInfo #"because_search\.py failed"
         (f-with run)))
    (is (= {:reason :search-failed :exit 2 :stderr "boom: simulated stderr"}
           (select-keys (ex-data e) [:reason :exit :stderr])))))

(deftest long-stderr-is-clipped-to-500
  (let [long-err (apply str (repeat 900 "x"))
        run (fn [_ _] {:exit 1 :out "" :err long-err})
        e (try (f-with run) (catch clojure.lang.ExceptionInfo e e))]
    (is (= 500 (count (:stderr (ex-data e)))))))

(deftest unparseable-output-throws-search-failed
  ;; (d)
  (let [{:keys [run]} (stub-runner {:out "{not json"})
        e (try (f-with run) (catch clojure.lang.ExceptionInfo e e))]
    (is (= :search-failed (:reason (ex-data e)))))
  (let [run (fn [_ _] {:exit 0 :out (json/generate-string {:no-results-here 1}) :err ""})
        e (try (f-with run) (catch clojure.lang.ExceptionInfo e e))]
    (is (= :search-failed (:reason (ex-data e)))
        "valid JSON without :results also refuses")))

(deftest searched-reports-script-sha-and-ordered-dirs
  ;; (e): the sha of the script file's BYTES, the canonical paths, in
  ;; the order given; one byte changed gives a different sha.
  (let [dir (temp-dir)
        script (io/file dir "because_search.py")
        _ (spit script "# v1\n")
        dirs [(io/file dir "p-one") (io/file dir "p-two")]
        _ (doseq [d dirs] (.mkdirs d))
        lib (io/file dir "library")
        _ (.mkdirs lib)
        recorded (search/searched {:script script :library-root lib
                                   :proposal-dirs dirs})
        sha (fn [f]
              (let [d (.digest (java.security.MessageDigest/getInstance "SHA-256")
                               (Files/readAllBytes (.toPath f)))]
                (apply str (map #(format "%02x" %) d))))]
    (is (= :wm/want-recruitment-searched-v1 (:schema recorded)))
    (is (= (sha script) (:script-sha256 recorded)))
    (is (= (.getCanonicalPath lib) (:library-root recorded)))
    (is (= (mapv #(.getCanonicalPath %) dirs) (:proposal-dirs recorded))
        "directories in the order given")
    (let [sha-before (:script-sha256 recorded)]
      (spit script "# v1 changed by one byte\n")
      (is (not= sha-before
               (:script-sha256 (search/searched {:script script :library-root lib
                                                 :proposal-dirs dirs}))
           "changing one byte of the script changes the sha")))))

;;; ------------------------------------------------------------------
;;; search-all-fn (PC-C1h): one batched process call per recruitment.

(deftest search-all-batches-distinct-texts-in-one-call
  ;; (a): three texts, one duplicated: ONE process call, stdin queries
  ;; carries the two distinct texts, the map has both keys with their
  ;; own results in query order.
  (let [{:keys [run calls]} (stub-runner
                             {:reply {:results
                                      [[{:pattern "task/a" :score 0.9 :because "ba" :pool "library"}]
                                       [{:pattern "task/b" :score 0.8 :because "bb" :pool "proposed"
                                         :proposed-in-turns 2}]]}})
        f (search/search-all-fn (assoc base-opts :run run))
        result (f ["text one" "text two" "text one"] 5)]
    (is (= 1 (count @calls)) "one process call for all texts")
    (is (= {"queries" ["text one" "text two"] "top" 5 "per-pool" true}
           (json/parse-string (:stdin (first @calls))))
        "duplicate texts are sent once")
    (is (= {"text one" [{:pattern "task/a" :score 0.9 :because "ba" :pool "library"}]
            "text two" [{:pattern "task/b" :score 0.8 :because "bb" :pool "proposed"
                         :proposed-in-turns 2}]}
           result))))

(deftest search-all-result-count-mismatch-throws
  ;; (b): a reply with fewer results than queries refuses.
  (let [{:keys [run]} (stub-runner {:reply {:results [[{:pattern "task/a" :score 0.9
                                                        :because "ba" :pool "library"}]]}})
        f (search/search-all-fn (assoc base-opts :run run))
        e (try (f ["one" "two"] 5) (catch clojure.lang.ExceptionInfo e e))]
    (is (= :search-failed (:reason (ex-data e))))))

(deftest search-all-empty-texts-make-no-call
  ;; (c)
  (let [{:keys [run calls]} (stub-runner {:reply {:results []}})
        f (search/search-all-fn (assoc base-opts :run run))]
    (is (= {} (f [] 5)))
    (is (empty? @calls) "no process call for no texts")))
