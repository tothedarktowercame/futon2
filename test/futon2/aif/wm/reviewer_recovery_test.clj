(ns futon2.aif.wm.reviewer-recovery-test
  "The Lean's four-check history. Its certificates take about eight
   minutes, so it has its own namespace and can run beside the others."
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.reviewer-choice :as choice]
            [futon2.aif.wm.reviewer-record :as record]
            [futon2.aif.wm.reviewer-record-test :as base]))

(deftest third-confirmation
  ;; LifecycleTrustChoice.Streak.recovery and thirdConfirmation. A tighter
  ;; rate certificate lets the third confirmation certify one thousandth.
  (let [settings (assoc base/options :n 210000 :epsilon 1/1800 :delta 1/9600
                        :delta-l 1/76800 :fuel 8)
        started (System/nanoTime)]
    (loop [i 0 s (record/start-learning [])]
      (if (= i 4)
        (prn :recovery-ms (quot (- (System/nanoTime) started) 1000000))
        (let [entry (base/receipt i (if (zero? i) :recorded-mismatch :passing-witness))
              after (record/learn-saved-review s base/version entry settings)]
          (is (nil? (:status after)) (pr-str (select-keys after [:status :reason :detail])))
          (when-not (:status after)
            (let [learned (record/trust-for (:book after) base/version)]
              (is (= (inc i) (count (:receipts learned))))
              (is (= (if (= i 3) 805/1000 800/1000)
                     (choice/read-agreement (record/learned learned))))
              (recur (inc i) after))))))))
