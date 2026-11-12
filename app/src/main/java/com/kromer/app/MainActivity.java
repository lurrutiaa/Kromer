package com.kromer.app;

import android.os.Bundle;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.lifecycle.ViewModelProvider;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.kromer.app.data.Debt;
import com.kromer.app.data.Account;
import com.kromer.app.data.BackupJson;
import com.kromer.app.data.Transaction;
import com.kromer.app.finance.BankMessageParser;
import com.kromer.app.finance.BudgetAlerts;
import com.kromer.app.finance.CardPayments;
import com.kromer.app.finance.LegalDeductions;
import com.kromer.app.finance.PeriodTotals;
import com.kromer.app.ui.SpendingPieView;
import com.kromer.app.ui.SpendingTrendView;
import com.kromer.app.ui.UiPalette;
import com.kromer.app.ui.NavIconView;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity {
    private int BG,CARD,BORDER,WHITE,MUTED,GREEN,RED,YELLOW;
    private UiPalette palette;
    private String appearance;
    private final Locale spanish = new Locale("es", "GT");
    private Typeface titleFont, bodyFont;
    private FinanceViewModel model;
    private AppSettings settings;
    private ActivityResultLauncher<String> backupPicker;
    private ActivityResultLauncher<String[]> restorePicker;
    private LinearLayout header, content, nav;
    private FrameLayout navHost;
    private ImageView navBlur;
    private Bitmap navBitmap;
    private long lastNavCapture;
    private ScrollView scroll;
    private List<Transaction> transactions = new ArrayList<>();
    private List<Debt> debts = new ArrayList<>();
    private List<Account> accounts = new ArrayList<>();
    private final ArrayDeque<String> backStack = new ArrayDeque<>();
    private boolean navigationAnimating;
    private String screen = "home";
    private YearMonth month = YearMonth.now();
    private boolean yearly = false;
    private String filter = "Todos";
    private String formType = "Gasto";
    private String formCategory = "Alimentación";
    private boolean formApplyLegalDeductions = true;
    private String formAccount = "Efectivo";
    private Long formDebtId = null;
    private Long formAccountDebtId = null;
    private LocalDate formDate = LocalDate.now();
    private EditText amountInput, descriptionInput, noteInput;
    private String formAmount="",formDescription="",formNote="";

    @Override public void onCreate(Bundle state) {
        appearance=getSharedPreferences("kromer_settings",MODE_PRIVATE).getString("appearance","dark");
        AppCompatDelegate.setDefaultNightMode(appearanceMode(appearance));
        super.onCreate(state);
        palette=new UiPalette(this);
        BG=palette.background;CARD=palette.card;BORDER=palette.border;WHITE=palette.text;MUTED=palette.muted;
        GREEN=palette.green;RED=palette.red;YELLOW=palette.yellow;
        setContentView(R.layout.activity_main);
        View root=findViewById(R.id.root);root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((view,insets)->{
            int top,bottom;
            if(Build.VERSION.SDK_INT>=30){android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.statusBars()|android.view.WindowInsets.Type.navigationBars());top=bars.top;bottom=bars.bottom;}
            else{top=insets.getSystemWindowInsetTop();bottom=insets.getSystemWindowInsetBottom();}
            view.setPadding(0,top,0,bottom);return insets;
        });root.requestApplyInsets();
        titleFont=getResources().getFont(R.font.hind_bold);
        bodyFont=getResources().getFont(R.font.amulya_regular);
        settings=new AppSettings(this);
        yearly=settings.defaultYearly();formAccount=settings.defaultAccount();formCategory=settings.defaultExpenseCategory();
        backupPicker=registerForActivityResult(new ActivityResultContracts.CreateDocument("application/octet-stream"),uri->{if(uri!=null)backupPassword(uri);});
        restorePicker=registerForActivityResult(new ActivityResultContracts.OpenDocument(),uri->{if(uri!=null)restorePassword(uri);});
        if(state!=null){
            screen=state.getString("screen","home");month=YearMonth.parse(state.getString("month",YearMonth.now().toString()));
            yearly=state.getBoolean("yearly");filter=state.getString("filter","Todos");
            formType=state.getString("formType","Gasto");formCategory=state.getString("formCategory","Alimentación");
            formApplyLegalDeductions=state.getBoolean("formDeductions",true);formAccount=state.getString("formAccount","Efectivo");
            formDebtId=state.containsKey("formDebtId")?state.getLong("formDebtId"):null;
            formAccountDebtId=state.containsKey("formAccountDebtId")?state.getLong("formAccountDebtId"):null;
            formDate=LocalDate.parse(state.getString("formDate",LocalDate.now().toString()));
            formAmount=state.getString("formAmount","");formDescription=state.getString("formDescription","");formNote=state.getString("formNote","");
            ArrayList<String> savedHistory=state.getStringArrayList("backStack");
            if(savedHistory!=null)for(int i=savedHistory.size()-1;i>=0;i--)backStack.push(savedHistory.get(i));
        }
        header=findViewById(R.id.header); content=findViewById(R.id.content);
        navHost=findViewById(R.id.bottom_nav);nav=findViewById(R.id.nav_items);
        navBlur=findViewById(R.id.nav_blur);scroll=findViewById(R.id.scroll);
        navHost.setElevation(dp(14));
        navBlur.setBackground(shape(Color.TRANSPARENT,0,30));navBlur.setClipToOutline(true);
        navBlur.setScaleType(ImageView.ScaleType.FIT_XY);
        findViewById(R.id.nav_tint).setBackground(shape(palette.navTint,palette.navBorder,30));
        if(Build.VERSION.SDK_INT>=31)navBlur.setRenderEffect(RenderEffect.createBlurEffect(dp(6),dp(6),Shader.TileMode.CLAMP));
        scroll.setOnScrollChangeListener((View.OnScrollChangeListener)(view,x,y,oldX,oldY)->updateNavBackdrop());
        model=new ViewModelProvider(this).get(FinanceViewModel.class);
        model.transactions.observe(this, values -> { transactions=values; if (!screen.equals("add")) render(); });
        model.debts.observe(this, values -> { debts=values; if (!screen.equals("add")) render(); });
        model.accounts.observe(this, values -> { accounts=values; if (!screen.equals("add")) render(); });
        getOnBackPressedDispatcher().addCallback(this,new androidx.activity.OnBackPressedCallback(true){
            @Override public void handleOnBackPressed(){goBack();}
        });
        render();
        if(state==null)content.post(()->handleSharedText(getIntent()));
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);handleSharedText(intent);}
    @Override protected void onSaveInstanceState(Bundle state){
        if(screen.equals("add"))captureForm();
        state.putString("screen",screen);state.putString("month",month.toString());state.putBoolean("yearly",yearly);state.putString("filter",filter);
        state.putString("formType",formType);state.putString("formCategory",formCategory);state.putBoolean("formDeductions",formApplyLegalDeductions);
        state.putString("formAccount",formAccount);if(formDebtId!=null)state.putLong("formDebtId",formDebtId);
        if(formAccountDebtId!=null)state.putLong("formAccountDebtId",formAccountDebtId);
        state.putString("formDate",formDate.toString());state.putString("formAmount",formAmount);
        state.putString("formDescription",formDescription);state.putString("formNote",formNote);
        state.putStringArrayList("backStack",new ArrayList<>(backStack));
        super.onSaveInstanceState(state);
    }
    private int appearanceMode(String value){
        if("light".equals(value))return AppCompatDelegate.MODE_NIGHT_NO;
        if("system".equals(value))return AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        return AppCompatDelegate.MODE_NIGHT_YES;
    }

    private int dp(float n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private GradientDrawable shape(int fill, int border, int radius) {
        GradientDrawable d=new GradientDrawable(); d.setColor(fill); d.setCornerRadius(dp(radius));
        if(border!=0)d.setStroke(dp(1),border); return d;
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView v=new TextView(this); v.setText(value); v.setTextSize(size); v.setTextColor(color);
        v.setTypeface(bold?titleFont:bodyFont); return v;
    }
    private LinearLayout column() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private void gap(LinearLayout p,int h){View v=new View(this);p.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    private void add(LinearLayout p,View v){p.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    private LinearLayout card(LinearLayout parent,int fill,int border){
        LinearLayout c=column();c.setPadding(dp(18),dp(18),dp(18),dp(18));c.setBackground(shape(fill,border,16));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(16);parent.addView(c,lp);return c;
    }
    private void line(LinearLayout p){View v=new View(this);v.setBackgroundColor(BORDER);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(1));lp.topMargin=dp(12);lp.bottomMargin=dp(12);p.addView(v,lp);}
    private TextView button(String label,int fill,int color,Runnable action){
        TextView b=text(label,14,color,true);b.setGravity(Gravity.CENTER);b.setPadding(dp(16),dp(13),dp(16),dp(13));b.setBackground(shape(fill,0,12));b.setOnClickListener(v->action.run());return b;
    }
    private AlertDialog.Builder titledDialog(String title){
        TextView heading=text(title,20,WHITE,true);
        heading.setPadding(dp(24),dp(20),dp(24),dp(12));
        return new AlertDialog.Builder(this).setCustomTitle(heading);
    }
    private void hideScrollbars(View view){
        view.setVerticalScrollBarEnabled(false);
        view.setHorizontalScrollBarEnabled(false);
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++)hideScrollbars(group.getChildAt(i));
        }
    }
    private void showDialog(AlertDialog.Builder builder){
        presentDialog(builder.create());
    }
    private void presentDialog(AlertDialog dialog){
        dialog.show();
        if(dialog.getWindow()!=null){
            dialog.getWindow().setBackgroundDrawable(shape(palette.dialog,palette.dialogBorder,24));
            dialog.getWindow().setDimAmount(0.6f);
            dialog.getWindow().setLayout((int)(getResources().getDisplayMetrics().widthPixels*.9f),-2);
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            hideScrollbars(dialog.getWindow().getDecorView());
        }
        TextView message=dialog.findViewById(android.R.id.message);
        if(message!=null){message.setTextColor(WHITE);message.setTypeface(bodyFont);message.setTextSize(15);}
        android.widget.ListView list=dialog.getListView();
        if(list!=null){
            list.setVerticalScrollBarEnabled(false);list.setHorizontalScrollBarEnabled(false);
            list.setDivider(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));list.setDividerHeight(dp(4));
            list.setPadding(dp(12),dp(5),dp(12),dp(6));
            list.post(()->{
                for(int i=0;i<list.getChildCount();i++){
                    TextView row=list.getChildAt(i).findViewById(android.R.id.text1);
                    if(row!=null){row.setTextColor(WHITE);row.setTypeface(bodyFont);}
                }
            });
        }
        styleDialogButton(dialog,AlertDialog.BUTTON_NEGATIVE,palette.surfaceHigh,WHITE);
        styleDialogButton(dialog,AlertDialog.BUTTON_POSITIVE,palette.dark?palette.accent:0xFF087A5A,Color.WHITE);
        styleDialogButton(dialog,AlertDialog.BUTTON_NEUTRAL,palette.dark?0xFF8F2942:0xFFB8324F,Color.WHITE);
    }
    private void styleDialogButton(AlertDialog dialog,int which,int fill,int color){
        android.widget.Button action=dialog.getButton(which);if(action==null)return;
        action.setAllCaps(false);action.setTypeface(titleFont);action.setTextSize(14);action.setTextColor(color);
        action.setBackground(shape(fill,0,11));action.setMinHeight(dp(44));
        action.setPadding(dp(12),dp(8),dp(12),dp(8));
    }
    private void section(String title,LinearLayout parent){TextView t=text(title,19,WHITE,true);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(10);lp.bottomMargin=dp(14);parent.addView(t,lp);}
    private String money(long cents){return String.format(Locale.US,"$%,.2f USD",cents/100.0);}
    private String percent(int bps){return String.format(Locale.US,"%.2f%%",bps/100.0);}
    private CardPayments.Breakdown cardMinimum(Debt card){
        return CardPayments.calculate(card.openingBalanceCents,card.capitalRateBps,card.annualInterestRateBps,
            card.interestAtCutCents,card.feesCents,card.installmentsCents,card.overdueCents);
    }
    private long parseAmount(String value){try{return new BigDecimal(value.replace(",",".")).movePointRight(2).setScale(0,RoundingMode.UNNECESSARY).longValueExact();}catch(Exception e){return 0;}}
    private boolean inSelectedPeriod(Transaction t){return PeriodTotals.matches(t,month,yearly,ZoneId.systemDefault());}
    private String displayMonth(){String s=month.format(DateTimeFormatter.ofPattern("MMMM yyyy",spanish));return Character.toUpperCase(s.charAt(0))+s.substring(1);}
    private String displayPeriod(){return yearly?String.valueOf(month.getYear()):displayMonth();}
    private int screenOrder(String value){switch(value){case "home":return 0;case "accounts":case "transactions":return 1;case "add":return 2;case "products":case "debts":return 3;default:return 4;}}
    private void navigate(String destination){
        if(screen.equals(destination)||navigationAnimating)return;
        backStack.push(screen);
        transitionTo(destination);
    }
    private void goBack(){
        if(navigationAnimating)return;
        if(screen.equals("add"))captureForm();
        String target=backStack.isEmpty()?"home":backStack.pop();
        if(screen.equals(target))return;
        transitionTo(target);
    }
    private void transitionTo(String target){
        int direction=Integer.compare(screenOrder(target),screenOrder(screen));
        int width=getResources().getDisplayMetrics().widthPixels;
        int height=getResources().getDisplayMetrics().heightPixels;
        navigationAnimating=true;
        if(target.equals("add")){
            screen=target;render();scroll.scrollTo(0,0);
            header.setTranslationY(height);scroll.setTranslationY(height);
            header.animate().translationY(0).setDuration(300).start();
            scroll.animate().translationY(0).setDuration(300).withEndAction(()->navigationAnimating=false).start();
        }else{
            boolean closingSheet=screen.equals("add");
            float out=closingSheet?height:(direction>=0?-width:width);
            header.animate().translationX(closingSheet?0:out).translationY(closingSheet?out:0).setDuration(160).start();
            scroll.animate().translationX(closingSheet?0:out).translationY(closingSheet?out:0).setDuration(160).withEndAction(()->{
                screen=target;render();scroll.scrollTo(0,0);
                float incoming=closingSheet?0:(direction>=0?width:-width);
                header.setTranslationX(incoming);scroll.setTranslationX(incoming);
                header.setTranslationY(0);scroll.setTranslationY(0);
                header.animate().translationX(0).setDuration(closingSheet?0:200).start();
                scroll.animate().translationX(0).setDuration(closingSheet?0:200).withEndAction(()->navigationAnimating=false).start();
            }).start();
        }
    }
    private void render(){
        header.removeAllViews();content.removeAllViews();nav.removeAllViews();
        header();
        switch(screen){case "home":dashboard();break;case "accounts":accountsScreen();break;case "transactions":movements();break;case "products":case "debts":debtScreen();break;case "add":addScreen();break;default:settings();}
        bottomNav();
        navHost.post(this::updateNavBackdrop);
    }
    private void header(){
        ViewGroup.LayoutParams params=header.getLayoutParams();
        params.height=dp(56);
        header.setLayoutParams(params);
        if(screen.equals("add")||screen.equals("transactions")){
            TextView back=text("‹",32,WHITE,false);back.setOnClickListener(v->goBack());header.addView(back,new LinearLayout.LayoutParams(dp(38),-2));
        }
        String title=screen.equals("home")?"Inicio":screen.equals("add")?"Nueva transacción":screen.equals("accounts")?"Cuentas":screen.equals("transactions")?"Movimientos":screen.equals("products")||screen.equals("debts")?"Productos":"Ajustes";
        TextView label=text(title,20,WHITE,true);header.addView(label,new LinearLayout.LayoutParams(0,-2,1));
    }
    private void bottomNav(){
        if(screen.equals("add")){navHost.setVisibility(View.GONE);return;}navHost.setVisibility(View.VISIBLE);
        navItem(NavIconView.Symbol.HOME,"Inicio","home");navItem(NavIconView.Symbol.RECEIPT,"Cuentas","accounts");
        FrameLayout plus=new FrameLayout(this);
        plus.setContentDescription("Nueva transacción");plus.setClickable(true);plus.setFocusable(true);
        GradientDrawable glass=new GradientDrawable(GradientDrawable.Orientation.TL_BR,palette.dark
            ?new int[]{0xB449605A,0x9B283631,0x80313539}:new int[]{0xE8FFFFFF,0xC9DFF2EA,0xB8D3E7DE});
        glass.setCornerRadius(dp(28));glass.setStroke(dp(1),palette.dark?0x99A7D6C7:0xDFFFFFFF);
        GradientDrawable mask=shape(Color.WHITE,0,28);
        plus.setBackground(new RippleDrawable(ColorStateList.valueOf(palette.dark?0x55FFFFFF:0x33087A5A),glass,mask));
        NavIconView plusIcon=new NavIconView(this,NavIconView.Symbol.ADD,palette.dark?0xFFDAFFF0:palette.accentText);
        plus.addView(plusIcon,new FrameLayout.LayoutParams(dp(27),dp(27),Gravity.CENTER));
        plus.setOnClickListener(v->{formType="Gasto";formCategory=settings.defaultExpenseCategory();formAccount=settings.defaultAccount();formAccountDebtId=null;
            formDebtId=null;formAmount="";formDescription="";formNote="";formDate=LocalDate.now();formApplyLegalDeductions=true;navigate("add");});
        LinearLayout.LayoutParams mid=new LinearLayout.LayoutParams(dp(52),dp(52));mid.setMargins(dp(6),0,dp(6),0);nav.addView(plus,mid);
        navItem(NavIconView.Symbol.CARD,"Productos","products");navItem(NavIconView.Symbol.TUNE,"Ajustes","settings");
    }
    private void navItem(NavIconView.Symbol icon,String label,String target){
        LinearLayout cell=column();cell.setGravity(Gravity.CENTER);boolean active=screen.equals(target)||(target.equals("accounts")&&screen.equals("transactions"));int color=active?GREEN:MUTED;
        NavIconView i=new NavIconView(this,icon,color);TextView t=text(label,11,color,active);t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        cell.addView(i,new LinearLayout.LayoutParams(dp(24),dp(24)));add(cell,t);
        cell.setContentDescription(label);cell.setFocusable(true);cell.setOnClickListener(v->navigate(target));
        nav.addView(cell,new LinearLayout.LayoutParams(0,-1,1));
    }
    private void updateNavBackdrop(){
        if(navHost.getVisibility()!=View.VISIBLE||navBlur.getWidth()==0||scroll.getHeight()==0)return;
        long now=SystemClock.uptimeMillis();if(now-lastNavCapture<32)return;lastNavCapture=now;
        int width=Math.max(1,navBlur.getWidth()/2),height=Math.max(1,navBlur.getHeight()/2);
        if(navBitmap==null||navBitmap.getWidth()!=width||navBitmap.getHeight()!=height){
            if(navBitmap!=null)navBitmap.recycle();navBitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);navBlur.setImageBitmap(navBitmap);
        }
        navBitmap.eraseColor(BG);
        int[] navLocation=new int[2],contentLocation=new int[2];navBlur.getLocationOnScreen(navLocation);content.getLocationOnScreen(contentLocation);
        Canvas canvas=new Canvas(navBitmap);canvas.scale(0.5f,0.5f);
        canvas.translate(contentLocation[0]-navLocation[0],contentLocation[1]-navLocation[1]);
        content.draw(canvas);navBlur.invalidate();
    }
    private void periodPicker(LinearLayout parent){
        LinearLayout modes=row();
        TextView monthly=button("Mes",yearly?CARD:palette.accent,yearly?WHITE:palette.accentText,()->{yearly=false;if(month.isAfter(YearMonth.now()))month=YearMonth.now();render();});
        TextView annual=button("Año",yearly?palette.accent:CARD,yearly?palette.accentText:WHITE,()->{yearly=true;render();});
        LinearLayout.LayoutParams modeLp=new LinearLayout.LayoutParams(0,-2,1);modeLp.rightMargin=dp(8);modes.addView(monthly,modeLp);modes.addView(annual,new LinearLayout.LayoutParams(0,-2,1));add(parent,modes);gap(parent,10);
        LinearLayout r=row();TextView previous=button("‹",CARD,WHITE,()->{
            if(yearly){if(month.getYear()>YearMonth.now().getYear()-2){month=month.minusYears(1);render();}}
            else if(month.isAfter(YearMonth.now().minusMonths(24))){month=month.minusMonths(1);render();}
        });
        TextView current=button(displayPeriod()+"  ▾",CARD,WHITE,this::choosePeriod);TextView next=button("›",CARD,WHITE,()->{
            if(yearly){if(month.getYear()<YearMonth.now().getYear()){month=month.plusYears(1);render();}}
            else if(month.isBefore(YearMonth.now())){month=month.plusMonths(1);render();}
        });
        r.addView(previous,new LinearLayout.LayoutParams(dp(48),-2));LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,-2,1);cp.setMargins(dp(8),0,dp(8),0);r.addView(current,cp);r.addView(next,new LinearLayout.LayoutParams(dp(48),-2));add(parent,r);gap(parent,18);
    }
    private void choosePeriod(){
        LinearLayout form=pickerBody(yearly?"Seleccionar año":"Seleccionar mes");
        ScrollView choices=new ScrollView(this);choices.setVerticalScrollBarEnabled(false);choices.setHorizontalScrollBarEnabled(false);LinearLayout list=column();choices.addView(list);
        add(form,choices);if(!yearly)choices.getLayoutParams().height=Math.min(dp(520),(int)(getResources().getDisplayMetrics().heightPixels*.65f));
        AlertDialog dialog=new AlertDialog.Builder(this).setView(form).create();
        for(int i=0;i<(yearly?3:25);i++){
            YearMonth candidate=yearly?YearMonth.now().minusYears(i):YearMonth.now().minusMonths(i);
            boolean selected=yearly?candidate.getYear()==month.getYear():candidate.equals(month);
            String label=yearly?String.valueOf(candidate.getYear()):candidate.format(DateTimeFormatter.ofPattern("MMMM yyyy",spanish));
            TextView item=text(label,15,selected?GREEN:WHITE,selected);
            item.setPadding(dp(14),dp(13),dp(14),dp(13));
            if(selected)item.setBackground(shape(palette.selected,0,10));
            item.setOnClickListener(v->{month=yearly?YearMonth.of(candidate.getYear(),month.getMonthValue()):candidate;dialog.dismiss();render();});add(list,item);gap(list,3);
        }
        gap(form,10);add(form,button("Cancelar",palette.surfaceHigh,WHITE,dialog::dismiss));showPickerDialog(dialog);
    }
    private LinearLayout pickerBody(String title){
        LinearLayout form=column();form.setPadding(dp(18),dp(20),dp(18),dp(18));
        add(form,text(title,20,WHITE,true));gap(form,16);return form;
    }
    private void showPickerDialog(AlertDialog dialog){
        presentDialog(dialog);
    }
    private void chooseDate(){
        LinearLayout form=pickerBody("Seleccionar fecha");
        YearMonth[] displayed={YearMonth.from(formDate)};LocalDate[] selected={formDate};
        LinearLayout heading=row();LinearLayout calendar=column();
        TextView label=text("",16,WHITE,true);label.setGravity(Gravity.CENTER);
        Runnable[] redraw=new Runnable[1];redraw[0]=()->{
            label.setText(displayed[0].format(DateTimeFormatter.ofPattern("MMMM yyyy",spanish)));
            drawCalendar(calendar,displayed[0],selected,redraw[0]);
        };
        heading.addView(button("‹",CARD,WHITE,()->{displayed[0]=displayed[0].minusMonths(1);selected[0]=displayed[0].atDay(Math.min(selected[0].getDayOfMonth(),displayed[0].lengthOfMonth()));redraw[0].run();}),new LinearLayout.LayoutParams(dp(46),-2));
        heading.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        heading.addView(button("›",CARD,WHITE,()->{displayed[0]=displayed[0].plusMonths(1);selected[0]=displayed[0].atDay(Math.min(selected[0].getDayOfMonth(),displayed[0].lengthOfMonth()));redraw[0].run();}),new LinearLayout.LayoutParams(dp(46),-2));
        add(form,heading);gap(form,10);add(form,calendar);redraw[0].run();gap(form,18);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(form).create();
        LinearLayout actions=row();TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,dialog::dismiss);
        TextView save=button("Guardar",palette.accent,palette.accentText,()->{captureForm();formDate=selected[0];dialog.dismiss();render();});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.rightMargin=dp(8);actions.addView(cancel,lp);actions.addView(save,new LinearLayout.LayoutParams(0,-2,1));add(form,actions);
        showPickerDialog(dialog);
    }
    private void drawCalendar(LinearLayout calendar,YearMonth shown,LocalDate[] selected,Runnable redraw){
        calendar.removeAllViews();String[] weekdays={"L","M","X","J","V","S","D"};
        LinearLayout days=row();for(String weekday:weekdays){TextView w=text(weekday,12,MUTED,true);w.setGravity(Gravity.CENTER);days.addView(w,new LinearLayout.LayoutParams(0,dp(28),1));}add(calendar,days);
        int offset=shown.atDay(1).getDayOfWeek().getValue()-1;
        int weeks=(offset+shown.lengthOfMonth()+6)/7;
        for(int week=0;week<weeks;week++){
            LinearLayout line=row();
            for(int column=0;column<7;column++){
                int day=week*7+column-offset+1;boolean valid=day>=1&&day<=shown.lengthOfMonth();
                boolean chosen=valid&&shown.atDay(day).equals(selected[0]);
                TextView cell=text(valid?String.valueOf(day):"",14,chosen?palette.accentText:valid?MUTED:BG,chosen);
                cell.setGravity(Gravity.CENTER);cell.setBackground(shape(chosen?palette.accent:CARD,0,9));
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(42),1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));line.addView(cell,lp);
                if(valid){int selectedDay=day;cell.setOnClickListener(v->{selected[0]=shown.atDay(selectedDay);redraw.run();});}
            }
            add(calendar,line);
        }
    }
    private long total(String type){
        return PeriodTotals.total(transactions,type,month,yearly,ZoneId.systemDefault());
    }
    private long salaryGrossForMonth(YearMonth target){
        long gross=0;
        for(Transaction t:transactions)if("confirmed".equals(t.status)&&"Ingreso".equals(t.type)&&"Salario".equals(t.category)&&t.applyLegalDeductions){
            LocalDate date=Instant.ofEpochMilli(t.occurredAt).atZone(ZoneId.systemDefault()).toLocalDate();
            if(YearMonth.from(date).equals(target))gross+=t.amountCents;
        }
        return gross;
    }
    private void dashboard(){
        periodPicker(content);
        long income=total("Ingreso"),expense=total("Gasto");
        LinearLayout main=card(content,CARD,BORDER);add(main,text(yearly?"DINERO LIBRE DEL AÑO":"DINERO LIBRE DEL MES",12,MUTED,true));gap(main,10);
        add(main,text(money(income-expense),36,WHITE,true));gap(main,18);
        LinearLayout totals=row();LinearLayout a=miniCard("Ingresos",money(income),GREEN),b=miniCard("Gastos",money(expense),RED);
        totals.addView(a,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,-2,1);bp.leftMargin=dp(10);totals.addView(b,bp);add(main,totals);
        dashboardCharts();
        budgetWarnings();
        int pending=0;for(Transaction t:transactions)if("draft".equals(t.status))pending++;
        LinearLayout alert=card(content,palette.alert,palette.alertBorder);add(alert,text(pending+" compras por revisar",19,YELLOW,true));gap(alert,5);
        add(alert,text(pending==0?"No hay alertas bancarias pendientes":"Confirma o descarta los borradores detectados",13,palette.alertText,false));gap(alert,12);
        add(alert,button("Revisar movimientos  →",palette.alertButton,0xFF241E0B,()->navigate("transactions")));
        section("Deudas y líneas de crédito",content);
        LinearLayout debtCard=card(content,CARD,BORDER);long cards=0,loans=0;for(Debt d:debts)if(d.kind.equals("Tarjeta"))cards+=d.openingBalanceCents;else loans+=d.openingBalanceCents;
        add(debtCard,text("Tarjetas de crédito",13,MUTED,false));add(debtCard,text(money(cards),22,WHITE,true));gap(debtCard,12);
        add(debtCard,text("Préstamos",13,MUTED,false));add(debtCard,text(money(loans),22,WHITE,true));gap(debtCard,14);
        add(debtCard,button("Ver detalle  →",palette.surfaceHigh,WHITE,()->navigate("debts")));
        section("Movimientos recientes",content);
        LinearLayout recent=card(content,CARD,BORDER);int shown=0;
        for(Transaction t:transactions){if(!"confirmed".equals(t.status))continue;transactionRow(recent,t);if(++shown==4)break;}
        if(shown==0)add(recent,text("Aún no hay movimientos. Pulsa + para comenzar.",14,MUTED,false));
        else {gap(recent,8);add(recent,button("Ver todos  →",palette.surfaceHigh,WHITE,()->navigate("transactions")));}
    }
    private void dashboardCharts(){
        Map<String,Long> byCategory=new LinkedHashMap<>();long[] trendValues=new long[yearly?12:month.lengthOfMonth()];
        for(Transaction t:transactions)if("confirmed".equals(t.status)&&"Gasto".equals(t.type)&&inSelectedPeriod(t)){
            String category=t.category==null||t.category.isEmpty()?"Otro":t.category;
            byCategory.merge(category,t.amountCents,Long::sum);
            LocalDate date=Instant.ofEpochMilli(t.occurredAt).atZone(ZoneId.systemDefault()).toLocalDate();
            trendValues[yearly?date.getMonthValue()-1:date.getDayOfMonth()-1]+=t.amountCents;
        }
        List<Map.Entry<String,Long>> entries=new ArrayList<>(byCategory.entrySet());
        entries.sort((a,b)->Long.compare(b.getValue(),a.getValue()));
        List<String> labels=new ArrayList<>();List<Long> values=new ArrayList<>();
        for(int i=0;i<entries.size();i++){
            if(i<5){labels.add(entries.get(i).getKey());values.add(entries.get(i).getValue());}
            else if(i==5){labels.add("Otros");values.add(entries.get(i).getValue());}
            else values.set(5,values.get(5)+entries.get(i).getValue());
        }
        long[] sliceValues=new long[values.size()];int[] colors=new int[values.size()];boolean[] usedColors=new boolean[palette.chartColors.length];
        for(int i=0;i<values.size();i++){sliceValues[i]=values.get(i);colors[i]=palette.chartColor(labels.get(i),usedColors);}
        section("Gastos por categoría",content);
        LinearLayout pieCard=card(content,CARD,BORDER);
        SpendingPieView pie=new SpendingPieView(this);pie.setData(sliceValues,colors);
        pieCard.addView(pie,new LinearLayout.LayoutParams(-1,dp(205)));
        if(labels.isEmpty()){add(pieCard,text("Las categorías aparecerán al registrar gastos.",13,MUTED,false));}
        else for(int i=0;i<labels.size();i++){
            LinearLayout legend=row();View swatch=new View(this);swatch.setBackground(shape(colors[i],0,5));
            legend.addView(swatch,new LinearLayout.LayoutParams(dp(12),dp(12)));
            TextView label=text(labels.get(i),13,WHITE,false);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=dp(10);legend.addView(label,lp);
            legend.addView(text(money(values.get(i)),13,MUTED,true));
            LinearLayout.LayoutParams rowLp=new LinearLayout.LayoutParams(-1,-2);rowLp.topMargin=dp(8);pieCard.addView(legend,rowLp);
        }
        section("Tendencia de gastos",content);
        LinearLayout trendCard=card(content,CARD,BORDER);
        add(trendCard,text((yearly?"Gasto mensual · ":"Gasto diario · ")+displayPeriod(),13,MUTED,false));gap(trendCard,8);
        SpendingTrendView trend=new SpendingTrendView(this);trend.setData(trendValues,yearly);
        trendCard.addView(trend,new LinearLayout.LayoutParams(-1,dp(170)));
    }
    private void budgetWarnings(){
        if(!settings.budgetEnabled())return;
        List<BudgetAlerts.Alert> alerts=BudgetAlerts.calculate(transactions,YearMonth.now(),ZoneId.systemDefault(),settings.budgets(),settings.budgetThreshold());
        if(alerts.isEmpty())return;
        section("Alertas de presupuesto",content);
        LinearLayout warning=card(content,palette.alert,palette.alertBorder);
        for(BudgetAlerts.Alert alert:alerts){
            String detail=alert.category+" · "+alert.percent+"% · "+money(alert.spentCents)+" de "+money(alert.limitCents);
            add(warning,text(detail,14,palette.alertText,alert.percent>=100));gap(warning,8);
        }
        add(warning,button("Configurar límites  →",palette.alertButton,0xFF241E0B,()->navigate("settings")));
    }
    private LinearLayout miniCard(String title,String value,int accent){LinearLayout c=column();c.setPadding(dp(12),dp(14),dp(12),dp(14));c.setBackground(shape(palette.surfaceLow,BORDER,12));add(c,text(title,13,MUTED,false));gap(c,7);add(c,text(value,18,accent,true));return c;}
    private void transactionRow(LinearLayout parent,Transaction t){
        LinearLayout r=row();TextView symbol=text(t.type.equals("Ingreso")?"▣":t.type.equals("Gasto")?"◉":"⇄",20,t.type.equals("Ingreso")?GREEN:t.type.equals("Gasto")?RED:YELLOW,true);
        r.addView(symbol,new LinearLayout.LayoutParams(dp(34),-2));LinearLayout detail=column();add(detail,text(t.description,15,WHITE,true));add(detail,text(t.category+(t.applyLegalDeductions?" bruto · Desc. de ley":"")+" • "+Instant.ofEpochMilli(t.occurredAt).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ofPattern("dd MMM",spanish)),12,MUTED,false));r.addView(detail,new LinearLayout.LayoutParams(0,-2,1));
        String sign=t.type.equals("Ingreso")?"+":t.type.equals("Gasto")?"−":"";TextView value=text(sign+money(t.amountCents),15,t.type.equals("Ingreso")?GREEN:t.type.equals("Gasto")?RED:WHITE,true);r.addView(value);
        r.setOnClickListener(v->transactionDetails(t));add(parent,r);line(parent);
    }
    private void accountsScreen(){
        section("Cuentas bancarias",content);
        if(accounts.isEmpty()){
            LinearLayout empty=card(content,CARD,BORDER);
            add(empty,text("Aún no hay cuentas bancarias registradas.",14,MUTED,false));
        }
        for(Account account:accounts){
            LinearLayout item=card(content,CARD,BORDER);
            add(item,text(account.name,19,WHITE,true));gap(item,4);
            add(item,text(account.bank+" · "+account.type,13,MUTED,false));gap(item,14);
            add(item,text("SALDO ACTUAL ESTIMADO",11,MUTED,true));gap(item,3);
            add(item,text(money(accountBalance(account)),21,WHITE,true));
        }
        add(content,button("+ Añadir cuenta bancaria",palette.surfaceHigh,WHITE,this::newAccount));gap(content,20);
        section("Movimientos",content);
        add(content,button("Ver todos los movimientos  →",palette.surfaceHigh,WHITE,()->navigate("transactions")));
    }
    private long accountBalance(Account account){
        long balance=account.openingBalanceCents;
        Map<YearMonth,Long> salaries=new LinkedHashMap<>();
        for(Transaction t:transactions){
            if(!"confirmed".equals(t.status)||!account.name.equals(t.account))continue;
            if("Ingreso".equals(t.type)){
                balance+=t.amountCents;
                if(t.applyLegalDeductions&&"Salario".equals(t.category))
                    salaries.merge(PeriodTotals.transactionMonth(t,ZoneId.systemDefault()),t.amountCents,Long::sum);
            }else if("Gasto".equals(t.type)||"Pago de deuda".equals(t.type))balance-=t.amountCents;
        }
        for(long gross:salaries.values())balance-=LegalDeductions.calculate(gross).totalCents;
        return balance;
    }
    private void newAccount(){
        LinearLayout form=column();form.setPadding(dp(18),dp(20),dp(18),dp(18));
        add(form,text("Añadir cuenta bancaria",21,WHITE,true));gap(form,14);
        EditText name=cardInput(form,"NOMBRE","Ej. Cuenta principal",false,null);
        EditText bank=cardInput(form,"BANCO","Nombre del banco",false,null);
        String[] types={"Ahorro","Corriente"};final int[] selected={0};
        TextView type=button("Tipo: Ahorro  ▾",CARD,WHITE,()->{});
        type.setOnClickListener(v->showDialog(titledDialog("Tipo de cuenta").setItems(types,(d,w)->{
            selected[0]=w;type.setText("Tipo: "+types[w]+"  ▾");
        })));add(form,type);gap(form,12);
        EditText opening=cardInput(form,"SALDO INICIAL","Monto disponible (USD)",true,"0.00");
        LinearLayout actions=row();TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,()->{});
        TextView save=button("Guardar",palette.dark?palette.accent:0xFF087A5A,Color.WHITE,()->{});
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.rightMargin=dp(8);
        actions.addView(cancel,lp);actions.addView(save,new LinearLayout.LayoutParams(0,-2,1));add(form,actions);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(form).create();
        cancel.setOnClickListener(v->dialog.dismiss());
        save.setOnClickListener(v->{String label=name.getText().toString().trim(),bankName=bank.getText().toString().trim();
            if(label.isEmpty()||bankName.isEmpty()||!validMoney(opening.getText().toString(),false)){
                Toast.makeText(this,"Completa nombre, banco y saldo inicial",Toast.LENGTH_SHORT).show();return;
            }
            for(Account existing:accounts)if(existing.name.equalsIgnoreCase(label)){
                Toast.makeText(this,"Ya existe una cuenta con ese nombre",Toast.LENGTH_SHORT).show();return;
            }
            Account account=new Account();account.name=label;account.bank=bankName;account.type=types[selected[0]];
            account.openingBalanceCents=parseAmount(opening.getText().toString());model.add(account);dialog.dismiss();
        });presentDialog(dialog);
    }
    private void movements(){
        periodPicker(content);
        LinearLayout filters=row();for(String name:new String[]{"Todos","Gasto","Ingreso"}){
            TextView b=button(name,filter.equals(name)?WHITE:CARD,filter.equals(name)?BG:WHITE,()->{filter=name;render();});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.rightMargin=dp(6);filters.addView(b,lp);
        }add(content,filters);gap(content,18);
        int pending=0;for(Transaction t:transactions)if("draft".equals(t.status))pending++;
        section("Por revisar"+(pending>0?" · "+pending:""),content);
        LinearLayout drafts=card(content,CARD,BORDER);
        if(pending==0)add(drafts,text("No hay compras pendientes de revisión.",14,MUTED,false));
        else for(Transaction t:transactions)if("draft".equals(t.status))transactionRow(drafts,t);
        section("Movimientos confirmados",content);
        LinearLayout list=card(content,CARD,BORDER);int count=0;
        for(Transaction t:transactions)if("confirmed".equals(t.status)&&inSelectedPeriod(t)&&(filter.equals("Todos")||filter.equals(t.type))){transactionRow(list,t);count++;}
        if(count==0)add(list,text(yearly?"No hay movimientos para este año y filtro.":"No hay movimientos para este mes y filtro.",14,MUTED,false));
    }
    private void transactionDetails(Transaction t){
        if("draft".equals(t.status)){reviewDraft(t);return;}
        LinearLayout form=column();form.setPadding(dp(18),dp(20),dp(18),dp(18));
        add(form,text(t.description,21,WHITE,true));gap(form,18);
        transactionDetailRow(form,"TIPO",t.type);
        transactionDetailRow(form,"CATEGORÍA",t.category);
        transactionDetailRow(form,"CUENTA",t.account);
        LocalDate date=Instant.ofEpochMilli(t.occurredAt).atZone(ZoneId.systemDefault()).toLocalDate();
        transactionDetailRow(form,"FECHA",date.format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy",spanish)));
        add(form,text(t.applyLegalDeductions?"IMPORTE BRUTO":"IMPORTE",12,MUTED,true));gap(form,5);
        add(form,text(money(t.amountCents),23,WHITE,true));
        if(t.applyLegalDeductions){
            gap(form,12);
            add(form,text("Los descuentos de ley se calculan sobre el salario acumulado del mes.",13,MUTED,false));
        }
        gap(form,22);
        LinearLayout actions=row();
        TextView close=button("Cerrar",palette.surfaceHigh,WHITE,()->{});
        TextView delete=button("Eliminar",palette.dark?0xFF8F2942:0xFFB8324F,Color.WHITE,()->{});
        LinearLayout.LayoutParams closeLp=new LinearLayout.LayoutParams(0,-2,1);closeLp.rightMargin=dp(8);
        actions.addView(close,closeLp);actions.addView(delete,new LinearLayout.LayoutParams(0,-2,1));add(form,actions);
        ScrollView scroller=new ScrollView(this);scroller.setVerticalScrollBarEnabled(false);
        scroller.setHorizontalScrollBarEnabled(false);scroller.addView(form);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(scroller).create();
        close.setOnClickListener(v->dialog.dismiss());
        delete.setOnClickListener(v->{dialog.dismiss();confirmDeleteTransaction(t);});
        presentDialog(dialog);
    }
    private void transactionDetailRow(LinearLayout parent,String label,String value){
        add(parent,text(label,12,MUTED,true));gap(parent,5);
        add(parent,text(value==null?"—":value,15,WHITE,false));gap(parent,13);
    }
    private void confirmDeleteTransaction(Transaction t){
        LinearLayout form=column();form.setPadding(dp(18),dp(20),dp(18),dp(18));
        add(form,text("Eliminar movimiento",21,WHITE,true));gap(form,14);
        add(form,text("¿Eliminar «"+t.description+"»? Esta acción no se puede deshacer.",15,MUTED,false));gap(form,22);
        LinearLayout actions=row();
        TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,()->{});
        TextView delete=button("Eliminar",palette.dark?0xFF8F2942:0xFFB8324F,Color.WHITE,()->{});
        LinearLayout.LayoutParams cancelLp=new LinearLayout.LayoutParams(0,-2,1);cancelLp.rightMargin=dp(8);
        actions.addView(cancel,cancelLp);actions.addView(delete,new LinearLayout.LayoutParams(0,-2,1));add(form,actions);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(form).create();
        cancel.setOnClickListener(v->dialog.dismiss());
        delete.setOnClickListener(v->{model.delete(t);dialog.dismiss();});
        presentDialog(dialog);
    }
    private void reviewDraft(Transaction t){
        LinearLayout form=column();form.setPadding(dp(24),0,dp(24),dp(8));
        EditText description=field("Comercio o concepto",false),amount=field("Importe USD",true),account=field("Cuenta o tarjeta",false);
        description.setText(t.description);amount.setText(String.format(Locale.US,"%.2f",t.amountCents/100.0));account.setText(t.account);
        String[] chosen={t.category==null?"Otro":t.category};
        TextView category=button("Categoría: "+chosen[0]+"  ▾",palette.surfaceHigh,WHITE,()->{});
        category.setOnClickListener(v->showDialog(titledDialog("Categoría").setItems(AppSettings.CATEGORIES,(d,w)->{
            chosen[0]=AppSettings.CATEGORIES[w];category.setText("Categoría: "+chosen[0]+"  ▾");
        })));
        add(form,description);gap(form,8);add(form,amount);gap(form,8);add(form,category);gap(form,8);add(form,account);
        AlertDialog dialog=titledDialog("Revisar compra").setView(form).setNegativeButton("Cerrar",null)
            .setNeutralButton("Descartar",(d,w)->model.delete(t)).setPositiveButton("Confirmar",null).create();
        dialog.setOnShowListener(ignored->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            long cents=parseAmount(amount.getText().toString());String label=description.getText().toString().trim();
            if(cents<=0||label.isEmpty()||account.getText().toString().trim().isEmpty()){
                Toast.makeText(this,"Completa concepto, importe y cuenta",Toast.LENGTH_SHORT).show();return;
            }
            t.amountCents=cents;t.description=label;t.category=chosen[0];t.account=account.getText().toString().trim();t.status="confirmed";
            model.update(t);dialog.dismiss();
        }));
        presentDialog(dialog);
    }
    private void debtScreen(){
        long total=0,monthly=0;for(Debt d:debts){total+=d.openingBalanceCents;
            monthly+=d.kind.equals("Tarjeta")?d.committedPaymentCents:d.monthlyPaymentCents;}
        LinearLayout summary=card(content,CARD,BORDER);add(summary,text("DEUDA TOTAL ACTIVA",12,MUTED,true));gap(summary,8);add(summary,text(money(total),34,WHITE,true));gap(summary,15);
        LinearLayout stat=miniCard("Compromiso mensual",money(monthly),WHITE);add(summary,stat);
        section("Tarjetas de crédito",content);
        int cardCount=0;for(Debt d:debts)if(d.kind.equals("Tarjeta")){debtCard(d);cardCount++;}
        if(cardCount==0)emptyDebt("Aún no hay tarjetas registradas.");
        add(content,button("+ Añadir tarjeta",palette.surfaceHigh,WHITE,()->newDebt("Tarjeta")));gap(content,20);
        section("Préstamos personales",content);
        int loanCount=0;for(Debt d:debts)if(d.kind.equals("Préstamo")){debtCard(d);loanCount++;}
        if(loanCount==0)emptyDebt("Aún no hay préstamos registrados.");
        add(content,button("+ Añadir préstamo",palette.surfaceHigh,WHITE,()->newDebt("Préstamo")));
    }
    private void emptyDebt(String value){LinearLayout c=card(content,CARD,BORDER);add(c,text(value,14,MUTED,false));}
    private void debtCard(Debt d){
        LinearLayout c=card(content,CARD,BORDER);
        if(d.kind.equals("Tarjeta")){
            LinearLayout summary=row();LinearLayout imageBox=column();cardFace(imageBox,d,112);
            summary.addView(imageBox,new LinearLayout.LayoutParams(0,dp(112),1));
            LinearLayout figures=column();
            add(figures,text("SALDO UTILIZADO",10,MUTED,true));gap(figures,3);
            add(figures,text(money(d.openingBalanceCents),16,RED,true));gap(figures,6);
            add(figures,text("MÍNIMO ESTIMADO",10,MUTED,true));gap(figures,3);
            add(figures,text(money(cardMinimum(d).totalCents),14,WHITE,true));gap(figures,6);
            add(figures,text("COMPROMETIDO A PAGAR",10,MUTED,true));gap(figures,3);
            add(figures,text(money(d.committedPaymentCents),14,WHITE,true));
            LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(0,-2,1.1f);fp.leftMargin=dp(14);summary.addView(figures,fp);
            add(c,summary);c.setContentDescription(debtLabel(d)+", saldo "+money(d.openingBalanceCents)
                +", mínimo estimado "+money(cardMinimum(d).totalCents)+", comprometido "+money(d.committedPaymentCents));
            c.setOnClickListener(v->cardDetails(d));
            c.setOnLongClickListener(v->{cardActions(d);return true;});
            return;
        }
        add(c,text(d.name,18,WHITE,true));
        gap(c,14);
        add(c,text("Saldo restante",13,MUTED,false));gap(c,4);
        add(c,text(money(d.openingBalanceCents),25,WHITE,true));gap(c,10);
        add(c,text("Monto original: "+money(d.limitOrOriginalCents),13,MUTED,false));
        if(d.monthlyPaymentCents>0)add(c,text("Pago mensual: "+money(d.monthlyPaymentCents),13,MUTED,false));gap(c,16);
        add(c,button("Registrar cuota",WHITE,BG,()->{formType="Pago de deuda";formDebtId=d.id;navigate("add");}));
    }
    private void cardDetails(Debt d){
        CardPayments.Breakdown minimum=cardMinimum(d);
        String details=d.name+" · "+d.bank+" · "+d.cardType+" · "+d.cardNetwork
            +"\nLímite: "+money(d.limitOrOriginalCents)
            +"\nSaldo utilizado: "+money(d.openingBalanceCents)
            +"\nInterés anual: "+percent(d.annualInterestRateBps)
            +"\n\nMínimo estimado: "+money(minimum.totalCents)
            +"\nCapital ("+percent(d.capitalRateBps)+"): "+money(minimum.capitalCents)
            +"\nIntereses"+(minimum.interestEstimated?" aproximados":" del corte")+": "+money(minimum.interestCents)
            +"\nIVA estimado (13%): "+money(minimum.interestTaxCents)
            +"\nCargos y seguros: "+money(minimum.feesCents)
            +"\nCuotas del mes: "+money(minimum.installmentsCents)
            +"\nMora/sobregiro: "+money(minimum.overdueCents)
            +"\n\nComprometido a pagar: "+money(d.committedPaymentCents);
        showDialog(titledDialog(debtLabel(d)).setMessage(details).setNegativeButton("Cerrar",null)
            .setPositiveButton("Registrar pago",(dialog,which)->registerPayment(d)));
    }
    private void cardActions(Debt d){
        showDialog(titledDialog(debtLabel(d)).setItems(
            new String[]{"Editar tarjeta","Registrar pago","Eliminar tarjeta"},(dialog,which)->{
                if(which==0)cardEditor(d);
                else if(which==1)registerPayment(d);
                else confirmDeleteCard(d);
            }).setNegativeButton("Cerrar",null));
    }
    private void confirmDeleteCard(Debt d){
        showDialog(titledDialog("Eliminar tarjeta").setMessage("Se eliminará "+debtLabel(d)
            +". Los movimientos anteriores permanecerán en el historial, sin vínculo a esta tarjeta.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(dialog,which)->model.delete(d)));
    }
    private void registerPayment(Debt d){
        formType="Pago de deuda";formDebtId=d.id;formAccountDebtId=null;
        formAmount="";formDescription="Pago de "+debtLabel(d);formAccount=settings.defaultAccount();
        navigate("add");
    }
    private void cardFace(LinearLayout parent,Debt d,int heightDp){
        int art=artworkResource(d.artworkKey);
        if(art!=0){
            ImageView image=new ImageView(this);image.setImageResource(art);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setContentDescription("Diseño de "+debtLabel(d));image.setBackground(shape(palette.surfaceLow,BORDER,14));
            parent.addView(image,new LinearLayout.LayoutParams(-1,dp(heightDp)));return;
        }
        LinearLayout face=column();face.setPadding(dp(10),dp(9),dp(10),dp(9));face.setBackground(shape(0xFF183A4B,0xFF31566A,12));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(heightDp));parent.addView(face,lp);
        int logo=bankLogoResource(d.bank);
        if(logo!=0){ImageView image=new ImageView(this);image.setImageResource(logo);image.setScaleType(ImageView.ScaleType.FIT_CENTER);face.addView(image,new LinearLayout.LayoutParams(dp(32),dp(32)));}
        else add(face,text(d.bank==null?"Kromer":d.bank,12,0xFFFFFFFF,true));
        gap(face,8);add(face,text(d.name==null?"Tarjeta":d.name,11,0xFFFFFFFF,true));
        add(face,text(d.cardNetwork==null?"":d.cardNetwork.toUpperCase(spanish),10,0xFFFFFFFF,true));
    }
    private int artworkResource(String key){
        if(key==null)return 0;
        switch(key){
            case "cuscatlan_cashback":return R.drawable.art_cuscatlan_cashback;
            case "credisiman_clasica":return R.drawable.art_credisiman_clasica;
            case "bac_economia_oro":return R.drawable.art_bac_economia_oro;
            case "bac_economia_clasica":return R.drawable.art_bac_economia_clasica;
            case "bac_amex_blue":return R.drawable.art_bac_amex_blue;
            case "promerica_mitarjeta":return R.drawable.art_promerica_mitarjeta;
            case "agricola_oro":return R.drawable.art_agricola_oro;
            default:return 0;
        }
    }
    private int bankLogoResource(String bank){
        if(bank==null)return 0;String b=bank.toLowerCase(spanish);
        if(b.contains("bac"))return R.drawable.logo_bac;
        if(b.contains("cuscat"))return R.drawable.logo_cuscatlan;
        if(b.contains("credi")||b.contains("siman"))return R.drawable.logo_credisiman;
        if(b.contains("agrícola")||b.contains("agricola"))return R.drawable.logo_agricola;
        if(b.contains("promerica"))return R.drawable.logo_promerica;
        return 0;
    }
    private String suggestedArtwork(String bank,String name,String tier,String network){
        String b=bank.toLowerCase(spanish),n=name.toLowerCase(spanish);
        if(b.contains("cuscat"))return "cuscatlan_cashback";
        if(b.contains("credi")||b.contains("siman"))return "credisiman_clasica";
        if(b.contains("promerica"))return "promerica_mitarjeta";
        if(b.contains("agrícola")||b.contains("agricola"))return "agricola_oro";
        if(b.contains("bac")){
            if(network.equals("American Express")||n.contains("amex"))return "bac_amex_blue";
            if(n.contains("econom")&&tier.equals("Oro"))return "bac_economia_oro";
            if(n.contains("econom"))return "bac_economia_clasica";
        }
        return "generic";
    }
    private void newDebt(String kind){
        if(kind.equals("Tarjeta")){newCard();return;}
        LinearLayout form=column();form.setPadding(dp(18),0,dp(18),0);
        EditText name=field("Nombre",false),balance=field("Saldo actual",true),limit=field(kind.equals("Tarjeta")?"Límite de crédito":"Monto original",true),payment=field("Pago mínimo o cuota mensual (opcional)",true);
        add(form,name);add(form,balance);add(form,limit);add(form,payment);
        showDialog(titledDialog("Añadir "+kind.toLowerCase(spanish)).setView(form).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(dialog,which)->{
            if(name.getText().toString().trim().isEmpty()||parseAmount(balance.getText().toString())<0){Toast.makeText(this,"Revisa el nombre y saldo",Toast.LENGTH_SHORT).show();return;}
            Debt d=new Debt();d.kind=kind;d.name=name.getText().toString().trim();d.openingBalanceCents=parseAmount(balance.getText().toString());d.limitOrOriginalCents=parseAmount(limit.getText().toString());d.monthlyPaymentCents=parseAmount(payment.getText().toString());d.updatedAt=System.currentTimeMillis();model.add(d);
        }));
    }
    private void newCard(){cardEditor(null);}
    private EditText cardInput(LinearLayout form,String label,String hint,boolean number,String initial){
        add(form,text(label,12,MUTED,true));gap(form,5);
        EditText input=field(hint,number);if(initial!=null)input.setText(initial);
        add(form,input);gap(form,10);return input;
    }
    private String decimal(long cents){return String.format(Locale.US,"%.2f",cents/100.0);}
    private boolean validMoney(String raw,boolean optional){
        if(raw.trim().isEmpty())return optional;
        try{return new BigDecimal(raw.trim().replace(',','.')).movePointRight(2)
            .setScale(0,RoundingMode.UNNECESSARY).longValueExact()>=0;}
        catch(Exception ignored){return false;}
    }
    private void cardEditor(Debt existing){
        ScrollView scroller=new ScrollView(this);scroller.setVerticalScrollBarEnabled(false);scroller.setHorizontalScrollBarEnabled(false);
        LinearLayout form=column();form.setPadding(dp(18),dp(20),dp(18),dp(18));scroller.addView(form);
        add(form,text(existing==null?"Añadir tarjeta":"Editar tarjeta",21,WHITE,true));gap(form,14);
        EditText alias=cardInput(form,"ALIAS","Ej. Tarjeta diaria",false,existing==null?null:existing.alias);
        EditText name=cardInput(form,"NOMBRE","Nombre de la tarjeta",false,existing==null?null:existing.name);
        EditText bank=cardInput(form,"BANCO","Banco",false,existing==null?null:existing.bank);
        String[] types={"Clásica","Oro","Platino"};
        final int[] selected={0};
        if(existing!=null)for(int i=0;i<types.length;i++)if(types[i].equals(existing.cardType))selected[0]=i;
        TextView type=button("Tipo: "+types[selected[0]]+"  ▾",CARD,WHITE,()->{});
        type.setOnClickListener(v->showDialog(titledDialog("Tipo de tarjeta")
            .setItems(types,(dialog,which)->{selected[0]=which;type.setText("Tipo: "+types[which]+"  ▾");})));
        add(form,type);gap(form,8);
        String[] networks={"Visa","American Express","Mastercard","Diners Club","Otra"};
        final int[] selectedNetwork={0};
        if(existing!=null)for(int i=0;i<networks.length;i++)if(networks[i].equals(existing.cardNetwork))selectedNetwork[0]=i;
        TextView network=button("Red: "+networks[selectedNetwork[0]]+"  ▾",CARD,WHITE,()->{});
        network.setOnClickListener(v->showDialog(titledDialog("Red de la tarjeta")
            .setItems(networks,(dialog,which)->{selectedNetwork[0]=which;network.setText("Red: "+networks[which]+"  ▾");})));
        add(form,network);gap(form,10);
        EditText limit=cardInput(form,"LÍMITE","Límite de crédito (USD)",true,existing==null?null:decimal(existing.limitOrOriginalCents));
        EditText balance=cardInput(form,"SALDO UTILIZADO","Monto del límite ya ocupado (USD)",true,
            existing==null?"0.00":decimal(existing.openingBalanceCents));
        EditText capitalRate=cardInput(form,"FRACCIÓN DE CAPITAL","Porcentaje de capital (%)",true,
            existing==null?"3.00":String.format(Locale.US,"%.2f",existing.capitalRateBps/100.0));
        EditText annualRate=cardInput(form,"INTERÉS ANUAL","Tasa nominal anual (%)",true,
            existing==null?"0.00":String.format(Locale.US,"%.2f",existing.annualInterestRateBps/100.0));
        EditText interest=cardInput(form,"INTERÉS DEL CORTE","Opcional; reemplaza el estimado (USD)",true,
            existing==null||existing.interestAtCutCents<0?null:decimal(existing.interestAtCutCents));
        EditText fees=cardInput(form,"COMISIONES Y SEGUROS","Cargos del mes (USD)",true,
            existing==null?"0.00":decimal(existing.feesCents));
        EditText installments=cardInput(form,"CUOTAS DEL MES","Compras en cuotas (USD)",true,
            existing==null?"0.00":decimal(existing.installmentsCents));
        EditText overdue=cardInput(form,"MORA Y SOBREGIRO","Cargos vencidos (USD)",true,
            existing==null?"0.00":decimal(existing.overdueCents));
        EditText committed=cardInput(form,"DINERO COMPROMETIDO A PAGAR","Abono proyectado (USD)",true,
            existing==null?"0.00":decimal(existing.committedPaymentCents));
        TextView estimate=text("",14,WHITE,true);add(form,estimate);
        add(form,text("Estimado: el banco calcula intereses sobre saldos diarios. El pago real se registra aparte.",12,MUTED,false));gap(form,12);
        Runnable refresh=()->{
            try{
                int capital=CardPayments.parseRateBps(capitalRate.getText().toString());
                int annual=CardPayments.parseRateBps(annualRate.getText().toString());
                CardPayments.Breakdown value=CardPayments.calculate(parseAmount(balance.getText().toString()),capital,annual,
                    interest.getText().toString().trim().isEmpty()?-1:parseAmount(interest.getText().toString()),
                    parseAmount(fees.getText().toString()),parseAmount(installments.getText().toString()),parseAmount(overdue.getText().toString()));
                estimate.setText("Pago mínimo estimado: "+money(value.totalCents));
            }catch(Exception ignored){estimate.setText("Completa los importes para calcular el mínimo.");}
        };
        for(EditText input:new EditText[]{balance,capitalRate,annualRate,interest,fees,installments,overdue})
            input.addTextChangedListener(new TextWatcher(){
                @Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
                @Override public void onTextChanged(CharSequence s,int start,int before,int count){refresh.run();}
                @Override public void afterTextChanged(Editable s){}
            });
        refresh.run();
        String[] artLabels={"Automático","Sin diseño · usar logo del banco","Cuscatlán Cashback Visa","Credisiman Visa Clásica","BAC Economía Oro","BAC Economía Clásica","BAC Amex Blue","Promerica MiTarjeta Oro","Agrícola Oro"};
        String[] artKeys={"auto","generic","cuscatlan_cashback","credisiman_clasica","bac_economia_oro","bac_economia_clasica","bac_amex_blue","promerica_mitarjeta","agricola_oro"};
        final int[] selectedArt={0};
        if(existing!=null)for(int i=1;i<artKeys.length;i++)if(artKeys[i].equals(existing.artworkKey))selectedArt[0]=i;
        TextView artwork=button("Diseño: "+artLabels[selectedArt[0]]+"  ▾",CARD,WHITE,()->{});
        ImageView preview=new ImageView(this);preview.setScaleType(ImageView.ScaleType.FIT_CENTER);preview.setVisibility(View.GONE);
        int initialArtwork=artworkResource(artKeys[selectedArt[0]]);
        if(initialArtwork!=0){preview.setImageResource(initialArtwork);preview.setVisibility(View.VISIBLE);}
        artwork.setOnClickListener(v->showDialog(titledDialog("Diseño de la tarjeta")
            .setItems(artLabels,(dialog,which)->{
                selectedArt[0]=which;artwork.setText("Diseño: "+artLabels[which]+"  ▾");
                int res=artworkResource(artKeys[which]);
                if(res!=0){preview.setImageResource(res);preview.setVisibility(View.VISIBLE);}else preview.setVisibility(View.GONE);
            })));
        add(form,artwork);form.addView(preview,new LinearLayout.LayoutParams(-1,dp(120)));
        gap(form,10);LinearLayout actions=row();
        TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,()->{});
        TextView save=button("Guardar",palette.dark?palette.accent:0xFF087A5A,Color.WHITE,()->{});
        LinearLayout.LayoutParams cancelLp=new LinearLayout.LayoutParams(0,-2,1);cancelLp.rightMargin=dp(8);actions.addView(cancel,cancelLp);
        actions.addView(save,new LinearLayout.LayoutParams(0,-2,1));add(form,actions);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(scroller).create();
        cancel.setOnClickListener(v->dialog.dismiss());
        save.setOnClickListener(v->{
            String a=alias.getText().toString().trim(),n=name.getText().toString().trim(),b=bank.getText().toString().trim();
            if(a.isEmpty()||n.isEmpty()||b.isEmpty()||!validMoney(limit.getText().toString(),false)
                ||!validMoney(balance.getText().toString(),false)||!validMoney(interest.getText().toString(),true)
                ||!validMoney(fees.getText().toString(),false)||!validMoney(installments.getText().toString(),false)
                ||!validMoney(overdue.getText().toString(),false)||!validMoney(committed.getText().toString(),false)){
                Toast.makeText(this,"Completa los datos e importes de la tarjeta",Toast.LENGTH_LONG).show();return;
            }
            long creditLimit=parseAmount(limit.getText().toString()),used=parseAmount(balance.getText().toString());
            if(creditLimit<=0||used>creditLimit){Toast.makeText(this,"El saldo utilizado debe estar dentro del límite",Toast.LENGTH_LONG).show();return;}
            int capital,annual;
            try{capital=CardPayments.parseRateBps(capitalRate.getText().toString());
                annual=CardPayments.parseRateBps(annualRate.getText().toString());}
            catch(Exception error){Toast.makeText(this,"Revisa los porcentajes de capital e interés anual",Toast.LENGTH_LONG).show();return;}
            Debt d=existing==null?new Debt():existing;d.kind="Tarjeta";d.alias=a;d.name=n;d.bank=b;
            d.cardType=types[selected[0]];d.cardNetwork=networks[selectedNetwork[0]];
            d.artworkKey=selectedArt[0]==0?suggestedArtwork(b,n,d.cardType,d.cardNetwork):artKeys[selectedArt[0]];
            d.openingBalanceCents=used;d.limitOrOriginalCents=creditLimit;
            d.capitalRateBps=capital;d.annualInterestRateBps=annual;
            d.interestAtCutCents=interest.getText().toString().trim().isEmpty()?-1:parseAmount(interest.getText().toString());
            d.feesCents=parseAmount(fees.getText().toString());d.installmentsCents=parseAmount(installments.getText().toString());
            d.overdueCents=parseAmount(overdue.getText().toString());d.committedPaymentCents=parseAmount(committed.getText().toString());
            d.updatedAt=System.currentTimeMillis();
            if(existing==null)model.add(d);else model.update(d);
            dialog.dismiss();
        });
        presentDialog(dialog);
    }
    private EditText field(String hint,boolean number){
        EditText e=new EditText(this);e.setSingleLine(true);e.setHint(hint);e.setHintTextColor(MUTED);e.setTextColor(WHITE);e.setTextSize(16);
        e.setPadding(dp(12),dp(13),dp(12),dp(13));e.setBackground(shape(CARD,BORDER,10));
        if(number)e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        e.setTypeface(bodyFont);
        return e;
    }
    private void captureForm(){
        if(amountInput!=null)formAmount=amountInput.getText().toString();
        if(descriptionInput!=null)formDescription=descriptionInput.getText().toString();
        if(noteInput!=null)formNote=noteInput.getText().toString();
    }
    private void salaryDeductionsPreview(){
        LinearLayout panel=card(content,CARD,BORDER);
        add(panel,text("DESCUENTOS DE LEY",12,MUTED,true));gap(panel,10);
        add(panel,button(formApplyLegalDeductions?"✓ Aplicar al salario":"○ No aplicar",formApplyLegalDeductions?palette.selected:palette.surfaceHigh,WHITE,()->{
            captureForm();formApplyLegalDeductions=!formApplyLegalDeductions;render();
        }));
        TextView breakdown=text("",13,MUTED,false);gap(panel,12);add(panel,breakdown);
        Runnable refresh=()->{
            long entered=parseAmount(amountInput.getText().toString());
            if(!formApplyLegalDeductions){breakdown.setText("El salario se sumará completo al ingreso del mes.");return;}
            long existing=salaryGrossForMonth(YearMonth.from(formDate));
            LegalDeductions.Breakdown before=LegalDeductions.calculate(existing);
            LegalDeductions.Breakdown after=LegalDeductions.calculate(existing+entered);
            long deductions=after.totalCents-before.totalCents;
            breakdown.setText("AFP 7.25%: "+money(after.afpCents-before.afpCents)
                +"\nISSS 3% (máx. $30): "+money(after.isssCents-before.isssCents)
                +"\nRenta: "+money(after.rentaCents-before.rentaCents)
                +"\nDescuentos de este ingreso: "+money(deductions)
                +"\nNeto estimado: "+money(entered-deductions));
        };
        amountInput.addTextChangedListener(new TextWatcher(){
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count){refresh.run();}
            @Override public void afterTextChanged(Editable s){}
        });
        refresh.run();
    }
    private void addScreen(){
        if(formType.equals("Transferencia"))formType="Gasto";
        add(content,text("TIPO DE OPERACIÓN",11,MUTED,true));gap(content,12);
        LinearLayout types=row();for(String value:new String[]{"Gasto","Ingreso","Pago de deuda"}){
            TextView tab=button(value,formType.equals(value)?(value.equals("Gasto")?RED:GREEN):CARD,formType.equals(value)?0xFFFFFFFF:MUTED,()->{captureForm();formType=value;formCategory=value.equals("Ingreso")?"Salario":settings.defaultExpenseCategory();formApplyLegalDeductions=value.equals("Ingreso");if(!value.equals("Pago de deuda"))formDebtId=null;render();});
            tab.setTextSize(11);tab.setSingleLine(true);tab.setPadding(dp(5),dp(14),dp(5),dp(14));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(52),1);lp.rightMargin=dp(4);types.addView(tab,lp);
        }add(content,types);gap(content,18);
        LinearLayout amount=card(content,CARD,BORDER);add(amount,text(formType.equals("Pago de deuda")?"PAGO REAL (USD)":"IMPORTE TOTAL",12,MUTED,true));gap(amount,10);
        amountInput=field("0.00",true);amountInput.setTextSize(32);amountInput.setText(formAmount);add(amount,amountInput);gap(amount,5);add(amount,text("USD · Introduce un importe positivo",12,MUTED,false));
        if(formType.equals("Ingreso")&&formCategory.equals("Salario"))salaryDeductionsPreview();
        section("Comercio o concepto",content);descriptionInput=field("Ej. Supermercado, salario...",false);descriptionInput.setText(formDescription);add(content,descriptionInput);gap(content,10);
        if(formType.equals("Gasto")||formType.equals("Ingreso")){
            section("Categoría contable",content);String[] categories=formType.equals("Ingreso")?new String[]{"Salario","Bono","Otro ingreso"}:AppSettings.CATEGORIES;
            LinearLayout choice=row();TextView selected=button(formCategory+"  ▾",CARD,WHITE,()->showDialog(titledDialog("Categoría").setItems(categories,(d,w)->{captureForm();formCategory=categories[w];formApplyLegalDeductions=formCategory.equals("Salario");render();})));add(choice,selected);add(content,choice);gap(content,10);
        }
        if(formType.equals("Pago de deuda")){
            section("Deuda",content);String[] labels=new String[debts.size()];for(int i=0;i<debts.size();i++)labels[i]=debtLabel(debts.get(i));
            Debt chosen=null;for(Debt d:debts)if(formDebtId!=null&&d.id==formDebtId)chosen=d;
            String name=chosen==null?"Seleccionar deuda  ▾":debtLabel(chosen)+"  ▾";
            add(content,button(name,CARD,WHITE,()->showDialog(titledDialog("Seleccionar deuda").setItems(labels,(dialog,which)->{captureForm();formDebtId=debts.get(which).id;render();}))));gap(content,10);
        }
        section("Cuenta de origen / pago",content);
        add(content,button(formAccount+"  ▾",CARD,WHITE,()->{
            ArrayList<String> accounts=new ArrayList<>();accounts.add("Efectivo");
            ArrayList<Long> accountDebtIds=new ArrayList<>();accountDebtIds.add(null);
            for(Account account:this.accounts){accounts.add(account.name);accountDebtIds.add(null);}
            if(formType.equals("Gasto"))for(Debt debt:debts)if(debt.kind.equals("Tarjeta")){accounts.add(debtLabel(debt));accountDebtIds.add(debt.id);}
            showDialog(titledDialog("Cuenta o medio de pago").setItems(accounts.toArray(new String[0]),(d,w)->{
                captureForm();formAccount=accounts.get(w);formAccountDebtId=accountDebtIds.get(w);
                render();
            }));
        }));gap(content,10);
        section("Fecha de transacción",content);add(content,button(formDate.format(DateTimeFormatter.ofPattern("dd MMMM yyyy",spanish))+"  ▾",CARD,WHITE,this::chooseDate));gap(content,10);
        section("Nota adicional",content);noteInput=field("Añade un detalle opcional",false);noteInput.setText(formNote);add(content,noteInput);gap(content,26);
        add(content,button("Guardar transacción",WHITE,BG,()->saveTransaction()));gap(content,12);
        add(content,button("Cancelar",BG,MUTED,this::goBack));
    }
    private void saveTransaction(){
        long cents=parseAmount(amountInput.getText().toString());String description=descriptionInput.getText().toString().trim();
        if(cents<=0||description.isEmpty()){Toast.makeText(this,"Introduce un importe y un concepto",Toast.LENGTH_SHORT).show();return;}
        if(formType.equals("Transferencia")){Toast.makeText(this,"Configura cuentas para registrar transferencias",Toast.LENGTH_LONG).show();return;}
        if(formType.equals("Pago de deuda")&&formDebtId==null){Toast.makeText(this,"Selecciona la deuda",Toast.LENGTH_SHORT).show();return;}
        if(formType.equals("Pago de deuda"))for(Debt debt:debts)if(debt.id==formDebtId&&cents>debt.openingBalanceCents){Toast.makeText(this,"El pago supera el saldo de la deuda",Toast.LENGTH_SHORT).show();return;}
        Transaction t=new Transaction();t.amountCents=cents;t.description=description;t.type=formType;t.category=formType.equals("Pago de deuda")?"Pago de deudas":formType.equals("Transferencia")?"Transferencia":formCategory;
        t.account=formAccount;t.source="manual";t.status="confirmed";t.debtId=formType.equals("Pago de deuda")?formDebtId:formType.equals("Gasto")?formAccountDebtId:null;t.occurredAt=formDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        t.applyLegalDeductions=formType.equals("Ingreso")&&formCategory.equals("Salario")&&formApplyLegalDeductions;
        if(formType.equals("Pago de deuda"))model.payDebt(t);else if(formType.equals("Gasto")&&formAccountDebtId!=null)model.addCardPurchase(t);else model.add(t);
        formDebtId=null;formAccountDebtId=null;formDate=LocalDate.now();formCategory=settings.defaultExpenseCategory();formApplyLegalDeductions=true;formAccount=settings.defaultAccount();formAmount="";formDescription="";formNote="";
        transitionTo(backStack.isEmpty()?"accounts":backStack.pop());
    }
    private void settings(){
        section("Apariencia",content);
        LinearLayout appearanceCard=card(content,palette.dark?0xFF18181B:0xFFFFFFFF,palette.dark?0xFF27272A:0xFFE4E4E7);
        add(appearanceCard,text("Tema",17,WHITE,true));gap(appearanceCard,12);
        appearanceSelector(appearanceCard);
        section("Respaldo y restauración",content);
        LinearLayout backup=card(content,CARD,BORDER);
        add(backup,text("Copia cifrada con contraseña de movimientos, deudas y ajustes.",14,MUTED,false));gap(backup,14);
        add(backup,button("Crear respaldo",palette.surfaceHigh,WHITE,()->backupPicker.launch("kromer-"+LocalDate.now()+".kromer")));gap(backup,8);
        add(backup,button("Restaurar respaldo",palette.surfaceHigh,WHITE,()->restorePicker.launch(new String[]{"*/*"})));
        section("Valores predeterminados",content);
        LinearLayout defaults=card(content,CARD,BORDER);
        add(defaults,button("Cuenta habitual: "+settings.defaultAccount()+"  ▾",palette.surfaceHigh,WHITE,()->{
            ArrayList<String> choices=new ArrayList<>();choices.add("Efectivo");for(Account a:accounts)choices.add(a.name);
            showDialog(titledDialog("Cuenta habitual").setItems(choices.toArray(new String[0]),(d,w)->{
                settings.setDefaultAccount(choices.get(w));render();
            }));
        }));gap(defaults,8);
        add(defaults,button("Categoría de gastos: "+settings.defaultExpenseCategory()+"  ▾",palette.surfaceHigh,WHITE,()->showDialog(titledDialog("Categoría de gastos")
            .setItems(AppSettings.CATEGORIES,(d,w)->{settings.setDefaultExpenseCategory(AppSettings.CATEGORIES[w]);render();}))));gap(defaults,8);
        add(defaults,button("Vista inicial: "+(settings.defaultYearly()?"Año":"Mes")+"  ▾",palette.surfaceHigh,WHITE,()->showDialog(titledDialog("Vista inicial")
            .setItems(new String[]{"Mes","Año"},(d,w)->{settings.setDefaultYearly(w==1);render();}))));
        section("Alertas de presupuesto",content);
        LinearLayout budgets=card(content,CARD,BORDER);
        add(budgets,button("Mostrar alertas: "+(settings.budgetEnabled()?"Sí":"No"),palette.surfaceHigh,WHITE,()->{settings.setBudgetEnabled(!settings.budgetEnabled());render();}));gap(budgets,8);
        add(budgets,button("Avisar al: "+settings.budgetThreshold()+"%  ▾",palette.surfaceHigh,WHITE,()->showDialog(titledDialog("Umbral de alerta")
            .setItems(new String[]{"80% del límite","100% del límite"},(d,w)->{settings.setBudgetThreshold(w==0?80:100);render();}))));gap(budgets,12);
        for(String category:AppSettings.CATEGORIES){
            long limit=settings.budget(category);
            add(budgets,button(category+"  ·  "+(limit>0?money(limit):"Sin límite")+"  ›",palette.surfaceLow,WHITE,()->editBudget(category)));gap(budgets,6);
        }
        section("Mensajes bancarios",content);
        LinearLayout banking=card(content,CARD,BORDER);
        add(banking,text("Comparte o pega un aviso de compra. Solo los remitentes permitidos crean borradores para revisar.",14,MUTED,false));gap(banking,12);
        add(banking,button("Aceptar mensajes: "+(settings.bankEnabled()?"Sí":"No"),palette.surfaceHigh,WHITE,()->{settings.setBankEnabled(!settings.bankEnabled());render();}));gap(banking,8);
        add(banking,button("Remitentes permitidos  ›",palette.surfaceHigh,WHITE,this::editBankSenders));gap(banking,8);
        add(banking,text(settings.bankSenders().isEmpty()?"Aún no hay remitentes configurados.":settings.bankSenders(),12,MUTED,false));gap(banking,12);
        add(banking,button("Importar mensaje",palette.accent,palette.accentText,()->importBankMessage("")));
        section("Acerca de Kromer",content);LinearLayout about=card(content,CARD,BORDER);
        add(about,text("Versión inicial · Java + Room",14,MUTED,false));
    }
    private void editBudget(String category){
        EditText amount=field("Límite mensual (USD); 0 para quitar",true);
        long current=settings.budget(category);if(current>0)amount.setText(String.format(Locale.US,"%.2f",current/100.0));
        LinearLayout form=column();form.setPadding(dp(24),0,dp(24),dp(8));add(form,amount);
        showDialog(titledDialog(category).setView(form).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",(d,w)->{
            String raw=amount.getText().toString().trim();long cents=raw.isEmpty()?0:parseAmount(raw);
            if(!raw.isEmpty()&&cents==0&&!raw.equals("0")&&!raw.equals("0.00")){
                Toast.makeText(this,"Introduce un importe válido",Toast.LENGTH_SHORT).show();return;
            }
            settings.setBudget(category,cents);render();
        }));
    }
    private void editBankSenders(){
        EditText input=field("Ej. BAC, CUSCATLAN",false);
        input.setSingleLine(false);input.setMinLines(3);input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setTypeface(bodyFont);input.setText(settings.bankSenders());
        LinearLayout form=column();form.setPadding(dp(24),0,dp(24),dp(8));
        add(form,text("Separa los nombres de remitente con comas.",13,MUTED,false));gap(form,10);add(form,input);
        showDialog(titledDialog("Remitentes permitidos").setView(form).setNegativeButton("Cancelar",null)
            .setPositiveButton("Guardar",(d,w)->{settings.setBankSenders(input.getText().toString());render();}));
    }
    private EditText passwordField(String hint){
        EditText input=field(hint,false);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setTypeface(bodyFont);return input;
    }
    private void backupPassword(Uri uri){
        LinearLayout form=column();form.setPadding(dp(24),0,dp(24),dp(8));
        add(form,text("Guarda esta contraseña: será necesaria para restaurar el archivo.",13,MUTED,false));gap(form,12);
        EditText first=passwordField("Contraseña (mínimo 8 caracteres)"),second=passwordField("Repetir contraseña");
        add(form,first);gap(form,8);add(form,second);
        AlertDialog dialog=titledDialog("Crear respaldo").setView(form).setNegativeButton("Cancelar",null).setPositiveButton("Guardar",null).create();
        dialog.setOnShowListener(ignored->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String password=first.getText().toString();
            if(password.length()<8||!password.equals(second.getText().toString())){
                Toast.makeText(this,"Las contraseñas deben coincidir y tener al menos 8 caracteres",Toast.LENGTH_LONG).show();return;
            }
            dialog.dismiss();model.exportBackup(uri,password.toCharArray(),(value,error)->Toast.makeText(this,
                error==null?"Respaldo guardado":"No se pudo crear el respaldo: "+error.getMessage(),Toast.LENGTH_LONG).show());
        }));
        presentDialog(dialog);
    }
    private void restorePassword(Uri uri){
        EditText password=passwordField("Contraseña del respaldo");
        LinearLayout form=column();form.setPadding(dp(24),0,dp(24),dp(8));add(form,password);
        AlertDialog dialog=titledDialog("Abrir respaldo").setView(form).setNegativeButton("Cancelar",null).setPositiveButton("Continuar",null).create();
        dialog.setOnShowListener(ignored->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            char[] secret=password.getText().toString().toCharArray();dialog.dismiss();
            model.previewRestore(uri,secret,(snapshot,error)->{
                if(error!=null){Toast.makeText(this,"No se pudo abrir el respaldo. Revisa la contraseña y el archivo.",Toast.LENGTH_LONG).show();return;}
                String message="El archivo contiene "+snapshot.transactions.size()+" movimientos, "+snapshot.accounts.size()+" cuentas y "+snapshot.debts.size()+" deudas. "
                    +"Reemplazará los datos actuales de este dispositivo. Crea un respaldo antes de continuar.";
                showDialog(titledDialog("Restaurar respaldo").setMessage(message).setNegativeButton("Cancelar",null)
                    .setPositiveButton("Reemplazar",(d,w)->model.restore(snapshot,(done,restoreError)->{
                        if(restoreError!=null){Toast.makeText(this,"No se pudo restaurar: "+restoreError.getMessage(),Toast.LENGTH_LONG).show();return;}
                        appearance=getSharedPreferences("kromer_settings",MODE_PRIVATE).getString("appearance","dark");
                        yearly=settings.defaultYearly();formAccount=settings.defaultAccount();formCategory=settings.defaultExpenseCategory();
                        AppCompatDelegate.setDefaultNightMode(appearanceMode(appearance));render();
                        Toast.makeText(this,"Respaldo restaurado",Toast.LENGTH_LONG).show();
                    })));
            });
        }));
        presentDialog(dialog);
    }
    private void handleSharedText(Intent intent){
        if(intent==null||!Intent.ACTION_SEND.equals(intent.getAction())||!"text/plain".equals(intent.getType()))return;
        String message=intent.getStringExtra(Intent.EXTRA_TEXT);
        if(message==null||message.trim().isEmpty())return;
        intent.removeExtra(Intent.EXTRA_TEXT);
        if(!settings.bankEnabled()){
            navigate("settings");Toast.makeText(this,"Activa los mensajes bancarios para importar el aviso",Toast.LENGTH_LONG).show();return;
        }
        importBankMessage(message);
    }
    private void importBankMessage(String sharedText){
        if(!settings.bankEnabled()){
            Toast.makeText(this,"Activa 'Aceptar mensajes' primero",Toast.LENGTH_SHORT).show();return;
        }
        LinearLayout form=column();form.setPadding(dp(24),0,dp(24),dp(8));
        add(form,text("El remitente debe estar en la lista permitida. Solo se guardará un borrador, no el texto completo.",13,MUTED,false));gap(form,12);
        EditText sender=field("Remitente del banco",false),message=field("Texto del aviso de compra",false);
        message.setSingleLine(false);message.setMinLines(4);message.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        message.setTypeface(bodyFont);message.setText(sharedText);
        add(form,sender);gap(form,8);add(form,message);
        AlertDialog dialog=titledDialog("Importar mensaje").setView(form).setNegativeButton("Cancelar",null).setPositiveButton("Crear borrador",null).create();
        dialog.setOnShowListener(ignored->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String name=sender.getText().toString().trim(),body=message.getText().toString();
            if(!settings.senderAllowed(name)){
                Toast.makeText(this,"Añade primero el remitente exacto en Ajustes",Toast.LENGTH_LONG).show();return;
            }
            BankMessageParser.Parsed parsed=BankMessageParser.parse(name,body);
            if(parsed==null){Toast.makeText(this,"No se encontró una compra y un importe USD válidos",Toast.LENGTH_LONG).show();return;}
            Transaction draft=new Transaction();draft.occurredAt=System.currentTimeMillis();draft.amountCents=parsed.amountCents;
            draft.type="Gasto";draft.category="Otro";draft.description="Compra bancaria · "+name;
            draft.account=settings.defaultAccount();draft.source="bank_message";draft.sourceKey=parsed.sourceKey;draft.status="draft";
            dialog.dismiss();model.addBankDraft(draft,(added,error)->{
                if(error!=null){Toast.makeText(this,"No se pudo importar el mensaje",Toast.LENGTH_LONG).show();return;}
                Toast.makeText(this,added?"Compra enviada a revisión":"Este mensaje ya fue importado",Toast.LENGTH_LONG).show();
                if(added)navigate("transactions");
            });
        }));
        presentDialog(dialog);
    }
    private void appearanceSelector(LinearLayout parent){
        String[] values={"dark","light","system"},labels={"Oscuro","Claro","Sistema"};
        int selected="light".equals(appearance)?1:"system".equals(appearance)?2:0;
        int activeText=palette.dark?0xFFFAFAFA:0xFF18181B;
        int inactiveText=palette.dark?0xFFA1A1AA:0xFF71717A;
        FrameLayout track=new FrameLayout(this);track.setPadding(dp(5),dp(5),dp(5),dp(5));
        track.setBackground(shape(palette.dark?0xFF09090B:0xFFF4F4F5,palette.dark?0xCC27272A:0,14));
        View thumb=new View(this);thumb.setBackground(shape(palette.dark?0xFF27272A:0xFFFFFFFF,
            palette.dark?0x993F3F46:0x99E4E4E7,11));
        thumb.setElevation(dp(2));
        track.addView(thumb,new FrameLayout.LayoutParams(1,-1));
        LinearLayout options=row();TextView[] items=new TextView[3];Runnable[] pending={null};String[] intended={appearance};
        for(int i=0;i<3;i++){
            final int target=i;
            TextView option=text(labels[i],14,i==selected?activeText:inactiveText,true);
            option.setGravity(Gravity.CENTER);option.setContentDescription("Tema "+labels[i]);
            options.addView(option,new LinearLayout.LayoutParams(0,-1,1));items[i]=option;
            option.setOnClickListener(v->{
                if(values[target].equals(intended[0]))return;
                intended[0]=values[target];
                if(pending[0]!=null)track.removeCallbacks(pending[0]);
                for(int j=0;j<items.length;j++)items[j].setTextColor(j==target?activeText:inactiveText);
                int slot=(track.getWidth()-dp(10))/3;
                thumb.animate().translationX(target*slot).setDuration(240).setInterpolator(new DecelerateInterpolator()).start();
                pending[0]=()->{
                    pending[0]=null;
                    appearance=values[target];
                    getSharedPreferences("kromer_settings",MODE_PRIVATE).edit().putString("appearance",appearance).apply();
                    AppCompatDelegate.setDefaultNightMode(appearanceMode(appearance));
                };
                track.postDelayed(pending[0],240);
            });
        }
        options.setElevation(dp(3));track.addView(options,new FrameLayout.LayoutParams(-1,-1));
        track.post(()->{
            int slot=(track.getWidth()-dp(10))/3;
            FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)thumb.getLayoutParams();lp.width=slot;
            thumb.setLayoutParams(lp);thumb.setTranslationX(selected*slot);
        });
        parent.addView(track,new LinearLayout.LayoutParams(-1,dp(56)));
    }
    private String debtLabel(Debt d){return d.kind.equals("Tarjeta")&&d.alias!=null&&!d.alias.isEmpty()?d.alias:d.name;}
}
