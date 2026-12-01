package com.taile.knot;
import android.content.Context;
import android.net.Uri;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import com.taile.knot.data.PrototypeStore;
import com.taile.knot.ui.viewmodel.AddKnotViewModel;
import org.junit.*;
import static org.junit.Assert.*;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static org.hamcrest.Matchers.*;

public class FunctionsInstrumentedTest {
 static UiFixture api;Context context;PrototypeStore store;
 @BeforeClass public static void startServer()throws Exception{api=new UiFixture();}
 @AfterClass public static void stopServer()throws Exception{if(api!=null)api.close();}
 @Before public void setup()throws Exception{assertEquals("Use only the disposable fixture build", "http://127.0.0.1:52829",BuildConfig.KNOT_API_URL);context=InstrumentationRegistry.getInstrumentation().getTargetContext();store=new PrototypeStore(context);store.leaveScreen();api.calls.clear();api.status=200;api.members=1;api.knots=new org.json.JSONArray();}
 @After public void cleanup()throws Exception{store.leaveScreen();}
 void waitUi()throws Exception{Thread.sleep(500);InstrumentationRegistry.getInstrumentation().waitForIdleSync();}
 void waitForTimeline()throws Exception{
  long end=System.currentTimeMillis()+5000;
  while(System.currentTimeMillis()<end){java.util.concurrent.atomic.AtomicBoolean ready=new java.util.concurrent.atomic.AtomicBoolean();InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{for(android.app.Activity activity:androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED))if(activity instanceof MainActivity&&activity.findViewById(R.id.tvJourneyCode)!=null)ready.set(true);});if(ready.get())return;Thread.sleep(50);}
  fail("Timeline did not resume after Back");
 }
 void seed(){store.setEmail("test@example.invalid");store.createJourney();}
 void menu(String label)throws Exception{onView(withId(R.id.btnSettings)).perform(click());onView(withText(label)).perform(click());waitUi();}
 @Test public void emptyEmailRejected()throws Exception{invalidEmail("");}
 @Test public void malformedEmailRejected()throws Exception{invalidEmail("not-an-email");}
 @Test public void missingDomainRejected()throws Exception{invalidEmail("abc@");}
 @Test public void emailWithSpaceRejected()throws Exception{invalidEmail("a b@example.com");}
 void invalidEmail(String email)throws Exception{try(ActivityScenario<LoginActivity> s=ActivityScenario.launch(LoginActivity.class)){onView(withId(R.id.email)).perform(replaceText(email),closeSoftKeyboard());onView(withId(R.id.signIn)).perform(click());onView(withText(R.string.login_invalid_email)).check(matches(isDisplayed()));assertEquals(0,api.count("/sessions"));}}
 @Test public void validEmailThenCreate()throws Exception{try(ActivityScenario<LoginActivity>s=ActivityScenario.launch(LoginActivity.class)){onView(withId(R.id.email)).perform(replaceText("test@example.invalid"),closeSoftKeyboard());onView(withId(R.id.signIn)).perform(click());waitUi();onView(withId(R.id.secondaryAction)).perform(click());waitUi();assertFalse(store.journeyId().isEmpty());onView(withId(R.id.tvJourneyCode)).check(matches(isDisplayed()));}}
 @Test public void joinFailureIsRetryable()throws Exception{store.setEmail("test@example.invalid");api.status=404;try(ActivityScenario<LoginActivity>s=ActivityScenario.launch(LoginActivity.class)){onView(withId(R.id.email)).perform(replaceText("missing"),closeSoftKeyboard());onView(withId(R.id.signIn)).perform(click());waitUi();onView(withId(R.id.status)).check(matches(withText("Fixture rejected")));onView(withId(R.id.signIn)).check(matches(isEnabled()));assertTrue(store.journeyId().isEmpty());}}
 @Test public void successfulJoinPersistsAcrossRecreate()throws Exception{store.setEmail("test@example.invalid");try(ActivityScenario<LoginActivity>s=ActivityScenario.launch(LoginActivity.class)){onView(withId(R.id.email)).perform(replaceText("test22112026"),closeSoftKeyboard());onView(withId(R.id.signIn)).perform(click());waitUi();assertEquals(api.jid,store.journeyId());}try(ActivityScenario<MainActivity>s=ActivityScenario.launch(MainActivity.class)){s.recreate();waitUi();onView(withId(R.id.tvJourneyCode)).check(matches(isDisplayed()));assertTrue(store.hasEmail());}}
 @Test public void reloadAndCopyCode()throws Exception{seed();try(ActivityScenario<MainActivity>s=ActivityScenario.launch(MainActivity.class)){waitUi();long reads=api.count(api.jid);menu("Reload");assertTrue(api.count(api.jid)>reads);onView(withId(R.id.tvJourneyCode)).perform(click());s.onActivity(a->{android.content.ClipboardManager c=(android.content.ClipboardManager)a.getSystemService(Context.CLIPBOARD_SERVICE);assertEquals(store.journey(),c.getPrimaryClip().getItemAt(0).getText().toString());});}}
 @Test public void resumeRefreshesEvenWithCachedTimeline()throws Exception{seed();try(ActivityScenario<MainActivity>s=ActivityScenario.launch(MainActivity.class)){waitUi();long reads=api.count(api.jid);s.moveToState(androidx.lifecycle.Lifecycle.State.CREATED);s.moveToState(androidx.lifecycle.Lifecycle.State.RESUMED);waitUi();assertTrue("Foreground must check server even with cached data",api.count(api.jid)>reads);}}
 @Test public void switchCancelFirst()throws Exception{cancelLeave(false,false);}
 @Test public void switchCancelSecond()throws Exception{cancelLeave(false,true);}
 @Test public void logoutCancelFirst()throws Exception{cancelLeave(true,false);}
 @Test public void logoutCancelSecond()throws Exception{cancelLeave(true,true);}
 void cancelLeave(boolean logout,boolean second)throws Exception{seed();try(ActivityScenario<MainActivity>s=ActivityScenario.launch(MainActivity.class)){waitUi();menu(logout?"Đăng xuất":"Đổi hành trình");if(second)onView(withText(R.string.leave_continue)).perform(click());onView(withText(R.string.leave_cancel)).perform(click());assertEquals(api.jid,store.journeyId());assertEquals(0,api.count("/leave"));}}
 @Test public void switchConfirmClearsJourneyKeepsEmail()throws Exception{confirmLeave(false,1);}
 @Test public void logoutConfirmClearsSession()throws Exception{confirmLeave(true,1);}
 @Test public void nonLastMemberWarningAndLeave()throws Exception{confirmLeave(false,2);}
 void confirmLeave(boolean logout,int members)throws Exception{seed();api.members=members;try(ActivityScenario<MainActivity>s=ActivityScenario.launch(MainActivity.class)){waitUi();menu(logout?"Đăng xuất":"Đổi hành trình");onView(withText(members==1?R.string.leave_warning_last:R.string.leave_warning_member)).check(matches(isDisplayed()));onView(withText(R.string.leave_continue)).perform(click());assertEquals(0,api.count("/leave"));onView(withText(R.string.leave_confirm)).perform(click());waitUi();assertTrue(store.journeyId().isEmpty());assertEquals(!logout,store.hasEmail());assertEquals(1,api.count("/leave"));}}
 @Test public void addBackDoesNotSubmit()throws Exception{seed();try(ActivityScenario<MainActivity>s=ActivityScenario.launch(MainActivity.class)){waitUi();onView(withId(R.id.fabQuickAction)).perform(click());onView(withId(R.id.btnAddKnot)).perform(click());onView(withId(R.id.etDescription)).perform(replaceText("Draft"),closeSoftKeyboard());onView(withId(R.id.btnBack)).perform(click());waitUi();onView(withId(R.id.tvJourneyCode)).check(matches(isDisplayed()));assertEquals(0,api.count("/knots"));}}
 @Test public void systemBackClosesAdd()throws Exception{seed();try(ActivityScenario<MainActivity>s=ActivityScenario.launch(MainActivity.class)){waitUi();onView(withId(R.id.fabQuickAction)).perform(click());onView(withId(R.id.btnAddKnot)).perform(click());androidx.test.espresso.Espresso.pressBack();waitUi();onView(withId(R.id.tvJourneyCode)).check(matches(isDisplayed()));assertEquals(0,api.count("/knots"));}}
 @Test public void addValidatesMissingImage(){checkValidation(null,"text","Bạn chưa chọn bức ảnh nào nè!");}
 @Test public void addValidatesBlankText(){checkValidation(Uri.parse("file:///unused"),"","Đừng quên viết vài dòng ký sự nhen!");}
 @Test public void addValidatesWhitespace(){checkValidation(Uri.parse("file:///unused"),"   ","Đừng quên viết vài dòng ký sự nhen!");}
 void checkValidation(Uri uri,String text,String expected){InstrumentationRegistry.getInstrumentation().runOnMainSync(()->{AddKnotViewModel vm=new AddKnotViewModel();vm.createKnot(store,uri,text,System.currentTimeMillis());assertEquals(expected,vm.getErrorMessage().getValue());assertEquals(Boolean.FALSE,vm.getIsLoading().getValue());});assertEquals(0,api.count("/knots"));}
 @Test public void datePickerCancelAndConfirm()throws Exception{try(ActivityScenario<AddKnotActivity>s=ActivityScenario.launch(AddKnotActivity.class)){onView(withId(R.id.btnDatePicker)).perform(scrollTo(),click());onView(withId(com.google.android.material.R.id.cancel_button)).perform(click());onView(withId(R.id.tvSelectedDate)).check(matches(withText("")));onView(withId(R.id.btnDatePicker)).perform(click());onView(withId(com.google.android.material.R.id.confirm_button)).perform(click());onView(withId(R.id.tvSelectedDate)).check(matches(not(withText(""))));}}
 @Test public void removeSelectedPhotoCancelAndConfirm()throws Exception{try(ActivityScenario<AddKnotActivity>s=ActivityScenario.launch(AddKnotActivity.class)){s.onActivity(a->{try{java.lang.reflect.Field f=AddKnotActivity.class.getDeclaredField("selectedImageUri");f.setAccessible(true);f.set(a,Uri.parse("file:///fixture"));}catch(Exception e){throw new RuntimeException(e);}});onView(withId(R.id.layoutImagePicker)).perform(scrollTo(),click());onView(withText("Hủy")).perform(click());onView(withId(R.id.layoutImagePicker)).perform(click());onView(withText("Gỡ ảnh")).perform(click());s.onActivity(a->{try{java.lang.reflect.Field f=AddKnotActivity.class.getDeclaredField("selectedImageUri");f.setAccessible(true);assertNull(f.get(a));}catch(Exception e){throw new RuntimeException(e);}});assertEquals(0,api.count("/knots"));}}
 @Test public void uploadReadPreviewAndCachedImage()throws Exception{seed();android.graphics.Bitmap b=android.graphics.Bitmap.createBitmap(40,60,android.graphics.Bitmap.Config.ARGB_8888);java.io.File file=new java.io.File(context.getCacheDir(),"fixture-upload.jpg");try(java.io.FileOutputStream out=new java.io.FileOutputStream(file)){b.compress(android.graphics.Bitmap.CompressFormat.JPEG,80,out);}b.recycle();store.addKnot(new com.taile.knot.data.model.Knot(java.util.UUID.randomUUID().toString(),"Fixture upload",Uri.fromFile(file).toString(),1770000000000L));assertEquals(1,store.knots().size());assertTrue(store.cachedKnots().get(0).getImageUrl().startsWith("file:"));try(ActivityScenario<MainActivity>s=ActivityScenario.launch(MainActivity.class)){waitUi();onView(withId(R.id.polaroidLeft)).perform(click());onView(withId(R.id.previewPhotoButton)).perform(click());onView(withText(containsString("Fixture upload"))).check(matches(isDisplayed()));onView(withId(R.id.previewClose)).perform(click());onView(withId(R.id.tvJourneyCode)).check(matches(isDisplayed()));}file.delete();}
 @Test public void emptyTimelineAddAndQuickAction()throws Exception{seed();try(ActivityScenario<MainActivity>s=ActivityScenario.launch(MainActivity.class)){waitUi();onView(withId(R.id.fabQuickAction)).perform(click());onView(withId(R.id.btnAddKnot)).perform(click());onView(withId(R.id.btnBack)).check(matches(isDisplayed()));onView(withId(R.id.btnBack)).perform(click());waitForTimeline();onView(withId(R.id.tvJourneyCode)).check(matches(isDisplayed()));}}
}
