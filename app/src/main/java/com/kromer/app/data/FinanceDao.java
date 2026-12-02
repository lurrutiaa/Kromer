package com.kromer.app.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;
import java.util.List;

@Dao
public interface FinanceDao {
    @Query("SELECT * FROM transactions ORDER BY occurredAt DESC, id DESC") LiveData<List<Transaction>> watchTransactions();
    @Query("SELECT * FROM debts ORDER BY kind, name") LiveData<List<Debt>> watchDebts();
    @Query("SELECT * FROM accounts ORDER BY bank, name") LiveData<List<Account>> watchAccounts();
    @Query("SELECT * FROM accounts ORDER BY id") List<Account> listAccounts();
    @Query("SELECT * FROM transactions ORDER BY id") List<Transaction> listTransactions();
    @Query("SELECT * FROM debts ORDER BY id") List<Debt> listDebts();
    @Query("SELECT COUNT(*) FROM transactions WHERE sourceKey = :key") int countSourceKey(String key);
    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1") Transaction transactionById(long id);
    @Query("SELECT * FROM debts WHERE id = :id LIMIT 1") Debt debtById(long id);
    @androidx.room.Transaction default boolean insertBankDraftIfMissing(Transaction draft) {
        if (countSourceKey(draft.sourceKey) > 0) return false;
        insert(draft); return true;
    }
    @Insert long insert(Transaction value);
    @Insert long insert(Debt value);
    @Insert long insert(Account value);
    @Update void update(Transaction value);
    @Update void update(Debt value);
    @Update int update(Account value);
    @Query("UPDATE transactions SET account = :newName WHERE account = :oldName AND NOT (type = 'Gasto' AND debtId IS NOT NULL)")
    int reassignAccountTransactions(String oldName,String newName);
    @androidx.room.Transaction default void updateAccount(Account value,String previousName){
        if(update(value)!=1)throw new IllegalStateException("La cuenta ya no está disponible");
        if(!previousName.equals(value.name))reassignAccountTransactions(previousName,value.name);
    }
    @Delete int delete(Account value);
    @androidx.room.Transaction default void removeAccount(Account value){
        reassignAccountTransactions(value.name,"Cuenta eliminada · "+value.name);
        if(delete(value)!=1)throw new IllegalStateException("La cuenta ya no está disponible");
    }
    @Query("UPDATE debts SET annualInterestRateBps = :rate WHERE parentCardId = :cardId") void updateExtraRates(long cardId,int rate);
    @androidx.room.Transaction default void updateCard(Debt card){
        update(card);updateExtraRates(card.id,card.annualInterestRateBps);
    }
    @Delete void delete(Transaction value);
    @Query("DELETE FROM transactions WHERE status = 'draft' AND id IN (:ids)") int deleteDrafts(List<Long> ids);
    @Delete void delete(Debt value);
    @Query("UPDATE transactions SET debtId = NULL WHERE debtId = :id") void detachTransactions(long id);
    @Query("SELECT * FROM debts WHERE parentCardId = :cardId") List<Debt> extrasForCard(long cardId);
    @androidx.room.Transaction default void removeDebt(Debt value) {
        for(Debt extra:extrasForCard(value.id)){
            detachTransactions(extra.id);delete(extra);
        }
        detachTransactions(value.id);
        delete(value);
    }
    @Query("DELETE FROM transactions") void deleteAllTransactions();
    @Query("DELETE FROM debts") void deleteAllDebts();
    @Query("DELETE FROM accounts") void deleteAllAccounts();
    @androidx.room.Transaction default void replaceAll(List<Transaction> transactions,List<Debt> debts,List<Account> accounts){
        deleteAllTransactions();deleteAllDebts();deleteAllAccounts();
        for(Debt debt:debts)insert(debt);
        for(Account account:accounts)insert(account);
        for(Transaction transaction:transactions)insert(transaction);
    }
    @Query("UPDATE debts SET openingBalanceCents = openingBalanceCents - :amount, updatedAt = :time WHERE id = :id") void applyPayment(long id, long amount, long time);
    @Query("UPDATE debts SET openingBalanceCents = openingBalanceCents + :amount, updatedAt = :time WHERE id = :id") void addToDebt(long id, long amount, long time);
    @androidx.room.Transaction default void recordPayment(Transaction payment) {
        insert(payment);
        applyPayment(payment.debtId, payment.amountCents, payment.occurredAt);
    }
    @androidx.room.Transaction default void recordCardPurchase(Transaction expense) {
        insert(expense);
        addToDebt(expense.debtId, expense.amountCents, expense.occurredAt);
    }
    @androidx.room.Transaction default boolean confirmBankDraft(Transaction reviewed) {
        Transaction current=transactionById(reviewed.id);
        if(current==null||!"draft".equals(current.status))return false;
        if(reviewed.debtId!=null){
            Debt card=debtById(reviewed.debtId);
            if(card==null||!"Tarjeta".equals(card.kind))throw new IllegalArgumentException("La tarjeta ya no está disponible");
            addToDebt(card.id,reviewed.amountCents,System.currentTimeMillis());
        }
        update(reviewed);
        return true;
    }
    @androidx.room.Transaction default void removeTransaction(Transaction value) {
        if (value.debtId != null && "Pago de deuda".equals(value.type)) addToDebt(value.debtId, value.amountCents, System.currentTimeMillis());
        if (value.debtId != null && "Gasto".equals(value.type)) applyPayment(value.debtId, value.amountCents, System.currentTimeMillis());
        delete(value);
    }
}
