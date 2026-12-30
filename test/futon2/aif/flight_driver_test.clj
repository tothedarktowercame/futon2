(ns futon2.aif.flight-driver-test
  "Read-only inspection of an operator-supplied target."
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.flight-driver :as fd]
            [futon2.aif.flight-runner :as fr]
            [futon2.aif.mission-criteria :as criteria]
            [futon2.aif.full-loop-runner :as runner]
            [futon2.aif.observation-checks :as checks])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(def mission-text (slurp "test/fixtures/mission-criteria/M-futon-seams@futon3c-20959e4f.md"))
(def lifecycle-text (slurp "test/fixtures/mission-criteria/M-futon-seams-lifecycle@futon3c-d74a7c5a.edn"))
(def argue :exit/hac75428b9c97)
(def document :exit/h54d16050a9dc)

(defn- store [] (.getCanonicalPath (.toFile (Files/createTempDirectory "driver-store" (make-array FileAttribute 0)))))

(defn- fixture-opts []
  {:chosen-target "M-futon-seams" :seat "kimi-6" :repo "futon3c" :path "holes/missions/M-futon-seams.md"
   :lifecycle-path "holes/labs/M-futon-seams/lifecycle.edn" :store (store) :id "flight-test"
   :read-text (fn [_ _ path] (if (str/ends-with? path ".edn") lifecycle-text mission-text))
   :observe #(checks/decl-present? mission-text (:decl %))
   :sources {:beta-by-context {:WM {:beta 1}}}})

(deftest the-plan-for-the-first-flight
  (let [p (fd/plan (fixture-opts))]
    (is (= "M-futon-seams" (:requisition p)))
    (is (= "kimi-6" (:answering-seat p)))
    (is (= 6 (count (get-in p [:wants :in-view]))))
    (is (= {"MAP" true "DERIVE" true "ARGUE" false "VERIFY" true "INSTANTIATE" true "DOCUMENT" false}
           (into {} (map (juxt :phase :met?) (get-in p [:wants :in-view])))))
    (is (= [:HEAD :IDENTIFY] (mapv :phase (get-in p [:wants :out-of-view]))))
    (is (= [argue document] (:open-wants p)))
    (is (= [argue document] (mapv :want (:requests-it-would-issue p))))
    (is (= [] (:constraints p)) "the retracted edge is not read")
    (is (= :computed (get-in p [:horizon :authority :source])))
    (is (false? (:run? p)))))

(deftest kimi-1-and-missing-arguments-refuse
  (is (thrown-with-msg? clojure.lang.ExceptionInfo #"claude-1's delegate"
                        (fd/main* ["--chosen-target" "M-futon-seams" "--seat" "kimi-1" "--repo" "futon3c" "--path" "p"]
                                  {:load-sources (constantly {})})))
  (is (thrown-with-msg? clojure.lang.ExceptionInfo #"missing seat"
                        (fd/main* ["--chosen-target" "M-futon-seams" "--repo" "futon3c" "--path" "p"]
                                  {:load-sources (constantly {})}))))

(deftest read-publication-refuses-before-sources-or-seats
  (let [calls (atom [])
        unexpected (fn [& _]
                     (swap! calls conj :called)
                     (throw (ex-info "Unexpected inspection dependency" {:reason :unexpected-call})))
        args ["--chosen-target" "M-futon-seams" "--seat" "kimi-6" "--repo" "futon3c"
              "--path" "holes/missions/M-futon-seams.md" "--store" (store) "--read"]]
    (with-redefs [fr/agency-answer-fn unexpected runner/dispatch! unexpected]
      (is (= :read-publication-removed
             (try (fd/main* args {:load-sources unexpected})
                  (catch clojure.lang.ExceptionInfo e (:reason (ex-data e))))))
      (is (empty? @calls)))))

(deftest inspection-does-not-touch-the-store
  (let [dir (java.io.File. (store))
        before (.lastModified dir)
        args ["--chosen-target" "M-futon-seams" "--seat" "kimi-6" "--repo" "futon3c"
              "--path" "holes/missions/M-futon-seams.md" "--store" (str dir)]]
    (with-redefs [criteria/read-mission (fn [& _] mission-text)
                  fr/agency-answer-fn (fn [& _] (throw (AssertionError.)))
                  runner/dispatch! (fn [& _] (throw (AssertionError.)))]
      (let [result (fd/main* args {:load-sources (constantly {:beta-by-context {:WM {:beta 1}}})})]
        (is (= :operator-supplied (get-in result [:plan :placement :target-source])))
        (is (not (contains? result :read)))
        (is (not (contains? (:plan result) :serving-jvm-displacement)))
        (is (empty? (.listFiles dir)))
        (is (= before (.lastModified dir)))))))

(deftest the-flags-reach-the-plan-and-absences-are-typed
  (let [base ["--chosen-target" "M-futon-seams" "--seat" "kimi-6" "--repo" "futon3c"
              "--path" "holes/missions/M-futon-seams.md" "--store" (store)]
        load {:load-sources (constantly {:beta-by-context {:WM {:beta 1}}})}
        given (:plan (fd/main* (into base ["--checker" "/c/proof2a_check.clj" "--bb" "/usr/bin/bb"
                                           "--library-root" "/lib" "--cascades" "/casc"
                                           "--field-entry" "{:target \"M-futon-seams\" :next-step :read-criteria}"])
                               load))
        bare (:plan (fd/main* base load))]
    (is (= {:checker "/c/proof2a_check.clj" :bb "/usr/bin/bb" :library-root "/lib" :cascades "/casc"
            :field-entry {:target "M-futon-seams" :next-step :read-criteria}}
           (select-keys (:resolved-steps given) [:checker :bb :library-root :cascades :field-entry])))
    (is (= {:checker {:absent :no-wc-checker-configured} :bb {:absent :not-given :runs "bb"}
            :library-root {:absent :not-in-flight-opts} :field-entry {:absent :no-field-entry}
            :cascades {:absent :no-cascades-dir} :quotes {:absent :no-quotes}
            :dispatch-step {:absent :no-dispatch-configured}}
           (select-keys (:resolved-steps bare) [:checker :bb :library-root :field-entry :cascades :quotes :dispatch-step])))
    (is (= :operator-supplied (get-in bare [:placement :target-source])))))


(deftest click-arguments-are-refused-before-loading-sources
  (doseq [args [["M-x"] ["--target" "M-x"] ["--chosen-target" "M-x" "--run"]]]
    (is (thrown-with-msg? clojure.lang.ExceptionInfo #"Unsupported flight argument"
                          (fd/main* args {:load-sources #(throw (AssertionError.))})))))
