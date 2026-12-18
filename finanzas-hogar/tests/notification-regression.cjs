const assert=require('node:assert/strict');
const fs=require('node:fs'),path=require('node:path'),vm=require('node:vm');
const html=fs.readFileSync(path.join(__dirname,'../www/index.html'),'utf8');
const start=html.indexOf('function financeMerchantKey('),end=html.indexOf('async function notificationRefresh()',start);
assert(start>=0&&end>start);
const source=html.slice(start,end);
const base={id:'first',type:'expense',amount:4990,time:Date.UTC(2026,11,9,12),merchant:'Farmacia ficticia',source:'Banco Falabella',transfer:false,paymentMethod:'Débito'};
function sandbox(initial=[],failWrite=false,failAck=''){
 const acks=[],state={db:{items:JSON.parse(JSON.stringify(initial))},notificationSaving:false,notificationCount:10,review:false};
 let saved=JSON.parse(JSON.stringify(state.db));
 Object.assign(state,{activeNotificationReview:()=>state.review,captureNormalize:t=>String(t).normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase(),iso:d=>d.toISOString().slice(0,10),smartRule:()=>null,financeBusinesses:()=>[],notificationCategory:()=> 'Otros',KEY:'test',
  localStorage:{getItem:()=>JSON.stringify(saved)},persistNotificationChange:f=>{if(failWrite)throw Error('storage');f();saved=JSON.parse(JSON.stringify(state.db));},render:()=>{}});
 vm.createContext(state);vm.runInContext(source,state);
 return {state,acks,run:(items,reviewId='')=>state.recordRecognizedPurchases({acknowledge:async({id})=>{if(id===failAck)throw Error('ack');acks.push(id);}},items,reviewId)};
}
(async()=>{
 let s=sandbox(),r=await s.run([base,{...base,id:'second',time:base.time+3600000}]);
 assert.equal(s.state.db.items.length,2);assert.equal(r.saved,2);assert.equal(s.acks.length,2);console.log('PASS compras mismo comercio/monto separadas por una hora');
 r=await s.run([base]);assert.equal(s.state.db.items.length,2);assert.equal(r.saved,0);console.log('PASS repetición exacta del ID');
 s=sandbox();r=await s.run([base,{...base,id:'wallet',source:'Google Wallet',time:base.time+30000}]);assert.equal(s.state.db.items.length,1);assert.equal(r.possibleDuplicate,1);assert.equal(s.acks.length,1);console.log('PASS posible duplicado cercano queda pendiente');
 s=sandbox([{type:'expense',amount:4990,date:'2026-12-09',note:'Farmacia ficticia'}]);r=await s.run([base]);assert.equal(s.state.db.items.length,1);assert.equal(r.possibleDuplicate,1);assert.equal(s.acks.length,0);console.log('PASS posible duplicado manual/legado queda pendiente');
 s=sandbox();r=await s.run([{...base,merchant:''}]);assert.equal(r.withoutMerchant,1);assert.equal(s.acks.length,0);console.log('PASS aviso sin comercio queda visible');
 s=sandbox();r=await s.run([{...base,amount:0}]);assert.equal(r.invalid,1);assert.equal(s.acks.length,0);console.log('PASS monto inválido no se registra');
 s=sandbox([],true);r=await s.run([base]);assert.equal(r.errors,1);assert.equal(s.acks.length,0);assert.equal(s.state.db.items.length,0);console.log('PASS fallo persistente conserva aviso');
 s=sandbox([],false,'first');r=await s.run([base,{...base,id:'second',amount:7960}]);assert.equal(s.state.db.items.length,2);assert.equal(r.errors,1);assert.deepEqual(s.acks,['second']);console.log('PASS fallo de conciliación no bloquea la siguiente compra');
 s=sandbox();r=await s.run([{...base,transfer:true},{...base,id:'income',type:'income'}]);assert.equal(r.manualReview,2);assert.equal(s.acks.length,0);console.log('PASS transferencias e ingresos requieren revisión');
 s=sandbox();s.state.review=true;r=await s.run([base]);assert.equal(s.state.db.items.length,0);assert.equal(s.acks.length,0);console.log('PASS revisión abierta protegida');
})().catch(e=>{console.error(e);process.exitCode=1});
