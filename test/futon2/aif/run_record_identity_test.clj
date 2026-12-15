(ns futon2.aif.run-record-identity-test
  (:require [clojure.test :refer [deftest is]]
            [futon2.aif.run-record-identity :as identity]))

(deftest nested-history-cannot-displace-record-ownership
  (let [file (doto (java.io.File/createTempFile "wm-owned-run" ".edn")
               .deleteOnExit)]
    (spit file
          (pr-str {:historical {:run/id "foreign-history"
                                :click/id "foreign-click"}
                   :run/id "owned-run"
                   :click/id "owned-click"}))
    (is (= {:run/id "owned-run" :click/id "owned-click"}
           (identity/read-identity file)))))
