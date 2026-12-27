package dev.mckelle.gui.core.spi;

import dev.mckelle.gui.api.context.IClickContext;
import dev.mckelle.gui.api.context.IRenderContext;
import dev.mckelle.gui.api.schedule.Scheduler;
import dev.mckelle.gui.core.RenderContextState;
import org.jetbrains.annotations.NotNull;

/**
 * Creates a platform render context around one reconciliation pass.
 *
 * @param <V> viewer type
 * @param <D> view props type
 * @param <C> click-context type
 */
@FunctionalInterface
public interface RenderContextFactory<V, D, C extends IClickContext<V>> {
    /**
     * Creates one root context backed by the supplied reconciliation state.
     *
     * @param state         opaque state for the current render
     * @param requestUpdate callback that requests another render
     * @param scheduler     session-managed platform scheduler
     * @return platform root context
     */
    @NotNull IRenderContext<V, D, C> create(
        @NotNull RenderContextState<V, C> state,
        @NotNull Runnable requestUpdate,
        @NotNull Scheduler scheduler
    );
}
