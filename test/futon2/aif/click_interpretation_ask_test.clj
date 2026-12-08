(ns futon2.aif.click-interpretation-ask-test
  "What the run record keeps under :interpretation-ask. The click's own
  interpretation ask (PROOF-2b, wm.click-ask) is retired (item 15): it fired
  when the judge's decision abstained :no-admitted-interpretation and ended
  the click, and the judge's choice is now discarded (aif-readings-cell), so
  that cannot happen. The reading step after selection reads the mission on
  every want click, and the run record leads to that exchange under
  [:want-selection :after-selection :recruitment]
  (want-after-selection-click-test). retained-interpretation-ask stays: it
  writes the typed \"no ask\" on every record, and it still carries a record
  found on the sorry cell."
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runner :as runner]))

(deftest completed-selection-records-interpretation-ask-as-inapplicable
  (is (= {:status :not-applicable
          :reason :selection-complete-no-ask-required}
         (#'runner/retained-interpretation-ask
          {:checkpoints {:selection {:judgment {}}}})))
  (is (= {:published true :request-id "request-1"}
         (#'runner/retained-interpretation-ask
          {:checkpoints {:selection {:sorry {:interpretation-ask
                                             {:published true
                                              :request-id "request-1"}}}}}))))
