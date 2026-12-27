// Extrait de l'appli les règles du frigo, pour que les widgets jugent exactement pareil.
const fs=require("fs"),s=fs.readFileSync(process.argv[2],"utf8");
const a=s.indexOf("const FRESH_RULES="),b=s.indexOf("function freshInfo",a);
const o=new Function(s.slice(a,b)+";return {FRESH_RULES,FRESH_SKIP}")();
const B="(?:(?<=[A-Za-z0-9_])(?![A-Za-z0-9_])|(?<![A-Za-z0-9_])(?=[A-Za-z0-9_]))";
const j=r=>r.source.replace(/\\b/g,B);
const c=s.indexOf("const VO_NUM="),d=s.indexOf("async function voSend",c),v=new Function(s.slice(c,d)+";return {VO_VERB,VO_FILL,VO_SAY}")();
fs.writeFileSync(process.argv[3],JSON.stringify({verbe:v.VO_VERB.source,sens:v.VO_SAY.map(x=>x[0]).join(""),remplir:v.VO_FILL.source,skip:j(o.FRESH_SKIP),rules:o.FRESH_RULES.map(([r,f,d])=>[j(r),f,d])}));
const e=s.indexOf("function voAsk("),f=s.indexOf("const VO_NUM=",e),T=new Function(s.slice(e,f)+";return voAsk")()("@DIT@",["@LISTE@"],["@CONNUS@"]);
fs.writeFileSync(process.argv[4],T.replace('"@DIT@"',"@DIT@").replace('["@LISTE@"]',"@LISTE@").replace('["@CONNUS@"]',"@CONNUS@"));
