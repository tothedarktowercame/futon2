;; R7, the label reader: Lean `Proof2.ChannelIdentity.readRatesInputs` states
;; `futon2.aif.observation-label-reader/read-rates-inputs` with its refusals in
;; order, and `exclusionReason` states the per-class rule (an empty cell
;; excludes a class before the five-per-cell minimum is looked at). This script
;; runs the Clojure on one bad case per branch reachable without a store on
;; disk, and on the three counts named by the Lean theorems
;; `exclusionReason_zero_cell`, `_below_minimum`, `_eligible`.
;;
;; The three descriptor refusals (noMechanicalCheck, checkDescriptorMismatch,
;; codeIdentityUnregistered) depend on the loaded code registry and cannot be
;; selected by an argument; they are NOT run here. One case runs the real
;; `loaded-check` against a non-matching identity. For the other cases after
;; that check, `loaded-check` is replaced by a fixed descriptor: those cases
;; exercise `rates-inputs`, not `loaded-check`.
;;
;;   clojure -M scripts/wm_alignment_r7_reader.clj
(require '[futon2.aif.observation-label-reader :as reader]
         '[futon2.aif.observation-checks :as checks])

(def sha "sha256:fixture")
(defn- k [i] [:C3 :subject i :t :u "path-exists@sha256:fixture"])
(defn- rec [i admitted] {:label-key (k i) :token-class :C3 :admitted admitted})
(defn- snapshot [records]
  {:sha256 "fixture"
   :envelope {:labels (into {} (map-indexed (fn [i r] [i r]) records))
              :seen (into {} (map (fn [r] [(:label-key r) true]) records))}})
(defn- labels [present absent]
  (concat (map #(rec % :present) (range present))
          (map #(rec (+ 100 %) :absent) (range absent))))
(defn- stubbed [f]
  (with-redefs [checks/loaded-check
                (fn [c] {:class c :mechanism-name "path-exists" :mechanism-sha sha})]
    (f)))
(defn- excl [out] (mapv (juxt :excluded :counts) (:excluded out)))

(def cases
  [["pathRequired" :path-required
    #(:kind (reader/read-rates-inputs nil {:mechanism-sha sha}))]
   ["storeUninitialized" :store-uninitialized
    #(:kind (reader/read-rates-inputs "/tmp/c27/no-such-label-store.edn" {:mechanism-sha sha}))]
   ["identityFailure (passed through unchanged)" :identity-fixture
    #(:kind (reader/rates-inputs (snapshot []) {:status :missing :kind :identity-fixture}))]
   ["mechanismIdentityRequired" :mechanism-identity-required
    #(:kind (reader/rates-inputs (snapshot []) {}))]
   ["identity is checked before duplicates" :mechanism-identity-required
    #(:kind (reader/rates-inputs (snapshot [(rec 1 :present) (rec 1 :present)]) {}))]
   ["codeIdentityMismatch (real loaded-check, identity not the loaded one)" :code-identity-mismatch
    #(:kind (reader/rates-inputs (snapshot []) {:mechanism-sha sha}))]
   ["codeIdentityMismatch" :code-identity-mismatch
    #(stubbed (fn [] (:kind (reader/rates-inputs (snapshot []) {:mechanism-sha "sha256:other"}))))]
   ["code identity is checked before duplicates" :code-identity-mismatch
    #(stubbed (fn [] (:kind (reader/rates-inputs (snapshot [(rec 1 :present) (rec 1 :present)])
                                                 {:mechanism-sha "sha256:other"}))))]
   ["duplicateLabelKey" :duplicate-label-key
    #(stubbed (fn [] (:kind (reader/rates-inputs (snapshot [(rec 1 :present) (rec 1 :present)])
                                                 {:mechanism-sha sha}))))]
   ["success on the empty store" {:labels 0 :excluded [] :minimum 5}
    #(stubbed (fn [] (let [o (reader/rates-inputs (snapshot []) {:mechanism-sha sha})]
                       {:labels (count (:labels o)) :excluded (excl o) :minimum (:minimum o)})))]
   ["exclusionReason_zero_cell (0 present, 3 absent)"
    {:labels 0 :excluded [[:one-cell-unobserved {:present 0 :absent 3}]]}
    #(stubbed (fn [] (let [o (reader/rates-inputs (snapshot (labels 0 3)) {:mechanism-sha sha})]
                       {:labels (count (:labels o)) :excluded (excl o)})))]
   ["exclusionReason_below_minimum (5 present, 4 absent)"
    {:labels 0 :excluded [[:below-minimum {:present 5 :absent 4}]]}
    #(stubbed (fn [] (let [o (reader/rates-inputs (snapshot (labels 5 4)) {:mechanism-sha sha})]
                       {:labels (count (:labels o)) :excluded (excl o)})))]
   ["exclusionReason_eligible (5 present, 5 absent)" {:labels 10 :excluded []}
    #(stubbed (fn [] (let [o (reader/rates-inputs (snapshot (labels 5 5)) {:mechanism-sha sha})]
                       {:labels (count (:labels o)) :excluded (excl o)})))]])

(let [results (for [[lean expected f] cases
                    :let [got (try (f) (catch Throwable e [:threw (ex-message e)]))]]
                {:lean lean :expected expected :clojure got :agree? (= expected got)})]
  (doseq [r results] (prn r))
  (println "cases:" (count results) "agree:" (count (filter :agree? results)))
  (shutdown-agents)
  (System/exit (if (every? :agree? results) 0 1)))
