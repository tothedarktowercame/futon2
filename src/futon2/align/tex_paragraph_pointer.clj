(ns futon2.align.tex-paragraph-pointer
  "Resolve a titled LaTeX paragraph as a content-hashed unit."
  (:require [clojure.java.io :as io]
            [clojure.string :as str]))

(defn- matching-brace
  "Index of the brace closing the opening brace at `open`, or nil."
  [text open]
  (loop [index (inc open) depth 1]
    (when (< index (count text))
      (let [c (.charAt text index)
            escaped? (and (pos? index) (= \\ (.charAt text (dec index))))]
        (cond
          (and (= c \{) (not escaped?)) (recur (inc index) (inc depth))
          (and (= c \}) (not escaped?) (= depth 1)) index
          (and (= c \}) (not escaped?)) (recur (inc index) (dec depth))
          :else (recur (inc index) depth))))))

(defn- commented-out?
  "True when an unescaped % stands between the start of the line and `index`,
  so TeX never reads what is at `index`."
  [text index]
  (let [line-start (inc (or (str/last-index-of text "\n" (dec index)) -1))
        before (if (pos? index) (subs text line-start index) "")]
    (boolean (re-find #"(?<!\\)%" before))))

(defn- paragraph-headings [text]
  (loop [from 0 found []]
    (if-let [start (str/index-of text "\\paragraph{" from)]
      (let [open (+ start (count "\\paragraph"))
            close (when-not (commented-out? text start) (matching-brace text open))]
        (if close
          (recur (inc close)
                 (conj found {:start start :heading (subs text (inc open) close)}))
          (recur (+ start (count "\\paragraph{")) found)))
      found)))

(defn- title-match? [title heading]
  (and (str/starts-with? heading title)
       (let [tail (subs heading (count title))]
         (or (empty? tail)
             (str/starts-with? tail " (")
             (str/starts-with? tail ".")))))

(defn- next-heading [text from]
  (let [positions (keep #(str/index-of text % from)
                        ["\\paragraph{" "\\subsubsection{" "\\subsection{" "\\section{"])]
    (when (seq positions) (apply min positions))))

(defn- normalized-unit [source]
  (str (->> (str/split-lines source)
            (map #(str/replace % #"[ \t]+$" ""))
            (str/join "\n"))
       "\n"))

(defn- sha256 [text]
  (let [bytes (.digest (java.security.MessageDigest/getInstance "SHA-256")
                       (.getBytes text "UTF-8"))]
    (apply str (map #(format "%02x" (bit-and % 0xff)) bytes))))

(defn resolve-paragraph
  "Resolve {:repo-root R :file relative :title title :unit-sha256 expected-or-nil}.
  Results are :ok, :changed, :missing, or :ambiguous data, never exceptions for
  missing files/headings or duplicate headings."
  [{:keys [repo-root file title unit-sha256]}]
  (let [target (io/file repo-root file)]
    (if-not (.isFile target)
      {:status :missing :reason :no-file :file file :title title}
      (let [text (slurp target)
            matches (filterv #(title-match? title (:heading %))
                             (paragraph-headings text))]
        (cond
          (empty? matches) {:status :missing :reason :no-heading :file file :title title}
          (> (count matches) 1) {:status :ambiguous :file file :title title
                                 :count (count matches)
                                 :lines (mapv #(inc (count (re-seq #"\n" (subs text 0 (:start %))))) matches)}
          :else
          (let [start (:start (first matches))
                end (or (next-heading text (inc start)) (count text))
                line (inc (count (re-seq #"\n" (subs text 0 start))))
                paragraph-text (subs text start end)
                end-line (+ line (dec (count (str/split-lines paragraph-text))))
                found (sha256 (normalized-unit paragraph-text))
                common {:file file :title title :line line :end-line end-line
                        :text paragraph-text :unit-sha256 found}]
            (if (or (nil? unit-sha256) (= unit-sha256 found))
              (assoc common :status :ok)
              (assoc common :status :changed :expected unit-sha256 :found found))))))))
