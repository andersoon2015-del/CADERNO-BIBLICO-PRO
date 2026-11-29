import {Router} from 'express';
import {z} from 'zod';
const uuid=z.string().uuid();
export function createFavoritesRouter({db,auth,allowed,wrap}){
 const router=Router();
 router.get('/favorites',auth,allowed,wrap(async(req,res)=>{
  const {rows}=await db.query(
   'SELECT f.content_id FROM favorites f JOIN contents c ON c.id=f.content_id WHERE f.user_id=$1 AND c.published=true ORDER BY f.created_at DESC LIMIT 1000',
   [req.user.sub]);
  res.json(rows.map(x=>x.content_id));
 }));
 router.post('/favorites/:id',auth,allowed,wrap(async(req,res)=>{
  const id=uuid.safeParse(req.params.id);
  if(!id.success)return res.status(400).json({error:'Conteúdo inválido'});
  const {rows}=await db.query(
   'INSERT INTO favorites(user_id,content_id) SELECT $1,c.id FROM contents c WHERE c.id=$2 AND c.published=true ON CONFLICT DO NOTHING RETURNING content_id',
   [req.user.sub,id.data]);
  if(!rows.length){
   const exists=await db.query('SELECT id FROM contents WHERE id=$1 AND published=true',[id.data]);
   if(!exists.rowCount)return res.status(404).json({error:'Conteúdo indisponível'});
  }
  res.json({ok:true});
 }));
 router.delete('/favorites/:id',auth,allowed,wrap(async(req,res)=>{
  const id=uuid.safeParse(req.params.id);
  if(!id.success)return res.status(400).json({error:'Conteúdo inválido'});
  await db.query('DELETE FROM favorites WHERE user_id=$1 AND content_id=$2',[req.user.sub,id.data]);
  res.json({ok:true});
 }));
 return router;
}
