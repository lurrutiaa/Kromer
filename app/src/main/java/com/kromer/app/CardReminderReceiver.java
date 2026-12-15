package com.kromer.app;

import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.core.content.ContextCompat;
import com.kromer.app.data.Debt;
import com.kromer.app.data.FinanceDatabase;
import com.kromer.app.finance.CardBilling;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class CardReminderReceiver extends BroadcastReceiver {
    private static final String CHANNEL="card_dates";

    @Override public void onReceive(Context context,Intent intent){
        int hour=intent.getIntExtra("hour",-1);
        if(hour!=CardReminderScheduler.MORNING&&hour!=CardReminderScheduler.EVENING)return;
        String scheduledDate=intent.getStringExtra("date");
        CardReminderScheduler.scheduleAfterAlarm(context,hour);
        LocalDate today=LocalDate.now();
        if(!today.toString().equals(scheduledDate))return;
        if(Build.VERSION.SDK_INT>=33&&ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)
            !=PackageManager.PERMISSION_GRANTED)return;
        PendingResult pending=goAsync();
        new Thread(()->{
            try{showReminder(context,today,hour);}finally{pending.finish();}
        },"kromer-card-reminders").start();
    }

    private void showReminder(Context context,LocalDate today,int hour){
        String key="card_reminder_"+today+"_"+hour;
        android.content.SharedPreferences sent=context.getSharedPreferences("kromer_notifications",Context.MODE_PRIVATE);
        if(sent.getBoolean(key,false))return;
        List<String> notices=new ArrayList<>();
        for(Debt debt:FinanceDatabase.get(context).financeDao().listDebts()){
            if(!"Tarjeta".equals(debt.kind)||debt.cutDay<=0)continue;
            String event=CardBilling.reminder(debt.cutDay,today,debt.paymentDueDate);
            if(event!=null&&event.startsWith("Pago")&&debt.openingBalanceCents<=0)continue;
            if(event!=null){String name=debt.alias==null||debt.alias.isEmpty()?debt.name:debt.alias;
                notices.add(name+": "+event);}
        }
        if(notices.isEmpty())return;
        NotificationManager manager=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
        if(manager==null)return;
        if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(new NotificationChannel(CHANNEL,
            "Fechas de tarjetas",NotificationManager.IMPORTANCE_DEFAULT));
        Intent open=new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent action=PendingIntent.getActivity(context,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.InboxStyle style=new Notification.InboxStyle();
        for(String notice:notices)style.addLine(notice);
        Notification notice=new Notification.Builder(context,CHANNEL)
            .setSmallIcon(R.drawable.ic_klazz_notification)
            .setContentTitle("Recordatorio de tarjetas")
            .setContentText(notices.size()==1?notices.get(0):notices.size()+" tarjetas con fechas importantes")
            .setStyle(style).setContentIntent(action).setAutoCancel(true).build();
        manager.notify(hour,notice);
        sent.edit().putBoolean(key,true).apply();
    }
}
