(ns futon2.aif.wm.operator-answer
  "The operator's answer to a saved mission ending, between clicks."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [futon2.aif.wm.cost-store :as ledger]
            [futon2.aif.wm.lifecycle-naming :as naming]
            [futon2.aif.wm.occasion-log :as occasions]
            [futon2.aif.wm.occasion-store :as occasion-store]
            [futon2.aif.wm.saved-name :as saved-name]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.whole-click :as whole])
  (:import [java.time Instant]))

(defn- answered-save [input mission-id index words receipt can-now purpose row]
  (if purpose
    (naming/answer-purpose row (get-in input [:saved mission-id]) index words receipt)
    (let [result (whole/answer-machine input mission-id index words receipt can-now)]
      (if (or (:refusal result) (= :refused (:status result)))
        result
        (get-in result [:saved mission-id])))))

(defn- record-help! [root mission-id trail result]
  (let [readback (occasion-store/read-occasion root mission-id)]
    (cond
      (get readback :missing) result
      (get readback :refusal) (assoc result :occasion-refusal (get readback :refusal))
      :else
      (let [before (get readback :value)
            now (Instant/now)
            ;; Same epoch nanoseconds as cost-store's click directory instants.
            date (+' (*' (.getEpochSecond now) 1000000000) (.getNano now))
            scanned (occasions/after-operator-answers before trail (get before :trail) date)]
        (cond
          (= :refused (get scanned :status)) (assoc result :occasion-refusal (get scanned :reason))
          (= (get before :trail) (get scanned :trail)) result
          :else
          (let [value (assoc (get scanned :state) :trail (get scanned :trail))
                written (occasion-store/write-occasion! root mission-id before value)]
            (if (get written :refusal)
              (assoc result :occasion-refusal (get written :refusal))
              result)))))))

(defn write!
  "WholeClick.answerMachine at 58c9dbb474 and WholeClickNaming.answerPurpose
   at d05413fffe. Use the tables beside saved/ under root. A yes to a
   purpose return also needs row, the mission's original field row.
   The frame requires nonblank words and receipt, a natural trail index
   and a Boolean answer. The caller supplies the receipt and row.
   This function cannot identify the caller. An agent's answer on the
   operator's behalf is not the operator's answer."
  [root mission-id index words receipt can-now row]
  (cond
    (not (and (string? words) (not (str/blank? words)))) {:status :refused :refusal :blank-words}
    (not (and (string? receipt) (not (str/blank? receipt)))) {:status :refused :refusal :blank-receipt}
    (not (and (integer? index) (<= 0 index))) {:status :refused :refusal :invalid-index}
    (not (boolean? can-now)) {:status :refused :refusal :invalid-answer}
    :else
    (let [directory (io/file (str root) "saved")
          disk (store/read-store directory)
          before (get-in disk [:saved mission-id])
          purpose (when (and before can-now (not (:refusal disk)))
                    (saved-name/purpose-at before index))]
      (cond
        (:refusal disk) (assoc disk :status :refused)
        (nil? before) {:status :no-save}
        (= :refused (:status purpose)) purpose
        ;; The frame can refuse a missing file row before publishing any
        ;; recovered tables. The naming rule itself uses the supplied row.
        (and purpose (not (map? row))) {:status :refused :refusal :mission-row}
        :else
        ;; The frame recovers an interrupted click before using the
        ;; machine's counts. WholeClick.answerMachine teaches neither table.
        (let [tables (ledger/start! root (:saved disk))]
          (if (:refusal tables)
            (assoc tables :status :refused)
            (let [input {:saved (:saved disk) :costs (:costs tables) :preferences (:preferences tables)}
                  after (answered-save input mission-id index words receipt can-now purpose row)]
              (cond
                (or (:refusal after) (= :refused (:status after))) (assoc after :status :refused)
                (= before after) {:status :not-answerable}
                :else
                (let [record {:kind :work :id mission-id :after after
                              :patterns (get-in disk [:patterns mission-id])}
                      written (store/write! directory disk {:record record})]
                  (if (:refusal written)
                    (assoc written :status :refused)
                    (record-help! root mission-id (get after :trail)
                                  (assoc written :restored (get (peek (:trail after)) 5)))))))))))))
