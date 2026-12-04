(ns futon2.aif.want-recruitment-publish
  "Publish a recruitment-derived reading through the existing registry entry.

  Wraps `futon2.aif.target-reading-registry/publish!`: the analysis is built
  by `futon2.aif.want-recruitment-analysis/analysis`, and the remaining
  registry arguments are derived here. The excerpt is the whole mission text
  (the reading covers the mission document, not one HEAD section), so the
  excerpt digest is the sha256 of that text's UTF-8 bytes and the request
  carries the text as `:source_text` — the field
  `futon2.aif.cascade-shape-g` reads for the HEAD-template-only guard.

  No Python request builder and no validator provenance: the record's
  `:validator-version` is \"want-recruitment-analysis/v1\", naming the builder
  actually used. Nothing here is on the click path; a refusal from the
  analysis builder is returned unchanged and nothing is written."
  (:require [clojure.java.io :as io]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.target-reading-registry :as readings]
            [futon2.aif.want-recruitment-analysis :as analysis]))

(def validator-version "want-recruitment-analysis/v1")

(defn- excerpt-digest
  ^String [^String mission-text]
  (identity/sha256 (.getBytes mission-text "UTF-8")))

(defn- source-file-digest
  "SHA-256 of the source file's bytes when PATH names a readable file;
   otherwise the digest of the mission text itself, so the record still pins
   the bytes the analysis was built from."
  [^String source-path mission-text]
  (if (.isFile (io/file source-path))
    (readings/source-file-digest source-path)
    (excerpt-digest mission-text)))

(defn- request
  "The map the registry's publish! checks: a map whose [:task :excerpt_sha256]
   agrees with the excerpt digest, and whose :source_text is the mission text
   (the whole text is the excerpt here)."
  [mission-text excerpt-digest source-file-digest]
  {:source_text mission-text
   :task {:excerpt_sha256 excerpt-digest
          :content_sha256 source-file-digest}})

(defn publish!
  "RECORD is a :wm/want-recruitment-v1 record; MISSION-TEXT the mission
   document it was read from; SOURCE-PATH the path of that document;
   PATTERN-SHA256 a function pattern-id -> hex64 sha of the pattern's
   library file (nil when the pattern is not in the library), as
   want-recruitment-analysis/analysis takes it.

   Returns the registry's result — the published :wm/target-reading-v1
   record, or its typed refusal — or, when the analysis builder refuses
   (:mission-text-changed, :row-not-in-text, :pattern-not-in-library),
   that refusal unchanged, with nothing written under ROOT."
  [root {:keys [record mission-text source-path pattern-sha256]}]
  (let [built (analysis/analysis {:record record
                                  :mission-text mission-text
                                  :pattern-sha256 pattern-sha256})]
    (if (:refusal built)
      built
      (let [excerpt (excerpt-digest mission-text)
            file-digest (source-file-digest source-path mission-text)]
        (readings/publish! root
                           {:target-id (:target record)
                            :source-path source-path
                            :excerpt-digest excerpt
                            :source-file-digest file-digest
                            :request (request mission-text excerpt file-digest)
                            :analysis built
                            :validator-version validator-version})))))
