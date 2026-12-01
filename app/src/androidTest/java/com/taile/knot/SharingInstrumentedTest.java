package com.taile.knot;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import org.json.JSONObject;
import org.junit.Test;
import java.util.concurrent.atomic.AtomicBoolean;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.junit.Assert.*;

public class SharingInstrumentedTest {
    @Test public void loadingOverlayIsVisibleAndEachRequestClosesItsOwnOverlay() {
        try(ActivityScenario<LoginActivity> scene=ActivityScenario.launch(LoginActivity.class)) {
            scene.onActivity(a->{
                android.view.ViewGroup root=a.findViewById(android.R.id.content);
                int before=root.getChildCount();
                LoadingIndicator first=LoadingIndicator.show(a), second=LoadingIndicator.show(a);
                assertEquals(before+2,root.getChildCount());
                first.hide();
                assertEquals(before+1,root.getChildCount());
                second.hide();second.hide();
                assertEquals(before,root.getChildCount());
            });
        }
    }
    private void idle() throws Exception {Thread.sleep(500);InstrumentationRegistry.getInstrumentation().waitForIdleSync();}
    @Test public void toggleCopyAndRetryKeepSameLink() throws Exception {
        AtomicBoolean enabled=new AtomicBoolean(false),loseResponse=new AtomicBoolean(false);
        String token="SSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSSS";
        try(ActivityScenario<LoginActivity> scene=ActivityScenario.launch(LoginActivity.class)){
            scene.onActivity(a->ShareDialog.show(a,false,value->{
                if(value!=null){enabled.set(value);if(loseResponse.getAndSet(false))throw new IllegalStateException("response lost");}
                try{return new JSONObject().put("enabled",enabled.get()).put("token",token);}catch(Exception e){throw new IllegalStateException(e);}
            }));idle();
            onView(withText("Cho phép xem qua link")).perform(click());idle();
            onView(withContentDescription("Link chia sẻ")).check(matches(withText("https://knot-web-pied.vercel.app/#/share/"+token)));
            onView(withText("Sao chép link")).perform(click());
            scene.onActivity(a->{android.content.ClipboardManager c=(android.content.ClipboardManager)a.getSystemService(android.content.Context.CLIPBOARD_SERVICE);assertEquals("https://knot-web-pied.vercel.app/#/share/"+token,c.getPrimaryClip().getItemAt(0).getText().toString());});
            onView(withText("Cho phép xem qua link")).perform(click());idle();assertFalse(enabled.get());
            loseResponse.set(true);onView(withText("Cho phép xem qua link")).perform(click());idle();
            onView(withText("Cho phép xem qua link")).check(matches(isChecked()));
            onView(withContentDescription("Link chia sẻ")).check(matches(withText("https://knot-web-pied.vercel.app/#/share/"+token)));
            onView(withText("Đóng")).perform(click());
        }
    }
    @Test public void unavailableBackendDoesNotEnableShare() throws Exception {
        try(ActivityScenario<LoginActivity> scene=ActivityScenario.launch(LoginActivity.class)){
            scene.onActivity(a->ShareDialog.show(a,true,value->{throw new IllegalStateException("offline");}));idle();
            onView(withText("Cho phép xem qua link")).check(matches(org.hamcrest.Matchers.not(isEnabled())));
            onView(withText("Sao chép link")).check(matches(org.hamcrest.Matchers.not(isEnabled())));
            onView(withText("Đóng")).perform(click());
        }
    }
}
