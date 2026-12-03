import json,re,itertools
B='/home/joe/storage/cascade-live/concern-graphs/'
norm=lambda s:re.sub(r'\s+',' ',s).strip()
pack=json.load(open(B+'pack-v1.json')); toks=set()
def walk(x):
    if isinstance(x,dict):
        if isinstance(x.get('id'),str): toks.add(x['id'])
        [walk(v) for v in x.values()]
    elif isinstance(x,list): [walk(v) for v in x]
walk(pack)
ch=json.load(open(B+'serves-round/choices.json'))
offered={M:[norm(s.get('quote','')) for c in v['choices'] for s in c['support']] for M,v in ch.items()}
R=['zai-1','zai-21','zai-22']
for r in R:
    d=json.load(open(B+'serves-round/%s.json'%r))
    v1=json.load(open(B+'readers-v1/%s.json'%r))['graphs']
    for M,m in d['missions'].items():
        lines=open(B+'missions/%s.md'%M).read().split('\n')
        prev=[s['object'] for s in v1[M]['statements'] if s['type']=='serves']; prev=prev[0] if prev else 'none'
        def q(c,t): return norm(t) in norm('\n'.join(lines[c[0]-1:c[1]]))
        ok=q(m['cite'],m['quote']) if m.get('serves') else None
        ob=m.get('objection'); obok=q(ob['cite'],ob['quote']) if ob else None
        own= norm(m.get('quote','')) not in offered[M] and not any(norm(m.get('quote','')) in o or o in norm(m.get('quote','')) for o in offered[M] if o)
        print(r,M[2:22],ch[M]['treatment'],'prev',prev,'said-prev',m.get('previous'),m['decision'],m.get('serves'),'tok',m.get('serves') in toks,'quote',ok,'obj',obok,'newquote',own)
