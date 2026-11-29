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
 const monthSchema=z.object({month:z.string().regex(/^\d{4}-(0[1-9]|1[0-2])$/)}).strict();
 router.get('/admin/payments/monthly',auth,allowed,admin,wrap(async(req,res)=>{
  const parsed=monthSchema.safeParse(req.query);
  if(!parsed.success)return res.status(400).json({error:'Informe mês no formato AAAA-MM'});
  const month=parsed.data.month;
  const {rows:[result]}=await db.query(
   `SELECT
    count(*)::int AS total_count,
    count(*) FILTER(WHERE status='paid')::int AS paid_count,
    count(*) FILTER(WHERE status='pending')::int AS pending_count,
    count(*) FILTER(WHERE status='pending' AND due_date<current_date)::int AS overdue_count,
    count(*) FILTER(WHERE status='cancelled')::int AS cancelled_count,
    COALESCE(sum(amount_cents) FILTER(WHERE status='paid'),0)::bigint::text AS paid_cents,
    COALESCE(sum(amount_cents) FILTER(WHERE status='pending'),0)::bigint::text AS pending_cents,
    COALESCE(sum(amount_cents) FILTER(WHERE status='pending' AND due_date<current_date),0)::bigint::text AS overdue_cents,
    COALESCE(sum(amount_cents) FILTER(WHERE status='cancelled'),0)::bigint::text AS cancelled_cents
    FROM payments
    WHERE due_date>=$1::date AND due_date<($1::date+interval '1 month')`,
   [month+'-01']
  );
  res.set('Cache-Control','private, no-store');
  res.json({month,...result});
 }));
 router.get('/admin/payments/trend',auth,allowed,admin,wrap(async(req,res)=>{
  const parsed=monthSchema.safeParse(req.query);
  if(!parsed.success)return res.status(400).json({error:'Informe mês final no formato AAAA-MM'});
  const month=parsed.data.month;
  const {rows}=await db.query(
   `WITH months AS (
     SELECT generate_series($1::date-interval '5 months',$1::date,interval '1 month')::date AS first_day
    )
    SELECT to_char(m.first_day,'YYYY-MM') AS month,
     count(p.id)::int AS total_count,
     count(p.id) FILTER(WHERE p.status='paid')::int AS paid_count,
     count(p.id) FILTER(WHERE p.status='pending')::int AS pending_count,
     count(p.id) FILTER(WHERE p.status='pending' AND p.due_date<current_date)::int AS overdue_count,
     COALESCE(sum(p.amount_cents) FILTER(WHERE p.status='paid'),0)::bigint::text AS paid_cents,
     COALESCE(sum(p.amount_cents) FILTER(WHERE p.status='pending'),0)::bigint::text AS pending_cents,
     COALESCE(sum(p.amount_cents) FILTER(WHERE p.status='pending' AND p.due_date<current_date),0)::bigint::text AS overdue_cents
    FROM months m LEFT JOIN payments p
    ON p.due_date>=m.first_day AND p.due_date<(m.first_day+interval '1 month')
    GROUP BY m.first_day ORDER BY m.first_day`,
   [month+'-01']
  );
  res.set('Cache-Control','private, no-store');
  res.json({ending_month:month,months:rows});
 }));
 router.get('/admin/payments/audit',auth,allowed,admin,wrap(async(_req,res)=>{
   const {rows}=await db.query(
     "SELECT e.id,e.payment_id,e.action,e.occurred_at,u.username AS actor,p.amount_cents,c.username AS client_name FROM payment_events e JOIN app_users u ON u.id=e.actor_id JOIN payments p ON p.id=e.payment_id JOIN app_users c ON c.id=p.client_id ORDER BY e.occurred_at DESC,e.id DESC LIMIT 200"
   );
   res.json(rows);
 }));
 const exportSchema=z.object({
  status:z.enum(['all','pending','paid','cancelled','overdue']).default('all'),
  from:z.string().regex(/^\d{4}-\d{2}-\d{2}$/).optional(),
  to:z.string().regex(/^\d{4}-\d{2}-\d{2}$/).optional()
 }).strict();
 const validDate=value=>!value||!Number.isNaN(Date.parse(value+'T00:00:00Z'));
 const csvCell=value=>{
  const text=String(value??'');
  const safe=/^\s*[=+\-@]/.test(text)?"'"+text:text;
  return '"'+safe.replaceAll('"','""')+'"';
 };
 router.get('/admin/payments/export',auth,allowed,admin,wrap(async(req,res)=>{
  const parsed=exportSchema.safeParse(req.query);
  if(!parsed.success||!validDate(parsed.data?.from)||!validDate(parsed.data?.to)||
    (parsed.data.from&&parsed.data.to&&parsed.data.from>parsed.data.to)){
   return res.status(400).json({error:'Filtros de cobrança inválidos'});
  }
  const {status,from,to}=parsed.data;
  const clause="WHERE ($1='all' OR ($1='overdue' AND p.status='pending' AND p.due_date<current_date) OR p.status=$1)"+
   " AND ($2::date IS NULL OR p.due_date>=$2::date)"+
   " AND ($3::date IS NULL OR p.due_date<=$3::date)";
  const params=[status,from??null,to??null];
  const counter=await db.query('SELECT count(*)::int AS total FROM payments p '+clause,params);
  if(counter.rows[0].total>5000)return res.status(409).json({error:'Mais de 5000 cobranças; filtre por período'});
  const {rows}=await db.query(
   'SELECT u.username,p.amount_cents,p.status,p.due_date,p.paid_at,p.note FROM payments p JOIN app_users u ON u.id=p.client_id '+
   clause+' ORDER BY p.due_date DESC,p.id DESC LIMIT 5000',params
  );
  const lines=[
   ['Cliente','Valor (R$)','Situação','Vencimento','Pagamento (UTC)','Observação'].map(csvCell).join(';'),
   ...rows.map(p=>[
    p.username,(p.amount_cents/100).toFixed(2).replace('.',','),p.status,
    p.due_date instanceof Date?p.due_date.toISOString().slice(0,10):String(p.due_date).slice(0,10),
    p.paid_at?new Date(p.paid_at).toISOString():'',p.note
   ].map(csvCell).join(';'))
  ];
  res.set('Content-Type','text/csv; charset=utf-8');
  res.set('Content-Disposition','attachment; filename="nexus-play-financeiro.csv"');
  res.set('Cache-Control','private, no-store');
  res.send('\uFEFF'+lines.join('\r\n')+'\r\n');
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
