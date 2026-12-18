package cl.rarce.finanzashogar;
import com.getcapacitor.*;
import com.getcapacitor.annotation.CapacitorPlugin;
import android.content.*;
import android.provider.Settings;
import org.json.*;
@CapacitorPlugin(name="FinanceNotifications")
public class FinanceNotifications extends Plugin {
 @PluginMethod public void configure(PluginCall call){
  boolean enabled=Boolean.TRUE.equals(call.getBoolean("enabled",false));getContext().getSharedPreferences("finance_notifications",0).edit().putBoolean("enabled",enabled).apply();if(enabled)FinanceNotificationListener.ensureConnection(getContext());call.resolve();
 }
 @PluginMethod public void status(PluginCall call){
  SharedPreferences p=getContext().getSharedPreferences("finance_notifications",0);
  boolean allowed=FinanceNotificationListener.hasAccess(getContext());
  if(allowed)FinanceNotificationListener.ensureConnection(getContext());
  JSObject out=new JSObject();out.put("enabled",p.getBoolean("enabled",true));out.put("allowed",allowed);out.put("alerts",getContext().getSystemService(android.app.NotificationManager.class).areNotificationsEnabled());out.put("connected",allowed&&FinanceNotificationListener.isConnected());out.put("connectedAt",allowed?FinanceNotificationListener.connectedAt():0L);out.put("lastCallbackAt",allowed?FinanceNotificationListener.lastCallbackAt():0L);out.put("lastFinancialCallbackAt",allowed?FinanceNotificationListener.lastFinancialCallbackAt():0L);out.put("lastFinancialSource",allowed?FinanceNotificationListener.lastFinancialSource():"");out.put("reason",p.getString("lastReason",""));out.put("source",p.getString("lastSource",""));out.put("time",p.getLong("lastTime",0));out.put("recognized",p.getLong("recognized",0));call.resolve(out);
 }
 @PluginMethod public void takeLaunch(PluginCall call){JSObject out=new JSObject();Intent intent=getActivity().getIntent();String id=intent.getStringExtra("finance_notice_id");out.put("id",id==null?"":id);intent.removeExtra("finance_notice_id");call.resolve(out);}
 @PluginMethod public void openSettings(PluginCall call){getActivity().startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));call.resolve();}
 @PluginMethod public void pending(PluginCall call){synchronized(FinanceNotificationListener.class){JSObject out=new JSObject();try{out.put("items",new JSONArray(getContext().getSharedPreferences("finance_notifications",0).getString("queue","[]")));}catch(Exception e){out.put("items",new JSONArray());}call.resolve(out);}}
 @PluginMethod public void acknowledge(PluginCall call){synchronized(FinanceNotificationListener.class){try{android.content.SharedPreferences p=getContext().getSharedPreferences("finance_notifications",0);JSONArray old=new JSONArray(p.getString("queue","[]")),next=new JSONArray();String id=call.getString("id","");for(int i=0;i<old.length();i++)if(!id.equals(old.getJSONObject(i).optString("id")))next.put(old.getJSONObject(i));if(!p.edit().putString("queue",next.toString()).commit()){call.reject("No se pudo guardar");return;}getContext().getSystemService(android.app.NotificationManager.class).cancel(id.hashCode());call.resolve();}catch(Exception e){call.reject("No se pudo actualizar la bandeja");}}}
}
