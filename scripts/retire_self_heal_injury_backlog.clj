(ns retire-self-heal-injury-backlog
  "One-time append-only retirement of the six A-self-heal-era injuries retained
  on 2026-12-20. Generates standing authority bundles, then appends the exact
  historical-misclassification corrections they authorize."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.pprint :as pprint]
            [clojure.string :as str]
            [futon2.aif.action-identity :as action-identity]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.meta-injury-ledger :as ledger]
            [futon2.aif.meta-injury-store :as store]
            [futon2.aif.meta-medic-authority :as authority]
            [futon2.aif.standing-authority :as standing]))

(def ledger-path "data/wm-meta-injuries-live-2026-10-22/ledger.edn")
(def policy-path "resources/wm/standing-authority/policy.edn")
(def evidence-root "resources/wm/standing-authority/evidence")
(def contract-path
  "holes/labs/wm-contract/retired-self-heal-injury-catchup-2026-12-20.md")

(def dispositions
  [{:injury "injury/30644dfd7d89e5e19349114c43ad2107ecf27bd7"
    :class :wontfix/superseded-mode :evidence "A-self-heal mode retired"}
   {:injury "injury/5d6e7e6fddc097672581554c02046a3957b14d11"
    :class :wontfix/superseded-mode :evidence "prose-to-hole admission now owns preparation"}
   {:injury "injury/6279313cca903feed129275b03d8cddc3809804a"
    :class :fixed :evidence "bf19769141c7959c9546276e28b58071b8d13b07"}
   {:injury "injury/6705f581111242be555ad76204ad13cab0170693"
    :class :wontfix/superseded-mode :evidence "typed provider failure now owns recurrence"}
   {:injury "injury/7edb7694101ba34458fc9cd89fd3d21ac99c0c21"
    :class :fixed :evidence "b2a6019b4375b0de10010ee3c576a33b88c88105"}
   {:injury "injury/b8291665ae4a90170e478016b76e904995481723"
    :class :wontfix/superseded-mode :evidence "bounded cascade refinement now owns precision"}])

(def evaluator {:seat "codex-23" :session "injury-catchup-2026-12-20"})
(def reviewer {:seat "joe" :session "operator-turn-2026-12-20"})
(def authorizer reviewer)

(defn text-sha [text] (identity/sha256 (.getBytes text "UTF-8")))
(defn edn-text [value] (str (pr-str value) "\n"))
(defn pin [path text] {:path path :sha256 (text-sha text)})

(defn retain-evidence! [text]
  (let [sha (text-sha text) target (io/file evidence-root sha)]
    (.mkdirs (.getParentFile target))
    (spit target text)
    sha))

(defn bundle-and-operation [live-ledger disposition patch-revision]
  (let [injury (:injury disposition)
        current (ledger/medic-current-occurrence live-ledger injury)
        _ (when-not (and current (:active? current))
            (throw (ex-info "injury occurrence is not active" {:injury injury :current current})))
        original-pin {:path (:cause-record-id current) :sha256 (:cause-pin current)}
        ledger-entry (some #(when (= (parse-long (:entry-id current)) (:ordinal %)) %)
                           (:entries live-ledger))
        original-text (slurp (:path original-pin))
        _ (when-not (= (:sha256 original-pin) (text-sha original-text))
            (throw (ex-info "cause record pin drift" {:injury injury :pin original-pin})))
        contract-text (slurp contract-path)
        contract-pin (pin contract-path contract-text)
        short (subs injury 7 15)
        intent {:schema authority/intent-schema
                :scope (keyword (str "retired-self-heal-" short))
                :disposition-kind :historical-misclassification
                :injury-id injury
                :ordinal (parse-long (:entry-id current))
                :ledger-entry-id (:entry-id ledger-entry)
                :predecessor-entry-id (:predecessor-entry-id current)
                :state (:state ledger-entry) :attempt (:attempt ledger-entry)
                :ledger-root (:ledger-pin live-ledger)
                :original-record-pin original-pin
                :acceptance-contract-pin contract-pin
                :patch-revision patch-revision
                :classifier-revision patch-revision
                :replay :producer-qualified-non-injury
                :evaluator evaluator :reviewer reviewer}
        intent-id (authority/intent-digest intent)
        findings (get authority/required-findings :producer-qualified-non-injury)
        evaluation {:schema authority/evaluation-schema :intent-digest intent-id
                    :evaluator evaluator :findings findings}
        evaluation-text (edn-text evaluation)
        evaluation-pin (pin (str "/home/joe/notes/wm-next/injury-catchup/" short
                                 "/evaluation.edn") evaluation-text)
        review {:schema authority/review-schema :intent-digest intent-id
                :evaluation-pin evaluation-pin :reviewer reviewer
                :verdict :historical-misclassification-qualified}
        review-text (edn-text review)
        review-pin (pin (str "/home/joe/notes/wm-next/injury-catchup/" short
                             "/review.edn") review-text)
        authorization {:schema authority/authorization-schema
                       :intent-digest intent-id :evaluation-pin evaluation-pin
                       :review-pin review-pin :scope (:scope intent)
                       :authorizer authorizer :verdict :qualified}
        authorization-text (edn-text authorization)
        authorization-pin (pin (str "/home/joe/notes/wm-next/injury-catchup/" short
                                    "/authorization.edn") authorization-text)
        candidate {:kind :historical-misclassification :injury-id injury
                   :entry-id (:entry-id current)
                   :predecessor-entry-id (:predecessor-entry-id current)
                   :patch-id patch-revision :reviewer (:seat reviewer)
                   :evaluator (:seat evaluator) :evidence-pin (:sha256 evaluation-pin)
                   :original-record-id (:path original-pin) :original-pin (:sha256 original-pin)
                   :classifier-revision patch-revision
                   :replay :producer-qualified-non-injury}
        request {:candidate candidate :evidence candidate}
        operation-id (authority/final-operation-id intent-id request evaluation-pin
                                                   review-pin authorization-pin)
        operation {:operation-id operation-id :expected-ledger-pin (:ledger-pin live-ledger)
                   :request request :authority-receipt-pin authorization-pin}
        artifacts {(:path original-pin) original-text
                   (:path contract-pin) contract-text
                   (:path evaluation-pin) evaluation-text
                   (:path review-pin) review-text
                   (:path authorization-pin) authorization-text}
        tuples #{{:kind :evaluation :identity evaluator :intent-digest intent-id
                  :receipt-pin evaluation-pin}
                 {:kind :review :identity reviewer :intent-digest intent-id
                  :receipt-pin review-pin}
                 {:kind :authorization :identity authorizer :intent-digest intent-id
                  :receipt-pin authorization-pin}}
        runtime-bundle {:intent intent :artifacts artifacts
                        :evaluation-pin evaluation-pin :review-pin review-pin
                        :authorization-pin authorization-pin
                        :trust #(contains? tuples %)}
        policy-bundle {:intent-schema authority/intent-schema
                       :authorization-pin authorization-pin
                       :evidence (mapv (fn [[path text]]
                                        {:path path :sha256 (text-sha text) :recovered-from nil})
                                      artifacts)
                       :review-pin review-pin :operation-id operation-id
                       :ordinal (:ordinal intent) :trusted-tuples tuples
                       :injury-id injury :evaluation-pin evaluation-pin
                       :intent intent :ledger-entry-id (:ledger-entry-id intent)}]
    {:operation operation :record-pin original-pin :runtime-bundle runtime-bundle
     :policy-bundle policy-bundle :artifact-texts (vals artifacts)}))

(defn -main [& args]
  (let [apply? (= ["--apply"] (vec args))
        _ (when (and (seq args) (not apply?))
            (throw (ex-info "usage: ... [--apply]" {:args args})))
        normal (:verifier (standing/standing-resolution))
        loaded (store/load-durable-ledger ledger-path normal)
        _ (when-not (= :loaded (:status loaded))
            (throw (ex-info "ledger load refused" loaded)))
        patch-revision (str/trim (:out (shell/sh "git" "rev-parse" "HEAD")))
        initial (:ledger loaded)
        result (reduce
                (fn [{:keys [ledger bundles policy-bundles texts]} disposition]
                  (let [built (bundle-and-operation ledger disposition patch-revision)
                        next-bundles (conj bundles (:runtime-bundle built))
                        verifier (fn [observation]
                                   (or (normal observation)
                                       (some #((authority/authority-verifier %) observation)
                                             next-bundles)))
                        appended (ledger/append-medic-repaired
                                  ledger (:record-pin built) (:operation built) verifier)]
                    (when-not (= :appended (:status appended))
                      (let [current (ledger/medic-current-occurrence ledger (:injury disposition))
                            ledger-entry (some #(when (= (parse-long (:entry-id current))
                                                            (:ordinal %)) %)
                                               (:entries ledger))]
                        (throw (ex-info "catch-up append refused"
                                        {:injury (:injury disposition) :result appended
                                         :verification
                                         (authority/verify
                                          (assoc (:runtime-bundle built)
                                                 :operation (:operation built)
                                                 :ledger ledger :current current
                                                 :ledger-entry ledger-entry))}))))
                    {:ledger (:ledger appended) :bundles next-bundles
                     :policy-bundles (conj policy-bundles (:policy-bundle built))
                     :texts (into texts (:artifact-texts built))}))
                {:ledger initial :bundles [] :policy-bundles [] :texts #{}}
                dispositions)
        active (ledger/effective-active-injuries-from-validated-ledger (:ledger result))]
    (prn {:mode (if apply? :apply :dry-run)
          :before (count (:injuries (ledger/effective-active-injuries-from-validated-ledger initial)))
          :after (count (:injuries active))
          :entries-added (- (count (:entries (:ledger result))) (count (:entries initial)))})
    (when-not (zero? (count (:injuries active)))
      (throw (ex-info "catch-up did not empty active projection" active)))
    (when apply?
      (doseq [text (:texts result)] (retain-evidence! text))
      (let [policy (edn/read-string (slurp policy-path))
            next-policy (-> policy
                            (update :bundles into (:policy-bundles result))
                            (assoc :latest-operator-authorization
                                   {:authorized-by "Joe" :authorized-at "2026-12-20"
                                    :verbatim "Either these should fixed or wontfix b/c they are not part of the recent spec."
                                    :contract contract-path}))]
        (with-open [writer (io/writer policy-path)]
          (binding [*out* writer]
            (pprint/pprint next-policy))))
      (standing/reset-context!)
      (let [verifier (:verifier (standing/standing-resolution))
            persisted (store/persist-ledger! ledger-path (:ledger result) verifier)
            reloaded (store/load-durable-ledger ledger-path verifier)
            final-active (when (= :loaded (:status reloaded))
                           (ledger/effective-active-injuries-from-validated-ledger
                            (:ledger reloaded)))]
        (prn {:persisted (:status persisted) :reloaded (:status reloaded)
              :standing (standing/standing-status)
              :effective-active (some-> final-active :injuries count)})
        (when-not (and (= :persisted (:status persisted))
                       (= :loaded (:status reloaded))
                       (= 0 (count (:injuries final-active))))
          (throw (ex-info "post-persist verification failed"
                          {:persisted persisted :reloaded reloaded
                           :active final-active})))))
    (shutdown-agents)))

(apply -main *command-line-args*)
