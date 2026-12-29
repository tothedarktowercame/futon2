(ns futon2.aif.wm.lifecycle-hole-table-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-hole-table :as table])
  (:import [java.nio.charset StandardCharsets]))

;; Exact bytes from futon0 acd3c53f:holes/missions/M-mission-bookkeeping.md.
(def fixture (io/resource "fixtures/wm-p1/M-mission-bookkeeping.md"))
(def pinned (slurp fixture :encoding "UTF-8"))

(defn- read-text [text]
  (table/read-hole-table {:path "fixture.md" :text text}))

(deftest needs-preserve-absence-and-file-order
  (let [text (str "## Breadcrumbs\n"
                  "### Breadcrumb A — untyped — first\nResolver: agent reader\nScope: in scope\n"
                  "Needs: C, B, C\n"
                  "### Breadcrumb B — untyped — second\nResolver: operator\nScope: set aside\n"
                  "Needs: none\n"
                  "### Breadcrumb C — untyped — third\nResolver: agent reader\nScope: in scope\n")
        {:keys [status holes]} (read-text text)]
    (is (= :ok status))
    (is (every? #(contains? % :needs) holes))
    (is (= [["C" "B" "C"] [] nil] (mapv :needs holes)))
    (is (= :ok (:status (read-text (str/replace text "Needs: none" "Needs: A")))))
    (is (= {:status :refused :reason :unknown-need :line 5 :id "X"}
           (read-text (str/replace text "C, B, C" "C, X, B"))))
    (is (= {:status :refused :reason :malformed-needs :line 5}
           (read-text (str/replace text "C, B, C" "C,"))))
    (is (= {:status :refused :reason :duplicate-needs :line 5}
           (read-text (str/replace text "C, B, C" "C\nNeeds: B"))))))

(deftest optional-exact-belief
  (let [header (str "## Breadcrumbs\n### Breadcrumb H — typed — claim\n"
                    "Resolver: agent reader\nScope: in scope\nStatement: claim\n")
        parse #(read-text (str header %))]
    (is (not (contains? (first (:holes (parse ""))) :belief)))
    (doseq [[literal expected] [["3/4" 3/4] ["0" 0] ["1" 1] ["0/9" 0] ["7/7" 1]]]
      (is (= expected (get-in (parse (str "Belief: " literal)) [:holes 0 :belief]))))
    (doseq [[literal reason] [["5/4" :belief-out-of-range] ["-1/2" :belief-out-of-range]
                              ["0.75" :malformed-belief] ["1/0" :malformed-belief]
                              ["2" :belief-out-of-range] ["" :malformed-belief]
                              ["1/4\nBelief: 3/4" :duplicate-belief]]]
      (is (= {:status :refused :reason reason :line 6}
             (parse (str "Belief: " literal)))))))

(deftest pinned-mission
  (let [{:keys [status reading holes] :as result} (read-text pinned)
        bytes (.getBytes pinned StandardCharsets/UTF_8)
        agent {:kind :agent :identity "claude-67"}
        operator {:kind :operator}]
    (is (= :ok status))
    (is (= {:path "fixture.md"
            :content-sha256 "3ba61df9cee0d25939f4a85f5b132d79550c67689140fb1529b00da91c64ab7e"}
           reading))
    (is (= ["B1" "B2" "B3" "B4"] (mapv :id holes)))
    (is (= [:filled :typed :untyped :untyped] (mapv (comp :kind :typing) holes)))
    (is (= [agent agent operator operator] (mapv :resolver holes)))
    (is (= [:in-scope :in-scope :set-aside :set-aside] (mapv :scope holes)))
    (is (= [[14210 19847] [19847 22343] [22343 23066] [23066 23668]]
           (mapv (juxt :start-byte :end-byte) (map :span holes))))
    (doseq [{:keys [id name typing span]} holes]
      (let [{:keys [start-byte end-byte]} span
            block (String. bytes (int start-byte) (int (- end-byte start-byte))
                           StandardCharsets/UTF_8)]
        (is (= (str "### Breadcrumb " id " — " (clojure.core/name (:kind typing)) " — " name)
               (first (str/split-lines block))))
        (is (= (:statement typing) (second (re-find #"(?m)^Statement: (.+)$" block))))))
    (is (= result (assoc-in (table/read-hole-file (.getPath (io/file fixture)))
                            [:reading :path] "fixture.md")))))

(defn- check-refusal [edited reason line]
  (let [result (read-text edited)]
    (is (= {:status :refused :reason reason :line line}
           (select-keys result [:status :reason :line])))
    (is (not (contains? result :holes)))))

(deftest missing-section
  (check-refusal (str/replace-first pinned "## Breadcrumbs" "## History")
                 :missing-breadcrumbs 1))

(deftest a-section-without-headings-cannot-silently-lose-holes
  (check-refusal (str/replace pinned "### Breadcrumb " "| ")
                 :missing-breadcrumb-headings 251))

(deftest unknown-state
  (check-refusal (str/replace-first pinned "B1 — filled" "B1 — pending")
                 :invalid-state 262))

(deftest typed-without-statement
  (check-refusal (str/replace-first pinned #"(?m)^Statement: one command.*\n" "")
                 :missing-statement 271))

(deftest filled-without-statement
  (check-refusal (str/replace-first pinned #"(?m)^Statement: every mission.*\n" "")
                 :missing-statement 262))

(deftest untyped-with-statement
  (check-refusal (str/replace-first pinned "Scope: set aside pending a ruling"
                                   "Scope: set aside pending a ruling\nStatement: unexpected")
                 :unexpected-statement 285))

(deftest deleted-b2-resolver-is-refused
  (let [b2 (.indexOf pinned "### Breadcrumb B2")
        edited (str (subs pinned 0 b2)
                    (str/replace-first (subs pinned b2) "Resolver: agent claude-67\n" ""))]
    (check-refusal edited :missing-resolver 271)))

(deftest malformed-resolver
  (check-refusal (str/replace-first pinned "Resolver: agent claude-67" "Resolver: agent")
                 :malformed-resolver 265))

(deftest missing-scope
  (check-refusal (str/replace-first pinned "Scope: in scope\n" "")
                 :missing-scope 262))

(deftest malformed-scope
  (check-refusal (str/replace-first pinned "Scope: in scope" "Scope: undecided")
                 :malformed-scope 266))

(deftest duplicate-id
  (check-refusal (str/replace-first pinned "### Breadcrumb B2" "### Breadcrumb B1")
                 :duplicate-id 271))

(deftest byte-spans-preserve-crlf-and-stop-at-any-heading
  (let [text (-> pinned
                 (str/replace-first "## Cascade" "### Other")
                 (str/replace "\n" "\r\n"))
        {:keys [holes]} (read-text text)
        bytes (.getBytes text StandardCharsets/UTF_8)]
    (is (= 4 (count holes)))
    (doseq [{:keys [id span]} holes]
      (let [{:keys [start-byte end-byte]} span]
        (is (str/starts-with? (String. bytes (int start-byte) (int (- end-byte start-byte))
                                       StandardCharsets/UTF_8)
                              (str "### Breadcrumb " id " — ")))
        (is (str/starts-with? (String. bytes (int end-byte) (- (alength bytes) (int end-byte))
                                       StandardCharsets/UTF_8)
                              "### "))))))
