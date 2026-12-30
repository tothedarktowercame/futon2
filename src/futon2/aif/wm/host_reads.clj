(ns futon2.aif.wm.host-reads
  "Source hashes, the observed repository head and Arxana edge identities."
  (:require [clojure.java.shell :as shell]
            [clojure.string :as str])
  (:import [java.security MessageDigest]
           [java.nio.charset StandardCharsets]))

(defn sha256 [bytes]
  (when bytes
    (apply str (map #(format "%02x" (bit-and 255 %))
                    (.digest (MessageDigest/getInstance "SHA-256") bytes)))))

(defn- git [repo & args] (apply shell/sh "git" "-C" repo args))

(defn observe-repo-head [opts repo]
  (if-let [f (:repo-head-observation-fn opts)]
    (f repo)
    (let [head (when repo (git repo "rev-parse" "HEAD"))]
      {:repo repo
       :head (when (and head (zero? (:exit head))) (str/trim (:out head)))
       :observed-at-ms (System/currentTimeMillis)})))

(defn- canonical-key-order
  "Total deterministic order over map keys: namespace, then name/print bytes."
  [k]
  (str (namespace k) "" (name k)))

(defn canonicalize
  "Return the canonical EDN string for x. Throws ex-info on sets, which are
  not permitted in canonical payloads (their order is not semantic here)."
  [x]
  (let [sb (StringBuilder.)]
    (letfn [(emit [v]
              (cond
                (map? v)
                (do (.append sb "{")
                    (doseq [[k val] (sort-by (comp canonical-key-order key) v)]
                      (emit k) (.append sb " ") (emit val) (.append sb " "))
                    (when (pos? (count v))
                      (.setLength sb (dec (.length sb))))
                    (.append sb "}"))

                (set? v)
                (throw (ex-info "sets are not permitted in canonical arxana payloads"
                                {:value v}))

                (sequential? v)
                (do (.append sb "[")
                    (doseq [item v]
                      (emit item) (.append sb " "))
                    (when (pos? (count v))
                      (.setLength sb (dec (.length sb))))
                    (.append sb "]"))

                (keyword? v) (.append sb (pr-str (symbol v)))
                (symbol? v)  (.append sb (pr-str v))
                (string? v)  (.append sb (pr-str v))
                (nil? v)     (.append sb "nil")
                (or (true? v) (false? v)) (.append sb (str v))
                (number? v)  (.append sb (pr-str v))
                :else (throw (ex-info "value not canonicalizable"
                                      {:value v :class (class v)}))))]
      (emit x)
      (str sb))))

(defn canonical-digest
  "SHA-256 hex of the canonical bytes of x."
  ^String [x]
  (sha256 (.getBytes ^String (canonicalize x) StandardCharsets/UTF_8)))

;; The three revision-1 declarations used by the edge identity check.
(def ^:private declarations
  {[:cascade/builds 1]
   {:record/kind :clusion
    :roles [{:role :item :endpoint/kinds #{:clusion}
             :endpoint/type-revisions #{[:workplan/item 1]}}
            {:role :capability :endpoint/kinds #{:clusion}
             :endpoint/type-revisions #{[:cascade/capability 1]}}]
    :identity/content-fields []
    :composition/typed-ports? true}
   [:cascade/enlarges 1]
   {:record/kind :clusion
    :roles [{:role :from :endpoint/kinds #{:clusion}
             :endpoint/type-revisions #{[:cascade/capability 1]}}
            {:role :to :endpoint/kinds #{:clusion}
             :endpoint/type-revisions #{[:cascade/capability 1]}}]
    :identity/content-fields [:sign]
    :content/enums {:sign #{:plus :minus}}
    :composition/typed-ports? true}
   [:cascade/of 1]
   {:record/kind :clusion
    :roles [{:role :capability :endpoint/kinds #{:clusion}
             :endpoint/type-revisions #{[:cascade/capability 1]}}
            {:role :of :endpoint/kinds #{:clusion}
             :endpoint/type-revisions #{[:lexicon/entity 1] [:cascade/population 1]}}]
    :identity/content-fields []
    :composition/typed-ports? true}})

(defn- ordered-content [fields content]
  (reduce (fn [m field]
            (if (contains? content field)
              (assoc m field (get content field))
              (throw (ex-info "declared identity content field missing"
                              {:field field :content content}))))
          (array-map)
          fields))

(defn- clusion-key [{:keys [type-revision endpoints asserted-content]}]
  (let [declaration (or (get declarations type-revision)
                        (throw (ex-info "unknown type revision" {:type-revision type-revision})))
        roles (:roles declaration)
        expected-roles (mapv :role roles)
        actual-roles (mapv :role endpoints)]
    (when-not (= expected-roles actual-roles)
      (throw (ex-info "endpoint roles/order do not match declaration"
                      {:expected expected-roles :actual actual-roles})))
    (doseq [[role endpoint] (map vector roles endpoints)]
      (when-not ((:endpoint/kinds role) (:kind endpoint))
        (throw (ex-info "endpoint kind not allowed for role"
                        {:role (:role endpoint) :kind (:kind endpoint)}))))
    {:type-revision type-revision
     :endpoints endpoints
     :asserted-content (ordered-content (:identity/content-fields declaration)
                                        asserted-content)}))

(defn clusion-id [clusion]
  (str "arxana:clusion:sha256:" (canonical-digest (clusion-key clusion))))
