package com.ledgerai.personal

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun FlowReportExport(vm: LedgerViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val month by vm.insightMonth.collectAsState()
    val hidden by vm.hidden.collectAsState()
    var open by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<ByteArray?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        val bytes = pending
        pending = null
        if (uri != null && bytes != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val stream = context.contentResolver.openOutputStream(uri,"wt") ?: error("Cannot open the chosen file.")
                    stream.use { it.write(bytes) }
                }
                vm.message.value = v6Text("Laporan PDF tersimpan.","PDF report saved.")
            } catch (canceled: CancellationException) {
                throw canceled
            } catch (_: Exception) {
                vm.message.value = v6Text("PDF gagal ditulis. Periksa file yang dipilih.","The PDF could not be written. Check the selected file.")
            } finally { busy = false }
        } else {
            busy = false
            if (uri != null) vm.message.value = v6Text("Pilihan ekspor kedaluwarsa. Mulai ulang ekspor.","The export selection expired. Start the export again.")
        }
    }
    fun export(privacy: ReportPrivacy) {
        val selection = month
        val language = UiCopy.language
        val preferences = vm.reportPreferences.value
        busy = true
        error = null
        scope.launch {
            try {
                val snapshot = vm.financialSnapshot()
                val bytes = withContext(Dispatchers.Default) { ReportDocument.render(FinancialReport.create(snapshot,selection,preferences=preferences),privacy,language) }
                pending = bytes
                open = false
                launcher.launch("arq-financial-report-$selection.pdf")
            } catch (canceled: CancellationException) {
                throw canceled
            } catch (_: Exception) {
                pending = null
                busy = false
                error = v6Text("Laporan gagal dibuat. Coba lagi.","The report could not be generated. Try again.")
                open = true
            }
        }
    }
    fun verifyFullReport() {
        if (!vm.locked.value) { export(ReportPrivacy.FULL); return }
        val host = context.fragmentActivity()
        if (host == null) {
            error = v6Text("Verifikasi keamanan tidak tersedia.","Security verification is unavailable.")
            return
        }
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (BiometricManager.from(host).canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            error = v6Text("Laporan lengkap memerlukan PIN atau biometrik perangkat.","Full Report requires device PIN or biometric verification.")
            return
        }
        busy = true
        val prompt = BiometricPrompt(host,ContextCompat.getMainExecutor(host),object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                if (open) export(ReportPrivacy.FULL) else busy = false
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                busy = false
                error = v6Text("Verifikasi dibatalkan atau gagal.","Verification was canceled or unsuccessful.")
            }
        })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder()
            .setTitle(v6Text("Ekspor laporan lengkap","Export Full Report"))
            .setSubtitle(v6Text("Konfirmasi akses ke nominal dan catatan keuangan.","Confirm access to financial amounts and records."))
            .setAllowedAuthenticators(authenticators).build())
    }
    IconButton({ error=null; open=true },Modifier.testTag("flow-export-pdf"),enabled=!busy) {
        Icon(CoolIcons.File,v6Text("Ekspor PDF","Export PDF"))
    }
    if (open) Form(v6Text("Ekspor PDF","Export PDF"),{ if (!busy) open=false }) {
        Caption(v6Text("Laporan $month dibuat di perangkat. Pilih jenis laporan sebelum memilih lokasi penyimpanan.",
            "The $month report is generated on this device. Choose a report type before choosing where to save it."))
        if (hidden) Caption(v6Text("Nominal di layar sedang disembunyikan. Laporan lengkap akan tetap memuat nominal pribadi.",
            "Screen amounts are hidden. Full Report will still include private amounts."))
        V6MenuGroup {
            V6Link(v6Text("Laporan lengkap","Full Report"),CoolIcons.File,
                v6Text("Memuat nominal dan rincian kategori","Includes amounts and category details")) { if (!busy) verifyFullReport() }
            V6Link(v6Text("Laporan tersamarkan","Redacted Report"),CoolIcons.Shield,
                v6Text("Bab, periode, dan metode tetap tersedia","Retains sections, period, and calculation methods")) { if (!busy) export(ReportPrivacy.REDACTED) }
        }
        if (busy) Caption(v6Text("Menyiapkan laporan…","Preparing report…"))
        InlineValidationMessage(error)
    }
}

private fun Context.fragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.fragmentActivity()
    else -> null
}
