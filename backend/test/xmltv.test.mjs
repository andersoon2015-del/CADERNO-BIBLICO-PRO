import test from 'node:test';
import assert from 'node:assert/strict';
import {parseXmltv,parseXmltvDate} from '../src/xmltv.mjs';
test('lê programação e converte fuso horário',()=>{
 const xml='<tv><programme start="20261128140000 -0300" stop="20261128150000 -0300" channel="canal.1"><title lang="pt">Jornal</title><desc>Notícias</desc></programme></tv>';
 const r=parseXmltv(xml);
 assert.equal(r.total,1);
 assert.equal(r.entries[0].channel_id,'canal.1');
 assert.equal(r.entries[0].title,'Jornal');
 assert.equal(r.entries[0].start_at,'2026-11-28T17:00:00.000Z');
});
test('recusa datas impossíveis e DTD',()=>{
 assert.equal(parseXmltvDate('20260230090000 +0000'),null);
 assert.throws(()=>parseXmltv('<!DOCTYPE tv><tv/>'),/DOCTYPE/);
});
test('descarta programação incompleta, não inventa horários',()=>{
 const r=parseXmltv('<tv><programme channel="x" start="20261128120000 +0000" stop="20261128110000 +0000"><title>Programa</title></programme></tv>');
 assert.equal(r.total,0);assert.equal(r.invalid,1);
});
test('permite XMLTV sem programas',()=>{
 assert.equal(parseXmltv('<tv><channel id="x"/></tv>').total,0);
});
