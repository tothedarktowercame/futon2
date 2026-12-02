import json,re,itertools,collections
B='/home/joe/storage/cascade-live/concern-graphs/'
norm=lambda s:re.sub(r'\s+',' ',s).strip()
pack=json.load(open(B+'pack-v2.json')); T={t['id']:t for t in pack['tokens']}
R=['zai-2','zai-3','zai-17']
g={r:json.load(open(B+'readers-v2/%s.json'%r))['graphs'] for r in R}
HELD={'M-typed-memories':'K5','M-single-entry-point':'?','M-lab-standard':'?','M-shared-memory-control-build-test':'K5','M-run-produces-its-own-brief':'K9','M-composition-aware-reward':'K6','M-aif-policy-conditioned-eig':'K6','M-signal-roll-up':'B08','M-latex-wysiwyg':'B08','M-arxana-together':'B12'}
import sys
if len(sys.argv)>1: HELD.update(json.loads(sys.argv[1]))
def rel(a,b):
    if a==b: return True
    for x,y in((a,b),(b,a)):
        t=T.get(x,{})
        if t.get('kind')=='benefit' and y.split(':')[-1] in t.get('missing',[]): return True
    return False
sh=lambda t:t.split(':')[-1]
ob=collections.Counter(); badobj=0
stats=collections.Counter()
for M in HELD:
    lines=open(B+'missions/%s.md'%M).read().split('\n')
    P={};A={}
    for r in R:
        m=g[r][M]; o=m.get('objection') or {}
        if o:
            ob['kept' if o.get('kept') else 'changed']+=1
            if norm(o['quote']) not in norm('\n'.join(lines[o['cite'][0]-1:o['cite'][1]])): badobj+=1; print('OBJ QUOTE FAIL',r,M)
        else: ob['missing']+=1
        p=[s['object'] for s in m['statements'] if s['type']=='serves']; a=[s['object'] for s in m['statements'] if s['type']=='also-serves']
        P[r]=p[0] if p else None; A[r]=set(p)|set(a)
    prim=[P[r] for r in R]
    eq=len(set(prim))==1; maj=collections.Counter(prim).most_common(1)[0]
    relall=all(rel(a,b) for a,b in itertools.combinations(prim,2))
    common=set.intersection(*A.values())
    pairov=sum(1 for a,b in itertools.combinations(R,2) if any(rel(x,y) for x in A[a] for y in A[b]))
    h=[k for k in T if sh(k)==HELD[M] and T[k]['kind']!='thing' and T[k]['kind']!='mission']
    hin=sum(1 for r in R if h and any(rel(h[0],x) for x in A[r])); hp=sum(1 for r in R if h and rel(h[0],P[r]))
    stats['unan']+=eq; stats['rel']+=relall; stats['common']+=bool(common); stats['pairov']+=pairov; stats['maj2']+=maj[1]>=2
    print('%-36s'%M,' | '.join('%s%s'%(sh(P[r]),('+'+','.join(sorted(sh(x) for x in A[r]-{P[r]})) if A[r]-{P[r]} else '')) for r in R),'| held',HELD[M],'| unan',eq,'rel',relall,'common',sorted(sh(c) for c in common),'pairs',pairov,'heldPrim',hp,'heldInSet',hin)
print(dict(stats),'objections',dict(ob),'bad',badobj)
# agreement existing tokens only, serves+also folded
def S(r,M,fold=False,types=None):
    s=set()
    for st in g[r][M]['statements']:
        if st['object'].startswith('mint:'): continue
        t=st['type']
        if fold and t=='also-serves': t='serves'
        if types and t not in types: continue
        s.add((t,st['object']))
    return s
def mean(fn):
    v=[]
    for M in HELD:
        for a,b in itertools.combinations(R,2):
            x,y=fn(a,M),fn(b,M)
            if x|y: v.append(len(x&y)/len(x|y))
    return (round(sum(v)/len(v),2) if v else None),len(v)
print('overall (also-serves as own type)',mean(lambda r,M:S(r,M)))
print('overall excluding also-serves',mean(lambda r,M:S(r,M,types={'serves','about','lacks','wants'})))
for t in ['serves','about','lacks','wants']: print(t,mean(lambda r,M:S(r,M,types={t})))
print('serves set (primary+also folded)',mean(lambda r,M:S(r,M,fold=True,types={'serves','also-serves'})))
seven=[M for M in HELD if M not in('M-typed-memories','M-single-entry-point','M-lab-standard')]
for r in R: print(r,'notes:',str(json.load(open(B+'readers-v2/%s.json'%r)).get('notes'))[:300])
