package com.kromer.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

public final class CardReminderScheduler {
    public static final int MORNING=8, EVENING=20;
    private CardReminderScheduler(){}

    public static void schedule(Context context){
        scheduleSlot(context,MORNING,false);
        scheduleSlot(context,EVENING,false);
    }

    public static void reschedule(Context context){
        scheduleSlot(context,MORNING,true);
        scheduleSlot(context,EVENING,true);
    }

    public static void scheduleAfterAlarm(Context context,int hour){scheduleSlot(context,hour,true);}

    private static void scheduleSlot(Context context,int hour,boolean replace){
        AlarmManager alarms=(AlarmManager)context.getSystemService(Context.ALARM_SERVICE);
        if(alarms==null)return;
        Intent lookup=new Intent(context,CardReminderReceiver.class);
        if(!replace&&PendingIntent.getBroadcast(context,hour,lookup,
            PendingIntent.FLAG_NO_CREATE|PendingIntent.FLAG_IMMUTABLE)!=null)return;
        LocalDate date=LocalDate.now();
        long trigger=date.atTime(LocalTime.of(hour,0)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        if(trigger<=System.currentTimeMillis()+1000){date=date.plusDays(1);
            trigger=date.atTime(LocalTime.of(hour,0)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();}
        Intent intent=new Intent(context,CardReminderReceiver.class).putExtra("hour",hour).putExtra("date",date.toString());
        PendingIntent pending=PendingIntent.getBroadcast(context,hour,intent,
            PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,trigger,pending);
    }
}
