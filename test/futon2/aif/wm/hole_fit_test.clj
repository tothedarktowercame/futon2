(ns futon2.aif.wm.hole-fit-test
  (:require [clojure.set :as set]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.hole-fit :as fit]
            [futon2.aif.wm.lifecycle-hole-fit-lines-test :as fixture]
            [futon2.aif.wm.lifecycle-provisional-settings :as provisional]))

;; HoleSquareFit.lean:65–102. The judgment predicates ignore the hole.
(def hole {:id "highlighter" :resolver :operator
           :statement "every ingested mission is in what the highlighter reads"})
(def want #{:reads-owner-list})
(def ctx {:holds #{:two-answers :copy-trusted :copied-list}
          :cite {:two-answers "MAP:two-places"
                 :copy-trusted "MAP:second-copy"
                 :copied-list "MAP:copied-list"}})
(def square {:if #{:two-answers} :however #{:copy-trusted} :because #{:copied-list}
             :then #{:reads-owner-list} :spoiled-by #{} :in-effect 1})
(def judgments
  {:tension (fn [_ i w] (and (= i #{:two-answers}) (= w #{:copy-trusted})))
   :ground (fn [_ i w g]
             (and (contains? i :two-answers) (contains? w :copy-trusted) (= g #{:copied-list})))
   :result (fn [_ i w g r]
             (and (contains? i :two-answers) (contains? w :copy-trusted)
                  (contains? g :copied-list) (= r #{:reads-owner-list})))})

(defn check [context q judges]
  (fit/hole-fit context want q judges hole))

(defn realised []
  (fit/after ctx square (constantly "example:owner-list")))

(defn example-values []
  (let [filled (realised)
        missing {:holds #{:two-answers :copy-trusted} :cite (dissoc (:cite ctx) :copied-list)}
        disputed (assoc square :then #{:manual-sync})
        have-vs-want (assoc square :however #{} :because #{})
        denied (constantly false)]
    [{:theorem "HoleSquareExample.accepted" :line 104 :result (check ctx square judgments)}
     {:theorem "HoleSquareExample.enabled" :line 108 :result (fit/guard? square (:holds ctx))}
     {:theorem "HoleSquareExample.realised" :line 113 :result filled}
     {:theorem "HoleSquareExample.missing_ground" :line 121 :result (check missing square judgments)}
     {:theorem "HoleSquareExample.disputed_result" :line 128 :result (check ctx disputed judgments)}
     {:theorem "HoleSquareExample.disputed_result" :line 128 :variant :accepting-judge
      :result (check ctx disputed (assoc judgments :result (constantly true)))}
     {:theorem "HoleSquareExample.already_realised" :line 134 :result (check filled square judgments)}
     {:theorem "HoleSquareExample.no_tension" :line 139 :result (check ctx have-vs-want judgments)}
     {:theorem "HoleSquareExample.no_tension" :line 139 :variant :accepting-judge
      :result (check ctx have-vs-want (assoc judgments :tension (constantly true)))}
     {:variant :result-only :result (check ctx square (assoc judgments :result denied))}
     {:variant :tension-only :result (check ctx square (assoc judgments :tension denied))}]))

(deftest lean-square-example
  (let [expected [{:status :fit}
                  true
                  {:holds (conj (:holds ctx) :reads-owner-list)
                   :cite (assoc (:cite ctx) :reads-owner-list "example:owner-list")}
                  {:status :not-fit :failed [:because-held]}
                  {:status :not-fit :failed [:then-is-want :result]}
                  {:status :not-fit :failed [:then-is-want]}
                  {:status :not-fit :failed [:want-not-held]}
                  {:status :not-fit :failed [:however-nonempty :tension :ground :result]}
                  {:status :not-fit :failed [:however-nonempty :ground :result]}
                  {:status :not-fit :failed [:result]}
                  {:status :not-fit :failed [:tension]}]]
    (doseq [[entry value] (map vector (example-values) expected)]
      (testing (str (or (:theorem entry) (:variant entry)) " " (:variant entry))
        (is (= value (:result entry)))))))

(deftest successful-branch-and-spoilers
  (let [filled (realised)
        held (:holds ctx)
        reached (:holds filled)
        ;; CascadeTransition.patternKernel, lines 39–40, on this successor.
        mass (+ (if (= reached (set/union held (:then square))) (:in-effect square) 0)
                (if (= reached held) (- 1 (:in-effect square)) 0))]
    (is (= 1 mass (:in-effect square)))
    (is (set/subset? want reached))
    (is (= (:cite ctx) (select-keys (:cite filled) held)))
    (is (= {:status :not-fit :failed [:want-not-held]} (check filled square judgments)))
    (is (false? (fit/guard? square reached)))
    (is (false? (fit/guard? square (disj held :copied-list))))
    (let [spoiled (assoc square :spoiled-by #{:two-answers})]
      (is (= {:status :fit} (check ctx spoiled judgments)))
      (is (false? (fit/guard? spoiled held))))
    (let [overlap (assoc square :then #{:two-answers :reads-owner-list})
          after (fit/after ctx overlap {:reads-owner-list "example:owner-list"})]
      (is (= filled after)))))

(defn construction-values []
  (let [yes (constantly true)
        judges {:tension yes :ground yes :result yes}]
    (mapv (fn [id]
            (let [q {:if #{} :however #{} :because #{} :then #{id}
                     :spoiled-by #{} :in-effect 1}]
              {:theorem "construction_not_jointFit" :line 25 :b (= id 1)
               :result (fit/hole-fit {:holds #{} :cite {}} #{id} q judges hole)}))
          [0 1])))

(deftest construction-squares-have-no-however
  (doseq [{:keys [result]} (construction-values)]
    (is (= {:status :not-fit :failed [:however-nonempty]} result))))

(deftest nonempty-however-does-not-supply-tension
  ;; HoleJointFit.lean:39–79, JointFitExample's shared press.
  (let [q {:if #{:first-request} :however #{:second-request}
           :because #{:exclusive-press} :then #{:separate-slots}
           :spoiled-by #{} :in-effect 1}
        context {:holds #{:first-request :second-request :exclusive-press}
                 :cite {:first-request "first" :second-request "second" :exclusive-press "press"}}
        judges {:tension (fn [_ i w] (and (= i #{:first-request}) (= w #{:second-request})))
                :ground (fn [_ i w g]
                          (and (contains? i :first-request) (contains? w :second-request)
                               (= g #{:exclusive-press})))
                :result (fn [_ i w g r]
                          (and (contains? i :first-request) (contains? w :second-request)
                               (contains? g :exclusive-press) (= r #{:separate-slots})))}]
    (is (= {:status :fit} (fit/hole-fit context (:then q) q judges "example")))
    (is (= {:status :not-fit :failed [:tension]}
           (fit/hole-fit context (:then q) q (assoc judges :tension (constantly false)) "example")))))

(deftest all-failures-in-lean-order
  (let [q (assoc square :then (conj want :manual-sync))
        all-yes (zipmap [:tension :ground :result] (repeat (constantly true)))]
    (is (= {:status :not-fit :failed [:then-is-want]} (check ctx q all-yes)))
    (is (= {:status :not-fit :failed [:then-is-want]} (check ctx (assoc square :then #{}) all-yes)))
    (is (= {:status :not-fit :failed [:if-held :however-held :because-held :then-is-want
                                      :want-not-held :tension :ground :result]}
           (check {:holds want :cite {:reads-owner-list "prior"}} q
                  (zipmap [:tension :ground :result] (repeat (constantly false))))))
    (is (= {:status :fit} (check ctx square judgments)))))

(deftest fit-line-delegates-to-the-pure-check
  (let [check-fit fit/hole-fit
        calls (atom [])
        text (fixture/example)
        fields (:fields (first (fixture/fits text)))]
    (with-redefs [provisional/settings (assoc provisional/settings :spoiled-by #{:test} :in-effect 1/2)
                  fit/hole-fit (fn [& args]
                                 (swap! calls conj args)
                                 (apply check-fit args))]
      (is (= [{:status :fit}] (fixture/statuses text)))
      (is (= 1 (count @calls)))
      (let [[context wanted q judges row] (first @calls)]
        (is (= "A9" (:id row)))
        (is (= wanted (:then q)))
        (is (= #{:test} (:spoiled-by q)))
        (is (= 1/2 (:in-effect q)))
        (is (= (set (keys (:cite context))) (:holds context)))
        (is (= 5 (count (:holds context))))
        (is (= (mapv #(count (fields %)) [:if :however :because])
               (mapv #(count (q %)) [:if :however :because])))
        (is (every? #(set/subset? (q %) (:holds context)) [:if :however :because]))
        (is ((:tension judges) row (:if q) (:however q)))
        (is ((:ground judges) row (:if q) (:however q) (:because q)))
        (is ((:result judges) row (:if q) (:however q) (:because q) (:then q)))))))
