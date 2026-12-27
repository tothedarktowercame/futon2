(ns futon2.aif.wm.lifecycle-reading-snapshot-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]])
  (:import [java.nio.charset StandardCharsets]
           [java.nio.file Files]
           [java.security MessageDigest]
           [java.util HexFormat]))

(defn- api [sym]
  (requiring-resolve
   (symbol "futon2.aif.wm.lifecycle-reading-snapshot" (name sym))))

(defn- temp-root []
  (let [path (Files/createTempDirectory
              "lifecycle-reading-snapshot"
              (make-array java.nio.file.attribute.FileAttribute 0))]
    (Files/setPosixFilePermissions
     path
     #{java.nio.file.attribute.PosixFilePermission/OWNER_READ
       java.nio.file.attribute.PosixFilePermission/OWNER_WRITE
       java.nio.file.attribute.PosixFilePermission/OWNER_EXECUTE})
    (.toFile path)))

(defn- sha256 [^String text]
  (.formatHex (HexFormat/of)
              (.digest (MessageDigest/getInstance "SHA-256")
                       (.getBytes text StandardCharsets/UTF_8))))

;; Generated independently with prose_to_hole_gate.py:_canonical_digest at
;; futon3c 8365f2bd9644e9a5c4b8f5cc89e0a93b4696f960, not by the Clojure verifier.
(def fixture-receipt
  "c16cf8aab7f8423512504a7f51e9436855b3f02c6789e750fd29526dc09ec016")

(def fixture-bytes
  (str
   "{\"schema\":\"prose-to-hole/2\",\"vocab_version\":\"p2h-v1\",\"subject_id\":\"mission:M-synthetic\",\"observed_at\":\"2026-12-27T00:00:00Z\","
   "\"source\":{\"path\":\"missions/M-synthetic.md\",\"sha256\":\"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa\",\"git_blob\":\"bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb\",\"commit\":\"cccccccccccccccccccccccccccccccccccccccc\",\"encoding\":\"utf-8\",\"newline\":\"lf\",\"provenance\":\"committed\"},"
   "\"adapter\":{\"queue\":\"prose-to-hole\",\"item\":\"synthetic\",\"seat\":\"fixture\",\"job\":\"fixture\",\"model\":\"synthetic\",\"code_rev\":\"dddddddddddddddddddddddddddddddddddddddd\",\"prompt_digest\":\"eeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeeee\",\"raw_result_digest\":\"ffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffffff\"},"
   "\"checker\":{\"gate_sha256\":\"1111111111111111111111111111111111111111111111111111111111111111\",\"gate_commit\":\"2222222222222222222222222222222222222222\",\"hazel_check_sha256\":\"3333333333333333333333333333333333333333333333333333333333333333\",\"verdict\":\"proposal-valid\"},"
   "\"standing\":\"proposed\",\"entry\":{\"subject\":\"synthetic\",\"scope\":\"test\",\"material\":[],\"judgments\":[],\"receipts\":[],\"residuals\":[{\"id\":\"h-typed\",\"residual_key\":\"1111111111111111\"},{\"id\":\"h-untyped\",\"residual_key\":\"2222222222222222\"}]},"
   "\"cites\":{\"h-typed\":{\"path\":\"missions/M-synthetic.md\",\"span\":{\"lines\":[2,3],\"bytes\":[10,20]},\"sha256\":\"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa\",\"excerpt\":\"typed excerpt\",\"reading\":\"typed reading\",\"anchor\":\"Typed\",\"occurrence\":0,\"hole\":\"value-missing\"},\"h-untyped\":{\"path\":\"missions/M-synthetic.md\",\"span\":{\"lines\":[8,8],\"bytes\":[50,60]},\"sha256\":\"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa\",\"excerpt\":\"untyped excerpt\",\"reading\":\"untyped reading\",\"anchor\":\"Untyped\",\"occurrence\":0,\"hole\":\"want-unknown\"}},"
   "\"receipt_digest\":\"" fixture-receipt "\"}"))

(def expected
  {:subject-id "mission:M-synthetic"
   :source {:path "missions/M-synthetic.md"
            :sha256 (apply str (repeat 64 "a"))}})

(deftest retains-exact-v2-bytes-and-projects-reading-and-holes
  (let [root (temp-root)
        retain! (api 'retain!)
        read-back (api 'read-back)
        first-result (retain! root fixture-bytes expected)
        repeated (retain! root fixture-bytes expected)
        current (read-back root (:pointer first-result) expected)]
    (is (= [:retained :created]
           ((juxt :status :disposition) first-result)))
    (is (= (sha256 fixture-bytes) (:content-sha256 first-result)))
    (is (= [:refused :duplicate-publication]
           ((juxt :status :kind) repeated)))
    (is (= fixture-bytes (:record-bytes current)))
    (is (= {:source (:source expected)
            :content-hash (get-in expected [:source :sha256])
            :receipt-hash fixture-receipt}
           (:reading current)))
    (is (= [{:id "h-typed" :span {"lines" [2 3] "bytes" [10 20]} :anchor "Typed"
             :excerpt "typed excerpt" :typing-state :typed}
            {:id "h-untyped" :span {"lines" [8 8] "bytes" [50 60]} :anchor "Untyped"
             :excerpt "untyped excerpt" :typing-state :untyped}]
           (:holes current)))
    (is (= 1 (count (.listFiles (io/file root "objects")))))))

(deftest stale-subject-path-and-receipt-refuse-distinctly
  (let [root (temp-root) retain! (api 'retain!)]
    (is (= [:refused :stale-reading]
           ((juxt :status :kind)
            (retain! root fixture-bytes
                     (assoc-in expected [:source :sha256] (apply str (repeat 64 "9")))))))
    (is (= [:refused :subject-mismatch]
           ((juxt :status :kind)
            (retain! root fixture-bytes (assoc expected :subject-id "mission:M-other")))))
    (is (= [:refused :path-mismatch]
           ((juxt :status :kind)
            (retain! root fixture-bytes
                     (assoc-in expected [:source :path] "missions/M-other.md")))))
    (is (= [:refused :receipt-mismatch]
           ((juxt :status :kind)
            (retain! root
                     (.replace fixture-bytes fixture-receipt (apply str (repeat 64 "0")))
                     expected))))))

(deftest missing-and-malformed-inputs-have-typed-reasons
  (let [root (temp-root) retain! (api 'retain!)]
    (is (= [:refused :absent-reading]
           ((juxt :status :kind) (retain! root :absent expected))))
    (is (= [:refused :v1-only-reading]
           ((juxt :status :kind) (retain! root :v1-only expected))))
    (is (= [:refused :malformed-reading]
           ((juxt :status :kind) (retain! root "{" expected))))
    (is (= [:refused :unknown-reading-schema]
           ((juxt :status :kind)
            (retain! root (.replace fixture-bytes "prose-to-hole/2" "other/1") expected))))))

(deftest invalid-private-root-refuses-before-writing
  (is (= [:refused :invalid-private-root]
         ((juxt :status :kind) ((api 'retain!) nil fixture-bytes expected)))))
