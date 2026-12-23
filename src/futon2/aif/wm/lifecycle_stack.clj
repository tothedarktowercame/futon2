(ns futon2.aif.wm.lifecycle-stack
  "BUILD-4: derive the exact lower handed-D vector from the retained upper
  linked row of the bound slot.

  Offline projection only.  No upper policy selection, no ascent, no second
  independently rounded lower D, and no live-run lookup: every input is a
  prepared, pinned value supplied by the caller.  The derivation is exact
  rational arithmetic; `futon2.aif.kinds.stack/project` coerces to double and
  is deliberately not used.

  TRUSTED INPUT BOUNDARY (claude-72 ruling, review round 1 item 4): the gate
  takes the ALREADY-PROJECTED truth masses of each active slot's linked row,
  bound by that row's pin.  The projection from the raw candidate/outcome
  indexing is supplied by the caller — a later composition step, not this
  gate — and this gate does NOT validate raw candidate/outcome indexing.
  Identity attachment is by pin only: each active slot's row pin is checked
  against an independently supplied expected pin, and the enacted action's
  pin against an independently supplied expected enacted pin.  The output
  schema :wm/lower-handoff-v1 is the version of the OUTPUT only; the input
  :schema/id is checked against the expected request schema.

  Lean authority (mathlib4 darktower 934c6822794404e08aad04f1901595f67e1cf626):
  - LifecycleUpper.lean:159-164 `toLowerState`: weight 1 at
    (outcome truth, notProbed), leak at each of the other three slice states,
    each row divided by 1+3*leak.
  - LifecycleUpper.lean:227-248 `linkRowsSum`, `toLowerState_pos`.
  - LifecycleUpper.lean:370-377 `upperLink`: the one-kind descent from
    indexed upper outcomes to indexed slice states.
  - OutsideKindRecordTol.lean:160-169 `Record.ValidWithin`: active means
    t <= stop; precisely those slots have lower records and handed rows.
  - LifecycleAnswerRuleRec.lean:34-43 `TypedStepsRec.chosen` binds slot 1
    only; 65-96 `handed_descent`, `incoming_matches_trial`,
    `before_of_exact_descent`: same retained row/lower record/slot, linked
    (not outside) mass, one exact D for this offline projection.  Exact
    descent is claimed only for this prepared fixture gate, not for arbitrary
    valid Lean records.
  - OutsideKindRecordOfRun.lean:563-568 `assemble_b_stop_zero`: no enacted
    action at stop zero; lower slot zero is still active.

  Review ruling (claude-67, 2026-12-23, option (b)): the slot-0 focus is a
  recorded input.  No acceptance or refusal is attached to it, and no
  'slot 0 works on the previous trial's last choice' check is encoded:
  LifecycleUpper.lean:55-62 lists that provenance as open.  The slot-0 ROW
  PIN is a separate obligation and is checked."
  (:require [futon2.aif.action-identity :as identity]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema
  "Version of this gate's OUTPUT only."
  :wm/lower-handoff-v1)

(def request-schema :wm/lower-handoff-request-v1)

(def declared-leak
  "The declared leak of the base lock (LOCK-A0-A3.md); the public gate
  accepts exactly this value as an exact integer/ratio."
  1/256)

(def state-order
  "The packet's DECLARED state encoding:
  [holds/probed, holds/not-probed, fails/probed, fails/not-probed].
  This is the declared interface encoding, not derived from the unordered
  Finset.univ literal at LifecycleUpper.lean:229-231 (upperLink:370-377
  goes through stateEquiv)."
  [:holds-probed :holds-not-probed :fails-probed :fails-not-probed])

(defn- refusal [reason & [detail]]
  (merge {:status :refused :reason reason} detail))

(defn- exact-number?
  "Exact rational domain only: integers and ratios.  BigDecimal and doubles
  are excluded (review round 1, item 3)."
  [x]
  (or (integer? x) (ratio? x)))

(defn- link-row
  "The toLowerState row for one outcome truth at exact rational LEAK:
  weight 1 at (truth, not-probed), LEAK at each other state, all over
  1+3*LEAK.  State order is STATE-ORDER.  Private helper; the public gate
  fixes LEAK at DECLARED-LEAK."
  [leak truth]
  (let [den (+ 1 (* 3 leak))
        target (case truth
                 :holds 1
                 :fails 3
                 nil)]
    (when target
      (mapv (fn [i] (/ (if (= i target) 1 leak) den))
            (range (count state-order))))))

(defn- descend
  "Exact linked descent: sum over outcomes of mass * toLowerState row.
  MASSES maps :holds/:fails to an exact mass and must sum to exactly 1."
  [leak masses]
  (reduce (fn [acc [truth mass]]
            (mapv + acc (mapv (fn [cell] (* mass cell)) (link-row leak truth))))
          (vec (repeat (count state-order) 0))
          masses))

(defn- valid-row?
  "A complete indexed linked row: exact (integer/ratio) masses over
  :holds/:fails only, each nonnegative, summing to exactly 1, carrying a
  string pin."
  [row]
  (and (map? row)
       (string? (:pin row))
       (map? (:masses row))
       (every? #{:holds :fails} (keys (:masses row)))
       (seq (:masses row))
       (every? (fn [m] (and (exact-number? m) (not (neg? m)))) (vals (:masses row)))
       (= 1 (reduce + 0 (vals (:masses row))))))

(defn- residual-for [candidates focus]
  (some (fn [{:keys [index residual]}] (when (= index focus) residual))
        candidates))

(defn derive-lower-handoff
  "Derive the exact lower handed-D vectors of a prepared upper record from
  its retained upper linked rows.

  REQUEST keys:
  :schema/id             must be :wm/lower-handoff-request-v1
  :stop                  0 or 1 (Fin 2 horizon); active slots are 0..stop
  :leak                  must equal the declared leak 1/256 exactly
  :candidates            [{:index i :residual \"r\"}] candidate numbering pins
  :enacted               {:slot 1 :candidate c :pin p} the retained upper
                         action; required when slot 1 is active, forbidden
                         at stop zero
  :expected-enacted-pin  independently supplied expected pin of :enacted
  :slots                 [{:slot t :focus f :row {:pin p :masses m}}] the
                         bound slots; :focus is the recorded focus (slot 0:
                         taken as a recorded input per the claude-67 ruling;
                         slot 1: must equal the retained enacted candidate)
  :expected-row-pins     {t pin} independently supplied expected row pin for
                         EVERY active slot
  :retained-lower-d      {t [d0 d1 d2 d3]} optional retained lower D per
                         slot; when supplied, the derived exact D must equal
                         it cell by cell (a normalized marginal without the
                         positive probe cells does not)

  Returns {:status :derived :handoffs {t {:d [...] :focus f :residual r
  :row-pin p}}} with exact rational cells, or {:status :refused :reason ...}.
  No upper publication claim is attached: :publishes-upper? is false."
  [request]
  (let [{:keys [stop leak candidates enacted slots expected-row-pins
                retained-lower-d expected-enacted-pin]} request
        by-slot (into {} (map (fn [s] [(:slot s) s])) slots)
        active (when (nat-int? stop) (range (inc stop)))
        candidate-indices (set (map :index candidates))]
    (cond
      (not= request-schema (:schema/id request))
      (refusal :unexpected-schema {:schema/id (:schema/id request)})

      (not (and (nat-int? stop) (<= stop 1)))
      (refusal :unsupported-stop {:stop stop :supported #{0 1}})

      (not (and (exact-number? leak) (= declared-leak leak)))
      (refusal :undeclared-leak {:leak leak :declared declared-leak})

      (not= (count slots) (count by-slot))
      (refusal :malformed-request {:field :slots :detail :duplicate-slot})

      (some (fn [t] (not (and (nat-int? t) (<= t 1)))) (keys by-slot))
      (refusal :slot-out-of-domain
               {:slots (vec (remove (fn [t] (and (nat-int? t) (<= 0 t 1)))
                                    (keys by-slot)))})

      (some (fn [t] (> t stop)) (keys by-slot))
      (refusal :surplus-poststop-slot
               {:slots (vec (filter (fn [t] (> t stop)) (keys by-slot)))
                :stop stop})

      (and (zero? stop) (some? enacted))
      (refusal :enacted-at-stop-zero
               {:detail "assemble_b_stop_zero: no enacted action at stop zero"})

      (some (fn [t] (not (contains? by-slot t))) active)
      (refusal :missing-active-slot
               {:missing (vec (remove (fn [t] (contains? by-slot t)) active))
                :stop stop})

      (some (fn [t] (not (valid-row? (get-in by-slot [t :row])))) active)
      (refusal :malformed-row
               {:slots (vec (remove (fn [t] (valid-row? (get-in by-slot [t :row])))
                                    active))})

      ;; Fail closed on any index outside the declared candidate map; never
      ;; derive with a nil residual (review round 1, item 4).
      (or (some (fn [t] (not (contains? candidate-indices
                                        (:focus (get by-slot t)))))
                active)
          (and (some? enacted)
               (not (contains? candidate-indices (:candidate enacted)))))
      (refusal :unknown-candidate
               {:slot-focuses (into {} (map (fn [t] [t (:focus (get by-slot t))])
                                            active))
                :enacted-candidate (:candidate enacted)})

      ;; TypedStepsRec.chosen binds slot 1 only: the slot-1 focus must be the
      ;; retained upper action.  Slot 0's focus is a recorded input and is
      ;; never checked here (claude-67 ruling, 2026-12-23).
      (and (contains? by-slot 1)
           (or (nil? enacted)
               (not= 1 (:slot enacted))
               (not= (:focus (get by-slot 1)) (:candidate enacted))))
      (refusal :reselected-focus
               {:slot 1
                :recorded-focus (:focus (get by-slot 1))
                :retained-candidate (:candidate enacted)})

      ;; Pin authority must cover EVERY active slot independently (M07).
      (some (fn [t] (not (string? (get expected-row-pins t)))) active)
      (refusal :missing-row-pin-authority
               {:missing (vec (remove (fn [t] (string? (get expected-row-pins t)))
                                      active))})

      (some (fn [t] (not= (get expected-row-pins t)
                          (get-in by-slot [t :row :pin])))
            active)
      (refusal :stale-row-pin
               {:mismatches
                (into {}
                      (comp (remove (fn [t]
                                      (= (get expected-row-pins t)
                                         (get-in by-slot [t :row :pin]))))
                            (map (fn [t] [t {:expected (get expected-row-pins t)
                                             :actual (get-in by-slot [t :row :pin])}])))
                      active)})

      ;; The enacted pin is checked against an independently supplied
      ;; expectation; it is never ignored.  The expectation itself must
      ;; exist: an absent authority never certifies (M07-class gap).
      (and (contains? by-slot 1)
           (not (string? expected-enacted-pin)))
      (refusal :missing-enacted-pin-authority
               {:expected expected-enacted-pin})

      (and (contains? by-slot 1)
           (not= expected-enacted-pin (:pin enacted)))
      (refusal :stale-enacted-pin
               {:expected expected-enacted-pin
                :actual (:pin enacted)})

      :else
      (let [derived (into {}
                          (map (fn [t]
                                 (let [{:keys [focus row]} (get by-slot t)]
                                   [t {:d (descend leak (:masses row))
                                       :focus focus
                                       :residual (residual-for candidates focus)
                                       :row-pin (:pin row)}])))
                          active)
            mismatch (some (fn [[t retained]]
                             (let [d (get-in derived [t :d])]
                               (when (not= retained d)
                                 {:slot t :retained retained :derived d})))
                           retained-lower-d)]
        (if mismatch
          ;; A retained D that keeps only the marginal (normalized, holds
          ;; total preserved, probe cells zeroed) is not the exact descent.
          (refusal :normalized-only-handoff mismatch)
          {:status :derived
           :schema/id schema
           :stop stop
           :leak leak
           :state-order state-order
           :handoffs derived
           :publishes-upper? false
           :handoff-digest
           (identity/digest {:schema/id schema
                             :stop stop
                             :leak leak
                             :handoffs derived})})))))
