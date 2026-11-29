import {randomBytes, scryptSync, timingSafeEqual, createHmac} from 'node:crypto';
export function hashPassword(password) {
  if (typeof password !== 'string' || password.length < 12) throw Error('A senha precisa de pelo menos 12 caracteres');
  const salt = randomBytes(16).toString('hex');
  return 'scrypt:' + salt + ':' + scryptSync(password,salt,64).toString('hex');
}
export function verifyPassword(password,stored) {
  if (typeof stored !== 'string' || !stored.startsWith('scrypt:')) return false;
  const [,salt,hex] = stored.split(':');
  if (!salt || !hex || !/^[a-f0-9]{128}$/.test(hex)) return false;
  const actual = scryptSync(String(password),salt,64);
  return timingSafeEqual(actual, Buffer.from(hex,'hex'));
}
function base64(x){return Buffer.from(JSON.stringify(x)).toString('base64url');}
export function issueToken(user,secret) {
  const payload = base64({sub:user.id,role:user.role,ver:user.token_version,exp:Math.floor(Date.now()/1000)+8*3600});
  const signature = createHmac('sha256',secret).update(payload).digest('base64url');
  return payload+'.'+signature;
}
export function readToken(token,secret) {
  if (!token || typeof token!=='string') return null;
  const [payload,signature,...extra]=token.split('.');
  if (!payload || !signature || extra.length) return null;
  const expected = createHmac('sha256',secret).update(payload).digest();
  let provided;try{provided=Buffer.from(signature,'base64url');}catch{return null;}
  if(provided.length!==expected.length || !timingSafeEqual(provided,expected))return null;
  let data;try{data=JSON.parse(Buffer.from(payload,'base64url').toString('utf8'));}catch{return null;}
  if(typeof data.sub!=='string'||!Number.isSafeInteger(data.exp)||data.exp<=Date.now()/1000)return null;
  return data;
}
