package tr.ailem.ev;

import org.junit.*;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.*;
import android.view.*;
import android.widget.*;
import android.app.*;
import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import java.util.concurrent.TimeUnit;
import java.util.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk={23,28,35},qualifiers="w360dp-h700dp-port-mdpi")
public class LauncherTest {
 static View lookup(View v,String s){
    if(v instanceof TextView&&(s.contentEquals(((TextView)v).getText())||s.equals(((TextView)v).getHint())))return v;
    if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++){View w=lookup(g.getChildAt(i),s);if(w!=null)return w;}}
    return null;
 }
 static View find(Base a,String s){View v=lookup(a.root,s);assertNotNull("Not found "+s,v);return v;}
 static void tap(Base a,String s){View v=find(a,s);while(!v.isClickable()&&v.getParent() instanceof View)v=(View)v.getParent();assertTrue(v.performClick());}
 static void advance(int ms){Shadows.shadowOf(Looper.getMainLooper()).idleFor(ms,TimeUnit.MILLISECONDS);}
 static void waitFor(Base a,String label)throws Exception{
    for(int i=0;i<120&&lookup(a.root,label)==null;i++){Thread.sleep(40);advance(50);}
    find(a,label);
 }
 static void touch(View v,int action,float x){
    long now=SystemClock.uptimeMillis();
    MotionEvent evt=MotionEvent.obtain(now,now,action,x,8,0);
    v.dispatchTouchEvent(evt);evt.recycle();
 }
 static void hold(CallActivity a,String label){
    View v=find(a,label);assertTrue(v instanceof HoldButton);
    touch(v,MotionEvent.ACTION_DOWN,10);advance(1510);touch(v,MotionEvent.ACTION_UP,10);
 }
 @Test public void unlock(){
    var app=RuntimeEnvironment.getApplication();var receiver=AilemApp.watch(app);
    Directory db=new Directory(app);
    seed(db,2,4);db.close();
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();MainActivity m=ctl.get();
    tap(m,"Diğerleri →");find(m,"Kişi3");
    receiver.onReceive(app,new Intent(Intent.ACTION_USER_PRESENT));find(m,"Kişi0");
    advance(710);tap(m,"Diğerleri →");find(m,"Kişi3");
    receiver.onReceive(app,new Intent(Intent.ACTION_SCREEN_OFF));find(m,"Kişi0");
    ctl.pause().stop().destroy();app.unregisterReceiver(receiver);
 }
 static String tel="+905551234567";
 @Test public void migrateGroups(){
    Application app=RuntimeEnvironment.getApplication();
    app.deleteDatabase("ailem.db");
    var sql=app.openOrCreateDatabase("ailem.db",0,null);
    sql.execSQL("CREATE TABLE person(slot INTEGER PRIMARY KEY,label TEXT NOT NULL,num TEXT NOT NULL,photo BLOB,zoom REAL DEFAULT 0,cx REAL DEFAULT .5,cy REAL DEFAULT .5)");
    sql.execSQL("INSERT INTO person VALUES(8,'Kaan','+905551234567',X'0405',2.7,.1,.8)");
    sql.setVersion(2);sql.close();
    Directory db=new Directory(app);
    var old=db.get(32);assertEquals(Family.OTHER,old.family);assertEquals("Kaan",old.name);assertEquals(2.7,old.zoom,.001);
    assertEquals(.1,old.cx,.001);assertEquals(.8,old.cy,.001);assertArrayEquals(new byte[]{4,5},old.image);
    for(Family f:Family.values()){
        db.save(new Directory.Person(32,old.name,old.phone,old.image,old.zoom,old.cx,old.cy,f));db.close();
        db=new Directory(app);assertEquals(f,db.get(32).family);
        assertEquals(f,PhoneService.caller(new Directory.Person[]{db.get(32)},Uri.parse("tel:05551234567"),android.telecom.TelecomManager.PRESENTATION_ALLOWED).family);
    }
    db.close();
 }
 @Test public void slots(){
    assertEquals(tel,Directory.normalize("0 (555) 123-45 67"));
    assertEquals(tel,Directory.normalize("5551234567"));
    assertEquals(tel,Directory.normalize("00905551234567"));
    for(String bad:new String[]{"112","*123#","5551234567;0","05551234567,88","foo"," +90"})assertNull(Directory.normalize(bad));
    Directory db=new Directory(RuntimeEnvironment.getApplication());
    seed(db,4,10);
    assertEquals(3,db.pages(true).length);
    for(int i=8;i<12;i++)db.delete(i);
    assertEquals(2,db.pages(true).length);
    assertEquals("Kişi9",db.get(17).name);db.close();
 }
 @Test public void modes(){
    Application app=RuntimeEnvironment.getApplication();
    Directory db=new Directory(app);
    seed(db,2,10);
    db.close();
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();MainActivity m=ctl.get();
    assertEquals(2,m.store.pages(true)[0].size);find(m,"Kişi0");find(m,"Kişi1");assertNull(lookup(m.root,"Kişi2"));
    for(int i=1;i<5;i++){
        tap(m,i==1?"Diğerleri →":"İleri →");advance(710);
        find(m,"Kişi"+2*i);find(m,"Kişi"+(2*i+1));
    }
    tap(m,"Ana sayfa");find(m,"Kişi0");advance(710);
    for(Directory.Page item:m.store.pages(true)) {
        int id=m.store.add(1);m.store.move(item.base+1,(id-1)*8);
        m.store.resize(item,1);
    }
    ctl.pause().resume();find(m,"Kişi0");assertNull(lookup(m.root,"Kişi1"));tap(m,"Diğerleri →");find(m,"Kişi2");
    ctl.pause().stop().destroy();
 }
 @Test public void upgrade(){
    Application app=RuntimeEnvironment.getApplication();
    app.deleteDatabase("ailem.db");
    var sql=app.openOrCreateDatabase("ailem.db",0,null);
    sql.execSQL("CREATE TABLE person(slot INTEGER PRIMARY KEY,label TEXT NOT NULL,num TEXT NOT NULL,photo BLOB)");
    sql.execSQL("INSERT INTO person VALUES(8,'Ebru','+905551234567',X'0102')");
    sql.setVersion(1);sql.close();
    Directory db=new Directory(app);
    Directory.Person p=db.get(32);assertEquals("Ebru",p.name);assertEquals(0,p.zoom,0.001);assertEquals(.5,p.cx,.001);assertEquals(2,p.image.length);
    db.save(new Directory.Person(32,p.name,p.phone,p.image,2.4f,.35f,.49f));db.close();
    db=new Directory(app);p=db.get(32);assertEquals(2.4,p.zoom,.001);assertEquals(.35,p.cx,.001);assertArrayEquals(new byte[]{1,2},p.image);db.close();
 }
 @Test public void home(){
    RuntimeEnvironment.getApplication().getSharedPreferences("display",0).edit().putInt("count",4).commit();
    Application app=RuntimeEnvironment.getApplication();
    Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.CALL_PHONE);
    Directory db=new Directory(app);
    seed(db,4,10);
    db.close();
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();MainActivity m=ctl.get();
    ctl.windowFocusChanged(true);
    find(m,"Kişi0");tap(m,"Diğerleri →");tap(m,"İleri →");find(m,"Kişi4");advance(700);
    tap(m,"İleri →");find(m,"Kişi9");advance(700);
    tap(m,"Kişi9");advance(1600);tap(m,"Vazgeç");advance(4000);
    assertNull(Shadows.shadowOf(m).getNextStartedActivity());
    tap(m,"Ana sayfa");advance(700);
    tap(m,"Kişi2");advance(900);ctl.pause();advance(3600);assertNull(Shadows.shadowOf(m).getNextStartedActivity());
    ctl.resume();ctl.windowFocusChanged(true);
    tap(m,"Kişi0");advance(2900);assertNull(Shadows.shadowOf(m).getNextStartedActivity());advance(200);
    Intent i=Shadows.shadowOf(m).getNextStartedActivity();assertNotNull("call intent",i);
    assertEquals(Intent.ACTION_CALL,i.getAction());assertEquals(tel,i.getData().getSchemeSpecificPart());
    assertNull(Shadows.shadowOf(m).getNextStartedActivity());find(m,"Kişi0");
    ctl.pause().stop().destroy();
 }
 @Test public void setupAndContact()throws Exception{
    AdminActivity a=Robolectric.buildActivity(AdminActivity.class).setup().get();
    ((EditText)find(a,"Yönetici PIN’i")).setText("8652");
    ((EditText)find(a,"PIN’i tekrar girin")).setText("8652");tap(a,"PIN’i kaydet");
    waitFor(a,"1. ekran");assertNull(lookup(a.root,"Kilit ekranı"));assertNull(lookup(a.root,"Hızlı arama • Açık"));tap(a,"1. ekran");tap(a,"+ Ekle");tap(a,"Rehberden seç");
    Intent picked=Shadows.shadowOf(a).getNextStartedActivity();assertEquals(Intent.ACTION_PICK,picked.getAction());
    assertEquals(Phone.CONTENT_TYPE,picked.getType());
    Uri u=Uri.parse("content://example.picker/phone/10");
    ShadowContentResolver.registerProviderInternal("example.picker",new ContentProvider(){
        public boolean onCreate(){return true;}
        public String getType(Uri uri){return Phone.CONTENT_ITEM_TYPE;}
        public Cursor query(Uri uri,String[] cols,String selection,String[] args,String sort){
           MatrixCursor c=new MatrixCursor(new String[]{Phone.DISPLAY_NAME,Phone.NUMBER});
           c.addRow(new Object[]{"Meryem","05551234567"});return c;
        }
        public Uri insert(Uri u,ContentValues v){return null;}
        public int delete(Uri u,String s,String[] a){return 0;}
        public int update(Uri u,ContentValues v,String s,String[] a){return 0;}
    });
    a.onActivityResult(AdminActivity.BOOK,Activity.RESULT_OK,new Intent().setData(u));
    waitFor(a,"Meryem");tap(a,"Kaydet");assertEquals(tel,a.store.get(0).phone);
    assertEquals("Meryem",a.store.get(0).name);
    AdminActivity b=Robolectric.buildActivity(AdminActivity.class).setup().get();
    assertNull(lookup(b.root,"+ Ekle"));
    EditText e=(EditText)find(b,"Yönetici PIN’i");
    e.setText("1234");tap(b,"Giriş yap");
    for(int i=0;i<120&&e.getError()==null;i++){Thread.sleep(35);advance(30);}
    assertNotNull(e.getError());assertNull(lookup(b.root,"+ Ekle"));
    e.setText("8652");tap(b,"Giriş yap");waitFor(b,"1. ekran");tap(b,"1. ekran");find(b,"Meryem");
    b.store.close();a.store.close();
 }
 static void seed(Directory db,int size,int n){
    db.resize(db.pages(false)[0],size);
    for(int i=1;i*size<n;i++)db.add(size);
    for(int i=0;i<n;i++)db.save(new Directory.Person((i/size)*8+i%size,"Kişi"+i,tel,null));
 }
 @Test public void mixedLayouts(){
    Application app=RuntimeEnvironment.getApplication();
    Directory db=new Directory(app);
    db.resize(db.pages(false)[0],6);db.add(4);db.add(8);
    int k=0;
    for(Directory.Page p:db.pages(false)){
        for(int j=0;j<p.size;j++)db.save(new Directory.Person(p.base+j,"İsim"+k++,"+9055512345"+(10+k),null));
    }
    assertEquals(18,k);
    assertEquals("İsim17",db.byPhone("+905551234528").name);
    for(int i=0;i<15;i++)db.add(i%2==0?8:6);
    db.save(new Directory.Person(17*8+5,"Son",tel,null));
    assertFalse(db.remove(db.pages(false)[0]));
    assertTrue(db.remove(db.pages(false)[4]));
    assertFalse(db.resize(db.pages(false)[2],4));
    db.close();
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();MainActivity m=ctl.get();
    find(m,"1 / 4");find(m,"İsim5");assertNull(lookup(m.root,"İsim6"));
    tap(m,"Diğerleri →");advance(720);find(m,"İsim9");assertNull(lookup(m.root,"İsim10"));
    tap(m,"İleri →");advance(720);find(m,"İsim17");find(m,"İsim10");
    tap(m,"İleri →");advance(720);find(m,"Son");tap(m,"Ana sayfa");find(m,"İsim0");
    ctl.pause().stop().destroy();
 }
 @Test public void oldTenPeople(){
    Application app=RuntimeEnvironment.getApplication();
    app.getSharedPreferences("display",0).edit().putInt("count",2).commit();
    app.deleteDatabase("ailem.db");var sql=app.openOrCreateDatabase("ailem.db",0,null);
    sql.execSQL("CREATE TABLE person(slot INTEGER PRIMARY KEY CHECK(slot BETWEEN 0 AND 9),label TEXT NOT NULL,num TEXT NOT NULL,photo BLOB,zoom REAL,cx REAL,cy REAL,family TEXT)");
    for(int i=0;i<10;i++)sql.execSQL("INSERT INTO person VALUES("+i+",'K"+i+"','"+tel+"',X'1234',1.7,.1,.8,'son')");
    sql.setVersion(3);sql.close();
    Directory db=new Directory(app);
    var p=db.pages(true);assertEquals(5,p.length);assertEquals("K9",db.get(33).name);
    db.resize(p[0],6);db.resize(p[1],4);db.resize(p[2],8);
    assertEquals("K2",db.get(8).name);db.pack();
    assertEquals(2,db.pages(true).length);
    for(int i=0;i<10;i++){
        var person=db.get(i<6?i:i+2);
        assertEquals("K"+i,person.name);assertEquals(Family.SON,person.family);
        assertEquals(1.7,person.zoom,.001);assertArrayEquals(new byte[]{18,52},person.image);
    }
    db.move(11,23);
    assertEquals("K9",db.get(23).name);assertNull(db.get(11));
    assertTrue(db.resize(p[2],1));assertEquals("K9",db.get(16).name);db.close();
 }
 @Test public void wake(){
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();MainActivity m=ctl.get();
    int flag=WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON;
    assertTrue((m.getWindow().getAttributes().flags&flag)!=0);
    advance(45000);m.onUserInteraction();advance(20000);assertEquals(1,m.root.getAlpha(),.01);
    advance(39950);assertTrue((m.getWindow().getAttributes().flags&flag)!=0);
    advance(80);assertEquals(0,m.getWindow().getAttributes().flags&flag);
    assertTrue(m.root.getAlpha()<.5);
    for(int i:new int[]{0,1}){
        MotionEvent event=MotionEvent.obtain(0,0,i,10,10,0);
        assertTrue(m.dispatchTouchEvent(event));event.recycle();
    }
    assertEquals(1,m.root.getAlpha(),.01);assertTrue((m.getWindow().getAttributes().flags&flag)!=0);
    ctl.pause();assertEquals(0,m.getWindow().getAttributes().flags&flag);ctl.stop().destroy();
 }
 @Test public void managerPages() throws Exception {
    var ctl=Robolectric.buildActivity(AdminActivity.class).setup();var a=ctl.get();
    ((EditText)find(a,"Yönetici PIN’i")).setText("8652");
    ((EditText)find(a,"PIN’i tekrar girin")).setText("8652");tap(a,"PIN’i kaydet");
    waitFor(a,"1. ekran");tap(a,"1. ekran");tap(a,"6");tap(a,"Bitti");
    for(int i:new int[]{2,4,1}){
        tap(a,"+ Ekran ekle");
        AlertDialog dlg=ShadowAlertDialog.getLatestAlertDialog();
        Shadows.shadowOf(dlg).clickOnItem(i);
        advance(100);find(a,"Bitti");tap(a,"Bitti");
    }
    var pages=a.store.pages(false);assertEquals(4,pages.length);assertEquals(6,pages[0].size);
    assertEquals(4,pages[1].size);assertEquals(8,pages[2].size);assertEquals(2,pages[3].size);
    tap(a,"3. ekran");tap(a,"+ Ekle");
    ((EditText)find(a,"Ekranda görünecek ad")).setText("Zeynep");
    ((EditText)find(a,"Telefon numarası")).setText(tel);tap(a,"Kaydet");find(a,"Zeynep");
    assertEquals("Zeynep",a.store.get(16).name);tap(a,"Bitti");
    tap(a,"4. ekran");tap(a,"Boş ekranı sil");ShadowAlertDialog.getLatestAlertDialog().getButton(-1).performClick();advance(150);
    assertEquals(3,a.store.pages(false).length);ctl.pause().stop().destroy();
 }
 @Test public void migrate15AndRemoveRecents(){
    Application app=RuntimeEnvironment.getApplication();
    app.deleteDatabase("ailem.db");
    var db=app.openOrCreateDatabase("ailem.db",0,null);
    db.execSQL("CREATE TABLE screen(id INTEGER PRIMARY KEY AUTOINCREMENT, capacity INTEGER NOT NULL)");
    db.execSQL("CREATE TABLE person(slot INTEGER PRIMARY KEY,label TEXT NOT NULL,num TEXT NOT NULL,photo BLOB,zoom REAL,cx REAL,cy REAL,family TEXT)");
    db.execSQL("CREATE TABLE recent(seq INTEGER PRIMARY KEY AUTOINCREMENT,num TEXT NOT NULL UNIQUE)");
    db.execSQL("INSERT INTO screen(capacity) VALUES(6),(4),(8)");
    db.execSQL("INSERT INTO person VALUES(16,'Aylin','"+tel+"',X'1245',2.2,.4,.6,'bride')");
    db.execSQL("INSERT INTO recent(num) VALUES('"+tel+"'),('+905552222222'),('+905553333333')");
    db.setVersion(4);db.close();
    try(Directory d=new Directory(app)){
        assertEquals(6,d.getReadableDatabase().getVersion());
        assertEquals(0,android.database.DatabaseUtils.longForQuery(d.getReadableDatabase(),"SELECT COUNT(*) FROM sqlite_master WHERE name='recent'",null));
        assertEquals(3,d.pages(false).length);assertEquals(8,d.pages(false)[2].size);
        var person=d.get(16);assertEquals("Aylin",person.name);assertEquals(tel,person.phone);
        assertSame(Family.DAUGHTER_IN_LAW,person.family);assertArrayEquals(new byte[]{18,69},person.image);
        assertEquals(2.2,person.zoom,.001);
    }
 }
 @Test public void noLockScreenCalls(){
    var app=RuntimeEnvironment.getApplication();Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.CALL_PHONE);
    var key=Shadows.shadowOf(app.getSystemService(KeyguardManager.class));
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();var a=ctl.get();
    a.store.save(new Directory.Person(0,"Emine",tel,null,0,.5f,.5f,Family.DAUGHTER));
    ctl.pause().resume();ctl.windowFocusChanged(true);
    tap(a,"Emine");advance(3050);assertNotNull(Shadows.shadowOf(a).getNextStartedActivity());
    advance(2000);tap(a,"Emine");advance(550);key.setKeyguardLocked(true);advance(3000);
    assertNull(Shadows.shadowOf(a).getNextStartedActivity());
    var receiver=AilemApp.watch(app);receiver.onReceive(app,new Intent(Intent.ACTION_SCREEN_OFF));
    assertNull(lookup(a.root,"Son arananlar"));assertEquals(0,a.getWindow().getAttributes().flags&WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
    tap(a,"Emine");advance(3050);assertNull(Shadows.shadowOf(a).getNextStartedActivity());
    key.setKeyguardLocked(false);receiver.onReceive(app,new Intent(Intent.ACTION_USER_PRESENT));find(a,"Kızım");
    assertEquals(0,android.database.DatabaseUtils.longForQuery(a.store.getReadableDatabase(),"SELECT COUNT(*) FROM sqlite_master WHERE name='recent'",null));
    app.unregisterReceiver(receiver);ctl.pause().stop().destroy();
 }
 @Test public void extendedFamily()throws Exception{
    var ctl=Robolectric.buildActivity(AdminActivity.class).setup();var a=ctl.get();
    ((EditText)find(a,"Yönetici PIN’i")).setText("8652");
    ((EditText)find(a,"PIN’i tekrar girin")).setText("8652");tap(a,"PIN’i kaydet");
    waitFor(a,"1. ekran");assertNull(lookup(a.root,"Kilit ekranı"));assertNull(lookup(a.root,"Hızlı arama • Açık"));tap(a,"1. ekran");tap(a,"+ Ekle");
    ((EditText)find(a,"Ekranda görünecek ad")).setText("Deniz");
    ((EditText)find(a,"Telefon numarası")).setText(tel);
    for(Family f:new Family[]{Family.DAUGHTER,Family.SON_IN_LAW}){
        tap(a,f.label);assertTrue(find(a,"✓  "+f.label).isSelected());
        tap(a,"Kaydet");assertSame(f,a.store.get(0).family);
        tap(a,"Deniz");assertTrue(find(a,"✓  "+f.label).isSelected());
    }
    tap(a,"Diğer aile bağları  ›");
    AlertDialog dialog=ShadowAlertDialog.getLatestAlertDialog();
    Shadows.shadowOf(dialog).clickOnItem(0);advance(110);
    tap(a,"Kaydet");assertEquals("Eşim",a.store.get(0).family.label);
    tap(a,"Deniz");tap(a,"✓  Eşim   ›");
    dialog=ShadowAlertDialog.getLatestAlertDialog();dialog.getButton(-1).performClick();advance(150);
    AlertDialog custom=ShadowAlertDialog.getLatestAlertDialog();
    EditText label=(EditText)locate(custom.getWindow().getDecorView(),EditText.class);
    label.setText("Büyük kızım");custom.getButton(-1).performClick();advance(120);
    tap(a,"Kaydet");assertEquals("Büyük kızım",a.store.get(0).family.label);
    tap(a,"Deniz");find(a,"✓  Büyük kızım   ›");tap(a,"Kızım");tap(a,"Kaydet");
    assertSame(Family.DAUGHTER,a.store.get(0).family);
    ctl.pause().stop().destroy();
 }
 @Test public void familyKeys(){
    assertSame(Family.SON,Family.from("son"));assertSame(Family.DAUGHTER_IN_LAW,Family.from("bride"));
    assertSame(Family.GRANDCHILD,Family.from("grandchild"));assertSame(Family.OTHER,Family.from("other"));
    assertSame(Family.DAUGHTER,Family.custom(" kızım "));assertSame(Family.SON_IN_LAW,Family.custom("Damadım"));
    assertSame(Family.OTHER,Family.from("invalid"));
    HashSet<String> labels=new HashSet<>(),keys=new HashSet<>();
    for(Family f:Family.values()){
        assertTrue(labels.add(f.label));assertTrue(keys.add(f.key));assertSame(f,Family.from(f.key));
    }
    assertEquals(33,labels.size());
 }
 static View locate(View v,Class<?> type){
    if(type.isInstance(v))return v;
    if(v instanceof ViewGroup){ViewGroup vg=(ViewGroup)v;for(int i=0;i<vg.getChildCount();i++){View match=locate(vg.getChildAt(i),type);if(match!=null)return match;}}
    return null;
 }
 @Before public void legacyMode(){
    RuntimeEnvironment.getApplication().getSharedPreferences("display",0).edit().putBoolean("grouped",false).putBoolean("speech",false).commit();
 }
 @Test public void groupsAndFavorites(){
    var app=RuntimeEnvironment.getApplication();
    app.getSharedPreferences("display",0).edit().remove("grouped").commit();
    assertTrue(MainActivity.grouped(app));
    Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.CALL_PHONE);
    Directory db=new Directory(app);db.resize(db.pages(false)[0],8);db.add(6);
    for(int i=0;i<12;i++)db.save(new Directory.Person(i,"Kişi"+i,tel,null,0,.5f,.5f,i<8?Family.GRANDCHILD:Family.MAIN[i-8]));
    assertEquals(3,db.circles(true).length);assertEquals(8,db.circles(true)[2].count);
    db.pin(0,11);db.pin(2,11);assertEquals(2,db.favorites(false)[0].slot);
    assertEquals(11,db.favorites(true)[2].slot);
    db.close();
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();MainActivity m=ctl.get();ctl.windowFocusChanged(true);
    find(m,"Kişi11");tap(m,"Torunlarım");find(m,"Kişi5");advance(710);
    assertNull(lookup(m.root,"İleri →"));find(m,"Kişi6");find(m,"Kişi7");advance(710);tap(m,"Kişi7");advance(720);tap(m,"Vazgeç");find(m,"Kişi7");advance(710);
    tap(m,"Ana sayfa");find(m,"Kişi11");advance(710);tap(m,"Çocuklarım");find(m,"Kişi9");
    advance(27000);m.onUserInteraction();advance(5000);find(m,"Kişi9");
    advance(25100);find(m,"Ailem");find(m,"Kişi11");assertEquals(1,m.root.getAlpha(),.01);
    advance(30100);assertTrue(m.root.getAlpha()<.5);
    assertNull(Shadows.shadowOf(m).getNextStartedActivity());
    ctl.pause().stop().destroy();
 }
 @Test public void customMembership(){
    Application app=RuntimeEnvironment.getApplication();
    app.getSharedPreferences("display",0).edit().putBoolean("grouped",true).commit();
    Directory db=new Directory(app);seed(db,6,6);
    for(int i=0;i<12;i++){
        int id=db.saveCircle(0,"Aile "+i);
        db.setMembers(id,db.contacts(),new boolean[]{true,false,false,false,false,false});
    }
    db.move(0,db.add(4)*8-8);assertTrue(db.selected(5).contains(8));assertEquals(8,db.favorites(false)[0].slot);
    db.save(new Directory.Person(8,"Pelin",tel,null,0,.5f,.5f,Family.DAUGHTER));
    assertEquals("Pelin",db.members(5,0,8)[0].name);assertEquals(8,db.favorites(true)[0].slot);
    db.saveCircle(5,"Pelin’in ailesi");db.removeCircle(6);assertEquals(13,db.circles(true).length);
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();MainActivity m=ctl.get();
    tap(m,"Diğer gruplar");advance(710);tap(m,"İleri →");advance(710);
    tap(m,"Aile 11");find(m,"Pelin");advance(710);tap(m,"Ana sayfa");find(m,"Pelin’in ailesi");
    ctl.pause().stop().destroy();db.delete(8);assertTrue(db.selected(5).isEmpty());assertNull(db.favorites(true)[0]);db.close();
 }
 @Test public void migrate16(){
    Application app=RuntimeEnvironment.getApplication();
    app.deleteDatabase("ailem.db");
    var db=app.openOrCreateDatabase("ailem.db",0,null);
    db.execSQL("CREATE TABLE screen(id INTEGER PRIMARY KEY AUTOINCREMENT,capacity INTEGER NOT NULL)");
    db.execSQL("CREATE TABLE person(slot INTEGER PRIMARY KEY,label TEXT NOT NULL,num TEXT NOT NULL,photo BLOB,zoom REAL,cx REAL,cy REAL,family TEXT)");
    db.execSQL("INSERT INTO screen(capacity) VALUES(6),(4),(8)");
    int[] slots={1,4,8,11,22};
    for(int slot:slots)db.execSQL("INSERT INTO person VALUES("+slot+",'A"+slot+"','"+tel+"',X'1234',1.8,.4,.6,'grandchild')");
    db.setVersion(5);db.close();
    try(Directory d=new Directory(app)){
        assertEquals(6,d.getReadableDatabase().getVersion());
        for(int i=0;i<4;i++)assertEquals(slots[i],d.favorites(true)[i].slot);
        assertArrayEquals(new byte[]{18,52},d.get(22).image);
        assertEquals(5,d.circles(true)[0].count);assertEquals(3,d.pages(true).length);
        assertEquals("Torunun A22 aranıyor.",Speech.calling(d.get(22)));
    }
 }
 @Test public void displayProfilesKeepManualGroupSizes(){
    var app=RuntimeEnvironment.getApplication();
    var prefs=DisplayProfile.settings(app);
    assertEquals(8,MainActivity.groupSize(app,3));
    prefs.edit().putInt("groupSize.3",8).apply();
    DisplayProfile.XL.apply(app);
    assertEquals(8,MainActivity.groupSize(app,3));
    assertEquals(4,MainActivity.groupSize(app,1));
    assertEquals(3,DisplayProfile.strength(app));
    assertTrue(Speech.enabled(app));
    prefs.edit().putInt("feedback",0).remove("groupSize.3").apply();
    assertEquals(0,DisplayProfile.strength(app));
    assertEquals(4,MainActivity.groupSize(app,3));
    DisplayProfile.LARGE.apply(app);
    assertEquals(6,MainActivity.groupSize(app,3));
    assertEquals(2,DisplayProfile.strength(app));
 }
 @Test public void namesRetainTurkishLetters(){
    assertEquals("Bilal",DisplayProfile.displayName("BİLAL"));
    assertEquals("Ömer Faruk",DisplayProfile.displayName("ÖMER FARUK"));
    assertEquals("Işıl",DisplayProfile.displayName("IŞIL"));
    assertEquals("Ayşe Meva",DisplayProfile.displayName("Ayşe Meva"));
 }
 @Test public void groupPagingUsesSelectedSize(){
    var app=RuntimeEnvironment.getApplication();
    var prefs=app.getSharedPreferences("display",0);
    prefs.edit().putBoolean("grouped",true).commit();
    var ctl=Robolectric.buildActivity(MainActivity.class).setup(); MainActivity m=ctl.get();
    m.store.resize(m.store.pages(false)[0],8);m.store.add(8);m.store.add(2);
    for(int i=0;i<17;i++)m.store.save(new Directory.Person(i,"Üye"+i,tel,null,0,.5f,.5f,Family.GRANDCHILD));
    ctl.pause().resume();tap(m,"Torunlarım");advance(710);
    find(m,"Üye7");assertNull(lookup(m.root,"Üye8"));assertNull(lookup(m.root,"Torunum"));
    tap(m,"İleri →");advance(710);find(m,"Üye8");find(m,"Üye15");assertNull(lookup(m.root,"Üye7"));
    tap(m,"İleri →");advance(710);find(m,"Üye16");assertNull(lookup(m.root,"İleri →"));
    tap(m,"← Geri");advance(710);find(m,"Üye8");tap(m,"Ana sayfa");find(m,"Ailem");
    for(int size:Directory.SIZES){
        prefs.edit().putInt("groupSize.3",size).commit();
        advance(710);tap(m,"Torunlarım");advance(710);
        find(m,"Üye"+(size-1));assertNull(lookup(m.root,"Üye"+size));
        tap(m,"İleri →");advance(710);find(m,"Üye"+size);tap(m,"Ana sayfa");
    }
    ctl.pause().stop().destroy();
 }
 @Test public void adminGroups()throws Exception{
    var ctl=Robolectric.buildActivity(AdminActivity.class).setup();AdminActivity a=ctl.get();seed(a.store,4,6);
    ((EditText)find(a,"Yönetici PIN’i")).setText("8652");
    ((EditText)find(a,"PIN’i tekrar girin")).setText("8652");tap(a,"PIN’i kaydet");
    waitFor(a,"Gruplu");tap(a,"Gruplu");assertTrue(MainActivity.grouped(a));
    tap(a,"Sesli yönlendirme • Kapalı");assertTrue(Speech.enabled(a));
    tap(a,"Sesli yönlendirme • Açık");assertFalse(Speech.enabled(a));
    tap(a,"Favoriler ve gruplar");tap(a,"Sol üst");
    Shadows.shadowOf(ShadowAlertDialog.getLatestAlertDialog()).clickOnItem(4);advance(100);
    assertEquals("Kişi4",a.store.favorites(false)[0].name);
    tap(a,"+ Grup oluştur");AlertDialog d=ShadowAlertDialog.getLatestAlertDialog();
    ((EditText)locate(d.getWindow().getDecorView(),EditText.class)).setText("Komşularım");d.getButton(-1).performClick();advance(100);
    d=ShadowAlertDialog.getLatestAlertDialog();
    d.getListView().performItemClick(null,2,2);advance(50);
    d.getButton(-1).performClick();advance(120);
    tap(a,"Komşularım  ·  1 kişi  ›");
    Shadows.shadowOf(ShadowAlertDialog.getLatestAlertDialog()).clickOnItem(2);advance(120);
    d=ShadowAlertDialog.getLatestAlertDialog();
    d.getListView().performItemClick(null,3,3);advance(120);
    assertEquals(6,MainActivity.groupSize(a,5));assertEquals(8,MainActivity.groupSize(a,3));
    tap(a,"Komşularım  ·  1 kişi  ›");
    Shadows.shadowOf(ShadowAlertDialog.getLatestAlertDialog()).clickOnItem(2);advance(120);
    d=ShadowAlertDialog.getLatestAlertDialog();
    int last=Directory.SIZES.length;
    d.getListView().performItemClick(null,last,last);advance(120);
    assertFalse(DisplayProfile.settings(a).contains("groupSize.5"));assertEquals(8,MainActivity.groupSize(a,5));
    tap(a,"Bitti");tap(a,"Sayfalı");assertFalse(MainActivity.grouped(a));
    ctl.pause().stop().destroy();
 }
}
