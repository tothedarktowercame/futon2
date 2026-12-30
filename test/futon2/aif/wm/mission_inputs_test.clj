(ns futon2.aif.wm.mission-inputs-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.entry-choice :as entry]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-inputs :as inputs]
            [futon2.aif.wm.mission-menu :as menu])
  (:import [java.nio.file Files]))

(def pin {:path "file" :sha256 "hash"})
(defn entry-row [id]
  {:id id :source pin :tag :admitted})
(defn reading [& names]
  {:benefits (vec names) :edges (mapv #(hash-map :benefit %) names)})
(defn order-row [id status]
  {:id id :status status :unblocks 0 :cone 0})

(deftest dispositions
  ;; SelectionMissionField.reason, SelectionBenefitRequired.revise and
  ;; SelectionBenefitUnrealised.dispose. Delivery of x retires h, while
  ;; the two-member set still has an unrealised benefit.
  (let [field {:status :ok
               :entries [(entry-row "a") (entry-row "b") (entry-row "c")
                         (assoc (entry-row "d") :tag :refused)
                         (assoc (entry-row "e") :source {:path "file"})
                         (assoc (entry-row "f") :mission/needs ["absent"])
                         (entry-row "g") (entry-row "h")]
               :links {"a" (reading "y") "b" (reading "z" "x" "z")
                       "c" (reading "x") "f" (reading "y") "h" (reading "x")}
               :input-tables {"c" {:status :ok :holes [{:scope :in-scope :typing {:kind :filled}}]}}}
        giraffe (inputs/giraffe-inputs [(order-row :a :ready)] [])
        {:keys [pub roster stated]} (:inputs (inputs/assemble "root" field giraffe))
        account (:account (menu/dispose pub roster stated))]
    (is (= ["a" "b" "c" "d" "e" "f" "g" "h"] (:candidates pub)))
    (is (= [:candidate :candidate :delivered :out-of-scope :unpinned
            [:waiting "absent"] :no-benefit-stated [:benefit-realised ["x"]]]
           (mapv :status account)))
    (is (= [2 1 1 1 1 1 1] (menu/counts account)))
    (is (= [:set ["x" "z"]] (:kind (second roster))))
    (is (nil? (:link (second roster))))
    (is (= ["z"] (:remaining (second account))))
    (is (nil? (:facts (second roster))))
    (is (= [:undetermined 0 0] (:giraffe (menu/facts (menu/intake account) 2))))
    (is (nil? (:pin (nth roster 4))))
    (is (= [] (:benefit-differences (inputs/assemble "root" field giraffe))))
    (is (= [{:id "a" :edges ["y"] :reading ["other"]}]
           (:benefit-differences
            (inputs/assemble "root" (assoc-in field [:links "a" :benefits] ["other"]) giraffe))))))

(deftest giraffe-status
  ;; SelectionMissionField.facts. The provisional held mapping is not-ready.
  (let [order [(order-row :a :ready) (order-row :b :held)
               (order-row :c :not-ready) {:id :d :status :undetermined :cone nil :unblocks nil}]
        mapped (:order (inputs/giraffe-inputs order []))]
    (is (= [[:ready 0 0] [:not-ready 0 0] [:not-ready 0 0] [:undetermined 0 0]]
           (mapv #(get-in mapped [% :facts]) ["a" "b" "c" "d"])))
    (is (true? (get-in mapped ["b" :held?])))
    (is (= #{:cone :unblocks} (get-in mapped ["d" :missing-counts]))))
  (is (= {:refusal [:unknown-status "a" :unknown]}
         (inputs/giraffe-inputs [(order-row :a :unknown)] []))))

(deftest relations-and-rank
  ;; SelectionMissionField.rankKey, lastRank and SelectionGOverCascades.pickEnding.
  (let [field {:status :ok :entries (mapv entry-row ["c" "b" "a"])
               :links {"a" (reading "x") "b" (reading "y") "c" (reading "z")}}
        priority [{:target :b :pass-rank 99 :relation :associated}
                  {:target :a :pass-rank 7 :relation :focus}]
        giraffe (inputs/giraffe-inputs [] priority)
        {:keys [pub roster stated relation focus]} (:inputs (inputs/assemble "root" field giraffe))
        ledger (menu/intake (:account (menu/dispose pub roster stated)))]
    (is (= [2 1 nil] (mapv #(menu/rank ledger %) [1 2 3])))
    (is (= [7 99 nil] (mapv #(:pass-rank (menu/at-target ledger %)) [1 2 3])))
    (is (= [2 1 3] (mapv #(menu/rank-key ledger %) [1 2 3])))
    (is (= [:focused :related :not-yet-evaluated]
           (mapv #(choice/pick-ending focus relation {:target %}) [1 2 3])))))

(deftest unit-twelve
  ;; SelectionBenefitRequired.Example.disposed, cost, scoreNow and
  ;; SelectionLiveInputs.Example.choosesA. The fixture supplies the
  ;; focus relation for both candidates and the exact boundary budget.
  (let [field {:status :ok
               :entries [(entry-row "d") (entry-row "c") (entry-row "e")
                         (entry-row "a") (entry-row "b")]
               :links {"a" (reading "x") "c" (reading "y" "z")}
               :input-tables {"e" {:status :ok :holes [{:scope :in-scope :typing {:kind :filled}}]}}}
        order (mapv #(order-row % :ready) [:a :c :d :e])
        priority [{:target :c :pass-rank 1 :relation :focus}
                  {:target :a :pass-rank 2 :relation :focus}
                  {:target :d :pass-rank 3} {:target :e :pass-rank 4}]
        assembled (inputs/assemble "root" field (inputs/giraffe-inputs order priority))
        result (inputs/run (assoc assembled :slice {:records []} :unread-count 0))
        record (:record result)
        g (get-in record [:rows 0 :g])]
    (is (= [2 1 0 0 0 2 0] (:counts record)))
    (is (= 42 (:work record)))
    (is (= 74943 (:budget record)))
    (is (= [1 [0]] (get-in record [:outcome :alternative])))
    (is (<= (:lo g) 77374538524087/100000000000000 (:hi g)))
    (is (< (- (:hi g) (:lo g)) 1/1000000000))
    (is (not-any? #(contains? (:inputs assembled) %) [:stop-g :habit]))
    (is (= {:status :refused :reason :no-entry-field-choice :detail :no-layer-1-chooser}
           (entry/layer-1-choice field)))))

(defn digest [text]
  (host/sha256 (.getBytes text "UTF-8")))

(deftest giraffe-boundary
  ;; Hand-written EDN bodies. The content address is the hash of the
  ;; exact stored bytes, including whitespace.
  (let [dir (.toFile (Files/createTempDirectory "giraffe" (make-array java.nio.file.attribute.FileAttribute 0)))
        body "[{:id :a :status :ready :unblocks 1 :cone 2}]"
        sha (digest body)
        pass (pr-str {:content {:order {:giraffe/object-ref sha}}})
        priority "[{:target :a :pass-rank 9 :relation :focus}]"
        manifest {:run-id "fixture" :files [{:file "pass.edn" :sha256 (digest pass)}
                                         {:file "priority.edn" :sha256 (digest priority)}]}
        lookup {sha (.getBytes body "UTF-8")}]
    (try
      (spit (io/file dir "manifest.edn") (pr-str manifest))
      (spit (io/file dir "pass.edn") pass)
      (spit (io/file dir "priority.edn") priority)
      (is (= [:ready 1 2] (get-in (inputs/read-giraffe dir lookup) [:order "a" :facts])))
      (is (= [:missing-object sha] (:refusal (inputs/read-giraffe dir {}))))
      (is (= [:object-mismatch sha] (:refusal (inputs/read-giraffe dir {sha (.getBytes "[]" "UTF-8")}))))
      (spit (io/file dir "pass.edn") (str pass "\n"))
      (is (= [:manifest-mismatch "pass.edn"] (:refusal (inputs/read-giraffe dir lookup))))
      (spit (io/file dir "pass.edn") pass)
      (spit (io/file dir "priority.edn") (str priority "\n"))
      (is (= [:manifest-mismatch "priority.edn"] (:refusal (inputs/read-giraffe dir lookup))))
      (finally
        (doseq [path (reverse (file-seq dir))] (io/delete-file path)))))
  (is (= [:duplicate-id "a"]
         (:refusal (inputs/giraffe-inputs [(order-row :a :ready) (order-row :a :held)] []))))
  (is (= [:duplicate-id "a"]
         (:refusal (inputs/giraffe-inputs [] [{:target :a} {:target :a}])))))
