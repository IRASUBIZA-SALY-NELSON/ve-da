package rw.vedalabs.security.momo.verify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerifyTest {
    private val hour = 60L * 60 * 1000
    private val genuine =
        "You have received 50,000 RWF from JOHN DOE (0788123456) at 2026-11-02 10:30. Transaction Id: 1234567890. Your new balance: 62,000 RWF."

    // ---------------------------------------------------------------- parser

    @Test fun parsesAReceipt() {
        val r = ReceiptParser.parse(genuine)!!
        assertEquals(50_000L, r.amount)
        assertEquals("JOHN DOE", r.counterpartyName)
        assertEquals("0788123456", r.counterpartyNumber)
        assertEquals("1234567890", r.txId)
        assertEquals(62_000L, r.balance)
    }

    @Test fun parsesFrenchAndKinyarwandaShapes() {
        val fr = ReceiptParser.parse("Vous avez reçu 30 000 FRW de MARIE (0722000111). ID de transaction: 998877665. Nouveau solde: 40 000 FRW")
        assertEquals(30_000L, fr?.amount)
        val rw = ReceiptParser.parse("Wakiriye 20.000 FRW kuri PETER. Transaction Id: 55443322. Konti yawe: 25.000 FRW")
        assertEquals(20_000L, rw?.amount)
    }

    @Test fun chatIsNeverMistakenForAReceipt() {
        assertNull(ReceiptParser.parse("I received 5,000 RWF thanks a lot"))
        assertNull(ReceiptParser.parse("See you tomorrow at 5"))
        assertNull(ReceiptParser.parse("Nakohereje 20000 FRW mu makosa"))
    }

    @Test fun amountOfAClaim() {
        assertEquals(50_000L, ReceiptParser.firstAmount("Sorry I sent you 50,000 RWF by mistake"))
        assertEquals(30_000L, ReceiptParser.firstAmount("J'ai envoyé 30 000 FRW par erreur"))
        assertNull(ReceiptParser.firstAmount("I sent you money by mistake"))
    }

    // ---------------------------------------------------------------- receipt checks

    @Test fun officialSenders() {
        assertTrue(OfficialSenders.isOfficial("MTN"))
        assertTrue(OfficialSenders.isOfficial("M-Money"))
        assertTrue(OfficialSenders.isOfficial("MTN MoMo"))
        assertFalse(OfficialSenders.isOfficial("0788123456"))
        assertFalse(OfficialSenders.isOfficial("Mom0 Support"))
        assertFalse(OfficialSenders.isOfficial(null))
    }

    @Test fun genuineReceiptHasNoProblems() {
        val r = ReceiptParser.parse(genuine)!!
        assertTrue(ReceiptVerifier.problems(r, viaSms = true, sender = "MTN", hasLink = false, asksPin = false).isEmpty())
    }

    @Test fun forgedReceiptInWhatsAppIsCaught() {
        val r = ReceiptParser.parse(genuine)!!
        val p = ReceiptVerifier.problems(r, viaSms = false, sender = "John", hasLink = false, asksPin = false)
        assertEquals(listOf(Problem.WRONG_CHANNEL), p)
    }

    @Test fun receiptFromAnOrdinaryNumberIsCaught() {
        val r = ReceiptParser.parse(genuine)!!
        assertTrue(Problem.SENDER_NOT_OFFICIAL in ReceiptVerifier.problems(r, true, "0788999999", false, false))
    }

    @Test fun receiptWithoutTransactionIdOrWithALinkIsCaught() {
        val r = ReceiptParser.parse("You received 5,000 RWF from ANN. New balance: 9,000 RWF")!!
        val p = ReceiptVerifier.problems(r, true, "MTN", hasLink = true, asksPin = true)
        assertTrue(Problem.NO_TX_ID in p && Problem.CONTAINS_LINK in p && Problem.ASKS_PIN in p)
    }

    // ---------------------------------------------------------------- "sent by mistake" claims

    private fun storeWith(text: String, at: Long): ReceiptStore =
        ReceiptStore().also { it.add(ReceiptParser.parse(text)!!, at) }

    @Test fun claimMatchingARealReceiptIsVerified() {
        val store = storeWith(genuine, at = 1_000L)
        val r = ClaimChecker.check(50_000L, "John Doe", store, nowMillis = 1_000L + hour)
        assertTrue(r is ClaimResult.Verified)
        assertFalse((r as ClaimResult.Verified).nameDiffers)
    }

    @Test fun claimByDifferentPersonThanTheReceiptIsFlagged() {
        val store = storeWith(genuine, at = 0L)
        val r = ClaimChecker.check(50_000L, "Grace Mukamana", store, hour) as ClaimResult.Verified
        assertTrue(r.nameDiffers)
    }

    @Test fun unknownSenderNeverCausesAnAccusation() {
        val store = storeWith(genuine, at = 0L)
        assertFalse((ClaimChecker.check(50_000L, null, store, hour) as ClaimResult.Verified).nameDiffers)
        assertFalse((ClaimChecker.check(50_000L, "+250 788 123 456", store, hour) as ClaimResult.Verified).nameDiffers)
    }

    @Test fun claimWithNoReceiptSaysSo() {
        val r = ClaimChecker.check(50_000L, "John", ReceiptStore(), 0L)
        assertEquals(ClaimResult.NoReceipt(50_000L), r)
    }

    @Test fun claimWithADifferentAmountIsReported() {
        val store = storeWith(genuine, at = 0L)
        val r = ClaimChecker.check(500_000L, "John", store, hour)
        assertEquals(ClaimResult.AmountDiffers(50_000L, 500_000L), r)
    }

    @Test fun oldReceiptsAreForgotten() {
        val store = storeWith(genuine, at = 0L)
        assertEquals(ClaimResult.NoReceipt(50_000L), ClaimChecker.check(50_000L, "John", store, 49 * hour))
    }

    @Test fun receiptSeenTwiceIsStoredOnce() {
        val store = ReceiptStore()
        val r = ReceiptParser.parse(genuine)!!
        store.add(r, 0L); store.add(r, 1L)
        assertEquals(1, store.recent(2L).size)
    }

    @Test fun parserOutputIsUsable() { assertNotNull(ReceiptParser.parse(genuine)) }

    // ---------------------------------------------------------------- real MTN MoMo formats (names invented)

    private val realReceived = "You have received 7000 RWF from Ann MUKAMANA (*********840) at 2026-11-01 17:57:39 . Balance:8230 RWF. FT Id: 31637915880."
    private val realFromBank = "You have received 3000 RWF from JOHN DOE (*********915) at 2026-10-30 17:09:11. Message from sender: Sender:JOHN DOE,AcctId:100278841671,FSPId:040,FSP:Bank of Kigali. Balance:3650 RWF. FT Id: 31589104340."
    private val realSent = "*165*S*500 RWF transferred to Peter KAMALI (250792000000) at 2026-11-01 20:26:59 .Fee: 20RWF.Balance: 790RWF.Dial *182*1*3# and send money abroad *RW#"
    private val realPayment = "TxId:31643748559*S*Your payment of 1,000 RWF to SHOP 032980 was completed at 2026-11-01 21:13:01.  Balance: 290 RWF. Fee 0 RWF.*EN#"
    private val realMerchant = "*164*S*Y'ello, A transaction of 200 RWF by ACME LTD ACME LTD was completed at 2026-11-02 14:29:29. Balance:90 RWF. Fee  0 RWF. FT Id: 31655879445. ET  Id: 24691b6e-619e-47c4-bc9c-a520ecbbb554.*RW#"

    @Test fun realReceivedMessageParses() {
        val r = ReceiptParser.parse(realReceived)!!
        assertEquals(7_000L, r.amount)
        assertEquals("Ann MUKAMANA", r.counterpartyName)
        assertEquals("31637915880", r.txId)
        assertEquals(8_230L, r.balance)
        assertTrue(ReceiptVerifier.problems(r, true, "M-Money", ReceiptParser.hasLink(realReceived), ReceiptParser.asksPin(realReceived)).isEmpty())
    }

    @Test fun realBankTransferMessageParses() {
        val r = ReceiptParser.parse(realFromBank)!!
        assertEquals(3_000L, r.amount)
        assertEquals("JOHN DOE", r.counterpartyName)
        assertEquals(3_650L, r.balance)
        assertEquals("31589104340", r.txId)
    }

    @Test fun sentAndPaymentNoticesAreBookkeepingNotReceipts() {
        for (m in listOf(realSent, realPayment, realMerchant)) {
            assertNull(m, ReceiptParser.parse(m))
            assertTrue(m, ReceiptParser.isOutgoingNotice(m))
        }
        assertFalse(ReceiptParser.isOutgoingNotice(realReceived))
        assertFalse(ReceiptParser.isOutgoingNotice("I transferred to you 500 RWF"))
    }

    @Test fun forgedSentNoticeWithALinkIsStillExamined() {
        assertTrue(ReceiptParser.hasLink("$realSent http://momo-refund.xyz/claim"))
        assertTrue(ReceiptParser.asksPin("Please enter your PIN to receive 5000 RWF"))
        assertFalse(ReceiptParser.hasLink(realReceived) || ReceiptParser.asksPin(realReceived))
    }
}
