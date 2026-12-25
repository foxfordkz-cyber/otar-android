package kz.otar

import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

class ListingTest : ScreenTest() {
    private fun open(listing: Listing) = show { ListingDetailScreen(listing, onBack = {}) }

    @Test
    fun `WhatsApp gets the international form of a number written with 8`() {
        open(Listing(id = "l1", price = 250000.0, sellerId = "seller", contactPhone = "8 (701) 123-45-67"))
        click("WhatsApp")
        val opened = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
        assertEquals("https://wa.me/77011234567", opened.dataString)
    }

    @Test
    fun `seller who left no phone can be written to`() {
        open(Listing(id = "l1", price = 250000.0, sellerId = "seller"))
        click("💬 Написать продавцу")
        assertEquals("seller", waitForWrites("chats").single().body["seller_id"]?.jsonPrimitive?.content)
    }

    @Test
    fun `own listing without a phone offers no contacts`() {
        open(Listing(id = "l1", price = 250000.0, sellerId = "me"))
        waitForText("Характеристики")
        assertFalse(isShown("Связаться с продавцом"))
        assertFalse(isShown("💬 Написать продавцу"))
    }

    // так выглядит объявление из карточки животного: там область не спрашивают
    @Test
    fun `edited listing without a region stays without it`() {
        show {
            NewListingScreen(
                existing = Listing(id = "l1", price = 250000.0, title = "Тёлка"),
                onBack = {}, onPosted = {}
            )
        }
        click("Сохранить изменения")
        assertEquals(JsonNull, waitForWrites("market_listings").single().body["region"])
    }
}
