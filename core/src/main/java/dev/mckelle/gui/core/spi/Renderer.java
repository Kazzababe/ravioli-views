package dev.mckelle.gui.core.spi;

import dev.mckelle.gui.api.ViewBase;
import dev.mckelle.gui.core.render.Patch;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Platform adapter for mounting a view and applying reconciled slot changes.
 *
 * @param <V> viewer type
 * @param <D> props type
 * @param <R> root-view type
 */
public interface Renderer<V, D, R extends ViewBase<V, D, ?, ?, ?, ?>> {
    /**
     * Mounts a root view into a platform container.
     *
     * @param rootView    root view
     * @param initialProps initial props, if any
     * @param viewer      platform viewer
     * @param title       platform-compatible title
     * @param size        requested slot count
     * @return mounted session
     */
    @NotNull ViewSession<V, D> mount(
        @NotNull R rootView,
        @Nullable D initialProps,
        @NotNull V viewer,
        @NotNull Object title,
        int size
    );

    /**
     * Releases renderer-owned resources for a session.
     *
     * @param session session being unmounted
     */
    default void unmount(@NotNull final ViewSession<V, D> session) {
    }

    /**
     * Applies reconciled slot changes to the platform container.
     *
     * @param patch changes to apply
     */
    void apply(@NotNull Patch patch);
}
