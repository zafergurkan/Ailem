package tr.ailem.ev;

import android.content.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import tr.ailem.ev.Directory.Person;

public final class MainActivity extends Base {
    private final Handler clock=new Handler(Looper.getMainLooper());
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
        LinearLayout view=side?row():column();
        clickable(view,person.family.color,WHITE,17,v->select(person));
        view.setPadding(dp(4),dp(4),dp(4),dp(4));
        view.setContentDescription(person.name+", "+person.family.label+", ara");
        personContent(view,person,count,side,small);
        pair.addView(view,wide());
    }
    private void groupButton(LinearLayout line,Directory.Circle g){
        TextView t=bigName(g==null?"Diğer gruplar ›":g.title,-1,31);
        t.setTextColor(g==null?BLACK:g.ink());
        t.setPadding(dp(6),dp(3),dp(6),dp(3));
        clickable(t,g==null?YELLOW:g.color(),0,15,v->{if(g==null)openMore();else openCircle(g);});
        line.addView(t,wide());
    }
    private void groupedHome(int screen){
        Person[] fav=store.favorites(true);
        boolean small=screen<600;
        boolean hasPins=fav[0]!=null||fav[1]!=null||fav[2]!=null||fav[3]!=null;
        int pinRows=fav[2]!=null||fav[3]!=null?2:1;
        if(hasPins)for(int r=0;r<pinRows;r++){
            if(r==1)space(content,small?7:10);
            LinearLayout line=row();content.addView(line,tall());
            boolean one=pinRows==1&&fav[0]!=null&&fav[1]==null;
            for(int j=0;j<(one?1:2);j++){
                if(j==1)space(line,9);
                card(line,fav[2*r+j],one?1:6,false,small);
            }
        }
        int shown=Math.min(groups.length,4);
        for(int i=0;i<shown;i+=2){
            if(hasPins||i>0)space(content,small?7:10);
            LinearLayout line=row();
            int h=Math.max(60,Math.min(104,screen/8));
            content.addView(line,hasPins?size(W,dp(h)):tall());
            groupButton(line,groups[i]);
            if(i+1<shown){
                space(line,9);groupButton(line,i==2&&groups.length>4?null:groups[i+1]);
            }
        }
    }
    static int groupSize(android.content.Context c,int id){
        int size=c.getSharedPreferences("display",0).getInt("groupSize."+id,8);
        for(int n:Directory.SIZES)if(size==n)return size;
        return 8;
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
            if(row!=0)space(content,dense?5:small?6:9);
            LinearLayout line=row();content.addView(line,tall());
            for(int j=0;j<cols;j++){
                int index=row*cols+j;
                if(j!=0)space(line,9);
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
        boolean prev=page>0,next=start+n<total;
        LinearLayout nav=row();
        content.addView(nav,size(W,dp(small?56:dense?66:78)));
        int arrow=prev&&next?21:28;
        if(prev){
            nav.addView(button("← Geri",WHITE,BLACK,arrow,v->navigate(page-1)),wide());
            space(nav,6);
        }
        TextView home=button("Ana sayfa",YELLOW,BLACK,prev&&next?23:prev||next?30:40,v->backHome());
        nav.addView(home,new LinearLayout.LayoutParams(0,W,1.45f));
        if(next){
            space(nav,6);
            nav.addView(button("İleri →",WHITE,BLACK,arrow,v->navigate(page+1)),wide());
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
        super.onResume();active=true;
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
            if(r>0)space(content,count>=6?(small?6:9):small?8:12);
            int offset=base+r*cols;

            LinearLayout pair=row();content.addView(pair,tall());
            for(int x=0;x<cols;x++){
                if(x==1)space(pair,10);
                Person person=people[offset+x];
                if(person==null){pair.addView(new Space(this),wide());continue;}
                boolean side=small&&count==2&&rows==2&&person.image!=null;
                card(pair,person,count,side,small);
            }
        }
        if(pages.length>1){
            space(content,count>=6?(small?6:9):small?8:12);
            LinearLayout nav=row();content.addView(nav,size(W,dp(Math.max(60,Math.min(104,screen/(count>=6?10:9))))));
            if(page>0)nav.addView(button("← Geri",WHITE,BLACK,37,v->navigate(page-1)),wide());
            if(page+1<pages.length){
                if(page>0)space(nav,10);
                nav.addView(button(page==0?"Diğerleri →":"İleri →",YELLOW,BLACK,40,v->navigate(page+1)),wide());
            }else{
                space(nav,10);
                nav.addView(button("Başa dön",YELLOW,BLACK,34,v->navigate(0)),wide());
            }
        }
    }
    private void select(Person person){
        if(!accept())return;
        if(PhoneService.liveCall()!=null){PhoneService.open(this);return;}
        if(!allowed()){
            requestPermissions(new String[]{android.Manifest.permission.CALL_PHONE},42);return;
        }
        reset();pending=person;resetIdle();voice.say(Speech.calling(person));
        identity(content,person);
        TextView counter=label("",32,YELLOW);fit(counter,36);
        counter.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        content.addView(counter,size(W,dp(77)));
        TextView cancel=button("Vazgeç",RED,WHITE,44,v->cancel());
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
                counter.setText(n+" sn sonra arama");n--;clock.postDelayed(this,1000);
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
