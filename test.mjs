import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {clean,app} from './server.mjs';
const input=JSON.parse(readFileSync(new URL('service-usage.json',import.meta.url)));
test('snapshot totals exclude duplicate and ambiguous row',()=>{
  const {rows,notes}=clean(input);
  assert.equal(rows.length,239);
  assert.equal(notes.length,6);
  assert.equal(rows.reduce((s,r)=>s+r.requests,0),44229319);
  assert.equal(rows.filter(r=>r.cost_usd===null).length,1);
  assert.equal(rows.filter(r=>r.p95_ms==null).length,2);
});
test('canonical record wins regardless of input order',()=>{
  const r=input[0];
  const conflict={...r,service:r.service.toUpperCase(),requests:1234};
  assert.deepEqual(clean([conflict,r,r]).rows,[r]);
});
test('API filters inclusively and rejects bad ranges',async t=>{
  const server=app(input);
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  t.after(()=>server.close());
  const get=q=>fetch('http://127.0.0.1:'+server.address().port+'/api/usage?'+q);
  const data=await (await get('service=search&from=2026-10-09&to=2026-10-09')).json();
  assert.equal(data.rows.length,1);
  assert.equal(data.rows[0].cost_usd,null);
  assert.equal(data.rows[0].requests,273809);
  assert.equal((await get('from=2026-10-09&to=2026-10-08')).status,400);
  assert.equal((await get('from=2026-02-30')).status,400);
});
