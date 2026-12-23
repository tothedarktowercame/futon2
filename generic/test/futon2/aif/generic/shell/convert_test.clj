(ns futon2.aif.generic.shell.convert-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.generic.model :as model]
            [futon2.aif.generic.shell.convert :as convert]))

(def base-model
  {:states [:s0 :s1 :s2]
   :observations [:o0 :o1]
   :actions [:u0]
   :A [[1 0] [0 1] [1/2 1/2]]
   :B [[[1 0 0] [0 1 0] [0 0 1]]]
   :D [1/3 1/3 1/3]
   :C [[1/2 1/2] [1/2 1/2]]
   :preference-extension :repeat-last
   :E {:policies [[0]] :weights [1]}
   :beta-prior 1
   :horizon 1})

(deftest conversion-policy-controls-admission
  (let [binary (convert/convert-model :exact-binary
                                      (assoc base-model :D [0.1 0.2 0.7]))
        shortest (convert/convert-model :shortest-decimal
                                        (assoc base-model :D [0.1 0.2 0.7]))]
    (is (= :invalid-d (:reason (model/make-model (:model binary)))))
    (is (= "3fb999999999999a" (get-in binary [:receipts [:D 0] :ieee-bits])))
    (is (= [1/10 1/5 7/10] (get-in shortest [:model :D])))
    (is (= :ok (:status (model/make-model (:model shortest)))))))

(deftest decimal-text-means-what-was-written
  (is (= 3/5 (:value (convert/decimal-string->ratio "0.6"))))
  (is (= 1/3 (:value (convert/decimal-string->ratio "1/3"))))
  (let [converted (convert/convert-model :strings
                                         (assoc base-model :D ["0.1" "0.2" "0.7"]))]
    (is (= [1/10 1/5 7/10] (get-in converted [:model :D])))
    (is (= :ok (:status (model/make-model (:model converted)))))))

(deftest conversion-refusals-are-typed
  (is (= :conversion-policy-required (:reason (convert/double->ratio nil 0.1))))
  (is (= :conversion-policy-required
         (:reason (convert/convert-model nil (assoc base-model :D [0.1 0.2 0.7])))))
  (is (= :non-finite (:reason (convert/double->ratio :exact-binary Double/NaN))))
  (doseq [lexeme ["1e-3" "NaN" " 0.5" "" "0,5" "0x10"]]
    (is (= :unparseable-number
           (:reason (convert/decimal-string->ratio lexeme))) lexeme)))

(deftest first-refusal-carries-its-model-path
  (let [result (convert/convert-model :strings (assoc base-model :D ["0.1" "bad" "0.7"]))]
    (is (= :unparseable-number (:reason result)))
    (is (= [:D 1] (:path result)))))
