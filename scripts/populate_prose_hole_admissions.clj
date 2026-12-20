(ns populate-prose-hole-admissions
  (:require [futon2.aif.prose-hole-admission :as admission]))

(defn- usage! []
  (binding [*out* *err*]
    (println "usage: clojure -M scripts/populate_prose_hole_admissions.clj LEDGER EVENTS AUTHOR REVIEWER RECORD..."))
  (System/exit 2))

(let [[ledger events author reviewer & records] *command-line-args*]
  (when (or (some nil? [ledger events author reviewer]) (empty? records))
    (usage!))
  (let [at (str (java.time.Instant/now))
        results (mapcat
                 (fn [path]
                   (admission/populate-proposal!
                    (admission/read-proposal path)
                    {:ledger-path ledger :event-path events
                     :author author :reviewer reviewer
                     :checker-revision "wm/prose-hole-admission/1"
                     :observed-at at}))
                 records)
        frequencies (frequencies (map :outcome results))]
    (prn {:schema :wm/prose-hole-test-population-summary-v1
          :records (count records) :residuals (count results)
          :outcomes frequencies :ledger ledger :events events})))
