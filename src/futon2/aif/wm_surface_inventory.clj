(ns futon2.aif.wm-surface-inventory
  "Derive the statically required local namespace surface of a WM entrypoint.

  This is one input to the stronger var/effect census.  It deliberately
  reports dynamic resolution sites instead of guessing their targets."
  (:require [clojure.java.io :as io]
            [clojure.set :as set]
            [clojure.string :as str])
  (:import [java.security MessageDigest]))

(def dynamic-heads
  '#{require requiring-resolve resolve ns-resolve load load-file})

(defn- sha256 [file]
  (with-open [in (io/input-stream file)]
    (let [digest (MessageDigest/getInstance "SHA-256")
          buffer (byte-array 8192)]
      (loop []
        (let [n (.read in buffer)]
          (when (pos? n)
            (.update digest buffer 0 n)
            (recur))))
      (apply str (map #(format "%02x" (bit-and 255 %)) (.digest digest))))))

(defn- lib-names [spec]
  (cond
    (symbol? spec) [spec]
    (sequential? spec)
    (let [[prefix & more] spec]
      (if (and (symbol? prefix) (seq more) (not (keyword? (first more))))
        (mapcat #(map (fn [suffix] (symbol (str prefix "." suffix)))
                      (lib-names %))
                more)
        (when (symbol? prefix) [prefix])))
    :else []))

(defn find-dynamic-sites [forms]
  (->> forms
       (mapcat #(tree-seq coll? seq %))
       (filter seq?)
       (filter #(contains? dynamic-heads (first %)))
       (mapv (fn [form] {:head (first form) :form (pr-str form)}))))

(defn- source-dynamic-sites [text]
  ;; Reading an entire source file without evaluating its ns form cannot
  ;; resolve aliases in auto-resolved keywords.  Keep the ns/dependency graph
  ;; reader-derived, and report these textual call candidates for review.
  (->> (str/split-lines text)
       (map-indexed vector)
       (mapcat (fn [[index line]]
                 (for [[_ head] (re-seq #"\((require|requiring-resolve|resolve|ns-resolve|load|load-file)(?:\s|\))"
                                        line)]
                   {:head (symbol head) :line (inc index) :source line})))
       vec))

(defn source-info [root file]
  (with-open [reader (java.io.PushbackReader. (io/reader file))]
    (binding [*read-eval* false]
      (let [ns-form (loop []
                      (let [form (read {:eof ::eof
                                        :read-cond :allow
                                        :features #{:clj}}
                                       reader)]
                        (cond
                          (= ::eof form) nil
                          (and (seq? form) (= 'ns (first form))) form
                          :else (recur))))
            dependencies
            (set (mapcat (fn [clause] (mapcat lib-names (rest clause)))
                         (filter #(and (seq? %)
                                       (#{:require :use} (first %)))
                                 (drop 2 ns-form))))]
        (when ns-form
          {:namespace (second ns-form)
           :path (.toString (.relativize (.toPath (io/file root))
                                         (.toPath file)))
           :sha256 (sha256 file)
           :dependencies dependencies
           ;; The ns declaration is static and is not a dynamic call site.
           :dynamic-sites (source-dynamic-sites (slurp file))})))))

(defn transitive-closure [graph entry]
  (loop [pending [entry] seen #{}]
    (if-let [current (peek pending)]
      (if (contains? seen current)
        (recur (pop pending) seen)
        (recur (into (pop pending) (get graph current #{}))
               (conj seen current)))
      seen)))

(defn produce
  ([root entry] (produce root entry {}))
  ([root entry classifications]
   (let [source-root (io/file root "src")
         rows (->> (file-seq source-root)
                   (filter #(.isFile %))
                   (filter #(.endsWith (.getName %) ".clj"))
                   (keep #(source-info root %)))
         by-ns (into {} (map (juxt :namespace identity)) rows)
         graph (into {} (map (juxt :namespace :dependencies)) rows)
         reachable (transitive-closure graph entry)
         local (set/intersection reachable (set (keys by-ns)))
         external (set/difference reachable local)
         surfaces (mapv (fn [namespace]
                          (let [row (get by-ns namespace)]
                            (merge (select-keys row [:path :sha256 :dynamic-sites])
                                   {:surface/id namespace
                                    :kind :namespace
                                    :reachability (if (= namespace entry)
                                                    :direct :transitive)
                                    :disposition (get classifications namespace)})))
                        (sort local))
         dynamic (mapcat (fn [{:keys [surface/id path dynamic-sites]}]
                           (map #(assoc % :namespace id :path path) dynamic-sites))
                         surfaces)]
     {:schema/id :wm.aligned-build/static-namespace-inventory-v1
      :entrypoint entry
      :surfaces surfaces
      :external-dependencies (vec (sort external))
      :dynamic-resolution-sites (vec dynamic)
      :coverage {:status (if (and (every? :disposition surfaces)
                                  (empty? dynamic))
                           :complete :incomplete)
                 :unknown-reachability (boolean (seq dynamic))
                 :boundary :static-namespace-closure-only
                 :not-covered [:var-reachability :effect-reachability]}})))
