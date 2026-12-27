package tr.ailem.ev;

import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import tr.ailem.ev.Directory.Person;

public final class MainActivity extends Base {
    private final Handler clock=new Handler(Looper.getMainLooper());
    private DisplayProfile profile;
    private Directory.Page[] pages;
    private long blockedUntil;
    private int page;
    private boolean active;
    private Speech voice;
    private boolean grouped,more;
    private Directory.Circle circle;
    private Directory.Circle[] groups;
    static boolean grouped(android.content.Context c){
        return c.getSharedPreferences("display",0).getBoolean("grouped",true);
    }
    private boolean away(){return page!=0||circle!=null||more;}
    private final Runnable returnHome=()->{
        if(active&&away()&&this.pending==null&&!locked()&&PhoneService.liveCall()==null){
            goStart(true);
        }
    };
    private void resetReturn(){
        idle.removeCallbacks(returnHome);
        if(active&&away()&&this.pending==null&&PhoneService.liveCall()==null)idle.postDelayed(returnHome,30000);
    }
    private void goStart(boolean speak){
        circle=null;more=false;home(0);
        if(speak&&active&&!locked())voice.say("Ana sayfa");
    }
    private void backHome(){if(accept())goStart(true);}
    private void openCircle(Directory.Circle target){
        if(!accept())return;
        circle=target;more=false;home(0);
        voice.say(target.title);
    }
    private void openMore(){
        if(!accept())return;
        more=true;circle=null;home(0);voice.say("Diğer gruplar");
    }
    private void card(LinearLayout pair,Person person,int count,boolean side,boolean small){
        if(person==null){pair.addView(new Space(this),wide());return;}
        Family family=person.family;
        boolean repeated=circle!=null&&circle.id==3&&family==Family.GRANDCHILD;
        boolean relation=!repeated&&!person.name.equalsIgnoreCase(family.label)&&!(circle!=null&&circle.id==4&&family==Family.OTHER);
        boolean photo=person.image!=null;
        FrameLayout tile=new FrameLayout(this);
        tile.setContentDescription(person.name+", "+family.label+", ara");
        clickable(tile,family.color,WHITE,18,v->select(person));
        android.graphics.drawable.GradientDrawable outline=shape(0,0,18);
        outline.setStroke(dp(5),WHITE);
        android.graphics.drawable.StateListDrawable pressed=new android.graphics.drawable.StateListDrawable();
        pressed.addState(new int[]{android.R.attr.state_pressed},outline);
        tile.setForeground(pressed);
        int inset=dp(3);tile.setPadding(inset,inset,inset,inset);
        LinearLayout inner=side?row():column();
        inner.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        tile.addView(inner,new FrameLayout.LayoutParams(W,W));
        int max=(photo?(count<=2?53:34):(count<=2?80:46))+profile.boost;
        TextView name=bigName(DisplayProfile.displayName(person.name),-1,max);
        name.setTextColor(family.ink);
        TextView kin=bigName(family.label,-1,22+profile.boost);
        kin.setTextColor(family.ink);
        LinearLayout words=column();
        if(photo){
            inner.addView(photo(person,42),side?new LinearLayout.LayoutParams(0,W,1):tall());
        }else{
            ImageView icon=new ImageView(this);
            icon.setImageDrawable(new Symbol(this,Symbol.Icon.PHONE,family.ink,count>=6?19:26));
            words.addView(icon,size(W,dp(count>=6?(small?18:23):32)));
        }
        words.addView(name,tall());
        if(relation)words.addView(kin,new LinearLayout.LayoutParams(W,0,photo?.62f:.44f));
        if(!photo){
            int pad=dp(small||count>=6?3:8);
            words.setPadding(0,pad,0,pad);
        }
        float ratio=relation?(count==8?.73f:count>=6?.56f:.48f):.42f;
        // Keep two legible text lines under a photo on short screens.
        if(small&&count>=6)ratio=relation?1f:.58f;
        if(profile!=DisplayProfile.STANDARD)ratio+=profile.boost*.012f;
        inner.addView(words,side?wide():new LinearLayout.LayoutParams(W,0,photo?ratio:1f));
        if(photo){
            int diameter=count==8?23:29;
            ImageView badge=new ImageView(this);
            badge.setScaleType(ImageView.ScaleType.CENTER);
            badge.setImageDrawable(new Symbol(this,Symbol.Icon.PHONE,WHITE,diameter-10));
            badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            badge.setBackground(shape(0xe6081220,0,30));
            FrameLayout.LayoutParams pin=new FrameLayout.LayoutParams(dp(diameter),dp(diameter),Gravity.START|Gravity.TOP);
            pin.setMargins(dp(4),dp(4),0,0);tile.addView(badge,pin);
        }
        pair.addView(tile,wide());
    }
    private void groupButton(LinearLayout line,Directory.Circle g){
        String label=g==null?"Diğer gruplar":g.title;
        LinearLayout group=column();
        group.setContentDescription(label+", grubu aç");
        clickable(group,0xff20324c,0xff91b3da,14,v->{
            DisplayProfile.vibrate(v);
            if(g==null)openMore();else openCircle(g);
        });
        group.setPadding(dp(4),dp(4),dp(4),dp(4));
        LinearLayout icons=row();icons.setGravity(Gravity.CENTER_VERTICAL);
        icons.setPadding(dp(6),0,dp(4),0);
        int h=getResources().getConfiguration().screenHeightDp<600?21:26;
        ImageView people=new ImageView(this),next=new ImageView(this);
        people.setImageDrawable(new Symbol(this,Symbol.Icon.PEOPLE,0xffb9ddff,h));
        next.setImageDrawable(new Symbol(this,Symbol.Icon.NEXT,WHITE,h-6));
        icons.addView(people,size(dp(h),W));icons.addView(new Space(this),wide());
        icons.addView(next,size(dp(h-5),W));
        group.addView(icons,size(W,dp(h)));
        TextView t=bigName(label,-1,28+profile.boost);
        t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        group.addView(t,tall());line.addView(group,wide());
    }
    private void groupedHome(int screen){
        Person[] fav=store.favorites(true);
        boolean small=screen<600;
        boolean hasPins=fav[0]!=null||fav[1]!=null||fav[2]!=null||fav[3]!=null;
        int pinRows=fav[2]!=null||fav[3]!=null?2:1;
        if(hasPins)for(int r=0;r<pinRows;r++){
            if(r==1)space(content,profile.gap(small?7:10));
            LinearLayout line=row();content.addView(line,tall());
            boolean one=pinRows==1&&fav[0]!=null&&fav[1]==null;
            for(int j=0;j<(one?1:2);j++){
                if(j==1)space(line,profile.gap(9));
                card(line,fav[2*r+j],one?1:6,false,small);
            }
        }
        int shown=Math.min(groups.length,4);
        for(int i=0;i<shown;i+=2){
            if(hasPins||i>0)space(content,profile.gap(i==0?(small?13:19):(small?7:10)));
            LinearLayout line=row();
            int h=Math.max(62,Math.min(94,screen/9));
            content.addView(line,hasPins?size(W,dp(h)):tall());
            groupButton(line,groups[i]);
            if(i+1<shown){
                space(line,profile.gap(9));groupButton(line,i==2&&groups.length>4?null:groups[i+1]);
            }
        }
    }
    static int groupSize(android.content.Context c,int id){
        int size=c.getSharedPreferences("display",0).getInt("groupSize."+id,DisplayProfile.current(c).capacity);
        for(int n:Directory.SIZES)if(size==n)return size;
        return DisplayProfile.current(c).capacity;
    }
    private void groupPage(int screen){
        boolean small=screen<600;
        int total=more?groups.length-3:circle.count;
        int limit=more?6:groupSize(this,circle.id);
        int start=page*limit;
        int n=Math.min(limit,total-start);
        int cols=n==1||limit==2?1:2;
        int rows=(n+cols-1)/cols;
        Person[] people=more?null:store.members(circle.id,start,limit);
        boolean dense=rows==4;
        for(int row=0;row<rows;row++){
            if(row!=0)space(content,profile.gap(dense?6:small?6:9));
            LinearLayout line=row();content.addView(line,tall());
            for(int j=0;j<cols;j++){
                int index=row*cols+j;
                if(j!=0)space(line,profile.gap(9));
                if(index>=n)line.addView(new Space(this),wide());
                else if(more)groupButton(line,groups[3+start+index]);
                else{
                    int count=dense?8:rows==3?6:cols==1?n:small?6:4;
                    boolean side=small&&count==2&&people[index].image!=null;
                    card(line,people[index],count,side,small);
                }
            }
        }
        space(content,dense?6:small?7:10);
        navigation(page>0,start+n<total,small,false);
    }
    private void navigation(boolean prev,boolean next,boolean small,boolean first){
        LinearLayout nav=row();
        content.addView(nav,size(W,dp(small?58:70)));
        if(first){
            nav.addView(button("Diğerleri →",WHITE,BLACK,36,v->navigate(1)),wide());
            return;
        }
        boolean multiple=prev||next;
        if(multiple){
            nav.addView(prev?button("← Geri",WHITE,BLACK,23,v->navigate(page-1)):new Space(this),wide());
            space(nav,5);
        }
        TextView home=bigName("Ana sayfa",-1,multiple?25:38);
        home.setTextColor(BLACK);home.setPadding(dp(3),0,dp(3),0);
        Symbol.mark(this,home,Symbol.Icon.HOME,BLACK,multiple?24:34);
        clickable(home,YELLOW,0,15,v->backHome());
        nav.addView(home,new LinearLayout.LayoutParams(0,W,1.85f));
        if(multiple){
            space(nav,5);
            nav.addView(next?button("İleri →",WHITE,BLACK,23,v->navigate(page+1)):new Space(this),wide());
        }
    }
    private boolean locked(){
        android.app.KeyguardManager k=getSystemService(android.app.KeyguardManager.class);
        return k!=null&&k.isKeyguardLocked();
    }
    // Limit this to the launcher window. Never change Android's global screen timeout.
    private final Handler idle=new Handler(Looper.getMainLooper());
    private boolean dimmed,waking;
    private final Runnable dim=()->{
        if(!active)return;
        dimmed=true;root.setAlpha(.36f);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    };
    private void resetIdle(){
        resetReturn();
        idle.removeCallbacks(dim);
        if(!active)return;
        if(dimmed){dimmed=false;root.setAlpha(1f);}
        if(PhoneService.liveCall()!=null){
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            return;
        }
        if((getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)==0)
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        idle.postDelayed(dim,60000);
    }
    public void onUserInteraction(){super.onUserInteraction();resetIdle();}
    public boolean dispatchTouchEvent(MotionEvent e){
        int type=e.getActionMasked();
        if(type==MotionEvent.ACTION_DOWN)waking=dimmed;
        if(type==MotionEvent.ACTION_DOWN||type==MotionEvent.ACTION_UP||type==MotionEvent.ACTION_MOVE)resetIdle();
        if(waking){
            if(type==MotionEvent.ACTION_UP||type==MotionEvent.ACTION_CANCEL)waking=false;
            return true;
        }
        return super.dispatchTouchEvent(e);
    }
    static MainActivity visible;
    protected void onStart(){super.onStart();visible=this;}
    protected void onStop(){if(visible==this)visible=null;super.onStop();}
    boolean firstPage(){
        clear();page=0;
        if(voice!=null)voice.stop();
        if(active){resetIdle();goStart(false);return true;}
        return false;
    }
    void onPhoneEvent(){
        resetIdle();
        if(voice!=null)voice.stop();
        if(active)goStart(false);
    }
    private Person pending;
    private LinearLayout content;
    protected void onResume(){
        super.onResume();active=true;profile=DisplayProfile.current(this);
        if(voice==null)voice=new Speech(this);
        pages=store.pages(true);grouped=grouped(this);
        groups=grouped?store.circles(true):null;
        goStart(false);resetIdle();
    }
    protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);clear();resetIdle();
        if(active)goStart(false);
    }
    private void clear(){pending=null;clock.removeCallbacksAndMessages(null);}
    protected void onPause(){
        active=false;clear();idle.removeCallbacks(dim);idle.removeCallbacks(returnHome);voice.stop();
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root.setAlpha(1f);dimmed=false;waking=false;super.onPause();
    }
    protected void onDestroy(){if(voice!=null)voice.close();super.onDestroy();}
    public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(!focused && active && pending!=null){voice.stop();home(page);}
    }
    private boolean accept(){
        long now=SystemClock.elapsedRealtime();
        if(!active||locked()||now<blockedUntil||pending!=null)return false;
        blockedUntil=now+650;return true;
    }
    private void reset(){
        root.removeAllViews();content=column();
        content.setPadding(dp(11),dp(5),dp(11),dp(11));root.addView(content,size(W,W));
    }
    private void navigate(int p){
        if(!accept())return;
        resetIdle();home(p);
        if(grouped)voice.say((more?"Diğer gruplar":circle.title)+", "+(p+1)+". sayfa");
        else voice.say(p==0?"Ana sayfa":(p+1)+". sayfa");
    }
    private void admin(){if(accept())startActivity(new Intent(this,AdminActivity.class));}
    private void home(int p){
        clear();reset();page=p;resetReturn();
        int screen=getResources().getConfiguration().screenHeightDp;
        LinearLayout header=row();content.addView(header,size(W,dp(screen<600?46:55)));
        String heading=circle!=null?circle.title:more?"Diğer gruplar":"Ailem";
        TextView title=label(heading,32,WHITE);fit(title,34);
        title.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);title.setPadding(dp(4),0,0,0);
        title.setOnClickListener(v->{if(away())backHome();});
        title.setOnLongClickListener(v->{admin();return true;});
        title.setContentDescription(heading+". İlk sayfaya dönmek için dokunun. Yönetim için basılı tutun.");
        header.addView(title,wide());
        if(PhoneService.liveCall()!=null){
            content.addView(button("Aramaya dön",YELLOW,BLACK,29,v->PhoneService.open(this)),size(W,dp(64)));
            space(content,9);
        }
        if(pages.length==0){
            content.setGravity(Gravity.CENTER_HORIZONTAL);
            TextView intro=label("Ailenizi ekleyin",29,WHITE);
            content.addView(intro,tall());
            TextView hint=label("Önce yönetici PIN’i oluşturun. Ardından rehberden bir kişi seçin.",19,MUTED);
            hint.setPadding(dp(12),0,dp(12),dp(18));content.addView(hint,size(W,H));
            content.addView(button("Yönetici paneli",YELLOW,BLACK,26,v->admin()),size(W,dp(75)));
            space(content,20);return;
        }
        if(grouped){
            if(circle!=null||more)groupPage(screen);else groupedHome(screen);
            return;
        }
        if(pages.length>1){
            TextView mark=label((page+1)+" / "+pages.length,28,YELLOW);
            mark.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP,screen<600?26:30);
            header.addView(mark,size(H,W));
        }
        Directory.Page current=pages[page];
        Person[] people=store.load(current,true);
        int base=0,count=current.size;
        int cols=count>=4?2:1;
        int rows=count/cols;
        if(count==2&&pages.length==1&&(people[base]==null||people[base+1]==null)){
            if(people[base]==null)base++;rows=1;
        }
        boolean small=screen<600;
        for(int r=0;r<rows;r++){
            if(r>0)space(content,profile.gap(count>=6?(small?6:9):small?8:12));
            int offset=base+r*cols;

            LinearLayout pair=row();content.addView(pair,tall());
            for(int x=0;x<cols;x++){
                if(x==1)space(pair,profile.gap(10));
                Person person=people[offset+x];
                if(person==null){pair.addView(new Space(this),wide());continue;}
                boolean side=small&&count==2&&rows==2&&person.image!=null;
                card(pair,person,count,side,small);
            }
        }
        if(pages.length>1){
            space(content,profile.gap(count>=6?(small?6:9):small?8:12));
            navigation(page>0,page+1<pages.length,small,page==0);
        }
    }
    private void select(Person person){
        if(!accept())return;
        if(PhoneService.liveCall()!=null){PhoneService.open(this);return;}
        if(!allowed()){
            requestPermissions(new String[]{android.Manifest.permission.CALL_PHONE},42);return;
        }
        DisplayProfile.vibrate(root);reset();pending=person;resetIdle();voice.say(Speech.calling(person));
        identity(content,person);
        LinearLayout countdown=row();countdown.setGravity(Gravity.CENTER);
        content.addView(countdown,size(W,dp(getResources().getConfiguration().screenHeightDp<600?72:98)));
        TextView counter=label("3",62,YELLOW);fit(counter,64);
        counter.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        countdown.addView(counter,size(dp(57),W));
        TextView seconds=bigName("saniye sonra arama",-1,29);seconds.setTextColor(WHITE);
        countdown.addView(seconds,size(dp(Math.min(255,getResources().getConfiguration().screenWidthDp-90)),W));
        TextView cancel=button("Vazgeç",RED,WHITE,44,v->cancel());
        Symbol.mark(this,cancel,Symbol.Icon.CANCEL,WHITE,32);
        cancel.setOnTouchListener((v,event)->{
            if(event.getActionMasked()==MotionEvent.ACTION_DOWN){v.performClick();return true;}
            return true;
        });
        content.addView(cancel,size(W,dp(105)));
        new Runnable(){
            int n=3;
            public void run(){
                if(!active||pending!=person)return;
                if(n==0){call(person);return;}
                counter.setContentDescription(n+" saniye sonra arama");counter.setText(String.valueOf(n));n--;clock.postDelayed(this,1000);
            }
        }.run();
    }
    private void cancel(){
        if(pending==null)return;
        voice.stop();blockedUntil=SystemClock.elapsedRealtime()+650;home(page);
    }
    private void call(Person person){
        if(!active||locked()||pending!=person||!hasWindowFocus()){cancel();return;}
        voice.stop();clear();blockedUntil=SystemClock.elapsedRealtime()+1600;goStart(false);
        if(!allowed()||!person.phone.equals(Directory.normalize(person.phone))){
            error("Arama yapılamadı","Yönetici arama iznini ve numarayı kontrol etsin.");return;
        }
        try{
            dial(person.phone);
        }catch(RuntimeException e){error("Arama yapılamadı","Telefon uygulamasını, SIM kartı ve arama iznini kontrol edin.");}
    }
    public void onRequestPermissionsResult(int code,String[] perms,int[] grant){
        super.onRequestPermissionsResult(code,perms,grant);
        if(code==42){
            if(allowed())note("Aramak için kişiye tekrar dokunun.");
            else error("Arama izni gerekli","Ailem başlığına basılı tutun. Yönetici panelinden telefon iznini açın.");
        }
    }
    public void onBackPressed(){
        if(pending!=null)cancel();
        else if(away())goStart(true);
        else if(getIntent()!=null && getIntent().hasCategory(Intent.CATEGORY_LAUNCHER))super.onBackPressed();
    }
}
