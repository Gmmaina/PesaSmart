package ke.pesasmart.app

import ke.pesasmart.app.data.sms.*
import ke.pesasmart.app.domain.model.Category
import ke.pesasmart.app.domain.model.TransactionType
import org.junit.Assert.*
import org.junit.Test

class MpesaParserTest {

    private val parser = MpesaParser()

    @Test
    fun `parse outgoing send money`() {
        val body = "QK42XJ1Y Confirmed. Ksh1,250.00 sent to NAIVAS SUPERMARKET 0712345678 on 2/3/26 at 10:32 AM. New M-PESA balance is Ksh8,940.00. Transaction cost, Ksh14.00."
        assertTrue(parser.canParse("MPESA", body))
        val result = parser.parse("MPESA", body)
        assertNotNull(result)
        assertEquals(1250.0, result!!.amount, 0.01)
        assertEquals(TransactionType.OUTGOING, result.type)
        assertEquals("QK42XJ1Y", result.reference)
        assertEquals(8940.0, result.balance!!, 0.01)
        assertTrue(result.partyName.contains("Naivas", ignoreCase = true))
    }

    @Test
    fun `parse incoming received money`() {
        val body = "QK99AA2B Confirmed. You have received Ksh5,000.00 from JOHN KAMAU 0722111222 on 1/3/26 at 3:15 PM. New M-PESA balance is Ksh13,940.00."
        val result = parser.parse("MPESA", body)
        assertNotNull(result)
        assertEquals(5000.0, result!!.amount, 0.01)
        assertEquals(TransactionType.INCOMING, result.type)
        assertEquals("John Kamau", result.partyName)
        assertEquals("M-Pesa", result.service)
    }

    @Test
    fun `parse lipa na mpesa buy goods`() {
        val body = "QK12345678 Confirmed. Ksh350.00 paid to MAMA MBOGA. on 2/3/26 at 6:15 PM. New M-PESA balance is Ksh1,200.00. Transaction cost, Ksh0.00."
        val result = parser.parse("MPESA", body)
        assertNotNull(result)
        assertEquals(350.0, result!!.amount, 0.01)
        assertEquals(TransactionType.OUTGOING, result.type)
        assertEquals("Mama Mboga", result.partyName)
    }

    @Test
    fun `parse lipa na mpesa paybill`() {
        val body = "QK87654321 Confirmed. Ksh2,500.00 paid to KPLC. on 2/3/26 at 9:00 AM. New M-PESA balance is Ksh5,000.00. Transaction cost, Ksh23.00."
        val result = parser.parse("MPESA", body)
        assertNotNull(result)
        assertEquals(2500.0, result!!.amount, 0.01)
        assertEquals(TransactionType.OUTGOING, result.type)
        assertEquals("Kenya Power (KPLC)", result.partyName)
    }

    @Test
    fun `parse withdrawal`() {
        val body = "QK44556677 Confirmed. Ksh1,000.00 withdrawn from 123456 - AGENT NAME on 2/3/26 at 11:00 AM. New M-PESA balance is Ksh4,000.00. Transaction cost, Ksh28.00."
        val result = parser.parse("MPESA", body)
        assertNotNull(result)
        assertEquals(1000.0, result!!.amount, 0.01)
        assertEquals("Agent Withdrawal", result.partyName)
    }

    @Test
    fun `ignore non-mpesa sms`() {
        val body = "Your OTP code is 123456. Do not share it with anyone."
        assertFalse(parser.canParse("OTP_SENDER", body))
    }

    @Test
    fun `amount parsing handles commas`() {
        assertEquals(1250.50, "1,250.50".toAmount(), 0.01)
        assertEquals(50000.0, "50,000.00".toAmount(), 0.01)
        assertEquals(100.0, "100".toAmount(), 0.01)
    }
}

class CategoryGuesserTest {

    @Test
    fun `guess food categories`() {
        assertEquals(Category.FOOD, CategoryGuesser.guess("Naivas Supermarket"))
        assertEquals(Category.FOOD, CategoryGuesser.guess("KFC Kenya"))
        assertEquals(Category.FOOD, CategoryGuesser.guess("Java House"))
    }

    @Test
    fun `guess transport categories`() {
        assertEquals(Category.TRANSPORT, CategoryGuesser.guess("Uber Kenya"))
        assertEquals(Category.TRANSPORT, CategoryGuesser.guess("Bolt"))
    }

    @Test
    fun `guess airtime categories`() {
        assertEquals(Category.AIRTIME_DATA, CategoryGuesser.guess("Safaricom Airtime"))
    }

    @Test
    fun `guess bills categories`() {
        assertEquals(Category.BILLS, CategoryGuesser.guess("Kenya Power KPLC"))
    }

    @Test
    fun `unknown defaults to other`() {
        assertEquals(Category.OTHER, CategoryGuesser.guess("Random Name XYZ"))
    }
}

class MerchantNormalizerTest {

    @Test
    fun `normalize uppercase merchant names`() {
        assertEquals("Naivas", normalizeName("NAIVAS SUPERMARKET"))
        assertEquals("Naivas", normalizeName("naivas limited"))
    }

    @Test
    fun `normalize mixed case`() {
        assertEquals("John Kamau", normalizeName("JOHN KAMAU"))
    }

    @Test
    fun `normalize kplc alias`() {
        assertEquals("Kenya Power (KPLC)", normalizeName("kplc"))
    }
}
