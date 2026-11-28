export const LIMIT=1000;
export function classify(group='') {
 const g=group.normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase();
 if (/\banimes?\b/.test(g)) return 'anime';
 if (/\b(series?|tv shows)\b/.test(g)) return 'series';
 if (/\b(filmes?|movies?|vod)\b/.test(g)) return 'movie';
 if (/\b(live|canais|channels)\b/.test(g)||g.includes('tv ao vivo')) return 'live';
 return null;
}
function attr(s,key){
 const m=s.match(new RegExp('(?:^|\\s)'+key+'="([^"]*)"','i'));
 return m?.[1]||'';
}
function valid(url) {
 try {
  const u=new URL(url);
  return ['http:','https:'].includes(u.protocol)&&!u.username&&!u.password&&url.length<=3000 ? u.href : null;
 } catch{return null;}
}
export function parseM3U(raw){
 if(typeof raw!=='string'||!raw.trim())throw Error('Lista M3U vazia');
 if(Buffer.byteLength(raw,'utf8')>1024*1024)throw Error('Limite de 1 MB por lista');
 if(/#EXT-X-(TARGETDURATION|STREAM-INF|MEDIA-SEQUENCE)/.test(raw))throw Error('Arquivo HLS/M3U8 de vídeo, não lista de catálogo');
 const rows=[],seen=new Set();let meta='',title='',group='',invalid=0,duplicates=0;
 for(const sourceLine of raw.replace(/^\uFEFF/,'').split(/\r?\n/)){
  const line=sourceLine.trim();if(!line)continue;
  if(line.startsWith('#EXTINF:')){
   const at=line.indexOf(',');
   meta=at>=0?line.slice(0,at):line;
   title=at>=0?line.slice(at+1).trim():'';
   group=attr(meta,'group-title');
   continue;
  }
  if(line.startsWith('#EXTGRP:')){group=line.slice(8).trim();continue;}
  if(line.startsWith('#'))continue;
  const url=valid(line);
  if(!url)invalid++;
  else if(seen.has(url))duplicates++;
  else{
   if(rows.length>=LIMIT)throw Error('Limite de 1000 itens; divida a lista');
   seen.add(url);
   rows.push({title:(title||attr(meta,'tvg-name')||'Sem título').slice(0,250),
     kind:classify(group),stream_url:url,group_name:group.slice(0,200),
     tvg_id:attr(meta,'tvg-id').slice(0,200),logo_url:valid(attr(meta,'tvg-logo'))});
  }
  meta='';title='';group='';
 }
 return {entries:rows,invalid,duplicates,unclassified:rows.filter(e=>!e.kind).length};
}
