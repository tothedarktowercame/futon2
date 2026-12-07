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

;; ---- Part b: `computeFamily`, the reads before `policy-family` ----
;; The Lean takes each read's RESULT as an input, so these cases replace the
;; graph loader, the digest, the current reading, the squares lookup, the
;; source contract and `policy-family` with fixed results and exercise only
;; the order in which `families-for-field` composes them. They do NOT test
;; the registries, and no case builds a real family.
(require '[futon2.aif.target-reading-registry :as rr]
         '[futon2.aif.occurrence-square-registry :as sr]
         '[futon2.aif.target-policy-family :as tf]
         '[futon2.aif.selected-mission-contract :as mc])

(def src "/tmp/c27/r6b/source.md")
(def squares-consulted (atom 0))
(defn- composed
  [{:keys [digest reading squares require? throw-in-family? source-path] :or {source-path src}}]
  (reset! squares-consulted 0)
  (with-redefs [graph-pin/load-pinned (fn [_] {:status :loaded :pin {:sha256 "fixture"} :graph {}})
                rr/excerpt-digest (fn [_] digest)
                rr/current-reading (fn [_ _ _] reading)
                sr/current (fn [& _] (swap! squares-consulted inc) squares)
                sr/library-resolver (fn [& _] nil)
                sr/default-library-root (fn [] "/fixture")
                mc/source-contract (fn [& _] {:contract :fixture})
                tf/policy-family (fn [{:keys [occurrence-squares]}]
                                   (when throw-in-family? (throw (ex-info "boom" {})))
                                   {:status :computed :target-id "t" :policies [{:p 1}]
                                    :failures [] :saw-squares occurrence-squares})]
    (let [f (first (:families (fs/families-for-field
                               {:graph-path "/fixture" :require-occurrence-squares? require?
                                :target-sources [{:target-id "t" :source-kind :head :source-path source-path}]})))]
      [(:status f) (mapv :kind (:failures f))
       (mapv #(select-keys % [:excerpt-digest :analysis-digest]) (:failures f))
       (mapv :mission-want-contract (:policies f)) (:saw-squares f) @squares-consulted])))

(def present {:status :current :target-id "t" :excerpt-digest "e11" :analysis-digest "a22"})
(def absent-reading {:status :absent :kind :no-current-target-reading :target-id "t"})
(def no-squares {:status :absent :kind :occurrence-squares-not-authored})
(def some-squares {:status :current :entries {:x 1}})
(def template {:status :absent :kind :target-head-template-only :source-path src})

(def cases-b
  [["digest_failure_instance / digest_precedes_squares_instance"
    [:failed [:target-head-template-only] [{}] [] nil 0]
    #(composed {:digest template :reading present :squares no-squares :require? true})]
   ["source_unreadable_instance (exception inside policy-family)"
    [:failed [:target-source-unreadable] [{}] [] nil 1]
    #(composed {:digest "d" :reading present :squares some-squares :require? false :throw-in-family? true})]
   ["source unreadable (source file missing at slurp)"
    [:failed [:target-source-unreadable] [{}] [] nil 1]
    #(composed {:digest "d" :reading present :squares some-squares :require? false
                :source-path "/tmp/c27/r6b/no-such-file.md"})]
   ["required_squares_absent_instance (reason plus the two digests)"
    [:failed [:occurrence-squares-not-authored] [{:excerpt-digest "e11" :analysis-digest "a22"}] [] nil 1]
    #(composed {:digest "d" :reading present :squares no-squares :require? true})]
   ["successful_family_instance (contract attached)"
    [:computed [] [] [{:contract :fixture}] some-squares 1]
    #(composed {:digest "d" :reading present :squares some-squares :require? true})]
   ["absent_reading_skips_squares_instance (empty squares passed)"
    [:computed [] [] [{:contract :fixture}] {:entries {}} 0]
    #(composed {:digest "d" :reading absent-reading :squares no-squares :require? true})]
   ["optional_squares_absent_instance (absent record passed on)"
    [:computed [] [] [{:contract :fixture}] no-squares 1]
    #(composed {:digest "d" :reading present :squares no-squares :require? false})]])

(def cases (into cases cases-b))

;; ---- Part c1: `policyFamilyLedger`, the family row's ordered failure list ----
;; The two absent-reading cases call the real `policy-family` with literals.
;; For a present reading the Lean takes the kept policies and each failure
;; group as inputs, so the other cases replace the private helpers that
;; produce them (reading policies, retained revisions, void occurrences,
;; reading patterns, retraction) with fixed results and check only the order
;; in which `policy-family` concatenates the failures, and the status.
(require '[futon2.aif.cascade-shape-g :as shape-g]
         '[futon2.aif.pattern-retraction :as retraction]
         '[futon2.aif.policy-authoring-resolution :as authoring])

(defn- ledger
  [{:keys [policies voids retained seeds graph retract-failures]
    :or {policies [{:target "t" :id :p}] voids #{} retained [] seeds ["ok"]
         graph {:pattern-ids ["ok" "isolated"] :edges [{:a "ok" :b "ok2"}]} retract-failures []}}]
  (with-redefs-fn
    {#'futon2.aif.target-policy-family/reading-policies (fn [& _] policies)
     #'futon2.aif.target-policy-family/retained-revision-policies (fn [& _] retained)
     #'futon2.aif.target-policy-family/reading-patterns (fn [_] seeds)
     #'futon2.aif.target-policy-family/without-void-citations (fn [a _] a)
     #'futon2.aif.target-policy-family/retraction-policies (fn [& _] [])
     #'futon2.aif.target-policy-family/reading-slice (fn [_] nil)
     #'sr/void-occurrences (fn [_] voids)
     #'sr/squares (fn [_] nil)
     #'shape-g/structural-identity (fn [p] (:id p))
     #'authoring/for-policy (fn [_] nil)
     #'retraction/retractions (fn [& _] {:retractions [] :failures retract-failures})}
    #(let [f (tf/policy-family {:reading {:status :current :target-id "t" :analysis {}}
                                :graph graph :occurrence-squares {:entries {}}})]
       [(:status f) (count (:policies f)) (mapv :kind (:failures f)) (:failure-count f)])))
(defn- absent-ledger [kind]
  (let [f (tf/policy-family {:reading {:status :absent :kind kind :target-id "t"
                                       :expected-digest "new" :found-digests []}
                             :graph {} :occurrence-squares {:entries {}}})]
    [(:status f) (count (:policies f)) (mapv :kind (:failures f)) (:failure-count f)]))

(def void1 #{["P" 0]})
(def retained-fail [{:retained/failure {:kind :retained-fixture :patterns ["P"]}}])
(def cases-c1
  [["stale_reading_ledger_instance" [:failed 0 [:stale-target-reading] 1] #(absent-ledger :stale-target-reading)]
   ["no_current_reading_ledger_instance" [:failed 0 [:no-current-target-reading] 1]
    #(absent-ledger :no-current-target-reading)]
   ["no failures, one policy" [:computed 1 [] 0] #(ledger {})]
   ["void_failure_group_instance" [:computed 1 [:void-pattern-citation] 1] #(ledger {:voids void1})]
   ["retained_failure_group_instance" [:computed 1 [:retained-fixture] 1] #(ledger {:retained retained-fail})]
   ["seed_failure_group_instance (one usable seed kept)" [:computed 1 [:seed-not-in-graph :isolated-seed] 2]
    #(ledger {:seeds ["unknown" "isolated" "ok"]})]
   ["retraction_failure_group_instance" [:computed 1 [:retraction-fixture] 1]
    #(ledger {:retract-failures [{:kind :retraction-fixture}]})]
   ["empty_failure_group_instance" [:failed 0 [:empty-policy-family] 1] #(ledger {:policies []})]
   ["two_failure_groups_order_instance" [:computed 1 [:void-pattern-citation :retained-fixture] 2]
    #(ledger {:voids void1 :retained retained-fail})]
   ["all_five_failure_groups_order_instance"
    [:failed 0 [:void-pattern-citation :retained-fixture :seed-not-in-graph :isolated-seed
                :retraction-fixture :empty-policy-family] 6]
    #(ledger {:policies [] :voids void1 :retained retained-fail :seeds ["unknown" "isolated" "ok"]
              :retract-failures [{:kind :retraction-fixture}]})]
   ["empty_with_other_failures_instance" [:failed 0 [:void-pattern-citation :retraction-fixture :empty-policy-family] 3]
    #(ledger {:policies [] :voids void1 :retract-failures [{:kind :retraction-fixture}]})]
   ["computed_with_failures_instance" [:computed 1 [:void-pattern-citation :retraction-fixture] 2]
    #(ledger {:voids void1 :retract-failures [{:kind :retraction-fixture}]})]
   ["no usable seed: the family's own retraction failure, after the seed failures"
    [:computed 1 [:seed-not-in-graph :no-usable-retraction-seed] 2]
    #(ledger {:seeds ["unknown"]})]])

(def cases (into cases cases-c1))

;; ---- Part c2: `keptPolicies` and `excludedRetractionIds` ----
;; The real `policy-family` and its real `deduplicate` run. The helpers that
;; PRODUCE the reported policies, retained revisions and retraction policies
;; are replaced by fixed lists, and structural identity is each fixture's
;; `:id`. `stable-id` is the real one. Each result is: kept policies as
;; [identity kind carries-retained-provenance?], the excluded retraction ids,
;; and the [:as-policy :provenance-attached] counts.
(defn- pol [id] {:target "t" :id id :kind :alternative})
(defn- ret [id] {:target "t" :id id :kind :retained-revision :retained-revision {:rev id}
                 :structural-identity id})
(defn- retr [id] {:target "t" :id id :kind :retraction})
(def stable-id @#'futon2.aif.target-policy-family/stable-id)
(defn- kept [{:keys [reported retained retractions] :or {retained [] retractions []}}]
  (with-redefs-fn
    {#'futon2.aif.target-policy-family/reading-policies (fn [& _] reported)
     #'futon2.aif.target-policy-family/retained-revision-policies (fn [& _] retained)
     #'futon2.aif.target-policy-family/reading-patterns (fn [_] ["ok"])
     #'futon2.aif.target-policy-family/without-void-citations (fn [a _] a)
     #'futon2.aif.target-policy-family/retraction-policies (fn [& _] retractions)
     #'futon2.aif.target-policy-family/reading-slice (fn [_] nil)
     #'sr/void-occurrences (fn [_] #{})
     #'sr/squares (fn [_] nil)
     #'shape-g/structural-identity (fn [p] (:id p))
     #'authoring/for-policy (fn [_] nil)
     #'retraction/retractions (fn [& _] {:retractions [] :failures []})}
    #(let [f (tf/policy-family {:reading {:status :current :target-id "t" :analysis {}}
                                :graph {:pattern-ids ["ok"] :edges [{:a "ok" :b "ok2"}]}
                                :occurrence-squares {:entries {}}})]
       [(mapv (juxt :id :kind (comp some? :retained-revision)) (:policies f))
        (get-in f [:provenance :retraction :excluded-policy-ids])
        ((juxt :as-policy :provenance-attached) (:retained-revisions f))])))

(def cases-c2
  [["duplicate_reported_first_kept_instance" [[[1 :alternative false] [2 :alternative false]] [] [0 0]]
    #(kept {:reported [(pol 1) (assoc (pol 1) :second true) (pol 2)]})]
   ["retained_twin_attaches_instance" [[[1 :alternative true]] [] [0 1]]
    #(kept {:reported [(pol 1)] :retained [(ret 1)]})]
   ["retained_non_twin_appends_instance" [[[1 :alternative false] [2 :retained-revision true]] [] [1 0]]
    #(kept {:reported [(pol 1)] :retained [(ret 2)]})]
   ["duplicate_new_retained_first_kept_instance" [[[1 :alternative false] [2 :retained-revision true]] [] [2 0]]
    #(kept {:reported [(pol 1)] :retained [(ret 2) (ret 2)]})]
   ["retraction_only_excluded_instance" [[[1 :alternative false]] [(stable-id "t" 2)] [0 0]]
    #(kept {:reported [(pol 1)] :retractions [(retr 2)]})]
   ["retraction_equal_reported_has_no_excluded_id_instance" [[[1 :alternative false]] [] [0 0]]
    #(kept {:reported [(pol 1)] :retractions [(retr 1)]})]
   ["empty_reported_one_retained_instance" [[[2 :retained-revision true]] [] [1 0]]
    #(kept {:reported [] :retained [(ret 2)]})]
   ["first duplicate is the one kept (the second carries a marker)" [false]
    #(with-redefs-fn
       {#'shape-g/structural-identity (fn [p] (:id p)) #'authoring/for-policy (fn [_] nil)}
       (fn [] [(boolean (:second (first (@#'futon2.aif.target-policy-family/deduplicate
                                         [(pol 1) (assoc (pol 1) :second true)]))))]))]])

(def cases (into cases cases-c2))

;; ---- Part c3: `policyFamily_whole_row_instance` ----
;; One row through the real `policy-family`: a reported duplicate, a retained
;; twin, one retraction-only policy and one void citation. Same substitutions
;; as part c2, plus one void occurrence.
(defn- whole-row []
  (with-redefs-fn
    {#'futon2.aif.target-policy-family/reading-policies (fn [& _] [(pol 1) (assoc (pol 1) :second true)])
     #'futon2.aif.target-policy-family/retained-revision-policies (fn [& _] [(ret 1)])
     #'futon2.aif.target-policy-family/reading-patterns (fn [_] ["ok"])
     #'futon2.aif.target-policy-family/without-void-citations (fn [a _] a)
     #'futon2.aif.target-policy-family/retraction-policies (fn [& _] [(retr 2)])
     #'futon2.aif.target-policy-family/reading-slice (fn [_] nil)
     #'sr/void-occurrences (fn [_] #{["P" 0]})
     #'sr/squares (fn [_] nil)
     #'shape-g/structural-identity (fn [p] (:id p))
     #'authoring/for-policy (fn [_] nil)
     #'retraction/retractions (fn [& _] {:retractions [] :failures []})}
    #(let [f (tf/policy-family {:reading {:status :current :target-id "t" :analysis {}}
                                :graph {:pattern-ids ["ok"] :edges [{:a "ok" :b "ok2"}]}
                                :occurrence-squares {:entries {}}})]
       [(:status f) (:target-id f)
        (mapv (juxt :id (comp some? :retained-revision)) (:policies f))
        (mapv :kind (:failures f))
        (get-in f [:provenance :retraction :excluded-policy-ids])
        (:distinct-count f) (:failure-count f)])))

(def cases (conj cases
                 ["policyFamily_whole_row_instance"
                  [:computed "t" [[1 true]] [:void-pattern-citation] [(stable-id "t" 2)] 1 1]
                  whole-row]))

(let [results (mapv (fn [[n expected f]] (let [got (f)] [n expected got (= expected got)])) cases)]
  (doseq [[n e g ok] results] (println (if ok "agree " "DIFFER") n "| lean" e "| clojure" g))
  (println (count (filter last results)) "of" (count results) "agree")
  (System/exit (if (every? last results) 0 1)))
