package com.taile.knot;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.core.app.NotificationManagerCompat;
import com.google.firebase.messaging.FirebaseMessaging;
import com.taile.knot.data.PrototypeStore;

final class PushNotifications {
    static final int PERMISSION=710;
    static final String[] TYPES={"newKnot","remind","general"};
    static final String[] LABELS={"Nút thắt mới","Nhắc thêm kỷ niệm","Lời nhắn từ Knot"};
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("knot_push",Context.MODE_PRIVATE);}
    static void channels(Context c){
        NotificationManager manager=c.getSystemService(NotificationManager.class);
        for(int i=0;i<TYPES.length;i++)manager.createNotificationChannel(new NotificationChannel(TYPES[i],LABELS[i],NotificationManager.IMPORTANCE_DEFAULT));
    }
    static boolean enabled(Context c){return prefs(c).getBoolean("enabled",false);}
    static boolean permission(Context c){return NotificationManagerCompat.from(c).areNotificationsEnabled();}
    static void settings(Activity activity){
        SharedPreferences p=prefs(activity);boolean[] checked=new boolean[3];
        for(int i=0;i<3;i++)checked[i]=p.getBoolean(TYPES[i],true);
        new AlertDialog.Builder(activity).setTitle("Thông báo")
            .setMultiChoiceItems(LABELS,checked,(d,i,on)->checked[i]=on)
            .setNegativeButton("Hủy",null).setNeutralButton("Tắt thông báo",(d,w)->disable(activity))
            .setPositiveButton("Bật / Lưu",(d,w)->{
                SharedPreferences.Editor edit=p.edit().putBoolean("enabled",true);
                for(int i=0;i<3;i++)edit.putBoolean(TYPES[i],checked[i]);edit.apply();
                if(Build.VERSION.SDK_INT>=33&&activity.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                    activity.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},PERMISSION);
                else if(!permission(activity))Toast.makeText(activity,"Cho phép thông báo của Knot trong cài đặt điện thoại nha.",Toast.LENGTH_LONG).show();
                else sync(activity,true);
            }).show();
    }
    static void sync(Context context,boolean feedback){
        Context c=context.getApplicationContext();PrototypeStore store=new PrototypeStore(c);
        if(!enabled(c)||!permission(c)||!store.hasEmail())return;
        // Fixtures must never contact Firebase or Supabase.
        if(!BuildConfig.KNOT_API_URL.startsWith("https://"))return;
        String identity=store.sessionFingerprint();
        FirebaseMessaging messaging=FirebaseMessaging.getInstance();messaging.setAutoInitEnabled(true);
        messaging.getToken().addOnCompleteListener(task->{
            if(!task.isSuccessful()){if(feedback)notice(context,"Chưa kết nối được thông báo. Thử lại sau nha.");return;}
            if(!enabled(c)||!identity.equals(store.sessionFingerprint()))return;
            new Thread(()->{
                try{
                    store.registerPush(installation(c),task.getResult(),prefs(c).getBoolean("newKnot",true),prefs(c).getBoolean("remind",true));
                    if(!identity.equals(store.sessionFingerprint())||!enabled(c))return;
                    if(prefs(c).getBoolean("general",true))messaging.subscribeToTopic("general");else messaging.unsubscribeFromTopic("general");
                    if(feedback)notice(context,"Đã lưu thông báo.");
                }catch(RuntimeException e){if(feedback)notice(context,e.getMessage());}
            },"knot-push-register").start();
        });
    }
    static String installation(Context c){synchronized(PushNotifications.class){SharedPreferences p=prefs(c);String id=p.getString("installation","");if(id.isEmpty()){id=java.util.UUID.randomUUID().toString();p.edit().putString("installation",id).commit();}return id;}}
    static void disable(Activity activity){
        prefs(activity).edit().putBoolean("enabled",false).apply();
        FirebaseMessaging messaging=FirebaseMessaging.getInstance();messaging.setAutoInitEnabled(false);
        messaging.unsubscribeFromTopic("general");messaging.deleteToken();
        activity.getSystemService(NotificationManager.class).cancelAll();
        new Thread(()->{try{new PrototypeStore(activity).unregisterPush(installation(activity));notice(activity,"Đã tắt thông báo.");}catch(RuntimeException e){notice(activity,"Đã tắt trên máy. Server sẽ được cập nhật khi có mạng.");}},"knot-push-disable").start();
    }
    static void notice(Context c,String message){if(c instanceof Activity)((Activity)c).runOnUiThread(()->{if(!((Activity)c).isDestroyed())Toast.makeText(c,message,Toast.LENGTH_LONG).show();});}
    static boolean accepts(Context c,String type,String journey){
        PrototypeStore s=new PrototypeStore(c);
        return enabled(c)&&prefs(c).getBoolean(type,false)&&s.hasEmail()
            &&("general".equals(type)||(!s.journeyId().isEmpty()&&s.journeyId().equals(journey)));
    }
    static String clickEvent(Intent intent,PrototypeStore store){
        String type=intent.getStringExtra("type"),event=intent.getStringExtra("eventId");
        if(!"newKnot".equals(type)||event==null||event.length()>100||!store.hasEmail()
            ||!store.journeyId().equals(intent.getStringExtra("journeyId")))return null;
        return event;
    }
}
