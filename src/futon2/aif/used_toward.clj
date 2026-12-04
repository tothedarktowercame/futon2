(ns futon2.aif.used-toward
  "Join pattern application records to later closure observations."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str])
  (:import (java.time Instant OffsetDateTime)))

(defn- instant
  [value]
  (when (string? value)
    (or (try (Instant/parse value) (catch Exception _ nil))
        (try (.toInstant (OffsetDateTime/parse value)) (catch Exception _ nil)))))

(defn- not-counted
  [record why]
  (assoc record :why why))

(defn- link
  [application closure]
  {:schema :wm/used-toward-v1
   :mission (:mission application)
   :row-id (:row-id application)
   :pattern (:pattern application)
   :outcome (:outcome application)
   :manifest-sha (:manifest-sha application)
   :application-witness (:witness application)
   :application-at (:at application)
   :closure-commit (:commit closure)
   :closure-at (or (:committed-at closure) (:at closure))})

(defn join
  "Join qualifying applications to closures of the same row at or after them.

  Every input is retained in one unmatched/refusal list or participates in at
  least one link."
  [applications closures]
  (let [applications (vec applications)
        closures (vec closures)
        closure-entries (mapv (fn [index record]
                                {:index index :record record
                                 ;; when the row closed is the commit's date; :at
                                 ;; is when it was observed and may be much later
                                 :time (instant (or (:committed-at record) (:at record)))})
                              (range) closures)
        unreadable-closures (filterv #(nil? (:time %)) closure-entries)
        readable-closures (filterv :time closure-entries)
        base-not-counted (into [] (map #(not-counted (:record %) :at-unreadable))
                               unreadable-closures)
        state
        (reduce
         (fn [state application]
           (let [outcome (:outcome application)
                 app-time (instant (:at application))
                 same-readable (filterv #(= (:row-id application)
                                            (:row-id (:record %)))
                                        readable-closures)
                 same-unreadable (filterv #(= (:row-id application)
                                              (:row-id (:record %)))
                                          unreadable-closures)
                 compatible (if app-time
                              (filterv #(not (.isAfter app-time (:time %)))
                                       same-readable)
                              [])]
             (cond
               (not (#{:applied :adapted} outcome))
               (update state :not-counted conj (not-counted application :outcome))

               (nil? app-time)
               (update state :not-counted conj (not-counted application :at-unreadable))

               (seq compatible)
               (-> state
                   (update :links into (map #(link application (:record %)) compatible))
                   (update :linked-closures into (map :index compatible)))

               (seq same-readable)
               (update state :not-counted conj (not-counted application :after-closure))

               (seq same-unreadable)
               (update state :not-counted conj (not-counted application :at-unreadable))

               :else
               (update state :applications-without-closure conj application))))
         {:links []
          :applications-without-closure []
          :not-counted base-not-counted
          :linked-closures #{}}
         applications)
        linked (:linked-closures state)]
    {:links (:links state)
     :applications-without-closure (:applications-without-closure state)
     :closures-without-application (->> readable-closures
                                        (remove #(contains? linked (:index %)))
                                        (mapv :record))
     :not-counted (:not-counted state)}))

(defn promotable
  "Group linked pattern ids in lexical order."
  [join-result]
  (->> (:links join-result)
       (group-by :pattern)
       (sort-by (comp str key))
       (mapv (fn [[pattern links]] {:pattern pattern :links links}))))

(defn closure-observations
  "Read row-closure observation files from DIR, chronologically by :at."
  [dir]
  (let [root (io/file dir)]
    (if-not (.exists root)
      []
      (->> (.listFiles root)
           (filter #(and (.isFile %)
                         (str/starts-with? (.getName %) "row-closure-")
                         (str/ends-with? (.getName %) ".edn")))
           (map #(edn/read-string (slurp %)))
           (sort-by (fn [record]
                      [(if (instant (:at record)) 0 1)
                       (or (some-> (:at record) instant str) (str (:at record)))]))
           vec))))
