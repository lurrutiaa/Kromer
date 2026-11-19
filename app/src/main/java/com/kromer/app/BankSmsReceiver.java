package com.kromer.app;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Telephony;
import android.telephony.SmsMessage;
import com.kromer.app.data.BankSmsImporter;

public final class BankSmsReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (intent == null || !Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(intent.getAction())
            || !new AppSettings(context).bankEnabled()) return;
        SmsMessage[] messages = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (messages == null || messages.length == 0 || messages[0] == null) return;
        String sender = messages[0].getDisplayOriginatingAddress();
        StringBuilder body = new StringBuilder();
        for (SmsMessage message : messages) if (message != null) body.append(message.getMessageBody());
        String text = body.toString(); long receivedAt = messages[0].getTimestampMillis();
        PendingResult pending = goAsync();
        Context app = context.getApplicationContext();
        new Thread(() -> {
            try { BankSmsImporter.importMessage(app, sender, text, receivedAt); }
            catch (RuntimeException ignored) { /* A failed import must not crash SMS delivery. */ }
            finally { pending.finish(); }
        }, "kromer-bank-sms").start();
    }
}
