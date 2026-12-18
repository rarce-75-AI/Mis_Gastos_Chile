package cl.rarce.finanzashogar;
import android.service.notification.*;
import android.app.Notification;
import android.content.SharedPreferences;
import android.content.Context;
import android.content.ComponentName;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Settings;
import java.util.*;
import java.util.regex.*;
import org.json.*;
public class FinanceNotificationListener extends NotificationListenerService {
 private static final long RECOVERY_MS = 24L * 60 * 60 * 1000;
 private static final long REBIND_INTERVAL_MS = 60_000L;
 // Service and bridge share a process; persisted connected state can be stale.
 private static volatile boolean connectedNow = false;
 // Session-only timestamps. Never store unrelated app/package names or notification text.
 private static volatile long connectedAt=0, lastCallbackAt=0, lastFinancialCallbackAt=0;
 private static volatile String lastFinancialSource="";
 private static long lastRebindAt = -REBIND_INTERVAL_MS;
 static boolean isConnected(){return connectedNow;}
 static long connectedAt(){return connectedAt;}
 static long lastCallbackAt(){return lastCallbackAt;}
 static long lastFinancialCallbackAt(){return lastFinancialCallbackAt;}
 static String lastFinancialSource(){return lastFinancialSource;}
 static boolean hasAccess(Context context){
  String listeners=Settings.Secure.getString(context.getContentResolver(),"enabled_notification_listeners");
  if(listeners==null)return false;
  ComponentName expected=new ComponentName(context,FinanceNotificationListener.class);
  for(String item:listeners.split(":"))if(expected.equals(ComponentName.unflattenFromString(item)))return true;
  return false;
 }
 static synchronized void ensureConnection(Context context){
  SharedPreferences p=context.getSharedPreferences("finance_notifications",0);
  if(Build.VERSION.SDK_INT<24||connectedNow||!p.getBoolean("enabled",true)||!hasAccess(context))return;
  long now=SystemClock.elapsedRealtime();
  if(now-lastRebindAt<REBIND_INTERVAL_MS)return;
  lastRebindAt=now;
  try{requestRebind(new ComponentName(context,FinanceNotificationListener.class));}
  catch(SecurityException e){/* Access may have been revoked between check and request. */}
 }

 static void status(SharedPreferences p,String reason,String source){
  p.edit().putString("lastReason",reason).putString("lastSource",source).putLong("lastTime",System.currentTimeMillis()).apply();
 }
 @Override public void onListenerConnected(){
  super.onListenerConnected();
  connectedAt=System.currentTimeMillis();
  lastCallbackAt=0;lastFinancialCallbackAt=0;lastFinancialSource="";
  connectedNow=true;
  getSharedPreferences("finance_notifications",0).edit().putBoolean("connected",true).apply();
  StatusBarNotification[] active;
  try{active=getActiveNotifications();}catch(SecurityException e){return;}
  if(active==null)return;
  Arrays.sort(active,Comparator.comparingLong(StatusBarNotification::getPostTime));
  long earliest=System.currentTimeMillis()-RECOVERY_MS;
  for(StatusBarNotification notice:active)if(notice.getPostTime()>=earliest)process(notice,false);
 }
 @Override public void onListenerDisconnected(){connectedNow=false;getSharedPreferences("finance_notifications",0).edit().putBoolean("connected",false).apply();super.onListenerDisconnected();ensureConnection(this);}
 @Override public void onDestroy(){connectedNow=false;getSharedPreferences("finance_notifications",0).edit().putBoolean("connected",false).apply();super.onDestroy();}
 @Override public void onNotificationPosted(StatusBarNotification n){
  lastCallbackAt=System.currentTimeMillis();
  process(n,true);
 }
 private void process(StatusBarNotification n,boolean alert){
  if((n.getNotification().flags&Notification.FLAG_GROUP_SUMMARY)!=0)return;
  SharedPreferences p=getSharedPreferences("finance_notifications",0);
  if(!p.getBoolean("enabled",true))return;
  String pkg=n.getPackageName(),source;
  switch(pkg){
   case "com.mercadopago.wallet": case "com.mercadopago.android": source="Mercado Pago";break;
   case "com.google.android.apps.walletnfcrel":source="Google Wallet";break;
   case "com.samsung.android.spay":source="Samsung Wallet";break;
   case "cl.bancoestado.bancoestado":source="BancoEstado";break;
   case "cl.bancochile.mi_banco":source="Banco de Chile";break;
   case "cl.santander.smartphone":source="Santander";break;
   case "cl.bci.app.personas":source="BCI";break;
   case "cl.bci.mach":source="MACH";break;
   case "cl.tenpo.tenpoapp":source="Tenpo";break;
   case "cl.bancofalabella": case "cl.bancofalabella.app": case "cl.bancofalabella.bancofalabella": case "com.bancofalabella.cl": source="Banco Falabella";break;
   default: if(pkg.toLowerCase(Locale.ROOT).contains("bancofalabella"))source="Banco Falabella";else return;
  }
  if(alert){lastFinancialSource=source;lastFinancialCallbackAt=System.currentTimeMillis();}
  android.os.Bundle b=n.getNotification().extras;if(b==null){status(p,"sin_texto",source);return;}
  LinkedHashSet<String> texts=new LinkedHashSet<>();
  for(String key:new String[]{Notification.EXTRA_TITLE,Notification.EXTRA_TITLE_BIG,Notification.EXTRA_BIG_TEXT,Notification.EXTRA_TEXT,Notification.EXTRA_SUMMARY_TEXT}){
   CharSequence value=b.getCharSequence(key);if(value!=null&&!value.toString().trim().isEmpty())texts.add(value.toString());
  }
  CharSequence[] lines=b.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
  if(lines!=null)for(CharSequence line:lines)if(line!=null)texts.add(line.toString());
  String raw=String.join("\n",texts);
  FinanceNoticeParser.Result parsed=FinanceNoticeParser.parse(raw,source);
  if(!"detectada".equals(parsed.reason)){status(p,parsed.reason,source);return;}
  String t=FinanceNoticeParser.normalize(raw);
  long amount=parsed.amount;String type=parsed.type;boolean transfer=parsed.transfer;
  Matcher cardMatch=Pattern.compile("(?:terminad[ao]s?\\s+en|\\*{2,}|x{2,})\\s*(\\d{4})(?!\\d)").matcher(t);
  String card=cardMatch.find()?cardMatch.group(1):"";
  Matcher merchantMatch=Pattern.compile("(?:compraste|pagaste|compra(?: realizada)?|pago(?: aprobado)?)(?:\\s+por)?\\s+(?:(?:CLP\\s*\\$?|\\$)\\s*[\\d.,]+\\s+)?en\\s+([^\\n$]{2,80})|comercio\\s*:\\s*([^\\n$]{2,80})",Pattern.CASE_INSENSITIVE).matcher(raw);
  String merchant=merchantMatch.find()?(merchantMatch.group(1)!=null?merchantMatch.group(1):merchantMatch.group(2)).trim().replaceFirst("(?i)\\s+(?:por\\s*$|(?:por\\s+)?CLP\\s*\\d.*|con\\s+(?:(?:tu|la)\\s+)?(?:tarjeta|débito|crédito|debito|credito).*|el\\s+\\d{1,2}[/.-]\\d.*)","").trim():"";
  if(merchant.isEmpty() && source.endsWith("Wallet")){CharSequence titleValue=b.getCharSequence(Notification.EXTRA_TITLE);String title=titleValue==null?"":titleValue.toString().trim();if(!title.isEmpty()&&!title.matches("(?i).*(CLP|\\$|compra|pago|wallet).*"))merchant=title.substring(0,Math.min(60,title.length()));}
  if(merchant.matches(".*\\d{5,}.*"))merchant="";
  String paymentMethod=t.matches("(?s).*\\bdebito\\b.*")?"Débito":
      t.matches("(?s).*\\bcredito\\b.*")?"Crédito":card.isEmpty()?"":"Tarjeta";
  synchronized(FinanceNotificationListener.class){try{
   JSONArray q=new JSONArray(p.getString("queue","[]"));
   String id=UUID.nameUUIDFromBytes((pkg+"|"+n.getKey()+"|"+n.getPostTime()+"|"+amount).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
   JSONArray history=new JSONArray(p.getString("recentNotices","[]"));
   JSONArray recent=new JSONArray();
   long earliest=System.currentTimeMillis()-RECOVERY_MS;
   for(int i=0;i<q.length();i++)if(id.equals(q.getJSONObject(i).optString("id")))return;
   JSONObject match=null;
   int matches=0;
   for(int i=0;i<history.length();i++){
    JSONObject old=history.getJSONObject(i);
    if(old.optLong("time")<earliest)continue;
    if(id.equals(old.optString("id")))return;
    recent.put(old);
    if(!old.optBoolean("paired")&&FinanceNoticeParser.samePurchase(
        source,old.optString("source"),amount,old.optLong("amount"),type,old.optString("type"),
        transfer,old.optBoolean("transfer"),n.getPostTime()-old.optLong("time"),
        card,old.optString("card"),merchant,old.optString("merchant"))){
     matches++;
     match=old;
    }
   }
   JSONObject item=new JSONObject().put("id",id).put("source",source).put("amount",amount)
       .put("type",type).put("time",n.getPostTime()).put("transfer",transfer)
       .put("card",card).put("merchant",merchant).put("paymentMethod",paymentMethod);
   if(matches==1){
    match.put("paired",true);
    recent.put(new JSONObject(item.toString()).put("paired",true));
    if(p.edit().putString("recentNotices",recent.toString()).commit())status(p,"duplicada",source);
    else status(p,"error_guardado",source);
    return;
   }
   if(q.length()>=500){status(p,"bandeja_llena",source);return;}
   q.put(item);
   recent.put(item);
   if(p.edit().putString("queue",q.toString()).putString("recentNotices",recent.toString()).putLong("recognized",p.getLong("recognized",0)+1).commit()){
    status(p,"detectada",source);
    if(alert)FinanceAlerts.show(this,id,amount,type,merchant,source);
   }else status(p,"error_guardado",source);
  }catch(Exception ignored){status(p,"error_guardado",source);}}
 }
}
