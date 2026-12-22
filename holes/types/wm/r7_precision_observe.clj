(ns r7-precision-observe
  "Measure R7 precision carry and refusal from the real WM trace and producer."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [futon2.aif.precision :as precision])
  (:import [java.security MessageDigest]))

(def trace-path "/home/joe/code/futon2/data/wm-trace/wm-trace-2026-11-07.edn")
(def channel :annotation-health)

(defn- sha256-file [path]
  (let [digest (MessageDigest/getInstance "SHA-256")]
    (with-open [in (io/input-stream path)]
      (let [buf (byte-array 8192)]
        (loop []
          (let [n (.read in buf)]
            (when (pos? n) (.update digest buf 0 n) (recur))))))
    (apply str (map #(format "%02x" (bit-and % 0xff)) (.digest digest)))))

(let [records (with-open [r (io/reader trace-path)]
                (mapv edn/read-string (line-seq r)))
      earlier (first records)
      later (last records)
      earlier-state (get-in earlier [:precision-state channel])
      later-state (get-in later [:precision-state channel])
      r7-route (some #(when (= :R7 (:node %)) %) (:wm/route later))
      malformed {:producer-contract :prediction-error/v1 :error 0.25}
      refused (precision/update-precision-state {} {channel malformed})
      refusal (get-in refused [channel :input-status :observed])
      certificate {:certificate/type :hazel/r7-precision
                   :trace-path trace-path
                   :trace-sha256 (sha256-file trace-path)
                   :record-count (count records)
                   :channel channel
                   :earlier-timestamp (:timestamp earlier)
                   :later-timestamp (:timestamp later)
                   :earlier-history-length (count (:error-history earlier-state))
                   :later-history-length (count (:error-history later-state))
                   :window-limit precision/default-window-size
                   :earlier-precision (:precision earlier-state)
                   :later-precision (:precision later-state)
                   :route r7-route
                   :malformed-control refusal}]
  (when-not (and (seq records) earlier-state later-state r7-route)
    (throw (ex-info "R7 witness incomplete" certificate)))
  (binding [*out* *err*] (println (pr-str certificate)))
  (println (str "let record_count = " (count records) " in"))
  (println (str "let earlier_history_length = " (count (:error-history earlier-state)) " in"))
  (println (str "let later_history_length = " (count (:error-history later-state)) " in"))
  (println (str "let window_limit = " precision/default-window-size " in"))
  (println (str "let earlier_precision = " (:precision earlier-state) " in"))
  (println (str "let later_precision = " (:precision later-state) " in"))
  (println (str "let route_producer = \"" (:via r7-route) "\" in"))
  (println (str "let malformed_status = \"" (name (:status refusal)) "\" in"))
  (println (str "let malformed_reason = \"" (name (:reason refusal)) "\" in"))
  (println "let histories_bounded = earlier_history_length == window_limit && later_history_length == window_limit in")
  (println "let precision_changed = if earlier_precision == later_precision then false else true in")
  (println "let route_is_r7 = route_producer == \"futon2.aif.precision/update-precision-state\" in")
  (println "let malformed_refused = malformed_status == \"absent\" && malformed_reason == \"malformed\" in")
  (println "(record_count, histories_bounded, precision_changed, route_is_r7, malformed_refused)"))
