package cl.rarce.finanzashogar;
import com.getcapacitor.*;
import com.getcapacitor.annotation.CapacitorPlugin;
import android.content.*;
import android.provider.Settings;
import org.json.*;
@CapacitorPlugin(name="FinanceNotifications")
public class FinanceNotifications extends Plugin {
 @PluginMethod public void configure(PluginCall call){
  getContext().getSharedPreferences("finance_notifications",0).edit().putBoolean("enabled",Boolean.TRUE.equals(call.getBoolean("enabled",false))).apply();call.resolve();
 }
 @PluginMethod public void status(PluginCall call){
  SharedPreferences p=getContext().getSharedPreferences("finance_notifications",0);
  String listeners=Settings.Secure.getString(getContext().getContentResolver(),"enabled_notification_listeners");
  boolean allowed=false;
  if(listeners!=null)for(String item:listeners.split(":")){ComponentName c=ComponentName.unflattenFromString(item);if(c!=null&&c.getPackageName().equals(getContext().getPackageName())&&c.getClassName().equals(FinanceNotificationListener.class.getName()))allowed=true;}
  JSObject out=new JSObject();out.put("enabled",p.getBoolean("enabled",false));out.put("allowed",allowed);out.put("connected",allowed&&p.getBoolean("connected",false));out.put("reason",p.getString("lastReason",""));out.put("source",p.getString("lastSource",""));out.put("time",p.getLong("lastTime",0));call.resolve(out);
 }
 @PluginMethod public void openSettings(PluginCall call){getActivity().startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));call.resolve();}
 @PluginMethod public void pending(PluginCall call){synchronized(FinanceNotificationListener.class){JSObject out=new JSObject();try{out.put("items",new JSONArray(getContext().getSharedPreferences("finance_notifications",0).getString("queue","[]")));}catch(Exception e){out.put("items",new JSONArray());}call.resolve(out);}}
 @PluginMethod public void acknowledge(PluginCall call){synchronized(FinanceNotificationListener.class){try{android.content.SharedPreferences p=getContext().getSharedPreferences("finance_notifications",0);JSONArray old=new JSONArray(p.getString("queue","[]")),next=new JSONArray();String id=call.getString("id","");for(int i=0;i<old.length();i++)if(!id.equals(old.getJSONObject(i).optString("id")))next.put(old.getJSONObject(i));if(!p.edit().putString("queue",next.toString()).commit()){call.reject("No se pudo guardar");return;}call.resolve();}catch(Exception e){call.reject("No se pudo actualizar la bandeja");}}}
}
