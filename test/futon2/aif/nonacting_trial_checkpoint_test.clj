(ns futon2.aif.nonacting-trial-checkpoint-test
  (:require [clojure.test :refer [deftest is]]
            [clojure.java.io :as io]
            [clojure.edn :as edn]
            [futon2.aif.affective-level :as affect]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.load-identity :as load-identity]
            [futon2.aif.previous-run :as previous-run])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(defn- temp-dir []
  (str (.toFile (Files/createTempDirectory
                 "wm-nonacting-checkpoint-" (make-array FileAttribute 0)))))

(deftest explicit-stop-closes-once-and-preserves-the-prior
  (let [dir (temp-dir)
        run-id "run-trial-stop"
        started-at "2026-12-17T00:00:00Z"
        predecessor (previous-run/start! dir run-id started-at)
        first-close (runner/close-nonacting-trial!
                     dir run-id started-at predecessor)
        second-close (runner/close-nonacting-trial!
                      dir run-id started-at predecessor)
        events (:events (previous-run/read-stream dir))
        closes (filter #(= :closed (:event %)) events)
        terminal (:q6 (first closes))]
    (is (= :closed (:status first-close)))
    (is (= :already-closed (:status second-close)))
    (is (= 1 (count closes)))
    (is (= {:pos 0.5 :neg 0.5}
           (get-in terminal [:valence-carry :q-after])))
    (is (= :trial-stopped (get-in terminal [:outcome :raw])))
    (is (= :chose-nothing (get-in terminal [:choice :reason])))))

(deftest mismatched-start-refuses-without-writing-a-close
  (let [dir (temp-dir)
        run-id "run-mismatch"
        predecessor (previous-run/start! dir run-id "2026-12-17T00:00:00Z")
        failure (try
                  (runner/close-nonacting-trial!
                   dir run-id "2026-12-17T00:00:01Z" predecessor)
                  nil
                  (catch clojure.lang.ExceptionInfo e e))]
    (is (= :wm/nonacting-trial-start-mismatch (:kind (ex-data failure))))
    (is (empty? (filter #(= :closed (:event %))
                        (:events (previous-run/read-stream dir)))))))

(deftest non-updating-infrastructure-gap-does-not-poison-every-later-run
  (let [dir (temp-dir)
        first-id "run-valid"
        first-at "2026-12-17T00:00:00Z"
        cold (previous-run/start! dir first-id first-at)
        valid-carry {:schema :wm/r20-valence-carry-v1
                     :level :hesp-level :source {:cold-start :declared}
                     :beta-prior 1.25 :beta-posterior 1.25
                     :q-before {:pos 0.5 :neg 0.5}
                     :q-after {:pos 0.5 :neg 0.5}
                     :gamma-applied false
                     :update {:status :performed :charge 0.0}}
        valid-terminal (previous-run/seal
                        {:schema :wm/q6-terminal-v1
                         :run/id first-id :startedAt first-at
                         :choice {:status :foreign
                                  :reason :not-a-reading-policy-identity}
                         :outcome {:status :present :outcome :changed}
                         :input-digest nil
                         :focus {:status :not-applicable}
                         :enactment {:status :absent}
                         :valence-carry valid-carry})
        _ (previous-run/close! dir valid-terminal nil)
        gap-id "run-gap"
        gap-at "2026-12-17T00:01:00Z"
        _ (previous-run/start! dir gap-id gap-at)
        gap-carry {:schema :wm/r20-valence-carry-v1
                   :level :hesp-level :source nil
                   :beta-prior {:status :absent :reason :previous-run-not-closed}
                   :beta-posterior {:status :absent :reason :no-precision-row}
                   :q-before {:status :absent :reason :previous-run-not-closed}
                   :q-after {:status :absent :reason :previous-run-not-closed}
                   :gamma-applied false
                   :update {:status :not-performed
                            :reason :previous-run-not-closed}}
        gap-terminal (previous-run/terminal
                      {:run-id gap-id :started-at gap-at :decision nil
                       :outcome :incomplete :valence-carry gap-carry})
        _ (previous-run/close! dir gap-terminal nil)
        predecessor (previous-run/predecessor
                     dir "run-next" "2026-12-17T00:02:00Z")]
    (is (= :present (:status predecessor)))
    (is (= first-id (:previous-run/id predecessor)))
    (is (= 1 (get-in predecessor [:previous-skipped :count])))
    (is (= {:pos 0.5 :neg 0.5}
           (get-in predecessor [:previous :valence-carry :q-after])))))

(deftest unreadable-predecessor-refuses-at-the-pre-input-savepoint
  (let [failure (try
                  (runner/ensure-readable-valence-predecessor!
                   {:q6/predecessor
                    {:status :not-recomputable
                     :reason :previous-run-not-closed
                     :previous-run/id "run-open"}})
                  nil
                  (catch clojure.lang.ExceptionInfo e e))]
    (is (= :want-execution/reading-precision-predecessor-unavailable
           (get-in (ex-data failure) [:want-refusal :kind])))
    (is (= :pre-input
           (get-in (ex-data failure) [:want-refusal :stage])))
    (is (= :previous-run-not-closed
           (get-in (ex-data failure) [:want-refusal :reason])))))

(deftest declared-cold-start-crosses-the-pre-input-savepoint
  (is (= 1.25
         (:beta-prior
          (runner/ensure-readable-valence-predecessor!
           {:q6/predecessor
            {:status :absent :reason :no-earlier-started-run}})))))

(deftest pinned-recovery-closes-an-open-run-once-without-claiming-work
  (let [dir (temp-dir)
        prior-id "prior"
        prior-at "2026-12-17T00:00:00Z"
        cold (previous-run/start! dir prior-id prior-at)
        prior-terminal (previous-run/terminal
                        {:run-id prior-id :started-at prior-at :decision nil
                         :outcome :trial-stopped
                         :valence-carry (affect/valence-carry cold nil)})
        _ (previous-run/close! dir prior-terminal nil)
        run-id "open"
        started-at "2026-12-17T00:01:00Z"
        _ (previous-run/start! dir run-id started-at)
        evidence (io/file dir "incident.edn")
        _ (spit evidence "{:status :outer-selection-refused}\n")
        pin {:path (.getCanonicalPath evidence)
             :sha256 (load-identity/sha256 (load-identity/read-bytes evidence))}
        recovered (runner/recover-open-run!
                   {:dir dir :run-id run-id :started-at started-at
                    :outcome :outer-selection-refused :evidence-pins [pin]})
        again (runner/recover-open-run!
               {:dir dir :run-id run-id :started-at started-at
                :outcome :outer-selection-refused :evidence-pins [pin]})
        terminal (:terminal recovered)]
    (is (= :recovered (:status recovered)))
    (is (= :already-closed (:status again)))
    (is (= false (get-in (edn/read-string
                          (slurp (get-in recovered [:receipt :path])))
                         [:claim-scope :work-performed])))
    (is (= :outer-selection-refused (get-in terminal [:outcome :raw])))
    (is (= {:pos 0.5 :neg 0.5}
           (get-in terminal [:valence-carry :q-after])))))
