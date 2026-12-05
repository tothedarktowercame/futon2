(ns futon2.align.checklist-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.align.checklist :as checklist])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(defn- root []
  (.getPath (.toFile (Files/createTempDirectory "checklist" (make-array FileAttribute 0)))))

(defn- roots []
  (let [r (root)]
    (spit (java.io.File. r "A.lean") "def a := 1\n")
    (spit (java.io.File. r "room.hz") "room\n")
    {"mathlib4" r "hazel" r}))

(deftest done-needs-every-required-end-present
  (let [rr (roots)
        row {:id :t/ok :lean [{:repo "mathlib4" :module "A"}] :hazel [{:room "room"}]
             :arxana [{:edge "hx:1"}] :required [:lean :hazel :arxana]}]
    (is (true? (:done? (checklist/check-row rr row))))
    (is (false? (:done? (checklist/check-row rr (assoc row :hazel [])))))
    (is (= [{:end :hazel :state :absent}]
           (:failed (checklist/check-row rr (assoc row :hazel [])))))))

(deftest empty-or-missing-required-is-not-done
  (let [rr (roots)
        row {:id :t/none :lean [{:repo "mathlib4" :module "A"}]}]
    (is (false? (:done? (checklist/check-row rr (assoc row :required [])))))
    (is (false? (:done? (checklist/check-row rr row))))
    (is (false? (:done? (checklist/check-row rr (assoc row :required [:nonsense])))))))

(deftest stale-pointers-read-stale
  (let [rr (roots)
        changed {:id :t/c :lean [{:repo "mathlib4" :module "A" :unit-sha256 "00"}] :required [:lean]}
        missing {:id :t/m :lean [{:repo "mathlib4" :module "B"}] :required [:lean]}
        stale-edge {:id :t/e :arxana [{:edge "hx:1" :recorded-state :stale :why "w"}] :required [:arxana]}
        bare-edge {:id :t/b :arxana ["hx:1"] :required [:arxana]}]
    (doseq [row [changed missing stale-edge bare-edge]]
      (let [checked (checklist/check-row rr row)
            end (first (:required row))]
        (is (= :stale (get-in checked [:states end :state])) (:id row))
        (is (false? (:done? checked)))))
    (is (= :malformed (-> (checklist/check-row rr bare-edge) :states :arxana :bad first :status)))))
