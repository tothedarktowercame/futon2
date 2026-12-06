(ns futon2.align.module-pointer-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.align.module-pointer :as pointer])
  (:import [java.nio.file Files]
           [java.nio.file.attribute FileAttribute]))

(defn- root []
  (.getPath (.toFile (Files/createTempDirectory "module-pointer"
                                                (make-array FileAttribute 0)))))

(defn- write-file [root relative text]
  (let [file (java.io.File. root relative)]
    (.mkdirs (.getParentFile file))
    (spit file text)))

(deftest module-statuses-and-exact-name
  (let [repo (root)]
    (write-file repo "DarkTower/WarMachine/R20Run.lean" "def run := 1\n")
    (write-file repo "DarkTower/WarMachine/R20RunExample.lean" "def example := 1\n")
    (let [initial (pointer/resolve-module
                   {:repo-root repo :module "DarkTower.WarMachine.R20Run"})
          hash (:unit-sha256 initial)]
      (is (= :ok (:status initial)))
      (is (= "DarkTower/WarMachine/R20Run.lean" (:file initial)))
      (is (= [1 1] ((juxt :line :end-line) initial)))
      (is (= :ok (:status
                  (pointer/resolve-module
                   {:repo-root repo :module "DarkTower.WarMachine.R20Run"
                    :unit-sha256 hash}))))
      (write-file repo "DarkTower/WarMachine/R20Run.lean" "def run := 2\n")
      (is (= :changed (:status
                       (pointer/resolve-module
                        {:repo-root repo :module "DarkTower.WarMachine.R20Run"
                         :unit-sha256 hash}))))
      (is (= :missing (:status
                       (pointer/resolve-module
                        {:repo-root repo :module "DarkTower.WarMachine.R20"})))))))

(deftest room-resolution
  (let [repo (root)]
    (write-file repo "r8-mismatch-room.hz" "room R8\n")
    (is (= :ok (:status
                (pointer/resolve-room {:repo-root repo :room "r8-mismatch-room"}))))))

(deftest room-with-adapter-hashes-the-adapter
  (let [repo (root)
        ask (fn [h] (pointer/resolve-room {:repo-root repo :room "r" :adapter "r_observe.clj"
                                           :unit-sha256 h}))]
    (write-file repo "r_observe.clj" "(println 1)\n")
    (is (= :missing (:status (ask nil))) "adapter alone is not a room")
    (write-file repo "r.hz" "true\n")
    (let [hash (:unit-sha256 (ask nil))]
      (is (= :ok (:status (ask hash))))
      (is (= "r_observe.clj" (:unit-file (ask hash))))
      (write-file repo "r.hz" "false\n")
      (is (= :ok (:status (ask hash))) "regenerated room text does not disturb the pointer")
      (write-file repo "r_observe.clj" "(println 2)\n")
      (is (= :changed (:status (ask hash)))))
    (is (= :missing (:status (pointer/resolve-room {:repo-root repo :room "r" :adapter "gone.clj"}))))))

