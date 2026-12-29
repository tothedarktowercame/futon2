(ns futon2.aif.wm.lifecycle-hole-candidates-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-hole-candidates :as c]
            [futon2.aif.wm.lifecycle-hole-context :as context]
            [futon2.aif.wm.lifecycle-hole-table :as p1]))

(defn apparatus []
  (let [path (.getPath (io/file (io/resource "fixtures/wm-p1/M-mission-apparatus.md")))
        before (p1/read-hole-file path)
        pin {:reading {:path path
                       :content-sha256 "b995a10f9dcbf06a32f78ced897834408b437ac823b9912ca74611d7a230afc7"}
             :owner {:one "A1" :two "A2" :three "A3" :four "A4" :five "A5" :nine "A9"}}
        post (assoc-in before [:holes 0 :typing :kind] :filled)]
    (is (= :ok (:status before)))
    (is (= (:reading pin) (:reading before)))
    {:before before :post post :pin pin}))

(deftest workable-targets-and-supplied-habits
  (let [{:keys [post pin]} (apparatus)
        rows (:holes post)]
    (is (= ["A4" "A9"] (mapv :id (filter #(c/workable? rows %) rows))))
    (is (= (nth rows 3) (c/target post pin :four)))
    (is (= (nth rows 8) (c/target post pin :nine)))
    (is (= #{#{} #{:four} #{:nine}}
           (c/candidates post pin {#{:four} 1 #{:nine} 1})))
    (is (= #{#{} #{:nine}} (c/candidates post pin {#{:nine} 1})))
    (is (= #{#{}} (c/candidates post pin {})))
    (is (= #{#{}} (c/candidates post pin {#{:four} 0})))
    (is (not (c/handed-mismatch? post pin {#{:four} 0} #{:four})))
    (is (not (c/handed-mismatch? post pin {#{} 1} #{})))
    (is (not (c/handed-mismatch? post pin {#{:nine} 1} #{:nine})))))

(deftest supplied-uniform-habit-mismatches
  (let [{:keys [before post pin]} (apparatus)
        indices (keys (:owner pin))
        units (reduce (fn [sets i] (into sets (map #(conj % i) sets))) #{#{}} indices)
        uniform (zipmap units (repeat 1))
        rows (:holes post)]
    (is (c/handed-mismatch? before pin uniform #{:nine}))
    (is (c/handed-mismatch? post (assoc-in pin [:reading :content-sha256] "wrong") uniform #{:four}))
    (is (c/handed-mismatch? post pin uniform #{:four :nine}))
    (is (not (context/waiting? rows (nth rows 1))))
    (is (context/waiting? rows (nth rows 2)))
    (doseq [unit [#{:two} #{:five} #{:three} #{:one}]]
      (is (c/handed-mismatch? post pin uniform unit) (pr-str unit)))
    (is (= #{#{} #{:four} #{:nine}} (c/candidates post pin uniform)))))

(deftest isolated-workable-clauses
  (let [{:keys [post pin]} (apparatus)
        row (get-in post [:holes 3])]
    (doseq [[clause bad] [[:scope (assoc row :scope :set-aside)]
                          [:typing (assoc row :typing {:kind :untyped})]
                          [:waiting (assoc row :needs ["A2"])]
                          [:resolver (assoc row :resolver {:kind :operator})]
                          [:agent-name (assoc-in row [:resolver :identity] "")]]]
      (testing (name clause)
        (let [table (assoc-in post [:holes 3] bad)]
          (is (= clause (c/workable-failure (:holes table) bad)))
          (is (false? (c/workable? (:holes table) bad)))
          (is (nil? (c/target table pin :four)))
          (is (c/handed-mismatch? table pin {#{:four} 1} #{:four})))))))

(deftest target-requires-one-owner-on-the-pinned-reading
  (let [{:keys [post pin]} (apparatus)
        row (get-in post [:holes 3])]
    (is (nil? (c/target (update post :holes conj (assoc row :name "duplicate")) pin :four)))
    (is (nil? (c/target (update post :holes conj row) pin :four)))
    (is (nil? (c/target post (assoc-in pin [:owner :four] "absent") :four)))
    (is (nil? (c/target post (assoc-in pin [:reading :path] "other") :four)))
    (is (nil? (c/target (assoc-in post [:reading :receipt-hash] "k")
                        (assoc-in pin [:reading :receipt-hash] "l") :four)))
    (is (= row (c/target post (assoc pin :owner #((:owner pin) %)) :four)))))

(deftest negative-weight-refuses-the-whole-habit
  (let [{:keys [post pin]} (apparatus)
        handed {#{:four} 1 #{:four :nine} -1}
        refusal (fn [f] (try (f) nil (catch clojure.lang.ExceptionInfo e (ex-data e))))]
    (doseq [call [#(c/candidates post pin handed)
                  #(c/handed-mismatch? post pin handed #{:four})]]
      (is (= {:reason :invalid-handed-weight :unit #{:four :nine} :weight -1}
             (refusal call))))))

(deftest live-workability-has-the-row-shape
  (doseq [name ["M-mission-apparatus.md" "M-mission-bookkeeping.md"]
          :let [path (io/file (System/getProperty "user.home") "code" "futon0" "holes" "missions" name)
                {:keys [status holes]} (p1/read-hole-file (str path))]]
    (is (= :ok status))
    (is (vector? holes))
    (doseq [row holes]
      (is (string? (:id row)))
      (is (boolean? (c/workable? holes row)))
      (is (or (nil? (c/workable-failure holes row)) (keyword? (c/workable-failure holes row)))))))
