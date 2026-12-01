package com.taile.knot;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import com.taile.knot.data.PrototypeStore;
import org.json.JSONObject;

final class ShareDialog {
    interface Backend { JSONObject load(Boolean enabled); }
    static void show(Activity activity,PrototypeStore store,String knotId){
        show(activity,knotId!=null,enabled->store.share(knotId,enabled));
    }
    static void show(Activity activity,boolean single,Backend backend){
        LinearLayout content=new LinearLayout(activity);content.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(24*activity.getResources().getDisplayMetrics().density);content.setPadding(pad,pad,pad,pad);
        TextView info=new TextView(activity);info.setText("Người có link chỉ xem online ảnh, ngày và nội dung. Mã và thành viên được ẩn. Link Knot và hành trình bật/tắt riêng.");content.addView(info);
        Switch toggle=new Switch(activity);toggle.setText("Cho phép xem qua link");toggle.setEnabled(false);content.addView(toggle);
        EditText link=new EditText(activity);link.setSingleLine(false);link.setTextIsSelectable(true);link.setKeyListener(null);link.setContentDescription("Link chia sẻ");content.addView(link);
        Button copy=new Button(activity);copy.setText("Sao chép link");copy.setEnabled(false);content.addView(copy);
        ProgressBar progress=new ProgressBar(activity);progress.setContentDescription("Đang tải chia sẻ");content.addView(progress);
        TextView status=new TextView(activity);status.setText("Đang tải…");content.addView(status);
        AlertDialog dialog=new AlertDialog.Builder(activity).setTitle(single?"Chia sẻ Knot":"Chia sẻ hành trình").setView(content).setPositiveButton("Đóng",null).create();
        java.util.concurrent.ExecutorService worker=java.util.concurrent.Executors.newSingleThreadExecutor();
        Runnable[] load=new Runnable[1];
        java.util.function.Consumer<JSONObject> render=value->{
            progress.setVisibility(android.view.View.GONE);
            boolean enabled=value.optBoolean("enabled");toggle.setChecked(enabled);toggle.setEnabled(true);
            String token=value.optString("token","");String url=token.isEmpty()?"":"https://knot-web-pied.vercel.app/#/share/"+token;
            link.setText(enabled?url:"");link.setVisibility(enabled?android.view.View.VISIBLE:android.view.View.GONE);copy.setEnabled(enabled&&!url.isEmpty());status.setText("");
        };
        load[0]=()->{
            try{JSONObject value=backend.load(null);activity.runOnUiThread(()->{if(dialog.isShowing()&&!activity.isDestroyed())render.accept(value);});}
            catch(RuntimeException error){activity.runOnUiThread(()->{if(dialog.isShowing()){progress.setVisibility(android.view.View.GONE);status.setText("Cần mạng để tải trạng thái. Đóng và thử lại nha.");toggle.setEnabled(false);copy.setEnabled(false);}});}
        };
        toggle.setOnClickListener(v->{boolean desired=toggle.isChecked();toggle.setChecked(!desired);toggle.setEnabled(false);copy.setEnabled(false);progress.setVisibility(android.view.View.VISIBLE);status.setText("Đang cập nhật…");worker.execute(()->{
            try{JSONObject value=backend.load(desired);activity.runOnUiThread(()->{if(dialog.isShowing()&&!activity.isDestroyed())render.accept(value);});}
            catch(RuntimeException error){load[0].run();}
        });});
        copy.setOnClickListener(v->{ClipboardManager clipboard=(ClipboardManager)activity.getSystemService(Context.CLIPBOARD_SERVICE);clipboard.setPrimaryClip(ClipData.newPlainText("Knot",link.getText()));Toast.makeText(activity,"Đã sao chép link",Toast.LENGTH_SHORT).show();});
        dialog.setOnDismissListener(d->worker.shutdownNow());dialog.show();worker.execute(load[0]);
    }
}
