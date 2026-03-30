(ns ai-papers.core
  (:require [ai-papers.huggingface :as hf]
            [ai-papers.arxiv :as arxiv]
            [ai-papers.format :as fmt]
            [ai-papers.cache :as cache]
            [clojure.string :as str]))

;; --- Commands ---

(defn cmd-daily [{:keys [limit format]}]
  (println (fmt/dim "Fetching daily papers from Hugging Face..."))
  (let [papers (hf/fetch-daily-papers {:limit limit})]
    (fmt/output format "Hugging Face Daily Papers" papers)))

(defn cmd-search [{:keys [query limit format category]}]
  (println (fmt/dim (str "Searching \"" query "\"...")))
  (let [hf-papers  (try (hf/search-papers query {:limit limit})
                        (catch Exception e
                          (println (fmt/colorize :red (str "  HuggingFace error: " (.getMessage e))))
                          []))
        arxiv-papers (try (arxiv/search-papers query {:max-results limit
                                                       :category (or category "cs.AI")})
                          (catch Exception e
                            (println (fmt/colorize :red (str "  arXiv error: " (.getMessage e))))
                            []))]
    (fmt/output format "Hugging Face" hf-papers)
    (fmt/output format "arXiv" arxiv-papers)))

(defn cmd-arxiv [{:keys [limit format category]}]
  (println (fmt/dim "Fetching recent AI papers from arXiv..."))
  (let [cats (if category [category] arxiv/default-categories)
        papers (try (arxiv/fetch-recent {:max-results limit :categories cats})
                    (catch Exception e
                      (println (fmt/colorize :red (str "  arXiv error: " (.getMessage e))))
                      []))]
    (fmt/output format "arXiv Recent Papers" papers)))

(defn cmd-all [{:keys [limit format category]}]
  (println (fmt/dim "Fetching from all sources..."))
  (let [hf-papers    (try (hf/fetch-daily-papers {:limit limit})
                          (catch Exception _ []))
        arxiv-papers (try (let [cats (if category [category] arxiv/default-categories)]
                            (arxiv/fetch-recent {:max-results limit :categories cats}))
                          (catch Exception _ []))
        all-papers   (->> (concat hf-papers arxiv-papers)
                          (sort-by :published #(compare (str %2) (str %1)))
                          (take (* 2 limit))
                          vec)]
    (fmt/output format "All Sources" all-papers)))

(defn cmd-paper [{:keys [paper-id format]}]
  (when-not paper-id
    (println (fmt/colorize :red "Paper ID is required: clj -M:run paper <arxiv-id>"))
    (System/exit 1))
  (println (fmt/dim (str "Fetching paper " paper-id "...")))
  (let [paper (or (hf/fetch-paper paper-id)
                  (arxiv/fetch-paper paper-id))]
    (if paper
      (fmt/output format "Paper Detail" [paper])
      (println (fmt/colorize :red (str "Paper not found: " paper-id))))))

(defn cmd-categories [_]
  (println)
  (println (fmt/bold "Available arXiv AI/ML Categories"))
  (println (apply str (repeat 40 "\u2500")))
  (doseq [[k v] (sort-by key arxiv/all-ai-categories)]
    (println (str "  " (fmt/colorize :cyan k) "  " (fmt/dim v))))
  (println)
  (println (fmt/dim "Usage: clj -M:run arxiv --category cs.CL")))

(defn cmd-clear-cache [_]
  (if (cache/clear-cache!)
    (println (fmt/colorize :green "Cache cleared."))
    (println (fmt/dim "No cache to clear."))))

;; --- CLI Argument Parsing ---

(def valid-formats #{"table" "json" "edn"})
(def valid-commands #{"daily" "search" "arxiv" "all" "paper" "categories" "clear-cache" "help"})

(defn parse-args [args]
  (loop [remaining (vec args)
         opts {:limit 10 :format :table}]
    (if (empty? remaining)
      opts
      (let [arg (first remaining)
            rest-args (subvec remaining 1)]
        (cond
          ;; --limit N
          (= "--limit" arg)
          (if (and (seq rest-args) (re-matches #"\d+" (first rest-args)))
            (recur (subvec rest-args 1)
                   (assoc opts :limit (Integer/parseInt (first rest-args))))
            (do (println (fmt/colorize :red "--limit requires a number"))
                (System/exit 1)))

          ;; --format table|json|edn
          (= "--format" arg)
          (if (and (seq rest-args) (valid-formats (first rest-args)))
            (recur (subvec rest-args 1)
                   (assoc opts :format (keyword (first rest-args))))
            (do (println (fmt/colorize :red (str "--format must be one of: " (str/join ", " valid-formats))))
                (System/exit 1)))

          ;; --category cs.XX
          (= "--category" arg)
          (if (seq rest-args)
            (recur (subvec rest-args 1)
                   (assoc opts :category (first rest-args)))
            (do (println (fmt/colorize :red "--category requires a value"))
                (System/exit 1)))

          ;; --no-color
          (= "--no-color" arg)
          (do (alter-var-root #'fmt/*color-enabled* (constantly false))
              (recur rest-args opts))

          ;; --no-cache
          (= "--no-cache" arg)
          (recur rest-args (assoc opts :no-cache true))

          ;; command
          (nil? (:command opts))
          (recur rest-args (assoc opts :command arg))

          ;; query / paper-id (positional after command)
          (nil? (:query opts))
          (recur rest-args (assoc opts :query arg :paper-id arg))

          ;; multi-word query
          :else
          (recur rest-args (update opts :query str " " arg)))))))

;; --- Usage ---

(defn print-usage []
  (println)
  (println (fmt/bold "AI Papers CLI") (fmt/dim "- Fetch AI/ML papers from Hugging Face & arXiv"))
  (println)
  (println (fmt/bold "Commands:"))
  (println (str "  " (fmt/colorize :cyan "daily")          "         Trending papers from Hugging Face"))
  (println (str "  " (fmt/colorize :cyan "search <query>") " Search both sources by keyword"))
  (println (str "  " (fmt/colorize :cyan "arxiv")          "         Recent AI/ML papers from arXiv"))
  (println (str "  " (fmt/colorize :cyan "all")            "           Combined results from all sources"))
  (println (str "  " (fmt/colorize :cyan "paper <id>")     "     Fetch details for a specific paper"))
  (println (str "  " (fmt/colorize :cyan "categories")     "    List available arXiv categories"))
  (println (str "  " (fmt/colorize :cyan "clear-cache")    "   Clear the local cache"))
  (println)
  (println (fmt/bold "Options:"))
  (println (str "  " (fmt/dim "--limit N")      "         Number of papers (default: 10)"))
  (println (str "  " (fmt/dim "--format TYPE")  "    Output format: table, json, edn"))
  (println (str "  " (fmt/dim "--category CAT") "  arXiv category filter (e.g. cs.CL)"))
  (println (str "  " (fmt/dim "--no-color")     "       Disable colored output"))
  (println (str "  " (fmt/dim "--no-cache")     "       Bypass cache"))
  (println)
  (println (fmt/bold "Examples:"))
  (println (fmt/dim "  clj -M:run daily --limit 5"))
  (println (fmt/dim "  clj -M:run search \"large language model\" --format json"))
  (println (fmt/dim "  clj -M:run arxiv --category cs.CL --limit 20"))
  (println (fmt/dim "  clj -M:run paper 2301.07041"))
  (println (fmt/dim "  clj -M:run all --format edn > papers.edn"))
  (println))

;; --- Main ---

(defn -main [& args]
  (if (empty? args)
    (print-usage)
    (let [opts (parse-args args)]
      (when (:no-cache opts)
        (alter-var-root #'cache/default-ttl-minutes (constantly 0)))
      (case (:command opts)
        "daily"       (cmd-daily opts)
        "search"      (if (:query opts)
                        (cmd-search opts)
                        (do (println (fmt/colorize :red "Query required: clj -M:run search <query>"))
                            (System/exit 1)))
        "arxiv"       (cmd-arxiv opts)
        "all"         (cmd-all opts)
        "paper"       (cmd-paper opts)
        "categories"  (cmd-categories opts)
        "clear-cache" (cmd-clear-cache opts)
        "help"        (print-usage)
        (do (println (fmt/colorize :red (str "Unknown command: " (:command opts))))
            (print-usage)
            (System/exit 1))))))
