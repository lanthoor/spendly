package dev.lanthoor.spendly.utils

import dev.lanthoor.spendly.core.model.finance.TransactionType
import dev.lanthoor.spendly.domain.model.BankIdentifier
import dev.lanthoor.spendly.domain.model.BankIdentifier.Companion.identify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class BankIdentifierTest {
    /** Every listed sender ID and whose it is. */
    private val senders = """
        HDFC HDFCBK HDFCBN
        ICICI ICICIB ICICBK ICICIT ICICIO
        SBI SBIINB SBIPSG SBIUPI CBSSBI ATMSBI SBIBNK SBISMS
        SBI_CARD SBICRD
        AXIS AXSBKT AXSBKS AXISBK
        KOTAK KOTAKB KOTAKM
        FEDERAL FEDBNK
        SCAPIA FEDSCP SCAPIA
        PNB PNBSMS PUNBNK
        BANK_OF_BARODA BOBSMS BOBTXN BOBUPI
        CANARA CANBNK
        UNION UNIONB
        INDUSIND INDUSB
        IDFC_FIRST IDFCFB IDFCBK
        YES_BANK YESBNK
        RBL RBLBNK RBLCRD
        AU AUBANK AUBSMS
        INDIAN_BANK INDBNK INBUPI
        BANK_OF_INDIA BOIIND
        CENTRAL_BANK CENTBK
        INDIAN_OVERSEAS IOBBNK IOBANK
        UCO UCOBNK
        BANK_OF_MAHARASHTRA MAHABK
        PUNJAB_AND_SIND PSBANK
        IDBI IDBIBK
        BANDHAN BNDNBK BDNSMS
        SOUTH_INDIAN SIBSMS
        KARNATAKA KBLBNK KTKBNK KARBNK
        KARUR_VYSYA KVBANK KVBUPI
        CITY_UNION CUBANK CUBSMS CUBUPI
        DCB DCBANK DCBBNK
        DHANLAXMI DHANBK
        CSB CSBBNK
        JAMMU_AND_KASHMIR JKBANK
        KERALA_GRAMIN KGBANK
        HSBC HSBCBK HSBCIN
        STANDARD_CHARTERED SCBANK
        AMERICAN_EXPRESS AMEXBK AMEXIN
        DBS DBSBNK
        EQUITAS EQUTAS EQBANK
        AIRTEL_PAYMENTS AIRBNK
        INDIA_POST_PAYMENTS IPBMSG
        UPI_NPCI BHIMUPI NPCI
        UPI_PAYTM PAYTMB PAYTM PYTMBA
        UPI_PHONEPE PHONPE PHONEPE PHNEPE
        UPI_GPAY GPAY
    """.trimIndent().lines().map { line ->
        val words = line.split(" ")
        BankIdentifier.valueOf(words.first()) to words.drop(1)
    }

    @Test
    fun `every listed sender is recognised, with and without the parts around its ID`() {
        for ((bank, ids) in senders) {
            for (id in ids) {
                for (sender in listOf(id, "VM-$id-S", "ad-${id.lowercase()}", "$id-T")) {
                    assertEquals(sender, bank, identify(sender))
                }
            }
        }
    }

    @Test
    fun `the list holds 40 banks and card issuers, and six payment apps and payments banks besides`() {
        assertEquals(BankIdentifier.entries - BankIdentifier.UNKNOWN, senders.map { it.first })
        assertEquals(40 + 6, senders.size)
        assertEquals(
            senders.flatMap { it.second }.toSet(),
            BankIdentifier.entries.flatMap { it.senderIds + it.unprovenSenderIds }.toSet()
        )
    }

    @Test
    fun `a listed ID has to match as a whole`() {
        for (sender in listOf("VM-XPNBSMS-S", "PNBSMSX", "VM-CANBNKLN-S", "YESBNK2", "+919876543210", "")) {
            assertEquals(sender, BankIdentifier.UNKNOWN, identify(sender))
        }
    }

    @Test
    fun `senders recognised by older versions still are`() {
        assertEquals(BankIdentifier.HDFC, identify("VM-HDFC-S"))
        assertEquals(BankIdentifier.ICICI, identify("iMobile"))
        assertEquals(BankIdentifier.SBI, identify("VM-SBILIF-S"))
        assertEquals(BankIdentifier.AXIS, identify("AXIS"))
        assertEquals(BankIdentifier.KOTAK, identify("KOTAK"))
        assertEquals(BankIdentifier.SCAPIA, identify("AD_FEDSCP_S"))
        assertEquals(BankIdentifier.UPI_GPAY, identify("GooglePay"))
    }

    @Test
    fun `a message from any of them is still read`() {
        val body = "Rs.750.00 debited from A/c XX1234 on 20-Dec-26"
        for (bank in BankIdentifier.entries - BankIdentifier.UNKNOWN) {
            val sender = (bank.senderIds + bank.unprovenSenderIds).first()
            val parsed = SmsParser.parseBankSms(body, "VM-$sender-S", 0L)
            assertNotNull(bank.name, parsed)
            assertEquals(bank.name, 75_000L, parsed?.amount)
            assertEquals(bank.name, TransactionType.EXPENSE, parsed?.transactionType)
        }
    }
}
