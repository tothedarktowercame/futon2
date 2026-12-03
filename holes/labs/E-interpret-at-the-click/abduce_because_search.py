import json,sys,numpy as np
from sentence_transformers import SentenceTransformer
idx=json.load(open('/tmp/c27/because-index.json'))
m=SentenceTransformer('sentence-transformers/all-MiniLM-L6-v2')
E=m.encode([x['because'] for x in idx],normalize_embeddings=True,batch_size=64,show_progress_bar=False)
np.save('/tmp/c27/because-emb.npy',E)
Q=json.load(open('/tmp/c27/queries.json'))
out={}
for k,q in Q.items():
    v=m.encode([q],normalize_embeddings=True)[0]; s=E@v; top=np.argsort(-s)[:14]
    out[k]=[(idx[i]['id'],float(s[i])) for i in top]
    print('=====',k,'::',q[:110])
    for i in top: print(f"  {s[i]:.3f} [{idx[i]['id']}] {idx[i]['because'][:230]}")
json.dump(out,open('/tmp/c27/abduce-out.json','w'),indent=1)
