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
    (let [found (sha256 (normalized-text (slurp file)))
          result (assoc common :unit-sha256 found)]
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
  "Resolve a Hazel room name to its exact `.hz` file under repo-root."
  [{:keys [repo-root room unit-sha256]}]
  (let [relative (str room ".hz")]
    (resolve-file (io/file repo-root relative)
                  {:room room :file relative} unit-sha256)))
