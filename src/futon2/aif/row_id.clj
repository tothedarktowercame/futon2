(ns futon2.aif.row-id
  "A name for one acceptance row of a mission that survives the row moving and
  its checkbox changing. Recruitment names a row by its line number, which
  changes whenever the file is edited above it; an application event and a
  closure observation written later must be able to name the same row."
  (:require [clojure.string :as str])
  (:import (java.security MessageDigest)))

(defn normal-text
  "ROW-TEXT without its list mark and checkbox, whitespace collapsed."
  [row-text]
  (-> (str row-text)
      (str/replace #"^\s*(?:[-*+]|\d+[.)])?\s*\[[ xX]\]\s*" "")
      (str/replace #"\s+" " ")
      str/trim))

(defn- hex12 [^String text]
  (let [bytes (.digest (MessageDigest/getInstance "SHA-256") (.getBytes text "UTF-8"))]
    (subs (apply str (map #(format "%02x" %) bytes)) 0 12)))

(defn row-id
  "\"<mission>#<12 hex>\": the mission id and the first 12 hex digits of the
  SHA-256 of the mission id, a newline and the row's normal text."
  [mission row-text]
  (str mission "#" (hex12 (str mission "\n" (normal-text row-text)))))

(defn cascade-id
  "\"<target>#c-<12 hex>\": the target and the first 12 hex digits of the
  SHA-256 of the cascade's ROW-IDS, sorted as strings and joined by
  newlines. The same rows give the same id wherever they sit in the file and
  in whatever order they are listed. A hash rather than the row-ids joined:
  a 20-row cascade would otherwise have a 260-character id, and a one-row
  cascade would share its row's name; the c- marks the id as a cascade's.

  Refuses (:kind :cascade-row-id-absent) when ROW-IDS is empty or holds a
  non-string. want-reading-policies/policies refuses a want without a row-id
  before any cascade is built, so this does not fire on a running path."
  [target row-ids]
  (when (or (empty? row-ids) (not-every? string? row-ids))
    (throw (ex-info "Cascade id needs the row-id of every row"
                    {:kind :cascade-row-id-absent :target target
                     :row-ids (vec row-ids)})))
  (str target "#c-" (hex12 (str/join "\n" (sort row-ids)))))
