package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class CapturePolicyTest {
    private fun parse(text:String,title:String="Pembayaran berhasil")=CaptureParser.parse(CapturedEvent("test.bank","id",1_790_000_000_000,title,text))
    private fun evidence(source:String="a",ref:String="TX100",scope:String="route",amount:Long=4500000,account:String="bank",merchant:String="Kopi Kenangan",kind:String="Expense")=CaptureEvidence("id","c",source,"hash",10000,amount,"IDR",kind,merchant,ref,scope,account,"","SUCCESS","v1")
    @Test fun indonesianMoneyUsesExactMinorUnits(){listOf("Rp45.000","Rp 45.000,00","IDR 45,000","Rp45rb").forEach {assertEquals(it,4500000L,parse("Pembayaran $it ke Kopi Kenangan berhasil Ref: TX100")!!.amount)}}
    @Test fun explicitEnglishCurrencySeparators(){assertEquals(4500000L,parse("Payment IDR 45,000.00 at Kopi Kenangan successful")!!.amount)}
    @Test fun merchantAndReferenceRemainStructured(){val p=parse("QRIS Rp45.000 ke Kopi Kenangan berhasil Ref: TX100")!!;assertEquals("Kopi Kenangan",p.merchant);assertEquals("TX100",p.reference);assertEquals("Expense",p.kind)}
    @Test fun unknownMerchantIsNeverInvented(){assertEquals("",parse("Pembayaran Rp45.000 berhasil")!!.merchant)}
    @Test fun pendingIsNotSuccessful(){assertEquals("PENDING",parse("Pembayaran Rp45.000 sedang diproses", "Pembayaran pending")!!.status)}
    @Test fun failedAndPromotionalMessagesAreIgnored(){listOf("Pembayaran Rp45.000 gagal","Payment Rp45.000 cancelled","Payment Rp45.000 not successful","Pembayaran Rp45.000 belum berhasil","Promo diskon Rp45.000").forEach {assertNull(parse(it))}}
    @Test fun authenticationContentNeverEntersEvidence(){listOf("OTP 456781 untuk pembayaran Rp45.000","PIN 123456 pembayaran Rp45.000","Verification code 654321 for payment Rp45.000","Password pembayaran Rp45.000").forEach {assertNull(parse(it))}}
    @Test fun multipleAmountsRequireReview(){val p=parse("Pembayaran Rp45.000 biaya Rp1.000 berhasil")!!;assertEquals(0L,p.amount);assertTrue(p.reason.isNotBlank())}
    @Test fun foreignCurrencyRequiresExplicitConversion(){val p=parse("Payment USD12.45 at Cafe successful")!!;assertEquals("USD",p.currency);assertEquals(1245L,p.amount);assertTrue(p.reason.contains("IDR"))}
    @Test fun equalAmountsAndTimeDoNotMerge(){assertFalse(CaptureMatching.exact(evidence(ref="A100"),evidence(source="b",ref="B100")));assertFalse(CaptureMatching.exact(evidence(ref=""),evidence(source="b",ref="")))}
    @Test fun referenceNamespacesAndAccountsAreHardConstraints(){assertFalse(CaptureMatching.exact(evidence(),evidence(scope="other")));assertFalse(CaptureMatching.exact(evidence(),evidence(account="wallet")));assertFalse(CaptureMatching.exact(evidence(),evidence(kind="Transfer")))}
    @Test fun verifiedSharedReferenceMayConsolidateEvidence(){assertTrue(CaptureMatching.exact(evidence(),evidence(source="b")));assertFalse(CaptureMatching.exact(evidence(),evidence(merchant="Other merchant")))}
    @Test fun incompatibleSameReferenceIsAConflict(){assertTrue(CaptureMatching.conflict(evidence(),evidence(amount=4000000)));assertFalse(CaptureMatching.conflict(evidence(),evidence(scope="other",amount=4000000)))}
    @Test fun equalNumbersWithDifferentCurrenciesRemainAmbiguous(){val p=parse("Payment IDR45.00 USD45.00 at Cafe successful")!!;assertEquals(0L,p.amount);assertTrue(p.reason.isNotBlank())}
    @Test fun maskedAccountDoesNotDiscardAnOtherwiseValidPayment(){assertEquals(4500000L,parse("Payment Rp45.000 at Cafe successful account •••1234 Ref: TX100")!!.amount)}
    @Test fun topUpIsAOneMovementCandidate(){assertEquals("Transfer",parse("Top up Rp100.000 ke GoPay berhasil")!!.kind)}
    @Test fun promoWithBerhasilOrDiterimaIsStillRejected(){
        listOf(
            "Voucher diskon Rp50.000 berhasil diterima",
            "Cashback hingga Rp100.000 berhasil dibuka untukmu",
            "Limit hingga Rp20.000.000 berhasil disetujui",
            "Login berhasil dari perangkat baru, batas Rp5.000.000"
        ).forEach { assertNull(it, parse(it)) }
    }
}
