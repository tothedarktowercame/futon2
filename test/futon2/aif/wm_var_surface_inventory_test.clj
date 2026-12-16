(ns futon2.aif.wm-var-surface-inventory-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm-var-surface-inventory :as vars]))

(def pin (apply str (repeat 64 "a")))

(def analysis
  {:var-definitions [{:ns 'wm.entry :name 'run! :filename "entry.clj" :row 1}
                     {:ns 'wm.a :name 'choose :filename "a.clj" :row 2}
                     {:ns 'wm.b :name 'act :filename "b.clj" :row 3}
                     {:ns 'wm.unused :name 'other :filename "unused.clj" :row 4}]
   :var-usages [{:from 'wm.entry :from-var 'run! :to 'wm.a :name 'choose}
                {:from 'wm.a :from-var 'choose :to 'wm.b :name 'act}
                {:from 'wm.unused :from-var 'other :to 'wm.b :name 'act}]})

(deftest derives-only-the-static-transitive-var-surface
  (let [inventory (vars/produce analysis [['wm.entry 'run!]] (constantly pin))
        ids (set (map :surface/id (:surfaces inventory)))]
    (is (= #{['wm.entry 'run!] ['wm.a 'choose] ['wm.b 'act]} ids))
    (is (= {:reachable-vars 3 :reachable-namespaces 3}
           (:counts inventory)))
    (is (:valid? (vars/check inventory)))
    (is (= :incomplete (get-in inventory [:coverage :status])))
    (is (true? (get-in inventory [:coverage :unknown-reachability])))))

(deftest missing-root-refuses-the-candidate-inventory
  (let [inventory (vars/produce analysis [['wm.missing 'run!]] (constantly pin))
        result (vars/check inventory)]
    (is (false? (:valid? result)))
    (is (false? (get-in result [:clauses :roots-found])))
    (is (false? (get-in result [:clauses :nonempty])))))

(deftest planted-dynamic-call-is-not-misreported-as-static-closure
  (let [with-dynamic (update analysis :var-usages conj
                             {:from 'wm.entry :from-var 'run!
                              :to 'wm.dynamic :name 'chosen-at-runtime})
        inventory (vars/produce with-dynamic [['wm.entry 'run!]]
                                (constantly pin))]
    (is (not (contains? (set (map :surface/id (:surfaces inventory)))
                        ['wm.dynamic 'chosen-at-runtime])))
    (is (some #{:runtime-var-resolution}
              (get-in inventory [:coverage :not-covered])))))
