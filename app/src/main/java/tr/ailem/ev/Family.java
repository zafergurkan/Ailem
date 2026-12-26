package tr.ailem.ev;

// Stable keys preserve the original groups and their colors across updates.
final class Family {
    static final Family SON=new Family("son","Oğlum",0xff00469e,0xffffffff);
    static final Family DAUGHTER=new Family("daughter","Kızım",0xff642499,0xffffffff);
    static final Family DAUGHTER_IN_LAW=new Family("bride","Gelinim",0xffffabd6,0xff090612);
    static final Family SON_IN_LAW=new Family("son_in_law","Damadım",0xff005c51,0xffffffff);
    static final Family GRANDCHILD=new Family("grandchild","Torunum",0xffffa137,0xff120b03);
    static final Family OTHER=new Family("other","Diğer",0xff3d4651,0xffffffff);

    static final Family[] MAIN={SON,DAUGHTER,DAUGHTER_IN_LAW,SON_IN_LAW,GRANDCHILD,OTHER};
    private static final int CLOSE=0xffffdb67, SIBLINGS=0xff94e6ed, PARENTS=0xffd6c1ff,
        KIN=0xff94ecb1, MARRIAGE=0xffffc693;
    static final Family[] MORE={
        relative("spouse","Eşim",CLOSE),
        relative("mother","Annem",PARENTS),relative("father","Babam",PARENTS),
        relative("sibling","Kardeşim",SIBLINGS),relative("sister","Ablam",SIBLINGS),
        relative("brother","Ağabeyim",SIBLINGS),
        relative("nibling","Yeğenim",KIN),relative("cousin","Kuzenim",KIN),
        relative("greatgrandchild","Torunumun çocuğu",CLOSE),
        relative("grandchild_spouse","Torunumun eşi",MARRIAGE),
        relative("maternal_aunt","Teyzem",KIN),relative("maternal_uncle","Dayım",KIN),
        relative("paternal_aunt","Halam",KIN),relative("paternal_uncle","Amcam",KIN),
        relative("aunt_in_law","Yengem",MARRIAGE),relative("uncle_in_law","Eniştem",MARRIAGE),
        relative("maternal_grandmother","Anneannem",PARENTS),relative("paternal_grandmother","Babaannem",PARENTS),
        relative("grandfather","Dedem",PARENTS),
        relative("mother_in_law","Kayınvalidem",MARRIAGE),relative("father_in_law","Kayınpederim",MARRIAGE),
        relative("brother_in_law","Kayınbiraderim",MARRIAGE),
        relative("husband_sister","Görümcem",MARRIAGE),relative("wife_sister","Baldızım",MARRIAGE),
        relative("husband_brother_wife","Eltim",MARRIAGE),relative("wife_sister_husband","Bacanağım",MARRIAGE),
        relative("child_inlaw_parent","Dünürüm",MARRIAGE)
    };
    final String key,label;
    final int color,ink;
    private Family(String k,String t,int c,int fg){key=k;label=t;color=c;ink=fg;}
    private static Family relative(String k,String text,int bg){return new Family(k,text,bg,0xff090e14);}
    static Family[] values(){
        Family[] all=new Family[MAIN.length+MORE.length];
        System.arraycopy(MAIN,0,all,0,MAIN.length);
        System.arraycopy(MORE,0,all,MAIN.length,MORE.length);
        return all;
    }
    static Family custom(String text){
        text=text.trim().replaceAll("\\s+"," ");
        if(text.isEmpty()||text.length()>16)return OTHER;
        for(Family f:values())if(text.equalsIgnoreCase(f.label))return f;
        return relative("custom:"+text,text,0xffb5dbff);
    }
    static Family from(String key){
        for(Family f:MAIN)if(f.key.equals(key))return f;
        for(Family f:MORE)if(f.key.equals(key))return f;
        if(key!=null&&key.startsWith("custom:"))return custom(key.substring(7));
        return OTHER;
    }
}
