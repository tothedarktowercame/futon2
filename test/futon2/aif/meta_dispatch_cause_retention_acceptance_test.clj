(ns futon2.aif.meta-dispatch-cause-retention-acceptance-test
  "Acceptance pin for injury/ad038c4804bdd146142db0a9ac74dfe42a863e52.

  The injury: at stage :ticket-readiness-refresh an Agency dispatch came back
  HTTP 500 wrapping the futon1b busy read (503, body text 'futon1b busy (HTTP
  503): the read was not served'). The body is not JSON, so it parses to a
  {:raw ...} fallback, and the production dispatch/selection failure records
  retained ZERO typed causes (causes total-count 0 in the injury record):
  the busy evidence was silently dropped on classification. This test drives
  the real selection entrypoint futon2.aif.full-loop-runner/strategic-selection!
  against a real local HTTP server (com.sun.net.httpserver — a genuine socket
  server, not a stubbed production seam) that returns exactly the injured
  response, and requires that every retained attempt cause carries the
  downstream-busy evidence. On injured code the attempt summaries retain only
  {:attempt .. :status 500 :error ..} and drop the body, so the pin fails;
  after repair each retained cause carries the busy body (or an equivalent
  typed downstream-busy cause containing it), so the pin passes.

  Uses only the production functions named in the bound diagnosis's
  :production-functions: strategic-selection! (selection entrypoint),
  futon2.aif.wm.loop-node-exercise/require-complete! (required loop node
  evaluator), futon2.aif.meta-self-heal-production/route! (terminal routing
  entrypoint). No production seam is stubbed; the only injected value is the
  documented :strategic-selection-sleep-fn option (retry delay elision, a
  timing option, not a dependency) so the retry ladder runs fast.

  strategic-selection! and the test that drove it were removed with the
  judge path (PC-R2' (b1)); the loop-node and terminal-routing pins remain."
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.loop-node-exercise :as loop-node]
            [futon2.aif.meta-self-heal-production :as production]))

(deftest loop-node-evaluation-and-terminal-routing-pins
  ;; The decision the failed selection leaves behind must still be annotated
  ;; by the real loop-node evaluator, so the failure is attributable to a
  ;; measured node state, not an unmeasured one.
  (let [annotated (loop-node/require-complete! {:selection-certificate {}})
        receipt (get-in annotated [:selection-certificate :loop-node-exercise])]
    (is (map? receipt))
    (is (contains? receipt :status)
        "the loop-node exercise receipt records its completeness status"))
  ;; Terminal routing: with no active durable injury (ledger absent under a
  ;; temp root), the terminal routing entrypoint must return nil — the busy
  ;; read routes back to ordinary selection, never a dedicated META route.
  (let [absent (str (System/getProperty "java.io.tmpdir")
                    "/wm-ad038c4804-absent-ledger-" (gensym) ".edn")]
    (is (nil? (production/route! {:meta-injury-ledger-path absent})))))
