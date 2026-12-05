package com.ledgerai.personal

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext

@Composable fun V6Appearance(vm: LedgerViewModel) {
    val appearance by vm.appearance.collectAsState()
    val hidden by vm.hidden.collectAsState()
    val context = LocalContext.current
    PageTitle(v6Text("Tampilan & bahasa", "Appearance & language"), "")

    V6PreferenceGroup(
        title = v6Text("Tema tampilan", "Theme"),
        description = v6Text(
            "Tema gelap menggunakan latar OLED hitam pekat untuk kontras tinggi dan hemat daya.",
            "Dark theme uses a pure black canvas for crisp contrast and lower power draw."
        )
    ) {
        V6SegmentedTabs(listOf("Light", "Dark", "System"), appearance, { vm.appearance(it) }) { UiCopy.text(it) }
    }

    V6PreferenceGroup(
        title = v6Text("Privasi nominal", "Amount privacy"),
        description = v6Text(
            "Jika dibuka, nominal otomatis disembunyikan kembali setelah 10 detik keluar dari aplikasi.",
            "When shown, amounts automatically hide again after 10 seconds away from the app."
        )
    ) {
        Toggle(
            v6Text("Tampilkan nominal sekarang", "Show amounts now"),
            v6Text("Semua nominal ditampilkan bulat dalam Rupiah.", "All amounts are displayed as whole Rupiah."),
            !hidden
        ) { vm.setting("hidden", !it) }
    }

    V6PreferenceGroup(title = v6Text("Bahasa", "Language")) {
        Choice(
            v6Text("Bahasa aplikasi", "App language"),
            if (UiCopy.language == "en") "English" else "Bahasa Indonesia",
            listOf("English", "Bahasa Indonesia")
        ) {
            UiCopy.set(context, if (it == "English") "en" else "id")
            vm.aiOverviewText.clear()
        }
    }
}
