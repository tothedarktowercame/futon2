(ns futon2.aif.wm.lifecycle-write-back
  "The single mission writer. A checked step adds one receipt line. A
  passing attempt also fills the heading and records the witness."
  (:require [clojure.java.shell :as shell]
            [clojure.string :as str]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.wm.lifecycle-hole-candidates :as candidates]
            [futon2.aif.wm.lifecycle-hole-context :as context]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-fit-lines :as fit]
            [futon2.aif.wm.lifecycle-hole-lines :as lines]
            [futon2.aif.wm.lifecycle-hole-observation :as observation]
            [futon2.aif.wm.lifecycle-hole-table :as p1])
  (:import [java.nio.charset StandardCharsets]
           [java.nio.file Files LinkOption Path StandardCopyOption]
           [java.nio.file.attribute FileAttribute]
           [java.time Instant ZoneOffset]
           [java.time.format DateTimeFormatter]
           [java.util Arrays]))

(defn- utf8 [^String text]
  (.getBytes text StandardCharsets/UTF_8))

(defn- refusal [reason]
  {:status :refused :reason reason})

(defn- filled-rows [rows row]
  (mapv #(if (= % row) (assoc-in % [:typing :kind] :filled) %) rows))

(defn write-fill?
  "WriteFill on the pinned rows. The logical fill retains the statement
  and all other fields. A new reading has its own byte coordinates."
  [rows row next]
  (and (some? row)
       (= :in-scope (:scope row))
       (= :typed (get-in row [:typing :kind]))
       (not (context/waiting? rows row))
       (boolean (some #(= row %) rows))
       (= 1 (count (filter #(= (:id row) (:id %)) rows)))
       (= next (filled-rows rows row))))

(defn fill-by-dispatch?
  "The assigned target and the passing observation must name the same row."
  [table pin handed record observation row next]
  (and (dispatch/dispatch-ok? table pin handed record)
       (dispatch/assigned? table pin record)
       (= row (candidates/target table pin (first (:unit record))))
       (write-fill? (:holes table) row next)
       (dispatch/receipt-ok? record observation)
       (= (:hole-id observation) (:id row))
       (= :passing-witness (:value observation))))

(defn- record-error [record]
  (cond
    (not (string? record)) :invalid-record
    (empty? record) :empty-record
    (re-find #"\R" record) :multiline-record
    (not (re-find #"^[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}Z" record))
    :missing-date-stamp))

(defn- append-block [block line]
  ;; P1 includes separator lines in the byte span. Keep them after the new
  ;; record, including the original final newline or its absence at EOF.
  (let [separator (or (re-find #"(?:\r\n|[\r\n])(?:[ \t]*(?:\r\n|[\r\n]))*[ \t]*\z" block) "")
        content (subs block 0 (- (count block) (count separator)))
        newline (re-find #"\r\n|[\r\n]" block)]
    (str content newline line separator)))

(defn- edit-block [block record]
  (append-block (str/replace-first block #"^(### Breadcrumb \S+ — )typed( — )" "$1filled$2")
                (str "Record: " record)))

(defn- splice-block [text row edit]
  (let [bytes (utf8 text)
        {:keys [start-byte end-byte]} (:span row)
        block (String. bytes (int start-byte) (int (- end-byte start-byte)) StandardCharsets/UTF_8)]
    (str (String. bytes 0 (int start-byte) StandardCharsets/UTF_8)
         (edit block)
         (String. bytes (int end-byte) (int (- (alength bytes) end-byte)) StandardCharsets/UTF_8))))

(defn fill-text
  "Splice only the P1 byte span for hole-id. Return text or a typed refusal."
  [text table hole-id record]
  (let [rows (:holes table)
        row (first (filter #(= hole-id (:id %)) rows))
        error (record-error record)]
    (cond
      (= :refused (:status table)) table
      (not= table (p1/read-hole-table {:path (get-in table [:reading :path]) :text text}))
      (refusal :file-changed)
      (not (write-fill? rows row (filled-rows rows row))) (refusal :not-write-fill)
      error (refusal error)
      :else
      (splice-block text row #(edit-block % record)))))

(defn replace-bytes! [^Path path ^bytes expected ^bytes replacement]
  (let [temp (Files/createTempFile (.getParent path) ".fill-" ".tmp" (make-array FileAttribute 0))]
    (try
      (Files/write temp replacement (make-array java.nio.file.OpenOption 0))
      (Files/setPosixFilePermissions temp
                                    (Files/getPosixFilePermissions path (make-array LinkOption 0)))
      (when (Arrays/equals expected (Files/readAllBytes path))
        (Files/move temp path (into-array StandardCopyOption
                                          [StandardCopyOption/ATOMIC_MOVE
                                           StandardCopyOption/REPLACE_EXISTING])))
      (finally (Files/deleteIfExists temp)))))

(defn- publish! [path original edited expected-rows]
  (if-not (replace-bytes! path original edited)
    (refusal :file-changed)
    (let [verified (try
                     (let [table (p1/read-hole-file (str path))]
                       (when (and (= :ok (:status table))
                                  (= (identity/sha256 edited) (get-in table [:reading :content-sha256]))
                                  (= expected-rows (:holes table)))
                         table))
                     (catch Exception _ nil))]
      (cond
        verified {:status :ok :table verified :bytes edited}
        (replace-bytes! path edited original) (refusal :verification-failed)
        :else (refusal :file-changed)))))

(defonce ^:private write-lock (Object.))

(defn- git [repo & args]
  (apply shell/sh "git" "-C" (str repo) args))

(defn- absolute [path]
  (.normalize (.toAbsolutePath (Path/of (str path) (make-array String 0)))))

(defn- location [repo-dir path]
  (let [top (git repo-dir "rev-parse" "--show-toplevel")]
    (when (zero? (:exit top))
      (let [root (absolute (str/trim (:out top)))
            file (.normalize (.resolve root (str path)))
            relative (str (.relativize root file))]
        (when (and (.startsWith file root)
                   (not (re-find #"^:|[\[\]*?]" relative))
                   (Files/isRegularFile file (make-array LinkOption 0))
                   (= file (.toRealPath file (make-array LinkOption 0))))
          {:repo (str root) :file file :relative relative})))))

(defn- head [repo]
  (let [result (git repo "rev-parse" "--verify" "HEAD")]
    (when (zero? (:exit result)) (str/trim (:out result)))))

(defn committed-reading
  "Require the working bytes to match the blob at the captured HEAD.
  A file without breadcrumbs can still have a committed reading."
  [repo-dir path]
  (if-let [{:keys [repo file relative]} (location repo-dir path)]
    (let [commit (head repo)
          blob (when commit (git repo "show" (str commit ":" relative) :out-enc :bytes))
          bytes (Files/readAllBytes file)]
      (if (and (zero? (:exit blob -1)) (Arrays/equals bytes ^bytes (:out blob)))
        (with-meta {:commit commit :reading {:path (str path) :content-sha256 (identity/sha256 bytes)}}
          {::text (String. bytes StandardCharsets/UTF_8)})
        (refusal :uncommitted-mission-file)))
    (refusal :not-in-repo)))

(defn- index-lock [repo]
  (let [result (git repo "rev-parse" "--absolute-git-dir")]
    (when (zero? (:exit result))
      (.resolve (absolute (str/trim (:out result))) "index.lock"))))

(defn- wait-for-index [lock deadline]
  (loop []
    (cond
      (not (Files/exists lock (make-array LinkOption 0))) true
      (>= (System/nanoTime) deadline) false
      :else (do (Thread/sleep 100) (recur)))))

(defn commit-mission-file!
  "Commit just the mission path. Wait for another Git process's index lock
  without taking ownership of it. A failure leaves the published bytes in place."
  ([repo-dir path message]
   (commit-mission-file! repo-dir path message nil))
  ([repo-dir path message expected-sha]
   (if-let [{:keys [repo file relative]} (location repo-dir path)]
     (let [lock (index-lock repo)
           deadline (+ (System/nanoTime) 30000000000)]
       (loop []
         (cond
           (nil? lock) (refusal :not-in-repo)
           (not (wait-for-index lock deadline)) (refusal :index-locked)
           (and expected-sha (not= expected-sha (identity/sha256 (Files/readAllBytes file))))
           (refusal :file-changed)
           :else
           (let [{:keys [exit err]} (git repo "commit" "-m" message "--" relative)]
             (cond
               (zero? exit) {:status :ok :commit (head repo)}
               (and (str/includes? err "index.lock") (str/includes? err "File exists"))
               (if (< (System/nanoTime) deadline) (recur) (refusal :index-locked))
               :else (assoc (refusal :commit-failed) :exit exit :stderr err))))))
     (refusal :not-in-repo))))

(defn utc-minute []
  (.format (.withZone (DateTimeFormatter/ofPattern "uuuu-MM-dd'T'HH:mm'Z'") ZoneOffset/UTC)
           (Instant/now)))

(defn- append-return [text line]
  ;; Keep the breadcrumb section's other headings in their original section.
  (let [newline (re-find #"\r\n|[\r\n]" text)
        section (or (re-find #"(?m)^## Step returns$(?s:.*?)(?=^#{1,3} |\z)" text)
                    (re-find #"(?m)^## Breadcrumbs$(?s:.*?)(?=^#{1,2} |\z)" text))
        existing? (str/starts-with? section "## Step returns")
        addition (if existing? line (str newline "## Step returns" newline line))]
    (str/replace-first text section (append-block section addition))))

(defn- append-text [text table hole-id line]
  (if hole-id
    (let [row (first (filter #(= hole-id (:id %)) (:holes table)))]
      (splice-block text row #(append-block % line)))
    (append-return text line)))

(defn- logical-rows [rows]
  (mapv #(dissoc % :span) rows))

(defn- recheck [parsed text catalogue]
  (let [pair (lines/line->inputs parsed text catalogue)]
    (if (vector? pair)
      (let [[record receipt] pair
            {:keys [table pin]} (meta pair)
            reader (case (:kind parsed)
                     :observation observation/read-observation
                     :return observation/read-return
                     :no-verdict observation/read-no-verdict)]
        (reader table pin record receipt))
      pair)))

(defn- fit-check [table bytes entries parsed]
  (let [result (fit/fit-status table bytes (filterv #(= :fit (:kind %)) entries) parsed)]
    (if (or (= :fit (:status result)) (#{:judged-no :already-held} (:reason result)))
      result
      (assoc result :status :refused))))

(defn- publish-line! [file original table text parsed line expected-rows record-text]
  (let [hole-id (:hole-id parsed)
        passing? (= :passing-witness (get-in parsed [:fields :value]))
        edited (if passing? (fill-text text table hole-id record-text) text)]
    (if-not (string? edited)
      edited
      (let [edited-table (p1/read-hole-table {:path (str file) :text edited})
            final-text (append-text edited edited-table hole-id line)
            next (p1/read-hole-table {:path (str file) :text final-text})
            entries (lines/read-lines next final-text)]
        (cond
          (= :refused (:status next)) next
          (= :refused (:status entries)) entries
          (not= (inc (count (lines/read-lines table text))) (count entries))
          (refusal :verification-failed)
          (not= (logical-rows expected-rows) (logical-rows (:holes next))) (refusal :verification-failed)
          :else
          (let [bytes (utf8 final-text)
                ;; A new line can itself duplicate a citation. Check the exact
                ;; candidate bytes before rename. publish! verifies their hash
                ;; and P1 rows on reread before this status can be returned.
                status (when (= :fit (:kind parsed)) (fit-check next bytes entries parsed))]
            (if (= :refused (:status status))
              status
              (let [written (assoc (publish! file original bytes (:holes next)) :line line)]
                (if (and status (= :ok (:status written)))
                  (assoc written :fit-status (fit-check (:table written) bytes entries parsed))
                  written)))))))))

(defn append-line!
  "Append one K23 line. Attempt pins carry :hole-id for breadcrumb placement.
  A passing line needs the record text and the expected filled rows.
  A successful write returns the verified UTF-8 bytes under :bytes.
  Supply the pinned K53 catalogue for indexed entries. All edits are
  prepared in memory before the one compare-and-rename."
  ([path pin line expected-rows]
   (append-line! path pin line expected-rows nil))
  ([path pin line expected-rows record-text]
   (append-line! path pin line expected-rows record-text nil))
  ([path pin line expected-rows record-text catalogue]
   (locking write-lock
     (let [file (absolute path)
           original (Files/readAllBytes file)
           text (String. original StandardCharsets/UTF_8)
           table (p1/read-hole-table {:path (str path) :text text})
           parsed (assoc (lines/parse-line line) :hole-id (:hole-id pin) :path (str path))
           entries (lines/read-lines table text)
           at (get-in parsed [:fields :at])]
       (cond
         (not= (:reading pin) (:reading table)) (refusal :file-changed)
         (= :refused (:status table)) table
         (= :refused (:status parsed)) parsed
         (= :fit (:kind parsed)) (refusal :requires-write-fit)
         (= :refused (:status entries)) entries
         (and (seq entries) (neg? (compare at (get-in (last entries) [:fields :at]))))
         (refusal :out-of-order)
         (not= (:commit pin) (get-in parsed [:fields :pin :commit])) (refusal :pin-mismatch)
         :else
         (let [checked (recheck parsed text catalogue)]
           (if (= :ok (:status checked))
             (publish-line! file original table text parsed line expected-rows record-text)
             checked)))))))

(defn- blob [repo {:keys [commit path]}]
  (let [result (git repo "show" (str commit ":" path) :out-enc :bytes)]
    (when (zero? (:exit result)) (:out result))))

(defn- span-error [^bytes pinned {:keys [start end sha256] :as span}]
  (cond
    (or (> end (alength pinned))
        (not= sha256 (identity/sha256 (Arrays/copyOfRange pinned (int start) (int end)))))
    (refusal :span-digest-mismatch)
    (not (fit/resolve-span pinned span)) (refusal :span-not-unique-at-pin)))

(defn- pin-error [repo relative head parsed]
  (let [pin (get-in parsed [:fields :pin])
        commit (:commit pin)]
    (if-not (zero? (:exit (git repo "merge-base" "--is-ancestor" commit head)))
      (refusal :pin-not-ancestor)
      (let [pinned (blob repo (assoc pin :path relative))]
        (if (or (nil? pinned) (not= (:content-sha256 pin) (identity/sha256 pinned)))
          (refusal :pin-sha-mismatch)
          (some (fn [{:keys [span] :as citation}]
                  (when-let [error (span-error pinned span)]
                    (merge error citation)))
                (fit/citations parsed)))))))

(defn- pattern-error [library pattern]
  (let [bytes (blob library pattern)]
    (cond
      (nil? bytes) (refusal :pattern-not-found)
      (not= (:content-sha256 pattern) (identity/sha256 bytes)) (refusal :pattern-sha-mismatch))))

(defn- prepare-fit! [repo-dir path library line hole-id]
  (let [reading (committed-reading repo-dir path)]
    (if (= :refused (:status reading))
      reading
      (let [{:keys [repo file relative]} (location repo-dir path)
            original (Files/readAllBytes file)
            text (String. original StandardCharsets/UTF_8)
            table (p1/read-hole-table {:path (str path) :text text})
            entries (lines/read-lines table text)
            parsed (assoc (lines/parse-fit-line line) :hole-id hole-id :path (str path))
            fields (:fields parsed)]
        (cond
          (not= (get-in reading [:reading :content-sha256]) (identity/sha256 original)) (refusal :file-changed)
          (= :refused (:status table)) table
          (= :refused (:status entries)) entries
          (and (seq entries) (neg? (compare (:at fields) (get-in (last entries) [:fields :at]))))
          (refusal :out-of-order)
          :else
          (or (pin-error repo relative (:commit reading) parsed)
              (pattern-error library (:pattern fields))
              ;; The candidate's own resolving citations also enter stated.
              (let [status (fit-check table original (conj entries parsed) parsed)]
                (if (= :refused (:status status))
                  status
                  (publish-line! file original table text parsed line (:holes table) nil)))))))))

(defn write-fit!
  "Append one Fit record and commit only the mission. The fit map is K23's
  parsed fields plus :hole-id. A negative judgment is a record. A failed
  commit leaves the write in place and is reported under :commit."
  ([repo-dir path record]
   (write-fit! repo-dir path record "/home/joe/code/futon3"))
  ([repo-dir path {:keys [hole-id at] :as record} library]
   (locking write-lock
     (let [line (lines/render-fit (dissoc record :hole-id))
           written (if (string? line) (prepare-fit! repo-dir path library line hole-id) line)]
       (if (= :ok (:status written))
         (assoc written :commit
                (commit-mission-file! repo-dir path (str "WM fit " hole-id " at " at)
                                      (get-in written [:table :reading :content-sha256])))
         written)))))

(defn- write-plan [table pin record checked record-text]
  (let [seen (:observation checked)
        id (or (:hole-id seen) (:hole-id checked))
        rows (:holes table)
        row (first (filter #(= id (:id %)) rows))
        passing? (= :passing-witness (:value seen))
        next (if passing? (filled-rows rows row) rows)
        kind (cond seen :observation id :no-verdict :else :return)]
    (cond
      (and passing? (not (fill-by-dispatch? table pin (:handed record) record seen row next)))
      (refusal :not-fill-by-dispatch)
      (and passing? (record-error record-text)) (refusal (record-error record-text))
      :else {:kind kind :id id :rows next})))

(defn write-step!
  "Write and commit a checked step. Return the write and commit results
  separately so a failed commit cannot cause a retry or a second rename."
  ([table pin record checked record-text at]
   (write-step! table pin record checked record-text at nil))
  ([table pin record checked record-text at catalogue]
   (locking write-lock
    (let [path (get-in table [:reading :path])
          repo (str (.getParent (absolute path)))
          {:keys [kind id rows] :as plan} (write-plan table pin record checked record-text)
          commit (:commit record)
          line (when kind (lines/render kind checked record commit at))
          written (cond
                    (= :refused (:status plan)) plan
                    (not (string? line)) line
                    :else (append-line! path (assoc pin :hole-id id :commit commit)
                                        line rows record-text catalogue))]
      (if (= :ok (:status written))
        {:write written
         :commit (commit-mission-file! repo path (str "WM step " (or id "return") " " (name kind) " at " at)
                                       (get-in written [:table :reading :content-sha256]))}
        {:write written :commit nil})))))

(defn write-fill!
  "Direct K6 entry for a passing dispatch. Read the full observation and
  commit the combined fill and observation through the same step writer."
  [path pin handed record observation record-text]
  (let [table (p1/read-hole-table {:path path :text (slurp path :encoding "UTF-8")})
        rows (:holes table)
        id (when (= 1 (count (:unit record))) ((:owner pin) (first (:unit record))))
        row (first (filter #(= id (:id %)) rows))]
    (cond
      (= :refused (:status table)) table
      (not= (:reading pin) (:reading table)) (refusal :file-changed)
      (not (fill-by-dispatch? table pin handed record observation row (filled-rows rows row)))
      (refusal :not-fill-by-dispatch)
      (record-error record-text) (refusal (record-error record-text))
      :else
      (let [reading (committed-reading (str (.getParent (absolute path))) path)
            record (assoc record :handed handed :commit (:commit reading))
            checked (observation/read-observation table pin record observation)]
        (cond
          (= :refused (:status reading)) reading
          (= :refused (:status checked)) checked
          :else
          (let [{:keys [write commit]} (write-step! table pin record checked record-text (subs record-text 0 17))]
            (if commit (assoc write :commit commit) write)))))))
