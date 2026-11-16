package com.ledgerai.personal.capturefixture;
import android.app.*;
import android.content.*;
/** QA-only event source; explicit broadcasts let screen-off tests avoid launching an Activity. */
public class FixtureReceiver extends BroadcastReceiver {
 @Override public void onReceive(Context c,Intent i){
  NotificationManager manager=c.getSystemService(NotificationManager.class);
  manager.createNotificationChannel(new NotificationChannel("qa-capture","Synthetic capture events",NotificationManager.IMPORTANCE_DEFAULT));
  String title=i.getStringExtra("title"), text=i.getStringExtra("text");
  if(title!=null&&text!=null)manager.notify(i.getIntExtra("id",1),new Notification.Builder(c,"qa-capture").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).build());
 }
}
