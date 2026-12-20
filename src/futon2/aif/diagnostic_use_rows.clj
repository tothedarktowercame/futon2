(ns futon2.aif.diagnostic-use-rows
  "Diagnostic, non-causal author reports about each selected occurrence."
  (:require [clojure.edn :as edn]
            [clojure.string :as str]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema :wm/diagnostic-occurrence-use-v1)
(def uses #{:applied :adapted :rejected :obvious})
(def completion-checks #{:held :not-held :not-attempted})

(defn occurrence-ids [construction]
  (mapv :occurrence-id (get-in construction [:selected-action :arrangement :nodes])))

(defn parse-rows [text]
  (let [prefix "FULL_LOOP_PATTERN_USE:"]
    (->> (str/split-lines (str text))
         (keep (fn [line]
                 (when (str/starts-with? line prefix)
                   (try (edn/read-string (str/trim (subs line (count prefix))))
                        (catch Throwable _ ::malformed)))))
         vec)))

(defn errors
  "Validate the complete, one-row-per-job-2-occurrence diagnostic census."
  [expected text]
  (let [rows (parse-rows text)
        malformed (filterv #(not (map? %)) rows)
        valid (filterv map? rows)
        reported (mapv :occurrence valid)
        duplicates (->> reported frequencies
                        (keep (fn [[id n]] (when (> n 1) id))) vec)
        extras (vec (remove (set expected) reported))
        missing (vec (remove (set reported) expected))
        bad (filterv (fn [row]
                       (or (not (contains? uses (:use row)))
                           (not (contains? completion-checks (:completion-check row)))
                           (not (or (= :none (:artifact row))
                                    (and (map? (:artifact row))
                                         (string? (get-in row [:artifact :path]))
                                         (re-matches #"[0-9a-f]{40,64}"
                                                     (str (get-in row [:artifact :sha256]))))))
                           (not (and (string? (:added row))
                                     (not (str/blank? (:added row)))))))
                     valid)]
    (cond-> []
      (seq malformed) (conj {:kind :diagnostic-use-row-malformed})
      (seq missing) (conj {:kind :diagnostic-use-census-incomplete :missing missing})
      (seq extras) (conj {:kind :diagnostic-use-occurrence-unknown :occurrences extras})
      (seq duplicates) (conj {:kind :diagnostic-use-occurrence-duplicate
                              :occurrences duplicates})
      (seq bad) (conj {:kind :diagnostic-use-row-invalid :rows bad}))))

(defn receipt [expected text]
  (let [rows (parse-rows text)
        failures (errors expected text)]
    (if (seq failures)
      {:schema schema :status :refused :errors failures}
      {:schema schema :status :diagnostic :effect :none
       :rows rows
       :not-read-by [:selection :G :habit-mass :pattern-credit
                     :want-accounting :learning-update]})))
