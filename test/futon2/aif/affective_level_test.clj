(ns futon2.aif.affective-level-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.affective-level :as sut]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.policy-prefix-admission :as prefix]
            [futon2.aif.previous-run :as previous-run])
  (:import [java.nio.file Files]))

(defn- decided-decision
  "A minimal decision whose choice is present, so the run's sealed terminal
  is a decided predecessor (a chose-nothing terminal is passed over by
  previous-run/predecessor's undecided skip)."
  []
  (let [action {:target "M-test" :id "M-test/policy-x"
                :precedence {:co-apply {:units [0] :patterns {0 {:pattern-id "p/a"}}}}
                :arrangement {:nodes [{:occurrence-id 0 :pattern "p/a"}]
                              :edges [] :precedence [0]}}]
    {:action (assoc action :policy-key (prefix/reading-policy-key action))}))

(defn- close? [x y] (< (Math/abs (- (double x) (double y))) 1.0e-12))
(def half {:pos 0.5 :neg 0.5})

(deftest example-valence-moves
  (let [result (sut/step sut/hesp-level half 1.25 1.0)]
    (is (close? 7/11 (get-in result [:valence-after-update :pos])))
    (is (close? 4/11 (get-in result [:valence-after-update :neg])))
    (is (close? 23/22 (:beta-prior-next result)))
    (is (close? 0.25 (:charge result)))))

(deftest zero-charge-keeps-valence
  (let [q {:pos 0.3 :neg 0.7}
        updated (sut/valence-update sut/hesp-level q 1.25 1.25)]
    (is (= q updated))))

(deftest rising-precision-favours-positive
  (let [pos (sut/affective-evidence sut/hesp-level 1.25 1.0 :pos)
        neg (sut/affective-evidence sut/hesp-level 1.25 1.0 :neg)]
    (is (> pos neg))))

(deftest flat-level-keeps-beta-prior-over-five-steps
  ;; each step's prior is the previous step's :beta-prior-next, as in a run
  (loop [q {:pos 0.2 :neg 0.8}
         beta (sut/descend sut/flat-level {:pos 0.2 :neg 0.8})
         posterior [0.1 0.3 0.7 1.4 3.0]
         seen []]
    (if-let [beta-bar (first posterior)]
      (let [result (sut/step sut/flat-level q beta beta-bar)]
        (is (close? 1.0 (:beta-prior-next result)))
        (recur (:valence-next result) (:beta-prior-next result)
               (next posterior) (conj seen result)))
      (is (= 5 (count seen))))))

(deftest predict-uses-B-k-j-times-q-j
  ;; a non-identity B, so a transposed product would give 6.7/11, not 7.1/11
  (let [level (assoc sut/hesp-level :B {[:pos :pos] 0.9 [:neg :pos] 0.1
                                        [:pos :neg] 0.2 [:neg :neg] 0.8})
        result (sut/step level half 1.25 1.0)]
    (is (close? (/ 7.1 11) (get-in result [:valence-next :pos])))
    (is (close? (+ (* 0.5 (/ 7.1 11)) (* 2.0 (/ 3.9 11))) (:beta-prior-next result)))))

(deftest malformed-inputs-are-typed-absences
  (testing "an absent posterior is never zero charge"
    (is (= :beta-posterior-absent
           (:reason (sut/step sut/hesp-level half 1.25 {:status :absent})))))
  (testing "a missing posterior is never zero charge either"
    (is (= :beta-posterior-absent
           (:reason (sut/step sut/hesp-level half 1.25 nil)))))
  (testing "rate minus charge must stay positive"
    (is (= :affective-evidence-undefined
           (:reason (sut/step sut/hesp-level half 5.0 1.0)))))
  (testing "a valence belief is a probability vector"
    (is (= :valence-not-probability
           (:reason (sut/step sut/hesp-level {:pos 0.6 :neg 0.6} 1.25 1.0)))))
  (testing "each B column is stochastic"
    (is (= :transition-column-not-stochastic
           (:reason (sut/step (assoc-in sut/hesp-level [:B [:pos :pos]] 0.9)
                              half 1.25 1.0))))))

(deftest valence-carry-distinguishes-cold-start-predecessor-absence-and-update
  (let [precision {:beta-posterior {:status :absent :reason :no-precision-update-on-live-route}}
        cold (sut/valence-carry {:status :absent :reason :no-earlier-started-run} precision)
        old (sut/valence-carry {:status :present :previous-run/id "old" :previous {}} precision)
        unclosed (sut/valence-carry {:status :absent :reason :previous-run-not-closed
                                     :previous-run/id "open"} precision)
        performed (sut/valence-carry {:status :present :previous-run/id "one"
                                      :previous {:valence-carry {:schema :wm/r20-valence-carry-v1
                                                                 :q-after half}}}
                                     {:beta-posterior 1.0})]
    (is (= {:pos 0.5 :neg 0.5} (:q-before cold)))
    (is (= 1.25 (:beta-prior cold)))
    (is (= :beta-posterior-absent (get-in cold [:update :reason])))
    (is (= (:q-before cold) (:q-after cold)))
    (is (= :predecessor-has-no-valence-carry (:reason (:q-before old))))
    (is (= :predecessor-has-no-valence-carry (get-in old [:update :reason])))
    (is (= :not-performed (get-in old [:update :status])))
    (is (= :previous-run-not-closed (:reason (:q-before unclosed))))
    (is (= :not-performed (get-in unclosed [:update :status])))
    (is (= :performed (get-in performed [:update :status])))
    (is (close? 7/11 (get-in performed [:q-after :pos])))))

(deftest missing-carry-is-a-typed-failure-never-a-redeclared-prior
  (let [c (sut/valence-carry {:status :present :previous-run/id "old" :previous {}}
                             {:beta-posterior 1.0})]
    (is (= :predecessor-has-no-valence-carry (:reason (:q-before c))))
    (is (= :not-performed (get-in c [:update :status])))
    (is (= :predecessor-has-no-valence-carry (get-in c [:update :reason])))
    (is (= (:q-before c) (:q-after c)) "the failure is carried, not stepped")
    (is (nil? (:source c)))))

(deftest reasonless-predecessor-is-a-typed-failure
  (let [c (sut/valence-carry {:status :absent} {:beta-posterior 1.0})]
    (is (= :predecessor-status-unknown (:reason (:q-before c))))
    (is (= :not-performed (get-in c [:update :status])))
    (is (= (:q-before c) (:q-after c)))))

(deftest unreadable-carried-q-after-is-a-typed-failure
  (let [prior (sut/carried-valence-prior
               {:status :present :previous-run/id "old"
                :previous {:valence-carry {:schema :wm/r20-valence-carry-v1
                                           :q-after {:status :absent
                                                     :reason :retained-test-q-failure}}}})]
    (is (= :absent (:status prior)))
    (is (= :retained-test-q-failure (:reason prior)))))

(deftest no-earlier-run-is-a-declared-cold-start
  (doseq [reason [:no-earlier-started-run :no-earlier-decided-run]]
    (let [prior (sut/carried-valence-prior {:status :absent :reason reason})]
      (is (= {:pos 0.5 :neg 0.5} (:q prior)) (name reason))
      (is (= 1.25 (:beta-prior prior)) (name reason))
      (is (= {:cold-start :declared :provenance :declared-cold-start-r20-packet}
             (:source prior)) (name reason)))))

(deftest valence-carry-crosses-the-real-sealed-q6-stream
  (let [dir (str (Files/createTempDirectory "r20-valence-carry-" (make-array java.nio.file.attribute.FileAttribute 0)))
        precision {:beta-posterior {:status :absent :reason :no-precision-update-on-live-route}}
        p0 (previous-run/start! dir "one" "2026-10-22T10:00:00Z")
        c1 (sut/valence-carry p0 precision)
        terminal (previous-run/terminal {:run-id "one" :started-at "2026-10-22T10:00:00Z"
                                         :decision (decided-decision)
                                         :valence-carry c1})
        _ (previous-run/close! dir terminal "run-one.edn")
        p1 (previous-run/start! dir "two" "2026-10-22T11:00:00Z")
        c2 (sut/valence-carry p1 precision)]
    (is (= :no-earlier-started-run (:reason p0)))
    (is (= :declared-cold-start-r20-packet (get-in c1 [:source :provenance])))
    (is (= half (:q-before c1)))
    (is (= :present (:status p1)))
    (is (= c1 (get-in p1 [:previous :valence-carry])))
    (is (= (:q-after c1) (:q-before c2)))
    (is (= "one" (get-in c2 [:source :previous-run/id])))))

(deftest tampered-valence-carry-is-caught-by-the-sealed-terminal
  (let [dir (str (Files/createTempDirectory "r20-valence-tamper-" (make-array java.nio.file.attribute.FileAttribute 0)))
        precision {:beta-posterior {:status :absent :reason :no-precision-update-on-live-route}}
        c1 (sut/valence-carry (previous-run/start! dir "one" "2026-10-22T10:00:00Z") precision)
        terminal (previous-run/terminal {:run-id "one" :started-at "2026-10-22T10:00:00Z"
                                         :decision (decided-decision)
                                         :valence-carry c1})
        forged (assoc-in terminal [:valence-carry :q-after] {:pos 0.9 :neg 0.1})
        _ (previous-run/close! dir forged "run-one.edn")
        p1 (previous-run/start! dir "two" "2026-10-22T11:00:00Z")
        prior (sut/carried-valence-prior p1)
        c2 (sut/valence-carry p1 precision)]
    (is (= :previous-terminal-carrier-tampered (:reason p1)))
    (is (= :absent (:status prior)))
    (is (= :previous-terminal-carrier-tampered (:reason prior)))
    (is (= :not-performed (get-in c2 [:update :status])))
    (is (= :previous-terminal-carrier-tampered (:reason (:q-after c2))))
    (is (nil? (:source c2)))
    (is (nil? (:beta-prior prior)) "no prior is computed from a tampered carrier")))

(deftest carried-valence-prior-refuses-a-foreign-terminal
  ;; foreign: the sealed terminal names a different start than the run it
  ;; closes for (a carrier minted for another run, resealed here intact)
  (let [dir (str (Files/createTempDirectory "r20-valence-foreign-" (make-array java.nio.file.attribute.FileAttribute 0)))
        precision {:beta-posterior {:status :absent :reason :no-precision-update-on-live-route}}
        c1 (sut/valence-carry (previous-run/start! dir "one" "2026-10-22T10:00:00Z") precision)
        foreign (previous-run/terminal {:run-id "one" :started-at "2026-10-22T10:00:01Z"
                                        :decision (decided-decision)
                                        :valence-carry c1})
        _ (previous-run/close! dir foreign "run-one.edn")
        p1 (previous-run/start! dir "two" "2026-10-22T11:00:00Z")
        prior (sut/carried-valence-prior p1)]
    (is (= :not-recomputable (:status p1)))
    (is (= :previous-terminal-carrier-foreign (:reason p1)))
    (is (= :absent (:status prior)))
    (is (= :previous-terminal-carrier-foreign (:reason prior)))))

(deftest carried-valence-prior-refuses-an-old-schema-carry
  ;; the intact sealed terminal carries a valence-carry of another schema
  (let [dir (str (Files/createTempDirectory "r20-valence-schema-" (make-array java.nio.file.attribute.FileAttribute 0)))
        precision {:beta-posterior {:status :absent :reason :no-precision-update-on-live-route}}
        c1 (assoc (sut/valence-carry (previous-run/start! dir "one" "2026-10-22T10:00:00Z") precision)
                  :schema :wm/r20-valence-carry-v0)
        _ (previous-run/close! dir (previous-run/terminal {:run-id "one" :started-at "2026-10-22T10:00:00Z"
                                                           :decision (decided-decision)
                                                           :valence-carry c1})
                               "run-one.edn")
        p1 (previous-run/start! dir "two" "2026-10-22T11:00:00Z")
        prior (sut/carried-valence-prior p1)]
    (is (= :present (:status p1)))
    (is (= :absent (:status prior)))
    (is (= :valence-carry-schema-mismatch (:reason prior)))
    (is (= :wm/r20-valence-carry-v0 (:schema prior)) "the schema found is named")))

(deftest want-selection-precision-refuses-a-tampered-predecessor
  ;; the refusal reaches the want-step precision typed, never an arithmetic
  ;; error and never a default prior
  (let [dir (str (Files/createTempDirectory "r20-valence-want-" (make-array java.nio.file.attribute.FileAttribute 0)))
        precision {:beta-posterior {:status :absent :reason :no-precision-update-on-live-route}}
        c1 (sut/valence-carry (previous-run/start! dir "one" "2026-10-22T10:00:00Z") precision)
        forged (assoc-in (previous-run/terminal {:run-id "one" :started-at "2026-10-22T10:00:00Z"
                                                 :decision (decided-decision)
                                                 :valence-carry c1})
                         [:valence-carry :q-after] {:pos 0.9 :neg 0.1})
        _ (previous-run/close! dir forged "run-one.edn")
        p1 (previous-run/start! dir "two" "2026-10-22T11:00:00Z")
        out (runner/want-selection-precision
             {:q6/predecessor p1
              :r20/makeup {:precision-iterations 16 :makeup/sha256 "fixture-makeup"}}
             [{:cascade-id "M#1" :score {:G -0.1} :f-status :not-applicable}])
        beta (:beta out)]
    (is (= :absent (:status beta)))
    (is (= :previous-terminal-carrier-tampered (:reason beta)))
    (is (nil? (:value beta)))
    (is (nil? (:reading-precision-carry out)) "no precision receipt is sealed")
    (is (= ["M#1"] (get-in beta [:menu :policy-ids])) "the refusal still names its menu")))

(deftest tamper-failure-carries-forward-through-the-next-honest-terminal
  ;; a tampered predecessor is never silently recovered: the honest next
  ;; terminal carries the typed failure as its :q-after, and the run after
  ;; refuses with the same reason
  (let [dir (str (Files/createTempDirectory "r20-valence-recovery-" (make-array java.nio.file.attribute.FileAttribute 0)))
        absent-precision {:beta-posterior {:status :absent :reason :no-precision-update-on-live-route}}
        c1 (sut/valence-carry (previous-run/start! dir "one" "2026-10-22T10:00:00Z") absent-precision)
        forged (assoc-in (previous-run/terminal {:run-id "one" :started-at "2026-10-22T10:00:00Z"
                                                 :decision (decided-decision)
                                                 :valence-carry c1})
                          [:valence-carry :q-after] {:pos 0.9 :neg 0.1})
        _ (previous-run/close! dir forged "run-one.edn")
        p2 (previous-run/start! dir "two" "2026-10-22T11:00:00Z")
        c2 (sut/valence-carry p2 {:beta-posterior 1.0})
        _ (previous-run/close! dir (previous-run/terminal {:run-id "two" :started-at "2026-10-22T11:00:00Z"
                                                           :decision (decided-decision)
                                                           :valence-carry c2}) "run-two.edn")
        p3 (previous-run/start! dir "three" "2026-10-22T12:00:00Z")
        prior3 (sut/carried-valence-prior p3)
        c3 (sut/valence-carry p3 absent-precision)]
    (is (= :previous-terminal-carrier-tampered (:reason p2)))
    (is (= :previous-terminal-carrier-tampered (:reason (:q-after c2))))
    (is (= :present (:status p3)) "run two's own terminal is intact")
    (is (= :absent (:status prior3)))
    (is (= :previous-terminal-carrier-tampered (:reason prior3))
        "the carried failure is read as today's reason, not redeclared")
    (is (= :not-performed (get-in c3 [:update :status])))))
