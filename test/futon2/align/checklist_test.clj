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
        row {:id :t/ok :lean [{:repo "mathlib4" :module "A" :read-against-click {:verdict :matches}}] :hazel [{:room "room"}]
             :required [:lean :hazel]}]
    (is (true? (:done? (checklist/check-row rr row))))
    ;; an edge id with nothing to check it against does not count
    (is (= :unverifiable
           (-> (checklist/check-row rr (assoc row :arxana [{:edge "hx:1"}] :required [:arxana]))
               :states :arxana :bad first :status)))
    (is (false? (:done? (checklist/check-row rr (assoc row :hazel [])))))
    (is (= [{:end :hazel :state :absent}]
           (:failed (checklist/check-row rr (assoc row :hazel [])))))))

(deftest empty-or-missing-required-is-not-done
  (let [rr (roots)
        row {:id :t/none :lean [{:repo "mathlib4" :module "A" :read-against-click {:verdict :matches}}]}]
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

(deftest clojure-pointer-needs-a-click-reach-record
  (let [r (root)
        _ (.mkdirs (java.io.File. r "src/t"))
        _ (spit (java.io.File. r "src/t/core.clj") "(ns t.core)\n\n(defn f [x] x)\n")
        rr {"futon2" r}
        pointer {:repo "futon2" :ns "t.core" :var "f"}
        row (fn [reach] {:id :t/clj :required [:clojure]
                         :clojure [(cond-> pointer reach (assoc :reached-from-click reach))]})
        status #(-> (checklist/check-row rr (row %)) :states :clojure :results first :status)]
    (is (= :ok (status {:verdict :reached})))
    (is (= :ok (status {:verdict :conditional :condition "c"})))
    (is (true? (:done? (checklist/check-row rr (row {:verdict :reached})))))
    ;; the function exists unchanged, and still does not count
    (is (= :not-on-click-path (status {:verdict :not-reached})))
    (is (false? (:done? (checklist/check-row rr (row {:verdict :not-reached})))))
    (is (= :reach-unrecorded (status nil)))
    (is (= :reach-unrecorded (status {:verdict :maybe})))
    (is (false? (:done? (checklist/check-row rr (row nil)))))
    ;; a missing function reads missing whatever the reach record says
    (is (= :missing (-> (checklist/check-row
                         rr {:id :t/gone :required [:clojure]
                             :clojure [{:repo "futon2" :ns "t.core" :var "g"
                                        :reached-from-click {:verdict :reached}}]})
                        :states :clojure :results first :status)))))

(deftest lean-pointer-needs-a-matching-reading
  (let [rr (roots)
        row (fn [reading] {:id :t/lean :required [:lean]
                           :lean [(cond-> {:repo "mathlib4" :module "A"}
                                    reading (assoc :read-against-click reading))]})
        status #(-> (checklist/check-row rr (row %)) :states :lean :results first :status)]
    (is (= :ok (status {:verdict :matches})))
    (is (true? (:done? (checklist/check-row rr (row {:verdict :matches})))))
    ;; the module exists unchanged, and still does not count
    (is (= :differs-from-click (status {:verdict :differs})))
    (is (= :no-click-counterpart (status {:verdict :no-counterpart})))
    (is (= :about-old-path (status {:verdict :old-path})))
    (is (= :reading-unrecorded (status nil)))
    (is (= :reading-unrecorded (status {:verdict :probably})))
    (doseq [reading [{:verdict :differs} {:verdict :no-counterpart} {:verdict :old-path} nil]]
      (is (false? (:done? (checklist/check-row rr (row reading))))))))
