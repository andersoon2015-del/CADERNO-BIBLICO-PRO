import {XMLParser, XMLValidator} from 'fast-xml-parser';
export const MAX_XMLTV_BYTES=1024*1024;
export const MAX_PROGRAMMES=1000;
function getText(value){
 const v=Array.isArray(value)?value[0]:value;
 if(v==null)return '';
 return typeof v==='object'?String(v['#text']??''):String(v);
}
export function parseXmltvDate(value){
 const m=String(value??'').trim().match(/^(\d{4})(\d{2})(\d{2})(\d{2})(\d{2})(\d{2})?(?:\s*([+-])(\d{2})(\d{2}))?$/);
 if(!m)return null;
 const [,ys,ms,ds,hs,mins,ss='00',sign,oh='00',om='00']=m;
 const [y,mo,d,h,mi,s]=[ys,ms,ds,hs,mins,ss].map(Number);
 if(mo<1||mo>12||d<1||d>31||h>23||mi>59||s>59||+oh>23||+om>59)return null;
 const time=Date.UTC(y,mo-1,d,h,mi,s);
 const check=new Date(time);
 if(check.getUTCFullYear()!==y||check.getUTCMonth()!==mo-1||check.getUTCDate()!==d)return null;
 const offset=(sign==='-'?-1:1)*(Number(oh)*60+Number(om));
 return new Date(time-offset*60000).toISOString();
}
export function parseXmltv(xml){
 if(typeof xml!=='string'||!xml.trim())throw Error('Informe um arquivo XMLTV');
 if(Buffer.byteLength(xml,'utf8')>MAX_XMLTV_BYTES)throw Error('Arquivo acima de 1 MB');
 if(/<!DOCTYPE|<!ENTITY/i.test(xml))throw Error('DOCTYPE e entidades externas não são permitidos');
 if(XMLValidator.validate(xml)!==true)throw Error('XML malformado');
 const tv=new XMLParser({ignoreAttributes:false,attributeNamePrefix:'@_',processEntities:false}).parse(xml)?.tv;
 if(!tv||typeof tv!=='object')throw Error('Raiz XMLTV <tv> não encontrada');
 const list=tv.programme==null?[]:Array.isArray(tv.programme)?tv.programme:[tv.programme];
 if(list.length>MAX_PROGRAMMES)throw Error('Limite de 1000 programas');
 const entries=[],seen=new Set();let invalid=0;
 for(const p of list){
  const channel=String(p?.['@_channel']??'').trim();
  const start=parseXmltvDate(p?.['@_start']);
  const end=parseXmltvDate(p?.['@_stop']);
  const title=getText(p?.title).trim().slice(0,300);
  if(!channel||channel.length>200||!start||!end||end<=start||!title){invalid++;continue;}
  const key=channel+'|'+start;
  if(seen.has(key)){invalid++;continue;}seen.add(key);
  entries.push({channel_id:channel,start_at:start,end_at:end,title,description:getText(p?.desc).slice(0,2000)});
 }
 return {entries,total:entries.length,invalid};
}
