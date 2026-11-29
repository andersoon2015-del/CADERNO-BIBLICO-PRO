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
 router.post('/admin/payments',auth,allowed,admin,wrap(async(req,res)=>{
   const parsed=creation.safeParse(req.body);
   if(!parsed.success || !Number.isFinite(Date.parse(parsed.data.due_date+'T00:00:00Z')))
     return res.status(400).json({error:'Dados da cobrança inválidos'});
   const x=parsed.data;
   const {rows}=await db.query(
     "INSERT INTO payments(client_id,amount_cents,due_date,note) SELECT id,$2,$3,$4 FROM app_users WHERE id=$1 AND role='client' RETURNING id,client_id,amount_cents,due_date,status,note",
     [x.client_id,x.amount_cents,x.due_date,x.note]
   );
   if(!rows.length)return res.status(404).json({error:'Cliente não encontrado'});
   res.status(201).json(rows[0]);
 }));
 router.patch('/admin/payments/:id',auth,allowed,admin,wrap(async(req,res)=>{
   const id=uuid.safeParse(req.params.id);
   const body=z.object({status:z.enum(['paid','cancelled'])}).strict().safeParse(req.body);
   if(!id.success||!body.success)return res.status(400).json({error:'Dados inválidos'});
   const {rows}=await db.query(
     "UPDATE payments SET status=$2,paid_at=CASE WHEN $2='paid' THEN now() ELSE NULL END,updated_at=now() WHERE id=$1 AND status='pending' RETURNING id,status,paid_at",
     [id.data,body.data.status]
   );
   if(!rows.length)return res.status(409).json({error:'Cobrança inexistente ou já finalizada'});
   res.json(rows[0]);
 }));
 return router;
}
