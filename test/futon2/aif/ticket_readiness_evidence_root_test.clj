(ns futon2.aif.ticket-readiness-evidence-root-test
  "The readiness refresh's proposal writes its evidence pins under the data
  root; the code root is only read."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.interpretation-request :as request]
            [futon2.aif.mission-registry :as registry]
            [futon2.data-paths :as data-paths])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(defn- temp-dir [prefix]
  (.toFile (Files/createTempDirectory prefix (make-array FileAttribute 0))))

(defn- files-under [root]
  (set (map #(.getCanonicalPath %) (file-seq (io/file root)))))

(defn- read-only! [root]
  (doseq [f (file-seq (io/file root))] (.setWritable f false false))
  root)

(defn- writable! [root]
  (doseq [f (file-seq (io/file root))] (.setWritable f true false)))

(defn- code-root-fixture
  "A code root holding the ticket document and the retriever files the
  request reads; made read-only, as ~/code is."
  []
  (let [root (temp-dir "readiness-code-root")
        ticket (io/file root "T-fixture.md")
        code (io/file root "retriever.py")
        index (io/file root "index.json")]
    (spit ticket (str "# T-fixture\n## Problem\nThe gate ignores an error.\n"
                      "## Evidence\nProbe reproduced it.\n"))
    (spit code "# retriever fixture")
    (spit index "[]")
    {:root (read-only! root)
     :entry {:id "T-fixture" :path (.getCanonicalPath ticket)}
     :specs (mapv #(assoc % :implementation (.getCanonicalPath code)
                            :index (.getCanonicalPath index))
                  request/retrievers)}))

(defn- prepare-fn
  "Production's readiness prepare-fn, with the registry and the retriever
  stood in by fixtures that only read CODE-ROOT."
  [{:keys [root entry specs]} manifest-path f]
  (with-redefs [registry/default-code-root (.getCanonicalPath root)
                registry/ticket-entry (fn [_] entry)
                request/retrievers specs
                request/revision (constantly "fixture-revision")
                request/library-paths (constantly [])
                request/python-retrieve! (constantly [])]
    (f (:prepare-fn (runtime/ticket-readiness-refresh-config
                     {:ticket-readiness-manifest-path manifest-path})))))

(deftest readiness-proposal-pins-go-under-the-data-root-not-the-code-root
  (let [code (code-root-fixture)
        data-root (temp-dir "readiness-data-root")
        before (files-under (:root code))]
    (try
      (binding [data-paths/*data-root* (.getCanonicalPath data-root)]
        (let [proposal (prepare-fn code (data-paths/path "wm-ticket-readiness" "manifest.edn")
                                   #(% {:id "T-fixture"}))
              evidence (io/file (data-paths/path "wm-ticket-readiness" "evidence"))]
          (is (= "T-fixture" (get-in proposal [:target :id])))
          (testing "the pins are under the data root"
            (is (.isDirectory evidence))
            (is (seq (filter #(.isFile %) (file-seq evidence)))))
          (testing "nothing new under the read-only code root"
            (is (= before (files-under (:root code)))))))
      (finally (writable! (:root code))))))

(deftest an-unwritable-evidence-root-refuses-typed-with-its-path
  (let [code (code-root-fixture)
        data-root (read-only! (temp-dir "readiness-data-root-ro"))]
    (try
      (binding [data-paths/*data-root* (.getCanonicalPath data-root)]
        (let [expected (.getAbsolutePath
                        (io/file (data-paths/path "wm-ticket-readiness" "evidence")))
              refusal (try (prepare-fn code (data-paths/path "wm-ticket-readiness" "manifest.edn")
                                       #(% {:id "T-fixture"}))
                           nil
                           (catch clojure.lang.ExceptionInfo e (ex-data e)))]
          (is (= :interpretation/evidence-root-unwritable
                 (:interpretation/refusal refusal)))
          (is (= expected (:path refusal)))))
      (finally (writable! data-root) (writable! (:root code))))))
