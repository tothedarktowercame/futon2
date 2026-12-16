(ns futon2.aif.wm-profile-certificate
  "Deterministic Lean certificate source for one checked WM profile carrier.

  The generated theorem covers the exact three-layer trace and the recorded
  task/cascade/action identity joins.  It deliberately does not certify the
  rational AIF tables; that remains the whole-run certificate residual."
  (:require [cheshire.core :as json]
            [clojure.string :as str]
            [futon2.aif.action-identity :as identity]
            [futon2.aif.wm-profile :as profile]))

(defn- lean-string [x]
  (json/generate-string (str x)))

(defn render
  [run-id click-id carrier]
  (let [checked (profile/check carrier)]
    (when-not (:valid? checked)
      (throw (ex-info "Cannot certify an invalid WM profile carrier"
                      {:kind :wm-profile-certificate/invalid-carrier
                       :check checked})))
    (let [digest (identity/digest carrier)
          task (get-in carrier [:task :selected])
          planning-task (get-in carrier [:planning :task])
          action-task (get-in carrier [:action :task])
          cascade (get-in carrier [:planning :selected-cascade])
          action-cascade (get-in carrier [:action :cascade])
          policy (get-in carrier [:action :selected-policy])
          generated (sort-by str (get-in carrier [:action :generated-policies]))]
      (str "import DarkTower.WarMachine.ActiveInferenceProfile\n\n"
           "/- GENERATED FILE -- DO NOT EDIT\n"
           "run-id: " run-id "\nclick-id: " click-id
           "\ncarrier-sha256: " digest
           "\nSCOPE: exact layer order and recorded identity coupling only; "
           "rational AIF tables and provenance bytes are not certified here. -/\n\n"
           "namespace DarkTower.WarMachine.GeneratedProfileCertificate\n\n"
           "open DarkTower.WarMachine\n\n"
           "def carrierDigest : String := " (lean-string digest) "\n"
           "def taskId : String := " (lean-string task) "\n"
           "def planningTaskId : String := " (lean-string planning-task) "\n"
           "def actionTaskId : String := " (lean-string action-task) "\n"
           "def cascadeId : String := " (lean-string cascade) "\n"
           "def actionCascadeId : String := " (lean-string action-cascade) "\n"
           "def selectedPolicy : String := " (lean-string policy) "\n"
           "def generatedPolicies : List String := ["
           (str/join ", " (map lean-string generated)) "]\n\n"
           "theorem exactLayerTrace : LayerTrace.Conforming "
           "[.taskSelection, .cascadeConstruction, .actionSelection] := by decide\n"
           "theorem taskCoupling : taskId = planningTaskId ∧ planningTaskId = actionTaskId := by decide\n"
           "theorem cascadeCoupling : cascadeId = actionCascadeId := by decide\n"
           "theorem selectedPolicyGenerated : selectedPolicy ∈ generatedPolicies := by decide\n\n"
           "#print axioms exactLayerTrace\n"
           "#print axioms taskCoupling\n"
           "#print axioms cascadeCoupling\n"
           "#print axioms selectedPolicyGenerated\n\n"
           "end DarkTower.WarMachine.GeneratedProfileCertificate\n"))))
