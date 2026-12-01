package com.taile.knot;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.net.Uri;
import android.view.View;
import android.widget.*;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import com.taile.knot.data.PrototypeStore;
import com.taile.knot.data.model.Knot;
import org.json.JSONObject;
import org.junit.*;
import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import static org.junit.Assert.*;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.ViewMatchers.withId;

public class PreviewInstrumentedTest {
    static UiFixture api;
    Context context;PrototypeStore store;Knot knot;ActivityScenario<MainActivity> scene;
    @BeforeClass public static void server()throws Exception{api=new UiFixture();}
    @AfterClass public static void stop()throws Exception{if(api!=null)api.close();}
    @Before public void setup()throws Exception{
        assertEquals("http://127.0.0.1:52829",BuildConfig.KNOT_API_URL);
        context=InstrumentationRegistry.getInstrumentation().getTargetContext();store=new PrototypeStore(context);store.leaveScreen();
        api.calls.clear();api.knots=new org.json.JSONArray();api.shares.clear();api.status=200;
        api.photoWidth=800;api.photoHeight=400;api.shareReadStatus=200;api.shareWriteStatus=200;api.shareDelayMs=0;api.loseShareResponse=false;
        store.setEmail("preview@example.invalid");store.createJourney();
        String text="Một kỷ niệm 🐷\n\n"+"Lời nhắn dài: những ngày bình thường bên nhau.\n\n".repeat(60);
        knot=new Knot("00000000-0000-4000-8000-000000000002",text,makePhoto(800,400),1770000000000L);
    }
    @After public void cleanup()throws Exception{
        api.shareDelayMs=0;if(scene!=null){scene.onActivity(a->a.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT));scene.close();}store.leaveScreen();
    }
    String makePhoto(int width,int height)throws Exception{
        Bitmap bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);android.graphics.Canvas canvas=new android.graphics.Canvas(bitmap);
        canvas.drawColor(0xffefb8c5);android.graphics.Paint paint=new android.graphics.Paint();paint.setColor(0xff688d7c);canvas.drawRect(width/2f,height/2f,width,height,paint);
        File file=new File(context.getCacheDir(),"preview-"+width+"-"+height+".jpg");try(FileOutputStream out=new FileOutputStream(file)){bitmap.compress(Bitmap.CompressFormat.JPEG,85,out);}bitmap.recycle();return Uri.fromFile(file).toString();
    }
    void open()throws Exception{
        scene=ActivityScenario.launch(MainActivity.class);
        scene.onActivity(a->MemoryPreviewDialog.create(knot,store).showNow(a.getSupportFragmentManager(),MemoryPreviewDialog.TAG));
        await(()->find(R.id.previewImage)!=null&&((ImageView)find(R.id.previewImage)).getDrawable()!=null);
    }
    View root;
    void inspect(java.util.function.Consumer<View> check){scene.onActivity(a->{androidx.fragment.app.Fragment f=a.getSupportFragmentManager().findFragmentByTag(MemoryPreviewDialog.TAG);root=f==null?null:f.getView();check.accept(root);});}
    void await(BooleanSupplier condition)throws Exception{
        long end=System.currentTimeMillis()+7000;
        while(System.currentTimeMillis()<end){AtomicBoolean ok=new AtomicBoolean();inspect(r->{ok.set(condition.getAsBoolean());});if(ok.get())return;Thread.sleep(50);}
        fail("Condition did not become true");
    }
    View find(int id){return root==null?null:root.findViewById(id);}
    void ready()throws Exception{await(()->find(R.id.previewPermission)!=null&&find(R.id.previewPermission).isEnabled());}
    void tap(int id){onView(withId(id)).perform(click());}
    void screenshot(String name)throws Exception{
        await(()->find(R.id.previewCard)!=null&&Math.abs(find(R.id.previewCard).getRotationY())<.01f);
        // Window rotation animates outside the app's view tree; wait for stable pixels too.
        Bitmap image=null;long until=System.currentTimeMillis()+5000,stableSince=System.currentTimeMillis();boolean stable=false;
        while(System.currentTimeMillis()<until){
            Bitmap next=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();assertNotNull(next);
            if(image==null||!next.sameAs(image))stableSince=System.currentTimeMillis();
            if(image!=null)image.recycle();image=next;
            if(System.currentTimeMillis()-stableSince>=600){stable=true;break;}Thread.sleep(120);
        }
        assertTrue("Screenshot did not settle after rotation/animation",stable);
        File dir=new File(context.getExternalFilesDir(null),"p26");dir.mkdirs();try(FileOutputStream out=new FileOutputStream(new File(dir,name+".png"))){image.compress(Bitmap.CompressFormat.PNG,100,out);}image.recycle();
    }
    void geometry()throws Exception{
        ready();inspect(r->{ImageView img=(ImageView)find(R.id.previewImage);android.graphics.RectF rect=new android.graphics.RectF(img.getDrawable().getBounds());img.getImageMatrix().mapRect(rect);
            assertEquals((float)img.getDrawable().getIntrinsicWidth()/img.getDrawable().getIntrinsicHeight(),rect.width()/rect.height(),.02f);
            assertTrue(rect.width()<=img.getWidth()+1);assertTrue(rect.height()<=img.getHeight()+1);
            int[] screen=new int[2],button=new int[2];r.getLocationOnScreen(screen);find(R.id.previewSharePanel).getLocationOnScreen(button);
            assertTrue(button[1]>=screen[1]);assertTrue(button[1]+find(R.id.previewSharePanel).getHeight()<=screen[1]+r.getHeight());
            assertTrue(find(R.id.previewCard).getWidth()>=context.getResources().getDisplayMetrics().density*239);
        });
    }
    @Test public void landscapePhotoFitsAndCaptionScrolls()throws Exception{open();geometry();screenshot("front-landscape");tap(R.id.previewPhotoButton);await(()->find(R.id.previewBack).getVisibility()==View.VISIBLE);inspect(r->{ScrollView text=(ScrollView)find(R.id.previewCaptionScroll);assertTrue(text.getChildAt(0).getHeight()>text.getHeight());text.scrollTo(0,300);assertTrue(text.getScrollY()>0);});screenshot("back-long-text");}
    @Test public void portraitPhotoFits()throws Exception{knot.setImageUrl(makePhoto(400,800));open();geometry();screenshot("front-portrait");}
    @Test public void squarePhotoFits()throws Exception{knot.setImageUrl(makePhoto(500,500));open();geometry();}
    @Test public void backFlipsThenCloses()throws Exception{open();tap(R.id.previewPhotoButton);await(()->find(R.id.previewBack).getVisibility()==View.VISIBLE);Thread.sleep(350);androidx.test.espresso.Espresso.pressBack();await(()->find(R.id.previewFront).getVisibility()==View.VISIBLE);Thread.sleep(350);androidx.test.espresso.Espresso.pressBack();await(()->root==null);}
    @Test public void closeAndReopenResetsFace()throws Exception{open();tap(R.id.previewPhotoButton);await(()->find(R.id.previewBack).getVisibility()==View.VISIBLE);tap(R.id.previewClose);await(()->root==null);scene.onActivity(a->MemoryPreviewDialog.create(knot,store).showNow(a.getSupportFragmentManager(),MemoryPreviewDialog.TAG));await(()->find(R.id.previewFront)!=null&&find(R.id.previewFront).getVisibility()==View.VISIBLE);}
    @Test public void backdropCloses()throws Exception{open();inspect(r->r.performClick());await(()->root==null);}
    @Test public void permissionTogglePersistsWithoutChangingJourneyShare()throws Exception{open();ready();tap(R.id.previewPermission);await(()->((Switch)find(R.id.previewPermission)).isChecked()&&find(R.id.previewPermission).isEnabled());assertEquals(1,api.shares.size());assertTrue(api.shares.keySet().iterator().next().contains("/knots/"));tap(R.id.previewPermission);await(()->!((Switch)find(R.id.previewPermission)).isChecked()&&find(R.id.previewPermission).isEnabled());inspect(r->assertFalse(find(R.id.previewShare).isEnabled()));}
    @Test public void lostWriteResponseReadsBackServerState()throws Exception{api.loseShareResponse=true;open();ready();tap(R.id.previewPermission);await(()->((Switch)find(R.id.previewPermission)).isChecked()&&find(R.id.previewShare).isEnabled());assertEquals(3,api.count("/share"));}
    @Test public void initialErrorLocksControlsAndRetryWorks()throws Exception{api.shareReadStatus=503;open();await(()->find(R.id.previewRetry).getVisibility()==View.VISIBLE);inspect(r->{assertFalse(find(R.id.previewPermission).isEnabled());assertFalse(find(R.id.previewShare).isEnabled());});api.shareReadStatus=200;tap(R.id.previewRetry);ready();}
    @Test public void rejectedWriteAndFailedReconcileBecomeUnknown()throws Exception{open();ready();api.shareWriteStatus=403;api.shareReadStatus=503;tap(R.id.previewPermission);await(()->find(R.id.previewRetry).getVisibility()==View.VISIBLE);inspect(r->{assertFalse(find(R.id.previewPermission).isEnabled());assertFalse(find(R.id.previewShare).isEnabled());assertFalse(((Switch)find(R.id.previewPermission)).isChecked());});}
    @Test public void pendingRequestLocksControlsAndClosingDropsResponse()throws Exception{api.shareDelayMs=800;open();inspect(r->{assertFalse(find(R.id.previewPermission).isEnabled());assertFalse(find(R.id.previewShare).isEnabled());});tap(R.id.previewClose);await(()->root==null);Thread.sleep(1000);inspect(r->assertNull(r));}
    @Test public void recreateKeepsBackAndCaptionPosition()throws Exception{open();ready();tap(R.id.previewPhotoButton);await(()->find(R.id.previewBack).getVisibility()==View.VISIBLE);Thread.sleep(350);inspect(r->((ScrollView)find(R.id.previewCaptionScroll)).scrollTo(0,200));scene.recreate();await(()->find(R.id.previewBack)!=null&&find(R.id.previewBack).getVisibility()==View.VISIBLE);await(()->((ScrollView)find(R.id.previewCaptionScroll)).getScrollY()>=190);ready();assertTrue(api.shares.isEmpty());}
    @Test public void rotationKeepsControlsInsideWindow()throws Exception{knot.setImageUrl(makePhoto(400,800));open();scene.onActivity(a->a.setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE));await(()->root!=null&&root.getWidth()>root.getHeight());geometry();screenshot("portrait-on-short-landscape");}
    @Test public void missingPhotoStillShowsCaptionAndClose()throws Exception{knot.setImageUrl("file:///not-a-real-photo.jpg");scene=ActivityScenario.launch(MainActivity.class);scene.onActivity(a->MemoryPreviewDialog.create(knot,store).showNow(a.getSupportFragmentManager(),MemoryPreviewDialog.TAG));await(()->find(R.id.previewImageError)!=null&&find(R.id.previewImageError).getVisibility()==View.VISIBLE);tap(R.id.previewPhotoButton);await(()->find(R.id.previewBack).getVisibility()==View.VISIBLE);tap(R.id.previewClose);await(()->root==null);}
    @Test public void sessionResetClosesPreviewWithoutAnotherWrite()throws Exception{open();ready();store.leaveScreen();await(()->root==null);assertTrue(api.shares.isEmpty());}
    @Test public void shareChooserContainsReadOnlyLinkAndCancelDoesNotWrite()throws Exception{
        open();ready();tap(R.id.previewPermission);await(()->find(R.id.previewShare).isEnabled());
        java.util.concurrent.atomic.AtomicReference<android.content.Intent> sent=new java.util.concurrent.atomic.AtomicReference<>();
        android.app.Instrumentation instrumentation=InstrumentationRegistry.getInstrumentation();
        android.app.Instrumentation.ActivityMonitor monitor=new android.app.Instrumentation.ActivityMonitor(){
            @Override public android.app.Instrumentation.ActivityResult onStartActivity(android.content.Intent intent){
                if(android.content.Intent.ACTION_CHOOSER.equals(intent.getAction())){sent.set(intent.getParcelableExtra(android.content.Intent.EXTRA_INTENT));return new android.app.Instrumentation.ActivityResult(Activity.RESULT_CANCELED,null);}return null;
            }
        };
        instrumentation.addMonitor(monitor);
        try{long before=api.count("/share");tap(R.id.previewShare);assertNotNull(sent.get());assertEquals(android.content.Intent.ACTION_SEND,sent.get().getAction());assertEquals("text/plain",sent.get().getType());assertEquals("https://knot-web-pied.vercel.app/#/share/"+"K".repeat(43),sent.get().getStringExtra(android.content.Intent.EXTRA_TEXT));assertEquals(before,api.count("/share"));}
        finally{instrumentation.removeMonitor(monitor);}
    }
    void shell(String command)throws Exception{try(android.os.ParcelFileDescriptor descriptor=InstrumentationRegistry.getInstrumentation().getUiAutomation().executeShellCommand(command);java.io.InputStream stream=new android.os.ParcelFileDescriptor.AutoCloseInputStream(descriptor)){while(stream.read()!=-1){}}}
    @Test public void offlineCachePhotoAndTextWorkAndReconnectReloadsPermissions()throws Exception{
        int wifi=android.provider.Settings.Global.getInt(context.getContentResolver(),"wifi_on",1),data=android.provider.Settings.Global.getInt(context.getContentResolver(),"mobile_data",1);
        try{open();ready();long before=api.count("/share");shell("svc wifi disable");shell("svc data disable");await(()->((TextView)find(R.id.previewStatus)).getText().toString().contains("Cần kết nối mạng"));
            inspect(r->{assertFalse(find(R.id.previewShare).isEnabled());assertFalse(find(R.id.previewPermission).isEnabled());assertNotNull(((ImageView)find(R.id.previewImage)).getDrawable());});
            tap(R.id.previewPhotoButton);await(()->find(R.id.previewBack).getVisibility()==View.VISIBLE);assertEquals(before,api.count("/share"));
            if(wifi!=0)shell("svc wifi enable");if(data!=0)shell("svc data enable");ready();assertTrue(api.count("/share")>before);
        }finally{shell("svc wifi "+(wifi==0?"disable":"enable"));shell("svc data "+(data==0?"disable":"enable"));}
    }
    @Test public void disabledSystemAnimationFlipsImmediatelyAndHidesOtherFace()throws Exception{
        String previous=android.provider.Settings.Global.getString(context.getContentResolver(),"animator_duration_scale");
        try{shell("settings put global animator_duration_scale 0");open();tap(R.id.previewPhotoButton);await(()->find(R.id.previewBack).getVisibility()==View.VISIBLE);inspect(r->{assertEquals(View.GONE,find(R.id.previewFront).getVisibility());assertEquals(0f,find(R.id.previewCard).getRotationY(),.01f);});}
        finally{shell(previous==null?"settings delete global animator_duration_scale":"settings put global animator_duration_scale "+previous);}
    }
    @Test public void enlargedFontStillFitsPortraitCardControls()throws Exception{
        String previous=android.provider.Settings.System.getString(context.getContentResolver(),"font_scale");
        try{shell("settings put system font_scale 1.3");knot.setImageUrl(makePhoto(400,800));open();geometry();screenshot("large-font");}
        finally{shell(previous==null?"settings delete system font_scale":"settings put system font_scale "+previous);}
    }
    @Test public void backdropLeavesTimelineVisibleInsteadOfOpaqueBlack()throws Exception{
        open();ready();android.util.TypedValue value=new android.util.TypedValue();
        scene.onActivity(a->{MemoryPreviewDialog d=(MemoryPreviewDialog)a.getSupportFragmentManager().findFragmentByTag(MemoryPreviewDialog.TAG);assertTrue(d.requireDialog().getContext().getTheme().resolveAttribute(android.R.attr.windowIsTranslucent,value,true));assertNotEquals(0,value.data);});
        Bitmap shot=InstrumentationRegistry.getInstrumentation().getUiAutomation().takeScreenshot();assertNotNull(shot);
        int pixel=shot.getPixel(10,shot.getHeight()/3);assertTrue("Timeline must show through the scrim",android.graphics.Color.red(pixel)>20);shot.recycle();
    }
    @Test public void timelinePositionSurvivesOpeningAndClosingPreview()throws Exception{
        for(int i=2;i<10;i++)api.knots.put(new JSONObject().put("id",String.format(java.util.Locale.ROOT,"00000000-0000-4000-8000-%012d",i)).put("description","Memory "+i).put("memoryDate",1770000000000L+i*86400000L).put("imageUrl","http://127.0.0.1:52829/photo.jpg"));
        store.knots();scene=ActivityScenario.launch(MainActivity.class);
        androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().waitForIdleSync();
        scene.onActivity(a->((androidx.recyclerview.widget.RecyclerView)a.findViewById(R.id.rvTimeline)).scrollToPosition(5));
        long end=System.currentTimeMillis()+5000;AtomicBoolean shown=new AtomicBoolean();
        while(!shown.get()&&System.currentTimeMillis()<end){scene.onActivity(a->shown.set(((androidx.recyclerview.widget.RecyclerView)a.findViewById(R.id.rvTimeline)).findViewHolderForAdapterPosition(5)!=null));Thread.sleep(50);}assertTrue(shown.get());
        int[] before=new int[2];scene.onActivity(a->{androidx.recyclerview.widget.RecyclerView rv=a.findViewById(R.id.rvTimeline);androidx.recyclerview.widget.LinearLayoutManager lm=(androidx.recyclerview.widget.LinearLayoutManager)rv.getLayoutManager();before[0]=lm.findFirstVisibleItemPosition();before[1]=lm.findViewByPosition(before[0]).getTop();
            View row=rv.findViewHolderForAdapterPosition(5).itemView;View photo=row.findViewById(R.id.polaroidLeft);if(photo.getVisibility()!=View.VISIBLE)photo=row.findViewById(R.id.polaroidRight);photo.performClick();});
        await(()->find(R.id.previewClose)!=null);tap(R.id.previewClose);await(()->root==null);
        scene.onActivity(a->{androidx.recyclerview.widget.RecyclerView rv=a.findViewById(R.id.rvTimeline);androidx.recyclerview.widget.LinearLayoutManager lm=(androidx.recyclerview.widget.LinearLayoutManager)rv.getLayoutManager();assertEquals(before[0],lm.findFirstVisibleItemPosition());assertEquals(before[1],lm.findViewByPosition(before[0]).getTop());});
    }
}
