package dev.mckelle.gui.core;

import dev.mckelle.gui.api.ViewBase;
import dev.mckelle.gui.api.context.IClickContext;
import dev.mckelle.gui.api.context.ICloseContext;
import dev.mckelle.gui.api.context.IInitContext;
import dev.mckelle.gui.api.render.ViewRenderable;
import dev.mckelle.gui.api.schedule.Scheduler;
import dev.mckelle.gui.api.state.State;
import dev.mckelle.gui.core.render.Patch;
import dev.mckelle.gui.core.session.BaseViewSession;
import dev.mckelle.gui.core.spi.Renderer;
import dev.mckelle.gui.core.spi.ViewSession;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ViewRuntimeTest {

    @Test
    void reconciliationEmitsOnlyChangedSlots() {
        final AtomicReference<String> value = new AtomicReference<>("first");
        final AtomicBoolean visible = new AtomicBoolean(true);
        final TestView view = new TestView((context) -> {
            if (visible.get()) {
                context.set(0, new TestRenderable(value.get()));
            }
        });
        final Fixture fixture = new Fixture(view);

        fixture.runtime.render();
        assertEquals(1, fixture.renderer.patches.size());
        final Patch.Set initial = assertInstanceOf(
            Patch.Set.class,
            fixture.renderer.patches.get(0).diffs().get(0)
        );
        assertEquals(new TestRenderable("first"), initial.renderable());

        fixture.runtime.render();
        assertTrue(fixture.renderer.lastPatch().diffs().isEmpty());

        value.set("second");
        fixture.runtime.render();
        final Patch.Set changed = assertInstanceOf(Patch.Set.class, fixture.renderer.lastPatch().diffs().get(0));
        assertEquals(new TestRenderable("second"), changed.renderable());

        visible.set(false);
        fixture.runtime.render();
        assertInstanceOf(Patch.Clear.class, fixture.renderer.lastPatch().diffs().get(0));
    }

    @Test
    void batchingCoalescesStateUpdatesIntoOneRender() {
        final AtomicReference<State<Integer>> stateRef = new AtomicReference<>();
        final AtomicInteger renders = new AtomicInteger();
        final TestView view = new TestView((context) -> {
            final State<Integer> state = context.useState(0);

            stateRef.set(state);
            renders.incrementAndGet();
            context.set(0, new TestRenderable(String.valueOf(state.get())));
        });
        final Fixture fixture = new Fixture(view);

        fixture.runtime.render();
        fixture.runtime.batch(() -> {
            stateRef.get().set(1);
            stateRef.get().set(2);
        });

        assertEquals(2, renders.get());
        final Patch.Set changed = assertInstanceOf(Patch.Set.class, fixture.renderer.lastPatch().diffs().get(0));
        assertEquals(new TestRenderable("2"), changed.renderable());
    }

    @Test
    void closeCancelsTasksAndCleansEffectsOnce() {
        final AtomicInteger cleanups = new AtomicInteger();
        final TestView view = new TestView((context) -> context.useEffect(
            () -> cleanups::incrementAndGet,
            List.of()
        ));
        final Fixture fixture = new Fixture(view);

        fixture.runtime.render();
        final Scheduler.TaskHandle later = fixture.runtime.scheduler().runLater(() -> {
        }, Duration.ofSeconds(1));
        final Scheduler.TaskHandle repeating = fixture.runtime.scheduler().runRepeating(() -> {
        }, Duration.ofSeconds(1));

        assertEquals(3, fixture.session.getSchedulerTasks().size());
        later.cancel();
        assertEquals(2, fixture.session.getSchedulerTasks().size());

        fixture.runtime.close();
        fixture.runtime.close();

        assertEquals(1, fixture.renderer.unmounts.get());
        assertEquals(1, cleanups.get());
        assertTrue(fixture.scheduler.handles.stream().allMatch((handle) -> handle.cancelled.get()));
        assertNotNull(repeating);
    }

    @Test
    void schedulerWorkRunsInsideAReconciliationBatch() {
        final TestView view = new TestView((context) -> {
        });
        final Fixture fixture = new Fixture(view);
        final AtomicBoolean batching = new AtomicBoolean();

        fixture.runtime.scheduler().run(() -> batching.set(fixture.runtime.isBatching()));

        assertTrue(batching.get());
    }

    private static final class Fixture {
        private final ImmediateScheduler scheduler = new ImmediateScheduler();
        private final TestRenderer renderer = new TestRenderer();
        private final TestSession session;
        private final ViewRuntime<String, Void, TestClickContext> runtime;

        private Fixture(@NotNull final TestView view) {
            this.session = new TestSession(view);
            this.runtime = new ViewRuntime<>(
                this.session,
                this.renderer,
                this.scheduler,
                (state, requestUpdate, managedScheduler) -> new TestRenderContext(
                    managedScheduler,
                    this.session,
                    state,
                    requestUpdate
                )
            );
        }
    }

    private static final class TestRenderContext extends RootRenderContext<String, Void, TestClickContext> {
        private TestRenderContext(
            @NotNull final Scheduler scheduler,
            @NotNull final TestSession session,
            @NotNull final RenderContextState<String, TestClickContext> state,
            @NotNull final Runnable requestUpdate
        ) {
            super(null, scheduler, session, state, requestUpdate, 9, 1);
        }

        @Override
        public void updateTitle(@NotNull final String title) {
        }
    }

    private static final class TestView extends ViewBase<
        String,
        Void,
        TestClickContext,
        TestCloseContext,
        TestInitContext,
        TestRenderContext
        > {
        private final Consumer<TestRenderContext> render;

        private TestView(@NotNull final Consumer<TestRenderContext> render) {
            this.render = render;
        }

        @Override
        public void init(@NotNull final TestInitContext context) {
        }

        @Override
        public void render(@NotNull final TestRenderContext context) {
            this.render.accept(context);
        }

        @Override
        public void close(@NotNull final TestCloseContext context) {
        }
    }

    private static final class TestSession extends BaseViewSession<String, Void, TestView> {
        private TestSession(@NotNull final TestView root) {
            super(root, null, "viewer");
        }
    }

    private static final class TestRenderer implements Renderer<String, Void, TestView> {
        private final List<Patch> patches = new ArrayList<>();
        private final AtomicInteger unmounts = new AtomicInteger();

        @Override
        public @NotNull ViewSession<String, Void> mount(
            @NotNull final TestView rootView,
            @Nullable final Void initialProps,
            @NotNull final String viewer,
            @NotNull final Object title,
            final int size
        ) {
            throw new UnsupportedOperationException("Mounting is platform-owned in this fixture");
        }

        @Override
        public void unmount(@NotNull final ViewSession<String, Void> session) {
            this.unmounts.incrementAndGet();
        }

        @Override
        public void apply(@NotNull final Patch patch) {
            this.patches.add(patch);
        }

        private @NotNull Patch lastPatch() {
            return this.patches.get(this.patches.size() - 1);
        }
    }

    private static final class ImmediateScheduler implements Scheduler {
        private final List<TestTaskHandle> handles = new ArrayList<>();

        @Override
        public @NotNull TaskHandle run(@NotNull final Runnable task) {
            final TestTaskHandle handle = this.newHandle();

            task.run();
            return handle;
        }

        @Override
        public @NotNull TaskHandle runLater(@NotNull final Runnable task, @NotNull final Duration delay) {
            return this.newHandle();
        }

        @Override
        public @NotNull TaskHandle runRepeating(@NotNull final Runnable task, @NotNull final Duration interval) {
            return this.newHandle();
        }

        private @NotNull TestTaskHandle newHandle() {
            final TestTaskHandle handle = new TestTaskHandle();

            this.handles.add(handle);
            return handle;
        }
    }

    private static final class TestTaskHandle implements Scheduler.TaskHandle {
        private final AtomicBoolean cancelled = new AtomicBoolean();

        @Override
        public void cancel() {
            this.cancelled.set(true);
        }
    }

    private record TestRenderable(@NotNull String value) implements ViewRenderable {
    }

    private record TestClickContext(@NotNull String viewer) implements IClickContext<String> {
        @Override
        public @NotNull String getViewer() {
            return this.viewer;
        }
    }

    private static final class TestInitContext implements IInitContext<String, Void> {
        @Override
        public @NotNull String getViewer() {
            return "viewer";
        }

        @Override
        public @Nullable Void getProps() {
            return null;
        }

        @Override
        public void size(final int rows) {
        }

        @Override
        public void title(@NotNull final String title) {
        }
    }

    private static final class TestCloseContext implements ICloseContext<String, Void> {
        @Override
        public @NotNull String getViewer() {
            return "viewer";
        }

        @Override
        public @Nullable Void getProps() {
            return null;
        }
    }
}
