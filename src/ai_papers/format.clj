(ns ai-papers.format
  (:require [clojure.string :as str]
            [cheshire.core :as json]))

;; --- ANSI Colors ---

(def ^:dynamic *color-enabled* true)

(def colors
  {:reset   "\033[0m"
   :bold    "\033[1m"
   :dim     "\033[2m"
   :red     "\033[31m"
   :green   "\033[32m"
   :yellow  "\033[33m"
   :blue    "\033[34m"
   :magenta "\033[35m"
   :cyan    "\033[36m"
   :white   "\033[37m"})

(defn colorize [color s]
  (if *color-enabled*
    (str (colors color) s (:reset colors))
    s))

(defn bold [s] (colorize :bold s))
(defn dim [s] (colorize :dim s))

;; --- Formatting Helpers ---

(defn truncate [s n]
  (when s
    (if (> (count s) n)
      (str (subs s 0 n) "...")
      s)))

(defn format-date [s]
  (when (and s (>= (count s) 10))
    (subs s 0 10)))

(defn format-authors [authors]
  (let [names (take 3 authors)
        suffix (when (> (count authors) 3) " et al.")]
    (str (str/join ", " names) suffix)))

;; --- Table Output ---

(defn- print-paper-table [i paper]
  (println)
  (println (str (colorize :cyan (format "[%d]" (inc i))) " "
                (bold (:title paper))))
  (when (seq (:authors paper))
    (println (str "    " (dim "Authors: ") (format-authors (:authors paper)))))
  (when (:published paper)
    (println (str "    " (dim "Date:    ") (format-date (str (:published paper))))))
  (when (:upvotes paper)
    (println (str "    " (dim "Upvotes: ") (colorize :yellow (str (:upvotes paper))))))
  (when (:categories paper)
    (println (str "    " (dim "Tags:    ")
                  (str/join " " (map #(colorize :magenta (str "[" % "]")) (take 5 (:categories paper)))))))
  (println (str "    " (dim "URL:     ") (colorize :blue (:url paper))))
  (when (:pdf-url paper)
    (println (str "    " (dim "PDF:     ") (colorize :blue (:pdf-url paper)))))
  (when (:summary paper)
    (println (str "    " (dim "Summary: ") (truncate (:summary paper) 200)))))

(defn print-section [source papers]
  (let [line (apply str (repeat 64 "\u2500"))]
    (println)
    (println (str (colorize :green "\u250C") (colorize :green line)))
    (println (str (colorize :green "\u2502") " " (bold source)
                  (dim (str " \u2014 " (count papers) " papers"))))
    (println (str (colorize :green "\u2514") (colorize :green line)))
    (if (empty? papers)
      (println (str "  " (dim "No results")))
      (dorun (map-indexed print-paper-table papers)))))

;; --- JSON Output ---

(defn- paper->json-map [paper]
  (-> paper
      (dissoc :source)
      (update :authors vec)))

(defn print-json [papers]
  (println (json/generate-string (mapv paper->json-map papers) {:pretty true})))

;; --- EDN Output ---

(defn print-edn [papers]
  (binding [*print-length* nil]
    (prn (mapv #(dissoc % :source) papers))))

;; --- Dispatch ---

(defn output [format-type source papers]
  (case format-type
    :json  (print-json papers)
    :edn   (print-edn papers)
    :table (print-section source papers)
    (print-section source papers)))
