import json,re,collections,subprocess
p=json.load(open('/home/joe/code/futon2/resources/wm/concern/pack-v2.json'))
ben={t['id']:set(['capability:'+f for f in t.get('foundations',[])]+['gap:'+f for f in t.get('missing',[])]) for t in p['tokens'] if t['kind']=='benefit'}
per=json.loads(subprocess.check_output(['clojure','-M','-e','(require (quote [cheshire.core :as j])) (println (j/generate-string (:per (read-string (slurp "/tmp/c27/concern/concern-summary.edn")))))'],cwd='/home/joe/code/futon2'))
def linked(a,b): return b in ben.get(a,()) or a in ben.get(b,())
def cls(m,focus):
    pr=m['primary']
    if not pr: return 'no-record'
    if pr in focus: return 'focused'
    if any(s in focus for s in m['secondary']) or any(linked(pr,f) for f in focus): return 'related'
    return 'unrelated'
for name,focus in [('Thor, top card (K5)',{'capability:K5'}),('Thor, cards 5+ benefits rest on',{'capability:'+k for k in ['K5','K7','K4','K10','K9']}),('Thyra (G7)',{'gap:G7'})]:
    print(name, dict(collections.Counter(cls(m,focus) for m in per)))
# mission -> class under each focus, for decision_trial.clj
json.dump({name: {m['target']: cls(m, focus) for m in per}
           for name, focus in [('thor-1', {'capability:K5'}),
                               ('thor-5', {'capability:'+k for k in ['K5','K7','K4','K10','K9']}),
                               ('thyra', {'gap:G%d' % i for i in range(1, 8)} | {b for b, v in ben.items() if any(x.startswith('gap:') for x in v)})]},
          open('/tmp/c27/concern/classes.json', 'w'))
