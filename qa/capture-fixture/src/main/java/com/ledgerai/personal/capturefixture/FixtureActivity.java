package com.ledgerai.personal.capturefixture;
import android.app.*;
import android.os.Bundle;
/** Synthetic notification source for owned-emulator QA; never included in the arq. release APK. */
public class FixtureActivity extends Activity {
 @Override public void onCreate(Bundle state){super.onCreate(state);
  NotificationManager manager=getSystemService(NotificationManager.class);
  manager.createNotificationChannel(new NotificationChannel("qa-capture","Synthetic capture events",NotificationManager.IMPORTANCE_DEFAULT));
  String title=getIntent().getStringExtra("title");String text=getIntent().getStringExtra("text");
  if(title!=null&&text!=null)manager.notify(getIntent().getIntExtra("id",1),new Notification.Builder(this,"qa-capture").setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).build());
  finish();
 }
}
