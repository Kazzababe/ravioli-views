package dev.mckelle.gui.core;

import dev.mckelle.gui.api.context.IClickContext;
import dev.mckelle.gui.api.interaction.ClickHandler;
import dev.mckelle.gui.api.render.ViewRenderable;
import dev.mckelle.gui.api.state.Ref;
import dev.mckelle.gui.api.state.State;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Opaque reconciliation state passed to platform render-context implementations.
 * Platform adapters should pass this object to {@link RootRenderContext} rather
 * than depending on the runtime's individual storage maps.
 *
 * @param <V> viewer type
 * @param <C> click-context type
 */
public final class RenderContextState<V, C extends IClickContext<V>> {
    private final Map<Integer, ViewRenderable> renderables;
    private final Map<Integer, ClickHandler<V, C>> clicks;
    private final Map<String, List<State<?>>> states;
    private final Map<String, List<Ref<?>>> refs;
    private final Map<String, List<Effect>> effects;
    private final Set<String> visited;

    RenderContextState(
        @NotNull final Map<Integer, ViewRenderable> renderables,
        @NotNull final Map<Integer, ClickHandler<V, C>> clicks,
        @NotNull final Map<String, List<State<?>>> states,
        @NotNull final Map<String, List<Ref<?>>> refs,
        @NotNull final Map<String, List<Effect>> effects,
        @NotNull final Set<String> visited
    ) {
        this.renderables = renderables;
        this.clicks = clicks;
        this.states = states;
        this.refs = refs;
        this.effects = effects;
        this.visited = visited;
    }

    Map<Integer, ViewRenderable> renderables() {
        return this.renderables;
    }

    Map<Integer, ClickHandler<V, C>> clicks() {
        return this.clicks;
    }

    Map<String, List<State<?>>> states() {
        return this.states;
    }

    Map<String, List<Ref<?>>> refs() {
        return this.refs;
    }

    Map<String, List<Effect>> effects() {
        return this.effects;
    }

    Set<String> visited() {
        return this.visited;
    }
}
