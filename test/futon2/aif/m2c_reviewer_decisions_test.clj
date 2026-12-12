(ns futon2.aif.m2c-reviewer-decisions-test
  "Live pin: run fd615a2a, author job2583 and reviewer job2585. Raw replies
  are verbatim; the patch loader, the retry port and the canonical
  repository the delivery gate inspects are fixtures."
  (:require [clojure.edn :as edn]
            [clojure.java.io :as io]
            [clojure.java.shell :as shell]
            [clojure.string :as str]
            [clojure.test :refer [deftest is]]
            [futon2.aif.full-loop-runtime :as runtime]
            [futon2.aif.handoff-contract :as handoff]
            [futon2.aif.load-identity :as load-identity]
            [futon2.aif.wm.cascade-patch-delivery :as patch-delivery]
            [futon2.aif.wm.open-cascade-resume :as resume]))

(def requisition (edn/read-string (slurp "test/resources/m2c/requisition.edn")))
(def author-reply (slurp "test/resources/m2c/author-reply.txt"))
(def reviewer-reply (slurp "test/resources/m2c/reviewer-reply.txt"))
(defn envelope [text] {:state "done" :result text})

;; The author reply names the fc7356769 bytes of req_f7374bcce.clj (sha256
;; daf082eb...), checked in beside the replies. Since 8d0e24dca (10-26) no
;; checkout holds them, and since 329b280ac (10-29) the reviewer is
;; contacted only after check-delivery finds the reviewed bytes committed on
;; the canonical HEAD and served from there. The fixture canonical repository
;; is a temporary git repository committing SOURCE at the authored path;
;; check-delivery runs unchanged against it.
(def authored-path "src/futon2/aif/wm/authored/req_f7374bcce.clj")
(def authored-resource "futon2/aif/wm/authored/req_f7374bcce.clj")
(def reviewed-source (io/file "test/resources/m2c/req_f7374bcce-fc7356769.clj.txt"))

(defn- temp-dir [prefix]
  (.getCanonicalFile
   (.toFile (java.nio.file.Files/createTempDirectory
             prefix (make-array java.nio.file.attribute.FileAttribute 0)))))

(defn canonical-fixture [source]
  (let [root (temp-dir "m2c-canonical-")
        file (io/file root authored-path)
        git (fn [& args]
              (let [r (apply shell/sh "git" "-C" (str root)
                             "-c" "user.name=m2c-fixture" "-c" "user.email=fixture@invalid"
                             "-c" "core.hooksPath=/dev/null" args)]
                (when-not (zero? (:exit r)) (throw (ex-info "fixture git failed" r)))))]
    (io/make-parents file)
    (io/copy source file)
    (git "init" "-q")
    (git "add" authored-path)
    (git "commit" "-q" "-m" "m2c canonical fixture")
    {:root (str root)
     :resource-fn (fn [name] (when (= name authored-resource) (.toURL (.toURI file))))}))

(defn fixture-loader
  "Evaluate the reviewed bytes under a fixture namespace name, so the
  product is the authored decisions function and the test JVM's own
  req-f7374bcce namespace is not replaced. Like the production
  patch-loader, refuse a descriptor whose digest is not the loaded bytes'."
  [{:keys [source-digest]}]
  (let [loaded-digest (load-identity/sha256 (load-identity/read-bytes reviewed-source))
        _ (when-not (= source-digest loaded-digest)
            (throw (ex-info "reviewed patch source digest does not match loaded source"
                            {:kind :patch-source-digest-mismatch
                             :expected source-digest :loaded loaded-digest})))
        fixture-ns "futon2.aif.wm.authored.req-f7374bcce-m2c-fixture"
        file (io/file (temp-dir "m2c-loader-") "authored.clj")]
    (spit file (str/replace-first (slurp reviewed-source)
                                  "(ns futon2.aif.wm.authored.req-f7374bcce\n"
                                  (str "(ns " fixture-ns "\n")))
    (load-file (str file))
    @(ns-resolve (symbol fixture-ns) 'decisions)))

(defn exercise
  ([reviewer-response] (exercise reviewer-response reviewed-source))
  ([reviewer-response canonical-source]
  (let [validation (atom nil)
        {:keys [root resource-fn]} (canonical-fixture canonical-source)
        check-delivery patch-delivery/check-delivery
        validate resume/validate-answer
        error (assoc (select-keys requisition [:cascade-digest :phase :holes])
                     :kind :wm/open-cascade-execution-error
                     :attempts []
                     ;; Since 352781dbb (10-29) only a :cascade-ready retry
                     ;; resumes; anything else stays held as incomplete.
                     :resume-port {:retry (fn [ctx]
                                            {:status :cascade-ready
                                             :cascade-digest (:cascade-digest ctx)})})
        handler (runtime/open-cascade-resume-handler
                 {:author "zai-2" :reviewer "zai-3"
                  :open-cascade-author-answer-fn (fn [_] (envelope author-reply))
                  :open-cascade-reviewer-answer-fn (fn [_] reviewer-response)
                  :open-cascade-patch-loader fixture-loader})]
    (with-redefs [resume/validate-answer
                  (fn [req answer]
                    (let [v (validate req answer)] (reset! validation v) v))
                  patch-delivery/check-delivery
                  (fn [answer] (check-delivery root resource-fn answer))]
      {:result (handler error) :validation @validation}))))

(deftest live-review-accepts-authors-decisions-without-transcription
  (let [{:keys [result validation]} (exercise (envelope reviewer-reply))]
    (is (= :accepted (:status validation)) (pr-str validation))
    (is (= 27 (count (:decisions validation))))
    (is (= (set (map :hole-id (:holes requisition)))
           (set (keys (:decisions validation)))))
    (is (= :resumed (:status result)))))

(deftest mismatched-patch-is-not-composed
  (let [reviewed (handoff/response-map (envelope reviewer-reply))
        {:keys [result]} (exercise (assoc-in reviewed [:patch :source-digest]
                                            (apply str (repeat 64 "0"))))]
    (is (= :error (:status result)))
    ;; Restated (79586afbd, 10-29): hole coverage is checked on the reviewed
    ;; function's output, not the JSON claim, so the reviewer's mismatched
    ;; copy is no longer refused :answer-holes-unresolved by validate-answer;
    ;; it is refused when its descriptor's digest does not load.
    (is (= :hot-load-failed (:kind result)))
    (is (= :patch-source-digest-mismatch (get-in result [:cause :kind])))))

(deftest reviewer-identity-remains-required
  (let [reviewed (handoff/response-map (envelope reviewer-reply))]
    (doseq [answer [(dissoc reviewed :accepted-by)
                    (assoc reviewed :accepted-by "other-seat")]]
      (is (= :answer-reviewer-mismatch
             (get-in (exercise answer) [:result :kind]))))))

(deftest delivery-gate-refuses-bytes-not-on-the-canonical-head
  ;; The live situation since 8d0e24dca: the canonical HEAD holds a later
  ;; revision of the authored file, so the 10-23 reply is not delivered and
  ;; no reviewer is contacted.
  (let [{:keys [result]} (exercise (envelope reviewer-reply) (io/file authored-path))]
    (is (= :author-delivery-wrong-repository (:kind result)))
    (is (= :source-not-in-canonical-repository (:reason result)))))
