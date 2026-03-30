(ns ai-papers.huggingface
  (:require [clj-http.client :as http]
            [cheshire.core :as json]))

(def base-url "https://huggingface.co/api")

(defn fetch-daily-papers
  "今日のデイリーペーパーを取得する"
  ([] (fetch-daily-papers {}))
  ([{:keys [limit date] :or {limit 20}}]
   (let [params (cond-> {:limit limit}
                  date (assoc :date date))
         resp (http/get (str base-url "/daily_papers")
                        {:query-params params
                         :as :json
                         :throw-exceptions false})]
     (if (= 200 (:status resp))
       (->> (:body resp)
            (map (fn [entry]
                   (let [paper (:paper entry)]
                     {:id (:id paper)
                      :title (:title paper)
                      :summary (:summary paper)
                      :authors (mapv :name (:authors paper))
                      :published (:publishedAt entry)
                      :url (str "https://huggingface.co/papers/" (:id paper))
                      :source :huggingface}))))
       (throw (ex-info "HuggingFace API error"
                       {:status (:status resp)
                        :body (:body resp)}))))))

(defn search-papers
  "キーワードで論文を検索する"
  [query & [{:keys [limit] :or {limit 20}}]]
  (let [resp (http/get (str base-url "/papers/search")
                       {:query-params {:q query :limit limit}
                        :as :json
                        :throw-exceptions false})]
    (if (= 200 (:status resp))
      (->> (:body resp)
           (map (fn [entry]
                  (let [paper (:paper entry)]
                    {:id (:id paper)
                     :title (:title paper)
                     :summary (:summary paper)
                     :authors (mapv :name (:authors paper))
                     :published (:publishedAt paper)
                     :url (str "https://huggingface.co/papers/" (:id paper))
                     :source :huggingface}))))
      (throw (ex-info "HuggingFace search error"
                      {:status (:status resp)
                       :body (:body resp)})))))
