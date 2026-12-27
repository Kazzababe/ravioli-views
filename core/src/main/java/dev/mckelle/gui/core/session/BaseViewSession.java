package dev.mckelle.gui.core.session;

import dev.mckelle.gui.api.ViewBase;
import dev.mckelle.gui.api.schedule.Scheduler;
import dev.mckelle.gui.core.spi.ViewSession;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.UnmodifiableView;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * Shared storage for platform view sessions.
 *
 * @param <V> viewer type
 * @param <D> props type
 * @param <R> root-view type
 */
public abstract class BaseViewSession<
    V,
    D,
    R extends ViewBase<V, D, ?, ?, ?, ?>
    > implements ViewSession<V, D> {
    private final R root;
    private final D props;
    private final V viewer;
    private final Set<Scheduler.TaskHandle> scheduledTasks = new HashSet<>();

    /**
     * Creates shared state for a mounted platform session.
     *
     * @param root   mounted root view
     * @param props  initial props, if any
     * @param viewer platform viewer
     */
    protected BaseViewSession(
        @NotNull final R root,
        @Nullable final D props,
        @NotNull final V viewer
    ) {
        this.root = root;
        this.props = props;
        this.viewer = viewer;
    }

    @Override
    public final @Nullable D getProps() {
        return this.props;
    }

    @Override
    public final @NotNull V getViewer() {
        return this.viewer;
    }

    @Override
    public final @NotNull R getRoot() {
        return this.root;
    }

    @Override
    public final void attachSchedulerTask(@NotNull final Scheduler.TaskHandle scheduledTask) {
        this.scheduledTasks.add(scheduledTask);
    }

    @Override
    public final void detachSchedulerTask(@NotNull final Scheduler.TaskHandle scheduledTask) {
        this.scheduledTasks.remove(scheduledTask);
    }

    @Override
    public final @UnmodifiableView @NotNull Collection<Scheduler.TaskHandle> getSchedulerTasks() {
        return Set.copyOf(this.scheduledTasks);
    }
}
