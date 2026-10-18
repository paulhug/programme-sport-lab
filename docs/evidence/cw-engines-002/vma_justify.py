import re, math, sys, gzip
def load(t):
    d={}
    for x in t.split('\n=== '):
        d[x.split('\n',1)[0].removeprefix('=== ')]=x
    return d
b=load(open('matrix-before.txt',encoding='utf-8').read()); a=load(open('matrix-after.txt',encoding='utf-8').read())
Z={'ENDURANCE':(0.60,0.72),'TEMPO':(0.72,0.82),'SEUIL':(0.82,0.92),'VMA':(0.92,1.05)}
r=lambda x: int(math.floor(x+0.5))
def win(v,z):
    lo,hi=Z[z]; f=max(1,r(1000/(hi*v))); s=max(r(1000/(lo*v)),f); return f,s
OLD=11.0; NEW=11.0/3.6   # palier 6 du fixture S.leger() : 11 km/h
def secs(m): mm,ss=m.split(':'); return int(mm)*60+int(ss)
def paces(line):
    m=re.search(r'paceLow=(\d+), paceHigh=(\d+)',line)
    if m: return int(m[1]),int(m[2])
    m=re.search(r'(\d+:\d\d)/km à (\d+:\d\d)/km/km',line)
    return (secs(m[1]),secs(m[2])) if m else None
def neutral(x):
    x=re.sub(r'paceLow=\d+, paceHigh=\d+','P',x)
    x=re.sub(r'\d+:\d\d/km à \d+:\d\d/km/km · [\d.]+ à [\d.]+ km/h','W',x)
    return x.replace(' m/s du palier)',' km/h du palier)')
changed=[k for k in b if b[k]!=a[k]]
out=[]; ok=True; stats={'basis':0,'pace':0}
for k in sorted(changed):
    bl=b[k].split('\n'); al=a[k].split('\n')
    if len(bl)!=len(al): ok=False; out.append(f'!! {k} nombre de lignes différent')
    out.append(f'=== {k}')
    for x,y in zip(bl,al):
        if x==y: continue
        if neutral(x)!=neutral(y): ok=False; out.append('!! écart hors VMA'); 
        p0=paces(x); p1=paces(y)
        if p0 is None and p1 is None:
            stats['basis']+=1; out.append(f'  unité  : {x[:2]} « m/s du palier » → « km/h du palier »'); continue
        zone=[z for z in Z if win(OLD,z)==p0 and win(NEW,z)==p1]
        if not zone: ok=False; out.append(f'!! allure non expliquée {p0}->{p1}')
        stats['pace']+=1
        out.append(f'  {x[:2]} {zone[0] if zone else "?":9} avant {p0[0]}–{p0[1]} s/km → après {p1[0]}–{p1[1]} s/km')
unchanged=[k for k in b if b[k]==a[k]]
hdr=[f'scénarios={len(b)} modifiés={len(changed)} inchangés={len(unchanged)}',
     f'lignes modifiées : unité du palier={stats["basis"]}, allures={stats["pace"]}',
     f'vérification : toutes les allures expliquées par la même zone avec VMA {OLD} (lue m/s, avant) puis {NEW:.4f} m/s (après) ; aucun autre écart : {"OUI" if ok else "NON"}','']
open('golden-vma-units-scenarios.txt','w',encoding='utf-8').write('\n'.join(hdr+out)+'\n')
print('\n'.join(hdr)); sys.exit(0 if ok else 1)
