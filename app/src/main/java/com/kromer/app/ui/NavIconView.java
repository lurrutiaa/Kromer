package com.kromer.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Consistent rounded line icons for the bottom navigation. */
public final class NavIconView extends View {
    public enum Symbol { HOME, RECEIPT, ADD, CARD, TUNE }

    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Symbol symbol;
    private final int tint;

    public NavIconView(Context context,Symbol symbol,int tint){
        super(context);
        this.symbol=symbol;this.tint=tint;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        float size=Math.min(getWidth(),getHeight());
        canvas.save();canvas.translate(getWidth()/2f,getHeight()/2f);canvas.scale(size/40f,size/40f);
        paint.setColor(tint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(symbol==Symbol.ADD?4.2f:3.2f);
        paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
        switch(symbol){
            case HOME:home(canvas);break;
            case RECEIPT:receipt(canvas);break;
            case ADD:
                canvas.drawLine(-11,0,11,0,paint);canvas.drawLine(0,-11,0,11,paint);break;
            case CARD:
                canvas.drawRoundRect(new RectF(-18,-13,18,13),4,4,paint);
                canvas.drawLine(-17,-3,17,-3,paint);canvas.drawLine(-11,7,-3,7,paint);break;
            case TUNE:tune(canvas);break;
        }
        canvas.restore();
    }

    private void home(Canvas canvas){
        Path roof=new Path();roof.moveTo(-17,-2);roof.lineTo(0,-16);roof.lineTo(17,-2);canvas.drawPath(roof,paint);
        canvas.drawLine(-12,-6,-12,15,paint);canvas.drawLine(12,-6,12,15,paint);
        canvas.drawLine(-12,15,12,15,paint);
        canvas.drawLine(-3,15,-3,4,paint);canvas.drawLine(4,15,4,4,paint);canvas.drawLine(-3,4,4,4,paint);
    }

    private void receipt(Canvas canvas){
        Path edge=new Path();edge.moveTo(-13,-16);edge.lineTo(13,-16);edge.lineTo(13,17);
        edge.lineTo(7,13);edge.lineTo(1,17);edge.lineTo(-5,13);edge.lineTo(-13,17);edge.close();
        canvas.drawPath(edge,paint);
        canvas.drawLine(-7,-7,7,-7,paint);canvas.drawLine(-7,0,7,0,paint);canvas.drawLine(-7,7,3,7,paint);
    }

    private void tune(Canvas canvas){
        float[] positions={7,-7,5};
        for(int i=0;i<3;i++){
            float y=-11+i*11,x=positions[i];
            canvas.drawLine(-18,y,x-6,y,paint);canvas.drawLine(x+6,y,18,y,paint);
            canvas.drawCircle(x,y,5.5f,paint);
        }
    }
}
