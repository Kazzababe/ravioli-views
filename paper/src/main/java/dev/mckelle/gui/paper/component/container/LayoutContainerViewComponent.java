package dev.mckelle.gui.paper.component.container;

import dev.mckelle.gui.paper.context.ClickContext;
import dev.mckelle.gui.paper.context.RenderContext;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Paper-specialized facade for the platform-neutral layout component.
 */
public final class LayoutContainerViewComponent extends dev.mckelle.gui.core.component.LayoutContainerViewComponent<
    Player,
    ClickContext,
    RenderContext<Void>,
    LayoutContainerViewComponent
    > {

    /**
     * Creates a Paper layout container from a character mask.
     *
     * @param key component key, if any
     * @param mask layout rows
     */
    public LayoutContainerViewComponent(@Nullable final String key, @NotNull final String... mask) {
        super(key, mask);
    }

    /**
     * Starts a Paper-specialized layout builder.
     *
     * @return new builder
     */
    public static @NotNull Builder builder() {
        return new Builder();
    }

    /**
     * Thin Paper type specialization; all builder behavior lives in core.
     */
    public static final class Builder extends dev.mckelle.gui.core.component.LayoutContainerViewComponent.Builder<
        Player,
        ClickContext,
        RenderContext<Void>,
        LayoutContainerViewComponent,
        Builder
        > {

        @Override
        protected @NotNull LayoutContainerViewComponent create(
            @Nullable final String key,
            @NotNull final String[] mask
        ) {
            return new LayoutContainerViewComponent(key, mask);
        }
    }
}
