(ns futon2.aif.want-ticket-preparation
  "The ticket-preparation producer on the want path: one pure policy.

  Readiness is assessed durably by the offline refresh
  (ticket-readiness/refresh-one!); this namespace is the consumer half the
  deleted outer selector used to provide. It reads the suitable preparation
  row the refresh wrote (ticket-readiness/suitable-section over the manifest
  and the current readiness inputs) and turns it into a genuine want cascade,
  so a picked ticket whose increment is preparation enters the want menu as
  its own scored policy — a separate increment, never a rival implementation
  policy over the same ticket.

  Pure: no reader call, nothing written. The cascade's score and precedence
  are computed by the same ports the runner's validate-want-score! re-runs —
  want-cascade-acceptance/score for the recorded :G and
  want-reading-policies/precedence for the action's :precedence — so an entry
  bound from this policy passes that validation by construction. Nothing here
  copies their arithmetic.

  What validate-want-score! (full_loop_runner.clj) compares, and how this
  policy passes by construction:
  - (:controller-score entry) against (:G (want-acceptance/score (:action
    entry) test-history)): the action carries exactly the :id and :nodes this
    policy scored, so the recomputation returns this policy's :score's :G;
  - (:precedence (:action entry)) against (want-reading-policies/precedence
    {:id :nodes} (:target action) test-history): the action's :precedence is
    this policy's call to that very function over the same :id, :nodes,
    :target and history."
  (:require [futon2.aif.row-id :as row-id]
            [futon2.aif.ticket-readiness :as ticket-readiness]
            [futon2.aif.want-cascade-acceptance :as want-acceptance]
            [futon2.aif.want-reading-policies :as want-reading-policies]))

(def schema :wm/want-ticket-preparation-v1)

(defn- refuse [kind details]
  (merge {:schema schema :status :refused :kind kind} details))

(defn want-row-id
  "The row-id of one increment-want row: row-id/row-id of the target and the
  want's printed form. The want lives in the readiness manifest, not in a
  file of checkbox rows, so its row-id is derived, not read off a line."
  [target increment-want]
  (row-id/row-id target (pr-str increment-want)))

(defn- malformed-reason
  "Why ROW cannot be turned into a located preparation want, or nil: the
  increment-want is not a non-empty vector, or the locator is not a C3
  contract-path locator."
  [row]
  (let [want (:increment-want row)
        locator (:increment-locator row)]
    (cond
      (not (and (vector? want) (seq want))) :increment-want-not-a-vector
      (not (map? locator)) :increment-locator-absent
      (not= :C3 (:check locator)) :increment-locator-not-c3
      (not (and (string? (:path locator)) (seq (:path locator))))
      :increment-locator-path-absent
      :else nil)))

(defn preparation-row
  "The one suitable :preparation row naming TICKET (:id), as
  preparation-policy reads it: {:status :ok :row <the suitable-section item>},
  or the typed refusal preparation-policy returns for it
  (:duplicate-preparation-rows, :no-suitable-row, :row-for-another-ticket,
  :malformed-row). INPUTS needs only :current-inputs and :contact-resolver.
  The runner's ticket-preparation seam reads it before recruitment, so the
  seam and the policy share one reading of the manifest."
  [ticket manifest inputs]
  (let [target (:id ticket)
        section (ticket-readiness/suitable-section
                 manifest (or (:current-inputs inputs) {})
                 (:contact-resolver inputs))
        items (:items section)
        mine (filter #(= target (:ticket-id %)) items)
        preparation-rows (filterv #(= :preparation (:increment %)) mine)
        row (first preparation-rows)
        in-manifest? (boolean (some #(= target (:ticket-id %)) (:entries manifest)))]
    (cond
      ;; Two suitable preparation rows for one ticket: which one the click
      ;; prepares is not decided by manifest order (claude-11 review of
      ;; build 1, 2026-12-12).
      (< 1 (count preparation-rows))
      (refuse :duplicate-preparation-rows
              {:ticket-id target
               :rows (mapv #(select-keys % [:increment-id :source-pin :assessment-pin])
                           preparation-rows)})

      (nil? row)
      (if (and (not in-manifest?) (seq items))
        (refuse :row-for-another-ticket
                {:ticket-id target :rows (mapv :ticket-id items)})
        (refuse :no-suitable-row {:ticket-id target}))

      (malformed-reason row)
      (refuse :malformed-row
              {:ticket-id target :reason (malformed-reason row)})

      :else {:status :ok :row row})))

(defn preparation-policy
  "TICKET is {:id .. :source ..}. MANIFEST is a ticket-readiness manifest map
  (ticket-readiness/read-manifest's result). INPUTS:

    :current-inputs   ticket-id -> readiness inputs, keyed as
                      ticket-readiness/suitable-section expects;
    :contact-resolver (optional) job-id -> retained contact job, the
                      authoritative-contact port of suitable-section;
    :regularities     the patterns recruited to author the preparation
                      contract, one cascade node each (recruitment itself is
                      the seam's, not this namespace's);
    :test-history     pattern -> {:stood n :refuted m}, as the acceptance
                      scorer reads it.

  With a suitable preparation row for the ticket, returns the scored policy:

    {:status :ok
     :cascade {:id .. :nodes [{:row-id .. :pattern ..} ..]}
     :score <want-cascade-acceptance/score of that cascade>
     :precedence <want-reading-policies/precedence of it for the target>
     :action {:kind :want-cascade :id .. :nodes .. :target ticket-id
              :precedence .. :source-pin ..
              :want [increment-want]
              :observation-locators {increment-want increment-locator}
              :ticket-readiness <the suitable row>}}

  The action carries :ticket-readiness and :observation-locators so the
  runner's dormant preparation consumers (measurement admission and
  ticket-readiness/qualify-preparation-run) fire unchanged.

  Otherwise a typed refusal {:status :refused :kind ..}:

    :duplicate-preparation-rows — two or more suitable :preparation rows name
                              this ticket (each row's :increment-id,
                              :source-pin and :assessment-pin under :rows);
    :no-suitable-row        — no suitable :preparation row names this ticket
                              (including an empty suitable section, and a
                              suitable row whose increment is not preparation);
    :row-for-another-ticket — the manifest holds no entry for this ticket,
                              but the suitable section names other tickets;
    :malformed-row          — the matching row's increment-want or locator
                              cannot bound a located want (reason under
                              :reason)."
  [ticket manifest inputs]
  (let [target (:id ticket)
        found (preparation-row ticket manifest inputs)]
    (if-not (= :ok (:status found))
      found
      (let [row (:row found)
            want (:increment-want row)
            rid (want-row-id target want)
            nodes (vec (map (fn [pattern] {:row-id rid :pattern pattern})
                            (:regularities inputs)))
            cascade {:id (row-id/cascade-id target [rid]) :nodes nodes}
            test-history (or (:test-history inputs) {})
            score (want-acceptance/score cascade test-history)
            precedence (want-reading-policies/precedence
                        cascade target test-history)]
        {:schema schema
         :status :ok
         :ticket-id target
         :cascade cascade
         :score score
         :precedence precedence
         :action {:kind :want-cascade
                  :id (:id cascade)
                  :nodes nodes
                  :target target
                  :precedence precedence
                  :source-pin (:source-pin row)
                  :want [want]
                  :observation-locators {want (:increment-locator row)}
                  :ticket-readiness row}}))))
