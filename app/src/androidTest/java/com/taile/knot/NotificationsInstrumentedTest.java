package com.taile.knot;
import android.content.Context;
import android.content.Intent;
import androidx.test.core.app.ActivityScenario;
import androidx.test.platform.app.InstrumentationRegistry;
import com.taile.knot.data.PrototypeStore;
import org.junit.*;
import static org.junit.Assert.*;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.matcher.ViewMatchers.*;
import static androidx.test.espresso.assertion.ViewAssertions.matches;

public class NotificationsInstrumentedTest {
 static UiFixture api;Context context;PrototypeStore store;
 @BeforeClass public static void start()throws Exception{api=new UiFixture();}
 @AfterClass public static void stop()throws Exception{api.close();}
 @Before public void setup()throws Exception{assertEquals("http://127.0.0.1:52829",BuildConfig.KNOT_API_URL);context=InstrumentationRegistry.getInstrumentation().getTargetContext();PushNotifications.prefs(context).edit().clear().commit();store=new PrototypeStore(context);store.leaveScreen();api.calls.clear();api.status=200;api.knots=new org.json.JSONArray();store.setEmail("test@example.invalid");store.createJourney();}
 @After public void cleanup(){PushNotifications.prefs(context).edit().clear().commit();store.leaveScreen();}
 @Test public void channelsHaveExpectedNames(){android.app.NotificationManager m=context.getSystemService(android.app.NotificationManager.class);for(String type:PushNotifications.TYPES)assertNotNull(m.getNotificationChannel(type));}
 @Test public void optInDefaultsOffAndInstallationPersists(){assertFalse(PushNotifications.enabled(context));String id=PushNotifications.installation(context);assertEquals(id,PushNotifications.installation(context));assertEquals(id,java.util.UUID.fromString(id).toString());}
 @Test public void intentRequiresSameJourneyAndNewKnot(){Intent i=new Intent().putExtra("type","newKnot").putExtra("eventId","fixture-event").putExtra("journeyId",api.jid);assertEquals("fixture-event",PushNotifications.clickEvent(i,store));i.putExtra("journeyId","different");assertNull(PushNotifications.clickEvent(i,store));i.putExtra("journeyId",api.jid).putExtra("type","general");assertNull(PushNotifications.clickEvent(i,store));}
 @Test public void leavingJourneyRejectsOldIntent(){Intent i=new Intent().putExtra("type","newKnot").putExtra("eventId","fixture-event").putExtra("journeyId",api.jid);store.leaveJourney();assertNull(PushNotifications.clickEvent(i,store));}
 @Test public void channelPreferencesAndJourneyFilter(){PushNotifications.prefs(context).edit().putBoolean("enabled",true).putBoolean("newKnot",true).putBoolean("remind",false).commit();assertTrue(PushNotifications.accepts(context,"newKnot",api.jid));assertFalse(PushNotifications.accepts(context,"newKnot","other"));assertFalse(PushNotifications.accepts(context,"remind",api.jid));}
 @Test public void notificationSettingsCancelDoesNotRegister()throws Exception{try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(MainActivity.class)){Thread.sleep(600);onView(withId(R.id.btnSettings)).perform(click());onView(withText("Thông báo")).perform(click());onView(withText("Nút thắt mới")).check(matches(isDisplayed()));onView(withText("Hủy")).perform(click());assertFalse(PushNotifications.enabled(context));assertEquals(0,api.count("/push/device"));}}
 @Test public void registrationAndRemovalUseFixtureOnly(){store.registerPush(PushNotifications.installation(context),"fixture-registration-token",true,false);store.unregisterPush(PushNotifications.installation(context));assertEquals(2,api.count("/push/device"));}
 @Test public void coldNotificationRefreshesBeforeScrolling()throws Exception{for(int n=0;n<8;n++)api.knots.put(new org.json.JSONObject().put("id",String.format("00000000-0000-4000-8000-%012d",n+2)).put("description","Fixture "+n).put("memoryDate",1770000000000L+n).put("imageUrl","http://127.0.0.1:52829/photo.jpg"));Intent intent=new Intent(context,MainActivity.class).putExtra("type","newKnot").putExtra("eventId","click-fixture").putExtra("journeyId",api.jid).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);try(ActivityScenario<MainActivity> scenario=ActivityScenario.launch(intent)){long end=System.currentTimeMillis()+8000;while(System.currentTimeMillis()<end&&!"click-fixture".equals(PushNotifications.prefs(context).getString("lastClick","")))Thread.sleep(100);InstrumentationRegistry.getInstrumentation().waitForIdleSync();scenario.onActivity(a->{androidx.recyclerview.widget.RecyclerView rv=a.findViewById(R.id.rvTimeline);androidx.recyclerview.widget.LinearLayoutManager lm=(androidx.recyclerview.widget.LinearLayoutManager)rv.getLayoutManager();assertEquals(rv.getAdapter().getItemCount()-1,lm.findLastVisibleItemPosition());});assertTrue(api.count(api.jid)>0);assertEquals("click-fixture",PushNotifications.prefs(context).getString("lastClick",""));}}
}
