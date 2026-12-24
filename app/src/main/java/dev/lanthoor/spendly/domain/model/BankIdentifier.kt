package dev.lanthoor.spendly.domain.model

import java.util.Locale

/**
 * The banks, card issuers and payment apps the app knows, by their SMS sender IDs.
 *
 * A sender looks like `VM-HDFCBK-S`: an operator prefix, the sender ID and a category letter.
 * The sender ID in the middle has to match one in the list exactly.
 *
 * @param senderIds named by the bank itself, or listed for it in the telecom regulator's register
 * @param unprovenSenderIds taken from older versions of the app or from memory, with no source yet
 * @param loosePattern also accepts senders that merely contain a name, as older versions did, so
 *   that nothing recognised before is lost while unlisted senders are still read
 */
enum class BankIdentifier(
    val senderIds: Set<String> = emptySet(),
    val unprovenSenderIds: Set<String> = emptySet(),
    private val loosePattern: Regex? = null
) {
    HDFC(setOf("HDFCBK", "HDFCBN"), loosePattern = Regex("(?i)HDFC")),
    ICICI(setOf("ICICIB", "ICICBK"), setOf("ICICIT", "ICICIO"), Regex("(?i)ICICI|iMobile")),
    SBI(setOf("SBIINB", "SBIPSG", "SBIUPI", "CBSSBI", "ATMSBI", "SBIBNK"), setOf("SBISMS"), Regex("(?i)SBI")),
    SBI_CARD(setOf("SBICRD")),
    AXIS(setOf("AXSBKT", "AXSBKS", "AXISBK"), loosePattern = Regex("(?i)AXIS")),
    KOTAK(setOf("KOTAKB"), setOf("KOTAKM"), Regex("(?i)KOTAK")),
    FEDERAL(setOf("FEDBNK")),
    SCAPIA(
        unprovenSenderIds = setOf("FEDSCP", "SCAPIA"),
        loosePattern = Regex("(?i)(?:^|[-_])(?:FEDSCP|SCAPIA)(?:[-_]|$)")
    ),
    PNB(setOf("PNBSMS"), setOf("PUNBNK")),
    BANK_OF_BARODA(setOf("BOBSMS", "BOBTXN", "BOBUPI")),
    CANARA(setOf("CANBNK")),
    UNION(setOf("UNIONB")),
    INDUSIND(setOf("INDUSB")),
    IDFC_FIRST(setOf("IDFCFB", "IDFCBK")),
    YES_BANK(setOf("YESBNK")),
    RBL(setOf("RBLBNK", "RBLCRD")),
    AU(setOf("AUBANK", "AUBSMS")),
    INDIAN_BANK(setOf("INDBNK", "INBUPI")),
    BANK_OF_INDIA(setOf("BOIIND")),
    CENTRAL_BANK(setOf("CENTBK")),
    INDIAN_OVERSEAS(setOf("IOBBNK", "IOBANK")),
    UCO(setOf("UCOBNK")),
    BANK_OF_MAHARASHTRA(setOf("MAHABK")),
    PUNJAB_AND_SIND(setOf("PSBANK")),
    IDBI(setOf("IDBIBK")),
    BANDHAN(setOf("BNDNBK", "BDNSMS")),
    SOUTH_INDIAN(setOf("SIBSMS")),
    KARNATAKA(setOf("KBLBNK", "KTKBNK", "KARBNK")),
    KARUR_VYSYA(setOf("KVBANK", "KVBUPI")),
    CITY_UNION(setOf("CUBANK", "CUBSMS", "CUBUPI")),
    DCB(setOf("DCBANK", "DCBBNK")),
    DHANLAXMI(setOf("DHANBK")),
    CSB(setOf("CSBBNK")),
    JAMMU_AND_KASHMIR(setOf("JKBANK")),
    KERALA_GRAMIN(setOf("KGBANK")),
    HSBC(setOf("HSBCBK", "HSBCIN")),
    STANDARD_CHARTERED(setOf("SCBANK")),
    AMERICAN_EXPRESS(setOf("AMEXBK", "AMEXIN")),
    DBS(setOf("DBSBNK")),
    EQUITAS(setOf("EQUTAS", "EQBANK")),

    // Payments banks and payment apps
    AIRTEL_PAYMENTS(setOf("AIRBNK")),
    INDIA_POST_PAYMENTS(setOf("IPBMSG")),
    UPI_NPCI(unprovenSenderIds = setOf("BHIMUPI", "NPCI"), loosePattern = Regex("(?i)NPCI|BHIMUPI")),
    UPI_PAYTM(setOf("PAYTMB"), setOf("PAYTM", "PYTMBA"), Regex("(?i)PAYTM|PYTMBA")),
    UPI_PHONEPE(unprovenSenderIds = setOf("PHONPE", "PHONEPE", "PHNEPE"), loosePattern = Regex("(?i)PHONEPE|PHNEPE")),
    UPI_GPAY(unprovenSenderIds = setOf("GPAY"), loosePattern = Regex("(?i)GPAY|GooglePay")),

    UNKNOWN;

    companion object {
        private val operatorPrefix = Regex("^[A-Z]{2}-")
        private val categorySuffix = Regex("-[A-Z]$")

        private val byId: Map<String, BankIdentifier> =
            entries.flatMap { bank -> (bank.senderIds + bank.unprovenSenderIds).map { it to bank } }.toMap()

        /** The sender ID inside a sender address: "VM-HDFCBK-S" gives "HDFCBK". */
        fun senderId(sender: String): String =
            sender.trim().uppercase(Locale.ROOT).replace(operatorPrefix, "").replace(categorySuffix, "")

        fun identify(sender: String): BankIdentifier =
            byId[senderId(sender)]
                ?: entries.firstOrNull { it.loosePattern?.containsMatchIn(sender) == true }
                ?: UNKNOWN
    }
}
