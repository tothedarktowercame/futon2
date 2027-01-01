(ns futon2.aif.wm.lifecycle-hole-fit-lines-lean-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.wm.lifecycle-hole-fit-lines :as fit]))

;; One parsed line over "Abc\nStatement: done\n". The inputs are A, b and c.
(def table
  {:holes [{:id "A9" :scope :in-scope :typing {:kind :typed :statement "done"}
            :span {:start-byte 4 :end-byte 20}}]})

(def line
  {:hole-id "A9" :path "fixture"
   :fields {:fitter "worker" :judge "reader"
            :if [{:start 0 :end 1
                  :sha256 "559aead08264d5795d3909718cdd05abd49572e84fe55590eef31a88a08fdffd"}]
            :however [{:start 1 :end 2
                       :sha256 "3e23e8160039594a33894f6564e1b1348bbd7a0088d42c4acb73eeaed59c009d"}]
            :because [{:start 2 :end 3
                       :sha256 "2e7d2c03a9507ae265ecf5b5356885a53393a2029d241394997265a1a25aefc6"}]
            :tension {:answer :yes} :ground {:answer :yes} :result {:answer :yes}}})

(deftest fit-status-and-current-byte-digests
  ;; 6c69a2b116 HoleSquareFit.HoleFit, HoleJointFit.JointFit.
  (let [bytes (.getBytes "Abc\nStatement: done\n" "UTF-8")]
    (is (= {:status :fit} (fit/fit-status table bytes [line] line)))
    (doseq [key [:tension :ground :result]]
      (let [denied (assoc-in line [:fields key :answer] :no)]
        (is (= {:status :not-fit :reason :judged-no :judgments [key]}
               (fit/fit-status table bytes [denied] denied)))))))

(deftest whole-file-context-includes-every-resolving-citation
  ;; 6c69a2b116 LifecycleHoleContext.held, HoleSquareFit.HoleFit,
  ;; HoleSquareExample.already_realised.
  (let [bytes (.getBytes "Abc\nStatement: done\n" "UTF-8")
        filled (assoc-in table [:holes 0 :typing :kind] :filled)
        cited (assoc-in line [:fields :because]
                        [{:start 15 :end 19
                          :sha256 "a4c3ed04a95a3da14a9d235c83d868bed7c0f45cf7f3faa751ee8f50598d2211"}])]
    (is (= {:status :not-fit :reason :already-held :source :filled}
           (fit/fit-status filled bytes [line] line)))
    (is (= {:status :not-fit :reason :already-held :source :cited}
           (fit/fit-status table bytes [line cited] line)))
    (is (= {:status :fit} (fit/fit-status table bytes [line] line)))))
