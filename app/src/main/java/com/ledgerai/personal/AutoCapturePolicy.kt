package com.ledgerai.personal

import java.security.MessageDigest
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.Instant
import java.time.ZoneId

object CaptureHash {
    fun of(value:String)=MessageDigest.getInstance("SHA-256").digest(value.toByteArray()).joinToString(""){"%02x".format(it)}
}
data class CapturedEvent(val source:String,val key:String,val posted:Long,val title:String,val text:String)
data class ParsedCapture(val kind:String,val amount:Long,val currency:String,val merchant:String,val reference:String,val status:String,val method:String,val pattern:String="v1",val reason:String="")
object CaptureParser {
    private val sensitive=Regex("(?i)\\b(otp|one.time.password|verification code|kode (?:verifikasi|otp|keamanan)|security code|password|kata sandi|pin|cvv|cvc)\\b")
    fun parse(event:CapturedEvent):ParsedCapture? {
        val raw=(event.title+" "+event.text).take(4096).replace(Regex("\\s+")," ").trim()
        if(raw.isBlank()||sensitive.containsMatchIn(raw)||raw.contains("content hidden",true))return null
        val lower=raw.lowercase()
        if(Regex("gagal|tidak berhasil|belum berhasil|unsuccessful|not successful|declined|ditolak|failed|cancelled|canceled|dibatalkan|promo|cashback hingga|diskon|voucher|penawaran").containsMatchIn(lower))return null
        val money=Regex("(?i)(Rp\\.?|IDR|USD|EUR)\\s*([0-9][0-9.,]*(?:\\s*(?:rb|ribu|jt|juta|k)\\b)?)").findAll(raw).toList()
        if(money.isEmpty())return null
        val currency=money.first().groupValues[1].uppercase().let {if(it.startsWith("RP"))"IDR"else it}
        val amounts=money.mapNotNull {m->runCatching {
            val n=m.groupValues[2].replace(" ","")
            if(m.groupValues[1].equals("IDR",true)&&n.contains('.')&&n.contains(',')&&n.lastIndexOf('.')>n.lastIndexOf(',')) n.replace(",","").toBigDecimal().movePointRight(2).setScale(0,RoundingMode.UNNECESSARY).longValueExact()
            else if(currency!="IDR") n.replace(",","").toBigDecimal().movePointRight(2).setScale(0,RoundingMode.UNNECESSARY).longValueExact()
            else Money.parse(n)
        }.getOrNull()}.distinct()
        val mixedCurrencies=money.map {it.groupValues[1].uppercase().let {c->if(c.startsWith("RP"))"IDR"else c}}.distinct().size>1
        val amount=amounts.singleOrNull()?.takeUnless {mixedCurrencies}?.takeIf {it in 1..Money.MAX}?:0
        val kind=when {
            Regex("refund|pengembalian|dikembalikan|reversal").containsMatchIn(lower)->"Refund"
            Regex("top.?up|isi saldo|transfer|withdraw|tarik tunai").containsMatchIn(lower)->"Transfer"
            Regex("diterima|received|uang masuk|dana masuk|kredit masuk").containsMatchIn(lower)->"Income"
            Regex("bayar|pembayaran|payment|debit|purchase|belanja|qris").containsMatchIn(lower)->"Expense"
            else->"Unknown"
        }
        if(kind=="Unknown"&&!Regex("transaksi|transaction|order|pesanan").containsMatchIn(lower))return null
        val status=when {
            Regex("pending|diproses|menunggu|processing").containsMatchIn(lower)->"PENDING"
            Regex("berhasil|sukses|successful|completed|received|diterima").containsMatchIn(lower)->"SUCCESS"
            else->"UNCONFIRMED"
        }
        val reference=Regex("(?i)\\b(?:ref(?:erence)?|referensi|transaction id|id transaksi)\\s*[:#]\\s*([a-z0-9][a-z0-9-]{3,63})").find(raw)?.groupValues?.get(1).orEmpty()
        val merchant=Regex("(?i)\\b(?:di|ke|at|to|dari|from)\\s+([^;\\n]+?)(?=\\s+(?:berhasil|sukses|successful|completed|pending|processing|diproses|menunggu|ref|referensi|pada|on|tanggal|sebesar|senilai)|[;]|$)").find(raw)?.groupValues?.get(1)?.trim()?.take(100).orEmpty().takeUnless {Regex("\\b[0-9]{6,}\\b").containsMatchIn(it)}.orEmpty()
        val reason=when {kind=="Unknown"->"Transaction type is unconfirmed";amount==0L->"Amount is ambiguous";currency!="IDR"->"Convert to IDR before saving";status!="SUCCESS"->"Payment completion is unconfirmed";merchant.isBlank()->"Merchant is unconfirmed";else->""}
        return ParsedCapture(kind,amount,currency,merchant,reference,status,if(lower.contains("qris"))"QRIS"else"Notification",reason=reason)
    }
}
object CaptureMatching {
    /** Source identity is not account identity. Equal amounts/time never suffice. */
    fun exact(a:CaptureEvidence,b:CaptureEvidence):Boolean = a.amount>0&&a.amount==b.amount&&a.currency==b.currency&&a.kind==b.kind&&a.reference.isNotBlank()&&a.reference.equals(b.reference,true)&&a.referenceScope==b.referenceScope&&a.account.isNotBlank()&&a.account==b.account&&a.destination==b.destination&&(a.merchant.isBlank()||b.merchant.isBlank()||Taxonomy.normalized(a.merchant)==Taxonomy.normalized(b.merchant))&&kotlin.math.abs(a.posted-b.posted)<=24*60*60*1000L
    fun conflict(a:CaptureEvidence,b:CaptureEvidence)=a.reference.isNotBlank()&&a.reference==b.reference&&a.referenceScope==b.referenceScope&&(a.amount!=b.amount||a.currency!=b.currency||a.account!=b.account||a.kind!=b.kind)
    fun date(epoch:Long)=Instant.ofEpochMilli(epoch).atZone(ZoneId.systemDefault()).toLocalDate().toString()
}
