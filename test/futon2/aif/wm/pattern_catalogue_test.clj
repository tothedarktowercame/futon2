(ns futon2.aif.wm.pattern-catalogue-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.wm.pattern-catalogue :as catalogue])
  (:import [java.nio.charset StandardCharsets]
           [java.nio.file Files OpenOption]))

(defn- utf8 [text]
  (.getBytes ^String text StandardCharsets/UTF_8))

(def pattern
  (str "@flexiarg sample/one\r\n"
       "@title A\r\n"
       "  + if:  α → β  \r\n"
       "  + HOWEVER:\r\n    no proof yet\r\n"
       "  + because:  a premise\r\n\r\n"
       "    + evidence: 一例\r\n    ! note: still inside\r\n"
       "  + NEXT-STEPS: keep separate\r\n"
       "  + Then:  write it down\r\n"
       "@references other\r\n"))

(deftest four-texts
  (let [p (catalogue/parse "nested/one.flexiarg" (utf8 pattern))]
    (is (= {:id "sample/one" :path "nested/one.flexiarg"
            :if "α → β" :however "no proof yet"
            :because "a premise\r\n\r\n    + evidence: 一例\r\n    ! note: still inside"
            :then "write it down"}
           (dissoc p :hash)))
    (is (re-matches #"[0-9a-f]{64}" (:hash p))))
  (let [text (str "@arg a\n+ IF: one\n! note: outside\n"
                  "+ however: two\n+ because: three\n+ then: four")]
    (is (= {:id "a" :path "a" :if "one" :however "two" :because "three" :then "four"}
           (dissoc (catalogue/parse "a" (utf8 text)) :hash)))))

(deftest byte-identity
  ;; LifecycleFirstFit.question uses the file hash even when the square agrees.
  (let [a (catalogue/parse "a" (utf8 pattern))
        b (catalogue/parse "a" (utf8 (.replace pattern "@title A" "@title B")))]
    (is (= (dissoc a :hash) (dissoc b :hash)))
    (is (not= (:hash a) (:hash b)))))

(deftest unread-reasons
  (doseq [[text reasons]
          [["" [:missing-id [:missing :if 0] [:missing :however 0]
                [:missing :because 0] [:missing :then 0]]]
           [(str pattern "@arg another\n") [[:duplicate-id-lines 2]]]
           [(str pattern "+ IF: second\n") [[:repeated :if 2]]]
           ["@arg x\n+ IF: \n+ HOWEVER: h\n+ BECAUSE: b\n+ THEN: \n"
            [[:empty :if 1] [:empty :then 1]]]
           ["@arg x\n+ IF: one\n+ IF:\n+ HOWEVER: two\n+ HOWEVER: again\n"
            [[:empty :if 2] [:repeated :if 2] [:repeated :however 2]
             [:missing :because 0] [:missing :then 0]]]]]
    (is (= {:path "p" :unread reasons} (catalogue/parse "p" (utf8 text)))))
  (let [bad (byte-array (conj (vec (utf8 pattern)) -1))]
    (is (= {:path "bad" :unread [:invalid-utf8]} (catalogue/parse "bad" bad)))))

(deftest whole-library
  (let [root (.toFile (Files/createTempDirectory "pattern-catalogue"
                       (make-array java.nio.file.attribute.FileAttribute 0)))
        write! (fn [path text]
                 (let [file (io/file root path)]
                   (io/make-parents file)
                   (Files/write (.toPath file) (utf8 text) (make-array OpenOption 0))))]
    (try
      (write! "z/peer.flexiarg" pattern)
      (write! "a.flexiarg" pattern)
      (write! "b.flexiarg" (.replace pattern "sample/one" "sample/b"))
      (write! "z/last.flexiarg" (.replace pattern "sample/one" "sample/last"))
      (write! "bad.flexiarg" "@arg missing\n+ IF: x\n")
      (write! "other.txt" pattern)
      (Files/createSymbolicLink (.toPath (io/file root "lost.flexiarg"))
                                (.toPath (io/file root "missing"))
                                (make-array java.nio.file.attribute.FileAttribute 0))
      (let [{:keys [patterns unread]} (catalogue/read-library root)]
        (is (= ["b.flexiarg" "z/last.flexiarg"] (mapv :path patterns)))
        (is (= [{:path "a.flexiarg" :unread [[:duplicate-id "sample/one" ["z/peer.flexiarg"]]]}
                {:path "bad.flexiarg" :unread [[:missing :however 0] [:missing :because 0]
                                               [:missing :then 0]]}
                {:path "lost.flexiarg" :unread [:read-failed]}
                {:path "z/peer.flexiarg" :unread [[:duplicate-id "sample/one" ["a.flexiarg"]]]}]
               unread))
        (is (= 6 (+ (count patterns) (count unread)))))
      (finally
        (doseq [file (reverse (file-seq root))]
          (io/delete-file file))))))
