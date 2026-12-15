(ns futon2.aif.kinds.stack
  "Certificate checker for the coupling between a lower stopped run and the
  linked kind of its upper run.  It checks the bridge itself as well as the
  validity claims on both sides."
  (:require [futon2.aif.action-identity :as identity]
            [futon2.aif.load-identity :as load-identity]))

(load-identity/register! *ns* *file*)

(def schema :wm/kinds-stack-certificate-v1)

(defn project
  "Push a lower state estimate through an outcome-by-state link table."
  [link estimate]
  (mapv (fn [row] (reduce + 0.0 (map #(* (double %1) (double %2)) row estimate)))
        link))

(defn- close-vector? [a b tolerance]
  (and (= (count a) (count b))
       (every? true?
               (map #(<= (Math/abs (- (double %1) (double %2))) tolerance)
                    a b))))

(defn check
  [{:keys [upper lower linked-kind link-table previous-lower-after tolerance]
    :as certificate}]
  (let [estimate (:stopped-estimate lower)
        linked (get-in upper [:kind-vectors linked-kind])
        projected (when (and (vector? link-table) (vector? estimate))
                    (project link-table estimate))
        clauses
        {:schema (= schema (:schema/id certificate))
         :upper-valid (= true (:valid? upper))
         :lower-valid (= true (:valid? lower))
         :lower-pin (= (:run-pin lower) (:lower-run-pin upper))
         :link-shape (and (vector? link-table) (seq link-table)
                          (vector? estimate) (seq estimate)
                          (every? #(= (count estimate) (count %)) link-table))
         :linked-kind (and (integer? linked-kind)
                           (<= 0 linked-kind)
                           (< linked-kind (count (:kind-vectors upper))))
         :linked-vector (and (vector? linked) (vector? projected)
                             (close-vector? linked projected tolerance))
         :outside-vectors
         (every? true?
                 (map-indexed
                  (fn [m vector]
                    (or (= m linked-kind)
                        (= vector (get-in upper [:outside-observations m]))))
                  (:kind-vectors upper)))
         :lower-carry
         (or (nil? previous-lower-after)
             (= previous-lower-after (:before-state lower)))
         :certificate-pin
         (= (:certificate-pin certificate)
            (identity/digest (dissoc certificate :certificate-pin)))}]
    {:valid? (every? true? (vals clauses))
     :clauses clauses
     :projected projected}))

(defn seal [certificate]
  (assoc certificate :certificate-pin (identity/digest certificate)))
