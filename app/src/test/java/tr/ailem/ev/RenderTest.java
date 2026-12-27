package tr.ailem.ev;
import android.content.*;
import android.app.*;
import android.view.*;
import android.graphics.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

@RunWith(RobolectricTestRunner.class)
@Config(manifest=Config.NONE,sdk=35,qualifiers="w360dp-h740dp-port-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class RenderTest{
 static View locate(View v,Class<?> type){
    if(type.isInstance(v))return v;
    if(v instanceof ViewGroup){ViewGroup vg=(ViewGroup)v;for(int i=0;i<vg.getChildCount();i++){View match=locate(vg.getChildAt(i),type);if(match!=null)return match;}}
    return null;
 }
 static void draw(View v,String s)throws Exception{
    render(v,s,360,721);
 }
 static void render(View v,String s,int w,int h)throws Exception{
    v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
    v.layout(0,0,w,h);
    Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
    v.draw(new Canvas(b));
    new java.io.File("out").mkdirs();
    try(java.io.FileOutputStream o=new java.io.FileOutputStream("out/"+s+".png")){b.compress(Bitmap.CompressFormat.PNG,100,o);}
 }
 static byte[] sample(int x,int y)throws Exception{
    java.io.File[] sources=new java.io.File("generated_images").listFiles();
    if(sources==null||sources.length==0){
        Bitmap placeholder=Bitmap.createBitmap(219,265,Bitmap.Config.ARGB_8888);
        placeholder.eraseColor(0xff324568);
        java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
        placeholder.compress(Bitmap.CompressFormat.JPEG,90,bytes);
        return bytes.toByteArray();
    }
    String file=sources[0].getPath();
    byte[] png=java.nio.file.Files.readAllBytes(java.nio.file.Paths.get(file));Bitmap img=BitmapFactory.decodeByteArray(png,0,png.length);
    Bitmap face=Bitmap.createBitmap(img,x,y,219,265);
    java.io.ByteArrayOutputStream bytes=new java.io.ByteArrayOutputStream();
    face.compress(Bitmap.CompressFormat.JPEG,90,bytes);
    return bytes.toByteArray();
 }
 @Test @Config(qualifiers="w320dp-h520dp-port-mdpi") public void tiny()throws Exception{
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();
    MainActivity m=ctl.get();
    m.store.save(new Directory.Person(0,"Fatma",LauncherTest.tel,sample(25,166),0,.5f,.5f,Family.DAUGHTER_IN_LAW));
    m.store.save(new Directory.Person(1,"Mehmet Ali",LauncherTest.tel,sample(269,166),0,.5f,.5f,Family.SON));
    m.store.add(2);m.store.save(new Directory.Person(9,"Yasemin",LauncherTest.tel,null));
    ctl.pause().resume();render(m.root,"tiny",320,512);ctl.pause().stop().destroy();
 }
 @Test public void groupPreview()throws Exception{
    var ctl=Robolectric.buildActivity(MainActivity.class).setup(); MainActivity m=ctl.get();
    m.store.resize(m.store.pages(false)[0],4);m.store.add(4);
    m.store.save(new Directory.Person(0,"Mehmet",LauncherTest.tel,sample(269,166),0,.5f,.5f,Family.SON));
    m.store.save(new Directory.Person(1,"Fatma",LauncherTest.tel,sample(25,166),0,.5f,.5f,Family.DAUGHTER_IN_LAW));
    m.store.save(new Directory.Person(2,"Zafer",LauncherTest.tel,sample(25,525),0,.5f,.5f,Family.GRANDCHILD));
    m.store.save(new Directory.Person(3,"Elif",LauncherTest.tel,sample(269,525),0,.5f,.5f,Family.OTHER));
    m.store.save(new Directory.Person(8,"Ali",LauncherTest.tel,null));
    ctl.pause().resume();draw(m.root,"groups");for(Family f:new Family[]{Family.SON,Family.DAUGHTER_IN_LAW,Family.GRANDCHILD,Family.OTHER})LauncherTest.find(m,f.label);
    ctl.pause().stop().destroy();
 }
 @Test public void screens()throws Exception{
    Application app=RuntimeEnvironment.getApplication();
    Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.CALL_PHONE);
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();
    MainActivity m=ctl.get();ctl.windowFocusChanged(true);
    draw(m.root,"start");m.store.add(2);m.store.add(2);m.store.add(2);m.store.add(2);
    m.store.save(new Directory.Person(0,"Zafer",LauncherTest.tel,sample(25,525),0,.5f,.5f,Family.GRANDCHILD));
    m.store.save(new Directory.Person(1,"Fatma",LauncherTest.tel,sample(25,166),0,.5f,.5f,Family.DAUGHTER_IN_LAW));
    m.store.save(new Directory.Person(8,"Yasemin",LauncherTest.tel,null));
    m.store.save(new Directory.Person(9,"Mehmet Ali",LauncherTest.tel,null,0,.5f,.5f,Family.SON));
    m.store.save(new Directory.Person(16,"Ali",LauncherTest.tel,null));
    m.store.save(new Directory.Person(32,"Deniz",LauncherTest.tel,null));
    ctl.pause().resume();draw(m.root,"home");
    LauncherTest.tap(m,"Diğerleri →");draw(m.root,"other");LauncherTest.advance(710);LauncherTest.tap(m,"İleri →");
    LauncherTest.advance(680);LauncherTest.tap(m,"Ali");draw(m.root,"calling");ctl.pause().stop().destroy();
    CallControl.prefs(app).edit().putString("mode","PROTECTED").commit();
    var incoming=Robolectric.buildActivity(CallActivity.class,new Intent(app,CallActivity.class).putExtra("preview",true)).setup();
    CallActivity call=incoming.get();
    draw(call.root,"incoming");LauncherTest.find(call,"Torunum");
    View answer=LauncherTest.find(call,"Aç");
    LauncherTest.touch(answer,MotionEvent.ACTION_DOWN,8);LauncherTest.advance(750);draw(call.root,"holding");
    LauncherTest.advance(1600);LauncherTest.touch(answer,MotionEvent.ACTION_UP,8);draw(call.root,"talk");LauncherTest.advance(900);
    LauncherTest.hold(call,"Hoparlörü kapat");LauncherTest.find(call,"Hoparlörü aç");
    LauncherTest.hold(call,"Sessize al");LauncherTest.find(call,"Mikrofonu aç");
    LauncherTest.hold(call,"Tuşlar");draw(call.root,"keys");LauncherTest.hold(call,"Geri");
    LauncherTest.advance(950);LauncherTest.hold(call,"Kapat");
    Assert.assertTrue(call.isFinishing());
    incoming.pause().stop().destroy();
    var admin=Robolectric.buildActivity(AdminActivity.class).setup();
    AdminActivity a=admin.get();draw(a.root,"pin");
    ((android.widget.EditText)LauncherTest.find(a,"Yönetici PIN’i")).setText("8652");
    ((android.widget.EditText)LauncherTest.find(a,"PIN’i tekrar girin")).setText("8652");
    LauncherTest.tap(a,"PIN’i kaydet");LauncherTest.waitFor(a,"+ Ekran ekle");
    draw(a.root,"dashboard");
    LauncherTest.tap(a,"Otomatik hoparlör • Açık");Assert.assertFalse(AilemApp.automatic(a));
    LauncherTest.tap(a,"Otomatik hoparlör • Kapalı");Assert.assertTrue(AilemApp.automatic(a));LauncherTest.tap(a,"3. ekran");LauncherTest.tap(a,"+ Ekle");LauncherTest.tap(a,"Kızım");draw(a.root,"edit16");
    android.net.Uri photoUri=android.net.Uri.parse("content://mock.provider/photo/1");
    byte[] raw=java.nio.file.Files.readAllBytes(java.nio.file.Paths.get("out/home.png"));
    Shadows.shadowOf(a.getContentResolver()).registerInputStreamSupplier(photoUri,()->new java.io.ByteArrayInputStream(raw));
    Directory.readPhoto(a.getContentResolver(),photoUri);
    LauncherTest.tap(a,"Fotoğraf seç");
    a.onActivityResult(AdminActivity.PHOTO,Activity.RESULT_OK,new Intent().setData(photoUri));
    LauncherTest.waitFor(a,"Kaldır");
    LauncherTest.tap(a,"Oğlum");
    Assert.assertTrue(LauncherTest.find(a,"✓  Oğlum").isSelected());
    LauncherTest.tap(a,"Yakınlaştır");
    AlertDialog dlg=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
    Assert.assertNotNull(dlg);
    View v=dlg.getWindow().getDecorView();
    android.widget.SeekBar slider=(android.widget.SeekBar)locate(v,android.widget.SeekBar.class);
    Assert.assertNotNull(slider);
    slider.setProgress(150);
    Portrait editor=(Portrait)locate(v,Portrait.class);
    Assert.assertNotNull(editor.preview);
    Assert.assertEquals(2.5f,editor.preview.zoom,.01f);
    dlg.getButton(AlertDialog.BUTTON_POSITIVE).performClick();
    LauncherTest.advance(500);

    ((android.widget.EditText)LauncherTest.find(a,"Ekranda görünecek ad")).setText("Deneme");
    ((android.widget.EditText)LauncherTest.find(a,"Telefon numarası")).setText(LauncherTest.tel);
    LauncherTest.tap(a,"Kaydet");
    Assert.assertEquals(2.5f,a.store.get(17).zoom,.01f);
    Assert.assertEquals(Family.SON,a.store.get(17).family);
    LauncherTest.tap(a,"Deneme");LauncherTest.find(a,"✓  Oğlum");LauncherTest.tap(a,"Gelinim");LauncherTest.tap(a,"Kaydet");
    Assert.assertEquals(Family.DAUGHTER_IN_LAW,a.store.get(17).family);
    org.junit.Assert.assertNotNull(a.store.get(17).image);
    org.junit.Assert.assertTrue(a.store.get(17).image.length>0);
    admin.pause().stop().restart().resume();LauncherTest.find(a,"Yönetici PIN’i");admin.pause().stop().destroy();
 }
 @Test public void layouts()throws Exception{
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();MainActivity m=ctl.get();
    m.store.resize(m.store.pages(false)[0],6);m.store.add(4);m.store.add(8);
    String[] names={"Mehmet","Fatma","Elif","Murat","Zafer","Ayşe","Hasan","Selma"};
    byte[][] imgs={sample(269,166),sample(25,166),sample(269,525),sample(25,525),null,null,null,null};
    for(var p:m.store.pages(false))for(int j=0;j<p.size;j++){
        m.store.save(new Directory.Person(p.base+j,names[j],LauncherTest.tel,imgs[j],0,.5f,.5f,Family.values()[j]));
    }
    ctl.pause().resume();draw(m.root,"six16");for(Family f:Family.MAIN)LauncherTest.find(m,f.label);LauncherTest.tap(m,"Diğerleri →");draw(m.root,"page2");LauncherTest.advance(710);
    LauncherTest.tap(m,"İleri →");draw(m.root,"eight");ctl.pause().stop().destroy();
 }
 @Before public void legacyMode(){
    RuntimeEnvironment.getApplication().getSharedPreferences("display",0).edit().putBoolean("grouped",false).putBoolean("speech",false).commit();
 }
 @Test public void preview17()throws Exception{
    var app=RuntimeEnvironment.getApplication();
    app.getSharedPreferences("display",0).edit().putBoolean("grouped",true).putBoolean("speech",true).commit();
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();MainActivity m=ctl.get();
    m.store.resize(m.store.pages(false)[0],8);m.store.add(6);
    String[] names={"Mehmet","Fatma","Zafer","Elif","Hasan","Ayşe","Selin","Deniz","Emre","Merve"};
    byte[][] pics={sample(269,166),sample(25,166),sample(25,525),sample(269,525)};
    for(int i=0;i<10;i++){
        Family f=i==0?Family.SON:i==1?Family.DAUGHTER:i==3?Family.DAUGHTER_IN_LAW:i==4?Family.OTHER:Family.GRANDCHILD;
        m.store.save(new Directory.Person(i,names[i],LauncherTest.tel,i<4?pics[i]:null,0,.5f,.5f,f));
    }
    ctl.pause().resume();draw(m.root,"home17");LauncherTest.tap(m,"Torunlarım");draw(m.root,"grand17");
    Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.CALL_PHONE);
    LauncherTest.advance(710);LauncherTest.tap(m,"Zafer");draw(m.root,"count20");LauncherTest.tap(m,"Vazgeç");
    ctl.pause().stop().destroy();
    var ac=Robolectric.buildActivity(AdminActivity.class).setup();AdminActivity a=ac.get();
    ((android.widget.EditText)LauncherTest.find(a,"Yönetici PIN’i")).setText("8652");
    ((android.widget.EditText)LauncherTest.find(a,"PIN’i tekrar girin")).setText("8652");
    LauncherTest.tap(a,"PIN’i kaydet");LauncherTest.waitFor(a,"Favoriler ve gruplar");
    draw(a.root,"panel17");LauncherTest.tap(a,"Favoriler ve gruplar");draw(a.root,"admin17");ac.pause().stop().destroy();
 }
 @Test @Config(qualifiers="w320dp-h480dp-port-mdpi")
 public void smallProfileHome()throws Exception{
    var app=RuntimeEnvironment.getApplication();
    DisplayProfile.settings(app).edit().putBoolean("grouped",true).commit();
    DisplayProfile.XL.apply(app);
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();MainActivity m=ctl.get();
    m.store.resize(m.store.pages(false)[0],4);
    String[] names={"Mehmet","ÖMER FARUK","Zafer","Elif"};
    Family[] relatives={Family.SON,Family.GRANDCHILD,Family.OTHER,Family.DAUGHTER_IN_LAW};
    for(int i=0;i<4;i++)m.store.save(new Directory.Person(i,names[i],LauncherTest.tel,i==0?sample(269,166):null,0,.5f,.5f,relatives[i]));
    ctl.pause().resume();render(m.root,"smallHome20",320,460);
    for(String label:names)Assert.assertTrue(LauncherTest.find(m,DisplayProfile.displayName(label)).getHeight()>0);
    Assert.assertEquals(names[1],m.store.get(1).name);
    Assert.assertTrue(((android.widget.TextView)LauncherTest.find(m,"Mehmet")).getTextSize()>=22);
    Assert.assertTrue(((android.widget.TextView)LauncherTest.find(m,"Oğlum")).getTextSize()>=14);
    ctl.pause().stop().destroy();
 }
 @Test public void eightInGroup()throws Exception{
    var app=RuntimeEnvironment.getApplication();
    app.getSharedPreferences("display",0).edit().putBoolean("grouped",true).commit();
    var ctl=Robolectric.buildActivity(MainActivity.class).setup(); MainActivity m=ctl.get();
    m.store.resize(m.store.pages(false)[0],8);
    String[] names={"Deniz","Ece","Mert","Defne","Ali Can","Zeynep Su","Kerem","Elif"};
    for(int i=0;i<8;i++)m.store.save(new Directory.Person(i,names[i],LauncherTest.tel,null,0,.5f,.5f,Family.GRANDCHILD));
    ctl.pause().resume();LauncherTest.tap(m,"Torunlarım");
    Assert.assertNull(LauncherTest.lookup(m.root,"İleri →"));
    for(int h:new int[]{721,512}){
        render(m.root,"eight18-"+h,h==512?320:360,h);
        int[] nav=new int[2];LauncherTest.find(m,"Ana sayfa").getLocationInWindow(nav);
        for(String label:names){
            View name=LauncherTest.find(m,label);int[] xy=new int[2];name.getLocationInWindow(xy);
            Assert.assertTrue(name.getHeight()>0&&xy[1]>=0&&xy[1]+name.getHeight()<=nav[1]);
        }
    }
    m.store.add(2);m.store.save(new Directory.Person(8,"Ozan",LauncherTest.tel,null,0,.5f,.5f,Family.GRANDCHILD));
    m.store.save(new Directory.Person(0,names[0],LauncherTest.tel,sample(25,166),0,.5f,.5f,Family.GRANDCHILD));
    ctl.pause().resume();LauncherTest.advance(750);LauncherTest.tap(m,"Torunlarım");
    render(m.root,"nine18",360,721);
    Assert.assertEquals(LauncherTest.find(m,"Ana sayfa").getHeight(),LauncherTest.find(m,"İleri →").getHeight());
    ctl.pause().stop().destroy();
 }
 @Test public void simpleCallPreview()throws Exception{
    var app=RuntimeEnvironment.getApplication();
    var db=new Directory(app);
    db.save(new Directory.Person(0,"Deniz",LauncherTest.tel,sample(25,525),0,.5f,.5f,Family.GRANDCHILD));
    db.close();
    var ctl=Robolectric.buildActivity(CallActivity.class,new Intent().putExtra("preview",true)).setup();
    CallActivity a=ctl.get();LauncherTest.advance(100);
    draw(a.root,"answer19");render(a.root,"small19",320,480);
    Assert.assertTrue(locate(a.root,Portrait.class).getHeight()>0);
    Assert.assertTrue(LauncherTest.find(a,"Torunum").getHeight()>0);
    LauncherTest.tap(a,"Aç");LauncherTest.advance(1000);draw(a.root,"talk19");
    LauncherTest.tap(a,"Kapat");Assert.assertTrue(a.isFinishing());
    ctl.pause().stop().destroy();
    var admin=Robolectric.buildActivity(AdminActivity.class).setup();AdminActivity panel=admin.get();
    ((android.widget.EditText)LauncherTest.find(panel,"Yönetici PIN’i")).setText("8652");
    ((android.widget.EditText)LauncherTest.find(panel,"PIN’i tekrar girin")).setText("8652");
    LauncherTest.tap(panel,"PIN’i kaydet");LauncherTest.waitFor(panel,"Arama düğmeleri");
    LauncherTest.tap(panel,"Görme profili");draw(panel.root,"vision20");
    LauncherTest.tap(panel,"Büyük  ·  6 kişi");Assert.assertEquals(6,MainActivity.groupSize(panel,3));
    LauncherTest.tap(panel,"Titreşim • Orta");
    AlertDialog feedback=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
    feedback.getListView().performItemClick(null,0,0);LauncherTest.advance(100);
    Assert.assertEquals(0,DisplayProfile.strength(panel));
    LauncherTest.tap(panel,"Bitti");
    LauncherTest.tap(panel,"Arama düğmeleri");draw(panel.root,"options19");
    LauncherTest.tap(panel,"Korumalı kullanım");Assert.assertTrue(CallControl.extras(panel));
    LauncherTest.tap(panel,"Özel kullanım");LauncherTest.tap(panel,"Kapat • Tek dokunuş");
    AlertDialog dlg=org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog();
    dlg.getListView().performItemClick(null,2,2);LauncherTest.advance(100);
    Assert.assertEquals(1500,CallControl.END.delay(panel));Assert.assertEquals(0,CallControl.ANSWER.delay(panel));
    LauncherTest.tap(panel,"Kolay kullanım");Assert.assertFalse(CallControl.extras(panel));
    LauncherTest.tap(panel,"Ek düğmeler • Kapalı");Assert.assertTrue(CallControl.extras(panel));
    LauncherTest.tap(panel,"Bitti");LauncherTest.find(panel,"Arama düğmeleri");
    admin.pause().stop().destroy();
 }
}
