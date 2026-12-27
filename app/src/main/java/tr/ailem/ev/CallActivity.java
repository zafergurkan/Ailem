package tr.ailem.ev;

import android.content.*;
import android.os.*;
import android.telecom.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import tr.ailem.ev.Directory.Person;

public final class CallActivity extends Base implements HoldButton.Host {
    private static final int GREEN=0xff006338;
    private boolean preview,demoTalking,keypad,demoSpeaker,demoMuted;
    private long demoStart,guard;
    private Call displayed;
    private TextView speaker,mic,instruction;
    private HoldButton held;
    private String hint;
    private int drawnState=-1;
    private boolean resumed;
    protected void onResume(){super.onResume();resumed=true;}
    protected void onPause(){resumed=false;cancelHold();super.onPause();}
    public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(!focus)cancelHold();}
    void cancelHold(){if(held!=null)held.cancel();}
    public boolean startHold(HoldButton b){
        if(!resumed||isFinishing()||held!=null||SystemClock.elapsedRealtime()<guard)return false;
        held=b;return true;
    }
    public boolean canFinish(HoldButton b){
        return held==b&&resumed&&!isFinishing()&&(preview?PhoneService.liveCall()==null:
            displayed!=null&&displayed==PhoneService.liveCall()&&drawnState==displayed.getState());
    }
    public void progress(int halves){
        String label=halves==3?"1,5 saniye basılı tut":halves==2?"1 saniye basılı tut":"Biraz daha tut";
        if(instruction!=null&&!label.contentEquals(instruction.getText()))instruction.setText(label);
    }
    public void release(HoldButton b){
        if(held==b){held=null;if(instruction!=null)instruction.setText(hint);}
    }
    private HoldButton hold(CallControl control,String s,int bg,int fg,int font,View.OnClickListener action){
        HoldButton b=new HoldButton(this,control,s,bg,fg,font,action);
        if(control==CallControl.ANSWER||control==CallControl.REJECT||control==CallControl.END){
            boolean answer=control==CallControl.ANSWER;
            Symbol.mark(this,b,answer?Symbol.Icon.PHONE:Symbol.Icon.END,fg,answer?44:35);
            int pad=dp(15);b.setPadding(pad,dp(3),pad,dp(5));
        }
        return b;
    }
    private PowerManager.WakeLock sensor;
    private final Handler tones=new Handler(Looper.getMainLooper());
    private Call tone;
    private Runnable stopTone=()->{if(tone!=null){tone.stopDtmfTone();tone=null;}};
    private void update(Intent i){
        preview=i.getBooleanExtra("preview",false)&&PhoneService.liveCall()==null;
        keypad=i.getBooleanExtra("keypad",false);
        if(!preview){
            if(Build.VERSION.SDK_INT>=27){setShowWhenLocked(true);setTurnScreenOn(true);}
            else getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED|WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
    }
    protected void onCreate(Bundle b){
        super.onCreate(b);update(getIntent());
        PowerManager pm=getSystemService(PowerManager.class);
        if(pm!=null&&pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)){
            sensor=pm.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK,"Ailem:Call");sensor.setReferenceCounted(false);
        }
    }
    protected void onNewIntent(Intent i){
        super.onNewIntent(i);setIntent(i);update(i);render();
    }
    protected void onStart(){super.onStart();PhoneService.screen=this;render();}
    protected void onStop(){
        if(PhoneService.screen==this)PhoneService.screen=null;
        proximity(false);tones.removeCallbacks(stopTone);stopTone.run();super.onStop();
    }
    protected void onDestroy(){proximity(false);super.onDestroy();}
    private void proximity(boolean enabled){
        if(sensor==null)return;
        try{
            if(enabled&&!sensor.isHeld())sensor.acquire();
            else if(!enabled&&sensor.isHeld())sensor.release();
        }catch(RuntimeException ignored){}
    }
    void ended(){if(!preview){cancelHold();proximity(false);finish();}}
    private Person sample(){
        Person p=store.first();if(p!=null)return p;
        return new Person(0,"Zafer","",null);
    }
    void render(){
        if(isFinishing()||isDestroyed())return;
        PhoneService service=PhoneService.current;
        Call c=PhoneService.liveCall();
        if(c!=null&&preview){preview=false;update(new Intent());}
        if(!preview&&c==null){ended();return;}
        if(held!=null&&displayed!=null&&displayed==c&&drawnState==c.getState())return;
        cancelHold();
        if(displayed!=c){if(displayed!=null)keypad=false;displayed=c;}
        boolean ringing=preview?!demoTalking:PhoneService.ringing(c);
        int state=preview?(ringing?Call.STATE_RINGING:Call.STATE_ACTIVE):c.getState();
        drawnState=state;
        boolean active=state==Call.STATE_ACTIVE;
        boolean selecting=state==Call.STATE_SELECT_PHONE_ACCOUNT;
        if(!active)keypad=false;
        Person who=preview?sample():service.identity(c);
        root.removeAllViews();speaker=null;mic=null;
        LinearLayout box=column();box.setPadding(dp(12),dp(10),dp(12),dp(13));root.addView(box,size(W,W));
        int height=getResources().getConfiguration().screenHeightDp;
        boolean small=height<620;
        if(preview){
            TextView demo=label("DENEME  •  Gerçek arama yok",17,MUTED);fit(demo,18);
            box.addView(demo,size(W,dp(30)));
        }
        boolean extras=CallControl.extras(this)||keypad;
        int answer=CallControl.ANSWER.delay(this),reject=CallControl.REJECT.delay(this);
        int end=CallControl.END.delay(this);
        boolean same=answer==reject;
        if(ringing){
            if(same)hint=answer==0?"":CallControl.describe(answer)+" basılı tut";
            else if(answer==0)hint="Reddetmek için "+CallControl.describe(reject)+" basılı tut";
            else hint="Aç • "+CallControl.describe(answer)+"     Reddet • "+CallControl.describe(reject);
        }else if(CallControl.mode(this)==CallControl.Mode.PROTECTED)hint="1,5 saniye basılı tut";
        else hint=end==0?"":"Kapatmak için "+CallControl.describe(end)+" basılı tut";
        instruction=bigName(hint,-1,23);instruction.setTextColor(YELLOW);
        if(ringing||selecting)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        Call second=preview?null:service.other(c);
        if(ringing){
            TextView title=label(second==null?"Sizi arıyor":"İkinci arama",36,YELLOW);fit(title,38);
            box.addView(title,size(W,dp(small?50:70)));
            identity(box,who);
            if(same&&!hint.isEmpty())box.addView(instruction,size(W,dp(small?35:44)));
            else space(box,10);
            box.addView(hold(CallControl.ANSWER,"Aç",GREEN,WHITE,51,v->{
                guard=SystemClock.elapsedRealtime()+850;
                if(preview){demoTalking=true;demoSpeaker=AilemApp.automatic(this);demoStart=SystemClock.elapsedRealtime();render();}
                else service.act(c,"answer");
            }),size(W,dp(small?86:114)));
            if(!same)box.addView(instruction,size(W,dp(small?39:48)));
            else space(box,14);
            box.addView(hold(CallControl.REJECT,"Reddet",RED,WHITE,44,v->{guard=SystemClock.elapsedRealtime()+650;if(preview)finish();else service.act(c,"reject");}),size(W,dp(small?63:78)));
        }else{
            if(active){
                Chronometer elapsed=new Chronometer(this);
                elapsed.setTextColor(YELLOW);elapsed.setGravity(Gravity.CENTER);elapsed.setTextSize(27);
                long start=c!=null&&c.getDetails()!=null?c.getDetails().getConnectTimeMillis():0;
                elapsed.setBase(preview?demoStart:SystemClock.elapsedRealtime()-(start<=0?0:Math.max(0,System.currentTimeMillis()-start)));
                elapsed.start();box.addView(elapsed,size(W,dp(small?40:54)));
            }else{
                String text=selecting?"Hat seçin":state==Call.STATE_HOLDING?"Beklemede":"Aranıyor";
                TextView status=label(text,32,YELLOW);fit(status,32);box.addView(status,size(W,dp(55)));
            }
            if(!hint.isEmpty())box.addView(instruction,size(W,dp(small?34:41)));
            if(keypad){
                TextView title=label(who.name,25,WHITE);fit(title,28);box.addView(title,size(W,dp(40)));
                keypad(box,c);
            }else{
                identity(box,who);space(box,10);
                if(selecting)sim(box,c);
                if(extras&&(active||state==Call.STATE_DIALING||state==Call.STATE_CONNECTING)){
                    speaker=hold(CallControl.SPEAKER,"Hoparlör",DARK,WHITE,28,v->{
                        if(preview)demoSpeaker=!demoSpeaker;
                        else{
                            service.manualSpeaker(!service.speaker);
                        }
                        audioChanged();
                    });
                    box.addView(speaker,size(W,dp(small?53:70)));space(box,9);
                }
                if(state==Call.STATE_HOLDING||second!=null&&second.getState()==Call.STATE_HOLDING){
                    Call target=state==Call.STATE_HOLDING?c:second;
                    String s=state==Call.STATE_HOLDING?"Devam et":"Geç • "+service.identity(target).name;
                    box.addView(hold(CallControl.SWITCH,s,DARK,WHITE,24,v->target.unhold()),size(W,dp(54)));space(box,9);
                }
            }
            if(active&&(extras||(preview?demoMuted:service.muted))){
                LinearLayout line=row();box.addView(line,size(W,dp(small?50:62)));
                mic=hold(CallControl.MUTE,"Mikrofon",DARK,WHITE,21,v->{
                    if(preview)demoMuted=!demoMuted;else service.setMuted(!service.muted);
                    audioChanged();
                });
                line.addView(mic,wide());
                if(extras){
                    space(line,10);
                    line.addView(hold(CallControl.KEYPAD,keypad?"Geri":"Tuşlar",DARK,WHITE,23,v->{keypad=!keypad;render();}),wide());
                }
                space(box,11);
            }
            box.addView(hold(CallControl.END,"Kapat",RED,WHITE,42,v->{
                if(SystemClock.elapsedRealtime()<guard)return;
                guard=SystemClock.elapsedRealtime()+650;
                if(preview)finish();else service.act(c,"end");
            }),size(W,dp(extras?(small?72:94):(small?88:112))));
        }
        audioChanged();
    }
    private void sim(LinearLayout box,Call c){
        Call.Details d=c.getDetails();Bundle extra=d==null?null:d.getIntentExtras();
        ArrayList<PhoneAccountHandle> accounts=extra==null?null:extra.getParcelableArrayList(android.telecom.Call.AVAILABLE_PHONE_ACCOUNTS);
        if(accounts==null||accounts.isEmpty()){
            extra=d==null?null:d.getExtras();
            accounts=extra==null?null:extra.getParcelableArrayList(android.telecom.Call.AVAILABLE_PHONE_ACCOUNTS);
        }
        if(accounts==null||accounts.isEmpty()){
            box.addView(label("Telefon ayarlarından arama hattı seçin.",17,WHITE),size(W,H));return;
        }
        int i=0;
        for(PhoneAccountHandle h:accounts){
            String label="SIM "+(++i);
            try{PhoneAccount a=getSystemService(TelecomManager.class).getPhoneAccount(h);
                if(a!=null&&a.getLabel()!=null)label=label+" • "+a.getLabel();}catch(RuntimeException ignored){}
            box.addView(hold(CallControl.SIM,label,DARK,WHITE,23,v->c.phoneAccountSelected(h,false)),size(W,dp(60)));space(box,8);
        }
    }
    void audioChanged(){
        PhoneService s=PhoneService.current;
        if(!preview&&s==null){proximity(false);return;}
        boolean loud=preview?demoSpeaker:s.speaker;
        boolean silent=preview?demoMuted:s.muted;
        if(displayed!=null&&drawnState==Call.STATE_ACTIVE&&!keypad&&!CallControl.extras(this)&&silent!=(mic!=null)){
            cancelHold();render();return;
        }
        if(held!=null&&(held==speaker||held==mic)){
            String current=held==speaker?(loud?"Hoparlörü kapat":"Hoparlörü aç"):(silent?"Mikrofonu aç":"Sessize al");
            if(!current.contentEquals(held.getText()))cancelHold();
        }
        if(speaker!=null){
            speaker.setText(loud?"Hoparlörü kapat":"Hoparlörü aç");
            speaker.setBackground(shape(loud?GREEN:DARK,0,15));
        }
        if(mic!=null){
            mic.setText(silent?"Mikrofonu aç":"Sessize al");
            mic.setBackground(shape(silent?RED:DARK,0,15));
        }
        proximity(!preview&&displayed!=null&&displayed.getState()==Call.STATE_ACTIVE&&!loud&&!keypad&&
          s.getCallAudioState()!=null&&s.getCallAudioState().getRoute()==CallAudioState.ROUTE_EARPIECE);
    }
    private void keypad(LinearLayout box,Call c){
        String keys="123456789*0#";
        for(int row=0;row<4;row++){
            LinearLayout line=row();box.addView(line,tall());
            for(int j=0;j<3;j++){
                if(j>0)space(line,8);
                char digit=keys.charAt(row*3+j);
                line.addView(hold(CallControl.DIGIT,String.valueOf(digit),DARK,WHITE,33,v->{
                    if(preview||c==null||c!=PhoneService.liveCall())return;
                    tones.removeCallbacks(stopTone);stopTone.run();tone=c;c.playDtmfTone(digit);tones.postDelayed(stopTone,160);
                }),wide());
            }
            space(box,8);
        }
    }
    public boolean dispatchTouchEvent(MotionEvent e){
        if(e.getActionMasked()==MotionEvent.ACTION_POINTER_DOWN){cancelHold();return true;}
        if(e.getActionMasked()==MotionEvent.ACTION_DOWN&&SystemClock.elapsedRealtime()<guard)return true;
        return super.dispatchTouchEvent(e);
    }
    public void onBackPressed(){if(keypad){keypad=false;render();}else finish();}
}
