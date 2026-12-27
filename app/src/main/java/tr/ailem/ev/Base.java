package tr.ailem.ev;

import android.app.*;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import android.widget.LinearLayout.LayoutParams;

abstract class Base extends Activity {
    static final int W=-1,H=-2, WHITE=0xffffffff, BLACK=0xff050505, YELLOW=0xffffda33,
        DARK=0xff222733, MUTED=0xffced3dc, RED=0xffb51726;
    static Base foreground;
    protected void onResume(){super.onResume();foreground=this;}
    protected void onPause(){if(foreground==this)foreground=null;super.onPause();}
    LinearLayout root;
    Directory store;
    protected void onCreate(Bundle b){
        super.onCreate(b);
        store=new Directory(this);
        root=column();root.setBackgroundColor(BLACK);
        if(Build.VERSION.SDK_INT>=35){
            root.setOnApplyWindowInsetsListener((v,insets)->{
                Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
                return insets;
            });
        }
        setContentView(root);
    }
    protected void onDestroy(){store.close();super.onDestroy();}
    boolean allowed(){return checkSelfPermission(android.Manifest.permission.CALL_PHONE)==PackageManager.PERMISSION_GRANTED;}
    int dp(float v){return Math.round(v*getResources().getDisplayMetrics().density);}
    LayoutParams size(int w,int h){return new LayoutParams(w,h);}
    LayoutParams wide(){return new LayoutParams(0,W,1);}
    LayoutParams tall(){return new LayoutParams(W,0,1);}
    LinearLayout column(){LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);return box;}
    LinearLayout row(){return new LinearLayout(this);}
    void space(LinearLayout box,int d){
        boolean vertical=box.getOrientation()==LinearLayout.VERTICAL;
        box.addView(new Space(this),size(vertical?1:dp(d),vertical?dp(d):1));
    }
    TextView label(String value,int sp,int color){
        TextView t=new TextView(this);t.setGravity(Gravity.CENTER);t.setTextColor(color);
        t.setTextSize(sp);t.setTypeface(Typeface.DEFAULT_BOLD);t.setText(value);return t;
    }
    void fit(TextView v,int max){
        v.setMaxLines(1);v.setEllipsize(TextUtils.TruncateAt.END);
        if(Build.VERSION.SDK_INT>=26)v.setAutoSizeTextTypeUniformWithConfiguration(Math.min(max-1,16),max,1,android.util.TypedValue.COMPLEX_UNIT_DIP);
        else v.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,max*0.76f);
    }
    GradientDrawable shape(int color,int border,int radius){
        GradientDrawable g=new GradientDrawable();g.setCornerRadius(dp(radius));g.setColor(color);
        if(border!=0)g.setStroke(dp(2),border);
        return g;
    }
    void clickable(View t,int background,int stroke,int radius,View.OnClickListener action){
        t.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x60999999),
            shape(background,stroke,radius),null));
        t.setOnClickListener(action);t.setFocusable(true);
    }
    TextView button(String s,int color,int font,int max,View.OnClickListener action){
        TextView t=label(s,max,font);fit(t,max);
        clickable(t,color,0,15,action);t.setPadding(dp(8),dp(3),dp(8),dp(3));return t;
    }
    View photo(Directory.Person p,int initialSize){
        if(p.image!=null){
            Bitmap b=BitmapFactory.decodeByteArray(p.image,0,p.image.length);
            if(b!=null){
                Portrait iv=new Portrait(this,b,p.zoom,p.cx,p.cy);
                iv.setBackground(shape(0xff10141b,0,12));iv.setClipToOutline(true);return iv;
            }
        }
        return bigName(p.name,-1,initialSize);
    }
    TextView bigName(String name,int slot,int max){
        TextView t=new TextView(this){
            private boolean fits(android.text.TextPaint paint,String value,int px,int w,int h,boolean whole){
                paint.setTextSize(px);
                if(whole)for(String word:value.split(" "))if(paint.measureText(word)>w-1)return false;
                android.text.StaticLayout lines=android.text.StaticLayout.Builder.obtain(value,0,value.length(),paint,w)
                        .setIncludePad(true).setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE).build();
                return lines.getHeight()<=h;
            }
            protected void onMeasure(int widthSpec,int heightSpec){
                int w=MeasureSpec.getSize(widthSpec)-getPaddingLeft()-getPaddingRight();
                int h=MeasureSpec.getSize(heightSpec)-getPaddingTop()-getPaddingBottom();
                if(w>0&&h>0){
                    android.text.TextPaint paint=new android.text.TextPaint(getPaint());
                    String value=getText().toString();
                    int lo=dp(10),hi=dp(max);
                    boolean whole=fits(paint,value,dp(23),w,h,true);
                    while(lo<hi){
                        int mid=(lo+hi+1)/2;
                        if(fits(paint,value,mid,w,h,whole))lo=mid;
                        else hi=mid-1;
                    }
                    if(getTextSize()!=lo)setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,lo);
                }
                super.onMeasure(widthSpec,heightSpec);
            }
        };
        t.setText(name.trim());t.setTextColor(WHITE);t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.create("sans-serif-black",Typeface.NORMAL));
        t.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);
        t.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        t.setPadding(dp(4),dp(1),dp(4),dp(1));

        return t;
    }
    // Keep the caller name large. Family information is always a separate line.
    void personContent(LinearLayout card,Directory.Person p,int count,boolean side,boolean small){
        Family f=p.family;
        boolean withPhoto=p.image!=null;
        boolean compact=count>=4;
        if(withPhoto){
            View face=photo(p,40);
            face.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            card.addView(face,side?new LayoutParams(0,W,1.05f):tall());
        }
        LinearLayout words=column();
        words.setGravity(Gravity.CENTER);
        int nameMax=withPhoto?(compact?39:count==2?53:68):(compact?49:count==2?79:90);
        TextView name=bigName(p.name,-1,nameMax);name.setTextColor(f.ink);
        TextView group=bigName(f.label,-1,compact?23:side?25:count==1?35:29);group.setTextColor(f.ink);
        boolean showGroup=!p.name.trim().equalsIgnoreCase(f.label);
        int labelHeight=compact?(small?23:27):side?32:count==1?41:33;
        int nameHeight=compact?(small?42:51):count==1?83:60;
        if(p.name.length()>(compact?8:14))nameHeight+=small?6:13;
        name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        group.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if(count>=6){
            words.addView(name,tall());
            if(showGroup)words.addView(group,size(W,dp(small?20:count==8?22:25)));
            if(withPhoto)card.addView(words,new LayoutParams(W,0,count==8?1f:.65f));
            else{
                int gap=small?2:8;
                words.setPadding(0,dp(gap),0,dp(gap));
                card.addView(words,tall());
            }
        }else if(withPhoto&&!side){
            words.addView(name,tall());
            if(showGroup)words.addView(group,size(W,dp(labelHeight)));
            card.addView(words,size(W,dp(nameHeight+(showGroup?labelHeight:0))));
        }else{
            int natural=p.name.length()>(compact?7:side?6:12)?2:1;
            int height=natural*(compact?54:side?59:count==2?96:115);
            words.addView(name,new LayoutParams(W,0,1));
            if(showGroup)words.addView(group,size(W,dp(labelHeight+(compact||side?0:7))));
            int gap=Math.max(0,Math.min(height/6,20));
            words.setPadding(0,dp(gap),0,dp(gap));
            card.addView(words,side?wide():tall());
        }
    }
    void identity(LinearLayout box,Directory.Person p){
        if(p.slot<0){box.addView(bigName(p.name,-1,83),tall());return;}
        View portrait=p.image==null?null:photo(p,40);
        LinearLayout words=column();
        TextView name=bigName(p.name,-1,portrait==null?90:62);
        name.setTextColor(p.family.ink);words.addView(name,tall());
        boolean showGroup=!p.name.trim().equalsIgnoreCase(p.family.label);
        TextView relation=bigName(p.family.label,-1,33);relation.setTextColor(p.family.ink);
        if(showGroup)words.addView(relation,size(W,dp(42)));

        // Measure the actual space left after call controls and system bars.
        LinearLayout pad=new LinearLayout(this){
            @Override protected void onMeasure(int w,int h){
                int height=MeasureSpec.getSize(h)-getPaddingTop()-getPaddingBottom();
                if(height>0){
                    boolean side=portrait!=null&&height<dp(215);
                    setOrientation(side?HORIZONTAL:VERTICAL);
                    int room=height;
                    if(portrait!=null){
                        LayoutParams face=(LayoutParams)portrait.getLayoutParams();
                        face.width=side?Math.min(height,MeasureSpec.getSize(w)*2/5):W;
                        face.height=side?W:0;face.weight=side?0:1;
                        if(!side)room=Math.min(height*2/5,dp(showGroup?119:82));
                        LayoutParams text=(LayoutParams)words.getLayoutParams();
                        text.width=side?0:W;text.height=side?W:room;text.weight=side?1:0;
                    }
                    if(showGroup)relation.getLayoutParams().height=Math.min(dp(42),room/3);
                }
                super.onMeasure(w,h);
            }
        };
        pad.setOrientation(LinearLayout.VERTICAL);pad.setPadding(dp(4),dp(4),dp(4),dp(4));
        pad.setBackground(shape(p.family.color,WHITE,16));
        if(portrait!=null){
            portrait.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            pad.addView(portrait,tall());
        }
        pad.addView(words,tall());box.addView(pad,tall());
    }
    static boolean defaultDialer(android.content.Context c){
        android.telecom.TelecomManager tel=c.getSystemService(android.telecom.TelecomManager.class);
        return tel!=null&&c.getPackageName().equals(tel.getDefaultDialerPackage());
    }
    void dial(String number){
        android.net.Uri u=android.net.Uri.fromParts("tel",number,null);
        if(defaultDialer(this))getSystemService(android.telecom.TelecomManager.class).placeCall(u,new Bundle());
        else startActivity(new android.content.Intent(android.content.Intent.ACTION_CALL,u));
    }
    void note(String t){Toast.makeText(this,t,Toast.LENGTH_LONG).show();}
    void error(String title,String msg){new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("Tamam",null).show();}
}
