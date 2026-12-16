(ns futon2.aif.wm.operator-brief
  "Named operator surface joining generated decisions and qualified build
  state for one occasion."
  (:require [futon2.aif.load-identity :as load-identity]
            [futon2.aif.wm.qualified-build-state :as build-state]
            [futon2.aif.wm.run-brief :as decisions]))

(load-identity/register! *ns* *file*)

(defn produce
  "Load both run-owned ledgers and render them only when their latest occasion
  identities agree. Returns typed errors unchanged; never combines state from
  different runs."
  [decision-ledger-path build-state-ledger-path]
  (let [decision-ledger (decisions/load-ledger decision-ledger-path)
        state-ledger (build-state/load-ledger build-state-ledger-path)]
    (cond
      (= :wm/run-brief-error-v1 (:schema decision-ledger)) decision-ledger
      (= :wm/qualified-build-state-error-v1 (:schema state-ledger)) state-ledger
      :else
      (let [latest (->> (:occasions decision-ledger)
                        (sort-by :occasion/seq) last :occasion/id)]
        (if (not= latest (:occasion/id state-ledger))
          {:schema :wm/operator-brief-error-v1
           :kind :occasion-mismatch
           :decision-occasion latest
           :build-state-occasion (:occasion/id state-ledger)}
          {:schema :wm/operator-brief-v1
           :occasion/id latest
           :text (str (decisions/render-brief decision-ledger)
                      "\n" (build-state/render state-ledger))})))))

(defn -main [& args]
  (if (not= 2 (count args))
    (do (binding [*out* *err*]
          (println "usage: clojure -M:wm-run-brief DECISION-LEDGER BUILD-STATE-LEDGER"))
        (System/exit 2))
    (let [result (apply produce args)]
      (if-let [text (:text result)]
        (print text)
        (do (binding [*out* *err*] (prn result))
            (System/exit 1))))))
