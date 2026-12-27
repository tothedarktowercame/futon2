(ns check-hazel-lean-alignment-test
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [clojure.test :refer [deftest is run-tests testing]]))

(def contract-dir (fs/parent *file*))
(def checker (str (fs/path contract-dir "check_hazel_lean_alignment.clj")))
(load-file checker)

(def revision-available?
  (ns-resolve 'check-hazel-lean-alignment 'revision-available?))

(defn git! [repo & args]
  (let [{:keys [exit out err]} (apply shell/sh "git" "-C" (str repo) args)]
    (when-not (zero? exit)
      (throw (ex-info err {:command args :exit exit})))
    (str/trim out)))

(deftest real-crosswalk
  (let [crosswalk (str (fs/path contract-dir "hazel-lean-crosswalk-v1.edn"))
        {:keys [exit out err]} (shell/sh "bb" checker crosswalk)]
    (is (zero? exit) (str out err))
    (when (zero? exit)
      (let [report (edn/read-string out)]
        (is (true? (:revision-pins? report)))
        (is (true? (:valid? report)))))))

(deftest historical-branch-reachability
  (let [tmp (fs/create-temp-dir {:prefix "hazel-crosswalk-test-"})]
    (try
      (let [source (fs/create-dir (fs/path tmp "source"))
            clone (str (fs/path tmp "clone"))]
        (git! source "init" "--quiet" "--initial-branch=base")
        (git! source "config" "user.name" "Crosswalk Test")
        (git! source "config" "user.email" "crosswalk@example.invalid")
        (git! source "commit" "--quiet" "--allow-empty" "-m" "base")
        (git! tmp "clone" "--quiet" (str source) clone)
        (git! clone "config" "user.name" "Crosswalk Test")
        (git! clone "config" "user.email" "crosswalk@example.invalid")
        (let [head (git! clone "rev-parse" "HEAD")
              tree (git! clone "rev-parse" "HEAD^{tree}")
              pin (git! clone "commit-tree" tree "-p" head "-m" "historical pin")]
          (testing "an existing but unreferenced commit is rejected"
            (is (= "commit" (git! clone "cat-file" "-t" pin)))
            (is (false? (revision-available? clone pin))))
          (testing "the same commit is accepted once kept by a local branch, even off HEAD"
            (git! clone "branch" "keep" pin)
            (is (= head (git! clone "rev-parse" "HEAD")))
            (is (true? (revision-available? clone pin))))
          (testing "a remote-tracking branch is also sufficient"
            (git! clone "update-ref" "refs/remotes/origin/keep" pin)
            (git! clone "branch" "-D" "keep")
            (is (true? (revision-available? clone pin))))
          (testing "a nonexistent sha is rejected"
            (is (false? (revision-available? clone (apply str (repeat 40 "0"))))))))
      (finally
        (fs/delete-tree tmp)))))

(def v2-path (str (fs/path contract-dir "hazel-lean-crosswalk-v2.edn")))
(def all-pins {:lean true :hazel-engine true :hazel-rooms true})

(deftest lifecycle-click-room-matches-f1-token-balance-removal
  (let [manifest (edn/read-string (slurp v2-path))
        entry (first (filter #(= :lifecycle-click (:id %)) (:entries manifest)))
        room (slurp (str (fs/path contract-dir ".." ".." "types" "wm"
                                 (get-in entry [:hazel :path]))))
        preserves (str/lower-case (:preserves entry))]
    (is (not (re-find #"(?i)fuel" room)) "the lifecycle room has no token-fuel state or branch")
    (is (not (re-find #"(?i)exhausted" room)) "the removed lifecycle outcome has no room case")
    (is (not (re-find #"fuel|exhaust" preserves)) "the crosswalk preserves no removed balance/outcome")
    ;; Structural pins (review finding, codex-26): a renamed balance such as
    ;; `token_balance` with a `budget-return` branch must also fail.
    (let [click-def (second (re-find #"(?s)(let click = fun .*?)\nin\n" room))
          calls (map second (re-seq #"click\(\((.*?)\)\)" room))
          direct-fixtures
          (map (fn [[_ name args]] [name args])
               (re-seq #"(?m)^let ([a-z_]+) = stream\(click\(\((.*?)\)\)\) in$" room))]
      (is (some? click-def) "the room defines click")
      (is (str/starts-with? (or click-def "")
                            "let click = fun (phase, action, author, judge, step_cost) ->")
          "click takes exactly phase, action, author, judge and step cost")
      (is (= #{"phase-return" "request" "observed" "refused"}
             (set (map second (re-seq #"(?:then|else) \"([a-z-]+)\"" (or click-def "")))))
          "click returns exactly the four F1 outcomes; no extra return branch")
      ;; Lean F1 (LifecycleTurn.lean:244-248) asks only 0 < stepTokenCost on an
      ;; observed outcome: no cap. codex-28's `step_cost > 10 -> refused` must fail.
      (let [body (str/replace-first (or click-def "") #"^[^\n]*\n" "")]
        (is (= 1 (count (re-seq #"step_cost" body)))
            "click body uses step cost once (no alias, reversed or second test)")
        (is (re-find #"&& step_cost > 0 then \"observed\"" body)
            "that one use is step_cost > 0 on the observed attempt"))
      ;; codex-26 re-review: pin the whole decision, whitespace-normalised, so no
      ;; branch can be added through an existing argument.
      (is (= (str "let click = fun (phase, action, author, judge, step_cost) -> "
                  "if phase != \"verify\" then \"phase-return\" "
                  "else if action == \"return\" then \"request\" "
                  "else if action == \"attempt\" && author != judge && step_cost > 0 "
                  "then \"observed\" else \"refused\"")
             (str/replace (str/trim (or click-def "")) #"\s+" " "))
          "click is exactly the F1 decision: phase, return, attempt with distinct judge and positive cost")
      (is (seq calls) "the room applies click")
      (is (= (count calls) (count direct-fixtures))
          "every click use is a direct stream(click((...))) fixture binding; no wrapper gates it")
      (is (every? #(= 5 (count (str/split % #","))) calls)
          "every click application supplies exactly five arguments")
      (is (some (fn [[name args]]
                  (and (= "high_positive_cost" name)
                       (re-matches #"\"verify\", \"attempt\", \"author\", \"judge\", ([0-9]+)" args)
                       (<= 1000000
                           (parse-long (second (re-find #"([0-9]+)$" args))))))
                direct-fixtures)
          "a direct high-positive-cost attempt fixture exercises a cost of at least 1000000")
      (is (re-find
           #"(?s)high_positive_cost == Some\(\(\"nothing\", \"said-observed\", 1\)\)"
           room)
          "the high-positive-cost fixture is asserted observed")
      (is (not (re-find #"(?i)balance|budget|allowance|debit|remaining" room))
          "no token-account state under another name"))
    ;; codex-26 second re-review: a gate inside `stream` left click untouched.
    ;; Pin the reviewed room bytes here too, so a room edit needs a visible test
    ;; change as well as a crosswalk change.
    (is (= "54a0509bf6026ea6521fae76c5d011f7a0188f7ab106615fc1481c225f8435b0"
           ((ns-resolve 'check-hazel-lean-alignment 'sha256-bytes) (.getBytes ^String room "UTF-8"))
           (get-in entry [:hazel :sha256]))
        "room bytes are the reviewed F1 room")
    (is (= "8e1feb1b27193d5f8788f38452a1e6bd6bf7d03c"
           (get-in manifest [:lean :revision])))))

(defn check-v2-fixture [dir manifest]
  (let [fixture (str (fs/path dir "crosswalk.edn"))]
    (spit fixture (pr-str manifest))
    (let [{:keys [exit out err]} (shell/sh "bb" checker fixture)]
      (is (seq out) err)
      {:exit exit :report (edn/read-string out)})))

(deftest real-v2-crosswalk-and-rendering
  (let [tmp (fs/create-temp-dir {:prefix "hazel-crosswalk-v2-"})]
    (try
      (let [html (str (fs/path tmp "status.html"))
            hazel (str (fs/path tmp "status.hz"))
            {:keys [out err exit]} (shell/sh "bb" checker v2-path html hazel)
            report (edn/read-string out)
            manifest (edn/read-string (slurp v2-path))]
        (is (zero? exit) (str out err))
        (is (true? (:valid? report)))
        (is (true? (:revision-pins? report)))
        (is (= all-pins (:revision-pins report)))
        (is (= {} (:pin-errors report)))
        (is (= 15 (count (:entries report))))
        (is (= 93 (count (mapcat :declarations (:entries report)))))
        (doseq [kind (keys all-pins)
                :let [revision (get-in manifest [kind :revision])]]
          (is (str/includes? (slurp html) revision))
          (is (str/includes? (slurp hazel) revision)))
        (is (str/includes? (slurp hazel) "let snapshot_valid = true in"))
        (is (str/ends-with? (slurp hazel)
                            "(snapshot_valid, entry_count, hazel_pins_valid, lean_declarations_present, reductions_declared)\n")))
      (finally
        (fs/delete-tree tmp)))))

(deftest v2-refuses-drift-and-failed-pins
  (let [tmp (fs/create-temp-dir {:prefix "hazel-crosswalk-v2-"})
        manifest (edn/read-string (slurp v2-path))
        room-path [:entries 0 :hazel :path]
        sha-path [:entries 0 :hazel :sha256]
        declaration-path [:entries 0 :lean 0 :declarations 0]
        missing-declaration "XW2VPlantMissingDeclaration"]
    (try
      (doseq [[label bad expected]
              [["hash differs by one digit"
                (update-in manifest sha-path #(str (if (str/starts-with? % "0") "1" "0") (subs % 1)))
                :room-sha256-mismatch]
               ["room path absent at rooms revision"
                (assoc-in manifest room-path "XW2VPlantMissingRoom.hz")
                :room-not-found]
               ["rooms pin points at reachable engine commit, not the rooms commit"
                (update manifest :hazel-rooms merge (:hazel-engine manifest))
                :room-not-found]
               ["room path escapes root"
                (assoc-in manifest room-path "../../src/futon2/aif/construction.clj")
                :invalid-room-path]
               ["absolute room path"
                (assoc-in manifest room-path "/home/joe/code/futon2/holes/types/wm/wm-first-model-carrier-v1.hz")
                :invalid-room-path]]]
        (testing label
          (let [{:keys [exit report]} (check-v2-fixture tmp bad)]
            (is (= 1 exit))
            (is (false? (:valid? report)))
            (is (= all-pins (:revision-pins report)))
            (is (= expected (get-in report [:entries 0 :hazel-error]))))))
      (testing "unknown engine revision does not invalidate the independent rooms or Lean pin"
        (let [bad (assoc-in manifest [:hazel-engine :revision] (apply str (repeat 40 "0")))
              {:keys [exit report]} (check-v2-fixture tmp bad)
              hazel (str (fs/path tmp "invalid-status.hz"))
              html (str (fs/path tmp "invalid-status.html"))]
          (is (= 1 exit))
          (is (false? (:valid? report)))
          (is (false? (:revision-pins? report)))
          (is (= (assoc all-pins :hazel-engine false) (:revision-pins report)))
          (is (= {:hazel-engine :unreachable-revision} (:pin-errors report)))
          (is (every? :passes? (:entries report)))
          (is (= 1 (:exit (shell/sh "bb" checker (str (fs/path tmp "crosswalk.edn")) html hazel))))
          (is (str/includes? (slurp hazel) "let snapshot_valid = false in"))))
      (testing "missing and malformed pins are all diagnosed in one report"
        (let [bad (-> manifest (dissoc :lean)
                      (assoc-in [:hazel-engine :revision] "HEAD")
                      (assoc-in [:hazel-rooms :root] "../outside"))
              {:keys [exit report]} (check-v2-fixture tmp bad)]
          (is (= 1 exit))
          (is (false? (:valid? report)))
          (is (= {:lean false :hazel-engine false :hazel-rooms false} (:revision-pins report)))
          (is (= {:lean :missing-pin :hazel-engine :malformed-revision :hazel-rooms :malformed-root}
                 (:pin-errors report)))))
      (testing "Lean declaration missing from pinned source"
        (let [{:keys [exit report]} (check-v2-fixture tmp (assoc-in manifest declaration-path missing-declaration))
              declaration (get-in report [:entries 0 :declarations 0])]
          (is (= 1 exit))
          (is (false? (:valid? report)))
          (is (= all-pins (:revision-pins report)))
          (is (= missing-declaration (:declaration declaration)))
          (is (false? (:passes? declaration)))
          (is (= :declaration-not-found (:error declaration)))))
      (finally
        (fs/delete-tree tmp)))))

(let [{:keys [fail error]} (run-tests)]
  (System/exit (if (zero? (+ fail error)) 0 1)))
