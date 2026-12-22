(ns futon2.aif.wm.aligned-carrier-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.aligned-carrier :as carrier]
            [futon2.aif.wm-profile :as profile]))

(def input
  {:run-id "run-1"
   :click-id "click-1"
   :authority {:lean-revision "lean:abc" :hazel-engine-revision "hazel:def" :hazel-rooms-revision "hazel:def-rooms"}
   :layer-types profile/layers
   :sources {:meta-field (str "sha256:" (apply str (repeat 64 "a")))
             :pattern-corpus (str "sha256:" (apply str (repeat 64 "b")))
             :operator-turns (str "sha256:" (apply str (repeat 64 "c")))}})

(deftest produces-source-pinned-preselection-carrier
  (let [result (carrier/produce! input)]
    (is (:valid? (carrier/check result)))
    (is (string? (:carrier-digest result)))
    (is (carrier/bound-to-click? result "run-1" "click-1"))
    (is (not (carrier/bound-to-click? result "other" "click-1")))
    (is (= profile/layers (:layer-types result)))))

(deftest every-preselection-binding-has-a-falsifier
  (doseq [[label malformed clause]
          [[:run (dissoc input :run-id) :run-id-pinned]
           [:click (dissoc input :click-id) :click-id-pinned]
           [:lean (assoc-in input [:authority :lean-revision] "")
            :lean-authority-pinned]
           [:hazel-engine (update input :authority dissoc :hazel-engine-revision)
            :hazel-authority-pinned]
           [:hazel-rooms (update input :authority dissoc :hazel-rooms-revision)
            :hazel-authority-pinned]
           [:hazel-legacy-single-pin
            (update input :authority
                    #(-> % (dissoc :hazel-engine-revision :hazel-rooms-revision)
                         (assoc :hazel-revision "hazel:def")))
            :hazel-authority-pinned]
           [:two-layers (assoc input :layer-types
                               [:task-selection :action-selection])
            :exact-layer-types]
           [:swapped (assoc input :layer-types
                            [:cascade-construction :task-selection
                             :action-selection])
            :exact-layer-types]
           [:four-layers (update input :layer-types conj :other)
            :exact-layer-types]
           [:sources (assoc input :sources {}) :exact-source-inventory]
           [:missing-source (update input :sources dissoc :operator-turns)
            :exact-source-inventory]
           [:extra-source (assoc-in input [:sources :other]
                                    (str "sha256:" (apply str (repeat 64 "d"))))
            :exact-source-inventory]
           [:source-pin (assoc-in input [:sources :meta-field] "")
            :source-inventory-pinned]]]
    (testing (name label)
      (let [failure (try (carrier/produce! malformed) nil
                         (catch clojure.lang.ExceptionInfo e e))]
        (is (= :wm-aligned-carrier/invalid (:kind (ex-data failure))))
        (is (false? (get-in (ex-data failure) [:check :clauses clause])))))))
