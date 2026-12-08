(ns futon2.aif.m2m-interpretation-seats-test
  (:require [clojure.test :refer [deftest is]]
            [clojure.java.shell :as shell]
            [clojure.string :as str]))
;; Item 15: the click ask (wm.click-ask) is retired; wm_click.sh still
;; accepts --ask-seats and sends interpretation-seats, which futon3c
;; validates and passes along and nothing on the click path reads. Its
;; retirement across futon2 and futon3c is a later packet.
(deftest script-payload-carries-ask-seats
  ;; Execute the script's actual payload builder only: no curl, no click.
  (let [script (slurp "scripts/wm_click.sh")
        builder (re-find #"(?s)  payload=\$\(python3.*?\n\)" script)
        result (shell/sh "bash" "-c"
                         (str "RUNID=test AUTHOR=zai-2 REVIEWER=zai-3 REPAIR=zai-8 ISSUING_CALLER=test G_LAW='' ASK_SEATS=zai-4,zai-5,zai-6\n"
                              builder "\nprintf '%s' \"$payload\"\n"))]
    (is (= 0 (:exit result)))
    (is (str/includes? (:out result) "\"interpretation-seats\": [\"zai-4\", \"zai-5\", \"zai-6\"]"))
    (is (str/includes? script "--ask-seats)"))))

(deftest default-asks-prefer-idle-seats-outside-custom-cast
  (let [function (re-find #"(?s)default_ask_seats\(\) \{.*?\n\}" (slurp "scripts/wm_click.sh"))
        roster "{\"agents\":{\"zai-4\":{\"status\":\"idle\",\"invoke-ready?\":true},\"zai-5\":{\"status\":\"invoking\"},\"zai-6\":{\"status\":\"idle\",\"invoke-ready?\":true},\"zai-7\":{\"status\":\"idle\",\"invoke-ready?\":true},\"zai-9\":{\"status\":\"idle\",\"invoke-ready?\":true}}}"
        result (shell/sh "bash" "-c" (str "AUTHOR=zai-4 REVIEWER=zai-2 REPAIR=zai-8 ISSUING_CALLER=test\n"
                                           function "\ndefault_ask_seats") :in roster)]
    (is (= 0 (:exit result)))
    (is (= "zai-6,zai-7,zai-9" (str/trim (:out result))))))
