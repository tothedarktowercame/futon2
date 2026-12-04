(ns futon2.aif.concern-reading-test
  "Record-only concern reader handoff, pinning, and replay."
  (:require [cheshire.core :as json]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.concern-graph :as concern-graph]
            [futon2.aif.concern-reading :as concern-reading]))

(def ^:private fixture-dir "test/resources/concern-graph")
(def ^:private mission-id "M-typed-memories")
(def ^:private mission-text (slurp (str fixture-dir "/M-typed-memories.md")))
(def ^:private pack (json/parse-string (slurp (str fixture-dir "/pack-v2.json")) true))
(def ^:private seal
  (json/parse-string
   (slurp (str fixture-dir "/stop-1b-concern-graph-M-typed-memories.json")) true))

(defn- sha256 [^String value]
  (let [digest (java.security.MessageDigest/getInstance "SHA-256")]
    (apply str (map #(format "%02x" %)
                    (.digest digest (.getBytes value "UTF-8"))))))

(defn- graph-fixture []
  (let [reader (json/parse-string (slurp (str fixture-dir "/zai-2.json")) true)
        graph (get-in reader [:graphs (keyword mission-id)])]
    {:mints (:mints graph)
     :statements (filterv #(contains? #{"serves" "also-serves" "lacks"} (:type %))
                          (:statements graph))}))

(defn- temp-dir []
  (str (java.nio.file.Files/createTempDirectory
        "concern-reading-test" (make-array java.nio.file.attribute.FileAttribute 0))))

(defn- opts []
  {:target mission-id
   :mission-text mission-text
   :source {:repo "futon3c"
            :path "holes/missions/M-typed-memories.md"
            :sha256 (sha256 mission-text)}
   :reader-seat "zai-2"
   :manifest-dir (temp-dir)
   :as-of "2026-12-02T00:00:00Z"})

(defn- open-lines [record]
  (into #{} (comp (filter #(= :open (:stated %))) (map :line)) (:wants record)))

(deftest contacted-reader-is-checked-pinned-and-replayable
  (let [calls (atom 0)
        raw (json/generate-string (graph-fixture))
        contact (fn [_request]
                  (swap! calls inc)
                  {:seat "zai-2" :job-id "job-concern-1" :state "done" :text raw})
        result (concern-reading/read-concern! (assoc (opts) :reader-contact contact))
        record (get-in result [:manifest :record])
        calls-after-read @calls]
    (is (= :ok (:status result)))
    (is (= 1 calls-after-read))
    (is (:agrees? (concern-graph/agrees-with-seal? record seal)))
    (is (= record (concern-reading/replay (:path result))))
    (is (= calls-after-read @calls) "replay does not contact the reader")
    (is (= "job-concern-1" (get-in result [:manifest :reader :job-id])))))

(deftest injected-raw-reply-takes-the-same-checked-route
  (let [raw (json/generate-string (graph-fixture))
        result (concern-reading/read-concern!
                (assoc (opts) :reader-raw-reply raw :reader-job-id "injected-job"))
        record (get-in result [:manifest :record])]
    (is (:agrees? (concern-graph/agrees-with-seal? record seal)))
    (is (= raw (get-in result [:manifest :reader :raw-reply])))
    (is (= record (concern-reading/replay (:path result))))))

(deftest no-contact-is-pinned-as-an-absence-with-wants
  (let [result (concern-reading/read-concern! (opts))
        record (get-in result [:manifest :record])]
    (is (= {:status :absent :reason :not-contacted} (:statement record)))
    (is (= #{86 88 89} (open-lines record)))
    (is (false? (:agrees? (concern-graph/agrees-with-seal? record seal))))))

(deftest prose-reply-is-pinned-as-unparseable-not-thrown
  (let [calls (atom 0)
        contact (fn [_request]
                  (swap! calls inc)
                  {:seat "zai-2" :job-id (str "prose-" @calls)
                   :state "done" :text "This mission mainly supports learning from past attempts."})
        result (concern-reading/read-concern! (assoc (opts) :reader-contact contact))]
    (is (= :ok (:status result)))
    (is (= 2 @calls) "one format-correction attempt is retained")
    (is (= {:status :absent :reason :reply-unparseable}
           (get-in result [:manifest :record :statement])))))

(deftest invalid-serves-is-dropped-and-cannot-agree
  (let [bad (update (graph-fixture) :statements
                    (fn [statements]
                      (mapv #(if (= "serves" (:type %))
                               (assoc % :quote "is captured only as raw memory, not memory.")
                               %)
                            statements)))
        result (concern-reading/read-concern!
                (assoc (opts) :reader-raw-reply (json/generate-string bad)))
        record (get-in result [:manifest :record])
        dropped (get-in result [:manifest :reader :dropped])]
    (is (= 1 (count dropped)))
    (is (= :quote-not-at-lines (:why (first dropped))))
    (is (= {:status :absent :reason :no-serves-statement}
           (get-in record [:statement :serves])))
    (is (false? (:agrees? (concern-graph/agrees-with-seal? record seal))))))

(deftest prompt-inputs-contain-full-cards-compact-things-and-source-lines
  (let [prompt (concern-reading/prompt-inputs pack mission-text)]
    (is (str/includes? prompt "Past attempts remain available as reusable strategies rather than being repeatedly lost."))
    (is (str/includes? prompt "\"id\" : \"thing:futon1b\""))
    (is (str/includes? prompt "\"name\" : \"futon1b\""))
    (is (str/includes? prompt "86: - [ ] P1b"))))

(deftest public-concern-prompt-is-byte-identical-to-the-original-prompt
  ;; Captured before concern-prompt was extracted from read-concern!; re-pinned
  ;; when B18, then B19, were added by Joe's 2026-12-04 rulings.
  (is (= "f518a61f5f34f4d1257bfc1b3fbc9ba6a21b9a35a131310e8e25a1b27201a7a0"
         (sha256 (concern-reading/concern-prompt mission-id mission-text)))))
