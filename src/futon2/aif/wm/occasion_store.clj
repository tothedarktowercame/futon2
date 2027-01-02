(ns futon2.aif.wm.occasion-store
  "The keeper's per-mission occasion file, apart from choice and learning.
   :through records the last processed boundary, including boundaries that
   added no event. :trail is the number of trail entries seen there."
  (:require [clojure.java.io :as io]
            [futon2.aif.wm.occasion-record :as record]
            [futon2.aif.wm.saved-store :as store])
  (:import [java.io IOException]
           [java.nio.channels FileChannel]
           [java.nio.charset StandardCharsets]
           [java.nio.file Files StandardOpenOption]
           [java.nio.file.attribute FileAttribute]))

(defn- natural? [n]
  (and (integer? n) (<= 0 n)))

(defn- index-or-nil? [n]
  (or (nil? n) (natural? n)))

(defn- through? [p]
  (and (map? p)
       (= #{:click :move} (set (keys p)))
       (string? (get p :click))
       (not (empty? (get p :click)))
       (index-or-nil? (get p :move))))

(defn- position? [p]
  (and (map? p)
       (= #{:click :move :trail} (set (keys p)))
       (string? (get p :click))
       (index-or-nil? (get p :move))
       (natural? (get p :trail))))

(defn- reading? [r]
  (and (map? r)
       (= #{:date :place} (set (keys r)))
       (natural? (get r :date))
       (position? (get r :place))))

(defn- tagged-text? [v tag]
  (and (vector? v) (= 2 (count v)) (= tag (get v 0)) (string? (get v 1))))

(defn- statement-version? [v]
  (and (vector? v) (= 3 (count v)) (= :statement (get v 0))
       (string? (get v 1)) (string? (get v 2))))

(defn- result? [result need]
  (let [kind (get need :kind)
        version (get need :version)
        key (when (vector? result) (get result 1))]
    (case kind
      :fit (and (tagged-text? version :text)
                (vector? result) (= 2 (count result)) (= :fit (get result 0))
                (vector? key) (= 2 (count key))
                (string? (get key 0)) (string? (get key 1)))
      :typing (and (tagged-text? version :text) (tagged-text? result :typing))
      :work (and (statement-version? version) (= :pass result))
      false)))

(defn- checked? [id checked]
  (and (map? checked)
       (= #{:need :at-result :result} (set (keys checked)))
       (let [need (get checked :need)]
         (and (map? need)
              (= #{:mission :scope :kind :version} (set (keys need)))
              (= id (get need :mission))
              (tagged-text? (get need :scope) :row)
              (reading? (get checked :at-result))
              (result? (get checked :result) need)))))

(defn- pending? [id pending]
  (and (vector? pending)
       (every? (fn [item] (checked? id item)) pending)))

(defn file-error
  "Check the envelope and the pending reads this recorder can put in it.
   The event reader decides whether the log is well formed."
  [id value]
  {:pre [(string? id)]}
  (cond
    (not (map? value)) {:reason :occasion-form}
    (not= #{:form :mission-id :log :pending :trail :through} (set (keys value)))
    {:reason :occasion-form}
    (not (and (integer? (get value :form)) (= 1 (get value :form)))) {:reason :occasion-form}
    (not= id (get value :mission-id)) {:reason :mission-id}
    (not (pending? id (get value :pending))) {:reason :occasion-pending}
    (not (natural? (get value :trail))) {:reason :occasion-trail}
    (not (through? (get value :through))) {:reason :occasion-through}
    :else (let [decoded (record/read-log (get value :log))]
            (when (= :refused (get decoded :status)) decoded))))

(defn- filename [id]
  ;; Match the mission save's filename and reject a name that could escape
  ;; this directory. The mission store's filename check is private.
  (when (and (string? id) (not (empty? id))
             (not (.startsWith ^String id "."))
             (neg? (.indexOf ^String id "/"))
             (neg? (.indexOf ^String id "\\"))
             (neg? (.indexOf ^String id (int 0)))
             (.canEncode (.newEncoder StandardCharsets/UTF_8) ^String id))
    (let [name (str id ".edn")]
      (when (<= (alength (.getBytes ^String name StandardCharsets/UTF_8)) 255) name))))

(defn read-occasion
  "Read one mission's occasion file. Missing is distinct from a refusal."
  [root id]
  {:pre []}
  (if-let [name (filename id)]
    (store/read-checked (io/file (str root) "occasions" name) (partial file-error id))
    {:status :refused :refusal :mission-id}))

(defn- force-occasions! [dir]
  ;; The shared writer syncs the machine root. The rename also changes
  ;; its nested directory, which needs its own sync.
  (with-open [channel (FileChannel/open dir (into-array StandardOpenOption [StandardOpenOption/READ]))]
    (.force channel true)))

(defn write-occasion!
  "Compare with the previous value under the saved-store lock. A refusal
   of the directory sync can follow an already published replacement."
  [root id previous value]
  {:pre []}
  (if-let [name (filename id)]
    (if-let [invalid (file-error id value)]
      {:status :refused :refusal (get invalid :reason)}
      (let [dir (.toPath (io/file (str root) "occasions"))]
        (try
          (Files/createDirectories dir (make-array FileAttribute 0))
          (let [result (store/write-checked! root (str "occasions/" name)
                                             previous value (partial file-error id))]
            (if (:refusal result)
              result
              (try
                (force-occasions! dir)
                result
                (catch IOException _ {:status :refused :refusal :force-occasion-directory}))))
          (catch IOException _ {:status :refused :refusal :occasion-directory}))))
    {:status :refused :refusal :mission-id}))
