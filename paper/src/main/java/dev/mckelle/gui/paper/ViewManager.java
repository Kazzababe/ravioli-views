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
import dev.mckelle.gui.paper.component.container.VirtualContainerViewComponent;
import dev.mckelle.gui.paper.component.container.VirtualContainerViewComponent.ChangeEvent;
import dev.mckelle.gui.paper.component.container.VirtualContainerViewComponent.EditableSlot;
import dev.mckelle.gui.paper.context.ClickContext;
import dev.mckelle.gui.paper.context.CloseContext;
import dev.mckelle.gui.paper.context.InitContext;
import dev.mckelle.gui.paper.context.PaperRenderContext;
import dev.mckelle.gui.paper.schedule.PaperScheduler;
import dev.mckelle.gui.paper.util.InventorySnapshot;
import dev.mckelle.gui.paper.util.InventoryUtils;
import dev.mckelle.gui.paper.view.View;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;

/**
 * Manages view sessions for Paper/Spigot servers.
 * <p>
 * This class handles the lifecycle of GUI views, including registration,
 * opening, closing, and event handling for player interactions.
 * </p>
 */
public final class ViewManager {
    private final Plugin plugin;
    private final ViewRegistry viewRegistry;
    private final Scheduler scheduler;
    private final InventoryViewAdapter inventoryViewAdapter;

    private final Map<UUID, PlayerViewSession<?>> sessions = new HashMap<>();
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
        Bukkit.getPluginManager().registerEvents(new ViewListeners(), this.plugin);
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
        final PlayerViewSession<?> session = this.sessions.get(player.getUniqueId());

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
        final int width;
        final int height;

        switch (requestedType) {
            case HOPPER -> {
                width = 5;
                height = 1;
            }
            case DISPENSER, DROPPER, CRAFTER -> {
                width = 3;
                height = 3;
            }
            case CHEST -> {
                width = 9;
                height = Math.max(1, Math.min(init.getSize(), 6));
            }
            default -> throw new IllegalArgumentException("Unsupported inventory type " + requestedType);
        }
        final int slots = width * height;
        // Attempt to reuse the existing inventory if compatible (same type and size)
        final PlayerViewSession<?> existing = this.sessions.get(player.getUniqueId());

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

                existingSession.getRoot().close(new CloseContext<>(
                    player,
                    existingSession.getProps(),
                    existingSession.inventory()
                ));
                existingSession.renderer().unmount(existingSession);
                existing.reconciler.cleanup();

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
                    new PlayerViewSession<D>(session, reconciler, new AtomicLong(0))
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
                        9,
                        session.inventory().getSize() / 9
                    );
                }
            },
            session,
            renderer
        );

        reconcilerRef.set(reconciler);
        reconciler.render();
        this.sessions.put(player.getUniqueId(), new PlayerViewSession<D>(session, reconciler, new AtomicLong(0)));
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

    /**
     * Internal event listener class for handling inventory and player events
     * related to managed views.
     */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private final class ViewListeners implements Listener {
        /**
         * Handles clicks inside a managed view inventory.
         *
         * @param event The inventory click event.
         */
        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        private void onClick(@NotNull final InventoryClickEvent event) {
            if (!(event.getWhoClicked() instanceof final Player player)) {
                return;
            }
            final PlayerViewSession<?> playerSession = ViewManager.this.sessions.get(player.getUniqueId());

            if (playerSession == null || ViewManager.this.inventoryViewAdapter.getTopInventory(event) != playerSession.session.inventory()) {
                return;
            }
            final long now = System.currentTimeMillis();
            final long lastClicked = playerSession.lastInteracted.get();
            final long elapsed = now - lastClicked;

            if (elapsed < 50) {
                event.setCancelled(true);

                return;
            }
            final Inventory topInventory = playerSession.session.inventory();
            final Inventory clickedInventory = event.getClickedInventory();

            playerSession.lastInteracted.set(now);

            if (event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY
                && clickedInventory != null
                && clickedInventory != topInventory) {
                final ItemStack originalItem = event.getCurrentItem();

                if (originalItem == null || originalItem.isEmpty()) {
                    return;
                }
                event.setCancelled(true);

                final ItemStack itemToMove = originalItem.clone();
                final ItemStack sourceBefore = originalItem.clone();
                final int sourceSlot = event.getSlot();
                final InventorySnapshot snapshot = new InventorySnapshot(topInventory);

                // Track changes to fire onChange after all mutations, grouped by EditableSlot
                final Map<Integer, ItemStack> oldItems = new HashMap<>();
                final Map<Integer, ItemStack> newItems = new HashMap<>();
                final Map<Integer, EditableSlot> affectedSlots = new HashMap<>();

                // Merge into existing stacks first
                for (int slotIndex = 0; slotIndex < topInventory.getSize(); slotIndex++) {
                    if (itemToMove.getAmount() <= 0) {
                        break;
                    }
                    final var possibleSlot = playerSession.session.renderer().renderables().get(slotIndex);

                    if (!(possibleSlot instanceof final EditableSlot editableSlot)) {
                        continue;
                    }
                    // Check this specific slot's filter
                    if (!editableSlot.filter().test(itemToMove)) {
                        continue;
                    }
                    final ItemStack existingItem = topInventory.getItem(slotIndex);

                    if (existingItem == null || existingItem.isEmpty() || !existingItem.isSimilar(itemToMove)) {
                        continue;
                    }
                    final int space = editableSlot.maxAmount(itemToMove) - existingItem.getAmount();

                    if (space <= 0) {
                        continue;
                    }
                    final int amountToTransfer = Math.min(space, itemToMove.getAmount());
                    final ItemStack oldItemState = existingItem.clone();

                    existingItem.setAmount(existingItem.getAmount() + amountToTransfer);
                    itemToMove.setAmount(itemToMove.getAmount() - amountToTransfer);

                    // Track the change
                    oldItems.put(slotIndex, oldItemState);
                    newItems.put(slotIndex, existingItem.clone());
                    affectedSlots.put(slotIndex, editableSlot);

                    // Update the snapshot to reflect the new state
                    snapshot.setItemSilently(slotIndex, existingItem.clone());
                }
                // Fill empty editable slots next
                if (itemToMove.getAmount() > 0) {
                    for (int slotIndex = 0; slotIndex < topInventory.getSize(); slotIndex++) {
                        if (itemToMove.getAmount() <= 0) {
                            break;
                        }
                        final var possibleSlot = playerSession.session.renderer().renderables().get(slotIndex);

                        if (!(possibleSlot instanceof final EditableSlot editableSlot)) {
                            continue;
                        }
                        // Check this specific slot's filter
                        if (!editableSlot.filter().test(itemToMove)) {
                            continue;
                        }
                        final ItemStack currentTopItem = topInventory.getItem(slotIndex);

                        if (currentTopItem != null && !currentTopItem.isEmpty()) {
                            continue;
                        }
                        final int amountToTransfer = Math.min(editableSlot.maxAmount(itemToMove), itemToMove.getAmount());

                        if (amountToTransfer <= 0) {
                            continue;
                        }
                        final ItemStack newItem = itemToMove.clone();

                        newItem.setAmount(amountToTransfer);
                        topInventory.setItem(slotIndex, newItem);
                        itemToMove.setAmount(itemToMove.getAmount() - amountToTransfer);

                        // Track the change
                        oldItems.put(slotIndex, null);
                        newItems.put(slotIndex, newItem.clone());
                        affectedSlots.put(slotIndex, editableSlot);

                        // Update the snapshot to reflect the new state
                        snapshot.setItemSilently(slotIndex, newItem.clone());
                    }
                }

                // Update the source inventory with what is left (or empty if all moved)
                if (itemToMove.isEmpty()) {
                    clickedInventory.setItem(event.getSlot(), null);
                } else {
                    clickedInventory.setItem(event.getSlot(), itemToMove);
                }
                // No changes occurred
                if (newItems.isEmpty()) {
                    return;
                }
                // Store original inventory state for potential revert
                final Map<Integer, ItemStack> originalState = new HashMap<>();

                for (final int slotIndex : newItems.keySet()) {
                    originalState.put(slotIndex, oldItems.get(slotIndex));
                }
                // Collect change events for batch callback
                final List<ChangeEvent> changeEvents = new ArrayList<>();

                for (final int slotIndex : newItems.keySet()) {
                    final EditableSlot editableSlot = affectedSlots.get(slotIndex);

                    changeEvents.add(
                        new ChangeEvent(
                            player,
                            slotIndex,
                            oldItems.get(slotIndex),
                            newItems.get(slotIndex),
                            snapshot,
                            new VirtualContainerViewComponent.SnapshotHandleImpl(
                                editableSlot.handleRef().get(),
                                snapshot
                            )
                        )
                    );
                }
                // Get the first slot's onBatchChange callback (all slots in same container should share it)
                final EditableSlot firstSlot = affectedSlots.values().iterator().next();
                final Consumer<VirtualContainerViewComponent.BatchChangeEvent> onBatchChange = firstSlot.onBatchChange();
                final var batchEvent = new VirtualContainerViewComponent.BatchChangeEvent(
                    player,
                    changeEvents,
                    snapshot,
                    new VirtualContainerViewComponent.SnapshotHandleImpl(firstSlot.handleRef().get(), snapshot)
                );

                // Fire onChange for each slot, then fire onBatchChange
                // Wrap in batch to coalesce any state changes made during callbacks
                playerSession.reconciler.batch(() -> {
                    for (final ChangeEvent changeEvent : changeEvents) {
                        final EditableSlot editableSlot = affectedSlots.get(changeEvent.slot());
                        final var onChange = editableSlot.onChange();

                        if (onChange != null) {
                            onChange.accept(changeEvent);
                        }
                    }
                    // Fire batch change callback
                    if (onBatchChange != null) {
                        onBatchChange.accept(batchEvent);
                    }
                });

                // Check if cancelled and revert if needed
                if (batchEvent.isCancelled()) {
                    // Revert both inventories to their original state. The source slot must be
                    // restored too, otherwise the items pulled out of it are silently deleted.
                    for (final Map.Entry<Integer, ItemStack> entry : originalState.entrySet()) {
                        topInventory.setItem(entry.getKey(), entry.getValue());
                    }
                    clickedInventory.setItem(sourceSlot, sourceBefore);

                    return;
                }
                snapshot.reconcile();

                return;
            }
            if (clickedInventory != topInventory) {
                final Map<Integer, ItemStack> beforeState = new HashMap<>();

                for (int i = 0; i < topInventory.getSize(); i++) {
                    beforeState.put(i, InventoryUtils.cloneOrNull(topInventory.getItem(i)));
                }
                final Map<Integer, ItemStack> afterState = InventoryUtils.predictTopInventoryChanges(event);

                for (final Map.Entry<Integer, ItemStack> entry : afterState.entrySet()) {
                    final int slotIndex = entry.getKey();
                    final ItemStack newStack = entry.getValue();

                    if (Objects.equals(beforeState.get(slotIndex), newStack)) {
                        continue;
                    }
                    final ViewRenderable renderable = playerSession.session.renderer().renderables().get(slotIndex);

                    if (!(renderable instanceof final EditableSlot editableSlot)) {
                        event.setCancelled(true);

                        return;
                    }
                    if (newStack != null && !newStack.isEmpty() && !editableSlot.filter().test(newStack)) {
                        event.setCancelled(true);

                        return;
                    }
                    if (newStack != null && !newStack.isEmpty() && newStack.getAmount() > editableSlot.maxAmount(newStack)) {
                        event.setCancelled(true);

                        return;
                    }
                }
                final InventorySnapshot snapshot = new InventorySnapshot(topInventory);
                final AtomicBoolean cancelled = new AtomicBoolean(false);
                final Map<EditableSlot, List<ChangeEvent>> changesBySlot = new HashMap<>();

                // Wrap onChange callbacks in batch to coalesce state changes
                playerSession.reconciler.batch(() -> {
                    for (final Map.Entry<Integer, ItemStack> entry : afterState.entrySet()) {
                        final int slotIndex = entry.getKey();

                        if (Objects.equals(beforeState.get(slotIndex), entry.getValue())) {
                            continue;
                        }
                        final ViewRenderable renderable = playerSession.session.renderer().renderables().get(slotIndex);

                        if (!(renderable instanceof final EditableSlot editableSlot)) {
                            continue;
                        }
                        final var changeEvent = new ChangeEvent(
                            player,
                            slotIndex,
                            beforeState.get(slotIndex),
                            entry.getValue(),
                            snapshot,
                            new VirtualContainerViewComponent.SnapshotHandleImpl(
                                editableSlot.handleRef().get(),
                                snapshot
                            )
                        );

                        changesBySlot.computeIfAbsent(editableSlot, (key) -> new ArrayList<>()).add(changeEvent);

                        if (editableSlot.onChange() != null) {
                            editableSlot.onChange().accept(changeEvent);
                        }
                        if (changeEvent.isCancelled()) {
                            cancelled.set(true);
                        }
                    }
                    if (cancelled.get()) {
                        return;
                    }
                    // Fire Batch Change callbacks for each affected container/slot-group
                    for (final var batchEntry : changesBySlot.entrySet()) {
                        final var slotConfig = batchEntry.getKey();
                        final var events = batchEntry.getValue();
                        final var onBatchChange = slotConfig.onBatchChange();

                        if (onBatchChange == null) {
                            continue;
                        }
                        final var batchEvent = new VirtualContainerViewComponent.BatchChangeEvent(
                            player,
                            events,
                            snapshot,
                            new VirtualContainerViewComponent.SnapshotHandleImpl(slotConfig.handleRef().get(), snapshot)
                        );

                        onBatchChange.accept(batchEvent);

                        if (batchEvent.isCancelled()) {
                            cancelled.set(true);
                        }
                    }
                });

                if (cancelled.get()) {
                    event.setCancelled(true);

                    return;
                }
                snapshot.reconcile();

                return;
            }
            // Clicked in top inventory
            final ViewRenderable renderable = playerSession.session.renderer().renderables().get(event.getRawSlot());

            if (renderable instanceof final EditableSlot editableSlot) {
                final ItemStack incoming = this.incomingTopItem(event, player);

                if (incoming != null && !editableSlot.filter().test(incoming)) {
                    event.setCancelled(true);

                    return;
                }
                // When a per-slot cap would clip an additive placement, take over and insert only what
                // fits, returning the remainder to the cursor. Falls through to vanilla otherwise.
                if (this.tryCappedPlacement(event, playerSession, player, topInventory, editableSlot, incoming)) {
                    return;
                }
                // A swap or hotbar move replaces the whole slot and cannot be split, so reject it
                // outright when the incoming stack would exceed the cap.
                if (incoming != null
                    && isReplacementAction(event.getAction())
                    && incoming.getAmount() > editableSlot.maxAmount(incoming)) {
                    event.setCancelled(true);

                    return;
                }
                if (editableSlot.onChange() == null && editableSlot.onBatchChange() == null) {
                    return;
                }
                final Map<Integer, ItemStack> beforeState = new HashMap<>();

                for (int i = 0; i < topInventory.getSize(); i++) {
                    beforeState.put(i, InventoryUtils.cloneOrNull(topInventory.getItem(i)));
                }
                final Map<Integer, ItemStack> afterState = InventoryUtils.predictTopInventoryChanges(event);
                final InventorySnapshot snapshot = new InventorySnapshot(topInventory);

                for (final Map.Entry<Integer, ItemStack> entry : afterState.entrySet()) {
                    final int slotIndex = entry.getKey();
                    final ItemStack beforeStack = beforeState.get(slotIndex);
                    final ItemStack newStack = entry.getValue();

                    if (Objects.equals(beforeStack, newStack)) {
                        continue;
                    }
                    snapshot.setItemSilently(slotIndex, newStack);
                }
                // Track cancellation
                final AtomicBoolean cancelled = new AtomicBoolean(false);
                // Group changes by the EditableSlot definition (which maps to specific container configurations)
                final Map<EditableSlot, List<ChangeEvent>> changesBySlot = new HashMap<>();

                // Wrap onChange callbacks in batch to coalesce state changes
                playerSession.reconciler.batch(() -> {
                    for (final var entry : afterState.entrySet()) {
                        final int slotIndex = entry.getKey();
                        final ItemStack beforeStack = beforeState.get(slotIndex);
                        final ItemStack newStack = entry.getValue();

                        if (Objects.equals(beforeStack, newStack)) {
                            continue;
                        }
                        // Determine the specific renderable for the slot that is changing
                        final ViewRenderable slotRenderable = playerSession.session.renderer()
                            .renderables()
                            .get(slotIndex);

                        // If a change is predicted for a slot that isn't editable, we must cancel the entire interaction
                        if (!(slotRenderable instanceof final EditableSlot targetSlot)) {
                            cancelled.set(true);

                            return;
                        }
                        if (newStack != null && !newStack.isEmpty() && newStack.getAmount() > targetSlot.maxAmount(newStack)) {
                            cancelled.set(true);

                            return;
                        }
                        final var changeEvent = new ChangeEvent(
                            player,
                            slotIndex,
                            beforeStack,
                            newStack,
                            snapshot,
                            new VirtualContainerViewComponent.SnapshotHandleImpl(targetSlot.handleRef().get(), snapshot)
                        );

                        changesBySlot.computeIfAbsent(targetSlot, (key) -> new ArrayList<>()).add(changeEvent);

                        if (targetSlot.onChange() != null) {
                            targetSlot.onChange().accept(changeEvent);
                        }
                        if (changeEvent.isCancelled()) {
                            cancelled.set(true);
                        }
                    }
                    if (cancelled.get()) {
                        return;
                    }
                    // Fire Batch Change callbacks for each affected container/slot-group
                    for (final var batchEntry : changesBySlot.entrySet()) {
                        final var slotConfig = batchEntry.getKey();
                        final var events = batchEntry.getValue();
                        final var onBatchChange = slotConfig.onBatchChange();

                        if (onBatchChange == null) {
                            continue;
                        }
                        final var batchEvent = new VirtualContainerViewComponent.BatchChangeEvent(
                            player,
                            events,
                            snapshot,
                            new VirtualContainerViewComponent.SnapshotHandleImpl(slotConfig.handleRef().get(), snapshot)
                        );

                        onBatchChange.accept(batchEvent);

                        if (batchEvent.isCancelled()) {
                            cancelled.set(true);
                        }
                    }
                });

                if (cancelled.get()) {
                    event.setCancelled(true);

                    return;
                }
                snapshot.reconcile();

                return;
            }
            // Non-editable slot inside the view — block vanilla behavior and route to click handler if any
            final ClickHandler<Player, ClickContext> clickHandler = playerSession.session
                .renderer()
                .clicks()
                .get(event.getRawSlot());

            event.setCancelled(true);

            if (clickHandler == null) {
                return;
            }
            playerSession.reconciler.batch(() -> {
                clickHandler.accept(new ClickContext(player, event));
            });
        }

        /**
         * Handles item drags inside a managed view inventory.
         *
         * @param event The inventory drag event.
         */
        @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
        private void onDrag(@NotNull final InventoryDragEvent event) {
            if (!(event.getWhoClicked() instanceof final Player player)) {
                return;
            }
            final PlayerViewSession<?> session = ViewManager.this.sessions.get(player.getUniqueId());

            if (session == null) {
                return;
            }
            final Inventory topInventory = ViewManager.this.inventoryViewAdapter.getTopInventory(event);

            if (topInventory != session.session.inventory()) {
                return;
            }
            final long now = System.currentTimeMillis();
            final long lastClicked = session.lastInteracted.get();
            final long elapsed = now - lastClicked;

            if (elapsed < 50) {
                event.setCancelled(true);

                return;
            }
            final ItemStack draggedItem = event.getOldCursor();

            session.lastInteracted.set(now);

            if (draggedItem.isEmpty()) {
                return;
            }
            final Map<Integer, ItemStack> newItems = event.getNewItems();
            final Map<Integer, ItemStack> oldItems = new HashMap<>();
            final Map<Integer, EditableSlot> affectedSlots = new HashMap<>();
            // Per-slot result clamped to each slot's cap; used when we have to take over the drag.
            final Map<Integer, ItemStack> cappedItems = new HashMap<>();
            boolean overflow = false;
            boolean spansBottom = false;

            for (final int rawSlot : event.getRawSlots()) {
                if (rawSlot >= topInventory.getSize()) {
                    spansBottom = true;

                    continue;
                }
                final ViewRenderable renderable = session.session.renderer().renderables().get(rawSlot);

                // Every dragged-over top slot must be an editable slot that accepts the item.
                if (!(renderable instanceof final EditableSlot editableSlot)
                    || !editableSlot.filter().test(draggedItem)) {
                    event.setCancelled(true);

                    return;
                }
                final ItemStack proposed = newItems.get(rawSlot);

                // The drag passed over this slot but vanilla placed nothing in it.
                if (proposed == null) {
                    continue;
                }
                final ItemStack oldItem = InventoryUtils.cloneOrNull(topInventory.getItem(rawSlot));
                final int cap = editableSlot.maxAmount(draggedItem);
                final int proposedAmount = proposed.getAmount();
                final int cappedAmount = Math.min(proposedAmount, cap);

                oldItems.put(rawSlot, oldItem);
                affectedSlots.put(rawSlot, editableSlot);

                if (proposedAmount > cappedAmount) {
                    overflow = true;
                }
                if (cappedAmount > 0) {
                    final ItemStack capped = draggedItem.clone();

                    capped.setAmount(cappedAmount);
                    cappedItems.put(rawSlot, capped);
                } else {
                    cappedItems.put(rawSlot, oldItem);
                }
            }
            if (affectedSlots.isEmpty()) {
                return;
            }
            // A cap-clipping drag that also spans the player inventory is cancelled outright; faithfully
            // re-deriving vanilla's cross-inventory split here would be error prone.
            if (overflow && spansBottom) {
                event.setCancelled(true);

                return;
            }
            final boolean intervene = overflow;
            final InventorySnapshot snapshot = new InventorySnapshot(topInventory);
            final List<ChangeEvent> changeEvents = new ArrayList<>();

            for (final Map.Entry<Integer, EditableSlot> entry : affectedSlots.entrySet()) {
                final int rawSlot = entry.getKey();
                final EditableSlot editableSlot = entry.getValue();
                final ItemStack finalItem = intervene ? cappedItems.get(rawSlot) : newItems.get(rawSlot);

                snapshot.setItemSilently(rawSlot, finalItem);
                changeEvents.add(
                    new ChangeEvent(
                        player,
                        rawSlot,
                        oldItems.get(rawSlot),
                        finalItem,
                        snapshot,
                        new VirtualContainerViewComponent.SnapshotHandleImpl(editableSlot.handleRef().get(), snapshot)
                    )
                );
            }
            // Get the first slot's onBatchChange callback (all slots in same container should share it)
            final EditableSlot firstSlot = affectedSlots.values().iterator().next();
            final Consumer<VirtualContainerViewComponent.BatchChangeEvent> onBatchChange = firstSlot.onBatchChange();
            final VirtualContainerViewComponent.BatchChangeEvent batchEvent =
                new VirtualContainerViewComponent.BatchChangeEvent(
                    player,
                    changeEvents,
                    snapshot,
                    new VirtualContainerViewComponent.SnapshotHandleImpl(firstSlot.handleRef().get(), snapshot)
                );

            // Wrap onChange callbacks in batch to coalesce state changes
            session.reconciler.batch(() -> {
                for (final ChangeEvent changeEvent : changeEvents) {
                    final EditableSlot editableSlot = affectedSlots.get(changeEvent.slot());
                    final var onChange = editableSlot.onChange();

                    if (onChange != null) {
                        onChange.accept(changeEvent);
                    }
                }

                // Fire batch change callback
                if (onBatchChange != null) {
                    onBatchChange.accept(batchEvent);
                }
            });

            if (batchEvent.isCancelled()) {
                event.setCancelled(true);

                return;
            }
            if (!intervene) {
                snapshot.reconcile();

                return;
            }
            event.setCancelled(true);

            int placed = 0;

            for (final Map.Entry<Integer, ItemStack> entry : cappedItems.entrySet()) {
                final int rawSlot = entry.getKey();
                final ItemStack oldItem = oldItems.get(rawSlot);
                final ItemStack finalItem = entry.getValue();
                final int oldAmount = oldItem == null ? 0 : oldItem.getAmount();
                final int finalAmount = finalItem == null ? 0 : finalItem.getAmount();

                placed += Math.max(0, finalAmount - oldAmount);
                topInventory.setItem(rawSlot, finalItem);
            }
            this.setCursor(player, draggedItem, draggedItem.getAmount() - placed);
            snapshot.reconcile();
        }

        /**
         * Resolves the item an action would push into a top slot: the cursor for cursor-based
         * placements/swaps, the selected hotbar item for a hotbar swap, otherwise {@code null}.
         *
         * @param event  the click event
         * @param player the clicking player
         * @return a defensive clone of the incoming item, or {@code null} if the action delivers none
         */
        private @Nullable ItemStack incomingTopItem(
            @NotNull final InventoryClickEvent event,
            @NotNull final Player player
        ) {
            final ItemStack candidate = switch (event.getAction()) {
                case PLACE_ALL, PLACE_SOME, PLACE_ONE, SWAP_WITH_CURSOR -> event.getCursor();
                case HOTBAR_SWAP -> {
                    final int hotbarButton = event.getHotbarButton();

                    yield hotbarButton >= 0 ? player.getInventory().getItem(hotbarButton) : null;
                }
                default -> null;
            };

            return InventoryUtils.cloneOrNull(candidate);
        }

        /**
         * Returns whether an action replaces a slot's contents wholesale (a swap), which cannot be
         * partially applied under a per-slot cap and must instead be rejected when it would overflow.
         *
         * @param action the inventory action
         * @return {@code true} for swap-style actions
         */
        private static boolean isReplacementAction(@NotNull final InventoryAction action) {
            return action == InventoryAction.SWAP_WITH_CURSOR || action == InventoryAction.HOTBAR_SWAP;
        }

        /**
         * Inserts only as many items as a per-slot cap allows when vanilla would otherwise overfill.
         * <p>
         * Runs only for additive cursor placements ({@code PLACE_ALL}, {@code PLACE_SOME},
         * {@code PLACE_ONE}). The decision is made by comparing the slot's cap against what vanilla
         * would leave in the slot ({@link InventoryUtils#predict(InventoryClickEvent)}); when the cap
         * does not clip that result — which is always the case for default containers whose cap equals
         * the item's max stack size — the method returns {@code false} and the click is left for vanilla
         * to apply natively. When the cap would clip, the event is cancelled, the slot is filled up to
         * its cap, and the untouched remainder is returned to the cursor.
         * </p>
         *
         * @param event         the click event
         * @param playerSession the player's active view session
         * @param player        the clicking player
         * @param topInventory  the view's top inventory
         * @param editableSlot  the editable slot being clicked
         * @param incoming       the item this action would place, already filtered; may be {@code null}
         * @return {@code true} if this method fully handled the click; {@code false} to defer to vanilla
         */
        private boolean tryCappedPlacement(
            @NotNull final InventoryClickEvent event,
            @NotNull final PlayerViewSession<?> playerSession,
            @NotNull final Player player,
            @NotNull final Inventory topInventory,
            @NotNull final EditableSlot editableSlot,
            @Nullable final ItemStack incoming
        ) {
            final InventoryAction action = event.getAction();

            if (action != InventoryAction.PLACE_ALL
                && action != InventoryAction.PLACE_SOME
                && action != InventoryAction.PLACE_ONE) {
                return false;
            }
            if (incoming == null) {
                return false;
            }
            final ItemStack current = InventoryUtils.cloneOrNull(event.getCurrentItem());

            // PLACE_* only ever targets an empty or matching slot; bail otherwise (defensive).
            if (current != null && !current.isSimilar(incoming)) {
                return false;
            }
            final int cap = editableSlot.maxAmount(incoming);
            final ItemStack vanillaResult = InventoryUtils.predict(event);
            final int vanillaAmount = vanillaResult == null ? 0 : vanillaResult.getAmount();

            // Vanilla already stays within the cap (always true for default containers): let it apply.
            if (vanillaAmount <= cap) {
                return false;
            }
            event.setCancelled(true);

            final int currentAmount = current == null ? 0 : current.getAmount();
            final int placed = cap - currentAmount;

            // The slot is already at or above its cap; nothing more can be inserted.
            if (placed <= 0) {
                return true;
            }
            final int slot = event.getRawSlot();
            final ItemStack oldSlotItem = current == null ? null : current.clone();
            final ItemStack oldCursorItem = InventoryUtils.cloneOrNull(event.getCursor());
            final int cursorAmount = oldCursorItem == null ? 0 : oldCursorItem.getAmount();
            final ItemStack newSlotItem = incoming.clone();

            newSlotItem.setAmount(cap);
            topInventory.setItem(slot, newSlotItem);
            this.setCursor(player, incoming, cursorAmount - placed);

            final InventorySnapshot snapshot = new InventorySnapshot(topInventory);
            snapshot.setItemSilently(slot, newSlotItem.clone());

            final var changeEvent = new ChangeEvent(
                player,
                slot,
                oldSlotItem,
                newSlotItem.clone(),
                snapshot,
                new VirtualContainerViewComponent.SnapshotHandleImpl(editableSlot.handleRef().get(), snapshot)
            );
            final var batchEvent = new VirtualContainerViewComponent.BatchChangeEvent(
                player,
                List.of(changeEvent),
                snapshot,
                new VirtualContainerViewComponent.SnapshotHandleImpl(editableSlot.handleRef().get(), snapshot)
            );

            playerSession.reconciler.batch(() -> {
                if (editableSlot.onChange() != null) {
                    editableSlot.onChange().accept(changeEvent);
                }
                if (!changeEvent.isCancelled() && editableSlot.onBatchChange() != null) {
                    editableSlot.onBatchChange().accept(batchEvent);
                }
            });

            if (changeEvent.isCancelled() || batchEvent.isCancelled()) {
                topInventory.setItem(slot, oldSlotItem);
                player.setItemOnCursor(oldCursorItem);

                return true;
            }
            snapshot.reconcile();

            return true;
        }

        private void setCursor(
            @NotNull final Player player,
            @NotNull final ItemStack cursorItem,
            final int amount
        ) {
            if (amount <= 0) {
                player.setItemOnCursor(null);

                return;
            }
            final ItemStack updatedCursor = cursorItem.clone();

            updatedCursor.setAmount(amount);
            player.setItemOnCursor(updatedCursor);
        }

        /**
         * Handles the closing of a managed view inventory.
         *
         * @param event The inventory close event.
         */
        @EventHandler
        private void onClose(@NotNull final InventoryCloseEvent event) {
            if (!(event.getPlayer() instanceof final Player player)) {
                return;
            }
            final PlayerViewSession session = ViewManager.this.sessions.remove(player.getUniqueId());

            if (session == null) {
                return;
            }
            session.session.getRoot().close(new CloseContext<>(
                player,
                session.session.getProps(),
                session.session.inventory()
            ));
            session.session.renderer().unmount(session.session);
            session.reconciler.cleanup();
        }

        /**
         * Handles a player quitting, cleaning up their active view session.
         *
         * @param event The player quit event.
         */
        @EventHandler
        private void onPlayerQuit(@NotNull final PlayerQuitEvent event) {
            final Player player = event.getPlayer();
            final PlayerViewSession session = ViewManager.this.sessions.remove(player.getUniqueId());

            if (session == null) {
                return;
            }
            session.session.getRoot().close(new CloseContext<>(
                player,
                session.session.getProps(),
                session.session.inventory()
            ));
            session.session.renderer().unmount(session.session);
            session.reconciler.cleanup();
        }
    }

    private record PlayerViewSession<D>(
        @NotNull ViewSession<D> session,
        @NotNull ViewReconciler<Player> reconciler,
        @NotNull AtomicLong lastInteracted
    ) {

    }
}
