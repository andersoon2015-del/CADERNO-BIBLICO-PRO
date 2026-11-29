import {Router} from 'express';
import {z} from 'zod';

const uuid=z.string().uuid();
const creation=z.object({
  client_id:uuid,
  amount_cents:z.number().int().min(1).max(100000000),
  due_date:z.string().regex(/^\d{4}-\d{2}-\d{2}$/),
  note:z.string().max(500).default('')
}).strict();

export function createPaymentsRouter({db,auth,allowed,admin,wrap}){
 const router=Router();
 router.get('/admin/payments',auth,allowed,admin,wrap(async(req,res)=>{
   const {rows}=await db.query(
     "SELECT p.id,p.client_id,u.username AS client_name,p.amount_cents,p.due_date,p.status,p.method,p.note,p.paid_at,p.created_at FROM payments p JOIN app_users u ON u.id=p.client_id ORDER BY p.created_at DESC LIMIT 500"
   );
   res.json(rows);
 }));
 router.get('/admin/payments/summary',auth,allowed,admin,wrap(async(req,res)=>{
   const {rows}=await db.query(
     "SELECT count(*) FILTER (WHERE status='pending')::int AS pending_count, COALESCE(sum(amount_cents) FILTER (WHERE status='pending'),0)::bigint::text AS pending_cents, COALESCE(sum(amount_cents) FILTER (WHERE status='paid'),0)::bigint::text AS paid_cents, count(*) FILTER (WHERE status='pending' AND due_date<current_date)::int AS overdue_count FROM payments"
   );
   res.json(rows[0]);
 }));
 router.get('/admin/payments/audit',auth,allowed,admin,wrap(async(_req,res)=>{
   const {rows}=await db.query(
     "SELECT e.id,e.payment_id,e.action,e.occurred_at,u.username AS actor,p.amount_cents,c.username AS client_name FROM payment_events e JOIN app_users u ON u.id=e.actor_id JOIN payments p ON p.id=e.payment_id JOIN app_users c ON c.id=p.client_id ORDER BY e.occurred_at DESC,e.id DESC LIMIT 200"
   );
   res.json(rows);
 }));
 router.post('/admin/payments',auth,allowed,admin,wrap(async(req,res)=>{
   const parsed=creation.safeParse(req.body);
   if(!parsed.success || !Number.isFinite(Date.parse(parsed.data.due_date+'T00:00:00Z')))
     return res.status(400).json({error:'Dados da cobrança inválidos'});
   const x=parsed.data;
   const conn=await db.connect();
   try {
     await conn.query('BEGIN');
     const {rows}=await conn.query(
       "INSERT INTO payments(client_id,amount_cents,due_date,note) SELECT id,$2,$3,$4 FROM app_users WHERE id=$1 AND role='client' RETURNING id,client_id,amount_cents,due_date,status,note",
       [x.client_id,x.amount_cents,x.due_date,x.note]
     );
     if(!rows.length){await conn.query('ROLLBACK');return res.status(404).json({error:'Cliente não encontrado'});}
     await conn.query('INSERT INTO payment_events(payment_id,actor_id,action) VALUES($1,$2,$3)',
       [rows[0].id,req.user.sub,'created']);
     await conn.query('COMMIT');
     res.status(201).json(rows[0]);
   }catch(err){await conn.query('ROLLBACK').catch(()=>{});throw err;}
   finally{conn.release();}
 }));
 router.patch('/admin/payments/:id',auth,allowed,admin,wrap(async(req,res)=>{
   const id=uuid.safeParse(req.params.id);
   const body=z.object({status:z.enum(['paid','cancelled'])}).strict().safeParse(req.body);
   if(!id.success||!body.success)return res.status(400).json({error:'Dados inválidos'});
   const conn=await db.connect();
   try{
     await conn.query('BEGIN');
     const {rows}=await conn.query(
       "UPDATE payments SET status=$2,paid_at=CASE WHEN $2='paid' THEN now() ELSE NULL END,updated_at=now() WHERE id=$1 AND status='pending' RETURNING id,status,paid_at",
       [id.data,body.data.status]
     );
     if(!rows.length){await conn.query('ROLLBACK');return res.status(409).json({error:'Cobrança inexistente ou já finalizada'});}
     await conn.query('INSERT INTO payment_events(payment_id,actor_id,action) VALUES($1,$2,$3)',
       [rows[0].id,req.user.sub,body.data.status]);
     await conn.query('COMMIT');
     res.json(rows[0]);
   }catch(err){await conn.query('ROLLBACK').catch(()=>{});throw err;}
   finally{conn.release();}
 }));
 return router;
}
