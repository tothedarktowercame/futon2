(ns futon2.aif.kinds.operational-certificate-test
  (:require [clojure.test :refer [deftest is]]
            [wm-operational-certificate :as certificate]))

(defn pin [name]
  {:path (str "evidence/" name)
   :sha256 (apply str (repeat 64 (first name)))})

(deftest generated-certificate-pins-provenance-and-honest-scope
  (let [source (doto (java.io.File/createTempFile "wm-operational" ".edn")
                 (spit "{:fixture true}"))
        manifest {:run/id "run-1" :click/id "click-1"
                  :model-pin "model" :roster-pin "roster"
                  :artifacts {:record (pin "r") :verdict (pin "v")
                              :transcript (pin "i")}
                  :compilation {:history/id "history-1" :db-ref (pin "d")
                                :command "wm-click" :started-at "start"
                                :ended-at "end" :state :success :exit-code 0
                                :git-commit "commit"}
                  :captures [{:surface :emacs/wm :moment :after :status :captured
                              :ref (pin "p")}]
                  :operator-events [{:seq 0 :type :authorize :intent :approve
                                     :at "before" :turn-ref (pin "t")}]}
        text (certificate/render (.getPath source) manifest)]
    (is (.contains text "GENERATED FILE - DO NOT EDIT"))
    (is (.contains text "set_option maxRecDepth 100000 in"))
    (is (.contains text "SCOPE: certifies operational evidence completeness only"))
    (is (.contains text "run-id: run-1"))
    (is (.contains text "theorem operationalEvidenceValid : click.Valid := by decide"))
    (is (.contains text "#print axioms operationalEvidenceValid"))))
