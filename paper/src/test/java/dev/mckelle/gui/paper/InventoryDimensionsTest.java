package dev.mckelle.gui.paper;

import org.bukkit.event.inventory.InventoryType;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class InventoryDimensionsTest {

    @Test
    void resolvesSupportedInventoryGrids() {
        assertEquals(new InventoryDimensions(5, 1), InventoryDimensions.forType(InventoryType.HOPPER, 6));
        assertEquals(new InventoryDimensions(3, 3), InventoryDimensions.forType(InventoryType.DISPENSER, 6));
        assertEquals(new InventoryDimensions(3, 3), InventoryDimensions.forType(InventoryType.DROPPER, 6));
        assertEquals(new InventoryDimensions(3, 3), InventoryDimensions.forType(InventoryType.CRAFTER, 6));
        assertEquals(new InventoryDimensions(9, 4), InventoryDimensions.forType(InventoryType.CHEST, 4));
    }

    @Test
    void clampsChestRows() {
        assertEquals(new InventoryDimensions(9, 1), InventoryDimensions.forType(InventoryType.CHEST, 0));
        assertEquals(new InventoryDimensions(9, 6), InventoryDimensions.forType(InventoryType.CHEST, 10));
    }

    @Test
    void rejectsUnsupportedTypes() {
        assertThrows(
            IllegalArgumentException.class,
            () -> InventoryDimensions.forType(InventoryType.ANVIL, 1)
        );
    }
}
