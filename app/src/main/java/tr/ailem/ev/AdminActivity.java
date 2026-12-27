package tr.ailem.ev;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.provider.Settings;
import android.text.*;
import android.util.Base64;
import android.view.*;
import android.view.inputmethod.InputMethodManager;
import android.widget.*;
import java.security.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import tr.ailem.ev.Directory.Person;

public final class AdminActivity extends Base {
    static final int BOOK=21,PHOTO=22,PERMISSION=23;
    private LinearLayout panel;
    private SharedPreferences prefs;
    private boolean unlocked,working,picking;
    private int slot=-1;
    private EditText name,number;
    private Family chosen=Family.OTHER;
    private final TextView[] options=new TextView[Family.MAIN.length];
    private TextView moreOption;
    private byte[] picture;
    private float zoom=0,cx=.5f,cy=.5f;
    private LinearLayout preview;
    private TextView save;
    private int generation;
    private long awayAt;
    private static final String[] positions={"Sol üst","Sağ üst","Sol alt","Sağ alt"};

    protected void onCreate(Bundle b){
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        prefs=getSharedPreferences("access",MODE_PRIVATE);
        login(false);
    }
    protected void onStop(){
        awayAt=SystemClock.elapsedRealtime();
        if(!picking&&unlocked&&!isFinishing()){unlocked=false;login(false);}
        super.onStop();
    }
    protected void onStart(){
        super.onStart();
        if(awayAt!=0 && SystemClock.elapsedRealtime()-awayAt>120000){
            unlocked=false;login(false);
        }
        awayAt=0;
    }
    private void layout(String title){
        generation++;
        InputMethodManager im=(InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
        if(im!=null)im.hideSoftInputFromWindow(root.getWindowToken(),0);
        root.removeAllViews();
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
        panel=column();panel.setPadding(dp(16),dp(18),dp(16),dp(24));
        scroll.addView(panel,size(W,H));root.addView(scroll,size(W,W));
        heading(title,29,WHITE);
    }
    private void heading(String value,int sp,int tint){
        TextView t=label(value,sp,tint);t.setGravity(Gravity.START);panel.addView(t,size(W,H));space(panel,8);
    }
    private void help(String s){
        TextView t=label(s,16,MUTED);t.setTypeface(android.graphics.Typeface.DEFAULT);t.setGravity(Gravity.START);
        t.setLineSpacing(dp(2),1);panel.addView(t,size(W,H));space(panel,14);
    }
    private TextView action(String value,int color,View.OnClickListener f){
        TextView t=button(value,color,color==YELLOW||color==WHITE?BLACK:WHITE,21,f);
        panel.addView(t,size(W,dp(58)));space(panel,10);return t;
    }
    private EditText input(String hint,int type,int limit){
        EditText e=new EditText(this);e.setInputType(type);e.setHint(hint);e.setTextColor(WHITE);e.setHintTextColor(MUTED);
        e.setTextSize(20);e.setSingleLine(true);e.setSaveEnabled(false);
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        e.setBackground(shape(0xff131720,0xff778093,12));e.setPadding(dp(12),dp(10),dp(12),dp(10));
        panel.addView(e,size(W,dp(60)));space(panel,12);return e;
    }
    private static String encode(byte[] v){return Base64.encodeToString(v,Base64.NO_WRAP);}
    private static byte[] hash(String pin,byte[] salt,String algorithm)throws GeneralSecurityException{
        PBEKeySpec spec=new PBEKeySpec(pin.toCharArray(),salt,90000,160);
        try{return SecretKeyFactory.getInstance(algorithm).generateSecret(spec).getEncoded();}
        finally{spec.clearPassword();}
    }
    private void login(boolean changing){
        managing=false;slot=-1;screenId=-1;working=false;
        boolean create=changing||!prefs.contains("hash");
        layout(create?"Yönetici PIN’i oluştur":"Yönetici girişi");
        help(create?"4–8 rakam seçin. Bu PIN yalnızca kişileri düzenlemek için gerekli. Güvenli bir yerde saklayın.":"Kişi eklemek veya ayarları düzenlemek için PIN girin.");
        int fmt=InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD;
        EditText first=input("Yönetici PIN’i",fmt,8);
        EditText again=create?input("PIN’i tekrar girin",fmt,8):null;
        action(create?"PIN’i kaydet":"Giriş yap",YELLOW,v->{
            if(working)return;
            String pin=first.getText().toString();
            if(!pin.matches("[0-9]{4,8}")){first.setError("4–8 rakam girin.");return;}
            if(create&&!pin.equals(again.getText().toString())){again.setError("PIN’ler aynı olmalı.");return;}
            if(!create&&prefs.getLong("retry",0)>System.currentTimeMillis()){note("Lütfen 30 saniye bekleyin.");return;}
            working=true;v.setEnabled(false);
            int id=generation;
            new Thread(()->{
                try{
                    byte[] salt;
                    String algorithm;
                    if(create){salt=new byte[16];new SecureRandom().nextBytes(salt);
                        algorithm=Build.VERSION.SDK_INT>=26?"PBKDF2WithHmacSHA256":"PBKDF2WithHmacSHA1";}
                    else{salt=Base64.decode(prefs.getString("salt",""),Base64.NO_WRAP);algorithm=prefs.getString("algorithm","PBKDF2WithHmacSHA1");}
                    byte[] key=hash(pin,salt,algorithm);
                    boolean ok=create||MessageDigest.isEqual(key,Base64.decode(prefs.getString("hash",""),Base64.NO_WRAP));
                    runOnUiThread(()->{
                        if(isDestroyed()||isFinishing()||generation!=id)return;
                        working=false;v.setEnabled(true);
                        if(!ok){
                            int errors=prefs.getInt("errors",0)+1;
                            prefs.edit().putInt("errors",errors%5).putLong("retry",errors>=5?System.currentTimeMillis()+30000:0).apply();
                            first.setText("");first.setError(errors>=5?"30 saniye sonra tekrar deneyin.":"PIN hatalı.");return;
                        }
                        SharedPreferences.Editor change=prefs.edit().remove("errors").remove("retry");
                        if(create)change.putString("salt",encode(salt)).putString("hash",encode(key)).putString("algorithm",algorithm);
                        if(!change.commit()){note("PIN kaydedilemedi.");return;}
                        unlocked=true;dashboard();
                    });
                }catch(Exception e){runOnUiThread(()->{if(!isDestroyed()&&id==generation){working=false;v.setEnabled(true);note("PIN kontrolü tamamlanamadı.");}});}
            }).start();
        });
        action("Vazgeç",DARK,v->{if(changing)dashboard();else finish();});
    }
    private Speech speaker;
    private boolean managing;
    protected void onPause(){if(speaker!=null)speaker.stop();super.onPause();}
    protected void onDestroy(){if(speaker!=null)speaker.close();super.onDestroy();}
    private void navigation(){
        SharedPreferences display=getSharedPreferences("display",0);
        boolean grouped=MainActivity.grouped(this);
        heading("Ana ekran düzeni",21,YELLOW);
        LinearLayout modes=row();panel.addView(modes,size(W,dp(56)));
        for(int i=0;i<2;i++){
            if(i==1)space(modes,9);
            boolean useGroups=i==0;
            boolean selected=grouped==useGroups;
            TextView t=button((selected?"✓  ":"")+(useGroups?"Gruplu":"Sayfalı"),selected?YELLOW:DARK,selected?BLACK:WHITE,21,v->{
                display.edit().putBoolean("grouped",useGroups).apply();dashboard();
            });
            t.setSelected(selected);modes.addView(t,wide());
        }
        space(panel,10);
        help(grouped?"Üstte 4 sabit favori, altta aile grupları. 30 saniye işlem yapılmazsa ana sayfa açılır.":"Kişiler aşağıdaki ekran sırasıyla gösterilir. 30 saniye işlem yapılmazsa ilk sayfa açılır.");
        action("Favoriler ve gruplar",WHITE,v->manage());
        action("Görme profili",WHITE,v->vision());
        boolean speech=Speech.enabled(this);
        action(speech?"Sesli yönlendirme • Açık":"Sesli yönlendirme • Kapalı",speech?0xff00633c:DARK,v->{
            if(speaker!=null)speaker.close();
            display.edit().putBoolean("speech",!speech).apply();dashboard();
        });
        if(speech){
            action("Türkçe sesi dene",DARK,v->{
                if(speaker==null)speaker=new Speech(this);
                speaker.speak("Ana sayfa. Torunlarım.",true);
            });
            help("Grup ve kişi adları sesli okunur. Telefonda yüklü Türkçe ses ve açık medya sesi gerekir.");
        }
    }
    private void vision(){
        if(!unlocked)return;
        managing=true;layout("Görme profili");
        DisplayProfile current=DisplayProfile.current(this);
        help("Yazı boyutu, kart aralığı ve grupların varsayılan kişi sayısı birlikte değişir. Özel grup ve ekran ayarları korunur.");
        for(DisplayProfile p:DisplayProfile.values()){
            boolean active=current==p;
            TextView choice=action((active?"✓  ":"")+p.title+"  ·  "+p.capacity+" kişi",active?YELLOW:DARK,v->{
                if(!unlocked)return;
                p.apply(this);vision();
            });
            choice.setSelected(active);
        }
        help("Büyük ve Çok büyük profilleri sesli yönlendirmeyi açar. İsterseniz aşağıdan değiştirebilirsiniz.");
        boolean speech=Speech.enabled(this);
        action(speech?"Sesli yönlendirme • Açık":"Sesli yönlendirme • Kapalı",speech?0xff00633c:DARK,v->{
            DisplayProfile.settings(this).edit().putBoolean("speech",!speech).apply();vision();
        });
        String[] values={"Kapalı","Hafif","Orta","Belirgin"};
        int id=generation,selected=DisplayProfile.strength(this);
        action("Titreşim • "+values[selected],WHITE,v->{
            new AlertDialog.Builder(this).setTitle("Dokunma geri bildirimi")
                .setSingleChoiceItems(values,selected,(dialog,k)->{
                    dialog.dismiss();
                    if(validMenu(id)){
                        DisplayProfile.settings(this).edit().putInt("feedback",k).apply();
                        DisplayProfile.vibrate(root);vision();
                    }
                }).setNegativeButton("Vazgeç",null).show();
        });
        help("Titreşim hissi telefon modeline ve Android’in dokunma ayarlarına bağlıdır.");
        action("Bitti",YELLOW,v->dashboard());
    }
    private void manage(){
        if(!unlocked)return;
        managing=true;layout("Favoriler ve gruplar");
        action("← Yönetici paneli",DARK,v->dashboard());
        heading("Sabit favoriler",22,YELLOW);
        help("Konuma dokunup kişiyi seçin. İki favorinin yerini değiştirmek için birini diğerinin konumuna seçin.");
        Person[] pins=store.favorites(false);
        for(int r=0;r<2;r++){
            LinearLayout line=row();panel.addView(line,size(W,dp(80)));
            for(int col=0;col<2;col++){
                if(col>0)space(line,8);
                int pos=r*2+col;
                Person p=pins[pos];
                LinearLayout cell=column();
                clickable(cell,p==null?DARK:p.family.color,WHITE,12,v->chooseFavorite(pos));
                cell.setPadding(dp(5),dp(5),dp(5),dp(5));
                int ink=p==null?WHITE:p.family.ink;
                TextView loc=label(positions[pos],15,ink);fit(loc,16);cell.addView(loc,size(W,dp(25)));
                TextView who=label(p==null?"+ Seç":p.name,22,ink);fit(who,23);cell.addView(who,tall());
                line.addView(cell,wide());
            }
            space(panel,9);
        }
        heading("Aile grupları",22,YELLOW);
        help("Hazır gruplar yakınlığa göre oluşur. İsimlerini değiştirebilirsiniz. Özel gruplara aynı kişiyi de ekleyebilirsiniz. Sayfa başına kişi sayısını değiştirmek için gruba dokunun. Boş gruplar ana ekranda görünmez.");
        action("+ Grup oluştur",YELLOW,v->circleName(null));
        for(Directory.Circle group:store.circles(false)){
            TextView item=button(group.title+"  ·  "+group.count+" kişi  ›",group.color(),group.ink(),21,v->groupMenu(group));
            panel.addView(item,size(W,dp(59)));space(panel,9);
        }
        action("Bitti",WHITE,v->dashboard());
    }
    private String[] names(Person[] people){
        String[] names=new String[people.length];
        for(int i=0;i<names.length;i++){
            Person p=people[i];
            names[i]=p.name+" • "+p.family.label+"  ("+p.phone.substring(p.phone.length()-4)+")";
        }
        return names;
    }
    private boolean validMenu(int id){return unlocked&&managing&&generation==id&&!isFinishing();}
    private void chooseFavorite(int position){
        Person[] people=store.contacts();
        if(people.length==0){note("Önce bir ekrana kişi ekleyin.");return;}
        int id=generation;
        new AlertDialog.Builder(this).setTitle(positions[position]+" favorisi")
           .setItems(names(people),(d,index)->{
               if(validMenu(id)){store.pin(position,people[index].slot);manage();}
           }).setNegativeButton("Vazgeç",null)
           .setNeutralButton("Boş bırak",(d,k)->{if(validMenu(id)){store.pin(position,-1);manage();}}).show();
    }
    private void circleName(Directory.Circle group){
        int id=generation;
        EditText field=new EditText(this);field.setSingleLine();field.setSaveEnabled(false);
        field.setHint("Örn. Mehmet’in ailesi");
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(22)});
        if(group!=null)field.setText(group.title);
        field.setSelection(field.length());
        LinearLayout box=column();box.setPadding(dp(22),dp(12),dp(22),0);box.addView(field,size(W,dp(55)));
        AlertDialog dlg=new AlertDialog.Builder(this).setTitle(group==null?"Yeni grup":"Grup adı")
             .setView(box).setNegativeButton("Vazgeç",null).setPositiveButton("Kaydet",null).create();
        dlg.show();dlg.getButton(-1).setOnClickListener(v->{
            if(!validMenu(id)){dlg.dismiss();return;}
            try{
                int saved=store.saveCircle(group==null?0:group.id,field.getText().toString());
                dlg.dismiss();manage();
                if(group==null)for(Directory.Circle g:store.circles(false))if(g.id==saved)members(g);
            }catch(IllegalArgumentException e){field.setError("Farklı bir grup adı yazın.");}
        });
    }
    private void groupMenu(Directory.Circle group){
        int id=generation;
        String capacity="Sayfa başına kişi sayısı · "+MainActivity.groupSize(this,group.id);
        String[] choices=group.id<=4?new String[]{"Kişileri göster","Adını değiştir",capacity}:
            new String[]{"Kişileri seç","Adını değiştir",capacity,"Grubu sil"};
        new AlertDialog.Builder(this).setTitle(group.title).setItems(choices,(d,k)->{
            if(!validMenu(id))return;
            if(k==0)members(group);
            else if(k==1)circleName(group);
            else if(k==2)chooseGroupSize(group);
            else new AlertDialog.Builder(this).setTitle(group.title+" silinsin mi?")
                .setMessage("Sadece grup silinir. Kişiler kayıtlı kalır.").setNegativeButton("Vazgeç",null)
                .setPositiveButton("Sil",(dialog,x)->{if(validMenu(id)){store.removeCircle(group.id);getSharedPreferences("display",0).edit().remove("groupSize."+group.id).apply();manage();}}).show();
        }).setNegativeButton("Vazgeç",null).show();
    }
    private void chooseGroupSize(Directory.Circle group){
        int id=generation,selected=-1;
        int current=MainActivity.groupSize(this,group.id);
        String key="groupSize."+group.id;
        String[] items=new String[Directory.SIZES.length+1];
        for(int i=0;i<Directory.SIZES.length;i++){
            items[i]=Directory.SIZES[i]+" kişi";
            if(current==Directory.SIZES[i])selected=i;
        }
        items[Directory.SIZES.length]="Profile göre · "+DisplayProfile.current(this).capacity+" kişi";
        if(!DisplayProfile.settings(this).contains(key))selected=Directory.SIZES.length;
        new AlertDialog.Builder(this).setTitle(group.title+" · Sayfa başına kişi sayısı")
            .setSingleChoiceItems(items,selected,(dialog,i)->{
                if(validMenu(id)){
                    SharedPreferences.Editor e=DisplayProfile.settings(this).edit();
                    if(i==Directory.SIZES.length)e.remove(key);else e.putInt(key,Directory.SIZES[i]);
                    e.apply();
                    note(group.title+" · Sayfa başına "+items[i]);
                }
                dialog.dismiss();
            }).setNegativeButton("Vazgeç",null).show();
    }
    private void members(Directory.Circle group){
        int id=generation;
        Person[] people=store.contacts();
        if(people.length==0){note("Önce bir ekrana kişi ekleyin.");return;}
        java.util.HashSet<Integer> current=store.selected(group.id);
        String[] titles=names(people);
        AlertDialog.Builder dialog=new AlertDialog.Builder(this).setTitle(group.title);
        if(group.id<=4){
            StringBuilder body=new StringBuilder();
            for(int i=0;i<people.length;i++)if(current.contains(people[i].slot))body.append(titles[i]).append("\n");
            body.append("\nBu grubun üyeleri kişinin yakınlık bilgisine göre belirlenir.");
            dialog.setMessage(body).setPositiveButton("Tamam",null).show();return;
        }
        boolean[] chosen=new boolean[people.length];
        for(int i=0;i<people.length;i++)chosen[i]=current.contains(people[i].slot);
        dialog.setMultiChoiceItems(titles,chosen,(d,i,checked)->chosen[i]=checked)
              .setNegativeButton("Vazgeç",null).setPositiveButton("Kaydet",(d,k)->{
                  if(validMenu(id)){store.setMembers(group.id,people,chosen);manage();}
              }).show();
    }
    private void dashboard(){
        if(!unlocked){finish();return;}
        managing=false;slot=-1;screenId=-1;picture=null;working=false;
        layout("Ailem  /  Yönetici");
        action("Aile ekranına dön",YELLOW,v->finish());
        if(!allowed()){
            action("Arama izni ver",WHITE,v->requestPermissions(new String[]{android.Manifest.permission.CALL_PHONE},PERMISSION));
        }else heading("✓  Arama izni açık",16,0xff86eaba);
        space(panel,8);navigation();screenList();
        heading("Görüşme sesi",21,YELLOW);
        TextView speakerMode=action("",DARK,v->{
            AilemApp.automatic(this,!AilemApp.automatic(this));
            showMode((TextView)v);
        });
        showMode(speakerMode);
        help("Açıkken giden aramada ve gelen aramayı yanıtlayınca ses hoparlöre geçer. Çevredekiler konuşmayı duyabilir. Kapalıyken telefonun ses ayarı kullanılır.");
        phoneSetup();
        space(panel,18);heading("Telefon ayarları",22,WHITE);
        help("Önce bir kişiyi aramayı deneyin. Ana ekran ayarlarında Ailem’i seçin. Eski ana ekrana dönmek için aynı yerden önceki uygulamayı seçin.");
        action("Ana ekranı seç",WHITE,v->open(new Intent(Settings.ACTION_HOME_SETTINGS)));
        action("Telefon izni ayarları",DARK,v->appInfo());
        action("Yönetici PIN’ini değiştir",DARK,v->login(true));
        help("Yönetici panelini açmak için ana ekranda Ailem yazısına basılı tutun.");
        action("Aile ekranına dön",YELLOW,v->finish());
    }
    private int screenId=-1, screenNumber,screenSize;
    private void screenList(){
        Directory.Page[] all=store.pages(false);
        int total=0;for(Directory.Page page:all)total+=page.used;
        heading("Ekranlar  •  "+total+" kişi",22,YELLOW);
        help("Kişi eklemek için bir ekran seçin. Grup başına kişi sayısını Favoriler ve gruplar bölümünden ayarlayın.");
        action("+ Ekran ekle",WHITE,v->newPage());
        for(int i=0;i<all.length;i++){
            Directory.Page p=all[i];
            LinearLayout tile=column();tile.setPadding(dp(13),dp(9),dp(13),dp(9));
            clickable(tile,DARK,0,14,v->showPage(p.id));
            LinearLayout line=row();
            TextView title=label((i+1)+". ekran",21,WHITE);title.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);fit(title,21);
            line.addView(title,wide());
            TextView sizeText=label(p.used+" / "+p.size+" kişi  ›",18,YELLOW);fit(sizeText,19);
            line.addView(sizeText,size(dp(112),W));tile.addView(line,size(W,dp(32)));
            StringBuilder names=new StringBuilder();
            if(p.used>0)for(Person person:store.load(p,false))if(person!=null){
                if(names.length()>0)names.append("  ·  ");names.append(person.name);
            }
            TextView hint=label(p.used==0?"Boş ekran":names.toString(),16,MUTED);
            hint.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);hint.setSingleLine(true);
            hint.setEllipsize(TextUtils.TruncateAt.END);hint.setTypeface(android.graphics.Typeface.DEFAULT);
            tile.addView(hint,size(W,dp(27)));panel.addView(tile,size(W,H));space(panel,9);
        }
        if(all.length>1&&total>0){
            action("Boşlukları doldur",DARK,v->{
                int g=generation;
                new AlertDialog.Builder(this).setTitle("Kişiler sırayla yerleştirilsin mi?")
                    .setMessage("Kişiler ilk ekrandan başlayarak sırayla boş yerlere taşınır. Sıralama korunur. Bazı kişilerin ekranı veya konumu değişebilir.")
                    .setNegativeButton("Vazgeç",null).setPositiveButton("Yerleştir",(d,k)->{
                        if(unlocked&&g==generation)try{store.pack();dashboard();}catch(RuntimeException ex){note("Yerleştirilemedi.");}
                    }).show();
            });
        }
        help("Ana ekran son dokunuştan 1 dakika sonra kararır. Tekrar aydınlatmak için ekrana dokunun.");
    }
    private void newPage(){
        int g=generation;
        String[] choices={"1 kişi","2 kişi","4 kişi","6 kişi","8 kişi"};
        new AlertDialog.Builder(this).setTitle("Yeni ekranda kaç kişi olsun?")
            .setItems(choices,(d,i)->{
                if(unlocked&&g==generation)try{showPage(store.add(Directory.SIZES[i]));}
                catch(RuntimeException e){note("Ekran eklenemedi.");}
            }).setNegativeButton("Vazgeç",null).show();
    }
    private void showPage(int id){
        if(!unlocked)return;
        Directory.Page[] all=store.pages(false);
        for(int i=0;i<all.length;i++)if(all[i].id==id){
            screenNumber=i+1;screenId=id;slot=-1;picture=null;working=false;
            Directory.Page page=all[i];int n=screenSize=page.size;
            layout(screenNumber+". ekran");
            action("← Tüm ekranlar",DARK,v->dashboard());
            heading("Bu ekrandaki kişi sayısı",20,YELLOW);
            LinearLayout menu=row();panel.addView(menu,size(W,dp(56)));
            for(int count:Directory.SIZES){
                if(count!=1)space(menu,6);
                TextView choice=button(""+count,n==count?YELLOW:DARK,n==count?BLACK:WHITE,26,v->{
                    if(count==n)return;
                    try{
                        if(store.resize(page,count))showPage(id);
                        else error("Bu ekranda "+page.used+" kişi var","Önce fazla kişileri başka bir ekrana taşıyın. Hiçbir kişi silinmedi.");
                    }catch(RuntimeException ex){note("Ekran değiştirilemedi.");}
                });
                choice.setContentDescription(count+" kişi"+(n==count?", seçili":""));
                choice.setSelected(n==count);menu.addView(choice,wide());
            }
            space(panel,10);
            help(n==1?"Tek büyük kart":n==2?"Üst üste iki büyük kart":"2 sütun, "+n/2+" sıra. "+(n>=6?"Kısa isimler daha büyük görünür.":""));
            Person[] records=store.load(page,false);
            int columns=n>=4?2:1;
            for(int row=0;row<n;row+=columns){
                LinearLayout pair=row();panel.addView(pair,size(W,dp(96)));space(panel,8);
                for(int c=0;c<columns;c++){
                    final int k=row+c;
                    if(c==1)space(pair,9);
                    Person p=records[k];LinearLayout cell=column();cell.setGravity(Gravity.CENTER);
                    int bg=p==null?DARK:p.family.color;
                    int fg=p==null?MUTED:p.family.ink;
                    clickable(cell,bg,p==null?0:0xff8895a8,13,v->edit(page.base+k));
                    cell.setPadding(dp(6),dp(5),dp(6),dp(5));
                    TextView pos=label(position(k,n)+(p==null?"":" • "+p.family.label),15,fg);fit(pos,16);
                    cell.addView(pos,size(W,dp(24)));
                    TextView t=label(p==null?"+ Ekle":p.name,21,p==null?YELLOW:fg);fit(t,23);
                    cell.addView(t,size(W,dp(36)));
                    if(p!=null){TextView num=label(p.phone,16,fg);fit(num,16);cell.addView(num,size(W,dp(23)));}
                    pair.addView(cell,wide());
                }
            }
            space(panel,6);
            action("Bitti",YELLOW,v->dashboard());
            if(page.used==0&&all.length>1)action("Boş ekranı sil",RED,v->{
                int g=generation;
                new AlertDialog.Builder(this).setTitle(screenNumber+". ekran silinsin mi?")
                  .setPositiveButton("Sil",(d,k)->{if(unlocked&&g==generation){store.remove(page);dashboard();}})
                  .setNegativeButton("Vazgeç",null).show();
            });
            return;
        }
        dashboard();
    }
    private void movePerson(Person person){
        int g=generation;
        java.util.ArrayList<String> choices=new java.util.ArrayList<>();
        java.util.ArrayList<Integer> targets=new java.util.ArrayList<>();
        Directory.Page[] pages=store.pages(false);
        for(int i=0;i<pages.length;i++){
            Directory.Page p=pages[i];if(p.used==p.size)continue;
            Person[] records=store.load(p,false);
            for(int j=0;j<p.size;j++)if(records[j]==null){
                choices.add((i+1)+". ekran  •  "+position(j,p.size));
                targets.add(p.base+j);
            }
        }
        if(choices.isEmpty()){note("Önce boş bir konum veya ekran ekleyin.");return;}
        new AlertDialog.Builder(this).setTitle(person.name+" için boş yer seçin")
          .setItems(choices.toArray(new String[0]),(d,i)->{
              if(g!=generation||!unlocked||working)return;
              int target=targets.get(i);
              try{store.move(person.slot,target);showPage(target/8+1);}
              catch(RuntimeException ex){note("Kişi taşınamadı.");}
          }).setNegativeButton("Vazgeç",null).show();
    }
    private void showMode(TextView t){
        boolean on=AilemApp.automatic(this);
        t.setText(on?"Otomatik hoparlör • Açık":"Otomatik hoparlör • Kapalı");
        t.setBackground(shape(on?0xff00633c:DARK,WHITE,14));
        t.setContentDescription(t.getText().toString()+(on?". Kapatmak için dokunun.":". Açmak için dokunun."));
    }
    private void callSettings(){
        if(!unlocked)return;
        managing=true;layout("Arama düğmeleri");
        action("← Yönetici paneli",DARK,v->dashboard());
        SharedPreferences settings=CallControl.prefs(this);
        CallControl.Mode mode=CallControl.mode(this);
        for(CallControl.Mode option:CallControl.Mode.values()){
            boolean current=option==mode;
            action((current?"✓  ":"")+option.title,current?YELLOW:DARK,v->{
                settings.edit().putString("mode",option.name()).apply();callSettings();
            }).setSelected(current);
        }
        if(mode==CallControl.Mode.EASY)help("Aç ve Kapat için bir kez dokunun. Reddet için 1 saniye basılı tutun.");
        else if(mode==CallControl.Mode.PROTECTED)help("Görüşme düğmelerini 1,5 saniye basılı tutun.");
        else help("Her işlem için tek dokunuş veya basılı tutma süresi seçin.");
        boolean extras=CallControl.extras(this);
        action("Ek düğmeler • "+(extras?"Açık":"Kapalı"),extras?0xff00633c:DARK,v->{
            settings.edit().putBoolean("extras."+mode.name(),!extras).apply();callSettings();
        });
        help("Hoparlör, mikrofon ve tuş takımını görüşme ekranında gösterir. Otomatik hoparlör ayarı değişmez.");
        action("Arama ekranını dene",WHITE,v->startActivity(new Intent(this,CallActivity.class).putExtra("preview",true)));
        if(mode==CallControl.Mode.CUSTOM){
            final int id=generation;
            for(CallControl option:CallControl.values()){
                int duration=option.delay(this);
                action(option.title+" • "+CallControl.describe(duration),DARK,v->{
                    String[] items=new String[CallControl.TIMES.length];
                    int chosen=0;
                    for(int i=0;i<items.length;i++){
                        items[i]=CallControl.describe(CallControl.TIMES[i]);
                        if(option.delay(this)==CallControl.TIMES[i])chosen=i;
                    }
                    new AlertDialog.Builder(this).setTitle(option.title).setSingleChoiceItems(items,chosen,(dialog,i)->{
                        dialog.dismiss();
                        if(validMenu(id)){
                            settings.edit().putInt("delay."+option.name(),CallControl.TIMES[i]).apply();
                            ((TextView)v).setText(option.title+" • "+items[i]);
                        }
                    }).setNegativeButton("Vazgeç",null).show();
                });
            }
        }
        action("Bitti",YELLOW,v->dashboard());
    }
    private void phoneSetup(){
        space(panel,10);heading("Gelen aramalar",22,YELLOW);
        boolean dialer=defaultDialer(this);
        android.app.NotificationManager nm=getSystemService(android.app.NotificationManager.class);
        boolean notifications=PhoneService.notificationsOn(this);
        if(dialer)heading("✓  Ailem telefon uygulaması",16,0xff86eaba);
        else help("Büyük Aç ve Reddet düğmeleri için Ailem’i varsayılan telefon uygulaması seçin. Bu seçim tüm normal telefon görüşmelerini etkiler.");
        help("Arama düğmeleri • "+CallControl.mode(this).title);
        action("Arama düğmeleri",WHITE,v->callSettings());
        action("Arama ekranını dene",DARK,v->startActivity(new Intent(this,CallActivity.class).putExtra("preview",true)));
        if(!notifications){
            help("Çağrı bildirimleri kapalı. Önce bildirimlere izin verin.");
            if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
                action("Bildirim izni ver",WHITE,v->requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},79));
            }
            if(Build.VERSION.SDK_INT>=26){
                action("Bildirim ayarları",DARK,v->open(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())));
            }else action("Bildirim ayarları",DARK,v->appInfo());
        }else if(!dialer){
            action("Gelen aramaları etkinleştir",WHITE,v->{
                try{
                    if(Build.VERSION.SDK_INT>=29){
                        android.app.role.RoleManager rm=getSystemService(android.app.role.RoleManager.class);
                        if(rm==null||!rm.isRoleAvailable(android.app.role.RoleManager.ROLE_DIALER)){defaults();return;}
                        startActivityForResult(rm.createRequestRoleIntent(android.app.role.RoleManager.ROLE_DIALER),80);
                    }else startActivityForResult(new Intent(android.telecom.TelecomManager.ACTION_CHANGE_DEFAULT_DIALER)
                      .putExtra(android.telecom.TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME,getPackageName()),80);
                }catch(RuntimeException ex){defaults();}
            });
        }
        if(dialer&&Build.VERSION.SDK_INT>=34&&nm!=null&&!nm.canUseFullScreenIntent()){
            help("Kilit ekranında aramayı büyük görmek için tam ekran bildirimlerini açın.");
            action("Tam ekran izni",WHITE,v->open(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,Uri.parse("package:"+getPackageName()))));
        }
        if(dialer) action("Telefon uygulamasını değiştir",DARK,v->defaults());
    }
    private void defaults(){
        if(Build.VERSION.SDK_INT>=24)open(new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS));
        else open(new Intent(Settings.ACTION_SETTINGS));
    }
    private void open(Intent intent){
        try{startActivity(intent);}catch(RuntimeException e){note("Telefonun Ayarlar uygulamasını açın.");}
    }
    private void appInfo(){open(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));}
    public void onRequestPermissionsResult(int code,String[] perms,int[] result){
        super.onRequestPermissionsResult(code,perms,result);
        if(code==79&&unlocked){dashboard();return;}
        if(code==PERMISSION&&unlocked){
            dashboard();
            if(!allowed())new AlertDialog.Builder(this).setTitle("Telefon izni kapalı").setMessage("Arama için İzinler bölümünde Telefon iznini açın.")
                .setPositiveButton("Ayarları aç",(d,i)->appInfo()).setNegativeButton("Kapat",null).show();
        }
    }
    private String position(int k,int count){
        if(count>=6)return (k/2+1)+". sıra "+(k%2==0?"sol":"sağ");
        return count==1?"Tam ekran":count==2?(k%2==0?"Üst":"Alt"):positions[k%4];
    }
    private void groupButtons(Family value){
        heading("Yakınlık",21,WHITE);
        for(int r=0;r<Family.MAIN.length;r+=2){
            LinearLayout line=row();panel.addView(line,size(W,dp(56)));
            for(int i=r;i<r+2;i++){
                if(i!=r)space(line,9);
                Family f=Family.MAIN[i];
                options[i]=button(f.label,f.color,f.ink,21,v->choose(f));
                line.addView(options[i],wide());
            }
            space(panel,9);
        }
        moreOption=action("Diğer aile bağları",DARK,v->moreFamily());
        choose(value);
    }
    private void moreFamily(){
        final int id=generation;
        String[] labels=new String[Family.MORE.length];
        for(int i=0;i<labels.length;i++)labels[i]=(chosen==Family.MORE[i]?"✓  ":"")+Family.MORE[i].label;
        new AlertDialog.Builder(this).setTitle("Yakınlık seçin")
          .setItems(labels,(d,i)->{if(unlocked&&generation==id)choose(Family.MORE[i]);})
          .setPositiveButton("Kendin yaz",(d,i)->{if(unlocked&&generation==id)customFamily();})
          .setNegativeButton("Vazgeç",null).show();
    }
    private void customFamily(){
        final int id=generation;
        EditText text=new EditText(this);
        text.setSingleLine(true);text.setSaveEnabled(false);
        text.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        text.setHint("Örn. Büyük kızım");
        text.setFilters(new InputFilter[]{new InputFilter.LengthFilter(16)});
        if(chosen.key.startsWith("custom:"))text.setText(chosen.label);
        text.setSelection(text.length());
        LinearLayout box=column();box.setPadding(dp(22),dp(10),dp(22),0);
        box.addView(text,size(W,dp(55)));
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Yakınlığı yazın").setView(box)
           .setMessage("En fazla 16 karakter. Kısa ifadeler daha büyük görünür.")
           .setNegativeButton("Vazgeç",null).setPositiveButton("Uygula",null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(!unlocked||generation!=id){dialog.dismiss();return;}
            String label=text.getText().toString().trim();
            if(label.isEmpty()){text.setError("Yakınlığı yazın.");return;}
            choose(Family.custom(label));dialog.dismiss();
        });
    }
    private void choose(Family value){
        chosen=value;
        boolean extra=true;
        for(int i=0;i<Family.MAIN.length;i++){
            Family f=Family.MAIN[i];
            TextView t=options[i];
            boolean selected=f==value;
            if(selected)extra=false;
            t.setText((selected?"✓  ":"")+f.label);t.setSelected(selected);
            t.setContentDescription(f.label+(selected?", seçili":""));
            android.graphics.drawable.GradientDrawable bg=shape(f.color,0,13);
            if(selected)bg.setStroke(dp(3),WHITE);
            t.setBackground(bg);
        }
        moreOption.setText(extra?"✓  "+chosen.label+"   ›":"Diğer aile bağları  ›");
        moreOption.setSelected(extra);
        moreOption.setTextColor(extra?value.ink:WHITE);
        moreOption.setBackground(shape(extra?value.color:DARK,extra?WHITE:0,13));
        moreOption.setContentDescription(extra?chosen.label+", seçili. Değiştirmek için dokunun.":"Diğer aile bağları");
    }
    private void edit(int index){
        if(!unlocked)return;
        slot=index;working=false;Person p=store.get(slot);
        layout(screenNumber+". ekran  /  "+position(slot%8,screenSize));
        action("Rehberden seç",YELLOW,v->pick(new Intent(Intent.ACTION_PICK).setType(Phone.CONTENT_TYPE),BOOK));
        help("Numarayı seçin veya elle girin. Kayıt telefonda tutulur. Rehberdeki değişiklikler buraya otomatik yansımaz.");
        help("Kolay okunması için kısa bir ad kullanın. Örneğin “Kızım” veya “Zafer”.");
        name=input("Ekranda görünecek ad",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_WORDS,28);
        number=input("Telefon numarası",InputType.TYPE_CLASS_PHONE,32);
        if(p!=null){name.setText(p.name);number.setText(p.phone);}
        groupButtons(p==null?Family.OTHER:p.family);
        picture=p==null?null:p.image;
        zoom=p==null?0:p.zoom;cx=p==null?.5f:p.cx;cy=p==null?.5f:p.cy;
        preview=column();preview.setGravity(Gravity.CENTER);panel.addView(preview,size(W,H));
        refresh();space(panel,12);
        action("Fotoğraf seç",DARK,v->pick(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE),PHOTO));
        save=action("Kaydet",YELLOW,v->commit());
        action("Vazgeç",DARK,v->showPage(screenId));
        if(p!=null)action("Kayıtlı kişiyi taşı",WHITE,v->movePerson(p));
        if(p!=null)action("Bu konumdan sil",RED,v->new AlertDialog.Builder(this).setTitle(p.name+" kaldırılsın mı?")
            .setMessage("Kişi telefon rehberinde kalacak.").setNegativeButton("Vazgeç",null).setPositiveButton("Kaldır",(d,i)->{
                try{if(unlocked&&slot==index){store.delete(index);showPage(screenId);}}catch(RuntimeException ex){note("Silinemedi.");}
            }).show());
    }
    private void refresh(){
        preview.removeAllViews();
        if(picture!=null){
            preview.addView(photo(new Person(slot,"","",picture,zoom,cx,cy),30),size(dp(164),dp(164)));
            space(preview,9);
            LinearLayout controls=row();preview.addView(controls,size(W,dp(54)));
            controls.addView(button("Yakınlaştır",WHITE,BLACK,20,v->{if(!working)frame();}),wide());
            space(controls,9);
            controls.addView(button("Kaldır",DARK,WHITE,18,v->{if(!working){picture=null;zoom=0;cx=cy=.5f;refresh();}}),wide());
        }else preview.addView(label("Fotoğraf yoksa ad büyük ve kalın gösterilir.",16,MUTED),size(W,H));
    }
    private void frame(){
        View view=photo(new Person(slot,"","",picture,zoom==0?1.2f:zoom,cx,cy),30);
        if(!(view instanceof Portrait))return;
        Portrait port=(Portrait)view;port.editable();
        LinearLayout box=column();box.setGravity(Gravity.CENTER_HORIZONTAL);box.setPadding(dp(14),dp(12),dp(14),0);
        int side=dp(Math.min(265,Math.min(getResources().getConfiguration().screenWidthDp-85,getResources().getConfiguration().screenHeightDp/2)));
        box.addView(port,size(side,side));space(box,10);
        Portrait card=new Portrait(this,port.image,port.zoom,port.x,port.y);
        card.setBackgroundColor(BLACK);
        port.preview=card;
        box.addView(label("Yüzü ortalamak için fotoğrafı sürükleyin.",16,WHITE),size(W,H));
        SeekBar slider=new SeekBar(this);slider.setMax(300);slider.setProgress(Math.round((port.zoom-1f)*100));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int v,boolean user){port.zoom=1+v/100f;port.applyFrame();}
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){}
        });
        box.addView(slider,size(W,dp(52)));
        box.addView(label("Kart önizlemesi",16,WHITE),size(W,H));
        box.addView(card,size(dp(156),dp(118)));
        ScrollView scroll=new ScrollView(this);scroll.addView(box);
        int id=generation;
        new AlertDialog.Builder(this).setTitle("Fotoğrafı ayarla").setView(scroll)
        .setPositiveButton("Uygula",(d,i)->{if(id==generation){zoom=port.zoom;cx=port.x;cy=port.y;refresh();}})
        .setNeutralButton("Sıfırla",(d,i)->{if(id==generation){zoom=0;cx=cy=.5f;refresh();}})
        .setNegativeButton("Vazgeç",null).show();
    }
    private void commit(){
        if(working||!unlocked||slot<0)return;
        String s=name.getText().toString().trim(),n=Directory.normalize(number.getText().toString());
        if(s.isEmpty()){name.setError("Bir ad yazın.");name.requestFocus();return;}
        if(n==null){number.setError("05xx xxx xx xx veya +ülke koduyla tam numara girin.");number.requestFocus();return;}
        try{store.save(new Person(slot,s,n,picture,zoom,cx,cy,chosen));showPage(screenId);note(s+" kaydedildi.");}
        catch(RuntimeException ex){note("Kaydedilemedi. Depolama alanını kontrol edin.");}
    }
    private void pick(Intent i,int request){
        if(working)return;
        picking=true;
        try{startActivityForResult(i,request);}
        catch(RuntimeException e){
            if(request==BOOK){
                try{startActivityForResult(new Intent(Intent.ACTION_PICK,Phone.CONTENT_URI),BOOK);return;}catch(RuntimeException ignored){}
            }
            picking=false;note(request==BOOK?"Kişi seçici açılamadı. Numarayı elle girin.":"Fotoğraf seçici açılamadı.");
        }
    }
    private Person readContact(Uri uri) throws Exception{
        if(!"content".equals(uri.getScheme()))throw new java.io.IOException();
        String s="",n=null,image=null;
        for(String[] projection:new String[][]{{Phone.NUMBER,Phone.DISPLAY_NAME,Phone.PHOTO_URI},{Phone.NUMBER,Phone.DISPLAY_NAME},{Phone.NUMBER}}){
            try(Cursor c=getContentResolver().query(uri,projection,null,null,null)){
                if(c!=null&&c.moveToFirst()){
                    n=c.getString(c.getColumnIndexOrThrow(Phone.NUMBER));
                    int label=c.getColumnIndex(Phone.DISPLAY_NAME),pic=c.getColumnIndex(Phone.PHOTO_URI);
                    if(label>=0)s=c.getString(label);
                    if(pic>=0)image=c.getString(pic);
                    if(n!=null&&!n.isEmpty())break;
                }
            }catch(RuntimeException ignored){}
        }
        if(n==null||n.isEmpty())throw new java.io.IOException();
        byte[] data=null;
        if(image!=null)try{data=Directory.readPhoto(getContentResolver(),Uri.parse(image));}catch(Exception ignored){}
        return new Person(-1,s,n,data);
    }
    protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        picking=false;
        if(request==80){if(unlocked)dashboard();return;}
        if(!unlocked||slot<0||result!=RESULT_OK||data==null||data.getData()==null||(request!=PHOTO&&request!=BOOK))return;
        final int id=generation;final Uri uri=data.getData();
        working=true;save.setText("Yükleniyor…");save.setEnabled(false);
        new Thread(()->{
            Person temp=null;
            try{temp=request==BOOK?readContact(uri):new Person(-1,"","",Directory.readPhoto(getContentResolver(),uri));}
            catch(Exception|OutOfMemoryError ignored){}
            final Person selected=temp;
            runOnUiThread(()->{
                if(id!=generation||isDestroyed()||isFinishing()||!unlocked)return;
                working=false;save.setText("Kaydet");save.setEnabled(true);
                if(selected==null){
                    note(request==BOOK?"Numara okunamadı. Lütfen elle girin.":"Fotoğraf açılamadı. Başka bir fotoğraf seçin.");return;
                }
                if(request==BOOK){
                    name.setText(selected.name);number.setText(selected.phone);
                    if(selected.image==null)note("İsterseniz galeriden fotoğraf seçin.");
                }
                picture=selected.image;zoom=0;cx=cy=.5f;refresh();
            });
        }).start();
    }
    public void onBackPressed(){if(unlocked&&managing)dashboard();else if(unlocked&&slot>=0)showPage(screenId);else if(unlocked&&screenId>=0)dashboard();else finish();}
}
