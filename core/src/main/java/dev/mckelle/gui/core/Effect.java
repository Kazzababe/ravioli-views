package dev.mckelle.gui.core;

import dev.mckelle.gui.api.state.Ref;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * Internal state for one effect hook.
 */
record Effect(
    @NotNull Ref<Runnable> cleanup,
    @NotNull Ref<List<?>> lastDependencies
) {
}
