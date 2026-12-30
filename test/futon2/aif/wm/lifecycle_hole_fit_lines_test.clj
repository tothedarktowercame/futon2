(ns futon2.aif.wm.lifecycle-hole-fit-lines-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-exit-order :as exits]
            [futon2.aif.wm.lifecycle-hole-enaction :as enaction]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as fixture]
            [futon2.aif.wm.lifecycle-hole-fit-lines :as fit]
            [futon2.aif.wm.lifecycle-hole-lines :as lines]
            [futon2.aif.wm.lifecycle-hole-lines-test :as codec]
            [futon2.aif.wm.lifecycle-write-back-test :as copies])
  (:import [java.nio.charset StandardCharsets]
           [java.security MessageDigest]
           [java.util HexFormat]))

(defn bytes-of [text]
  (.getBytes ^String text StandardCharsets/UTF_8))

(defn sha256 [text]
  (.formatHex (HexFormat/of) (.digest (MessageDigest/getInstance "SHA-256") (bytes-of text))))

(defn span [text quote]
  (let [offset (str/index-of text quote)
        start (alength (bytes-of (subs text 0 offset)))
        end (+ start (alength (bytes-of quote)))]
    (str start "-" end "#" (sha256 quote))))

(defn fit-line [text]
  (str "Fit: at=" codec/at
       " pattern=library/apparatus/example.flexiarg@abcd1234#" (sha256 "fixture pattern")
       " if=" (span text "### The gap") "," (span text "### The six features")
       " however=" (span text "### What HOWEVER is for")
       " because=" (span text "### What the apparatus does about benefits")
       " fitter=worker judge=reader tension=yes:job:1 ground=yes:job:2 result=yes:job:3"
       " pin=" codec/commit ":" (sha256 text)))

(defn append-under [text id line]
  (let [start (str/index-of text (str "### Breadcrumb " id " —"))
        end (str/index-of text "\n\n### " start)]
    (str (subs text 0 end) "\n" line (subs text end))))

(defn fits [text]
  (filterv #(= :fit (:kind %)) (lines/read-lines (codec/table text) text)))

(defn statuses [text]
  (let [table (codec/table text)
        entries (fits text)
        bytes (bytes-of text)]
    (mapv #(fit/fit-status table bytes entries %) entries)))

(defn example []
  (let [text (fixture/example-text)]
    (append-under text "A9" (fit-line text))))

(defn cited-example [other]
  (let [text (fixture/example-text)
        statement (second (re-find #"(?m)^Statement: (one command takes a mission file.*)" text))
        cite (str/replace (fit-line text) #"because=\S+" (str "because=" (span text statement)))]
    (append-under (example) "A4" (other cite))))

(defn cases []
  (let [text (fixture/example-text)
        line (fit-line text)
        initial (example)
        filled (str/replace (append-under text "A1" line) #"(?m)^(### Breadcrumb |Needs: )A1\b" "$1B1")
        unknown (assoc (first (fits initial)) :hole-id "A99")]
    {:fit (first (statuses initial))
     :moved (first (statuses (str "π — shifted\n" initial)))
     :no-statement (first (statuses (append-under text "A2" line)))
     :same-seat (first (statuses (str/replace initial "judge=reader" "judge=worker")))
     :judged-no (first (statuses (str/replace initial "ground=yes:" "ground=no:")))
     :stale-span (first (statuses (str/replace initial "### The gap" "### The GAp")))
     :duplicate (first (statuses (str initial "\n### The gap\n")))
     :unknown-hole (fit/fit-status (codec/table initial) (bytes-of initial) [unknown] unknown)
     :filled (first (statuses filled))
     :cited (last (statuses (cited-example identity)))
     :cited-by-no (last (statuses (cited-example #(str/replace % "result=yes:" "result=no:"))))
     :cited-by-same-seat (last (statuses (cited-example #(str/replace % "judge=reader" "judge=worker"))))
     :cited-by-stale (last (statuses (cited-example #(str/replace % #"because=\S+"
                                                                  (str "because=0-1#" (sha256 "x"))))))}))

(deftest fit-status-and-current-byte-digests
  (let [results (cases)
        first-span (get-in (first (fits (example))) [:fields :if 0])]
    (is (= {:status :fit} (:fit results) (:moved results)))
    (doseq [reason [:unknown-hole :no-statement :same-seat]]
      (is (= {:status :not-fit :reason reason} (results reason))))
    (is (= {:status :not-fit :reason :judged-no :judgments [:ground]} (:judged-no results)))
    (is (= {:status :not-fit :reason :stale-span :corner :if :span first-span}
           (:stale-span results) (:duplicate results)))
    (doseq [key [:tension :ground :result]]
      (let [changed (str/replace (example) (str (name key) "=yes:") (str (name key) "=no:"))]
        (is (= [key] (:judgments (first (statuses changed)))))))
    (is (= [:tension :ground :result]
           (:judgments (first (statuses (str/replace (example) "=yes:" "=no:"))))))))

(deftest whole-file-context-includes-every-resolving-citation
  (let [results (cases)]
    (is (= {:status :not-fit :reason :already-held :source :filled} (:filled results)))
    (is (= {:status :not-fit :reason :already-held :source :cited}
           (:cited results) (:cited-by-no results) (:cited-by-same-seat results)))
    (is (= {:status :fit} (:cited-by-stale results)))
    (let [both (cited-example identity)
          without (str/replace-first both #"(?m)^Fit:.*\n" "")]
      (is (= [(:fit results) (:cited results)] (statuses both)))
      (is (= [(:fit results)] (statuses without))))
    ;; Staleness is per citation, even when another citation on the same line fails.
    (let [bad-input (cited-example #(str/replace % #"however=\S+" (str "however=0-1#" (sha256 "x"))))]
      (is (= :stale-span (:reason (first (statuses bad-input)))))
      (is (= (:cited results) (last (statuses bad-input)))))))

(defn refusals []
  (let [text (fixture/example-text)
        line (fit-line text)]
    (into {}
          (for [[label bad] [[:path-at (str/replace line "library/" "lib@rary/")]
                             [:path-hash (str/replace line "library/" "lib#rary/")]
                             [:bad-span (str/replace line #"if=\S+" "if=oops")]
                             [:reversed (str/replace line #"if=\S+" (str "if=2-1#" (sha256 "a")))]
                             [:upper-case (str/replace line #"if=\S+" (str "if=0-1#" (str/upper-case (sha256 "a"))))]
                             [:empty-however (str/replace line #"however=\S+" "however=")]
                             [:bad-judgment (str/replace line "ground=yes:" "ground=maybe:")]
                             [:empty-job (str/replace line "ground=yes:job:2" "ground=yes:")]
                             [:field-order (str/replace line "fitter=worker judge=reader" "judge=reader fitter=worker")]
                             [:equals (str/replace line "fitter=worker" "fitter=work=er")]
                             [:space (str/replace line "judge=reader" "judge=read er")]
                             [:time (str/replace line codec/at "2026-12-29T16:31+00:00")]]]
            [label (lines/parse-fit-line bad)]))))

(deftest fit-syntax-and-cross-kind-order
  (let [text (fixture/example-text)
        line (fit-line text)
        parsed (lines/parse-fit-line line)
        fields (:fields parsed)
        mixed (append-under text "A9" (str (codec/render-case :observation) "\n" line))
        earlier (str/replace mixed line (str/replace line codec/at "2026-12-29T16:30Z"))
        outside (str line "\n" text)
        expected {:path-at :invalid-pattern :path-hash :invalid-pattern
                  :bad-span :invalid-span :reversed :invalid-span :upper-case :invalid-span
                  :empty-however :empty-however :bad-judgment :invalid-judgment :empty-job :invalid-judgment
                  :field-order :field-order :equals :invalid-field-value :space :invalid-field-value
                  :time :invalid-at}]
    (is (= :fit (:kind parsed)))
    (is (= parsed (lines/parse-line line)))
    (is (= {:path "library/apparatus/example.flexiarg" :commit "abcd1234"
            :content-sha256 (sha256 "fixture pattern")} (:pattern fields)))
    (is (= {:commit codec/commit :content-sha256 (sha256 text)} (:pin fields)))
    (is (= [2 1 1] (mapv #(count (fields %)) [:if :however :because])))
    (is (= {:answer :yes :job-id "job:1"} (:tension fields)))
    (is (= [:observation :fit] (mapv :kind (lines/read-lines (codec/table mixed) mixed))))
    (is (= :out-of-order (:reason (lines/read-lines (codec/table earlier) earlier))))
    (is (= :outside-breadcrumb (:reason (lines/read-lines (codec/table outside) outside))))
    (doseq [[label result] (refusals)]
      (testing (name label)
        (is (= {:status :refused :reason (expected label)} result))))))

(deftest rows-and-exits-survive-the-fit-and-a-k24-write
  (let [original (fixture/example-text)
        text (example)
        rows #(mapv (fn [row] (dissoc row :span)) (:holes (codec/table %)))]
    (is (= (rows original) (rows text)))
    (is (= (:exits (exits/read-exits original)) (:exits (exits/read-exits text))))
    (copies/with-repo text
      (fn [path]
        (let [result (enaction/enact! path (fixture/pin-for path) fixture/nine "plan" fixture/mismatch nil)
              after (slurp path)
              entries (lines/read-lines (:after result) after)]
          (is (= :ok (get-in result [:write :status]) (get-in result [:commit :status])))
          (is (= [:fit :observation] (mapv :kind entries)))
          (is (= (first (fits text)) (assoc (first entries) :path codec/path)))
          (is (= (rows text) (rows after)))
          (is (= (:exits (exits/read-exits text)) (:exits (exits/read-exits after))))
          (is (= [{:status :fit}] (statuses after)))
          (is (= "" (copies/git (.getParent (java.io.File. path)) "status" "--porcelain"))))))))

(deftest statement-span-and-own-want-overlap
  (let [text (fixture/example-text)
        statement (second (re-find #"(?m)^Statement: (one command takes a mission file.*)" text))
        part (subs statement 0 12)
        own (str/replace (fit-line text) #"because=\S+" (str "because=" (span text (str "Statement: " part))))
        own-text (append-under text "A9" own)
        labelled (str/replace (fit-line text) #"because=\S+" (str "because=" (span text (str "Statement: " statement))))
        labelled-text (append-under (example) "A4" labelled)]
    (testing "an own input overlapping the want is refused, though not equal"
      (is (= {:status :not-fit :reason :cites-own-want} (first (statuses own-text)))))
    (testing "the label is outside the Statement fact"
      (is (= {:status :fit} (last (statuses labelled-text)))))))
