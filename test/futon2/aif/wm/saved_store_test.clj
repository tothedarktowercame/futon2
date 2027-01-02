(ns futon2.aif.wm.saved-store-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.click-ending :as ending]
            [futon2.aif.wm.click-briefing :as brief]
            [futon2.aif.wm.selection-feasibility :as feasibility]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-cost :as cost]
            [futon2.aif.wm.lifecycle-naming :as naming]
            [futon2.aif.wm.lifecycle-naming-test :as name-fixture]
            [futon2.aif.wm.saved-name :as saved-name]
            [futon2.aif.wm.lifecycle-click-test :as local]
            [futon2.aif.wm.lifecycle-part-refuted-test :as impossible]
            [futon2.aif.wm.lifecycle-retype :as retype]
            [futon2.aif.wm.lifecycle-retype-test :as replacement]
            [futon2.aif.wm.lifecycle-split :as split]
            [futon2.aif.wm.lifecycle-split-move :as split-move]
            [futon2.aif.wm.lifecycle-split-move-test :as moves]
            [futon2.aif.wm.lifecycle-split-test :as fixture]
            [futon2.aif.wm.saved-store :as store]
            [futon2.aif.wm.seat-requests :as seats]
            [futon2.aif.wm.whole-click :as whole]
            [futon2.aif.wm.whole-click-test :as example])
  (:import [java.io IOException]
           [java.lang ProcessBuilder$Redirect]
           [java.nio.file Files Path]
           [java.nio.file.attribute FileAttribute FileTime]
           [java.util.concurrent TimeUnit]))

(defn- with-directory [test-fn]
  (let [dir (Files/createTempDirectory "saved-store-" (make-array FileAttribute 0))]
    (try
      (test-fn dir)
      (finally
        (doseq [file (reverse (file-seq (.toFile dir)))]
          (Files/delete (.toPath file)))))))

(defn- write-text [^Path dir filename text]
  (spit (.toFile (.resolve dir filename)) text :encoding "UTF-8"))

(defn- work
  ([saved] (work saved []))
  ([saved patterns]
   (let [id (get-in saved [:mission :entry :id])]
     {:record {:kind :work :id id :after saved :patterns patterns} :store {id saved}})))

(defn- encode [id saved]
  (store/encode id saved []))

(defn- bytes-of [^Path path]
  (vec (Files/readAllBytes path)))

(defn- names-in [^Path dir]
  (set (map str (.list (.toFile dir)))))

(deftest three-clicks-resume-from-disk
  (with-directory
    (fn [dir]
      (let [peer (assoc-in example/fresh [:mission :entry :id] "b")
            path (.resolve dir "b.edn")]
        (write-text dir "b.edn" (str (encode "b" peer) "\n"))
        (let [original (bytes-of path)
              first-read (:saved (store/read-store dir))]
          (is (= example/fresh (:saved (lifecycle/resume example/x "a" (get first-read "a")))))
          (loop [memory {:saved {"b" peer} :patterns {"b" []}} verdicts [example/fit-reply example/v1 example/v2]]
            (when-let [verdict (first verdicts)]
              (let [disk (select-keys (store/read-store dir) [:saved :patterns])
                    expected (whole/click (merge example/input memory) (constantly verdict) 1)
                    actual (whole/click (merge example/input disk) (constantly verdict) 1)
                    trace (get-in actual [:record :trace])]
                (is (= memory disk))
                (is (= (:record expected) (:record actual)))
                (is (= (:store expected) (:store actual)))
                (is (= {:status :written :file "a.edn"} (store/write! dir disk (work (get-in actual [:store "a"]) (:patterns trace)))))
                (is (= original (bytes-of path)))
                (let [read-back (select-keys (store/read-store dir) [:saved :patterns])
                      next-memory {:saved (:store expected)
                                   :patterns (assoc (:patterns memory) "a" (get-in expected [:record :trace :patterns]))}]
                  (is (= next-memory read-back))
                  (is (vector? (get-in read-back [:saved "a" :trail])))
                  (is (= (lifecycle/typing-belief (get-in memory [:saved "a"] example/fresh) "initial")
                         (lifecycle/typing-belief (get-in disk [:saved "a"] example/fresh) "initial")))
                  (recur next-memory (next verdicts)))))))))))

(def ^:private id "M-象-cascade")

(def ^:private two-rows
  (let [row (first (get-in example/filled [:mission :rows]))
        pattern {:id "pattern" :hash "hash" :then #{"claim"} :span [0 3]}]
    (-> example/filled
        (assoc-in [:mission :entry :id] id)
        (assoc-in [:mission :rows] [(assoc row :needs nil)
                                    (assoc-in row [:hole :id] "other")])
        (assoc-in [:mission :want-of] {"initial" #{"claim"} "other" #{"a" "b"}})
        (assoc-in [:trail 1 1 :observation :pattern] ["pattern" "hash"])
        (update :trail conj
                [:rejected [:unknown-action "other"] [:typing {:text "象" :pattern pattern}]]
                [:unknown-entry {:extra '(a b) :index {[1 2] #{3/7}}}]))))

(deftest whole-value-and-collection-kinds
  (with-directory
    (fn [dir]
      (let [filename (str id ".edn")
            text (encode id two-rows)]
        (is (string? text))
        (is (= {:saved two-rows :patterns []} (store/decode filename text)))
        (write-text dir filename text)
        (let [saved (get-in (store/read-store dir) [:saved id])
              rows (get-in saved [:mission :rows])
              trail (:trail saved)]
          (is (= two-rows saved))
          (is (vector? rows))
          (is (nil? (:needs (first rows))))
          (is (vector? (:needs (second rows))))
          (is (every? set? (vals (get-in saved [:mission :want-of]))))
          (is (vector? trail))
          (is (every? vector? trail))
          (is (vector? (get-in trail [1 1 :observation :pattern])))
          (is (ratio? (get-in trail [2 3])))
          (is (= :unknown-action (get-in trail [3 1 0])))
          (is (= :unknown-entry (first (last trail))))
          (is (list? (get-in trail [4 1 :extra])))
          (is (vector? (first (keys (get-in trail [4 1 :index])))))
          (is (ratio? (first (get-in trail [4 1 :index [1 2]]))))
          (is (= (last trail) (first (rseq trail)))))))))

(deftest repeated-row-ids-are-refused
  (let [saved (assoc-in two-rows [:mission :rows 1 :hole :id] "initial")
        text (str/replace (encode id two-rows) ":id \"other\"" ":id \"initial\"")]
    (is (= {:mission-id id :refusal :row-ids} (encode id saved)))
    (is (= {:file (str id ".edn") :refusal :row-ids} (store/decode (str id ".edn") text)))))

(deftest printer-settings-do-not-change-text
  (let [saved (assoc two-rows :extra (with-meta {:future/title "text"} {:note "hidden"}))
        ordinary (encode id saved)]
    (is (string? ordinary))
    (is (= ordinary
           (binding [*print-length* 1 *print-level* 1 *print-meta* true
                     *print-namespace-maps* true *print-dup* true *print-readably* false]
             (encode id saved))))))

(deftest encode-refuses-lossy-values
  (doseq [value [identity (seq [1 2]) (float 1.5) (str (char 0xd800))]]
    (is (= {:mission-id id :refusal :round-trip}
           (encode id (update two-rows :trail conj [:extra value])))))
  (is (= :entry-id (:refusal (encode "wrong" two-rows))))
  (is (= :trail (:refusal (encode id (update two-rows :trail seq))))))

(deftest filename-boundaries
  (doseq [bad [nil 1 "" ".hidden" "a/b" "a\\b" (str "a" (char 0))
               (str (apply str (repeat 83 "象")) "abc")]]
    (is (= {:mission-id bad :refusal :mission-id}
           (encode bad (assoc-in two-rows [:mission :entry :id] bad)))))
  (let [limit (str (apply str (repeat 83 "象")) "ab")]
    (is (string? (encode limit (assoc-in two-rows [:mission :entry :id] limit))))))

(deftest absent-directory-and-ignored-names
  (with-directory
    (fn [dir]
      (let [absent (.resolve dir "absent")]
        (is (= {:saved {} :patterns {} :ignored []} (store/read-store absent)))
        (is (not (.exists (.toFile absent)))))
      (doseq [name [".hidden.edn" ".temp" "notes.txt" "other" "old.EDN"]]
        (write-text dir name "broken"))
      (is (= {:saved {} :patterns {} :ignored ["notes.txt" "old.EDN" "other"]} (store/read-store dir))))))

(deftest unreadable-entry-is-a-failure
  (with-directory
    (fn [dir]
      (Files/createDirectory (.resolve dir "a.edn") (make-array FileAttribute 0))
      (is (= [{:file "a.edn" :refusal :read}] (:failures (store/read-store dir)))))))

(defn- envelope [saved]
  (pr-str {:form :wm/saved-mission-provisional-2 :mission-id "a" :saved saved :patterns []}))

(deftest damaged-file-is-named-and-untouched
  (with-directory
    (fn [dir]
      (let [path (.resolve dir "a.edn")
            good (envelope example/fresh)]
        (doseq [[check data] [[:utf-8 (byte-array [(unchecked-byte 0xc3) 40])]
                              [:one-form ""]
                              [:one-form (str good " nil")]
                              [:edn "{:broken"]
                              [:edn "#unknown 1"]
                              [:envelope "[]"]
                              [:form (str/replace good "provisional-2" "provisional-1")]
                              [:mission-id (str/replace good ":mission-id \"a\"" ":mission-id \"a/b\"")]
                              [:filename (str/replace good ":mission-id \"a\"" ":mission-id \"b\"")]
                              [:entry-id (envelope (assoc-in example/fresh [:mission :entry :id] "b"))]
                              [:mission (envelope (assoc example/fresh :mission nil))]
                              [:rows (envelope (assoc-in example/fresh [:mission :rows] '()))]
                              [:trail (envelope (assoc example/fresh :trail '()))]]]
          (testing (name check)
            (if (string? data)
              (write-text dir "a.edn" data)
              (Files/write path data (make-array java.nio.file.OpenOption 0)))
            (let [before (vec (Files/readAllBytes path))
                  result (store/read-store dir)]
              (is (= [{:file "a.edn" :refusal check}] (:failures result)))
              (is (not (contains? result :saved)))
              (is (= before (vec (Files/readAllBytes path)))))))))))

(deftest all-failures-without-a-partial-store
  (with-directory
    (fn [dir]
      (write-text dir "a.edn" (encode "a" example/fresh))
      (write-text dir "b.edn" "[]")
      (write-text dir "c.edn" "nil nil")
      (write-text dir "notes" "ignored")
      (is (= {:refusal :saved-store :ignored ["notes"]
              :failures [{:file "b.edn" :refusal :envelope}
                         {:file "c.edn" :refusal :one-form}]}
             (store/read-store dir))))))

(deftest non-work-creates-nothing
  (with-directory
    (fn [root]
      (let [dir (.resolve root "absent")]
        (doseq [kind [:no-mission :error :outside-lean]]
          (let [result (assoc-in (work example/typed) [:record :kind] kind)]
            (is (= {:status :nothing-to-save} (store/write! dir {} result)))
            (is (not (.exists (.toFile dir))))))))))

(deftest unchanged-preserves-bytes-and-time
  (with-directory
    (fn [dir]
      (let [path (.resolve dir "a.edn")
            options (make-array java.nio.file.LinkOption 0)]
        (write-text dir "a.edn" (str (encode "a" example/typed) "\n"))
        (Files/setLastModifiedTime path (FileTime/fromMillis 1000000))
        (let [before (bytes-of path)
              time (Files/getLastModifiedTime path options)
              previous (store/read-store dir)]
          (is (= {:status :unchanged :file "a.edn"} (store/write! dir previous (work example/typed))))
          (is (= before (bytes-of path)))
          (is (= time (Files/getLastModifiedTime path options))))))))

(defn- refused
  ([check saved] {:status :refused :file "a.edn" :refusal check :unsaved saved :patterns []})
  ([check saved index] (assoc (refused check saved) :entry index)))

(deftest compare-only-the-chosen-entry
  (with-directory
    (fn [dir]
      (let [peer (assoc-in example/typed [:mission :entry :id] "b")
            previous (store/read-store dir)]
        (is (= :written (:status (store/write! dir previous (work peer)))))
        (is (= :written (:status (store/write! dir previous (work example/typed)))))
        (is (= {"a" example/typed "b" peer} (:saved (store/read-store dir))))))))

(deftest stale-damaged-and-disappeared
  (with-directory
    (fn [dir]
      (let [path (.resolve dir "a.edn")
            next-step (work example/filled)]
        (store/write! dir {} (work example/typed))
        (let [previous (store/read-store dir)]
          (is (= (refused :stale example/filled) (store/write! dir {} next-step)))
          (is (= (refused :stale example/typed) (store/write! dir {} (work example/typed))))
          (is (= previous (store/read-store dir)))
          (write-text dir "a.edn" (encode "a" example/fresh))
          (is (= (refused :stale example/filled) (store/write! dir previous next-step)))
          (is (= example/fresh (get-in (store/read-store dir) [:saved "a"])))
          (write-text dir "a.edn" "{:broken")
          (let [before (bytes-of path)]
            (is (= (refused :edn example/filled) (store/write! dir previous next-step)))
            (is (= before (bytes-of path))))
          (Files/delete path)
          (is (= (refused :stale example/filled) (store/write! dir previous next-step)))
          (is (= {} (:saved (store/read-store dir)))))))))

(deftest unencodable-state-stays-in-hand
  (with-directory
    (fn [root]
      (let [dir (.resolve root "absent")
            saved (update example/typed :trail conj identity)]
        (is (= (refused :round-trip saved) (store/write! dir {} (work saved))))
        (is (not (.exists (.toFile dir))))))))

(deftest strict-comparison-at-both-steps
  (with-directory
    (fn [dir]
      (let [v (assoc example/typed :extra [1 2])
            l (assoc example/typed :extra '(1 2))]
        (is (= v l))
        (is (= :written (:status (store/write! dir {} (work v)))))
        (is (= (refused :stale l) (store/write! dir {:saved {"a" l} :patterns {"a" []}} (work l))))
        (is (= :written (:status (store/write! dir {:saved {"a" v} :patterns {"a" []}} (work l)))))
        (is (list? (get-in (store/read-store dir) [:saved "a" :extra])))))))

(deftest filesystem-errors-return-the-state
  (with-directory
    (fn [dir]
      (write-text dir "file" "not a directory")
      (is (= (refused :directory example/typed)
             (store/write! (.resolve dir "file") {} (work example/typed))))
      (Files/createDirectory (.resolve dir ".saved-store.lock") (make-array FileAttribute 0))
      (is (= (refused :lock example/typed) (store/write! dir {} (work example/typed))))
      (is (= #{"file" ".saved-store.lock"} (names-in dir))))))

(deftest temporary-failure-preserves-old-state
  (with-directory
    (fn [dir]
      (store/write! dir {} (work example/typed))
      (write-text dir ".other.tmp" "other writer")
      (let [previous (store/read-store dir)
            names (names-in dir)
            original @#'store/write-temp!
            fail (fn [temp text]
                   (original temp text)
                   (throw (IOException. "after force")))]
        (with-redefs-fn {#'store/write-temp! fail}
          #(is (= (refused :write example/filled)
                  (store/write! dir previous (work example/filled)))))
        (is (= previous (store/read-store dir)))
        (is (= names (names-in dir)))
        (is (= "other writer" (slurp (.toFile (.resolve dir ".other.tmp")))))))))

(deftest corrupt-temporary-file-is-never-published
  (with-directory
    (fn [dir]
      (store/write! dir {} (work example/typed))
      (let [previous (store/read-store dir)
            saved (assoc example/filled :future [1 2])
            altered (assoc saved :future '(1 2))
            original @#'store/write-temp!
            corrupt (fn [^Path temp text]
                      (original temp text)
                      (spit (.toFile temp) (encode "a" altered) :encoding "UTF-8"))]
        (is (= saved altered))
        (with-redefs-fn {#'store/write-temp! corrupt}
          #(is (= (refused :read-back saved) (store/write! dir previous (work saved)))))
        (is (= previous (store/read-store dir)))
        (is (= #{"a.edn" ".saved-store.lock"} (names-in dir)))))))

(deftest directory-force-failure-is-after-move
  (with-directory
    (fn [dir]
      (let [fail (fn [_] (throw (IOException. "directory force")))]
        (with-redefs-fn {#'store/force-directory! fail}
          #(is (= (refused :force-directory example/typed)
                  (store/write! dir {} (work example/typed)))))
        (is (= {"a" example/typed} (:saved (store/read-store dir))))))))

(defn- check-race [dir states outcomes]
  (is (= {:written 1 :refused 1} (frequencies (map :status outcomes))))
  (doseq [[saved result] (map vector states outcomes)]
    (case (:status result)
      :written (is (= {"a" saved} (:saved (store/read-store dir))))
      :refused (is (= (refused :stale saved) result))
      (is false (pr-str result)))))

(deftest two-threads-one-winner
  (with-directory
    (fn [dir]
      (let [states [example/typed example/filled]
            previous (store/read-store dir)
            inside (promise)
            release (promise)
            started (promise)
            original @#'store/write-temp!
            pause (fn [temp text]
                    (deliver inside true)
                    (deref release 10000 false)
                    (original temp text))]
        (with-redefs-fn {#'store/write-temp! pause}
          (fn []
            (let [first-writer (future (store/write! dir previous (work (first states))))]
              (try
                (is (true? (deref inside 10000 false)))
                (let [second-writer (future (deliver started true)
                                            (store/write! dir previous (work (second states))))]
                  (is (true? (deref started 10000 false)))
                  (is (= :waiting (deref second-writer 250 :waiting)))
                  (deliver release true)
                  (check-race dir states [(deref first-writer 10000 nil)
                                          (deref second-writer 10000 nil)]))
                (finally (deliver release true))))))))))

(def ^:private child-code
  "(require '[clojure.edn :as edn] '[futon2.aif.wm.saved-store :as store])
   (let [[dir previous result] (edn/read-string (read-line))]
     (println :ready)
     (read-line)
     (prn (store/write! dir previous result)))")

(defn- start-child [code]
  (let [java (str (io/file (System/getProperty "java.home") "bin" "java"))
        command [java "-XX:ActiveProcessorCount=1" "-cp" (System/getProperty "java.class.path")
                 "clojure.main" "-e" code]]
    (-> (ProcessBuilder. ^java.util.List command)
        (.redirectError ProcessBuilder$Redirect/INHERIT)
        (.start))))

(deftest two-processes-one-winner
  (with-directory
    (fn [dir]
      (let [states [example/typed example/filled]
            previous (store/read-store dir)
            processes (mapv (fn [_] (start-child child-code)) states)]
        (try
          (let [inputs (mapv #(io/writer (.getOutputStream ^Process %)) processes)
                outputs (mapv #(io/reader (.getInputStream ^Process %)) processes)]
            (doseq [[input saved] (map vector inputs states)]
              (doto input (.write (str (pr-str [(str dir) previous (work saved)]) "\n")) (.flush)))
            (doseq [output outputs]
              (is (= ":ready" (deref (future (.readLine output)) 20000 nil))))
            (doseq [input inputs]
              (doto input (.write "go\n") (.close)))
            (doseq [^Process process processes]
              (is (.waitFor process 20 TimeUnit/SECONDS))
              (is (zero? (.exitValue process))))
            (check-race dir states (mapv #(edn/read-string (.readLine %)) outputs)))
          (finally
            (doseq [^Process process processes]
              (when (.isAlive process) (.destroyForcibly process)))))))))

(defn- read-in-second-jvm [dir]
  (let [code "(require '[futon2.aif.wm.saved-store :as store])
              (prn (store/read-store (read-line)))"
        process (start-child code)]
    (try
      (with-open [in (io/writer (.getOutputStream process))]
        (.write in (str dir "\n")))
      (when-not (.waitFor process 20 TimeUnit/SECONDS)
        (throw (ex-info "Saved-state reader timed out" {})))
      (is (zero? (.exitValue process)))
      (edn/read-string (slurp (.getInputStream process)))
      (finally
        (when (.isAlive process) (.destroyForcibly process))))))

(deftest saved-corners-and-reading-survive-a-second-jvm
  ;; FitNote, sameEligibility and heldFit at f081619236. The same fact
  ;; occurs in IF and HOWEVER, with one shared byte span.
  (with-directory
    (fn [dir]
      (let [pattern (assoc-in (get-in example/fit-reply [1 0 0]) [:square :if] #{"a"})
            reply (assoc lifecycle/fit-yes :words "The \"象\" passage fits.\nThe second citation agrees.")
            fit [:fit [[pattern example/q reply]]]
            first-click (whole/click example/input (constantly fit) 1)
            memory {:saved (:store first-click) :patterns {"a" [pattern]}}
            before (get-in memory [:saved "a"])]
        (is (= {:status :written :file "a.edn"} (store/write! dir {} (work before [pattern]))))
        (let [disk (select-keys (read-in-second-jvm dir) [:saved :patterns])
              state (get-in disk [:saved "a"])
              note (get-in state [:trail 0 1])
              row (get-in state [:mission :rows 0])
              view ((:view example/input) "a")
              rebuilt (lifecycle/rebuild note row)
              third (assoc rebuilt :judge "third-seat")
              verdict [:typing third (:statement note) "third-receipt" :adequate #{} "The check is clear."]
              expected (whole/click (merge example/input memory) (constantly verdict) 1)
              actual (whole/click (merge example/input disk) (constantly verdict) 1)
              after (get-in actual [:store "a"])]
          (is (= memory disk))
          (is (= (#'store/shape memory) (#'store/shape disk)))
          (is (= reply (:judgment note)))
          (is (= example/reading (:reading note)))
          (is (= #{["a" 0 14]} (get-in note [:spans :if]) (get-in note [:spans :however])))
          (is (= #{} (get-in note [:spans :because])))
          (is (= pattern rebuilt))
          (is (= [(:pattern pattern)] (lifecycle/fits-in-hand view state row)))
          (is (lifecycle/held-fit? view state "initial" third example/q))
          (is (= (:store expected) (:store actual)))
          (is (= :typed (get-in after [:mission :rows 0 :hole :typing :kind])))
          (is (= (:judge pattern) (get-in after [:trail 0 1 :judge])))
          (is (= "third-seat" (get-in after [:trail 2 1 :observation :evidence :judge])))
          (is (= {:status :written :file "a.edn"} (store/write! dir disk (work after [pattern]))))
          (is (= (:store expected) (:saved (store/read-store dir)))))))))

(deftest a-bad-fit-judge-does-not-block-the-store-or-allow-typing
  (with-directory
    (fn [dir]
      (let [view ((:view example/input) "a")
            note (get-in example/fitted [:trail 0 1])
            action [:type-hole "initial" (:pattern note)]
            verdict (assoc-in example/v1 [1 :judge] "third-seat")
            bad (mapv (fn [id judge]
                        (-> example/fitted
                            (assoc-in [:mission :entry :id] id)
                            (assoc-in [:trail 0 1 :judge] judge)))
                      ["a" "b"] ["" (:fitter note)])]
        (doseq [state bad]
          (is (= :written (:status (store/write! dir {} (work state))))))
        (let [disk (store/read-store dir)]
          (is (= {"a" (first bad) "b" (second bad)} (:saved disk)))
          (doseq [state (vals (:saved disk))]
            (is (empty? (lifecycle/fits-in-hand view state (get-in state [:mission :rows 0]))))
            (is (= [:fit-row "initial"] (:selected (lifecycle/choose view state))))
            (is (not (lifecycle/held-fit? view state "initial" (second verdict) example/q)))
            (let [after (lifecycle/apply view state action verdict)]
              (is (= :no-fit-in-hand (get-in after [:trail 1 2])))
              (is (= (:mission state) (:mission after))))))))))

(deftest unreadable-fit-judgments-refuse-the-file-on-read-and-write
  (with-directory
    (fn [dir]
      (let [missing (update-in example/fitted [:trail 0 1] dissoc :judgment)
            malformed (assoc-in example/fitted [:trail 0 1 :judgment :result] "no")
            failure {:file "a.edn" :refusal :fit-judgment :entry 0}
            path (.resolve dir "a.edn")]
        (doseq [state [missing malformed]]
          (is (= {:mission-id "a" :refusal :fit-judgment :entry 0} (encode "a" state)))
          (is (= (refused :fit-judgment state 0) (store/write! dir {} (work state))))
          (write-text dir "a.edn" (envelope state))
          (let [bytes (bytes-of path)]
            (is (= failure (store/decode "a.edn" (envelope state))))
            (is (= {:refusal :saved-store :failures [failure] :ignored []} (store/read-store dir)))
            (is (= (refused :fit-judgment example/fitted 0) (store/write! dir {} (work example/fitted))))
            (is (= bytes (bytes-of path)))))))))

(deftest typing-requires-omissions-and-the-stated-verdict
  (with-directory
    (fn [dir]
      (let [entry (peek (:trail example/typed))
            path (.resolve dir "a.edn")
            failure {:file "a.edn" :entry 2}]
        (is (= [#{} :adequate #{} #{} ""] (subvec entry 2)))
        (doseq [bad [(subvec entry 0 2) (subvec entry 0 4) (pop entry) (conj entry :extra)
                     (assoc entry 4 []) (assoc entry 4 nil) (assoc entry 5 []) (assoc entry 5 nil)
                     (apply list entry) (assoc entry 2 []) (assoc entry 2 nil)
                     (assoc entry 3 :unknown) (assoc entry 3 nil)]]
          (let [state (update example/typed :trail conj bad)
                check (if (or (= bad (pop entry)) (= bad (conj entry :extra)))
                        :judge-words :typing-omissions)
                failure (assoc failure :refusal check)]
            (is (= {:mission-id "a" :refusal check :entry 2} (encode "a" state)))
            (is (= (refused check state 2) (store/write! dir {} (work state))))
            (write-text dir "a.edn" (envelope state))
            (let [bytes (bytes-of path)]
              (is (= failure (store/decode "a.edn" (envelope state))))
              (is (= {:refusal :saved-store :failures [failure] :ignored []} (store/read-store dir)))
              (is (= (refused check example/typed 2) (store/write! dir {} (work example/typed))))
              (is (= bytes (bytes-of path))))))
        (let [different (-> example/typed
                            (assoc-in [:trail 1 2] #{false})
                            (assoc-in [:trail 1 4] #{:missing})
                            (assoc-in [:trail 1 5] #{:given}))
              old (update example/typed :trail conj (subvec entry 0 2))]
          (is (= {:saved different :patterns []} (store/decode "a.edn" (encode "a" different))))
          (is (= :fit-judgment (:refusal (encode "a" (update-in old [:trail 0 1] dissoc :judgment)))))
          (is (= :fill-assumptions (:refusal (encode "a" (update old :trail conj [:fill]))))))))))

(deftest fills-require-an-explicit-vector-of-strings-on-read-and-write
  (with-directory
    (fn [dir]
      (let [entry (peek (:trail example/filled))
            path (.resolve dir "a.edn")
            failure {:file "a.edn" :refusal :fill-assumptions :entry 3}]
        (is (= [] (nth entry 5)))
        (doseq [bad [(pop (pop entry)) (assoc entry 5 nil) (assoc entry 5 "A1")
                     (assoc entry 5 '("A1")) (assoc entry 5 ["A1" :A5])]]
          (let [state (update example/filled :trail conj bad)]
            (is (= {:mission-id "a" :refusal :fill-assumptions :entry 3} (encode "a" state)))
            (is (= (refused :fill-assumptions state 3) (store/write! dir {} (work state))))
            (write-text dir "a.edn" (envelope state))
            (let [bytes (bytes-of path)]
              (is (= failure (store/decode "a.edn" (envelope state))))
              (is (= {:refusal :saved-store :failures [failure] :ignored []} (store/read-store dir)))
              (is (= (refused :fill-assumptions example/filled 3) (store/write! dir {} (work example/filled))))
              (is (= bytes (bytes-of path))))))))))

(deftest fills-require-a-text-statement-on-read-and-write
  (let [saved example/filled
        numeric (assoc-in saved [:trail 2 1] 17)
        bad-observation (assoc-in numeric [:trail 2 2] nil)
        short-entry (update-in numeric [:trail 2] pop)]
    (is (= {:saved saved :patterns []} (store/decode "a.edn" (encode "a" saved))))
    (doseq [[state reason] [[numeric :fill-statement]
                            [bad-observation :fill-statement]
                            [short-entry :fill-review]]]
      (is (= {:file "a.edn" :refusal reason :entry 2}
             (store/decode "a.edn" (envelope state))))
      (is (= {:mission-id "a" :refusal reason :entry 2}
             (encode "a" state))))))

(deftest a-readable-disagreement-and-rejected-notes-survive
  (with-directory
    (fn [dir]
      (let [state (-> example/fitted
                      (assoc-in [:trail 0 1 :judgment :result] false)
                      (update :trail conj [:rejected [:fit-row "initial"] :invalid-fit-judge
                                           [:fit {:pattern ["old" "v1"]} :fits]]))
            row (get-in state [:mission :rows 0])
            view ((:view example/input) "a")]
        (is (= {:status :written :file "a.edn"} (store/write! dir {} (work state))))
        (is (= state (get-in (store/read-store dir) [:saved "a"])))
        (is (= ["name-v1"] (lifecycle/refused "initial" "hash" state)))
        (is (empty? (lifecycle/fits-in-hand view state row)))))))

(deftest only-a-usable-list-in-first-place-can-be-saved
  (with-directory
    (fn [dir]
      (let [judged (assoc local/judged-list :text-hash "previous-text")
            entry [:conditions judged]
            state (assoc example/fresh :trail [entry])
            failure {:file "a.edn" :refusal :conditions}]
        ;; A changed mission reading does not invalidate the historical list.
        (is (= {:saved state :patterns []} (store/decode "a.edn" (encode "a" state))))
        (is (= {:status :written :file "a.edn"} (store/write! dir {} (work state))))
        (is (= {"a" state} (:saved (read-in-second-jvm dir))))
        (let [one (assoc state :trail [[:conditions (assoc-in judged [:conditions 1 :ticked] true)]])]
          (is (= {:saved one :patterns []} (store/decode "a.edn" (encode "a" one)))))
        (doseq [trail [[[:other] entry] [entry entry] [(conj entry :extra)] [(list :conditions judged)]
                       [[:conditions (-> judged (assoc-in [:conditions 0 :ticked] true)
                                        (assoc-in [:conditions 1 :ticked] true))]]
                       [[:conditions (assoc judged :judge (:lister judged))]]
                       [[:conditions (dissoc judged :receipt)]]]]
          (let [bad (assoc state :trail trail)
                index (dec (count trail))
                failure (assoc failure :entry index)]
            (is (= {:mission-id "a" :refusal :conditions :entry index} (encode "a" bad)))
            (is (= (refused :conditions bad index) (store/write! dir {:saved {"a" state} :patterns {"a" []}} (work bad))))
            (is (= failure (store/decode "a.edn" (envelope bad))))
            (write-text dir "a.edn" (envelope bad))
            (is (= {:refusal :saved-store :failures [failure] :ignored []} (store/read-store dir)))
            (is (= (refused :conditions state index) (store/write! dir {} (work state))))))))))

(deftest full-patterns-keep-order-and-repeats-with-a-return
  (with-directory
    (fn [dir]
      (let [p (ffirst (second example/fit-reply))
            patterns [p (assoc p :predicate #{:other}) p]
            state (update example/fitted :trail conj [:returned [["initial" [:operator]]] false])
            expected {:saved state :patterns patterns}]
        (is (= {:status :written :file "a.edn"} (store/write! dir {} (work state patterns))))
        (is (= expected (store/decode "a.edn" (slurp (.toFile (.resolve dir "a.edn"))))))
        (is (= {:saved {"a" state} :patterns {"a" patterns} :ignored []}
               (read-in-second-jvm dir)))))))

(deftest a-return-says-whether-its-click-held-a-result
  ;; LifecycleClick.EntryOn.returned at 82cecabe99 (V-LEAN-107).
  (with-directory
    (fn [dir]
      (let [reasons [["initial" [:not-better]]]
            good (update example/fitted :trail into [[:returned reasons true] [:returned reasons false]
                                                     [:returned reasons false]])
            failure {:file "a.edn" :refusal :return-held-result :entry 1}]
        ;; Repeats and their order survive the disk.
        (is (= {:status :written :file "a.edn"} (store/write! dir {} (work good))))
        (is (= {"a" good} (:saved (read-in-second-jvm dir))))
        (doseq [entry [[:returned reasons] [:returned reasons nil] [:returned reasons :true]
                       [:returned reasons true :extra] [:returned nil true] (list :returned reasons true)]]
          (let [bad (update example/fitted :trail conj entry)]
            (is (= {:mission-id "a" :refusal :return-held-result :entry 1} (encode "a" bad)))
            (is (= failure (store/decode "a.edn" (envelope bad))))))))))

(deftest bad-pattern-carriers-refuse-the-entire-store
  (with-directory
    (fn [dir]
      (let [p (ffirst (second example/fit-reply))
            state example/fresh
            filename "a.edn"
            failure {:file filename :refusal :patterns}]
        (write-text dir "b.edn" (encode "b" (assoc-in state [:mission :entry :id] "b")))
        (doseq [bad [nil (list p) [nil] [(dissoc p :row-id)] [(dissoc p :pattern)]
                     [(assoc p :pattern ["id"])] [(assoc p :pattern ["id" nil])]]]
          (let [text (pr-str (assoc (edn/read-string (envelope state)) :patterns bad))]
            (is (= {:mission-id "a" :refusal :patterns} (store/encode "a" state bad)))
            (is (= (assoc (refused :patterns state) :patterns bad) (store/write! dir {} (work state bad))))
            (is (= failure (store/decode filename text)))
            (write-text dir filename text)
            (is (= {:refusal :saved-store :failures [failure] :ignored []} (store/read-store dir)))))))))

(deftest another-process-changing-only-patterns-makes-a-write-stale
  (with-directory
    (fn [dir]
      (let [state example/fitted
            p (ffirst (second example/fit-reply))
            _ (store/write! dir {} (work state [p]))
            previous (store/read-store dir)
            process (start-child child-code)]
        (try
          (with-open [in (io/writer (.getOutputStream process))
                      out (io/reader (.getInputStream process))]
            (.write in (str (pr-str [(str dir) previous (work state [p p])]) "\n"))
            (.flush in)
            (is (= ":ready" (deref (future (.readLine out)) 20000 nil)))
            (.write in "go\n")
            (.flush in)
            (is (.waitFor process 20 TimeUnit/SECONDS))
            (is (= {:status :written :file "a.edn"} (edn/read-string (.readLine out)))))
          (is (= (assoc (refused :stale example/typed) :patterns [p])
                 (store/write! dir previous (work example/typed [p]))))
          (is (= {:saved {"a" state} :patterns {"a" [p p]} :ignored []} (store/read-store dir)))
          (finally
            (when (.isAlive process) (.destroyForcibly process))))))))

(deftest not-done-entries-have-exactly-the-report-and-two-rational-beliefs
  (with-directory
    (fn [dir]
      (let [m {:row "initial" :statement "A statement" :worker "author" :reason "  No source.\n"
               :receipt "job-1" :assumptions ["A1" "A1"] :prior 1 :posterior 1/2 :text-hash "hash"}
            state (fn [entry] (update example/typed :trail conj entry))
            good (state [:not-done m])
            rejected (state [:rejected [:attempt-fill "initial"] :invalid-fill
                             [:not-done (dissoc m :prior :posterior :text-hash)]])]
        (doseq [s [good rejected]]
          (is (= {:saved s :patterns []} (store/decode "a.edn" (encode "a" s)))))
        (doseq [bad (concat [[:not-done] [:not-done m nil] (list :not-done m)
                             [:not-done (assoc m :extra 0)] [:not-done (assoc m :prior 0.5)]
                             [:not-done (assoc m :posterior 1M)] [:not-done (assoc m :assumptions '())]
                             [:not-done (assoc m :assumptions [:A1])]]
                            (for [key (keys m)] [:not-done (dissoc m key)])
                            (for [key [:row :statement :worker :reason :receipt :text-hash]]
                              [:not-done (assoc m key 1)]))]
          (let [s (state bad)]
            (is (= {:file "a.edn" :refusal :not-done :entry 2} (store/decode "a.edn" (envelope s))))
            (is (= (refused :not-done s 2) (store/write! dir {} (work s))))))))))

(deftest a-save-without-splits-is-readable-and-a-split-is-never-dropped
  (with-directory
    (fn [dir]
      (let [older (dissoc example/typed :splits)
            newer (assoc example/typed :splits [])]
        (doseq [saved [older newer]]
          (is (= (envelope saved) (encode "a" saved))))
        (is (= :written (:status (store/write! dir {} (work older)))))
        (is (= older (get-in (store/read-store dir) [:saved "a"])))
        (is (= :written (:status (store/write! dir (store/read-store dir) (work newer)))))
        (is (= newer (get-in (store/read-store dir) [:saved "a"])))
        (let [path (.resolve dir "a.edn")
              before (bytes-of path)]
          (doseq [[check saved] [[:splits (assoc newer :splits nil)]
                                 [:splits (assoc newer :splits '())]]]
            (is (= (refused check saved) (store/write! dir (store/read-store dir) (work saved))))
            (is (= before (bytes-of path)))
            (write-text dir "a.edn" (pr-str {:form :wm/saved-mission-provisional-2 :mission-id "a"
                                             :saved saved :patterns []}))
            (is (= [{:file "a.edn" :refusal check}] (:failures (store/read-store dir))))
            (Files/write path (byte-array before) (make-array java.nio.file.OpenOption 0))))))))

(deftest old-answers-and-unreadable-fill-name-the-entry
  (with-directory
    (fn [dir]
      (let [typing (peek (:trail example/typed))
            rendered (lifecycle/describe example/v1)
            rejected [:rejected [:type-hole "initial" (get-in example/v1 [1 :pattern])]
                      :refused-before rendered]
            expected [:not-done {:row "initial" :statement "s" :worker "worker" :reason "reason"
                                 :receipt "job" :assumptions [] :prior 1/2 :posterior 1/10}]
            cases [[:judge-words (pop typing)]
                   [:judge-words (assoc typing 6 nil)]
                   [:judge-words (update rejected 3 pop)]
                   [:judge-words (assoc-in rejected [3 8] 42)]
                   [:not-done expected]
                   [:not-done (assoc-in expected [1 :text-hash] 1)]
                   [:fill-observation [:fill "s" {} 1/2 1/10 [] nil]]]]
        (doseq [[reason entry] cases]
          (let [bad (update example/typed :trail conj entry)
                failure {:file "a.edn" :entry 2 :refusal reason}]
            (is (= {:mission-id "a" :refusal reason :entry 2} (encode "a" bad)))
            (is (= (refused reason bad 2) (store/write! dir {} (work bad))))
            (is (= failure (store/decode "a.edn" (envelope bad))))
            (write-text dir "a.edn" (envelope bad))
            (is (= {:refusal :saved-store :failures [failure] :ignored []} (store/read-store dir)))
            (is (= (refused reason example/fresh 2) (store/write! dir {} (work example/fresh))))))))))

;; LifecycleClick.split, 6eb3288f90, using the existing Example and nested plans.
(defn- declined-plan []
  (assoc-in fixture/plan [:review :verdict] :inadequate))

(defn- nested-save []
  (let [start (assoc-in fixture/nested-start [:saved :trail] [[:returned [] false]])
        first-split (split/split-row start fixture/outer-plan)]
    (-> first-split
        (update-in [:saved :trail] conj [:returned [] true])
        (split/split-row fixture/inner-plan)
        :saved
        (update :trail conj [:returned [] false]))))

(deftest split-histories-survive-and-can-be-extended
  (with-directory
    (fn [dir]
      (doseq [[saved verdicts] [[(:saved (split/split-row fixture/initial fixture/plan)) [true]]
                                [(:saved (split/split-row fixture/initial (declined-plan))) [false]]
                                [(nested-save) [true true]]]]
        (is (= verdicts (mapv :accepted (:splits saved))))
        (is (= :written (:status (store/write! dir (store/read-store dir) (work saved)))))
        (let [read-back (get-in (store/read-store dir) [:saved "a"])]
          (is (= saved read-back))
          (is (= (split/split-row {:saved saved} fixture/plan)
                 (split/split-row {:saved read-back} fixture/plan)))))
      (let [entries (get-in (edn/read-string (slurp (.toFile (.resolve dir "a.edn"))))
                            [:saved :splits])]
        (is (= [1 2] (mapv #(get-in % [:original :trail-count]) entries)))
        (is (= (mapv #(select-keys (:original %) [:mission]) (:splits (nested-save)))
               (mapv #(dissoc (:original %) :trail-count) entries)))))))

(deftest rejected-splits-grow-by-one-entry-at-a-time
  (with-directory
    (fn [dir]
      (let [plan (declined-plan)
            states (take 7 (iterate #(split/split-row % plan) fixture/initial))
            sizes (mapv (fn [{:keys [saved]}]
                          (is (every? false? (map :accepted (:splits saved))))
                          (is (= :written (:status (store/write! dir (store/read-store dir) (work saved)))))
                          (is (= saved (get-in (store/read-store dir) [:saved "a"])))
                          (Files/size (.resolve dir "a.edn")))
                        states)
            growth (mapv - (rest sizes) sizes)]
        (is (apply < sizes))
        (is (<= (last growth) (* 2 (first growth))))))))

(defn- check-bad-write [dir saved reason position]
  (let [path (.resolve dir "a.edn")
        before (bytes-of path)
        expected {:refusal reason :split position}]
    (is (= (assoc expected :mission-id "a") (encode "a" saved)))
    (is (= (assoc (refused reason saved) :split position)
           (store/write! dir (store/read-store dir) (work saved))))
    (is (= before (bytes-of path)))))

(deftest split-prefixes-must-be-exact
  (with-directory
    (fn [dir]
      (let [saved (nested-save)
            original [:splits 1 :original]]
        (store/write! dir {} (work saved))
        (doseq [bad [(assoc-in saved (conj original :trail 0 2) true)
                     (assoc-in saved (conj original :splits 0 :accepted) false)
                     (assoc-in saved (conj original :splits) [])
                     (update-in saved original dissoc :splits)
                     (update-in saved original dissoc :mission)
                     (update-in saved original dissoc :trail)
                     (assoc-in saved (conj original :extra) true)
                     (update-in saved (conj original :trail) #(apply list %))]]
          (check-bad-write dir bad :split-history 1))))))

(deftest split-forms-are-checked-in-both-directions
  (with-directory
    (fn [dir]
      (let [saved (nested-save)
            path (.resolve dir "a.edn")
            _ (store/write! dir {} (work saved))
            disk (:saved (edn/read-string (slurp (.toFile path))))]
        (doseq [[reason change] [[:split-form #(dissoc % :original)]
                                 [:split-form #(dissoc % :accepted)]
                                 [:split-form #(assoc % :extra 1)]
                                 [:split-mission #(assoc-in % [:original :mission :entry :id] "b")]
                                 [:split-mission #(update-in % [:original :mission] dissoc :rows)]
                                 [:split-mission #(update-in % [:original :mission :rows] (fn [rows] (conj rows (first rows))))]
                                 [:split-proposal #(update % :proposal dissoc :name)]
                                 [:split-accepted #(assoc % :accepted 1)]
                                 [:split-posteriors #(update % :posteriors pop)]
                                 [:split-posteriors #(assoc % :posteriors [1/2 0.5])]
                                 [:split-posteriors #(assoc % :posteriors '(1/2 1/2))]]]
          (check-bad-write dir (update-in saved [:splits 1] change) reason 1)
          (is (= {:file "a.edn" :refusal reason :split 1}
                 (store/decode "a.edn" (envelope (update-in disk [:splits 1] change))))))
        (doseq [[reason ref] [[:split-form {:mission {}}]
                              [:split-form {:mission {} :trail-count 0 :extra 1}]
                              [:split-trail-count {:mission {} :trail-count -1}]
                              [:split-trail-count {:mission {} :trail-count 4}]
                              [:split-trail-count {:mission {} :trail-count 1/2}]]]
          (is (= {:file "a.edn" :refusal reason :split 0}
                 (store/decode "a.edn" (envelope (assoc-in disk [:splits 0 :original] ref))))))
        (check-bad-write dir (update-in saved [:splits 1 :original :trail] conj [:returned [] true]
                                        [:returned [] false]) :split-trail-count 1)
        (let [damaged (envelope (assoc-in disk [:splits 1 :original :trail-count] -1))]
          (write-text dir "a.edn" damaged)
          (is (= [{:file "a.edn" :refusal :split-trail-count :split 1}]
                 (:failures (store/read-store dir))))
          (is (= (assoc (refused :split-trail-count saved) :split 1)
                 (store/write! dir {} (work saved))))
          (is (= damaged (slurp (.toFile path)))))))))

(deftest proposals-require-a-row-a-hash-and-drafts
  (let [valid [:proposals "initial" "hash" [fixture/plan]]
        saved (assoc example/typed :trail [[:returned [] false] valid])]
    (is (= {:saved saved :patterns []} (store/decode "a.edn" (encode "a" saved))))
    (doseq [bad [(pop valid) (conj valid 0) (apply list valid)
                 (assoc valid 1 " ") (assoc valid 1 nil) (assoc valid 2 "")
                 (assoc valid 2 1) (assoc valid 3 []) (assoc valid 3 (list fixture/plan))
                 (assoc valid 3 [(dissoc fixture/plan :parts)])]]
      (let [state (assoc-in saved [:trail 1] bad)]
        (is (= {:mission-id "a" :refusal :proposals :entry 1} (encode "a" state)))
        (is (= {:file "a.edn" :refusal :proposals :entry 1}
               (store/decode "a.edn" (envelope state))))))))

(deftest each-move-of-a-split-is-saved-and-goes-on-from-disk
  ;; LifecycleSplit.Example.Refusal, 6eb3288f90: batch, pendingDraft,
  ;; validAnswer and installed, each step taken from the state on disk.
  (with-directory
    (fn [dir]
      (let [disk #(get-in (store/read-store dir) [:saved "a"])
            save! (fn [saved]
                    (is (= :written (:status (store/write! dir (store/read-store dir) (work saved)))))
                    (is (= saved (disk))))]
        (save! moves/sent)
        (save! (split-move/apply moves/written-view (disk) moves/ask moves/proposals))
        (is (= moves/drafted (disk)))
        (is (= [moves/offered-draft] (split/pending moves/written-view (disk) "initial")))
        (save! (split-move/apply moves/written-view (disk) moves/review [:review moves/answer]))
        (is (= moves/accepted (disk)))
        (is (split/reviewed-name? (disk) "initial" "two facts"))))))

;; LifecycleClick.answer, answerTwice and answerFor at 9070fea54d.
(defn- operator-return [state]
  (-> state
      (assoc-in [:mission :rows 0 :hole :resolver] {:kind :operator})
      (lifecycle/append-return [["initial" [:operator]]] false)))

(defn- next-worker [state]
  (let [reading (get-in state [:mission :rows 0 :hole :place :reading])]
    (seats/work-request "a" [:single "x"] {} (:text local/view) reading state "initial" "worker")))

(deftest operator-answers-round-trip-with-their-original-words
  (with-directory
    (fn [dir]
      (let [failed (lifecycle/apply local/view local/typed local/fill local/failing)
            returned (lifecycle/append-return failed [["initial" [:not-better]]] true)
            no (lifecycle/answer returned 1 "Still blocked" "note" false)
            other-no (lifecycle/answer no 1 "Not yet" "note" false)
            yes (lifecycle/answer other-no 1 "  Ready.\r\nÉpreuve.  " "receipt" true)
            handoff (lifecycle/answer (operator-return local/typed) 0 "Now ready" "note" true)
            untyped (lifecycle/answer (operator-return local/fresh) 0 "" "note" true)]
        (is (= no (lifecycle/answer no 1 "Still blocked" "note" false)))
        (is (not= no other-no))
        (is (= yes (lifecycle/answer yes 1 "Another answer" "other" true)))
        (is (= [:operator-answer 1 "  Ready.\r\nÉpreuve.  " "receipt" true ["initial"]] (peek (:trail yes))))
        (is (= [:operator-answer 0 "Now ready" "note" true []] (peek (:trail handoff))))
        (is (= [:operator-answer 0 "" "note" true []] (peek (:trail untyped))))
        (doseq [[state history] [[no [(first (:trail failed))]]
                                 [yes [(first (:trail failed)) (peek (:trail yes))]]
                                 [handoff [(peek (:trail handoff))]]
                                 [untyped [(peek (:trail untyped))]]]]
          (is (= :written (:status (store/write! dir (store/read-store dir) (work state)))))
          (let [read-back (get-in (store/read-store dir) [:saved "a"])]
            (is (= state read-back))
            (is (= history (lifecycle/worker-history read-back (get-in read-back [:mission :rows 0]))))
            (if (= state untyped)
              (is (= :not-typed (:refusal (next-worker read-back))))
              (is (= history (:history (next-worker read-back)))))))))))

(deftest malformed-operator-answers-name-their-place
  (with-directory
    (fn [dir]
      (let [returned (operator-return local/typed)
            valid (lifecycle/answer returned 0 "Ready" "receipt" true)
            entry (peek (:trail valid))
            failure {:file "a.edn" :entry 1 :refusal :operator-answer}]
        (doseq [bad [(assoc entry 4 false 5 ["initial"])
                     (assoc entry 1 1) (assoc entry 1 2) (assoc entry 1 -1) (assoc entry 1 1/2)
                     (assoc entry 2 nil) (assoc entry 3 " \n") (assoc entry 3 1)
                     (assoc entry 4 nil) (assoc entry 4 :yes)
                     (assoc entry 5 ["A" "A"]) (assoc entry 5 [" "]) (assoc entry 5 [nil])
                     (assoc entry 5 '("A")) (pop entry) (conj entry :extra) (apply list entry)]]
          (let [state (assoc-in valid [:trail 1] bad)]
            (is (= {:mission-id "a" :entry 1 :refusal :operator-answer} (encode "a" state)))
            (is (= (refused :operator-answer state 1) (store/write! dir {} (work state))))
            (is (= failure (store/decode "a.edn" (envelope state))))
            (write-text dir "a.edn" (envelope state))
            (is (= {:refusal :saved-store :failures [failure] :ignored []} (store/read-store dir)))))))))

(deftest malformed-declines-name-their-place
  ;; LifecycleClick.EntryOn.noAnswer and Cause.noAnswer at 53effdc754.
  (with-directory
    (fn [dir]
      (let [data {:request :write :row "" :text-hash "" :who "" :words ""}
            entry [:no-answer data]
            cause [:no-answer :split "" "" ""]
            returned (fn [c] [:returned [["initial" [:operator c [:waiting "A"]]]] false])
            state (assoc local/fresh :trail [entry (returned cause)])
            failure {:file "a.edn" :entry 1 :refusal :no-answer}]
        (is (= :written (:status (store/write! dir {} (work state)))))
        (is (= state (get-in (store/read-store dir) [:saved "a"])))
        (doseq [bad (concat [[:no-answer] (conj entry nil) (apply list entry)
                             [:no-answer (assoc data :extra true)] [:no-answer (assoc data :request :fit)]]
                            (for [k (keys data)] [:no-answer (dissoc data k)])
                            (for [k (keys data)] [:no-answer (assoc data k 1)])
                            (map returned [(pop cause) (conj cause "") (apply list cause)
                                           (assoc cause 1 :fit) (assoc cause 2 nil)
                                           (assoc cause 3 :seat) (assoc cause 4 1)]))]
          (let [damaged (assoc-in state [:trail 1] bad)]
            (is (= (refused :no-answer damaged 1) (store/write! dir (store/read-store dir) (work damaged))))
            (is (= state (get-in (store/read-store dir) [:saved "a"])))
            (is (= failure (store/decode "a.edn" (envelope damaged))))))))))

(deftest written-entries-need-the-writer-at-each-key
  (with-directory
    (fn [dir]
      (let [path (.resolve dir "a.edn")
            key ["p" "h"]
            entry [:written {:row "initial" :text-hash "hash" :patterns [[key "writer"]]}]
            good (update example/typed :trail conj entry)
            bad-entries [(assoc-in entry [1 :patterns] [key])
                         (assoc-in entry [1 :patterns] [])
                         (assoc-in entry [1 :patterns] [12])
                         (assoc-in entry [1 :patterns] [[key nil]])
                         (assoc-in entry [1 :patterns] [[(list "p" "h") "writer"]])
                         (assoc-in entry [1 :patterns] [[["p" 1] "writer"]])
                         (assoc-in entry [1 :patterns] [(list key "writer")])
                         (assoc-in entry [1 :row] nil)
                         (assoc-in entry [1 :extra] true)
                         (conj entry :extra)]]
        (is (= :written (:status (store/write! dir {} (work good)))))
        (is (= good (get-in (store/read-store dir) [:saved "a"])))
        (doseq [bad-entry bad-entries]
          (let [bad (update example/typed :trail conj bad-entry)
                before (bytes-of path)
                failure {:file "a.edn" :entry 2 :refusal :pattern-writer}]
            (is (= (refused :pattern-writer bad 2) (store/write! dir (store/read-store dir) (work bad))))
            (is (= before (bytes-of path)))
            (write-text dir "a.edn" (envelope bad))
            (let [damaged (bytes-of path)]
              (is (= {:refusal :saved-store :failures [failure] :ignored []} (store/read-store dir)))
              (is (= damaged (bytes-of path))))
            (Files/write path (byte-array before) (make-array java.nio.file.OpenOption 0))))))))


(deftest fit-comparisons-round-trip-in-a-second-jvm
  (with-directory
    (fn [dir]
      (let [fit (first (:trail example/fitted))
            saved (assoc example/fitted :trail [(assoc fit 3 nil) fit (assoc fit 3 #{:a})])]
        (is (= :written (:status (store/write! dir {} (work saved)))))
        (let [disk (store/read-store dir)]
          (is (= {"a" saved} (:saved disk)))
          (is (= [nil #{} #{:a}] (mapv last (get-in disk [:saved "a" :trail]))))
          (is (= disk (read-in-second-jvm dir))))))))

(deftest malformed-fit-comparisons-name-the-entry
  (with-directory
    (fn [dir]
      (let [fit (first (:trail example/fitted))
            failure {:file "a.edn" :refusal :fit-comparison :entry 1}
            path (.resolve dir "a.edn")]
        (is (= :written (:status (store/write! dir {} (work example/fitted)))))
        (let [bytes (bytes-of path)]
          (doseq [bad [(pop fit) (conj fit :extra) (apply list fit)
                       (assoc fit 3 [:a]) (assoc fit 3 (get-in fit [1 :then]))]]
            (let [state (update example/fitted :trail conj bad)]
              (is (= (refused :fit-comparison state 1)
                     (store/write! dir (store/read-store dir) (work state))))
              (is (= bytes (bytes-of path)))
              (is (= failure (store/decode "a.edn" (envelope state)))))))))))

(deftest comparison-precedes-the-narrowed-goal
  (with-directory
    (fn [dir]
      (let [state (-> example/typed
                      (assoc-in [:mission :want-of "initial"] #{:b})
                      (assoc-in [:trail 0 1 :then] #{:b})
                      (assoc-in [:trail 0 3] #{:a}))]
        (is (= :written (:status (store/write! dir {} (work state)))))
        (is (= {"a" state} (:saved (store/read-store dir))))))))

;; SelectionFeasibilityClicks.DiagnosisExamples and WholeClickSplitMoves.faultNote
;; at 164c727567. The click supplies the audit, including the typing belief.
(defn review-case [fault second-reading]
  (let [statement? (= :statement fault)
        view (if statement? @#'example/worker-view ((:view example/input) "a"))
        before (if statement?
                 (get-in (whole/click @#'example/worker-input @#'example/worker-reply 2)
                         [:store "a"])
                 example/typed)
        initial (assoc example/evidence :value :recorded-mismatch)
        diagnosis (when fault
                    {:fault fault :judge "judge"
                     :receipt (if statement? "receipt 2" "second receipt")
                     :words (if statement? "The claim joins two independent facts."
                                "The wrong thing was checked.")})
        review {:diagnosis diagnosis
                :rebuttal (when-not fault ["Please check the replay." second-reading])}
        verdict [:fill (if statement? "Both facts" example/q) initial [] review]
        after (lifecycle/apply view before local/fill verdict)]
    {:before before :after after :verdict verdict :action local/fill}))

(defn- reviewed-pages [record]
  (let [move {:n 1 :record record :write {:status :written} :saved? true}
        end (cond
              (lifecycle/delivered (:after record)) {:kind :delivered :mission "a"}
              (= :statement (get-in (peek (get-in record [:after :trail])) [6 :review :diagnosis :fault]))
              {:kind :length-reached :length 1 :mission "a" :action [:ask-split "initial"]}
              :else {:kind :returned :mission "a" :reasons example/reason})
        click {:directory "example" :decision (whole/decide example/input)
               :moves [move] :ending end}]
    [(ending/page end (:before record) [move])
     (brief/page {:clicks [click]})]))

(deftest reviewed-fill-in-a-second-jvm
  (with-directory
    (fn [dir]
      (let [state (:after (review-case nil example/evidence))]
        (is (= :written (:status (store/write! dir {} (work state)))))
        (is (= {"a" state} (:saved (store/read-store dir)) (:saved (read-in-second-jvm dir))))
        (is (= :passing-witness (get-in state [:trail 2 2 :value])))))))

(deftest four-reviewed-results
  (doseq [[label fault second-reading fill typing chance]
          [["work" :work nil 1/10 9/10 2/11]
           ["statement" :statement nil 1/10 1/2 2/11]
           ["pass" nil example/evidence 9/10 9/10 18/19]
           ["failed-again" nil local/mismatch 1/10 9/10 2/11]]]
    (with-directory
      (fn [dir]
        (let [{:keys [before after] :as record} (review-case fault second-reading)
              entry (peek (:trail after))
              read-back (feasibility/from-save after)
              row (lifecycle/find-row before "initial")
              history (lifecycle/worker-history after row)
              prompt (if (= label "pass")
                       (#'seats/history-text history)
                       (:prompt (next-worker after)))
              [page briefing] (reviewed-pages record)
              pass? (= label "pass")]
          (is (= :written (:status (store/write! dir {} (work after)))))
          (is (= {"a" after} (:saved (store/read-store dir))))
          (is (= fill (lifecycle/prior after local/fill)))
          (is (= typing (lifecycle/typing-belief after "initial")))
          (is (= chance (:chance read-back)))
          (is (= [entry] history))
          (let [told (#'ending/history-text history)]
            (is (= (not pass?) (str/includes? told "The work did not match the statement.")))
            (is (str/includes? told (seats/fill-history-text entry))))
          (when pass?
            (let [delivered (ending/page {:kind :delivered :mission "a"} before
                                         [{:record record :saved? true
                                           :artifact {:branches ["reviewed"] :merged false}}])]
              (is (str/includes? delivered "The mission is delivered on branch reviewed, not merged."))))
          (is (= [(:value (get entry 2))] (mapv :value (:readings read-back))))
          (is (str/includes? briefing (if pass? "1 hole filled." "0 holes filled.")))
          (is (= pass? (str/includes? briefing "1 first reading was reversed.")))
          (is (= pass? (str/includes? prompt "The work was judged to match after the worker argued.")))
          (is (= (not pass?) (str/includes? prompt "The work did not match the statement.")))
          (doseq [text [page briefing]]
            (is (str/includes? text "First reading: the work did not match the statement."))
            (is (str/includes? text (if pass? "to match the statement, and the hole is filled."
                                        "not to match the statement, so the hole is still unfilled.")))
            (is (= (boolean second-reading)
                   (str/includes? text "The second reading replaces the first. It counts once.")))
            (is (= (if pass? 1 0) (count (re-seq #"the hole is filled" text)))))
          (doseq [text [page briefing prompt]]
            (if fault
              (is (str/includes? text (str "The judge found the " (name fault)
                                           " at fault. In the judge's words:\n"
                                           (get-in entry [6 :review :diagnosis :words]))))
              (is (str/includes? text "In the worker's words:\nPlease check the replay."))))
          (when (= :statement fault)
            (doseq [text [page briefing]]
              (is (str/includes? text "Belief in the statement afterwards: 1/2. This lets a split be asked for, if anything is still owed."))))
          (when-let [folder (System/getProperty "review.report")]
            (spit (io/file folder (str label ".txt")) page)))))))

(deftest an-argument-alone-and-a-refused-review
  (let [record (review-case nil nil)
        [page briefing] (reviewed-pages record)
        {:keys [before verdict]} (review-case :work nil)
        invalid (assoc-in verdict [4 :rebuttal]
                          ["Please check the replay." (assoc local/mismatch :judge "another judge")])
        after (lifecycle/apply ((:view example/input) "a") before local/fill invalid)
        rejected (assoc record :after after :verdict invalid)]
    (is (= [:rejected local/fill :invalid-fill invalid] (peek (:trail after))))
    (is (= {:saved after :patterns []} (store/decode "a.edn" (encode "a" after))))
    (doseq [text [page briefing]]
      (is (str/includes? text "In the worker's words:
Please check the replay.
The first reading stands."))
      (is (not (str/includes? text "Second reading:"))))
    (doseq [text (reviewed-pages rejected)]
      (is (str/includes? text "The click refused the answer"))
      (is (str/includes? text "The wrong thing was checked."))
      (is (str/includes? text "This review was not counted."))
      (is (not (str/includes? text "It counts once."))))
    (is (= :fill-review (:refusal (encode "a" (update-in after [:trail 2 3] pop)))))))

(deftest a-refused-reading-can-be-an-author-assertion
  (let [{:keys [before verdict] :as record} (review-case nil example/evidence)
        reply (assoc-in verdict [4 :rebuttal 1 :evidence] :author-assertion)
        after (lifecycle/apply ((:view example/input) "a") before local/fill reply)]
    (is (= [:rejected local/fill :invalid-fill reply] (peek (:trail after))))
    (is (= {:saved after :patterns []} (store/decode "a.edn" (encode "a" after))))
    (doseq [text (reviewed-pages (assoc record :after after :verdict reply))]
      (is (str/includes? text "The author said so. There is no judge's note."))
      (is (str/includes? text "This review was not counted.")))))

(defn- omitted-case [judge receipt second-reading]
  (let [{:keys [before] :as record} (review-case nil nil)
        diagnosis {:fault :statement :judge judge :receipt receipt
                   :words "The statement is wrong."}
        supplied {:diagnosis diagnosis
                  :rebuttal (when second-reading ["Please check the replay." second-reading])}
        verdict (assoc (:verdict record) 4 supplied)
        after (lifecycle/apply ((:view example/input) "a") before local/fill verdict)]
    (assoc record :verdict verdict :after after)))

(deftest an-unusable-note-counts-once-and-round-trips
  ;; SelectionFeasibilityClicks.unusableNote, c5c3bba5c1.
  (let [{:keys [before after verdict] :as record} (omitted-case "judge" "" nil)
        fill (peek (:trail after))
        audit (get fill 6)
        diagnosis (get-in verdict [4 :diagnosis])
        sentence (str "The judge's fault note was left out because it had no receipt "
                      "(“The statement is wrong.”), and the failure still counted once.")]
    (is (= [1/2 1/10] [(lifecycle/prior before local/fill) (lifecycle/prior after local/fill)]))
    (is (= [1/2 1/10] [(get fill 3) (get fill 4)]))
    (is (= 9/10 (lifecycle/typing-belief after "initial")))
    (is (= {:first (get verdict 2)
            :review {:diagnosis nil :rebuttal nil}
            :text-hash (get-in (lifecycle/find-row before "initial") [:hole :place :reading :content-sha256])
            :typing-after nil
            :omitted [diagnosis :missing-receipt]}
           audit))
    (is (= [:recorded-mismatch] (mapv :value (:readings (feasibility/from-save after)))))
    (is (= 2/11 (:chance (feasibility/from-save after))))
    (with-directory
      (fn [dir]
        (is (= :written (:status (store/write! dir {} (work after)))))
        (let [disk (store/read-store dir)]
          (is (= {"a" after} (:saved disk)))
          (is (= disk (read-in-second-jvm dir))))))
    (doseq [text (into (reviewed-pages record)
                       [(:prompt (next-worker after)) (seats/work-failure-text fill)])]
      (is (str/includes? text sentence))
      (is (not (str/includes? text "The judge found the statement at fault")))
      (is (not (str/includes? text "This lets a split be asked for")))
      (is (not (str/includes? text "This review was not counted"))))))

(deftest a-wrong-judge-note-does-not-displace-the-rebuttal
  (let [second-reading (assoc local/mismatch :evidence [:independent-replay "Checked again."])
        {:keys [after verdict] :as record} (omitted-case "other judge" "" second-reading)
        fill (peek (:trail after))
        audit (get fill 6)
        sentence (str "The judge's fault note was left out because it named the wrong judge "
                      "(“The statement is wrong.”), and the failure still counted once.")
        [page briefing :as pages] (reviewed-pages record)]
    (is (= [(get-in verdict [4 :diagnosis]) :wrong-judge] (:omitted audit)))
    (is (= ["Please check the replay." second-reading] (get-in audit [:review :rebuttal])))
    (is (= second-reading (get fill 2)))
    (is (= {:saved after :patterns []} (store/decode "a.edn" (encode "a" after))))
    (doseq [text (into pages [(:prompt (next-worker after)) (seats/work-failure-text fill)])]
      (is (str/includes? text sentence))
      (is (str/includes? text "Please check the replay."))
      (is (not (str/includes? text "The judge found the statement at fault"))))
    (doseq [text [page briefing]]
      (is (str/includes? text "Second reading:"))
      (is (str/includes? text "The second reading replaces the first. It counts once.")))))

(deftest malformed-omitted-notes-name-the-entry
  (let [fill (peek (:trail (:after (omitted-case "judge" "" nil))))
        diagnosis (get-in fill [6 :omitted 0])
        entry (count (:trail example/typed))]
    (doseq [bad [(assoc-in fill [6 :omitted] nil)
                 (assoc-in fill [6 :omitted 1] :wrong-judge)
                 (-> fill
                     (assoc-in [2 :author] "judge")
                     (assoc-in [6 :first :author] "judge")
                     (assoc-in [6 :omitted 1] :judge-is-worker))
                 (assoc-in fill [6 :review :diagnosis] diagnosis)
                 (assoc-in fill [6 :typing-after] 1/2)
                 (-> fill
                     (update 6 dissoc :omitted)
                     (assoc-in [6 :review :diagnosis] diagnosis)
                     (assoc-in [6 :typing-after] 1/2))]]
      (let [state (update example/typed :trail conj bad)]
        (is (= {:mission-id "a" :refusal :fill-review :entry entry} (encode "a" state)))
        (is (= {:file "a.edn" :refusal :fill-review :entry entry}
               (store/decode "a.edn" (envelope state))))))))

(deftest malformed-fill-reviews-name-the-entry
  (let [work-entry (peek (:trail (:after (review-case :work nil))))
        statement (peek (:trail (:after (review-case :statement nil))))
        passed (peek (:trail (:after (review-case nil example/evidence))))
        audit (get work-entry 6)]
    (doseq [bad [(assoc passed 2 (:first audit))
                 (assoc-in passed [6 :review :diagnosis] (get-in audit [:review :diagnosis]))
                 (assoc-in work-entry [6 :typing-after] 1/2)
                 (assoc-in statement [6 :typing-after] nil)
                 (update statement 6 dissoc :typing-after)
                 (assoc-in statement [6 :typing-after] 1)
                 (assoc-in passed [6 :review :rebuttal 1 :judge] "other")
                 (assoc-in work-entry [6 :review :diagnosis :receipt] "")
                 (assoc-in work-entry [6 :review] nil)
                 (assoc-in work-entry [6 :text-hash] nil)
                 (assoc-in work-entry [6 :extra] nil)
                 (pop work-entry) (conj work-entry nil)]]
      (let [state (update example/typed :trail conj bad)]
        (is (= {:mission-id "a" :refusal :fill-review :entry 2} (encode "a" state)))
        (is (= {:file "a.edn" :refusal :fill-review :entry 2}
               (store/decode "a.edn" (envelope state))))))))


(deftest length-endings-check-shape-and-the-previous-flag
  (with-directory
    (fn [dir]
      (let [left [[:written "initial" "hash" ["p" "v"]]
                  [:fitted "initial" "hash" ["p" "v"]]
                  [:draft "initial" "hash" "division"]]
            first-end [:length-reached 0 false false left false]
            second-end [:length-reached 4 false false (into left left) true]
            valid (assoc example/fresh :trail [first-end second-end])]
        (is (= :written (:status (store/write! dir {} (work valid)))))
        (is (= {"a" valid} (:saved (store/read-store dir))))
        (doseq [[prefix entry]
                [[[] (pop first-end)] [[] (conj first-end nil)]
                 [[] (assoc first-end 1 -1)] [[] (assoc first-end 1 1/2)] [[] (assoc first-end 1 0.0)]
                 [[] (assoc first-end 2 "true")] [[] (assoc first-end 3 nil)] [[] (assoc first-end 5 0)]
                 [[] (assoc-in first-end [4 0 0] :unknown)]
                 [[] (assoc-in first-end [4 1 3 1] " ")]
                 [[] (assoc-in first-end [4 2 3] "")]
                 [[] (assoc-in first-end [4 1 3] '("p" "v"))]
                 [[] (assoc first-end 4 (apply list left))]
                 [[] (assoc first-end 5 true)] [[first-end] (assoc second-end 5 false)]]]
          (let [position (count prefix)
                bad (assoc example/fresh :trail (conj prefix entry))]
            (is (= {:mission-id "a" :refusal :length-ending :entry position} (encode "a" bad)))
            (is (= {:file "a.edn" :refusal :length-ending :entry position}
                   (store/decode "a.edn" (envelope bad))))))))))

(deftest saved-draft-batches-require-distinct-names-and-part-ids
  (with-directory
    (fn [dir]
      (let [p (split/draft fixture/plan)
            alias (-> p (assoc :name "other division") (assoc-in [:parts 1 :id] "another"))
            same-name (-> p (assoc-in [:parts 0 :id] "new A") (assoc-in [:parts 1 :id] "new B"))
            repeated (assoc-in p [:parts 1 :id] (get-in p [:parts 0 :id]))
            prefix (update example/fresh :trail conj [:returned [] false])
            failure {:file "a.edn" :entry 1 :refusal :proposals}]
        (doseq [[reason drafts] [[:shared-part-ids [repeated]]
                                 [:shared-part-ids [p alias]]
                                 [:invalid-drafts [p same-name]]]]
          (let [bad (update prefix :trail conj [:proposals "initial" "hash" drafts])
                rejected (update prefix :trail conj [:rejected [:ask-split "initial"] reason [:proposals drafts]])]
            (is (every? split/proposal? drafts))
            (is (= {:mission-id "a" :refusal :proposals :entry 1} (encode "a" bad)))
            (is (= failure (store/decode "a.edn" (envelope bad))))
            (is (= (refused :proposals bad 1) (store/write! dir (store/read-store dir) (work bad))))
            (is (= :written (:status (store/write! dir (store/read-store dir) (work rejected)))))
            (is (= rejected (get-in (store/read-store dir) [:saved "a"])))))))))

(deftest saved-observations-refuse-cost-labels-including-nil
  ;; LifecycleFillCostLabel.fill and typingEntry, eafe84f68a.
  (let [reviewed (:after (review-case :work nil))
        typing (get-in example/typed [:trail 1 1 :observation])
        rendered [:typing {:observation typing} "Statement" "fitter" "judge" "receipt" :inadequate #{} "why"]
        rejected (update example/typed :trail conj [:rejected [:type-hole "initial" ["p" "h"]] :invalid-omission rendered])]
    (doseq [[saved path reason index]
            [[example/filled [:trail 2 2] :fill-observation 2]
             [reviewed [:trail 2 6 :first] :fill-observation 2]
             [example/typed [:trail 1 1 :observation :evidence] :typing-observation 1]
             [rejected [:trail 2 3 1 :observation :evidence] :typing-observation 2]]]
      (is (= {:saved saved :patterns []} (store/decode "a.edn" (encode "a" saved))))
      (doseq [label [:low nil]]
        (let [bad (assoc-in saved (conj path :cost) label)]
          (is (= {:mission-id "a" :refusal reason :entry index} (encode "a" bad)))
          (is (= {:file "a.edn" :refusal reason :entry index} (store/decode "a.edn" (envelope bad)))))))))

(defn- not-done-reply [saved row]
  (let [current (lifecycle/find-row saved row)]
    [:not-done {:row row :statement (get-in current [:hole :typing :statement])
                :worker "worker" :reason "Could not finish." :receipt (str "attempt on " row)
                :assumptions (vec (lifecycle/assumed saved current))}]))

(defn- attempted-reading [saved row index reading]
  (split-move/apply fixture/view saved [:attempt-fill row]
                    [:with-reading (not-done-reply saved row) index reading]))

(defn- recorded-refutation [saved row index]
  (attempted-reading saved row index (impossible/impossible row)))

(defn- simple-division []
  (:saved (split/split-row fixture/nested-start fixture/outer-plan)))

(defn- refuted-and-divided-again []
  ;; Cases.Again.secondTable. Use an actual trail note for the retire in the
  ;; example, so the file can reconstruct both marks from the trail. A click
  ;; saves the failed attempt on A before the note, which lowers the parent's
  ;; chance, so the shares are computed from it, not the 29/40 and 18/29 of Lean.
  (let [installed (simple-division)
        b (lifecycle/find-row installed "B")
        passed (lifecycle/apply fixture/view installed [:attempt-fill "B"]
                               [:fill (get-in b [:hole :typing :statement])
                                (assoc local/pass :hole-id "B" :artifact-revision "actual pass")
                                (vec (lifecycle/assumed installed b)) nil])
        returned (recorded-refutation passed "A" 0)
        parent (assoc-in (lifecycle/find-row returned "initial") [:hole :typing]
                         {:kind :typed :statement "Combination"})
        before (assoc-in returned [:mission :rows 0] parent)
        [for-x for-y] (split/shares (:belief parent) 2)
        x (assoc fixture/nested-x :share for-x)
        y (assoc fixture/nested-y :share for-y :goal #{1 2})
        proposal (assoc (#'fixture/plan-for parent "Combination" #{0 1 2} [x y]) :name "second")]
    (:saved (split/split-row {:saved before} proposal))))

(defn- compact-round-trip [saved]
  (let [text (encode "a" saved)]
    (is (string? text))
    (when (string? text)
      (:saved (store/decode "a.edn" text)))))

(deftest historical-originals-use-only-the-marks-before-their-trail-length
  (let [again (refuted-and-divided-again)
        before (nested-save)
        outer-ended-later (recorded-refutation before "B" 0)
        inner-ended (recorded-refutation before "Y" 1)]
    (is (= [true true] (mapv :accepted (:splits again))))
    (is (= ["X" "Y" "B"] (mapv #(get-in % [:hole :id]) (get-in again [:mission :rows]))))
    (is (= [true false] (mapv :ended (:splits again))))
    (let [back (compact-round-trip again)]
      (is (= [true] (mapv :ended (get-in back [:splits 1 :original :splits]))))
      (is (= [] (get-in back [:splits 0 :original :splits])))
      (is (= again back)))
    ;; Cases.nested. The inner division ends and the outer stays.
    (is (= [1] (get-in (peek (:trail inner-ended)) [1 :ended])))
    (is (= [false true] (mapv :ended (:splits inner-ended))))
    (is (= inner-ended (compact-round-trip inner-ended)))
    (is (= [true true] (mapv :ended (:splits outer-ended-later))))
    (let [back (compact-round-trip outer-ended-later)]
      (is (= [false] (mapv :ended (get-in back [:splits 1 :original :splits]))))
      (is (= outer-ended-later back))
      ;; n equals the note's position: the note is still outside this prefix.
      (let [position (dec (count (:trail outer-ended-later)))
            encoded (encode "a" outer-ended-later)]
        (when (string? encoded)
          (let [disk (:saved (edn/read-string encoded))
                prefix (store/decode "a.edn" (envelope (assoc-in disk [:splits 1 :original :trail-count] position)))]
            (is (not (:refusal prefix)))
            (is (= [false] (mapv :ended (get-in prefix [:saved :splits 1 :original :splits]))))))))))

(deftest split-marks-must-match-the-accepted-notes
  (let [standing (simple-division)
        accepted (recorded-refutation standing "B" 0)
        refused (attempted-reading standing "B" 0
                                   (assoc (impossible/impossible "B") :value :passing-witness))
        disk-before (:saved (edn/read-string (encode "a" standing)))
        disk-after (:saved (edn/read-string (encode "a" accepted)))
        disk-refused (assoc disk-before :trail (:trail refused))]
    (is (= :not-mismatch (get-in (peek (:trail refused)) [1 :reason])))
    (is (= refused (compact-round-trip refused)))
    (doseq [[saved disk] [[standing disk-before] [accepted disk-after] [refused disk-refused]]
            label [nil :invalid :missing]]
      (let [change (fn [x] (if (= label :missing) (dissoc x :ended) (assoc x :ended label)))]
        (is (= {:mission-id "a" :refusal :split-ended :split 0}
               (encode "a" (update-in saved [:splits 0] change))))
        (is (= {:file "a.edn" :refusal :split-ended :split 0}
               (store/decode "a.edn" (envelope (update-in disk [:splits 0] change)))))))
    (doseq [[saved disk mark] [[standing disk-before true] [accepted disk-after false] [refused disk-refused true]]]
      (is (= {:mission-id "a" :refusal :split-ended :split 0}
             (encode "a" (assoc-in saved [:splits 0 :ended] mark))))
      (is (= {:file "a.edn" :refusal :split-ended :split 0}
             (store/decode "a.edn" (envelope (assoc-in disk [:splits 0 :ended] mark))))))))

(deftest part-refutation-checks-the-carrying-note-and-preceding-attempt
  (let [start (simple-division)
        accepted (recorded-refutation start "B" 0)
        refused (recorded-refutation start "B" 9)]
    (is (= [:not-done :part-refuted] (mapv first (take-last 2 (:trail accepted)))))
    (let [position (dec (count (:trail accepted)))
          disk (:saved (edn/read-string (encode "a" accepted)))]
      (is (= {:mission-id "a" :refusal :part-refuted :entry position}
             (encode "a" (assoc-in accepted [:splits 0 :accepted] false))))
      (is (= {:file "a.edn" :refusal :part-refuted :entry position}
             (store/decode "a.edn" (envelope (assoc-in disk [:splits 0 :accepted] false))))))
    (let [row (lifecycle/find-row start "B")
          with-fill (split-move/apply fixture/view start [:attempt-fill "B"]
                      [:with-reading [:fill (get-in row [:hole :typing :statement])
                                      (assoc local/mismatch :hole-id "B" :artifact-revision "attempt")
                                      (vec (lifecycle/assumed start row)) nil]
                       0 (impossible/impossible "B")])]
      (is (= [:fill :part-refuted] (mapv first (take-last 2 (:trail with-fill)))))
      (is (= with-fill (compact-round-trip with-fill))))
    (doseq [[original changed]
            [[accepted #(update % 1 dissoc :credited)]
             [accepted #(assoc-in % [1 :extra] [])]
             [accepted #(assoc-in % [1 :index] -1)]
             [accepted #(assoc-in % [1 :index] 1)]
             [accepted #(assoc-in % [1 :ended] [])]
             [accepted #(assoc-in % [1 :ended] [0 9])]
             [accepted #(assoc-in % [1 :ended] [0 -1])]
             [accepted #(assoc-in % [1 :parent] nil)]
             [accepted #(assoc-in % [1 :reason] :unknown)]
             [accepted #(assoc-in % [1 :stayed] ["B" 9])]
             [accepted #(assoc-in % [1 :removed] '("B"))]
             [accepted #(assoc-in % [1 :withdrawn] [[{"not" :row} []]])]
             [accepted #(assoc-in % [1 :withdrawn] [[(first (get-in accepted [:mission :rows])) [["A" ["bad facts"]]]]])]
             [accepted #(assoc-in % [1 :discharged] [[{} "A" #{true}]])]
             [accepted #(assoc-in % [1 :redirected] [["A" nil 0]])]
             [accepted #(assoc-in % [1 :reopened] nil)]
             [accepted #(assoc-in % [1 :credited] ["B" nil])]
             [accepted #(assoc-in % [1 :reading :cost] :low)]
             [accepted #(assoc-in % [1 :reading :cost] nil)]
             [accepted #(assoc-in % [1 :reading :hole-id] "A")]
             [refused #(assoc-in % [1 :ended] [0])]
             [refused #(assoc-in % [1 :parent] "initial")]
             [refused #(assoc-in % [1 :stayed] ["A"])]]]
      (let [position (dec (count (:trail original)))
            bad (update-in original [:trail position] changed)
            compact (assoc-in (:saved (edn/read-string (encode "a" original))) [:trail position]
                              (get-in bad [:trail position]))]
        (is (= {:mission-id "a" :refusal :part-refuted :entry position} (encode "a" bad)))
        (is (= {:file "a.edn" :refusal :part-refuted :entry position}
               (store/decode "a.edn" (envelope compact))))))
    (let [position (dec (count (:trail accepted)))
          previous (dec position)
          attempted (get-in accepted [:trail previous])
          disk (:saved (edn/read-string (encode "a" accepted)))]
      (doseq [wrong [(assoc-in attempted [1 :row] "A") [:returned [] false]
                     [:fill "B" (assoc local/pass :hole-id "B") 1/2 9/10 [] nil]]]
        (is (= {:mission-id "a" :refusal :part-refuted :entry position}
               (encode "a" (assoc-in accepted [:trail previous] wrong))))
        (is (= {:file "a.edn" :refusal :part-refuted :entry position}
               (store/decode "a.edn" (envelope (assoc-in disk [:trail previous] wrong)))))))))

;; PartRefutedClick.refusedReading, 6c69a2b116: an attached reading about
;; another row changes nothing and is saved as :not-open.
(deftest a-reading-about-another-row-is-saved-as-not-open
  (let [start (simple-division)
        saved (attempted-reading start "B" 0 (impossible/impossible "A"))
        position (dec (count (:trail saved)))
        disk (:saved (edn/read-string (encode "a" saved)))]
    (is (= "B" (get-in saved [:trail (dec position) 1 :row])))
    (is (= [:not-open "A"] [(get-in saved [:trail position 1 :reason])
                            (get-in saved [:trail position 1 :reading :hole-id])]))
    ;; Only the attempt itself changed anything.
    (is (= (lifecycle/apply fixture/view start [:attempt-fill "B"] (not-done-reply start "B"))
           (update saved :trail pop)))
    (is (= saved (compact-round-trip saved)))
    (doseq [reason [:no-standing-split :not-independent :not-mismatch :used-revision]]
      (is (= {:mission-id "a" :refusal :part-refuted :entry position}
             (encode "a" (assoc-in saved [:trail position 1 :reason] reason))))
      (is (= {:file "a.edn" :refusal :part-refuted :entry position}
             (store/decode "a.edn" (envelope (assoc-in disk [:trail position 1 :reason] reason))))))))

(deftest a-note-cannot-end-a-division-made-after-it
  (let [again (refuted-and-divided-again)
        disk (:saved (edn/read-string (encode "a" again)))
        position (first (keep-indexed (fn [i entry] (when (= :part-refuted (first entry)) i)) (:trail again)))
        bad (fn [saved] (-> saved (assoc-in [:trail position 1 :ended] [0 1])
                            (assoc-in [:splits 1 :ended] true)))]
    (is (< position (get-in disk [:splits 1 :original :trail-count])))
    (is (= {:mission-id "a" :refusal :split-ended :split 1} (encode "a" (bad again))))
    (is (= {:file "a.edn" :refusal :split-ended :split 1} (store/decode "a.edn" (envelope (bad disk)))))))

(defn- review-sites [plan]
  ;; The same readings in a ledger entry, a proposed batch, and each
  ;; rejected form. The batch fixtures test the carrier, not eligibility.
  (let [standing (simple-division)
        before (get-in standing [:splits 0 :original])
        index (count (:trail before))
        action [:split-by "initial" (:name plan)]]
    [[(assoc-in standing [:splits 0 :proposal] plan)
      [:splits 0 :proposal] :split 0]
     [(update before :trail conj [:proposals "initial" "hash" [plan]])
      [:trail index 3 0] :entry index]
     [(update before :trail conj [:rejected action :no-draft [:review plan]])
      [:trail index 3 1] :entry index]
     [(update before :trail conj [:rejected [:ask-split "initial"] :invalid-drafts [:proposals [plan]]])
      [:trail index 3 1 0] :entry index]]))

(deftest both-review-forms-round-trip-with-independent-built-costs
  ;; LifecycleFillCostLabel.splitLabels and acceptance. A built reading
  ;; is an earlier job. The review's presence test must leave it alone.
  (let [plan fixture/outer-plan
        unmeasured (moves/unlevelled-review plan)
        built (:built (#'fixture/built-part (get-in plan [:parts 0])))]
    (doseq [review [plan unmeasured]
            own [built (update built 1 dissoc :cost)]
            :let [p (assoc-in review [:parts 0 :built] own)]
            [saved] (review-sites p)]
      (is (split/proposal? p))
      (is (= (split/review-level-form review) (split/review-level-form p)))
      (is (= saved (compact-round-trip saved)))))
  ;; A supplied frame can carry a partial receipt, unlike a single
  ;; review job. Only the resulting save is written to the mission file.
  (let [reply [:review (moves/unlevelled-review moves/answer)]
        mark [:incomplete :low ["judge"]]
        trace (whole/drive (constantly reply) 4 moves/drafted moves/written-view []
                           (constantly ["review" mark]) (cost/initial-costs))
        saved (get (whole/store-at {"a" moves/drafted} {:id "a" :trace trace} 1) "a")]
    (is (= [:unmeasured mark] (:ending trace)))
    (is (true? (get-in saved [:splits 0 :accepted])))
    (is (= 1 (split/unlevelled-reviews saved)))
    (is (= saved (compact-round-trip saved)))))

(deftest invalid-review-levels-refused-in-every-carrier
  (with-directory
    (fn [dir]
      (let [path (.resolve dir "a.edn")
            plan fixture/outer-plan
            paths [[:review :evidence] [:parts 0 :vote :evidence] [:parts 0 :feasibility]
                   [:parts 1 :vote :evidence] [:parts 1 :feasibility]]]
        (is (= :written (:status (store/write! dir {} (work example/fresh)))))
        (doseq [[saved place tag index] (review-sites plan)
                reading paths
                [reason change] [[:invalid-split-cost-level #(assoc % :cost nil)]
                                 [:invalid-split-cost-level #(assoc % :cost :bad)]
                                 [:mixed-split-cost-levels #(dissoc % :cost)]]]
          (let [address (into place reading)
                bad (update-in saved address change)
                compact (:saved (edn/read-string (encode "a" saved)))
                bad-file (update-in compact address change)
                before (bytes-of path)
                expected {:refusal reason tag index}]
            (is (= (assoc expected :mission-id "a") (encode "a" bad)))
            (is (= (assoc (refused reason bad) tag index)
                   (store/write! dir (store/read-store dir) (work bad))))
            (is (= before (bytes-of path)))
            (is (= (assoc expected :file "a.edn") (store/decode "a.edn" (envelope bad-file))))))))))

(deftest two-identical-compact-splits-get-their-own-marks
  ;; Equal on disk: the original mission and trail length agree. In memory
  ;; the second original also has the first split in its own prefix.
  (let [standing (simple-division)
        original (get-in standing [:splits 0 :original])
        first-entry (get-in standing [:splits 0])
        repeated (assoc first-entry :original (assoc original :splits [first-entry]))
        before (assoc standing :splits [first-entry repeated])
        result (recorded-refutation before "B" 0)
        marked (-> result (assoc-in [:trail (dec (count (:trail result))) 1 :ended] [0 1])
                   (assoc-in [:splits 1 :ended] true))
        compact (:saved (edn/read-string (encode "a" marked)))]
    (is (= (get-in compact [:splits 0]) (get-in compact [:splits 1])))
    (is (= [true true] (mapv :ended (:splits marked))))
    (is (= marked (compact-round-trip marked)))))

(deftest fourteen-splits-keep-each-original-shared
  (with-directory
    (fn [dir]
      (let [first (recorded-refutation (simple-division) "B" 0)
            planned (declined-plan)
            saved (:saved (nth (iterate #(split/split-row % planned) {:saved first}) 13))
            entry-comparisons (atom 0)
            old-shape @#'store/shape
            counted-shape (fn [x]
                            (when (and (map? x) (= #{:accepted :ended :posteriors :proposal} (set (keys x))))
                              (swap! entry-comparisons inc))
                            (old-shape x))]
        (is (= 14 (count (:splits saved))))
        (with-redefs-fn {#'store/shape counted-shape}
          #(is (= :written (:status (store/write! dir {} (work saved))))))
        (is (< @entry-comparisons 300))
        (let [back (get-in (store/read-store dir) [:saved "a"])]
          (is (identical? (get-in back [:splits 0]) (get-in back [:splits 13 :original :splits 0])))
          (is (identical? (get-in back [:splits 8]) (get-in back [:splits 13 :original :splits 8])))
          ;; Clojure = expands the whole tree; the production comparison checks full shape and shares prefixes.
          (is (#'store/same-saved? saved back))
          (println "SPLIT-COMPARISONS" @entry-comparisons (Files/size (.resolve dir "a.edn"))))))))

(deftest a-mission-file-never-carries-current-counts
  (doseq [value [nil (:counts (cost/initial-costs))]]
    (let [working (assoc example/typed :current value)]
      (is (= {:mission-id "a" :refusal :current} (encode "a" working)))
      (is (= {:file "a.edn" :refusal :current} (store/decode "a.edn" (envelope working)))))))

(def ^:private disk-naming-answer
  ;; The file's byte index is a Long, including when built from count.
  (update-in name-fixture/answer [:passage :span :end-byte] long))

(defn- naming-turn [saved proposal]
  (naming/turn name-fixture/input saved name-fixture/view proposal))

(deftest naming-turns-round-trip-with-their-endings
  ;; WholeClickNaming.asked and Turn.closed. Acceptance writes the name
  ;; alone; a judgment without a name ends at length, and a finding returns.
  (let [fresh name-fixture/fresh
        accepted (naming-turn fresh [:propose disk-naming-answer])
        negative (naming-turn fresh [:propose (assoc disk-naming-answer :verdict :not-stated)])
        fault (naming-turn fresh [:propose (assoc disk-naming-answer :receipt " \t" :judge "author")])
        repeated (naming-turn (:closed negative) name-fixture/repeat-name)
        finding (naming-turn fresh name-fixture/finding)
        link [:single (:benefit disk-naming-answer)]]
    (is (= link (get-in accepted [:closed :mission :entry :link])))
    (is (= [(:answer accepted)] (:trail (:closed accepted))))
    (is (= [true true] (mapv #(get-in accepted [:answer 1 %]) [:reviewed :accepted])))
    (is (= :not-stated (:why negative)))
    (is (= [true false] (mapv #(get-in negative [:answer 1 %]) [:reviewed :accepted])))
    (is (= :fault (:why fault)))
    (is (= [false false] (mapv #(get-in fault [:answer 1 %]) [:reviewed :accepted])))
    (is (= " \t" (get-in fault [:answer 1 :answer :receipt])))
    (is (= "author" (get-in fault [:answer 1 :answer :judge])))
    (doseq [result [negative fault]]
      (is (= [(:answer result) [:length-reached 1 false false [] false]] (:trail (:closed result)))))
    (is (= :repeat-name (:why repeated)))
    (is (nil? (:answer repeated)))
    (is (= (conj (:trail (:closed negative)) [:length-reached 1 false false [] true])
           (:trail (:closed repeated))))
    (is (= [(:answer finding) [:returned saved-name/purpose false]] (:trail (:closed finding))))
    ;; The frame can retain the turn's last state before closing a return.
    (is (= [(:answer finding)] (:trail (:last finding))))
    (with-directory
      (fn [dir]
        (doseq [state (conj (mapv :closed [accepted negative fault repeated finding])
                            (:last finding) (:last negative) (assoc-in fresh [:mission :entry :link] [:single "unbacked"]))]
          (is (= :written (:status (store/write! dir (store/read-store dir) (work state)))))
          (is (= state (get-in (store/read-store dir) [:saved "b"]))))))))

(deftest malformed-naming-entries-name-their-position
  (with-directory
    (fn [dir]
      (let [prior (:closed (naming-turn name-fixture/fresh [:propose (assoc disk-naming-answer :verdict :not-stated)]))
            state (:closed (naming-turn prior [:propose (assoc disk-naming-answer :benefit "Another check")]))
            index 2
            at [:trail index 1]
            path (.resolve dir "b.edn")]
        (is (= [:naming :length-reached :naming] (mapv first (:trail state))))
        (is (= :written (:status (store/write! dir {} (work state)))))
        (let [raw (edn/read-string (slurp (.toFile path)))
              original (bytes-of path)
              expected {:refusal :naming :entry index}]
          (doseq [bad [(assoc-in state (conj at :reviewed) false)
                       (assoc-in state (into at [:answer :verdict]) :not-stated)
                       (assoc-in state (conj at :asked-hash) "other")
                       (update-in state at dissoc :asked-hash)
                       (assoc-in state (conj at :extra) true)]]
            (is (= expected (select-keys (store/write! dir (store/read-store dir) (work bad))
                                         [:refusal :entry])))
            (is (= original (bytes-of path)))
            (write-text dir "b.edn" (pr-str (assoc raw :saved bad)))
            (is (= (assoc expected :file "b.edn") (first (:failures (store/read-store dir)))))
            (write-text dir "b.edn" (pr-str raw))))))))

(deftest naming-preamble-allows-a-list-and-a-lapsed-link-can-be-cleared
  ;; WholeClickNaming.unname clears the old link and retains its judgment.
  (with-directory
    (fn [dir]
      (let [accepted (:closed (naming-turn name-fixture/fresh [:propose disk-naming-answer]))
            with-list (:saved (lifecycle/resume (assoc name-fixture/input :benefits [:single (:benefit disk-naming-answer)])
                                               :unit accepted fixture/conditions))
            reading (-> name-fixture/reading
                        (assoc :content-sha256 "new")
                        (assoc-in [:source :sha256] "new"))
            current (assoc name-fixture/input :text reading)
            view (assoc name-fixture/view :text-hash "new")
            finding (assoc-in name-fixture/finding [1 :reading] reading)
            lapsed (:closed (naming/turn current accepted view finding))]
        (is (= [(:trail accepted) [[:conditions fixture/conditions]]]
               [(vec (take 1 (:trail with-list))) (vec (rest (:trail with-list)))]))
        (is (= :written (:status (store/write! dir {} (work with-list)))))
        (is (= with-list (get-in (store/read-store dir) [:saved "b"])))
        (is (= :written (:status (store/write! dir (store/read-store dir) (work accepted)))))
        (is (= :written (:status (store/write! dir (store/read-store dir) (work lapsed)))))
        (let [back (get-in (store/read-store dir) [:saved "b"])]
          (is (= lapsed back))
          (is (nil? (get-in back [:mission :entry :link])))
          (is (= (first (:trail accepted)) (first (:trail back))))
          (is (= [:returned saved-name/purpose false] (peek (:trail back)))))))))

;; P-A9-66. What a fit request had asked (SituatedRetyping.asked, stamp and
;; remember at mathlib4 761fc87acf), made by the base's own functions and
;; written once under :questions. The library is not in name order, so a
;; reader that sorts or collects into a set gives another value.
(def ^:private q-keys [["zeta" "zeta-v1"] ["alpha" "alpha-v1"] ["mid" "mid-v1"] ["beta" "beta-v1"]])
(def ^:private q-new ["new" "new-v1"])
(def ^:private q-action [:fit-row "initial"])

(defn- q-view [keys]
  (assoc local/view :library (mapv local/listing keys)))

(defn- q-negative [key]
  [:fit [[(assoc (example/pattern-for "a") :pattern key) "a statement" local/negative-fit]]])

(defn- asked-after [view saved verdict]
  (retype/remember view saved q-action verdict (lifecycle/apply view saved q-action verdict)))

(defn- q-history []
  (let [v1 (q-view q-keys)
        s1 (asked-after v1 example/fresh (q-negative (get q-keys 0)))
        s2 (asked-after v1 s1 (q-negative (get q-keys 1)))
        s3 (asked-after v1 s2 (q-negative (get q-keys 0)))
        s4 (asked-after v1 s3 local/none-answer)]
    {:s1 s1 :s2 s2 :s3 s3 :s4 s4
     :s5 (asked-after (q-view [(get q-keys 3) (get q-keys 2) q-new]) s4 (q-negative (get q-keys 3)))}))

(defn- stamp-of [entry]
  (if (= :rejected (first entry)) (get-in entry [3 3]) (get-in entry [1 :asked])))

(defn- disk-of [text]
  (edn/read-string text))

(defn- decode-disk [disk]
  (store/decode "a.edn" (pr-str disk)))

(deftest questions-are-written-once-and-read-back-whole
  (with-directory
    (fn [dir]
      (let [{:keys [s1 s4 s5]} (q-history)
            k q-keys
            text (encode "a" s5)
            disk (disk-of text)]
        (is (= [:fitted :fitted :rejected :none-fits :fitted] (mapv first (:trail s5))))
        (is (= [{:unjudged k :fault nil}
                {:unjudged [(k 1) (k 2) (k 3)] :fault nil}
                {:unjudged [(k 2) (k 3)] :fault nil}
                {:unjudged [(k 2) (k 3)] :fault nil}
                {:unjudged [(k 3) (k 2) q-new] :fault nil}]
               (mapv stamp-of (:trail s5))))
        (is (= :refused-before (get-in s5 [:trail 2 2])))
        ;; First whole, then short against the whole list, equal lists once,
        ;; a changed library whole again.
        (is (= [{:pairs k} {:of 0 :without [0]} {:of 0 :without [0 1]} {:pairs [(k 3) (k 2) q-new]}]
               (:questions disk)))
        (is (= [{:list 0 :fault nil} {:list 1 :fault nil} {:list 2 :fault nil} {:list 2 :fault nil} {:list 3 :fault nil}]
               (mapv stamp-of (get-in disk [:saved :trail]))))
        (is (= s5 (:saved (store/decode "a.edn" text))))
        (is (= (#'store/shape s5) (#'store/shape (:saved (store/decode "a.edn" text)))))
        (is (= {:status :written :file "a.edn"} (store/write! dir {} (work s4))))
        (is (= {:status :written :file "a.edn"}
               (store/write! dir (store/read-store dir) (work s5))))
        (let [second-jvm (read-in-second-jvm dir)]
          (is (= {"a" s5} (:saved second-jvm)))
          (is (= (store/read-store dir) second-jvm)))
        ;; closedQuestion reads the same after the round trip
        ;; (SituatedRetyping.repeated and onNoneFits).
        (let [v1 (q-view q-keys)
              back (:saved (store/decode "a.edn" (encode "a" s4)))]
          (is (true? (retype/closed-question? v1 s4 "initial")))
          (is (true? (retype/closed-question? v1 back "initial")))
          (is (= (retype/asked v1 s1 "initial") (retype/asked v1 (:saved (store/decode "a.edn" (encode "a" s1))) "initial"))))))))

(deftest a-reordered-library-is-written-whole
  ;; Same pairs as part of the first list, in another order: not that list
  ;; with pairs left out.
  (let [{:keys [s1]} (q-history)
        reordered (asked-after (q-view (vec (reverse q-keys))) s1 (q-negative (get q-keys 3)))
        text (encode "a" reordered)]
    (is (= {:unjudged [(q-keys 3) (q-keys 2) (q-keys 1)] :fault nil} (stamp-of (peek (:trail reordered)))))
    (is (string? text))
    (is (= [{:pairs q-keys} {:pairs [(q-keys 3) (q-keys 2) (q-keys 1)]}] (:questions (disk-of text))))
    (is (= reordered (:saved (store/decode "a.edn" text))))))

(deftest a-save-without-stamps-is-written-as-before
  (let [v1 (q-view q-keys)
        unstamped (lifecycle/apply v1 example/fresh q-action (q-negative (get q-keys 0)))
        none (lifecycle/apply v1 unstamped q-action local/none-answer)
        text (encode "a" none)]
    (is (= [nil nil] (mapv stamp-of (:trail none))))
    (is (not (contains? (get-in none [:trail 1 1]) :asked)))
    (is (= text (binding [*print-namespace-maps* false]
                  (pr-str {:form :wm/saved-mission-provisional-2 :mission-id "a" :saved none :patterns []}))))
    (is (not (contains? (disk-of text) :questions)))
    (is (= none (:saved (store/decode "a.edn" text))))))

(deftest each-question-refusal-in-memory-on-write-and-on-read
  (let [{:keys [s1 s4]} (q-history)
        text (encode "a" s4)
        disk (disk-of text)]
    (doseq [[reason entry saved disk-value]
            [[:question-nil 0 (assoc-in s4 [:trail 0 1 :asked] nil) (assoc-in disk [:saved :trail 0 1 :asked] nil)]
             [:question-form 0 (assoc-in s4 [:trail 0 1 :asked :extra] 1) (assoc-in disk [:saved :trail 0 1 :asked :extra] 1)]
             [:question-fault-missing 3 (update-in s4 [:trail 3 1 :asked] dissoc :fault)
              (update-in disk [:saved :trail 3 1 :asked] dissoc :fault)]
             [:question-fault 2 (assoc-in s4 [:trail 2 3 3 :fault] 0) (assoc-in disk [:saved :trail 2 3 3 :fault] 0)]
             [:question-text 0 (assoc-in s4 [:trail 0 1 :asked :unjudged 1] ["alpha" 1])
              (assoc-in disk [:questions 0 :pairs 1] ["alpha" 1])]
             [:question-pair-twice 0 (assoc-in s4 [:trail 0 1 :asked :unjudged 1] (q-keys 0))
              (assoc-in disk [:questions 0 :pairs 1] (q-keys 0))]
             [:question-place 2 (assoc-in s4 [:trail 2 2] :not-listed) (assoc-in disk [:saved :trail 2 2] :not-listed)]
             [:question-on-fits 0 (assoc-in s4 [:trail 0 2] :fits) (assoc-in disk [:saved :trail 0 2] :fits)]]]
      (testing reason
        (is (= {:mission-id "a" :refusal reason :entry entry} (store/encode "a" saved [])))
        (is (= {:file "a.edn" :refusal reason :entry entry} (decode-disk disk-value)))))
    ;; A FitQuestion inside a rejected fit note and on a typing entry.
    (let [fit (assoc (get-in s1 [:trail 0 1]) :asked (stamp-of (get-in s1 [:trail 0])))
          misplaced (assoc s1 :trail [[:rejected q-action :not-listed [:fit fit :does-not]]])]
      (is (= :question-place (:refusal (store/encode "a" misplaced [])))))
    ;; No stamp at all is accepted, also on a none-fits.
    (is (string? (encode "a" (update-in s4 [:trail 3 1] dissoc :asked))))))

(deftest each-question-refusal-on-disk
  (let [{:keys [s4]} (q-history)
        disk (disk-of (encode "a" s4))
        k q-keys]
    (doseq [[reason place disk-value]
            [[:question-number {:entry 0} (assoc-in disk [:saved :trail 0 1 :asked :list] 9)]
             [:question-number {:question 1} (assoc-in disk [:questions 1 :of] 5)]
             [:question-number {:entry 0} (-> disk (dissoc :questions) (assoc-in [:saved :trail 0 1 :asked] {:list 0 :fault nil})
                                              (assoc-in [:saved :trail 1 1 :asked] {:list 0 :fault nil})
                                              (assoc-in [:saved :trail 2 3 3] {:list 0 :fault nil})
                                              (assoc-in [:saved :trail 3 1 :asked] {:list 0 :fault nil}))]
             [:question-form {:entry 0} (assoc-in disk [:saved :trail 0 1 :asked] {:unjudged k :fault nil})]
             [:question-position {:question 2} (assoc-in disk [:questions 2 :without] [0 7])]
             [:question-order {:question 2} (assoc-in disk [:questions 2 :without] [1 0])]
             [:question-order {:question 2} (assoc-in disk [:questions 2 :without] [0 0])]
             [:question-base {:question 2} (assoc-in disk [:questions 2] {:of 1 :without [0]})]
             [:question-list-twice {:question 2} (assoc-in disk [:questions 2] {:of 0 :without []})]
             [:question-list-twice {:question 3} (update disk :questions conj {:pairs k})]
             [:question-unused {:question 3} (update disk :questions conj {:pairs [["other" "other-v1"]]})]
             [:questions {:question 1} (assoc-in disk [:questions 1] {:of 0})]]]
      (testing reason
        (is (= (merge {:file "a.edn" :refusal reason} place) (decode-disk disk-value)))))
    (is (= {:file "a.edn" :refusal :questions} (decode-disk (assoc disk :questions []))))
    (is (= {:file "a.edn" :refusal :envelope} (decode-disk (assoc disk :extra 1))))))

(deftest stamped-fault-is-the-latest-statement-fault-before-the-entry
  ;; SituatedRetyping.faultEpoch: the latest fill of this row and text
  ;; whose diagnosis is a fault in the statement.
  (let [view replacement/view
        twice (lifecycle/apply view replacement/failed local/fill
                               (replacement/failure "proposal" "second work" :statement))
        id (get-in twice [:mission :entry :id])
        none (peek (:trail (lifecycle/apply local/view example/fresh q-action local/none-answer)))
        asked (retype/asked view twice "initial")
        stamped (fn [entry] (assoc twice :trail (conj (:trail twice) entry)))
        here (assoc-in none [1 :asked] asked)
        other-text (assoc-in (assoc-in none [1 :text-hash] "new bytes") [1 :asked] (assoc asked :fault nil))
        text (store/encode id (stamped here) [])]
    (is (= [3 4] (filterv (fn [i] (= :fill (get-in twice [:trail i 0]))) (range (count (:trail twice))))))
    (is (= 4 (:fault asked)))
    ;; Both listed patterns were judged before the fault: nothing unjudged.
    (is (= [] (:unjudged asked)))
    (is (= [{:pairs []}] (:questions (disk-of text))))
    (is (string? text))
    (is (= (stamped here) (:saved (store/decode (str id ".edn") text))))
    (doseq [fault [3 nil 5 "4"]]
      (is (= {:mission-id id :refusal :question-fault :entry 5}
             (store/encode id (stamped (assoc-in here [1 :asked :fault] fault)) []))))
    (is (string? (store/encode id (stamped other-text) [])))
    (is (= {:mission-id id :refusal :question-fault :entry 5}
           (store/encode id (stamped (assoc-in other-text [1 :asked :fault] 4)) [])))))

(deftest stamps-and-split-histories-in-one-file
  ;; A split history keeps the trail length of its original, not entries,
  ;; so the stamps its original holds are those of the trail, written once
  ;; there, and put back before the history is rebuilt.
  (let [{:keys [s4]} (q-history)
        divided (:saved (split/split-row {:saved s4} (assoc fixture/plan :parent (get-in s4 [:mission :rows 0]))))
        text (encode "a" divided)
        disk (disk-of text)
        back (:saved (store/decode "a.edn" text))]
    ;; The fixture's ballots refuse the split on this parent; the history
    ;; is kept all the same.
    (is (= [false] (mapv :accepted (:splits divided))))
    (is (= (:trail s4) (get-in divided [:splits 0 :original :trail])))
    (is (= {:mission (:mission s4) :trail-count 4} (get-in disk [:saved :splits 0 :original])))
    (is (= [{:pairs q-keys} {:of 0 :without [0]} {:of 0 :without [0 1]}] (:questions disk)))
    (is (= divided back))
    (is (= (mapv stamp-of (:trail s4)) (mapv stamp-of (get-in back [:splits 0 :original :trail]))))))
