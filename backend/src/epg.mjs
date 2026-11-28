import {Router} from 'express';
import {z} from 'zod';
import {parseXmltv} from './xmltv.mjs';
const schema=z.object({xml:z.string().min(1).max(1024*1024)}).strict();
export function createEpgRouter({db,auth,allowed,admin,wrap}){
 const router=Router();
 router.post('/admin/epg/preview',auth,allowed,admin,wrap(async(req,res)=>{
  const p=schema.safeParse(req.body);
  if(!p.success)return res.status(400).json({error:'XMLTV inválido ou muito grande'});
  const r=parseXmltv(p.data.xml);
  res.json({total:r.total,invalid:r.invalid,channels:new Set(r.entries.map(x=>x.channel_id)).size,entries:r.entries.slice(0,60)});
 }));
 router.post('/admin/epg/commit',auth,allowed,admin,wrap(async(req,res)=>{
  const p=schema.safeParse(req.body);
  if(!p.success)return res.status(400).json({error:'XMLTV inválido'});
  const data=parseXmltv(p.data.xml);
  const client=await db.connect();let saved=0;
  try{
   await client.query('BEGIN');
   for(const entry of data.entries){
    await client.query(
     'INSERT INTO epg_programmes(channel_id,start_at,end_at,title,description) VALUES($1,$2,$3,$4,$5) ON CONFLICT(channel_id,start_at) DO UPDATE SET end_at=EXCLUDED.end_at,title=EXCLUDED.title,description=EXCLUDED.description',
     [entry.channel_id,entry.start_at,entry.end_at,entry.title,entry.description]
    );
    saved++;
   }
   await client.query('COMMIT');
  }catch(err){await client.query('ROLLBACK').catch(()=>{});throw err;}
  finally{client.release();}
  res.status(201).json({saved,invalid:data.invalid});
 }));
 router.get('/epg',auth,allowed,wrap(async(_req,res)=>{
  const sql=[
   'SELECT c.id AS content_id,c.title AS channel_name,c.tvg_id,',
   ' current_show.title AS current_title,current_show.start_at AS current_start,current_show.end_at AS current_end,',
   ' next_show.title AS next_title,next_show.start_at AS next_start,next_show.end_at AS next_end',
   ' FROM contents c',
   ' LEFT JOIN LATERAL (SELECT p.title,p.start_at,p.end_at FROM epg_programmes p',
   ' WHERE p.channel_id=c.tvg_id AND p.start_at<=now() AND p.end_at>now()',
   ' ORDER BY p.start_at DESC LIMIT 1) current_show ON true',
   ' LEFT JOIN LATERAL (SELECT p.title,p.start_at,p.end_at FROM epg_programmes p',
   ' WHERE p.channel_id=c.tvg_id AND p.start_at>now()',
   ' ORDER BY p.start_at ASC LIMIT 1) next_show ON true',
   " WHERE c.kind='live' AND c.published=true ORDER BY c.title ASC LIMIT 1000"
  ].join('');
  const {rows}=await db.query(sql);res.json(rows);
 }));
 return router;
}
