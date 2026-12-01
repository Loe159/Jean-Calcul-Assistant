package io.github.mangi.eta.ui.screens.food

import io.github.mangi.eta.food.*
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ShoppingTabModelsTest {
    private var id = 0L
    private fun line(name: String, product: Long?, aisle: Long?, state: ShoppingItemState, origin: ShoppingOrigin = ShoppingOrigin.Manual) =
        ShoppingItem(++id, product, name, ShoppingLineQuantity(1.0, 1, UnitCode.PIECE, "pièce"), aisle, state,
            listOf(ShoppingContribution("c$id", ShoppingQuantity(1.0, 1), origin)), "r$id")

    private val aisles = listOf(ShoppingAisle(1, "Légumes"), ShoppingAisle(null, "Autres"))
    private val slot = ShoppingOrigin.MealSlot("salad", 1, "tomato", MealSlotKey("2026-11-26", Meal.LUNCH))
    private val items = listOf(
        line("Tomates", 10, 1, ShoppingItemState.TODO, slot),
        line("Tomates", 10, 1, ShoppingItemState.IN_BASKET, ShoppingOrigin.Recipe("pasta", 1, "tomato")),
        line("Pommes", 11, 1, ShoppingItemState.IN_BASKET),
        line("Carottes", 12, 1, ShoppingItemState.STOCKED),
        line("Serviettes", null, null, ShoppingItemState.TODO),
    )
    private val projection = projectShopping(items, aisles)

    @Test
    fun `a product with one line left to buy stays to buy, with its meal origin`() {
        val (groups, stocked) = projection.toTabUi(mapOf("salad" to "Salade"), "", storeMode = false)
        val tomatoes = groups.flatMap { it.rows }.single { it.row.name == "Tomates" }
        assertEquals(ShoppingRowState.TODO, tomatoes.state)
        assertEquals(ShoppingOriginUi.Meal(LocalDate.of(2026, 11, 26), Meal.LUNCH, "Salade"), tomatoes.origin)
        assertEquals(listOf("Carottes"), stocked.map { it.row.name })
        assertEquals(listOf("Légumes", "Autres"), groups.map { it.name })
    }

    @Test
    fun `store mode lists what is left aisle by aisle, then the basket`() {
        val (groups, stocked) = projection.toTabUi(emptyMap(), "", storeMode = true)
        assertEquals(listOf("Légumes", "Autres", STORE_BASKET), groups.map { it.name })
        assertEquals(listOf("Pommes"), groups.last().rows.map { it.row.name })
        assertEquals(1, stocked.size)
    }

    @Test
    fun `put away excludes unresolved rows and uses chosen product and location`() {
        val free = line("Farine", null, null, ShoppingItemState.IN_BASKET)
        val (groups, _) = projectShopping(items + free, aisles).toTabUi(emptyMap(), "", storeMode = true)
        val rows = groups.single { it.name == STORE_BASKET }.rows
        val ready = rows.single { it.row.name == "Pommes" }
        val flour = rows.single { it.row.name == "Farine" }
        val places = setOf(1L, 2L)
        val choices = mapOf(ready.key to PutAwayChoice(11, locationId = 1), flour.key to PutAwayChoice(locationId = 2))
        assertEquals(1, rows.count { it.putAwayLines(choices.getValue(it.key), places).isNotEmpty() })
        val linked = flour.putAwayLines(PutAwayChoice(20, locationId = 2), places).single()
        assertEquals(free.id, linked.itemId)
        assertEquals(free.revision, linked.expectedRevision)
        assertEquals(20L, linked.grocyProductId)
        assertEquals(2L, linked.locationId)
        val created = flour.putAwayLines(PutAwayChoice(newProductName = " Farine ", locationId = 1), places).single()
        assertEquals(PutAwayNewProduct("Farine", 1), created.newProduct)
        assertEquals(emptyList<PutAwayLine>(), flour.putAwayLines(PutAwayChoice(20, locationId = 3), places))
        val attempt = PutAwayAttempt.new(listOf(linked))
        assertEquals(attempt.id, attempt.forLines(listOf(linked.copy())).id)
        org.junit.Assert.assertNotEquals(attempt.id, attempt.forLines(listOf(linked.copy(locationId = 1))).id)
    }

    @Test
    fun `search filters rows and free text lines cannot be stocked`() {
        val (groups, _) = projection.toTabUi(emptyMap(), "servi", storeMode = false)
        val towels = groups.single().rows.single()
        assertEquals("Serviettes", towels.row.name)
        assertEquals(false, towels.canStock)
    }
}
