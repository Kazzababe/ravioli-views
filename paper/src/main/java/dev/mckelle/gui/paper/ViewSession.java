package dev.mckelle.gui.paper;

import dev.mckelle.gui.core.session.BaseViewSession;
import dev.mckelle.gui.paper.view.View;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Represents a single, active GUI session for a specific player.
 * <p>
 * This class encapsulates all the state associated with an open view, including the
 * root view component, the player viewing it, the underlying Bukkit inventory,
 * and the renderer responsible for drawing it.
 * </p>
 *
 * @param <D> The type of the properties (props) passed to the root view.
 */
final class ViewSession<D> extends BaseViewSession<Player, D, View<D>> {
    private final Inventory inventory;
    private final PaperInventoryRenderer<D> renderer;

    /**
     * Constructs a new view session. This is typically called by a {@link ViewManager}
     * when a view is opened for a player.
     *
     * @param rootView     The root {@link View} of this session.
     * @param initialProps The initial properties passed to the root view, may be {@code null}.
     * @param player       The player associated with this session.
     * @param inventory    The Bukkit {@link Inventory} this session is rendering to.
     * @param renderer     The renderer managing the drawing of this session's view.
     */
    ViewSession(
        @NotNull final View<D> rootView,
        @Nullable final D initialProps,
        @NotNull final Player player,
        @NotNull final Inventory inventory,
        @NotNull final PaperInventoryRenderer<D> renderer
    ) {
        super(rootView, initialProps, player);
        this.inventory = inventory;
        this.renderer = renderer;
    }

    /**
     * Gets the underlying Bukkit {@link Inventory} for this session.
     *
     * @return The inventory being rendered to.
     */
    @NotNull Inventory inventory() {
        return this.inventory;
    }

    /**
     * Gets the renderer responsible for drawing this session's view to the inventory.
     *
     * @return The {@link PaperInventoryRenderer} for this session.
     */
    @NotNull PaperInventoryRenderer<D> renderer() {
        return this.renderer;
    }
}
