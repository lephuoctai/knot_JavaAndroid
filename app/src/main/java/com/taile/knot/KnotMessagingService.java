package com.taile.knot;

import android.app.PendingIntent;
import android.content.Intent;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

public class KnotMessagingService extends FirebaseMessagingService {
    @Override public void onNewToken(String token){PushNotifications.sync(this,false);}
    @Override public void onMessageReceived(RemoteMessage message){
        String type=message.getData().get("type"),journey=message.getData().get("journeyId");
        if(type==null||!PushNotifications.accepts(this,type,journey)||!PushNotifications.permission(this))return;
        String event=message.getData().get("eventId");if(event==null)return;
        String key="seen:"+event;
        if(PushNotifications.prefs(this).getBoolean(key,false))return;
        PushNotifications.prefs(this).edit().putBoolean(key,true).apply();
        Intent intent=new Intent(this,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        for(java.util.Map.Entry<String,String> entry:message.getData().entrySet())intent.putExtra(entry.getKey(),entry.getValue());
        PendingIntent click=PendingIntent.getActivity(this,event.hashCode(),intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        RemoteMessage.Notification note=message.getNotification();
        NotificationCompat.Builder builder=new NotificationCompat.Builder(this,type).setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(note==null?"Knot":note.getTitle()).setContentText(note==null?message.getData().get("body"):note.getBody())
            .setStyle(new NotificationCompat.BigTextStyle().bigText(note==null?message.getData().get("body"):note.getBody()))
            .setContentIntent(click).setAutoCancel(true);
        try{NotificationManagerCompat.from(this).notify(event,event.hashCode(),builder.build());}catch(SecurityException ignored){}
    }
}
