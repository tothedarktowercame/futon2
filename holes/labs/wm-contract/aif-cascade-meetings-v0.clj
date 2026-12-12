;; The twenty short active-inference patterns read as squares that meet at corners.
;; A first pass by claude-15 with Joe, 2026-12-12, for correction.  Staging ground only:
;; nothing reads this file.  Data, read with clojure.edn.
;;
;; Source of the squares: futon3/library/cascade-live/twenty-by-three.md (four lines each;
;; P1 and B1 are Joe's own words, the other eighteen are claude-27's compressions).
;;
;; The rule (Joe, 2026-12-12, and the four records of 2026-11-03): a meeting is the THEN of
;; one square used as a different corner (IF, HOWEVER or BECAUSE) of another.  Squares never
;; share a ground.  Squares with no meeting are co-applied, not ordered.
;;
;; These are meetings between the PATTERN halves only: nothing here is fitted to data, so
;; every one is a judgement that two differently worded parts speak of the same thing.
;; :support says how far the two texts carry that judgement:
;;   :firm   the receiving corner names what the THEN yields
;;   :loose  the receiving corner is about it without naming it
;; :reading is always :claude-15 until Joe corrects or accepts an entry.

{:schema :wm/aif-cascade-meetings-v0

 :squares        ; code, R-number, the blend in a few words
 {P1 [R2  "structured observations"]        P2 [R7  "a stated weight per channel"]
  P3 [R10 "a tick counts only if it changes something"]
  P4 [R20 "fixed checks at each boundary"]
  B1 [R1  "a track record of what finishes and what works"]
  B2 [R3  "the belief moved by the weighted error"]
  B3 [R8  "one number for surprise"]        B4 [R17 "unsupported structure pruned"]
  E1 [R4  "forecast and step call the same dynamics"]
  E2 [R5  "a score computed from named terms"]
  E3 [R19 "stated preferences"]             E4 [R13 "sequences scored over a horizon"]
  E5 [R15 "each level its own quantities, and how they couple"]
  S1 [R6  "a bounded set of cascades to choose from"]
  S2 [R11 "the shared budget checked before committing"]
  S3 [R14 "firmness inferred from outcomes (F against G)"]
  A1 [R16 "a witness written outside, read next"]
  A2 [R9  "only evidence the maker could not have made"]
  A3 [R12 "consistency kept apart from witnessed outcomes"]
  A4 [R18 "each quantity checked against its definition"]}

 :meetings
 [;; perceiving
  {:from P1 :to B2 :type [:then :if]      :support :firm
   :on "the structured observation is the observation that arrives"}
  {:from A2 :to P2 :type [:then :if]      :support :loose
   :on "evidence its maker could not have made is what makes one source more reliable than another"}
  {:from B2 :to B3 :type [:then :if]      :support :firm
   :on "moving the belief by the error is what produces a tick's errors"}
  {:from B2 :to P4 :type [:then :however] :support :firm
   :on "the belief update is the thing that could explain an impossible state away"}
  {:from B2 :to B1 :type [:then :because] :support :loose
   :on "a belief that can be surprised is how concrete successes and failures get learned from"}
  ;; scoring
  {:from B1 :to E1 :type [:then :if]      :support :loose
   :on "the track record is what predictions of an option's result start from"}
  {:from S1 :to E2 :type [:then :if]      :support :firm
   :on "the bounded set of cascades is the options that each receive a score"}
  {:from S1 :to E3 :type [:then :if]      :support :firm
   :on "the same options are the ones compared"}
  {:from E1 :to E4 :type [:then :if]      :support :loose
   :on "one shared dynamics is what lets more than the next step be scored"}
  {:from E2 :to A4 :type [:then :however] :support :firm
   :on "a named term is a name that can claim more than the computation delivers"}
  ;; choosing
  {:from E2 :to S3 :type [:then :if]      :support :firm
   :on "the scores are the scores that can be wrong"}
  {:from B3 :to S3 :type [:then :however] :support :loose
   :on "surprise per course is how outcomes contradict or confirm the scores"}
  {:from S3 :to A1 :type [:then :if]      :support :loose
   :on "a commitment made is the loop that has to close"}
  ;; learning
  {:from A1 :to A3 :type [:then :because] :support :loose
   :on "a witness outside is dear evidence; the model's own agreement is cheap"}
  {:from A3 :to B4 :type [:then :if]      :support :loose
   :on "witnessed outcomes are the counts that accumulate"}
  ;; B4 -> S1 is not here: with it the list had a cycle (S3 A1 A3 B4 S1 E2 S3), found by
  ;; the mechanical check on the first draft.  It is a meeting across clicks; see :findings.
  ]

 ;; What the first pass found, beyond the list.
 :findings
 [{:id :loop-not-cascade
   :says "Two meetings close the loop.  Inside one click each would make a cycle, and a cascade has none; so each is a meeting between this click's cascade and a later one's."
   :meetings [{:from A1 :to P1 :type [:then :if] :across :clicks
               :on "the witness the act leaves is the next click's observation"}
              {:from B4 :to S1 :type [:then :however] :across :slower-loop :support :loose
               :on "structure pruned away from the run is part of what bounds a later choice"}]}
  {:id :two-levels-one-cascade
   :says "E5's own BECAUSE names two meetings between an outer copy and an inner copy of the same squares: the slow loop sets the target, the fast loop reports what happened."
   :meetings [{:from [outer S3] :to [inner E3] :type [:then :if]  :on "the task chosen outside is what is wanted inside"}
              {:from [inner A1] :to [outer P1] :type [:then :if]  :on "the witness the inner act leaves is the outer loop's observation"}]}
  {:id :then-names-another-then
   :says "Three THENs use what another square yields without any corner of their own naming it, so by the rule there is no meeting to record."
   :cases [{:square B2 :uses P2 :text "weighted by the channel"}
           {:square E2 :uses E3 :text "named terms (risk is measured against the preferences)"}
           {:square S3 :uses B3 :text "F, the free energy of each course"}]
   :remedy "the receiving square's IF or HOWEVER would have to name it; that is an edit to the pattern, and Joe's to make or refuse"}
  {:id :unmet
   :says "No meeting found into or out of P3, S2, E5 as single squares; S2 and P3 read as conditions on the whole run, E5 as the statement that there are two copies."}]

 ;; Second pass, 2026-12-12: start from the theory's own wiring instead of the pattern texts.
 ;; Source: the harness figure on hyperreal.enterprises/about.html (harness.html, drawn by
 ;; futon7/scripts/harness-figure.bb from p4ng/empirics-futon/aif-lean-dag.edn, p4ng 68b8fd2).
 ;; 43 drawn wires carry 53 quantities among 17 connected boxes.  As drawn it has cycles, so
 ;; it is not a cascade.  It becomes one (checked by topological sort) under two readings,
 ;; both claude-15's, neither yet checked against the Lean or the literature:
 :theory-wiring-as-cascade
 {:cross-to-the-next-step      ; a meeting between this step's cascade and the next one's
  [[R16 R1 "u"] [R16 R2 "u"] [R16 R2 "world"] [R3 R1 "s-next"]
   [R17 R6 "E"] [R17 SCAN "a-conc"] [R7 R17 "wc"] [R7 R4 "rates"]]
  :boxes-that-are-two-squares
  [{:box R4 :as [{:square "the model"    :yields ["A" "B"]}
                 {:square "the rollout"  :takes ["mu" "pi" "r" "T" "interp"] :yields ["Q-o-pi"]}]
    :note "the short pattern E1 already says this: one model, two callers"}
   {:box R6 :as [{:square "the candidates" :takes ["interp"] :yields ["pi" "r"]}
                 {:square "the posterior"  :takes ["G" "F-pi" "E" "tau"] :yields ["Q-pi"]}]
    :note "the short patterns S1 (a bounded set) and S3 (how firmly to commit) are these two"}]
  :without-the-split :still-cyclic
  :order-within-one-step
  [R13 R14 R19 "R4 the model" CTAU-CLASS CTAU-TOKEN R2 R1 "R6 the candidates" SCAN R3a
   "R4 the rollout" R8 R7 R5 R3 "R6 the posterior" R16 R17]
  :not-shown "that these eight wires and two splits are the only way to remove the cycles"
  :against-the-first-pass {:meetings 15 :same-direction-as-a-wire 3 :opposite 3 :no-wire 9}}

 :not-done
 ["no square is fitted to data: these are pattern halves only"
  "the long forms in futon3/library/aif were not read; a long form may name what a short form's corner leaves out"
  "nothing was glued or scored"]}
