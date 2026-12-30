(ns futon2.aif.mission-reading-test
  "Mission reading validation and inspection of stated criteria."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.flight :as flight]
            [futon2.aif.mission-reading :as mr]
            [futon2.aif.want-interpretation :as wi])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(def roots (atom []))
(use-fixtures :each
  (fn [f] (try (f) (finally
                     (doseq [root @roots file (reverse (file-seq root))] (Files/delete (.toPath file)))
                     (reset! roots [])))))

(defn- store []
  (let [d (.toFile (Files/createTempDirectory "reading-store" (make-array FileAttribute 0)))]
    (swap! roots conj d) (.getCanonicalPath d)))

(def f11-text (slurp "test/fixtures/mission-criteria/M-f11-find-production-successor@futon2-22fa0da9.md"))
(def target "M-f11-find-production-successor")

;; a stubbed check: C4 locators whose :decl starts with "OBSERVED" read true
(defn- observe [locs]
  (reduce-kv (fn [acc t l]
               (if (#{:C3 :C4 :C5 :C6} (:class l))
                 (cond-> (assoc-in acc [:results t] {})
                   (str/starts-with? (str (:decl l)) "OBSERVED") (update :observed conj t))
                 (assoc-in acc [:refused t] {:status :missing :kind :no-mechanical-check})))
             {:observed #{} :results {} :refused {}} locs))

(defn- f11-flight [s]
  (flight/start {:target target :chosen-because {:kind :requested}}
                {:kind :a-exits :repo "futon2" :path "holes/missions/M-f11-find-production-successor.md"
                 :store s :read-text (fn [& _] f11-text)
                 :observe #(contains? (:observed (observe {::t %})) ::t)}
                {:id "flight-f11"}))

(deftest validate-locator-cases
  (let [issued {:kind :locator :target target :want {:token :exit/hx}
                :criterion {:stated "- Discharge or amend the `find` sorry."}}
        good {:locator {:class :C4 :repo "futon2" :sha "HEAD" :path "p" :decl "OBSERVED x"}
              :cue {:quote "amend the `find` sorry"} :reading "r"}
        v #(mr/validate-locator issued % {:observe observe})
        reasons #(set (map :reason (:reasons (v %))))]
    (is (= {:status :valid :locator (:locator good) :observed true} (v good)))
    (testing "a judgement class is not a checkable locator"
      (is (contains? (reasons (assoc-in good [:locator :class] :J)) :class-not-checkable)))
    (is (contains? (reasons (update good :locator dissoc :decl)) :locator-fields-missing))
    (is (contains? (reasons (assoc-in good [:cue :quote] "words not in the criterion")) :cue-not-in-criterion))
    (is (contains? (reasons (assoc good :reading "")) :reading-not-stated))
    (testing "a check that refuses (an unknown sha, say) is not a locator"
      (is (= [{:reason :check-refused :refusal {:status :missing :kind :unknown-sha}}]
             (:reasons (mr/validate-locator issued good
                                            {:observe (fn [m] {:observed #{} :results {}
                                                               :refused {(ffirst m) {:status :missing :kind :unknown-sha}}})})))))))

(deftest validate-criteria-cases
  (let [text "# M\n\n## Goal\n\nThe docbook lists this mission.\nIt links the page.\n"
        issued {:kind :criteria :target "M"}
        ok {:criteria [{:statement "docbook lists it" :cue {:lines [5 6] :quote "The docbook lists this mission.\nIt links the page."}}]}]
    (is (= :valid (:status (mr/validate-criteria issued ok text))))
    (is (= :extracted-criterion (get-in (mr/validate-criteria issued ok text) [:criteria 0 :kind])))
    (testing "one cue that does not resolve refuses the whole reply"
      (is (= :rejected (:status (mr/validate-criteria issued (update ok :criteria conj {:statement "x" :cue {:lines [3 3] :quote "## Not the text"}}) text)))))
    (is (= [{:reason :no-criteria}] (:reasons (mr/validate-criteria issued {:criteria []} text))))))

(deftest a-stated-verdict-is-never-asked-for-a-locator
  (let [text (slurp "test/fixtures/mission-criteria/M-futon-seams@futon3c-071dee27.md")
        f (flight/start {:target "M-futon-seams" :chosen-because {:kind :requested}}
                        {:kind :a-exits :repo "futon3c" :path "p" :store (store) :read-text (fn [& _] text)
                         :observe (constantly false)} {:id "f"})]
    (is (= {:criteria? false :locators []}
           (select-keys (get-in (flight/click-wants f {}) [:source :readings-needed]) [:criteria? :locators])))))

(deftest a-checkbox-want-carries-its-task-line-as-criterion
  ;; the M-f11 plan showed the repair-024 checkbox want with no criterion, so
  ;; its interpretation request would end :no-criterion
  (let [decl "- [x] Publish the strict successful successor link for repair-024, or retain the typed failure without resolution."
        f (f11-flight (store))
        cw (flight/click-wants f {:wants {target [:hole/h2045faa0e7cc]}
                                  :locators {target {:hole/h2045faa0e7cc {:class :C4 :decl decl}}}})
        c (get-in cw [:source :criteria-by-token :hole/h2045faa0e7cc])]
    (is (= :checkbox-task (:kind c)))
    (is (str/starts-with? (:stated c) "- [ ] Publish the strict"))
    (testing "and the request cites it where it stands in the mission"
      (is (= [102 102] (:lines (wi/citation-for "src" f11-text c)))))))

;; ---------------------------------------------------------------------------
;; Questions (Joe: a genuinely unclear mission yields good questions logged,
;; not a refusal and not bad work against a vague specification)

(def unclear-text
  (str/join "\n" ["# M-unclear" "" "**Owner:** **claude-3** (by assignment)" "" "## Motivation" ""
                  "Make the seam better." "" "## Notes" "" "Other text." ""]))

(def question {:question "Better in what respect?"
               :span {:lines [7 7] :quote "Make the seam better."}
               :alternatives ["fewer call sites cross it" "it is documented" "a second implementation exists"]})

(deftest questions-must-be-anchored-and-offer-readings
  (let [issued {:kind :criteria :target "M-unclear"}
        v #(mr/validate-criteria issued % unclear-text)
        reasons #(set (map :reason (:reasons (v %))))]
    (is (= :valid (:status (v {:questions [question]}))))
    (testing "bad case: a question with no span refuses the whole reply"
      (is (= :rejected (:status (v {:questions [(dissoc question :span)]}))))
      (is (contains? (reasons {:questions [(dissoc question :span)]}) :question-without-span)))
    (is (contains? (reasons {:questions [(assoc-in question [:span :quote] "Not the text.")]}) :question-span-does-not-resolve))
    (is (contains? (reasons {:questions [(assoc question :alternatives ["only one"])]}) :question-without-alternatives))
    (testing "a reply may mix clear criteria and questions"
      (is (= :valid (:status (v {:questions [question]
                                 :criteria [{:statement "notes exist" :cue {:lines [11 11] :quote "Other text."}}]})))))))

(def line-48 {:lines [48 49] :quote "Repair-024 is resolved only after this mission's ordinary gates produce strict\ndurable terminal evidence. A failure—especially"})
(def checkbox :hole/h2045faa0e7cc)
(def acceptance-box :hole/h9ab212b3281d)

(deftest validate-constraints-cases
  (let [issued {:kind :constraints :known [{:token checkbox} {:token acceptance-box}]}
        v #(mr/validate-constraints issued % f11-text)
        edge {:want checkbox :requires acceptance-box :cue line-48}]
    (is (= [{:want checkbox :requires acceptance-box :by :machine-reading :line 48 :quote (:quote line-48)}]
           (:constraints (v {:constraints [edge]}))))
    (is (= :valid (:status (v {:constraints []}))) "none stated is an answer")
    (testing "one bad edge refuses the reply"
      (is (= :rejected (:status (v {:constraints [edge (assoc edge :requires :exit/hnot-a-known-token)]}))))
      ;; An unlisted token on the :want side refuses too; the edge is
      ;; otherwise good, so only the :want check can reject it.
      (let [r (v {:constraints [edge (assoc edge :want :exit/hnot-a-known-token)]})]
        (is (= :rejected (:status r)))
        (is (= [{:reason :edge-token-unknown
                 :edge {:want :exit/hnot-a-known-token :requires acceptance-box}}]
               (:reasons r))))
      (is (= :rejected (:status (v {:constraints [(assoc edge :requires checkbox)]}))))
      (is (= :rejected (:status (v {:constraints [(assoc-in edge [:cue :quote] "not the text")]})))))))

(deftest a-cue-may-quote-across-line-breaks-and-backticks
  ;; kimi-6's M-omni-wm-runner locators (jobs 23974/23976/23977) quoted the
  ;; criteria with line breaks collapsed and backticks dropped
  (let [issued {:kind :locator :want {:token :exit/hx}
                :criterion {:stated "- Gates on both: clj-kondo, check-parens, `clojure -X:test` for the\n  touched namespaces."}}
        good {:locator {:class :C4 :repo "futon2" :sha "HEAD" :path "p" :decl "OBSERVED x"}
              :cue {:quote "Gates on both: clj-kondo, check-parens, clojure -X:test for the touched namespaces"}
              :reading "r"}]
    (is (= :valid (:status (mr/validate-locator issued good {:observe observe}))))
    (is (= :rejected (:status (mr/validate-locator issued (assoc-in good [:cue :quote] "Gates on neither") {:observe observe}))))))

;; ---------------------------------------------------------------------------
