package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class OnePatchBackupTest {
    private fun fixture(version:Int):Snapshot {
        val account=Account(id="bank",name="Synthetic bank",opening=10000000)
        val entry=Entry(id="old-purchase",account=account.id,amount=100000)
        return Snapshot(version=version,accounts=listOf(account),entries=listOf(entry),budgets=emptyList(),goals=emptyList(),bills=emptyList(),rules=emptyList(),categories=emptyList(),allocations=emptyList())
    }
    @Test fun olderPortableBackupsKeepIdsMoneyAndAcquireEmptyAuditMetadata() {
        val old=fixture(3)
        val restored=Backup.decrypt(Backup.encrypt(old,"synthetic-test-password"),"synthetic-test-password")
        assertEquals(old.accounts,restored.accounts);assertEquals(old.entries,restored.entries)
        assertTrue(restored.commits.isEmpty());assertTrue(restored.adjustments.isEmpty())
    }
    @Test fun newAuditSurvivesEncryptedRoundtripAndWrongPasswordFails() {
        val base=fixture(4)
        val entry=Entry(id="adjustment",type="Balance adjustment",method="balance_adjustment_out",account="bank",amount=500000,note="Synthetic reconciliation")
        val audit=BalanceAdjustment("request","bank",entry.id,9900000,9400000,-500000,entry.note,1)
        val snapshot=base.copy(entries=base.entries+entry,adjustments=listOf(audit),commits=listOf(FinancialCommit("request","balance_adjustment","hash",entry.id,1)))
        val bytes=Backup.encrypt(snapshot,"synthetic-test-password")
        val restored=Backup.decrypt(bytes,"synthetic-test-password")
        assertEquals(snapshot.adjustments,restored.adjustments);assertEquals(snapshot.commits,restored.commits)
        assertEquals(Finance.balance(base.accounts.single(),snapshot.entries),Finance.balance(restored.accounts.single(),restored.entries))
        assertTrue(runCatching {Backup.decrypt(bytes,"wrong-test-password")}.isFailure)
    }
    @Test fun duplicateOldRecordsAreRejectedBeforeRestoreCanOverwriteThem() {
        val base=fixture(4)
        val bill=Bill(id="duplicated",name="Synthetic bill",amount=100000,account="bank")
        assertTrue(runCatching {Backup.validate(base.copy(bills=listOf(bill,bill.copy(amount=200000))))}.isFailure)
        val category=Category("Food & Dining")
        assertTrue(runCatching {Backup.validate(base.copy(categories=listOf(category,Category("Other Expense",key=category.key))))}.isFailure)
    }
}
