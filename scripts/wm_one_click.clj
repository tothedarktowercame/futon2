;; One click of the new War Machine on the live field, run by hand in its own JVM:
;;   clojure -M scripts/wm_one_click.clj ROOT FITTER JUDGE WORKER WORK-JUDGE [LIBRARY]
;; LIBRARY is a copy of futon3/library, made for this run. A pattern the click has
;; written goes there. Without it, or with the live library, the click ends when it
;; needs a new pattern: futon3/library waits for Joe's word.
;; The field is read, never written. Everything the click writes is under ROOT.
;; The worker commits on a branch in a worktree; nothing is pushed or merged.
(require '[futon2.aif.wm.click-entry :as entry]
         '[futon2.aif.wm.mission-inputs :as inputs])

(let [[root fitter judge worker work-judge library & more] *command-line-args*
      real (.toPath (.getCanonicalFile (java.io.File. (str (System/getProperty "user.home") "/storage/wm"))))]
  (when (or (nil? work-judge) more)
    (println "usage: wm_one_click.clj ROOT FITTER JUDGE WORKER WORK-JUDGE [LIBRARY]")
    (System/exit 2))
  ;; The real store waits for Joe's word, passed on by claude-67.
  (when (.startsWith (.toPath (.getCanonicalFile (java.io.File. root))) real)
    (println "refused: the real store waits for Joe's word")
    (System/exit 3))
  (when (and library (not (.isDirectory (java.io.File. library))))
    (println "refused: no such library directory")
    (System/exit 4))
  (prn (entry/click! {:library-root library
                      :root root :paths inputs/live-paths :fitter fitter :judge judge
                      :worker worker :work-judge work-judge})))
(shutdown-agents)
