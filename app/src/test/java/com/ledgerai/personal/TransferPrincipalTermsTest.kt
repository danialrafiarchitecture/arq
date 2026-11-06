package com.ledgerai.personal

import org.junit.Assert.*
import org.junit.Test

class TransferPrincipalTermsTest {
    @Test fun principalAndFeeRemainSeparateAcrossNaturalFeeWording() {
        assertEquals(11000000L,ExplicitFinancialTerms.transferPrincipal("Tadi aku top up GoPay 110.000 dari BCA. Biaya adminnya 2.500."))
        assertEquals(8672500L,ExplicitFinancialTerms.transferPrincipal("Sent 86,725 to my wallet; admin fee 2250."))
        assertEquals(4500000L,ExplicitFinancialTerms.transferPrincipal("Transfer 45k BCA ke GoPay tanpa admin"))
    }
    @Test fun inclusiveTotalsAndFeeOnlyCorrectionsCannotReplacePrincipal() {
        assertNull(ExplicitFinancialTerms.transferPrincipal("Top up total 112500 termasuk admin 2500"))
        assertNull(ExplicitFinancialTerms.transferPrincipal("Adminnya ternyata 500 aja, nilai kirimnya tetep"))
        assertNull(ExplicitFinancialTerms.transferPrincipal("Jangan transfer 100000, admin 2500"))
    }
}
