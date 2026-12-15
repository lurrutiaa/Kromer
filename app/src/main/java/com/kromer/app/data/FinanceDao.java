package com.kromer.app.data;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;
import com.kromer.app.finance.TransactionTypes;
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
    @Query("UPDATE transactions SET account = :newName WHERE account = :oldName AND NOT (type IN ('Gasto', 'Tasa 0%') AND debtId IS NOT NULL)")
    int reassignAccountTransactions(String oldName,String newName);
    @Query("UPDATE transactions SET transferToAccount = :newName WHERE transferToAccount = :oldName")
    int reassignTransferDestinations(String oldName,String newName);
    @androidx.room.Transaction default void updateAccount(Account value,String previousName){
        if(update(value)!=1)throw new IllegalStateException("La cuenta ya no está disponible");
        if(!previousName.equals(value.name)){
            reassignAccountTransactions(previousName,value.name);
            reassignTransferDestinations(previousName,value.name);
        }
    }
    @Delete int delete(Account value);
    @androidx.room.Transaction default void removeAccount(Account value){
        reassignAccountTransactions(value.name,"Cuenta eliminada · "+value.name);
        reassignTransferDestinations(value.name,"Cuenta eliminada · "+value.name);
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
        Debt card=debtById(expense.debtId);
        if(card==null||!"Tarjeta".equals(card.kind))throw new IllegalArgumentException("Selecciona una tarjeta");
        insert(expense);
        addToDebt(expense.debtId, expense.amountCents, expense.occurredAt);
    }
    @androidx.room.Transaction default void recordCardCredit(Transaction credit) {
        Debt card=debtById(credit.debtId);
        if(card==null||!"Tarjeta".equals(card.kind))throw new IllegalArgumentException("La tarjeta ya no está disponible");
        if(credit.amountCents<=0||credit.amountCents>card.openingBalanceCents)
            throw new IllegalArgumentException("El descuento supera el saldo de la tarjeta");
        if(credit.sourceKey!=null&&countSourceKey(credit.sourceKey)>0)
            throw new IllegalArgumentException("Ya registraste el descuento de este mes");
        insert(credit);
        applyPayment(card.id,credit.amountCents,credit.occurredAt);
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
    @androidx.room.Transaction default void editTransaction(Transaction changed) {
        Transaction current=transactionById(changed.id);
        if(current==null||!"confirmed".equals(current.status))throw new IllegalStateException("El movimiento ya no está disponible");
        if("Descuento de tarjeta".equals(current.type)||"Descuento de tarjeta".equals(changed.type))
            throw new IllegalArgumentException("El descuento se registra desde la tarjeta");
        if("Tasa 0%".equals(changed.type) && ((changed.debtId==null&&!("Tasa 0%".equals(current.type)&&current.debtId==null))||
            !(changed.installmentMonths==2||changed.installmentMonths==3||changed.installmentMonths==6||
              changed.installmentMonths==12||changed.installmentMonths==18||changed.installmentMonths==24||changed.installmentMonths==36)))
            throw new IllegalArgumentException("Elige una tarjeta y un plazo válido");
        boolean debtChanged=current.amountCents!=changed.amountCents
            ||!current.type.equals(changed.type)
            ||!java.util.Objects.equals(current.debtId,changed.debtId);
        if(debtChanged&&current.debtId!=null&&current.debtId.equals(changed.debtId)
            &&current.type.equals(changed.type)){
            Debt same=debtById(current.debtId);
            if(same==null)throw new IllegalStateException("La deuda ya no está disponible");
            long delta=changed.amountCents-current.amountCents;
            long balanceChange=TransactionTypes.isExpense(changed.type)?delta:-delta;
            if(balanceChange<0&&same.openingBalanceCents< -balanceChange)
                throw new IllegalArgumentException("El saldo actual no permite ese importe");
            if(balanceChange>0)addToDebt(same.id,balanceChange,System.currentTimeMillis());
            else if(balanceChange<0)applyPayment(same.id,-balanceChange,System.currentTimeMillis());
            update(changed);return;
        }
        if(debtChanged&&current.debtId!=null&&("Pago de deuda".equals(current.type)||TransactionTypes.isExpense(current.type))){
            Debt prior=debtById(current.debtId);
            if(prior==null)throw new IllegalStateException("La deuda original ya no está disponible");
            if("Pago de deuda".equals(current.type))addToDebt(prior.id,current.amountCents,System.currentTimeMillis());
            else{
                if(prior.openingBalanceCents<current.amountCents)throw new IllegalArgumentException("El saldo actual no permite reducir esa compra");
                applyPayment(prior.id,current.amountCents,System.currentTimeMillis());
            }
        }
        if(debtChanged&&changed.debtId!=null){
            Debt target=debtById(changed.debtId);
            if(target==null)throw new IllegalStateException("La deuda seleccionada ya no está disponible");
            if("Pago de deuda".equals(changed.type)){
                if(changed.amountCents>target.openingBalanceCents)throw new IllegalArgumentException("El pago supera el saldo de la deuda");
                applyPayment(target.id,changed.amountCents,System.currentTimeMillis());
            }else if(TransactionTypes.isExpense(changed.type)){
                if(!"Tarjeta".equals(target.kind))throw new IllegalArgumentException("Selecciona una tarjeta");
                addToDebt(target.id,changed.amountCents,System.currentTimeMillis());
            }else throw new IllegalArgumentException("El ingreso no puede vincularse a una deuda");
        }
        update(changed);
    }
    @androidx.room.Transaction default void removeTransaction(Transaction value) {
        if (value.debtId != null && "Pago de deuda".equals(value.type)) addToDebt(value.debtId, value.amountCents, System.currentTimeMillis());
        if (value.debtId != null && "Descuento de tarjeta".equals(value.type)) addToDebt(value.debtId, value.amountCents, System.currentTimeMillis());
        if (TransactionTypes.isCardPurchase(value.type,value.debtId)) applyPayment(value.debtId, value.amountCents, System.currentTimeMillis());
        delete(value);
    }
}
