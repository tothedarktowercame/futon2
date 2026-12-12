;; The one change Joe asked for first, as its own small project: a lemma that
;; war-machine-reconstruction (wm-defproject.clj) depends on.  Written 2026-12-12 by
;; claude-15 from Joe's words that day: "the main change I intended was to change the way
;; in which patterns and cascades were represented ... if that one change could be carried
;; out ... a micro bounded project".
;;
;; Same editing rules as wm-defproject.clj: a value is a keyword, a number, a sha, a path
;; or ONE sentence; :status is :met, :open or :not-traced; :met names its :evidence.
;; Data, read with clojure.edn; nothing evaluates it.

(defproject fitted-cascade-on-the-click
  "A click scores and runs a cascade of patterns fitted to the selected work: each pattern
a square, squares joined where one makes what another needs, the want a set of tokens the
squares' THENs name, and G computed on that fitted family."

  ;; The representation, in Joe's readings as the Lean draft records them
  ;; (mathlib4 DarkTower/WarMachine/FittedSquarePattern.lean, FittedPolicyG.lean, 2026-12-05).
  :representation
  {:pattern "a square fitted to this work: IF and HOWEVER are two conditions that both hold, BECAUSE is the regularity, THEN is what it yields"
   :cascade "fitted squares joined when one's THEN makes a token another needs; no token has two makers and the joins have no cycle"
   :want    "a set of tokens, each among the tokens some square's THEN makes"
   :score   "G of the fitted family by the one score scoreCascadeCoN; an unfitted or cyclic family is refused, not scored"}

  ;; The shape, as worked out with Joe on 2026-12-12 (evening).  It refines :representation;
  ;; where the two differ, this is the later statement.
  :shape
  {:pattern  "a square with four corners (IF, HOWEVER, BECAUSE, THEN); its parameters are implicit: whatever its corners can be fitted to"
   :double-square "the pattern's four parts, each paired with a set of particulars from the work at hand"
   :corner-sources
   {:situation "a particular that no pattern produced: a fact about the work or the world"
    :meeting   "a particular that is in another square's fitted THEN"
    :mixed     "one corner may hold both; a meeting need not supply everything the corner holds"}
   :meeting  "the THEN of one square used in a different corner (IF, HOWEVER or BECAUSE) of another; never ground to ground"
   :sameness {:three-things "the same particular serves both squares; mechanical, by identity"
              :four-things  "two particulars judged to correspond; a judgement, recorded with who made it"}
   :tension  {:from-another-square "two arriving quantities oppose each other"
              :from-the-situation  "the square answers a limit of the world it runs in"}
   :repetition "one turn is ordered; the cascade repeats, and some THENs are used in the next turn (state, and what was learned)"
   :nesting  "the outer loop selects a task and the inner loop carries it out; they are the same squares, differing only in which patterns they look up; the inner turn is the outer turn's act"
   :free-choice "a parameter with several possible values gives several fitted squares from one pattern: candidates, to be scored"
   :drawn-at "wip/aif-cascade-squares.html (futon2 scripts/aif_cascade_squares.py)"}

  ;; What the click does today instead (read from docstrings and the checklist, not traced
  ;; through a run): a cascade is a connected piece of the graph of recruited patterns and
  ;; the mission rows they were recruited for, and its score is a closed-form acceptance chance.
  :today
  {:cascade-is "futon2.aif.want-cascade: patterns joined by the rows they share"
   :score-is   "futon2.aif.want-cascade-acceptance/score: a cascade is accepted when each row has one pattern that stands"
   :squares    "four-part squares are authored per occurrence (occurrence-square-authoring) and checked before G, but nothing reads their parts to join or score"
   :checklist-verdict {:module "DarkTower.WarMachine.FittedSquarePattern" :verdict :old-path
                       :says "nothing on the click builds ifHolds, howeverHolds, yields, spoiledBy or inEffect from a fitted square"}}

  :have                      ; built already, off the click
  [{:what :lean-fitted-square   :where "mathlib4 DarkTower/WarMachine/FittedSquarePattern.lean"
    :state "draft for Joe's reading since 2026-12-05; its header says nothing is built on it"}
   {:what :lean-fitted-policy-g :where "mathlib4 DarkTower/WarMachine/FittedPolicyG.lean"
    :state "draft for Joe's reading since 2026-12-05; G_fitted, G_unfitted, G_cyclic"}
   {:what :worked-example       :where "futon2 holes/labs/E-interpret-at-the-click/stop_5a_glued_squares.clj, stop_5a2_scored.clj"
    :state "glues and scores the squares of one mission (M-typed-memories), 2026-12-05, as a lab script"}
   {:what :gluing               :where "futon3c src/futon3c/diagramprover/causal/open_theory.clj"
    :state "joins along shared names; refuses a second maker or a cycle"}
   {:what :score-port           :where "futon2.aif.cascade-coapply-g"
    :state "the Clojure port of scoreCascadeCoN"}
   {:what :squares-per-occurrence :where "futon2.aif.occurrence-square-registry"
    :state "on the click path"}]

  ;; Seven pieces, frozen.  A finding made on the way goes on :open-list, not here.
  :pieces
  [{:n 1 :do "Joe reads the two Lean drafts and accepts or corrects them" :who :joe :kind :ruling
    :done-when "each draft header is replaced by accepted, with the date"}
   {:n 2 :do "one function builds a fitted square (ifHolds howeverHolds yields spoiledBy inEffect) from an occurrence square" :kind :clojure :needs [1]
    :done-when "a test builds the squares of the worked example and equals its recorded squares"}
   {:n 3 :do "join the fitted squares of one mission through the existing gluing" :kind :clojure :needs [2]
    :done-when "tests built from the bad input: a token with two makers is refused; a cycle is refused"}
   {:n 4 :do "refuse a want token that no THEN makes" :kind :clojure :needs [3]
    :done-when "a test with one unnamed want token gets the refusal by name"}
   {:n 5 :do "G of the fitted family through the existing score port; refuse an unfitted family" :kind :clojure :needs [3]
    :done-when "the worked example's recorded G values are reproduced; a pattern with no square is refused, not scored"}
   {:n 6 :do "the click's want choice reads piece 5's G" :kind :clojure :needs [4 5 :ruling-a]
    :done-when "a test click's record names the fitted family it scored, and a run-time check compares the executed cascade with it"}
   {:n 7 :do "the checklist entry for FittedSquarePattern is read against the click again" :kind :review :needs [6]
    :done-when "its verdict is no longer :old-path"}]

  ;; Joe's, before piece 6.  Pieces 1 to 5 do not wait on it.
  :rulings
  [{:id :ruling-a
    :question "does the fitted family replace the row-joined cascade and its acceptance score at the want choice, or is it scored beside them for a stated number of clicks first"
    :why "the acceptance score carries a ruling of 2026-12-04 (D1, acceptance per row), one day before the fitted-policy reading of 2026-12-05"}]

  :not-in-this-project
  [:where-in-effect-chances-come-from     ; left open on purpose in the Lean draft
   :learning-from-click-outcomes          ; R12, R8
   :the-task-choice                       ; R14, R6, R15: which mission, not which cascade
   :the-failing-test-list]

  :open-list []

  :provenance
  {:read-by-claude-15
   ["FittedSquarePattern.lean lines 1-75 and FittedPolicyG.lean lines 1-30 (headers and the first structure)"
    "docstrings of want_cascade, want_execution, want_cascade_acceptance, occurrence_square_registry"
    "wm-r-checklist.edn, the FittedSquarePattern entry"
    "git log of the two Lean files (three commits, all 2026-12-05)"]
   :not-checked
   ["the worked example was not run; its recorded squares and G values are assumed to be in the two .edn files beside it"
    "whether open_theory.clj and cascade-coapply-g take the worked example's shapes unchanged; pieces 3 and 5 may need an adapter"
    "the :today description beyond docstrings and the checklist's own note"
    "whether the representation Joe means is exactly the 2026-12-05 drafts; piece 1 is where he says"]})
