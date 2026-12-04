;; Command-line PUR. Not a namespace: loading this file runs the command and exits,
;; so the logic lives in futon2.aif.pattern-use, which is safe to require.
(require '[futon2.aif.pattern-use :as pattern-use])
(let [{:keys [exit result usage]} (pattern-use/command *command-line-args*)]
  (println (or (some-> result pr-str) usage))
  (System/exit exit))
