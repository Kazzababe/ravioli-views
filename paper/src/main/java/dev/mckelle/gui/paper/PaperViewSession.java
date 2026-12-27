package dev.mckelle.gui.paper;

import dev.mckelle.gui.core.ViewRuntime;
import dev.mckelle.gui.paper.context.ClickContext;
import dev.mckelle.gui.paper.context.CloseContext;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.concurrent.atomic.AtomicLong;

/**
 * Internal Paper state associated with one player's open view.
 */
final class PaperViewSession<D> {
    final @NotNull ViewSession<D> session;
    final @NotNull ViewRuntime<Player, D, ClickContext> runtime;
    final @NotNull AtomicLong lastInteracted;

    PaperViewSession(
        @NotNull final ViewSession<D> session,
        @NotNull final ViewRuntime<Player, D, ClickContext> runtime,
        @NotNull final AtomicLong lastInteracted
    ) {
        this.session = session;
        this.runtime = runtime;
        this.lastInteracted = lastInteracted;
    }

    void close() {
        final Player player = this.session.getViewer();

        this.session.getRoot().close(new CloseContext<>(
            player,
            this.session.getProps(),
            this.session.inventory()
        ));
        this.runtime.close();
    }
}
