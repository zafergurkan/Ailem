package tr.ailem.ev;

import android.content.Context;
import android.os.*;
import android.speech.tts.*;
import android.widget.Toast;
import java.util.Locale;

// Use a local Turkish voice only. Never hold up navigation or calling for speech.
final class Speech {
    private final Context context;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private TextToSpeech engine;
    private boolean ready,failed;
    private String waiting;
    private long since;
    private boolean test;
    private static final Locale TR=new Locale("tr","TR");
    Speech(Context c){context=c.getApplicationContext();}
    static boolean enabled(Context c){return c.getSharedPreferences("display",0).getBoolean("speech",true);}
    void say(String words){speak(words,false);}
    void speak(String words,boolean sample){
        if(!enabled(context)||PhoneService.liveCall()!=null)return;
        waiting=words;since=SystemClock.elapsedRealtime();test=sample;
        if(failed&&sample){close();failed=false;waiting=words;test=true;}
        if(failed)return;
        if(ready){play();return;}
        if(engine!=null)return;
        try{
            engine=new TextToSpeech(context,status->ui.post(()->configure(status)));
        }catch(RuntimeException e){unavailable();}
    }
    private void configure(int status){
        if(engine==null)return;
        try{
            if(status!=TextToSpeech.SUCCESS||engine.setLanguage(TR)<0){unavailable();return;}
            Voice selected=engine.getVoice();
            if(!usable(selected)){
                selected=null;
                for(Voice candidate:engine.getVoices())if(usable(candidate)){selected=candidate;break;}
                if(selected==null||engine.setVoice(selected)!=TextToSpeech.SUCCESS){unavailable();return;}
            }
            engine.setSpeechRate(.92f);ready=true;play();
        }catch(RuntimeException ex){unavailable();}
    }
    private boolean usable(Voice v){
        return v!=null&&"tr".equals(v.getLocale().getLanguage())&&!v.isNetworkConnectionRequired()
            &&(v.getFeatures()==null||!v.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED));
    }
    private void play(){
        String message=waiting;waiting=null;
        if(message==null||!enabled(context)||PhoneService.liveCall()!=null||(!test&&SystemClock.elapsedRealtime()-since>1800))return;
        try{
            if(engine.speak(message,TextToSpeech.QUEUE_FLUSH,null,"ailem-"+since)==TextToSpeech.ERROR)unavailable();
        }catch(RuntimeException ex){unavailable();}
    }
    private void unavailable(){
        failed=true;ready=false;waiting=null;
        if(test)Toast.makeText(context,"Türkçe ses bulunamadı. Telefonun metin okuma ayarlarından Türkçe ses indirin.",Toast.LENGTH_LONG).show();
    }
    void stop(){
        waiting=null;test=false;
        if(engine!=null)try{engine.stop();}catch(RuntimeException ignored){}
    }
    void close(){
        stop();ui.removeCallbacksAndMessages(null);
        if(engine!=null)try{engine.shutdown();}catch(RuntimeException ignored){}
        engine=null;ready=false;failed=false;
    }
    static String calling(Directory.Person p){
        String kin="";
        if(p.family==Family.SON)kin="Oğlun ";
        else if(p.family==Family.DAUGHTER)kin="Kızın ";
        else if(p.family==Family.GRANDCHILD)kin="Torunun ";
        else if(p.family==Family.DAUGHTER_IN_LAW)kin="Gelinin ";
        else if(p.family==Family.SON_IN_LAW)kin="Damadın ";
        if(p.name.equalsIgnoreCase(p.family.label))kin="";
        return kin+p.name+" aranıyor.";
    }
}
