package com.kromer.app;

import android.app.Application;
import android.net.Uri;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import com.kromer.app.data.Debt;
import com.kromer.app.data.Account;
import com.kromer.app.data.FinanceRepository;
import com.kromer.app.data.BackupJson;
import com.kromer.app.data.Transaction;
import java.util.List;

public class FinanceViewModel extends AndroidViewModel {
    private final FinanceRepository repository;
    public final LiveData<List<Transaction>> transactions;
    public final LiveData<List<Debt>> debts;
    public final LiveData<List<Account>> accounts;
    public FinanceViewModel(@NonNull Application application) {
        super(application);
        repository = new FinanceRepository(application);
        transactions = repository.transactions();
        debts = repository.debts();
        accounts = repository.accounts();
    }
    public void add(Transaction t) { repository.add(t); }
    public void add(Debt d) { repository.add(d); }
    public void add(Account a) { repository.add(a); }
    public void updateAccount(Account a,String previousName,FinanceRepository.Result<Void> result){repository.updateAccount(a,previousName,result);}
    public void deleteAccount(Account a,FinanceRepository.Result<Void> result){repository.deleteAccount(a,result);}
    public void update(Debt d) { repository.update(d); }
    public void updateCard(Debt d) { repository.updateCard(d); }
    public void delete(Debt d) { repository.delete(d); }
    public void update(Transaction t) { repository.update(t); }
    public void editTransaction(Transaction t,FinanceRepository.Result<Void> result){repository.editTransaction(t,result);}
    public void delete(Transaction t) { repository.delete(t); }
    public void deleteDrafts(List<Long> ids,FinanceRepository.Result<Integer> result){repository.deleteDrafts(ids,result);}
    public void payDebt(Transaction t) { repository.payDebt(t); }
    public void addCardPurchase(Transaction t) { repository.addCardPurchase(t); }
    public void addCardCredit(Transaction t,FinanceRepository.Result<Void> result){repository.addCardCredit(t,result);}
    public void addBankDraft(Transaction t,FinanceRepository.Result<Boolean> result){repository.addBankDraft(t,result);}
    public void confirmBankDraft(Transaction t,FinanceRepository.Result<Boolean> result){repository.confirmBankDraft(t,result);}
    public void exportBackup(Uri uri,char[] password,FinanceRepository.Result<Void> result){repository.exportBackup(uri,password,result);}
    public void createEncryptedBackup(char[] password,FinanceRepository.Result<byte[]> result){repository.createEncryptedBackup(password,result);}
    public void previewEncryptedBackup(byte[] data,char[] password,FinanceRepository.Result<BackupJson.Snapshot> result){repository.previewEncryptedBackup(data,password,result);}
    public void previewRestore(Uri uri,char[] password,FinanceRepository.Result<BackupJson.Snapshot> result){repository.previewRestore(uri,password,result);}
    public void restore(BackupJson.Snapshot snapshot,FinanceRepository.Result<Void> result){repository.restore(snapshot,result);}
}
