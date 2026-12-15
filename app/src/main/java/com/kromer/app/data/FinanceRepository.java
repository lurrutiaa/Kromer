package com.kromer.app.data;

import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import androidx.lifecycle.LiveData;
import com.kromer.app.AppSettings;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FinanceRepository {
    private final FinanceDao dao;
    private final Context context;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    public interface Result<T>{void complete(T value,Exception error);}
    public FinanceRepository(Context context) { this.context=context.getApplicationContext();dao = FinanceDatabase.get(context).financeDao(); }
    public LiveData<List<Transaction>> transactions() { return dao.watchTransactions(); }
    public LiveData<List<Debt>> debts() { return dao.watchDebts(); }
    public LiveData<List<Account>> accounts() { return dao.watchAccounts(); }
    public void add(Account value) { io.execute(() -> dao.insert(value)); }
    public void updateAccount(Account value,String previousName,Result<Void> result){io.execute(()->{
        try{dao.updateAccount(value,previousName);post(result,null,null);}
        catch(Exception error){post(result,null,error);}
    });}
    public void deleteAccount(Account value,Result<Void> result){io.execute(()->{
        try{dao.removeAccount(value);post(result,null,null);}
        catch(Exception error){post(result,null,error);}
    });}
    public void add(Transaction value) { io.execute(() -> dao.insert(value)); }
    public void add(Debt value) { io.execute(() -> dao.insert(value)); }
    public void update(Debt value) { io.execute(() -> dao.update(value)); }
    public void updateCard(Debt value) { io.execute(() -> dao.updateCard(value)); }
    public void delete(Debt value) { io.execute(() -> dao.removeDebt(value)); }
    public void update(Transaction value) { io.execute(() -> dao.update(value)); }
    public void editTransaction(Transaction value,Result<Void> result){io.execute(()->{
        try{dao.editTransaction(value);post(result,null,null);}
        catch(Exception error){post(result,null,error);}
    });}
    public void delete(Transaction value) { io.execute(() -> dao.removeTransaction(value)); }
    public void deleteDrafts(List<Long> ids,Result<Integer> result){io.execute(()->{
        try{post(result,dao.deleteDrafts(ids),null);}
        catch(Exception error){post(result,null,error);}
    });}
    public void payDebt(Transaction payment) { io.execute(() -> dao.recordPayment(payment)); }
    public void addCardPurchase(Transaction expense) { io.execute(() -> dao.recordCardPurchase(expense)); }
    public void addCardCredit(Transaction credit,Result<Void> result){io.execute(()->{
        try{dao.recordCardCredit(credit);post(result,null,null);}
        catch(Exception error){post(result,null,error);}
    });}
    public void addBankDraft(Transaction draft,Result<Boolean> result){io.execute(()->{
        try{post(result,dao.insertBankDraftIfMissing(draft),null);}
        catch(Exception error){post(result,null,error);}
    });}
    public void confirmBankDraft(Transaction reviewed,Result<Boolean> result){io.execute(()->{
        try{post(result,dao.confirmBankDraft(reviewed),null);}
        catch(Exception error){post(result,null,error);}
    });}
    public void exportBackup(Uri uri,char[] password,Result<Void> result){io.execute(()->{
        try{
            String json=BackupJson.encode(dao.listTransactions(),dao.listDebts(),dao.listAccounts(),new AppSettings(context).toJson());
            byte[] encrypted=BackupCodec.encrypt(json,password);
            try(OutputStream stream=context.getContentResolver().openOutputStream(uri,"wt")){
                if(stream==null)throw new IllegalStateException("No se pudo abrir el archivo");stream.write(encrypted);
            }
            post(result,null,null);
        }catch(Exception error){post(result,null,error);}finally{Arrays.fill(password,'\0');}
    });}
    public void createEncryptedBackup(char[] password,Result<byte[]> result){io.execute(()->{
        try{
            String json=BackupJson.encode(dao.listTransactions(),dao.listDebts(),dao.listAccounts(),new AppSettings(context).toJson());
            post(result,BackupCodec.encrypt(json,password),null);
        }catch(Exception error){post(result,null,error);}finally{Arrays.fill(password,'\0');}
    });}
    public void previewEncryptedBackup(byte[] data,char[] password,Result<BackupJson.Snapshot> result){io.execute(()->{
        try{post(result,BackupJson.decode(BackupCodec.decrypt(data,password)),null);}
        catch(Exception error){post(result,null,error);}finally{Arrays.fill(password,'\0');}
    });}
    public void previewRestore(Uri uri,char[] password,Result<BackupJson.Snapshot> result){io.execute(()->{
        try(InputStream stream=context.getContentResolver().openInputStream(uri)){
            if(stream==null)throw new IllegalStateException("No se pudo abrir el archivo");
            ByteArrayOutputStream buffer=new ByteArrayOutputStream();byte[] chunk=new byte[8192];int count;
            while((count=stream.read(chunk))!=-1){if(buffer.size()+count>25_000_000)throw new IllegalArgumentException("Archivo demasiado grande");buffer.write(chunk,0,count);}
            BackupJson.Snapshot snapshot=BackupJson.decode(BackupCodec.decrypt(buffer.toByteArray(),password));
            post(result,snapshot,null);
        }catch(Exception error){post(result,null,error);}finally{Arrays.fill(password,'\0');}
    });}
    public void restore(BackupJson.Snapshot snapshot,Result<Void> result){io.execute(()->{
        try{
            dao.replaceAll(snapshot.transactions,snapshot.debts,snapshot.accounts);
            new AppSettings(context).applyJson(snapshot.settings);
            post(result,null,null);
        }catch(Exception error){post(result,null,error);}
    });}
    private <T> void post(Result<T> result,T value,Exception error){main.post(()->result.complete(value,error));}
}
