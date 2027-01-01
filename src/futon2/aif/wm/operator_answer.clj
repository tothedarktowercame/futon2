(ns futon2.aif.wm.operator-answer
  "The operator's answer to a saved mission ending, between clicks."
  (:require [clojure.string :as str]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.saved-store :as store]))

(defn write!
  "WholeClick.answerStore at 164c727567. Change only the selected save.
   The frame, not Lean, requires nonblank words and receipt, a natural
   trail index and a Boolean answer. The caller supplies the receipt.
   This function cannot identify the caller. An agent's answer on the
   operator's behalf is not the operator's answer."
  [directory mission-id index words receipt can-now]
  (cond
    (not (and (string? words) (not (str/blank? words)))) {:status :refused :refusal :blank-words}
    (not (and (string? receipt) (not (str/blank? receipt)))) {:status :refused :refusal :blank-receipt}
    (not (and (integer? index) (<= 0 index))) {:status :refused :refusal :invalid-index}
    (not (boolean? can-now)) {:status :refused :refusal :invalid-answer}
    :else
    (let [disk (store/read-store directory)
          before (get-in disk [:saved mission-id])]
      (cond
        (:refusal disk) (assoc disk :status :refused)
        (nil? before) {:status :no-save}
        :else
        (let [after (lifecycle/answer before index words receipt can-now)]
          (cond
            (:refusal after) (assoc after :status :refused)
            (= before after) {:status :not-answerable}
            :else
            (let [record {:kind :work :id mission-id :after after
                          :patterns (get-in disk [:patterns mission-id])}
                  written (store/write! directory disk {:record record})]
              (if (:refusal written)
                (assoc written :status :refused)
                (assoc written :restored (get (peek (:trail after)) 5))))))))))
