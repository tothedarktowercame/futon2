;; bb -cp ~/code/futon2/src decode.clj < reply
;; The War Machine's own reply decoder, for the Python driver: one fenced or one
;; balanced JSON object with prose around it, nothing wider. Prints
;; {"ok":true,"object":{..}} or {"ok":false,"error":"<parser error>"}; the error
;; is what a format-correction round quotes back to the author.
(require '[futon2.aif.handoff-contract :as handoff] '[cheshire.core :as json])
(let [raw (slurp *in*) value (handoff/response-json-object raw)]
  (println (json/generate-string
            (if (map? value)
              {:ok true :object value}
              {:ok false :error (handoff/response-parse-error {:state "done" :result raw})}))))
