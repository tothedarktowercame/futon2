(ns futon2.aif.wm.operator-answer
  "The operator's answer to a saved mission ending, between clicks."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.wm.cost-store :as ledger]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.whole-click :as whole]))

(defn write!
  "WholeClick.answerMachine at 58c9dbb474. Read the tables beside saved/
   under root. The answer changes only the selected save.
   The frame, not Lean, requires nonblank words and receipt, a natural
   trail index and a Boolean answer. The caller supplies the receipt.
   This function cannot identify the caller. An agent's answer on the
   operator's behalf is not the operator's answer."
  [root mission-id index words receipt can-now]
  (cond
    (not (and (string? words) (not (str/blank? words)))) {:status :refused :refusal :blank-words}
    (not (and (string? receipt) (not (str/blank? receipt)))) {:status :refused :refusal :blank-receipt}
    (not (and (integer? index) (<= 0 index))) {:status :refused :refusal :invalid-index}
    (not (boolean? can-now)) {:status :refused :refusal :invalid-answer}
    :else
    (let [directory (io/file (str root) "saved")
          disk (store/read-store directory)
          before (get-in disk [:saved mission-id])]
      (cond
        (:refusal disk) (assoc disk :status :refused)
        (nil? before) {:status :no-save}
        :else
        ;; The frame recovers an interrupted click before using the
        ;; machine's counts. WholeClick.answerMachine teaches neither table.
        (let [tables (ledger/start! root (:saved disk))]
          (if (:refusal tables)
            (assoc tables :status :refused)
            (let [input {:saved (:saved disk) :costs (:costs tables) :preferences (:preferences tables)}
                  result (whole/answer-machine input mission-id index words receipt can-now)
                  after (get-in result [:saved mission-id])]
              (cond
                (or (:refusal result) (= :refused (:status result))) (assoc result :status :refused)
                (= before after) {:status :not-answerable}
                :else
                (let [record {:kind :work :id mission-id :after after
                              :patterns (get-in disk [:patterns mission-id])}
                      written (store/write! directory disk {:record record})]
                  (if (:refusal written)
                    (assoc written :status :refused)
                    (assoc written :restored (get (peek (:trail after)) 5))))))))))))
