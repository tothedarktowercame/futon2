(ns futon2.aif.outer-state-test
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is testing]]
            [futon2.data-paths :as data-paths]
            [futon2.aif.outer-state :as state]))

(def valid-makeup
  {:schema :wm/outer-makeup-v1
   :c-kit {:focused 55/100 :related 35/100 :unrelated 5/100
           :stop-the-line 5/100 :not-yet-evaluated 0}
   :kappa 100
   :state-kit {:ready {:doable 3 :blocked 1}
               :not-ready {:doable 1 :blocked 3}
               :undetermined {:doable 1 :blocked 1}}
   :gain-kit {:none 1 :one 2 :several 3}
   :eta-c 1 :omega-c 9/10
   :eta-state 1 :omega-state 9/10
   :eta-gain 1 :omega-gain 9/10
   :default-reach 1/2})

(defn temp-dir []
  (.toFile (java.nio.file.Files/createTempDirectory
            "outer-state-test" (make-array java.nio.file.attribute.FileAttribute 0))))

(defn write-edn! [file value]
  (spit file (str (pr-str value) "\n"))
  file)

(deftest init-from-kits
  (testing "step 2b: init carries no counts (the kits stay in the makeup)"
    (let [dir (temp-dir)
          makeup (state/load-makeup (write-edn! (io/file dir "makeup.edn") valid-makeup))
          initialized (state/init-state makeup)]
      (is (not (contains? initialized :c)))
      (is (not (contains? initialized :state-counts)))
      (is (not (contains? initialized :gain-counts)))
      (is (= 0 (:click-count initialized))))))

(deftest write-read-round-trip
  (let [dir (temp-dir)
        makeup (state/load-makeup (write-edn! (io/file dir "makeup.edn") valid-makeup))
        path (io/file dir "state.edn")
        expected (assoc (state/init-state makeup) :click-count 4)]
    (state/write-state! path expected)
    (is (= (assoc expected :source :durable) (state/read-state makeup path)))))

(deftest absent-state-is-init
  (let [dir (temp-dir)
        makeup (state/load-makeup (write-edn! (io/file dir "makeup.edn") valid-makeup))]
    (is (= :init (:source (state/read-state makeup (io/file dir "absent.edn")))))))

(deftest changed-makeup-refuses
  (let [dir (temp-dir)
        makeup-file (io/file dir "makeup.edn")
        state-file (io/file dir "state.edn")
        original (state/load-makeup (write-edn! makeup-file valid-makeup))]
    (state/write-state! state-file (state/init-state original))
    (let [changed (state/load-makeup
                   (write-edn! makeup-file (assoc valid-makeup :default-reach 3/4)))]
      (is (= :makeup-changed
             (:kind (ex-data (try (state/read-state changed state-file)
                                  (catch clojure.lang.ExceptionInfo e e)))))))))

(deftest invalid-makeup-refuses
  (let [dir (temp-dir)
        load-kind (fn [value]
                    (:kind (ex-data
                            (try (state/load-makeup
                                  (write-edn! (io/file dir (str (random-uuid) ".edn")) value))
                                 (catch clojure.lang.ExceptionInfo e e)))))]
    (is (= :invalid-makeup (load-kind (assoc valid-makeup :omega-c 0))))
    (is (= :invalid-makeup
           (load-kind (assoc-in valid-makeup [:state-kit :ready :doable] -1))))))

;;; ---------------------------------------------------------------------------
;;; Learned-A/E rate keys (E-kimi-task-584): optional in the makeup; when
;;; present they are validated like the six existing rates.  No default is
;;; supplied anywhere — absent keys leave consumers to throw :missing-rate.
;;; ---------------------------------------------------------------------------

(def learned-rate-keys
  [:a-kappa :a-seed :eta-a :omega-a :eta-e :omega-e :e-seed])

(deftest learned-rate-keys-optional-but-validated
  (let [dir (temp-dir)
        load (fn [value]
               (state/load-makeup
                (write-edn! (io/file dir (str (random-uuid) ".edn")) value)))
        load-kind (fn [value]
                    (:kind (ex-data
                            (try (load value)
                                 (catch clojure.lang.ExceptionInfo e e)))))]
    (testing "absent keys are accepted (the current makeup lacks them)"
      (is (map? (load valid-makeup))))
    (testing "each of the seven keys is refused at 0, negative, and non-number"
      (doseq [k learned-rate-keys
              bad [0 -1 "1"]]
        (is (= :invalid-makeup (load-kind (assoc valid-makeup k bad)))
               (str k " = " (pr-str bad)))))
    (testing "the omega keys are refused above 1"
      (doseq [k [:omega-a :omega-e]]
        (is (= :invalid-makeup (load-kind (assoc valid-makeup k 2)))
               (str k " = 2"))))
    (testing "valid values for all seven keys are accepted"
      (is (map? (load (merge valid-makeup
                             {:a-kappa 1 :a-seed 1/10 :eta-a 1 :omega-a 1
                              :eta-e 1 :omega-e 1 :e-seed 1})))))))

(deftest current-makeup-file-still-loads
  (testing "data/wm-learning/outer-makeup.edn (read, not edited) loads.
    The path is this checkout's file, named explicitly because the :test
    alias redirects data-paths into a test-fixtures directory. The learned-E
    keys were added with their reader (a24bbbd4c, migrated with
    migrate-makeup-pin); the learned-A keys with makeup piece A1 (claude-11,
    2026-12-10), before A threads into the scorer."
    (let [makeup (state/load-makeup (io/file "data/wm-learning/outer-makeup.edn"))]
      (is (map? makeup))
      (is (= {:eta-e 1 :omega-e 9/10 :e-seed 1}
             (select-keys makeup [:eta-e :omega-e :e-seed])))
      (is (= {:a-kappa 100 :a-seed 1 :eta-a 1 :omega-a 9/10}
             (select-keys makeup [:a-kappa :a-seed :eta-a :omega-a]))))))

(deftest failed-write-preserves-previous-state
  (let [dir (temp-dir)
        makeup (state/load-makeup (write-edn! (io/file dir "makeup.edn") valid-makeup))
        path (io/file dir "state.edn")
        before (state/init-state makeup)
        after (assoc before :click-count 1)]
    (state/write-state! path before)
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"injected write failure"
                          (binding [state/*before-state-move*
                                    (fn [_ _] (throw (ex-info "injected write failure" {})))]
                            (state/write-state! path after))))
    (is (= (assoc before :source :durable) (state/read-state makeup path)))))

(deftest default-store-paths-ignore-process-working-directory
  (testing "both defaults stay in the canonical repo from unrelated process roots"
    (doseq [cwd ["/home/joe/code/futon3c" "/tmp"]
            [path expected] [[state/default-makeup-path
                              (data-paths/path "wm-learning" "outer-makeup.edn")]
                             [state/default-state-path
                              (data-paths/path "wm-learning" "outer-state.edn")]]]
      (let [base (java.nio.file.Paths/get cwd (make-array String 0))
            target (java.nio.file.Paths/get path (make-array String 0))]
        (is (.isAbsolute target))
        (is (= expected (str (.normalize (.resolve base target)))))))))
