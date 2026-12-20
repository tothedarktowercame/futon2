(ns futon2.aif.diagnostic-use-rows
  "Diagnostic, non-causal author reports about each selected occurrence."
  (:require [clojure.edn :as edn]
            [clojure.java.shell :as shell]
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
                                         (re-matches #"[0-9a-f]{40}"
                                                     (str (get-in row [:artifact :commit]))))))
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
      {:schema schema :status :diagnostic :effect :none
       :verification {:status :unverified :errors failures}
       :rows rows
       :not-read-by [:selection :G :habit-mass :pattern-credit
                     :want-accounting :learning-update]}
      {:schema schema :status :diagnostic :effect :none
       :verification {:status :verified}
       :rows rows
       :not-read-by [:selection :G :habit-mass :pattern-credit
                     :want-accounting :learning-update]})))

(defn- grounded-artifact?
  [repo commit artifact]
  (let [{:keys [path]} artifact]
    (and (string? repo)
       (string? commit)
       (= commit (:commit artifact))
       (string? path)
       (not (str/blank? path))
       (not (.isAbsolute (java.io.File. path)))
       (not-any? #{".."} (str/split path #"/"))
       (zero? (:exit (shell/sh "git" "-C" repo "cat-file" "-e"
                                (str commit ":" path)))))))

(defn bind-artifacts
  "Verify each claimed artifact against the grounded implementing commit.
  This adds diagnostic provenance only; it is not a machine input."
  [use-receipt repo commit]
  (if (= :refused (:status use-receipt))
    use-receipt
    (let [unbound (filterv (fn [{:keys [artifact]}]
                             (and (not= :none artifact)
                                  (not (grounded-artifact? repo commit artifact))))
                           (:rows use-receipt))]
      (assoc use-receipt :artifact-binding
             (if (seq unbound)
               {:status :unverified
                :errors [{:kind :diagnostic-use-artifact-not-grounded
                          :rows unbound :commit commit}]}
               {:status :verified :repo repo :commit commit})))))
