(ns ai-papers.cache
  (:require [clojure.java.io :as io]
            [clojure.edn :as edn])
  (:import [java.io File]
           [java.time Instant]))

(def cache-dir
  (str (System/getProperty "user.home") "/.cache/ai-papers-cli"))

(def default-ttl-minutes 30)

(defn- ensure-dir! []
  (.mkdirs (io/file cache-dir)))

(defn- cache-file ^File [key]
  (io/file cache-dir (str (hash key) ".edn")))

(defn- now-epoch []
  (.getEpochSecond (Instant/now)))

(defn get-cached
  "キャッシュからデータを取得。TTL切れの場合はnilを返す。"
  [key & [{:keys [ttl-minutes] :or {ttl-minutes default-ttl-minutes}}]]
  (let [f (cache-file key)]
    (when (.exists f)
      (try
        (let [entry (edn/read-string (slurp f))
              age-sec (- (now-epoch) (:timestamp entry 0))]
          (when (< age-sec (* ttl-minutes 60))
            (:data entry)))
        (catch Exception _ nil)))))

(defn put-cache!
  "データをキャッシュに保存する。"
  [key data]
  (ensure-dir!)
  (spit (cache-file key)
        (pr-str {:timestamp (now-epoch)
                 :key key
                 :data data})))

(defn cached
  "キャッシュがあればそれを返し、なければfを実行してキャッシュに保存する。"
  [key f & [{:keys [ttl-minutes] :as opts}]]
  (or (get-cached key opts)
      (let [result (f)]
        (when (seq result)
          (put-cache! key result))
        result)))

(defn clear-cache!
  "キャッシュを全削除する。"
  []
  (let [dir (io/file cache-dir)]
    (when (.exists dir)
      (doseq [f (.listFiles dir)
              :when (.isFile f)]
        (.delete f))
      true)))
