;; R6, the policy field's outer checks: Lean `Proof2.CascadePolicySet.familiesForField`
;; states the top-level `cond` of `futon2.aif.wm.family-selection/families-for-field`:
;; graph not loaded; `:source-absent` present; unsupported source kind;
;; item-section without a positive item line; otherwise the computed branch
;; (an input function in the Lean). One row per declaration, in order,
;; duplicates kept.
;;
;; The two graph-refused cases call the real code with `:graph-path nil`.
;; For the other cases `graph-pin/load-pinned` is replaced by a fixed loaded
;; result: those cases exercise the `cond`, NOT the graph loader. Cases that
;; enter the computed branch (success with a current reading) need files on
;; disk and are NOT run here.
;;
;;   clojure -M scripts/wm_alignment_r6_field.clj
(require '[futon2.aif.wm.family-selection :as fs]
         '[futon2.aif.pattern-graph-pin :as graph-pin])

(defn- rows [m] (mapv (fn [f] [(:status f) (:target-id f) (mapv :kind (:failures f)) (count (:policies f))])
                      (:families (fs/families-for-field m))))
(defn- loaded [sources]
  (with-redefs [graph-pin/load-pinned (fn [_] {:status :loaded :pin {:sha256 "fixture"} :graph {}})]
    (rows {:graph-path "/fixture" :target-sources sources})))

(def cases
  [["graph_refusal_instance" [[:failed "t" [:graph-path-not-supplied] 0]]
    #(rows {:graph-path nil :target-sources [{:target-id "t" :source-kind :head :source-path "/unused"}]})]
   ["graph_precedes_source_absent_instance" [[:failed "t" [:graph-path-not-supplied] 0]]
    #(rows {:graph-path nil :target-sources [{:target-id "t" :source-kind :head
                                              :source-absent :target-source-path-absent}]})]
   ["familiesForField_refused, two rows" [[:failed "t" [:graph-path-not-supplied] 0]
                                          [:failed "u" [:graph-path-not-supplied] 0]]
    #(rows {:graph-path nil :target-sources [{:target-id "t" :source-kind :head :source-path "/x"}
                                             {:target-id "u" :source-kind :bogus}]})]
   ["source_absent_instance" [[:failed "t" [:target-source-path-absent] 0]]
    #(loaded [{:target-id "t" :source-kind :head :source-absent :target-source-path-absent}])]
   ["unsupported_kind_instance" [[:failed "t" [:target-source-kind-unsupported] 0]]
    #(loaded [{:target-id "t" :source-kind :unsupported :source-path "/unused"}])]
   ["item_line_absent_instance" [[:failed "t" [:target-item-line-absent] 0]]
    #(loaded [{:target-id "t" :source-kind :item-section :source-path "/unused" :item-line nil}])]
   ["item_line_zero_instance" [[:failed "t" [:target-item-line-absent] 0]]
    #(loaded [{:target-id "t" :source-kind :item-section :source-path "/unused" :item-line 0}])]
   ["source_absent_precedes_kind_instance" [[:failed "t" [:target-source-path-absent] 0]]
    #(loaded [{:target-id "t" :source-kind :unsupported :source-absent :target-source-path-absent}])]
   ["duplicate target, two failed rows kept in order"
    [[:failed "t" [:target-source-path-absent] 0] [:failed "t" [:target-source-kind-unsupported] 0]]
    #(loaded [{:target-id "t" :source-kind :head :source-absent :target-source-path-absent}
              {:target-id "t" :source-kind :unsupported :source-path "/unused"}])]])

(let [results (mapv (fn [[n expected f]] (let [got (f)] [n expected got (= expected got)])) cases)]
  (doseq [[n e g ok] results] (println (if ok "agree " "DIFFER") n "| lean" e "| clojure" g))
  (println (count (filter last results)) "of" (count results) "agree")
  (System/exit (if (every? last results) 0 1)))
