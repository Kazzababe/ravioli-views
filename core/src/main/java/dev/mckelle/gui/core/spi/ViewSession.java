package dev.mckelle.gui.core.spi;

import dev.mckelle.gui.api.ViewBase;
import dev.mckelle.gui.api.schedule.Scheduler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.jetbrains.annotations.UnmodifiableView;

import java.util.Collection;

/**
 * Runtime state for one mounted view.
 *
 * @param <V> viewer type
 * @param <D> props type
 */
public interface ViewSession<V, D> {
    /** @return initial view props, if any */
    @Nullable D getProps();

    /** @return platform viewer */
    @NotNull V getViewer();

    /** @return mounted root view */
    @NotNull ViewBase<V, D, ?, ?, ?, ?> getRoot();

    /** @param scheduledTask task now owned by this session */
    void attachSchedulerTask(@NotNull Scheduler.TaskHandle scheduledTask);

    /** @param scheduledTask task no longer owned by this session */
    void detachSchedulerTask(@NotNull Scheduler.TaskHandle scheduledTask);

    /** @return snapshot of tasks owned by this session */
    @UnmodifiableView
    @NotNull Collection<Scheduler.TaskHandle> getSchedulerTasks();
}
