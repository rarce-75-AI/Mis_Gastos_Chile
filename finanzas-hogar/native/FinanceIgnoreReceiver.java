package cl.rarce.finanzashogar;
import android.content.*;
import android.app.NotificationManager;
import org.json.*;
public class FinanceIgnoreReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent intent){
 String id=intent.getStringExtra("finance_notice_id");if(id==null)return;
 synchronized(FinanceNotificationListener.class){try{SharedPreferences p=c.getSharedPreferences("finance_notifications",0);JSONArray q=new JSONArray(p.getString("queue","[]")),next=new JSONArray();for(int i=0;i<q.length();i++)if(!id.equals(q.getJSONObject(i).optString("id")))next.put(q.getJSONObject(i));if(p.edit().putString("queue",next.toString()).commit())c.getSystemService(NotificationManager.class).cancel(id.hashCode());}catch(Exception ignored){}}
 }
}
