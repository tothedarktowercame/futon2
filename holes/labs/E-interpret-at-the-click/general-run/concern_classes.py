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
# Merlin (ruled 2026-12-04): focus cards = primary cards of Giraffe's focus targets; a mission is
# related if a secondary card of its own is a focus card, or it serves (primary or secondary) a
# primary card of an associated target. Cards as read on 2026-12-04; see the excursion.
MERLIN_FOCUS = {'capability:K7', 'capability:K4', 'capability:K6'}
MERLIN_ASSOCIATED = {'capability:K10', 'capability:K4'}
def merlin(m):
    pr = m['primary']
    if not pr: return 'no-record'
    if pr in MERLIN_FOCUS: return 'focused'
    if any(s in MERLIN_FOCUS for s in m['secondary']) or pr in MERLIN_ASSOCIATED or any(s in MERLIN_ASSOCIATED for s in m['secondary']): return 'related'
    return 'unrelated'
print('Merlin', dict(collections.Counter(merlin(m) for m in per)))
d = json.load(open('/tmp/c27/concern/classes.json')); d['merlin'] = {m['target']: merlin(m) for m in per}
json.dump(d, open('/tmp/c27/concern/classes.json', 'w'))
