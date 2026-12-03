package com.kromer.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import android.view.MotionEvent;
import com.kromer.app.R;

public class SpendingPieView extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface bodyFont, titleFont;
    private final UiPalette palette;
    private long[] values=new long[0];
    private int[] colors=new int[0];
    private long total;
    private int movementCount;
    private java.util.function.IntConsumer onCategoryClick;

    public SpendingPieView(Context context){super(context);bodyFont=getResources().getFont(R.font.amulya_regular);titleFont=getResources().getFont(R.font.hind_bold);palette=new UiPalette(context);}
    public void setData(long[] values,int[] colors,int movementCount){
        this.values=values.clone();this.colors=colors.clone();total=0;
        this.movementCount=movementCount;
        for(long value:values)total+=Math.max(0,value);
        setContentDescription(total==0?"Sin gastos en el mes":"Distribución de gastos por categoría");
        invalidate();
    }
    public void setOnCategoryClickListener(java.util.function.IntConsumer listener){
        onCategoryClick=listener;setClickable(listener!=null);
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        if(onCategoryClick==null||total<=0)return super.onTouchEvent(event);
        if(event.getAction()==MotionEvent.ACTION_DOWN)return true;
        if(event.getAction()!=MotionEvent.ACTION_UP)return super.onTouchEvent(event);
        float dx=event.getX()-getWidth()/2f,dy=event.getY()-getHeight()/2f;
        float radius=Math.min(getWidth(),getHeight())*.35f;
        float distance=(float)Math.hypot(dx,dy);
        float tolerance=22*getResources().getDisplayMetrics().density;
        if(Math.abs(distance-radius)>tolerance)return true;
        float angle=((float)Math.toDegrees(Math.atan2(dy,dx))+90+360)%360;
        float end=0;
        for(int i=0;i<values.length;i++){
            end+=360f*values[i]/total;
            if(angle<end){performClick();onCategoryClick.accept(i);break;}
        }
        return true;
    }
    @Override public boolean performClick(){super.performClick();return true;}
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        float density=getResources().getDisplayMetrics().density;
        float cx=getWidth()/2f,cy=getHeight()/2f,r=Math.min(getWidth(),getHeight())*.35f;
        RectF arc=new RectF(cx-r,cy-r,cx+r,cy+r);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(19*density);paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(palette.chartRing);canvas.drawCircle(cx,cy,r,paint);
        if(total>0){
            float start=-90;
            for(int i=0;i<values.length;i++){
                float sweep=360f*values[i]/total;
                float gap=values.length>1?Math.min(2f,sweep*.1f):0f;
                paint.setColor(colors[i]);canvas.drawArc(arc,start+gap/2f,Math.max(0f,sweep-gap),false,paint);start+=sweep;
            }
        }
        paint.setStyle(Paint.Style.FILL);paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(bodyFont);
        paint.setColor(palette.muted);paint.setTextSize(11*density);canvas.drawText(total==0?"SIN GASTOS":"TOTAL GASTOS",cx,cy-12*density,paint);
        if(total>0){paint.setTypeface(titleFont);paint.setColor(palette.text);paint.setTextSize(19*density);
            canvas.drawText(String.format(java.util.Locale.US,"$%,.2f",total/100.0),cx,cy+12*density,paint);
            paint.setTypeface(bodyFont);paint.setColor(palette.muted);paint.setTextSize(11*density);
            canvas.drawText(movementCount+" movimientos",cx,cy+31*density,paint);}
    }
}
