(ns ai-papers.arxiv
  (:require [ai-papers.http :as http]
            [ai-papers.cache :as cache]
            [clojure.data.xml :as xml]
            [clojure.string :as str])
  (:import [java.net URLEncoder]))

(def base-url "https://export.arxiv.org/api/query")

(def default-categories
  "デフォルトのAI/MLカテゴリ"
  ["cs.AI" "cs.LG"])

(def all-ai-categories
  "全AI/ML関連カテゴリ"
  {"cs.AI"   "Artificial Intelligence"
   "cs.LG"   "Machine Learning"
   "cs.CL"   "Computation and Language (NLP)"
   "cs.CV"   "Computer Vision"
   "cs.NE"   "Neural and Evolutionary Computing"
   "stat.ML" "Machine Learning (Statistics)"})

;; --- XML Parsing ---

(defn- tag-local-name [element]
  (when-let [t (:tag element)]
    (if (keyword? t) (name t) (str t))))

(defn- find-children [children tag-str]
  (filter #(= tag-str (tag-local-name %)) children))

(defn- find-child [children tag-str]
  (first (find-children children tag-str)))

(defn- text-content [element]
  (when element
    (->> (:content element)
         (filter string?)
         (str/join)
         str/trim)))

(defn- parse-entry [entry]
  (let [children  (:content entry)
        get-text  #(text-content (find-child children %))
        authors   (->> (find-children children "author")
                       (mapv #(text-content (find-child (:content %) "name"))))
        links     (->> (find-children children "link")
                       (map :attrs))
        pdf-url   (->> links
                       (filter #(= "application/pdf" (:type %)))
                       first :href)
        categories (->> (find-children children "category")
                        (mapv #(get-in % [:attrs :term])))
        id-raw    (get-text "id")
        arxiv-id  (when id-raw
                    (-> id-raw (str/split #"/") last (str/split #"v") first))]
    {:id         arxiv-id
     :title      (some-> (get-text "title") (str/replace #"\s+" " "))
     :summary    (some-> (get-text "summary") (str/replace #"\s+" " "))
     :authors    authors
     :published  (get-text "published")
     :updated    (get-text "updated")
     :categories categories
     :pdf-url    pdf-url
     :url        (str "https://arxiv.org/abs/" arxiv-id)
     :source     :arxiv}))

(defn- parse-feed [xml-str]
  (let [parsed (xml/parse-str xml-str)]
    (->> (:content parsed)
         (filter #(= "entry" (tag-local-name %)))
         (mapv parse-entry))))

;; --- Query Building ---

(defn- encode [s]
  (URLEncoder/encode (str s) "UTF-8"))

(defn- build-query
  "arXiv検索クエリを構築する"
  [query category]
  (let [cat-part (str "cat:" category)]
    (if (str/blank? query)
      cat-part
      (str "all:" (encode query) "+AND+" cat-part))))

(defn- build-url [search-query {:keys [max-results start sort-by sort-order]
                                 :or {start 0
                                      sort-by "submittedDate"
                                      sort-order "descending"}}]
  (str base-url
       "?search_query=" search-query
       "&start=" start
       "&max_results=" max-results
       "&sortBy=" sort-by
       "&sortOrder=" sort-order))

;; --- Public API ---

(defn search-papers
  "arXivでAI/ML論文を検索する"
  [query & [{:keys [max-results category start]
             :or {max-results 20
                  category "cs.AI"
                  start 0}}]]
  (let [cache-key {:source :arxiv-search :query query :category category
                   :max-results max-results :start start}]
    (cache/cached cache-key
      (fn []
        (let [search-query (build-query query category)
              url (build-url search-query {:max-results max-results :start start})
              result (http/get-xml url {:retries 2 :retry-delay 5000})]
          (if (:ok result)
            (parse-feed (:data result))
            [])))
      {:ttl-minutes 30})))

(defn fetch-recent
  "AI/ML分野の最新論文を取得する（複数カテゴリ）"
  ([] (fetch-recent {}))
  ([{:keys [max-results categories]
     :or {max-results 20
          categories default-categories}}]
   (let [per-cat (max 1 (quot max-results (count categories)))
         results (reduce
                   (fn [acc cat-name]
                     (when (pos? (count acc))
                       (Thread/sleep 3000))
                     (let [papers (search-papers "" {:max-results per-cat
                                                     :category cat-name})]
                       (into acc papers)))
                   []
                   categories)
         seen-ids (volatile! #{})]
     (->> results
          (filter (fn [p]
                    (let [id (:id p)]
                      (when (and id (not (@seen-ids id)))
                        (vswap! seen-ids conj id)
                        true))))
          (sort-by :published #(compare %2 %1))
          (take max-results)
          vec))))

(defn fetch-paper
  "arXiv IDから論文詳細を取得する"
  [arxiv-id]
  (let [url (str base-url "?id_list=" (encode arxiv-id))
        result (http/get-xml url)]
    (when (:ok result)
      (first (parse-feed (:data result))))))
