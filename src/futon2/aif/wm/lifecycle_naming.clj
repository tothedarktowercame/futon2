(ns futon2.aif.wm.lifecycle-naming
  "The single naming turn in WholeClickNaming. The caller supplies its reply."
  (:require [futon2.aif.wm.lifecycle-click :as click]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-skim :as skim]
            [futon2.aif.wm.saved-name :as name]))

(defn- nonblank? [words]
  {:pre []}
  (and (string? words) (not (skim/lean-blank? words))))

(defn- reviewed? [input saved view answer]
  {:pre [(map? input) (map? saved) (map? view)]}
  (let [reading (:text input)
        passage (:passage answer)
        start (get-in passage [:span :start-byte])
        end (get-in passage [:span :end-byte])]
    (and (= :none (:benefits input))
         (= (:id input) (get-in saved [:mission :entry :id]))
         (nil? (get-in saved [:mission :entry :link]))
         (= reading (:reading passage))
         (= (:content-sha256 reading) (:text-hash view))
         (integer? start) (integer? end) (<= 0 start) (< start end)
         (<= end (skim/utf8-size (:text view)))
         (click/independent-seats? (:proposer answer) (:judge answer))
         (nonblank? (:benefit answer))
         (nonblank? (:receipt answer)))))

(defn accepts?
  "WholeClickNaming.accepts. Test a judgment on the given save."
  [input saved view answer]
  {:pre [(map? input) (map? saved) (map? view) (map? answer)
         (string? (:text view))]}
  (and (= :stated (:verdict answer)) (reviewed? input saved view answer)))

(defn- with-link [saved link]
  {:pre [(map? saved)]}
  (let [mission (:mission saved)]
    (assoc saved :mission (assoc mission :entry (assoc (:entry mission) :link link)))))

(defn- judged-entry [input saved view answer hash]
  {:pre [(map? input) (map? saved) (map? view)]}
  (let [checked (boolean (reviewed? input saved view answer))]
    [:naming {:kind :judged :answer answer :reviewed checked :asked-hash hash
              :accepted (and checked (= :stated (:verdict answer)))}]))

(defn- finding-entry [input view reply]
  {:pre [(map? input) (map? view)]}
  (let [reading (:reading reply)]
    (when (and (= (:text input) reading)
               (= (:content-sha256 reading) (:text-hash view))
               (nonblank? (:proposer reply)) (nonblank? (:receipt reply)))
      [:naming {:kind :none-stated :reading reading
                :proposer (:proposer reply) :receipt (:receipt reply)}])))

(defn- close-turn [saved entry repeated?]
  {:pre [(map? saved)]}
  (let [data (second entry)
        accepted (true? (:accepted data))
        last-save (if entry
                    (click/append-passive
                     (if accepted (with-link saved [:single (get-in data [:answer :benefit])]) saved)
                     entry)
                    saved)
        finding (= :none-stated (:kind data))
        closed (cond
                 finding (click/append-return last-save name/purpose false)
                 accepted last-save
                 :else (click/append-passive
                        last-save [:length-reached 1 false false []
                                   (click/previous-bare? (:trail last-save))]))]
    {:answer entry :last last-save :closed (cost/persisted closed)
     :why (cond
            (or accepted finding) nil
            repeated? :repeat-name
            (and (true? (:reviewed data)) (= :not-stated (get-in data [:answer :verdict]))) :not-stated
            :else :fault)}))

(defn turn
  "WholeClickNaming.asked and Turn.closed. Every naming turn clears the
   old link, including a lapsed one. Only acceptance supplies a link."
  [input saved view proposal]
  {:pre [(map? input) (map? saved) (map? view)
         (string? (get-in input [:text :content-sha256])) (string? (:text view))
         (or (nil? proposal) (vector? proposal))]}
  (let [hash (get-in input [:text :content-sha256])
        barred (name/refused-on saved hash)
        tag (first proposal)
        reply (second proposal)]
    (if (= :refused (:status barred))
      barred
      (let [repeated? (and (contains? #{:propose :repeat-name} tag)
                           (contains? (set barred) (:benefit reply)))]
        (if (and (= :repeat-name tag) (not repeated?))
          {:refusal :not-barred}
          (let [unnamed (with-link saved nil)
                entry (case tag
                        :propose (when-not repeated? (judged-entry input unnamed view reply hash))
                        :none-stated (finding-entry input view reply)
                        nil)
                checked (when entry (name/refused-on (click/append-passive unnamed entry) hash))]
            (if (= :refused (:status checked))
              checked
              (close-turn unnamed entry repeated?))))))))

(defn answer-purpose
  "WholeClickNaming.answerPurpose. The file's own row determines whether
   this operator answer can supply the mission's benefit."
  [row saved index words receipt]
  {:pre [(map? row) (or (nil? saved) (map? saved)) (integer? index) (<= 0 index)
         (string? words) (string? receipt)]}
  (let [allowed (when saved (name/can-name? row saved index words receipt))]
    (cond
      (= :refused (:status allowed)) allowed
      allowed (let [result (click/restore saved name/purpose)]
                (if (:refusal result)
                  result
                  (with-link (click/append-passive
                              (:saved result) [:operator-answer index words receipt true (:restored result)])
                             [:single words])))
      :else saved)))
