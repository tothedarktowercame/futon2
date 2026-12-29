(ns futon2.aif.wm.plan-turn-test
  (:require [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.generic.rollout-record :as rollout]
            [futon2.aif.wm.lifecycle-hole-enaction :as enaction]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as receipts]
            [futon2.aif.wm.lifecycle-hole-lines :as lines]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.lifecycle-write-back :as write]
            [futon2.aif.wm.lifecycle-write-back-test :as copies]
            [futon2.aif.wm.plan-ascent :as ascent]
            [futon2.aif.wm.plan-ascent-test :as fixture]
            [futon2.aif.wm.plan-prediction :as prediction]
            [futon2.aif.wm.plan-trial :as plan]
            [futon2.aif.wm.plan-turn :as turn])
  (:import [java.nio.charset StandardCharsets]
           [java.nio.file Files]
           [java.util Arrays]))

;; Each scratch repository has its own pin. Repeated identical upper
;; model, record and evidence inputs share only the pure assembly result.
(use-fixtures :once
  (fn [run]
    (with-redefs [rollout/assemble-step (memoize rollout/assemble-step)]
      (run))))

(defn bytes-of [path]
  (Files/readAllBytes (.toPath (io/file path))))

(defn head [repo]
  (str/trim (copies/git repo "rev-parse" "HEAD")))

(defn inputs [path receipt]
  {:path path :above "plan" :receipt receipt :record-text copies/stamped
   :at "2026-12-29T16:31Z"})

(defn with-trial [belief f]
  (let [text (str/replace (fixture/mission #{"A9"}) "Belief: 1/4" (str "Belief: " belief))]
    (copies/with-repo text
      (fn [path]
        (let [repo (.getParent (io/file path))
              table (assoc (enaction/snapshot path) :commit (head repo))
              catalogue (fixture/catalogue table text)
              kept (plan/plan-trial (assoc catalogue :capacity 384 :settings settings/settings
                                           :finishes []))]
          (is (= :ok (:status kept)))
          (is (= ["A9"] (vec (vals (:owners catalogue)))))
          (f repo path table catalogue kept))))))

(defn first-turn [repo path table catalogue kept]
  (let [original (bytes-of path)
        commit (head repo)
        down (prediction/turn-hand-down catalogue table kept 0 settings/settings)
        result (turn/joined-turn kept catalogue table (inputs path receipts/return-receipt))
        trial (:trial result)]
    (is (= {#{} 1 #{(first (:order catalogue))} 0} (:handed down)))
    (is (= :ok (:status result)))
    (is (= {:status :stopped-at-zero :written nil} (:lower result)))
    (is (= (:sigma0 catalogue) (:finish result)))
    (is (= [(:sigma0 catalogue)] (:finishes trial)))
    (is (= 1 (:t trial)))
    (is (= (:pin catalogue) (:pin result)))
    (is (= commit (head repo)))
    (is (Arrays/equals original (bytes-of path)))
    (is (= [:fit] (mapv :kind (lines/read-lines table (slurp path)))))
    trial))

(defn bound-sign [x]
  ;; The two allowed policies have equal habits and F = 0. Adding the
  ;; square gains log 2 from the second rollout's two possible starts
  ;; and half log 2 from the higher preference on the completed start.
  ;; Thus the mass is 2√2/(1+2√2), the root of 7x²-16x+8 in [0,1].
  (+ (* 7 x x) (* -16 x) 8))

(defn check-hand-down [catalogue table trial]
  (let [id (first (:order catalogue))
        index (.indexOf (:menu trial) [[:add-square id] [:hand-over]])
        {:keys [lo hi]} (get-in trial [:posterior-enclosure :posterior index])
        down (prediction/turn-hand-down catalogue table trial 1 settings/settings)
        weight (get (:handed down) #{id})]
    (is (= :ok (:status down)))
    (is (= 1 (get (:handed down) #{})))
    (is (pos? weight))
    (is (<= 0 lo weight hi 1))
    (is (<= (bound-sign hi) 0 (bound-sign lo)))))

(defn check-commit [repo path lower]
  (let [commit (get-in lower [:commit :commit])
        bytes (get-in lower [:write :bytes])
        blob (copies/git repo "show" (str commit ":apparatus.md"))]
    (is (= :ok (get-in lower [:commit :status])))
    (is (Arrays/equals bytes (.getBytes blob StandardCharsets/UTF_8)))
    (is (= "apparatus.md" (str/trim (copies/git repo "diff-tree" "--no-commit-id" "--name-only"
                                                "-r" commit))))
    (is (= "" (copies/git repo "status" "--porcelain")))
    (is (= (:reading (:after lower)) (get-in lower [:write :table :reading])))
    (is (= (str path) (get-in lower [:after :reading :path])))))

(defn check-turn [repo path catalogue kept result kind finish]
  (let [{:keys [trial lower pin]} result
        entries (lines/read-lines (enaction/snapshot path) (slurp path))]
    (is (= :ok (:status result)) (pr-str (select-keys result [:reason :status])))
    (is (= finish (:finish result)))
    (is (= [(:sigma0 catalogue) finish] (:finishes trial)))
    (is (= 2 (:t trial)))
    (is (identical? (get-in kept [:record :step 0]) (get-in trial [:record :step 0])))
    (is (identical? (:model kept) (:model trial)))
    (is (= [:fit kind] (mapv :kind entries)))
    (is (= (if (= finish (:sigma0 catalogue)) :typed :filled)
           (get-in lower [:after :holes 1 :typing :kind])))
    (is (= (if (= finish (:sigma0 catalogue)) 0 1)
           (count (re-seq #"(?m)^Record:" (slurp path)))))
    (is (= (head repo) (:commit pin)))
    (is (= pin (:pin trial)))
    (is (= (:owners catalogue) (:owners pin)))
    (is (= (:reading pin) (:reading (write/committed-reading repo path))))
    (is (= (get-in pin [:reading :content-sha256]) (:sha256 pin)))
    (is (Arrays/equals (bytes-of path) (get-in lower [:write :bytes])))
    (check-commit repo path lower)))

(deftest zero-writes-nothing
  (with-trial 1/4 first-turn))

(deftest zero-and-pass
  (with-trial 1/4
    (fn [repo path table catalogue kept]
      (let [trial (first-turn repo path table catalogue kept)
            _ (check-hand-down catalogue table trial)
            result (turn/joined-turn trial catalogue table (inputs path receipts/passing))]
        (check-turn repo path catalogue trial result :observation (conj fixture/start fixture/ninth))
        (is (= :passing-witness (get-in result [:lower :up :value])))
        (is (= 3/4 (get-in result [:lower :claim :posterior])))))))

(deftest later-no-change
  (doseq [[belief receipt kind up] [[1/4 receipts/mismatch :observation :verdict]
                                    [1/4 fixture/no-verdict :no-verdict :no-verdict]
                                    [1/100 receipts/return-receipt :return :returned]]]
    (with-trial belief
      (fn [repo path table catalogue kept]
        (let [trial (first-turn repo path table catalogue kept)
              result (turn/joined-turn trial catalogue table (inputs path receipt))]
          (check-turn repo path catalogue trial result kind fixture/start)
          (is (= up (get-in result [:lower :up :kind])))
          (when (= kind :no-verdict)
            (is (seq (get-in result [:lower :counts])))))))))

(deftest pin-mismatch-before-write
  (with-trial 1/4
    (fn [repo path table catalogue kept]
      (let [before (bytes-of path)
            commit (head repo)
            stale (assoc-in kept [:pin :sha256] "wrong")
            result (turn/joined-turn stale catalogue table (inputs path receipts/passing))]
        (is (= [:refused :plan-pin-mismatch] ((juxt :status :reason) result)))
        (is (= commit (head repo)))
        (is (Arrays/equals before (bytes-of path)))))))

(defn add-foreign-fit! [repo path table]
  ;; A separate writer appends a negative judgment to A1, using the
  ;; original cited spans and a pattern committed in a scratch library.
  ;; A1 precedes A9, so both writes use the fixture's minute.
  (copies/with-repo "Scratch pattern"
    (fn [pattern]
      (let [library (.getParent (io/file pattern))
            pinned (write/committed-reading library pattern)
            first-fit (first (lines/read-lines table (slurp path)))
            record (-> (:fields first-fit)
                       (assoc :hole-id "A1"
                              :pin (select-keys (write/committed-reading repo path) [:commit])
                              :pattern {:path "apparatus.md" :commit (:commit pinned)
                                        :content-sha256 (get-in pinned [:reading :content-sha256])})
                       (assoc-in [:pin :content-sha256]
                                 (get-in table [:reading :content-sha256]))
                       (assoc-in [:result :answer] :no))]
        (is (= :ok (get-in (write/write-fit! repo path record library) [:commit :status])))))))

(defn intervening-commit [change]
  (with-trial 1/4
    (fn [repo path table catalogue kept]
      (let [trial (first-turn repo path table catalogue kept)
            continue enaction/continue-chain!
            result (with-redefs [enaction/continue-chain!
                                 (fn [& args]
                                   (let [lower (apply continue args)]
                                     (is (= :ok (get-in lower [:commit :status])))
                                     (change repo path (:after lower))
                                     lower))]
                     (turn/joined-turn trial catalogue table (inputs path receipts/mismatch)))]
        (check-commit repo path (:lower result))
        (is (not= (head repo) (get-in result [:lower :commit :commit])))
        (is (str/includes? (slurp path) (get-in result [:lower :write :line])))
        result))))

(deftest foreign-commit-ends-trial
  (let [result (intervening-commit add-foreign-fit!)]
    (is (= [:ended :plan-pin-foreign-change] ((juxt :status :reason) result)))
    (is (= (:write result) (get-in result [:lower :write])))
    (is (= (:commit result) (get-in result [:lower :commit])))))

(deftest empty-commit-advances-pin
  (let [latest (atom nil)
        result (intervening-commit
                (fn [repo _ _]
                  (copies/git repo "commit" "--allow-empty" "-qm" "Same mission bytes")
                  (reset! latest (head repo))))]
    (is (= :ok (:status result)))
    (is (= @latest (get-in result [:pin :commit])))
    (is (= (:pin result) (get-in result [:trial :pin])))
    (is (= fixture/start (:finish result)))))

(deftest refusal-after-write-keeps-commit
  (with-trial 1/4
    (fn [repo path table catalogue kept]
      (let [trial (first-turn repo path table catalogue kept)
            ascend ascent/ascend
            result (with-redefs [ascent/ascend
                                 (fn [cat before after lower]
                                   (let [text (String. ^bytes (:bytes after) StandardCharsets/UTF_8)
                                         extra (fixture/after-text after
                                                                  (str/replace text "A9 — typed" "A9 — filled"))]
                                     (ascend cat before extra lower)))]
                     (turn/joined-turn trial catalogue table (inputs path receipts/mismatch)))]
        (is (= [:ended :finish-mismatch] ((juxt :status :reason) result)))
        (is (= (:write result) (get-in result [:lower :write])))
        (is (= (:commit result) (get-in result [:lower :commit])))
        (is (= (head repo) (get-in result [:commit :commit])))
        (is (Arrays/equals (bytes-of path) (get-in result [:write :bytes])))
        (check-commit repo path (:lower result))))))
