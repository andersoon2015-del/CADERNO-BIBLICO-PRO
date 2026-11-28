import {test} from 'node:test';
import assert from 'node:assert/strict';
import {MAX_SCREENS,canStartPlayback,safeStreamUrl} from '../src/playback-policy.mjs';

test('permite iniciar até três sessões',()=>{
  assert.equal(MAX_SCREENS,3);
  for(const active of [0,1,2])assert.equal(canStartPlayback(active),true);
  assert.equal(canStartPlayback(3),false);
  assert.equal(canStartPlayback(4),false);
});
test('rejeita contagens inválidas',()=>{
  for(const count of [-1,1.5,NaN,'2'])assert.equal(canStartPlayback(count),false);
});
test('aceita mídia HTTP e HTTPS, rejeita credenciais e protocolos inseguros',()=>{
  assert.equal(safeStreamUrl('https://example.org/filme.m3u8'),'https://example.org/filme.m3u8');
  assert.equal(safeStreamUrl('http://example.org/a.ts'),'http://example.org/a.ts');
  for(const url of ['file:///tmp/a','ftp://example.org/a','javascript:alert(1)','http://user:pass@example.org/a','not-url',null])
    assert.equal(safeStreamUrl(url),null);
});
