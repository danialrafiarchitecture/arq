package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class PurchaseChargeTermsTest {
    @Test fun explicitAdditionalDeliveryUsesNativeSumWithoutSubtractingPendingReward() {
        assertEquals(5775000L,ExplicitFinancialTerms.additivePurchaseTotal("Makan di Kedai Embun 50750 plus ongkir 7000 pakai GoPay, cashback 5% belum cair."))
        assertEquals(4900000L,ExplicitFinancialTerms.additivePurchaseTotal("Bought lunch 45k + delivery fee 4k with GoPay"))
        assertEquals(4900000L,ExplicitFinancialTerms.additivePurchaseTotal("Bought lunch 45k plus delivery fee 4,000."))
    }
    @Test fun inclusiveDiscountedNegatedOrMultiItemAmountsAreNotOverwritten() {
        listOf("Makan total 57750 termasuk ongkir 7000","Beli makan 50750 plus ongkir 7000 pakai voucher 10000","Beli 2 makanan 50750 plus ongkir 7000","Beli makan 50750, bukan plus ongkir 7000").forEach {assertNull(it,ExplicitFinancialTerms.additivePurchaseTotal(it))}
    }
}
