package dev.mckelle.gui.paper.component.container;

import com.google.common.base.Predicates;
import com.google.common.util.concurrent.Runnables;
import dev.mckelle.gui.api.component.ViewComponentBase;
import dev.mckelle.gui.api.context.IRenderContext;
import dev.mckelle.gui.api.render.ViewRenderable;
import dev.mckelle.gui.api.state.BooleanRef;
import dev.mckelle.gui.api.state.Ref;
import dev.mckelle.gui.paper.compat.InventoryViewAdapter;
import dev.mckelle.gui.paper.compat.InventoryViewAdapterFactory;
import dev.mckelle.gui.paper.component.ViewComponent;
import dev.mckelle.gui.paper.component.container.virtual.data.VirtualContainerDataBinding;
import dev.mckelle.gui.paper.context.RenderContext;
import dev.mckelle.gui.paper.util.InventorySnapshot;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;

/**
 * A Paper-specific "virtual chest" region where every slot is fully editable by the player.
 * <p>
 * Parents receive a {@link Handle} (via a {@link Ref}) to synchronously inspect or
 * replace the live {@link ItemStack}s in the container.
 * </p>
 * <p><b>Usage:</b></p>
 * <pre>{@code
 * final Ref<VirtualContainer.Handle> chest = context.useRef();
 *
 * context.set(0, 0, new PaperVirtualContainer(3, 1, chest));  // 3 editable slots
 *
 * ItemStack left = chest.get().get(0);
 * ItemStack middle = chest.get().get(1);
 * ItemStack right = chest.get().get(2);
 * }</pre>
 */
public final class VirtualContainerViewComponent extends ViewComponent<Void> {
    private static final InventoryViewAdapter ADAPTER = InventoryViewAdapterFactory.get();

    /**
     * An imperative handle for interacting with the contents of a {@link VirtualContainerViewComponent}
     * after it has been rendered.
     * <p>
     * This interface extends {@link ItemContainer} for read operations, allowing methods to accept
     * either a {@code Handle} or a {@code SnapshotHandle}.
     * </p>
     */
    public interface Handle extends ItemContainer {
        /**
         * Returns the live item in the specified container slot.
         *
         * @param slot The 0-based index of the slot.
         * @return The {@link ItemStack} in the slot, or {@code null} if the slot is empty or invalid.
         */
        @Override
        @Nullable ItemStack get(int slot);

        /**
         * Retrieves the item located at the specified slot within the given inventory snapshot.
         *
         * @param snapshot The inventory snapshot from which to retrieve the item. Must not be null.
         * @param slot     The 0-based index of the slot to retrieve the item from.
         * @return The {@link ItemStack} located at the specified slot, or {@code null} if the slot is empty
         * or invalid.
         */
        @Nullable ItemStack get(@NotNull final InventorySnapshot snapshot, int slot);

        /**
         * Returns the live item at the specified 2D coordinates within the container.
         *
         * @param x The x-coordinate (column).
         * @param y The y-coordinate (row).
         * @return The {@link ItemStack} at the given coordinates, or {@code null} if the coordinates are out of bounds.
         */
        @Override
        @Nullable ItemStack get(int x, int y);

        /**
         * Retrieves the item located at the specified 2D coordinates within the given inventory snapshot.
         *
         * @param snapshot The inventory snapshot from which to retrieve the item. Must not be null.
         * @param x        The x-coordinate (column) in the inventory.
         * @param y        The y-coordinate (row) in the inventory.
         * @return The {@link ItemStack} located at the specified coordinates, or {@code null} if the coordinates are out of
         * bounds or the slot is empty.
         */
        @Nullable ItemStack get(@NotNull final InventorySnapshot snapshot, int x, int y);

        /**
         * Overwrites a slot with an {@link ItemStack}. Supplying {@code null}
         * clears the slot and makes it editable by the player again.
         * <p>
         * This write is not subject to the slot's {@code maxAmount} cap, which governs player
         * interaction only; the supplied stack is placed as-is.
         * </p>
         *
         * @param slot The 0-based index of the slot.
         * @param item The {@link ItemStack} to place in the slot, or {@code null} to clear it.
         */
        void set(int slot, @Nullable ItemStack item);

        /**
         * Overwrites a slot at the specified 2D coordinates with an {@link ItemStack}.
         * Supplying {@code null} clears the slot and makes it editable by the player again.
         *
         * @param x    The x-coordinate (column).
         * @param y    The y-coordinate (row).
         * @param item The {@link ItemStack} to place, or {@code null} to clear it.
         */
        void set(int x, int y, @Nullable ItemStack item);

        /**
         * Sets the specified slot in the given inventory snapshot to the provided {@link ItemStack}.
         * Supplying {@code null} will clear the slot.
         *
         * @param snapshot The inventory snapshot in which the slot resides. Must not be null.
         * @param slot     The 0-based index of the slot to set.
         * @param item     The {@link ItemStack} to place in the slot, or {@code null} to clear it.
         */
        void set(@NotNull final InventorySnapshot snapshot, int slot, @Nullable ItemStack item);

        /**
         * Sets the item at the specified 2D coordinates within the given inventory snapshot.
         * Supplying {@code null} will clear the slot.
         *
         * @param snapshot The inventory snapshot in which the slot resides. Must not be null.
         * @param x        The x-coordinate (column) in the inventory.
         * @param y        The y-coordinate (row) in the inventory.
         * @param item     The {@link ItemStack} to place at the coordinates, or {@code null} to clear it.
         */
        void set(@NotNull final InventorySnapshot snapshot, int x, int y, @Nullable ItemStack item);

        /**
         * Returns the total number of editable slots in this container.
         *
         * @return The size of the container (width × height).
         */
        @Override
        int size();

        /**
         * Converts a root-inventory slot index to this container’s local slot index <b>(0 – size-1)</b>.
         * If the supplied slot does not belong to this container the method returns <code>-1</code>.
         *
         * @param rootSlot the absolute slot index in the top inventory.
         * @return local slot index, or <code>-1</code> when the slot is outside the container.
         */
        int toLocalSlot(int rootSlot);

        /**
         * Returns an unmodifiable list of all items in this container.
         * <p>
         * The list is indexed by local slot (0 to size-1). Empty slots contain {@code null}.
         * </p>
         *
         * @return An unmodifiable list of items.
         */
        @Override
        @NotNull List<@Nullable ItemStack> items();

        /**
         * Returns a stream over the items in this container.
         *
         * @return A stream of items (may contain nulls for empty slots).
         */
        @Override
        @NotNull Stream<@Nullable ItemStack> stream();

        /**
         * Returns the width (columns) of this container.
         *
         * @return The width.
         */
        int getWidth();

        /**
         * Returns the height (rows) of this container.
         *
         * @return The height.
         */
        int getHeight();
    }

    /**
     * A {@link ViewRenderable} that represents an empty, editable slot in a virtual container.
     *
     * @param handleRef     A reference to the container's {@link Handle}, used for creating {@link SnapshotHandle}s.
     * @param filter        A predicate that determines which {@link ItemStack}s are allowed to be placed in this slot.
     * @param maxAmount     A function that returns the maximum stack amount accepted by this slot for a given item.
     * @param onChange      A callback to be executed when the content of this slot changes.
     * @param onBatchChange A callback to be executed after all slot changes in a batch have been processed.
     */
    public record EditableSlot(
        @NotNull Ref<Handle> handleRef,
        @NotNull Predicate<@NotNull ItemStack> filter,
        @NotNull ToIntFunction<@NotNull ItemStack> maxAmount,
        @Nullable Consumer<ChangeEvent> onChange,
        @Nullable Consumer<BatchChangeEvent> onBatchChange
    ) implements ViewRenderable {
        /**
         * Resolves this slot's effective maximum amount for an item, clamped between 0 and the item's own max stack size.
         *
         * @param itemStack the item being moved into this slot
         * @return the maximum amount this slot can contain for that item
         */
        public int maxAmount(@NotNull final ItemStack itemStack) {
            return Math.max(0, Math.min(itemStack.getMaxStackSize(), this.maxAmount.applyAsInt(itemStack)));
        }
    }

    /**
     * Configures one editable slot inside a virtual container.
     */
    public interface SlotBuilder {
        /**
         * Adds a per-slot filter. It is composed with the container's global filter.
         *
         * @param filter predicate that accepts items for this slot
         * @return this builder
         */
        @NotNull SlotBuilder filter(@NotNull Predicate<ItemStack> filter);

        /**
         * Sets a fixed maximum stack amount for this slot.
         *
         * @param maxAmount maximum amount accepted by this slot
         * @return this builder
         */
        @NotNull SlotBuilder maxAmount(int maxAmount);

        /**
         * Sets an item-aware maximum stack amount for this slot.
         *
         * @param maxAmount function resolving the maximum amount for an item
         * @return this builder
         */
        @NotNull SlotBuilder maxAmount(@NotNull ToIntFunction<@NotNull ItemStack> maxAmount);

        /**
         * Adds a per-slot change handler. It runs after the container's global handler.
         *
         * @param onChange callback invoked when this slot changes
         * @return this builder
         */
        @NotNull SlotBuilder onChange(@Nullable Consumer<ChangeEvent> onChange);

        /**
         * Adds a per-slot batch change handler. It runs after the container's global batch handler.
         *
         * @param onBatchChange callback invoked after a batch touching this slot
         * @return this builder
         */
        @NotNull SlotBuilder onBatchChange(@Nullable Consumer<BatchChangeEvent> onBatchChange);
    }

    /**
     * Configures each slot in a virtual container.
     */
    @FunctionalInterface
    public interface SlotConfigurer {
        /**
         * Configures one local slot.
         *
         * @param index   zero-based local slot index
         * @param x       local x-coordinate
         * @param y       local y-coordinate
         * @param builder builder for the slot's rules
         */
        void configure(int index, int x, int y, @NotNull SlotBuilder builder);
    }

    private static final class SlotConfig {
        private Predicate<ItemStack> filter;
        private ToIntFunction<ItemStack> maxAmount;
        private Consumer<ChangeEvent> onChange;
        private Consumer<BatchChangeEvent> onBatchChange;
    }

    private final class SlotBuilderImpl implements SlotBuilder {
        private final SlotConfig config;

        private SlotBuilderImpl(@NotNull final SlotConfig config) {
            this.config = config;
        }

        @Override
        public @NotNull SlotBuilder filter(@NotNull final Predicate<ItemStack> filter) {
            this.config.filter = filter;

            return this;
        }

        @Override
        public @NotNull SlotBuilder maxAmount(final int maxAmount) {
            return this.maxAmount((itemStack) -> maxAmount);
        }

        @Override
        public @NotNull SlotBuilder maxAmount(@NotNull final ToIntFunction<@NotNull ItemStack> maxAmount) {
            this.config.maxAmount = maxAmount;

            return this;
        }

        @Override
        public @NotNull SlotBuilder onChange(@Nullable final Consumer<ChangeEvent> onChange) {
            this.config.onChange = onChange;

            return this;
        }

        @Override
        public @NotNull SlotBuilder onBatchChange(@Nullable final Consumer<BatchChangeEvent> onBatchChange) {
            this.config.onBatchChange = onBatchChange;

            return this;
        }
    }

    private final int width;
    private final int height;
    private final Ref<Handle> handleRef;
    private final ViewRenderable[] backing;
    private final SlotConfig[] slotConfigs;
    private final ItemStack[] initialItems;
    private VirtualContainerDataBinding<?> binding;
    private Predicate<ItemStack> filter = Predicates.alwaysTrue();
    private ToIntFunction<ItemStack> maxAmount = ItemStack::getMaxStackSize;
    private Consumer<ChangeEvent> onChange = null;
    private Consumer<BatchChangeEvent> onBatchChange = null;

    /**
     * Creates a new virtual container component.
     *
     * @param key       The key for the component.
     * @param width     The width of the container, in slots.
     * @param height    The height of the container, in slots.
     * @param handleRef A {@link Ref} that will be populated with the {@link Handle} for this container on first render.
     * @throws IllegalArgumentException if width or height are not greater than 0.
     */
    public VirtualContainerViewComponent(
        @Nullable final String key,
        final int width,
        final int height,
        @NotNull final Ref<Handle> handleRef
    ) {
        super(key);

        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("width/height must be > 0");
        }
        this.width = width;
        this.height = height;
        this.handleRef = handleRef;
        this.backing = new ViewRenderable[width * height];
        this.slotConfigs = new SlotConfig[width * height];
        this.initialItems = new ItemStack[width * height];

        for (int i = 0; i < this.backing.length; i++) {
            this.slotConfigs[i] = new SlotConfig();
            this.rebuildSlot(i);
        }
    }

    /**
     * Sets a callback to be executed whenever a player successfully modifies an item in any slot.
     *
     * @param onChange The callback to run, providing details about the change.
     * @return This component instance for method chaining.
     */
    public @NotNull VirtualContainerViewComponent onChange(@NotNull final Consumer<ChangeEvent> onChange) {
        this.onChange = onChange;

        this.rebuildSlots();

        return this;
    }

    /**
     * Sets a callback to be executed after all slot changes in a batch have been processed.
     * <p>
     * This is useful for operations like drag-and-drop that affect multiple slots at once,
     * allowing you to respond to the complete set of changes rather than each individual change.
     * </p>
     *
     * @param onBatchChange The callback to run, providing details about all changes in the batch.
     * @return This component instance for method chaining.
     */
    public @NotNull VirtualContainerViewComponent onBatchChange(@NotNull final Consumer<BatchChangeEvent> onBatchChange) {
        this.onBatchChange = onBatchChange;

        this.rebuildSlots();

        return this;
    }

    /**
     * Sets a filter to determine which items are allowed to be placed in the container's slots by a player.
     *
     * @param itemStackFilter A {@link Predicate} that returns {@code true} for allowed items.
     * @return This component instance for method chaining.
     */
    public @NotNull VirtualContainerViewComponent filter(@NotNull final Predicate<ItemStack> itemStackFilter) {
        this.filter = itemStackFilter;
        this.rebuildSlots();

        return this;
    }

    /**
     * Sets a default maximum stack amount for every editable slot.
     * <p>
     * The cap constrains <b>player interaction only</b> (clicks, shift-clicks, and drags). It is
     * intentionally not enforced on programmatic writes via {@link Handle#set} or {@link #initialItems},
     * so callers retain full control when populating slots directly.
     * </p>
     *
     * @param maxAmount maximum amount accepted by each slot
     * @return this component
     */
    public @NotNull VirtualContainerViewComponent maxAmount(final int maxAmount) {
        return this.maxAmount((itemStack) -> maxAmount);
    }

    /**
     * Sets an item-aware default maximum stack amount for every editable slot.
     *
     * @param maxAmount function resolving the maximum amount for an item
     * @return this component
     */
    public @NotNull VirtualContainerViewComponent maxAmount(
        @NotNull final ToIntFunction<@NotNull ItemStack> maxAmount
    ) {
        this.maxAmount = maxAmount;
        this.rebuildSlots();

        return this;
    }

    /**
     * Configures a single local slot. Slot settings override or compose with container defaults.
     *
     * @param slot       zero-based local slot index
     * @param configurer slot configurer
     * @return this component
     */
    public @NotNull VirtualContainerViewComponent configureSlot(
        final int slot,
        @NotNull final Consumer<SlotBuilder> configurer
    ) {
        if (slot < 0 || slot >= this.slotConfigs.length) {
            throw new IllegalArgumentException("slot must be between 0 and " + (this.slotConfigs.length - 1));
        }
        configurer.accept(new SlotBuilderImpl(this.slotConfigs[slot]));
        this.rebuildSlot(slot);

        return this;
    }

    /**
     * Configures every local slot in this virtual container.
     *
     * @param configurer slot configurer invoked once per local slot
     * @return this component
     */
    public @NotNull VirtualContainerViewComponent configureSlots(@NotNull final SlotConfigurer configurer) {
        for (int slot = 0; slot < this.slotConfigs.length; slot++) {
            configurer.configure(slot, slot % this.width, slot / this.width, new SlotBuilderImpl(this.slotConfigs[slot]));
            this.rebuildSlot(slot);
        }
        return this;
    }


    /**
     * Sets the initial items to be displayed in the container using a map of slot indices to items.
     * These items will be placed in the container on its first render.
     *
     * @param itemStacks A map where the key is the slot index and the value is the {@link ItemStack}.
     * @return This component instance for method chaining.
     */
    public @NotNull VirtualContainerViewComponent initialItems(@NotNull final Map<Integer, ItemStack> itemStacks) {
        for (int i = 0; i < this.initialItems.length; i++) {
            final ItemStack itemStack = itemStacks.get(i);

            if (itemStack == null || itemStack.isEmpty()) {
                continue;
            }
            this.initialItems[i] = itemStack;
        }
        return this;
    }

    private void rebuildSlots() {
        for (int i = 0; i < this.backing.length; i++) {
            this.rebuildSlot(i);
        }
    }

    private void rebuildSlot(final int slot) {
        final SlotConfig config = this.slotConfigs[slot];
        final Predicate<ItemStack> slotFilter = config.filter == null ?
            Predicates.alwaysTrue() :
            config.filter;
        final Consumer<ChangeEvent> slotOnChange = config.onChange;
        final Consumer<BatchChangeEvent> slotOnBatchChange = config.onBatchChange;

        this.backing[slot] = new EditableSlot(
            this.handleRef,
            this.filter.and(slotFilter),
            config.maxAmount == null ? this.maxAmount : config.maxAmount,
            slotOnChange == null ? this.onChange : compose(this.onChange, slotOnChange),
            slotOnBatchChange == null ?
                this.onBatchChange :
                compose(this.onBatchChange, slotOnBatchChange)
        );
    }

    private static <T> @Nullable Consumer<T> compose(
        @Nullable final Consumer<T> first,
        @Nullable final Consumer<T> second
    ) {
        if (first == null) {
            return second;
        }
        if (second == null) {
            return first;
        }
        return (value) -> {
            first.accept(value);
            second.accept(value);
        };
    }

    /**
     * Sets the initial items to be displayed in the container using a supplier function.
     * The function is called for each slot index to determine the initial item.
     *
     * @param itemStackSupplier A function that accepts a slot index and returns an {@link ItemStack}.
     * @return This component instance for method chaining.
     */
    public @NotNull VirtualContainerViewComponent initialItems(@NotNull final Function<Integer, ItemStack> itemStackSupplier) {
        for (int i = 0; i < this.initialItems.length; i++) {
            final ItemStack itemStack = itemStackSupplier.apply(i);

            if (itemStack == null || itemStack.isEmpty()) {
                continue;
            }
            this.initialItems[i] = itemStack;
        }
        return this;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getWidth() {
        return this.width;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public int getHeight() {
        return this.height;
    }

    /**
     * {@inheritDoc}
     * <p>
     * Renders the virtual container. On the first render, it populates the {@link Ref} with
     * the {@link Handle} and places any specified initial items. On all renders, it places
     * the current state of the backing item array into the render context.
     * </p>
     */
    @Override
    public void render(@NotNull final RenderContext<Void> context) {
        final BooleanRef hasRendered = context.useRef(false);

        this.handleRef.set(new ImperativeHandle(context));

        context.useEffect(
            () -> {
                final var binding = this.binding;

                if (binding == null) {
                    return Runnables.doNothing();
                }
                final var subscription = binding.subscribe(this.handleRef.get(), this.backing.length);

                return () -> binding.unsubscribe(subscription);
            }, List.of(
                this.backing.length,
                this.binding == null ? "null" : this.binding.getDataSource()
            )
        );

        if (!hasRendered.get()) {
            for (int i = 0; i < this.backing.length; i++) {
                final ItemStack initialItem = this.initialItems[i];

                if (initialItem == null) {
                    continue;
                }
                this.handleRef.get().set(i, initialItem);
            }
            hasRendered.set(true);
        }
        for (int i = 0; i < this.backing.length; i++) {
            final int x = i % this.width;
            final int y = i / this.width;

            context.set(x, y, this.backing[i]);
        }
    }

    /**
     * The private implementation of the {@link Handle} interface. It directly interacts
     * with the player's open inventory to get and set items.
     */
    private final class ImperativeHandle implements Handle {
        private final Inventory inventory;
        private final int originX;
        private final int originY;
        private final int viewWidth;

        /**
         * Creates a new handle, capturing the current inventory and render position.
         *
         * @param context The render context from which to derive the inventory and origin coordinates.
         */
        private ImperativeHandle(@NotNull final IRenderContext<Player, ?, ?> context) {
            this.inventory = ADAPTER.getOpenTopInventory(context.getViewer());
            this.originX = context.getOriginX();
            this.originY = context.getOriginY();
            this.viewWidth = context.getViewWidth();
        }

        /**
         * Converts a local slot index within this container to a global slot index in the root inventory.
         *
         * @param local The local 0-based slot index.
         * @return The corresponding global inventory slot index.
         */
        private int toRootSlot(final int local) {
            final int localX = local % VirtualContainerViewComponent.this.width;
            final int localY = local / VirtualContainerViewComponent.this.width;

            return (this.originY + localY) * this.viewWidth + (this.originX + localX);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public @Nullable ItemStack get(final int slot) {
            if (slot < 0 || slot >= VirtualContainerViewComponent.this.backing.length) {
                return null;
            }
            return this.inventory.getItem(this.toRootSlot(slot));
        }

        @Override
        public @Nullable ItemStack get(final @NotNull InventorySnapshot snapshot, final int slot) {
            if (slot < 0 || slot >= VirtualContainerViewComponent.this.backing.length) {
                return null;
            }
            return snapshot.getItem(this.toRootSlot(slot));
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public @Nullable ItemStack get(final int x, final int y) {
            return this.get(y * VirtualContainerViewComponent.this.width + x);
        }

        @Override
        public @Nullable ItemStack get(final @NotNull InventorySnapshot snapshot, final int x, final int y) {
            return this.get(snapshot, y * VirtualContainerViewComponent.this.width + x);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public void set(final int slot, @Nullable final ItemStack item) {
            if (slot < 0 || slot >= VirtualContainerViewComponent.this.backing.length) {
                return;
            }
            this.inventory.setItem(this.toRootSlot(slot), item);
        }

        @Override
        public void set(final int x, final int y, @Nullable final ItemStack item) {
            this.set(y * VirtualContainerViewComponent.this.width + x, item);
        }

        @Override
        public void set(final @NotNull InventorySnapshot snapshot, final int slot, @Nullable final ItemStack item) {
            if (slot < 0 || slot >= VirtualContainerViewComponent.this.backing.length) {
                return;
            }
            snapshot.setItem(this.toRootSlot(slot), item);
        }

        @Override
        public void set(
            final @NotNull InventorySnapshot snapshot,
            final int x,
            final int y,
            @Nullable final ItemStack item
        ) {
            this.set(snapshot, y * VirtualContainerViewComponent.this.width + x, item);
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public int size() {
            return VirtualContainerViewComponent.this.backing.length;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public int toLocalSlot(final int rootSlot) {
            final int row = rootSlot / this.viewWidth;
            final int column = rootSlot % this.viewWidth;

            if (row < this.originY || row >= this.originY + VirtualContainerViewComponent.this.height) {
                return -1;
            }
            if (column < this.originX || column >= this.originX + VirtualContainerViewComponent.this.width) {
                return -1;
            }
            return (row - this.originY) *
                VirtualContainerViewComponent.this.width +
                (column - this.originX);
        }

        @Override
        public @NotNull List<@Nullable ItemStack> items() {
            final List<ItemStack> result = new ArrayList<>(this.size());

            for (int i = 0; i < this.size(); i++) {
                result.add(this.get(i));
            }
            return Collections.unmodifiableList(result);
        }

        @Override
        public @NotNull Stream<@Nullable ItemStack> stream() {
            return this.items().stream();
        }

        @Override
        public int getWidth() {
            return VirtualContainerViewComponent.this.width;
        }

        @Override
        public int getHeight() {
            return VirtualContainerViewComponent.this.height;
        }
    }

    /**
     * Represents a change event within a VirtualContainer.
     */
    public static final class ChangeEvent {
        private final Player player;
        private final int slot;
        private final ItemStack oldItem;
        private final ItemStack newItem;
        private final InventorySnapshot snapshot;
        private final SnapshotHandle handle;
        private boolean cancelled = false;

        /**
         * Creates a new ChangeEvent.
         *
         * @param player   The player who initiated the change.
         * @param slot     The slot index within the container that was modified.
         * @param oldItem  The ItemStack that was in the slot before the change.
         * @param newItem  The ItemStack in the slot after the change.
         * @param snapshot The inventory snapshot reflecting the predicted state after the change.
         * @param handle   A {@link SnapshotHandle} for interacting with the snapshot using container-local coordinates.
         */
        public ChangeEvent(
            @NotNull final Player player,
            final int slot,
            @Nullable final ItemStack oldItem,
            @Nullable final ItemStack newItem,
            @NotNull final InventorySnapshot snapshot,
            @NotNull final SnapshotHandle handle
        ) {
            this.player = player;
            this.slot = slot;
            this.oldItem = oldItem;
            this.newItem = newItem;
            this.snapshot = snapshot;
            this.handle = handle;
        }

        /**
         * Returns the player who initiated the change.
         *
         * @return The player.
         */
        public @NotNull Player player() {
            return this.player;
        }

        /**
         * Returns the slot index within the container that was modified.
         *
         * @return The slot index.
         */
        public int slot() {
            return this.slot;
        }

        /**
         * Returns the ItemStack that was in the slot before the change.
         *
         * @return The old item, or {@code null} if the slot was empty.
         */
        public @Nullable ItemStack oldItem() {
            return this.oldItem;
        }

        /**
         * Returns the ItemStack in the slot after the change.
         *
         * @return The new item, or {@code null} if the slot is now empty.
         */
        public @Nullable ItemStack newItem() {
            return this.newItem;
        }

        /**
         * Returns the inventory snapshot reflecting the predicted state after the change.
         *
         * @return The inventory snapshot.
         */
        public @NotNull InventorySnapshot snapshot() {
            return this.snapshot;
        }

        /**
         * Returns the {@link SnapshotHandle} for interacting with the snapshot using container-local coordinates.
         *
         * @return The snapshot handle.
         */
        public @NotNull SnapshotHandle handle() {
            return this.handle;
        }

        /**
         * Cancels this change, reverting the slot to its previous state.
         * <p>
         * <b>Note:</b> When this event is part of a batch (e.g., during a drag operation or shift-click
         * that affects multiple slots), calling this method has no effect. Use {@link BatchChangeEvent#cancel()}
         * instead to cancel the entire batch of changes.
         * </p>
         */
        public void cancel() {
            this.cancelled = true;
        }

        /**
         * Returns whether this change has been cancelled.
         *
         * @return {@code true} if cancelled; {@code false} otherwise.
         */
        public boolean isCancelled() {
            return this.cancelled;
        }

        /**
         * Creates a {@link SnapshotHandle} for another container using this event's snapshot.
         * <p>
         * This allows you to read the predicted state of other containers during an onChange callback,
         * ensuring consistency across all containers in the view.
         * </p>
         * <p>
         * <b>Example:</b>
         * </p>
         * <pre>{@code
         * .onChange((event) -> {
         *     SnapshotHandle ingredients = event.handle();  // This container
         *     SnapshotHandle orb = event.createSnapshotHandle(arcaneOrbHandle);  // Other container
         *
         *     // Both use the same consistent snapshot
         *     int ingredientWorth = calculateWorth(ingredients);
         *     int orbAmount = getOrbAmount(orb);
         * })
         * }</pre>
         *
         * @param handleRef A reference to another container's {@link Handle}.
         * @return A {@link SnapshotHandle} for the specified container, or {@code null} if the handle ref is empty.
         */
        public @Nullable SnapshotHandle createSnapshotHandle(@NotNull final Ref<Handle> handleRef) {
            if (handleRef.isEmpty()) {
                return null;
            }
            return new SnapshotHandleImpl(handleRef.get(), this.snapshot);
        }

        /**
         * Creates a {@link SnapshotHandle} for another container using this event's snapshot.
         * <p>
         * This is a convenience overload that accepts a {@link Handle} directly instead of a {@link Ref}.
         * </p>
         *
         * @param handle Another container's {@link Handle}.
         * @return A {@link SnapshotHandle} for the specified container.
         */
        public @NotNull SnapshotHandle createSnapshotHandle(@NotNull final Handle handle) {
            return new SnapshotHandleImpl(handle, this.snapshot);
        }
    }

    /**
     * Represents a batch of change events within a VirtualContainer that occurred as part of a single action.
     * <p>
     * This event is fired after all individual {@link ChangeEvent}s have been processed, providing
     * a complete view of all changes that occurred (e.g., from a drag operation or shift-click).
     * </p>
     */
    public static final class BatchChangeEvent {
        private final Player player;
        private final List<ChangeEvent> changes;
        private final InventorySnapshot snapshot;
        private final SnapshotHandle handle;
        private boolean cancelled = false;

        /**
         * Creates a new BatchChangeEvent.
         *
         * @param player   The player who initiated the changes.
         * @param changes  The list of individual change events in this batch.
         * @param snapshot The inventory snapshot reflecting the predicted state after all changes.
         * @param handle   A {@link SnapshotHandle} for interacting with the snapshot using container-local coordinates.
         */
        public BatchChangeEvent(
            @NotNull final Player player,
            @NotNull final List<ChangeEvent> changes,
            @NotNull final InventorySnapshot snapshot,
            @NotNull final SnapshotHandle handle
        ) {
            this.player = player;
            this.changes = Collections.unmodifiableList(changes);
            this.snapshot = snapshot;
            this.handle = handle;
        }

        /**
         * Returns the player who initiated the changes.
         *
         * @return The player.
         */
        public @NotNull Player player() {
            return this.player;
        }

        /**
         * Returns an unmodifiable list of all individual change events in this batch.
         *
         * @return The list of change events.
         */
        public @NotNull List<ChangeEvent> changes() {
            return this.changes;
        }

        /**
         * Returns the inventory snapshot reflecting the predicted state after all changes.
         *
         * @return The inventory snapshot.
         */
        public @NotNull InventorySnapshot snapshot() {
            return this.snapshot;
        }

        /**
         * Returns the {@link SnapshotHandle} for interacting with the snapshot using container-local coordinates.
         *
         * @return The snapshot handle.
         */
        public @NotNull SnapshotHandle handle() {
            return this.handle;
        }

        /**
         * Creates a {@link SnapshotHandle} for another container using this event's snapshot.
         * <p>
         * This allows you to read the predicted state of other containers during a batch callback,
         * ensuring consistency across all containers in the view.
         * </p>
         *
         * @param handleRef A reference to another container's {@link Handle}.
         * @return A {@link SnapshotHandle} for the specified container, or {@code null} if the handle ref is empty.
         */
        public @Nullable SnapshotHandle createSnapshotHandle(@NotNull final Ref<Handle> handleRef) {
            if (handleRef.isEmpty()) {
                return null;
            }
            return new SnapshotHandleImpl(handleRef.get(), this.snapshot);
        }

        /**
         * Creates a {@link SnapshotHandle} for another container using this event's snapshot.
         * <p>
         * This is a convenience overload that accepts a {@link Handle} directly instead of a {@link Ref}.
         * </p>
         *
         * @param handle Another container's {@link Handle}.
         * @return A {@link SnapshotHandle} for the specified container.
         */
        public @NotNull SnapshotHandle createSnapshotHandle(@NotNull final Handle handle) {
            return new SnapshotHandleImpl(handle, this.snapshot);
        }

        /**
         * Cancels all changes in this batch, reverting the inventory to its previous state.
         */
        public void cancel() {
            this.cancelled = true;
        }

        /**
         * Returns whether this batch of changes has been cancelled.
         *
         * @return {@code true} if cancelled; {@code false} otherwise.
         */
        public boolean isCancelled() {
            return this.cancelled;
        }
    }


    /**
     * A handle for interacting with an {@link InventorySnapshot} using container-local coordinates.
     * <p>
     * This wrapper is provided in {@link ChangeEvent} to simplify snapshot access during onChange callbacks.
     * All slot indices and coordinates are relative to the container, not the root inventory.
     * </p>
     * <p>
     * This interface extends {@link ItemContainer} for read operations, allowing methods to accept
     * either a {@code Handle} or a {@code SnapshotHandle} without overloading.
     * </p>
     */
    public interface SnapshotHandle extends ItemContainer {
        /**
         * Returns the item at the specified container-local slot within the snapshot.
         *
         * @param slot The 0-based local slot index.
         * @return The {@link ItemStack} at the slot, or {@code null} if empty or invalid.
         */
        @Override
        @Nullable ItemStack get(int slot);

        /**
         * Returns the item at the specified 2D coordinates within the snapshot.
         *
         * @param x The x-coordinate (column).
         * @param y The y-coordinate (row).
         * @return The {@link ItemStack} at the coordinates, or {@code null} if out of bounds.
         */
        @Override
        @Nullable ItemStack get(int x, int y);

        /**
         * Sets the item at the specified container-local slot within the snapshot.
         *
         * @param slot The 0-based local slot index.
         * @param item The {@link ItemStack} to set, or {@code null} to clear.
         */
        void set(int slot, @Nullable ItemStack item);

        /**
         * Sets the item at the specified 2D coordinates within the snapshot.
         *
         * @param x    The x-coordinate (column).
         * @param y    The y-coordinate (row).
         * @param item The {@link ItemStack} to set, or {@code null} to clear.
         */
        void set(int x, int y, @Nullable ItemStack item);

        /**
         * Returns the number of slots in this container.
         *
         * @return The container size.
         */
        @Override
        int size();

        /**
         * Returns an unmodifiable list of all items in this snapshot's container view.
         *
         * @return An unmodifiable list of items.
         */
        @Override
        @NotNull List<@Nullable ItemStack> items();

        /**
         * Returns a stream over the items in this snapshot's container view.
         *
         * @return A stream of items (may contain nulls for empty slots).
         */
        @Override
        @NotNull Stream<@Nullable ItemStack> stream();

        /**
         * Converts a root-inventory slot index to this container’s local slot index <b>(0 – size-1)</b>.
         *
         * @param rootSlot the absolute slot index in the top inventory.
         * @return local slot index, or <code>-1</code> when the slot is outside the container.
         */
        int toLocalSlot(int rootSlot);
    }

    /**
     * Default implementation of {@link SnapshotHandle} that delegates to a {@link Handle}
     * with snapshot-aware methods.
     */
    public static final class SnapshotHandleImpl implements SnapshotHandle {
        private final Handle handle;
        private final InventorySnapshot snapshot;

        /**
         * Creates a new SnapshotHandle wrapping the given handle and snapshot.
         *
         * @param handle   The handle providing coordinate translation.
         * @param snapshot The snapshot to read from and write to.
         */
        public SnapshotHandleImpl(@NotNull final Handle handle, @NotNull final InventorySnapshot snapshot) {
            this.handle = handle;
            this.snapshot = snapshot;
        }

        @Override
        public @Nullable ItemStack get(final int slot) {
            return this.handle.get(this.snapshot, slot);
        }

        @Override
        public @Nullable ItemStack get(final int x, final int y) {
            return this.handle.get(this.snapshot, x, y);
        }

        @Override
        public void set(final int slot, @Nullable final ItemStack item) {
            this.handle.set(this.snapshot, slot, item);
        }

        @Override
        public void set(final int x, final int y, @Nullable final ItemStack item) {
            this.handle.set(this.snapshot, x, y, item);
        }

        @Override
        public int size() {
            return this.handle.size();
        }

        @Override
        public int toLocalSlot(final int rootSlot) {
            return this.handle.toLocalSlot(rootSlot);
        }

        @Override
        public @NotNull List<@Nullable ItemStack> items() {
            final List<ItemStack> result = new ArrayList<>(this.size());

            for (int i = 0; i < this.size(); i++) {
                result.add(this.get(i));
            }
            return Collections.unmodifiableList(result);
        }

        @Override
        public @NotNull Stream<@Nullable ItemStack> stream() {
            return this.items().stream();
        }
    }

    /**
     * Starts a fluent builder for {@link VirtualContainerViewComponent}.
     *
     * @return a new Builder instance
     */
    public static @NotNull Builder builder() {
        return new Builder();
    }

    /**
     * Builder for {@link VirtualContainerViewComponent} that configures size, handle, filters,
     * change callbacks and initial items.
     */
    public static final class Builder implements ViewComponentBase.Builder<Builder, VirtualContainerViewComponent> {
        private Integer width;
        private Integer height;
        private Ref<Handle> handleRef;
        private VirtualContainerDataBinding<?> binding;
        private Predicate<ItemStack> filter = Predicates.alwaysTrue();
        private ToIntFunction<ItemStack> maxAmount;
        private Consumer<ChangeEvent> onChange;
        private Consumer<BatchChangeEvent> onBatchChange;
        private Map<Integer, ItemStack> initialItemsBySlot;
        private Function<Integer, ItemStack> initialItemSupplier;
        private List<Consumer<VirtualContainerViewComponent>> configurers = new ArrayList<>();
        private String key;

        /**
         * Creates a new Builder for {@link VirtualContainerViewComponent}.
         */
        public Builder() {
        }

        /**
         * Sets the container size in slots.
         *
         * @param width  number of columns
         * @param height number of rows
         * @return this builder
         */
        public @NotNull Builder size(final int width, final int height) {
            this.width = width;
            this.height = height;

            return this;
        }

        /**
         * Sets the handle reference that will receive the imperative API.
         *
         * @param handleRef reference that will be populated with the container handle
         * @return this builder
         */
        public @NotNull Builder handle(@NotNull final Ref<Handle> handleRef) {
            this.handleRef = handleRef;

            return this;
        }

        /**
         * Sets the per-slot item filter.
         *
         * @param filter predicate that returns true for allowed ItemStacks
         * @return this builder
         */
        public @NotNull Builder filter(@NotNull final Predicate<ItemStack> filter) {
            this.filter = filter;

            return this;
        }

        /**
         * Sets a default maximum stack amount for every editable slot.
         *
         * @param maxAmount maximum amount accepted by each slot
         * @return this builder
         */
        public @NotNull Builder maxAmount(final int maxAmount) {
            return this.maxAmount((itemStack) -> maxAmount);
        }

        /**
         * Sets an item-aware default maximum stack amount for every editable slot.
         *
         * @param maxAmount function resolving the maximum amount for an item
         * @return this builder
         */
        public @NotNull Builder maxAmount(@NotNull final ToIntFunction<@NotNull ItemStack> maxAmount) {
            this.maxAmount = maxAmount;

            return this;
        }

        /**
         * Configures a single local slot after the virtual container is built.
         *
         * @param slot       zero-based local slot index
         * @param configurer slot configurer
         * @return this builder
         */
        public @NotNull Builder configureSlot(final int slot, @NotNull final Consumer<SlotBuilder> configurer) {
            this.configurers.add((component) -> component.configureSlot(slot, configurer));

            return this;
        }

        /**
         * Configures every local slot after the virtual container is built.
         *
         * @param configurer slot configurer invoked once per local slot
         * @return this builder
         */
        public @NotNull Builder configureSlots(@NotNull final SlotConfigurer configurer) {
            this.configurers.add((component) -> component.configureSlots(configurer));

            return this;
        }

        /**
         * Sets the change callback invoked when a slot contents change.
         *
         * @param onChange consumer invoked on each successful change
         * @return this builder
         */
        public @NotNull Builder onChange(@NotNull final Consumer<ChangeEvent> onChange) {
            this.onChange = onChange;

            return this;
        }

        /**
         * Sets the batch change callback invoked after all slot changes in a batch have been processed.
         *
         * @param onBatchChange consumer invoked with details of all changes in the batch
         * @return this builder
         */
        public @NotNull Builder onBatchChange(@NotNull final Consumer<BatchChangeEvent> onBatchChange) {
            this.onBatchChange = onBatchChange;

            return this;
        }

        /**
         * Binds this virtual container to a {@link VirtualContainerDataBinding}, enabling
         * automatic two-way synchronisation between the container and an external data source.
         * <p>
         * When a binding is set, the container will:
         * <ul>
         *   <li>Populate initial items from the data source on first render</li>
         *   <li>Subscribe to data source changes and sync them into the container</li>
         *   <li>Write player-made changes back to the data source</li>
         *   <li>Apply the binding's domain-level filter (if any) in addition to any
         *       explicit {@link #filter} set on this builder</li>
         * </ul>
         *
         * @param binding the data binding configuration
         * @return this builder
         */
        public @NotNull Builder bind(@NotNull final VirtualContainerDataBinding<?> binding) {
            this.binding = binding;

            return this;
        }

        /**
         * Sets initial items using a slot->item map.
         *
         * @param itemsBySlot map of local slot index to ItemStack
         * @return this builder
         */
        public @NotNull Builder initialItems(@NotNull final Map<Integer, ItemStack> itemsBySlot) {
            this.initialItemsBySlot = itemsBySlot;

            return this;
        }

        /**
         * Sets initial items using a slot-based supplier.
         *
         * @param itemSupplier function from local slot index to ItemStack
         * @return this builder
         */
        public @NotNull Builder initialItems(@NotNull final Function<Integer, ItemStack> itemSupplier) {
            this.initialItemSupplier = itemSupplier;

            return this;
        }

        /**
         * Builds the {@link VirtualContainerViewComponent}.
         *
         * @return a new VirtualContainerViewComponent instance
         * @throws IllegalStateException if required configuration is missing
         */
        @Override
        public @NotNull VirtualContainerViewComponent build() {
            if (this.width == null || this.height == null) {
                throw new IllegalStateException("size(width,height) is required");
            }
            final Ref<Handle> effectiveHandleRef = this.handleRef != null
                ? this.handleRef
                : new Ref<>(null);
            final VirtualContainerViewComponent component = new VirtualContainerViewComponent(
                this.key,
                this.width,
                this.height,
                effectiveHandleRef
            );

            if (this.binding != null) {
                component.binding = this.binding;
                component.initialItems(this.binding.createInitialItemSupplier());
                component.onBatchChange(this.binding.createBatchChangeHandler(this.onBatchChange));

                final Predicate<ItemStack> domainFilter = this.binding.createItemStackFilter();

                if (domainFilter != null) {
                    component.filter(this.filter.and(domainFilter));
                } else {
                    component.filter(this.filter);
                }
            } else {
                component.filter(this.filter);

                if (this.onBatchChange != null) {
                    component.onBatchChange(this.onBatchChange);
                }
                if (this.initialItemsBySlot != null) {
                    component.initialItems(this.initialItemsBySlot);
                }
                if (this.initialItemSupplier != null) {
                    component.initialItems(this.initialItemSupplier);
                }
            }
            if (this.onChange != null) {
                component.onChange(this.onChange);
            }
            if (this.maxAmount != null) {
                component.maxAmount(this.maxAmount);
            }
            this.configurers.forEach((configurer) -> configurer.accept(component));

            return component;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public @NotNull Builder key(@Nullable final String key) {
            this.key = key;

            return this;
        }
    }

}
