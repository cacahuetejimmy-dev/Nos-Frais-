// Notre budget : 4 widgets pour l'iPhone, avec l'appli gratuite Scriptable.
// Petit = dicter la liste ; moyen = le mois ; grand = la liste à cocher ; moyen avec le paramètre « finir » = à finir vite.
// Fichier fabriqué par fabriquer.js : les calculs viennent tels quels de l'appli (index.html).

const SOURCE = "https://raw.githubusercontent.com/cacahuetejimmy-dev/Nos-Frais-/widgets-iphone/widgets-iphone/Notre-budget.js";
const CLE = "notre-budget-lien";
const fm = FileManager.local(), DOS = fm.joinPath(fm.documentsDirectory(), "notre-budget");
if (!fm.fileExists(DOS)) fm.createDirectory(DOS, true);
const chemin = n => fm.joinPath(DOS, n);
const lire = (n, d) => { try { return fm.fileExists(chemin(n)) ? JSON.parse(fm.readString(chemin(n))) : d; } catch (e) { return d; } };
const ecrire = (n, o) => fm.writeString(chemin(n), JSON.stringify(o));
const oter = n => { if (fm.fileExists(chemin(n))) fm.remove(chemin(n)); };
let lien = null; try { if (Keychain.contains(CLE)) lien = JSON.parse(Keychain.get(CLE)); } catch (e) {}
let etat = { tout: {}, since: null, maj: 0, ...(lien ? lire("etat.json", {}) : {}) };

// ---------- calculs de l'appli ----------
let exps = [], shop = {}, cfg = {};
const pad=n=>String(n).padStart(2,"0");
const today=()=>{const d=new Date();return d.getFullYear()+"-"+pad(d.getMonth()+1)+"-"+pad(d.getDate())};
const mkey=d=>d.getFullYear()+"-"+pad(d.getMonth()+1);
const eur=c=>(c/100).toLocaleString("fr-FR",{style:"currency",currency:"EUR"});
const DAY=864e5;
const dOf=s=>new Date(s+"T12:00");
const FRESH_RULES=[
 [/steak hach|\bhach[eé]|\bboulettes?\b|chair a saucisse/,"hache",1],
 [/poulet|volaille|dinde|canard|pintade|aiguillette|escalope de (poulet|dinde)|cuisse|blanc de/,"volaille",2],
 [/saumon|cabillaud|poisson|crevette|\bmoules?\b|thon frais|colin|merlu|dorade|truite|lieu |filet de lieu|bar /,"poisson",2],
 [/saucisson|chorizo|jambon sec|jambon cru|coppa|rosette|bresaola|viande des grisons/,"charcuterie",20],
 [/jambon|lardon|bacon|knack|saucisse|pate |pâté|rillette|blanc de dinde|terrine|boudin|andouillette|cervelas|charcut/,"charcuterie",5],
 [/merguez|chipolata/,"viande",2],
 [/boeuf|bœuf|\bveau\b|\bporc\b|agneau|\bc[oô]tes? de\b|\bc[oô]telettes?\b|r[oô]ti\b|entrec[oô]te|bavette|onglet|saut[ée] de|escalope|filet mignon|viande/,"viande",3],
 [/creme fraiche|crème fraîche/,"laitier",15],
 [/yaourt|yogourt|yoghourt|skyr|fromage blanc|petit suisse|petits suisses|faisselle|creme dessert|crème dessert|lait ferment|kefir|kéfir|danette|mousse au chocolat|liegeois|liégeois/,"laitier",12],
 [/mozzarella|burrata|ricotta|chevre frais|chèvre frais/,"laitier",5],
 [/salade|sucrine|laitue|batavia|mache|mâche|roquette|epinard|épinard|cresson|persil|coriandre|basilic|ciboulette|menthe|herbes/,"legume",3],
 [/champignon|haricot vert|asperge|brocoli|chou-fleur|chou fleur/,"legume",4],
 [/tomate|courgette|poivron|concombre|aubergine|radis|fenouil|avocat/,"legume",5],
 [/carotte|poireau|chou|navet|betterave|celeri|céleri|panais|potiron|butternut|potimarron|patate douce/,"legume",12],
 [/fraise|framboise|mure|mûre|myrtille/,"fruit",3],
 [/cerise|figue/,"fruit",4],
 [/peche|pêche|abricot|nectarine|brugnon|prune/,"fruit",5],
 [/banane|mangue|raisin|melon|pasteque|pastèque|ananas/,"fruit",7],
 [/poire/,"fruit",8],
 [/kiwi/,"fruit",14],
 [/clementine|clémentine|mandarine/,"fruit",14],
 [/pomme|orange|citron|pamplemousse/,"fruit",25],
];
const FRESH_SKIP=/pommes? de terre|moelleux|menu|repas|onigiri|sushi|\bnems?\b|pur[ée]e|s[ée]ch[ée]|concentr|coulis|\bssa\b|\b\d+m\b|sp[ée]cialit|rissol|dauphine|frites|chausson|champomy|citronnade|limonade|tartare|boursin|ail & herbes|lyophil|4 fruits|v[êe]tement|textile|surgel|congel|conserve|boite|boîte|bocal|uht|sterilis|chips|biscuit|cracker|croustill|gateau|gâteau|compote|coupelle|petit pot|p\. ?b |nestl|bledina|blédina|guigoz|gallia|bébé|bebe|mois|jus|nectar|sirop|soda|sec |sèche|seche|deshydrat|chocolat|bonbon|barre|cereale|céréale|confiture|pate a tartiner|pâte à tartiner|sauce|ketchup|moutarde|epice|épice|the |thé |cafe |café |infusion|lessive|savon|shampo|gel |papier|eponge|éponge|soupe|veloute|velouté|pizza|lasagne|quiche|tarte|sandwich|wrap|pain|brioche|madeleine|crepe|crêpe|aperitif|apéritif|cacahu|amande|noix|noisette|lait (1\/2|demi|entier|ecreme|écrémé)|fromage râpé|emmental|comte|comté|parmesan/;
function freshInfo(l){
  const t=" "+String((l.n||"")+" "+(l.p||"")).toLowerCase()+" ";
  if(FRESH_SKIP.test(t))return null;
  for(const [re,fam,days] of FRESH_RULES)if(re.test(t)){const o=(cfg.fresh||{})[fam];let d=o>0?+o:days,big=false;
    // un kilo ou un filet de fruits/légumes se mange sur plusieurs jours
    if((fam==="fruit"||fam==="legume")&&days<14&&((+l.q||1)>=2||/\d ?kg|\bkg\b|filet|sachet|\bsac\b|\blot\b|cagette|barquette \d|vrac|x ?\d|\d ?x/.test(t))){big=true;d=Math.round(d*1.6)+2}
    return {fam,days:d,big}}
  return null;
}
function pantryItems(){
  const out=[],now=dOf(today());
  for(const e of exps){if(!e.lines)continue;e.lines.forEach((l,i)=>{
    if(e.cat&&e.cat!=="courses")return;const fr=freshInfo(l);if(!fr)return;const st=(e.used||{})[i];if(st)return;
    const end=new Date(dOf(e.date).getTime()+fr.days*DAY),left=Math.round((end-now)/DAY);
    if(left<(/fruit|legume|laitier/.test(fr.fam)?-4:-2))return;out.push({e,i,l,end,left,fam:fr.fam,big:fr.big,age:Math.round((now-dOf(e.date))/DAY)});
  })}
  return out.sort((a,b)=>a.end-b.end);
}
const SHOP_CATS=["courses","hygiene","enfants","maison"];
const isoD=d=>d.getFullYear()+"-"+pad(d.getMonth()+1)+"-"+pad(d.getDate());
const shopKey=s=>String(s||"").toLowerCase().replace(/\s+/g," ").trim();
function shopHabits(){
  const H={};
  for(const e of exps){if(!e.lines||e.kind==="settle"||!SHOP_CATS.includes(e.cat)||!e.date)continue;
    for(const l of e.lines){if(!(l.t>0))continue;const nm=l.n||l.p,k=shopKey(nm);if(!k||k.length<3)continue;
      const o=H[k]||(H[k]={k,n:nm,cat:e.cat,dates:new Set(),cnt:0,st:{}});o.dates.add(e.date);o.cnt++;
      const q=+l.q>0?+l.q:1,u=l.u||Math.round(l.t/q),so=o.st[e.place||"?"]||(o.st[e.place||"?"]={s:0,n:0});so.s+=u;so.n++}}
  const t=dOf(today());
  return Object.values(H).map(o=>{const ds=[...o.dates].sort(),last=ds[ds.length-1],since=Math.round((t-dOf(last))/DAY);
    const iv=ds.length>1?Math.max(3,Math.round((dOf(last)-dOf(ds[0]))/DAY/(ds.length-1))):null;
    const stores=Object.entries(o.st).map(([k,v])=>[k,Math.round(v.s/v.n)]).sort((a,b)=>a[1]-b[1]);
    return {...o,nd:ds.length,last,since,iv,stores,due:iv?since/iv:0}}).filter(o=>o.nd>=1);
}
function shopItems(){
  const H=shopHabits(),byK=Object.fromEntries(H.map(h=>[h.k,h])),td=today(),out=[];
  const cand=H.filter(h=>h.nd>=3||(h.nd===2&&h.iv<=21)).filter(h=>h.due>=0.85&&h.due<=2.5).sort((a,b)=>b.nd-a.nd).slice(0,12);
  for(const h of cand){const sv=shop[h.k];
    if(sv&&(sv.st==="no"||(sv.st==="have"&&sv.until>=td)))continue;
    if(sv&&sv.st==="list"&&sv.ts&&isoD(new Date(sv.ts))<=h.last&&!sv.ck)continue; // déjà racheté
    out.push({k:h.k,n:h.n,auto:true,h,ck:!!(sv&&sv.ck&&sv.st==="list"),q:(sv&&sv.st==="list"&&sv.q)||1})}
  for(const [k,v] of Object.entries(shop)){if(v.st!=="list"||out.some(o=>o.k===k))continue;const h=byK[k];
    if(h&&v.ts&&isoD(new Date(v.ts))<h.last&&!v.ck)continue; // acheté depuis l'ajout
    out.push({k,n:v.n,auto:false,h,ck:!!v.ck,q:v.q||1})}
  return out.sort((a,b)=>(a.ck-b.ck)||((b.h?b.h.due:9)-(a.h?a.h.due:9)));
}
const shopWords=n=>shopKey(n).normalize("NFD").replace(/[\u0300-\u036f]/g,"").replace(/œ/g,"oe").split(/[^a-z0-9]+/).filter(w=>w.length>1).map(w=>w.length>3?w.replace(/[sx]$/,""):w);
function eurR(c){c=Math.abs(c);return c<1000?eur(c):eur(Math.round(c/100)*100).replace(/,\d\d/,"")}
function prevCmp(tot,pt){if(!pt||!tot)return null;const d=tot-pt;return {d,up:d>0,same:Math.abs(d)<100,amt:eurR(d)}}
function voAsk(txt,L,K){
  return `${txt?`Une personne dicte en français des changements à sa liste de courses. Texte reconnu (peut contenir des erreurs) : ${JSON.stringify(txt)}`:"Écoute cet enregistrement : une personne dicte en français des changements à sa liste de courses."}
Réponds uniquement en JSON : {"t":"ce qui a été dit","l":[["nom du produit",quantité ou null,"+" ou "-"]]}
Règles :
- Une entrée par produit, dans l'ordre. "+" = à mettre sur la liste (ajouter, mettre, remettre, rajouter, prendre, acheter, il faut, il n'y a plus de… ou simplement le produit nommé). "-" = à enlever de la liste (enlever, retirer, supprimer, pas de, plus besoin de, on a déjà…).
- Le sens du verbe vaut pour tous les produits qui suivent, jusqu'au verbe suivant. Le verbe ne fait JAMAIS partie du nom.
- Exemple : « enlever les oignons, mettre des cornichons et ajouter des pommes, enlever les saucisses, rajouter des merguez, des chipolatas » donne [["oignons",null,"-"],["cornichons",null,"+"],["pommes",null,"+"],["saucisses",null,"-"],["merguez",null,"+"],["chipolatas",null,"+"]].
- « remplacer X par Y » ou « Y à la place de X » : X en "-", Y en "+".
- Ignore les hésitations, les phrases qui ne sont pas des produits et les bruits de fond.
- Si la personne se corrige (« plutôt trois »), garde seulement la version finale.
- Quantité : nombre entier d'articles à prendre, seulement s'il est dit ; sinon null. « un », « une » = 1.
- Un poids ou une contenance fait partie du nom, pas de la quantité : « 500 grammes de farine » donne ["farine 500 g",1,"+"], « une douzaine d'œufs » donne ["œufs (12)",1,"+"].
- Nom court, sans article (le, la, des, du), sans marque ni précision qui n'a pas été dite.
- Sur la liste en ce moment : ${JSON.stringify(L)}. Pour un produit à enlever, recopie le nom exact de la liste s'il y est.
- Si le produit dit est clairement un de ces produits déjà connus du foyer, recopie son nom exactement ; dans le doute, garde les mots de la personne. Produits connus : ${JSON.stringify(K)}
- Si rien n'est dit ou si aucun produit n'est nommé, rends "l":[]. N'invente jamais un produit.`}
const VO_NUM={un:1,une:1,deux:2,trois:3,quatre:4,cinq:5,six:6,sept:7,huit:8,neuf:9,dix:10,onze:11,douze:12};
/* Ce qu'on peut dire : « enlever », « remettre », « ajouter », « remplacer X par Y », « X à la place de Y », « garder » (rien ne change)…
   Le verbe donne le sens (+ ou -) des produits qui suivent, jusqu'au verbe suivant ; il ne s'écrit jamais dans la liste.
   Sans accents, car comparé à voFlat(). Pas de « lookbehind » : les vieux iPhone refuseraient toute la page. Les tournures négatives passent avant : « il ne faut plus de » contient « il faut ». */
const VO_SAY=[
  ["+","n'oublie[sz]? (?:surtout )?pas|(?:il )?(?:n')?y a plus(?! besoin)|(?:on |nous |j' ?|je )?(?:n')?(?:ai|a|avons) plus(?! besoin)|(?:il )?(?:ne )?reste plus|(?:il )?(?:n')?en reste plus"],
  ["-","(?:il )?(?:ne |n')?(?:faut|veux|veut|voulons|prends|prend|prenez|prendre|mets|mettre|mettez|ajoute[rz]?|rajoute[rz]?|achete[rz]?) (?:surtout )?(?:pas|plus)|(?:ne |n')?(?:pas|plus) (?:prendre|mettre|ajouter|rajouter|acheter)|(?:(?:on |j'|je )?(?:n')?(?:ai |a |avons )?)(?:pas|plus) besoin|(?:on a|j'ai|nous avons|il y a|y a) deja|(?:il )?(?:en )?reste (?:encore|deja)|enlev\\w*|retir(?:e[rsz]?|ons)|supprim\\w*|effac\\w*|ot(?:e[rsz]?)|vire[rsz]?|raye[rsz]?|annul\\w*|(?:non )?pas(?= d[e'])"],
  ["r","remplac\\w*"],
  ["1","(?:a la place|au lieu)(?= d[eu'])"],
  ["=","gard(?:e[rsz]?|ons)|laiss(?:e[rsz]?|ons)"],
  ["+","(?:re|r)?ajout\\w*|(?:re)?met(?:s|tre|tez|tons)|remis|(?:re)?pren(?:ds|dre|ez|ons)|r?achet\\w*|commande[rz]?|note[rz]?|(?:il )?(?:me |m'en |nous |en )?(?:faut|faudrait|faudra|manque)|(?:j'ai |on a |nous avons )?besoin|(?:je |on )?(?:veux|veut|voudrais|voudrait)|j'aimerais"]];
const VO_VERB=new RegExp("([^\\w'-])(?:"+VO_SAY.map(x=>"("+x[1]+")").join("|")+")(?![\\w])(?:[- ](?:moi|nous))?","g");
const VO_FILL=/([^\w'-])(?:(?:de|a|sur|dans) (?:la|ma|notre) liste(?: de courses| des courses)?|s'il (?:te|vous) plait|(?:est-ce que )?(?:tu peux|tu pourrais|vous pouvez|on peut|on va|je vais|il va)|peux-tu|pourrais-tu|pouvez-vous|(?:a la place|au lieu)(?! d[eu'])|euh+|heu+|alors|voila|ensuite|donc|egalement|aussi|merci|d'accord|c'est tout)(?![\w-])/g;
const VO_PREP=new Set("à a au aux de en pour avec sur sous par sans dans contre".split(" "));
const VO_UNIT={g:"g",gr:"g",gramme:"g",grammes:"g",kg:"kg",kilo:"kg",kilos:"kg",l:"l",litre:"l",litres:"l",cl:"cl",ml:"ml"};
const voFlat=s=>[...s].map(c=>c.normalize("NFD")[0]).join("");
const voNum=w=>VO_NUM[w]||(/^\d+(?:§\d+)?$/.test(w)?parseFloat(w.replace("§",".")):0);
function voItems(txt){ // un morceau sans verbe : « deux laits des tomates et 500 g de farine »
  const W=txt.replace(/[,;:!?.\n]+/g," | ").split(/\s+/).filter(Boolean),out=[];let cur=[];
  const end=()=>{let w=cur,q=null;cur=[];
    const art=()=>{while(w.length&&(/^(?:des|du|de|le|la|les|d'|l')$/.test(w[0])))w=w.slice(1);if(w.length)w=[w[0].replace(/^[dl]'(?=.)/,""),...w.slice(1)]};
    art();const n=w.length>1?voNum(w[0]):0,u=n&&VO_UNIT[w[1]];
    if(u&&w.length>2){const m=w[0]in VO_NUM?String(VO_NUM[w[0]]):w[0].replace("§",",");w=w.slice(2);art();w=[...w,m,u];q=1}
    else if(n>=1&&n<100&&n%1===0&&!u){q=n;w=w.slice(1);art()}
    const s=w.join(" ").replace(/§/g,",").replace(/^(?:non|oui|plutot|plutôt|puis|encore) /,"").trim();
    if(s.length>1&&!voNum(s)&&!/^(?:non|oui|ça|ca|cela|tout|rien|liste|moi|nous|plutôt|plutot|en|encore|ok|bon|de|la|le|les|des|du|et|plus)$/.test(s))out.push([s.slice(0,80),q])};
  W.forEach((w,i)=>{const p=cur[cur.length-1],nx=W[i+1]||"",n2=W[i+2]||"";
    if(w==="|"||w==="et"||w==="puis"||w==="plus"){end();return}
    const num=voNum(w)&&!(/^\d/.test(w)&&(VO_UNIT[nx]&&!/^d(?:e$|')/.test(n2))),art=/^(?:des|du|le|la|les)$/.test(w)||/^l'/.test(w)||(w==="de"&&(nx==="la"||/^l'/.test(nx)));
    if(cur.length&&(num||art)&&!VO_PREP.has(p)&&!voNum(p))end();
    cur.push(w)});
  end();return out}
function voSplit(txt){ // rend [nom, quantité ou null, "+" ou "-"], dans l'ordre où c'est dit
  let s=" "+String(txt||"").toLowerCase().replace(/[’`]/g,"'").replace(/(\d)[.,](\d)/g,"$1§$2").replace(/(\d)(kg|g|gr|cl|ml|l)(?![a-zà-ÿ])/g,"$1 $2").replace(/\s+/g," ")+" ";
  s=s.normalize("NFC").replace(/( (?!du |de |le |des )\S+,?) mais (?=\S)/g,"$1 , ajouter "); // « mais », pas « maïs »
  for(const m of [...voFlat(s).matchAll(VO_FILL)].reverse())s=s.slice(0,m.index)+" , "+s.slice(m.index+m[0].length);
  const out=[];let op="+",once=null,pos=0,rep=false;
  const part=t=>{let L;
    if(rep){const i=t.search(/ par /);if(i>=0){voItems(t.slice(0,i)).forEach(x=>out.push([...x,"-"]));t=t.slice(i+5);op="+";rep=false}}
    L=voItems(t);if(op!=="=")L.forEach((x,i)=>out.push([...x,once&&i===0?once:op]));if(L.length)once=null};
  for(const m of voFlat(s).matchAll(VO_VERB)){part(s.slice(pos,m.index));pos=m.index+m[0].length;const k=VO_SAY[m.slice(2).findIndex(x=>x!=null)][0];
    once=null;rep=k==="r";if(k==="1"){once="-";op="+"}else op=k==="r"?"-":k}
  part(s.slice(pos));return out}
/* L'IA rend déjà le sens ; si un verbe lui échappe dans un nom, on le relit ici. */
function voFix(l){return (Array.isArray(l)?l:[]).slice(0,60).flatMap(x=>{const a=Array.isArray(x)?x:[x],n=String(a[0]||"").trim(),op=a[2]==="-"?"-":"+";
  if(!n)return [];return voHasVerb(n)?voSplit(n).map(y=>[y[0],y[1]||a[1],op==="-"?"-":y[2]]):[[n,a[1],op]]})}
const voHasVerb=n=>{const f=" "+voFlat(String(n).toLowerCase().replace(/’/g,"'"))+" ",m=[...f.matchAll(VO_VERB)][0];return !!m&&m.index===0};
/* Retrouver un produit de la liste d'après ce qui est dit : mêmes mots d'abord, sinon « saucisses » pour « saucisses de Toulouse ». */
const voWords=n=>shopWords(n).filter(w=>!/^(?:de|du|des|la|le|les|au|aux|et|en)$/.test(w));
const voSame=(a,b)=>{const x=voWords(a).sort().join(" ");return !!x&&x===voWords(b).sort().join(" ")};
function voFind(n,L){const a=voWords(n);if(!a.length)return null;const terre=a.includes("terre"),by=(f,d)=>L.filter(o=>{const b=voWords(o.n);return b.includes("terre")===terre&&f(b)}).sort((x,y)=>d*(voWords(x.n).length-voWords(y.n).length))[0];
  return L.find(o=>voSame(o.n,n))||by(b=>a.every(w=>b.includes(w)),1)||by(b=>b.length&&b.every(w=>a.includes(w)),-1)||null}

const nomL = l => String(l.n || l.p || "");
const maj1 = s => s.charAt(0).toUpperCase() + s.slice(1);

/** Rejoue un geste sur les données ; rend l'identifiant touché, ou null s'il n'a plus lieu d'être. */
function appliquer(m, g) {
  if (g.t === "use" || g.t === "unuse") {
    const e = m[g.id]; if (!e) return null; const used = { ...(e.used || {}) }, usedAt = { ...(e.usedAt || {}) };
    if (g.t === "use") { used[g.i] = g.v; usedAt[g.i] = g.d; } else { delete used[g.i]; delete usedAt[g.i]; }
    m[g.id] = { ...e, used, usedAt }; return g.id;
  }
  const id = "__shop:" + g.k;
  if (g.t === "del") { if (g.prev) m[id] = { ...g.prev, ts: g.ts }; else m[id] = null; return id; }
  if (g.t === "have") { m[id] = { n: g.n, st: "have", until: g.until, ck: false, by: (lien && lien.me) || "", ts: g.ts }; return id; }
  m[id] = { ...(m[id] || {}), n: g.n, st: "list", ck: !!g.ck, by: (lien && lien.me) || "", ts: g.ts, ...(g.q ? { q: g.q } : {}) }; return id;
}
// Un fichier par geste : deux widgets qui tournent en même temps ne peuvent pas s'effacer l'un l'autre.
const gestes = () => fm.listContents(DOS).filter(n => /^g-.*\.json$/.test(n)).sort().map(n => [n, lire(n, null)]).filter(x => x[1]);
let nG = 0;
const geste = g => ecrire(`g-${Date.now()}-${String(nG++).padStart(3, "0")}-${UUID.string().slice(0, 8)}.json`, g);
function charger() {
  const m = { ...etat.tout }; for (const [, g] of gestes()) appliquer(m, g);
  exps = []; shop = {}; cfg = m.__cfg || {};
  for (const [id, d] of Object.entries(m)) { if (!d) continue; if (id.startsWith("__shop:")) shop[id.slice(7)] = d; else if (!id.startsWith("__")) exps.push({ ...d, id }); }
}

// ---------- espace commun ----------
async function rpc(fn, corps, s) {
  const r = new Request(lien.u + "/rest/v1/rpc/" + fn); r.method = "POST"; r.timeoutInterval = s || 8;
  r.headers = { "Content-Type": "application/json", apikey: lien.k, ...(/^eyJ/.test(lien.k) ? { Authorization: "Bearer " + lien.k } : {}) };
  r.body = JSON.stringify(corps); const t = await r.loadString();
  if (!r.response || Math.floor(r.response.statusCode / 100) !== 2) throw new Error("HTTP " + (r.response && r.response.statusCode));
  return t ? JSON.parse(t) : null;
}
/** On lit d'abord, puis on rejoue nos gestes sur la version la plus fraîche : rien de ce que l'autre a fait n'est écrasé. */
async function synchro() {
  if (!lien) return false;
  try {
    const m = { ...etat.tout }; let since = etat.since, depuis = since ? new Date(Date.parse(since) - 10000).toISOString() : null;
    for (let tour = 0; tour < 40; tour++) {
      const L = await rpc("nf_pull", { p_foyer: lien.f, p_since: depuis }); let max = since;
      for (const r of L) { if (r.id === "__ia") continue; if (r.deleted || !r.data) delete m[r.id]; else m[r.id] = r.data; if (!max || r.updated_at > max) max = r.updated_at; }
      const fini = L.length < 500 || max === since; since = max; depuis = max; if (fini) break;
    }
    const G = gestes(), ids = new Set(); for (const [, g] of G) { const id = appliquer(m, g); if (id) ids.add(id); }
    if (ids.size) await rpc("nf_push", { p_foyer: lien.f, p_items: [...ids].map(id => ({ id, deleted: !m[id], data: m[id] || { by: lien.me || "" } })) });
    for (const id of Object.keys(m)) if (!m[id]) delete m[id];
    etat = { tout: m, since, maj: Date.now() }; ecrire("etat.json", etat); for (const [n] of G) oter(n); return true;
  } catch (e) { console.warn(String(e)); return false; }
}

// ---------- dessin ----------
const C = h => new Color(h), PAPIER = C("#f6f1e7"), ENCRE = C("#1c1a17"), GRIS = C("#665e53"), BRIQUE = C("#b4472a"), VERT = C("#2f6b3a"), JAUNE = C("#fff09a"), BLANC = C("#ffffff");
const titreF = t => new Font("Didot-Bold", t), mainF = t => new Font("BradleyHandITCTT-Bold", t);
function txt(s, t, font, coul, n) { const x = s.addText(t); x.font = font; x.textColor = coul; x.lineLimit = n || 1; x.minimumScaleFactor = .7; return x; }
const rub = (s, t) => txt(s, t.toUpperCase(), Font.boldSystemFont(11), BRIQUE);
function icone(s, nom, t, coul) { const i = s.addImage(SFSymbol.named(nom).image); i.imageSize = new Size(t, t); i.tintColor = coul; return i; }
function rond(s, d) { const r = s.addStack(); r.size = new Size(d, d); r.cornerRadius = d / 2; r.backgroundColor = BRIQUE; r.centerAlignContent(); icone(r, "mic.fill", d * .46, BLANC); return r; }
function bouton(s, t, plein, id) { const b = s.addStack(); b.setPadding(9, 10, 9, 10); b.cornerRadius = 8; b.centerAlignContent(); if (plein) b.backgroundColor = ENCRE; else { b.borderColor = ENCRE; b.borderWidth = 1.5; } txt(b, t, Font.semiboldSystemFont(13), plein ? BLANC : ENCRE); b.setAction(t, { id }); }
function filet(s, l, coul, h) { const f = s.addStack(); f.size = new Size(l, h || 1); f.backgroundColor = coul; f.addSpacer(); }
const lance = f => URLScheme.forRunningScript() + (URLScheme.forRunningScript().includes("?") ? "&" : "?") + "faire=" + f;
const heure = () => { const d = new Date(etat.maj); return d.getHours() + ":" + pad(d.getMinutes()); };
function base(coul) { const w = new ListWidget(); w.backgroundColor = coul || PAPIER; w.refreshAfterDate = new Date(Date.now() + 15 * 60000); return w; }

function wRelier() { const w = base(JAUNE); w.url = lance("relier"); txt(w, "Relier le widget", mainF(21), ENCRE, 2); w.addSpacer(4); txt(w, "Touchez ici, une seule fois.", Font.systemFont(13), GRIS, 2); return w; }
function wDicter() {
  const w = base(JAUNE); w.url = lance("dicter"); const n = shopItems().filter(o => !o.ck).length;
  const l = f => { const s = w.addStack(); s.addSpacer(); f(s); s.addSpacer(); };
  w.addSpacer(); l(s => rond(s, 66)); w.addSpacer(7); l(s => txt(s, "Dicter la liste", mainF(19), ENCRE)); w.addSpacer(2);
  l(s => txt(s, n ? `${n} produit${n > 1 ? "s" : ""} noté${n > 1 ? "s" : ""}` : "Liste vide", Font.systemFont(12), C("#544b28"))); w.addSpacer(); return w;
}
function wMois(large) {
  const w = base(), n = new Date(), k = mkey(n), p = new Date(n.getFullYear(), n.getMonth() - 1, 1), nom = d => d.toLocaleDateString("fr-FR", { month: "long" });
  const S = k => exps.filter(e => e.kind !== "settle" && (e.date || "").slice(0, 7) === k), som = L => L.reduce((a, e) => a + e.amount, 0), L = S(k), tot = som(L), pc = prevCmp(tot, som(S(mkey(p))));
  const mb = +cfg.monthBudget || Object.values(cfg.budgets || {}).reduce((a, b) => a + (+b || 0), 0);
  const h = w.addStack(); h.centerAlignContent(); rub(h, "Dépensé en " + nom(n)); h.addSpacer(); const a = h.addStack(); if (large) { txt(a, "↻ " + heure(), Font.systemFont(12), GRIS); a.setPadding(4, 8, 4, 0); a.setAction("Actualiser", { id: "maj" }); }
  txt(w, eur(tot), titreF(large ? 38 : 27), ENCRE); w.addSpacer(3);
  if (pc) txt(w, pc.same ? `Autant qu'en ${nom(p)}` : `${large ? "Pour le moment, " : ""}${pc.amt} ${pc.up ? "de plus" : "de moins"} qu'en ${nom(p)}`, Font.semiboldSystemFont(13), pc.same ? GRIS : pc.up ? BRIQUE : VERT, 2);
  else if (!tot) txt(w, "Aucune dépense ce mois-ci", Font.systemFont(13), GRIS);
  w.addSpacer(8);
  if (mb) {
    const r = Math.min(1, tot / mb), l = large ? 290 : 120, j = w.addStack(); j.size = new Size(l, 7); j.backgroundColor = C("#ded6c6"); filet(j, Math.max(1, l * r), ENCRE, 7); j.addSpacer(0); w.addSpacer(4);
    const b = w.addStack(); if (large) { txt(b, `${Math.round(tot / mb * 100)} % du budget`, Font.systemFont(12), GRIS); b.addSpacer(); } txt(b, mb >= tot ? "Reste " + eur(mb - tot) : "Dépassé de " + eur(tot - mb), Font.systemFont(12), mb >= tot ? GRIS : BRIQUE);
  } else { const t = new Set(L.map(e => e.ticket || e.id)).size; if (t) txt(w, `${t} ticket${t > 1 ? "s" : ""} ce mois-ci`, Font.systemFont(12), GRIS); }
  return w;
}
const quand = r => r < 0 ? "à vérifier" : r === 0 ? "aujourd'hui" : r === 1 ? "d'ici demain" : `encore ${r} jours`;
function wFinir() {
  const w = base(), L = pantryItems().filter(x => x.left <= 2), f = lire("fait.json", null), fait = f && Date.now() - f.at < 6e5 ? f : null, n = fait ? 1 : 2;
  rub(w, "À finir vite" + (L.length > n ? ` · ${L.length} produits` : "")); w.addSpacer(8);
  const ligne = (t, s, b1, b2) => { const l = w.addStack(); l.centerAlignContent(); const g = l.addStack(); g.layoutVertically(); txt(g, t, Font.boldSystemFont(15), ENCRE); txt(g, s, Font.systemFont(12), GRIS); l.addSpacer(); if (b1) { bouton(l, b1[0], true, b1[1]); l.addSpacer(6); } bouton(l, b2[0], false, b2[1]); };
  if (fait) { ligne(fait.n, fait.v === "jete" ? "noté : jeté" : "noté : consommé", null, ["Annuler", "annule"]); w.addSpacer(8); }
  for (const x of L.slice(0, n)) { const id = `${x.i}:${x.e.id}`; ligne(maj1(nomL(x.l).replace(/\s*\(.*\)$/, "")), quand(x.left), ["Consommé", "mange:" + id], ["Jeté", "jete:" + id]); w.addSpacer(8); }
  if (!L.length && !fait) { txt(w, "Rien d'urgent dans le frigo", titreF(20), ENCRE); txt(w, "Bravo !", Font.systemFont(13), GRIS); }
  w.addSpacer(); return w;
}
function wListe(grand) {
  const w = base(), L = shopItems(), reste = L.filter(o => !o.ck).length, max = grand ? 6 : 2;
  const h = w.addStack(); h.centerAlignContent(); const g = h.addStack(); g.layoutVertically(); rub(g, "Notre liste"); txt(g, !L.length ? "Rien à acheter" : !reste ? "Tout est pris" : `${reste} produit${reste > 1 ? "s" : ""}`, titreF(25), ENCRE);
  h.addSpacer(); const a = h.addStack(); a.setPadding(10, 8, 10, 12); txt(a, "↻ " + heure(), Font.systemFont(12), GRIS); a.setAction("Actualiser", { id: "maj" }); const m = rond(h, 46); m.url = lance("dicter");
  w.addSpacer(6); filet(w, 0, ENCRE); w.addSpacer(2); filet(w, 0, ENCRE); w.addSpacer(2);
  for (const o of L.slice(0, L.length > max + 1 ? max : max + 1)) {
    const l = w.addStack(); l.centerAlignContent(); l.setPadding(8, 0, 8, 0); icone(l, o.ck ? "checkmark.square.fill" : "square", 22, o.ck ? VERT : ENCRE); l.addSpacer(10);
    txt(l, maj1(o.n), o.ck ? Font.systemFont(16) : Font.semiboldSystemFont(16), o.ck ? C("#8d8475") : ENCRE); l.addSpacer(); if (o.q > 1) txt(l, "× " + o.q, Font.systemFont(13), GRIS);
    l.setAction((o.ck ? "Remettre " : "Pris : ") + o.n, { id: `ck:${o.ck ? 0 : 1}:${o.k}` });
  }
  if (L.length > max + 1) { w.addSpacer(4); txt(w, `et ${L.length - max} autres produits`, Font.systemFont(12), GRIS); } w.addSpacer(); return w;
}
function dessiner(quoi, fam) {
  if (!lien) return wRelier(); charger();
  return quoi === "dicter" ? wDicter() : quoi === "finir" ? wFinir() : quoi === "liste" ? wListe(fam === "large" || fam === "extraLarge") : wMois(fam !== "small");
}
function toucher(id) {
  const t = Date.now(), p = id.split(":"); if (p[0] !== "maj") charger();
  if (p[0] === "ck") { const k = p.slice(2).join(":"), o = shopItems().find(o => o.k === k); geste({ t: "ck", k, n: o ? o.n : k, ck: p[1] === "1", ts: t }); }
  else if (p[0] === "mange" || p[0] === "jete") { const e = p.slice(2).join(":"), x = exps.find(z => z.id === e); if (!x) return; geste({ t: "use", id: e, i: p[1], v: p[0], d: today() }); ecrire("fait.json", { id: e, i: p[1], v: p[0], n: maj1(nomL(x.lines[+p[1]])), at: t }); }
  else if (p[0] === "annule") { const f = lire("fait.json", null); if (f) geste({ t: "unuse", id: f.id, i: f.i }); oter("fait.json"); }
}

// ---------- dans l'appli Scriptable ----------
async function dire(titre, msg, choix) { const a = new Alert(); a.title = titre; if (msg) a.message = msg; choix.forEach((c, i) => i === choix.length - 1 && choix.length > 1 ? a.addCancelAction(c) : a.addAction(c)); const r = await a.presentAlert(); return r < 0 ? choix.length - 1 : r; }
function invitation(t) {
  const m = /rejoindre=([A-Za-z0-9_-]{40,})/.exec(String(t || "")); if (!m) return null;
  try { let b = m[1].replace(/-/g, "+").replace(/_/g, "/"); while (b.length % 4) b += "="; const o = JSON.parse(Data.fromBase64String(b).toRawString()); return /^https:\/\/[a-z0-9-]+\.supabase\.(co|in)\/*$/.test(o.u) && String(o.k).length >= 20 && String(o.f).length >= 20 ? { u: o.u.replace(/\/+$/, ""), k: o.k, f: o.f } : null; } catch (e) { return null; }
}
async function relier() {
  let o = null; try { o = invitation(Pasteboard.pasteString()); } catch (e) {}
  while (!o) { const a = new Alert(); a.title = "Relier à Notre budget"; a.message = "Collez ici le message d'invitation reçu de Notre budget (Réglages, Espace commun, Envoyer le lien par message)."; a.addTextField("Collez le message ici", ""); a.addAction("Relier"); a.addCancelAction("Plus tard"); if (await a.presentAlert() < 0) return false; o = invitation(a.textFieldValue(0)); if (!o) await dire("Je ne reconnais pas ce lien", "Copiez le message en entier, puis recommencez.", ["D'accord"]); }
  const a = new Alert(); a.title = "Qui utilise cet iPhone ?"; a.message = "Pour que l'autre téléphone sache qui ajoute un produit."; a.addTextField("Prénom", (lien && lien.me) || ""); a.addAction("Continuer"); await a.presentAlert(); o.me = a.textFieldValue(0).trim().split(/\s+/)[0].slice(0, 20);
  const avant = [lien, etat]; lien = o; etat = { tout: {}, since: null, maj: 0 }; const vieux = gestes(); for (const [n] of vieux) oter(n); oter("fait.json");
  if (!await synchro()) { [lien, etat] = avant; for (const [n, g] of vieux) ecrire(n, g); await dire("La connexion a échoué", "Vérifiez internet, puis recommencez.", ["D'accord"]); return false; }
  Keychain.set(CLE, JSON.stringify(lien)); await dire("C'est relié !", "Vous pouvez poser les widgets sur l'écran d'accueil.", ["Parfait"]); return true;
}
async function comprendre(dit) {
  const L = shopItems().filter(o => !o.ck).map(o => o.n), K = [...new Set([...L, ...shopHabits().sort((a, b) => b.nd - a.nd).map(h => h.n)])].slice(0, 200);
  const corps = { contents: [{ role: "user", parts: [{ text: voAsk(dit, L, K) }] }], generationConfig: { responseMimeType: "application/json", thinkingConfig: { thinkingLevel: "low" } } };
  for (const p of [{ ...corps, _model: "gemini-3.5-flash-lite" }, corps]) try { // le modèle rapide d'abord
    const r = await rpc("nf_ai", { p_foyer: lien.f, p_body: p }, 10); if (r.status === 401) break; if (r.status !== 200) throw new Error("ia " + r.status);
    const t = r.body.candidates[0].content.parts.map(p => p.text || "").join(""), o = JSON.parse(t.slice(t.indexOf("{"), t.lastIndexOf("}") + 1)); if (Array.isArray(o.l)) return o.l;
  } catch (e) { console.warn(String(e)); }
  return voSplit(dit);
}
/** Ajoute et enlève, dans l'ordre où c'est dit. tous = ce qui a changé depuis l'ouverture ; rend les produits introuvables. */
function changer(l, tous) {
  const rien = []; const noter = (g, plus) => { geste(g); const i = tous.findIndex(x => x.k === g.k); const prev = i >= 0 ? tous.splice(i, 1)[0].prev : shop[g.k] || null; tous.push({ k: g.k, n: g.n, q: g.q, plus, prev }); charger(); };
  const enlever = o => { const h = shopHabits().find(h => h.k === o.k); noter(h && h.nd >= 2 ? { t: "have", k: o.k, n: h.n, until: isoD(new Date(Date.now() + Math.max(7, h.iv || 7) * DAY)), ts: Date.now() } : { t: "del", k: o.k, n: o.n, ts: Date.now() }, false); };
  for (const o of shopItems()) if (!o.auto && voHasVerb(o.n)) enlever(o); // phrases écrites telles quelles par la première version
  for (const [n0, q0, op] of voFix(l)) {
    const n = n0.slice(0, 80), now = shopItems(); let k = shopKey(n); if (!k) continue;
    if (op === "-") { const o = voFind(n, now); if (o) enlever(o); else if (!tous.some(x => !x.plus && voSame(x.n, n))) rien.push(n); continue; }
    const on = now.find(o => o.k === k) || now.find(o => voSame(o.n, n)), q1 = Math.round(+q0), q = q1 > 0 ? Math.min(99, q1) : on && !on.ck ? on.q : 1; if (on) k = on.k;
    noter({ t: "add", k, n: on ? on.n : n, q, ts: Date.now() }, true);
  }
  return rien;
}
async function dicter() {
  if (!lien && !await relier()) return; charger(); const tous = [];
  for (;;) {
    const frais = synchro(); // pendant qu'on parle, on récupère ce que l'autre téléphone vient de changer
    let dit = ""; try { dit = String(await Dictation.start("fr") || "").trim(); } catch (e) { await dire("Le micro ne répond pas", "Autorisez le micro et la reconnaissance vocale pour Scriptable dans les réglages de l'iPhone.", ["D'accord"]); return; }
    if (!dit) { if (await dire("Je n'ai rien entendu", "", ["Recommencer", "Fermer"]) === 0) continue; return; }
    await frais; charger();
    const rien = changer(await comprendre(dit), tous), ok = await synchro(); charger();
    const perdu = rien.length ? `Pas sur la liste : ${rien.join(", ")}` : "";
    if (!tous.length) { if (await dire(perdu ? "Rien à changer" : "Je n'ai pas entendu de produit", perdu || `J'ai compris : « ${dit} »`, ["Recommencer", "Fermer"]) === 0) continue; return; }
    const lignes = (t, L) => L.length ? t + "\n" + L.map(g => (g.plus ? "+ " : "− ") + maj1(g.n) + (g.plus && g.q > 1 ? " × " + g.q : "")).join("\n") : "";
    const c = await dire("C'est noté", [lignes("Ajouté", tous.filter(g => g.plus)), lignes("Enlevé", tous.filter(g => !g.plus)), perdu, ok ? "" : "Pas de réseau : ce sera envoyé plus tard."].filter(Boolean).join("\n\n"), ["Dicter encore", "Corriger", "C'est bon"]);
    if (c === 0) continue; if (c === 1) await corriger(tous); return;
  }
}
async function corriger(tous) {
  while (tous.length) { const i = await dire("Que faut-il annuler ?", "", [...tous.map(g => (g.plus ? "Ajout : " : "Retrait : ") + maj1(g.n)), "Terminé"]); if (i >= tous.length) return; const [g] = tous.splice(i, 1); geste({ t: "del", k: g.k, ts: Date.now(), ...(g.prev ? { prev: g.prev } : {}) }); await synchro(); charger(); }
}
async function nouvelle() {
  try { const r = new Request(SOURCE), t = await r.loadString(); if (r.response.statusCode !== 200 || !t.startsWith("// Notre budget")) throw new Error("source"); const f = /com~apple~CloudDocs|Mobile Documents/.test(module.filename) ? FileManager.iCloud() : fm; f.writeString(module.filename, t); await dire("Script à jour", "Fermez puis rouvrez Scriptable.", ["D'accord"]); }
  catch (e) { await dire("Mise à jour impossible", "Vérifiez internet, puis recommencez.", ["D'accord"]); }
}

// ---------- départ ----------
async function depart() {
  if (config.runsInWidget) {
    const fam = config.widgetFamily, p = String(args.widgetParameter || "").toLowerCase(), quoi = /finir|frigo/.test(p) ? "finir" : /mois|total/.test(p) ? "mois" : /liste/.test(p) ? "liste" : /dict|micro/.test(p) ? "dicter" : fam === "small" ? "dicter" : fam === "medium" ? "mois" : "liste";
    const a = args.widgetAction; if (lien) { if (a && a.id) toucher(a.id); else oter("fait.json"); await synchro(); }
    Script.setWidget(dessiner(quoi, fam)); return;
  }
  const f = args.queryParameters && args.queryParameters.faire;
  if (f === "dicter") return dicter(); if (f === "relier" || !lien) return void await relier();
  const c = await dire("Notre budget", "Que voulez-vous faire ?", ["Dicter la liste", "Changer de lien", "Mettre à jour le script", "Fermer"]);
  if (c === 0) await dicter(); else if (c === 1) await relier(); else if (c === 2) await nouvelle();
}
await depart(); Script.complete();
