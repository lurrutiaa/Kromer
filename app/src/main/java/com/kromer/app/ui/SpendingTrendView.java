package com.kromer.app.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import com.kromer.app.R;

public class SpendingTrendView extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface bodyFont;
    private final UiPalette palette;
    private long[] values=new long[0];
    private boolean yearly;
    private long maximum;

    public SpendingTrendView(Context context){super(context);bodyFont=getResources().getFont(R.font.amulya_regular);palette=new UiPalette(context);}
    public void setData(long[] values,boolean yearly){
        this.values=values.clone();this.yearly=yearly;maximum=0;for(long value:values)maximum=Math.max(maximum,value);
        setContentDescription(maximum==0?"Sin gastos en el período":yearly?"Tendencia mensual de gastos del año":"Tendencia diaria de gastos del mes");invalidate();
    }
    private Path curve(float[] xs,float[] ys){
        Path path=new Path();path.moveTo(xs[0],ys[0]);
        for(int i=1;i<xs.length;i++){float mid=(xs[i-1]+xs[i])/2f;path.cubicTo(mid,ys[i-1],mid,ys[i],xs[i],ys[i]);}
        return path;
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        paint.setTypeface(bodyFont);
        float density=getResources().getDisplayMetrics().density;
        float left=12*density,right=getWidth()-12*density,top=15*density,bottom=getHeight()-30*density;
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1*density);paint.setColor(palette.chartGrid);
        for(int i=0;i<3;i++){float y=top+(bottom-top)*i/2f;canvas.drawLine(left,y,right,y,paint);}
        if(values.length>0&&maximum>0){
            float[] xs=new float[values.length],ys=new float[values.length];
            for(int i=0;i<values.length;i++){
                xs[i]=left+(right-left)*i/Math.max(1,values.length-1);
                ys[i]=bottom-(bottom-top)*values[i]/maximum;
            }
            Path line=curve(xs,ys),area=new Path(line);area.lineTo(right,bottom);area.lineTo(left,bottom);area.close();
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(0,top,0,bottom,palette.chartFillTop,palette.chartFillBottom,Shader.TileMode.CLAMP));
            canvas.drawPath(area,paint);paint.setShader(null);
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3*density);paint.setColor(palette.chartLine);
            canvas.drawPath(line,paint);
        }else{
            paint.setStyle(Paint.Style.FILL);paint.setColor(palette.muted);paint.setTextAlign(Paint.Align.CENTER);
            paint.setTextSize(13*density);canvas.drawText(yearly?"Aún no hay gastos este año":"Aún no hay gastos este mes",getWidth()/2f,(top+bottom)/2f,paint);
        }
        paint.setStyle(Paint.Style.FILL);paint.setColor(palette.muted);paint.setTextSize(11*density);
        paint.setTextAlign(Paint.Align.LEFT);canvas.drawText(yearly?"Ene":"1",left,bottom+19*density,paint);
        if(values.length>1){paint.setTextAlign(Paint.Align.CENTER);canvas.drawText(yearly?"Jun":String.valueOf((values.length+1)/2),getWidth()/2f,bottom+19*density,paint);
            paint.setTextAlign(Paint.Align.RIGHT);canvas.drawText(yearly?"Dic":String.valueOf(values.length),right,bottom+19*density,paint);}
    }
}
