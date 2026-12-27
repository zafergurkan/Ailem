package tr.ailem.ev;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.ImageView;

// Store framing relative to the source photo so that changing layout never rewrites it.
final class Portrait extends ImageView {
    final Bitmap image;
    float zoom,x,y,scale;
    private float lastX,lastY;
    Portrait preview;
    Portrait(Context c,Bitmap b,float z,float cx,float cy){
        super(c);image=b;zoom=z;x=cx;y=cy;
        setScaleType(ScaleType.MATRIX);setImageBitmap(b);
    }
    protected void onSizeChanged(int w,int h,int ow,int oh){
        super.onSizeChanged(w,h,ow,oh);applyFrame();
    }
    private static float limit(float n,float low,float high){return Math.max(low,Math.min(high,n));}
    private float offset(float center,float length,float frame){
        return length<=frame?(frame-length)/2f:limit(frame/2f-center*length,frame-length,0);
    }
    void applyFrame(){
        if(preview!=null){
            preview.zoom=zoom;preview.x=x;preview.y=y;preview.applyFrame();
        }
        float w=getWidth(),h=getHeight();if(w<=0||h<=0)return;
        float bw=image.getWidth(),bh=image.getHeight();
        float fit=Math.min(w/bw,h/bh),cover=Math.max(w/bw,h/bh);
        scale=zoom==0?Math.min(cover,fit*1.22f):
            Math.min(w,h)*zoom/Math.max(bw,bh);
        float dx=offset(x,scale*bw,w),dy=offset(y,scale*bh,h);
        Matrix m=new Matrix();m.setScale(scale,scale);m.postTranslate(dx,dy);setImageMatrix(m);
    }
    void editable(){
        setOnTouchListener((v,e)->{
            if(scale<=0)return false;
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    getParent().requestDisallowInterceptTouchEvent(true);lastX=e.getX();lastY=e.getY();break;
                case MotionEvent.ACTION_MOVE:
                    float halfX=Math.min(.5f,getWidth()/(2f*scale*image.getWidth()));
                    float halfY=Math.min(.5f,getHeight()/(2f*scale*image.getHeight()));
                    x=limit(x+(lastX-e.getX())/(scale*image.getWidth()),halfX,1-halfX);
                    y=limit(y+(lastY-e.getY())/(scale*image.getHeight()),halfY,1-halfY);
                    lastX=e.getX();lastY=e.getY();applyFrame();break;
                default:getParent().requestDisallowInterceptTouchEvent(false);
            }
            return true;
        });
    }
}
