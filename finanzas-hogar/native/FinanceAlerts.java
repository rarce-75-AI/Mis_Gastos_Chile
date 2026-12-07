package cl.rarce.finanzashogar;
import android.app.*;
import android.content.*;
import android.os.Build;
public final class FinanceAlerts {
 static void show(Context c,String id,long amount,String type,String merchant,String source){
  NotificationManager nm=c.getSystemService(NotificationManager.class);
  if(nm==null||!nm.areNotificationsEnabled())return;
  try{
   nm.createNotificationChannel(new NotificationChannel("finance_detected","Movimientos bancarios detectados",NotificationManager.IMPORTANCE_HIGH));
   Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("finance_notice_id",id);
   PendingIntent pi=PendingIntent.getActivity(c,id.hashCode(),open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   Intent ignore=new Intent(c,FinanceIgnoreReceiver.class).putExtra("finance_notice_id",id);
   PendingIntent dismiss=PendingIntent.getBroadcast(c,id.hashCode(),ignore,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
   String formatted=java.text.NumberFormat.getNumberInstance(new java.util.Locale("es","CL")).format(amount);
   Notification n=new Notification.Builder(c,"finance_detected").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle((type.equals("income")?"Ingreso":"Compra")+" detectada: $"+formatted).setContentText(merchant.isEmpty()?source:merchant+" · "+source).setContentIntent(pi).setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).addAction(new Notification.Action.Builder(null,"Revisar y agregar",pi).build()).addAction(new Notification.Action.Builder(null,"Ignorar",dismiss).build()).build();
   nm.notify(id.hashCode(),n);
  }catch(SecurityException ignored){}
 }
}
