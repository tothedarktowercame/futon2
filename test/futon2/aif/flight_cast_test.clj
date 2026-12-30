(ns futon2.aif.flight-cast-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.flight-driver :as fd]))

(deftest the-driver-flags-reach-the-plan
  (is (= {:author "a" :reviewer "b" :repair-reviewer {:absent :no-repair-reviewer-given}}
         (:cast (fd/resolved-steps (fd/parse-args ["--chosen-target" "M" "--author" "a" "--reviewer" "b"])))))
  (is (= {:author {:absent :no-author-given} :reviewer {:absent :no-reviewer-given}
          :repair-reviewer {:absent :no-repair-reviewer-given}}
         (:cast (fd/resolved-steps {})))))
