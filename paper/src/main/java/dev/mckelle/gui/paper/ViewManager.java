package dev.mckelle.gui.paper;

import dev.mckelle.gui.api.context.IRenderContext;
import dev.mckelle.gui.api.interaction.ClickHandler;
import dev.mckelle.gui.api.render.ViewRenderable;
import dev.mckelle.gui.api.schedule.Scheduler;
import dev.mckelle.gui.api.state.Ref;
import dev.mckelle.gui.api.state.State;
import dev.mckelle.gui.api.state.effect.Effect;
import dev.mckelle.gui.core.ViewReconciler;
import dev.mckelle.gui.core.ViewRegistry;
import dev.mckelle.gui.paper.compat.InventoryViewAdapter;
import dev.mckelle.gui.paper.compat.InventoryViewAdapterFactory;
import dev.mckelle.gui.paper.context.ClickContext;
import dev.mckelle.gui.paper.context.InitContext;
import dev.mckelle.gui.paper.context.PaperRenderContext;
import dev.mckelle.gui.paper.schedule.PaperScheduler;
import dev.mckelle.gui.paper.view.View;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Manages view sessions for Paper/Spigot servers.
 * <p>
 * This class owns view registration and opening, and delegates Bukkit event
 * routing for active sessions to {@link PaperInventoryEvents}.
 * </p>
 */
public final class ViewManager {
    private final Plugin plugin;
    private final ViewRegistry viewRegistry;
    private final Scheduler scheduler;
    private final InventoryViewAdapter inventoryViewAdapter;

    private final Map<UUID, PaperViewSession<?>> sessions = new HashMap<>();
    private final boolean reuseInventoryWhenPossible;

    /**
     * Initializes a new instance of the ViewManager.
     *
     * @param plugin The plugin instance that owns this ViewManager. Cannot be null.
     */
    public ViewManager(@NotNull final Plugin plugin) {
        this(plugin, false);
    }

    /**
     * Creates a new ViewManager instance responsible for managing views
     * within the plugin and optionally reusing inventories when possible.
     *
     * @param plugin                     The plugin instance that owns this ViewManager. Cannot be null.
     * @param reuseInventoryWhenPossible If true, attempts to reuse inventories across views to optimize performance and reduce memory usage.
     */
    @ApiStatus.Experimental
    public ViewManager(@NotNull final Plugin plugin, final boolean reuseInventoryWhenPossible) {
        this.plugin = plugin;
        this.reuseInventoryWhenPossible = reuseInventoryWhenPossible;
        this.viewRegistry = new ViewRegistry();
        this.scheduler = new PaperScheduler(plugin);
        this.inventoryViewAdapter = InventoryViewAdapterFactory.get();
    }

    /**
     * Registers the event listeners for this ViewManager.
     * This method must be called to enable view functionality.
     */
    public void register() {
        Bukkit.getPluginManager().registerEvents(
            new PaperInventoryEvents(this.sessions, this.inventoryViewAdapter),
            this.plugin
        );
    }

    /**
     * Registers a view class for later use.
     * Registered views can be opened using {@link #openView(Class, Player)}.
     *
     * @param view The view to register.
     */
    public void registerView(@NotNull final View<?> view) {
        this.viewRegistry.registerView(view);
    }

    /**
     * Checks whether a view of the given type is currently open for the specified player.
     *
     * @param player    The player to check.
     * @param viewClass The view class to look for.
     * @return {@code true} if that view is open for the player; {@code false} otherwise.
     */
    public boolean isOpen(@NotNull final Player player, @NotNull final Class<? extends View<?>> viewClass) {
        final PaperViewSession<?> session = this.sessions.get(player.getUniqueId());

        if (session == null) {
            return false;
        }
        return session.session.getRoot().getClass() == viewClass;
    }

    /**
     * Checks whether any player currently has a view of the given type open.
     *
     * @param viewClass The view class to look for.
     * @return {@code true} if any session's root view matches; {@code false} otherwise.
     */
    public boolean isOpen(@NotNull final Class<? extends View<?>> viewClass) {
        return this.sessions
            .values()
            .stream()
            .anyMatch((session) -> session.session.getRoot().getClass() == viewClass);
    }

    /**
     * Opens a registered view for the given player without any props.
     *
     * @param viewClass The class of the view to open.
     * @param player    The player who will see the view.
     * @param <T>       The type of the view.
     * @throws IllegalArgumentException If the view class is not registered.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public <T extends View<?>> void openView(
        @NotNull final Class<T> viewClass,
        @NotNull final Player player
    ) {
        this.openView((Class<? extends View>) viewClass, player, null);
    }

    /**
     * Opens a registered view for the given player, passing in optional props.
     *
     * @param viewClass The class of the view to open.
     * @param player    The player who will see the view.
     * @param props     Optional view-specific properties; may be {@code null}.
     * @param <T>       The type of the view.
     * @param <D>       The type of the props.
     * @throws IllegalArgumentException If the view class is not registered.
     */
    public <T extends View<D>, D> void openView(
        @NotNull final Class<T> viewClass,
        @NotNull final Player player,
        @Nullable final D props
    ) {
        if (!Bukkit.isPrimaryThread()) {
            Bukkit.getScheduler().runTask(this.plugin, () -> this.openView(viewClass, player, props));

            return;
        }
        final var view = this.viewRegistry.getView(viewClass);

        if (view == null) {
            throw new IllegalArgumentException("Unknown view class " + viewClass.getName());
        }
        final InitContext<D> init = new InitContext<>(player, props);
        @SuppressWarnings("unchecked") final View<D> standardView = (View<D>) view;

        standardView.init(init);

        final InventoryType requestedType = init.getType();
        final InventoryDimensions dimensions = InventoryDimensions.forType(requestedType, init.getSize());
        final int width = dimensions.width();
        final int height = dimensions.height();
        final int slots = dimensions.slots();
        // Attempt to reuse the existing inventory if compatible (same type and size)
        final PaperViewSession<?> existing = this.sessions.get(player.getUniqueId());

        if (existing != null && this.reuseInventoryWhenPossible) {
            final Inventory currentInventory = existing.session.inventory();
            final InventoryType currentType = currentInventory.getType();
            boolean canReuse = currentType == requestedType;

            if (canReuse && currentType == InventoryType.CHEST) {
                canReuse = currentInventory.getSize() == slots; // Same number of slots (9 * rows)
            }
            if (canReuse) {
                @SuppressWarnings("unchecked") final ViewSession<D> existingSession = (ViewSession<D>) existing.session;
                final PaperInventoryRenderer<D> renderer = existingSession.renderer();

                existing.close();

                final ViewSession<D> session = renderer.remount(standardView, props);

                // Update title without closing the inventory
                final Component title = init.getTitle();
                final String titleString = LegacyComponentSerializer.legacySection().serialize(title);

                //noinspection deprecation
                this.inventoryViewAdapter.setOpenInventoryTitle(player, titleString);

                // Use a ref for the reconciler so the scheduler can access it during render
                final Ref<ViewReconciler<Player>> reconcilerRef = new Ref<>(null);
                final ViewReconciler<Player> reconciler = new ViewReconciler<>(
                    new IRenderContext.RenderContextCreator<Player, D, ClickContext, IRenderContext<Player, D, ClickContext>>() {
                        @Override
                        public @NotNull IRenderContext<Player, D, ClickContext> create(
                            @NotNull final Map<Integer, ViewRenderable> renderables,
                            @NotNull final Map<Integer, ClickHandler<Player, ClickContext>> clicks,
                            @NotNull final Map<String, List<State<?>>> stateMap,
                            @NotNull final Map<String, List<Ref<?>>> refMap,
                            @NotNull final Map<String, List<Effect>> effectMap,
                            @NotNull final Set<String> visited,
                            @NotNull final Runnable requestUpdateFn
                        ) {
                            return new PaperRenderContext<>(
                                props,
                                ViewManager.this.createScheduler(session, reconcilerRef),
                                session,
                                renderables,
                                clicks,
                                stateMap,
                                refMap,
                                effectMap,
                                visited,
                                requestUpdateFn,
                                session.inventory(),
                                ViewManager.this.plugin,
                                width,
                                height
                            );
                        }
                    },
                    session,
                    renderer
                );

                reconcilerRef.set(reconciler);
                reconciler.render();
                this.sessions.put(
                    player.getUniqueId(),
                    new PaperViewSession<D>(session, reconciler, new AtomicLong(0))
                );
                return;
            }
        }
        final PaperInventoryRenderer<D> renderer = new PaperInventoryRenderer<>(requestedType);
        final ViewSession<D> session = renderer.mount(standardView, props, player, init.getTitle(), slots);

        // Use a ref for the reconciler so the scheduler can access it during render
        final Ref<ViewReconciler<Player>> reconcilerRef = new Ref<>(null);
        final ViewReconciler<Player> reconciler = new ViewReconciler<>(
            new IRenderContext.RenderContextCreator<Player, D, ClickContext, IRenderContext<Player, D, ClickContext>>() {
                @Override
                public @NotNull IRenderContext<Player, D, ClickContext> create(
                    @NotNull final Map<Integer, ViewRenderable> renderables,
                    @NotNull final Map<Integer, ClickHandler<Player, ClickContext>> clicks,
                    @NotNull final Map<String, List<State<?>>> stateMap,
                    @NotNull final Map<String, List<Ref<?>>> refMap,
                    @NotNull final Map<String, List<Effect>> effectMap,
                    @NotNull final Set<String> visited,
                    @NotNull final Runnable requestUpdateFn
                ) {
                    return new PaperRenderContext<>(
                        props,
                        ViewManager.this.createScheduler(session, reconcilerRef),
                        session,
                        renderables,
                        clicks,
                        stateMap,
                        refMap,
                        effectMap,
                        visited,
                        requestUpdateFn,
                        session.inventory(),
                        ViewManager.this.plugin,
                        width,
                        height
                    );
                }
            },
            session,
            renderer
        );

        reconcilerRef.set(reconciler);
        reconciler.render();
        this.sessions.put(player.getUniqueId(), new PaperViewSession<D>(session, reconciler, new AtomicLong(0)));
    }

    private @NotNull Scheduler createScheduler(
        @NotNull final ViewSession<?> session,
        @NotNull final Ref<ViewReconciler<Player>> reconcilerRef
    ) {
        return new Scheduler() {
            @Override
            public @NotNull TaskHandle run(@NotNull final Runnable task) {
                final TaskHandle handle = ViewManager.this.scheduler.run(() -> {
                    final ViewReconciler<Player> reconciler = reconcilerRef.get();

                    if (reconciler != null) {
                        reconciler.batch(task);
                    } else {
                        task.run();
                    }
                });

                session.attachSchedulerTask(handle);

                return () -> {
                    handle.cancel();
                    session.detachSchedulerTask(handle);
                };
            }

            @Override
            public @NotNull TaskHandle runLater(@NotNull final Runnable task, @NotNull final Duration delay) {
                final TaskHandle handle = ViewManager.this.scheduler.runLater(
                    () -> {
                        final ViewReconciler<Player> reconciler = reconcilerRef.get();

                        if (reconciler != null) {
                            reconciler.batch(task);
                        } else {
                            task.run();
                        }
                    }, delay
                );

                session.attachSchedulerTask(handle);

                return () -> {
                    handle.cancel();
                    session.detachSchedulerTask(handle);
                };
            }

            @Override
            public @NotNull TaskHandle runRepeating(@NotNull final Runnable task, @NotNull final Duration interval) {
                final TaskHandle handle = ViewManager.this.scheduler.runRepeating(
                    () -> {
                        final ViewReconciler<Player> reconciler = reconcilerRef.get();

                        if (reconciler != null) {
                            reconciler.batch(task);
                        } else {
                            task.run();
                        }
                    }, interval
                );

                session.attachSchedulerTask(handle);

                return () -> {
                    handle.cancel();
                    session.detachSchedulerTask(handle);
                };
            }
        };
    }
}
