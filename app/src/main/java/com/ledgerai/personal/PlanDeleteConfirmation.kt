package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.material3.*

@Composable fun PlanDeleteConfirmation(vm:LedgerViewModel,plan:InstallmentPlan,onDismiss:()->Unit,onDeleted:()->Unit) {
    var preview by remember(plan.id) {mutableStateOf<PlanDeletionPreview?>(null)}
    LaunchedEffect(plan.id) {preview=LoanPlanDeletion.preview(vm.db,plan.id)}
    AlertDialog(
        onDismissRequest=onDismiss,
        title={Text(UiCopy.text("Delete entire installment plan?"))},
        text={Text(UiCopy.text(if(preview==null)"Checking linked records…" else "This deletes ${preview!!.bills} linked bills and ${preview!!.transactions} linked transactions, including the purchase and recorded repayments. Account balances and reports will recalculate.${if(preview!!.hasOpeningBalance)" The account's opening balance remains; edit the account to change it." else ""} This cannot be undone. Your encrypted backup remains available."))},
        confirmButton={TextButton(onClick={vm.deleteLoanPlan(plan,onDeleted)},enabled=preview!=null){Text(UiCopy.text("Delete entire plan"))}},
        dismissButton={TextButton(onDismiss){Text(UiCopy.text("Keep plan"))}}
    )
}
