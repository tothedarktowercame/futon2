(ns futon2.aif.wm.lifecycle-write-back
  "Fill one dispatched hole. The exit verdicts are outside the write."
  (:require [clojure.string :as str]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.wm.lifecycle-hole-candidates :as candidates]
            [futon2.aif.wm.lifecycle-hole-context :as context]
            [futon2.aif.wm.lifecycle-hole-dispatch :as dispatch]
            [futon2.aif.wm.lifecycle-hole-table :as p1])
  (:import [java.nio.charset StandardCharsets]
           [java.nio.file Files LinkOption Path StandardCopyOption]
           [java.nio.file.attribute FileAttribute]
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

(defn- edit-block [block record]
  ;; P1 includes separator lines in the byte span. Keep them after the new
  ;; record, including the original final newline or its absence at EOF.
  (let [separator (or (re-find #"(?:\r\n|[\r\n])(?:[ \t]*(?:\r\n|[\r\n]))*[ \t]*\z" block) "")
        content (subs block 0 (- (count block) (count separator)))
        newline (re-find #"\r\n|[\r\n]" block)
        heading (str/replace-first content #"^(### Breadcrumb \S+ — )typed( — )" "$1filled$2")]
    (str heading newline "Record: " record separator)))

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
      (let [bytes (utf8 text)
            {:keys [start-byte end-byte]} (:span row)
            block (String. bytes (int start-byte) (int (- end-byte start-byte)) StandardCharsets/UTF_8)]
        (str (String. bytes 0 (int start-byte) StandardCharsets/UTF_8)
             (edit-block block record)
             (String. bytes (int end-byte) (int (- (alength bytes) end-byte)) StandardCharsets/UTF_8))))))

(defn- shifted-rows [next row delta]
  ;; Only the end of the edited block and both ends of later blocks move.
  (let [start (get-in row [:span :start-byte])]
    (mapv (fn [r]
            (let [offset (get-in r [:span :start-byte])]
              (cond-> r
                (> offset start) (update-in [:span :start-byte] + delta)
                (>= offset start) (update-in [:span :end-byte] + delta))))
          next)))

(defn- replace-bytes! [^Path path ^bytes expected ^bytes replacement]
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
        verified {:status :ok :table verified}
        (replace-bytes! path edited original) (refusal :verification-failed)
        :else (refusal :file-changed)))))

(defonce ^:private write-lock (Object.))

(defn write-fill!
  "Write a single fill against the pinned file, then verify the new P1
  reading. A failed verification restores the original bytes if the file
  still contains this write. Compare bytes again before each atomic rename."
  [path pin handed record observation record-text]
  (locking write-lock
    (let [file (.toAbsolutePath (Path/of (str path) (make-array String 0)))
          original (Files/readAllBytes file)]
      (if (not= (identity/sha256 original) (get-in pin [:reading :content-sha256]))
        (refusal :file-changed)
        (let [text (String. original StandardCharsets/UTF_8)
              table (p1/read-hole-table {:path (str path) :text text})
              rows (:holes table)
              id (when (= 1 (count (:unit record)))
                   ((:owner pin) (first (:unit record))))
              row (first (filter #(= id (:id %)) rows))
              next (filled-rows rows row)]
          (cond
            (= :refused (:status table)) table
            (not (fill-by-dispatch? table pin handed record observation row next))
            (refusal :not-fill-by-dispatch)
            :else
            (let [edited (fill-text text table (:id row) record-text)]
              (if (string? edited)
                (let [bytes (utf8 edited)
                      delta (- (alength bytes) (alength original))]
                  (publish! file original bytes (shifted-rows next row delta)))
                edited))))))))
