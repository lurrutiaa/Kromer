package com.kromer.app.ui;

import android.content.Context;
import android.content.res.Configuration;
import java.util.Locale;

public final class UiPalette {
    public final boolean dark;
    public final int background, card, border, text, muted, green, red, yellow;
    public final int surfaceLow, surfaceHigh, dialog, dialogBorder, selected, accent, accentText;
    public final int secondary, soft, heroStart, heroEnd, heroBorder, heroInner;
    public final int alert, alertBorder, alertButton, alertText, navBlur, navTint, navBorder;
    public final int chartGrid, chartLine, chartFillTop, chartFillBottom, chartRing;
    public final int[] chartColors;

    public UiPalette(Context context) {
        dark=(context.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
        String theme=context.getSharedPreferences("kromer_settings",Context.MODE_PRIVATE)
            .getString("theme_palette","default");
        // Background, card, elevated, border, accent, accent foreground, secondary,
        // primary text, muted text, hero start/end, hero border, hero inner.
        int[] colors=colors(theme,dark);
        background=colors[0];card=colors[1];surfaceHigh=colors[2];border=colors[3];
        accent=colors[4];accentText=colors[5];secondary=colors[6];
        text=colors[7];muted=colors[8];heroStart=colors[9];heroEnd=colors[10];
        heroBorder=colors[11];heroInner=colors[12];
        surfaceLow=surfaceHigh;dialog=card;dialogBorder=border;
        soft=(secondary & 0x00FFFFFF) | (dark?0x30000000:0x20000000);
        selected=soft;
        green=dark?0xFF10B981:0xFF059669;
        red=dark?0xFFFB7185:0xFFE11D48;
        yellow=dark?0xFFFBBF24:0xFFD97706;
        alert=dark?0xFF211B08:0xFFFFF7E3;
        alertBorder=dark?0xFF6C590A:0xFFEBD39D;
        alertButton=dark?0xFFFBBF24:0xFFF3C94C;
        alertText=dark?0xFFFAFAFA:0xFF473914;
        navBlur=card;navTint=(card & 0x00FFFFFF) | (dark?0x66000000:0x80000000);
        navBorder=border;
        chartGrid=border;chartLine=secondary;
        chartFillTop=(secondary & 0x00FFFFFF) | 0x55000000;
        chartFillBottom=secondary & 0x00FFFFFF;
        chartRing=surfaceHigh;
        chartColors=new int[]{secondary,red,0xFF06B6D4,0xFFF97316,0xFF8B5CF6,muted,
            0xFF22C55E,0xFF3B82F6,0xFFEF4444,0xFFEAB308,0xFF14B8A6,0xFFA855F7};
    }

    private static int[] colors(String theme,boolean dark){
        if("ice".equals(theme))return dark?new int[]{
            0xFF0B1217,0xFF13202A,0xFF1B2D3B,0xFF233A4B,0xFF38BDF8,0xFF081219,
            0xFF0EA5E9,0xFFF1F5F9,0xFF94A8B8,0xFF132A3A,0xFF0F1A22,0xFF1E4763,0x7A0B1217
        }:new int[]{
            0xFFEFF5F9,0xFFFFFFFF,0xFFE3EDF5,0xFFCFE0EC,0xFF0284C7,0xFFFFFFFF,
            0xFF0369A1,0xFF0F172A,0xFF4E6375,0xFFFFFFFF,0xFFE6F4FE,0xFFBAE0FA,0xD1FFFFFF
        };
        if("pixies".equals(theme))return dark?new int[]{
            0xFF0E1117,0xFF161B24,0xFF1F2633,0xFF2A3344,0xFF6376B0,0xFFFFFFFF,
            0xFF7F93CF,0xFFF1F4F9,0xFFA4B0C6,0xFF1B2334,0xFF131720,0xFF313F5C,0x800E1117
        }:new int[]{
            0xFFF3F5F9,0xFFFFFFFF,0xFFE8ECF4,0xFFD8DFEC,0xFF36436F,0xFFFFFFFF,
            0xFF4C5E99,0xFF141926,0xFF525D75,0xFFFFFFFF,0xFFEAEEF7,0xFFC4CFE6,0xD6FFFFFF
        };
        // Kromer uses only the Carbon & Amber variant from the reference.
        return dark?new int[]{
            0xFF0B0B0D,0xFF141417,0xFF1E1E23,0xFF2A2A32,0xFFF4F4F5,0xFF09090B,
            0xFFF59E0B,0xFFFAFAFA,0xFF9E9EA9,0xFF1E1A14,0xFF131316,0xFF3B3120,0x8C0B0B0D
        }:new int[]{
            0xFFF6F6F7,0xFFFFFFFF,0xFFEFEFF2,0xFFE2E2E7,0xFF18181B,0xFFFFFFFF,
            0xFFD97706,0xFF111113,0xFF5C5C66,0xFFFFFFFF,0xFFF7F2E9,0xFFE7D6B8,0xD9FFFFFF
        };
    }

    public int chartColor(String category,boolean[] used){
        String name=category.toLowerCase(Locale.ROOT);
        int preferred;
        if(name.contains("transporte")||name.contains("gas"))preferred=0;
        else if(name.contains("aliment")||name.contains("salida"))preferred=1;
        else if(name.contains("servicio")||name.contains("vivienda")||name.contains("casa"))preferred=2;
        else if(name.contains("compra")||name.contains("suscrip")||name.contains("salud"))preferred=3;
        else if(name.contains("ocio")||name.contains("gaming")||name.contains("evento")||name.contains("educaci")||name.contains("comunicaci"))preferred=4;
        else preferred=5;
        int index=preferred;
        if(used[index])for(int i=0;i<chartColors.length;i++)if(!used[i]){index=i;break;}
        used[index]=true;
        return chartColors[index];
    }
}
