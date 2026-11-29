import {Pool} from 'pg';

/**
 * DATABASE_URL is supported for hosted PostgreSQL. Local Docker prefers
 * PGHOST/PGUSER/PGPASSWORD/PGDATABASE so special characters in a password
 * are not interpolated into a connection URL.
 */
export function createDbPool(environment=process.env) {
  if(environment.DATABASE_URL){
    return new Pool({connectionString:environment.DATABASE_URL});
  }
  const {PGHOST,PGUSER,PGPASSWORD,PGDATABASE}=environment;
  if(!PGHOST||!PGUSER||!PGPASSWORD||!PGDATABASE){
    throw Error('Configure DATABASE_URL ou PGHOST, PGUSER, PGPASSWORD e PGDATABASE');
  }
  return new Pool({
    host:PGHOST,user:PGUSER,password:PGPASSWORD,database:PGDATABASE,
    port:Number(environment.PGPORT||5432)
  });
}
