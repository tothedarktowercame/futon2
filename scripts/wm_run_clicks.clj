;; Up to COUNT clicks of the new War Machine on the live field, one after another,
;; run by hand in its own JVM. One briefing page is written at the end:
;;   clojure -M scripts/wm_run_clicks.clj ROOT COUNT FITTER JUDGE WORKER WORK-JUDGE [LIBRARY [LISTER]]
;; If the process died, make the page from what the run wrote, without a new click:
;;   clojure -M scripts/wm_run_clicks.clj ROOT --briefing START
;; LIBRARY is a copy of futon3/library, made for this run, as in wm_one_click.clj.
;; The field is read, never written. Everything the run writes is under ROOT.
;; Each worker commits on a branch in a worktree; nothing is pushed or merged.
;; Rehearsals only. Several unattended clicks wait for layer 1's skim (claude-67,
;; 2026-12-31 23:27 UTC) and for Joe's word.
(require '[futon2.aif.wm.click-run :as runs]
         '[futon2.aif.wm.mission-inputs :as inputs])

(defn- stop [code message]
  (println message)
  (System/exit code))

(let [[root n fitter judge worker work-judge library lister & more] *command-line-args*
      again? (= "--briefing" n)
      real (.toPath (.getCanonicalFile (java.io.File. (str (System/getProperty "user.home") "/storage/wm"))))]
  (when (if again? (or (nil? fitter) judge) (or (nil? work-judge) more))
    (stop 2 (str "usage: wm_run_clicks.clj ROOT COUNT FITTER JUDGE WORKER WORK-JUDGE [LIBRARY [LISTER]]\n"
                 "       wm_run_clicks.clj ROOT --briefing START")))
  ;; The real store waits for Joe's word, passed on by claude-67.
  (when (.startsWith (.toPath (.getCanonicalFile (java.io.File. root))) real)
    (stop 3 "refused: the real store waits for Joe's word"))
  (when (and library (not (.isDirectory (java.io.File. library))))
    (stop 4 "refused: no such library directory"))
  (let [result (if again?
                 (runs/briefing! root fitter {:paths inputs/live-paths})
                 (runs/run! (cond-> {:library-root library :count (parse-long n)
                                     :root root :paths inputs/live-paths :fitter fitter :judge judge
                                     :worker worker :work-judge work-judge}
                              lister (assoc :lister lister))))]
    (if (:path result)
      (println (str (:text result) "\n\n" (:path result)))
      (prn result))))
(shutdown-agents)
