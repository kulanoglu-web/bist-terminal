import test from 'node:test';
import assert from 'node:assert/strict';
import { runAgent } from './agent.mjs';
import fs from 'node:fs';

const base = i => 1700000000 + i * 86400;
function fixture() {
  const R = ['UP','DOWN','LOSS','FLAT','SINK'].map(t => ({t,cb:Array.from({length:253},(_,i) => {
    const c = t==='UP' ? 100+i : t==='FLAT' ? 100 : 400-i;
    return {t:base(i),c,o:c};
  })}));
  return { R, liq:R.map(o=>o.t), rows:R.map(o=>({t:o.t,lq:true,p:o.cb.at(-1).c,bk:{g:'A'}})), crash:true };
}
test('falling basket: rising stock identified, no orders, no duplicate session',()=>{
  const data=fixture(), {AG}=runAgent(null,data);
  assert.ok(AG.watch.market<0);
  assert.deepEqual(AG.watch.rising.map(r=>r.t),['UP']);
  assert.deepEqual(AG.watch.trend.map(r=>r.t),['UP']);
  assert.equal(AG.pend.length,0);
  const old=JSON.stringify(AG);
  assert.equal(runAgent(AG,data).changed,false);
  assert.equal(JSON.stringify(AG),old);
  delete AG.watch;
  runAgent(AG,data);
  assert.equal(AG.eq.length,1);
  assert.equal(AG.watch.trend.length,1);
});
test('stale, missing, short history, non-liquid and future bars',()=>{
  const data=fixture();
  data.R[0].cb.shift();
  data.R[0].cb.push({t:base(253),c:900});
  data.R[1].cb.pop();
  data.R[2].cb.splice(-2,1);
  data.R.push({t:'EXTRA',cb:data.R[0].cb});
  const w=runAgent(null,data).AG.watch;
  assert.equal(w.coverage,3);
  assert.equal(w.trend.length,0);
  assert.deepEqual(w.rising.map(r=>r.t),['UP']);
  assert.ok(w.rising[0].day<1);
});
test('long-term winners can be down today, normal portfolio unaffected',()=>{
  const d=fixture(); d.crash=false;d.R[0].cb.at(-1).c=349;
  const {AG}=runAgent(null,d);
  assert.equal(AG.watch.rising.length,0);
  assert.equal(AG.watch.trend[0].t,'UP');
  assert.equal(AG.pend.length,5);
});
test('Turkish mobile cards show both lists and tolerate older data',()=>{
  const html=fs.readFileSync(new URL('../www/index.html',import.meta.url),'utf8');
  const js=html.match(/<script>([\s\S]*)<\/script>/)[1];
  new Function(js);
  const render=new Function('dmy',js.slice(js.indexOf('function strengthCards('),js.indexOf('async function agentView('))+';return strengthCards')(x=>x);
  const output=render(runAgent(null,fixture()).AG.watch);
  assert.match(output,/Düşüşe rağmen/);
  assert.match(output,/Uzun vadeli/);
  assert.match(output,/data-a="o:UP"/);
  assert.match(render(null),/bekleniyor/);
});

test('possible split invalidates affected periods only',()=>{
  const d=fixture(); d.R[0].cb.at(-4).c=90;
  const w=runAgent(null,d).AG.watch;
  assert.equal(w.rising[0].week,null);
  assert.equal(w.trend.length,0);
  assert.equal(w.years,4);
});
test('incomplete history never turns a loss into a positive relative winner',()=>{
  const d=fixture();d.R[0].cb.at(-1).c=350.9;
  for(const item of d.R)item.cb=item.cb.slice(-3);
  const w=runAgent(null,d).AG.watch;
  assert.ok(w.market<0);
  assert.deepEqual(w.rising,[]);
  assert.equal(w.years,0);
});
