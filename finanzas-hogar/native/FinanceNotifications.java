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
 @PluginMethod public void openSettings(PluginCall call){getActivity().startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));call.resolve();}
 @PluginMethod public void pending(PluginCall call){synchronized(FinanceNotificationListener.class){JSObject out=new JSObject();try{out.put("items",new JSONArray(getContext().getSharedPreferences("finance_notifications",0).getString("queue","[]")));}catch(Exception e){out.put("items",new JSONArray());}call.resolve(out);}}
 @PluginMethod public void acknowledge(PluginCall call){synchronized(FinanceNotificationListener.class){try{android.content.SharedPreferences p=getContext().getSharedPreferences("finance_notifications",0);JSONArray old=new JSONArray(p.getString("queue","[]")),next=new JSONArray();String id=call.getString("id","");for(int i=0;i<old.length();i++)if(!id.equals(old.getJSONObject(i).optString("id")))next.put(old.getJSONObject(i));if(!p.edit().putString("queue",next.toString()).commit()){call.reject("No se pudo guardar");return;}call.resolve();}catch(Exception e){call.reject("No se pudo actualizar la bandeja");}}}
}
