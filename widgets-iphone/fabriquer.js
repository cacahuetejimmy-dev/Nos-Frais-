// node fabriquer.js ../index.html : recopie dans le script les calculs de l'appli, sans les réécrire.
const fs=require("fs"),s=fs.readFileSync(process.argv[2],"utf8"),d=__dirname+"/";
const cut=(a,b)=>{const i=s.indexOf(a),j=s.indexOf(b,i+1);if(i<0||j<0)throw new Error("introuvable : "+a);return s.slice(i,j).trim()+"\n"},ligne=a=>cut("\n"+a,"\n").trim()+"\n";
const L=a=>{const i=s.indexOf("\n"+a);if(i<0)throw new Error("introuvable : "+a);return s.slice(i+1,s.indexOf("\n",i+1))+"\n"};
const code=L("const pad=")+L("const today=")+L("const mkey=")+L("const eur=")+L("const DAY=")+L("const dOf=")+cut("const FRESH_RULES=","function freshMsg")+cut("const SHOP_CATS=","function shopSet")+L("const shopWords=")+L("function eurR")+L("function prevCmp")+cut("function voPrompt","const VO_NUM").replace(/^function voPrompt\(txt\)\{\s*const L=[^\n]*\n/,"function consigne(txt,K){\n")+cut("const VO_NUM=","async function voSend");
const t=fs.readFileSync(d+"modele.js","utf8").replace("/*APPLI*/",()=>code);fs.writeFileSync(d+"Notre-budget.js",t);console.log(t.length);
