(ns futon2.aif.wm.mission-inputs-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.benefit-observations :as obs]
            [futon2.aif.wm.entry-choice :as entry]
            [futon2.aif.wm.entry-field :as field]
            [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.mission-choice :as choice]
            [futon2.aif.wm.mission-inputs :as inputs]
            [futon2.aif.wm.mission-menu :as menu]
            [futon2.aif.wm.mission-run-record :as run])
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

(deftest raw-publication
  ;; SelectionRunRecord.Example.duplicate. Disposal belongs to the run.
  (let [field {:status :ok :entries [(entry-row "a") (entry-row "a")]}
        assembled (inputs/assemble "root" field (inputs/giraffe-inputs [] []))
        raw (assoc (:inputs assembled) :records [] :slice ["slice" 0] :unread-count 0)
        result (run/run raw)]
    (is (= :publication (:stage result)))
    (is (= [:duplicate "a"] (:why result)))
    (is (= [["a" pin] ["a" pin]] (second (:evidence result))))
    (is (:valid? (run/check raw result)))
    (is (= {:status :refused :reason :no-entry-field-choice :detail :no-layer-1-chooser}
           (entry/layer-1-choice field)))))

(deftest raw-slice
  ;; SelectionRunRecord.Raw. Only the reader assigns the provisional cutoff.
  (with-redefs [field/read-field! (constantly {:status :ok :entries []})
                inputs/read-giraffe! (constantly (inputs/giraffe-inputs [] []))
                obs/count-unread-lines (constantly 7)]
    (doseq [[history cutoff] [[[] 0] [[{:at 8} {:at 4}] 8]]]
      (with-redefs [obs/read-records
                    (constantly {:records history :sha256 "hash"})]
        (let [raw (:inputs (inputs/read-inputs! inputs/live-paths))]
          (is (= [(:records inputs/live-paths) cutoff] (:slice raw)))
          (is (= "hash" (:slice-sha256 raw)))
          (is (= 7 (:unread-count raw))))))
    (with-redefs [obs/read-records
                  (constantly {:refusal [:invalid-json 1]})]
      (is (= [:invalid-json 1] (:refusal (inputs/read-inputs! inputs/live-paths)))))))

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

(deftest reason-lines
  ;; SelectionBenefitUnrealised.tag and total. The report partitions
  ;; the account again, without changing its seven disposition counts.
  (let [entries [{:id "a" :source pin :tag :admitted}
                 {:id "b" :source pin :tag :refused :disposition :complete}
                 {:id "c" :source pin :tag :refused :disposition :inactive}
                 {:id "d" :source pin :tag :refused :disposition :draft}
                 {:id "e" :source pin :tag :refused :disposition :open-mission-without-wants}
                 {:id "f" :source pin :tag :refused :disposition :operator-gated}
                 {:id "g" :source pin :tag :unread :reason :unknown-status}
                 {:id "h" :source pin :tag :unread :reason :source-contract-not-conclusive}
                 {:id "i" :source pin :tag :stored-differs}
                 {:id "j" :source pin :tag :unread :reason :no-stored-record}
                 {:id "k" :source pin :tag :unread :reason :invalid-pin}
                 {:id "l" :source pin :tag :unread :reason :p1-pin-mismatch}
                 {:id "m" :source pin :tag :refused :reason :p1-source-mismatch}
                 {:id "n" :source pin :tag :unread :reason :breadcrumbs-all-filled}
                 {:id "o" :source pin :tag :unread :reason :invented}
                 {:id "p" :source pin :tag :missing-source :stored {:source pin}}
                 {:id "q" :source pin :tag :admitted}
                 {:id "r" :source pin :tag :unread :reason :unknown-status}]
        field {:status :ok :entries (vec (reverse entries)) :links {"a" (reading "x")}}
        assembled (inputs/assemble "root" field (inputs/giraffe-inputs [] []))
        report (:outside-lean-record assembled)
        lines (:dispositions report)]
    (is (= [1 0 15 1 0 1 0] (:counts report)))
    (is (= {:count 1 :reasons {:single {:count 1 :ids ["a"]}}} (:candidate lines)))
    (is (= {:count 5 :reasons {:complete {:count 1 :ids ["b"]}
                               :inactive {:count 1 :ids ["c"]}
                               :draft {:count 1 :ids ["d"]}
                               :open-mission-without-wants {:count 1 :ids ["e"]}
                               :operator-gated {:count 1 :ids ["f"]}}}
           (:out-of-scope lines)))
    (is (= {:count 3 :reasons {:unknown-status {:count 2 :ids ["g" "r"]}
                               :source-contract-not-conclusive {:count 1 :ids ["h"]}}}
           (:reader-failures report)))
    (is (= {:count 7 :reasons {:stored-differs {:count 1 :ids ["i"]}
                               :no-stored-record {:count 1 :ids ["j"]}
                               :invalid-pin {:count 1 :ids ["k"]}
                               :p1-pin-mismatch {:count 1 :ids ["l"]}
                               :p1-source-mismatch {:count 1 :ids ["m"]}
                               :breadcrumbs-all-filled {:count 1 :ids ["n"]}
                               :invented {:count 1 :ids ["o"]}}}
           (:unruled report)))
    (is (= {:count 1 :reasons {:missing-source {:count 1 :ids ["p"]}}} (:unpinned lines)))
    (is (= {:count 1 :reasons {:no-benefit-stated {:count 1 :ids ["q"]}}}
           (:no-benefit-stated lines)))
    (is (= 18 (reduce + (map :count (concat (vals lines) [(:reader-failures report)
                                                         (:unruled report)])))))
    (is (= ["a" "b" "c" "d" "e" "f" "g" "h" "i" "j" "k" "l" "m" "n" "o" "p" "q" "r"]
           (sort (mapcat :ids (mapcat (comp vals :reasons)
                                      (concat (vals lines) [(:reader-failures report)
                                                           (:unruled report)]))))))))

(deftest account-conservation
  ;; SelectionMissionField.check. An account with duplicate, missing
  ;; or unexpected IDs cannot be used to produce reporting lines.
  (let [entries [(entry-row "a")]
        a {:row {:id "a" :kind [:single "x"]} :status :candidate}
        b (assoc-in a [:row :id] "b")]
    (is (= {:refusal [:duplicate "a"]} (inputs/disposition-report entries [a a])))
    (is (= {:refusal [:duplicate "a"]} (inputs/disposition-report (concat entries entries) [a])))
    (is (= {:refusal [:missing "a"]} (inputs/disposition-report entries [])))
    (is (= {:refusal [:unexpected "b"]} (inputs/disposition-report entries [a b])))))

(deftest stored-path-is-not-a-pin
  ;; SelectionMissionField.dispose. The stored source is not a file reading.
  (let [stored {:id "a" :tag :missing-source :source pin :stored {:source pin}}
        field {:status :ok :entries [stored]}
        {:keys [pub roster stated]} (:inputs (inputs/assemble "root" field (inputs/giraffe-inputs [] [])))]
    (is (= ["a"] (:candidates pub)))
    (is (= [] (:sources pub)))
    (is (nil? (:pin (first roster))))
    (is (= :unpinned (get-in (menu/dispose pub roster stated) [:account 0 :status])))
    (is (= (digest "[[\"a\" nil nil]]") (get-in pub [:ref :sha256])))))

(deftest complete-is-not-delivered
  ;; SelectionBenefitUnrealised.held. A complete mission does not make
  ;; its named benefit available, even with a filled hole table.
  (let [field {:status :ok
               :entries [(assoc (entry-row "a") :tag :refused :disposition :complete)
                         (entry-row "b")]
               :links {"a" (reading "x") "b" (reading "x")}
               :input-tables {"a" {:status :ok :holes [{:scope :in-scope :typing {:kind :filled}}]}}}
        {:keys [pub roster stated]} (:inputs (inputs/assemble "root" field (inputs/giraffe-inputs [] [])))]
    (is (false? (:delivered (first roster))))
    (is (false? (stated "x")))
    (is (= [:out-of-scope :candidate] (mapv :status (:account (menu/dispose pub roster stated)))))))
