(ns futon2.aif.wm.lifecycle-hole-stepped-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is use-fixtures]]
            [futon2.aif.load-identity :as identity]
            [futon2.aif.wm.debugger :as debugger]
            [futon2.aif.wm.lifecycle-hole-choice :as choice]
            [futon2.aif.wm.lifecycle-hole-enaction :as enaction]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as fixture]
            [futon2.aif.wm.lifecycle-hole-stepped :as stepped]
            [futon2.aif.wm.lifecycle-write-back-test :as copies])
  (:import [java.nio.file Files]))

(defn- live-hashes []
  (into (sorted-map)
        (for [file (.listFiles copies/live-dir)
              :when (and (.isFile file) (str/ends-with? (.getName file) ".md"))]
          [(str file) (identity/sha256 (Files/readAllBytes (.toPath file)))])))

(use-fixtures :once
  (fn [run]
    (let [before (live-hashes)]
      (is (seq before))
      (try (run)
           (finally (is (= before (live-hashes))))))))

(use-fixtures :each
  (fn [run]
    (try (run)
         (finally
           (debugger/detach!)
           (doseq [bp (debugger/armed-breakpoints)]
             (debugger/clear-breakpoint! bp))
           (is (empty? (debugger/stopped)))))))

(defn- wait-for-stop [run-id worker]
  (loop [remaining 2000]
    (let [stops (debugger/stopped)]
      (cond
        (some #(= run-id (:run-id %)) stops) stops
        (realized? worker) (throw (ex-info "Worker ended before stop" {:run-id run-id}))
        (zero? remaining) (throw (ex-info "Timed out waiting for stop" {:run-id run-id}))
        :else (do (Thread/sleep 5) (recur (dec remaining)))))))

(defn- run-step [path pin handed restart]
  (let [run-id (str (random-uuid))
        ledger (debugger/new-dwell-ledger run-id)
        actual choice/mission-step
        computed (atom [])
        downstream (atom 0)]
    (with-redefs [choice/mission-step (fn [& args]
                                       (let [result (apply actual args)]
                                         (swap! computed conj result)
                                         result))
                  enaction/continue-chain! (fn [& _] (swap! downstream inc))]
      (let [worker (future (stepped/mission-step run-id ledger path pin handed))]
        (try
          (let [stops (when restart (wait-for-stop run-id worker))
                stopped (first stops)
                value (when stopped (debugger/stop-value run-id))]
            (when restart
              (is (= 1 (count stops)))
              (is (= run-id (:run-id stopped)))
              (is (= :mission-step (:phase stopped)))
              (is (identical? (first @computed) value))
              (when (fn? restart) (restart run-id value))
              (stepped/continue! run-id (if (fn? restart) :continue restart)))
            (let [result (deref worker 10000 ::timeout)
                  receipts (:receipts @ledger)]
              (is (= 1 (count @computed)))
              (is (zero? @downstream))
              (is (empty? (:errors @ledger)))
              (is (empty? (debugger/stopped)))
              (is (= (if restart 1 0) (count receipts)))
              (when restart
                (is (= :mission-step (:phase (first receipts))))
                (is (= (if (fn? restart) :continue restart) (:restart-choice (first receipts)))))
              (when-not (= :abort restart)
                (is (identical? (first @computed) result)))
              {:stop stopped :value value :result result :ledger @ledger}))
          (finally
            (when (some #(= run-id (:run-id %)) (debugger/stopped))
              (try (stepped/continue! run-id :abort)
                   (catch clojure.lang.ExceptionInfo _ nil)))
            (when-not (realized? worker)
              (deref worker 10000 ::timeout))))))))

(defn- fixture-run [habit restart]
  (copies/with-copy (fixture/post-text)
    (fn [path]
      (let [pin (fixture/pin-for path)
            direct (choice/mission-step path pin habit
                                        (:columns (choice/replay (enaction/snapshot path) nil)))
            run (run-step path pin habit restart)]
        (when-not (= :abort restart)
          (is (= direct (:result run))))
        run))))

(defn- arm! []
  (debugger/attach!)
  (debugger/arm-breakpoint! [:after :mission-step]))

(deftest detached-and-wrong-name-run-through
  (debugger/arm-breakpoint! [:after :mission-step])
  (is (= :selected (get-in (fixture-run fixture/nine nil) [:result :status])))
  (debugger/clear-breakpoint! [:after :mission-step])
  (debugger/attach!)
  (debugger/arm-breakpoint! [:after :dispatch])
  (is (= :selected (get-in (fixture-run fixture/nine nil) [:result :status]))))

(deftest retained-decision-and-refusal
  (arm!)
  (let [selected (fixture-run fixture/nine :continue)
        refused (fixture-run nil :continue)]
    (is (= #{:nine} (get-in selected [:value :unit])))
    (is (= {:status :refused :reason :no-handed-habit} (:value refused)))
    (is (identical? (:value selected) (:result selected)))
    (is (identical? (:value refused) (:result refused)))
    (when-let [dir (System/getenv "K16_CAPTURE")]
      (spit (str dir "/fixture.edn") (pr-str {:fixture selected :refusal refused})))))

(deftest abort-ends-the-step
  (arm!)
  (let [{:keys [stop result]} (fixture-run fixture/nine :abort)]
    (is (= {:status :aborted :reason :operator-abort :run-id (:run-id stop)} result))))

(deftest retry-and-substitution-leave-the-worker-stopped
  (arm!)
  (let [run (fixture-run
             fixture/nine
             (fn [run-id value]
               (doseq [restart [:retry [:use-value {:status :selected :unit #{:four}}]]]
                 (is (= :mission-step/invalid-restart
                        (try (stepped/continue! run-id restart)
                             (catch clojure.lang.ExceptionInfo e (:kind (ex-data e))))))
                 (is (= [run-id] (mapv :run-id (debugger/stopped))))
                 (is (identical? value (debugger/stop-value run-id))))))]
    (is (= #{:nine} (get-in run [:result :unit])))))

(deftest live-stops-without-a-handed-habit
  (arm!)
  (let [rows (mapv (fn [[path sha]]
                     (let [{:keys [stop value result ledger]} (run-step path nil nil :continue)]
                       (is (= :refused (:status value)))
                       (is (identical? value result))
                       {:path path :sha256 sha :stop stop :value value :ledger ledger}))
                   (live-hashes))]
    (is (= 28 (count rows)))
    (is (= {:missing-breadcrumbs 26 :no-handed-habit 2}
           (frequencies (map #(get-in % [:value :reason]) rows))))
    (when-let [dir (System/getenv "K16_CAPTURE")]
      (spit (str dir "/live.edn") (pr-str rows)))))

(deftest debugger-requires-before-text
  (let [table (choice/read-before "fixture.md" (fixture/example-text))
        pin {:reading (:reading table) :owner {:four "A4"}}
        run-id (str (random-uuid))
        ledger (debugger/new-dwell-ledger run-id)]
    (is (= :no-before-text
           (:reason (stepped/mission-step run-id ledger (with-meta table nil) pin fixture/both))))
    (is (= :selected (:status (stepped/mission-step run-id ledger table pin fixture/both))))
    (let [reads (atom 0)
          text (fixture/example-text)]
      (with-redefs [clojure.core/slurp (fn [_ & _] (swap! reads inc) text)]
        (is (= :selected (:status (stepped/mission-step run-id ledger "fixture.md" pin fixture/both))))
        (is (= 1 @reads))))))
