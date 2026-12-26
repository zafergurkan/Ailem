package tr.ailem.ev;

import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.TextView;

final class HoldButton extends TextView {
    static final int TIME=1500;
    interface Host {
        boolean startHold(HoldButton button);
        boolean canFinish(HoldButton button);
        void progress(int halves);
        void release(HoldButton button);
    }
    private final Host host;
    private final Base activity;
    private final OnClickListener action;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private long started;
    private boolean holding;
    private int pointer=-1;
    private final Runnable fire=()->complete();
    private final Runnable tick=new Runnable(){
        public void run(){
            if(!holding)return;
            int left=(int)Math.max(0,TIME-(SystemClock.uptimeMillis()-started));
            if(left>0){host.progress((left+499)/500);invalidate();ui.postDelayed(this,Math.min(40,left));}
        }
    };
    HoldButton(Base a,String label,int bg,int fg,int font,OnClickListener listener){
        super(a);activity=a;host=(Host)a;action=listener;
        setText(label);setTextColor(fg);setTypeface(Typeface.DEFAULT_BOLD);setGravity(Gravity.CENTER);
        setClickable(true);setFocusable(true);setBackground(a.shape(bg,0,15));
        setPadding(a.dp(5),a.dp(3),a.dp(5),a.dp(5));a.fit(this,font);
    }
    private void begin(){
        if(holding||!isEnabled()||!host.startHold(this))return;
        holding=true;started=SystemClock.uptimeMillis();setPressed(true);
        ui.postDelayed(fire,TIME);tick.run();
    }
    void cancel(){
        if(!holding)return;
        holding=false;pointer=-1;setPressed(false);
        ui.removeCallbacks(fire);ui.removeCallbacks(tick);
        host.release(this);invalidate();
    }
    private void complete(){
        if(!holding)return;
        boolean ok=isAttachedToWindow()&&isShown()&&isEnabled()&&host.canFinish(this)
            &&SystemClock.uptimeMillis()-started>=TIME;
        cancel();
        if(ok){
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
            action.onClick(this);
        }
    }
    private boolean inside(MotionEvent e){
        int k=e.findPointerIndex(pointer);
        return k>=0&&e.getX(k)>=0&&e.getY(k)>=0&&e.getX(k)<getWidth()&&e.getY(k)<getHeight();
    }
    public boolean onTouchEvent(MotionEvent e){
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                pointer=e.getPointerId(0);begin();break;
            case MotionEvent.ACTION_MOVE:
                if(!inside(e))cancel();break;
            case MotionEvent.ACTION_UP:
                if(holding&&inside(e)&&SystemClock.uptimeMillis()-started>=TIME)complete();
                else cancel();
                break;
            default:cancel();
        }
        return true;
    }
    private boolean key(int k){return k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER||k==KeyEvent.KEYCODE_SPACE;}
    public boolean onKeyDown(int k,KeyEvent e){
        if(!key(k))return super.onKeyDown(k,e);
        if(e.getRepeatCount()==0)begin();return true;
    }
    public boolean onKeyUp(int k,KeyEvent e){
        if(!key(k))return super.onKeyUp(k,e);
        cancel();return true;
    }
    public boolean performClick(){
        announceForAccessibility("Bir buçuk saniye basılı tutun");return true;
    }
    protected void onFocusChanged(boolean focus,int direction,Rect old){super.onFocusChanged(focus,direction,old);if(!focus)cancel();}
    protected void onDetachedFromWindow(){cancel();super.onDetachedFromWindow();}
    protected void onDraw(Canvas canvas){
        super.onDraw(canvas);if(!holding)return;
        float progress=Math.min(1f,(SystemClock.uptimeMillis()-started)/(float)TIME);
        float pad=activity.dp(13),y=getHeight()-activity.dp(8),r=activity.dp(3);
        paint.setColor(0x66000000);canvas.drawRoundRect(pad,y,getWidth()-pad,y+2*r,r,r,paint);
        paint.setColor(Base.YELLOW);canvas.drawRoundRect(pad,y,pad+Math.max(1,(getWidth()-2*pad)*progress),y+2*r,r,r,paint);
    }
}
