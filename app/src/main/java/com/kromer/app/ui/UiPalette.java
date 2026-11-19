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
        String theme=context.getSharedPreferences("kromer_settings",Context.MODE_PRIVATE)
            .getString("theme_palette","default");
        int[] custom=customColors(theme,dark);
        if(custom!=null){
            background=custom[0];card=custom[1];border=custom[2];text=custom[3];muted=custom[4];green=custom[5];
            red=dark?0xFFF43F5E:0xFFC93450;yellow=dark?0xFFFACC15:0xFF8B5E00;
            surfaceLow=custom[6];surfaceHigh=custom[7];dialog=custom[8];dialogBorder=custom[9];
            selected=custom[10];accent=custom[11];accentText=custom[12];
            alert=dark?0xFF211B08:0xFFFFF7E3;alertBorder=dark?0xFF6C590A:0xFFEBD39D;
            alertButton=dark?0xFFFACC15:0xFFF3C94C;alertText=dark?0xFFFAFAFA:0xFF473914;
            navBlur=custom[13];navTint=dark?0x661B1C20:0x80F9FBFA;
            navBorder=dark?0x55FFFFFF:0x88D5DCDA;
            chartGrid=custom[14];chartLine=custom[15];
            chartFillTop=(chartLine&0x00FFFFFF)|0x55000000;chartFillBottom=chartLine&0x00FFFFFF;
            chartRing=custom[16];
            chartColors=new int[]{custom[17],dark?0xFFFB7185:0xFFE11D48,custom[18],custom[19],custom[20],custom[21]};
            return;
        }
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
        navTint=dark?0x661B1C20:0x80F9FBFA;
        navBorder=dark?0x55FFFFFF:0x88D5DCDA;
        chartGrid=dark?0xFF36373B:0xFFD9E2DF;
        chartLine=dark?0xFF818CF8:0xFF6366F1;
        chartFillTop=dark?0x596366F1:0x334F46E5;
        chartFillBottom=dark?0x006366F1:0x004F46E5;
        chartRing=dark?0xFF35363B:0xFFE1E8E5;
        chartColors=dark?new int[]{0xFF818CF8,0xFFFB7185,0xFF22D3EE,0xFFFBBF24,0xFFC084FC,0xFF94A3B8}
            :new int[]{0xFF4F46E5,0xFFE11D48,0xFF0891B2,0xFFD97706,0xFF9333EA,0xFF475569};
    }
    private static int[] customColors(String theme,boolean dark){
        if("ice".equals(theme))return dark?new int[]{
            0xFF071722,0xFF112B3A,0xFF2D4B5C,0xFFF3FAFD,0xFFA8C0CC,0xFF37C9BA,
            0xFF0D2230,0xFF214253,0xFF193342,0xFF3D6171,0xFF164D5B,0xFF087D9A,0xFFFFFFFF,
            0xFF142B3A,0xFF365869,0xFF58C1EC,0xFF2E4A59,
            0xFF58C1EC,0xFF60D5DF,0xFFF4C56B,0xFFB2A4F5,0xFF9FB8C6
        }:new int[]{
            0xFFEAF3F8,0xFFFFFFFF,0xFFC8DCE8,0xFF173147,0xFF617A8D,0xFF087F78,
            0xFFE9F4FA,0xFFDDEBF4,0xFFFFFFFF,0xFFC2D7E5,0xFFDCEEFF,0xFFB9DCF2,0xFF174F72,
            0xFFE5F0F7,0xFFC5D9E5,0xFF2D88C9,0xFFDCE8F0,
            0xFF357AB8,0xFF299CB1,0xFFD88734,0xFF8A76C8,0xFF475569
        };
        if("pixies".equals(theme))return dark?new int[]{
            0xFF120D19,0xFF241B2E,0xFF493A55,0xFFFAF7FD,0xFFB9ADCA,0xFF66D8B1,
            0xFF1B1524,0xFF3B2D49,0xFF2C2237,0xFF5B486A,0xFF3B2B53,0xFF8053C7,0xFFFFFFFF,
            0xFF251C30,0xFF514260,0xFFBE9BF6,0xFF483C53,
            0xFFBE9BF6,0xFF64C8DE,0xFFF6C56A,0xFFD2A4FA,0xFFAA9FB8
        }:new int[]{
            0xFFFEFBFF,0xFFFFFFFF,0xFFC5C5D1,0xFF1A1B20,0xFF626370,0xFF087A5A,
            0xFFF7F5FA,0xFFE8E6EF,0xFFFFFFFF,0xFFC5C5D1,0xFFDCE2FC,0xFF354571,0xFFFFFFFF,
            0xFFFAF9FC,0xFFC5C5D1,0xFF52649A,0xFFE8E6EF,
            0xFF52649A,0xFF7484A7,0xFFAA795E,0xFF8D78AC,0xFF626370
        };
        return null;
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
