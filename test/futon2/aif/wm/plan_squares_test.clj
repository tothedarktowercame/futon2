(ns futon2.aif.wm.plan-squares-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-hole-fit-lines :as fit]
            [futon2.aif.wm.lifecycle-hole-fit-lines-test :as fixture]
            [futon2.aif.wm.lifecycle-hole-lines :as lines]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.lifecycle-provisional-settings :as settings]
            [futon2.aif.wm.plan-squares :as squares]
            [futon2.aif.wm.plan-trial :as trial]))

(def commit "0123456789abcdef0123456789abcdef01234567")
(def context "An outside fact. A disputed copy. A retained source.\n\n## Breadcrumbs\n")

(defn block [id state scope statement]
  (str "### Breadcrumb " id " — " state " — example\n"
       "Resolver: operator\nScope: " scope "\n"
       (when statement (str "Statement: " statement "\n")) "\n"))

(defn statement [text]
  {:sha256 (fixture/sha256 text) :length (alength (fixture/bytes-of text))})

(defn line [text inputs job]
  (let [[a b c] (map #(fixture/span text %) inputs)]
    (str "Fit: at=2026-12-29T16:31Z"
         " pattern=library/example.flexiarg@abcd1234#" (fixture/sha256 "pattern")
         " if=" a " however=" b " because=" c
         " fitter=one judge=two tension=yes:job:1 ground=yes:job:2 result=yes:" job
         " pin=" commit ":" (fixture/sha256 text))))

(defn reading [text]
  (let [table (assoc (p1/read-hole-table {:path "fixture.md" :text text}) :commit commit)
        bytes (fixture/bytes-of text)
        fits (filterv #(= :fit (:kind %)) (lines/read-lines table text))]
    [table bytes fits settings/settings]))

(defn catalogue [text]
  (apply squares/catalogue (reading text)))

(def outside ["An outside fact." "A disputed copy." "A retained source."])
(def first-inputs ["An outside fact." "Ready π" "Cited want"])
(def original
  (str context
       (block "A" "typed" "in scope" "First result")
       (block "B" "typed" "in scope" "Second result")
       (block "C" "typed" "in scope" "Cited want")
       (block "D" "filled" "in scope" "Ready π")
       (block "E" "typed" "set aside" "Excluded want")))

(def records
  [(line original first-inputs "job:A1")
   (line original outside "job:A2")
   (line original outside "job:B")
   (str/replace (line original outside "job:no") "ground=yes:" "ground=no:")
   (str/replace (line original outside "job:stale") #"if=\S+"
                (str "if=0-4#" (fixture/sha256 "gone")))
   (line original outside "job:held")])

(def example
  (reduce (fn [text [owner record]] (fixture/append-under text owner record))
          (str original "### End\n")
          (map vector ["A" "A" "B" "B" "B" "C"] records)))

(deftest only-counting-fits-in-file-order
  (let [result (catalogue example)
        ids (mapv fixture/sha256 (take 3 records))
        [_ _ fits] (reading example)]
    (is (= :ok (:status result)))
    (is (= {:sha256 (fixture/sha256 example) :commit commit
            :path "fixture.md" :reading (:reading (first (reading example)))
            :owners (zipmap ids ["A" "A" "B"])}
           (:pin result)))
    (is (= ids (:order result) (vec (keys (:squares result)))))
    (is (= (zipmap ids ["A" "A" "B"]) (:owners result)))
    (is (= [:judged-no :stale-span :already-held] (mapv :status (:not-squares result))))
    (is (= (mapv :line (drop 3 fits)) (mapv :line (:not-squares result))))
    (is (= (count fits) (+ (count (:squares result)) (count (:not-squares result))
                           (count (:refusals result)))))
    (is (= (set (map statement ["First result" "Second result" "Cited want" "Ready π"]))
           (:facts result)))
    (is (= (set (map statement ["Cited want" "Ready π"])) (:sigma0 result)))
    (is (= {:needs (:sigma0 result) :yields #{(statement "First result")}
            :spoiled-by #{} :in-effect 1 :owner "A"}
           (get-in result [:squares (first ids)])))
    (is (= #{} (get-in result [:squares (second ids) :needs])))
    (is (= #{(statement "Second result")} (get-in result [:squares (last ids) :yields])))
    (let [[table bytes fits options] (reading example)
          changed (squares/catalogue table bytes fits (assoc options :in-effect 1/2))]
      (is (= #{1/2} (set (map :in-effect (vals (:squares changed)))))))))

(deftest identities-survive-shifted-bytes
  (let [before (catalogue example)
        after (catalogue (str "π — shifted\n" example))]
    (is (not= (:pin before) (:pin after)))
    (is (= (select-keys before [:facts :sigma0 :order :squares :owners])
           (select-keys after [:facts :sigma0 :order :squares :owners])))))

(deftest same-seat-and-non-counting-citations
  (let [changed (str/replace example (first records)
                             (str/replace (first records) "judge=two" "judge=one"))
        result (catalogue changed)]
    (is (= [:same-seat :judged-no :stale-span :already-held]
           (mapv :status (:not-squares result))))
    (is (= (set (map statement ["Cited want" "Ready π"])) (:sigma0 result)))
    (is (= 2 (count (:squares result))))))

(deftest fixed-input-must-be-held
  ;; A counting K25 record supplies all its resolving citations. Exercise
  ;; the Fixed control directly with a supplied context missing one citation.
  (let [[table bytes fits options] (reading example)
        entry (first fits)
        resolve #(fit/resolve-span bytes %)
        held (:holds (fit/context-of (:holes table) bytes fits resolve))
        span (get-in entry [:fields :if 0])
        yield (fit/statement-span bytes (first (:holes table)))
        facts {yield (statement "First result")}]
    (is (= {:status :refused :reason :held-outside-V-missing :line (:line entry) :span span}
           (#'squares/project-square entry facts (disj held (resolve span))
                                     resolve yield options)))))

(deftest catalogue-refusals
  (let [[table bytes fits options] (reading example)
        aside (fixture/append-under example "E" (line original outside "job:aside"))
        abstain (str context (block "A" "untyped" "in scope" nil))]
    (is (= :pin-mismatch (:reason (squares/catalogue table (fixture/bytes-of (str example "x")) fits options))))
    (is (= :fit-list-mismatch (:reason (squares/catalogue table bytes (pop fits) options))))
    (is (= :yield-outside-V (:reason (catalogue aside))))
    (is (= "E" (:owner (catalogue aside))))
    (is (= {:status :refused :reason :want-unstated :rows ["A"]} (catalogue abstain)))
    (let [duplicate (catalogue (fixture/append-under example "A" (first records)))]
      (is (= :duplicate-fit-id (:reason duplicate)))
      (is (= 2 (count (:lines duplicate)))))))

(deftest catalogue-feeds-the-same-plan-trial
  (let [text (str context (block "A" "typed" "in scope" "First result") "### End\n")
        record (line text outside "job:single")
        result (catalogue (fixture/append-under text "A" record))
        want (statement "First result")
        inputs {:facts #{want} :sigma0 #{}
                :squares {(fixture/sha256 record) {:needs #{} :yields #{want}
                                                   :spoiled-by #{} :owner "A" :in-effect 1}}}
        options (assoc-in settings/settings [:plan :plan-fuel] 1)
        run #(trial/plan-trial (assoc % :capacity 96 :settings options))
        supplied (run inputs)
        projected (run result)]
    (is (= :ok (:status result)))
    (is (= supplied (dissoc projected :pin)))
    (is (identical? (:pin result) (:pin projected)))
    (is (= 24 (count (get-in projected [:model :states]))))
    (is (= 384 (count (get-in projected [:model :outcomes]))))
    (is (identical? (:pin result) (:closure-pin (meta (:model projected)))))
    (let [choice (trial/plan-choice projected)]
      (is (= (trial/plan-choice supplied) (dissoc (update choice :trial dissoc :pin) :pin)))
      (is (identical? (:pin result) (:pin choice)))
      (is (identical? (:pin result) (get-in choice [:trial :pin])))
      (is (= :plan-fuel-exhausted (:reason choice)))
      (is (= [1/2] (get-in choice [:trial :test-values]))))))

(deftest pin-check-uses-the-committed-reading
  (let [pin (:pin (catalogue example))
        current (select-keys pin [:commit :reading])
        fresh (assoc current :owners (:owners pin))
        moved (assoc current :commit "fedcba9876543210fedcba9876543210fedcba98")
        changed (str/replace-first example "First result" "First resulT")
        edited (assoc current :reading (:reading (first (reading changed))))]
    (is (= {:status :ok} (trial/pin-check pin current) (trial/pin-check pin fresh)))
    (is (= {:status :ok :same-bytes-new-commit true} (trial/pin-check pin moved)))
    (doseq [[key actual] [[:sha256 edited]
                          [:owners (assoc fresh :owners {})]
                          [:path (assoc-in current [:reading :path] "other.md")]]]
      (is (= {:status :refused :reason :plan-pin-mismatch
              :plan pin :current actual :differs [key]}
             (trial/pin-check pin actual))))
    (is (= [:path :sha256 :owners]
           (:differs (trial/pin-check pin (assoc-in (assoc edited :owners {})
                                                   [:reading :path] "other.md")))))))

(deftest pin-survives-plan-choice
  (let [text (str context (block "A" "typed" "in scope" "First result"))
        input (assoc (catalogue text) :capacity 12 :settings settings/settings)
        started (trial/plan-trial input)
        choice (trial/plan-choice started)]
    (is (= :selected (:status choice)))
    (is (identical? (:pin input) (:pin started)))
    (is (identical? (:pin input) (:pin choice)))
    (doseq [[reason result] [[:state-space-too-large (trial/plan-trial (assoc input :capacity 2))]
                             [:invalid-plan-settings (trial/plan-trial (assoc input :settings {}))]
                             [:invalid-finish (trial/plan-choice (assoc started :finishes [#{:unknown}]))]]]
      (is (= reason (:reason result)))
      (is (identical? (:pin input) (:pin result))))))
