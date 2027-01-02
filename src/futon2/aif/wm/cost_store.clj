(ns futon2.aif.wm.cost-store
  "One cost table per root. WholeClick.machineAt at 10cdf1a1fb specifies
   the table, while the frame places it beside saved/ and clicks/."
  (:require [clojure.java.io :as io]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.saved-store :as store]))

(defn read-costs [root]
  (store/read-checked (io/file (str root) "costs.edn") cost/table-error))

(defn write-costs! [root previous table]
  (store/write-checked! root "costs.edn" previous table cost/table-error))
