package dev.mckelle.gui.paper;

import org.bukkit.event.inventory.InventoryType;
import org.jetbrains.annotations.NotNull;

/**
 * Grid dimensions used by render contexts for supported inventory types.
 */
record InventoryDimensions(int width, int height) {

    static @NotNull InventoryDimensions forType(@NotNull final InventoryType type, final int chestRows) {
        return switch (type) {
            case HOPPER -> new InventoryDimensions(5, 1);
            case DISPENSER, DROPPER, CRAFTER -> new InventoryDimensions(3, 3);
            case CHEST -> new InventoryDimensions(9, Math.max(1, Math.min(chestRows, 6)));
            default -> throw new IllegalArgumentException("Unsupported inventory type " + type);
        };
    }

    int slots() {
        return this.width * this.height;
    }
}
