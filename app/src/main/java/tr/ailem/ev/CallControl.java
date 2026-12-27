package tr.ailem.ev;

import android.content.Context;
import android.content.SharedPreferences;

/** Interaction settings for Ailem's own in-call controls. */
enum CallControl {
    ANSWER("Aç"), REJECT("Reddet"), END("Kapat"), SPEAKER("Hoparlör"),
    MUTE("Mikrofon"), KEYPAD("Tuşlar ve geri"), DIGIT("Tuş takımı"),
    SIM("Hat seçimi"), SWITCH("Arama değiştir");

    enum Mode {
        EASY("Kolay kullanım"), PROTECTED("Korumalı kullanım"), CUSTOM("Özel kullanım");
        final String title;
        Mode(String title){this.title=title;}
    }
    final String title;
    CallControl(String title){this.title=title;}
    static final int[] TIMES={0,1000,1500};
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("calls",0);}
    static Mode mode(Context c){
        String value=prefs(c).getString("mode","");
        for(Mode m:Mode.values())if(m.name().equals(value))return m;
        return Mode.EASY;
    }
    static boolean extras(Context c){
        Mode m=mode(c);
        return prefs(c).getBoolean("extras."+m.name(),m!=Mode.EASY);
    }
    static String describe(int ms){return ms==0?"Tek dokunuş":ms==1000?"1 saniye":"1,5 saniye";}
    int delay(Context c){
        Mode m=mode(c);
        if(m==Mode.PROTECTED)return 1500;
        int easy=this==REJECT?1000:0;
        if(m==Mode.CUSTOM){
            int value=prefs(c).getInt("delay."+name(),easy);
            for(int time:TIMES)if(value==time)return value;
        }
        return easy;
    }
}
