package com.kromer.app;

import android.os.Bundle;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.provider.Telephony;
import android.text.Editable;
import android.text.TextWatcher;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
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
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.kromer.app.data.Debt;
import com.kromer.app.data.Account;
import com.kromer.app.data.BackupJson;
import com.kromer.app.data.BackupDateFormatter;
import com.kromer.app.data.BankSmsImporter;
import com.kromer.app.data.Transaction;
import com.kromer.app.finance.BankMessageParser;
import com.kromer.app.finance.AccountBalances;
import com.kromer.app.finance.BalanceTotals;
import com.kromer.app.finance.CardBilling;
import com.kromer.app.finance.CardInstallments;
import com.kromer.app.finance.BudgetAlerts;
import com.kromer.app.finance.DebtPlanning;
import com.kromer.app.finance.LegalDeductions;
import com.kromer.app.finance.PeriodTotals;
import com.kromer.app.finance.TransactionTypes;
import com.kromer.app.ui.SpendingPieView;
import com.kromer.app.ui.SpendingTrendView;
import com.kromer.app.ui.CardNetworkLogoView;
import com.kromer.app.ui.CategoryIconView;
import com.kromer.app.ui.UiPalette;
import com.kromer.app.ui.NavIconView;
import com.kromer.app.ui.TrendIconView;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import com.kromer.app.finance.CardPrograms;
import org.json.JSONArray;
import org.json.JSONObject;

public class MainActivity extends AppCompatActivity {
    private static final String[] BANK_CHOICES={"Cuscatlán","BAC","Agrícola","Promerica","Davivienda",
        "Credisiman","Atlántida","Banco Azul","Hipotecario","Abank","Citibank"};
    private int BG,CARD,BORDER,WHITE,MUTED,GREEN,RED,YELLOW;
    private UiPalette palette;
    private String appearance;
    private final Locale spanish = new Locale("es", "GT");
    private Typeface titleFont, bodyFont;
    private FinanceViewModel model;
    private AppSettings settings;
    private CloudBackupClient cloud;
    private ActivityResultLauncher<String> backupPicker;
    private ActivityResultLauncher<String[]> restorePicker;
    private ActivityResultLauncher<String[]> smsPermissionPicker;
    private ActivityResultLauncher<String> notificationPermissionPicker;
    private LinearLayout header, content, nav;
    private FrameLayout headerHost, navHost;
    private ImageView headerBlur, navBlur;
    private Bitmap headerBitmap, navBitmap;
    private Bitmap agricolaCardLogo;
    private long lastHeaderCapture, lastNavCapture;
    private boolean glassRefreshPending;
    private ScrollView scroll;
    private List<Transaction> transactions = new ArrayList<>();
    private List<Debt> debts = new ArrayList<>();
    private List<Account> accounts = new ArrayList<>();
    private final ArrayDeque<String> backStack = new ArrayDeque<>();
    private boolean navigationAnimating;
    private boolean imeVisible;
    private String screen = "home";
    private YearMonth month = YearMonth.now();
    private String homePeriod="current";
    private LocalDate homeRangeFrom=YearMonth.now().atDay(1);
    private LocalDate homeRangeTo=LocalDate.now();
    private boolean yearly = false;
    private String filter = "Todos", movementSearch="", selectedExpenseCategory;
    private enum MovementOrder { RECENT, AMOUNT_DESC, AMOUNT_ASC }
    private MovementOrder movementOrder=MovementOrder.RECENT;
    private String accountSearch="", accountMovementFilter="Todos";
    private boolean draftsExpanded = false;
    private boolean draftSelectionMode = false;
    private final HashSet<Long> selectedDraftIds=new HashSet<>();
    private String formType = "Gasto";
    private String formCategory = "Supermercado";
    private boolean formApplyLegalDeductions = true;
    private String formAccount = "Efectivo";
    private String formTransferDestination;
    private Long formDebtId = null;
    private Long formAccountDebtId = null;
    private LocalDate formDate = LocalDate.now();
    private EditText amountInput, descriptionInput, noteInput;
    private String formAmount="",formDescription="",formNote="";
    private int formInstallmentMonths=6;
    private int debtStrategy=DebtPlanning.AVALANCHE;
    private final HashSet<String> expandedSettings=new HashSet<>();

    @Override public void onCreate(Bundle state) {
        appearance=getSharedPreferences("kromer_settings",MODE_PRIVATE).getString("appearance","dark");
        if("material_you".equals(appearance)){
            getSharedPreferences("kromer_settings",MODE_PRIVATE).edit()
                .putString("appearance","system").putString("theme_palette","pixies").apply();
            appearance="system";
        }
        String savedPalette=getSharedPreferences("kromer_settings",MODE_PRIVATE).getString("theme_palette","default");
        if("material".equals(savedPalette)||"material_you".equals(savedPalette)||"sage".equals(savedPalette))
            getSharedPreferences("kromer_settings",MODE_PRIVATE).edit()
                .putString("theme_palette","sage".equals(savedPalette)?"default":"pixies").apply();
        AppCompatDelegate.setDefaultNightMode(appearanceMode(appearance));
        super.onCreate(state);
        palette=new UiPalette(this);
        BG=palette.background;CARD=palette.card;BORDER=palette.border;WHITE=palette.text;MUTED=palette.muted;
        GREEN=palette.green;RED=palette.red;YELLOW=palette.yellow;
        setContentView(R.layout.activity_main);
        View root=findViewById(R.id.root);root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((view,insets)->{
            int top,bottom;boolean keyboardVisible=false;
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.statusBars()|android.view.WindowInsets.Type.navigationBars());
                int ime=insets.getInsets(android.view.WindowInsets.Type.ime()).bottom;
                top=bars.top;bottom=Math.max(bars.bottom,ime);keyboardVisible=ime>bars.bottom;
            }
            else{top=insets.getSystemWindowInsetTop();bottom=insets.getSystemWindowInsetBottom();keyboardVisible=bottom>dp(100);}
            imeVisible=keyboardVisible;
            view.setPadding(0,top,0,bottom);
            if(navHost!=null){
                int visibility=keyboardVisible||"add".equals(screen)?View.GONE:View.VISIBLE;
                if(navHost.getVisibility()!=visibility){
                    navHost.setVisibility(visibility);
                    if(visibility==View.VISIBLE)navHost.post(this::scheduleGlassBackdropRefresh);
                }
            }
            if(keyboardVisible&&scroll!=null)scroll.post(()->keepFocusedFieldVisible(root));
            return insets;
        });root.requestApplyInsets();
        titleFont=getResources().getFont(R.font.hind_bold);
        bodyFont=getResources().getFont(R.font.amulya_regular);
        settings=new AppSettings(this);
        cloud=new CloudBackupClient(this);
        CardReminderScheduler.schedule(this);
        yearly=settings.defaultYearly();formAccount=settings.defaultAccount();formCategory=settings.defaultExpenseCategory();
        backupPicker=registerForActivityResult(new ActivityResultContracts.CreateDocument("application/octet-stream"),uri->{if(uri!=null)backupPassword(uri);});
        restorePicker=registerForActivityResult(new ActivityResultContracts.OpenDocument(),uri->{if(uri!=null)restorePassword(uri);});
        smsPermissionPicker=registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(),grants->{
            if(smsPermissionsGranted()){
                settings.setBankEnabled(true);render();
            }else{settings.setBankEnabled(false);render();
                Toast.makeText(this,"Sin permiso de SMS; la detección automática sigue desactivada",Toast.LENGTH_LONG).show();}
        });
        notificationPermissionPicker=registerForActivityResult(new ActivityResultContracts.RequestPermission(),granted->{
            if(!granted)Toast.makeText(this,"Activa las notificaciones de Kromer en Android para recibir recordatorios",Toast.LENGTH_LONG).show();
            if("settings".equals(screen))render();
        });
        if(state!=null){
            ArrayList<String> sections=state.getStringArrayList("expandedSettings");
            if(sections!=null)expandedSettings.addAll(sections);
            screen=state.getString("screen","home");month=YearMonth.parse(state.getString("month",YearMonth.now().toString()));
            yearly=state.getBoolean("yearly");filter=state.getString("filter","Todos");
            if("Gasto".equals(filter))filter="Gastos";
            if("Ingreso".equals(filter))filter="Ingresos";
            movementSearch=state.getString("movementSearch","");
            movementOrder=MovementOrder.valueOf(state.getString("movementOrder",MovementOrder.RECENT.name()));
            selectedExpenseCategory=state.getString("selectedExpenseCategory");
            accountSearch=state.getString("accountSearch","");accountMovementFilter=state.getString("accountMovementFilter","Todos");
            homePeriod=state.getString("homePeriod","current");
            homeRangeFrom=LocalDate.parse(state.getString("homeRangeFrom",YearMonth.now().atDay(1).toString()));
            homeRangeTo=LocalDate.parse(state.getString("homeRangeTo",LocalDate.now().toString()));
            draftsExpanded=state.getBoolean("draftsExpanded",false);
            draftSelectionMode=state.getBoolean("draftSelectionMode",false);
            long[] savedDraftIds=state.getLongArray("selectedDraftIds");
            if(savedDraftIds!=null)for(long id:savedDraftIds)selectedDraftIds.add(id);
            debtStrategy=state.getInt("debtStrategy",DebtPlanning.AVALANCHE);
            formType=state.getString("formType","Gasto");formCategory=state.getString("formCategory","Supermercado");
            formInstallmentMonths=state.getInt("formInstallmentMonths",6);
            formApplyLegalDeductions=state.getBoolean("formDeductions",true);formAccount=state.getString("formAccount","Efectivo");
            formTransferDestination=state.getString("formTransferDestination");
            formDebtId=state.containsKey("formDebtId")?state.getLong("formDebtId"):null;
            formAccountDebtId=state.containsKey("formAccountDebtId")?state.getLong("formAccountDebtId"):null;
            formDate=LocalDate.parse(state.getString("formDate",LocalDate.now().toString()));
            formAmount=state.getString("formAmount","");formDescription=state.getString("formDescription","");formNote=state.getString("formNote","");
            ArrayList<String> savedHistory=state.getStringArrayList("backStack");
            if(savedHistory!=null)for(int i=savedHistory.size()-1;i>=0;i--)backStack.push(savedHistory.get(i));
        }
        header=findViewById(R.id.header);headerHost=findViewById(R.id.header_host);
        headerBlur=findViewById(R.id.header_blur);content=findViewById(R.id.content);
        navHost=findViewById(R.id.bottom_nav);nav=findViewById(R.id.nav_items);
        navBlur=findViewById(R.id.nav_blur);scroll=findViewById(R.id.scroll);
        root.getViewTreeObserver().addOnGlobalFocusChangeListener((previous,focused)->{
            if(focused instanceof EditText)focused.postDelayed(()->keepFocusedFieldVisible(root),180);
        });
        navHost.setElevation(dp(14));
        headerBlur.setScaleType(ImageView.ScaleType.FIT_XY);
        int headerTint=BG&0x00FFFFFF;
        findViewById(R.id.header_tint).setBackground(new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
            new int[]{BG,BG,BG,headerTint|0xAA000000,Color.TRANSPARENT}));
        navBlur.setBackground(shape(Color.TRANSPARENT,0,30));navBlur.setClipToOutline(true);
        navBlur.setScaleType(ImageView.ScaleType.FIT_XY);
        findViewById(R.id.nav_tint).setBackground(shape(palette.navTint,palette.navBorder,30));
        if(Build.VERSION.SDK_INT>=31){
            headerBlur.setRenderEffect(RenderEffect.createBlurEffect(dp(6),dp(6),Shader.TileMode.CLAMP));
            navBlur.setRenderEffect(RenderEffect.createBlurEffect(dp(6),dp(6),Shader.TileMode.CLAMP));
        }
        scroll.setOnScrollChangeListener((View.OnScrollChangeListener)(view,x,y,oldX,oldY)->updateGlassBackdrops());
        model=new ViewModelProvider(this).get(FinanceViewModel.class);
        model.transactions.observe(this, values -> { transactions=values; if (!screen.equals("add")) render(); });
        model.debts.observe(this, values -> { debts=values; if (!screen.equals("add")) render();maybeRequestCardNotifications(); });
        model.accounts.observe(this, values -> { accounts=values; if (!screen.equals("add")) render(); });
        getOnBackPressedDispatcher().addCallback(this,new androidx.activity.OnBackPressedCallback(true){
            @Override public void handleOnBackPressed(){goBack();}
        });
        render();
        if(state==null)content.post(()->handleSharedText(getIntent()));
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);handleSharedText(intent);}
    @Override protected void onResume(){super.onResume();
        if(settings!=null&&settings.bankEnabled()&&!smsPermissionsGranted()){
            settings.setBankEnabled(false);if(content!=null)render();
        }
    }
    @Override protected void onSaveInstanceState(Bundle state){
        if(screen.equals("add"))captureForm();
        state.putString("screen",screen);state.putString("month",month.toString());state.putBoolean("yearly",yearly);state.putString("filter",filter);
        state.putString("movementSearch",movementSearch);
        state.putString("movementOrder",movementOrder.name());
        state.putString("accountSearch",accountSearch);state.putString("accountMovementFilter",accountMovementFilter);
        state.putString("homePeriod",homePeriod);state.putString("homeRangeFrom",homeRangeFrom.toString());
        state.putString("homeRangeTo",homeRangeTo.toString());
        state.putBoolean("draftsExpanded",draftsExpanded);
        state.putStringArrayList("expandedSettings",new ArrayList<>(expandedSettings));
        state.putBoolean("draftSelectionMode",draftSelectionMode);
        long[] savedDraftIds=new long[selectedDraftIds.size()];int draftIndex=0;
        for(long id:selectedDraftIds)savedDraftIds[draftIndex++]=id;
        state.putLongArray("selectedDraftIds",savedDraftIds);
        state.putInt("debtStrategy",debtStrategy);
        state.putString("formType",formType);state.putString("formCategory",formCategory);state.putBoolean("formDeductions",formApplyLegalDeductions);
        state.putInt("formInstallmentMonths",formInstallmentMonths);
        state.putString("selectedExpenseCategory",selectedExpenseCategory);
        state.putString("formAccount",formAccount);if(formDebtId!=null)state.putLong("formDebtId",formDebtId);
        state.putString("formTransferDestination",formTransferDestination);
        if(formAccountDebtId!=null)state.putLong("formAccountDebtId",formAccountDebtId);
        state.putString("formDate",formDate.toString());state.putString("formAmount",formAmount);
        state.putString("formDescription",formDescription);state.putString("formNote",formNote);
        state.putStringArrayList("backStack",new ArrayList<>(backStack));
        super.onSaveInstanceState(state);
    }
    private int appearanceMode(String value){
        if("light".equals(value))return AppCompatDelegate.MODE_NIGHT_NO;
        if("system".equals(value)||"material_you".equals(value))return AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
        return AppCompatDelegate.MODE_NIGHT_YES;
    }

    private int dp(float n) { return Math.round(n*getResources().getDisplayMetrics().density); }
    private GradientDrawable shape(int fill, int border, int radius) {
        GradientDrawable d=new GradientDrawable(); d.setColor(fill); d.setCornerRadius(dp(radius));
        if(border!=0)d.setStroke(dp(1),border); return d;
    }
    private GradientDrawable heroBackground(){
        GradientDrawable background=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
            new int[]{palette.heroStart,palette.heroEnd});
        background.setCornerRadius(dp(22));background.setStroke(dp(1),palette.heroBorder);
        return background;
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView v=new TextView(this); v.setText(value); v.setTextSize(size); v.setTextColor(color);
        v.setTypeface(bold?titleFont:bodyFont); return v;
    }
    private final class ChevronView extends View {
        private boolean expanded;
        ChevronView(boolean expanded){super(MainActivity.this);this.expanded=expanded;
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
        void setExpanded(boolean value){expanded=value;invalidate();}
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            drawChevron(canvas,getWidth()/2f,getHeight()/2f,expanded);
        }
    }
    private final class DropdownButtonView extends TextView {
        private boolean hasChevron,expanded;
        DropdownButtonView(){super(MainActivity.this);}
        @Override public void setText(CharSequence value,BufferType type){
            String label=value==null?"":value.toString();
            hasChevron=label.endsWith("⌄")||label.endsWith("⌃");
            expanded=label.endsWith("⌃");
            super.setText(hasChevron?label.substring(0,label.length()-1).trim():value,type);
            invalidate();
        }
        @Override protected void onDraw(Canvas canvas){
            super.onDraw(canvas);
            if(!hasChevron)return;
            drawChevron(canvas,getWidth()-dp(20),getHeight()/2f,expanded);
        }
    }
    private void drawChevron(Canvas canvas,float x,float y,boolean expanded){
        android.graphics.Paint stroke=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        stroke.setColor(MUTED);
        stroke.setStyle(android.graphics.Paint.Style.STROKE);
        stroke.setStrokeWidth(dp(2.2f));
        stroke.setStrokeCap(android.graphics.Paint.Cap.ROUND);
        stroke.setStrokeJoin(android.graphics.Paint.Join.ROUND);
        float span=dp(5),rise=expanded?-span/2:span/2;
        android.graphics.Path path=new android.graphics.Path();
        path.moveTo(x-span,y-rise);
        path.lineTo(x,y+rise);
        path.lineTo(x+span,y-rise);
        canvas.drawPath(path,stroke);
    }
    private LinearLayout column() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); return l; }
    private LinearLayout row() { LinearLayout l=new LinearLayout(this); l.setOrientation(LinearLayout.HORIZONTAL); l.setGravity(Gravity.CENTER_VERTICAL); return l; }
    private void gap(LinearLayout p,int h){View v=new View(this);p.addView(v,new LinearLayout.LayoutParams(1,dp(h)));}
    private void add(LinearLayout p,View v){p.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    private LinearLayout card(LinearLayout parent,int fill,int border){
        LinearLayout c=column();c.setPadding(dp(18),dp(18),dp(18),dp(18));c.setBackground(shape(fill,border,20));
        if(!palette.dark)c.setElevation(dp(1));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.bottomMargin=dp(16);parent.addView(c,lp);return c;
    }
    private void sectionHeading(String title,String detail,LinearLayout parent){
        LinearLayout heading=row();heading.setPadding(dp(2),dp(8),dp(2),dp(8));
        heading.addView(text(title,19,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        if(detail!=null)heading.addView(text(detail,12,MUTED,true));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);
        lp.topMargin=dp(8);lp.bottomMargin=dp(10);parent.addView(heading,lp);
    }
    private void line(LinearLayout p){View v=new View(this);v.setBackgroundColor(BORDER);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(1));lp.topMargin=dp(12);lp.bottomMargin=dp(12);p.addView(v,lp);}
    private TextView button(String label,int fill,int color,Runnable action){
        boolean dropdown=label.endsWith("⌄")||label.endsWith("⌃");
        TextView b=dropdown?new DropdownButtonView():text(label,14,color,true);
        if(dropdown){b.setText(label);b.setTextSize(14);b.setTextColor(color);b.setTypeface(titleFont);}
        b.setGravity(Gravity.CENTER);b.setPadding(dp(16),dp(9),dp(dropdown?38:16),dp(9));
        b.setBackground(shape(fill,0,12));b.setOnClickListener(v->action.run());return b;
    }
    private TextView detailActionButton(String label,boolean destructive,Runnable action){
        TextView actionButton=button(label,palette.surfaceHigh,destructive?RED:WHITE,action);
        compactAction(actionButton);
        return actionButton;
    }
    private void compactAction(TextView action){
        action.setGravity(Gravity.CENTER);
        action.setTextSize(13);
        action.setMinimumHeight(dp(36));
        action.setMinHeight(dp(36));
        action.setPadding(dp(10),dp(5),dp(10),dp(5));
    }
    private void addActionPair(LinearLayout parent,TextView first,TextView second){
        compactAction(first);
        compactAction(second);
        LinearLayout actions=row();
        actions.setBaselineAligned(false);
        LinearLayout.LayoutParams firstParams=new LinearLayout.LayoutParams(0,-2,1);
        firstParams.setMarginEnd(dp(12));
        actions.addView(first,firstParams);
        actions.addView(second,new LinearLayout.LayoutParams(0,-2,1));
        add(parent,actions);
    }
    private void choiceDropdown(LinearLayout parent,String label,String[] choices,String[] selected,boolean logos){
        choiceDropdown(parent,label,choices,selected,logos,null);
    }
    private void choiceDropdown(LinearLayout parent,String label,String[] choices,String[] selected,boolean logos,Runnable onChange){
        choiceDropdown(parent,label,choices,selected,logos,onChange,false);
    }
    private void choiceDropdown(LinearLayout parent,String label,String[] choices,String[] selected,boolean logos,Runnable onChange,boolean required){
        add(parent,cardFieldLabel(label,required));gap(parent,5);
        LinearLayout trigger=row();trigger.setPadding(dp(14),dp(5),dp(14),dp(5));
        trigger.setBackground(shape(CARD,BORDER,12));
        FrameLayout logoHolder=new FrameLayout(this);
        if(logos){trigger.addView(logoHolder,new LinearLayout.LayoutParams(dp(42),dp(36)));}
        TextView current=text("",14,WHITE,true);
        LinearLayout.LayoutParams currentLp=new LinearLayout.LayoutParams(0,-2,1);
        if(logos)currentLp.leftMargin=dp(8);
        trigger.addView(current,currentLp);
        ChevronView indicator=new ChevronView(false);
        trigger.addView(indicator,new LinearLayout.LayoutParams(dp(26),dp(36)));
        Runnable update=()->{
            current.setText(selected[0]==null?"Seleccionar "+label.toLowerCase(spanish):selected[0]);
            trigger.setContentDescription(label+": "+current.getText()+". Desplegar opciones");
            if(logos){logoHolder.removeAllViews();
                if(selected[0]!=null)logoHolder.addView(new CardNetworkLogoView(this,selected[0]),new FrameLayout.LayoutParams(-1,-1));}
        };
        update.run();add(parent,trigger);
        HorizontalScrollView options=new HorizontalScrollView(this);
        options.setHorizontalScrollBarEnabled(false);options.setVerticalScrollBarEnabled(false);
        options.setVisibility(View.GONE);
        LinearLayout choicesRow=row();choicesRow.setPadding(0,dp(8),0,dp(3));
        for(String choice:choices){
            View option;
            if(logos){
                LinearLayout item=row();item.setPadding(dp(12),dp(7),dp(12),dp(7));item.setBackground(shape(palette.surfaceHigh,0,12));
                item.addView(new CardNetworkLogoView(this,choice),new LinearLayout.LayoutParams(dp(42),dp(36)));
                TextView name=text(choice,14,WHITE,true);LinearLayout.LayoutParams nameLp=new LinearLayout.LayoutParams(-2,-2);nameLp.leftMargin=dp(10);item.addView(name,nameLp);
                option=item;
            }else option=button(choice,palette.surfaceHigh,WHITE,()->{});
            option.setContentDescription(choice);
            option.setOnClickListener(v->{selected[0]=choice;update.run();if(onChange!=null)onChange.run();
                indicator.setExpanded(false);
                options.animate().cancel();options.animate().alpha(0).translationY(-dp(8)).setDuration(150)
                    .withEndAction(()->options.setVisibility(View.GONE)).start();
            });
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.rightMargin=dp(6);
            choicesRow.addView(option,lp);
        }
        options.addView(choicesRow);
        add(parent,options);gap(parent,10);
        trigger.setOnClickListener(v->{
            options.animate().cancel();
            if(options.getVisibility()==View.VISIBLE){
                indicator.setExpanded(false);
                options.animate().alpha(0).translationY(-dp(8)).setDuration(150)
                    .withEndAction(()->options.setVisibility(View.GONE)).start();
            }else{
                indicator.setExpanded(true);
                options.setAlpha(0);options.setTranslationY(-dp(8));options.setVisibility(View.VISIBLE);
                options.animate().alpha(1).translationY(0).setDuration(220).start();
            }
        });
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
    private void keepFocusedFieldVisible(View root){
        View focused=getCurrentFocus();
        if(!(focused instanceof EditText)||!focused.isAttachedToWindow())return;
        View parent=focused;
        while(parent!=null&&parent!=root){
            if(parent instanceof ScrollView){
                ScrollView container=(ScrollView)parent;
                Rect area=new Rect(0,0,focused.getWidth(),focused.getHeight()+dp(20));
                container.requestChildRectangleOnScreen(focused,area,false);
                return;
            }
            android.view.ViewParent next=parent.getParent();
            parent=next instanceof View?(View)next:null;
        }
    }
    private void showDialog(AlertDialog.Builder builder){
        presentDialog(builder.create());
    }
    private boolean containsTextField(View view){
        if(view instanceof EditText)return true;
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++)if(containsTextField(group.getChildAt(i)))return true;
        }
        return false;
    }
    private void makeDialogFormScrollable(AlertDialog dialog){
        View target=dialog.findViewById(androidx.appcompat.R.id.custom);
        if(!(target instanceof ViewGroup))return;
        ViewGroup custom=(ViewGroup)target;
        if(custom.getChildCount()!=1)return;
        View form=custom.getChildAt(0);
        if(form instanceof ScrollView||!containsTextField(form))return;
        custom.removeView(form);
        ScrollView scroller=new ScrollView(this);
        scroller.setVerticalScrollBarEnabled(false);
        scroller.setFillViewport(false);
        scroller.addView(form);
        custom.addView(scroller);
    }
    private void trackDialogFocus(View decor){
        decor.getViewTreeObserver().addOnGlobalFocusChangeListener((previous,focused)->{
            if(focused instanceof EditText)focused.postDelayed(()->{
                if(focused.isAttachedToWindow())focused.requestRectangleOnScreen(
                    new Rect(0,0,focused.getWidth(),focused.getHeight()+dp(24)),false);
            },180);
        });
    }
    private void fitDialogAboveKeyboard(AlertDialog dialog,View decor,int[] desiredHeight){
        decor.getViewTreeObserver().addOnGlobalLayoutListener(()->{
            if(desiredHeight[0]<=0||dialog.getWindow()==null||!decor.isAttachedToWindow())return;
            Rect visible=new Rect();decor.getWindowVisibleDisplayFrame(visible);
            int screenHeight=getResources().getDisplayMetrics().heightPixels;
            boolean keyboardVisible=screenHeight-visible.bottom>dp(120);
            int available=keyboardVisible?visible.height()-dp(8):desiredHeight[0];
            int height=Math.min(desiredHeight[0],Math.max(dp(160),available));
            if(dialog.getWindow().getAttributes().height!=height){
                dialog.getWindow().setLayout(-1,height);
                if(keyboardVisible)decor.postDelayed(()->{
                    View focused=decor.findFocus();
                    if(focused instanceof EditText)focused.requestRectangleOnScreen(
                        new Rect(0,0,focused.getWidth(),focused.getHeight()+dp(24)),false);
                },60);
            }
        });
    }
    private void presentDialog(AlertDialog dialog){
        dialog.show();
        styleDialogButton(dialog,AlertDialog.BUTTON_NEGATIVE,palette.surfaceHigh,WHITE);
        styleDialogButton(dialog,AlertDialog.BUTTON_POSITIVE,palette.accent,palette.accentText);
        styleDialogButton(dialog,AlertDialog.BUTTON_NEUTRAL,palette.dark?0xFF8F2942:0xFFB8324F,Color.WHITE);
        if(dialog.getWindow()!=null){
            makeDialogFormScrollable(dialog);
            dialog.getWindow().setBackgroundDrawable(shape(palette.dialog,palette.dialogBorder,24));
            dialog.getWindow().setDimAmount(0.65f);
            dialog.getWindow().setGravity(Gravity.BOTTOM);
            dialog.getWindow().setLayout(-1,-2);
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            View decor=dialog.getWindow().getDecorView();
            reserveDialogActions(dialog);
            trackDialogFocus(decor);
            int[] desiredHeight={0};fitDialogAboveKeyboard(dialog,decor,desiredHeight);
            hideScrollbars(decor);
            androidx.core.view.OneShotPreDrawListener.add(decor,()->{
                if(!dialog.isShowing()||dialog.getWindow()==null)return;
                int height=Math.min(decor.getHeight(),(int)(getResources().getDisplayMetrics().heightPixels*.88f));
                desiredHeight[0]=height;
                dialog.getWindow().setLayout(-1,height);
                decor.requestApplyInsets();
                decor.setTranslationY(height);
                decor.animate().translationY(0).setDuration(300).setInterpolator(new DecelerateInterpolator()).start();
            });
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
    }
    private void reserveDialogActions(AlertDialog dialog){
        View panel=dialog.findViewById(androidx.appcompat.R.id.buttonPanel);
        if(panel==null||panel.getVisibility()!=View.VISIBLE||!(panel.getParent() instanceof ViewGroup))return;
        ViewGroup parent=(ViewGroup)panel.getParent();
        // Scroll the form independently and keep the action bar fully visible.
        LinearLayout actions=row();
        actions.setGravity(Gravity.TOP|Gravity.END);
        actions.setBaselineAligned(false);
        actions.setPadding(dp(20),dp(6),dp(20),dp(12));
        for(int which:new int[]{AlertDialog.BUTTON_NEUTRAL,AlertDialog.BUTTON_NEGATIVE,AlertDialog.BUTTON_POSITIVE}){
            TextView button=dialog.getButton(which);
            if(button==null||button.getVisibility()!=View.VISIBLE)continue;
            ((ViewGroup)button.getParent()).removeView(button);
            LinearLayout.LayoutParams buttonParams=new LinearLayout.LayoutParams(0,-2,1);
            if(actions.getChildCount()>0)buttonParams.setMarginStart(dp(12));
            actions.addView(button,buttonParams);
        }
        int index=parent.indexOfChild(panel);
        ViewGroup.LayoutParams params=panel.getLayoutParams();
        parent.removeViewAt(index);
        actions.setId(androidx.appcompat.R.id.buttonPanel);
        parent.addView(actions,index,params);
        int width=getResources().getDisplayMetrics().widthPixels-parent.getPaddingLeft()-parent.getPaddingRight();
        actions.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
        actions.setMinimumHeight(actions.getMeasuredHeight());
    }
    private LinearLayout sheetContent(){
        LinearLayout sheet=column();sheet.setPadding(dp(20),dp(24),dp(20),dp(28));
        sheet.setBackground(shape(palette.dialog,palette.dialogBorder,24));return sheet;
    }
    private AlertDialog showBottomSheet(LinearLayout sheet){
        ScrollView scroller=new ScrollView(this);scroller.setFillViewport(false);scroller.setVerticalScrollBarEnabled(false);
        scroller.addView(sheet);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(scroller).create();
        dialog.show();
        if(dialog.getWindow()!=null){
            dialog.getWindow().setBackgroundDrawable(shape(palette.dialog,palette.dialogBorder,24));
            dialog.getWindow().setDimAmount(0.65f);dialog.getWindow().setGravity(Gravity.BOTTOM);
            dialog.getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            dialog.getWindow().setLayout(-1,-2);
            View decor=dialog.getWindow().getDecorView();
            trackDialogFocus(decor);
            int[] desiredHeight={0};fitDialogAboveKeyboard(dialog,decor,desiredHeight);
            androidx.core.view.OneShotPreDrawListener.add(decor,()->{
                if(!dialog.isShowing()||dialog.getWindow()==null)return;
                int height=Math.min(decor.getHeight(),(int)(getResources().getDisplayMetrics().heightPixels*.88f));
                desiredHeight[0]=height;
                dialog.getWindow().setLayout(-1,height);
                decor.requestApplyInsets();
                decor.setTranslationY(height);decor.animate().translationY(0).setDuration(300)
                    .setInterpolator(new DecelerateInterpolator()).start();
            });
        }
        return dialog;
    }
    private void showExpenseCategoryPicker(String title,java.util.function.Consumer<String> onSelected){
        LinearLayout sheet=sheetContent();
        add(sheet,text(title,20,WHITE,true));gap(sheet,14);
        AlertDialog[] shown={null};
        for(String category:AppSettings.CATEGORIES){
            LinearLayout option=row();
            option.setGravity(Gravity.CENTER_VERTICAL);
            option.setPadding(dp(8),dp(5),dp(8),dp(5));
            option.setMinimumHeight(dp(49));
            option.addView(new CategoryIconView(this,category,palette.secondary),
                new LinearLayout.LayoutParams(dp(24),dp(24)));
            TextView label=text(category,15,WHITE,false);
            LinearLayout.LayoutParams labelLp=new LinearLayout.LayoutParams(0,-2,1);
            labelLp.leftMargin=dp(12);
            option.addView(label,labelLp);
            option.setContentDescription(category);
            option.setOnClickListener(v->{
                if(shown[0]!=null)shown[0].dismiss();
                onSelected.accept(category);
            });
            add(sheet,option);
        }
        shown[0]=showBottomSheet(sheet);
    }
    private void styleDialogButton(AlertDialog dialog,int which,int fill,int color){
        android.widget.Button action=dialog.getButton(which);if(action==null)return;
        action.setAllCaps(false);action.setTypeface(titleFont);action.setTextColor(color);
        action.setBackground(shape(fill,0,12));
        compactAction(action);
        action.setMinimumWidth(0);
        action.setMinWidth(0);
    }
    private void section(String title,LinearLayout parent){TextView t=text(title,19,WHITE,true);t.setPadding(dp(16),dp(10),dp(16),dp(10));t.setBackground(shape(CARD,BORDER,12));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(10);lp.bottomMargin=dp(14);parent.addView(t,lp);}
    private String money(long cents){return String.format(Locale.US,"$%,.2f USD",cents/100.0);}
    private String moneyCompact(long cents){return String.format(Locale.US,"$%,.2f",cents/100.0);}
    private String percent(int bps){return String.format(Locale.US,"%.2f%%",bps/100.0);}
    private long parseAmount(String value){try{return new BigDecimal(value.replace(",",".")).movePointRight(2).setScale(0,RoundingMode.UNNECESSARY).longValueExact();}catch(Exception e){return 0;}}
    private LocalDate homeFrom(){return "previous".equals(homePeriod)?YearMonth.now().minusMonths(1).atDay(1):
        "custom".equals(homePeriod)?homeRangeFrom:YearMonth.now().atDay(1);}
    private LocalDate homeTo(){return "previous".equals(homePeriod)?YearMonth.now().minusMonths(1).atEndOfMonth():
        "custom".equals(homePeriod)?homeRangeTo:LocalDate.now();}
    private boolean inSelectedPeriod(Transaction t){
        if("home".equals(screen)||"transactions".equals(screen)){
            LocalDate date=Instant.ofEpochMilli(t.occurredAt).atZone(ZoneId.systemDefault()).toLocalDate();
            return !date.isBefore(homeFrom())&&!date.isAfter(homeTo());
        }
        return PeriodTotals.matches(t,month,yearly,ZoneId.systemDefault());
    }
    private String displayMonth(){String s=month.format(DateTimeFormatter.ofPattern("MMMM yyyy",spanish));return Character.toUpperCase(s.charAt(0))+s.substring(1);}
    private String displayPeriod(){
        if("home".equals(screen)||"transactions".equals(screen)){
            if("custom".equals(homePeriod))return homeRangeFrom.format(DateTimeFormatter.ofPattern("d MMM yyyy",spanish))+
                " – "+homeRangeTo.format(DateTimeFormatter.ofPattern("d MMM yyyy",spanish));
            YearMonth shown="previous".equals(homePeriod)?YearMonth.now().minusMonths(1):YearMonth.now();
            String label=shown.format(DateTimeFormatter.ofPattern("MMMM yyyy",spanish));
            return Character.toUpperCase(label.charAt(0))+label.substring(1);
        }
        return yearly?String.valueOf(month.getYear()):displayMonth();
    }
    private int screenOrder(String value){switch(value){case "home":return 0;case "accounts":case "transactions":return 1;case "add":return 2;case "products":case "debts":return 3;default:return 4;}}
    private void navigate(String destination){
        if(screen.equals(destination)||navigationAnimating)return;
        if("transactions".equals(destination))selectedExpenseCategory=null;
        backStack.push(screen);
        transitionTo(destination);
    }
    private void openCategoryExpenses(String category){
        if(navigationAnimating)return;
        selectedExpenseCategory=category;filter="Gastos";movementSearch="";
        backStack.push(screen);transitionTo("transactions");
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
        animateGlassDuringTransition(target.equals("add")?300:360);
        if(target.equals("add")){
            screen=target;render();scroll.scrollTo(0,0);
            headerHost.setTranslationY(height);scroll.setTranslationY(height);
            headerHost.animate().translationY(0).setDuration(300).start();
            scroll.animate().translationY(0).setDuration(300).withEndAction(()->{
                navigationAnimating=false;scheduleGlassBackdropRefresh();
            }).start();
        }else{
            boolean closingSheet=screen.equals("add");
            float out=closingSheet?height:(direction>=0?-width:width);
            headerHost.animate().translationX(closingSheet?0:out).translationY(closingSheet?out:0).setDuration(160).start();
            scroll.animate().translationX(closingSheet?0:out).translationY(closingSheet?out:0).setDuration(160).withEndAction(()->{
                screen=target;render();scroll.scrollTo(0,0);
                float incoming=closingSheet?0:(direction>=0?width:-width);
                headerHost.setTranslationX(incoming);scroll.setTranslationX(incoming);
                headerHost.setTranslationY(0);scroll.setTranslationY(0);
                headerHost.animate().translationX(0).setDuration(closingSheet?0:200).start();
                scroll.animate().translationX(0).setDuration(closingSheet?0:200).withEndAction(()->{
                    navigationAnimating=false;scheduleGlassBackdropRefresh();
                }).start();
            }).start();
        }
    }
    private void render(){
        header.removeAllViews();content.removeAllViews();nav.removeAllViews();
        content.setPadding(dp(16),dp(screen.equals("add")?20:36),dp(16),dp(screen.equals("add")?28:120));
        header();
        switch(screen){case "home":dashboard();break;case "accounts":accountsScreen();break;case "transactions":movements();break;case "products":case "debts":debtScreen();break;case "add":addScreen();break;default:settings();}
        bottomNav();
        scheduleGlassBackdropRefresh();
    }
    private void header(){
        ViewGroup.LayoutParams params=headerHost.getLayoutParams();
        params.height=screen.equals("add")?0:dp(32);
        headerHost.setLayoutParams(params);
        headerHost.setVisibility(screen.equals("add")?View.GONE:View.VISIBLE);
        if(screen.equals("add"))return;
        if(screen.equals("add")||screen.equals("transactions")){
            TextView back=text("‹",26,WHITE,false);back.setIncludeFontPadding(false);
            back.setOnClickListener(v->goBack());header.addView(back,new LinearLayout.LayoutParams(dp(38),-2));
        }
        String title=screen.equals("home")?"Inicio":screen.equals("add")?"Nueva transacción":screen.equals("accounts")?"Cuentas":screen.equals("transactions")?"Movimientos":screen.equals("products")||screen.equals("debts")?"Productos":"Configuración";
        TextView label=text(title,20,WHITE,true);header.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        if(screen.equals("home")){
            String periodLabel;
            if("custom".equals(homePeriod)){
                DateTimeFormatter date=DateTimeFormatter.ofPattern("d MMM yy",spanish);
                periodLabel=homeRangeFrom.format(date)+" – "+homeRangeTo.format(date);
            }else{
                YearMonth shown="previous".equals(homePeriod)?YearMonth.now().minusMonths(1):YearMonth.now();
                periodLabel=shown.format(DateTimeFormatter.ofPattern("MMM yyyy",spanish));
                periodLabel=Character.toUpperCase(periodLabel.charAt(0))+periodLabel.substring(1);
            }
            TextView period=text(periodLabel,11,MUTED,true);
            period.setSingleLine(true);period.setMaxWidth(dp(220));
            period.setEllipsize(android.text.TextUtils.TruncateAt.END);
            header.addView(period);
        }
        if(screen.equals("products")||screen.equals("debts")){
            TextView payment=text("+ Pagar tarjeta",12,palette.secondary,true);
            payment.setPadding(dp(8),dp(4),0,dp(4));
            payment.setOnClickListener(v->{formType="Pago de deuda";formDebtId=null;formAccountDebtId=null;navigate("add");});
            header.addView(payment);
        }
    }
    private void bottomNav(){
        if(screen.equals("add")){navHost.setVisibility(View.GONE);return;}
        navHost.setVisibility(imeVisible?View.GONE:View.VISIBLE);
        navItem(NavIconView.Symbol.HOME,"Inicio","home");navItem(NavIconView.Symbol.RECEIPT,"Cuentas","accounts");
        FrameLayout plus=new FrameLayout(this);
        plus.setContentDescription("Nueva transacción");plus.setClickable(true);plus.setFocusable(true);
        GradientDrawable glass=new GradientDrawable(GradientDrawable.Orientation.TL_BR,palette.dark
            ?new int[]{0xB449605A,0x9B283631,0x80313539}:new int[]{0xE8FFFFFF,0xC9DFF2EA,0xB8D3E7DE});
        glass.setCornerRadius(dp(28));glass.setStroke(dp(1),palette.dark?0x99A7D6C7:0xDFFFFFFF);
        GradientDrawable mask=shape(Color.WHITE,0,28);
        boolean themedNavigation=themedNavigation();
        plus.setBackground(new RippleDrawable(ColorStateList.valueOf(palette.dark?0x55FFFFFF:0x33087A5A),
            themedNavigation?shape(navigationAccent(),palette.border,28):glass,mask));
        NavIconView plusIcon=new NavIconView(this,NavIconView.Symbol.ADD,
            themedNavigation?(palette.dark?BG:Color.WHITE):palette.dark?0xFFDAFFF0:palette.accentText);
        plus.addView(plusIcon,new FrameLayout.LayoutParams(dp(27),dp(27),Gravity.CENTER));
        plus.setOnClickListener(v->{formType="Gasto";formCategory=settings.defaultExpenseCategory();formAccount=settings.defaultAccount();formAccountDebtId=null;
            formDebtId=null;formAmount="";formDescription="";formNote="";formDate=LocalDate.now();formInstallmentMonths=6;formApplyLegalDeductions=true;navigate("add");});
        LinearLayout.LayoutParams mid=new LinearLayout.LayoutParams(dp(52),dp(52));mid.setMargins(dp(6),0,dp(6),0);nav.addView(plus,mid);
        navItem(NavIconView.Symbol.CARD,"Productos","products");navItem(NavIconView.Symbol.TUNE,"Ajustes","settings");
    }
    private boolean themedNavigation(){
        String theme=getSharedPreferences("kromer_settings",MODE_PRIVATE).getString("theme_palette","default");
        return "default".equals(theme)||"ice".equals(theme)||"pixies".equals(theme);
    }
    private int navigationAccent(){return palette.secondary;}
    private void navItem(NavIconView.Symbol icon,String label,String target){
        LinearLayout cell=column();cell.setGravity(Gravity.CENTER);boolean active=screen.equals(target)||(target.equals("accounts")&&screen.equals("transactions"));int color=active?navigationAccent():MUTED;
        NavIconView i=new NavIconView(this,icon,color);TextView t=text(label,11,color,active);t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        cell.addView(i,new LinearLayout.LayoutParams(dp(24),dp(24)));add(cell,t);
        cell.setContentDescription(label);cell.setFocusable(true);cell.setOnClickListener(v->navigate(target));
        nav.addView(cell,new LinearLayout.LayoutParams(0,-1,1));
    }
    private void scheduleGlassBackdropRefresh(){
        if(glassRefreshPending)return;
        glassRefreshPending=true;
        content.getViewTreeObserver().addOnPreDrawListener(new android.view.ViewTreeObserver.OnPreDrawListener(){
            @Override public boolean onPreDraw(){
                content.getViewTreeObserver().removeOnPreDrawListener(this);
                glassRefreshPending=false;
                if(!navigationAnimating){
                    lastHeaderCapture=0;lastNavCapture=0;
                    updateGlassBackdrops();
                }
                return true;
            }
        });
        content.invalidate();
    }
    private void animateGlassDuringTransition(long duration){
        android.animation.ValueAnimator animation=android.animation.ValueAnimator.ofFloat(0f,1f);
        animation.setDuration(duration);
        animation.addUpdateListener(frame->updateGlassBackdrops());
        animation.start();
    }
    private void updateGlassBackdrops(){updateHeaderBackdrop();updateNavBackdrop();}
    private void updateHeaderBackdrop(){
        if(headerHost.getVisibility()!=View.VISIBLE||headerBlur.getWidth()==0||scroll.getHeight()==0)return;
        long now=SystemClock.uptimeMillis();if(now-lastHeaderCapture<32)return;lastHeaderCapture=now;
        headerBitmap=captureBackdrop(headerBlur,headerBitmap);
    }
    private void updateNavBackdrop(){
        if(navHost.getVisibility()!=View.VISIBLE||navBlur.getWidth()==0||scroll.getHeight()==0)return;
        long now=SystemClock.uptimeMillis();if(now-lastNavCapture<32)return;lastNavCapture=now;
        navBitmap=captureBackdrop(navBlur,navBitmap);
    }
    private Bitmap captureBackdrop(ImageView blur,Bitmap bitmap){
        int width=Math.max(1,blur.getWidth()/2),height=Math.max(1,blur.getHeight()/2);
        if(bitmap==null||bitmap.getWidth()!=width||bitmap.getHeight()!=height){
            if(bitmap!=null)bitmap.recycle();bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);blur.setImageBitmap(bitmap);
        }
        bitmap.eraseColor(BG);
        int[] blurLocation=new int[2],contentLocation=new int[2];blur.getLocationOnScreen(blurLocation);content.getLocationOnScreen(contentLocation);
        Canvas canvas=new Canvas(bitmap);canvas.scale(0.5f,0.5f);
        canvas.translate(contentLocation[0]-blurLocation[0],contentLocation[1]-blurLocation[1]);
        content.draw(canvas);blur.invalidate();
        return bitmap;
    }
    private void homePeriodPicker(LinearLayout parent){
        LinearLayout options=row();
        String[] keys={"current","previous","custom"};
        String[] labels={"Mes actual","Mes anterior","Personalizado"};
        for(int i=0;i<keys.length;i++){
            final String choice=keys[i];boolean selected=choice.equals(homePeriod);
            TextView option=button(labels[i],selected?palette.accent:CARD,selected?palette.accentText:WHITE,()->{
                if("custom".equals(choice))chooseHomeRange();
                else{homePeriod=choice;render();}
            });
            option.setTextSize(12);option.setSingleLine(true);option.setPadding(dp(4),dp(10),dp(4),dp(10));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
            if(i>0)lp.leftMargin=dp(5);options.addView(option,lp);
        }
        add(parent,options);gap(parent,16);
        if("custom".equals(homePeriod)){
            add(parent,text("Período: "+displayPeriod(),12,MUTED,false));gap(parent,10);
        }
    }
    private void chooseHomeRange(){
        LinearLayout sheet=sheetContent();add(sheet,text("Rango de fechas",21,WHITE,true));gap(sheet,8);
        add(sheet,text("Se incluyen ambos días en los totales, gráficos y movimientos.",13,MUTED,false));gap(sheet,14);
        LocalDate[] from={homeRangeFrom},to={homeRangeTo};
        TextView start=button("Desde: "+from[0].format(DateTimeFormatter.ofPattern("d MMM yyyy",spanish))+"  ⌄",
            palette.surfaceHigh,WHITE,()->{});
        TextView end=button("Hasta: "+to[0].format(DateTimeFormatter.ofPattern("d MMM yyyy",spanish))+"  ⌄",
            palette.surfaceHigh,WHITE,()->{});
        start.setOnClickListener(v->chooseHomeRangeDate("Fecha inicial",from[0],date->{from[0]=date;
            start.setText("Desde: "+date.format(DateTimeFormatter.ofPattern("d MMM yyyy",spanish))+"  ⌄");}));
        end.setOnClickListener(v->chooseHomeRangeDate("Fecha final",to[0],date->{to[0]=date;
            end.setText("Hasta: "+date.format(DateTimeFormatter.ofPattern("d MMM yyyy",spanish))+"  ⌄");}));
        add(sheet,start);gap(sheet,8);add(sheet,end);gap(sheet,18);
        AlertDialog[] shown={null};
        TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,()->shown[0].dismiss());
        TextView apply=button("Aplicar",palette.accent,palette.accentText,()->{
            if(from[0].isAfter(to[0])){Toast.makeText(this,"La fecha inicial debe ser anterior o igual a la final",Toast.LENGTH_SHORT).show();return;}
            homeRangeFrom=from[0];homeRangeTo=to[0];homePeriod="custom";shown[0].dismiss();render();
        });
        addActionPair(sheet,cancel,apply);
        shown[0]=showBottomSheet(sheet);
    }
    private void chooseHomeRangeDate(String title,LocalDate initial,java.util.function.Consumer<LocalDate> onPick){
        LinearLayout sheet=sheetContent();add(sheet,text(title,20,WHITE,true));gap(sheet,14);
        AlertDialog[] shown={null};
        addRangeCalendar(sheet,initial,date->{
            onPick.accept(date);
            shown[0].dismiss();
        });
        shown[0]=showBottomSheet(sheet);
    }
    private void addRangeCalendar(LinearLayout sheet,LocalDate initial,java.util.function.Consumer<LocalDate> onPick){
        YearMonth[] displayed={YearMonth.from(initial)};LocalDate[] selected={initial};
        LinearLayout heading=row(),calendar=column();TextView label=text("",16,WHITE,true);label.setGravity(Gravity.CENTER);
        Runnable[] redraw=new Runnable[1];redraw[0]=()->{
            label.setText(displayed[0].format(DateTimeFormatter.ofPattern("MMMM yyyy",spanish)));
            drawCalendar(calendar,displayed[0],selected,redraw[0]);
        };
        heading.addView(button("‹",CARD,WHITE,()->{
            displayed[0]=displayed[0].minusMonths(1);selected[0]=displayed[0].atDay(Math.min(selected[0].getDayOfMonth(),displayed[0].lengthOfMonth()));redraw[0].run();
        }),new LinearLayout.LayoutParams(dp(46),-2));
        heading.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        heading.addView(button("›",CARD,WHITE,()->{
            displayed[0]=displayed[0].plusMonths(1);selected[0]=displayed[0].atDay(Math.min(selected[0].getDayOfMonth(),displayed[0].lengthOfMonth()));redraw[0].run();
        }),new LinearLayout.LayoutParams(dp(46),-2));
        add(sheet,heading);gap(sheet,10);add(sheet,calendar);redraw[0].run();gap(sheet,14);
        add(sheet,button("Elegir fecha",palette.accent,palette.accentText,()->onPick.accept(selected[0])));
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
        TextView current=button(displayPeriod()+"  ⌄",CARD,WHITE,this::choosePeriod);TextView next=button("›",CARD,WHITE,()->{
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
            TextView item=text(label,15,selected?palette.secondary:WHITE,selected);
            item.setPadding(dp(14),dp(13),dp(14),dp(13));
            if(selected)item.setBackground(shape(palette.selected,0,10));
            item.setOnClickListener(v->{month=yearly?YearMonth.of(candidate.getYear(),month.getMonthValue()):candidate;dialog.dismiss();render();});add(list,item);gap(list,3);
        }
        gap(form,10);
        TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,dialog::dismiss);
        compactAction(cancel);
        add(form,cancel);
        showPickerDialog(dialog);
    }
    private LinearLayout pickerBody(String title){
        LinearLayout form=column();form.setPadding(dp(18),dp(20),dp(18),dp(18));
        add(form,text(title,20,WHITE,true));gap(form,16);return form;
    }
    private void showPickerDialog(AlertDialog dialog){
        presentDialog(dialog);
    }
    private void chooseDate(){
        chooseDate("Seleccionar fecha",formDate,date->{captureForm();formDate=date;render();});
    }
    private void chooseDate(String title,LocalDate initial,java.util.function.Consumer<LocalDate> onSelected){
        LinearLayout form=pickerBody(title);
        YearMonth[] displayed={YearMonth.from(initial)};LocalDate[] selected={initial};
        LinearLayout heading=row();LinearLayout calendar=column();
        TextView label=text("",16,WHITE,true);label.setGravity(Gravity.CENTER);
        Runnable[] redraw=new Runnable[1];redraw[0]=()->{
            label.setText(displayed[0].format(DateTimeFormatter.ofPattern("MMMM yyyy",spanish)));
            drawCalendar(calendar,displayed[0],selected,redraw[0]);
        };
        heading.addView(button("‹",CARD,WHITE,()->{displayed[0]=displayed[0].minusMonths(1);selected[0]=displayed[0].atDay(Math.min(selected[0].getDayOfMonth(),displayed[0].lengthOfMonth()));redraw[0].run();}),new LinearLayout.LayoutParams(dp(46),-2));
        heading.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        heading.addView(button("›",CARD,WHITE,()->{displayed[0]=displayed[0].plusMonths(1);selected[0]=displayed[0].atDay(Math.min(selected[0].getDayOfMonth(),displayed[0].lengthOfMonth()));redraw[0].run();}),new LinearLayout.LayoutParams(dp(46),-2));
        ScrollView calendarScroll=new ScrollView(this);
        calendarScroll.setVerticalScrollBarEnabled(false);
        calendarScroll.addView(calendar);
        add(form,heading);gap(form,10);
        add(form,calendarScroll);
        int maxDialogHeight=(int)(getResources().getDisplayMetrics().heightPixels*.88f);
        calendarScroll.getLayoutParams().height=Math.min(dp(300),Math.max(dp(120),maxDialogHeight-dp(225)));
        redraw[0].run();gap(form,18);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(form).create();
        TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,dialog::dismiss);
        TextView save=button("Guardar",palette.accent,palette.accentText,()->{dialog.dismiss();onSelected.accept(selected[0]);});
        addActionPair(form,cancel,save);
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
        if("home".equals(screen))return PeriodTotals.totalRange(transactions,type,homeFrom(),homeTo(),ZoneId.systemDefault());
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
        homePeriodPicker(content);
        long income=total("Ingreso"),expense=total("Gasto");
        long balance=BalanceTotals.available(accounts,transactions,System.currentTimeMillis(),ZoneId.systemDefault());
        LinearLayout main=card(content,CARD,palette.heroBorder);
        main.setBackground(heroBackground());
        LinearLayout balanceHeading=row();
        TextView balanceTitle=text("BALANCE DISPONIBLE",12,MUTED,true);
        balanceHeading.addView(balanceTitle,new LinearLayout.LayoutParams(0,-2,1));
        TextView movements=text("Ver movimientos  →",13,navigationAccent(),true);
        movements.setPadding(dp(8),dp(6),0,dp(6));
        movements.setOnClickListener(v->navigate("transactions"));
        balanceHeading.addView(movements);add(main,balanceHeading);gap(main,10);
        add(main,text(money(balance),36,WHITE,true));gap(main,18);
        LinearLayout totals=row();LinearLayout a=heroMiniCard("Ingresos",money(income),GREEN),b=heroMiniCard("Gastos",money(expense),RED);
        totals.addView(a,new LinearLayout.LayoutParams(0,-2,1));LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,-2,1);bp.leftMargin=dp(10);totals.addView(b,bp);add(main,totals);
        main.setContentDescription("Balance "+money(balance)+". Ver movimientos");main.setOnClickListener(v->navigate("transactions"));
        dashboardCharts();
        budgetWarnings();
        LinearLayout debtCard=card(content,CARD,BORDER);
        add(debtCard,text("Deudas y líneas de crédito",19,WHITE,true));gap(debtCard,14);
        long cards=0,loans=0,extras=0;for(Debt d:debts)if(d.kind.equals("Tarjeta"))cards+=d.openingBalanceCents;
            else if(d.kind.equals("Préstamo"))loans+=d.openingBalanceCents;else extras+=d.openingBalanceCents;
        add(debtCard,text("Tarjetas de crédito",13,MUTED,false));add(debtCard,text(money(cards),22,WHITE,true));gap(debtCard,12);
        add(debtCard,text("Préstamos",13,MUTED,false));add(debtCard,text(money(loans),22,WHITE,true));gap(debtCard,14);
        if(extras>0){add(debtCard,text("Extra-financiamientos",13,MUTED,false));add(debtCard,text(money(extras),22,WHITE,true));gap(debtCard,12);}
        add(debtCard,button("Ver detalle  →",palette.surfaceHigh,WHITE,()->navigate("debts")));
        section("Movimientos recientes",content);
        LinearLayout recent=card(content,CARD,BORDER);int shown=0;
        for(Transaction t:transactions){if(!"confirmed".equals(t.status))continue;transactionRow(recent,t);if(++shown==4)break;}
        if(shown==0)add(recent,text("Aún no hay movimientos. Pulsa + para comenzar.",14,MUTED,false));
        else {gap(recent,8);add(recent,button("Ver todos  →",palette.surfaceHigh,WHITE,()->navigate("transactions")));}
        int pending=0;for(Transaction t:transactions)if("draft".equals(t.status))pending++;
        if(pending>0){
            LinearLayout alert=card(content,palette.alert,palette.alertBorder);add(alert,text(pending+" transacciones por revisar",19,YELLOW,true));gap(alert,5);
            add(alert,text("Confirma o descarta los borradores detectados",13,palette.alertText,false));gap(alert,12);
            add(alert,button("Revisar transacciones  →",palette.alertButton,0xFF241E0B,()->{draftsExpanded=true;navigate("transactions");}));
        }
    }
    private void dashboardCharts(){
        LocalDate from=homeFrom(),through=homeTo();
        boolean monthlyBuckets=java.time.temporal.ChronoUnit.DAYS.between(from,through)>45;
        int bucketCount=monthlyBuckets?(int)java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(from),YearMonth.from(through))+1:
            (int)java.time.temporal.ChronoUnit.DAYS.between(from,through)+1;
        Map<String,Long> byCategory=new LinkedHashMap<>();long[] trendValues=new long[bucketCount];
        for(Transaction t:transactions)if("confirmed".equals(t.status)&&TransactionTypes.isExpense(t.type)&&inSelectedPeriod(t)){
            String category=t.category==null||t.category.trim().isEmpty()?"Otros":t.category.trim();
            if(category.equalsIgnoreCase("Otros"))category="Otros";
            byCategory.merge(category,t.amountCents,Long::sum);
            LocalDate date=Instant.ofEpochMilli(t.occurredAt).atZone(ZoneId.systemDefault()).toLocalDate();
            int bucket=monthlyBuckets?(int)java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(from),YearMonth.from(date)):
                (int)java.time.temporal.ChronoUnit.DAYS.between(from,date);
            trendValues[bucket]+=t.amountCents;
        }
        List<Map.Entry<String,Long>> entries=new ArrayList<>(byCategory.entrySet());
        entries.sort((a,b)->Long.compare(b.getValue(),a.getValue()));
        List<String> labels=new ArrayList<>();List<Long> values=new ArrayList<>();
        for(Map.Entry<String,Long> entry:entries){
            labels.add(entry.getKey());values.add(entry.getValue());
        }
        long[] sliceValues=new long[values.size()];int[] colors=new int[values.size()];boolean[] usedColors=new boolean[palette.chartColors.length];
        for(int i=0;i<values.size();i++){sliceValues[i]=values.get(i);colors[i]=palette.chartColor(labels.get(i),usedColors);}
        LinearLayout trendCard=card(content,CARD,BORDER);
        LinearLayout trendHeading=row();
        trendHeading.addView(text("Tendencia de gastos",19,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        long peak=0;for(long value:trendValues)peak=Math.max(peak,value);
        if(peak>0){
            TextView peakBadge=text("Pico: "+moneyCompact(peak),11,palette.secondary,true);
            peakBadge.setPadding(dp(8),dp(5),dp(8),dp(5));
            peakBadge.setBackground(shape(palette.soft,0,20));trendHeading.addView(peakBadge);
        }
        add(trendCard,trendHeading);gap(trendCard,12);
        SpendingTrendView trend=new SpendingTrendView(this);
        DateTimeFormatter tick=DateTimeFormatter.ofPattern(monthlyBuckets?"MMM yy":"d MMM",spanish);
        LocalDate middle=monthlyBuckets?YearMonth.from(from).plusMonths(bucketCount/2).atDay(1):from.plusDays(bucketCount/2);
        trend.setData(trendValues,from.format(tick),middle.format(tick),through.format(tick),"Aún no hay gastos en el período");
        trendCard.addView(trend,new LinearLayout.LayoutParams(-1,dp(170)));
        LinearLayout pieCard=card(content,CARD,BORDER);
        add(pieCard,text("Gastos por categoría",19,WHITE,true));gap(pieCard,12);
        int expenseCount=0;for(Transaction t:transactions)if("confirmed".equals(t.status)&&TransactionTypes.isExpense(t.type)&&inSelectedPeriod(t))expenseCount++;
        SpendingPieView pie=new SpendingPieView(this);pie.setData(sliceValues,colors,expenseCount);
        pie.setOnCategoryClickListener(index->openCategoryExpenses(labels.get(index)));
        pieCard.addView(pie,new LinearLayout.LayoutParams(-1,dp(215)));
        if(labels.isEmpty()){add(pieCard,text("Las categorías aparecerán al registrar gastos.",13,MUTED,false));}
        else for(int i=0;i<labels.size();i++){
            String categoryName=labels.get(i);
            LinearLayout legend=column();legend.setPadding(dp(12),dp(10),dp(12),dp(10));legend.setBackground(shape(palette.surfaceLow,BORDER,12));
            legend.setContentDescription("Ver gastos de "+categoryName);
            legend.setOnClickListener(v->openCategoryExpenses(categoryName));
            LinearLayout heading=row();View swatch=new View(this);swatch.setBackground(shape(colors[i],0,10));
            heading.addView(swatch,new LinearLayout.LayoutParams(dp(12),dp(12)));
            TextView label=text(categoryName,13,WHITE,true);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.leftMargin=dp(10);heading.addView(label,lp);
            long totalExpense=0;for(long value:sliceValues)totalExpense+=value;
            int share=totalExpense==0?0:(int)Math.round(values.get(i)*100.0/totalExpense);
            heading.addView(text(share+"%  "+money(values.get(i)),12,WHITE,true));add(legend,heading);
            gap(legend,9);
            android.widget.ProgressBar bar=new android.widget.ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);bar.setProgress(share);bar.setProgressTintList(ColorStateList.valueOf(colors[i]));bar.setProgressBackgroundTintList(ColorStateList.valueOf(palette.chartRing));
            add(legend,bar);LinearLayout.LayoutParams rowLp=new LinearLayout.LayoutParams(-1,-2);rowLp.topMargin=dp(8);pieCard.addView(legend,rowLp);
        }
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
    private LinearLayout heroMiniCard(String title,String value,int accent){
        LinearLayout box=miniCard(title,value,accent);
        box.setBackground(shape(palette.heroInner,BORDER,14));
        return box;
    }
    private void transactionRow(LinearLayout parent,Transaction t){
        boolean cardCredit="Descuento de tarjeta".equals(t.type);
        LinearLayout r=row();View symbol=t.type.equals("Ingreso")?new TrendIconView(this,true,GREEN):
            TransactionTypes.isExpense(t.type)?new TrendIconView(this,false,RED):text("⇄",22,YELLOW,true);
        r.addView(symbol,new LinearLayout.LayoutParams(dp(34),dp(34)));LinearLayout detail=column();add(detail,text(t.description,15,WHITE,true));
        String installmentLabel="Tasa 0%".equals(t.type)?" · Tasa 0% / "+t.installmentMonths+" meses":"";
        if("Transferencia".equals(t.type)&&t.transferToAccount!=null)installmentLabel=" · "+t.account+" → "+t.transferToAccount;
        add(detail,text(t.category+installmentLabel+(t.applyLegalDeductions?" bruto · Desc. de ley":"")+" • "+Instant.ofEpochMilli(t.occurredAt).atZone(ZoneId.systemDefault()).toLocalDate().format(DateTimeFormatter.ofPattern("dd MMM",spanish)),12,MUTED,false));r.addView(detail,new LinearLayout.LayoutParams(0,-2,1));
        String sign=t.type.equals("Ingreso")?"+":TransactionTypes.isExpense(t.type)?"−":"";
        TextView value=text((cardCredit?"− deuda ":sign)+money(t.amountCents),15,
            cardCredit?GREEN:t.type.equals("Ingreso")?GREEN:TransactionTypes.isExpense(t.type)?RED:WHITE,true);r.addView(value);
        r.setOnClickListener(v->transactionDetails(t));add(parent,r);line(parent);
    }
    private void accountsScreen(){
        sectionHeading("Cuentas bancarias",accounts.size()==1?"1 activa":accounts.size()+" activas",content);
        if(accounts.isEmpty()){
            LinearLayout empty=card(content,CARD,BORDER);
            add(empty,text("Aún no hay cuentas bancarias registradas.",14,MUTED,false));
        }
        for(Account account:accounts){
            LinearLayout item=card(content,CARD,BORDER);
            LinearLayout summary=row();LinearLayout details=column();
            LinearLayout title=row();title.addView(text(account.name,19,WHITE,true));
            if(account.name.equals(settings.defaultAccount())){
                TextView primary=text("Principal",10,palette.secondary,true);
                primary.setPadding(dp(8),dp(3),dp(8),dp(3));primary.setBackground(shape(palette.soft,0,20));
                LinearLayout.LayoutParams badge=new LinearLayout.LayoutParams(-2,-2);badge.leftMargin=dp(8);title.addView(primary,badge);
            }
            add(details,title);gap(details,3);
            add(details,text(account.bank+" · "+account.type,13,MUTED,false));gap(details,12);
            add(details,text("SALDO ACTUAL",11,MUTED,true));gap(details,2);
            add(details,text(money(accountBalance(account)),23,WHITE,true));
            summary.addView(details,new LinearLayout.LayoutParams(0,-2,1));
            LinearLayout.LayoutParams logoParams=new LinearLayout.LayoutParams(dp(48),dp(48));
            logoParams.leftMargin=dp(10);summary.addView(bankBadge(account.bank),logoParams);
            add(item,summary);
            item.setContentDescription("Cuenta "+account.name+", "+account.bank+", saldo "+money(accountBalance(account))+". Ver detalle");
            item.setOnClickListener(v->accountDetails(account));
        }
        add(content,button("+ Añadir cuenta bancaria",palette.surfaceHigh,WHITE,this::newAccount));gap(content,20);
        EditText search=field("Buscar comercio, categoría o monto...",false);
        search.setText(accountSearch);add(content,search);gap(content,10);
        HorizontalScrollView filterScroll=new HorizontalScrollView(this);
        filterScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout quickFilters=row();
        for(String choice:new String[]{"Todos","Gastos","Ingresos","Pagos","SMS"}){
            boolean selected=choice.equals(accountMovementFilter);
            TextView chip=button(choice,selected?palette.accent:CARD,selected?palette.accentText:MUTED,()->{
                accountMovementFilter=choice;render();
            });
            chip.setTextSize(11);chip.setPadding(dp(12),dp(7),dp(12),dp(7));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.rightMargin=dp(6);
            quickFilters.addView(chip,lp);
        }
        filterScroll.addView(quickFilters);add(content,filterScroll);gap(content,16);
        LinearLayout recent=card(content,CARD,BORDER);
        LinearLayout recentHeading=row();
        recentHeading.addView(text("Últimos movimientos",19,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView countLabel=text("",11,MUTED,true);recentHeading.addView(countLabel);add(recent,recentHeading);gap(recent,14);
        LinearLayout recentRows=column();add(recent,recentRows);
        renderAccountMovements(recentRows,countLabel);
        search.addTextChangedListener(new TextWatcher(){
            @Override public void beforeTextChanged(CharSequence s,int start,int length,int after){}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count){
                accountSearch=s.toString();renderAccountMovements(recentRows,countLabel);
            }
            @Override public void afterTextChanged(Editable s){}
        });
        gap(recent,8);
        add(recent,button("Ver todos los movimientos  →",palette.surfaceHigh,WHITE,()->navigate("transactions")));
    }
    private void renderAccountMovements(LinearLayout rows,TextView count){
        rows.removeAllViews();int shown=0;
        String query=accountSearch.trim().toLowerCase(spanish);
        for(Transaction t:transactions){
            if(!"confirmed".equals(t.status))continue;
            if("Gastos".equals(accountMovementFilter)&&!TransactionTypes.isExpense(t.type))continue;
            if("Ingresos".equals(accountMovementFilter)&&!"Ingreso".equals(t.type))continue;
            if("Pagos".equals(accountMovementFilter)&&!"Pago de deuda".equals(t.type))continue;
            if("SMS".equals(accountMovementFilter)&&!"bank_sms".equals(t.source)&&!"bank_message".equals(t.source))continue;
            if(!query.isEmpty()){
                String haystack=(String.valueOf(t.description)+" "+String.valueOf(t.category)+" "+String.valueOf(t.account)+" "+String.valueOf(t.transferToAccount)
                    +" "+money(t.amountCents)).toLowerCase(spanish);
                if(!haystack.contains(query))continue;
            }
            transactionRow(rows,t);if(++shown==6)break;
        }
        count.setText(shown+" "+(shown==1?"registro":"registros"));
        if(shown==0)add(rows,text("No hay movimientos para esta búsqueda.",14,MUTED,false));
    }
    private View bankBadge(String bank){
        FrameLayout badge=new FrameLayout(this);
        String bankName=bank==null?"":bank.toLowerCase(spanish);
        int badgeFill=bankName.contains("atlánt")||bankName.contains("atlant")?0xFF111827:
            bankName.contains("citi")||bankName.contains("davivienda")?Color.WHITE:palette.soft;
        badge.setBackground(shape(badgeFill,0,14));
        int logo=bankLogoResource(bank);
        if(logo!=0){
            ImageView image=new ImageView(this);image.setImageResource(logo);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setContentDescription("Logo de "+bank);
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(dp(38),dp(38),Gravity.CENTER);
            badge.addView(image,lp);
        }else{
            String abbreviation=bank==null||bank.isEmpty()?"B":bank.replace("Banco ","").trim();
            abbreviation=abbreviation.substring(0,Math.min(2,abbreviation.length())).toUpperCase(spanish);
            TextView initials=text(abbreviation,15,palette.secondary,true);initials.setGravity(Gravity.CENTER);
            badge.addView(initials,new FrameLayout.LayoutParams(-1,-1));
        }
        return badge;
    }
    private long accountBalance(Account account){
        return AccountBalances.current(account,transactions,ZoneId.systemDefault());
    }
    private boolean isRegisteredAccount(String name){
        if(name==null)return false;
        for(Account account:accounts)if(account.name.equals(name))return true;
        return false;
    }
    private void accountDetails(Account account){
        LinearLayout sheet=sheetContent();
        LinearLayout top=row();
        top.addView(text("Cuenta bancaria",20,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView edit=detailActionButton("Editar",false,()->{});top.addView(edit);
        TextView delete=detailActionButton("Eliminar",true,()->{});
        LinearLayout.LayoutParams deleteLp=new LinearLayout.LayoutParams(-2,-2);deleteLp.leftMargin=dp(8);
        top.addView(delete,deleteLp);add(sheet,top);gap(sheet,18);
        LinearLayout identity=row();
        identity.addView(bankBadge(account.bank),new LinearLayout.LayoutParams(dp(52),dp(52)));
        LinearLayout labels=column();add(labels,text(account.name,20,WHITE,true));
        add(labels,text(account.bank+" · "+account.type,13,MUTED,false));
        LinearLayout.LayoutParams labelsLp=new LinearLayout.LayoutParams(0,-2,1);labelsLp.leftMargin=dp(12);
        identity.addView(labels,labelsLp);add(sheet,identity);gap(sheet,16);
        LinearLayout info=card(sheet,palette.surfaceLow,BORDER);
        add(info,text("SALDO ACTUAL",11,MUTED,true));gap(info,5);
        add(info,text(money(accountBalance(account)),27,WHITE,true));line(info);
        add(info,text("Saldo inicial · "+money(account.openingBalanceCents),14,WHITE,false));
        int movements=0;for(Transaction t:transactions)if("confirmed".equals(t.status)
            &&(account.name.equals(t.account)||account.name.equals(t.transferToAccount))
            &&!TransactionTypes.isCardPurchase(t.type,t.debtId))movements++;
        gap(info,8);add(info,text(movements+" "+(movements==1?"movimiento registrado":"movimientos registrados"),13,MUTED,false));
        AlertDialog dialog=showBottomSheet(sheet);
        edit.setOnClickListener(v->{dialog.dismiss();editAccount(account);});
        delete.setOnClickListener(v->{dialog.dismiss();confirmDeleteAccount(account);});
    }
    private void editAccount(Account account){
        LinearLayout sheet=sheetContent();add(sheet,text("Editar cuenta",21,WHITE,true));gap(sheet,7);
        add(sheet,text(account.bank+" · Saldo inicial "+money(account.openingBalanceCents),13,MUTED,false));gap(sheet,16);
        EditText name=cardInput(sheet,"NOMBRE","Nombre de la cuenta",false,account.name);
        String[] types={"Ahorro","Corriente"};final int[] selected={"Corriente".equals(account.type)?1:0};
        add(sheet,text("TIPO DE CUENTA",12,MUTED,true));gap(sheet,5);
        LinearLayout typeChoices=row();TextView[] typeButtons=new TextView[types.length];
        for(int i=0;i<types.length;i++){
            final int index=i;
            TextView choice=button(types[i],i==selected[0]?palette.selected:palette.surfaceHigh,
                i==selected[0]?palette.secondary:WHITE,()->{});
            choice.setOnClickListener(v->{
                selected[0]=index;
                for(int j=0;j<typeButtons.length;j++){
                    typeButtons[j].setBackground(shape(j==index?palette.selected:palette.surfaceHigh,0,12));
                    typeButtons[j].setTextColor(j==index?palette.secondary:WHITE);
                }
            });
            typeButtons[i]=choice;
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
            if(i>0)lp.leftMargin=dp(8);typeChoices.addView(choice,lp);
        }
        add(sheet,typeChoices);gap(sheet,18);
        TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,()->{});
        TextView save=button("Guardar",palette.accent,palette.accentText,()->{});
        addActionPair(sheet,cancel,save);
        AlertDialog dialog=showBottomSheet(sheet);cancel.setOnClickListener(v->dialog.dismiss());
        save.setOnClickListener(v->{
            String label=name.getText().toString().trim();
            if(label.isEmpty()){
                Toast.makeText(this,"Escribe un nombre para la cuenta",Toast.LENGTH_SHORT).show();return;
            }
            if(label.equalsIgnoreCase("Efectivo")&&!account.name.equalsIgnoreCase("Efectivo")){
                Toast.makeText(this,"Efectivo ya está reservado como medio de pago",Toast.LENGTH_SHORT).show();return;
            }
            for(Account other:accounts)if(other.id!=account.id&&other.name.equalsIgnoreCase(label)){
                Toast.makeText(this,"Ya existe una cuenta con ese nombre",Toast.LENGTH_SHORT).show();return;
            }
            Account updated=new Account();updated.id=account.id;updated.name=label;updated.bank=account.bank;
            updated.type=types[selected[0]];updated.openingBalanceCents=account.openingBalanceCents;
            save.setEnabled(false);
            model.updateAccount(updated,account.name,(ignored,error)->{
                save.setEnabled(true);
                if(error!=null){Toast.makeText(this,"No se pudo actualizar la cuenta",Toast.LENGTH_LONG).show();return;}
                if(account.name.equals(settings.defaultAccount()))settings.setDefaultAccount(label);
                if(formAccountDebtId==null&&account.name.equals(formAccount))formAccount=label;
                if(account.name.equals(formTransferDestination))formTransferDestination=label;
                dialog.dismiss();render();
            });
        });
    }
    private void confirmDeleteAccount(Account account){
        LinearLayout sheet=sheetContent();add(sheet,text("Eliminar cuenta",21,WHITE,true));gap(sheet,14);
        add(sheet,text("Se eliminará «"+account.name+"» y su saldo inicial. Los movimientos permanecerán en el historial como movimientos de una cuenta eliminada.",14,MUTED,false));gap(sheet,20);
        TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,()->{});
        TextView delete=button("Eliminar",palette.dark?0xFF8F2942:0xFFB8324F,Color.WHITE,()->{});
        addActionPair(sheet,cancel,delete);
        AlertDialog dialog=showBottomSheet(sheet);cancel.setOnClickListener(v->dialog.dismiss());
        delete.setOnClickListener(v->{
            delete.setEnabled(false);
            model.deleteAccount(account,(ignored,error)->{
                delete.setEnabled(true);
                if(error!=null){Toast.makeText(this,"No se pudo eliminar la cuenta",Toast.LENGTH_LONG).show();return;}
                if(account.name.equals(settings.defaultAccount()))settings.setDefaultAccount("Efectivo");
                if(formAccountDebtId==null&&account.name.equals(formAccount))formAccount="Efectivo";
                if(account.name.equals(formTransferDestination))formTransferDestination=null;
                dialog.dismiss();render();
            });
        });
    }
    private void newAccount(){
        LinearLayout form=column();form.setPadding(dp(18),dp(20),dp(18),dp(18));
        add(form,text("Añadir cuenta bancaria",21,WHITE,true));gap(form,14);
        EditText name=cardInput(form,"NOMBRE","Ej. Cuenta principal",false,null);
        String[] bank={null};choiceDropdown(form,"BANCO",BANK_CHOICES,bank,false);
        String[] types={"Ahorro","Corriente"};final int[] selected={0};
        add(form,text("TIPO DE CUENTA",12,MUTED,true));gap(form,5);
        LinearLayout typeChoices=row();TextView[] typeButtons=new TextView[types.length];
        for(int i=0;i<types.length;i++){
            final int index=i;
            TextView choice=button(types[i],i==0?palette.selected:palette.surfaceHigh,i==0?palette.secondary:WHITE,()->{});
            choice.setOnClickListener(v->{
                selected[0]=index;
                for(int j=0;j<typeButtons.length;j++){
                    typeButtons[j].setBackground(shape(j==index?palette.selected:palette.surfaceHigh,0,12));
                    typeButtons[j].setTextColor(j==index?palette.secondary:WHITE);
                }
            });
            typeButtons[i]=choice;
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);
            if(i>0)lp.leftMargin=dp(8);
            typeChoices.addView(choice,lp);
        }
        add(form,typeChoices);gap(form,12);
        EditText opening=cardInput(form,"SALDO INICIAL","Monto disponible (USD)",true,"0.00");
        TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,()->{});
        TextView save=button("Guardar",palette.accent,palette.accentText,()->{});
        addActionPair(form,cancel,save);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(form).create();
        cancel.setOnClickListener(v->dialog.dismiss());
        save.setOnClickListener(v->{String label=name.getText().toString().trim(),bankName=bank[0]==null?"":bank[0];
            if(label.isEmpty()||bankName.isEmpty()||!validMoney(opening.getText().toString(),false)){
                Toast.makeText(this,"Completa nombre, banco y saldo inicial",Toast.LENGTH_SHORT).show();return;
            }
            if(label.equalsIgnoreCase("Efectivo")){
                Toast.makeText(this,"Efectivo ya está reservado como medio de pago",Toast.LENGTH_SHORT).show();return;
            }
            for(Account existing:accounts)if(existing.name.equalsIgnoreCase(label)){
                Toast.makeText(this,"Ya existe una cuenta con ese nombre",Toast.LENGTH_SHORT).show();return;
            }
            Account account=new Account();account.name=label;account.bank=bankName;account.type=types[selected[0]];
            account.openingBalanceCents=parseAmount(opening.getText().toString());model.add(account);dialog.dismiss();
        });presentDialog(dialog);
    }
    private void movements(){
        homePeriodPicker(content);
        if(selectedExpenseCategory!=null){
            TextView categoryFilter=button("Categoría: "+selectedExpenseCategory+"  ×",palette.surfaceHigh,WHITE,()->{
                selectedExpenseCategory=null;render();
            });
            categoryFilter.setContentDescription("Quitar filtro de categoría: "+selectedExpenseCategory);
            add(content,categoryFilter);gap(content,10);
        }
        EditText search=field("Buscar comercio, categoría, cuenta, nota o monto...",false);
        search.setText(movementSearch);add(content,search);gap(content,10);
        HorizontalScrollView filterScroll=new HorizontalScrollView(this);
        filterScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout filters=row();for(String name:new String[]{"Todos","Gastos","Ingresos","Pagos","SMS"}){
            TextView b=button(name,filter.equals(name)?palette.accent:CARD,filter.equals(name)?palette.accentText:MUTED,()->{
                filter=name;if(!"Gastos".equals(name))selectedExpenseCategory=null;render();
            });
            b.setTextSize(11);b.setPadding(dp(12),dp(7),dp(12),dp(7));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);lp.rightMargin=dp(6);filters.addView(b,lp);
        }filterScroll.addView(filters);add(content,filterScroll);gap(content,8);
        animatedSelector(content,new String[]{"RECENT","AMOUNT_DESC","AMOUNT_ASC"},
            new String[]{"Recientes","Mayor importe","Menor importe"},movementOrder.name(),
            value->{movementOrder=MovementOrder.valueOf(value);render();},40,false);
        gap(content,18);
        List<Transaction> ordered=orderedMovements();
        HashSet<Long> availableDraftIds=new HashSet<>();
        for(Transaction t:ordered)if("draft".equals(t.status))availableDraftIds.add(t.id);
        int pending=availableDraftIds.size();
        selectedDraftIds.retainAll(availableDraftIds);
        if(pending==0){draftSelectionMode=false;selectedDraftIds.clear();}
        LinearLayout drafts=card(content,CARD,BORDER);
        LinearLayout headingRow=row();
        LinearLayout draftToggle=row();
        draftToggle.setMinimumHeight(dp(44));
        TextView draftHeading=text("Transacciones por revisar · "+pending,16,WHITE,true);
        draftToggle.addView(draftHeading,new LinearLayout.LayoutParams(0,-2,1));
        ChevronView draftIndicator=new ChevronView(false);
        draftToggle.addView(draftIndicator,new LinearLayout.LayoutParams(dp(26),dp(36)));
        headingRow.addView(draftToggle,new LinearLayout.LayoutParams(0,-2,1));
        int selectedCount=selectedDraftIds.size();
        if(selectedCount>0){
            boolean allSelected=selectedCount==pending;
            ImageView selectAll=draftAction(R.drawable.ic_select_all_outline,
                allSelected?"Deseleccionar todo":"Seleccionar todo",allSelected,WHITE);
            selectAll.setOnClickListener(v->{
                selectedDraftIds.clear();
                if(!allSelected)selectedDraftIds.addAll(availableDraftIds);
                draftSelectionMode=!allSelected;
                draftsExpanded=true;
                render();
            });
            ImageView deleteDrafts=draftAction(R.drawable.ic_delete_outline,
                "Eliminar transacciones seleccionadas ("+selectedCount+")",false,RED);
            deleteDrafts.setOnClickListener(v->confirmDeleteDrafts());
            addDraftAction(headingRow,selectAll);
            addDraftAction(headingRow,deleteDrafts);
        }
        add(drafts,headingRow);
        draftToggle.setContentDescription(draftHeading.getText());
        bindDisclosure(drafts,draftToggle,draftIndicator,draftsExpanded,expanded->draftsExpanded=expanded,(draftRows,close)->{
            if(pending==0){
                add(draftRows,text("No hay transacciones pendientes de revisión.",14,MUTED,false));
                return;
            }
            if(draftSelectionMode){
                TextView cancel=text("Cancelar selección",12,MUTED,true);
                cancel.setOnClickListener(v->{draftSelectionMode=false;selectedDraftIds.clear();render();});
                add(draftRows,cancel);gap(draftRows,8);
            }
            for(Transaction t:ordered)if("draft".equals(t.status))draftTransactionRow(draftRows,t);
        });
        LinearLayout list=card(content,CARD,BORDER);
        LinearLayout rows=column();add(list,rows);
        Runnable refresh=()->{
            rows.removeAllViews();int count=0;
            String query=movementSearch.trim().toLowerCase(spanish);
            for(Transaction t:ordered){
                if(!"confirmed".equals(t.status)||!inSelectedPeriod(t))continue;
                if("Gastos".equals(filter)&&!TransactionTypes.isExpense(t.type))continue;
                if(selectedExpenseCategory!=null){
                    String category=t.category==null||t.category.trim().isEmpty()?"Otros":t.category.trim();
                    if(!TransactionTypes.isExpense(t.type)||!selectedExpenseCategory.equalsIgnoreCase(category))continue;
                }
                if("Ingresos".equals(filter)&&!"Ingreso".equals(t.type))continue;
                if("Pagos".equals(filter)&&!"Pago de deuda".equals(t.type))continue;
                if("SMS".equals(filter)&&!"bank_sms".equals(t.source)&&!"bank_message".equals(t.source))continue;
                if(!query.isEmpty()){
                    String haystack=(String.valueOf(t.description)+" "+String.valueOf(t.category)+" "+String.valueOf(t.account)+" "+String.valueOf(t.transferToAccount)
                        +" "+String.valueOf(t.note)+" "+money(t.amountCents)).toLowerCase(spanish);
                    if(!haystack.contains(query))continue;
                }
                transactionRow(rows,t);count++;
            }
            if(count==0)add(rows,text("No hay movimientos para este período y filtro.",14,MUTED,false));
        };
        refresh.run();
        search.addTextChangedListener(new TextWatcher(){
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count){movementSearch=s.toString();refresh.run();}
            @Override public void afterTextChanged(Editable s){}
        });
    }
    private List<Transaction> orderedMovements(){
        if(movementOrder==MovementOrder.RECENT)return transactions;
        List<Transaction> sorted=new ArrayList<>(transactions);
        java.util.Comparator<Transaction> byAmount=java.util.Comparator.comparingLong(t->t.amountCents);
        if(movementOrder==MovementOrder.AMOUNT_DESC)byAmount=byAmount.reversed();
        sorted.sort(byAmount);
        return sorted;
    }
    private ImageView draftAction(int icon,String description,boolean active,int color){
        ImageView action=new ImageView(this);
        action.setImageResource(icon);
        action.setScaleType(ImageView.ScaleType.CENTER);
        action.setContentDescription(description);
        action.setTooltipText(description);
        action.setBackground(shape(active?palette.accent:palette.surfaceHigh,0,10));
        action.setColorFilter(active?palette.accentText:color);
        return action;
    }
    private void addDraftAction(LinearLayout row,ImageView action){
        LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(dp(44),dp(44));
        params.setMarginStart(dp(6));
        row.addView(action,params);
    }
    private void draftTransactionRow(LinearLayout parent,Transaction t){
        LinearLayout row=row();
        boolean income="Ingreso".equals(t.type);
        row.addView(new TrendIconView(this,income,income?GREEN:RED),new LinearLayout.LayoutParams(dp(34),dp(34)));
        LinearLayout detail=column();add(detail,text(t.description,15,WHITE,true));
        LocalDate date=Instant.ofEpochMilli(t.occurredAt).atZone(ZoneId.systemDefault()).toLocalDate();
        add(detail,text(t.category+" • "+date.format(DateTimeFormatter.ofPattern("dd MMM",spanish)),12,MUTED,false));
        row.addView(detail,new LinearLayout.LayoutParams(0,-2,1));
        row.addView(text((income?"+":"−")+money(t.amountCents),15,income?GREEN:RED,true));
        if(draftSelectionMode){
            boolean checked=selectedDraftIds.contains(t.id);
            TextView check=text(checked?"✓":"",14,checked?palette.accentText:WHITE,true);
            check.setGravity(Gravity.CENTER);check.setContentDescription(checked?"Seleccionada":"Sin seleccionar");
            check.setBackground(shape(checked?palette.accent:palette.surfaceLow,checked?0:BORDER,6));
            LinearLayout.LayoutParams checkLp=new LinearLayout.LayoutParams(dp(24),dp(24));checkLp.leftMargin=dp(8);
            row.addView(check,checkLp);
        }
        row.setOnLongClickListener(v->{
            draftSelectionMode=true;draftsExpanded=true;selectedDraftIds.add(t.id);render();return true;
        });
        row.setOnClickListener(v->{
            if(draftSelectionMode){
                if(!selectedDraftIds.add(t.id))selectedDraftIds.remove(t.id);
                draftSelectionMode=!selectedDraftIds.isEmpty();
                render();
            }else reviewDraft(t);
        });
        add(parent,row);line(parent);
    }
    private void confirmDeleteDrafts(){
        if(selectedDraftIds.isEmpty()){
            Toast.makeText(this,"Mantén presionada una transacción para seleccionarla",Toast.LENGTH_SHORT).show();return;
        }
        List<Long> idsToDelete=new ArrayList<>(selectedDraftIds);
        int count=idsToDelete.size();
        showDialog(titledDialog("Eliminar transacciones por revisar")
            .setMessage("¿Eliminar "+count+(count==1?" transacción seleccionada?":" transacciones seleccionadas?")+
                " Esta acción no se puede deshacer.")
            .setNegativeButton("Cancelar",null)
            .setPositiveButton("Eliminar",(dialog,which)->model.deleteDrafts(idsToDelete,(deleted,error)->{
                if(error!=null){Toast.makeText(this,"No se pudieron eliminar las transacciones",Toast.LENGTH_LONG).show();return;}
                selectedDraftIds.clear();draftSelectionMode=false;render();
                Toast.makeText(this,deleted+" transacciones eliminadas",Toast.LENGTH_SHORT).show();
            })));
    }
    private void transactionDetails(Transaction t){
        if("draft".equals(t.status)){reviewDraft(t);return;}
        LinearLayout form=column();form.setPadding(dp(18),dp(20),dp(18),dp(18));
        LinearLayout heading=row();
        heading.addView(text(t.description,21,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView edit=detailActionButton("Editar",false,()->{});heading.addView(edit);
        if("Descuento de tarjeta".equals(t.type))edit.setVisibility(View.GONE);
        TextView delete=detailActionButton("Eliminar",true,()->{});
        LinearLayout.LayoutParams deleteLp=new LinearLayout.LayoutParams(-2,-2);deleteLp.leftMargin=dp(8);
        heading.addView(delete,deleteLp);add(form,heading);gap(form,18);
        transactionDetailRow(form,"TIPO",t.type);
        if("Tasa 0%".equals(t.type)&&t.installmentMonths>0){
            transactionDetailRow(form,"PLAZO",t.installmentMonths+" meses");
            transactionDetailRow(form,"CUOTA MENSUAL APROXIMADA",money((t.amountCents+t.installmentMonths-1)/t.installmentMonths));
        }
        transactionDetailRow(form,"CATEGORÍA",t.category);
        transactionDetailRow(form,"CUENTA",t.account);
        if("Transferencia".equals(t.type)&&t.transferToAccount!=null)transactionDetailRow(form,"CUENTA DE DESTINO",t.transferToAccount);
        if(t.note!=null&&!t.note.trim().isEmpty())transactionDetailRow(form,"NOTA ADICIONAL",t.note);
        LocalDate date=Instant.ofEpochMilli(t.occurredAt).atZone(ZoneId.systemDefault()).toLocalDate();
        transactionDetailRow(form,"FECHA",date.format(DateTimeFormatter.ofPattern("d 'de' MMMM yyyy",spanish)));
        add(form,text(t.applyLegalDeductions?"IMPORTE BRUTO":"IMPORTE",12,MUTED,true));gap(form,5);
        add(form,text(money(t.amountCents),23,WHITE,true));
        if(t.applyLegalDeductions){
            gap(form,12);
            add(form,text("Los descuentos de ley se calculan sobre el salario acumulado del mes.",13,MUTED,false));
        }
        gap(form,22);
        TextView close=button("Cerrar",palette.surfaceHigh,WHITE,()->{});
        compactAction(close);
        add(form,close);
        ScrollView scroller=new ScrollView(this);scroller.setVerticalScrollBarEnabled(false);
        scroller.setHorizontalScrollBarEnabled(false);scroller.addView(form);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(scroller).create();
        close.setOnClickListener(v->dialog.dismiss());
        edit.setOnClickListener(v->{dialog.dismiss();editTransaction(t);});
        delete.setOnClickListener(v->{dialog.dismiss();confirmDeleteTransaction(t);});
        presentDialog(dialog);
    }
    private void editTransaction(Transaction original){
        LinearLayout sheet=sheetContent();add(sheet,text("Editar movimiento",21,WHITE,true));gap(sheet,16);
        EditText amount=cardInput(sheet,"IMPORTE","0.00",true,
            String.format(Locale.US,"%.2f",original.amountCents/100.0),true);
        EditText description=cardInput(sheet,"COMERCIO O CONCEPTO","Concepto",false,original.description,true);
        String[] type={original.type},category={original.category==null?"Otros":original.category};
        int[] installmentMonths={original.installmentMonths>0?original.installmentMonths:6};
        String[] account={original.account==null?"Efectivo":original.account};
        String[] destination={original.transferToAccount};
        Long[] debtId={original.debtId};
        TextView typeChoice=button(type[0]+"  ⌄",palette.surfaceHigh,WHITE,()->{});
        TextView categoryChoice=button(category[0]+"  ⌄",palette.surfaceHigh,WHITE,()->{});
        TextView accountChoice=button(account[0]+"  ⌄",palette.surfaceHigh,WHITE,()->{});
        TextView destinationChoice=button((destination[0]==null?"Seleccionar cuenta":destination[0])+"  ⌄",palette.surfaceHigh,WHITE,()->{});
        TextView debtChoice=button("Seleccionar deuda  ⌄",palette.surfaceHigh,WHITE,()->{});
        TextView installmentChoice=button(installmentMonths[0]+" meses  ⌄",palette.surfaceHigh,WHITE,()->{});
        if(debtId[0]!=null)for(Debt d:debts)if(d.id==debtId[0])debtChoice.setText(debtLabel(d)+"  ⌄");
        debtChoice.setVisibility("Pago de deuda".equals(type[0])?View.VISIBLE:View.GONE);
        add(sheet,cardFieldLabel("TIPO",true));gap(sheet,5);add(sheet,typeChoice);gap(sheet,10);
        TextView categoryLabel=cardFieldLabel("CATEGORÍA",false);
        add(sheet,categoryLabel);gap(sheet,5);add(sheet,categoryChoice);gap(sheet,10);
        categoryLabel.setVisibility("Transferencia".equals(type[0])?View.GONE:View.VISIBLE);
        categoryChoice.setVisibility("Transferencia".equals(type[0])?View.GONE:View.VISIBLE);
        TextView installmentLabel=cardFieldLabel("PLAZO A TASA 0%",false);
        add(sheet,installmentLabel);gap(sheet,5);add(sheet,installmentChoice);gap(sheet,10);
        installmentLabel.setVisibility("Tasa 0%".equals(type[0])?View.VISIBLE:View.GONE);
        installmentChoice.setVisibility("Tasa 0%".equals(type[0])?View.VISIBLE:View.GONE);
        add(sheet,cardFieldLabel("CUENTA DE ORIGEN / DESTINO",false));gap(sheet,5);add(sheet,accountChoice);gap(sheet,10);
        TextView destinationLabel=cardFieldLabel("CUENTA DE DESTINO",true);
        add(sheet,destinationLabel);gap(sheet,5);add(sheet,destinationChoice);gap(sheet,10);
        destinationLabel.setVisibility("Transferencia".equals(type[0])?View.VISIBLE:View.GONE);
        destinationChoice.setVisibility("Transferencia".equals(type[0])?View.VISIBLE:View.GONE);
        add(sheet,debtChoice);gap(sheet,10);
        typeChoice.setOnClickListener(v->showDialog(titledDialog("Tipo de movimiento").setItems(
            new String[]{"Gasto","Ingreso","Pago de deuda","Tasa 0%","Transferencia"},(d,w)->{
                type[0]=new String[]{"Gasto","Ingreso","Pago de deuda","Tasa 0%","Transferencia"}[w];
                category[0]="Ingreso".equals(type[0])?"Otro ingreso":"Pago de deuda".equals(type[0])?"Pago de deudas":
                    "Transferencia".equals(type[0])?"Transferencia":settings.defaultExpenseCategory();
                account[0]="Tasa 0%".equals(type[0])?"Seleccionar tarjeta":
                    "Transferencia".equals(type[0])&&!accounts.isEmpty()?accounts.get(0).name:"Efectivo";debtId[0]=null;
                destination[0]=null;
                typeChoice.setText(type[0]+"  ⌄");categoryChoice.setText(category[0]+"  ⌄");
                accountChoice.setText(account[0]+"  ⌄");debtChoice.setText("Seleccionar deuda  ⌄");
                debtChoice.setVisibility("Pago de deuda".equals(type[0])?View.VISIBLE:View.GONE);
                installmentLabel.setVisibility("Tasa 0%".equals(type[0])?View.VISIBLE:View.GONE);
                installmentChoice.setVisibility("Tasa 0%".equals(type[0])?View.VISIBLE:View.GONE);
                categoryLabel.setVisibility("Transferencia".equals(type[0])?View.GONE:View.VISIBLE);
                categoryChoice.setVisibility("Transferencia".equals(type[0])?View.GONE:View.VISIBLE);
                destinationLabel.setVisibility("Transferencia".equals(type[0])?View.VISIBLE:View.GONE);
                destinationChoice.setVisibility("Transferencia".equals(type[0])?View.VISIBLE:View.GONE);
                destinationChoice.setText("Seleccionar cuenta  ⌄");
            })));
        installmentChoice.setOnClickListener(v->{String[] choices={"2 meses","3 meses","6 meses","12 meses","18 meses","24 meses","36 meses"};
            int[] months={2,3,6,12,18,24,36};
            showDialog(titledDialog("Plazo a tasa 0%").setItems(choices,(d,w)->{
                installmentMonths[0]=months[w];installmentChoice.setText(choices[w]+"  ⌄");
            }));
        });
        categoryChoice.setOnClickListener(v->{
            String[] options="Ingreso".equals(type[0])?new String[]{"Salario","Bono","Otro ingreso"}:
                "Pago de deuda".equals(type[0])?new String[]{"Pago de deudas"}:AppSettings.CATEGORIES;
            if(TransactionTypes.isExpense(type[0])){
                showExpenseCategoryPicker("Categoría",selected->{
                    category[0]=selected;categoryChoice.setText(selected+"  ⌄");
                });
            }else showDialog(titledDialog("Categoría").setItems(options,(d,w)->{
                category[0]=options[w];categoryChoice.setText(category[0]+"  ⌄");
            }));
        });
        accountChoice.setOnClickListener(v->{
            ArrayList<String> labels=new ArrayList<>(),values=new ArrayList<>();
            ArrayList<Long> linkedCards=new ArrayList<>();
            if(!"Tasa 0%".equals(type[0])){
                if(!"Transferencia".equals(type[0])){labels.add("Efectivo");values.add("Efectivo");linkedCards.add(null);}
                for(Account item:accounts){labels.add("Cuenta · "+item.name+" · "+item.bank);values.add(item.name);linkedCards.add(null);}
            }
            if(TransactionTypes.isExpense(type[0]))for(Debt item:debts)if("Tarjeta".equals(item.kind)){
                labels.add("Tarjeta · "+debtLabel(item));values.add(debtLabel(item));linkedCards.add(item.id);
            }
            showDialog(titledDialog("Cuenta o tarjeta").setItems(labels.toArray(new String[0]),(d,w)->{
                account[0]=values.get(w);accountChoice.setText(labels.get(w)+"  ⌄");
                if(TransactionTypes.isExpense(type[0]))debtId[0]=linkedCards.get(w);
            }));
        });
        destinationChoice.setOnClickListener(v->{
            ArrayList<String> choices=new ArrayList<>();
            for(Account item:accounts)if(!item.name.equals(account[0]))choices.add(item.name);
            if(choices.isEmpty()){Toast.makeText(this,"Registra dos cuentas para transferir",Toast.LENGTH_SHORT).show();return;}
            showDialog(titledDialog("Cuenta de destino").setItems(choices.toArray(new String[0]),(d,w)->{
                destination[0]=choices.get(w);destinationChoice.setText(destination[0]+"  ⌄");
            }));
        });
        debtChoice.setOnClickListener(v->{
            ArrayList<Debt> choices=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();
            for(Debt item:debts){choices.add(item);labels.add(debtLabel(item));}
            showDialog(titledDialog("Deuda").setItems(labels.toArray(new String[0]),(d,w)->{
                debtId[0]=choices.get(w).id;debtChoice.setText(labels.get(w)+"  ⌄");
            }));
        });
        LocalDate[] date={Instant.ofEpochMilli(original.occurredAt).atZone(ZoneId.systemDefault()).toLocalDate()};
        add(sheet,cardFieldLabel("FECHA",true));gap(sheet,5);
        TextView dateChoice=button(date[0].format(DateTimeFormatter.ofPattern("dd MMMM yyyy",spanish))+"  ⌄",
            palette.surfaceHigh,WHITE,()->{});
        dateChoice.setOnClickListener(v->chooseHomeRangeDate("Fecha del movimiento",date[0],selected->{
            date[0]=selected;dateChoice.setText(selected.format(DateTimeFormatter.ofPattern("dd MMMM yyyy",spanish))+"  ⌄");
        }));add(sheet,dateChoice);gap(sheet,10);
        EditText note=cardInput(sheet,"NOTA ADICIONAL","Añade un detalle opcional",false,original.note);
        TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,()->{});
        TextView save=button("Guardar",palette.accent,palette.accentText,()->{});
        addActionPair(sheet,cancel,save);
        AlertDialog dialog=showBottomSheet(sheet);cancel.setOnClickListener(v->dialog.dismiss());
        save.setOnClickListener(v->{
            long cents=parseAmount(amount.getText().toString());String label=description.getText().toString().trim();
            boolean detachedZero="Tasa 0%".equals(type[0])&&"Tasa 0%".equals(original.type)&&original.debtId==null;
            if(cents<=0||label.isEmpty()||("Pago de deuda".equals(type[0])&&debtId[0]==null)
                ||("Tasa 0%".equals(type[0])&&debtId[0]==null&&!detachedZero)
                ||("Transferencia".equals(type[0])&&(!isRegisteredAccount(account[0])||!isRegisteredAccount(destination[0])
                    ||account[0].equals(destination[0])))){
                Toast.makeText(this,"Completa importe, concepto y deuda si corresponde",Toast.LENGTH_SHORT).show();return;
            }
            Transaction changed=new Transaction();changed.id=original.id;
            changed.occurredAt=date[0].equals(Instant.ofEpochMilli(original.occurredAt).atZone(ZoneId.systemDefault()).toLocalDate())
                ?original.occurredAt:date[0].atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            changed.amountCents=cents;changed.description=label;changed.type=type[0];changed.category=category[0];
            changed.account=account[0];changed.note=note.getText().toString().trim();changed.status=original.status;
            changed.transferToAccount="Transferencia".equals(type[0])?destination[0]:null;
            changed.source=original.source;changed.sourceKey=original.sourceKey;
            changed.debtId="Ingreso".equals(type[0])||"Transferencia".equals(type[0])?null:debtId[0];
            changed.installmentMonths="Tasa 0%".equals(type[0])?installmentMonths[0]:0;
            changed.applyLegalDeductions="Ingreso".equals(type[0])&&"Salario".equals(category[0])&&original.applyLegalDeductions;
            save.setEnabled(false);
            model.editTransaction(changed,(ignored,error)->{
                save.setEnabled(true);
                if(error!=null){Toast.makeText(this,error.getMessage()==null?"No se pudo editar el movimiento":error.getMessage(),Toast.LENGTH_LONG).show();return;}
                dialog.dismiss();render();
            });
        });
    }
    private void transactionDetailRow(LinearLayout parent,String label,String value){
        add(parent,text(label,12,MUTED,true));gap(parent,5);
        add(parent,text(value==null?"—":value,15,WHITE,false));gap(parent,13);
    }
    private void confirmDeleteTransaction(Transaction t){
        LinearLayout form=column();form.setPadding(dp(18),dp(20),dp(18),dp(18));
        add(form,text("Eliminar movimiento",21,WHITE,true));gap(form,14);
        add(form,text("¿Eliminar «"+t.description+"»? Esta acción no se puede deshacer.",15,MUTED,false));gap(form,22);
        TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,()->{});
        TextView delete=button("Eliminar",palette.dark?0xFF8F2942:0xFFB8324F,Color.WHITE,()->{});
        addActionPair(form,cancel,delete);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(form).create();
        cancel.setOnClickListener(v->dialog.dismiss());
        delete.setOnClickListener(v->{model.delete(t);dialog.dismiss();});
        presentDialog(dialog);
    }
    private void reviewDraft(Transaction t){
        LinearLayout form=column();form.setPadding(dp(24),0,dp(24),dp(8));
        EditText description=field("Comercio o concepto",false),amount=field("Importe USD",true);
        description.setText(t.description);amount.setText(String.format(Locale.US,"%.2f",t.amountCents/100.0));
        ArrayList<String> accountOptions=new ArrayList<>(),accountValues=new ArrayList<>();
        ArrayList<Long> cardIds=new ArrayList<>();
        for(Account item:accounts){
            accountOptions.add("Cuenta · "+item.name+" · "+item.bank);
            accountValues.add(item.name);cardIds.add(null);
        }
        for(Debt item:debts)if(!"Ingreso".equals(t.type)&&"Tarjeta".equals(item.kind)){
            accountOptions.add("Tarjeta · "+debtLabel(item)+" · "+item.bank);
            accountValues.add(debtLabel(item));cardIds.add(item.id);
        }
        int[] selectedAccount={-1};
        for(int i=0;i<accountValues.size();i++)if(accountValues.get(i).equals(t.account)
            &&(t.debtId==null?cardIds.get(i)==null:t.debtId.equals(cardIds.get(i)))){selectedAccount[0]=i;break;}
        TextView account=button(selectedAccount[0]<0?"Cuenta o tarjeta  ⌄":accountOptions.get(selectedAccount[0])+"  ⌄",
            palette.surfaceHigh,WHITE,()->{});
        account.setOnClickListener(v->{
            if(accountOptions.isEmpty()){
                Toast.makeText(this,"Registra una cuenta o tarjeta para confirmar el movimiento",Toast.LENGTH_LONG).show();return;
            }
            showDialog(titledDialog("Cuenta o tarjeta").setItems(accountOptions.toArray(new String[0]),(d,w)->{
                selectedAccount[0]=w;account.setText(accountOptions.get(w)+"  ⌄");
            }));
        });
        String[] chosen={t.category==null?("Ingreso".equals(t.type)?"Otro ingreso":"Otros"):t.category};
        TextView category=button("Categoría: "+chosen[0]+"  ⌄",palette.surfaceHigh,WHITE,()->{});
        String[] categories="Ingreso".equals(t.type)?new String[]{"Salario","Bono","Otro ingreso"}:AppSettings.CATEGORIES;
        category.setOnClickListener(v->{
            if("Ingreso".equals(t.type))showDialog(titledDialog("Categoría").setItems(categories,(d,w)->{
                chosen[0]=categories[w];category.setText("Categoría: "+chosen[0]+"  ⌄");
            }));
            else showExpenseCategoryPicker("Categoría",selected->{
                chosen[0]=selected;category.setText("Categoría: "+selected+"  ⌄");
            });
        });
        add(form,description);gap(form,8);add(form,amount);gap(form,8);add(form,category);gap(form,8);add(form,account);
        boolean[] ownTransfer={false};
        int[] transferOrigin={-1},transferDestination={-1};
        for(int i=0;i<accounts.size();i++)if(accounts.get(i).name.equals(t.account)){
            if("Ingreso".equals(t.type))transferDestination[0]=i;else transferOrigin[0]=i;
        }
        TextView transferMode=button("Transferencia entre mis cuentas: No",palette.surfaceHigh,WHITE,()->{});
        TextView originChoice=button((transferOrigin[0]<0?"Cuenta de origen":accounts.get(transferOrigin[0]).name)+"  ⌄",palette.surfaceHigh,WHITE,()->{});
        TextView destinationChoice=button((transferDestination[0]<0?"Cuenta de destino":accounts.get(transferDestination[0]).name)+"  ⌄",palette.surfaceHigh,WHITE,()->{});
        add(form,transferMode);gap(form,8);add(form,originChoice);gap(form,8);add(form,destinationChoice);
        originChoice.setVisibility(View.GONE);destinationChoice.setVisibility(View.GONE);
        transferMode.setOnClickListener(v->{
            if(!ownTransfer[0]&&accounts.size()<2){Toast.makeText(this,"Registra dos cuentas para clasificar esta transferencia",Toast.LENGTH_LONG).show();return;}
            ownTransfer[0]=!ownTransfer[0];
            transferMode.setText("Transferencia entre mis cuentas: "+(ownTransfer[0]?"Sí":"No"));
            category.setVisibility(ownTransfer[0]?View.GONE:View.VISIBLE);
            account.setVisibility(ownTransfer[0]?View.GONE:View.VISIBLE);
            originChoice.setVisibility(ownTransfer[0]?View.VISIBLE:View.GONE);
            destinationChoice.setVisibility(ownTransfer[0]?View.VISIBLE:View.GONE);
        });
        originChoice.setOnClickListener(v->{
            String[] options=new String[accounts.size()];for(int i=0;i<accounts.size();i++)options[i]=accounts.get(i).name;
            showDialog(titledDialog("Cuenta de origen").setItems(options,(d,w)->{
                transferOrigin[0]=w;originChoice.setText(options[w]+"  ⌄");
            }));
        });
        destinationChoice.setOnClickListener(v->{
            String[] options=new String[accounts.size()];for(int i=0;i<accounts.size();i++)options[i]=accounts.get(i).name;
            showDialog(titledDialog("Cuenta de destino").setItems(options,(d,w)->{
                transferDestination[0]=w;destinationChoice.setText(options[w]+"  ⌄");
            }));
        });
        ScrollView reviewScroll=new ScrollView(this);reviewScroll.setFillViewport(false);
        reviewScroll.setVerticalScrollBarEnabled(false);reviewScroll.addView(form);
        AlertDialog dialog=titledDialog("Ingreso".equals(t.type)?"Revisar abono":"Revisar transacción").setView(reviewScroll).setNegativeButton("Cerrar",null)
            .setNeutralButton("Descartar",(d,w)->model.delete(t)).setPositiveButton("Confirmar",null).create();
        dialog.setOnShowListener(ignored->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            long cents=parseAmount(amount.getText().toString());String label=description.getText().toString().trim();
            if(cents<=0||label.isEmpty()||(!ownTransfer[0]&&selectedAccount[0]<0)){
                Toast.makeText(this,"Completa concepto, importe y cuenta",Toast.LENGTH_SHORT).show();return;
            }
            if(ownTransfer[0]&&(transferOrigin[0]<0||transferDestination[0]<0||transferOrigin[0]==transferDestination[0])){
                Toast.makeText(this,"Selecciona dos cuentas distintas",Toast.LENGTH_SHORT).show();return;
            }
            Transaction reviewed=new Transaction();reviewed.id=t.id;reviewed.occurredAt=t.occurredAt;
            reviewed.amountCents=cents;reviewed.description=label;reviewed.category=ownTransfer[0]?"Transferencia":chosen[0];
            reviewed.account=ownTransfer[0]?accounts.get(transferOrigin[0]).name:accountValues.get(selectedAccount[0]);
            reviewed.transferToAccount=ownTransfer[0]?accounts.get(transferDestination[0]).name:null;
            reviewed.debtId=ownTransfer[0]?null:"Ingreso".equals(t.type)?null:cardIds.get(selectedAccount[0]);
            reviewed.type=ownTransfer[0]?"Transferencia":t.type;reviewed.source=t.source;reviewed.sourceKey=t.sourceKey;
            reviewed.status="confirmed";
            model.confirmBankDraft(reviewed,(saved,error)->{
                if(error!=null||!Boolean.TRUE.equals(saved)){
                    Toast.makeText(this,error==null?"La transacción ya fue revisada":"No se pudo confirmar la transacción",Toast.LENGTH_LONG).show();return;
                }
                dialog.dismiss();
            });
        }));
        presentDialog(dialog);
    }
    private void debtScreen(){
        long used=0,limit=0;
        for(Debt d:debts)if("Tarjeta".equals(d.kind)){
            used+=Math.max(0,d.openingBalanceCents);
            limit+=Math.max(0,d.limitOrOriginalCents);
        }
        long available=Math.max(0,limit-used);
        LinearLayout summary=card(content,CARD,BORDER);
        LinearLayout creditTotals=row();
        LinearLayout availableBox=column();add(availableBox,text("Crédito disponible",13,MUTED,false));gap(availableBox,5);
        add(availableBox,text(moneyCompact(available),24,WHITE,true));
        creditTotals.addView(availableBox,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout usedBox=column();usedBox.setGravity(Gravity.RIGHT);
        add(usedBox,text("Deuda / usado",13,MUTED,false));gap(usedBox,5);
        add(usedBox,text(moneyCompact(used),24,WHITE,true));
        creditTotals.addView(usedBox,new LinearLayout.LayoutParams(0,-2,1));
        add(summary,creditTotals);gap(summary,17);
        summary.addView(utilizationBar(used,limit),new LinearLayout.LayoutParams(-1,dp(6)));
        gap(summary,10);
        LinearLayout creditFoot=row();
        creditFoot.addView(text("Usado "+moneyCompact(used),12,MUTED,false),new LinearLayout.LayoutParams(0,-2,1));
        creditFoot.addView(text("Límite "+moneyCompact(limit),12,MUTED,false));
        add(summary,creditFoot);
        sectionHeading("Tarjetas de crédito","Toca para ver el detalle",content);
        int cardCount=0;for(Debt d:debts)if(d.kind.equals("Tarjeta")){debtCard(d);cardCount++;}
        if(cardCount==0)emptyDebt("Aún no hay tarjetas registradas.");
        add(content,button("+ Añadir tarjeta",palette.surfaceHigh,WHITE,()->newCard()));gap(content,20);
        sectionHeading("Préstamos personales",null,content);
        int loanCount=0;for(Debt d:debts)if(d.kind.equals("Préstamo")){debtCard(d);loanCount++;}
        if(loanCount==0)emptyDebt("Aún no hay préstamos registrados.");
        add(content,button("+ Añadir préstamo",palette.surfaceHigh,WHITE,()->loanEditor(null)));gap(content,18);
        debtStrategies();
    }
    private void emptyDebt(String value){LinearLayout c=card(content,CARD,BORDER);add(c,text(value,14,MUTED,false));}
    private void debtCard(Debt d){
        LinearLayout c=card(content,CARD,BORDER);
        if(d.kind.equals("Tarjeta")){
            c.setPadding(dp(14),dp(14),dp(14),dp(14));
            c.setBackground(shape(CARD,palette.heroBorder,20));
            LinearLayout summary=row();LinearLayout imageBox=column();cardFace(imageBox,d,80);
            summary.addView(imageBox,new LinearLayout.LayoutParams(dp(126),dp(80)));
            LinearLayout figures=column();
            add(figures,text("SALDO UTILIZADO",10,MUTED,true));gap(figures,3);
            add(figures,text(money(d.openingBalanceCents),15,RED,true));gap(figures,6);
            add(figures,text("COMPROMETIDO A PAGAR",10,MUTED,true));gap(figures,3);
            add(figures,text(money(d.committedPaymentCents),14,WHITE,true));gap(figures,6);
            add(figures,text("INTERÉS ANUAL",10,MUTED,true));gap(figures,3);
            add(figures,text(percent(d.annualInterestRateBps),14,WHITE,true));
            LinearLayout.LayoutParams fp=new LinearLayout.LayoutParams(0,-2,1);fp.leftMargin=dp(14);summary.addView(figures,fp);
            add(c,summary);
            if(d.cutDay>0){
                line(c);LocalDate today=LocalDate.now();
                CardBilling.Cycle cycle=CardBilling.nextCycle(d.cutDay,today,d.paymentDueDate);
                String cut=CardBilling.nextCutDate(d.cutDay,today)
                    .format(DateTimeFormatter.ofPattern("d MMM yyyy",spanish));
                String due=cycle.dueDate.format(DateTimeFormatter.ofPattern("d MMM yyyy",spanish));
                LinearLayout dates=row();
                dates.addView(text("Corte: "+cut,11,MUTED,false),new LinearLayout.LayoutParams(0,-2,1));
                dates.addView(text((cycle.estimated?"Pago estimado: ":"Pago límite: ")+due,11,palette.secondary,true));
                add(c,dates);
            }
            c.setContentDescription(debtLabel(d)+", saldo "+money(d.openingBalanceCents)
                +", comprometido "+money(d.committedPaymentCents)+", interés anual "+percent(d.annualInterestRateBps));
            c.setOnClickListener(v->cardDetails(d));
            return;
        }
        LinearLayout top=row();top.addView(text(d.name,18,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        top.addView(detailActionButton("Editar",false,()->loanEditor(d)));add(c,top);
        add(c,text(d.bank==null?"":d.bank,13,MUTED,false));
        gap(c,14);
        add(c,text("Saldo restante",13,MUTED,false));gap(c,4);
        add(c,text(money(d.openingBalanceCents),25,WHITE,true));gap(c,10);
        add(c,text("Monto original: "+money(d.limitOrOriginalCents),13,MUTED,false));
        if(d.termMonths>0)add(c,text("Plazo: "+d.termMonths+" meses · Interés anual: "+percent(d.annualInterestRateBps),13,MUTED,false));
        if(d.monthlyPaymentCents>0)add(c,text("Pago mensual: "+money(d.monthlyPaymentCents),13,MUTED,false));gap(c,16);
        add(c,button("Registrar cuota",WHITE,BG,()->{formType="Pago de deuda";formDebtId=d.id;navigate("add");}));
    }
    private void cardDetails(Debt d){
        LinearLayout sheet=sheetContent();
        LinearLayout top=row();top.addView(text(debtLabel(d),21,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView edit=detailActionButton("Editar",false,()->{});top.addView(edit);
        TextView delete=detailActionButton("Eliminar",true,()->{});LinearLayout.LayoutParams dl=new LinearLayout.LayoutParams(-2,-2);dl.leftMargin=dp(8);top.addView(delete,dl);
        add(sheet,top);gap(sheet,4);add(sheet,text(d.bank+" · "+d.cardType+" · "+d.cardNetwork,13,MUTED,false));
        if(d.loyaltyProgram!=null&&!CardPrograms.NONE.equals(d.loyaltyProgram))
            add(sheet,text("Programa: "+CardPrograms.canonicalProgram(d.loyaltyProgram),13,palette.secondary,true));
        gap(sheet,18);
        LinearLayout art=column();sheet.addView(art,new LinearLayout.LayoutParams(dp(196),-2));
        cardFace(art,d,122);gap(sheet,16);
        long used=Math.max(0,d.openingBalanceCents),limit=Math.max(0,d.limitOrOriginalCents);
        CardInstallments.Summary installments=CardInstallments.forCard(d,transactions,ZoneId.systemDefault());
        long available=Math.max(0,limit-used);
        LinearLayout summary=card(sheet,palette.surfaceLow,BORDER);
        summary.setPadding(dp(14),dp(13),dp(14),dp(13));
        LinearLayout balances=row();
        LinearLayout usedColumn=column();add(usedColumn,text("SALDO UTILIZADO",10,MUTED,true));
        add(usedColumn,text(money(used),19,WHITE,true));
        balances.addView(usedColumn,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout availableColumn=column();availableColumn.setGravity(Gravity.RIGHT);
        add(availableColumn,text("DISPONIBLE",10,MUTED,true));
        add(availableColumn,text(money(available),15,GREEN,true));
        balances.addView(availableColumn);add(summary,balances);gap(summary,10);
        summary.addView(utilizationBar(used,limit),new LinearLayout.LayoutParams(-1,dp(6)));
        gap(summary,7);
        LinearLayout progressLabels=row();
        String ratio=String.format(Locale.US,"%.1f%% utilizado",limit==0?0:used*100.0/limit);
        progressLabels.addView(text(ratio,11,MUTED,false),new LinearLayout.LayoutParams(0,-2,1));
        progressLabels.addView(text("Límite "+money(limit),11,MUTED,false));add(summary,progressLabels);
        if(d.cutDay>0){
            LocalDate today=LocalDate.now();CardBilling.Cycle cycle=CardBilling.nextCycle(d.cutDay,today,d.paymentDueDate);
            DateTimeFormatter dateFormat=DateTimeFormatter.ofPattern("d MMM yyyy",spanish);
            LinearLayout dates=row();dates.setGravity(Gravity.TOP);
            LinearLayout cut=cardDateBox("Corte · Día "+d.cutDay,
                CardBilling.nextCutDate(d.cutDay,today).format(dateFormat),
                daysUntil(CardBilling.nextCutDate(d.cutDay,today),today),false);
            dates.addView(cut,new LinearLayout.LayoutParams(0,-2,1));
            LinearLayout due=cardDateBox(cycle.estimated?"Pago estimado":"Pago límite",cycle.dueDate.format(dateFormat),
                daysUntil(cycle.dueDate,today),true);
            LinearLayout.LayoutParams dueLp=new LinearLayout.LayoutParams(0,-2,1);dueLp.leftMargin=dp(10);
            dates.addView(due,dueLp);add(sheet,dates);gap(sheet,16);
        }else{add(sheet,text("Configura el día de corte para calcular el pago límite.",13,MUTED,false));gap(sheet,16);}
        LinearLayout info=card(sheet,CARD,BORDER);
        info.setPadding(dp(14),dp(12),dp(14),dp(12));
        cardDetailRow(info,"Límite de crédito",money(limit),true);
        cardDetailRow(info,"Saldo revolvente",money(installments.revolvingCents),true);
        if(installments.installmentCents>0)cardDetailRow(info,"Compras a tasa 0%",money(installments.installmentCents),true);
        cardDetailRow(info,"Comprometido a pagar",money(d.committedPaymentCents),true);
        cardDetailRow(info,"Tasa de interés anual",percent(d.annualInterestRateBps),false);
        if(!installments.purchases.isEmpty()){
            gap(sheet,12);
            LinearLayout installmentBox=card(sheet,CARD,BORDER);
            installmentBox.setPadding(dp(14),dp(12),dp(14),dp(12));
            add(installmentBox,text("Compras a tasa 0%",15,WHITE,true));gap(installmentBox,9);
            for(CardInstallments.Purchase purchase:installments.purchases){
                LinearLayout line=row();
                LinearLayout labels=column();
                add(labels,text(purchase.description,13,WHITE,true));gap(labels,2);
                add(labels,text(purchase.months+" meses · Monto "+money(purchase.originalCents),11,MUTED,false));
                add(labels,text("Cuota "+money(purchase.monthlyCents)+" al mes",11,MUTED,false));
                line.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
                LinearLayout pending=column();pending.setGravity(Gravity.RIGHT);
                TextView pendingLabel=text("PENDIENTE",10,MUTED,true);pendingLabel.setGravity(Gravity.RIGHT);
                add(pending,pendingLabel);
                TextView remaining=text(money(purchase.remainingCents),13,WHITE,true);
                remaining.setGravity(Gravity.RIGHT);add(pending,remaining);
                line.addView(pending);add(installmentBox,line);
                gap(installmentBox,8);
            }
            add(installmentBox,text("Saldo estimado según los pagos registrados. Confirma las cuotas con tu estado de cuenta.",11,MUTED,false));
        }
        gap(sheet,4);
        AlertDialog[] openSheet={null};
        int extraCount=0;
        for(Debt extra:debts)if("Extra-financiamiento".equals(extra.kind)&&extra.parentCardId!=null&&extra.parentCardId==d.id){
            if(extraCount++==0){add(sheet,text("Extra-financiamientos",16,WHITE,true));gap(sheet,7);}
            LinearLayout extraRow=card(sheet,palette.surfaceLow,BORDER);
            add(extraRow,text(money(extra.openingBalanceCents)+" · "+percent(d.annualInterestRateBps)+" anual estimado",14,WHITE,true));gap(extraRow,6);
            LinearLayout actions=row();TextView payExtra=button("Registrar pago",palette.surfaceHigh,WHITE,()->{});
            actions.addView(payExtra,new LinearLayout.LayoutParams(0,-2,1));
            TextView removeExtra=detailActionButton("Eliminar",true,()->{});
            LinearLayout.LayoutParams removeLp=new LinearLayout.LayoutParams(-2,-2);removeLp.leftMargin=dp(8);actions.addView(removeExtra,removeLp);
            add(extraRow,actions);
            payExtra.setOnClickListener(v->{if(openSheet[0]!=null)openSheet[0].dismiss();registerPayment(extra);});
            removeExtra.setOnClickListener(v->showDialog(titledDialog("Eliminar extra-financiamiento")
                .setMessage("Se eliminará este saldo de "+money(extra.openingBalanceCents)+".")
                .setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(confirmed,which)->{
                    model.delete(extra);if(openSheet[0]!=null)openSheet[0].dismiss();})));
        }
        TextView addExtra=button("Extra-financiamiento",palette.surfaceHigh,WHITE,()->{});
        TextView pay=button("Registrar pago",palette.accent,palette.accentText,()->{});
        addActionPair(sheet,addExtra,pay);
        TextView credit=null;
        if("Promerica".equalsIgnoreCase(d.bank)){
            gap(sheet,8);credit=button("Registrar descuento recibido",palette.surfaceHigh,WHITE,()->{});add(sheet,credit);
            compactAction(credit);
        }
        AlertDialog dialog=showBottomSheet(sheet);
        openSheet[0]=dialog;
        edit.setOnClickListener(v->{dialog.dismiss();cardEditor(d);});
        delete.setOnClickListener(v->{dialog.dismiss();confirmDeleteCard(d);});
        pay.setOnClickListener(v->{dialog.dismiss();registerPayment(d);});
        addExtra.setOnClickListener(v->{dialog.dismiss();extraFinancingEditor(d);});
        if(credit!=null)credit.setOnClickListener(v->{dialog.dismiss();cardDiscountEditor(d);});
    }
    private void cardDiscountEditor(Debt card){
        YearMonth[] month={YearMonth.now().minusMonths(1)};
        LinearLayout sheet=sheetContent();
        add(sheet,text("Descuento recibido",21,WHITE,true));gap(sheet,8);
        add(sheet,text("Registra el abono cuando aparezca en el estado de cuenta. Reducirá la deuda de la tarjeta sin contar como ingreso ni pago tuyo.",13,MUTED,false));gap(sheet,14);
        TextView selectedMonth=button("Mes del descuento: "+month[0]+"  ⌄",palette.surfaceHigh,WHITE,()->{});
        add(sheet,selectedMonth);gap(sheet,8);
        EditText amount=cardInput(sheet,"DESCUENTO RECIBIDO","0.00",true,null,true);
        selectedMonth.setOnClickListener(v->{
            YearMonth current=YearMonth.now();
            String[] options={current.minusMonths(1).toString(),current.toString()};
            showDialog(titledDialog("Mes del descuento").setItems(options,(choice,which)->{
                month[0]=which==0?current.minusMonths(1):current;
                selectedMonth.setText("Mes del descuento: "+month[0]+"  ⌄");
            }));
        });
        TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,()->{});
        TextView save=button("Registrar abono",palette.accent,palette.accentText,()->{});
        addActionPair(sheet,cancel,save);
        AlertDialog dialog=showBottomSheet(sheet);cancel.setOnClickListener(v->dialog.dismiss());
        save.setOnClickListener(v->{
            if(!validMoney(amount.getText().toString(),false)||parseAmount(amount.getText().toString())<=0){
                Toast.makeText(this,"Introduce el descuento aplicado por el banco",Toast.LENGTH_LONG).show();return;
            }
            String sourceKey="card-discount:"+card.id+":"+month[0];
            boolean alreadyRecorded=false;
            for(Transaction previous:transactions)if(sourceKey.equals(previous.sourceKey))alreadyRecorded=true;
            if(alreadyRecorded){
                Toast.makeText(this,"Ya registraste el descuento de ese mes",Toast.LENGTH_LONG).show();return;
            }
            Transaction creditTransaction=new Transaction();
            creditTransaction.occurredAt=System.currentTimeMillis();creditTransaction.amountCents=parseAmount(amount.getText().toString());
            creditTransaction.type="Descuento de tarjeta";creditTransaction.category="Transporte";
            creditTransaction.description="Descuento recibido · "+month[0];
            creditTransaction.account=debtLabel(card);creditTransaction.debtId=card.id;
            creditTransaction.status="confirmed";creditTransaction.source="manual";
            creditTransaction.sourceKey=sourceKey;
            save.setEnabled(false);
            model.addCardCredit(creditTransaction,(ignored,error)->{
                save.setEnabled(true);
                if(error!=null){Toast.makeText(this,error.getMessage(),Toast.LENGTH_LONG).show();return;}
                dialog.dismiss();Toast.makeText(this,"Descuento registrado",Toast.LENGTH_SHORT).show();
            });
        });
    }
    private LinearLayout cardDateBox(String label,String date,String countdown,boolean highlighted){
        LinearLayout box=column();box.setPadding(dp(12),dp(10),dp(12),dp(10));
        box.setBackground(shape(highlighted?palette.selected:palette.surfaceLow,BORDER,14));
        add(box,text(label,11,highlighted?palette.secondary:MUTED,false));gap(box,5);
        add(box,text(date,14,highlighted?palette.secondary:WHITE,true));gap(box,4);
        add(box,text(countdown,11,highlighted?palette.secondary:MUTED,true));
        return box;
    }
    private String daysUntil(LocalDate date,LocalDate today){
        long days=java.time.temporal.ChronoUnit.DAYS.between(today,date);
        return days<=0?"Hoy":days==1?"Mañana":"En "+days+" días";
    }
    private void cardDetailRow(LinearLayout parent,String label,String value,boolean divider){
        LinearLayout row=row();
        row.addView(text(label,13,MUTED,false),new LinearLayout.LayoutParams(0,-2,1));
        TextView amount=text(value,13,WHITE,true);amount.setGravity(Gravity.RIGHT);
        row.addView(amount);add(parent,row);
        if(divider){
            View rule=new View(this);rule.setBackgroundColor(BORDER);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(1));
            lp.topMargin=dp(9);lp.bottomMargin=dp(9);parent.addView(rule,lp);
        }
    }
    private View utilizationBar(long used,long limit){
        final float fraction=limit<=0?0:Math.max(0f,Math.min(1f,(float)(used/(double)limit)));
        final int trackColor=(MUTED&0x00FFFFFF)|0x66000000;
        final int fillColor=palette.secondary;
        View bar=new View(this){
            private final android.graphics.Paint paint=new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas){
                float width=getWidth(),height=getHeight(),radius=height/2f;
                paint.setColor(trackColor);
                canvas.drawRoundRect(0,0,width,height,radius,radius,paint);
                if(fraction>0){
                    paint.setColor(fillColor);
                    canvas.drawRoundRect(0,0,Math.min(width,Math.max(height,width*fraction)),height,radius,radius,paint);
                }
            }
        };
        bar.setContentDescription(String.format(Locale.US,"%.1f%% del crédito utilizado",fraction*100));
        return bar;
    }
    private void extraFinancingEditor(Debt card){
        LinearLayout sheet=sheetContent();
        add(sheet,text("Extra-financiamiento",21,WHITE,true));gap(sheet,8);
        add(sheet,text(debtLabel(card)+" · tasa anual estimada "+percent(card.annualInterestRateBps),13,MUTED,false));gap(sheet,14);
        EditText amount=cardInput(sheet,"MONTO TOTAL","Monto en USD",true,null);
        add(sheet,text("Se registrará como deuda separada. La tasa real y los cargos pueden diferir de los de la tarjeta.",12,MUTED,false));gap(sheet,14);
        TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,()->{});
        TextView save=button("Guardar",palette.accent,palette.accentText,()->{});
        addActionPair(sheet,cancel,save);
        AlertDialog dialog=showBottomSheet(sheet);
        cancel.setOnClickListener(v->dialog.dismiss());
        save.setOnClickListener(v->{
            if(!validMoney(amount.getText().toString(),false)||parseAmount(amount.getText().toString())<=0){
                Toast.makeText(this,"Introduce un monto válido",Toast.LENGTH_SHORT).show();return;
            }
            long cents=parseAmount(amount.getText().toString());
            Debt extra=new Debt();extra.kind="Extra-financiamiento";extra.name="Extra · "+debtLabel(card);
            extra.bank=card.bank;extra.parentCardId=card.id;extra.openingBalanceCents=cents;
            extra.limitOrOriginalCents=cents;extra.annualInterestRateBps=card.annualInterestRateBps;
            extra.updatedAt=System.currentTimeMillis();model.add(extra);dialog.dismiss();
        });
    }
    private void confirmDeleteCard(Debt d){
        showDialog(titledDialog("Eliminar tarjeta").setMessage("Se eliminará "+debtLabel(d)
            +" y sus extra-financiamientos. Los movimientos anteriores permanecerán en el historial, sin vínculo a esta tarjeta.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(dialog,which)->model.delete(d)));
    }
    private void registerPayment(Debt d){
        formType="Pago de deuda";formDebtId=d.id;formAccountDebtId=null;
        formAmount="";formDescription="Pago de "+debtLabel(d);formAccount=settings.defaultAccount();
        navigate("add");
    }
    private void cardFace(LinearLayout parent,Debt d,int heightDp){
        String artwork=CardPrograms.artworkFor(d.bank,d.name+" "+d.alias,d.cardType,d.cardNetwork,
            d.loyaltyProgram,d.artworkKey);
        int art=artworkResource(artwork);
        if(art!=0){
            ImageView image=new ImageView(this);image.setImageResource(art);image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setContentDescription("Diseño de "+debtLabel(d));
            image.setBackground(shape(Color.TRANSPARENT,0,12));image.setClipToOutline(true);
            parent.addView(image,new LinearLayout.LayoutParams(-1,dp(heightDp)));return;
        }
        boolean small=heightDp<=90;
        int start,end,ink;
        switch(d.cardType==null?"":d.cardType){
            case "Oro":start=0xFFF4CF80;end=0xFF9D671F;ink=0xFF271B0B;break;
            case "Platinum":case "Platino":start=0xFFE7EAF0;end=0xFF8D98AA;ink=0xFF182231;break;
            case "Black":start=0xFF303746;end=0xFF080B12;ink=Color.WHITE;break;
            default:start=0xFF1760AC;end=0xFF0B315F;ink=Color.WHITE;
        }
        FrameLayout face=new FrameLayout(this);
        GradientDrawable background=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{start,end});
        background.setCornerRadius(dp(12));background.setStroke(dp(1),palette.heroBorder);
        face.setBackground(background);face.setClipToOutline(true);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,dp(heightDp));parent.addView(face,lp);
        int logo=bankLogoResource(d.bank);
        int badgeSize=small?27:46,margin=small?7:15;
        FrameLayout badge=new FrameLayout(this);
        String issuer=d.bank==null?"":d.bank.toLowerCase(spanish);
        boolean darkFace="Black".equals(d.cardType)||!("Oro".equals(d.cardType)
            ||"Platinum".equals(d.cardType)||"Platino".equals(d.cardType));
        if((issuer.contains("atlant")||issuer.contains("atlánt"))&&!darkFace)
            badge.setBackground(shape(0xFF151C2A,0,small?7:10));
        FrameLayout.LayoutParams badgeLp=new FrameLayout.LayoutParams(dp(badgeSize),dp(badgeSize),Gravity.TOP|Gravity.LEFT);
        badgeLp.leftMargin=dp(margin);badgeLp.topMargin=dp(margin);face.addView(badge,badgeLp);
        if(logo!=0){
            ImageView image=new ImageView(this);
            if(logo==R.drawable.logo_agricola){
                Bitmap transparentLogo=transparentAgricolaCardLogo();
                if(transparentLogo!=null)image.setImageBitmap(transparentLogo);else image.setImageResource(logo);
            }else image.setImageResource(logo);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setContentDescription("Logo de "+d.bank);
            FrameLayout.LayoutParams imageLp=new FrameLayout.LayoutParams(dp(small?21:36),dp(small?21:36),Gravity.CENTER);
            badge.addView(image,imageLp);
        }else{
            String label=d.bank==null||d.bank.isEmpty()?"K":d.bank.substring(0,1).toUpperCase(spanish);
            TextView initial=text(label,small?13:20,0xFF17243A,true);initial.setGravity(Gravity.CENTER);
            badge.addView(initial,new FrameLayout.LayoutParams(-1,-1));
        }
        TextView holder=text(d.name==null?"Tarjeta":d.name,small?10:18,ink,false);
        holder.setSingleLine(true);holder.setEllipsize(android.text.TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams nameLp=new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM|Gravity.LEFT);
        nameLp.leftMargin=dp(margin);nameLp.rightMargin=dp(small?43:85);nameLp.bottomMargin=dp(small?8:18);
        face.addView(holder,nameLp);
        FrameLayout networkBox=new FrameLayout(this);
        FrameLayout.LayoutParams networkLp=new FrameLayout.LayoutParams(dp(small?32:66),dp(small?20:36),Gravity.BOTTOM|Gravity.RIGHT);
        networkLp.rightMargin=dp(margin);networkLp.bottomMargin=dp(small?6:14);
        face.addView(networkBox,networkLp);
        if(d.cardNetwork!=null)networkBox.addView(new CardNetworkLogoView(this,d.cardNetwork,
                darkFace?Color.WHITE:0xFF1B365B),
            new FrameLayout.LayoutParams(-1,-1));
    }
    private Bitmap transparentAgricolaCardLogo(){
        if(agricolaCardLogo!=null&&!agricolaCardLogo.isRecycled())return agricolaCardLogo;
        Bitmap original=android.graphics.BitmapFactory.decodeResource(getResources(),R.drawable.logo_agricola);
        if(original==null)return null;
        Bitmap transparent=original.copy(Bitmap.Config.ARGB_8888,true);
        original.recycle();
        int width=transparent.getWidth(),height=transparent.getHeight();
        int[] pixels=new int[width*height];
        transparent.getPixels(pixels,0,width,0,0,width,height);
        for(int i=0;i<pixels.length;i++){
            int color=pixels[i],red=Color.red(color),green=Color.green(color),blue=Color.blue(color);
            int white=Math.min(red,Math.min(green,blue)),alpha=255-white;
            pixels[i]=alpha==0?Color.TRANSPARENT:Color.argb(alpha,
                (red-white)*255/alpha,(green-white)*255/alpha,(blue-white)*255/alpha);
        }
        transparent.setPixels(pixels,0,width,0,0,width,height);
        agricolaCardLogo=transparent;
        return transparent;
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
            case "agricola_black_mc":return R.drawable.art_agricola_black_mc;
            case "agricola_clasica":return R.drawable.art_agricola_clasica;
            case "agricola_infinite":return R.drawable.art_agricola_infinite;
            case "agricola_joven":return R.drawable.art_agricola_joven;
            case "agricola_lifemiles_platinum":return R.drawable.art_agricola_lifemiles_platinum;
            case "agricola_platinum":return R.drawable.art_agricola_platinum;
            case "agricola_sannicolas_clasica":return R.drawable.art_agricola_sannicolas_clasica;
            case "agricola_selectos":return R.drawable.art_agricola_selectos;
            case "bac_clasica":return R.drawable.art_bac_clasica;
            case "bac_pricesmart":return R.drawable.art_bac_pricesmart;
            case "bac_selectos":return R.drawable.art_bac_selectos;
            case "bac_walmart_clasica":return R.drawable.art_bac_walmart_clasica;
            case "cuscatlan_lifemilesoro":return R.drawable.art_cuscatlan_lifemilesoro;
            case "cuscatlan_multipuntos_mcblack":return R.drawable.art_cuscatlan_multipuntos_mcblack;
            case "cuscatlan_pedidosya":return R.drawable.art_cuscatlan_pedidosya;
            case "cuscatlan_selectosclasica":return R.drawable.art_cuscatlan_selectosclasica;
            case "cuscatlan_unoclasica":return R.drawable.art_cuscatlan_unoclasica;
            case "promerica_misuper_clasica":return R.drawable.art_promerica_misuper_clasica;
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
        if(b.contains("atlánt")||b.contains("atlant"))return R.drawable.logo_atlantida;
        if(b.contains("davivienda"))return R.drawable.logo_davivienda;
        if(b.contains("hipotec"))return R.drawable.logo_hipotecario;
        if(b.contains("banco azul")||b.equals("azul"))return R.drawable.logo_banco_azul;
        if(b.contains("abank"))return R.drawable.logo_abank;
        if(b.contains("citi"))return R.drawable.logo_citibank;
        return 0;
    }
    private void loanEditor(Debt existing){
        LinearLayout sheet=sheetContent();
        LinearLayout heading=row();
        heading.addView(text(existing==null?"Añadir préstamo":"Editar préstamo",22,WHITE,true),
            new LinearLayout.LayoutParams(0,-2,1));
        TextView delete=existing==null?null:detailActionButton("Eliminar",true,()->{});
        if(delete!=null)heading.addView(delete);
        add(sheet,heading);
        add(sheet,text("Condiciones de tu crédito",13,MUTED,false));gap(sheet,16);
        EditText name=cardInput(sheet,"NOMBRE","Nombre del préstamo",false,existing==null?null:existing.name);
        String[] bank={existing==null?null:existing.bank};
        choiceDropdown(sheet,"BANCO",BANK_CHOICES,bank,false);
        EditText amount=cardInput(sheet,"MONTO","Monto original",true,existing==null?null:decimal(existing.limitOrOriginalCents));
        EditText rate=cardInput(sheet,"TASA DE INTERÉS ANUAL","Ej. 12.5",true,existing==null?"0.00":String.format(Locale.US,"%.2f",existing.annualInterestRateBps/100.0));
        final int[] months={existing!=null&&existing.termMonths>0?existing.termMonths:12};
        add(sheet,text("PLAZO EN MESES",12,MUTED,true));gap(sheet,5);
        TextView term=button(months[0]+" meses  ⌄",CARD,WHITE,()->{});add(sheet,term);gap(sheet,8);
        LinearLayout options=row();options.setVisibility(View.GONE);
        int[] choices={12,24,36,48,60};
        for(int choice:choices){
            TextView option=button(choice+"m",palette.surfaceHigh,WHITE,()->{});
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-2,1);lp.rightMargin=dp(4);options.addView(option,lp);
            option.setOnClickListener(v->{months[0]=choice;term.setText(choice+" meses  ⌄");
                options.animate().alpha(0).translationY(-dp(8)).setDuration(150).withEndAction(()->options.setVisibility(View.GONE)).start();});
        }
        add(sheet,options);term.setOnClickListener(v->{
            if(options.getVisibility()==View.VISIBLE){options.animate().alpha(0).translationY(-dp(8)).setDuration(150)
                .withEndAction(()->options.setVisibility(View.GONE)).start();}
            else{options.animate().cancel();options.setAlpha(0);options.setTranslationY(-dp(8));options.setVisibility(View.VISIBLE);
                options.animate().alpha(1).translationY(0).setDuration(220).start();}
        });gap(sheet,8);
        EditText payment=cardInput(sheet,"PAGO MÍNIMO","Pago mensual acordado",true,
            existing==null?null:decimal(existing.monthlyPaymentCents));
        gap(sheet,8);
        TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,()->{});
        TextView save=button(existing==null?"Guardar":"Guardar cambios",palette.accent,palette.accentText,()->{});
        addActionPair(sheet,cancel,save);
        AlertDialog dialog=showBottomSheet(sheet);cancel.setOnClickListener(v->dialog.dismiss());
        if(delete!=null)delete.setOnClickListener(v->showDialog(titledDialog("Eliminar préstamo")
            .setMessage("Se eliminará "+existing.name+". Sus movimientos permanecerán en el historial.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Eliminar",(d,w)->{model.delete(existing);dialog.dismiss();})));
        save.setOnClickListener(v->{
            String n=name.getText().toString().trim(),b=bank[0]==null?"":bank[0];
            if(n.isEmpty()||b.isEmpty()||!validMoney(amount.getText().toString(),false)
                ||!validMoney(payment.getText().toString(),false)||parseAmount(amount.getText().toString())<=0
                ||parseAmount(payment.getText().toString())<=0){
                Toast.makeText(this,"Completa nombre, banco, monto y pago mínimo",Toast.LENGTH_LONG).show();return;
            }
            int annual;try{annual=DebtPlanning.parseRateBps(rate.getText().toString());}
            catch(Exception error){Toast.makeText(this,"Revisa la tasa de interés anual",Toast.LENGTH_LONG).show();return;}
            long principal=parseAmount(amount.getText().toString());
            Debt debt=existing==null?new Debt():existing;debt.kind="Préstamo";debt.name=n;debt.bank=b;
            long alreadyPaid=existing==null?0:Math.max(0,existing.limitOrOriginalCents-existing.openingBalanceCents);
            debt.limitOrOriginalCents=principal;debt.openingBalanceCents=Math.max(0,principal-alreadyPaid);
            debt.annualInterestRateBps=annual;debt.termMonths=months[0];
            debt.monthlyPaymentCents=parseAmount(payment.getText().toString());debt.updatedAt=System.currentTimeMillis();
            if(existing==null)model.add(debt);else model.update(debt);dialog.dismiss();
        });
    }
    private static final class StrategyPaymentRow {
        final Debt debt;
        long amountCents;
        int payoffMonth;
        StrategyPaymentRow(Debt debt){this.debt=debt;}
    }
    private void debtStrategies(){
        LinearLayout plan=card(content,CARD,BORDER);
        plan.setPadding(dp(16),dp(16),dp(16),dp(16));
        add(plan,text("Estrategias de liquidación",17,WHITE,true));gap(plan,2);
        String detail=debtStrategy==DebtPlanning.AVALANCHE?"Avalancha: mayor tasa de interés anual primero":
            debtStrategy==DebtPlanning.SNOWBALL?"Bola de nieve: menor saldo primero":"Liberar cuota: deudas que terminan antes";
        add(plan,text(detail,12,MUTED,false));gap(plan,12);
        String[] strategyNames={"Avalancha","Bola de nieve","Liberar cuota"};
        animatedSelector(plan,new String[]{"0","1","2"},strategyNames,String.valueOf(debtStrategy),
            value->{debtStrategy=Integer.parseInt(value);render();},44,true);
        gap(plan,12);
        long salaryCap=settings.monthlySalaryCents()>0?settings.monthlyDebtCapCents():0;
        List<Debt> strategyDebts=DebtPlanning.separateCardInstallments(
            DebtPlanning.strategyDebts(debts,settings.includePersonalLoansInStrategies()),transactions,ZoneId.systemDefault());
        DebtPlanning.Plan suggestion=DebtPlanning.planWithinBudget(strategyDebts,debtStrategy,salaryCap);
        LinkedHashMap<Long,StrategyPaymentRow> paymentRows=new LinkedHashMap<>();
        for(DebtPlanning.PaymentSuggestion payment:suggestion.payments){
            Debt displayDebt=payment.debt;
            if("Cuota 0%".equals(displayDebt.kind)&&displayDebt.parentCardId!=null)
                for(Debt card:debts)if(card.id==displayDebt.parentCardId){displayDebt=card;break;}
            StrategyPaymentRow row=paymentRows.get(displayDebt.id);
            if(row==null){row=new StrategyPaymentRow(displayDebt);paymentRows.put(displayDebt.id,row);}
            row.amountCents+=payment.amountCents;
            row.payoffMonth=Math.max(row.payoffMonth,payment.payoffMonth);
        }
        if(settings.monthlySalaryCents()==0){
            add(plan,text("Configura tu salario en Ajustes para calcular pagos dentro del porcentaje elegido.",12,MUTED,false));gap(plan,12);
        }else{
            add(plan,text("Disponible para deudas: "+money(salaryCap)+" al mes ("+settings.debtSalaryPercent()+"% de tu salario)",12,MUTED,false));gap(plan,12);
            if(!suggestion.affordable){
                add(plan,text("Este monto no cubre los pagos mínimos estimados. Revisa los importes con tu banco.",12,RED,false));gap(plan,12);
            }
        }
        long total=0;for(Debt item:strategyDebts)if(item.openingBalanceCents>0)total+=item.openingBalanceCents;
        LinearLayout stats=row();LinearLayout totalBox=planMetric("Deuda a liquidar",money(total),WHITE);
        LinearLayout monthlyBox=planMetric("Sugerido al mes",money(suggestion.monthlyTotalCents),palette.secondary);
        stats.addView(totalBox,new LinearLayout.LayoutParams(0,-2,1));
        LinearLayout.LayoutParams ml=new LinearLayout.LayoutParams(0,-2,1);ml.leftMargin=dp(8);stats.addView(monthlyBox,ml);
        add(plan,stats);gap(plan,12);
        if(!suggestion.payments.isEmpty()&&suggestion.monthsToDebtFree>0){
            add(plan,text("Tiempo estimado: "+suggestion.monthsToDebtFree+" meses · Intereses est.: "+money(suggestion.estimatedInterestCents),12,palette.secondary,true));gap(plan,12);
        }
        if(!suggestion.payments.isEmpty()&&suggestion.monthsToDebtFree==0){
            add(plan,text("Con este límite no se pueden liquidar todas las deudas en 50 años. Revisa importes y tasas antes de comprometer pagos.",12,RED,true));gap(plan,10);
        }
        add(plan,text("PAGOS SUGERIDOS ESTE MES",11,MUTED,true));gap(plan,8);
        if(suggestion.payments.isEmpty()){
            if(suggestion.affordable)add(plan,text("Añade una deuda incluida en la estrategia con saldo para ver tu plan.",13,MUTED,false));
            else add(plan,text("No hay una propuesta dentro del límite de salario configurado.",13,MUTED,false));
            return;
        }
        if(paymentRows.size()==1){add(plan,text("Solo hay una deuda activa: las tres estrategias coinciden hasta que registres otra.",12,MUTED,false));gap(plan,8);}
        int position=0;
        for(StrategyPaymentRow payment:paymentRows.values()){
            Debt d=payment.debt;
            LinearLayout item=column();item.setPadding(dp(12),dp(10),dp(12),dp(10));
            item.setBackground(shape(palette.surfaceHigh,BORDER,12));
            LinearLayout.LayoutParams itemLp=new LinearLayout.LayoutParams(-1,-2);itemLp.bottomMargin=dp(8);plan.addView(item,itemLp);
            LinearLayout paymentLine=row();paymentLine.addView(text("#"+(++position)+" "+debtLabel(d),13,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
            paymentLine.addView(text(money(payment.amountCents),13,palette.secondary,true));add(item,paymentLine);gap(item,2);
            LinearLayout payoffLine=row();
            payoffLine.addView(text("Saldo "+money(d.openingBalanceCents),11,MUTED,false),
                new LinearLayout.LayoutParams(0,-2,1));
            if(payment.payoffMonth>0)payoffLine.addView(text("Sales en "+payment.payoffMonth+
                (payment.payoffMonth==1?" mes":" meses"),11,palette.secondary,true));
            add(item,payoffLine);
            item.setOnClickListener(v->{
                if(payment.amountCents<=0)return;
                formType="Pago de deuda";formDebtId=d.id;formAccountDebtId=null;
                formAmount=decimal(payment.amountCents);formDescription="Pago de "+debtLabel(d);
                formAccount=settings.defaultAccount();formDate=LocalDate.now();formNote="";
                formTransferDestination=null;navigate("add");
            });
        }
        gap(plan,2);add(plan,text("Estimación; confirma pagos mínimos, tasa y cargos con el banco.",11,MUTED,false));
    }
    private LinearLayout planMetric(String label,String value,int color){
        LinearLayout metric=column();metric.setPadding(dp(12),dp(10),dp(12),dp(10));
        metric.setBackground(shape(palette.surfaceLow,BORDER,12));
        add(metric,text(label,11,MUTED,false));gap(metric,3);
        add(metric,text(value,16,color,true));return metric;
    }
    private void newCard(){cardEditor(null);}
    private EditText cardInput(LinearLayout form,String label,String hint,boolean number,String initial){
        return cardInput(form,label,hint,number,initial,false);
    }
    private TextView cardFieldLabel(String label,boolean required){
        TextView view=text(required?label+" *":label,12,MUTED,true);
        if(required){
            android.text.SpannableString styled=new android.text.SpannableString(label+" *");
            int star=styled.length()-1;
            styled.setSpan(new android.text.style.ForegroundColorSpan(RED),star,star+1,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            styled.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),star,star+1,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            view.setText(styled);
        }
        return view;
    }
    private EditText cardInput(LinearLayout form,String label,String hint,boolean number,String initial,boolean required){
        add(form,cardFieldLabel(label,required));gap(form,5);
        EditText input=field(hint,number);if(initial!=null)input.setText(initial);
        if(number){
            LinearLayout box=row();box.setPadding(dp(12),0,dp(12),0);box.setBackground(shape(CARD,BORDER,10));
            input.setPadding(dp(6),dp(12),dp(6),dp(12));input.setBackgroundColor(Color.TRANSPARENT);
            boolean rate=label.contains("INTERÉS")||label.contains("TASA");
            if(!rate)box.addView(text("$",18,palette.secondary,true));
            box.addView(input,new LinearLayout.LayoutParams(0,-2,1));
            if(rate)box.addView(text("%",18,MUTED,true));
            add(form,box);
        }else add(form,input);
        gap(form,10);return input;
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
        EditText name=cardInput(form,"NOMBRE","Nombre de la tarjeta",false,existing==null?null:existing.name,true);
        String[] bank={existing==null?null:existing.bank};
        Runnable[] refreshProgram={null};
        Runnable identityChanged=()->{if(refreshProgram[0]!=null)refreshProgram[0].run();};
        choiceDropdown(form,"BANCO",BANK_CHOICES,bank,false,identityChanged,true);
        String[] types={"Clásica","Oro","Platinum","Black"};
        String initialType=existing==null?"Clásica":existing.cardType;
        if("Platino".equals(initialType))initialType="Platinum";
        String[] selectedType={initialType};
        choiceDropdown(form,"TIPO DE TARJETA",types,selectedType,false,identityChanged,true);
        String[] networks={"Visa","American Express","Mastercard","Diners Club","Otra"};
        String[] selectedNetwork={existing==null?"Visa":existing.cardNetwork};
        choiceDropdown(form,"RED DE LA TARJETA",networks,selectedNetwork,true,identityChanged,true);
        String initialProgram=existing==null?null:CardPrograms.canonicalProgram(existing.loyaltyProgram);
        if(initialProgram==null&&existing!=null)initialProgram=CardPrograms.programForArtwork(existing.artworkKey);
        String[] selectedProgram={initialProgram};
        LinearLayout programHolder=column();add(form,programHolder);
        refreshProgram[0]=()->{
            String[] available=CardPrograms.options(bank[0],selectedType[0],selectedNetwork[0]);
            boolean valid=false;for(String option:available)if(option.equals(selectedProgram[0])){valid=true;break;}
            if(!valid)selectedProgram[0]=CardPrograms.NONE;
            programHolder.removeAllViews();
            choiceDropdown(programHolder,"PROGRAMA DE LEALTAD",available,selectedProgram,false);
        };
        refreshProgram[0].run();
        EditText limit=cardInput(form,"LÍMITE","Límite de crédito (USD)",true,existing==null?null:decimal(existing.limitOrOriginalCents),true);
        EditText balance=cardInput(form,"SALDO UTILIZADO","Monto del límite ya ocupado (USD)",true,
            existing==null?"0.00":decimal(existing.openingBalanceCents),true);
        EditText annualRate=cardInput(form,"INTERÉS ANUAL","Tasa nominal anual (%)",true,
            existing==null?"0.00":String.format(Locale.US,"%.2f",existing.annualInterestRateBps/100.0),true);
        String[] cutDays=new String[31];for(int i=0;i<31;i++)cutDays[i]=String.valueOf(i+1);
        String[] cutDay={existing==null||existing.cutDay==0?null:String.valueOf(existing.cutDay)};
        choiceDropdown(form,"DÍA DE CORTE",cutDays,cutDay,false,null,true);
        LocalDate[] exactDue={null};
        if(existing!=null&&existing.paymentDueDate!=null)try{
            LocalDate saved=LocalDate.parse(existing.paymentDueDate);
            if(!saved.isBefore(LocalDate.now()))exactDue[0]=saved;
        }catch(RuntimeException ignored){}
        add(form,cardFieldLabel("FECHA DE PAGO DEL ESTADO DE CUENTA",false));gap(form,5);
        DateTimeFormatter dueFormat=DateTimeFormatter.ofPattern("d MMM yyyy",spanish);
        TextView dueChoice=button(exactDue[0]==null?"Usar estimación: 20 días  ⌄":exactDue[0].format(dueFormat)+"  ⌄",
            palette.surfaceHigh,WHITE,()->{});
        dueChoice.setOnClickListener(v->{
            LocalDate initial=exactDue[0]==null?LocalDate.now().plusDays(20):exactDue[0];
            chooseDate("Fecha límite del estado de cuenta",initial,date->{
                exactDue[0]=date;dueChoice.setText(date.format(dueFormat)+"  ⌄");
            });
        });
        add(form,dueChoice);
        TextView clearDue=text("Usar estimación de 20 días",12,palette.secondary,true);
        clearDue.setPadding(0,dp(8),0,dp(8));clearDue.setOnClickListener(v->{
            exactDue[0]=null;dueChoice.setText("Usar estimación: 20 días  ⌄");
        });add(form,clearDue);gap(form,6);
        EditText committed=existing==null?null:cardInput(form,"DINERO COMPROMETIDO A PAGAR",
            "Abono proyectado (USD)",true,decimal(existing.committedPaymentCents));
        gap(form,10);
        TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,()->{});
        TextView save=button("Guardar",palette.accent,palette.accentText,()->{});
        addActionPair(form,cancel,save);
        AlertDialog dialog=new AlertDialog.Builder(this).setView(scroller).create();
        cancel.setOnClickListener(v->dialog.dismiss());
        save.setOnClickListener(v->{
            String a=alias.getText().toString().trim(),n=name.getText().toString().trim(),b=bank[0]==null?"":bank[0];
            if(n.isEmpty()||b.isEmpty()||selectedType[0]==null||selectedType[0].isEmpty()
                ||selectedNetwork[0]==null||selectedNetwork[0].isEmpty()
                ||cutDay[0]==null||annualRate.getText().toString().trim().isEmpty()
                ||!validMoney(limit.getText().toString(),false)
                ||!validMoney(balance.getText().toString(),false)
                ||(committed!=null&&!validMoney(committed.getText().toString(),true))){
                Toast.makeText(this,"Completa los datos e importes de la tarjeta",Toast.LENGTH_LONG).show();return;
            }
            long creditLimit=parseAmount(limit.getText().toString()),used=parseAmount(balance.getText().toString());
            if(creditLimit<=0||used>creditLimit){Toast.makeText(this,"El saldo utilizado debe estar dentro del límite",Toast.LENGTH_LONG).show();return;}
            int annual;
            try{annual=DebtPlanning.parseRateBps(annualRate.getText().toString());}
            catch(Exception error){Toast.makeText(this,"Revisa el porcentaje de interés anual",Toast.LENGTH_LONG).show();return;}
            if(exactDue[0]!=null){
                if(exactDue[0].isBefore(LocalDate.now())||!CardBilling.nextCycle(Integer.parseInt(cutDay[0]),
                    LocalDate.now(),exactDue[0].toString()).dueDate.equals(exactDue[0])){
                    Toast.makeText(this,"La fecha de pago debe corresponder al próximo corte",Toast.LENGTH_LONG).show();return;
                }
            }
            Debt d=existing==null?new Debt():existing;d.kind="Tarjeta";d.alias=a;d.name=n;d.bank=b;
            d.cardType=selectedType[0];d.cardNetwork=selectedNetwork[0];d.loyaltyProgram=selectedProgram[0];d.cutDay=Integer.parseInt(cutDay[0]);
            d.paymentDueDate=exactDue[0]==null?null:exactDue[0].toString();
            d.artworkKey=CardPrograms.artworkFor(b,n+" "+a,d.cardType,d.cardNetwork,d.loyaltyProgram,
                existing==null?null:existing.artworkKey);
            if(d.artworkKey==null)d.artworkKey="generic";
            d.openingBalanceCents=used;d.limitOrOriginalCents=creditLimit;
            d.annualInterestRateBps=annual;d.capitalRateBps=0;d.interestAtCutCents=-1;
            d.feesCents=0;d.installmentsCents=0;d.overdueCents=0;
            d.committedPaymentCents=committed==null?0:parseAmount(committed.getText().toString());
            d.updatedAt=System.currentTimeMillis();
            if(existing==null)model.add(d);else model.updateCard(d);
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
    private void salaryDeductionsPreview(LinearLayout parent){
        LinearLayout panel=card(parent,CARD,BORDER);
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
        LinearLayout form=sheetContent();
        View handle=new View(this);handle.setBackground(shape(BORDER,0,4));
        LinearLayout.LayoutParams handleLp=new LinearLayout.LayoutParams(dp(38),dp(5));
        handleLp.gravity=Gravity.CENTER_HORIZONTAL;handleLp.bottomMargin=dp(18);form.addView(handle,handleLp);
        LinearLayout heading=row();
        heading.addView(text("Nueva transacción",22,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        TextView close=text("✕",20,MUTED,true);close.setPadding(dp(8),dp(4),dp(8),dp(4));
        close.setContentDescription("Cerrar nueva transacción");close.setOnClickListener(v->goBack());heading.addView(close);
        add(form,heading);gap(form,20);
        add(form,text("TIPO DE OPERACIÓN",11,MUTED,true));gap(form,8);
        HorizontalScrollView typeScroll=new HorizontalScrollView(this);typeScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout types=row();TextView[] activeTypeTab={null};
        for(String value:new String[]{"Gasto","Ingreso","Pago de deuda","Tasa 0%","Transferencia"}){
            boolean selected=formType.equals(value);
            int selectedFill="Ingreso".equals(value)?0xFF087F60:"Pago de deuda".equals(value)?0xFFE99012:
                "Transferencia".equals(value)?palette.accent:0xFFB8324F;
            TextView tab=button(value,selected?selectedFill:palette.surfaceHigh,
                selected&&"Pago de deuda".equals(value)?0xFF241A08:selected&&"Transferencia".equals(value)?palette.accentText:selected?Color.WHITE:MUTED,()->{
                captureForm();String previous=formType;formType=value;
                formCategory=value.equals("Ingreso")?"Salario":settings.defaultExpenseCategory();
                formApplyLegalDeductions=value.equals("Ingreso");
                if(!value.equals("Pago de deuda"))formDebtId=null;
                if(value.equals("Tasa 0%")&&formAccountDebtId==null)formAccount="Seleccionar tarjeta";
                if(!value.equals("Tasa 0%")&&"Seleccionar tarjeta".equals(formAccount))formAccount=settings.defaultAccount();
                if((value.equals("Ingreso")||value.equals("Pago de deuda")||value.equals("Transferencia"))&&formAccountDebtId!=null){
                    formAccountDebtId=null;formAccount=settings.defaultAccount();
                }
                if(value.equals("Transferencia")&&!isRegisteredAccount(formAccount))formAccount=accounts.isEmpty()?"Seleccionar cuenta":accounts.get(0).name;
                if(!previous.equals(value))render();
            });
            tab.setTextSize(11);tab.setSingleLine(true);tab.setPadding(dp(8),dp(8),dp(8),dp(8));
            if(selected)activeTypeTab[0]=tab;
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(value.equals("Pago de deuda")||value.equals("Transferencia")?108:86),dp(42));
            lp.rightMargin=dp(5);types.addView(tab,lp);
        }typeScroll.addView(types);add(form,typeScroll);gap(form,18);
        typeScroll.post(()->{
            if(activeTypeTab[0]!=null)typeScroll.smoothScrollTo(
                Math.max(0,activeTypeTab[0].getRight()-typeScroll.getWidth()),0);
        });
        LinearLayout amount=card(form,CARD,BORDER);add(amount,text(formType.equals("Pago de deuda")?"PAGO REAL (USD)":"IMPORTE TOTAL",12,MUTED,true));gap(amount,10);
        amountInput=field("0.00",true);amountInput.setTextSize(32);amountInput.setText(formAmount);add(amount,amountInput);gap(amount,5);add(amount,text("USD · Introduce un importe positivo",12,MUTED,false));
        if(formType.equals("Ingreso")&&formCategory.equals("Salario"))salaryDeductionsPreview(form);
        add(form,text("COMERCIO O CONCEPTO",11,MUTED,true));gap(form,7);
        descriptionInput=field("Ej. Supermercado, salario...",false);descriptionInput.setText(formDescription);add(form,descriptionInput);gap(form,16);
        if(TransactionTypes.isExpense(formType)||formType.equals("Ingreso")){
            add(form,text("CATEGORÍA",11,MUTED,true));gap(form,7);
            String[] categories=formType.equals("Ingreso")?new String[]{"Salario","Bono","Otro ingreso"}:AppSettings.CATEGORIES;
            add(form,button(formCategory+"  ⌄",palette.surfaceHigh,WHITE,()->{
                if(formType.equals("Ingreso"))showDialog(titledDialog("Categoría").setItems(categories,(d,w)->{
                    captureForm();formCategory=categories[w];formApplyLegalDeductions=formCategory.equals("Salario");render();
                }));
                else showExpenseCategoryPicker("Categoría",selected->{
                    captureForm();formCategory=selected;formApplyLegalDeductions=false;render();
                });
            }));gap(form,16);
        }
        if("Tasa 0%".equals(formType))installmentChoices(form);
        if(formType.equals("Pago de deuda")){
            add(form,text("DEUDA",11,MUTED,true));gap(form,7);
            String[] labels=new String[debts.size()];for(int i=0;i<debts.size();i++)labels[i]=debtLabel(debts.get(i));
            Debt chosen=null;for(Debt d:debts)if(formDebtId!=null&&d.id==formDebtId)chosen=d;
            String name=chosen==null?"Seleccionar deuda  ⌄":debtLabel(chosen)+"  ⌄";
            add(form,button(name,palette.surfaceHigh,WHITE,()->showDialog(titledDialog("Seleccionar deuda").setItems(labels,(dialog,which)->{captureForm();formDebtId=debts.get(which).id;render();}))));gap(form,16);
        }
        add(form,text("Tasa 0%".equals(formType)?"TARJETA DE CRÉDITO":"Transferencia".equals(formType)?"CUENTA DE ORIGEN":"CUENTA DE ORIGEN / PAGO",11,MUTED,true));gap(form,7);
        add(form,button(formAccount+"  ⌄",palette.surfaceHigh,WHITE,()->{
            ArrayList<String> accounts=new ArrayList<>();ArrayList<Long> accountDebtIds=new ArrayList<>();
            if(!"Tasa 0%".equals(formType)){
                if(!"Transferencia".equals(formType)){accounts.add("Efectivo");accountDebtIds.add(null);}
                for(Account account:this.accounts){accounts.add(account.name);accountDebtIds.add(null);}
            }
            if(TransactionTypes.isExpense(formType))for(Debt debt:debts)if(debt.kind.equals("Tarjeta")){accounts.add(debtLabel(debt));accountDebtIds.add(debt.id);}
            if(accounts.isEmpty()){Toast.makeText(this,"Registra una cuenta o tarjeta primero",Toast.LENGTH_LONG).show();return;}
            showDialog(titledDialog("Cuenta o medio de pago").setItems(accounts.toArray(new String[0]),(d,w)->{
                captureForm();formAccount=accounts.get(w);formAccountDebtId=accountDebtIds.get(w);
                render();
            }));
        }));gap(form,16);
        if("Transferencia".equals(formType)){
            add(form,text("CUENTA DE DESTINO",11,MUTED,true));gap(form,7);
            add(form,button((formTransferDestination==null?"Seleccionar cuenta":formTransferDestination)+"  ⌄",palette.surfaceHigh,WHITE,()->{
                ArrayList<String> destinations=new ArrayList<>();
                for(Account account:this.accounts)if(!account.name.equals(formAccount))destinations.add(account.name);
                if(destinations.isEmpty()){Toast.makeText(this,"Registra dos cuentas para transferir",Toast.LENGTH_LONG).show();return;}
                showDialog(titledDialog("Cuenta de destino").setItems(destinations.toArray(new String[0]),(d,w)->{
                    captureForm();formTransferDestination=destinations.get(w);render();
                }));
            }));gap(form,16);
        }
        add(form,text("FECHA DE TRANSACCIÓN",11,MUTED,true));gap(form,7);
        add(form,button(formDate.format(DateTimeFormatter.ofPattern("dd MMMM yyyy",spanish))+"  ⌄",palette.surfaceHigh,WHITE,this::chooseDate));gap(form,16);
        add(form,text("NOTA ADICIONAL",11,MUTED,true));gap(form,7);
        noteInput=field("Añade un detalle opcional",false);noteInput.setText(formNote);add(form,noteInput);gap(form,24);
        TextView cancel=button("Cancelar",palette.surfaceHigh,WHITE,this::goBack);
        TextView save=button("Guardar transacción",palette.accent,palette.accentText,this::saveTransaction);
        addActionPair(form,cancel,save);
        add(content,form);
    }
    private void installmentChoices(LinearLayout form){
        add(form,text("PLAZO A TASA 0%",11,MUTED,true));gap(form,7);
        int[] months={2,3,6,12,18,24,36};
        HorizontalScrollView scroll=new HorizontalScrollView(this);scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout options=row();TextView[] buttons=new TextView[months.length];
        TextView estimate=text("",12,MUTED,false);
        Runnable updateEstimate=()->{
            long cents=parseAmount(amountInput.getText().toString());
            estimate.setText(cents>0?"Cuota mensual aproximada: "+money((cents+formInstallmentMonths-1)/formInstallmentMonths):
                "El importe se dividirá en "+formInstallmentMonths+" cuotas sin interés.");
        };
        for(int i=0;i<months.length;i++){
            final int value=months[i];
            TextView option=button(value+" meses",formInstallmentMonths==value?0xFFB8324F:palette.surfaceHigh,
                formInstallmentMonths==value?Color.WHITE:MUTED,()->{
                    formInstallmentMonths=value;
                    for(int j=0;j<months.length;j++){
                        buttons[j].setBackground(shape(months[j]==value?0xFFB8324F:palette.surfaceHigh,0,12));
                        buttons[j].setTextColor(months[j]==value?Color.WHITE:MUTED);
                    }
                    updateEstimate.run();
                });
            option.setTextSize(11);option.setSingleLine(true);option.setPadding(dp(10),dp(8),dp(10),dp(8));
            buttons[i]=option;
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(40));lp.rightMargin=dp(6);options.addView(option,lp);
        }
        scroll.addView(options);add(form,scroll);gap(form,7);add(form,estimate);gap(form,16);
        amountInput.addTextChangedListener(new TextWatcher(){
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count){updateEstimate.run();}
            @Override public void afterTextChanged(Editable s){}
        });
        updateEstimate.run();
    }
    private void saveTransaction(){
        long cents=parseAmount(amountInput.getText().toString());String description=descriptionInput.getText().toString().trim();
        if(cents<=0||description.isEmpty()){Toast.makeText(this,"Introduce un importe y un concepto",Toast.LENGTH_SHORT).show();return;}
        if(formType.equals("Transferencia")&&(!isRegisteredAccount(formAccount)||!isRegisteredAccount(formTransferDestination)
            ||formAccount.equals(formTransferDestination))){
            Toast.makeText(this,"Selecciona dos cuentas distintas",Toast.LENGTH_LONG).show();return;
        }
        if("Tasa 0%".equals(formType)){
            boolean validCard=false;
            for(Debt debt:debts)if("Tarjeta".equals(debt.kind)&&formAccountDebtId!=null&&debt.id==formAccountDebtId)validCard=true;
            if(!validCard){Toast.makeText(this,"Selecciona una tarjeta de crédito",Toast.LENGTH_SHORT).show();return;}
        }
        if(formType.equals("Pago de deuda")&&formDebtId==null){Toast.makeText(this,"Selecciona la deuda",Toast.LENGTH_SHORT).show();return;}
        if(formType.equals("Pago de deuda"))for(Debt debt:debts)if(debt.id==formDebtId&&cents>debt.openingBalanceCents){Toast.makeText(this,"El pago supera el saldo de la deuda",Toast.LENGTH_SHORT).show();return;}
        Transaction t=new Transaction();t.amountCents=cents;t.description=description;t.type=formType;t.category=formType.equals("Pago de deuda")?"Pago de deudas":formType.equals("Transferencia")?"Transferencia":formCategory;
        t.account=formAccount;t.note=noteInput==null?null:noteInput.getText().toString().trim();t.source="manual";t.status="confirmed";
        t.transferToAccount="Transferencia".equals(formType)?formTransferDestination:null;
        t.debtId=formType.equals("Pago de deuda")?formDebtId:TransactionTypes.isExpense(formType)?formAccountDebtId:null;
        t.installmentMonths="Tasa 0%".equals(formType)?formInstallmentMonths:0;
        t.occurredAt=formDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        t.applyLegalDeductions=formType.equals("Ingreso")&&formCategory.equals("Salario")&&formApplyLegalDeductions;
        if(formType.equals("Pago de deuda"))model.payDebt(t);else if(TransactionTypes.isCardPurchase(formType,formAccountDebtId))model.addCardPurchase(t);else model.add(t);
        formDebtId=null;formAccountDebtId=null;formTransferDestination=null;formDate=LocalDate.now();formCategory=settings.defaultExpenseCategory();formApplyLegalDeductions=true;formAccount=settings.defaultAccount();formAmount="";formDescription="";formNote="";formInstallmentMonths=6;
        transitionTo(backStack.isEmpty()?"accounts":backStack.pop());
    }
    private void profileSettings(){
        LinearLayout box=card(content,CARD,BORDER);
        add(box,text("Perfil",19,WHITE,true));gap(box,14);
        LinearLayout identity=row();identity.setGravity(Gravity.CENTER_VERTICAL);
        String name=cloud.signedIn()?cloud.name().trim():"Invitado";
        String initials="I";
        if(cloud.signedIn()&&!name.isEmpty()){
            String[] parts=name.split("\\s+");
            initials=parts[0].substring(0,1).toUpperCase(spanish)+(parts.length>1?parts[parts.length-1].substring(0,1).toUpperCase(spanish):"");
        }
        TextView avatar=text(initials,19,palette.accentText,true);avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(shape(palette.accent,0,12));
        LinearLayout.LayoutParams avatarLp=new LinearLayout.LayoutParams(dp(54),dp(54));avatarLp.rightMargin=dp(13);
        identity.addView(avatar,avatarLp);
        LinearLayout labels=column();add(labels,text(name,17,WHITE,true));
        if(cloud.signedIn()){gap(labels,2);add(labels,text(cloud.email(),13,MUTED,false));}
        identity.addView(labels,new LinearLayout.LayoutParams(0,-2,1));add(box,identity);gap(box,14);
        if(cloud.signedIn()){
            add(box,button("Cerrar sesión",palette.surfaceLow,MUTED,()->{cloud.logout();render();}));gap(box,8);
        }else{
            add(box,button("Crear cuenta",palette.surfaceHigh,WHITE,()->cloudAuth(true)));gap(box,8);
            add(box,button("Iniciar sesión",palette.surfaceHigh,WHITE,()->cloudAuth(false)));gap(box,8);
        }
        LinearLayout backupActions=row();
        boolean available=cloud.signedIn();
        TextView backup=button("Respaldar",available?palette.surfaceHigh:palette.surfaceLow,
            available?WHITE:MUTED,()->{if(requireBackupAccount())createCloudBackup();});
        TextView restore=button("Restaurar",available?palette.surfaceHigh:palette.surfaceLow,
            available?WHITE:MUTED,()->{if(requireBackupAccount())chooseCloudBackup();});
        LinearLayout.LayoutParams left=new LinearLayout.LayoutParams(0,-2,1);left.rightMargin=dp(5);
        LinearLayout.LayoutParams right=new LinearLayout.LayoutParams(0,-2,1);right.leftMargin=dp(5);
        backupActions.addView(backup,left);backupActions.addView(restore,right);add(box,backupActions);
    }
    private boolean requireBackupAccount(){
        if(!cloud.signedIn()){
            showDialog(titledDialog("Cuenta necesaria")
                .setMessage("Necesitas crear una cuenta para respaldar o restaurar tus datos.")
                .setNegativeButton("Cerrar",null)
                .setNeutralButton("Iniciar sesión",(d,w)->cloudAuth(false))
                .setPositiveButton("Crear cuenta",(d,w)->cloudAuth(true)));
            return false;
        }
        if(!cloud.hasBackupSecret()){
            Toast.makeText(this,"Inicia sesión de nuevo para activar tus respaldos",Toast.LENGTH_LONG).show();
            cloudAuth(false);return false;
        }
        return true;
    }
    private void cloudAuth(boolean create){
        LinearLayout form=column();form.setPadding(dp(24),0,dp(24),dp(8));
        EditText first=field("Nombre",false),last=field("Apellido",false);
        if(create){add(form,first);gap(form,8);add(form,last);gap(form,8);}
        EditText email=field("Correo electrónico",false);
        email.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        add(form,email);gap(form,8);
        EditText password=passwordField("Contraseña (mínimo 6 caracteres)");add(form,password);
        AlertDialog dialog=titledDialog(create?"Crear cuenta":"Iniciar sesión").setView(form)
            .setNegativeButton("Cancelar",null).setPositiveButton(create?"Crear":"Entrar",null).create();
        dialog.setOnShowListener(ignored->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String firstName=first.getText().toString().trim(),lastName=last.getText().toString().trim();
            String address=email.getText().toString().trim(),secret=password.getText().toString();
            if((create&&(firstName.isEmpty()||lastName.isEmpty()))||!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()||secret.length()<6){
                Toast.makeText(this,"Completa nombre, correo y contraseña de al menos 6 caracteres",Toast.LENGTH_LONG).show();return;
            }
            dialog.dismiss();Toast.makeText(this,"Conectando…",Toast.LENGTH_SHORT).show();
            new Thread(()->{
                Exception failure=null;try{cloud.authenticate(create,firstName,lastName,address,secret);}catch(Exception error){failure=error;}
                Exception result=failure;runOnUiThread(()->{
                    if(result==null){render();Toast.makeText(this,"Cuenta lista para respaldos",Toast.LENGTH_SHORT).show();}
                    else Toast.makeText(this,"No se pudo acceder: "+result.getMessage(),Toast.LENGTH_LONG).show();
                });
            },"kromer-cloud-auth").start();
        }));presentDialog(dialog);
    }
    private void createCloudBackup(){
        char[] secret;
        try{secret=cloud.backupPassword();}
        catch(Exception error){Toast.makeText(this,"Inicia sesión de nuevo para respaldar",Toast.LENGTH_LONG).show();return;}
        Toast.makeText(this,"Cifrando respaldo…",Toast.LENGTH_SHORT).show();
        model.createEncryptedBackup(secret,(data,error)->{
            if(error!=null){Toast.makeText(this,"No se pudo crear el respaldo",Toast.LENGTH_LONG).show();return;}
            new Thread(()->{
                Exception failure=null;try{cloud.upload(data);}catch(Exception problem){failure=problem;}
                Exception result=failure;runOnUiThread(()->Toast.makeText(this,result==null?
                    "Respaldo guardado en el servidor":"No se pudo subir: "+result.getMessage(),Toast.LENGTH_LONG).show());
            },"kromer-cloud-upload").start();
        });
    }
    private void chooseCloudBackup(){
        Toast.makeText(this,"Buscando respaldos…",Toast.LENGTH_SHORT).show();
        new Thread(()->{
            JSONArray backups=null;Exception failure=null;
            try{backups=cloud.backups();}catch(Exception error){failure=error;}
            JSONArray found=backups;Exception result=failure;runOnUiThread(()->{
                if(result!=null){Toast.makeText(this,"No se pudieron cargar: "+result.getMessage(),Toast.LENGTH_LONG).show();return;}
                if(found.length()==0){Toast.makeText(this,"No hay respaldos guardados",Toast.LENGTH_LONG).show();return;}
                String[] labels=new String[Math.min(2,found.length())];
                for(int i=0;i<labels.length;i++){
                    JSONObject item=found.optJSONObject(i);String date=item.optString("createdAt","");
                    try{labels[i]=BackupDateFormatter.format(date);}
                    catch(RuntimeException invalidDate){labels[i]="Respaldo "+(i+1);}
                }
                showDialog(titledDialog("Restaurar respaldo").setItems(labels,(dialog,which)->{
                    String id=found.optJSONObject(which).optString("id","");downloadCloudBackup(id);
                }));
            });
        },"kromer-cloud-list").start();
    }
    private void downloadCloudBackup(String id){
        Toast.makeText(this,"Descargando respaldo…",Toast.LENGTH_SHORT).show();
        new Thread(()->{
            byte[] data=null;Exception failure=null;try{data=cloud.download(id);}catch(Exception error){failure=error;}
            byte[] encrypted=data;Exception result=failure;runOnUiThread(()->{
                if(result!=null){Toast.makeText(this,"No se pudo descargar: "+result.getMessage(),Toast.LENGTH_LONG).show();return;}
                previewCloudBackup(encrypted);
            });
        },"kromer-cloud-download").start();
    }
    private void previewCloudBackup(byte[] encrypted){
        char[] secret;
        try{secret=cloud.backupPassword();}
        catch(Exception error){Toast.makeText(this,"Inicia sesión de nuevo para restaurar",Toast.LENGTH_LONG).show();return;}
        model.previewEncryptedBackup(encrypted,secret,(snapshot,error)->{
            if(error!=null){restoreCloudPassword(encrypted);return;}
            confirmCloudRestore(snapshot);
        });
    }
    private void restoreCloudPassword(byte[] encrypted){
        EditText password=passwordField("Contraseña del respaldo");
        LinearLayout form=column();form.setPadding(dp(24),0,dp(24),dp(8));add(form,password);
        AlertDialog dialog=titledDialog("Abrir respaldo").setView(form).setNegativeButton("Cancelar",null).setPositiveButton("Continuar",null).create();
        dialog.setOnShowListener(ignored->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            char[] secret=password.getText().toString().toCharArray();dialog.dismiss();
            model.previewEncryptedBackup(encrypted,secret,(snapshot,error)->{
                if(error!=null){Toast.makeText(this,"Contraseña incorrecta o respaldo dañado",Toast.LENGTH_LONG).show();return;}
                confirmCloudRestore(snapshot);
            });
        }));presentDialog(dialog);
    }
    private void confirmCloudRestore(com.kromer.app.data.BackupJson.Snapshot snapshot){
        String message="Contiene "+snapshot.transactions.size()+" movimientos, "+snapshot.accounts.size()+
            " cuentas y "+snapshot.debts.size()+" deudas. Reemplazará los datos locales de este dispositivo.";
        showDialog(titledDialog("Restaurar respaldo").setMessage(message).setNegativeButton("Cancelar",null)
            .setPositiveButton("Reemplazar",(d,w)->model.restore(snapshot,(done,restoreError)->{
                if(restoreError!=null){Toast.makeText(this,"No se pudo restaurar",Toast.LENGTH_LONG).show();return;}
                appearance=getSharedPreferences("kromer_settings",MODE_PRIVATE).getString("appearance","dark");
                AppCompatDelegate.setDefaultNightMode(appearanceMode(appearance));recreate();
                Toast.makeText(this,"Respaldo restaurado",Toast.LENGTH_LONG).show();
            })));
    }
    private void settingsMenuEntry(String key,String symbol,String title,String subtitle,
                                   java.util.function.Consumer<LinearLayout> populate){
        LinearLayout tile=card(content,palette.surfaceHigh,BORDER);
        tile.setPadding(dp(16),dp(14),dp(14),dp(14));
        LinearLayout line=row();
        TextView icon=text(symbol,23,palette.secondary,false);icon.setGravity(Gravity.CENTER);
        icon.setBackground(shape(palette.surfaceLow,0,13));
        LinearLayout.LayoutParams iconLp=new LinearLayout.LayoutParams(dp(42),dp(42));iconLp.rightMargin=dp(14);
        line.addView(icon,iconLp);
        LinearLayout labels=column();add(labels,text(title,16,WHITE,false));
        if(subtitle!=null&&!subtitle.isEmpty()){
            gap(labels,2);TextView detail=text(subtitle,12,MUTED,false);
            detail.setSingleLine(true);detail.setEllipsize(android.text.TextUtils.TruncateAt.END);add(labels,detail);
        }
        line.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        ChevronView indicator=new ChevronView(false);
        boolean initiallyExpanded=expandedSettings.contains(key);
        line.addView(indicator,new LinearLayout.LayoutParams(dp(30),dp(36)));
        add(tile,line);

        bindDisclosure(tile,line,indicator,initiallyExpanded,expanded->{
            if(expanded)expandedSettings.add(key);
            else expandedSettings.remove(key);
        },(body,close)->populate.accept(body));
        line.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo info){
                super.onInitializeAccessibilityNodeInfo(host,info);
                info.setText(subtitle==null?title:title+", "+subtitle);
                if(Build.VERSION.SDK_INT>=30)info.setStateDescription(expandedSettings.contains(key)?"Expandido":"Contraído");
            }
        });
    }
    private void settingsSubmenu(LinearLayout parent,String title,
                                 java.util.function.BiConsumer<LinearLayout,Runnable> populate){
        LinearLayout heading=row();
        heading.setPadding(dp(12),0,dp(5),0);
        heading.setBackground(shape(palette.surfaceLow,0,12));
        heading.addView(text(title,13,WHITE,true),new LinearLayout.LayoutParams(0,-2,1));
        ChevronView indicator=new ChevronView(false);
        heading.addView(indicator,new LinearLayout.LayoutParams(dp(30),dp(36)));
        add(parent,heading);
        bindDisclosure(parent,heading,indicator,false,null,populate);
        gap(parent,8);
    }
    private void bindDisclosure(LinearLayout parent,LinearLayout heading,ChevronView indicator,
                                        boolean initiallyExpanded,java.util.function.Consumer<Boolean> onToggle,
                                        java.util.function.BiConsumer<LinearLayout,Runnable> populate){
        FrameLayout reveal=new FrameLayout(this);
        LinearLayout body=column();
        body.setPadding(0,dp(12),0,dp(10));
        reveal.addView(body,new FrameLayout.LayoutParams(-1,-2));
        reveal.setVisibility(initiallyExpanded?View.VISIBLE:View.GONE);
        add(parent,reveal);

        indicator.setRotation(initiallyExpanded?180:0);
        boolean[] expanded={initiallyExpanded};
        if(Build.VERSION.SDK_INT>=30)heading.setStateDescription(initiallyExpanded?"Expandido":"Contraído");
        android.animation.ValueAnimator[] running={null};
        heading.setOnClickListener(v->{
            boolean expand=expanded[0]=!expanded[0];
            if(Build.VERSION.SDK_INT>=30)heading.setStateDescription(expand?"Expandido":"Contraído");
            if(onToggle!=null)onToggle.accept(expand);
            if(!expand&&body.findFocus() instanceof EditText){
                View focused=body.findFocus();
                ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(focused.getWindowToken(),0);
                focused.clearFocus();
            }
            if(running[0]!=null)running[0].cancel();
            int from=reveal.getVisibility()==View.GONE?0:reveal.getLayoutParams().height;
            if(from<0)from=reveal.getHeight();
            body.measure(View.MeasureSpec.makeMeasureSpec(parent.getWidth()-parent.getPaddingLeft()-parent.getPaddingRight(),View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
            int fullHeight=body.getMeasuredHeight();
            body.getLayoutParams().height=fullHeight;
            reveal.getLayoutParams().height=from;
            reveal.setVisibility(View.VISIBLE);
            reveal.setAlpha(fullHeight==0?1f:Math.min(1f,from/(float)fullHeight));
            indicator.animate().rotation(expand?180:0).setDuration(240)
                .setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator()).start();
            android.animation.ValueAnimator transition=android.animation.ValueAnimator.ofInt(from,expand?fullHeight:0);
            running[0]=transition;
            transition.setDuration(240);
            transition.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
            transition.addUpdateListener(frame->{
                int height=(int)frame.getAnimatedValue();
                reveal.getLayoutParams().height=height;
                reveal.setAlpha(fullHeight==0?1f:Math.min(1f,height/(float)fullHeight));
                reveal.requestLayout();
            });
            transition.addListener(new android.animation.AnimatorListenerAdapter(){
                private boolean cancelled;
                @Override public void onAnimationCancel(android.animation.Animator animation){cancelled=true;}
                @Override public void onAnimationEnd(android.animation.Animator animation){
                    if(cancelled)return;
                    running[0]=null;
                    body.getLayoutParams().height=-2;
                    reveal.getLayoutParams().height=-2;
                    reveal.setVisibility(expand?View.VISIBLE:View.GONE);
                    reveal.setAlpha(1f);
                    reveal.requestLayout();
                    scheduleGlassBackdropRefresh();
                }
            });
            transition.start();
        });
        populate.accept(body,()->{if(expanded[0])heading.performClick();});
    }
    private void settings(){
        String paletteName=getSharedPreferences("kromer_settings",MODE_PRIVATE).getString("theme_palette","default");
        paletteName="ice".equals(paletteName)?"Rey Helado":"pixies".equals(paletteName)?"Pixies":"Kromer";
        String appearanceName="light".equals(appearance)?"Claro":"system".equals(appearance)?"Sistema":"Oscuro";
        profileSettings();
        settingsMenuEntry("appearance","◐","Apariencia",appearanceName,body->{
            add(body,text("Elige entre modo oscuro, claro o el que use tu teléfono.",13,MUTED,false));
            gap(body,10);
            appearanceSelector(body);
        });
        settingsMenuEntry("palette","✦","Paleta de colores",paletteName,this::themeSelector);
        settingsMenuEntry("salary","%","Estrategias",settings.monthlySalaryCents()>0?
            money(settings.monthlySalaryCents())+" · "+settings.debtSalaryPercent()+"% para deudas":"Configurar salario y porcentaje",
            this::strategySettings);
        settingsMenuEntry("reminders","◷","Recordatorios de tarjetas","Fechas de corte y pago",this::reminderSettings);
        settingsMenuEntry("defaults","◇","Valores predeterminados","Cuenta, categoría y vista inicial",this::defaultSettings);
        settingsMenuEntry("budgets","▥","Alertas de presupuesto",settings.budgetEnabled()?"Activadas":"Desactivadas",this::budgetSettings);
        settingsMenuEntry("banking","✉","Mensajes bancarios",settings.bankEnabled()?"Detección por SMS activada":"Detección por SMS desactivada",
            this::bankingSettings);
        settingsMenuEntry("about","ⓘ","Acerca de Klazz","Información de la aplicación",
            body->add(body,text("Versión inicial · Java + Room",14,MUTED,false)));
    }
    private void strategySettings(LinearLayout salary){
        add(salary,text(settings.monthlySalaryCents()>0?money(settings.monthlySalaryCents()):"Sin configurar",18,WHITE,true));gap(salary,6);
        add(salary,text(settings.monthlySalaryCents()>0?
            "Hasta "+money(settings.monthlyDebtCapCents())+" al mes para deudas.":
            "Añade tu salario mensual para calcular el plan de deudas.",13,MUTED,false));gap(salary,12);
        settingsSubmenu(salary,"Editar salario",this::editSalary);
        gap(salary,12);
        TextView allocation=text("Destinar a deudas: "+settings.debtSalaryPercent()+"%",13,WHITE,true);
        add(salary,allocation);gap(salary,4);
        SeekBar debtPercent=new SeekBar(this);debtPercent.setMax(100);debtPercent.setProgress(settings.debtSalaryPercent());
        debtPercent.setProgressTintList(ColorStateList.valueOf(palette.accent));
        debtPercent.setThumbTintList(ColorStateList.valueOf(palette.accent));
        debtPercent.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            @Override public void onProgressChanged(SeekBar bar,int progress,boolean fromUser){
                if(fromUser)allocation.setText("Destinar a deudas: "+progress+"%");
            }
            @Override public void onStartTrackingTouch(SeekBar bar){}
            @Override public void onStopTrackingTouch(SeekBar bar){
                settings.setDebtSalaryPercent(bar.getProgress());render();
            }
        });add(salary,debtPercent);
        gap(salary,12);
        add(salary,button("Incluir préstamos personales: "+(settings.includePersonalLoansInStrategies()?"Sí":"No"),
            palette.surfaceHigh,WHITE,()->{
                settings.setIncludePersonalLoansInStrategies(!settings.includePersonalLoansInStrategies());render();
            }));
        gap(salary,6);
        add(salary,text("Por defecto, los préstamos quedan fuera del plan porque tienen su propia cuota mensual.",12,MUTED,false));
    }
    private void reminderSettings(LinearLayout reminders){
        if(Build.VERSION.SDK_INT>=33&&ContextCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED){
            add(reminders,button("Permitir notificaciones",palette.surfaceHigh,WHITE,
                ()->notificationPermissionPicker.launch(Manifest.permission.POST_NOTIFICATIONS)));
        }else add(reminders,text("Notificaciones permitidas",14,MUTED,false));
    }
    private void defaultSettings(LinearLayout defaults){
        add(defaults,text("Se aplican automáticamente al crear movimientos nuevos.",13,MUTED,false));gap(defaults,10);
        settingsSubmenu(defaults,"Cuenta habitual: "+settings.defaultAccount(),(body,close)->{
            ArrayList<String> choices=new ArrayList<>();
            choices.add("Efectivo");
            for(Account account:accounts)choices.add(account.name);
            settingsChoices(body,choices,settings.defaultAccount(),selected->settings.setDefaultAccount(selected));
        });
        settingsSubmenu(defaults,"Categoría de gastos: "+settings.defaultExpenseCategory(),(body,close)->
            settingsChoices(body,java.util.Arrays.asList(AppSettings.CATEGORIES),settings.defaultExpenseCategory(),
                selected->settings.setDefaultExpenseCategory(selected)));
        String currentView=settings.defaultYearly()?"Año":"Mes";
        settingsSubmenu(defaults,"Vista inicial: "+currentView,(body,close)->
            settingsChoices(body,java.util.Arrays.asList("Mes","Año"),currentView,
                selected->settings.setDefaultYearly("Año".equals(selected))));
    }
    private void settingsChoices(LinearLayout body,List<String> choices,String current,java.util.function.Consumer<String> select){
        for(String option:choices){
            boolean selected=option.equals(current);
            TextView choice=button(option,selected?palette.accent:palette.surfaceLow,
                selected?palette.accentText:WHITE,()->{select.accept(option);render();});
            compactAction(choice);
            add(body,choice);
            gap(body,6);
        }
    }
    private void budgetSettings(LinearLayout budgetOptions){
        add(budgetOptions,text("Define límites por categoría y cuándo quieres recibir avisos.",13,MUTED,false));gap(budgetOptions,10);
        add(budgetOptions,button("Mostrar alertas: "+(settings.budgetEnabled()?"Sí":"No"),palette.surfaceHigh,WHITE,()->{settings.setBudgetEnabled(!settings.budgetEnabled());render();}));gap(budgetOptions,8);
        settingsSubmenu(budgetOptions,"Avisar al: "+settings.budgetThreshold()+"%",(body,close)->
            settingsChoices(body,java.util.Arrays.asList("80%","100%"),settings.budgetThreshold()+"%",
                selected->settings.setBudgetThreshold("100%".equals(selected)?100:80)));
        for(String category:AppSettings.CATEGORIES){
            long limit=settings.budget(category);
            LinearLayout budgetRow=row();budgetRow.setGravity(Gravity.CENTER_VERTICAL);
            budgetRow.setPadding(dp(12),dp(10),dp(12),dp(10));
            budgetRow.setBackground(shape(palette.surfaceLow,0,12));
            budgetRow.addView(new CategoryIconView(this,category,palette.secondary),
                new LinearLayout.LayoutParams(dp(22),dp(22)));
            TextView categoryName=text(category,13,WHITE,true);
            LinearLayout.LayoutParams categoryLp=new LinearLayout.LayoutParams(0,-2,1);
            categoryLp.leftMargin=dp(10);budgetRow.addView(categoryName,categoryLp);
            budgetRow.addView(text(limit>0?money(limit):"Sin límite",12,MUTED,false));
            ChevronView indicator=new ChevronView(false);
            budgetRow.addView(indicator,new LinearLayout.LayoutParams(dp(26),dp(26)));
            add(budgetOptions,budgetRow);
            bindDisclosure(budgetOptions,budgetRow,indicator,false,null,
                (body,close)->editBudget(category,body,close));
            gap(budgetOptions,6);
        }
    }
    private void bankingSettings(LinearLayout banking){
        add(banking,text("Detecta compras por palabras clave e importe en el texto. Cada compra queda pendiente de revisión; el SMS completo no se guarda.",14,MUTED,false));gap(banking,12);
        if(settings.bankEnabled()){
            add(banking,button("Detectar compras por SMS: Sí",palette.surfaceHigh,WHITE,()->{
                settings.setBankEnabled(false);
                render();
            }));
            gap(banking,8);
        }else settingsSubmenu(banking,"Detectar compras por SMS: No",this::enableBankSms);
        settingsSubmenu(banking,"Palabras clave",this::editBankKeywords);
        if(settings.bankEnabled())settingsSubmenu(banking,"Buscar mensajes por período",this::smsScanOptions);
    }
    private void maybeRequestCardNotifications(){
        if(Build.VERSION.SDK_INT<33||notificationPermissionPicker==null)return;
        if(ContextCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)return;
        boolean hasCard=false;for(Debt d:debts)if("Tarjeta".equals(d.kind)&&d.cutDay>0){hasCard=true;break;}
        if(!hasCard)return;
        android.content.SharedPreferences prefs=getSharedPreferences("kromer_notifications",MODE_PRIVATE);
        if(prefs.getBoolean("permission_asked",false))return;
        prefs.edit().putBoolean("permission_asked",true).apply();
        notificationPermissionPicker.launch(Manifest.permission.POST_NOTIFICATIONS);
    }
    private void editSalary(LinearLayout form,Runnable close){
        EditText amount=field("Salario mensual neto (USD)",true);
        long current=settings.monthlySalaryCents();
        if(current>0)amount.setText(decimal(current));
        add(form,text("El plan usará como máximo el porcentaje que elijas en Estrategias. Deja el campo vacío para quitar el salario.",13,MUTED,false));
        gap(form,10);
        addSettingsEditor(form,amount,close,()->{
            String raw=amount.getText().toString().trim();
            long cents=raw.isEmpty()?0:parseAmount(raw);
            if((!raw.isEmpty()&&cents<=0)||cents>1_000_000_000_000L){
                amount.setError("Introduce un salario válido");
                return;
            }
            settings.setMonthlySalaryCents(cents);
            close.run();
            render();
        });
    }
    private void editBudget(String category,LinearLayout form,Runnable close){
        EditText amount=field("Límite mensual (USD), 0 para quitar",true);
        long current=settings.budget(category);
        if(current>0)amount.setText(decimal(current));
        addSettingsEditor(form,amount,close,()->{
            String raw=amount.getText().toString().trim();
            if(!validMoney(raw,true)){
                amount.setError("Introduce un importe válido");
                return;
            }
            settings.setBudget(category,parseAmount(raw));
            close.run();
            render();
        });
    }
    private void editBankKeywords(LinearLayout form,Runnable close){
        EditText input=field("Ej. compra, consumo",false);
        input.setSingleLine(false);
        input.setMinLines(3);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setTypeface(bodyFont);
        input.setText(settings.bankKeywords());
        add(form,text("Separa las palabras o frases con comas. Los abonos y envíos Transfer365 se reconocen por su texto bancario.",13,MUTED,false));
        gap(form,10);
        addSettingsEditor(form,input,close,()->{
            settings.setBankKeywords(input.getText().toString());
            close.run();
            render();
        });
    }
    private void addSettingsEditor(LinearLayout form,EditText input,Runnable close,Runnable save){
        String original=input.getText().toString();
        add(form,input);
        gap(form,10);
        addActionPair(form,button("Cancelar",palette.surfaceHigh,WHITE,()->{
            input.setText(original);
            input.setError(null);
            close.run();
        }),button("Guardar",palette.accent,palette.accentText,save));
    }
    private boolean smsPermissionsGranted(){
        return ContextCompat.checkSelfPermission(this,Manifest.permission.READ_SMS)==PackageManager.PERMISSION_GRANTED
            &&ContextCompat.checkSelfPermission(this,Manifest.permission.RECEIVE_SMS)==PackageManager.PERMISSION_GRANTED;
    }
    private void enableBankSms(LinearLayout body,Runnable close){
        add(body,text("Klazz buscará avisos de compra y transferencias en tus SMS para crear borradores. El mensaje completo no se guarda.",13,MUTED,false));
        gap(body,10);
        addActionPair(body,button("Cancelar",palette.surfaceHigh,WHITE,close),
            button("Activar",palette.accent,palette.accentText,()->{
                close.run();
                if(smsPermissionsGranted()){settings.setBankEnabled(true);render();}
                else smsPermissionPicker.launch(new String[]{Manifest.permission.READ_SMS,Manifest.permission.RECEIVE_SMS});
            }));
    }
    private void smsScanOptions(LinearLayout body,Runnable close){
        LocalDate today=LocalDate.now();
        LocalDate lastMonth=today.minusMonths(1).withDayOfMonth(1);
        addSmsScanOption(body,"Mes actual",today.withDayOfMonth(1),today,close);
        addSmsScanOption(body,"Mes anterior",lastMonth,lastMonth.plusMonths(1).minusDays(1),close);
        addSmsScanOption(body,"Últimos 3 meses",today.minusMonths(3),today,close);
        addSmsScanOption(body,"Últimos 6 meses",today.minusMonths(6),today,close);
        settingsSubmenu(body,"Personalizado",this::customSmsRange);
    }
    private void addSmsScanOption(LinearLayout body,String label,LocalDate from,LocalDate through,Runnable close){
        TextView option=button(label,palette.surfaceLow,WHITE,()->{close.run();scanRecentSms(from,through);});
        compactAction(option);
        add(body,option);
        gap(body,6);
    }
    private void customSmsRange(LinearLayout body,Runnable close){
        LocalDate today=LocalDate.now();
        LocalDate[] from={today.minusMonths(1)},through={today};
        TextView fromLabel=text("",13,MUTED,true),throughLabel=text("",13,MUTED,true);
        DateTimeFormatter format=DateTimeFormatter.ofPattern("d MMM yyyy",spanish);
        Runnable update=()->{
            fromLabel.setText("Desde: "+from[0].format(format));
            throughLabel.setText("Hasta: "+through[0].format(format));
        };
        update.run();
        add(body,fromLabel);
        gap(body,6);
        settingsSubmenu(body,"Elegir fecha inicial",(calendar,collapse)->
            addRangeCalendar(calendar,from[0],date->{from[0]=date;update.run();collapse.run();}));
        add(body,throughLabel);
        gap(body,6);
        settingsSubmenu(body,"Elegir fecha final",(calendar,collapse)->
            addRangeCalendar(calendar,through[0],date->{through[0]=date;update.run();collapse.run();}));
        addActionPair(body,button("Cancelar",palette.surfaceHigh,WHITE,close),
            button("Buscar",palette.accent,palette.accentText,()->{
                if(from[0].isAfter(through[0])){
                    Toast.makeText(this,"La fecha inicial debe ser anterior o igual a la final",Toast.LENGTH_SHORT).show();
                    return;
                }
                close.run();
                scanRecentSms(from[0],through[0]);
            }));
    }
    private void scanRecentSms(LocalDate from,LocalDate through){
        if(!settings.bankEnabled()||!smsPermissionsGranted()){
            Toast.makeText(this,"Activa la detección y concede permiso de SMS",Toast.LENGTH_LONG).show();return;
        }
        Toast.makeText(this,"Buscando avisos bancarios…",Toast.LENGTH_SHORT).show();
        new Thread(()->{
            int imported=0;Exception failure=null;
            String[] columns={Telephony.Sms.ADDRESS,Telephony.Sms.BODY,Telephony.Sms.DATE};
            long since=from.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            long before=through.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            try(Cursor cursor=getContentResolver().query(Telephony.Sms.Inbox.CONTENT_URI,columns,
                Telephony.Sms.DATE+">=? AND "+Telephony.Sms.DATE+"<?",
                new String[]{String.valueOf(since),String.valueOf(before)},Telephony.Sms.DATE+" DESC")){
                if(cursor!=null){
                    while(cursor.moveToNext()){
                        String sender=cursor.getString(0);
                        if(BankSmsImporter.importMessage(this,sender,cursor.getString(1),cursor.getLong(2)))imported++;
                    }
                }
            }catch(Exception error){failure=error;}
            int count=imported;Exception problem=failure;
            runOnUiThread(()->Toast.makeText(this,problem==null?
                count+" transacciones nuevas enviadas a revisión":"No se pudieron leer los SMS; revisa el permiso",Toast.LENGTH_LONG).show());
        },"kromer-sms-scan").start();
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
                        AppCompatDelegate.setDefaultNightMode(appearanceMode(appearance));recreate();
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
        importBankMessage(message);
    }
    private void importBankMessage(String sharedText){
        LinearLayout form=column();form.setPadding(dp(24),0,dp(24),dp(8));
        add(form,text("El texto debe contener una palabra clave y un importe USD. Solo se guardará un borrador, no el mensaje completo.",13,MUTED,false));gap(form,12);
        EditText sender=field("Remitente (opcional)",false),message=field("Texto del aviso de compra",false);
        message.setSingleLine(false);message.setMinLines(4);message.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        message.setTypeface(bodyFont);message.setText(sharedText);
        add(form,sender);gap(form,8);add(form,message);
        AlertDialog dialog=titledDialog("Importar mensaje").setView(form).setNegativeButton("Cancelar",null).setPositiveButton("Crear borrador",null).create();
        dialog.setOnShowListener(ignored->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String name=sender.getText().toString().trim(),body=message.getText().toString();
            BankMessageParser.Parsed parsed=BankMessageParser.parse(name.isEmpty()?"Compartido":name,body,settings.bankKeywords());
            if(parsed==null){Toast.makeText(this,"No se encontró una compra y un importe USD válidos",Toast.LENGTH_LONG).show();return;}
            Transaction draft=new Transaction();draft.occurredAt=System.currentTimeMillis();draft.amountCents=parsed.amountCents;
            draft.type=parsed.type;draft.category="Ingreso".equals(parsed.type)?"Otro ingreso":"Otros";
            draft.description=parsed.merchant==null?"Compra bancaria · "+(name.isEmpty()?"Compartido":name):parsed.merchant;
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
        animatedSelector(parent,new String[]{"dark","light","system"},new String[]{"Oscuro","Claro","Sistema"},appearance,
            value->{
                appearance=value;
                getSharedPreferences("kromer_settings",MODE_PRIVATE).edit().putString("appearance",value).apply();
                AppCompatDelegate.setDefaultNightMode(appearanceMode(value));
                recreate();
            });
    }
    private void themeSelector(LinearLayout parent){
        String selected=getSharedPreferences("kromer_settings",MODE_PRIVATE).getString("theme_palette","default");
        animatedSelector(parent,new String[]{"default","ice","pixies"},
            new String[]{"Kromer","Rey Helado","Pixies"},selected,
            value->{
                getSharedPreferences("kromer_settings",MODE_PRIVATE).edit().putString("theme_palette",value).apply();
                recreate();
            });
    }
    private void animatedSelector(LinearLayout parent,String[] values,String[] labels,String selectedValue,
                                  java.util.function.Consumer<String> onSelected){
        animatedSelector(parent,values,labels,selectedValue,onSelected,56,false);
    }
    private void animatedSelector(LinearLayout parent,String[] values,String[] labels,String selectedValue,
                                  java.util.function.Consumer<String> onSelected,int heightDp,boolean accentThumb){
        int selected=-1;for(int i=0;i<values.length;i++)if(values[i].equals(selectedValue)){selected=i;break;}
        int activeText=accentThumb?palette.accentText:palette.text;
        int inactiveText=palette.muted;
        FrameLayout track=new FrameLayout(this);track.setPadding(dp(5),dp(5),dp(5),dp(5));
        track.setBackground(shape(palette.surfaceLow,palette.border,14));
        View thumb=new View(this);thumb.setBackground(shape(accentThumb?palette.accent:palette.surfaceHigh,
            accentThumb?0:palette.border,11));
        thumb.setElevation(dp(2));
        if(selected<0)thumb.setVisibility(View.INVISIBLE);
        track.addView(thumb,new FrameLayout.LayoutParams(1,-1));
        LinearLayout options=row();TextView[] items=new TextView[values.length];String[] intended={selectedValue};
        for(int i=0;i<values.length;i++){
            final int target=i;
            TextView option=text(labels[i],values.length==4?11:12,i==selected?activeText:inactiveText,true);
            option.setSingleLine(true);
            option.setGravity(Gravity.CENTER);option.setContentDescription(labels[i]);
            options.addView(option,new LinearLayout.LayoutParams(0,-1,1));items[i]=option;
            option.setOnClickListener(v->{
                if(values[target].equals(intended[0]))return;
                intended[0]=values[target];
                for(int j=0;j<items.length;j++)items[j].setTextColor(j==target?activeText:inactiveText);
                int slot=(track.getWidth()-dp(10))/values.length;
                thumb.setVisibility(View.VISIBLE);
                thumb.animate().cancel();
                thumb.animate().translationX(target*slot).setDuration(130)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(()->onSelected.accept(values[target])).start();
            });
        }
        options.setElevation(dp(3));track.addView(options,new FrameLayout.LayoutParams(-1,-1));
        final int initialSelection=selected;
        track.addOnLayoutChangeListener((view,left,top,right,bottom,oldLeft,oldTop,oldRight,oldBottom)->{
            if(right<=left)return;
            int slot=(right-left-dp(10))/values.length;
            FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)thumb.getLayoutParams();
            if(lp.width!=slot){lp.width=slot;thumb.setLayoutParams(lp);thumb.setTranslationX(Math.max(0,initialSelection)*slot);}
        });
        parent.addView(track,new LinearLayout.LayoutParams(-1,dp(heightDp)));
    }
    private String debtLabel(Debt d){return d.kind.equals("Tarjeta")&&d.alias!=null&&!d.alias.isEmpty()?d.alias:d.name;}
}
