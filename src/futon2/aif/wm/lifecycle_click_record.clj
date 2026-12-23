(ns futon2.aif.wm.lifecycle-click-record
  "Offline structural decoder for one held lower-click boundary."
  (:require [clojure.edn :as edn]
            [clojure.string :as str])
  (:import [java.io PushbackReader StringReader]
           [java.nio.charset StandardCharsets]
           [java.security MessageDigest]
           [java.util HexFormat]))

(def ^:private schema :wm.lifecycle/held-click-v1)
(def ^:private costs #{:low :medium :high :over-budget})
(def ^:private observation-values #{:passing-witness :recorded-mismatch})

(defn- named? [x] (and (string? x) (not (str/blank? x))))
(defn- digest? [x] (and (string? x) (boolean (re-matches #"[0-9a-f]{64}" x))))
(defn- natural? [x] (and (integer? x) (not (neg? x))))

(defn- sha256 [^String text]
  (.formatHex (HexFormat/of)
              (.digest (MessageDigest/getInstance "SHA-256")
                       (.getBytes text StandardCharsets/UTF_8))))

(defn- read-one [text]
  (try
    (let [eof (Object.)]
      (with-open [in (PushbackReader. (StringReader. text))]
        (let [form (edn/read {:eof eof} in)]
          (if (or (identical? eof form)
                  (not (identical? eof (edn/read {:eof eof} in))))
            {:problem :not-one-edn-form}
            {:form form}))))
    (catch RuntimeException _ {:problem :invalid-edn})))

(defn- refusal [reason problem source-sha256]
  {:status :refused :reason reason
   :detail (cond-> {:problem problem}
             source-sha256 (assoc :source-sha256 source-sha256))})

(defn- absent [problem sha]
  (refusal :absent-lifecycle-evidence problem sha))

(defn- bound-source-error [{:keys [source reading before click-id run-id slot]} expected sha]
  (cond
    (not (and (map? source) (named? (:reading-id source)) (digest? (:reading-sha256 source))
              (map? reading) (named? (:id reading)) (digest? (:sha256 reading))
              (map? (:reading before)) (named? (get-in before [:reading :id]))
              (digest? (get-in before [:reading :sha256]))
              (named? click-id) (named? run-id)
              (named? (:click-id expected)) (named? (:run-id expected))))
    (refusal :missing-source :reading-or-run-binding sha)

    (not (and (= (:reading-id source) (:id reading))
              (= (:reading-sha256 source) (:sha256 reading))
              (= (:reading before) reading)
              (= click-id (:click-id expected)) (= run-id (:run-id expected))))
    (refusal :foreign-source :reading-or-run-binding sha)

    (not (and (natural? slot) (natural? (:slot expected))))
    (refusal :missing-slot :click-slot-binding sha)

    (not= slot (:slot expected))
    (refusal :foreign-slot :click-slot-binding sha)))

(defn- trial-error [{:keys [trial received] :as click} sha]
  (let [receipts (:receipts trial)
        [zero one] (when (vector? receipts) receipts)
        binding (select-keys click [:click-id :run-id :slot])
        same-slot? (fn [rcv step]
                     (and (= binding (select-keys rcv [:click-id :run-id :slot]))
                          (integer? (:step rcv)) (= step (:step rcv))))]
    (cond
      (not (and (map? zero) (map? one)))
      (refusal :missing-slot :retained-receipts sha)

      (or (not= 2 (count receipts)) (not (same-slot? zero 0)) (not (same-slot? one 1)))
      (refusal :foreign-slot :retained-receipts sha)

      (or (= :said (:tag zero)) (contains? zero :cell) (contains? zero :value))
      (refusal :step-zero-observation :initial-receipt sha)

      (not (and (integer? (:horizon trial)) (= 1 (:horizon trial))
                (integer? (:stop trial)) (= 1 (:stop trial))
                (= :nothing (:tag zero)) (= :said (:tag one))
                (vector? (:cell one)) (= [(:value received) (:cost received)] (:cell one))))
      (absent :one-step-receipt-contract sha))))

(def ^:private phase-moves
  {:identify #{:map} :map #{:derive} :derive #{:argue} :argue #{:verify :map}
   :verify #{:instantiate :derive} :instantiate #{:document} :document #{:map}})

(defn- phase-move? [before after]
  (and (contains? phase-moves before)
       (or (= before after) (contains? (phase-moves before) after))))

(defn- residuals? [rs]
  (and (vector? rs)
       (every? #(and (map? %) (named? (:id %)) (#{:local :operator} (:resolver %))) rs)
       (= (count rs) (count (into #{} (map :id) rs)))))

(defn- span? [span]
  (and (vector? span) (= 2 (count span)) (every? natural? span) (apply < span)))

(defn- return-request? [reading residual request]
  (let [spans (:cited-spans request)
        {:keys [tag considered]} (:ground request)]
    (and (map? request) (not (contains? request :answer))
         (named? (:question request)) (= (:sha256 reading) (:reading-sha256 request))
         (vector? spans) (seq spans) (every? span? spans)
         (case tag
           :operator-reserved (= :operator (:resolver residual))
           :local-steps-insufficient
           (and (vector? considered) (seq considered)
                (every? #(and (= (:id residual) (:residual-id %))
                              (named? (:action %)) (named? (:insufficient-reason %)))
                        considered))
           false))))

(defn- observed? [{:keys [received enactment before after step-token-cost]} residual]
  (let [{:keys [author judge evidence artifact-revision instrument]} received]
    (and (= :observed (:tag received)) (= (:id residual) (:residual-id received))
         (observation-values (:value received))
         (named? author) (named? judge) (not= author judge)
         (#{:independent-replay :external-judgment} (:tag evidence)) (named? (:receipt evidence))
         (named? (:modality instrument)) (named? (:revision instrument)) (digest? (:code-hash instrument))
         (rational? (:reliability instrument)) (< 1/2 (:reliability instrument))
         (<= (:reliability instrument) 1)
         (= artifact-revision (:artifact-revision enactment) (:grounded-commit enactment))
         (pos? step-token-cost) (= (:fuel after) (- (:fuel before) step-token-cost)))))

(defn- boundary-error [{:keys [reading before after selected-action enacted-action enactment
                               received outcome step-token-cost] :as click} sha]
  (let [id (:residual-id selected-action)
        residual (when (vector? (:residuals before))
                   (some #(when (= id (:id %)) %) (:residuals before)))
        action (:tag selected-action)]
    (cond
      (not (and (map? selected-action) (map? enactment) (map? outcome) (map? received)
                (phase-move? (:phase before) (:phase after))
                (= selected-action enacted-action (:selected enactment) (:enacted enactment))
                (named? (:grounded-commit enactment)) (named? id)
                (residuals? (:residuals before)) (residuals? (:residuals after)) residual
                (natural? (:fuel before)) (natural? (:fuel after)) (natural? step-token-cost)
                (costs (:cost received)) (= id (:residual-id outcome))))
      (absent :boundary-identities-or-state sha)

      (and (= :attempt-fill action) (= :operator (:resolver residual)))
      (refusal :operator-reserved-attempt :selected-residual sha)

      (= :attempt-fill action)
      (when-not (and (#{:residual-observed :residual-resolved} (:tag outcome)) (observed? click residual))
        (absent :observed-attempt sha))

      (= :return-to-operator action)
      (when-not (and (= :operator-return (:tag outcome))
                     (= (:request outcome) (:request selected-action))
                     (return-request? reading residual (:request outcome))
                     (= received {:tag :nothing :cost (:cost received)})
                     (not-any? #(contains? % :answer) [click outcome selected-action])
                     (nil? (:artifact-revision enactment))
                     (= (select-keys before [:phase :residuals :fuel])
                        (select-keys after [:phase :residuals :fuel])))
        (absent :operator-return sha))

      :else (absent :unsupported-lifecycle-action sha))))

(defn decode-held-click
  "Decode one v1 held boundary from an exact UTF-8 string and separate caller
  bindings {:click-id :run-id :source-sha256 :slot}. The digest binds the whole
  string; :source in the envelope attaches its reading, not a second authority.
  A successful :value retains the checked lower-boundary and receipt fields.
  An unversioned artifact has no typed evidence; an explicit other version is
  unknown. No I/O, model agreement, learning, or live-field certification."
  [bytes expected]
  (if-not (and (string? bytes) (.canEncode (.newEncoder StandardCharsets/UTF_8) ^String bytes)
               (map? expected) (digest? (:source-sha256 expected)))
    (refusal :missing-source :expected-source-bytes nil)
    (let [sha (sha256 bytes)]
      (if (not= sha (:source-sha256 expected))
        (refusal :foreign-source :source-digest sha)
        (let [{:keys [form problem]} (read-one bytes)]
          (cond
            problem (absent problem sha)
            (not (and (map? form) (contains? form :schema))) (absent :no-typed-envelope sha)
            (not= schema (:schema form)) (refusal :unknown-schema :envelope-version sha)
            :else
            (or (bound-source-error form expected sha)
                (when (= :fuel-exhausted (get-in form [:outcome :tag]))
                  ;; An exhaustion tag cannot yield a trial, even with cost metadata.
                  (refusal :exhausted-no-trial :fuel-exhausted sha))
                (trial-error form sha)
                (boundary-error form sha)
                {:status :ok :schema schema
                 :value (assoc (select-keys form [:click-id :run-id :slot :source :reading
                                                 :before :after :selected-action :enacted-action
                                                 :enactment :received :outcome :step-token-cost :trial])
                               :source-sha256 sha)})))))))
