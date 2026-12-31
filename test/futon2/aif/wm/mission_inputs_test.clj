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
  {:edges (mapv #(hash-map :benefit %) names)})
(defn order-row [id status]
  {:id id :status status :unblocks 0 :cone 0})

(deftest dispositions
  ;; SelectionMissionField.reason, WholeClickUnnamed.unnamedCandidate and
  ;; SelectionBenefitUnrealised.dispose and deliveryKeepsCandidate.
  ;; Delivery supplies a need but does not state the benefit.
  (let [field {:status :ok
               :entries [(entry-row "a") (entry-row "b") (entry-row "c")
                         (assoc (entry-row "d") :tag :closed)
                         (assoc (entry-row "e") :source {:path "file"})
                         (assoc (entry-row "f") :mission/needs ["absent"])
                         (entry-row "g") (entry-row "h")]
               :links {"a" (reading "y") "b" (reading "z" "x" "z")
                       "c" (reading "x") "f" (reading "y") "h" (reading "x")}}
        giraffe (inputs/giraffe-inputs [(order-row :a :ready)] [])
        {:keys [pub roster stated]} (:inputs (inputs/assemble "root" field giraffe))
        account (:account (menu/dispose pub (assoc-in roster [2 :delivered] true) stated))]
    (is (every? (comp false? :delivered) roster))
    (is (= ["a" "b" "c" "d" "e" "f" "g" "h"] (:candidates pub)))
    (is (= [:candidate :candidate :delivered :out-of-scope :unpinned
            [:waiting "absent"] :candidate :candidate]
           (mapv :status account)))
    (is (= [4 1 1 1 1 0 0] (menu/counts account)))
    (is (= [:set ["x" "z"]] (:kind (second roster))))
    (is (nil? (:link (second roster))))
    (is (= ["x" "z"] (:remaining (second account))))
    (is (nil? (:facts (second roster))))
    (is (= [:undetermined 0 0] (:giraffe (menu/facts (menu/intake account) 2))))
    (is (nil? (:pin (nth roster 4))))
    (is (= [:single "y"] (:kind (first roster))))))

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
               :links {"a" (reading "x") "c" (reading "z")}}
        priority [{:target :b :pass-rank 99 :relation :associated}
                  {:target :a :pass-rank 7 :relation :focus}]
        giraffe (inputs/giraffe-inputs [] priority)
        assembled (inputs/assemble "root" field giraffe)
        {:keys [relation focus] :as raw} (:inputs assembled)
        account (:account (run/dispose raw))
        ledger (menu/intake account)
        numbered (run/numbered raw account)]
    (is (= {"a" :focus "b" :associated "c" [:other 0]} (:relations assembled)))
    (is (= {:count 1 :ids ["c"]} (get-in assembled [:outside-lean-record :relation-defaults])))
    (is (= [:focus :associated [:other 0]] (mapv relation ["a" "b" "c"])))
    ;; SelectionRunRecord.missingTarget. Target zero and the first absent
    ;; positive target get the same explicit default.
    (is (= [:other 0] (numbered focus 0) (numbered 99 4)))
    (is (= :none (:kind (menu/at-target ledger 2))))
    (is (= [2 1 nil] (mapv #(menu/rank ledger %) [1 2 3])))
    (is (= [7 99 nil] (mapv #(:pass-rank (menu/at-target ledger %)) [1 2 3])))
    (is (= [2 1 3] (mapv #(menu/rank-key ledger %) [1 2 3])))
    (is (= [:focused :related :not-yet-evaluated]
           (mapv #(choice/pick-ending focus numbered {:target %}) [1 2 3])))))

(deftest default-relations-cover-the-publication
  (let [field {:status :ok :entries [(entry-row "z") (assoc (entry-row "a") :tag :closed)]}
        assembled (inputs/assemble "root" field (inputs/giraffe-inputs [] []))]
    (is (= {"z" [:other 0] "a" [:other 0]} (:relations assembled)))
    (is (= {:count 2 :ids ["a" "z"]} (get-in assembled [:outside-lean-record :relation-defaults])))))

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

(deftest titles-stay-outside-raw
  (let [base {:status :ok :entries [(entry-row "a") (entry-row "b")]
              :links {"a" (reading "R-K9") "b" (reading "B08" "R-K9")}}
        titles {"R-K9" "Page" "B08" "Work"}
        conflicts {"other" ["One" "Two"]}
        with-titles (assoc base :titles titles :title-conflicts conflicts)
        read-data (fn [data]
                    (with-redefs [field/read-field! (constantly data)
                                  inputs/read-giraffe! (constantly (inputs/giraffe-inputs
                                                                    [(order-row "a" :ready)
                                                                     (order-row "b" :ready)] []))
                                  obs/read-records (constantly {:records [] :sha256 "hash"})
                                  obs/count-unread-lines (constantly 0)]
                      (inputs/read-inputs! inputs/live-paths)))
        plain (:inputs (read-data base))
        data (read-data with-titles)
        raw (:inputs data)]
    (is (= titles (:titles data)))
    (is (= conflicts (:title-conflicts data)))
    (is (= base (:field data)))
    (is (= [[:single "R-K9"] [:set ["B08" "R-K9"]]] (mapv :kind (:roster raw))))
    (is (= (:roster plain) (:roster raw)))
    (is (not-any? #(contains? % :titles) (:roster raw)))
    (is (not (contains? raw :titles)))
    (is (= (:account (run/dispose plain)) (:account (run/dispose raw))))
    (is (= :finished (:stage (run/run raw))))
    (is (= (run/run plain) (run/run raw)))))

(deftest exact-draw
  ;; SelectionDraw.Draw.Valid. The low 11 bits do not affect the draw.
  (doseq [[word expected] [[0 0] [2047 0] [2048 1/9007199254740992]
                           [Long/MIN_VALUE 1/2] [-1 9007199254740991/9007199254740992]]]
    (with-redefs [inputs/random-word (constantly word)]
      (let [u (inputs/draw!)]
        (is (rational? u))
        (is (<= 0 u))
        (is (< u 1))
        (is (= expected u))))))

(deftest draw-before-field
  ;; SelectionDraw.SelectionInputs. The caller cannot supply the draw.
  (let [events (atom [])
        paths (assoc inputs/live-paths :draw 1/4)]
    (with-redefs [inputs/random-word (fn [] (swap! events conj :draw) Long/MIN_VALUE)
                  field/read-field! (fn [_] (swap! events conj :field) {:status :ok :entries []})
                  inputs/read-giraffe! (constantly (inputs/giraffe-inputs [] []))
                  obs/read-records (constantly {:records [] :sha256 "hash"})
                  obs/count-unread-lines (constantly 7)]
      (let [sealed (inputs/read-inputs-with-draw! paths)]
        (is (= [:draw :field] @events))
        (is (= 1/2 (get-in sealed [:inputs :draw])))
        (let [plain (inputs/read-inputs! paths)]
          (is (nil? (get-in plain [:inputs :draw])))
          (is (= (run/run (assoc (:inputs sealed) :draw nil))
                 (run/run (:inputs plain)))))
        (is (= [:draw :field :field] @events)))
      (with-redefs [field/read-field! (fn [_] (swap! events conj :refused)
                                        {:status :refused :reason :links-unread})]
        (is (= {:refusal [:field :links-unread]} (inputs/read-inputs-with-draw! paths)))
        (is (= [:draw :field :field :draw :refused] @events))))))

(deftest draw-boundaries
  ;; SelectionDraw.selectTied and SelectionDecision.drawAt. At boundary j/n
  ;; the first admissible numerator is ceil(j * 2^53 / n). Its predecessor
  ;; chooses j-1, even when j/n itself is not representable on this grid.
  (let [denominator 9007199254740992]
    (doseq [n (range 1 8)
            :let [keys (set (for [t (range 1 (inc n))] [t [0]]))]
            j (range (inc n))
            :let [k (quot (+ (* j denominator) (dec n)) n)]
            [numerator index] [[(dec k) (dec j)] [k j]]
            :when (<= 0 numerator (dec denominator))]
      (with-redefs [inputs/random-word (constantly (bit-shift-left numerator 11))]
        (let [u (inputs/draw!)]
          (is (= [[(inc index) [0]] (when (> n 1) u)] (choice/draw-at keys u))))))))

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
          (is (= #{} (:pending raw)))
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
  (let [field {:status :ok
               :entries [(entry-row "a") (assoc (entry-row "b") :tag :closed)
                         (assoc (entry-row "c") :tag :invented)
                         (entry-row "e")]
               :links {"a" (reading "x")}
               :counts {:open 3 :closed 1 :files 4}
               :unlabelled ["e"]}
        report (:outside-lean-record (inputs/assemble "root" field (inputs/giraffe-inputs [] [])))
        lines (:dispositions report)]
    (is (= [2 0 2 0 0 0 0] (:counts report)))
    (is (= {:count 1 :ids ["b"]} (get-in lines [:out-of-scope :reasons :closed])))
    (is (= {:count 1 :ids ["a"]} (get-in lines [:candidate :reasons :single])))
    (is (= {:count 1 :ids ["e"]} (get-in lines [:candidate :reasons :none])))
    (is (= {:count 1 :reasons {:invented {:count 1 :ids ["c"]}}} (:unruled report)))
    (is (= 4 (+ (get-in report [:unruled :count]) (reduce + (map :count (vals lines))))))
    (is (= {:open 3 :closed 1 :files 4 :unlabelled ["e"]}
           (select-keys report [:open :closed :files :unlabelled])))))

(deftest hand-unpinned-row
  ;; SelectionMissionField.reason and SelectionBenefitUnrealised.tag.
  (let [entries [(entry-row "a")]
        account [{:row {:id "a" :pin nil :kind [:single "x"]} :status :unpinned}]
        report (inputs/disposition-report entries account)]
    (is (= [0 0 0 1 0 0 0] (:counts report)))
    (is (not (contains? (:dispositions report) :unpinned)))
    (is (= {:count 1 :reasons {:unpinned {:count 1 :ids ["a"]}}} (:unruled report)))))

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

(deftest closed-is-not-delivered
  ;; SelectionBenefitUnrealised.held. A closed mission does not make
  ;; its named benefit available, and has no delivery source.
  (let [field {:status :ok
               :entries [(assoc (entry-row "a") :tag :closed)
                         (entry-row "b")]
               :links {"a" (reading "x") "b" (reading "x")}}
        {:keys [pub roster stated]} (:inputs (inputs/assemble "root" field (inputs/giraffe-inputs [] [])))]
    (is (false? (:delivered (first roster))))
    (is (false? (stated "x")))
    (is (= [:out-of-scope :candidate] (mapv :status (:account (menu/dispose pub roster stated)))))))
