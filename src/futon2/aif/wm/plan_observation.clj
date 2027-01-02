(ns futon2.aif.wm.plan-observation
  "Pure situated plan observations on supplied inputs. The build phase
  tracks hand-over. The snapshot contains the start and partial build.")

(def partial-start
  "CascadeBuild.start (CascadeBuild.lean:183)."
  {:squares #{} :joinings #{} :phase :building :last nil})

(defn step
  "CascadeBuild.step (CascadeBuild.lean:185–214). A move is [:add-square i],
  [:add-joining j] or [:hand-over]. After hand-over any move ends the build."
  [[move id] partial]
  (if (= :building (:phase partial))
    (case move
      :add-square (-> partial (assoc :squares (conj (get partial :squares) id)) (assoc :last id))
      :add-joining (-> partial (assoc :joinings (conj (get partial :joinings) id)) (assoc :last nil))
      :hand-over (assoc partial :phase :just-handed :last nil))
    (assoc partial :phase :done :last nil)))

(defn fit-due?
  "Readers.fitA (CascadeBuild.lean:644–649) reads the last added square."
  [partial]
  (some? (:last partial)))

(defn review-due?
  "Readers.reviewA (CascadeBuild.lean:656–659) reads the handed build."
  [partial]
  (= :just-handed (:phase partial)))

(def ^:private verdicts #{:fits :does-not :could-not-say})

(defn observation
  "Construct SituatedOpenOutcome from a set of fact IDs, a Partial and two
  optional Verdicts (CascadeBuildSituatedOutcome.lean:19–24). For fitA and
  reviewA, a missing due verdict has dueMass none = 0. A supplied verdict
  when nothing is due has noneDueMass (some v) = 0 (CascadeBuild.lean:599–607).
  An unknown tag lies outside Verdict. :could-not-say is a present verdict."
  [start partial fit review]
  (let [fit-due (fit-due? partial)
        review-due (review-due? partial)
        reason (cond
                 (and fit-due (nil? fit)) :missing-fit
                 (and review-due (nil? review)) :missing-review
                 (and (not fit-due) (some? fit)) :unexpected-fit
                 (and (not review-due) (some? review)) :unexpected-review
                 (and fit-due (not (contains? verdicts fit))) :invalid-fit
                 (and review-due (not (contains? verdicts review))) :invalid-review)]
    (if reason
      {:status :refused :reason reason}
      {:snapshot [start partial] :fit fit :review review})))

(defn- verdict-mass [due? reader state verdict]
  (cond
    (not due?) (if (nil? verdict) 1 0)
    (nil? verdict) 0
    :else (get (reader state) verdict 0)))

(defn situated-open-a
  "Readers.situatedOpenA (CascadeBuildSituatedOutcome.lean:30–36).
  State has :start and :partial alongside its latent fields. The supplied
  :fit and :review functions each map state to a verdict-to-mass map.
  Evaluate the snapshot indicator and both optional verdict channels."
  [{fit-reader :fit review-reader :review} {:keys [start partial] :as state}
   {:keys [snapshot fit review]}]
  (if (= snapshot [start partial])
    (*' (verdict-mass (fit-due? partial) fit-reader state fit)
        (verdict-mass (review-due? partial) review-reader state review))
    0))
