package com.kromer.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;

/** Small outline icon for an expense category. The caller supplies the active theme color. */
public final class CategoryIconView extends View {
    private final String category;
    private final Paint stroke=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill=new Paint(Paint.ANTI_ALIAS_FLAG);

    public CategoryIconView(Context context,String category,int color){
        super(context);
        this.category=category;
        stroke.setColor(color);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(1.8f);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        fill.setColor(color);
        fill.setStyle(Paint.Style.FILL);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    private void line(Canvas c,float x1,float y1,float x2,float y2){c.drawLine(x1,y1,x2,y2,stroke);}
    private void circle(Canvas c,float x,float y,float radius){c.drawCircle(x,y,radius,stroke);}
    private void dot(Canvas c,float x,float y){c.drawCircle(x,y,1.25f,fill);}
    private void roundRect(Canvas c,float l,float t,float r,float b,float radius){
        c.drawRoundRect(new RectF(l,t,r,b),radius,radius,stroke);
    }
    private void path(Canvas c,float... points){
        Path p=new Path();p.moveTo(points[0],points[1]);
        for(int i=2;i<points.length;i+=2)p.lineTo(points[i],points[i+1]);
        c.drawPath(p,stroke);
    }

    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        float side=Math.min(getWidth(),getHeight());
        if(side<=0)return;
        canvas.save();
        canvas.translate((getWidth()-side)/2f,(getHeight()-side)/2f);
        canvas.scale(side/24f,side/24f);
        switch(category){
            case "Supermercado":
                path(canvas,2,3,5,3,7.4f,16,19,16);
                path(canvas,6,7,21,7,19,13,7,13);
                dot(canvas,9,20);dot(canvas,18,20);break;
            case "Restaurantes y cafeterías":
                line(canvas,3,2,3,9);line(canvas,6,2,6,9);line(canvas,9,2,9,9);
                line(canvas,3,9,9,9);line(canvas,6,9,6,22);
                path(canvas,18,2,14,8,14,13,18,13,18,22);break;
            case "Vivienda y hogar":
                path(canvas,2,11,12,3,22,11);
                path(canvas,4,10,4,21,20,21,20,10);
                path(canvas,9,21,9,14,15,14,15,21);break;
            case "Compras":
                roundRect(canvas,3,8,21,22,2);
                canvas.drawArc(new RectF(8,2,16,14),180,180,false,stroke);break;
            case "Entretenimiento y Suscripciones":
                roundRect(canvas,2,4,22,20,3);
                path(canvas,9,8,16,12,9,16,9,8);break;
            case "Transporte":
                roundRect(canvas,3,3,21,20,3);
                line(canvas,3,10,21,10);
                dot(canvas,8,15);dot(canvas,16,15);
                line(canvas,7,20,7,22);line(canvas,17,20,17,22);break;
            case "Telefonía":
                roundRect(canvas,7,2,17,22,2);
                line(canvas,11,19,13,19);break;
            case "Salud":
                circle(canvas,12,12,10);
                line(canvas,12,7,12,17);line(canvas,7,12,17,12);break;
            case "Educación":
                path(canvas,12,7,3,4,3,19,12,22,12,7,21,4,21,19,12,22);break;
            case "Gastos financieros":
                roundRect(canvas,2,4,22,20,2);
                line(canvas,2,10,22,10);line(canvas,6,16,11,16);break;
            default:
                dot(canvas,5,12);dot(canvas,12,12);dot(canvas,19,12);break;
        }
        canvas.restore();
    }
}
