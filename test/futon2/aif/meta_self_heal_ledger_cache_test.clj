(ns futon2.aif.meta-self-heal-ledger-cache-test
  "WM-S1 (2026-12-04): the validated injury ledger is reused while its bytes
  and the standing authority identity are unchanged, and only then."
  (:require [clojure.java.io :as io]
            [clojure.test :refer [deftest is]]
            [futon2.aif.meta-self-heal-production :as msh]
            [futon2.aif.standing-authority :as standing]))

(deftest validated-ledger-is-reused-only-for-the-same-bytes-and-authority
  (let [dir (.toFile (java.nio.file.Files/createTempDirectory
                      "ledger-cache" (make-array java.nio.file.attribute.FileAttribute 0)))
        ledger (io/file dir "ledger.edn")
        calls (atom 0)
        identity (atom {:policy "v1"})
        cache @#'msh/!validated-ledger-cache]
    (reset! cache nil)
    (try
      (spit ledger "{:entries []}\n")
      (with-redefs [standing/standing-resolution
                    (fn [] {:status :ready :identity @identity :verifier (fn [& _] true)})
                    msh/load-durable (fn [_ _] (swap! calls inc) {:status :loaded :n @calls})]
        (let [ctx #(:durable-ledger (msh/diagnosis-context {:meta-injury-ledger-path (str ledger)}))]
          (ctx) (ctx)
          (is (= 1 @calls) "same bytes, same authority: validated once")
          (spit ledger "{:entries [1]}\n")
          (ctx)
          (is (= 2 @calls) "changed ledger bytes are validated again")
          (reset! identity {:policy "v2"})
          (ctx)
          (is (= 3 @calls) "a changed standing authority validates again")
          (msh/diagnosis-context {:meta-injury-ledger-path (str ledger)
                                  :meta-medic-authority-verifier (fn [& _] true)})
          (is (= 4 @calls) "an explicit verifier is never served from the cache")))
      (with-redefs [standing/standing-resolution
                    (fn [] {:status :ready :identity {:policy "v3"} :verifier (fn [& _] true)})
                    msh/load-durable (fn [_ _] (swap! calls inc) {:status :refused})]
        (msh/diagnosis-context {:meta-injury-ledger-path (str ledger)})
        (msh/diagnosis-context {:meta-injury-ledger-path (str ledger)})
        (is (= 6 @calls) "a refusal is never cached"))
      (finally (reset! cache nil)
               (doseq [f (reverse (file-seq dir))] (io/delete-file f true))))))
