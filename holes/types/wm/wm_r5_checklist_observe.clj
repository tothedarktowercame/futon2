(require '[clojure.java.io :as io]
         '[clojure.string :as str]
         '[futon2.align.checklist :as checklist]
         '[futon2.align.module-pointer :as module]
         '[futon2.align.tex-paragraph-pointer :as paragraph]
         '[futon2.align.var-pointer :as var-pointer])

(def futon2 "/home/joe/code/futon2")
(def ledger (checklist/read-checklist (str futon2 "/holes/labs/wm-contract/wm-r-checklist.edn")))
(def real-row (checklist/find-row ledger :wm-r/R5))
(def real (checklist/check-row real-row))

(defn altered [s] (str (subs s 0 (dec (count s))) (if (= "0" (subs s (dec (count s)))) "1" "0")))
(def changed-row (update-in real-row [:catalogue 0 :unit-sha256] altered))
(def missing-row (assoc real-row :clojure [{:repo "futon2" :ns "futon2.aif.free-energy" :var "does-not-exist"}]))
(def absent-row (assoc real-row :hazel []))
(def stale-row (assoc real-row :arxana [{:edge "hx:synthetic/stale" :recorded-state :stale :why "negative control"}]))

(defn temp-root [parent]
  (doto (io/file parent (str (java.util.UUID/randomUUID))) .mkdirs))
(def base (doto (io/file (System/getProperty "java.io.tmpdir") "wm-r5-positive") .mkdirs))
(def roots {"futon2" (.getPath (temp-root base)) "mathlib4" (.getPath (temp-root base))
            "p4ng" (.getPath (temp-root base)) "hazel" (.getPath (temp-root base))})
(defn put! [root relative text]
  (let [f (io/file root relative)] (.mkdirs (.getParentFile f)) (spit f text)))
(put! (roots "p4ng") "catalog.tex" "\\paragraph{Synthetic R5 (R5).} synthetic body\n")
(put! (roots "mathlib4") "Synthetic/R5.lean" "def syntheticR5 := true\n")
(put! (roots "futon2") "src/synthetic/r5.clj" "(ns synthetic.r5)\n(defn score [] true)\n")
(put! (roots "hazel") "synthetic-r5-room.hz" "true\n")
(def cp (paragraph/resolve-paragraph {:repo-root (roots "p4ng") :file "catalog.tex" :title "Synthetic R5"}))
(def lp (module/resolve-module {:repo-root (roots "mathlib4") :module "Synthetic.R5"}))
(def vp (var-pointer/resolve-var {:repo-root (roots "futon2") :ns "synthetic.r5" :var "score"}))
(def hp (module/resolve-room {:repo-root (roots "hazel") :room "synthetic-r5-room"}))
(def positive-row
  {:id :wm-r/synthetic-r5
   :catalogue [{:repo "p4ng" :file "catalog.tex" :title "Synthetic R5" :unit-sha256 (:unit-sha256 cp)}]
   :lean [{:repo "mathlib4" :module "Synthetic.R5" :unit-sha256 (:unit-sha256 lp)}]
   :clojure [{:repo "futon2" :ns "synthetic.r5" :var "score" :unit-sha256 (:unit-sha256 vp)}]
   :hazel [{:room "synthetic-r5-room" :unit-sha256 (:unit-sha256 hp)}]
   :arxana [{:edge "hx:synthetic/fresh" :recorded-state :fresh}]
   :required checklist/ends})
(def positive (checklist/check-row roots positive-row))

(def controls
  {:changed (= :stale (get-in (checklist/check-row changed-row) [:states :catalogue :state]))
   :missing (= :stale (get-in (checklist/check-row missing-row) [:states :clojure :state]))
   :absent (= :absent (get-in (checklist/check-row absent-row) [:states :hazel :state]))
   :recorded-stale (= :stale (get-in (checklist/check-row stale-row) [:states :arxana :state]))
   :positive-certificate (:done? positive)})

(def observations
  (vec (for [end checklist/ends result (get-in real [:states end :results])]
         {:end end :name (or (get-in result [:pointer :title])
                             (get-in result [:pointer :module])
                             (some-> result :pointer ((juxt :ns :var)) str)
                             (get-in result [:pointer :room]) (:edge result))
          :status (:status result) :unit-sha256 (:unit-sha256 result)})))
(def state-dir (doto (io/file "/home/joe/storage/hazel-rooms/futon2-wm/wm-r5-checklist-state") .mkdirs))
(spit (io/file state-dir "observations.edn") (pr-str {:row :wm-r/R5 :observations observations :failed (:failed real)}))

(binding [*out* *err*]
  (prn {:certificate-issued? (:done? real) :refusal (:failed real) :controls controls}))
(defn end-ok? [end] (= :present (get-in real [:states end :state])))
(defn hz [name value] (println (str "let " name " = " (boolean value) " in")))
;; Every value below is read from this run's check. Nothing is written as a literal.
(hz "catalogue_ok" (end-ok? :catalogue))
(hz "lean_ok" (end-ok? :lean))
(hz "clojure_ok" (end-ok? :clojure))
(hz "hazel_ok" (end-ok? :hazel))
(hz "arxana_ok" (end-ok? :arxana))
(hz "changed_refused" (:changed controls))
(hz "missing_refused" (:missing controls))
(hz "absent_refused" (:absent controls))
(hz "stale_refused" (:recorded-stale controls))
(hz "positive_certificate" (:positive-certificate controls))
;; The room decides: a certificate needs all five ends, and is only believed if
;; the checker refused the four bad rows and passed the good one in this run.
(println "let controls_hold = changed_refused && missing_refused && absent_refused && stale_refused && positive_certificate in")
(println "let certificate = catalogue_ok && lean_ok && clojure_ok && hazel_ok && arxana_ok && controls_hold in")
(println "(catalogue_ok, lean_ok, clojure_ok, hazel_ok, arxana_ok, controls_hold, certificate)")
;; The checker's own verdict and the room's must agree; a disagreement is an error, not a result.
(when (not= (boolean (:done? real))
            (boolean (and (every? end-ok? checklist/ends) (every? true? (vals controls)))))
  (binding [*out* *err*] (prn {:error :room-and-checker-disagree}))
  (System/exit 2))
