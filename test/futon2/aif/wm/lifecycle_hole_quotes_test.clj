(ns futon2.aif.wm.lifecycle-hole-quotes-test
  (:require [clojure.string :as str]
            [clojure.test :refer [deftest is testing]]
            [futon2.aif.wm.lifecycle-hole-enaction-test :as fixture]
            [futon2.aif.wm.lifecycle-hole-fit-lines :as fit]
            [futon2.aif.wm.lifecycle-hole-fit-lines-test :as samples]
            [futon2.aif.wm.lifecycle-hole-lines :as lines]
            [futon2.aif.wm.lifecycle-hole-quotes :as quotes]))

(defn- locate [text quote]
  (quotes/resolve-quote (samples/bytes-of text) quote))

(deftest literal-matching
  (let [literal "a.[b]$"]
    (is (= {:status :ok :start 2 :end 8 :span (samples/span "x a.[b]$!" literal)}
           (locate "x a.[b]$!" literal))))
  (doseq [quote ["absent" "Case" "" " \t\n"]]
    (is (= {:status :refused :reason :absent :count 0} (locate "case" quote)))))

(deftest all-occurrences
  (doseq [[text quote n] [["one one" "one" 2] ["aaaaa" "aaa" 3] ["a b a b a" "a b a" 2]]]
    (is (= {:status :refused :reason :ambiguous :count n} (locate text quote)))))

(deftest wrapped-utf8-quote
  (let [passage "one\r\n\t two three"
        text (str "π🌱 " passage "  !")
        span (samples/span text passage)]
    (is (= {:status :ok :start 7 :end 24 :span span}
           (locate text "\t one two   three \n")))))

(defn- parse-citation [span]
  (let [line (str/replace (samples/fit-line (fixture/example-text))
                          #" if=[^ ]+" (str " if=" span))]
    (get-in (lines/parse-fit-line line) [:fields :if 0])))

(deftest k25-round-trip
  (let [text "α\nread the\n  source."
        {:keys [start end span]} (locate text "read the source")
        parsed (parse-citation span)
        prefix "π\n"
        shift (alength (samples/bytes-of prefix))]
    (is (= [start end] ((juxt :start :end) parsed)))
    (is (= [start end] (#'fit/resolve-span (samples/bytes-of text) parsed)))
    (is (= [(+ shift start) (+ shift end)]
           (#'fit/resolve-span (samples/bytes-of (str prefix text)) parsed)))))

(deftest normalized-versus-exact
  (let [parsed (parse-citation (:span (locate "a b" "a b")))]
    (testing "A second exact run also duplicates the normalized match"
      (is (nil? (#'fit/resolve-span (samples/bytes-of "a b / a b") parsed)))
      (is (= :ambiguous (:reason (locate "a b / a b" "a b")))))
    (testing "A wrapped variant can leave the exact digest unique"
      (is (= [0 3] (#'fit/resolve-span (samples/bytes-of "a b / a\nb") parsed)))
      (is (= {:status :refused :reason :ambiguous :count 2}
             (locate "a b / a\nb" "a b"))))))
