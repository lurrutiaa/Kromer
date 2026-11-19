package com.kromer.app.data;

import android.content.Context;
import com.kromer.app.AppSettings;
import com.kromer.app.finance.BankMessageParser;

/** Import only recognized purchases by body keywords; never persist raw SMS text. */
public final class BankSmsImporter {
    private BankSmsImporter() {}

    public static boolean importMessage(Context context, String sender, String body, long receivedAt) {
        AppSettings settings = new AppSettings(context);
        if (!settings.bankEnabled()) return false;
        BankMessageParser.Parsed parsed = BankMessageParser.parse(sender, body, settings.bankKeywords());
        if (parsed == null) return false;
        Transaction draft = new Transaction();
        draft.occurredAt = receivedAt > 0 ? receivedAt : System.currentTimeMillis();
        draft.amountCents = parsed.amountCents;
        draft.type = "Gasto"; draft.category = "Otros";
        draft.description = parsed.merchant == null ? "Compra bancaria · " + sender : parsed.merchant;
        draft.account = settings.defaultAccount(); draft.source = "bank_sms";
        draft.sourceKey = parsed.sourceKey; draft.status = "draft";
        return FinanceDatabase.get(context).financeDao().insertBankDraftIfMissing(draft);
    }
}
