(ns futon2.aif.wm.click-readings
  "The file-reading edge. Read the mission file, pattern library and field
   and hand their plain values to the click through its input readers."
  (:require [futon2.aif.wm.host-reads :as host]
            [futon2.aif.wm.mission-inputs :as inputs]
            [futon2.aif.wm.pattern-catalogue :as catalogue])
  (:import [java.io IOException]
           [java.nio.file Files Path]))

(defn read-text
  "WholeClick.ClickInput.text. The source pin comes from publication.
   Hash the bytes read now. A failed read supplies no MissionReading."
  [id pin receipt]
  (try
    (let [bytes (Files/readAllBytes (Path/of (:path pin) (make-array String 0)))]
      {:source pin :content-sha256 (host/sha256 bytes) :receipt receipt})
    (catch IOException _
      {:refusal [:mission-reading-unavailable id]})))

(defn- read-view
  "WholeClick.ClickInput.view. Use the actual bytes and the run's library.
   The caller checks the digest against the selected reading."
  [id pin library]
  (try
    (let [bytes (Files/readAllBytes (Path/of (:path pin) (make-array String 0)))]
      {:text (String. bytes java.nio.charset.StandardCharsets/UTF_8)
       :text-hash (host/sha256 bytes) :library @library})
    (catch IOException _
      {:refusal [:mission-reading-unavailable id]})))

(defn click-input
  "Build WholeClick.ClickInput from a mission-inputs/read-inputs! result.
   Keep the reading lazy and use the publication reference as receipt.
   A failed field read reaches the layer 1 reader ending. Titles pass
   beside Raw for the seats, outside the Lean record."
  [data saved]
  (let [raw (or (:inputs data) data)
        {:keys [sources ref]} (:pub raw)
        pins (into {} (reverse sources))
        library (delay (mapv (fn [pattern]
                               {:key [(:id pattern) (:hash pattern)]
                                :parts (select-keys pattern [:if :however :because :then])
                                :writer nil})
                             (:patterns (catalogue/read-library))))]
    {:raw raw :saved saved :titles (:titles data) :fact identity
     :text (fn [id] (when-let [pin (pins id)] (read-text id pin ref)))
     :view (fn [id] (when-let [pin (pins id)] (read-view id pin library)))}))

(defn read-input!
  "Read the field once. The caller supplies the in-memory store."
  [paths saved]
  (click-input (inputs/read-inputs! paths) saved))
