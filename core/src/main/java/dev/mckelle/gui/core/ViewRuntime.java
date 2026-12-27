package dev.mckelle.gui.core;

import dev.mckelle.gui.api.context.IClickContext;
import dev.mckelle.gui.api.schedule.Scheduler;
import dev.mckelle.gui.core.spi.RenderContextFactory;
import dev.mckelle.gui.core.spi.Renderer;
import dev.mckelle.gui.core.spi.ViewSession;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;

/**
 * Platform-neutral lifecycle for one mounted view.
 * <p>
 * The runtime owns reconciliation, batches work dispatched through the view
 * scheduler, tracks scheduled tasks on the session, and performs unmount cleanup.
 * </p>
 */
public final class ViewRuntime<V, D, C extends IClickContext<V>> implements AutoCloseable {
    private final ViewSession<V, D> session;
    private final Renderer<V, D, ?> renderer;
    private final ViewReconciler<V, D, C> reconciler;
    private final Scheduler scheduler;

    private boolean closed;

    /**
     * Creates the shared runtime for one platform-mounted view.
     *
     * @param session           mounted view state
     * @param renderer          platform renderer receiving reconciled patches
     * @param platformScheduler platform scheduler used for view work
     * @param contextFactory    factory for the platform's root render context
     */
    public ViewRuntime(
        @NotNull final ViewSession<V, D> session,
        @NotNull final Renderer<V, D, ?> renderer,
        @NotNull final Scheduler platformScheduler,
        @NotNull final RenderContextFactory<V, D, C> contextFactory
    ) {
        this.session = session;
        this.renderer = renderer;
        this.scheduler = new ManagedScheduler(platformScheduler);

        this.reconciler = new ViewReconciler<>(contextFactory, session, renderer, this.scheduler);
    }

    /**
     * Returns the mounted session owned by this runtime.
     *
     * @return mounted session
     */
    public @NotNull ViewSession<V, D> session() {
        return this.session;
    }

    /**
     * Returns a scheduler that tracks tasks and batches their state updates.
     *
     * @return managed view scheduler
     */
    public @NotNull Scheduler scheduler() {
        return this.scheduler;
    }

    /**
     * Reconciles and applies the current view tree.
     */
    public void render() {
        this.reconciler.render();
    }

    /**
     * Coalesces state updates performed by an external platform callback.
     *
     * @param action callback to execute
     */
    public void batch(@NotNull final Runnable action) {
        this.reconciler.batch(action);
    }

    /**
     * Returns whether a batched platform callback is currently running.
     *
     * @return true while batching
     */
    public boolean isBatching() {
        return this.reconciler.isBatching();
    }

    /**
     * Cancels managed tasks, unmounts the renderer, and cleans all effects.
     */
    @Override
    public void close() {
        if (this.closed) {
            return;
        }
        this.closed = true;
        this.session.getSchedulerTasks().forEach(Scheduler.TaskHandle::cancel);
        this.renderer.unmount(this.session);
        this.reconciler.cleanup();
    }

    private final class ManagedScheduler implements Scheduler {
        private final Scheduler delegate;

        private ManagedScheduler(@NotNull final Scheduler delegate) {
            this.delegate = delegate;
        }

        @Override
        public @NotNull TaskHandle run(@NotNull final Runnable task) {
            return this.track(this.delegate.run(() -> ViewRuntime.this.reconciler.batch(task)));
        }

        @Override
        public @NotNull TaskHandle runLater(@NotNull final Runnable task, @NotNull final Duration delay) {
            return this.track(this.delegate.runLater(() -> ViewRuntime.this.reconciler.batch(task), delay));
        }

        @Override
        public @NotNull TaskHandle runRepeating(@NotNull final Runnable task, @NotNull final Duration interval) {
            return this.track(this.delegate.runRepeating(() -> ViewRuntime.this.reconciler.batch(task), interval));
        }

        private @NotNull TaskHandle track(@NotNull final TaskHandle handle) {
            ViewRuntime.this.session.attachSchedulerTask(handle);

            return () -> {
                handle.cancel();
                ViewRuntime.this.session.detachSchedulerTask(handle);
            };
        }
    }
}
