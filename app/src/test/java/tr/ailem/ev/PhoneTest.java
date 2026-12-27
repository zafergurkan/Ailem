package tr.ailem.ev;

import android.app.*;
import android.view.*;
import android.telecom.*;
import android.content.*;
import android.net.Uri;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadow.api.Shadow;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk={23,28,35},shadows={PhoneTest.PhoneShadow.class},qualifiers="w360dp-h700dp-port-mdpi")
public class PhoneTest {
 @Implements(Call.class)
 public static class PhoneShadow {
    int state=Call.STATE_RINGING;
    int answered,rejected,ended;
    Call.Callback callback;
    @Implementation public int getState(){return state;}
    @Implementation public Call getParent(){return null;}
    @Implementation public Call.Details getDetails(){return null;}
    @Implementation public void registerCallback(Call.Callback cb){callback=cb;}
    @Implementation public void unregisterCallback(Call.Callback cb){callback=null;}
    @Implementation public void answer(int media){answered++;}
    @Implementation public void reject(boolean text,String sms){rejected++;}
    @Implementation public void disconnect(){ended++;}
 }
 @Test public void easyTouch(){
    var ctl=Robolectric.buildActivity(CallActivity.class,new Intent().putExtra("preview",true)).setup();
    CallActivity a=ctl.get();LauncherTest.advance(100);
    assertEquals(CallControl.Mode.EASY,CallControl.mode(a));
    View reject=LauncherTest.find(a,"Reddet");
    LauncherTest.touch(reject,MotionEvent.ACTION_DOWN,8);LauncherTest.advance(900);
    LauncherTest.touch(reject,MotionEvent.ACTION_UP,8);assertFalse(a.isFinishing());
    View answer=LauncherTest.find(a,"Aç");
    LauncherTest.touch(answer,MotionEvent.ACTION_DOWN,8);
    LauncherTest.touch(answer,MotionEvent.ACTION_MOVE,-5);
    LauncherTest.touch(answer,MotionEvent.ACTION_UP,8);LauncherTest.find(a,"Aç");
    LauncherTest.touch(answer,MotionEvent.ACTION_DOWN,8);LauncherTest.advance(60);
    LauncherTest.touch(answer,MotionEvent.ACTION_UP,8);
    assertNull(LauncherTest.lookup(a.root,"Tuşlar"));
    assertNull(LauncherTest.lookup(a.root,"Sessize al"));
    assertNull(LauncherTest.lookup(a.root,"Hoparlörü kapat"));
    LauncherTest.tap(a,"Kapat");assertFalse(a.isFinishing());
    LauncherTest.advance(900);
    View end=LauncherTest.find(a,"Kapat");LauncherTest.touch(end,MotionEvent.ACTION_DOWN,10);
    LauncherTest.touch(end,MotionEvent.ACTION_UP,10);assertTrue(a.isFinishing());
    ctl.pause().stop().destroy();
 }
 @Test public void customDelays(){
    var app=RuntimeEnvironment.getApplication();
    CallControl.prefs(app).edit().putString("mode","CUSTOM").putInt("delay.ANSWER",1000)
        .putInt("delay.REJECT",0).putInt("delay.END",1500).commit();
    var ctl=Robolectric.buildActivity(CallActivity.class,new Intent().putExtra("preview",true)).setup();
    CallActivity a=ctl.get();LauncherTest.advance(100);
    LauncherTest.tap(a,"Aç");LauncherTest.find(a,"Reddet");
    View answer=LauncherTest.find(a,"Aç");LauncherTest.touch(answer,MotionEvent.ACTION_DOWN,4);
    LauncherTest.advance(1010);LauncherTest.find(a,"Kapat");LauncherTest.advance(920);
    LauncherTest.tap(a,"Sessize al");LauncherTest.find(a,"Mikrofonu aç");
    LauncherTest.tap(a,"Kapat");assertFalse(a.isFinishing());
    LauncherTest.hold(a,"Kapat");assertTrue(a.isFinishing());
    ctl.pause().stop().destroy();
 }
 @Test public void guarded(){
    CallControl.prefs(RuntimeEnvironment.getApplication()).edit().putString("mode","PROTECTED").commit();
    var ctl=Robolectric.buildActivity(CallActivity.class,new Intent().putExtra("preview",true)).setup();
    CallActivity a=ctl.get();
    View t=LauncherTest.find(a,"Aç");
    LauncherTest.advance(55);
    long press=android.os.SystemClock.uptimeMillis();
    LauncherTest.touch(t,MotionEvent.ACTION_DOWN,4);LauncherTest.advance(1400);
    LauncherTest.advance(1499-(int)(android.os.SystemClock.uptimeMillis()-press));
    assertEquals(1499,android.os.SystemClock.uptimeMillis()-press);
    LauncherTest.touch(t,MotionEvent.ACTION_UP,4);LauncherTest.advance(200);
    LauncherTest.find(a,"Reddet");
    LauncherTest.touch(t,MotionEvent.ACTION_DOWN,4);LauncherTest.advance(1050);
    LauncherTest.touch(t,MotionEvent.ACTION_MOVE,-5);LauncherTest.advance(3040);LauncherTest.find(a,"Aç");
    LauncherTest.touch(t,MotionEvent.ACTION_DOWN,4);LauncherTest.advance(200);
    a.onWindowFocusChanged(false);LauncherTest.advance(3100);LauncherTest.find(a,"Aç");
    a.onWindowFocusChanged(true);LauncherTest.hold(a,"Aç");LauncherTest.find(a,"Hoparlörü kapat");
    LauncherTest.advance(900);LauncherTest.hold(a,"Hoparlörü kapat");LauncherTest.find(a,"Hoparlörü aç");
    LauncherTest.hold(a,"Kapat");assertTrue(a.isFinishing());ctl.pause().stop().destroy();
 }
 @Test public void speaker(){
    var app=RuntimeEnvironment.getApplication();assertTrue(AilemApp.automatic(app));
    var ctl=Robolectric.buildService(PhoneService.class).create();PhoneService s=ctl.get();
    Call call=Shadow.newInstanceOf(Call.class);PhoneShadow data=Shadow.extract(call);
    data.state=Call.STATE_DIALING;s.onCallAdded(call);
    assertEquals(CallAudioState.ROUTE_SPEAKER,s.getCallAudioState().getRoute());
    s.manualSpeaker(false);data.state=Call.STATE_ACTIVE;data.callback.onStateChanged(call,data.state);LauncherTest.advance(1000);
    assertNotEquals(CallAudioState.ROUTE_SPEAKER,s.getCallAudioState().getRoute());
    s.onCallRemoved(call);assertEquals(MainActivity.class.getName(),Shadows.shadowOf(app).peekNextStartedActivity().getComponent().getClassName());
    AilemApp.automatic(app,false);s.onCallAdded(call);LauncherTest.advance(710);
    assertNotEquals(CallAudioState.ROUTE_SPEAKER,s.getCallAudioState().getRoute());
    s.onCallRemoved(call);AilemApp.automatic(app,true);data.state=Call.STATE_RINGING;s.onCallAdded(call);
    assertNotEquals(CallAudioState.ROUTE_SPEAKER,s.getCallAudioState().getRoute());
    data.state=Call.STATE_ACTIVE;data.callback.onStateChanged(call,data.state);
    assertEquals(CallAudioState.ROUTE_SPEAKER,s.getCallAudioState().getRoute());
    s.onCallRemoved(call);ctl.destroy();
 }
 @Test public void match(){
    Directory.Person p=new Directory.Person(1,"Mehmet Ali","+905551234567",null);
    Directory.Person[] list={null,p};
    Uri u=Uri.fromParts("tel","0555 123 45 67",null);
    assertSame(p,PhoneService.caller(list,u,TelecomManager.PRESENTATION_ALLOWED));
    assertEquals("0544 123 45 67",PhoneService.caller(list,Uri.parse("tel:+905441234567"),TelecomManager.PRESENTATION_ALLOWED).name);
    assertEquals("Gizli numara",PhoneService.caller(list,u,TelecomManager.PRESENTATION_RESTRICTED).name);
    assertEquals(-1,PhoneService.caller(list,Uri.parse("tel:0123456"),TelecomManager.PRESENTATION_ALLOWED).slot);
    assertEquals(-1,PhoneService.caller(list,null,TelecomManager.PRESENTATION_UNKNOWN).slot);
 }
 @Test public void simulation(){
    var app=RuntimeEnvironment.getApplication();
    Shadows.shadowOf(app).grantPermissions("android.permission.POST_NOTIFICATIONS");
    var service=Robolectric.buildService(PhoneService.class).create();
    PhoneService s=service.get();
    Call c=Shadow.newInstanceOf(Call.class);
    PhoneShadow data=Shadow.extract(c);
    s.onCallAdded(c);
    assertSame(c,s.top());
    var notifications=Shadows.shadowOf(app.getSystemService(NotificationManager.class));
    assertEquals(1,notifications.size());
    assertNotNull(notifications.getNotification(270).fullScreenIntent);
    var ui=Robolectric.buildActivity(CallActivity.class).setup();
    CallActivity a=ui.get();LauncherTest.find(a,"Bilinmeyen numara");
    LauncherTest.tap(a,"Aç");assertEquals(1,data.answered);assertEquals(0,data.rejected);
    data.state=Call.STATE_ACTIVE;data.callback.onStateChanged(c,data.state);
    assertNull(notifications.getNotification(270).fullScreenIntent);
    LauncherTest.tap(a,"Kapat");assertEquals(0,data.ended);
    LauncherTest.advance(950);
    Call next=Shadow.newInstanceOf(Call.class);PhoneShadow waiter=Shadow.extract(next);
    s.onCallAdded(next);assertSame(next,s.top());LauncherTest.find(a,"İkinci arama");
    s.act(c,"end");assertEquals(0,data.ended);
    LauncherTest.hold(a,"Reddet");assertEquals(1,waiter.rejected);
    s.onCallRemoved(next);assertSame(c,s.top());LauncherTest.advance(900);
    LauncherTest.hold(a,"Kapat");assertEquals(1,data.ended);
    data.state=Call.STATE_DISCONNECTED;data.callback.onStateChanged(c,data.state);
    assertTrue(a.isFinishing());assertEquals(0,notifications.size());
    s.onCallRemoved(c);
    ui.pause().stop().destroy();service.destroy();
    assertNull(PhoneService.current);
 }
 @Test public void trial(){
    var ctl=Robolectric.buildActivity(CallActivity.class,new Intent().putExtra("preview",true)).setup();
    CallActivity a=ctl.get();
    LauncherTest.advance(80);
    LauncherTest.touch(LauncherTest.find(a,"Reddet"),MotionEvent.ACTION_DOWN,10);
    LauncherTest.advance(1010);assertTrue(a.isFinishing());ctl.pause().stop().destroy();
 }
}
