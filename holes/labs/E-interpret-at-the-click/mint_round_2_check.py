import json,re,itertools,collections,sys
B='/home/joe/storage/cascade-live/concern-graphs/'
R=['zai-1','zai-21','zai-22']
key=json.load(open(B+'mint-round-2/key-DO-NOT-GIVE-TO-READERS.json'))
mints=json.load(open(B+'mint-round-2/mints.json'))
pack=json.load(open(B+'pack-v1.json'))
norm=lambda s:re.sub(r'\s+',' ',s).strip()
rd={r:json.load(open(B+'mint-round-2/%s.json'%r)) for r in R}
print('top keys',{r:list(rd[r].keys()) for r in R})
print('mission keys',{r:sorted(set(k for m in rd[r]['missions'].values() for k in m)) for r in R})
V=collections.defaultdict(dict); bad=0; n=0
extra=collections.defaultdict(list)
for r in R:
    for M,body in rd[r]['missions'].items():
        lines=open(B+'missions/%s.md'%M).read().split('\n')
        for p in body['pairs']:
            n+=1
            a,b=sorted([p['a'],p['b']])
            V[(a,b)][r]=p['verdict']+(('>'+str(p.get('whole') or p.get('part') or p.get('direction') or '')) if p['verdict'] not in('same','different') else '')
            lo,hi=p['cite']; txt=norm('\n'.join(lines[lo-1:hi]))
            if norm(p['quote']) not in txt: bad+=1; print('QUOTE FAIL',r,a,b,p['cite'])
            ks=set(p)-{'a','b','verdict','cite','quote'}
            if ks: extra[r].append((a,b,{k:p[k] for k in ks}))
        for k,v in body.items():
            if k!='pairs' and v: print('OTHER',r,M,k,json.dumps(v,ensure_ascii=False)[:400])
print('verdicts',n,'quote fails',bad)
exp=set()
for M,ms in mints.items():
    for a,b in itertools.combinations(sorted(m['label'] for m in ms),2): exp.add((a,b))
print('expected pairs',len(exp),'covered by all',sum(1 for e in exp if len(V[e])==3),'unexpected',set(V)-exp)
una=0
for e in sorted(exp):
    vs=[V[e].get(r,'-').split('>')[0] for r in R]
    if len(set(vs))==1: una+=1
    else: print('SPLIT',e,dict(V[e]))
print('unanimous',una,'of',len(exp))
print('non same/different:'); 
for e in sorted(exp):
    if any(not v.startswith(('same','diff')) for v in V[e].values()): print(' ',e,dict(V[e]))
for r in R:
    for x in extra[r][:40]: print('EXTRA',r,x)
# union find
def classes(partmerge=False):
    par={m['label']:m['label'] for ms in mints.values() for m in ms}
    def f(x):
        while par[x]!=x: x=par[x]
        return x
    for e in exp:
        vs=[V[e].get(r,'').split('>')[0] for r in R]
        c=sum(1 for v in vs if v=='same' or (partmerge and v.startswith('part')))
        if c>=2: par[f(e[0])]=f(e[1])
    return {l:f(l) for l in par}
def agree(mode):
    cl=classes(mode=='partmerge') if mode in('merge','partmerge') else None
    g={r:json.load(open(B+'readers-v1/%s.json'%r))['graphs'] for r in R}
    tot=[];per={}
    for M in sorted(g[R[0]]):
        sets={}
        for r in R:
            s=set()
            mm={m['id']:m for m in g[r][M].get('mints',[])}
            for st in g[r][M]['statements']:
                o=st['object']
                if o.startswith('mint:'):
                    if mode=='existing': continue
                    if mode=='links': o='mint:'+json.dumps(sorted((l['type'],l['to']) for l in mm[o]['links']))
                    else:
                        lab=[l for l,k in key.items() if l.startswith(M+'/') and k['by']==r and k['id']==o]
                        if not lab:
                            lab=[l for l,k in key.items() if l.startswith(M+'/') and k['id']==o]
                        assert lab,(M,r,o)
                        o='T:'+cl[lab[0]]
                s.add((st['type'],o))
            sets[r]=s
        js=[len(sets[a]&sets[b])/len(sets[a]|sets[b]) for a,b in itertools.combinations(R,2)]
        per[M]=sum(js)/3; tot+=js
    return sum(tot)/len(tot),per
for mode in ['links','existing','merge','partmerge']:
    t,per=agree(mode); print(mode,round(t,3),{k[2:14]:round(v,2) for k,v in per.items()})
cl=classes(); print('things after merge',len(set(cl.values())),'partmerge',len(set(classes(True).values())))
print('--- zai-21 refit, link checks')
toks=set()
def walk(x):
    if isinstance(x,dict):
        if isinstance(x.get('id'),str): toks.add(x['id'])
        for v in x.values(): walk(v)
    elif isinstance(x,list):
        for v in x: walk(v)
walk(pack); print('pack ids',len(toks))
fails=0;nl=0;wd=0
for r in R:
    for M,body in rd[r]['missions'].items():
        lines=open(B+'missions/%s.md'%M).read().split('\n')
        for p in body['pairs']:
            lo,hi=p['cite']
            if lo>hi:
                parts=[norm(x) for x in re.split(r'\s*(?:\.\.\.|…|\|\||//| / )\s*',p['quote']) if x.strip()]
                ok=all(any(q in norm(lines[i-1]+' '+(lines[i] if i<len(lines) else '')) for i in (lo,hi)) for q in parts)
                if not ok: fails+=1; print('STILL',r,p['a'][-2:],p['b'][-2:],p['cite'],repr(p['quote'][:160]))
        for t in body['things']:
            if t.get('withdraw-in-favour-of'): wd+=1; print('WITHDRAW',r,t)
            for l in t['links']:
                nl+=1
                if l['to'] not in toks: print('LINK TARGET?',r,M,l['to'])
                lo,hi=l['cite']; 
                if norm(l['quote']) not in norm('\n'.join(lines[lo-1:hi])): print('LINK QUOTE FAIL',r,M,l['to'],l['cite'])
print('things links',nl,'refit fails',fails,'withdrawals',wd)
for r in R: print(r,'notes:',json.dumps(rd[r].get('notes'),ensure_ascii=False)[:700])
print('--- by type after merge')
cl=classes()
g={r:json.load(open(B+'readers-v1/%s.json'%r))['graphs'] for r in R}
bt=collections.defaultdict(list)
for M in g[R[0]]:
    S={}
    for r in R:
        s=set()
        for st in g[r][M]['statements']:
            o=st['object']
            if o.startswith('mint:'):
                lab=[l for l,k in key.items() if l.startswith(M+'/') and k['by']==r and k['id']==o] or [l for l,k in key.items() if l.startswith(M+'/') and k['id']==o]
                o='T:'+cl[lab[0]]
            s.add((st['type'],o))
        S[r]=s
    for t in ['serves','about','lacks','wants']:
        for a,b in itertools.combinations(R,2):
            x={o for ty,o in S[a] if ty==t}; y={o for ty,o in S[b] if ty==t}
            if x|y: bt[t].append(len(x&y)/len(x|y))
    print(M, {t:[sorted(o for ty,o in S[r] if ty==t) for r in R] for t in ['lacks']})
print({t:(round(sum(v)/len(v),2),len(v)) for t,v in bt.items()})
