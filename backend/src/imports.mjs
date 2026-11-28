import {Router} from 'express';
import {z} from 'zod';
import {parseM3U} from './m3u.mjs';
const schema=z.object({
 playlist:z.string().min(1).max(1024*1024),
 fallback:z.enum(['skip','live','movie','series','anime']).default('skip'),
 publish:z.boolean().default(false)
}).strict();
export function createImportsRouter({db,auth,allowed,admin,wrap}){
 const router=Router();
 router.post('/admin/imports/preview',auth,allowed,admin,wrap(async(req,res)=>{
  const data=schema.safeParse(req.body);
  if(!data.success)return res.status(400).json({error:'Dados inválidos ou lista muito grande'});
  const result=parseM3U(data.data.playlist);
  res.json({...result,total:result.entries.length,entries:result.entries.slice(0,100)});
 }));
 router.post('/admin/imports/commit',auth,allowed,admin,wrap(async(req,res)=>{
  const data=schema.safeParse(req.body);
  if(!data.success)return res.status(400).json({error:'Dados inválidos'});
  const parsed=parseM3U(data.data.playlist);
  const connection=await db.connect();
  let inserted=0,alreadyExists=0,skipped=0;
  try{
   await connection.query('BEGIN');
   for(const entry of parsed.entries){
    const kind=entry.kind||(data.data.fallback==='skip'?null:data.data.fallback);
    if(!kind){skipped++;continue;}
    const result=await connection.query(
     "INSERT INTO contents(title,kind,synopsis,stream_url,published,group_name,tvg_id,logo_url) VALUES($1,$2,'',$3,$4,$5,$6,$7) ON CONFLICT DO NOTHING RETURNING id",
     [entry.title,kind,entry.stream_url,data.data.publish,entry.group_name,entry.tvg_id,entry.logo_url]
    );
    if(result.rowCount)inserted++;else alreadyExists++;
   }
   await connection.query('COMMIT');
  }catch(e){await connection.query('ROLLBACK').catch(()=>{});throw e;}
  finally{connection.release();}
  res.status(201).json({inserted,alreadyExists,skipped,invalid:parsed.invalid,duplicatesInFile:parsed.duplicates});
 }));
 return router;
}
