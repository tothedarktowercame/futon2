(ns futon2.aif.wm-effect-inventory
  "Syntactic candidate inventory for state-changing calls in the reachable WM
  namespace surface.  Detection is intentionally broader than admission:
  every candidate still needs a gateway identity and disposition."
  (:require [clojure.string :as str])
  (:import [java.security MessageDigest]))

(def candidate-patterns
  [[:filesystem-write
    #"\((spit|io/writer|io/output-stream|Files/write|Files/move|Files/delete|Files/deleteIfExists)(?:\s|\.)"]
   [:process-launch
    #"\((shell/sh|clojure\.java\.shell/sh|\.start)(?:\s|\))"]
   [:network-write
    #"\((http/post|http/put|http/delete|client/post|client/put|client/delete)(?:\s|\))"]
   [:agent-dispatch
    #"\((ask-agent|ask-agent-async|dispatch!|invoke-agent)(?:\s|\))"]])

(defn- sha256-text [text]
  (let [digest (MessageDigest/getInstance "SHA-256")]
    (.update digest (.getBytes ^String text "UTF-8"))
    (apply str (map #(format "%02x" (bit-and 255 %)) (.digest digest)))))

(defn candidates-in-text [namespace path source-sha text]
  (->> (str/split-lines text)
       (map-indexed vector)
       (mapcat
        (fn [[index line]]
          (for [[effect-class pattern] candidate-patterns
                :when (re-find pattern line)]
            {:effect/id [namespace (inc index) effect-class (sha256-text line)]
             :effect/class effect-class
             :namespace namespace
             :path path
             :source-sha256 source-sha
             :line (inc index)
             :line-sha256 (sha256-text line)
             :source line
             :gateway/id nil
             :disposition nil})))
       vec))

(defn produce [root namespace-surfaces]
  (let [candidates
        (mapcat (fn [{:keys [surface/id path sha256]}]
                  (candidates-in-text id path sha256
                                      (slurp (java.io.File. root path))))
                namespace-surfaces)]
    {:schema/id :wm.aligned-build/effect-candidate-inventory-v1
     :boundary {:included :syntactic-candidates-in-reachable-clojure-namespaces
                :not-included [:macroexpansion :reflective-jvm-effects
                               :shell-launcher-effects :transitive-library-effects]}
     :candidates (vec candidates)
     :counts {:total (count candidates)
              :by-class (frequencies (map :effect/class candidates))}
     :coverage {:status :incomplete
                :all-candidates-classified false
                :reason :gateway-identities-and-dispositions-not-yet-assigned}}))

(defn check [inventory]
  (let [candidates (:candidates inventory)
        ids (map :effect/id candidates)
        clauses {:schema (= :wm.aligned-build/effect-candidate-inventory-v1
                            (:schema/id inventory))
                 :unique-identities (= (count ids) (count (set ids)))
                 :source-pinned (every? #(re-matches #"[0-9a-f]{64}"
                                                     (:source-sha256 %))
                                        candidates)
                 :gateway-assigned (every? (comp some? :gateway/id) candidates)
                 :disposition-assigned (every? (comp some? :disposition) candidates)
                 :coverage-complete (= :complete (get-in inventory [:coverage :status]))}]
    {:valid? (every? true? (vals clauses))
     :clauses clauses
     :counts (:counts inventory)}))
