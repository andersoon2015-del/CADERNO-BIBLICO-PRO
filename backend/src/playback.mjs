import {Router} from 'express';
import {z} from 'zod';
import {canStartPlayback,MAX_SCREENS,SESSION_TTL_SECONDS,safeStreamUrl} from './playback-policy.mjs';

const uuid = z.string().uuid();
const startSchema=z.object({content_id:uuid,device_id:z.string().min(1).max(128)}).strict();

export function createPlaybackRouter({db,auth,allowed,admin,wrap}) {
  const router=Router();

  router.post('/playback/start',auth,allowed,wrap(async(req,res)=>{
    const parsed=startSchema.safeParse(req.body);
    if(!parsed.success) return res.status(400).json({error:'Dados de reprodução inválidos'});
    const {content_id,device_id}=parsed.data;
    const conn=await db.connect();
    try {
      await conn.query('BEGIN');
      // Serializa os inícios de reprodução do mesmo cliente.
      const {rows:[account]}=await conn.query(
        'SELECT status,role,expires_at,token_version FROM app_users WHERE id=$1 FOR UPDATE',
        [req.user.sub]
      );
      if(!account||account.status!=='active'||
        (account.role==='client'&&(!account.expires_at||new Date(account.expires_at)<=new Date()))||
        account.token_version!==req.user.ver){
        await conn.query('ROLLBACK');
        return res.status(403).json({error:'Acesso ou assinatura inválidos'});
      }
      const media=await conn.query(
        'SELECT id,stream_url FROM contents WHERE id=$1 AND published=true FOR SHARE',
        [content_id]
      );
      const streamUrl=safeStreamUrl(media.rows[0]?.stream_url);
      if(!streamUrl){await conn.query('ROLLBACK');return res.status(404).json({error:'Conteúdo indisponível'});}
      // Uma tela física só deve ocupar um slot. A transação já bloqueou a
      // linha do cliente, serializando trocas de mídia no mesmo aparelho.
      await conn.query(
        'UPDATE playback_sessions SET stopped_at=now() WHERE user_id=$1 AND device_id=$2 AND stopped_at IS NULL',
        [req.user.sub,device_id]
      );
      const {rows:[{count}]}=await conn.query(
        `SELECT count(*)::int AS count FROM playback_sessions
         WHERE user_id=$1 AND stopped_at IS NULL
           AND last_heartbeat_at>now()-($2::int * interval '1 second')`,
        [req.user.sub,SESSION_TTL_SECONDS]
      );
      if(!canStartPlayback(count,MAX_SCREENS)){
        await conn.query('ROLLBACK');
        return res.status(409).json({error:'Limite de três telas simultâneas atingido'});
      }
      const {rows:[session]}=await conn.query(
        'INSERT INTO playback_sessions(user_id,content_id,device_id) VALUES($1,$2,$3) RETURNING id',
        [req.user.sub,content_id,device_id]
      );
      await conn.query('COMMIT');
      res.status(201).json({session_id:session.id,stream_url:streamUrl});
    } catch(error){await conn.query('ROLLBACK').catch(()=>{});throw error;}
    finally{conn.release();}
  }));

  router.post('/playback/:id/heartbeat',auth,allowed,wrap(async(req,res)=>{
    if(!uuid.safeParse(req.params.id).success)return res.status(400).json({error:'Sessão inválida'});
    const {rowCount}=await db.query(
      `UPDATE playback_sessions SET last_heartbeat_at=now()
       WHERE id=$1 AND user_id=$2 AND stopped_at IS NULL
       AND last_heartbeat_at>now()-($3::int * interval '1 second')
       AND EXISTS (SELECT 1 FROM contents c WHERE c.id=playback_sessions.content_id AND c.published=true)`,
      [req.params.id,req.user.sub,SESSION_TTL_SECONDS]
    );
    if(!rowCount)return res.status(404).json({error:'Sessão encerrada ou expirada'});
    res.json({ok:true});
  }));

  router.post('/playback/:id/stop',auth,allowed,wrap(async(req,res)=>{
    if(!uuid.safeParse(req.params.id).success)return res.status(400).json({error:'Sessão inválida'});
    const {rowCount}=await db.query(
      'UPDATE playback_sessions SET stopped_at=now() WHERE id=$1 AND user_id=$2 AND stopped_at IS NULL',
      [req.params.id,req.user.sub]
    );
    res.json({ok:true,ended:rowCount>0});
  }));

  router.get('/admin/clients/:id/sessions',auth,allowed,admin,wrap(async(req,res)=>{
    if(!uuid.safeParse(req.params.id).success)return res.status(400).json({error:'Cliente inválido'});
    const {rows}=await db.query(
      `SELECT s.id,s.device_id,s.started_at,s.last_heartbeat_at,c.title AS content
       FROM playback_sessions s JOIN contents c ON c.id=s.content_id
       WHERE s.user_id=$1 AND s.stopped_at IS NULL
       AND s.last_heartbeat_at>now()-($2::int * interval '1 second')
       ORDER BY s.started_at DESC LIMIT 30`,
      [req.params.id,SESSION_TTL_SECONDS]
    );
    res.json(rows);
  }));

  router.post('/admin/clients/:id/sessions/stop-all',auth,allowed,admin,wrap(async(req,res)=>{
    const id=uuid.safeParse(req.params.id);
    if(!id.success)return res.status(400).json({error:'Cliente inválido'});
    const conn=await db.connect();
    try {
      await conn.query('BEGIN');
      // Mesmo bloqueio de linha usado em /playback/start; evita que outra
      // sessão seja criada simultaneamente à operação administrativa.
      const {rowCount}=await conn.query(
        "SELECT id FROM app_users WHERE id=$1 AND role='client' FOR UPDATE",[id.data]
      );
      if(!rowCount){await conn.query('ROLLBACK');return res.status(404).json({error:'Cliente não encontrado'});}
      const ended=await conn.query(
        'UPDATE playback_sessions SET stopped_at=now() WHERE user_id=$1 AND stopped_at IS NULL',
        [id.data]
      );
      await conn.query('COMMIT');
      res.json({ok:true,ended:ended.rowCount});
    }catch(error){await conn.query('ROLLBACK').catch(()=>{});throw error;}
    finally{conn.release();}
  }));

  router.post('/admin/sessions/:id/stop',auth,allowed,admin,wrap(async(req,res)=>{
    if(!uuid.safeParse(req.params.id).success)return res.status(400).json({error:'Sessão inválida'});
    const {rowCount}=await db.query(
      'UPDATE playback_sessions SET stopped_at=now() WHERE id=$1 AND stopped_at IS NULL',
      [req.params.id]
    );
    res.json({ok:true,ended:rowCount>0});
  }));

  return router;
}
