import {readFileSync} from 'node:fs';
import assert from 'node:assert/strict';
const main=readFileSync(new URL('../app/src/main/AndroidManifest.xml',import.meta.url),'utf8');
const debug=readFileSync(new URL('../app/src/debug/AndroidManifest.xml',import.meta.url),'utf8');
assert.match(main,/android:usesCleartextTraffic="false"/);
assert.match(debug,/android:usesCleartextTraffic="true"/);
assert.match(debug,/tools:replace="android:usesCleartextTraffic"/);
console.log('Manifesto padrão exige TLS; debug libera HTTP somente para testes.');
