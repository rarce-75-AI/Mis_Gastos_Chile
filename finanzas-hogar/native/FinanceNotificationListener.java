package cl.rarce.finanzashogar;
import android.service.notification.*;
import android.app.Notification;
import android.content.SharedPreferences;
import java.util.*;
import java.util.regex.*;
import org.json.*;
public class FinanceNotificationListener extends NotificationListenerService {
 static void status(SharedPreferences p,String reason,String source){
  p.edit().putString("lastReason",reason).putString("lastSource",source).putLong("lastTime",System.currentTimeMillis()).apply();
 }
 @Override public void onListenerConnected(){super.onListenerConnected();getSharedPreferences("finance_notifications",0).edit().putBoolean("connected",true).apply();}
 @Override public void onListenerDisconnected(){getSharedPreferences("finance_notifications",0).edit().putBoolean("connected",false).apply();super.onListenerDisconnected();}
 @Override public void onDestroy(){getSharedPreferences("finance_notifications",0).edit().putBoolean("connected",false).apply();super.onDestroy();}
 @Override public void onNotificationPosted(StatusBarNotification n){
  SharedPreferences p=getSharedPreferences("finance_notifications",0);
  if(!p.getBoolean("enabled",false))return;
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
   default:return;
  }
  android.os.Bundle b=n.getNotification().extras;if(b==null)return;
  LinkedHashSet<String> texts=new LinkedHashSet<>();
  for(String key:new String[]{Notification.EXTRA_TITLE,Notification.EXTRA_BIG_TEXT,Notification.EXTRA_TEXT,Notification.EXTRA_SUMMARY_TEXT}){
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
  Matcher merchantMatch=Pattern.compile("(?:compra en|pago en|pagaste en|comercio:)\\s+([^\\n$]{2,60})",Pattern.CASE_INSENSITIVE).matcher(raw);
  String merchant=merchantMatch.find()?merchantMatch.group(1).trim().replaceAll("(?i)\\s+por\\s*$",""):"";
  if(merchant.matches(".*\\d{5,}.*"))merchant="";
  synchronized(FinanceNotificationListener.class){try{
   JSONArray q=new JSONArray(p.getString("queue","[]"));
   String id=UUID.nameUUIDFromBytes((pkg+"|"+n.getKey()+"|"+n.getPostTime()+"|"+amount).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
   for(int i=0;i<q.length();i++)if(id.equals(q.getJSONObject(i).optString("id")))return;
   if(q.length()>=500){status(p,"bandeja_llena",source);return;}
   q.put(new JSONObject().put("id",id).put("source",source).put("amount",amount).put("type",type).put("time",n.getPostTime()).put("transfer",transfer).put("card",card).put("merchant",merchant));
   if(p.edit().putString("queue",q.toString()).commit())status(p,"detectada",source);else status(p,"error_guardado",source);
  }catch(Exception ignored){status(p,"error_guardado",source);}}
 }
}
