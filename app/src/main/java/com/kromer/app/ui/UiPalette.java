package com.kromer.app.ui;

import android.content.Context;
import android.content.res.Configuration;
import java.util.Locale;

public final class UiPalette {
    public final boolean dark;
    public final int background, card, border, text, muted, green, red, yellow;
    public final int surfaceLow, surfaceHigh, dialog, dialogBorder, selected, accent, accentText;
    public final int alert, alertBorder, alertButton, alertText, navBlur, navTint, navBorder;
    public final int chartGrid, chartLine, chartFillTop, chartFillBottom, chartRing;
    public final int[] chartColors;

    public UiPalette(Context context) {
        dark=(context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        background=dark?0xFF09090B:0xFFF6F8F7;
        card=dark?0xFF18181B:0xFFFFFFFF;
        border=dark?0xFF303035:0xFFDDE4E2;
        text=dark?0xFFFAFAFA:0xFF17211F;
        muted=dark?0xFFA1A1AA:0xFF64716E;
        green=dark?0xFF10B981:0xFF087A5A;
        red=dark?0xFFF43F5E:0xFFC93450;
        yellow=dark?0xFFFACC15:0xFF8B5E00;
        surfaceLow=dark?0xFF101012:0xFFF3F6F5;
        surfaceHigh=dark?0xFF242428:0xFFE9EFED;
        dialog=dark?0xFF212226:0xFFFFFFFF;
        dialogBorder=dark?0xFF3C3D43:0xFFD7E0DD;
        selected=dark?0xFF124C3D:0xFFDDF2E9;
        accent=dark?0xFF0D8D68:0xFFBEE8D7;
        accentText=dark?0xFFFFFFFF:0xFF09553F;
        alert=dark?0xFF211B08:0xFFFFF7E3;
        alertBorder=dark?0xFF6C590A:0xFFEBD39D;
        alertButton=dark?0xFFFACC15:0xFFF3C94C;
        alertText=dark?0xFFFAFAFA:0xFF473914;
        navBlur=dark?0xFF17181B:0xFFF1F5F3;
        navTint=dark?0xB51B1C20:0xDDF9FBFA;
        navBorder=dark?0x55FFFFFF:0x88D5DCDA;
        chartGrid=dark?0xFF36373B:0xFFD9E2DF;
        chartLine=dark?0xFF818CF8:0xFF6366F1;
        chartFillTop=dark?0x596366F1:0x334F46E5;
        chartFillBottom=dark?0x006366F1:0x004F46E5;
        chartRing=dark?0xFF35363B:0xFFE1E8E5;
        chartColors=dark?new int[]{0xFF818CF8,0xFFFB7185,0xFF22D3EE,0xFFFBBF24,0xFFC084FC,0xFF94A3B8}
            :new int[]{0xFF4F46E5,0xFFE11D48,0xFF0891B2,0xFFD97706,0xFF9333EA,0xFF475569};
    }
    public int chartColor(String category,boolean[] used){
        String name=category.toLowerCase(Locale.ROOT);
        int preferred;
        if(name.contains("transporte")||name.contains("gas"))preferred=0;
        else if(name.contains("aliment")||name.contains("salida"))preferred=1;
        else if(name.contains("servicio")||name.contains("vivienda")||name.contains("casa"))preferred=2;
        else if(name.contains("compra")||name.contains("suscrip")||name.contains("salud"))preferred=3;
        else if(name.contains("ocio")||name.contains("gaming")||name.contains("evento")||name.contains("educaci"))preferred=4;
        else preferred=5;
        int index=preferred;
        if(used[index])for(int i=0;i<chartColors.length;i++)if(!used[i]){index=i;break;}
        used[index]=true;
        return chartColors[index];
    }
}
