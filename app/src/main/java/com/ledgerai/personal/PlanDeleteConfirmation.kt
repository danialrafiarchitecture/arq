package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.material3.*

@Composable fun PlanDeleteConfirmation(vm:LedgerViewModel,plan:InstallmentPlan,onDismiss:()->Unit,onDeleted:()->Unit) {
    var preview by remember(plan.id) {mutableStateOf<PlanDeletionPreview?>(null)}
    LaunchedEffect(plan.id) {preview=LoanPlanDeletion.preview(vm.db,plan.id)}
    AlertDialog(
        onDismissRequest=onDismiss,
        title={Text(UiCopy.key(R.string.ui_delete_entire_installment_plan_c4b75c79))},
        text={Text(UiCopy.text(if(preview==null)"Checking linked records…" else "This deletes ${preview!!.bills} linked bills and ${preview!!.transactions} linked transactions, including the purchase and recorded repayments. Account balances and reports will recalculate.${if(preview!!.hasOpeningBalance)" The account's opening balance remains; edit the account to change it." else ""} This cannot be undone. Your encrypted backup remains available."))},
        confirmButton={TextButton(onClick={vm.deleteLoanPlan(plan,onDeleted)},enabled=preview!=null){Text(UiCopy.key(R.string.ui_delete_entire_plan_e485864f))}},
        dismissButton={TextButton(onDismiss){Text(UiCopy.key(R.string.ui_keep_plan_bb52375b))}}
    )
}
