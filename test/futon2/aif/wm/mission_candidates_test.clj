(ns futon2.aif.wm.mission-candidates-test
  (:require [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-hole-table :as p1]
            [futon2.aif.wm.mission-candidates :as c]))

(def a {:id "A" :link "x" :needs [] :delivered false :in-scope true})
(def b {:id "B" :link "y" :needs ["x"] :delivered false :in-scope true})
(def c {:id "C" :link "z" :needs [] :delivered false :in-scope true})
(def rows [a b c])

(deftest selection-mission-needs-examples
  (testing "start, ranked and candidates"
    (is (= #{a c} (c/selectable #{} rows)))
    (is (= #{"x"} (c/waiting-on #{} rows b)))
    (is (not (c/available? #{} rows "x"))))
  (testing "after"
    (let [after [(assoc a :delivered true) b c]]
      (is (c/available? #{} after "x"))
      (is (= #{b c} (c/selectable #{} after)))))
  (testing "alreadyAvailable"
    (is (= #{a b c} (c/selectable #{"x"} rows))))
  (testing "cycle and cycleBlocked"
    (let [loop-a (assoc a :needs ["y"])
          cycle [loop-a b]]
      (is (= #{"y"} (c/waiting-on #{} cycle loop-a)))
      (is (= #{"x"} (c/waiting-on #{} cycle b)))
      (is (= #{} (c/selectable #{} cycle)))))
  (testing "uncovered"
    (is (= #{} (c/selectable #{} [b])))))

(deftest scope-and-suppliers
  (let [aside (assoc a :in-scope false)]
    (is (= #{c} (c/selectable #{} [aside b c])))
    (is (= #{b c} (c/selectable #{} [(assoc aside :delivered true) b c])))
    (is (= #{"y"} (c/waiting-on #{"x"} rows (assoc b :needs ["x" "y"]))))
    (is (not (c/available? #{} [(assoc a :link nil :delivered true)] "x")))))

(defn- table [state scope]
  (p1/read-hole-table
   {:path "fixture.md"
    :text (str "## Breadcrumbs\n### Breadcrumb H — " state " — work\n"
               "Resolver: operator\nScope: " scope "\nNeeds: none\nStatement: a fact\n")}))

(deftest delivery-evidence
  (is (false? (c/delivered-reading nil)))
  (is (false? (c/delivered-reading {:status :refused :reason :missing-breadcrumbs})))
  (is (false? (c/delivered-reading (table "typed" "in scope"))))
  (is (true? (c/delivered-reading (table "filled" "in scope"))))
  (is (true? (c/delivered-reading (table "typed" "set aside"))))
  (is (false? (c/delivered-reading {:status :ok :holes []}))))

(defn- digest [digit]
  (apply str (repeat 64 digit)))

(def entry {:id "A" :tag :admitted :source {:sha256 (digest "a")}})
(def linked {:status :linked :benefits ["x"]
             :edges [{:benefit "x" :builds (digest "b") :of (digest "c")}]})

(deftest provisional-readings
  (is (c/in-scope-reading entry))
  (is (not (c/in-scope-reading (assoc entry :tag :stored-differs))))
  (is (= [] (c/needs-reading entry)))
  (is (= ["x" "y"] (c/needs-reading (assoc entry :mission/needs ["x" "y"]))))
  (is (= {:link "x"} (c/link-reading linked)))
  (is (= :no-benefit-row (:reason (c/link-reading nil))))
  (is (= :no-benefit-row (:reason (c/link-reading {:status :unlinked :benefits []}))))
  (is (= :links-unread (:reason (c/link-reading {:status :refused :reason :links-unread}))))
  (is (= {:mission-sha256 (digest "a") :edges (:edges linked)}
         (c/pin-reading entry linked)))
  (is (= [] (:edges (c/pin-reading entry nil)))))

(deftest mission-accounting
  (let [entries [entry (assoc entry :id "B" :mission/needs ["x"])
                 (assoc entry :id "C") (assoc entry :id "D")
                 (assoc entry :id "E" :tag :stored-differs)]
        links {"A" linked "B" {:status :linked :benefits ["y"]
                               :edges [{:benefit "y" :builds (digest "d")
                                        :enlarges (digest "e") :of (digest "f")}]}
               "C" (assoc linked :benefits ["x" "z"])}
        result (c/mission-rows entries links {})]
    (is (= {:admitted 4 :rows 2 :unread-by-reason {:no-benefit-row 1 :several-benefits 1}
            :stated-needs 1 :delivered 0 :selectable 1}
           (:counts result)))
    (is (= [a b] (mapv #(dissoc % :pins) (:rows result))))
    (is (= (c/pin-reading entry linked) (get-in result [:rows 0 :pins])))
    (is (= ["C" "D"] (mapv :id (:unread result))))
    (is (= {:status :unread :reason :several-benefits :benefits ["x" "z"]}
           (select-keys (first (:unread result)) [:status :reason :benefits])))
    (is (= #{"A"} (:selectable result)))
    (is (= #{"A" "B"} (:selectable (c/mission-rows entries links {} #{"x"}))))
    (let [after (c/mission-rows entries links {"A" (table "filled" "in scope")})]
      (is (= 1 (get-in after [:counts :delivered])))
      (is (= #{"B"} (:selectable after))))))

(deftest missing-edge-pins
  (doseq [edges [[] [(assoc (first (:edges linked)) :benefit "other")]
                 [{:benefit "x" :builds (digest "b") :of "bad"}]]]
    (let [result (c/mission-rows [entry] {"A" (assoc linked :edges edges)} {})]
      (is (= :missing-edge-pins (get-in result [:unread 0 :reason])))
      (is (empty? (:selectable result))))))

(deftest absent-needs-count
  (let [result (c/mission-rows [entry] {"A" linked} {})]
    (is (= 0 (get-in result [:counts :stated-needs])))
    (is (= [] (get-in result [:rows 0 :needs])))))
