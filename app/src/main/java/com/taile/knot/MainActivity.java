package com.taile.knot;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;
import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import com.taile.knot.data.PrototypeStore;
import com.taile.knot.databinding.ActivityMainBinding;
import com.taile.knot.ui.adapter.TimelineAdapter;
import com.taile.knot.ui.custom.RopeItemDecoration;
import com.taile.knot.ui.viewmodel.MainViewModel;

public class MainActivity extends AppCompatActivity {
    private ActivityMainBinding binding;
    private MainViewModel viewModel;
    private PrototypeStore store;
    private final java.util.concurrent.ExecutorService executor = java.util.concurrent.Executors.newSingleThreadExecutor();
    private boolean reloading;
    private Toast syncToast;
    private String pushEvent;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        store = new PrototypeStore(this);
        pushEvent=PushNotifications.clickEvent(getIntent(),store);
        if (!store.hasEmail() || store.journey().isEmpty()) {
            startActivity(new Intent(this, LoginActivity.class)); finish(); return;
        }
        EdgeToEdge.enable(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom); return insets;
        });
        TimelineAdapter adapter = new TimelineAdapter();
        binding.rvTimeline.setLayoutManager(new LinearLayoutManager(this));
        binding.rvTimeline.addItemDecoration(new RopeItemDecoration());
        binding.rvTimeline.setAdapter(adapter);
        binding.tvJourneyCode.setText(getString(R.string.journey_code, store.journey()));
        JourneyActions.bind(this, binding.tvJourneyCode, binding.btnSettings, store, this::reload);
        binding.fabQuickAction.setOnClickListener(v -> {
            int last = adapter.getItemCount() - 1;
            if (last >= 0) binding.rvTimeline.smoothScrollToPosition(last);
        });
        viewModel = new ViewModelProvider(this).get(MainViewModel.class);
        viewModel.getKnotsLiveData().observe(this, adapter::submitList);
        adapter.setOnAddKnotClickListener(() -> startActivity(new Intent(this, AddKnotActivity.class)));
        adapter.setOnPreviewClick(this::showPreview);
    }
    private void showPreview(com.taile.knot.data.model.Knot knot) {
        if(syncToast!=null)syncToast.cancel();
        if(getSupportFragmentManager().findFragmentByTag(MemoryPreviewDialog.TAG)==null)
            MemoryPreviewDialog.create(knot,store).show(getSupportFragmentManager(),MemoryPreviewDialog.TAG);
    }
    @Override protected void onResume() {
        super.onResume();
        PushNotifications.sync(this,false);
        if(viewModel==null||reloading)return;
        executor.execute(() -> {
            try {
                java.util.List<com.taile.knot.data.model.Knot> cached=store.cachedKnots();
                runOnUiThread(() -> {
                    if(isDestroyed()||isFinishing())return;
                    if(cached!=null)viewModel.setKnots(cached);
                    reload();
                });
            }catch(org.json.JSONException error){runOnUiThread(this::reload);}
        });
    }
    private void reload() {
        if (viewModel == null || reloading) return;
        reloading = true;
        LoadingIndicator loading = LoadingIndicator.show(this);
        executor.execute(() -> {
            try {
                java.util.List<com.taile.knot.data.model.Knot> knots = store.knots();
                runOnUiThread(() -> {
                    reloading = false;
                    loading.hide();
                    if (!isDestroyed() && !isFinishing()) {
                        viewModel.setKnots(knots);
                        if(pushEvent!=null){
                            String event=pushEvent;pushEvent=null;
                            if(!event.equals(PushNotifications.prefs(this).getString("lastClick",""))){
                                PushNotifications.prefs(this).edit().putString("lastClick",event).apply();
                                binding.rvTimeline.post(()->binding.rvTimeline.scrollToPosition(binding.rvTimeline.getAdapter().getItemCount()-1));
                            }
                        }
                        if(getSupportFragmentManager().findFragmentByTag(MemoryPreviewDialog.TAG)==null){
                            syncToast=Toast.makeText(this,store.syncNotice,Toast.LENGTH_SHORT);syncToast.show();
                        }
                    }
                });
            } catch (org.json.JSONException | RuntimeException error) {
                runOnUiThread(() -> {
                    reloading = false;
                    loading.hide();
                    if (isDestroyed() || isFinishing()) return;
                    Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
                    if (error instanceof PrototypeStore.ApiFailure) {
                        int status = ((PrototypeStore.ApiFailure) error).status;
                        if (status == 401 || status == 404 || status == 410) {
                            viewModel.setKnots(new java.util.ArrayList<>());
                            if (status == 401) store.leaveScreen(); else store.leaveJourney();
                            startActivity(new Intent(this, LoginActivity.class)
                                    .putExtra(LoginActivity.EXTRA_CHOOSE_JOURNEY, status != 401));
                            finish();
                        }
                    }
                });
            }
        });
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);pushEvent=PushNotifications.clickEvent(intent,store);if(pushEvent!=null)reload();}
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){
        super.onRequestPermissionsResult(request,permissions,grants);
        if(request==PushNotifications.PERMISSION){if(grants.length>0&&grants[0]==android.content.pm.PackageManager.PERMISSION_GRANTED)PushNotifications.sync(this,true);
            else Toast.makeText(this,"Bạn có thể bật thông báo sau trong Cài đặt.",Toast.LENGTH_LONG).show();}
    }
    @Override protected void onDestroy() { if(syncToast!=null)syncToast.cancel(); executor.shutdownNow(); super.onDestroy(); }
}
