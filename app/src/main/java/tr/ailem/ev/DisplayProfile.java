package tr.ailem.ev;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.HapticFeedbackConstants;
import android.view.View;
import java.util.Locale;

enum DisplayProfile {
    STANDARD("Standart",8,0,1), LARGE("Büyük",6,4,2), XL("Çok büyük",4,8,3);
    final String title;
    final int capacity, boost, feedback;
    DisplayProfile(String title,int capacity,int boost,int feedback){
        this.title=title;this.capacity=capacity;this.boost=boost;this.feedback=feedback;
    }
    static SharedPreferences settings(Context c){return c.getSharedPreferences("display",0);}
    static DisplayProfile current(Context c){
        String value=settings(c).getString("profile","");
        for(DisplayProfile p:values())if(p.name().equals(value))return p;
        return STANDARD;
    }
    void apply(Context c){
        SharedPreferences.Editor editor=settings(c).edit().putString("profile",name()).remove("feedback");
        if(this!=STANDARD)editor.putBoolean("speech",true);
        editor.apply();
    }
    int gap(int base){return base+boost/2;}
    static int strength(Context c){
        int level=settings(c).getInt("feedback",current(c).feedback);
        return Math.max(0,Math.min(3,level));
    }
    static void vibrate(View view){
        int level=strength(view.getContext());
        if(level==0)return;
        view.performHapticFeedback(level==1?HapticFeedbackConstants.KEYBOARD_TAP:
            level==2?HapticFeedbackConstants.VIRTUAL_KEY:HapticFeedbackConstants.LONG_PRESS);
    }
    private static final Locale TR=new Locale("tr","TR");
    static String displayName(String raw){
        if(raw.length()<3||!raw.equals(raw.toUpperCase(TR)))return raw;
        StringBuilder text=new StringBuilder();
        for(String word:raw.trim().split("\\s+")){
            if(word.isEmpty())continue;
            if(text.length()>0)text.append(' ');
            int first=word.offsetByCodePoints(0,1);
            text.append(word.substring(0,first)).append(word.substring(first).toLowerCase(TR));
        }
        return text.toString();
    }
}
