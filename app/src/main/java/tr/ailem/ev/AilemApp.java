package tr.ailem.ev;

import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.os.Build;

public final class AilemApp extends Application {
    static final String AUTO="speakerAtStart";
    static boolean automatic(Context c){return c.getSharedPreferences("calls",0).getBoolean(AUTO,true);}
    static void automatic(Context c,boolean enabled){c.getSharedPreferences("calls",0).edit().putBoolean(AUTO,enabled).apply();}
    public void onCreate(){
        super.onCreate();
        SharedPreferences prefs=getSharedPreferences("calls",0);
        if(prefs.contains("quick"))prefs.edit().remove("quick").apply();
        watch(this);
    }
    static BroadcastReceiver watch(Context context){
        IntentFilter filter=new IntentFilter(Intent.ACTION_USER_PRESENT);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        BroadcastReceiver receiver=new BroadcastReceiver(){
            public void onReceive(Context c,Intent i){
                if(Intent.ACTION_SCREEN_OFF.equals(i.getAction())){
                    if(PhoneService.screen!=null)PhoneService.screen.cancelHold();
                    if(MainActivity.visible!=null)MainActivity.visible.firstPage();
                }else if(Intent.ACTION_USER_PRESENT.equals(i.getAction())){
                    if(PhoneService.liveCall()==null)goHome(c,false);
                }
            }
        };
        if(Build.VERSION.SDK_INT>=33)context.registerReceiver(receiver,filter,Context.RECEIVER_EXPORTED);
        else context.registerReceiver(receiver,filter);
        return receiver;
    }
    private static boolean isHome(Context c){
        if(Build.VERSION.SDK_INT>=29){
            android.app.role.RoleManager rm=c.getSystemService(android.app.role.RoleManager.class);
            if(rm!=null&&rm.isRoleAvailable(android.app.role.RoleManager.ROLE_HOME))return rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME);
        }
        Intent home=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME);
        ResolveInfo result=c.getPackageManager().resolveActivity(home,PackageManager.MATCH_DEFAULT_ONLY);
        return result!=null&&result.activityInfo!=null&&c.getPackageName().equals(result.activityInfo.packageName);
    }
    static void goHome(Context c,boolean afterCall){
        if(PhoneService.liveCall()!=null)return;
        MainActivity visible=MainActivity.visible;
        if(visible!=null&&visible.firstPage())return;
        if(!afterCall&&!isHome(c)&&Base.foreground==null)return;
        // Respect keyguard and Android's background activity launch policy.
        Intent i=new Intent(c,MainActivity.class).setAction(Intent.ACTION_MAIN)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if(isHome(c))i.addCategory(Intent.CATEGORY_HOME);
        try{c.startActivity(i);}catch(ActivityNotFoundException|SecurityException ignored){}
    }
}
