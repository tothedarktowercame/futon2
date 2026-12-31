(ns futon2.aif.wm.saved-store-test
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-click :as lifecycle]
            [futon2.aif.wm.lifecycle-click-test :as local]
            [futon2.aif.wm.saved-store :as store]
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

(defn- work [saved]
  (let [id (get-in saved [:mission :entry :id])]
    {:record {:kind :work :id id :after saved} :store {id saved}}))

(defn- bytes-of [^Path path]
  (vec (Files/readAllBytes path)))

(defn- names-in [^Path dir]
  (set (map str (.list (.toFile dir)))))

(deftest three-clicks-resume-from-disk
  (with-directory
    (fn [dir]
      (let [peer (assoc-in example/fresh [:mission :entry :id] "b")
            path (.resolve dir "b.edn")]
        (write-text dir "b.edn" (str (store/encode "b" peer) "\n"))
        (let [original (bytes-of path)
              first-read (:saved (store/read-store dir))]
          (is (= example/fresh (:saved (lifecycle/resume example/x "a" (get first-read "a")))))
          (loop [memory {"b" peer} verdicts [example/fit-reply example/v1 example/v2]]
            (when-let [verdict (first verdicts)]
              (let [disk (:saved (store/read-store dir))
                    expected (whole/click (assoc example/input :saved memory) (constantly verdict) 1)
                    actual (whole/click (assoc example/input :saved disk) (constantly verdict) 1)]
                (is (= memory disk))
                (is (= (:record expected) (:record actual)))
                (is (= (:store expected) (:store actual)))
                (is (= {:status :written :file "a.edn"} (store/write! dir disk (work (get-in actual [:record :trace :last])))))
                (is (= original (bytes-of path)))
                (let [read-back (:saved (store/read-store dir))]
                  (is (= (:store expected) read-back))
                  (is (vector? (get-in read-back ["a" :trail])))
                  (is (= (lifecycle/typing-belief (get memory "a" example/fresh) "initial")
                         (lifecycle/typing-belief (get disk "a" example/fresh) "initial")))
                  (recur (:store expected) (next verdicts)))))))))))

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
            text (store/encode id two-rows)]
        (is (string? text))
        (is (= two-rows (store/decode filename text)))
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
        text (str/replace (store/encode id two-rows) ":id \"other\"" ":id \"initial\"")]
    (is (= {:mission-id id :refusal :row-ids} (store/encode id saved)))
    (is (= {:file (str id ".edn") :refusal :row-ids} (store/decode (str id ".edn") text)))))

(deftest printer-settings-do-not-change-text
  (let [saved (assoc two-rows :extra (with-meta {:future/title "text"} {:note "hidden"}))
        ordinary (store/encode id saved)]
    (is (string? ordinary))
    (is (= ordinary
           (binding [*print-length* 1 *print-level* 1 *print-meta* true
                     *print-namespace-maps* true *print-dup* true *print-readably* false]
             (store/encode id saved))))))

(deftest encode-refuses-lossy-values
  (doseq [value [identity (seq [1 2]) (float 1.5) (str (char 0xd800))]]
    (is (= {:mission-id id :refusal :round-trip}
           (store/encode id (update two-rows :trail conj [:extra value])))))
  (is (= :entry-id (:refusal (store/encode "wrong" two-rows))))
  (is (= :trail (:refusal (store/encode id (update two-rows :trail seq))))))

(deftest filename-boundaries
  (doseq [bad [nil 1 "" ".hidden" "a/b" "a\\b" (str "a" (char 0))
               (str (apply str (repeat 83 "象")) "abc")]]
    (is (= {:mission-id bad :refusal :mission-id}
           (store/encode bad (assoc-in two-rows [:mission :entry :id] bad)))))
  (let [limit (str (apply str (repeat 83 "象")) "ab")]
    (is (string? (store/encode limit (assoc-in two-rows [:mission :entry :id] limit))))))

(deftest absent-directory-and-ignored-names
  (with-directory
    (fn [dir]
      (let [absent (.resolve dir "absent")]
        (is (= {:saved {} :ignored []} (store/read-store absent)))
        (is (not (.exists (.toFile absent)))))
      (doseq [name [".hidden.edn" ".temp" "notes.txt" "other" "old.EDN"]]
        (write-text dir name "broken"))
      (is (= {:saved {} :ignored ["notes.txt" "old.EDN" "other"]} (store/read-store dir))))))

(deftest unreadable-entry-is-a-failure
  (with-directory
    (fn [dir]
      (Files/createDirectory (.resolve dir "a.edn") (make-array FileAttribute 0))
      (is (= [{:file "a.edn" :refusal :read}] (:failures (store/read-store dir)))))))

(defn- envelope [saved]
  (pr-str {:form :wm/saved-mission-provisional-1 :mission-id "a" :saved saved}))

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
                              [:form (str/replace good "provisional-1" "provisional-2")]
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
      (write-text dir "a.edn" (store/encode "a" example/fresh))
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
        (write-text dir "a.edn" (str (store/encode "a" example/typed) "\n"))
        (Files/setLastModifiedTime path (FileTime/fromMillis 1000000))
        (let [before (bytes-of path)
              time (Files/getLastModifiedTime path options)
              previous (:saved (store/read-store dir))]
          (is (= {:status :unchanged :file "a.edn"} (store/write! dir previous (work example/typed))))
          (is (= before (bytes-of path)))
          (is (= time (Files/getLastModifiedTime path options))))))))

(defn- refused [check saved]
  {:status :refused :file "a.edn" :refusal check :unsaved saved})

(deftest compare-only-the-chosen-entry
  (with-directory
    (fn [dir]
      (let [peer (assoc-in example/typed [:mission :entry :id] "b")
            previous (:saved (store/read-store dir))]
        (is (= :written (:status (store/write! dir previous (work peer)))))
        (is (= :written (:status (store/write! dir previous (work example/typed)))))
        (is (= {"a" example/typed "b" peer} (:saved (store/read-store dir))))))))

(deftest stale-damaged-and-disappeared
  (with-directory
    (fn [dir]
      (let [path (.resolve dir "a.edn")
            next-step (work example/filled)]
        (store/write! dir {} (work example/typed))
        (let [previous (:saved (store/read-store dir))]
          (is (= (refused :stale example/filled) (store/write! dir {} next-step)))
          (is (= (refused :stale example/typed) (store/write! dir {} (work example/typed))))
          (is (= previous (:saved (store/read-store dir))))
          (write-text dir "a.edn" (store/encode "a" example/fresh))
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
        (is (= (refused :stale l) (store/write! dir {"a" l} (work l))))
        (is (= :written (:status (store/write! dir {"a" v} (work l)))))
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
      (let [previous (:saved (store/read-store dir))
            names (names-in dir)
            original @#'store/write-temp!
            fail (fn [temp text]
                   (original temp text)
                   (throw (IOException. "after force")))]
        (with-redefs-fn {#'store/write-temp! fail}
          #(is (= (refused :write example/filled)
                  (store/write! dir previous (work example/filled)))))
        (is (= previous (:saved (store/read-store dir))))
        (is (= names (names-in dir)))
        (is (= "other writer" (slurp (.toFile (.resolve dir ".other.tmp")))))))))

(deftest corrupt-temporary-file-is-never-published
  (with-directory
    (fn [dir]
      (store/write! dir {} (work example/typed))
      (let [previous (:saved (store/read-store dir))
            saved (assoc example/filled :future [1 2])
            altered (assoc saved :future '(1 2))
            original @#'store/write-temp!
            corrupt (fn [^Path temp text]
                      (original temp text)
                      (spit (.toFile temp) (store/encode "a" altered) :encoding "UTF-8"))]
        (is (= saved altered))
        (with-redefs-fn {#'store/write-temp! corrupt}
          #(is (= (refused :read-back saved) (store/write! dir previous (work saved)))))
        (is (= previous (:saved (store/read-store dir))))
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
            previous (:saved (store/read-store dir))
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
            previous (:saved (store/read-store dir))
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
            memory (:store first-click)
            before (get memory "a")]
        (is (= {:status :written :file "a.edn"} (store/write! dir {} (work before))))
        (let [disk (:saved (read-in-second-jvm dir))
              state (get disk "a")
              note (get-in state [:trail 0 1])
              row (get-in state [:mission :rows 0])
              view ((:view example/input) "a")
              rebuilt (lifecycle/rebuild note row)
              third (assoc rebuilt :judge "third-seat")
              verdict [:typing third (:statement note) "third-receipt" :adequate #{}]
              expected (whole/click (assoc example/input :saved memory) (constantly verdict) 1)
              actual (whole/click (assoc example/input :saved disk) (constantly verdict) 1)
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
          (is (= "third-seat" (get-in after [:trail 1 1 :observation :evidence :judge])))
          (is (= {:status :written :file "a.edn"} (store/write! dir disk (work after))))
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
            failure {:file "a.edn" :refusal :fit-judgment}
            path (.resolve dir "a.edn")]
        (doseq [state [missing malformed]]
          (is (= {:mission-id "a" :refusal :fit-judgment} (store/encode "a" state)))
          (is (= (refused :fit-judgment state) (store/write! dir {} (work state))))
          (write-text dir "a.edn" (envelope state))
          (let [bytes (bytes-of path)]
            (is (= failure (store/decode "a.edn" (envelope state))))
            (is (= {:refusal :saved-store :failures [failure] :ignored []} (store/read-store dir)))
            (is (= (refused :fit-judgment example/fitted) (store/write! dir {} (work example/fitted))))
            (is (= bytes (bytes-of path)))))))))

(deftest typing-requires-omissions-and-the-stated-verdict
  (with-directory
    (fn [dir]
      (let [entry (peek (:trail example/typed))
            path (.resolve dir "a.edn")
            failure {:file "a.edn" :refusal :typing-omissions}]
        (is (= [#{} :adequate #{} #{}] (subvec entry 2)))
        (doseq [bad [(subvec entry 0 2) (subvec entry 0 4) (pop entry) (conj entry :extra)
                     (assoc entry 4 []) (assoc entry 4 nil) (assoc entry 5 []) (assoc entry 5 nil)
                     (apply list entry) (assoc entry 2 []) (assoc entry 2 nil)
                     (assoc entry 3 :unknown) (assoc entry 3 nil)]]
          (let [state (update example/typed :trail conj bad)]
            (is (= {:mission-id "a" :refusal :typing-omissions} (store/encode "a" state)))
            (is (= (refused :typing-omissions state) (store/write! dir {} (work state))))
            (write-text dir "a.edn" (envelope state))
            (let [bytes (bytes-of path)]
              (is (= failure (store/decode "a.edn" (envelope state))))
              (is (= {:refusal :saved-store :failures [failure] :ignored []} (store/read-store dir)))
              (is (= (refused :typing-omissions example/typed) (store/write! dir {} (work example/typed))))
              (is (= bytes (bytes-of path))))))
        (let [different (-> example/typed
                            (assoc-in [:trail 1 2] #{false})
                            (assoc-in [:trail 1 4] #{:missing})
                            (assoc-in [:trail 1 5] #{:given}))
              old (update example/typed :trail conj (subvec entry 0 2))]
          (is (= different (store/decode "a.edn" (store/encode "a" different))))
          (is (= :fit-judgment (:refusal (store/encode "a" (update-in old [:trail 0 1] dissoc :judgment)))))
          (is (= :fill-assumptions (:refusal (store/encode "a" (update old :trail conj [:fill]))))))))))

(deftest fills-require-an-explicit-vector-of-strings-on-read-and-write
  (with-directory
    (fn [dir]
      (let [entry (peek (:trail example/filled))
            path (.resolve dir "a.edn")
            failure {:file "a.edn" :refusal :fill-assumptions}]
        (is (= [] (nth entry 5)))
        (doseq [bad [(pop entry) (assoc entry 5 nil) (assoc entry 5 "A1")
                     (assoc entry 5 '("A1")) (assoc entry 5 ["A1" :A5])]]
          (let [state (update example/filled :trail conj bad)]
            (is (= {:mission-id "a" :refusal :fill-assumptions} (store/encode "a" state)))
            (is (= (refused :fill-assumptions state) (store/write! dir {} (work state))))
            (write-text dir "a.edn" (envelope state))
            (let [bytes (bytes-of path)]
              (is (= failure (store/decode "a.edn" (envelope state))))
              (is (= {:refusal :saved-store :failures [failure] :ignored []} (store/read-store dir)))
              (is (= (refused :fill-assumptions example/filled) (store/write! dir {} (work example/filled))))
              (is (= bytes (bytes-of path))))))))))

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
        (is (= state (store/decode "a.edn" (store/encode "a" state))))
        (is (= {:status :written :file "a.edn"} (store/write! dir {} (work state))))
        (is (= {"a" state} (:saved (read-in-second-jvm dir))))
        (doseq [trail [[[:other] entry] [entry entry] [(conj entry :extra)] [(list :conditions judged)]
                       [[:conditions (assoc-in judged [:conditions 1 :ticked] true)]]
                       [[:conditions (assoc judged :judge (:lister judged))]]
                       [[:conditions (dissoc judged :receipt)]]]]
          (let [bad (assoc state :trail trail)]
            (is (= {:mission-id "a" :refusal :conditions} (store/encode "a" bad)))
            (is (= (refused :conditions bad) (store/write! dir {"a" state} (work bad))))
            (is (= failure (store/decode "a.edn" (envelope bad))))
            (write-text dir "a.edn" (envelope bad))
            (is (= {:refusal :saved-store :failures [failure] :ignored []} (store/read-store dir)))
            (is (= (refused :conditions state) (store/write! dir {} (work state))))))))))
