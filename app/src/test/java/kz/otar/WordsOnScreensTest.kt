package kz.otar

import org.junit.Test

// 1 голова, 2 головы, 5 голов
class WordsOnScreensTest : ScreenTest() {
    private fun putListing(seller: String) = server.put(
        "market_listings",
        """{"id":"l1","price":250000,"status":"active","title":"Тёлка","seller_id":"$seller"}"""
    )

    @Test
    fun `herd of one sick animal`() {
        putFarm()
        server.put(
            "animals",
            """{"id":"a1","farm_id":"f1","species":"cow","name":"Зорька","health_status":"sick"}"""
        )
        show { ListScreen(onOpenAnimal = {}) }
        waitForText("1 голова · 1 требует внимания")
    }

    @Test
    fun `seller with one listing`() {
        server.put("profiles", """{"id":"seller","display_name":"Айгуль","created_at":"2026-03-15T10:00:00Z"}""")
        putListing(seller = "seller")
        show { SellerProfileScreen("seller", onBack = {}, onOpenListing = {}) }
        waitForText("1 активное объявление")
        waitForText("на Otar с марта 2026")
    }

    @Test
    fun `one own listing`() {
        putListing(seller = "me")
        show { MyListingsScreen(onBack = {}) }
        waitForText("1 активное")
    }

    @Test
    fun `one listing in the market`() {
        putListing(seller = "seller")
        show { MarketScreen() }
        waitForText("1 из 1 объявления")
    }

    @Test
    fun `one favourite`() {
        putListing(seller = "seller")
        server.put("favorites", """{"id":"v1","listing_id":"l1"}""")
        show { FavoritesScreen(onBack = {}) }
        waitForText("1 объявление")
    }

    @Test
    fun `one chat`() {
        server.put("chats", """{"id":"c1","buyer_id":"me","seller_id":"seller"}""")
        show { ChatsListScreen() }
        waitForText("1 диалог")
    }

    @Test
    fun `one reminder`() {
        putFarm()
        server.put("reminders", """{"id":"r1","farm_id":"f1","title":"Ящур","done":false,"remind_date":"2026-03-01"}""")
        show { RemindersScreen(onBack = {}) }
        waitForText("1 активное")
    }

    @Test
    fun `listing of two animals`() {
        show { ListingDetailScreen(Listing(id = "l1", price = 500000.0, headCount = 2), onBack = {}) }
        waitForText("2 головы")
    }
}
