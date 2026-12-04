import json,re,os,glob,collections
sample=json.load(open('/tmp/c27/concern/sample.json'))
text={m['target']:open(m['path'],errors='replace').read() for m in sample}
focus={'E-paperprinter-cleanup':'/home/joe/code/futon4/holes/excursions/E-paperprinter-cleanup.md','M-apm-capability-ratchet':'/home/joe/code/futon0/holes/missions/M-apm-capability-ratchet.md','E-interpret-at-the-click':'/home/joe/code/futon2/holes/excursions/E-interpret-at-the-click.md'}
assoc=['M-typed-memories','M-futonzero-prelim-practice','M-reader-clear','M-apm-solutions']
ftext={k:open(p,errors='replace').read() for k,p in focus.items()}
def names(t,name): return re.search(r'(?<![\w-])'+re.escape(name)+r'(?![\w-])',t) is not None
cls={};why={}
for m,t in text.items():
    out=[f for f in focus if f!=m and names(t,f)]; inn=[f for f in focus if f!=m and f!='E-interpret-at-the-click' and names(ftext[f],m)]
    if m in focus: cls[m]='focused'; why[m]='focus target'
    elif out or inn or m in assoc:
        cls[m]='related'; why[m]=('associated; ' if m in assoc else '')+('names '+','.join(out)+'; ' if out else '')+('named by '+','.join(inn) if inn else '')
    else: cls[m]='unrelated'
print(collections.Counter(cls.values()))
for m in sorted(why): print(' ',m,'|',why[m])
d=json.load(open('/tmp/c27/concern/classes.json')); d['merlin-links']=cls; json.dump(d,open('/tmp/c27/concern/classes.json','w'))
