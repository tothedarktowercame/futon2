(ns futon2.aif.proposed-pattern-resolver-test
  "PC-C1f: the pattern-text resolver over the library pool and the
  proposed pool (turn-*.candidates.json). All fixtures are temp dirs; no
  real library or proposal storage is read."
  (:require [cheshire.core :as json]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.three-halves-square :as square]
            [futon2.aif.proposed-pattern-resolver :as resolver])
  (:import [java.nio.file Files]))

(defn- temp-dir []
  (doto (.toFile (Files/createTempDirectory "pc-c1f" (make-array java.nio.file.attribute.FileAttribute 0)))
    (.deleteOnExit)))

(defn- spit-file!
  ([dir name content] (spit-file! dir name content nil))
  ([dir name content {:keys [mtime]}]
   (let [f (io/file dir name)]
     (spit f content :encoding "UTF-8")
     (when mtime (.setLastModified f mtime))
     f)))

(defn- candidate
  [id flexiarg & {:as overrides}]
  (merge {:id id :title (str "title of " id)
          :context "ctx" :if "IF text" :however "HOWEVER text"
          :then "THEN text" :because "BECAUSE text" :flexiarg flexiarg}
         overrides))

(defn- proposal-file! [dir name mtime & candidates]
  (spit-file! dir name (json/generate-string
                         {:for "M-test" :by "test" :at "2026-12-04T00:00:00Z"
                          :candidates (vec candidates)})
              {:mtime mtime}))

(defn- sha-of [text]
  (let [d (.digest (java.security.MessageDigest/getInstance "SHA-256")
                   (.getBytes ^String text "UTF-8"))]
    (apply str (map #(format "%02x" %) d))))

(def library-text "library flexiarg of has-one\n")
(def lib-dir (doto (temp-dir) (.mkdirs)))
(def _lib-file (do (io/make-parents (io/file lib-dir "task/has-one.flexiarg"))
                   (spit-file! lib-dir "task/has-one.flexiarg" library-text)))

(deftest library-wins-over-a-same-id-proposal
  ;; (a): the library file resolves even when a proposal proposes the
  ;; same id with a different flexiarg.
  (let [pdir (temp-dir)
        _ (proposal-file! pdir "turn-1.candidates.json" 1000
                          (candidate "task/has-one" "proposed flexiarg of has-one"))
        resolve (resolver/resolver lib-dir [pdir])]
    (is (= library-text (resolve "task/has-one")))
    (is (= library-text (resolve :task/has-one)) "keywords read like library-resolver")
    (is (= {:pool :library
            :path (io/file lib-dir "task/has-one.flexiarg")
            :sha256 (sha-of library-text)}
           (resolver/source [lib-dir [pdir]] "task/has-one")))))

(deftest proposed-only-pattern-resolves-with-pool-and-sha
  ;; (b): an id only in the proposals resolves to its flexiarg text;
  ;; source reports :pool :proposed and the sha of the RETURNED text.
  (let [pdir (temp-dir)
        file (proposal-file! pdir "turn-1.candidates.json" 1000
                             (candidate "task/only-proposed" "proposed flexiarg text"))
        resolve (resolver/resolver lib-dir [pdir])]
    (is (= "proposed flexiarg text" (resolve "task/only-proposed")))
    (let [src (resolver/source [lib-dir [pdir]] "task/only-proposed")]
      (is (= {:pool :proposed :path file :sha256 (sha-of "proposed flexiarg text")
              :text-origin :proposal-flexiarg
              :candidate-file-sha256 (sha-of (slurp file))}
             src)))))

(deftest most-recent-wording-wins
  ;; (c): two proposals of one id; because_search.py's rule (greatest
  ;; file mtime) picks the newer one's flexiarg. Built so the other
  ;; order (older first, or name order) would return a different text.
  (let [pdir (temp-dir)
        older (proposal-file! pdir "turn-a.candidates.json" 1000
                              (candidate "task/two-wordings" "OLDER wording"))
        newer (proposal-file! pdir "turn-z.candidates.json" 2000
                              (candidate "task/two-wordings" "NEWER wording"))
        resolve (resolver/resolver lib-dir [pdir])]
    (is (not= older newer))
    (is (= "NEWER wording" (resolve "task/two-wordings")))
    (is (= newer (:path (resolver/source [lib-dir [pdir]] "task/two-wordings"))))))

(deftest most-recent-tie-breaks-by-later-file-in-traversal
  ;; Same mtime, two files (name order a-then-z): the later file in
  ;; traversal wins, as `>=` does in because_search.py's proposals().
  (let [pdir (temp-dir)
        _ (proposal-file! pdir "turn-a.candidates.json" 1000
                          (candidate "task/tied" "FIRST file wording"))
        _ (proposal-file! pdir "turn-z.candidates.json" 1000
                          (candidate "task/tied" "SECOND file wording"))
        resolve (resolver/resolver lib-dir [pdir])]
    (is (= "SECOND file wording" (resolve "task/tied")))))

(deftest proposal-missing-because-is-not-returned
  ;; (d): a candidate with an empty BECAUSE is incomplete for
  ;; because_search.py, so the id does not resolve.
  (let [pdir (temp-dir)
        _ (proposal-file! pdir "turn-1.candidates.json" 1000
                          (candidate "task/no-because" "flexiarg of the incomplete one"
                                     :because "  "))
        resolve (resolver/resolver lib-dir [pdir])]
    (is (nil? (resolve "task/no-because")))
    (is (nil? (resolver/source [lib-dir [pdir]] "task/no-because")))))

(deftest id-found-nowhere-gives-nil
  ;; (e)
  (let [pdir (temp-dir)
        _ (proposal-file! pdir "turn-1.candidates.json" 1000
                          (candidate "task/somewhere-else" "x"))
        resolve (resolver/resolver lib-dir [pdir])]
    (is (nil? (resolve "task/nowhere")))
    (is (nil? (resolver/source [lib-dir [pdir]] "task/nowhere")))))

(deftest malformed-json-does-not-throw-and-does-not-hide
  ;; (f): a malformed turn-*.candidates.json file is skipped (never
  ;; thrown), and a good file beside it still resolves.
  (let [pdir (temp-dir)
        _ (spit-file! pdir "turn-bad.candidates.json" "{not json at all" {:mtime 5000})
        _ (proposal-file! pdir "turn-good.candidates.json" 1000
                          (candidate "task/next-to-bad" "flexiarg beside the bad file"))
        resolve (resolver/resolver lib-dir [pdir])]
    (is (= "flexiarg beside the bad file" (resolve "task/next-to-bad")))
    (is (nil? (resolve "task/only-in-bad-file")))))

(deftest non-list-candidates-value-is-read-as-empty
  ;; because_search.py reads a `candidates` value that is not a list as
  ;; no candidates; a number there must not throw.
  (let [pdir (temp-dir)
        _ (spit-file! pdir "turn-num.candidates.json" "{\"candidates\": 7}" {:mtime 5000})
        _ (proposal-file! pdir "turn-good.candidates.json" 1000
                          (candidate "task/next-to-number" "flexiarg beside the number file"))
        resolve (resolver/resolver lib-dir [pdir])]
    (is (= "flexiarg beside the number file" (resolve "task/next-to-number")))))

(deftest resolver-text-hashes-to-the-source-sha-in-both-pools
  ;; The published reading pins (:sha256 (source ...)) and authoring reads
  ;; (resolver id); the two must be the same text. Non-ASCII on purpose.
  (let [pdir (temp-dir)
        ldir (temp-dir)
        _ (io/make-parents (io/file ldir "task/lib-one.flexiarg"))
        _ (spit-file! ldir "task/lib-one.flexiarg" "library text — 象\n")
        _ (proposal-file! pdir "turn-1.candidates.json" 1000
                          (candidate "task/prop-one" "proposed text — 象\n"))
        resolve (resolver/resolver ldir [pdir])]
    (doseq [id ["task/lib-one" "task/prop-one"]]
      (is (= (sha-of (resolve id))
             (:sha256 (resolver/source [ldir [pdir]] id)))
          id))))

;; ---------------------------------------------------------------------------
;; PC-R2' b0-6: a complete proposal with no :flexiarg is rendered from its
;; fields and marked as rendered; one with a blank field is named.

(deftest a-proposal-without-flexiarg-is-rendered-from-its-fields
  (let [pdir (temp-dir)
        f (proposal-file! pdir "turn-r.candidates.json" 1000
                          (dissoc (candidate "operator/rendered" nil
                                             :if "When A.\nAnd B." :however "But C."
                                             :then "Do D." :because "E holds.")
                                  :flexiarg))
        text ((resolver/resolver lib-dir [pdir]) "operator/rendered")
        src (resolver/source [lib-dir [pdir]] "operator/rendered")
        parts (square/pattern-parts text)]
    (is (string? text))
    (is (= {"IF" ["When A." "And B."] "HOWEVER" ["But C."] "THEN" ["Do D."] "BECAUSE" ["E holds."]}
           (into {} (map (fn [[k v]] [k (vec (remove str/blank? (map str/trim (str/split-lines v))))]))
                 parts))
        "the four parts read back as the four fields, as written")
    (is (str/includes? text "@status rendered from proposal fields"))
    (is (= :rendered-from-proposal-fields (:text-origin src)))
    (is (= (sha-of (slurp f)) (:candidate-file-sha256 src))
        "the file sha is a locator in source")
    (is (not (str/includes? text (:candidate-file-sha256 src)))
        "the file sha is not in the hashed text")
    (is (not (str/includes? text "turn-r.candidates.json")))
    (is (str/includes? text (str "candidate operator/rendered sha256 " (:candidate-sha256 src))))
    (is (= (sha-of text) (:sha256 src)))
    (is (= :proposed (:pool src)))))

(deftest a-proposal-with-flexiarg-is-returned-unchanged
  (let [pdir (temp-dir)
        _ (proposal-file! pdir "turn-f.candidates.json" 1000
                          (candidate "operator/authored" "AUTHORED FLEXIARG TEXT"))
        src (resolver/source [lib-dir [pdir]] "operator/authored")]
    (is (= "AUTHORED FLEXIARG TEXT" ((resolver/resolver lib-dir [pdir]) "operator/authored")))
    (is (= :proposal-flexiarg (:text-origin src)))
    (is (not (contains? src :candidate-sha256)))))

(defn- rendered [pdir id]
  [((resolver/resolver lib-dir [pdir]) id)
   (:sha256 (resolver/source [lib-dir [pdir]] id))])

(deftest the-rendered-sha-depends-on-the-candidate-not-its-file
  (let [one (dissoc (candidate "operator/keyed" nil) :flexiarg)
        other (dissoc (candidate "operator/unrelated" nil :then "Other THEN.") :flexiarg)
        alone (temp-dir)
        _ (proposal-file! alone "turn-k.candidates.json" 1000 one)
        crowded (temp-dir)
        _ (proposal-file! crowded "turn-k.candidates.json" 1000 other one)
        reordered (temp-dir)
        _ (spit-file! reordered "turn-k.candidates.json"
                      (json/generate-string
                       {:candidates [(into (sorted-map-by #(compare (str %2) (str %1))) one)]
                        :for "M-test"})
                      {:mtime 1000})
        edited (temp-dir)
        _ (proposal-file! edited "turn-k.candidates.json" 1000 (assoc one :however "Changed."))
        [text sha] (rendered alone "operator/keyed")]
    (is (string? text))
    (is (= [text sha] (rendered crowded "operator/keyed"))
        "another candidate in the same file changes neither the text nor its sha")
    (is (= [text sha] (rendered reordered "operator/keyed"))
        "key order and the rest of the file do not matter")
    (is (not= (:candidate-file-sha256 (resolver/source [lib-dir [alone]] "operator/keyed"))
              (:candidate-file-sha256 (resolver/source [lib-dir [crowded]] "operator/keyed")))
        "the files differ: only the locator moves")
    (let [[text' sha'] (rendered edited "operator/keyed")]
      (is (not= text text'))
      (is (not= sha sha') "editing one of the four fields changes the sha"))))

(deftest a-newer-incomplete-candidate-is-named-in-source
  (let [complete (dissoc (candidate "operator/mixed" nil) :flexiarg)
        gap (dissoc (candidate "operator/mixed" nil :then "") :flexiarg)
        newer (temp-dir)
        _ (proposal-file! newer "turn-a.candidates.json" 1000 complete)
        _ (proposal-file! newer "turn-b.candidates.json" 2000 gap)
        older (temp-dir)
        _ (proposal-file! older "turn-a.candidates.json" 2000 complete)
        _ (proposal-file! older "turn-b.candidates.json" 1000 gap)
        src (resolver/source [lib-dir [newer]] "operator/mixed")]
    (is (= :rendered-from-proposal-fields (:text-origin src))
        "the older complete candidate is still used")
    (is (= [:then] (get-in src [:newer-incomplete :missing])))
    (is (str/ends-with? (get-in src [:newer-incomplete :path]) "turn-b.candidates.json"))
    (is (not (contains? (resolver/source [lib-dir [older]] "operator/mixed") :newer-incomplete))
        "an older incomplete candidate is not reported")))

(deftest an-incomplete-proposal-is-named-by-its-missing-fields
  (let [pdir (temp-dir)
        _ (proposal-file! pdir "turn-i.candidates.json" 1000
                          (dissoc (candidate "operator/gap" nil :then " ") :flexiarg :however))]
    (is (nil? ((resolver/resolver lib-dir [pdir]) "operator/gap")))
    (is (nil? (resolver/source [lib-dir [pdir]] "operator/gap")))
    (is (= [:however :then] (:missing (resolver/incomplete [lib-dir [pdir]] "operator/gap"))))
    (is (nil? (resolver/incomplete [lib-dir [pdir]] "task/has-one"))
        "a library pattern is not incomplete")
    (is (nil? (resolver/incomplete [lib-dir [pdir]] "operator/nowhere")))))
