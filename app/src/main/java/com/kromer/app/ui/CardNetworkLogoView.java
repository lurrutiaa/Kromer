package com.kromer.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Small brand marks for the card-network picker. */
public final class CardNetworkLogoView extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String network;
    private final int cardInk;

    public CardNetworkLogoView(Context context,String network){
        this(context,network,0);
    }

    public CardNetworkLogoView(Context context,String network,int cardInk){
        super(context);
        this.network=network;
        this.cardInk=cardInk;
        setContentDescription(network);
    }

    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        float cx=getWidth()/2f,cy=getHeight()/2f;
        if("Mastercard".equals(network)){
            float radius=Math.min(getWidth(),getHeight())*.28f;
            paint.setStyle(Paint.Style.FILL);paint.setColor(0xFFEB001B);
            canvas.drawCircle(cx-radius*.48f,cy,radius,paint);
            paint.setColor(0xFFF79E1B);canvas.drawCircle(cx+radius*.48f,cy,radius,paint);
        }else if("American Express".equals(network)){
            float size=Math.min(getWidth(),getHeight())*.8f;
            paint.setStyle(Paint.Style.FILL);paint.setColor(0xFF2E77BC);
            canvas.drawRoundRect(new RectF(cx-size/2,cy-size/2,cx+size/2,cy+size/2),size*.12f,size*.12f,paint);
            drawLabel(canvas,"AMEX",Color.WHITE,cx,cy,size*.24f,true);
        }else if("Diners Club".equals(network)){
            float radius=Math.min(getWidth(),getHeight())*.36f;
            paint.setStyle(Paint.Style.FILL);paint.setColor(0xFF1671B9);canvas.drawCircle(cx,cy,radius,paint);
            paint.setColor(Color.WHITE);canvas.drawRoundRect(new RectF(cx-radius*.43f,cy-radius*.78f,cx+radius*.43f,cy+radius*.78f),radius*.35f,radius*.35f,paint);
            paint.setColor(0xFF1671B9);canvas.drawRect(cx-radius*.08f,cy-radius*.78f,cx+radius*.08f,cy+radius*.78f,paint);
        }else if("Visa".equals(network)){
            drawLabel(canvas,"VISA",cardInk==0?0xFF638BFF:cardInk,cx,cy,
                Math.min(getWidth()*.20f,getHeight()*.43f),true);
        }else{
            float width=getWidth()*.67f,height=getHeight()*.46f;
            paint.setColor(cardInk==0?0xFF8B8B96:cardInk);paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(Math.max(2f,getHeight()*.06f));
            canvas.drawRoundRect(new RectF(cx-width/2,cy-height/2,cx+width/2,cy+height/2),height*.18f,height*.18f,paint);
            canvas.drawLine(cx-width*.34f,cy,cx+width*.34f,cy,paint);
            paint.setStyle(Paint.Style.FILL);
        }
    }

    private void drawLabel(Canvas canvas,String label,int color,float x,float y,float size,boolean bold){
        paint.setStyle(Paint.Style.FILL);paint.setColor(color);paint.setTextSize(size);
        paint.setTypeface(bold?android.graphics.Typeface.create("sans-serif-black",android.graphics.Typeface.BOLD):android.graphics.Typeface.DEFAULT);
        paint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(label,x,y-(paint.ascent()+paint.descent())/2,paint);
    }
}
