package com.kromer.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;

public final class TrendIconView extends View {
    private final boolean rising;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);

    public TrendIconView(Context context,boolean rising,int color){
        super(context);this.rising=rising;
        paint.setColor(color);paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(context.getResources().getDisplayMetrics().density*2.4f);
        paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
        setContentDescription(rising?"Ingreso":"Egreso");
    }

    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        float side=Math.min(getWidth(),getHeight());
        float left=(getWidth()-side)/2f,top=(getHeight()-side)/2f;
        float[] x={.14f,.36f,.56f,.84f};
        float[] y=rising?new float[]{.76f,.52f,.60f,.18f}:new float[]{.20f,.46f,.35f,.78f};
        Path line=new Path();line.moveTo(left+x[0]*side,top+y[0]*side);
        for(int i=1;i<x.length;i++)line.lineTo(left+x[i]*side,top+y[i]*side);
        canvas.drawPath(line,paint);
        Path arrow=new Path();
        if(rising){arrow.moveTo(left+.62f*side,top+.21f*side);arrow.lineTo(left+.84f*side,top+.18f*side);
            arrow.lineTo(left+.85f*side,top+.40f*side);}
        else{arrow.moveTo(left+.61f*side,top+.77f*side);arrow.lineTo(left+.84f*side,top+.78f*side);
            arrow.lineTo(left+.83f*side,top+.55f*side);}
        canvas.drawPath(arrow,paint);
    }
}
