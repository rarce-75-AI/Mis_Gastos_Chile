const {JSDOM,VirtualConsole}=require('jsdom');
const fs=require('fs'),assert=require('assert');
const html=fs.readFileSync('www/index.html','utf8');
const errs=[];const vc=new VirtualConsole();
vc.on('jsdomError', e=>errs.push(e.message));
const dom=new JSDOM(html,{url:'https://localhost',runScripts:'dangerously',virtualConsole:vc,pretendToBeVisual:true});
const w=dom.window,d=w.document;
function check(t,fn){try{fn();console.log('OK '+t)}catch(e){console.error('FALLO '+t+': '+e.stack);process.exitCode=1}}
check('Inicio carga sin errores',()=>{assert.equal(errs.length,0,errs.join('\n'));assert(d.querySelector('#nav button'));});
check('Navegación a Cuentas',()=>{d.querySelector('[data-tab="cuentas"]').click();assert(d.querySelector('#app').textContent.includes('Cuentas por pagar'));});
check('Abrir formulario de cuenta',()=>{d.querySelector('button[onclick*="openEntryForm"]').click();assert(d.querySelector('#overlay.on'));assert(d.querySelector('#amt'));assert(d.querySelector('#receiptPick'));});
check('Guardar cuenta atrasada',()=>{d.querySelector('#amt').value='48000';d.querySelector('#due').value='2026-10-15';w.save();assert(!d.querySelector('#overlay.on'));assert(d.querySelector('#app').textContent.includes('48.000'));assert(w.eval('db.items.some(x=>x.type==="bill"&&x.amount===48000)'));d.querySelector('[data-tab="inicio"]').click();assert(d.querySelector('.balance .financeBalanceEye'));d.querySelector('.financeBalanceEye').click();d.querySelector('[data-tab="cuentas"]').click();assert(!d.querySelector('#app').textContent.includes('48.000'));assert(d.querySelector('#app').textContent.includes('••••••'));d.querySelector('[data-tab="inicio"]').click();d.querySelector('.financeBalanceEye').click();d.querySelector('[data-tab="cuentas"]').click();assert(d.querySelector('#app').textContent.includes('48.000'));});
check('Navegar a inicio',()=>{d.querySelector('[data-tab="inicio"]').click();assert(d.querySelector('#app').textContent.includes('Saldo del mes'));});

check('Cerrar formulario con X',()=>{w.openEntryForm('bill');assert(d.querySelector('#overlay.on'));d.querySelector('#sheet .row button').click();assert(!d.querySelector('#overlay.on'));});
check('Cerrar formulario con Atrás',()=>{w.openEntryForm('bill');assert(d.querySelector('#overlay.on'));w.backInApp();assert(!d.querySelector('#overlay.on'));});
check('Cerrar formulario con Escape',()=>{w.openEntryForm('bill');d.dispatchEvent(new w.KeyboardEvent('keydown',{key:'Escape',bubbles:true,cancelable:true}));assert(!d.querySelector('#overlay.on'));});
check('Ajustes sencillos sin presupuesto',()=>{d.querySelector('[data-tab="ajustes"]').click();assert(d.querySelector('#app').textContent.includes('Copias de seguridad'));assert(!d.querySelector('#app').textContent.includes('Guardar presupuesto'));});
check('Volver a Inicio desde Ajustes',()=>{assert(w.backInApp());assert(d.querySelector('#app').textContent.includes('Saldo del mes'));});
check('Opciones de recibos y formulario',()=>{w.openEntryForm('expense');assert(d.querySelector('#receiptPick').accept.includes('pdf'));assert(d.querySelector('#cat').options.length>5);w.dismissSheet();});
check('Filtro de categorías para ingresos',()=>{w.openEntryForm('income');assert.equal(d.querySelector('#cat').value,'Sueldo');assert(!d.querySelector('#billfields').offsetParent||d.querySelector('#billfields').style.display==='none');w.dismissSheet();});
check('Exportar desde Ajustes',()=>{d.querySelector('[data-tab="ajustes"]').click();assert(d.querySelector('#app').textContent.includes('Exportar para Excel'));assert(d.querySelector('#app').textContent.includes('Copias de seguridad'));});
check('Se conserva el icono en el proyecto',()=>{assert(fs.existsSync('assets/icon.svg'));assert(fs.existsSync('scripts/generate_icons.py'));});

check('Dictado separa monto y detalle',()=>{assert.equal(w.captureAmount('gasté mil quinientos pesos en ferretería',true),1500);assert.equal(w.captureVoiceParts('gasté 1500 en ferretería').note,'ferretería');assert.equal(w.captureAmount('TOTAL $\n35.170'),35170);assert.equal(w.captureAmount('SON: TREINTA Y CINCO MIL CIENTO SETENTA\nFORMA DE PAGO'),35170)});
check('OCR no confunde encabezado TOTAL con precio unitario',()=>{
 assert.equal(w.captureAmount('DESCRIPCION TOTAL\n6990\nMONTO NETO 29555\nIVA 5615\nTOTAL $ 35.170'),35170);
 assert.equal(w.captureAmount('TOTAL\n6990'),0);
 assert.equal(w.captureDate('Fecha: 28 de Noviembre de 2026'),'2026-11-28');
});
check('Recordatorios 5, 3, 1 y día del vencimiento',()=>{
  const due=new Date();due.setDate(due.getDate()+12);
  const date=[due.getFullYear(),String(due.getMonth()+1).padStart(2,'0'),String(due.getDate()).padStart(2,'0')].join('-');
  w.openEntryForm('bill');
  d.querySelector('#amt').value='35000';
  d.querySelector('#due').value=date;
  w.save();
  w.eval('remindersEnabled=true');
  const reminders=w.reminderPlan().filter(x=>x.body.includes('35.000'));
  assert.equal(reminders.length,4);
  assert.deepEqual(reminders.map(x=>x.extra.days).sort((a,b)=>a-b),[0,1,3,5]);
  w.eval('remindersEnabled=false');
});
check('Panel de notificaciones en ajustes',()=>{
  d.querySelector('[data-tab="ajustes"]').click();
  assert(d.querySelector('#app').textContent.includes('5, 3 y 1 día antes'));
  assert(d.querySelector('#app').textContent.includes('día del vencimiento'));
  assert(d.querySelector('#app').textContent.includes('Activar recordatorios'));
});

check('Acciones principales separadas',()=>{
  d.querySelector('[data-tab="inicio"]').click();
  const buttons=d.querySelectorAll('.financeQuick button');
  assert.equal(buttons.length,3);
  assert(buttons[0].textContent.includes('Gasto'));
  assert(buttons[1].textContent.includes('Ingreso'));
  assert(buttons[2].textContent.includes('Cuenta'));
});
check('Ingreso no ofrece cuentas de servicios',()=>{
  w.openEntryForm('income');
  const categories=Array.from(d.querySelector('#cat').options).map(x=>x.value);
  assert(categories.includes('Sueldo'));assert(!categories.includes('Luz'));
  w.dismissSheet();
});
check('Cuenta pendiente se indica sin gasto negativo',()=>{
  d.querySelector('[data-tab="cuentas"]').click();
  const txt=d.querySelector('#app').textContent;
  assert(txt.includes('Por pagar'));assert(txt.includes('48.000'));assert.equal(w.eval('totals().expenses'),0);
});
check('No perder comprobante al editar',()=>{
  const x=w.eval('db.items.find(x=>x.type==="bill")');
  x.receipt={name:'original.pdf',mime:'application/pdf',size:200};
  w.financeForm('bill',x.id);
  d.querySelector('#note').value='Edición sin cambiar comprobante';
  w.save();
  assert.equal(w.eval('db.items.find(x=>x.id==='+JSON.stringify(x.id)+').receipt.name'),'original.pdf');
});
check('Abono individual puede editarse y elimina saldo',()=>{
  w.confirm=()=>true;
  w.openEntryForm('bill');
  d.querySelector('#amt').value='30000';
  d.querySelector('#cat').value='Agua';
  d.querySelector('#note').value='Prueba abono';
  d.querySelector('#due').value='2027-04-30';
  w.save();
  const id=w.eval('db.items.find(x=>x.note==="Prueba abono").id');
  w.financePaymentForm(id);
  d.querySelector('#payAmt').value='10000';
  w.financeSavePayment(id,'');
  let account=w.eval('db.items.find(x=>x.id==='+JSON.stringify(id)+')');
  assert.equal(account.payments.length,1);assert.equal((account.amount-account.payments.reduce((a,p)=>a+p.amount,0)),20000);
  const payId=account.payments[0].id;
  w.financePaymentForm(id,payId);
  d.querySelector('#payAmt').value='12000';
  w.financeSavePayment(id,payId);
  account=w.eval('db.items.find(x=>x.id==='+JSON.stringify(id)+')');
  assert.equal((account.amount-account.payments.reduce((a,p)=>a+p.amount,0)),18000);
  w.financeDeletePayment(id,payId);
  account=w.eval('db.items.find(x=>x.id==='+JSON.stringify(id)+')');
  assert.equal((account.amount-account.payments.reduce((a,p)=>a+p.amount,0)),30000);
});
check('Cuenta recurrente crea siguiente pendiente y evita duplicados',()=>{
  w.openEntryForm('bill');
  d.querySelector('#amt').value='25000';
  d.querySelector('#cat').value='Internet';
  d.querySelector('#note').value='Prueba recurrencia';
  d.querySelector('#due').value='2027-01-31';
  d.querySelector('#recurring').checked=true;
  d.querySelector('#fully').checked=true;
  w.save();
  const entries=w.eval('db.items.filter(x=>x.note==="Prueba recurrencia")');
  assert.equal(entries.length,2);
  assert(entries.some(x=>x.due==='2027-02-28'&&(x.amount-x.payments.reduce((a,p)=>a+p.amount,0))===25000));
  assert(entries.some(x=>x.due==='2027-01-31'&&(x.amount-x.payments.reduce((a,p)=>a+p.amount,0))===0));
});
check('Formulario advierte cambios sin guardar',()=>{
  w.openEntryForm('expense');
  d.querySelector('#amt').value='5000';
  w.confirm=()=>false;
  w.dismissSheet();
  assert(d.querySelector('#overlay.on'));
  w.confirm=()=>true;
  w.dismissSheet();
  assert(!d.querySelector('#overlay.on'));
});
check('Buscador y filtro de movimientos',()=>{
  d.querySelector('[data-tab="movimientos"]').click();
  assert(d.querySelector('#financeSearch'));
  assert(d.querySelector('input[type="month"]'));
  assert(d.querySelector('#app').textContent.includes('Movimientos'));
});
check('Respaldo incluye abonos y sus comprobantes',()=>{
  const x=w.eval('db.items.find(x=>x.note==="Prueba abono")');
  x.payments.push({id:'abc123',date:'2027-03-01',amount:1000,method:'Débito',receipt:{name:'pago.jpg',mime:'image/jpeg'}});
  assert(w.financeBackupFileKeys().includes('payment:abc123'));
});


w.eval(fs.readFileSync('www/bank-import.js','utf8'));
check('Cartola bancaria aparece en ajustes',()=>{
  d.querySelector('[data-tab="ajustes"]').click();
  assert(d.querySelector('#bankFile'));
  assert(d.querySelector('#app').textContent.includes('Cuenta bancaria principal'));
});
check('CSV Chile interpretado con separador y montos CLP',()=>{
  const csv='Fecha;Descripcion;Cargo;Abono;Saldo\n24-11-2026;COPEC;60.079;;618.254\n23-11-2026;Transf. de Roberto Arce;;500.000;1.118.254';
  const matrix=w.bankCsvRows(csv);
  assert.equal(matrix.length,3);
  const parsed=w.bankReadRows(matrix,'prueba.csv');
  assert.equal(parsed.length,2);
  assert.equal(parsed[0].amount,60079);
  assert.equal(parsed[0].category,'Bencina');
  assert.equal(parsed[1].amount,500000);
  assert.equal(parsed[1].kind,'transfer');
  assert.equal(parsed[1].selected,false);
});
check('Importación bloqueada sin PRO',()=>{const before=w.eval('db.items.length');w.bankImportConfirmed();assert.equal(w.eval('db.items.length'),before);});
w.financeRequirePro=()=>true;
check('Importa cargos sin contabilizar traspasos y conserva registros',()=>{
  const before=w.eval('db.items.length');
  w.bankImportConfirmed();
  const after=w.eval('db.items.length');
  assert.equal(after-before,1);
  assert.equal(w.eval('db.items.find(x=>x.note==="COPEC").amount'),60079);
  assert.equal(w.eval('db.bankBalance.amount'),618254);
});
check('No importa el mismo movimiento por segunda vez',()=>{
  const rows=w.bankCsvRows('Fecha;Descripcion;Cargo;Abono;Saldo\n24-11-2026;COPEC;60.079;;618.254');
  const arr=w.bankReadRows(rows,'duplicado.csv');
  assert(arr[0].duplicate);
  assert(!arr[0].selected);
});
check('Importador reconoce fechas Excel y montos bancarios',()=>{
  assert.equal(w.bankDate('24-11-2026'),'2026-11-24');
  assert.equal(w.bankMoney('$ 1.014.270'),1014270);
  assert.equal(w.bankMoney('1,234.50'),1235);
});

w.eval(fs.readFileSync('www/subscriptions.js','utf8'));
check('Catálogo incluye suscripciones solicitadas y Google One',()=>{
  const names=w.eval('Object.keys(subCatalog)');
  ['Netflix','Spotify','Max (HBO Max)','Disney+','ChatGPT','Amazon Prime','Google One'].forEach(name=>assert(names.includes(name),name));
  assert(w.eval('subCatalog["Google One"].includes("2 TB")'));
});
check('Suscripción registra plan, importe y día de cobro',()=>{
  w.subForm();
  d.querySelector('#subService').value='Google One';w.subUpdatePlans();
  d.querySelector('#subPlan').value='2 TB';
  d.querySelector('#subAmount').value='12000';
  d.querySelector('#subDay').value='31';
  d.querySelector('#subFirstMonth').value='2026-11';
  w.subSave();
  const entries=w.eval('db.items.filter(x=>x.subscriptionService==="Google One")');
  assert(entries.length>0);
  assert(entries.every(x=>x.subscriptionPlan==='2 TB'&&x.subscriptionDay===31));
  assert(entries.some(x=>x.due==='2026-11-30'));
});
check('El día 31 se mantiene después de febrero',()=>{
  assert.equal(w.financeRecurringDue({due:'2027-02-28',subscriptionDay:31}),'2027-03-31');
  assert.equal(w.financeRecurringDue({due:'2027-01-31',subscriptionDay:31}),'2027-02-28');
});
check('Suscripción se pausa conservando cobros anteriores',()=>{
  const key=w.eval('db.items.find(x=>x.subscriptionService==="Google One").subscriptionId');
  const before=w.eval('db.items.filter(x=>x.subscriptionId==='+JSON.stringify(key)+').length');
  w.confirm=()=>true;w.subToggle(key);
  assert(w.eval('db.items.filter(x=>x.subscriptionId==='+JSON.stringify(key)+').every(x=>!x.recurring)'));
  assert.equal(w.eval('db.items.filter(x=>x.subscriptionId==='+JSON.stringify(key)+').length'),before);
  w.subToggle(key);
  assert(w.eval('db.items.some(x=>x.subscriptionId==='+JSON.stringify(key)+'&&x.recurring)'));
});
check('Cartola coincide con suscripción y se excluye para evitar doble gasto',()=>{
  w.subForm();
  d.querySelector('#subService').value='Netflix';w.subUpdatePlans();
  d.querySelector('#subAmount').value='11990';
  d.querySelector('#subDay').value='24';
  d.querySelector('#subFirstMonth').value='2026-11';
  w.subSave();
  const rows=w.bankCsvRows('Fecha;Descripcion;Cargo;Abono;Saldo\n24-11-2026;Netflix.com;11.990;;200.000');
  const matched=w.bankReadRows(rows,'netflix.csv');
  assert.equal(matched.length,1);
  assert.equal(matched[0].selected,false);
  assert(matched[0].reason.includes('Netflix'));
});

if(errs.length){console.error(errs.join('\n'));process.exitCode=1}

check('Privacidad y gráfico accesibles',()=>{d.querySelector('[data-tab="inicio"]').click();assert(d.querySelector('.balance .financeBalanceEye'));assert(!d.querySelector('header .financePrivacyToggle'));if(w.eval('financeAmountsVisible'))d.querySelector('.financeBalanceEye').click();d.querySelector('[data-tab="estadisticas"]').click();assert(d.querySelector('.expenseDonut'));assert(d.querySelector('.expenseDonut').textContent.includes('••••••'));d.querySelector('[data-tab="inicio"]').click();d.querySelector('.financeBalanceEye').click();d.querySelector('[data-tab="estadisticas"]').click();assert(!d.querySelector('.expenseDonut').textContent.includes('••••••'));});

check('Totales no acumulan meses futuros',()=>{const original=w.eval('db.items.slice()');const originalMonth=w.eval('month');try{w.eval("month=new Date(2026,11,1);db.items=[{type:'bill',amount:1000,due:'2026-12-10',payments:[]},{type:'bill',amount:9000,due:'2027-01-10',payments:[]}]");assert.equal(w.eval('totals().pending'),1000);w.eval('month=new Date(2027,0,1)');assert.equal(w.eval('totals().pending'),9000);}finally{w.eval('db').items=original;w.eval('month=new Date('+originalMonth.getTime()+')');}});
check('Icono suscripción y servicio',()=>{assert(w.financeServiceIcon('Spotify','Otros').includes('brands/spotify.png'));assert(w.financeServiceIcon('','Luz').includes('M13 2'));});

check('Ámbitos separan saldo, gastos y cuentas',()=>{const before=w.eval('db.items.slice()'),oldMonth=w.eval('month.getTime()');try{w.eval("month=new Date(2026,11,1);db.items=[{type:'income',amount:10000,date:'2026-12-01',scope:'business'},{type:'expense',amount:3000,date:'2026-12-02',scope:'business'},{type:'expense',amount:2000,date:'2026-12-02'},{type:'bill',amount:5000,due:'2026-12-20',scope:'business',payments:[{amount:1000,date:'2026-12-03'}]}];financeScope='business'");assert.equal(w.eval('totals().income'),10000);assert.equal(w.eval('totals().expenses'),4000);assert.equal(w.eval('totals().pending'),4000);w.eval("financeScope='personal'");assert.equal(w.eval('totals().expenses'),2000);w.eval("financeScope='all'");assert.equal(w.eval('totals().expenses'),6000);}finally{w.eval('db').items=before;w.eval('month=new Date('+oldMonth+');financeScope="all"');}});
check('Categorías nuevas y selector de ámbito',()=>{w.financeForm('expense');assert(d.querySelector('#financeScopeField'));assert([...d.querySelector('#cat').options].some(o=>o.value==='Mascotas'));d.querySelector('#financeScopeField').value='business';w.financeSelectType('expense');assert([...d.querySelector('#cat').options].some(o=>o.value==='Materiales'));w.financeCloseWithoutPrompt();});

check('Guardar y reclasificar movimientos reales en ambos sentidos',()=>{const oldItems=w.eval('db.items.slice()'),oldScope=w.eval('financeScope');try{w.eval("financeScope='all';db.items=[{id:'scope-regression',type:'income',amount:17500,date:'2026-11-29',due:'',category:'Honorarios',note:'Prueba reclasificación',payments:[],bankFingerprint:'keep-fingerprint'}]");w.financeForm('income','scope-regression');d.querySelector('#financeScopeField').value='business';d.querySelector('#financeScopeField').dispatchEvent(new w.Event('change'));w.save();assert(!d.querySelector('#overlay.on'));assert.equal(w.eval('db.items[0].scope'),'business');assert.equal(w.eval('db.items[0].amount'),17500);assert.equal(w.eval('db.items[0].category'),'Honorarios');assert.equal(w.eval('db.items[0].bankFingerprint'),'keep-fingerprint');assert.equal(JSON.parse(w.localStorage.getItem('mis_gastos_chile_capacitor_v2')).items[0].scope,'business');w.financeSetScope('business');w.financeGo('movimientos');assert(d.querySelector('#app').textContent.includes('Prueba reclasificación'));w.financeSetScope('personal');assert(!d.querySelector('#app').textContent.includes('Prueba reclasificación'));w.financeForm('income','scope-regression');assert.equal(d.querySelector('#financeScopeField').value,'business');d.querySelector('#financeScopeField').value='personal';w.save();assert.equal(w.eval('db.items[0].scope'),'personal');assert.equal(w.eval('db.items.length'),1);}finally{w.eval('db').items=oldItems;w.eval('financeScope='+JSON.stringify(oldScope)+';persist();render()');}});
check('Nuevo gasto de negocio queda guardado como tal',()=>{const oldItems=w.eval('db.items.slice()');try{w.financeForm('expense');d.querySelector('#financeScopeField').value='business';w.financeSelectType('expense');d.querySelector('#cat').value='Materiales';d.querySelector('#amt').value='12345';d.querySelector('#note').value='Prueba negocio nueva';w.save();assert.equal(w.eval('db.items.find(x=>x.note==="Prueba negocio nueva").scope'),'business');}finally{w.eval('db').items=oldItems;w.eval('persist();render()');}});

check('Negocios independientes y presupuesto sin modificar saldo',()=>{const old=JSON.stringify(w.eval('db'));try{w.eval("db.businesses=[{id:'biz-a',name:'Software'},{id:'biz-b',name:'Plantas'}];db.items=[{id:'a',type:'expense',scope:'biz-a',category:'Materiales',amount:500,date:'2026-12-01'},{id:'b',type:'expense',scope:'biz-b',category:'Materiales',amount:1000,date:'2026-12-01'},{id:'c',type:'expense',category:'Materiales',amount:2000,date:'2026-12-01'}];month=new Date(2026,11,1);financeScope='biz-a'");assert.equal(w.eval('totals().expenses'),500);w.financeBudgetForm();d.querySelector('#budgetCategory').value='Materiales';d.querySelector('#budgetAmount').value='3000';w.financeSaveBudget('');assert.equal(w.eval('totals().expenses'),500);assert.equal(w.eval('financeBudgetRows()[0].amount'),3000);assert.equal(w.financeBudgetSpent('biz-a','Materiales','2026-12'),500);w.financeSetScope('biz-b');assert.equal(w.eval('totals().expenses'),1000);assert.equal(w.eval('financeBudgetRows().length'),0);w.financeForm('expense','a');assert.equal(d.querySelector('#financeScopeField').value,'biz-a');w.financeCloseWithoutPrompt();}finally{w.eval('db='+old+';financeScope="all";persist();render()');}});

check('Saldo inicial separado, negativo, sin duplicados y por ámbito',()=>{const old=JSON.stringify(w.eval('db'));try{w.eval("db.items=[{type:'income',amount:185000,date:'2025-12-01'},{type:'expense',amount:20000,date:'2025-12-02',scope:'business'}];db.openingBalances=[];db.carryPreferences=[];month=new Date(2026,0,1);financeScope='personal'");assert.equal(w.carryPrior('personal','2026-01'),185000);assert(w.carrySave('personal','2026-01','carry',0,false));assert(w.carrySave('personal','2026-01','carry',0,false));assert.equal(w.eval('db.openingBalances.length'),1);assert.equal(w.eval('totals().income'),0);assert.equal(w.carryOpening('personal','2026-01'),185000);assert(w.carrySave('business','2026-01','carry',0,false));assert.equal(w.carryOpening('business','2026-01'),-20000);assert(w.carrySave('personal','2026-01','manual',-500,false));assert.equal(w.carryOpening('personal','2026-01'),-500);}finally{w.eval('db='+old+';persist();render()')}});

(async()=>{
 const saved=JSON.stringify(w.eval('db'));const previousCap=w.Capacitor,previousConfirm=w.confirm;
 const notice={id:'regression-notice',source:'Banco de prueba',amount:4987,type:'expense',time:Date.now(),merchant:'Farmacia ficticia',paymentMethod:'Débito'};
 const acknowledged=[];let failAck=false;
 const bridge={pending:async()=>({items:[notice]}),status:async()=>({enabled:true,allowed:true,connected:true}),takeLaunch:async()=>({id:''}),acknowledge:async({id})=>{if(failAck)throw Error('simulated');acknowledged.push(id)}};
 try{
  w.Capacitor={Plugins:{FinanceNotifications:bridge}};w.confirm=()=>true;
  w.eval('db.items=[];persist()');w.eval('notificationRows='+JSON.stringify([notice]));w.notificationReview(0);
  assert.equal(d.querySelector('#notifyCat').value,'Salud');
  await w.recordRecognizedPurchases(bridge,[notice],'');assert.equal(w.eval('db.items.length'),0);assert.equal(acknowledged.length,0);
  const proto=w.Storage.prototype,original=proto.setItem;proto.setItem=function(){throw Error('simulated storage failure')};
  try{await w.notificationAccept(0);assert.equal(w.eval('db.items.length'),0);assert.equal(acknowledged.length,0);assert.match(d.querySelector('#notifyError').textContent,/sigue pendiente/);}finally{proto.setItem=original;}
  d.querySelector('#notifyCat').value='Farmacia';failAck=true;await w.notificationAccept(0);
  let record=JSON.parse(w.localStorage.getItem('mis_gastos_chile_capacitor_v2')).items.find(x=>x.id==='notification-regression-notice');assert(record);assert.equal(record.category,'Farmacia');assert.equal(record.paymentMethod,'Débito');assert.equal(acknowledged.length,0);
  failAck=false;await w.recordRecognizedPurchases(bridge,[notice],'');assert.equal(w.eval('db.items.length'),1);assert(acknowledged.includes(notice.id));
  console.log('OK Notificación: revisión protegida, fallo de persistencia, guardado, conciliación y deduplicación por ID');
 }catch(e){console.error('FALLO guardado bancario: '+e.stack);process.exitCode=1;}
 finally{w.Capacitor=previousCap;w.confirm=previousConfirm;w.eval('db='+saved+';persist();render()');}
})();
