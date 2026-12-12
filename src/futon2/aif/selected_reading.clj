(ns futon2.aif.selected-reading
  "The pinned pattern library root for selected-policy readings.

  This namespace once built and validated the Q5 step 3a selected-reading
  request (codex-68 ruling, option (a)): prompt, request, validate and
  discharge-status. Its runtime builder was removed with the judge
  (708a2bbc1, cefd6f64f) and nothing called them, so they were deleted.
  default-library-root stays: cascade-decision reads it. The request and
  receipt schemas live in reading-interpretation-debt, whose own checks
  still use them."
  (:require [futon2.aif.load-identity :as load-identity]
            [futon2.data-paths :as data-paths]))

(load-identity/register! *ns* *file*)

(defn default-library-root
  "Same isolation rule as occurrence-square-registry/default-library-root:
   the pinned pattern library follows the serving code root, never a
   hard-coded canonical checkout (repair wm-click-loop-repair-d2550457)."
  []
  (data-paths/code-path "futon3" "library"))
