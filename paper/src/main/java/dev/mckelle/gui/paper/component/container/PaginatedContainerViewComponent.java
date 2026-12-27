package dev.mckelle.gui.paper.component.container;

import dev.mckelle.gui.api.state.Ref;
import dev.mckelle.gui.paper.PaperComponents;
import dev.mckelle.gui.paper.context.ClickContext;
import dev.mckelle.gui.paper.context.RenderContext;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.concurrent.Executor;

/**
 * Paper-specialized facade for the platform-neutral pagination component.
 *
 * @param <T> item type
 */
public final class PaginatedContainerViewComponent<T> extends dev.mckelle.gui.core.component.PaginatedContainerViewComponent<
    Player,
    T,
    ClickContext,
    RenderContext<Void>
    > {

    /**
     * Creates a mask-based Paper pagination component with optional click mapping and executors.
     *
     * @param key component key, if any
     * @param loader page loader
     * @param renderer cell renderer
     * @param clickMapper per-item click mapper, if any
     * @param handleRef handle ref to populate
     * @param loaderExecutor loader executor, if any
     * @param renderExecutor render executor, if any
     * @param mask character-mask rows
     */
    public PaginatedContainerViewComponent(
        @Nullable final String key,
        @NotNull final DataLoader<T> loader,
        @NotNull final CellRenderer<Player, T> renderer,
        @Nullable final CellClick<Player, T, ClickContext> clickMapper,
        @NotNull final Ref<Handle> handleRef,
        @Nullable final Executor loaderExecutor,
        @Nullable final Executor renderExecutor,
        @NotNull final String... mask
    ) {
        super(key, loader, renderer, clickMapper, handleRef, loaderExecutor, renderExecutor, mask);
    }

    /**
     * Creates a mask-based Paper pagination component with explicit refresh behavior.
     *
     * @param key component key, if any
     * @param loader page loader
     * @param renderer cell renderer
     * @param clickMapper per-item click mapper, if any
     * @param handleRef handle ref to populate
     * @param loaderExecutor loader executor, if any
     * @param renderExecutor render executor, if any
     * @param refreshBehavior refresh behavior
     * @param mask character-mask rows
     */
    public PaginatedContainerViewComponent(
        @Nullable final String key,
        @NotNull final DataLoader<T> loader,
        @NotNull final CellRenderer<Player, T> renderer,
        @Nullable final CellClick<Player, T, ClickContext> clickMapper,
        @NotNull final Ref<Handle> handleRef,
        @Nullable final Executor loaderExecutor,
        @Nullable final Executor renderExecutor,
        @NotNull final RefreshBehavior refreshBehavior,
        @NotNull final String... mask
    ) {
        super(key, loader, renderer, clickMapper, handleRef, loaderExecutor, renderExecutor, refreshBehavior, mask);
    }

    /**
     * Creates a mask-based Paper pagination component using default execution behavior.
     *
     * @param key component key, if any
     * @param loader page loader
     * @param renderer cell renderer
     * @param handleRef handle ref to populate
     * @param mask character-mask rows
     */
    public PaginatedContainerViewComponent(
        @Nullable final String key,
        @NotNull final DataLoader<T> loader,
        @NotNull final CellRenderer<Player, T> renderer,
        @NotNull final Ref<Handle> handleRef,
        @NotNull final String... mask
    ) {
        super(key, loader, renderer, handleRef, mask);
    }

    PaginatedContainerViewComponent(
        @Nullable final String key,
        @NotNull final DataLoader<T> loader,
        @NotNull final CellRenderer<Player, T> renderer,
        @Nullable final CellClick<Player, T, ClickContext> clickMapper,
        @NotNull final Ref<Handle> handleRef,
        @Nullable final Executor loaderExecutor,
        @Nullable final Executor renderExecutor,
        @NotNull final RefreshBehavior refreshBehavior,
        final boolean useSuspendedRenderables,
        @Nullable final CellErrorRenderer<T> errorRenderer,
        @NotNull final String[] mask
    ) {
        super(
            key,
            loader,
            renderer,
            clickMapper,
            handleRef,
            loaderExecutor,
            renderExecutor,
            refreshBehavior,
            useSuspendedRenderables,
            errorRenderer,
            mask
        );
    }

    /**
     * Creates a rectangular Paper pagination component with optional click mapping and executors.
     *
     * @param key component key, if any
     * @param width number of columns
     * @param height number of rows
     * @param loader page loader
     * @param renderer cell renderer
     * @param clickMapper per-item click mapper, if any
     * @param handleRef handle ref to populate
     * @param loaderExecutor loader executor, if any
     * @param renderExecutor render executor, if any
     */
    public PaginatedContainerViewComponent(
        @Nullable final String key,
        final int width,
        final int height,
        @NotNull final DataLoader<T> loader,
        @NotNull final CellRenderer<Player, T> renderer,
        @Nullable final CellClick<Player, T, ClickContext> clickMapper,
        @NotNull final Ref<Handle> handleRef,
        @Nullable final Executor loaderExecutor,
        @Nullable final Executor renderExecutor
    ) {
        super(key, width, height, loader, renderer, clickMapper, handleRef, loaderExecutor, renderExecutor);
    }

    /**
     * Creates a rectangular Paper pagination component with explicit refresh behavior.
     *
     * @param key component key, if any
     * @param width number of columns
     * @param height number of rows
     * @param loader page loader
     * @param renderer cell renderer
     * @param clickMapper per-item click mapper, if any
     * @param handleRef handle ref to populate
     * @param loaderExecutor loader executor, if any
     * @param renderExecutor render executor, if any
     * @param refreshBehavior refresh behavior
     */
    public PaginatedContainerViewComponent(
        @Nullable final String key,
        final int width,
        final int height,
        @NotNull final DataLoader<T> loader,
        @NotNull final CellRenderer<Player, T> renderer,
        @Nullable final CellClick<Player, T, ClickContext> clickMapper,
        @NotNull final Ref<Handle> handleRef,
        @Nullable final Executor loaderExecutor,
        @Nullable final Executor renderExecutor,
        @NotNull final RefreshBehavior refreshBehavior
    ) {
        super(
            key,
            width,
            height,
            loader,
            renderer,
            clickMapper,
            handleRef,
            loaderExecutor,
            renderExecutor,
            refreshBehavior
        );
    }

    /**
     * Creates a rectangular Paper pagination component using default execution behavior.
     *
     * @param key component key, if any
     * @param width number of columns
     * @param height number of rows
     * @param loader page loader
     * @param renderer cell renderer
     * @param handleRef handle ref to populate
     */
    public PaginatedContainerViewComponent(
        @Nullable final String key,
        final int width,
        final int height,
        @NotNull final DataLoader<T> loader,
        @NotNull final CellRenderer<Player, T> renderer,
        @NotNull final Ref<Handle> handleRef
    ) {
        super(key, width, height, loader, renderer, handleRef);
    }

    /**
     * Starts a Paper-specialized pagination builder.
     *
     * @param <T> item type
     * @return new builder
     */
    public static <T> @NotNull Builder<T> builder() {
        return new Builder<>();
    }

    /**
     * Thin Paper type specialization; all builder behavior lives in core.
     */
    public static final class Builder<T> extends dev.mckelle.gui.core.component.PaginatedContainerViewComponent.Builder<
        Player,
        T,
        ClickContext,
        RenderContext<Void>,
        PaginatedContainerViewComponent<T>,
        Builder<T>
        > {

        @Override
        protected @NotNull PaginatedContainerViewComponent<T> create(
            @Nullable final String key,
            @NotNull final DataLoader<T> loader,
            @NotNull final CellRenderer<Player, T> renderer,
            @Nullable final CellClick<Player, T, ClickContext> clickMapper,
            @NotNull final Ref<Handle> handleRef,
            @Nullable final Executor loaderExecutor,
            @Nullable final Executor renderExecutor,
            @NotNull final RefreshBehavior refreshBehavior,
            final boolean useSuspendedRenderables,
            @Nullable final CellErrorRenderer<T> errorRenderer,
            @NotNull final String[] mask
        ) {
            return new PaginatedContainerViewComponent<>(
                key,
                loader,
                renderer,
                clickMapper,
                handleRef,
                loaderExecutor,
                renderExecutor,
                refreshBehavior,
                useSuspendedRenderables,
                errorRenderer,
                mask
            );
        }

        @Override
        protected @NotNull CellErrorRenderer<T> defaultErrorRenderer() {
            return (value, index, error) -> PaperComponents.item(new ItemStack(Material.AIR));
        }
    }
}
