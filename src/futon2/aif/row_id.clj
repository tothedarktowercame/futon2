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

(defn row-id
  "\"<mission>#<12 hex>\": the mission id and the first 12 hex digits of the
  SHA-256 of the mission id, a newline and the row's normal text."
  [mission row-text]
  (let [bytes (.digest (MessageDigest/getInstance "SHA-256")
                       (.getBytes (str mission "\n" (normal-text row-text)) "UTF-8"))]
    (str mission "#" (subs (apply str (map #(format "%02x" %) bytes)) 0 12))))
