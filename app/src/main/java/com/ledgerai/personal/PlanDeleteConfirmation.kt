package com.ledgerai.personal

import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight

@Composable fun PlanDeleteConfirmation(vm:LedgerViewModel,plan:InstallmentPlan,onDismiss:()->Unit,onDeleted:()->Unit) {
    var preview by remember(plan.id) {mutableStateOf<PlanDeletionPreview?>(null)}
    var problem by remember {mutableStateOf<String?>(null)};var busy by remember {mutableStateOf(false)}
    val actionError by vm.actionError.collectAsState()
    LaunchedEffect(actionError){if(actionError!=null)busy=false}
    LaunchedEffect(plan.id) {runCatching {LoanPlanDeletion.preview(vm.db,plan.id)}.onSuccess {preview=it}.onFailure {problem=it.message}}
    V6Confirmation(v6Text("Hapus seluruh rencana?","Delete entire plan?"),v6Text("Konfirmasi hapus rencana","Confirm plan deletion"),onDismiss,{busy=true;vm.deleteLoanPlan(plan,onDeleted)},danger=true,enabled=preview!=null&&!busy){
        Text(plan.name,fontSize=16.sp,fontWeight=FontWeight.SemiBold)
        preview?.let {p->V6MenuGroup {V6DetailLine(v6Text("Tagihan terkait","Linked bills"),p.bills.toString());V6DetailLine(v6Text("Transaksi terkait","Linked transactions"),p.transactions.toString())}
            Text(v6Text("Transaksi asal, pembayaran, dan tagihan terkait dihapus. Saldo dan laporan akan dihitung ulang. Tindakan ini tidak dapat dibatalkan.","The purchase, recorded payments and linked bills will be removed. Balances and reports will recalculate. This cannot be undone."),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            if(p.hasOpeningBalance)Caption(v6Text("Saldo pembukaan rekening tetap tersimpan.","The account opening balance is preserved."))
        }
        if(preview==null&&problem==null)Caption(v6Text("Memeriksa catatan terkait…","Checking linked records…"))
        InlineValidationMessage(problem?:actionError)
    }
}
