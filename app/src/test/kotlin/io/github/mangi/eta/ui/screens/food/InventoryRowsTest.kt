package io.github.mangi.eta.ui.screens.food

import io.github.mangi.eta.food.*
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class InventoryRowsTest {
    private val today = LocalDate.of(2026, 12, 1)
    private val places = listOf(PantryLocation(2, "Frigo"))
    private val item = PantryItem(7, "Pomme", "pomme", 1.0, 0.0, StockUnit(1, "pièce", UnitCode.PIECE),
        2, null, PantryStatus.AVAILABLE, 0.0, StockConfidence.CONFIRMED, emptyList())

    @Test fun `fresh stock appears with or without a batch kind or date`() {
        for (kind in listOf(null, LocationKind.FRIDGE)) {
            for (date in listOf(null, today, LocalDate.of(2999, 12, 31))) {
                val batch = PantryBatch("lot", 1.0, date?.toString(), 2, false, locationKind = kind)
                val pantry = PantryResponse(1, "", places, listOf(item.copy(batches = listOf(batch))))
                assertEquals(LocationKind.FRIDGE, pantry.rows().single().kind)
                assertEquals(date, pantry.rows().single().bestBefore)
                assertTrue(pantry.addedVisibility(7))
            }
        }
    }

    @Test fun `a missing or out of stock product is not visible`() {
        val pantry = PantryResponse(1, "", places, listOf(item.copy(status = PantryStatus.OUT_OF_STOCK)))
        assertFalse(pantry.addedVisibility(7))
        assertFalse(pantry.copy(items = listOf(item)).addedVisibility(8))
        assertFalse((null as PantryResponse?).addedVisibility(7))
    }
}
