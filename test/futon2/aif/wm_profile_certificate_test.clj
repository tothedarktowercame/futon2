(ns futon2.aif.wm-profile-certificate-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm-profile :as profile]
            [futon2.aif.wm-profile-certificate :as certificate]))

(def carrier
  {:schema/id profile/schema
   :layers profile/layers :direct-edges profile/edges
   :task {:selected "T-1" :counts-pin "counts" :temperature-pin "beta"
          :witness-pin "task-witness"}
   :planning {:task "T-1" :selected-cascade "cascade-1"
              :counts-pin "planning-counts" :temperature-pin "planning-beta"
              :witness-pin "planning-witness"}
   :action {:task "T-1" :cascade "cascade-1" :selected-policy "square-a"
            :generated-policies #{"square-a" "square-b"}
            :process-pin "action-process"}
   :authority {:lean-revision "lean-sha" :hazel-engine-revision "hazel-sha" :hazel-rooms-revision "hazel-sha-rooms"}
   :provenance {:task "task-pin" :planning "planning-pin" :action "action-pin"}})

(deftest generated-source-pins-scope-and-four-kernel-theorems
  (let [source (certificate/render "run-1" "click-1" carrier)]
    (is (re-find #"GENERATED FILE -- DO NOT EDIT" source))
    (is (re-find #"carrier-sha256: [0-9a-f]{64}" source))
    (is (re-find #"SCOPE: exact layer order and recorded identity coupling only" source))
    (is (= 4 (count (re-seq #"theorem " source))))
    (is (= 4 (count (re-seq #"#print axioms" source)))))
  (let [failure (try
                  (certificate/render "run-1" "click-1"
                                      (assoc-in carrier [:action :cascade] "wrong"))
                  nil
                  (catch clojure.lang.ExceptionInfo e e))]
    (is (= :wm-profile-certificate/invalid-carrier (:kind (ex-data failure))))))
