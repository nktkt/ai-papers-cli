(ns ai-papers.core
  (:require [ai-papers.huggingface :as hf]
            [ai-papers.arxiv :as arxiv]
            [clojure.string :as str]))

(defn- truncate [s n]
  (if (> (count s) n)
    (str (subs s 0 n) "...")
    s))

(defn- print-paper [i paper]
  (println (format "\n[%d] %s" (inc i) (:title paper)))
  (println (str "    著者: " (str/join ", " (take 3 (:authors paper)))
                (when (> (count (:authors paper)) 3) " ほか")))
  (when (:published paper)
    (println (str "    日付: " (subs (str (:published paper)) 0 (min 10 (count (str (:published paper))))))))
  (println (str "    URL:  " (:url paper)))
  (when (:summary paper)
    (println (str "    概要: " (truncate (:summary paper) 150)))))

(defn- print-results [source papers]
  (let [line (apply str (repeat 60 "="))]
    (println (str "\n" line))
    (println (str " " source " — " (count papers) " 件"))
    (println line)
    (if (empty? papers)
      (println "  結果なし")
      (dorun (map-indexed print-paper papers)))))

(defn cmd-daily
  "HuggingFaceのデイリーペーパーを表示"
  [{:keys [limit]}]
  (println "HuggingFace デイリーペーパーを取得中...")
  (let [papers (hf/fetch-daily-papers {:limit limit})]
    (print-results "HuggingFace Daily Papers" papers)))

(defn cmd-search
  "両ソースからキーワード検索"
  [{:keys [query limit]}]
  (println (str "\"" query "\" を検索中..."))
  (let [hf-papers (try (hf/search-papers query {:limit limit})
                       (catch Exception e
                         (println (str "  HuggingFace エラー: " (.getMessage e)))
                         []))
        arxiv-papers (try (arxiv/search-papers query {:max-results limit})
                         (catch Exception e
                           (println (str "  arXiv エラー: " (.getMessage e)))
                           []))]
    (print-results "HuggingFace" hf-papers)
    (print-results "arXiv" arxiv-papers)))

(defn cmd-arxiv
  "arXivから最新AI論文を取得"
  [{:keys [limit]}]
  (println "arXiv 最新AI論文を取得中...")
  (let [papers (arxiv/fetch-recent {:max-results limit})]
    (print-results "arXiv Recent AI Papers" papers)))

(defn- print-usage []
  (println "
AI Papers CLI — HuggingFaceとarXivからAI論文を取得

使い方:
  clj -M:run daily              HuggingFaceのデイリーペーパー
  clj -M:run search <query>     キーワードで両ソースを検索
  clj -M:run arxiv              arXivの最新AI/ML論文

オプション:
  --limit N                     取得件数 (デフォルト: 10)
"))

(defn parse-args [args]
  (loop [remaining args
         opts {:limit 10}]
    (if (empty? remaining)
      opts
      (let [[arg & rest] remaining]
        (cond
          (= "--limit" arg)
          (recur (drop 1 rest) (assoc opts :limit (Integer/parseInt (first rest))))

          (nil? (:command opts))
          (recur rest (assoc opts :command arg))

          (nil? (:query opts))
          (recur rest (assoc opts :query arg))

          :else
          (recur rest (update opts :query str " " arg)))))))

(defn -main [& args]
  (if (empty? args)
    (print-usage)
    (let [opts (parse-args args)]
      (case (:command opts)
        "daily"  (cmd-daily opts)
        "search" (if (:query opts)
                   (cmd-search opts)
                   (println "検索キーワードを指定してください: clj -M:run search <query>"))
        "arxiv"  (cmd-arxiv opts)
        (do (println (str "不明なコマンド: " (:command opts)))
            (print-usage))))))
