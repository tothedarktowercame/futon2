(ns futon2.aif.wm.lifecycle-hole-enaction-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing use-fixtures]]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.wm.lifecycle-exit-order :as exits]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-context :as context]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-enaction :as e]
            [futon2.aif.wm.lifecycle-hole-lines :as lines]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-write-back :as write]
            [futon2.aif.wm.lifecycle-write-back-test :as fixture])
  (:import [java.nio.file Files]
           [java.util Arrays]))

(defn- bytes-of [path]
  (Files/readAllBytes (.toPath (io/file path))))

(defn- live-hashes []
  (into (sorted-map)
        (for [file (.listFiles fixture/live-dir)
              :when (and (.isFile file) (str/ends-with? (.getName file) ".md"))]
          [(.getName file) (identity/sha256 (bytes-of file))])))

(use-fixtures :once
  (fn [run]
    (let [before (live-hashes)]
      (is (seq before))
      (try (run)
           (finally (is (= before (live-hashes)) "Live mission bytes unchanged"))))))

(def nine {#{:nine} 1})
(def only-return {#{} 1})
(def return-receipt {:tokens {:author 0 :judge 0 :instrument 0}})
(def both (assoc nine #{:four} 1))
(def tokens-by-cost
  {:low {:author 30000 :judge 15000 :instrument 5000}
   :medium {:author 50001 :judge 0 :instrument 0}
   :high {:author 200001 :judge 0 :instrument 0}
   :over-budget {:author 1000001 :judge 0 :instrument 0}})
(def passing {:hole-id "A9" :author "claude-67" :judge "plan"
              :instrument {:modality "replay" :revision "instrument-v1"
                           :code-hash "fixture-code" :reliability 9/10}
              :artifact-revision "fixture-revision" :tokens (:low tokens-by-cost)
              :evidence {:tag :independent-replay :receipt "proof"}
              :value :passing-witness})
(def mismatch (assoc passing :value :recorded-mismatch :tokens (:high tokens-by-cost)))

(defn post-text []
  (str/replace-first (fixture/fixture-text) "### Breadcrumb A1 — typed —"
                     "### Breadcrumb A1 — filled —"))

(defn example-text []
  ;; Lean high and low are supplied claims. K3 reads them from the copy.
  (-> (post-text)
      (str/replace-first #"(?s)(### Breadcrumb A4 — .*?Belief: )1/2" "$13/4")
      (str/replace-first #"(?s)(### Breadcrumb A9 — .*?Belief: )1/2" "$11/4")))

(defn pin-for [path]
  {:reading (:reading (p1/read-hole-file path))
   :owner {:one "A1" :two "A2" :three "A3" :four "A4" :five "A5" :nine "A9"}})

(defn run-example [habit seen]
  (fixture/with-repo (example-text)
    (fn [path]
      (let [pin (pin-for path)
            before (bytes-of path)
            result (e/enact! path pin habit "plan" seen fixture/stamped)
            after (bytes-of path)]
        (is (= (identity/sha256 before) (get-in result [:before :reading :content-sha256])))
        (is (= (identity/sha256 after) (get-in result [:after :reading :content-sha256])))
        (is (= (p1/read-hole-file path) (dissoc (:after result) :exits)))
        (is (Arrays/equals after (get-in result [:write :bytes])))
        (is (= (get-in result [:before :exits]) (get-in result [:after :exits])
               (:exits (exits/read-exits (String. ^bytes after "UTF-8")))))
        (is (not (Arrays/equals before after)))
        (is (= :ok (get-in result [:commit :status])))
        (is (= 1 (count (lines/read-lines (:after result) (slurp path)))))
        (is (e/enaction-ok? result))
        result))))

(def indexed-receipts
  [[:observation passing]
   [:observation mismatch]
   [:no-verdict (assoc return-receipt :hole-id "A9" :author "claude-67" :judge "plan"
                       :job-id "invoke:fixture:1" :state "timeout")]])

(deftest indexed-chain-commits-and-replays
  (doseq [[kind receipt] indexed-receipts]
    (fixture/with-indexed-repo
      (fn [repo path catalogue]
        (let [before (e/snapshot path)
              pin {:reading (:reading before) :owner (:owners catalogue)}
              unit #{(first (:order catalogue))}
              habit {unit 1 #{} 1}
              {:keys [decision dispatch]} (e/select-dispatch before pin habit "plan" nil)
              at "2026-12-29T16:32Z"
              args [before pin habit decision dispatch receipt fixture/stamped at]
              original (bytes-of path)
              head (str/trim (fixture/git repo "rev-parse" "HEAD"))
              refused (apply e/continue-chain! args)]
          (is (= :missing-catalogue (:reason refused)))
          (is (nil? (:commit refused)))
          (is (Arrays/equals original (bytes-of path)))
          (is (= head (str/trim (fixture/git repo "rev-parse" "HEAD"))))
          (let [result (apply e/continue-chain! (conj args catalogue))
                commit (get-in result [:commit :commit])
                pinned (fixture/git repo "show" (str head ":apparatus.md"))
                published (fixture/git repo "show" "HEAD:apparatus.md")
                entries (lines/read-lines (p1/read-hole-file path) published)
                entry (last entries)
                pair (lines/line->inputs entry pinned catalogue)
                [record replay] pair
                {:keys [table pin]} (meta pair)
                reader (if (= kind :observation) observation/read-observation observation/read-no-verdict)
                pass? (= :passing-witness (:value receipt))]
            (is (= :ok (get-in result [:commit :status])))
            (is (= head (:commit dispatch) (get-in entry [:fields :pin :commit])))
            (is (= commit (str/trim (fixture/git repo "rev-parse" "HEAD"))))
            (is (= "apparatus.md" (str/trim (fixture/git repo "diff" "--name-only" head "HEAD"))))
            (is (= "" (fixture/git repo "status" "--porcelain")))
            (is (= published (slurp path :encoding "UTF-8")))
            (is (= [:fit kind] (mapv :kind entries)))
            (let [after (:after result)
                  next-pin (assoc pin :reading (:reading after))
                  next-step (e/select-dispatch after next-pin habit "plan" nil catalogue)]
              (is (= :missing-catalogue
                     (:reason (e/select-dispatch after next-pin habit "plan" nil))))
              (is (= (:counts result) (update-keys (get-in next-step [:decision :columns]) first)))
              (is (= 25/2 (reduce + (get-in next-step [:decision :columns #{"A9"}])))))
            (is (= "A9" (:hole-id entry)))
            (is (= unit (:enacted result) (:unit record)))
            (is (= (first unit) (get-in entry [:fields :unit])))
            (is (= habit (:handed record)))
            (is (= (:checked result) (reader table pin record replay)))
            (is (= (if pass? :filled :typed) (get-in result [:after :holes 1 :typing :kind])))
            (is (= (if pass? 1 0) (count (re-seq #"(?m)^Record:" published))))
            (is (= (if pass? (write/fill-text pinned (dissoc before :exits) "A9" fixture/stamped)
                       pinned)
                   (str/replace published (str "\n" (get-in result [:write :line])) "")))))))))

(deftest indexed-enact-forwards-catalogue
  (fixture/with-indexed-repo
    (fn [_ path catalogue]
      (let [pin {:reading (:reading (p1/read-hole-file path)) :owner (:owners catalogue)}
            habit {#{(first (:order catalogue))} 1}
            result (e/enact! path pin habit "plan" nil mismatch nil catalogue)]
        (is (= :ok (get-in result [:commit :status])))
        (is (= :recorded-mismatch (get-in result [:up :value])))))))

(deftest accepted-and-effects
  (let [{:keys [choice dispatch before after up]} (run-example nine passing)
        rows (:holes before)
        next (:holes after)]
    (is (= :selected (:status choice)))
    (is (= #{:nine} (:unit choice) (:selected dispatch) (:unit dispatch)))
    (is (= "A9" (get-in choice [:models #{:nine} :hole]) (:hole-id up)))
    (is (= {:kind :verdict :hole-id "A9" :value :passing-witness} up))
    (is (= [3/4 1/4] (mapv :belief [(nth rows 3) (nth rows 8)])))
    (is (= [[:HEAD :not-started] [:IDENTIFY :not-started] [:MAP :not-started] [:DERIVE :not-started]
            [:ARGUE :not-started] [:VERIFY :not-started] [:INSTANTIATE :not-started]
            [:DOCUMENT :not-started]]
           (:exits before) (:exits after)))
    (is (= (mapv #(dissoc % :span) (assoc-in rows [8 :typing :kind] :filled))
           (mapv #(dissoc % :span) next)))
    (is (context/waiting-on? rows (nth rows 6) "A9"))
    (is (not (context/waiting-on? next (nth next 6) "A9")))
    (is (not (context/waiting? next (nth next 6))))
    (is (= (nth rows 3) (nth next 3)))))

(deftest mismatch-and-return-change-nothing
  (let [[failure returned]
        (with-redefs [write/write-fill! (fn [& _] (throw (ex-info "Unexpected fill" {})))]
          [(run-example nine mismatch) (run-example only-return return-receipt)])]
    (is (= {:kind :verdict :hole-id "A9" :value :recorded-mismatch} (:up failure)))
    (is (= {:kind :returned} (:up returned)))
    (is (= #{} (get-in returned [:dispatch :unit])))
    (is (= :plan (get-in returned [:dispatch :recipient])))
    (doseq [result [failure returned]]
      (is (= (mapv #(dissoc % :span) (get-in result [:before :holes]))
             (mapv #(dissoc % :span) (get-in result [:after :holes]))))
      (is (= (:exits (:before result)) (:exits (:after result))))
      (is (= (:counts result) (update-keys (:columns (choice/replay (:after result) nil)) first))))))

(deftest written-phase-verdict-is-preserved
  (let [text (str/replace-first (example-text) "**MAP exit:**" "**MAP exit: Met.**")]
    (fixture/with-repo text
      (fn [path]
        (let [result (e/enact! path (pin-for path) nine "plan" passing fixture/stamped)]
          (is (e/enaction-ok? result))
          (is (= [[:HEAD :not-started] [:IDENTIFY :not-started] [:MAP :met] [:DERIVE :not-started]
                  [:ARGUE :not-started] [:VERIFY :not-started] [:INSTANTIATE :not-started]
                  [:DOCUMENT :not-started]]
                 (get-in result [:before :exits]) (get-in result [:after :exits]))))))))

(deftest changed-verdict-after-publication
  ;; The replacement writer changes a verdict before the real commit.
  ;; The published table and bytes agree, so the exit check must catch it.
  (let [text (str/replace-first (example-text) "**MAP exit:**" "**MAP exit: Met.**")
        append write/append-line!]
    (doseq [[replacement reason] [["**MAP exit: Not met.**" :invalid-enaction]
                                  ["**MAP exit: Met.**\n**MAP exit: Not met.**" :duplicate-exit-verdict]]]
      (fixture/with-repo text
        (fn [path]
          (let [repo (.getParentFile (io/file path))
                result (with-redefs [write/append-line!
                                     (fn [& args]
                                       (let [written (apply append args)
                                             changed (str/replace-first (slurp path :encoding "UTF-8")
                                                                        "**MAP exit: Met.**" replacement)]
                                         (spit path changed :encoding "UTF-8")
                                         (assoc written :bytes (bytes-of path)
                                                :table (p1/read-hole-file path))))]
                         (e/enact! path (pin-for path) nine "plan" passing fixture/stamped))]
            (is (= :refused (:status result)))
            (is (= reason (:reason result)))
            (is (= :ok (get-in result [:checked :status])))
            (is (= :ok (get-in result [:write :status])))
            (is (= :ok (get-in result [:commit :status])))
            (is (= (get-in result [:commit :commit]) (str/trim (fixture/git repo "rev-parse" "HEAD"))))
            (is (= (slurp path :encoding "UTF-8") (fixture/git repo "show" "HEAD:apparatus.md")))
            (is (= "" (fixture/git repo "status" "--porcelain")))
            (is (Arrays/equals (bytes-of path) (get-in result [:write :bytes])))
            (if (= reason :duplicate-exit-verdict)
              (do (is (= :MAP (:stage result)))
                  (is (= [218 219] (:lines result))))
              (is (= [:MAP :not-met] (get-in result [:after :exits 2]))))))))))

(deftest altered-snapshots-are-refused
  (let [accepted (run-example nine passing)
        failed (run-example nine mismatch)
        returned (run-example only-return return-receipt)]
    (testing "second_change"
      (is (not (e/enaction-ok? (assoc-in accepted [:after :holes 3 :typing :kind] :filled)))))
    (testing "mismatch_fill_refused"
      (is (not (e/enaction-ok? (assoc failed :after (:after accepted))))))
    (testing "return_changed"
      (is (not (e/enaction-ok? (assoc returned :after (:after accepted))))))
    (testing "phases"
      (is (not (e/enaction-ok? (assoc-in accepted [:after :exits] [[:MAP :met]])))))))

(deftest choice-dispatch-and-message-identities
  (let [failed (run-example nine mismatch)
        returned (run-example only-return return-receipt)
        alias-pin (assoc-in (get-in failed [:choice :pin]) [:owner :alias] "A9")
        habit (assoc nine #{:alias} 1/2)
        picked (choice/mission-step (:before failed) alias-pin habit (get-in failed [:choice :columns]))
        other (dispatch/dispatch (:before failed) alias-pin habit #{:alias} "plan")
        different-unit (assoc failed :choice (assoc picked :pin alias-pin :handed habit)
                              :dispatch other)]
    (is (= #{:nine} (:unit picked)))
    (is (dispatch/dispatch-ok? (:before failed) alias-pin habit other))
    (is (not (e/enaction-ok? different-unit)))
    (is (not (e/enaction-ok? (assoc-in different-unit [:choice :unit] #{:alias}))))
    (is (not (e/enaction-ok? (assoc-in failed [:choice :unit] #{:four}))))
    (is (not (e/enaction-ok? (assoc-in failed [:choice :models #{:nine} :hole] "A4"))))
    (is (not (e/enaction-ok? (assoc-in failed [:seen :hole-id] "A4"))))
    (is (not (e/enaction-ok? (assoc-in failed [:up :hole-id] "A4"))))
    (is (not (e/enaction-ok? (assoc-in failed [:up :value] :passing-witness))))
    (is (not (e/enaction-ok? (assoc returned :up (:up failed)))))
    (is (not (e/enaction-ok? (assoc-in failed [:seen :author] "other"))))
    (is (not (e/enaction-ok? (update failed :seen dissoc :instrument))))
    (is (not (e/enaction-ok? (assoc-in failed [:dispatch :recipient] :plan))))
    (is (not (e/enaction-ok? (assoc-in failed [:dispatch :above] nil))))))

(defn refusal [path habit above seen line]
  (let [before (bytes-of path)
        result (e/enact! path (pin-for path) habit above seen line)]
    (is (Arrays/equals before (bytes-of path)))
    (is (= :refused (:status result)))
    result))

(deftest refused-inputs-preserve-bytes
  (fixture/with-repo (example-text)
    (fn [path]
      (doseq [[label habit above seen line reason]
              [[:wrong-hole nine "plan" (assoc passing :hole-id "A4") fixture/stamped :wrong-hole]
               [:wrong-author nine "plan" (assoc passing :author "other") fixture/stamped :wrong-author]
               [:wrong-mismatch nine "plan" (assoc mismatch :hole-id "A4") nil :wrong-hole]
               [:missing-instrument nine "plan" (dissoc passing :instrument) fixture/stamped :invalid-instrument]
               [:missing-observation nine "plan" nil nil :invalid-enaction]
               [:missing-return-tokens only-return "plan" nil nil :invalid-tokens]
               [:unexpected-observation only-return "plan" mismatch nil :return-has-verdict-fields]
               [:missing-habit nil "plan" nil nil :no-handed-habit]
               [:no-judge nine "claude-67" passing fixture/stamped :no-independent-judge]
               [:missing-date nine "plan" passing "bad" :missing-date-stamp]]]
        (testing (name label)
          (is (= reason (:reason (refusal path habit above seen line))))))))
  (fixture/with-repo (post-text)
    (fn [path]
      (is (= :wrong-hole (:reason (refusal path both "plan" passing fixture/stamped)))))))
