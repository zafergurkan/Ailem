package tr.ailem.ev;

import android.os.Bundle;
import android.view.*;
import android.widget.*;
import android.net.Uri;
import android.content.Intent;

public final class DialActivity extends Base {
    private static final int GREEN=0xff03623c;
    private String value="";
    private TextView digits;
    protected void onCreate(Bundle saved){
        super.onCreate(saved);
        Uri u=getIntent().getData();
        if(saved!=null)value=saved.getString("digits","");
        else if(u!=null&&"tel".equals(u.getScheme())){
            String s=u.getSchemeSpecificPart();
            if(s!=null&&s.matches("[0-9+*#() .-]{1,48}"))value=s.replaceAll("[() .-]","");
        }
        LinearLayout box=column();box.setPadding(dp(12),dp(6),dp(12),dp(12));root.addView(box,size(W,W));
        LinearLayout head=row();box.addView(head,size(W,dp(56)));
        head.addView(button("← Geri",DARK,WHITE,22,v->finish()),wide());space(head,10);
        TextView del=button("Sil",DARK,WHITE,22,v->{if(!value.isEmpty()){value=value.substring(0,value.length()-1);update();}});
        del.setOnLongClickListener(v->{value="";update();return true;});head.addView(del,wide());
        digits=label("",36,WHITE);fit(digits,40);box.addView(digits,tall());update();
        String keys="123456789*0#";
        for(int r=0;r<4;r++){
            LinearLayout line=row();box.addView(line,tall());
            for(int j=0;j<3;j++){
                if(j!=0)space(line,10);String k=keys.substring(r*3+j,r*3+j+1);
                TextView t=button(k,DARK,WHITE,34,v->{if(value.length()<48){value+=k;update();}});
                if(k.equals("0"))t.setOnLongClickListener(v->{if(value.isEmpty()){value="+";update();}return true;});
                line.addView(t,wide());
            }
            space(box,9);
        }
        box.addView(button("Ara",GREEN,WHITE,32,v->{
            if(!value.matches("[+]?[0-9*#]{1,47}")){note("Telefon numarasını girin.");return;}
            if(!allowed()){requestPermissions(new String[]{android.Manifest.permission.CALL_PHONE},4);return;}
            try{dial(value);finish();}catch(RuntimeException e){note("Arama başlatılamadı.");}
        }),tall());
    }
    private void update(){digits.setText(value.isEmpty()?"Numara girin":value);}
    protected void onSaveInstanceState(Bundle b){b.putString("digits",value);super.onSaveInstanceState(b);}
}
