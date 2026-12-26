# Fabrique les fichiers magasins/ (un par première lettre d'enseigne) : python3 -I gen_magasins.py data.csv magasins/
# Source : https://geodatamine.fr/dump/shop_craft_office_csv.zip (OpenStreetMap, licence ODbL)
import csv,re,json,sys,unicodedata,collections
OUT=set("estate_agent employment_agency bank bureau_de_change insurance hairdresser car driving_school car_rental funeral_directors post_office vehicle_inspection atm outpost travel_agent car_wash charging_station moving_company ticket mall pub bar tobacco lottery laundry dry_cleaning tattoo beauty massage storage_rental vacant courier it".split())
strip=lambda s:''.join(c for c in unicodedata.normalize('NFD',s.lower()) if not unicodedata.combining(c))
nrm=lambda s:re.sub('[^a-z0-9]','',strip(s))
R=[x for x in csv.DictReader(open(sys.argv[1],encoding='utf-8-sig'),delimiter=';') if x['type'] not in OUT and (x['brand'] or x['name'])]
G=collections.defaultdict(list);label=collections.defaultdict(collections.Counter)
FOOD={nrm(b) for b in "E.Leclerc,Carrefour,Carrefour Market,Carrefour Contact,Auchan,Intermarché,Super U,Hyper U,U Express,Système U,Casino,Cora,Netto,Match,Leader Price,Monoprix".split(',')}
for x in R:
    b=(x['brand'] or '').split(';')[0].strip()
    if not b: continue
    if re.search(r'\bdrive\b',(x['name']+' '+b).lower()): continue
    k=nrm(b)
    if x['type']=='fuel' and k in FOOD: continue
    a=(x['address'] or '').strip()
    if not a:
        m=re.search(r'lidl\.fr/s/fr-FR/supermarches/[^/]+/([a-z0-9-]+?)-(\d+(?:-[a-z]+)?)/?$',x['website'] or '')
        if m:a=m[2].replace('-',' ')+' '+m[1].replace('-',' ')
        else:
            m=re.search(r'action\.com/fr-fr/points-de-vente/([a-z0-9-]+)/?$',x['website'] or '')
            t=re.sub('[^a-z0-9]+','-',strip(x['com_nom']))
            if m and m[1].startswith(t+'-'):a=m[1][len(t)+1:].replace('-',' ')
    G[k].append((round(float(x['Y']),4),round(float(x['X']),4),x['com_nom'],a));label[k][b]+=1
D={}
for k,v in G.items():
    if len(v)<30: continue
    keep=[]
    for s in sorted(v,key=lambda s:not s[3]):          # même magasin dessiné deux fois
        if not any(abs(s[0]-t[0])<.0015 and abs(s[1]-t[1])<.002 for t in keep[-400:] if t[2]==s[2]): keep.append(s)
    D[label[k].most_common(1)[0][0]]=[list(s) for s in sorted(keep,key=lambda s:(s[2],s[3]))]
import os
os.makedirs(sys.argv[2],exist_ok=True);F=collections.defaultdict(dict)
for k,v in sorted(D.items()):
    n=re.sub('^e(?=leclerc)','',nrm(k));F[n[0] if n[0].isalpha() else '0'][k]=v
for l,d in F.items(): json.dump(d,open(f'{sys.argv[2]}/{l}.json','w',encoding='utf-8'),ensure_ascii=False,separators=(',',':'))
print(len(D),sum(map(len,D.values())))
