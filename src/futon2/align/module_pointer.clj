(ns futon2.align.module-pointer
  "Resolve named Lean modules and Hazel rooms without coordinate fallbacks."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]))

(defn- normalized-text [text]
  (str (->> (str/split-lines text)
            (map #(str/replace % #"[ \t]+$" ""))
            (str/join "\n"))
       "\n"))

(defn- sha256 [text]
  (let [bytes (.digest (java.security.MessageDigest/getInstance "SHA-256")
                       (.getBytes text "UTF-8"))]
    (apply str (map #(format "%02x" (bit-and % 0xff)) bytes))))

(defn- resolve-file [file common expected]
  (if-not (.isFile file)
    (assoc common :status :missing)
    (let [text (slurp file)
          found (sha256 (normalized-text text))
          result (assoc common :unit-sha256 found :line 1
                        :end-line (max 1 (count (str/split-lines text))))]
      (if (or (nil? expected) (= expected found))
        (assoc result :status :ok)
        (assoc result :status :changed :expected expected :found found)))))

(defn resolve-module
  "Resolve a Lean module name to its exact `.lean` file under repo-root."
  [{:keys [repo-root module unit-sha256]}]
  (let [relative (str (str/replace module "." "/") ".lean")]
    (resolve-file (io/file repo-root relative)
                  {:module module :file relative} unit-sha256)))

(defn resolve-room
  "Resolve a Hazel room name to its `.hz` file under repo-root. With :adapter
  (a file name beside it), the room's `.hz` must exist and the hashed unit is
  the adapter: a generated `.hz` changes whenever what it observes changes, so
  hashing it would make the room's own row flip each time it was run."
  [{:keys [repo-root room adapter unit-sha256]}]
  (let [relative (str room ".hz")
        room-file (io/file repo-root relative)]
    (cond
      (nil? adapter)
      (resolve-file room-file {:room room :file relative} unit-sha256)
      (not (.isFile room-file))
      {:room room :file relative :adapter adapter :status :missing}
      :else
      (resolve-file (io/file repo-root adapter)
                    {:room room :file relative :unit-file adapter :adapter adapter}
                    unit-sha256))))
