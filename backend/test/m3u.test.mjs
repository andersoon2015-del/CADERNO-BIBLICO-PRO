import test from 'node:test';
import assert from 'node:assert/strict';
import {parseM3U,classify} from '../src/m3u.mjs';
test('classifica apenas grupos conhecidos',()=>{
 const list='#EXTM3U\n#EXTINF:-1 group-title="TV ao Vivo",Canal\nhttps://example.org/live.m3u8\n#EXTINF:-1 group-title="Filmes",Longa\nhttps://example.org/movie.mp4\n#EXTINF:-1 group-title="Misturado",Outro\nhttps://example.org/other';
 const r=parseM3U(list);
 assert.deepEqual(r.entries.map(x=>x.kind),['live','movie',null]);
 assert.equal(r.unclassified,1);
});
test('desconsidera URL repetida e inválida',()=>{
 const r=parseM3U('#EXTM3U\n#EXTINF:-1,A\nhttps://example.org/a\n#EXTINF:-1,B\nhttps://example.org/a\n#EXTINF:-1,C\nfile:///etc/passwd');
 assert.equal(r.entries.length,1);
 assert.equal(r.duplicates,1);
 assert.equal(r.invalid,1);
});
test('recusa manifestos HLS usados como listas',()=>{
 assert.throws(()=>parseM3U('#EXTM3U\n#EXT-X-TARGETDURATION:3'),/HLS/);
});
test('reconhece séries e animes por grupos',()=>{
 assert.equal(classify('Séries'), 'series');
 assert.equal(classify('ANIMES'), 'anime');
 assert.equal(classify('Esportes'), null);
});
