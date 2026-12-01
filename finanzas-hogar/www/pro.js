/* Native Play entitlement; never unlock from a local flag. */
let financePro=false,financePrice='',financeReview=false;
const financeBilling=()=>{const cap=window.Capacitor;return cap?.Plugins?.FinanceBilling||(typeof cap?.registerPlugin==='function'?cap.registerPlugin('FinanceBilling'):null);};
async function financeBillingReady(){for(let i=0;i<20;i++){const b=financeBilling();if(b)return b;await new Promise(r=>setTimeout(r,150));}throw Error('El servicio de compras de Google Play no está disponible en esta instalación. Actualiza desde Play Store.');}
let financeRefreshPending=null;
async function financeRefreshPro(){if(financeRefreshPending)return financeRefreshPending;financeRefreshPending=financeRefreshProInternal();try{return await financeRefreshPending;}finally{financeRefreshPending=null;}}
async function financeRefreshProInternal(){try{if(!window.Capacitor?.isNativePlatform?.())return false;const b=await financeBillingReady();const review=await b.reviewStatus();financeReview=review.tester===true;if(financeReview){financePro=true;render();return true;}const cached=await b.cachedStatus();financePro=cached.owned===true;render();const r=await b.status();financePro=r.owned===true;financePrice=r.price||'';render();return true;}catch(e){console.warn('Billing unavailable',e);return false;}}
function financeProInfo(){modal('<div class="row"><h2>Mis Finanzas PRO</h2><button class="closeX" onclick="dismissSheet()">×</button></div><p>Pago único · Sin publicidad</p><p>Ingresos y gastos ilimitados, importación bancaria, exportación CSV y cuentas ilimitadas.</p><p>'+ (financeReview?'PRO Tester temporal · sin cobros':financePro?'PRO activo':esc(financePrice||'Precio disponible en Google Play'))+'</p><button class="btn primary full" onclick="financeBuy()">Desbloquear PRO</button><button class="btn full" onclick="financeRestore()">Restaurar compra</button><details><summary>Acceso PRO Tester</summary><label for="reviewCode">Código individual de acceso temporal</label><input id="reviewCode" type="password" autocomplete="off"><button class="btn full" onclick="financeActivateReview()">Activar acceso Tester</button></details>');}
async function financeActivateReview(){try{const code=$('reviewCode').value.trim();const r=await (await financeBillingReady()).review({code});if(r.tester!==true)throw Error('Invalid code');financeReview=true;financePro=true;financeCloseWithoutPrompt();render();financeNotify('Acceso PRO Tester temporal activo.');}catch(e){financeNotify('Código de tester incorrecto o no disponible.',true);}}
async function financeBuy(){try{await (await financeBillingReady()).buy();const ok=await financeRefreshPro();financeNotify(ok&&financePro?'Compra PRO activa.':'Compra pendiente de confirmación. Puedes consultar nuevamente con Restaurar compra.',!financePro);}catch(e){financeNotify('Compra no disponible: '+(e.message||'intenta desde Google Play'),true);}}
async function financeRestore(){const ok=await financeRefreshPro();if(!ok){financeNotify('No se pudo consultar Google Play. Comprueba tu conexión e inténtalo nuevamente.',true);return;}financeNotify(financeReview?'Acceso PRO Tester temporal activo; no es una compra.':financePro?'Compra PRO restaurada':'No se encontró una compra activa. Comprueba tu cuenta de Google Play.',!financePro);}
function financeRequirePro(){if(financePro)return true;financeProInfo();return false;}
const financeMonthlyLimits={income:10,expense:50};
function financeMonthlyCount(type,date,exclude){return db.items.filter(x=>x.id!==exclude&&x.type===type&&String(x.date).slice(0,7)===String(date).slice(0,7)).length;}
function financeLimitMessage(type,date,old){if(financePro||!financeMonthlyLimits[type]||!date)return '';if(old?.type===type&&String(old.date).slice(0,7)===String(date).slice(0,7))return '';const limit=financeMonthlyLimits[type];return financeMonthlyCount(type,date,old?.id)>=limit?'Alcanzaste el límite gratuito de '+limit+' '+(type==='income'?'ingresos':'gastos')+' por mes. Desbloquea PRO para registrar sin límites.':'';}
function financeAccountCount(){return new Set(db.items.filter(x=>x.type==='bill'&&owed(x)>0).map(x=>x.subscriptionId||x.seriesId||x.id)).size;}
const proRender=render;render=function(){proRender();const h=document.querySelector('header');if(!h)return;let b=h.querySelector('[data-pro]');if(!b){b=document.createElement('button');b.dataset.pro='1';b.className='btn';b.style.cssText='float:right;margin-top:-28px;font-size:12px';b.onclick=financeProInfo;h.appendChild(b);}b.textContent=financeReview?'PRO Tester':financePro?'PRO activo':'Gratis · Ver PRO';};
const proCsv=csv;csv=function(){if(financeRequirePro())return proCsv();};
const proBank=bankHandleFile;bankHandleFile=function(e){if(financeRequirePro())return proBank(e);if(e?.target)e.target.value='';};
const proImport=bankImportConfirmed;bankImportConfirmed=function(){if(financeRequirePro())return proImport();};
const proSave=financeSave;financeSave=async function(){const old=db.items.find(x=>x.id===editing);const message=financeLimitMessage($('type')?.value,$('date')?.value,old);if(message){$('err').textContent=message;return;}if(!financePro&&$('type')?.value==='bill'&&old?.type!=='bill'&&financeAccountCount()>=5){$('err').textContent='Gratis permite hasta 5 cuentas pendientes. PRO permite cuentas ilimitadas.';return;}return proSave();};save=financeSave;
const proSub=subSave;subSave=function(){if(!financePro&&!$('subForm')?.dataset.edit&&financeAccountCount()>=5){$('subError').textContent='Alcanzaste el límite gratuito de 5 cuentas o suscripciones.';return;}return proSub();};
const limitSettings=settings;settings=function(){const date=today();return '<section class="card"><h2>Tu plan</h2><p>'+(financePro?'PRO · Sin límites':'Gratis · '+financeMonthlyCount('income',date)+' / 10 ingresos y '+financeMonthlyCount('expense',date)+' / 50 gastos este mes')+'</p><button class="btn full" onclick="financeProInfo()">'+(financePro?'Ver licencia':'Desbloquear PRO')+'</button></section>'+limitSettings();};
render();financeRefreshPro();setInterval(()=>{if(!document.hidden)financeRefreshPro();},60000);document.addEventListener('visibilitychange',()=>{if(!document.hidden)financeRefreshPro();});

/* Local-only rotating backups. Private app storage; manual export remains available. */
let localBackupBusy=false;
const localBackupFS=()=>{const c=window.Capacitor;return c?.isNativePlatform?.()?(c.Plugins?.Filesystem||c.registerPlugin?.('Filesystem')):null;};
async function financeLocalBackup(force=false){
 const fs=localBackupFS();if(!fs||localBackupBusy)return;
 const stamp=today();if(!force&&localStorage.getItem('financeLastBackup')===stamp)return;
 localBackupBusy=true;
 try{
  const snapshot=JSON.parse(JSON.stringify(db)),attachments={};
  for(const key of financeBackupFileKeys()){const blob=await receiptRead(key);if(!blob)throw Error('Comprobante no disponible');attachments[key]=await blobDataUrl(blob);}
  const slot=new Date().getDay();
  await fs.writeFile({path:'local-backups/day-'+slot+'.json',directory:'DATA',encoding:'utf8',recursive:true,data:JSON.stringify({schema:4,data:snapshot,attachments,createdAt:new Date().toISOString()})});
  localStorage.setItem('financeLastBackup',stamp);
  if(force)financeNotify('Respaldo local guardado.');
 }catch(e){console.warn('Local backup failed',e);if(force)financeNotify('No se pudo guardar el respaldo local.',true);}
 finally{localBackupBusy=false;}
}
async function financeRestoreLocal(){
 const fs=localBackupFS();if(!fs){financeNotify('Disponible en Android.',true);return;}
 const copies=[];
 for(let i=0;i<7;i++){try{const f=await fs.readFile({path:'local-backups/day-'+i+'.json',directory:'DATA',encoding:'utf8'});const v=JSON.parse(f.data);if(Array.isArray(v.data?.items))copies.push(v);}catch(e){}}
 copies.sort((a,b)=>String(b.createdAt).localeCompare(String(a.createdAt)));
 if(!copies.length){financeNotify('No hay respaldos locales disponibles.',true);return;}
 const v=copies[0];if(!confirm('Recuperar respaldo del '+new Date(v.createdAt).toLocaleString()+'? Se reemplazarán los registros actuales.'))return;
 try{for(const key of Object.keys(v.attachments||{}))await receiptStore(key,dataUrlBlob(v.attachments[key]));db=v.data;persist();queueReminderSync();render();financeNotify('Respaldo local recuperado.');}catch(e){financeNotify('No se pudo recuperar el respaldo.',true);}
}
const localBackupSettings=settings;settings=function(){return '<section class="card"><h2>Respaldo automático local</h2><p class="muted">Copia diaria al abrir la aplicación, hasta siete copias en el almacenamiento privado del teléfono. No se envían datos a internet. Si desinstalas la aplicación, estas copias pueden perderse: guarda también una copia manual fuera de la app.</p><button class="btn full" onclick="financeLocalBackup(true)">Crear respaldo local ahora</button><button class="btn full" onclick="financeRestoreLocal()">Recuperar último respaldo local</button></section>'+localBackupSettings();};
document.addEventListener('visibilitychange',()=>{if(!document.hidden)financeLocalBackup();});
financeLocalBackup();



/* Genuine OOXML workbook, stored ZIP, no external service. */
async function financeExportXlsx(){
 if(!financeRequirePro())return;
 try{
 const enc=new TextEncoder(),xml=v=>String(v??'').replace(/[\x00-\x08\x0b\x0c\x0e-\x1f]/g,'').replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;');
 const rows=[['Fecha','Tipo','Categoría','Monto','Detalle','Vencimiento','Estado','Saldo','Ámbito']];
 for(const x of db.items.filter(financeScoped)){rows.push([x.date,x.type,x.category,Number(x.amount)||0,x.note,x.due,state(x),x.type==='bill'?owed(x):'',financeScopeLabel(x)]);for(const p of x.payments||[])rows.push([p.date,'abono',x.category,Number(p.amount)||0,p.method,x.due,'','',financeScopeLabel(x)]);}
 const sheet=rows.map((row,i)=>'<row r="'+(i+1)+'">'+row.map((v,j)=>{const ref=String.fromCharCode(65+j)+(i+1);return typeof v==='number'&&Number.isFinite(v)?'<c r="'+ref+'"><v>'+v+'</v></c>':'<c r="'+ref+'" t="inlineStr"><is><t xml:space="preserve">'+xml(v)+'</t></is></c>';}).join('')+'</row>').join('');
 const files={
 '[Content_Types].xml':'<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>',
 '_rels/.rels':'<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>',
 'xl/workbook.xml':'<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Movimientos" sheetId="1" r:id="rId1"/></sheets></workbook>',
 'xl/_rels/workbook.xml.rels':'<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>',
 'xl/worksheets/sheet1.xml':'<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><cols><col min="1" max="9" width="20" customWidth="1"/></cols><sheetData>'+sheet+'</sheetData><autoFilter ref="A1:I'+rows.length+'"/></worksheet>'};
 const parts=[],central=[];let offset=0,centralSize=0;
 const header=n=>{const a=new Uint8Array(n),d=new DataView(a.buffer);return {a,u16:(o,v)=>d.setUint16(o,v,true),u32:(o,v)=>d.setUint32(o,v,true)};};
 for(const [name,value] of Object.entries(files)){const n=enc.encode(name),b=enc.encode(value);let crc=0xffffffff;for(const v of b){crc^=v;for(let k=0;k<8;k++)crc=(crc>>>1)^((crc&1)?0xedb88320:0);}crc=(crc^0xffffffff)>>>0;
 const h=header(30);h.u32(0,0x04034b50);h.u16(4,20);h.u16(12,33);h.u32(14,crc);h.u32(18,b.length);h.u32(22,b.length);h.u16(26,n.length);parts.push(h.a,n,b);
 const c=header(46);c.u32(0,0x02014b50);c.u16(4,20);c.u16(6,20);c.u16(14,33);c.u32(16,crc);c.u32(20,b.length);c.u32(24,b.length);c.u16(28,n.length);c.u32(42,offset);central.push(c.a,n);centralSize+=46+n.length;offset+=30+n.length+b.length;}
 const end=header(22);end.u32(0,0x06054b50);end.u16(8,central.length/2);end.u16(10,central.length/2);end.u32(12,centralSize);end.u32(16,offset);
 const mime='application/vnd.openxmlformats-officedocument.spreadsheetml.sheet';await shareMobile('Mis_Finanzas_'+financeScope+'_'+today()+'.xlsx',new Blob([...parts,...central,end.a],{type:mime}),mime);
 }catch(e){financeNotify('No se pudo exportar Excel.',true);}
}
const xlsxSettings=settings;settings=function(){return '<section class="card"><h2>Excel (.xlsx)</h2><button class="btn primary full" onclick="financeExportXlsx()">Exportar Excel PRO</button></section>'+xlsxSettings();};
