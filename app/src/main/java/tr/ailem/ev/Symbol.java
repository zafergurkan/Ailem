package tr.ailem.ev;

import android.graphics.*;
import android.graphics.drawable.Drawable;
import android.widget.TextView;

// Scalable, font-independent symbols for the launcher and telephone.
final class Symbol extends Drawable {
    enum Icon { PHONE, END, HOME, PEOPLE, NEXT, CANCEL }
    private final Path path=new Path();
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int pixels;
    Symbol(Base owner,Icon icon,int color,int dp){
        pixels=owner.dp(dp);setBounds(0,0,pixels,pixels);paint.setColor(color);
        switch(icon){
        case PHONE: case END:
            path.moveTo(4,2);path.lineTo(8,2);path.quadTo(9,2,9.2f,3.2f);
            path.lineTo(10,7);path.quadTo(10.3f,8,9.4f,8.8f);path.lineTo(7.6f,10.5f);
            path.quadTo(9.6f,14.5f,13.6f,16.5f);path.lineTo(15.6f,14.6f);
            path.quadTo(16.3f,14,17.2f,14.3f);path.lineTo(21,15.1f);
            path.quadTo(22,15.3f,22,16.6f);path.lineTo(22,20);
            path.quadTo(22,22.4f,19.7f,22);path.cubicTo(10,21.5f,2.5f,14,2,4.3f);
            path.quadTo(1.8f,2,4,2);path.close();
            if(icon==Icon.END){
                Matrix m=new Matrix();m.setRotate(135,12,12);m.postScale(.94f,.94f,12,12);path.transform(m);
                RectF bounds=new RectF();path.computeBounds(bounds,true);path.offset(0,12-bounds.centerY());
            }
            break;
        case HOME:
            path.moveTo(1,11);path.lineTo(12,1.6f);path.lineTo(23,11);path.lineTo(21,13.5f);
            path.lineTo(20,12.7f);path.lineTo(20,22);path.lineTo(14.6f,22);path.lineTo(14.6f,15);
            path.lineTo(9.4f,15);path.lineTo(9.4f,22);path.lineTo(4,22);path.lineTo(4,12.7f);
            path.lineTo(3,13.5f);path.close();break;
        case PEOPLE:
            path.addCircle(8,7,4,Path.Direction.CW);path.addCircle(17.2f,8,3.3f,Path.Direction.CW);
            path.moveTo(1,20);path.lineTo(1,17);path.cubicTo(1,11,15,11,15,17);path.lineTo(15,20);path.close();
            path.moveTo(17,20);path.quadTo(17.6f,15.6f,15.1f,13.5f);path.quadTo(23,13,23,17);
            path.lineTo(23,20);path.close();break;
        case NEXT: case CANCEL:
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3.5f);
            paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
            if(icon==Icon.NEXT){path.moveTo(8,4);path.lineTo(16,12);path.lineTo(8,20);}
            else{path.moveTo(5,5);path.lineTo(19,19);path.moveTo(19,5);path.lineTo(5,19);}
            break;
        }
    }
    @Override public int getIntrinsicWidth(){return pixels;}
    @Override public int getIntrinsicHeight(){return pixels;}
    @Override public void draw(Canvas canvas){
        Rect b=getBounds();canvas.save();canvas.translate(b.left,b.top);
        canvas.scale(b.width()/24f,b.height()/24f);canvas.drawPath(path,paint);canvas.restore();
    }
    @Override public void setAlpha(int a){paint.setAlpha(a);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
    static void mark(Base b,TextView v,Icon icon,int color,int size){
        v.setCompoundDrawables(new Symbol(b,icon,color,size),null,null,null);
        v.setCompoundDrawablePadding(b.dp(4));
    }
}
