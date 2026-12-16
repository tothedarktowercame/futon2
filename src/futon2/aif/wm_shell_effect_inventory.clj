(ns futon2.aif.wm-shell-effect-inventory
  "Fail-visible syntactic inventory for effects in the sanctioned shell
  launcher chain.  This complements, and does not widen, the Clojure census."
  (:require [clojure.string :as str])
  (:import [java.security MessageDigest]))

(def command-pattern
  #"(?:^|[;&|()]\s*)(curl|python3|clojure|bb|java|git|jcmd|emacsclient|nice|lake|tee|rm|mkdir|tail|sed)\b")

(defn- sha256-text [text]
  (let [digest (MessageDigest/getInstance "SHA-256")]
    (.update digest (.getBytes ^String text "UTF-8"))
    (apply str (map #(format "%02x" (bit-and 255 %)) (.digest digest)))))

(defn candidates-in-text [path source-sha text]
  (->> (str/split-lines text)
       (map-indexed vector)
       (mapcat
        (fn [[index line]]
          (let [line-number (inc index)
                line-sha (sha256-text line)
                base {:path path :source-sha256 source-sha
                      :line line-number :line-sha256 line-sha :source line}
                commands (for [[_ command] (re-seq command-pattern line)]
                           (assoc base
                                  :effect/id [path line-number :process-launch
                                              command line-sha]
                                  :effect/class :process-launch
                                  :command command))
                network (when (and (str/includes? line "curl")
                                   (re-find #"(?:-X|--request)\s+POST" line))
                          [(assoc base
                                  :effect/id [path line-number :network-write line-sha]
                                  :effect/class :network-write)])
                writes (when (or (re-find #"(?<![0-9])>(?!&)\s*[^&]" line)
                                 (re-find #"\btee\s+[^|]" line)
                                 (re-find #"\brm\s+-[^\s]*f" line))
                         [(assoc base
                                 :effect/id [path line-number :filesystem-write line-sha]
                                 :effect/class :filesystem-write)])]
            (concat commands network writes))))
       vec))

(defn produce [root paths]
  (let [candidates
        (mapcat (fn [path]
                  (let [file (java.io.File. root path)
                        text (slurp file)]
                    (candidates-in-text path (sha256-text text) text)))
                paths)]
    {:schema/id :wm.aligned-build/shell-effect-candidate-inventory-v1
     :entrypoint-chain (vec paths)
     :boundary {:included :named-commands-redirections-and-literal-posts
                :not-included [:shell-expansion :eval-generated-commands
                               :effects-inside-invoked-programs]}
     :candidates (vec candidates)
     :counts {:total (count candidates)
              :by-class (frequencies (map :effect/class candidates))}
     :coverage {:status :incomplete
                :reason :shell-candidates-not-yet-dispositioned}}))

(defn check [inventory]
  (let [rows (:candidates inventory)
        ids (map :effect/id rows)
        clauses {:schema (= :wm.aligned-build/shell-effect-candidate-inventory-v1
                            (:schema/id inventory))
                 :nonempty (boolean (seq rows))
                 :unique-identities (= (count ids) (count (set ids)))
                 :sources-pinned (every? #(re-matches #"[0-9a-f]{64}"
                                                      (:source-sha256 %)) rows)
                 :all-gateways-named (every? (comp some? :gateway/id) rows)
                 :all-dispositions-assigned (every? (comp some? :disposition) rows)
                 :coverage-complete (= :complete (get-in inventory [:coverage :status]))}]
    {:valid? (every? true? (vals clauses)) :clauses clauses
     :counts (:counts inventory)}))
