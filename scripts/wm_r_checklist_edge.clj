;; Build the Arxana manifest for one checklist row and write it as the JSON the
;; store's HTTP API takes. This script never writes to the store.
;;
;;   clojure -M scripts/wm_r_checklist_edge.clj --row wm-r/cascade-scoring --out DIR
;;
;; Writes DIR/arxana-manifest.json, or prints the refusal and exits 2.
;; Publishing is not done here and has no script yet. The older publisher,
;; scripts/wm_publish_arxana_alignment.py, checks sources by whole-file hash and
;; cannot take these entities as it stands.
(require '[cheshire.core :as json]
         '[clojure.java.io :as io]
         '[clojure.java.shell :as sh]
         '[clojure.pprint :as pp]
         '[clojure.string :as str]
         '[futon2.align.arxana-edge :as edge]
         '[futon2.align.checklist :as checklist])

(def checklist-path "holes/labs/wm-contract/wm-r-checklist.edn")

(defn arg [flag]
  (second (drop-while #(not= flag %) *command-line-args*)))

(defn checklist-commit []
  (let [dirty (:out (sh/sh "git" "status" "--porcelain" "--" checklist-path))
        sha (str/trim (:out (sh/sh "git" "log" "-1" "--format=%H" "--" checklist-path)))]
    (when (and (str/blank? dirty) (seq sha)) sha)))

(defn kw-name [k] (if (keyword? k) (subs (str k) 1) (str k)))

(defn http-shape [{:keys [entities hyperedges]}]
  {:entities (mapv (fn [e] {:id (:entity/id e) :name (:entity/name e)
                            :type (kw-name (:entity/type e)) :source (:entity/source e)})
                   entities)
   :hyperedges (mapv (fn [h] {"hx/id" (:hx/id h) "hx/type" (kw-name (:hx/type h))
                              "hx/endpoints" (mapv (fn [end] {:role (kw-name (:role end))
                                                              :entity-id (:entity-id end)})
                                                   (:hx/ends h))
                              "hx/props" (:hx/props h)})
                     hyperedges)})

(let [row-id (keyword (arg "--row"))
      out (arg "--out")
      commit (checklist-commit)
      row (checklist/find-row (checklist/read-checklist checklist-path) row-id)]
  (cond
    (or (nil? (arg "--row")) (nil? out))
    (do (println "usage: --row wm-r/<id> --out DIR") (System/exit 1))
    (nil? row)
    (do (pp/pprint {:status :refused :reason :no-such-row :row row-id}) (System/exit 2))
    (nil? commit)
    (do (pp/pprint {:status :refused :reason :checklist-has-uncommitted-changes}) (System/exit 2))
    :else
    (let [result (edge/row->manifest (checklist/check-row row) {:checklist-commit commit})]
      (if (= :ok (:status result))
        (let [file (io/file out "arxana-manifest.json")
              edge-map (first (get-in result [:manifest :hyperedges]))]
          (io/make-parents file)
          (spit file (str (json/generate-string (http-shape (:manifest result)) {:pretty true}) "\n"))
          (pp/pprint {:status :ok :manifest (.getPath file)
                      :entities (count (get-in result [:manifest :entities]))
                      :checklist-pointer {:edge (:hx/id edge-map)
                                          :row-digest (get-in edge-map [:hx/props :row-digest])}}))
        (do (pp/pprint result) (System/exit 2))))))
(shutdown-agents)
