;; R4, observation by step: Lean `DarkTower.AIF.ClickForwardModel` states that a
;; click's observation at step t of H is the waiting kernel when t < H and the
;; terminal kernel when t = H (`clickObservationSchedule`, theorems
;; `clickObservationSchedule_two_step_one` / `_two_step_two`). The Lean takes the
;; two kernels as arguments; this script checks that the Clojure observation
;; model switches between a waiting and a terminal emission at the same steps.
;; It does not check the contents of the terminal kernel against Lean.
;;
;;   clojure -M scripts/wm_alignment_r4_clocked.clj
(require '[futon2.aif.cascade-shape-g :as shape]
         '[futon2.aif.observation-model :as observation-model])

(def model
  (shape/class-emission-model
   :T #{[:T :accept]} #{[:T :accept]} 2 :focused
   {:status :synthetic :source "wm_alignment_r4_clocked fixture"}))

(def waiting {:ending/not-yet-evaluated 1})

(def cases
  ;; [tau state lean-kernel expected]
  [[1 #{[:T :accept]} :waiting waiting]
   [1 #{} :waiting waiting]
   [2 #{[:T :accept]} :terminal {:focused 1}]
   [2 #{} :terminal {:stop-the-line 1}]])

(let [results (for [[tau s kernel expected] cases
                    :let [got (:prediction (observation-model/query
                                            model {:op :score :belief {s 1} :tau tau :target :T}))]]
                {:tau tau :state s :lean-kernel kernel :expected expected :clojure got
                 :agree? (and (= expected got) (= (= kernel :waiting) (= got waiting)))})]
  (doseq [r results] (prn r))
  (println "cases:" (count results) "agree:" (count (filter :agree? results)))
  (shutdown-agents)
  (System/exit (if (every? :agree? results) 0 1)))
