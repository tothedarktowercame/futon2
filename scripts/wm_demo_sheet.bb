#!/usr/bin/env bb

(ns wm-demo-sheet
  "Render one Morning Brief item's feature card as a read-only demo packet.

  Step classification is deliberately lexical and never executes a step.
  A step is :prose when its action contains a <...> placeholder, contains
  `...`, or does not begin (after an optional leading `cd DIRECTORY &&`)
  with an executable-looking word followed by arguments.  Uncertain steps are
  :prose.  All other steps are :command."
  (:require [babashka.fs :as fs]
            [clojure.edn :as edn]
            [clojure.pprint :as pp]
            [clojure.string :as str]))

(def repo-root
  (some-> (fs/file *file*) fs/canonicalize fs/parent fs/parent str))

(defn absent [reason]
  {:absent reason})

(defn present-or [value reason]
  (if (and (some? value)
           (not (and (string? value) (str/blank? value))))
    value
    (absent reason)))

(defn split-step [step]
  (let [marker " -> "
        at (str/index-of step marker)]
    (if (some? at)
      [(subs step 0 at) (subs step (+ at (count marker)))]
      [step (absent :step-names-no-expectation)])))

(defn step-where [action]
  ;; Only a leading `cd` says where to run.  An absolute path among the
  ;; arguments is a file the step reads, not the directory to run it in
  ;; (review of 4dadd7409: `rm -rf /tmp/x` read as "Where: /tmp/x").
  (if-let [[_ path] (re-find #"^\s*cd\s+(\S+?)(?:\s*&&|\s*;|\s*$)" action)]
    path
    (absent :step-names-no-directory)))

(defn step-kind [action]
  ;; The first word must be a program on PATH or a path to one; `fs/which`
  ;; looks the name up and runs nothing.  A parenthetical remark in words,
  ;; such as "(in mathlib4)", marks a sentence, not a command.
  (let [command (str/replace action #"^\s*cd\s+\S+\s*(?:&&|;)\s*" "")
        command (str/replace command #"^(?:[A-Z_][A-Z0-9_]*=\S+\s+)+" "")
        word (first (str/split (str/trim command) #"\s+"))]
    (if (or (str/includes? action "<")
            (str/includes? action ">")
            (str/includes? action "...")
            (re-find #"\((?:in|on|at|see|from)\s[^)]*\)" action)
            (not (re-find #"^[A-Za-z0-9._/-]+\s+\S+" command))
            (not (or (str/includes? word "/") (fs/which word))))
      :prose
      :command)))

(defn step-map [n step]
  (let [[action expectation] (split-step step)]
    {:n n
     :do action
     :expect expectation
     :kind (step-kind action)
     :where (step-where action)
     :question "Does what you see match? y/n"}))

(defn selected-action [item]
  (get-in item [:selection-review :selected-action]))

(defn reading [item]
  (let [action (selected-action item)
        wants (or (:selected-wants item) (:want action))
        locators (:observation-locators action)
        source (:mission-want-source action)]
    (if (and (seq wants) (map? locators))
      (mapv (fn [want]
              (let [locator (or (get locators [(:selected-target item) want])
                                (some (fn [[[_ token] value]]
                                        (when (= token want) value))
                                      locators))]
                {:want want
                 :decl (present-or (:decl locator) :want-declaration-not-recorded)
                 :source {:repo (present-or (:repo source) :source-repo-not-recorded)
                          :path (present-or (:path source) :source-path-not-recorded)
                          :digest (present-or (:sha256 source) :source-digest-not-recorded)}}))
            wants)
      (absent :specification-reading-not-recorded))))

(defn sheet [item]
  (let [card (:feature-card item)]
    {:item-id (present-or (:attempt-id item) :item-id-not-recorded)
     :click-id (present-or (:click-id item) :click-id-not-recorded)
     :run-id (present-or (:run-id item) :run-id-not-recorded)
     :commit (present-or (:commit item) :commit-not-recorded)
     :reading (reading item)
     :built (present-or (:built card) :built-not-recorded)
     :want-coverage (present-or (:want-coverage card) :want-coverage-not-recorded)
     :steps (mapv step-map (range 1 (inc (count (:things-to-try card))))
                  (:things-to-try card))
     :answer (absent :not-yet-answered)}))

(defn display [value]
  (if (and (map? value) (:absent value))
    (str "not recorded (" (name (:absent value)) ")")
    (str value)))

(defn render-reading [reading-value]
  (if (and (map? reading-value) (:absent reading-value))
    (str "  " (display reading-value) "\n")
    (apply str
           (for [{:keys [want decl source]} reading-value]
             (str "  " want "\n"
                  "    " (display decl) "\n"
                  "    source: " (display (:repo source)) " / "
                  (display (:path source)) " / " (display (:digest source)) "\n")))))

(defn render-text [packet]
  (str "WAR MACHINE DEMO SHEET\n"
       "Item: " (display (:item-id packet)) "\n"
       "Click: " (display (:click-id packet)) "\n"
       "Run: " (display (:run-id packet)) "\n"
       "Commit: " (display (:commit packet)) "\n\n"
       "HOW THE SPECIFICATION WAS READ\n"
       (render-reading (:reading packet)) "\n"
       "WHAT WAS BUILT\n"
       (display (:built packet)) "\n"
       "Want coverage: " (display (:want-coverage packet)) "\n\n"
       "THINGS TO TRY\n"
       (when (empty? (:steps packet))
         "The card lists no steps, so there is nothing to try.\n\n")
       (apply str
              (for [{:keys [n kind] action :do expectation :expect location :where
                     question :question} (:steps packet)]
                (str n ". " action "\n"
                     "   Kind: " (if (= kind :prose)
                                   "a description, not a command you can paste"
                                   "command") "\n"
                     "   Where: " (if (and (map? location) (:absent location))
                                    "the step does not say where to run this"
                                    location) "\n"
                     "   Expect: " (display expectation) "\n"
                     "   " question "\n\n")))
       "Answer: not yet answered\n"))

(defn parse-args [args]
  (loop [remaining args opts {}]
    (if (empty? remaining)
      opts
      (let [[arg value & more] remaining]
        (cond
          (= arg "--out") (recur more (assoc opts :out value))
          (= arg "--items-root") (recur more (assoc opts :items-root value))
          (:item-id opts) (throw (ex-info (str "Unexpected argument: " arg) {}))
          :else (recur (cons value more) (assoc opts :item-id arg)))))))

(defn write-sheet! [{:keys [item-id out items-root]}]
  (when (or (str/blank? item-id) (str/blank? out))
    (throw (ex-info "Usage: wm_demo_sheet.bb <item-id> --out <directory>" {})))
  (let [root (or items-root (str (fs/path repo-root "data/wm-morning-brief/items")))
        item-path (fs/path root (str item-id ".edn"))]
    (when-not (fs/regular-file? item-path)
      (throw (ex-info (str item-id ": Morning Brief item not found") {})))
    (let [item (edn/read-string (slurp (str item-path)))]
      (when-not (map? (:feature-card item))
        (throw (ex-info (str item-id ": no feature card") {})))
      (let [packet (sheet item)
            out-dir (fs/path out)]
        (fs/create-dirs out-dir)
        (spit (str (fs/path out-dir "demo-sheet.edn"))
              (with-out-str (pp/pprint packet)))
        (spit (str (fs/path out-dir "demo-sheet.txt")) (render-text packet))
        {:out (str out-dir) :steps (count (:steps packet))}))))

(defn -main [& args]
  (try
    (let [{:keys [out steps]} (write-sheet! (parse-args args))]
      (println (str "Wrote " out " (" steps " steps)")))
    (catch Exception e
      (binding [*out* *err*]
        (println (ex-message e)))
      (System/exit 1))))

(when (= *file* (System/getProperty "babashka.file"))
  (apply -main *command-line-args*))
