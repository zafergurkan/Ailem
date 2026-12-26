package tr.ailem.ev;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.telecom.*;

import android.widget.Toast;
import java.util.*;
import tr.ailem.ev.Directory.Person;

public final class PhoneService extends InCallService {
    static PhoneService current;
    static CallActivity screen;
    private static final String RING="ailem.in",TALK="ailem.talk";
    private static final int NOTICE=270;

    final LinkedHashSet<Call> lines=new LinkedHashSet<>();
    private Directory book;
    private Call last;
    private int lastState=-1;
    boolean speaker;
    int routes;
    boolean muted;
    private boolean session,manual;
    private int requestId;
    private List<CallEndpoint> endpoints;
    private final HashSet<Call> started=new HashSet<>(),connected=new HashSet<>();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Call.Callback listener=new Call.Callback(){
        public void onStateChanged(Call c,int state){refresh();}
        public void onDetailsChanged(Call c,Call.Details details){refresh();}
        public void onChildrenChanged(Call c,List<Call> kids){refresh();}
        public void onParentChanged(Call c,Call parent){refresh();}
        public void onCallDestroyed(Call c){remove(c);}
    };
    public void onCreate(){
        super.onCreate();current=this;
        book=new Directory(this);
        if(Build.VERSION.SDK_INT>=26){
            NotificationManager nm=getSystemService(NotificationManager.class);
            NotificationChannel ringing=new NotificationChannel(RING,"Gelen aramalar",NotificationManager.IMPORTANCE_HIGH);
            ringing.setSound(null,null);ringing.enableVibration(false);ringing.setShowBadge(false);
            NotificationChannel talking=new NotificationChannel(TALK,"Devam eden görüşme",NotificationManager.IMPORTANCE_LOW);
            talking.setSound(null,null);talking.setShowBadge(false);
            nm.createNotificationChannel(ringing);nm.createNotificationChannel(talking);
        }
    }
    static boolean notificationsOn(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(nm==null)return false;
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return false;
        if(Build.VERSION.SDK_INT>=24&&!nm.areNotificationsEnabled())return false;
        if(Build.VERSION.SDK_INT>=26){
            NotificationChannel ch=nm.getNotificationChannel(RING);
            if(ch!=null&&ch.getImportance()<NotificationManager.IMPORTANCE_HIGH)return false;
        }
        return true;
    }
    public void onCallAdded(Call c){
        super.onCallAdded(c);
        current=this;
        if(lines.add(c))c.registerCallback(listener);
        CallAudioState audio=getCallAudioState();if(audio!=null)audioState(audio);
        refresh();
    }
    public void onCallRemoved(Call c){remove(c);super.onCallRemoved(c);}
    private void remove(Call c){if(lines.remove(c)){c.unregisterCallback(listener);refresh();}}
    private void sessionEnd(){
        if(!session)return;
        session=false;manual=false;requestId++;
        started.clear();connected.clear();handler.removeCallbacksAndMessages(null);
        AilemApp.goHome(screen!=null?screen:this,true);
    }
    public void onDestroy(){
        for(Call c:lines)c.unregisterCallback(listener);
        lines.clear();
        if(current==this){current=null;sessionEnd();cancelNotice();if(screen!=null)screen.ended();}
        if(book!=null)book.close();
        super.onDestroy();
    }
    public void onBringToForeground(boolean keyboard){
        if(top()!=null)open(this,keyboard);
    }
    public void onCallAudioStateChanged(CallAudioState audio){
        super.onCallAudioStateChanged(audio);
        if(audio!=null)audioState(audio);
        if(screen!=null)screen.audioChanged();
    }
    private void audioState(CallAudioState a){
        speaker=a.getRoute()==CallAudioState.ROUTE_SPEAKER;routes=a.getSupportedRouteMask();muted=a.isMuted();
    }
    public void onAvailableCallEndpointsChanged(List<CallEndpoint> list){
        endpoints=new ArrayList<>(list);
    }
    private void speakerOnStart(Call c,int state){
        if(manual||!AilemApp.automatic(this))return;
        boolean active=state==Call.STATE_ACTIVE;
        if(!active&&state!=Call.STATE_DIALING&&state!=Call.STATE_CONNECTING)return;
        boolean first=started.add(c);
        boolean justConnected=active&&connected.add(c);
        if(!first&&!justConnected)return;
        int token=++requestId;
        if(!speaker)requestRoute(true,token);
        // The audio stream may not be ready during dialing. Retry only at startup.
        handler.postDelayed(()->{
            if(current==this&&session&&top()==c&&!manual&&token==requestId&&!speaker&&AilemApp.automatic(this)){
                int now=c.getState();
                if(now==Call.STATE_ACTIVE||now==Call.STATE_DIALING||now==Call.STATE_CONNECTING)requestRoute(true,token);
            }
        },650);
    }
    void manualSpeaker(boolean loud){
        manual=true;int token=++requestId;requestRoute(loud,token);
    }
    private void requestRoute(boolean loud,int token){
        try{
            if(Build.VERSION.SDK_INT>=34&&AudioEndpoints.route(this,endpoints,loud,token))return;
        }catch(RuntimeException ignored){}
        routeFailure(token,loud);
    }
    void routeFailure(int token,boolean loud){
        if(token!=requestId||current!=this||!session||top()==null||ringing(top()))return;
        int route=loud?CallAudioState.ROUTE_SPEAKER:CallAudioState.ROUTE_WIRED_OR_EARPIECE;
        if(!loud&&(routes&route)==0&&(routes&CallAudioState.ROUTE_BLUETOOTH)!=0)route=CallAudioState.ROUTE_BLUETOOTH;
        try{setAudioRoute(route);}
        catch(RuntimeException ignored){if(manual)Toast.makeText(this,"Ses çıkışı değiştirilemedi.",Toast.LENGTH_SHORT).show();}
    }
    static Call liveCall(){return current==null?null:current.top();}
    static int rank(int state){
        switch(state){
            case Call.STATE_DISCONNECTED:case Call.STATE_DISCONNECTING:return 0;
            case Call.STATE_RINGING:case Call.STATE_SIMULATED_RINGING:return 9;
            case Call.STATE_SELECT_PHONE_ACCOUNT:return 8;
            case Call.STATE_DIALING:case Call.STATE_CONNECTING:case Call.STATE_PULLING_CALL:return 7;
            case Call.STATE_ACTIVE:return 6;
            case Call.STATE_HOLDING:return 4;
            default:return 1;
        }
    }
    static boolean ringing(Call c){return c!=null&&rank(c.getState())==9;}
    Call top(){
        Call best=null;int score=0;
        for(Call c:lines){
            if(c.getParent()!=null&&lines.contains(c.getParent()))continue;
            int r=rank(c.getState());if(r>score){score=r;best=c;}
        }
        return best;
    }
    Call other(Call c){
        for(Call b:lines)if(b!=c&&b.getParent()==null&&rank(b.getState())>0)return b;
        return null;
    }
    static Person caller(Person[] family,Uri handle,int presentation){
        if(presentation==TelecomManager.PRESENTATION_RESTRICTED)return new Person(-1,"Gizli numara","",null);
        if(presentation!=TelecomManager.PRESENTATION_ALLOWED||handle==null||!"tel".equals(handle.getScheme()))
            return new Person(-1,"Bilinmeyen numara","",null);
        String raw=handle.getSchemeSpecificPart();
        if(raw==null||raw.trim().isEmpty())return new Person(-1,"Bilinmeyen numara","",null);
        String phone=Directory.normalize(raw);
        if(phone!=null)for(Person p:family)if(p!=null&&phone.equals(p.phone))return p;
        String shown=raw;
        if(phone!=null&&phone.startsWith("+90")&&phone.length()==13)
            shown="0"+phone.substring(3,6)+" "+phone.substring(6,9)+" "+phone.substring(9,11)+" "+phone.substring(11);
        return new Person(-1,shown,raw,null);
    }
    Person identity(Call c){
        Call.Details d=c.getDetails();
        if(d==null)return new Person(-1,"Bilinmeyen numara","",null);
        if(d.hasProperty(Call.Details.PROPERTY_CONFERENCE))return new Person(-1,"Grup görüşmesi","",null);
        Uri h=d.getHandle();int visibility=d.getHandlePresentation();
        if(h!=null&&visibility==TelecomManager.PRESENTATION_ALLOWED&&"tel".equals(h.getScheme())&&h.getSchemeSpecificPart()!=null){
            String number=Directory.normalize(h.getSchemeSpecificPart());
            if(number!=null)try{Person found=book.byPhone(number);if(found!=null)return found;}catch(RuntimeException ignored){}
        }
        return caller(new Person[0],h,visibility);
    }
    private void refresh(){
        if(current!=this)return;
        Call c=top();int state=c==null?-1:c.getState();
        boolean changed=last!=c||lastState!=state;
        boolean first=last!=c;
        last=c;lastState=state;
        if(c==null){
            cancelNotice();
            sessionEnd();
            if(screen!=null)screen.ended();
        }else{
            session=true;
            speakerOnStart(c,state);
            boolean posted=notifyCall(c);
            if(screen!=null)screen.render();
            boolean incoming=ringing(c);
            boolean foreground=MainActivity.visible!=null;
            if(changed&&screen==null&&((incoming&&(foreground||!posted||!notificationsOn(this)))||
                    (!incoming&&(first||state==Call.STATE_SELECT_PHONE_ACCOUNT||state==Call.STATE_ACTIVE))))open(this);
        }
        if(changed&&MainActivity.visible!=null)MainActivity.visible.onPhoneEvent();
    }
    private static Intent intent(Context ctx){
        return new Intent(ctx,CallActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_NO_USER_ACTION);
    }
    static void open(Context c){open(c,false);}
    private static void open(Context c,boolean keypad){
        try{c.startActivity(intent(c).putExtra("keypad",keypad));}
        catch(RuntimeException ex){Toast.makeText(c,"Görüşmeye dönmek için arama bildirimine dokunun.",Toast.LENGTH_LONG).show();}
    }
    void act(Call c,String action){
        if(c==null||!lines.contains(c)||c!=top())return;
        try{
            if(ringing(c)){
                if("answer".equals(action)){c.answer(VideoProfile.STATE_AUDIO_ONLY);if(screen==null)open(this);}
                if("reject".equals(action))c.reject(false,null);
            }else if("end".equals(action))c.disconnect();
        }catch(RuntimeException e){Toast.makeText(this,"İşlem yapılamadı. Tekrar deneyin.",Toast.LENGTH_SHORT).show();}
    }
    private void cancelNotice(){getSystemService(NotificationManager.class).cancel(NOTICE);}
    private boolean notifyCall(Call c){
        boolean incoming=ringing(c);
        try{
            Person person=identity(c);
            String name=person.name;
            if(person.slot>=0&&!name.equalsIgnoreCase(person.family.label))name+=" • "+person.family.label;
            int icon=incoming?android.R.drawable.sym_call_incoming:android.R.drawable.sym_call_outgoing;
            PendingIntent show=PendingIntent.getActivity(this,0,intent(this),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);

            Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,incoming?RING:TALK):new Notification.Builder(this);
            b.setSmallIcon(icon).setContentTitle(name).setContentText(incoming?"Sizi arıyor":"Görüşmeye dön")
                .setOngoing(true).setOnlyAlertOnce(true).setContentIntent(show).setCategory(Notification.CATEGORY_CALL)
                .setVisibility(Notification.VISIBILITY_PRIVATE).setPriority(incoming?Notification.PRIORITY_MAX:Notification.PRIORITY_DEFAULT);
            if(incoming)b.setFullScreenIntent(show,true);
            // Notification actions open the guarded controls instead of acting on a tap.
            b.addAction(android.R.drawable.sym_action_call,"Arama ekranına git",show);
            getSystemService(NotificationManager.class).notify(NOTICE,b.build());return true;
        }catch(RuntimeException e){return false;}
    }
}
