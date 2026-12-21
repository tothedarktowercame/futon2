(ns futon2.data-paths-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.data-paths :as data-paths]))

(deftest configured-data-root-follows-explicit-inputs-or-user-home
  (is (= "/explicit/data"
         (data-paths/configured-data-root "/explicit/data" "/srv/code" "/users/rob")))
  (is (= "/srv/code/futon2/data"
         (data-paths/configured-data-root nil "/srv/code" "/users/rob")))
  (is (= "/users/rob/code/futon2/data"
         (data-paths/configured-data-root nil nil "/users/rob")))
  (is (= "/home/joe/code/futon2/data"
         (data-paths/configured-data-root nil nil "/home/joe")))
  (let [data-root (data-paths/configured-data-root nil nil "/users/rob")
        repo-root (.getPath (.getParentFile (java.io.File. data-root)))
        code-root (.getPath (.getParentFile (java.io.File. repo-root)))]
    (is (= "/users/rob/code" code-root))
    (is (= "/users/rob/code/storage/operator-turns/mined-pattern-graph.json"
           (data-paths/local-path
            "/home/joe/code/storage/operator-turns/mined-pattern-graph.json"
            code-root nil)))))

(deftest local-path-relocates-only-canonical-component-prefixes
  (testing "canonical production roots preserve today's paths"
    (is (= "/home/joe/code/futon2/data/x.edn"
           (data-paths/local-path "/home/joe/code/futon2/data/x.edn"
                                  "/home/joe/code" nil))))
  (testing "code and notes roots relocate independently"
    (is (= "/tmp/wm/code/futon2/data/x.edn"
           (data-paths/local-path "/home/joe/code/futon2/data/x.edn"
                                  "/tmp/wm/code" nil)))
    (is (= "/tmp/wm/notes/a/b.edn"
           (data-paths/local-path "/home/joe/notes/a/b.edn"
                                  "/tmp/wm/code" "/tmp/wm/notes"))))
  (testing "matching is component-aware and absolute-only"
    (is (= "/home/joe/codex/x"
           (data-paths/local-path "/home/joe/codex/x" "/tmp/wm/code" nil)))
    (is (= "relative/x"
           (data-paths/local-path "relative/x" "/tmp/wm/code" "/tmp/wm/notes")))))
