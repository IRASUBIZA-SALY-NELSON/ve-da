package rw.vedalabs.security.momo.alert

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TriageTest {

    @Test fun everydayChatNeverLeavesThePhone() {
        assertFalse(Triage.worthChecking("See you at the market at 5pm tomorrow"))
        assertFalse(Triage.worthChecking("Mwaramutse, mumeze mute?"))
        assertFalse(Triage.worthChecking("Happy birthday! Hope you have a lovely day with family"))
    }

    @Test fun shortTextIsIgnored() {
        assertFalse(Triage.worthChecking("pin"))
        assertFalse(Triage.worthChecking("   "))
    }

    @Test fun moneyAmountsAreChecked() {
        assertTrue(Triage.worthChecking("You have received 50,000 RWF from John"))
        assertTrue(Triage.worthChecking("Nakohereje 20000 FRW ejo"))
    }

    @Test fun linksAreChecked() {
        assertTrue(Triage.worthChecking("Look at this https://example.com/offer"))
        assertTrue(Triage.worthChecking("Visit www.example.com today please"))
    }

    @Test fun scamVocabularyIsChecked() {
        assertTrue(Triage.worthChecking("Please send me your PIN to unlock it"))
        assertTrue(Triage.worthChecking("Congratulations you are the winner of the draw"))
        assertTrue(Triage.worthChecking("Nakohereje amafaranga mu makosa, nyabuza"))
        assertTrue(Triage.worthChecking("Je l'ai envoyé par erreur, merci de renvoyer"))
    }

    @Test fun pinInsideAnotherWordDoesNotCount() {
        assertFalse(Triage.worthChecking("We are shopping and spinning around town"))
    }
}
