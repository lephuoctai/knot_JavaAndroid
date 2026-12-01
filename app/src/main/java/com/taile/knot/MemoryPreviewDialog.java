package com.taile.knot;

import android.app.Dialog;
import android.content.*;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.DialogFragment;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.bumptech.glide.Glide;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.taile.knot.data.PrototypeStore;
import com.taile.knot.data.model.Knot;
import org.json.JSONObject;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** A view-only memory card; its switch controls the Knot link, not membership. */
public final class MemoryPreviewDialog extends DialogFragment {
    static final String TAG="memory-preview";
    private View root,group,card,front,back,closeRow,panel;
    private TextView status;
    private ImageButton share;
    private Switch toggle;
    private Button retry;
    private ScrollView scroll;
    private PrototypeStore store;
    private ExecutorService worker;
    private ConnectivityManager networks;
    private ConnectivityManager.NetworkCallback networkCallback;
    private SharedPreferences preferences;
    private SharedPreferences.OnSharedPreferenceChangeListener sessionListener;
    private boolean flipped,animating,busy,enabled,known,online=true;
    private int generation,savedScroll;
    private String token="";
    private float ratio=.75f;

    static MemoryPreviewDialog create(Knot knot,PrototypeStore store){
        MemoryPreviewDialog result=new MemoryPreviewDialog();Bundle args=new Bundle();
        args.putString("id",knot.getId());args.putString("description",knot.getDescription());
        args.putString("image",knot.getImageUrl());args.putInt("resource",knot.getImageResId());
        args.putLong("date",knot.getMemoryDate());args.putString("session",store.sessionFingerprint());
        result.setArguments(args);return result;
    }
    @Override public void onCreate(@Nullable Bundle state){
        super.onCreate(state);setStyle(STYLE_NO_TITLE,R.style.Theme_Knot_MemoryPreview);
        if(state!=null){flipped=state.getBoolean("face");savedScroll=state.getInt("captionScroll");}
    }
    @NonNull @Override public Dialog onCreateDialog(@Nullable Bundle state){
        return new Dialog(requireContext(),getTheme()){
            @Override public void onBackPressed(){if(flipped)flip(false);else dismiss();}
        };
    }
    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater,@Nullable ViewGroup container,@Nullable Bundle state){
        store=new PrototypeStore(requireContext());worker=Executors.newSingleThreadExecutor();
        root=inflater.inflate(R.layout.dialog_memory_preview,container,false);
        group=root.findViewById(R.id.previewGroup);card=root.findViewById(R.id.previewCard);
        front=root.findViewById(R.id.previewFront);back=root.findViewById(R.id.previewBack);
        closeRow=root.findViewById(R.id.previewCloseRow);panel=root.findViewById(R.id.previewSharePanel);
        share=root.findViewById(R.id.previewShare);toggle=root.findViewById(R.id.previewPermission);
        retry=root.findViewById(R.id.previewRetry);status=root.findViewById(R.id.previewStatus);
        scroll=root.findViewById(R.id.previewCaptionScroll);
        card.setBackground(paper(16,Color.WHITE));card.setClipToOutline(true);panel.setBackground(paper(28,Color.WHITE));
        root.findViewById(R.id.previewClose).setBackground(paper(24,0xffeeeeee));
        root.findViewById(R.id.previewClose).setBackgroundTintList(null);
        ((TextView)root.findViewById(R.id.previewClose)).setTextColor(0xff36333a);
        share.setBackground(paper(32,0xff67616b));share.setColorFilter(Color.WHITE);
        String date=new java.text.SimpleDateFormat("dd/MM/yyyy",java.util.Locale.getDefault()).format(new java.util.Date(requireArguments().getLong("date")));
        ((TextView)root.findViewById(R.id.previewDate)).setText(date);
        ((TextView)root.findViewById(R.id.previewBackDate)).setText(date);
        String text=requireArguments().getString("description","");
        ((TextView)root.findViewById(R.id.previewCaption)).setText(text.isEmpty()?"Chưa có lời nhắn.":text);
        root.setOnClickListener(v->dismiss());group.setOnClickListener(v->{});
        root.findViewById(R.id.previewClose).setOnClickListener(v->dismiss());
        root.findViewById(R.id.previewPhotoButton).setOnClickListener(v->flip(true));
        root.findViewById(R.id.previewFlip).setOnClickListener(v->flip(true));
        root.findViewById(R.id.previewReturn).setOnClickListener(v->flip(false));
        toggle.setOnClickListener(v->{boolean desired=toggle.isChecked();toggle.setChecked(enabled);if(known&&!busy&&online)load(desired);});
        retry.setOnClickListener(v->load(null));share.setOnClickListener(v->shareLink());
        ViewCompat.setOnApplyWindowInsetsListener(root,(v,insets)->{
            androidx.core.graphics.Insets bars=insets.getInsets(WindowInsetsCompat.Type.systemBars()|WindowInsetsCompat.Type.displayCutout());
            v.setPadding(dp(12)+bars.left,dp(14)+bars.top,dp(12)+bars.right,dp(14)+bars.bottom);return insets;
        });
        root.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->fit());
        status.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(b-t!=ob-ot)fit();});
        retry.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{if(b-t!=ob-ot)fit();});
        ImageView image=root.findViewById(R.id.previewImage);
        Object source=requireArguments().getString("image");if(source==null&&requireArguments().getInt("resource")!=0)source=requireArguments().getInt("resource");
        Glide.with(this).load(source).listener(new RequestListener<Drawable>(){
            @Override public boolean onLoadFailed(@Nullable GlideException e,Object model,Target<Drawable> target,boolean first){if(root!=null)root.findViewById(R.id.previewImageError).setVisibility(View.VISIBLE);return false;}
            @Override public boolean onResourceReady(Drawable value,Object model,Target<Drawable> target,DataSource from,boolean first){
                if(value.getIntrinsicWidth()>0&&value.getIntrinsicHeight()>0)ratio=(float)value.getIntrinsicWidth()/value.getIntrinsicHeight();
                if(root!=null){root.findViewById(R.id.previewImageError).setVisibility(View.GONE);root.post(()->fit());}return false;
            }
        }).into(image);
        renderFace();scroll.post(()->scroll.scrollTo(0,savedScroll));renderShare();
        return root;
    }
    @Override public void onStart(){
        super.onStart();Window window=requireDialog().getWindow();
        if(window!=null){
            window.setBackgroundDrawableResource(android.R.color.transparent);window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);window.setLayout(-1,-1);
            androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window,false);
            WindowManager.LayoutParams params=window.getAttributes();params.layoutInDisplayCutoutMode=WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;window.setAttributes(params);
            window.setStatusBarColor(Color.TRANSPARENT);window.setNavigationBarColor(Color.TRANSPARENT);
            androidx.core.view.WindowInsetsControllerCompat bars=androidx.core.view.WindowCompat.getInsetsController(window,window.getDecorView());
            bars.setAppearanceLightStatusBars(false);bars.setAppearanceLightNavigationBars(false);ViewCompat.requestApplyInsets(root);
        }
        if(!sameSession()){dismiss();return;}
        root.findViewById(R.id.previewClose).requestFocus();
        preferences=requireContext().getSharedPreferences("knot_client_session",Context.MODE_PRIVATE);
        sessionListener=(prefs,key)->{if(!sameSession()&&root!=null)root.post(()->dismissAllowingStateLoss());};preferences.registerOnSharedPreferenceChangeListener(sessionListener);
        networks=(ConnectivityManager)requireContext().getSystemService(Context.CONNECTIVITY_SERVICE);
        online=networks.getActiveNetwork()!=null;
        networkCallback=new ConnectivityManager.NetworkCallback(){
            @Override public void onAvailable(@NonNull Network network){networkChanged(true);}
            @Override public void onLost(@NonNull Network network){networkChanged(false);}
        };
        networks.registerDefaultNetworkCallback(networkCallback);load(null);
    }
    private void networkChanged(boolean value){
        View current=root;if(current!=null)current.post(()->{
            if(root!=current)return;
            if(value==online)return;online=value;generation++;known=false;busy=false;token="";
            if(online)load(null);else{status.setText("Cần kết nối mạng để quản lý link chia sẻ.");renderShare();}
        });
    }
    private boolean sameSession(){return store!=null&&store.hasEmail()&&requireArguments().getString("session","").equals(store.sessionFingerprint());}
    private boolean active(int turn,View view){return root==view&&isAdded()&&turn==generation&&sameSession();}
    private void load(@Nullable Boolean desired){
        if(root==null||busy||!sameSession())return;
        if(!online){known=false;status.setText("Cần kết nối mạng để quản lý link chia sẻ.");renderShare();return;}
        int turn=++generation;View view=root;busy=true;retry.setVisibility(View.GONE);status.setText("Đang tải quyền xem…");renderShare();
        worker.execute(()->{
            JSONObject response=null;String error="";
            try{response=store.share(requireArguments().getString("id"),desired);}
            catch(RuntimeException e){error=e.getMessage()==null?"Chưa cập nhật được quyền xem.":e.getMessage();
                if(desired!=null)try{response=store.share(requireArguments().getString("id"),null);}catch(RuntimeException ignored){}
            }
            JSONObject result=response;String problem=error;
            view.post(()->{
                if(!active(turn,view))return;busy=false;known=result!=null;
                enabled=known&&result.optBoolean("enabled");token=known?result.optString("token",""):"";
                if("null".equals(token))token="";
                status.setText(problem);retry.setVisibility(problem.isEmpty()?View.GONE:View.VISIBLE);renderShare();fit();
            });
        });
    }
    private void renderShare(){
        if(root==null)return;toggle.setChecked(known&&enabled);toggle.setEnabled(known&&!busy&&online);
        boolean allowed=known&&enabled&&!token.isEmpty()&&!busy&&online;share.setEnabled(allowed);share.setAlpha(allowed?1f:.6f);
        share.setBackground(paper(32,allowed?0xfff27688:0xff67616b));retry.setEnabled(!busy&&online);
    }
    private void shareLink(){
        if(!known||!enabled||busy||!online||token.isEmpty()||!sameSession())return;
        Intent intent=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,"https://knot-web-pied.vercel.app/#/share/"+token);
        try{startActivity(Intent.createChooser(intent,"Chia sẻ Knot"));}catch(ActivityNotFoundException e){status.setText("Chưa có ứng dụng nhận link chia sẻ.");}
    }
    private void flip(boolean value){
        if(root==null||animating||flipped==value)return;
        if(!android.animation.ValueAnimator.areAnimatorsEnabled()){flipped=value;renderFace();return;}
        animating=true;card.setCameraDistance(dp(1200));card.animate().rotationY(90).setDuration(140).withEndAction(()->{
            if(root==null)return;flipped=value;renderFace();card.setRotationY(-90);card.animate().rotationY(0).setDuration(140).withEndAction(()->animating=false).start();
        }).start();
    }
    private void renderFace(){
        front.setVisibility(flipped?View.GONE:View.VISIBLE);back.setVisibility(flipped?View.VISIBLE:View.GONE);
        front.setImportantForAccessibility(flipped?View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS:View.IMPORTANT_FOR_ACCESSIBILITY_AUTO);
        back.setImportantForAccessibility(flipped?View.IMPORTANT_FOR_ACCESSIBILITY_AUTO:View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        root.findViewById(flipped?R.id.previewCaption:R.id.previewPhotoButton).requestFocus();
    }
    private void fit(){
        if(root==null||root.getWidth()==0)return;
        int width=Math.min(dp(436),root.getWidth()-root.getPaddingLeft()-root.getPaddingRight());
        boolean shortScreen=root.getHeight()-root.getPaddingTop()-root.getPaddingBottom()<dp(600);
        int foot=dp(shortScreen?64:78),panelHeight=dp(shortScreen?78:94);
        setSize(root.findViewById(R.id.previewFlip),-1,foot);setSize(panel,-1,panelHeight);
        int pad=dp(shortScreen?12:14);panel.setPadding(pad,pad,pad,pad);
        setSize(share,dp(shortScreen?54:64),dp(shortScreen?54:64));
        int available=root.getHeight()-root.getPaddingTop()-root.getPaddingBottom()-dp(48+24)-panelHeight-status.getMeasuredHeight()-(retry.getVisibility()==View.VISIBLE?dp(48):0);
        int naturalWidth=Math.min(width,Math.max(1,Math.round(Math.max(1,available-foot-dp(20))*ratio)+dp(20)));
        int cardWidth=Math.max(Math.min(dp(240),width),naturalWidth);
        int cardHeight=Math.min(available,Math.round((naturalWidth-dp(20))/ratio)+foot+dp(20));
        setSize(group,width,-2);setSize(closeRow,cardWidth,dp(48));setSize(card,cardWidth,Math.max(dp(110),cardHeight));
    }
    private void setSize(View view,int width,int height){ViewGroup.LayoutParams params=view.getLayoutParams();if(params.width!=width||params.height!=height){params.width=width;params.height=height;view.setLayoutParams(params);}}
    private int dp(float value){return Math.round(value*getResources().getDisplayMetrics().density);}
    private GradientDrawable paper(float radius,int color){GradientDrawable result=new GradientDrawable();result.setColor(color);result.setCornerRadius(dp(radius));return result;}
    @Override public void onSaveInstanceState(@NonNull Bundle state){super.onSaveInstanceState(state);state.putBoolean("face",flipped);state.putInt("captionScroll",scroll==null?savedScroll:scroll.getScrollY());}
    @Override public void onStop(){
        generation++;known=false;busy=false;
        if(networks!=null&&networkCallback!=null){networks.unregisterNetworkCallback(networkCallback);networkCallback=null;}
        if(preferences!=null&&sessionListener!=null){preferences.unregisterOnSharedPreferenceChangeListener(sessionListener);sessionListener=null;}
        super.onStop();
    }
    @Override public void onDestroyView(){
        generation++;if(card!=null)card.animate().cancel();if(worker!=null)worker.shutdownNow();root=null;super.onDestroyView();
    }
}
