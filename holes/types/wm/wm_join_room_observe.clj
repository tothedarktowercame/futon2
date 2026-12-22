(ns wm-join-room-observe
  "Construct the Hazel precision-join room from current EDN and Lean sources.

  Reduction: this checks textual identity and direct body use. It does not
  elaborate Lean or establish literature alignment. The emitted certificate
  names that grain and content-addresses both source files."
  (:require [clojure.string :as str])
  (:import [java.nio.charset StandardCharsets]
           [java.security MessageDigest]
           [java.time Instant]))

(def registry-path
  "/home/joe/code/futon2/holes/labs/wm-contract/aif-equations.edn")
(def lean-path
  "/home/joe/code/mathlib4/DarkTower/WarMachine/Proof2/ChannelPrecisionAtMachine.lean")
(def expected-binding
  "Proof2.ChannelPrecisionAtMachine.machineChannelPrecision")

(defn- sha256 [text]
  (let [digest (.digest (MessageDigest/getInstance "SHA-256")
                        (.getBytes text StandardCharsets/UTF_8))]
    (apply str (map #(format "%02x" (bit-and % 0xff)) digest))))

(defn- precision-row [registry]
  (second
   (re-find #"(?s)(\{:id :precision\b.*?)(?=\n\s*\{:id\s|\n\s*\]\s*$)"
            registry)))

(defn- declaration-body [lean]
  (second
   (re-find #"(?s)(def machineChannelPrecision\b.*?)(?=\n/--|\ntheorem\s)"
            lean)))

(defn- hazel-string [value]
  (str "\"" (str/escape (str value) {\\ "\\\\" \" "\\\"" \newline "\\n"}) "\""))

(let [registry (slurp registry-path)
      lean (slurp lean-path)
      row (precision-row registry)
      declaration (declaration-body lean)
      registry-pointer-present
      (boolean (and row
                    (str/includes? row (str ":lean \"" expected-binding "\""))))
      declaration-present (boolean declaration)
      declaration-consumes-term
      (boolean (and declaration
                    (str/includes? declaration
                                   "ChannelPrecision.channelPrecision")))
      checked-at (str (Instant/now))
      certificate
      {:certificate/type :hazel/wm-join-room-observation
       :join "R3a->R7:eps"
       :grain :textual-declaration-body
       :reductions [:no-lean-elaboration :no-literature-alignment]
       :checked-at checked-at
       :sources [{:path registry-path :sha256 (sha256 registry)}
                 {:path lean-path :sha256 (sha256 lean)}]
       :observations {:registry-pointer-present registry-pointer-present
                      :declaration-present declaration-present
                      :declaration-consumes-term declaration-consumes-term}}]
  (binding [*out* *err*] (println (pr-str certificate)))
  (println "let join = \"R3a->R7:eps\" in")
  (println (str "let checked_at = " (hazel-string checked-at) " in"))
  (println "let check_grain = \"textual-declaration-body\" in")
  (println (str "let registry_sha256 = " (hazel-string (sha256 registry)) " in"))
  (println (str "let lean_sha256 = " (hazel-string (sha256 lean)) " in"))
  (println (str "let registry_pointer_present = " registry-pointer-present " in"))
  (println (str "let declaration_present = " declaration-present " in"))
  (println (str "let declaration_consumes_term = " declaration-consumes-term " in"))
  (println "let declaration_grain_satisfied = fun module_imports -> fun consumes_term ->")
  (println "  if module_imports then if consumes_term then true else false else false in")
  (println "let actual_check = declaration_grain_satisfied(registry_pointer_present)(declaration_consumes_term) in")
  (println "let transitive_import_negative_control = declaration_grain_satisfied(true)(false) in")
  (println "let unresolved_ruling = \"brief-required-before-ruling\" in")
  (println "(registry_pointer_present, declaration_present, actual_check,")
  (println " transitive_import_negative_control, unresolved_ruling)"))
