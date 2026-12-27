package dev.mckelle.gui.core.render;

import dev.mckelle.gui.api.interaction.ClickHandler;
import dev.mckelle.gui.api.render.ViewRenderable;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Slot-level changes produced by reconciliation and consumed by a platform renderer.
 *
 * @param diffs changes to apply
 */
public record Patch(@NotNull List<Diff> diffs) {
    /**
     * One reconciled slot mutation.
     */
    public sealed interface Diff permits Set, Clear {
    }

    /**
     * Sets a renderable and optional click handler at a slot.
     *
     * @param slot       destination slot
     * @param renderable renderable to display
     * @param click      click handler, if any
     */
    public record Set(
        int slot,
        @NotNull ViewRenderable renderable,
        @Nullable ClickHandler<?, ?> click
    ) implements Diff {
    }

    /**
     * Clears a slot.
     *
     * @param slot destination slot
     */
    public record Clear(int slot) implements Diff {
    }
}
