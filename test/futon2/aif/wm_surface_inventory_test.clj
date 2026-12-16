(ns futon2.aif.wm-surface-inventory-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm-surface-inventory :as inventory]))

(deftest transitive-closure-is-bounded-by-the-entrypoint
  (let [graph {'wm.entry '#{wm.a wm.b}
               'wm.a '#{wm.c}
               'wm.b '#{wm.c external.lib}
               'wm.c #{}
               'unrelated '#{wm.entry}}]
    (is (= '#{wm.entry wm.a wm.b wm.c external.lib}
           (inventory/transitive-closure graph 'wm.entry)))
    (is (not (contains? (inventory/transitive-closure graph 'wm.entry)
                        'unrelated)))))

(deftest source-reader-pins-static-dependencies-and-reports-dynamic-resolution
  (let [root (.toFile (java.nio.file.Files/createTempDirectory
                       "wm-surface" (make-array java.nio.file.attribute.FileAttribute 0)))
        source (java.io.File. root "src/wm/entry.clj")]
    (.mkdirs (.getParentFile source))
    (spit source
          "(ns wm.entry (:require [wm.a :as a]))\n(defn later [x] (requiring-resolve x))\n")
    (let [row (inventory/source-info root source)]
      (is (= 'wm.entry (:namespace row)))
      (is (= '#{wm.a} (:dependencies row)))
      (is (re-matches #"[0-9a-f]{64}" (:sha256 row)))
      (is (= 'requiring-resolve (get-in row [:dynamic-sites 0 :head]))))))

(deftest dynamic-resolution-is-not-treated-as-complete
  (testing "a plausible dynamic target must remain an explicit residual"
    (let [forms '((defn choose [x] (require x)))
          sites (inventory/find-dynamic-sites forms)]
      (is (= 'require (get-in sites [0 :head])))
      (is (= 1 (count sites))))))

(deftest dynamic-sites-require-an-explicit-authority-shape
  (let [fixed (inventory/classify-dynamic-site
               {:namespace 'wm.x :head 'requiring-resolve
                :source "(requiring-resolve 'wm.target/run)"})
        patch (inventory/classify-dynamic-site
               {:namespace 'futon2.aif.full-loop-runtime :head 'ns-resolve
                :source "(ns-resolve n v)"})
        unknown (inventory/classify-dynamic-site
                 {:namespace 'wm.x :head 'requiring-resolve
                  :source "(requiring-resolve user-input)"})]
    (is (= :fixed-symbol (:classification fixed)))
    (is (= 'wm.target/run (:target fixed)))
    (is (= :reviewed-patch-descriptor (:classification patch)))
    (is (= :unclassified (:classification unknown)))
    (is (false? (:all-classified?
                 (inventory/classify-dynamic-sites [fixed unknown]))))))
