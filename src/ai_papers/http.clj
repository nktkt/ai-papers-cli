(ns ai-papers.http
  (:require [clj-http.client :as http]
            [cheshire.core :as json]))

(def default-opts
  {:connect-timeout 15000
   :socket-timeout  30000
   :throw-exceptions false
   :headers {"User-Agent" "ai-papers-cli/1.0 (https://github.com/nktkt/ai-papers-cli)"}})

(defn- safe-request [request-fn]
  (try
    (request-fn)
    (catch java.net.SocketTimeoutException _
      {:ok false :status 0 :error "Connection timed out"})
    (catch java.net.UnknownHostException _
      {:ok false :status 0 :error "DNS resolution failed (check network)"})
    (catch Exception e
      {:ok false :status 0 :error (.getMessage e)})))

(defn get-json
  "GETリクエストを送り、JSONレスポンスをパースして返す。
   失敗時は {:ok false :error ... :status ...} を返す。"
  [url & [{:keys [query-params retries retry-delay]
           :or {retries 2 retry-delay 3000}}]]
  (safe-request
    (fn []
      (loop [n 0]
        (let [resp (http/get url (merge default-opts
                                        {:as :json}
                                        (when query-params
                                          {:query-params query-params})))]
          (cond
            (= 200 (:status resp))
            {:ok true :data (:body resp)}

            (and (= 429 (:status resp)) (< n retries))
            (do (Thread/sleep retry-delay)
                (recur (inc n)))

            :else
            {:ok false
             :status (:status resp)
             :error (str "HTTP " (:status resp))}))))))

(defn get-xml
  "GETリクエストを送り、XML文字列を返す。
   失敗時は {:ok false :error ... :status ...} を返す。"
  [url & [{:keys [retries retry-delay]
           :or {retries 2 retry-delay 5000}}]]
  (safe-request
    (fn []
      (loop [n 0]
        (let [resp (http/get url (merge default-opts {:as :string}))]
          (cond
            (= 200 (:status resp))
            {:ok true :data (:body resp)}

            (and (= 429 (:status resp)) (< n retries))
            (do (Thread/sleep retry-delay)
                (recur (inc n)))

            :else
            {:ok false
             :status (:status resp)
             :error (str "HTTP " (:status resp))}))))))
