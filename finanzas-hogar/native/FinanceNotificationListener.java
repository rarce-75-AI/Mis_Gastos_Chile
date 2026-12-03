package cl.rarce.finanzashogar;
import android.service.notification.*;
import android.app.Notification;
import android.content.SharedPreferences;
import java.util.*;
import java.util.regex.*;
import org.json.*;
public class FinanceNotificationListener extends NotificationListenerService {
 @Override public void onNotificationPosted(StatusBarNotification n){
  SharedPreferences p=getSharedPreferences("finance_notifications",0);
  if(!p.getBoolean("enabled",false))return;
  String pkg=n.getPackageName(),source;
  switch(pkg){
   case "com.mercadopago.wallet": source="Mercado Pago";break;
   case "com.google.android.apps.walletnfcrel":source="Google Wallet";break;
   default:return;
  }
  android.os.Bundle b=n.getNotification().extras;if(b==null)return;
  String raw=String.valueOf(b.getCharSequence(Notification.EXTRA_TITLE,""))+" "+String.valueOf(b.getCharSequence(Notification.EXTRA_TEXT,""));
  String t=java.text.Normalizer.normalize(raw,java.text.Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);
  if(t.matches("(?s).*(codigo|clave|otp|verificacion|rechazad|pendiente|intento|promocion|descuento|saldo disponible|usd|eur|us\\$).*"))return;
  if(!t.matches("(?s).*(debitamos|compra|pagaste|pago realizado|recibiste|abonamos|deposito|transferencia).*"))return;
  Matcher m=Pattern.compile("(?:clp\\s*\\$?|\\$)\\s*(\\d{1,3}(?:\\.\\d{3})+|\\d+)(?:,00)?(?![\\d.,])").matcher(t);
  if(!m.find())return;
  long amount;try{amount=Long.parseLong(m.group(1).replace(".",""));}catch(Exception e){return;}
  if(amount<=0||m.find())return;
  String type=t.matches("(?s).*(recibiste|abonamos|deposito).*")?"income":"expense";
  synchronized(FinanceNotificationListener.class){try{
   JSONArray q=new JSONArray(p.getString("queue","[]"));
   String id=UUID.nameUUIDFromBytes((pkg+"|"+n.getKey()+"|"+n.getPostTime()+"|"+amount).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
   for(int i=0;i<q.length();i++)if(id.equals(q.getJSONObject(i).optString("id")))return;
   if(q.length()>=500)return;
   q.put(new JSONObject().put("id",id).put("source",source).put("amount",amount).put("type",type).put("time",n.getPostTime()));
   p.edit().putString("queue",q.toString()).commit();
  }catch(Exception ignored){}}
 }
}
