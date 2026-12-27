// Extrait de l'appli les règles du frigo, pour que les widgets jugent exactement pareil.
const fs=require("fs"),s=fs.readFileSync(process.argv[2],"utf8");
const a=s.indexOf("const FRESH_RULES="),b=s.indexOf("function freshInfo",a);
const o=new Function(s.slice(a,b)+";return {FRESH_RULES,FRESH_SKIP}")();
const B="(?:(?<=[A-Za-z0-9_])(?![A-Za-z0-9_])|(?<![A-Za-z0-9_])(?=[A-Za-z0-9_]))";
const j=r=>r.source.replace(/\\b/g,B);
fs.writeFileSync(process.argv[3],JSON.stringify({skip:j(o.FRESH_SKIP),rules:o.FRESH_RULES.map(([r,f,d])=>[j(r),f,d])}));
