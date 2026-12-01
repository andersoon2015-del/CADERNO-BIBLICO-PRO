import test from 'node:test';
import assert from 'node:assert/strict';
import http from 'node:http';
import {hardenHttpServer} from './http-hardening.mjs';

test('define limites para headers, corpo e conexões HTTP',()=>{
  const server=http.createServer((_,res)=>res.end('ok'));
  try {
    assert.equal(hardenHttpServer(server),server);
    assert.equal(server.headersTimeout,15000);
    assert.equal(server.requestTimeout,30000);
    assert.equal(server.keepAliveTimeout,5000);
    assert.equal(server.maxRequestsPerSocket,100);
    assert.equal(server.timeout,35000);
    assert.ok(server.requestTimeout>server.headersTimeout);
  } finally {
    server.close();
  }
});
