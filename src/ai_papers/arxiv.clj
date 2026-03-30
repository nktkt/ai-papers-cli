(ns ai-papers.arxiv
  (:require [clj-http.client :as http]
            [clojure.data.xml :as xml]
            [clojure.string :as str]))

(def base-url "https://export.arxiv.org/api/query")

(def default-categories
  "デフォルトのAI/MLカテゴリ（レート制限を考慮して主要2カテ��リ）"
  ["cs.AI" "cs.LG"])

(def all-ai-categories
  "全AI/ML関連カテゴリ"
  ["cs.AI" "cs.LG" "cs.CL" "cs.CV" "cs.NE" "stat.ML"])

(defn- tag-local-name [element]
  (when-let [t (:tag element)]
    (if (keyword? t)
      (name t)
      (str t))))

(defn- find-children [children tag-str]
  (->> children
       (filter #(= tag-str (tag-local-name %)))))

(defn- find-child [children tag-str]
  (first (find-children children tag-str)))

(defn- text-content [element]
  (when element
    (->> (:content element)
         (filter string?)
         (apply str)
         str/trim)))

(defn- parse-entry
  "Atom XMLのentryを��文マップに変換する"
  [entry]
  (let [children (:content entry)
        get-text #(text-content (find-child children %))
        authors (->> (find-children children "author")
                     (mapv (fn [a]
                             (text-content (find-child (:content a) "name")))))
        links (->> (find-children children "link")
                   (map :attrs))
        pdf-url (->> links
                     (filter #(= "application/pdf" (:type %)))
                     first
                     :href)
        categories (->> (find-children children "category")
                        (mapv #(get-in % [:attrs :term])))
        id-raw (get-text "id")
        arxiv-id (when id-raw (last (str/split id-raw #"/")))]
    {:id arxiv-id
     :title (some-> (get-text "title")
                    (str/replace #"\s+" " "))
     :summary (some-> (get-text "summary")
                      (str/replace #"\s+" " "))
     :authors authors
     :published (get-text "published")
     :updated (get-text "updated")
     :categories categories
     :pdf-url pdf-url
     :url (str "https://arxiv.org/abs/" arxiv-id)
     :source :arxiv}))

(defn- parse-feed [xml-str]
  (let [parsed (xml/parse-str xml-str)
        entries (->> (:content parsed)
                     (filter #(= "entry" (tag-local-name %))))]
    (mapv parse-entry entries)))

(defn search-papers
  "arXivでAI/ML論文を検索する"
  [query & [{:keys [max-results category]
             :or {max-results 20
                  category "cs.AI"}}]]
  (let [search-query (if (str/blank? query)
                       (str "cat:" category)
                       (str "all:" (str/replace query #"\s+" "+")
                            "+AND+cat:" category))
        url (str base-url
                 "?search_query=" search-query
                 "&start=0"
                 "&max_results=" max-results
                 "&sortBy=submittedDate"
                 "&sortOrder=descending")
        resp (http/get url {:throw-exceptions false})]
    (if (= 200 (:status resp))
      (parse-feed (:body resp))
      (do (when (= 429 (:status resp))
            (println "  arXiv レート制限中です。しばらく待ってから再実行してください。"))
          (when (and (not= 429 (:status resp)) (not= 200 (:status resp)))
            (println (str "  arXiv API エラー (HTTP " (:status resp) ")")))
          []))))

(defn fetch-recent
  "AI/ML分野���最新論文を取得する（複数カテゴリ）"
  ([] (fetch-recent {}))
  ([{:keys [max-results categories]
     :or {max-results 20
          categories default-categories}}]
   (let [per-cat (max 1 (quot max-results (count categories)))
         results (reduce
                   (fn [acc cat]
                     (when (seq acc) (Thread/sleep 3000))
                     (let [papers (search-papers "" {:max-results per-cat
                                                     :category cat})]
                       (into acc papers)))
                   []
                   categories)
         seen (atom #{})]
     (->> results
          (filter (fn [p]
                    (when-not (@seen (:id p))
                      (swap! seen conj (:id p))
                      true)))
          (sort-by :published #(compare %2 %1))
          (take max-results)
          vec))))
