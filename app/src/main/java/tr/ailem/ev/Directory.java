package tr.ailem.ev;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.*;
import android.graphics.*;
import android.media.ExifInterface;
import android.net.Uri;
import android.os.Build;
import java.io.*;

final class Directory extends SQLiteOpenHelper {

    static class Person {
        final int slot;
        final String name,phone;
        final byte[] image;
        final float zoom,cx,cy;
        final Family family;
        Person(int id,String label,String number,byte[] photo){
            this(id,label,number,photo,0,.5f,.5f);
        }
        Person(int id,String label,String number,byte[] photo,float z,float x,float y){
            this(id,label,number,photo,z,x,y,Family.OTHER);
        }
        Person(int id,String label,String number,byte[] photo,float z,float x,float y,Family group){
            family=group==null?Family.OTHER:group;
            slot=id; name=label; phone=number; image=photo;
            zoom=z;cx=x;cy=y;
        }
    }
    private final int originalSize;
    Directory(Context c){
        super(c,"ailem.db",null,6);
        int n=c.getSharedPreferences("display",0).getInt("count",2);
        originalSize=n==1||n==4?n:2;
    }
    static final int[] SIZES={1,2,4,6,8};
    static final class Page {
        final int id,base,size,used;
        Page(int id,int size,int used){this.id=id;this.base=(id-1)*8;this.size=size;this.used=used;}
    }
    private void tables(SQLiteDatabase db){
        db.execSQL("CREATE TABLE screen(id INTEGER PRIMARY KEY AUTOINCREMENT, capacity INTEGER NOT NULL CHECK(capacity IN(1,2,4,6,8)))");
        db.execSQL("CREATE TABLE person (slot INTEGER PRIMARY KEY CHECK(slot>=0), label TEXT NOT NULL, num TEXT NOT NULL, photo BLOB, zoom REAL DEFAULT 0, cx REAL DEFAULT 0.5, cy REAL DEFAULT 0.5, family TEXT NOT NULL DEFAULT 'other')");
        db.execSQL("CREATE INDEX phone_number ON person(num)");
    }
    private int add(SQLiteDatabase db,int size){
        ContentValues v=new ContentValues();v.put("capacity",size);
        return (int)db.insertOrThrow("screen",null,v);
    }
    int add(int size){return add(getWritableDatabase(),size);}
    public void onCreate(SQLiteDatabase db){
        tables(db);add(db,originalSize);installGroups(db);
    }
    public void onUpgrade(SQLiteDatabase db,int oldV,int newV){
        if(oldV==1){
            db.execSQL("ALTER TABLE person ADD COLUMN zoom REAL DEFAULT 0");
            db.execSQL("ALTER TABLE person ADD COLUMN cx REAL DEFAULT 0.5");
            db.execSQL("ALTER TABLE person ADD COLUMN cy REAL DEFAULT 0.5");
        }
        if(oldV<3)db.execSQL("ALTER TABLE person ADD COLUMN family TEXT NOT NULL DEFAULT 'other'");
        if(oldV<4){
            db.execSQL("ALTER TABLE person RENAME TO legacy");
            tables(db);
            int max=(int)android.database.DatabaseUtils.longForQuery(db,"SELECT COALESCE(MAX(slot),0) FROM legacy",null);
            for(int k=0;k<=max;k+=originalSize)add(db,originalSize);
            db.execSQL("INSERT INTO person SELECT (slot/"+originalSize+")*8+slot%"+originalSize+",label,num,photo,zoom,cx,cy,family FROM legacy");
            db.execSQL("DROP TABLE legacy");
        }
        if(oldV==4)db.execSQL("DROP TABLE IF EXISTS recent");
        if(oldV<6)installGroups(db);
    }
    private void installGroups(SQLiteDatabase db){
        db.execSQL("ALTER TABLE person ADD COLUMN favorite INTEGER CHECK(favorite BETWEEN 0 AND 3)");
        db.execSQL("CREATE UNIQUE INDEX pin_position ON person(favorite)");
        db.execSQL("CREATE TABLE circles(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL UNIQUE)");
        db.execSQL("CREATE TABLE members(circle INTEGER NOT NULL,slot INTEGER NOT NULL,PRIMARY KEY(circle,slot))");
        db.execSQL("CREATE TRIGGER follow_move AFTER UPDATE OF slot ON person BEGIN UPDATE members SET slot=NEW.slot WHERE slot=OLD.slot; END");
        db.execSQL("CREATE TRIGGER forget_member AFTER DELETE ON person BEGIN DELETE FROM members WHERE slot=OLD.slot; END");
        for(String title:new String[]{"Çocuklarım","Gelin ve damat","Torunlarım","Diğerleri"})addCircle(db,title);
        java.util.ArrayList<Integer> ids=new java.util.ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT slot FROM person ORDER BY slot LIMIT 4",null)){
            while(c.moveToNext())ids.add(c.getInt(0));
        }
        for(int i=0;i<ids.size();i++)db.execSQL("UPDATE person SET favorite=? WHERE slot=?",new Object[]{i,ids.get(i)});
    }
    static final class Circle {
        final int id,count;final String title;
        Circle(int i,String name,int n){id=i;title=name;count=n;}
        int color(){
            switch(id){
                case 1:return Family.SON.color;
                case 2:return Family.DAUGHTER_IN_LAW.color;
                case 3:return Family.GRANDCHILD.color;
                case 4:return Family.OTHER.color;
                default:return id%2==0?0xff56328d:0xff324f75;
            }
        }
        int ink(){return id==2||id==3||id==4?0xff100c09:0xffffffff;}
    }
    private static final String RELATION="CASE WHEN family IN ('son','daughter') THEN 1 WHEN family IN ('bride','son_in_law') THEN 2 WHEN family IN ('grandchild','greatgrandchild') THEN 3 ELSE 4 END";
    private static String filter(int id){
        return id<=4?"("+RELATION+")="+id:"slot IN (SELECT slot FROM members WHERE circle="+id+")";
    }
    Circle[] circles(boolean populated){
        java.util.ArrayList<Circle> result=new java.util.ArrayList<>();
        String counts="SELECT id,title,CASE WHEN id<=4 THEN (SELECT COUNT(*) FROM person WHERE ("+RELATION+")=circles.id) ELSE (SELECT COUNT(*) FROM members WHERE circle=circles.id) END FROM circles ORDER BY id";
        try(Cursor c=getReadableDatabase().rawQuery(counts,null)){
            while(c.moveToNext()){
                int count=c.getInt(2);
                if(!populated||count>0)result.add(new Circle(c.getInt(0),c.getString(1),count));
            }
        }
        return result.toArray(new Circle[result.size()]);
    }
    private int addCircle(SQLiteDatabase db,String name){
        ContentValues v=new ContentValues();v.put("title",name);
        return (int)db.insertOrThrow("circles",null,v);
    }
    int saveCircle(int id,String name){
        name=name.trim().replaceAll("\\s+"," ");
        if(name.isEmpty()||name.length()>22)throw new IllegalArgumentException();
        for(Circle c:circles(false))if(c.id!=id&&name.equalsIgnoreCase(c.title))throw new IllegalArgumentException();
        if(id==0)return addCircle(getWritableDatabase(),name);
        getWritableDatabase().execSQL("UPDATE circles SET title=? WHERE id=?",new Object[]{name,id});
        return id;
    }
    void removeCircle(int id){
        if(id<=4)throw new IllegalArgumentException();
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            db.execSQL("DELETE FROM members WHERE circle=?",new Object[]{id});
            db.execSQL("DELETE FROM circles WHERE id=?",new Object[]{id});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    Person[] contacts(){
        return list(SELECT.replace(",photo,",",NULL,")+"ORDER BY slot");
    }
    private Person[] list(String sql){
        java.util.ArrayList<Person> items=new java.util.ArrayList<>();
        try(Cursor c=getReadableDatabase().rawQuery(sql,null)){while(c.moveToNext())items.add(read(c));}
        return items.toArray(new Person[items.size()]);
    }
    Person[] members(int id,int offset,int limit){
        return list(SELECT+"WHERE "+filter(id)+" ORDER BY slot LIMIT "+limit+" OFFSET "+offset);
    }
    java.util.HashSet<Integer> selected(int id){
        java.util.HashSet<Integer> slots=new java.util.HashSet<>();
        try(Cursor c=getReadableDatabase().rawQuery("SELECT slot FROM person WHERE "+filter(id),null)){
            while(c.moveToNext())slots.add(c.getInt(0));
        }
        return slots;
    }
    void setMembers(int id,Person[] people,boolean[] selected){
        if(id<=4||people.length!=selected.length)throw new IllegalArgumentException();
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            db.execSQL("DELETE FROM members WHERE circle=?",new Object[]{id});
            for(int i=0;i<people.length;i++)if(selected[i])
                db.execSQL("INSERT INTO members(circle,slot) SELECT circles.id,person.slot FROM circles,person WHERE circles.id=? AND person.slot=?",new Object[]{id,people[i].slot});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    Person[] favorites(boolean photos){
        Person[] pinned=new Person[4];
        String sql=(photos?SELECT:SELECT.replace(",photo,",",NULL,")).replace(" FROM person ",",favorite FROM person ");
        try(Cursor c=getReadableDatabase().rawQuery(sql+"WHERE favorite IS NOT NULL",null)){
            while(c.moveToNext())pinned[c.getInt(8)]=read(c);
        }
        return pinned;
    }
    void pin(int index,int slot){
        if(index<0||index>=4)throw new IllegalArgumentException();
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            Person[] people=favorites(false);
            int old=-1;
            for(int i=0;i<4;i++)if(people[i]!=null&&people[i].slot==slot)old=i;
            if(slot>=0&&android.database.DatabaseUtils.longForQuery(db,"SELECT count(*) FROM person WHERE slot="+slot,null)==0)
                throw new IllegalArgumentException();
            db.execSQL("UPDATE person SET favorite=NULL WHERE favorite=? OR slot=?",new Object[]{index,slot});
            if(old>=0&&people[index]!=null&&index!=old)
                db.execSQL("UPDATE person SET favorite=? WHERE slot=?",new Object[]{old,people[index].slot});
            if(slot>=0)db.execSQL("UPDATE person SET favorite=? WHERE slot=?",new Object[]{index,slot});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    Page[] pages(boolean populated){
        java.util.ArrayList<Page> out=new java.util.ArrayList<>();
        String sql="SELECT id,capacity,COUNT(slot) FROM screen LEFT JOIN person ON slot BETWEEN (id-1)*8 AND (id-1)*8+capacity-1 GROUP BY id,capacity ORDER BY id";
        try(Cursor c=getReadableDatabase().rawQuery(sql,null)){
            while(c.moveToNext())if(!populated||c.getInt(2)>0)out.add(new Page(c.getInt(0),c.getInt(1),c.getInt(2)));
        }
        return out.toArray(new Page[out.size()]);
    }
    private static Person read(Cursor c){
        return new Person(c.getInt(0),c.getString(1),c.getString(2),c.getBlob(3),c.getFloat(4),c.getFloat(5),c.getFloat(6),Family.from(c.getString(7)));
    }
    private static final String SELECT="SELECT slot,label,num,photo,zoom,cx,cy,family FROM person ";
    Person[] load(Page page,boolean images){
        Person[] result=new Person[page.size];
        String sql=(images?SELECT:SELECT.replace(",photo,",",NULL,"))+"WHERE slot BETWEEN "+page.base+" AND "+(page.base+page.size-1);
        try(Cursor c=getReadableDatabase().rawQuery(sql,null)){
            while(c.moveToNext())result[c.getInt(0)-page.base]=read(c);
        }
        return result;
    }
    Person get(int slot){return single("WHERE slot=?",new String[]{String.valueOf(slot)});}
    Person first(){return single("",null);}
    Person byPhone(String number){return single("WHERE num=?",new String[]{number});}
    private Person single(String where,String[] args){
        try(Cursor c=getReadableDatabase().rawQuery(SELECT+where+" ORDER BY slot LIMIT 1",args)){
            return c.moveToFirst()?read(c):null;
        }
    }
    private static boolean valid(SQLiteDatabase db,int k){
        return k>=0&&android.database.DatabaseUtils.longForQuery(db,"SELECT COUNT(*) FROM screen WHERE id=? AND capacity>?",new String[]{String.valueOf(k/8+1),String.valueOf(k%8)})==1;
    }
    private void shift(SQLiteDatabase db,int from,int to){
        if(from!=to)db.execSQL("UPDATE person SET slot=? WHERE slot=?",new Object[]{to,from});
    }
    boolean resize(Page page,int capacity){
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            java.util.ArrayList<Integer> keys=new java.util.ArrayList<>();
            try(Cursor c=db.rawQuery("SELECT slot FROM person WHERE slot BETWEEN "+page.base+" AND "+(page.base+7)+" ORDER BY slot",null)){
                while(c.moveToNext())keys.add(c.getInt(0));
            }
            if(keys.size()>capacity)return false;
            if(!keys.isEmpty()&&keys.get(keys.size()-1)>=page.base+capacity)
                for(int i=0;i<keys.size();i++)shift(db,keys.get(i),page.base+i);
            db.execSQL("UPDATE screen SET capacity=? WHERE id=?",new Object[]{capacity,page.id});
            db.setTransactionSuccessful();return true;
        }finally{db.endTransaction();}
    }
    void pack(){
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            Page[] all=pages(false);
            java.util.ArrayList<Integer> keys=new java.util.ArrayList<>();
            try(Cursor c=db.rawQuery("SELECT slot FROM person ORDER BY slot",null)){
                while(c.moveToNext())keys.add(c.getInt(0));
            }
            int i=0;
            for(Page page:all)for(int j=0;j<page.size&&i<keys.size();j++)
                shift(db,keys.get(i++),page.base+j);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    boolean remove(Page p){
        return getWritableDatabase().delete("screen","id=? AND (SELECT COUNT(*) FROM screen)>1 AND NOT EXISTS(SELECT 1 FROM person WHERE slot BETWEEN ? AND ?)",
             new String[]{""+p.id,""+p.base,""+(p.base+7)})==1;
    }
    void move(int from,int to){
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            if(!valid(db,from)||!valid(db,to))throw new IllegalArgumentException();
            shift(db,from,to);db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    void save(Person p){
        if(!valid(getWritableDatabase(),p.slot)||p.name.trim().isEmpty()||!p.phone.equals(normalize(p.phone))) throw new IllegalArgumentException();
        ContentValues v=new ContentValues();
        v.put("slot",p.slot);v.put("label",p.name);v.put("num",p.phone);v.put("photo",p.image);
        v.put("family",p.family.key);v.put("zoom",p.zoom);v.put("cx",p.cx);v.put("cy",p.cy);
        SQLiteDatabase db=getWritableDatabase();db.beginTransaction();
        try{
            v.remove("slot");
            if(db.update("person",v,"slot=?",new String[]{String.valueOf(p.slot)})==0){
                v.put("slot",p.slot);
                Person[] existing=favorites(false);
                for(int i=0;i<4;i++)if(existing[i]==null){v.put("favorite",i);break;}
                db.insertOrThrow("person",null,v);
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    void delete(int i){getWritableDatabase().delete("person","slot=?",new String[]{String.valueOf(i)});}
    // No dial control codes, pauses or abbreviated numbers.
    static String normalize(String raw){
        String n=raw.replaceAll("[\\s()\\-]","");
        if(n.matches("0?[2-5][0-9]{9}"))return "+90"+n.substring(n.length()-10);
        if(n.matches("90[2-5][0-9]{9}"))return "+"+n;
        if(n.startsWith("00"))n="+"+n.substring(2);
        if(n.startsWith("+90"))return n.matches("\\+90[2-5][0-9]{9}")?n:null;
        return n.matches("\\+[1-9][0-9]{7,14}")?n:null;
    }
    static byte[] readPhoto(ContentResolver r,Uri uri)throws IOException {
        if(uri==null||!"content".equals(uri.getScheme()))throw new IOException();
        BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;
        try(InputStream in=r.openInputStream(uri)){BitmapFactory.decodeStream(in,null,o);}
        if(o.outHeight<=0||o.outWidth<=0)throw new IOException();
        o.inSampleSize=1;
        while(Math.max(o.outHeight,o.outWidth)/o.inSampleSize>1152)o.inSampleSize*=2;
        o.inJustDecodeBounds=false;
        int orientation=1;
        if(Build.VERSION.SDK_INT>=24){
            try(InputStream in=r.openInputStream(uri)){
                orientation=new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION,1);
            }catch(IOException|RuntimeException ignored){}
        }
        Bitmap b;
        try(InputStream in=r.openInputStream(uri)){b=BitmapFactory.decodeStream(in,null,o);}
        if(b==null)throw new IOException();
        Matrix m=new Matrix();
        switch(orientation){
            case 2:m.setScale(-1,1);break;
            case 3:m.setRotate(180);break;
            case 4:m.setScale(1,-1);break;
            case 5:m.setRotate(90);m.postScale(-1,1);break;
            case 6:m.setRotate(90);break;
            case 7:m.setRotate(270);m.postScale(-1,1);break;
            case 8:m.setRotate(270);break;
        }
        float scale=Math.min(1f,720f/Math.max(b.getWidth(),b.getHeight()));m.postScale(scale,scale);
        Bitmap photo=Bitmap.createBitmap(b,0,0,b.getWidth(),b.getHeight(),m,true);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        if(!photo.compress(Bitmap.CompressFormat.JPEG,88,out))throw new IOException();
        return out.toByteArray();
    }
}
