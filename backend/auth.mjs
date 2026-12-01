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
  // Rejeitar tokens excessivos ou codificação ambígua antes de HMAC/JSON.
  // Os tokens emitidos pelo Nexus Play são muito menores que 2048 bytes.
  if (typeof token!=='string' || token.length>2048 || token.length<20) return null;
  const [payload,signature,...extra]=token.split('.');
  if (!payload || !signature || extra.length ||
      payload.length>1800 || signature.length!==43 ||
      !/^[A-Za-z0-9_-]+$/.test(payload) ||
      !/^[A-Za-z0-9_-]+$/.test(signature)) return null;
  const expected = createHmac('sha256',secret).update(payload).digest();
  let provided;
  try {
    provided=Buffer.from(signature,'base64url');
    if(provided.toString('base64url')!==signature) return null;
  }catch{return null;}
  if(provided.length!==expected.length || !timingSafeEqual(provided,expected))return null;
  let data;
  try {
    const decoded=Buffer.from(payload,'base64url');
    if(decoded.toString('base64url')!==payload) return null;
    data=JSON.parse(decoded.toString('utf8'));
  }catch{return null;}
  if(!data || typeof data!=='object' || Array.isArray(data) ||
     typeof data.sub!=='string' || data.sub.length>80 ||
     !Number.isSafeInteger(data.ver) || data.ver<0 ||
     !Number.isSafeInteger(data.exp) || data.exp<=Date.now()/1000 ||
     data.exp>Date.now()/1000+8*3600+60 ||
     !['admin','viewer'].includes(data.role)) return null;
  return data;
}
