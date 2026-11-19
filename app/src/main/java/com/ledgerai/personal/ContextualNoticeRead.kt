package com.ledgerai.personal

import androidx.room.withTransaction

/** Read only the local action count and an optional existing target. This never reads listener content. */
internal object ContextualNoticeRead {
    private val capture = Regex("(?i)\\b(auto[ -]?capture|auto[ -]?detect|transaksi terdeteksi|detected transactions?)\\b")
    private val notices = Regex("(?i)\\b(notifikasi|notifications?|inbox)\\b")
    private val asking = Regex("(?i)\\b(berapa|how many|apa|what|cek|check|pending|unread|belum|review)\\b|\\?")

    suspend fun answer(vm: LedgerViewModel, text: String, language: String?): AiProposal? {
        if (!asking.containsMatchIn(text)) return null
        val captured = capture.containsMatchIn(text)
        if (!captured && !notices.containsMatchIn(text)) return null
        val dao = vm.db.capture()
        val (total, target) = vm.db.withTransaction {
            if (captured) {
                val count = dao.unreadCaptures()
                count to if (count == 1) dao.mostRecentUnreadCapture() else null
            } else dao.unreadCount() to null
        }
        val id = language != "en"
        val textReply = when {
            captured && total == 0 && !vm.prefs.getBoolean("autoCapture",false) ->
                if (id) "Auto Capture tidak aktif. Tidak ada review deteksi terbuka di kotak masuk."
                else "Auto Capture is off. There are no open capture reviews in the inbox."
            captured -> if (id) "Ada $total notifikasi Auto Capture yang belum diselesaikan."
                else "$total Auto Capture notifications are still unresolved."
            else -> if (id) "Ada $total notifikasi di Unread. Tindakan yang belum diselesaikan tetap di sini."
                else "$total notifications are in Unread. Unresolved actions stay there."
        }
        return AiProposal(reply=textReply,viewPageForTools="Notifications",navigationTarget=target?.let {
            AgentNavigationTarget(AgentTargetKind.NOTICE,it.id)
        })
    }
}
