(ns ai-papers.huggingface
  (:require [ai-papers.http :as http]
            [ai-papers.cache :as cache]))

(def base-url "https://huggingface.co/api")

(defn- normalize-paper
  "APIレスポンスを統一フォーマットに変換する"
  [entry]
  (let [paper (:paper entry)
        id (:id paper)]
    {:id        id
     :title     (:title paper)
     :summary   (:summary paper)
     :authors   (mapv :name (:authors paper))
     :published (:publishedAt (or entry paper))
     :upvotes   (:upvotes paper)
     :url       (str "https://huggingface.co/papers/" id)
     :pdf-url   (str "https://arxiv.org/pdf/" id)
     :source    :huggingface}))

(defn fetch-daily-papers
  "HuggingFaceのデイリーペーパーを取得する"
  ([] (fetch-daily-papers {}))
  ([{:keys [limit date] :or {limit 20}}]
   (let [cache-key {:source :hf-daily :limit limit :date date}]
     (cache/cached cache-key
       (fn []
         (let [params (cond-> {:limit limit}
                        date (assoc :date date))
               result (http/get-json (str base-url "/daily_papers")
                                     {:query-params params})]
           (if (:ok result)
             (mapv normalize-paper (:data result))
             [])))
       {:ttl-minutes 15}))))

(defn search-papers
  "キーワードで論文を検索する"
  [query & [{:keys [limit] :or {limit 20}}]]
  (let [cache-key {:source :hf-search :query query :limit limit}]
    (cache/cached cache-key
      (fn []
        (let [result (http/get-json (str base-url "/papers/search")
                                    {:query-params {:q query :limit limit}})]
          (if (:ok result)
            (mapv normalize-paper (:data result))
            [])))
      {:ttl-minutes 10})))

(defn fetch-paper
  "論文IDから詳細を取得する"
  [paper-id]
  (let [result (http/get-json (str base-url "/papers/" paper-id))]
    (when (:ok result)
      (let [paper (:data result)]
        {:id        (:id paper)
         :title     (:title paper)
         :summary   (:summary paper)
         :authors   (mapv :name (:authors paper))
         :published (:publishedAt paper)
         :upvotes   (:upvotes paper)
         :url       (str "https://huggingface.co/papers/" (:id paper))
         :pdf-url   (str "https://arxiv.org/pdf/" (:id paper))
         :source    :huggingface}))))
