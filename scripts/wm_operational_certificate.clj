(ns wm-operational-certificate
  "Generate one Lean operational-evidence certificate from a sealed EDN
  manifest.  The generated file is never edited by hand."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str])
  (:import [java.security MessageDigest]))

(defn sha256-file [path]
  (let [digest (MessageDigest/getInstance "SHA-256")]
    (with-open [in (io/input-stream path)]
      (let [buf (byte-array 65536)]
        (loop []
          (let [n (.read in buf)]
            (when (pos? n)
              (.update digest buf 0 n)
              (recur))))))
    (apply str (map #(format "%02x" (bit-and 255 %)) (.digest digest)))))

(defn- q [x] (pr-str (str x)))
(defn- label [x] (if (keyword? x) (name x) (str x)))
(defn- ref-term [r]
  (format "{ path := %s, sha256 := %s }" (q (:path r)) (q (:sha256 r))))

(defn- compilation-term [c]
  (format (str "{ historyId := %s, database := %s, command := %s, "
               "startedAt := %s, endedAt := %s, state := .%s, "
               "exitCode := %s, gitCommit := %s }")
          (q (:history/id c)) (ref-term (:db-ref c)) (q (:command c))
          (q (:started-at c)) (q (:ended-at c)) (label (:state c))
          (if (nil? (:exit-code c)) "none"
              (format "some (%s : Int)" (:exit-code c)))
          (q (:git-commit c))))

(defn- capture-term [c]
  (case (:status c)
    :captured (format ".captured %s %s %s"
                      (q (label (:surface c))) (q (label (:moment c)))
                      (ref-term (:ref c)))
    :failed (format ".failed %s %s %s"
                    (q (label (:surface c))) (q (label (:moment c)))
                    (q (label (:reason c))))
    (throw (ex-info "unknown capture status" {:capture c}))))

(defn- event-term [e]
  (format "{ seq := %s, kind := %s, intent := %s, timestamp := %s, turn := %s }"
          (:seq e) (q (label (:type e))) (q (label (:intent e)))
          (q (:at e)) (ref-term (:turn-ref e))))

(defn render [manifest-path manifest]
  (let [artifact (:artifacts manifest)
        refs (str/join ", " (for [[k v] (sort-by key artifact)]
                                  (str (label k) "=" (:sha256 v))))]
    (str "import DarkTower.AIF.OperationalEvidence\n\n"
         "/-!\nGENERATED FILE - DO NOT EDIT\n"
         "source-sha256: " (sha256-file manifest-path) "\n"
         "run-id: " (:run/id manifest) "\n"
         "click-id: " (:click/id manifest) "\n"
         "payload-digests: " refs "\n"
         "SCOPE: certifies operational evidence completeness only; it does not "
         "prove KindsValid, retrieval quality, task success, or prospective benefit.\n-/\n\n"
         "namespace DarkTower.AIF.GeneratedOperationalEvidence\n\n"
         "open DarkTower.AIF.OperationalEvidence\n\n"
         "def click : Click :=\n"
         "  { schemaVersion := 1\n"
         "    runId := " (q (:run/id manifest)) "\n"
         "    clickId := " (q (:click/id manifest)) "\n"
         "    modelPin := " (q (:model-pin manifest)) "\n"
         "    rosterPin := " (q (:roster-pin manifest)) "\n"
         "    record := " (ref-term (:record artifact)) "\n"
         "    verdict := " (ref-term (:verdict artifact)) "\n"
         "    transcript := " (ref-term (:transcript artifact)) "\n"
         "    compilation := " (compilation-term (:compilation manifest)) "\n"
         "    captures := [" (str/join ", " (map capture-term (:captures manifest))) "]\n"
         "    operatorEvents := [" (str/join ", " (map event-term (:operator-events manifest))) "] }\n\n"
         "set_option maxRecDepth 100000 in\n"
         "theorem operationalEvidenceValid : click.Valid := by decide\n\n"
         "#print axioms operationalEvidenceValid\n\n"
         "end DarkTower.AIF.GeneratedOperationalEvidence\n")))

(defn -main [& [manifest-path output-path]]
  (when-not (and manifest-path output-path)
    (throw (ex-info "usage: wm-operational-certificate MANIFEST.edn OUTPUT.lean" {})))
  (let [manifest (edn/read-string (slurp manifest-path))]
    (spit output-path (render manifest-path manifest))
    (println output-path)))
