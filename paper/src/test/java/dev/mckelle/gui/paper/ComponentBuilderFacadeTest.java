package dev.mckelle.gui.paper;

import dev.mckelle.gui.api.render.ViewRenderable;
import dev.mckelle.gui.api.state.Ref;
import dev.mckelle.gui.paper.component.container.LayoutContainerViewComponent;
import dev.mckelle.gui.paper.component.container.PaginatedContainerViewComponent;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class ComponentBuilderFacadeTest {

    @Test
    void layoutFacadeRetainsPaperFluentType() {
        final LayoutContainerViewComponent.Builder builder = PaperComponents.layout();

        assertSame(builder, builder.key("layout"));
        assertSame(builder, builder.mask("AAA", "A A"));
        assertSame(builder, builder.map('A', new TestRenderable("border")));

        final LayoutContainerViewComponent component = builder.build();

        assertEquals(3, component.getWidth());
        assertEquals(2, component.getHeight());
    }

    @Test
    void paginationFacadeRetainsPaperFluentType() {
        final Ref<PaginatedContainerViewComponent.Handle> handle = new Ref<>(null);
        final PaginatedContainerViewComponent.Builder<String> builder = PaperComponents.paginated();

        assertSame(builder, builder.key("page"));
        assertSame(builder, builder.syncFromList(List.of("one", "two")));
        assertSame(builder, builder.renderer((value, index) -> new TestRenderable(value)));
        assertSame(builder, builder.handle(handle));
        assertSame(builder, builder.size(3, 2));

        final PaginatedContainerViewComponent<String> component = builder.build();

        assertEquals(3, component.getWidth());
        assertEquals(2, component.getHeight());
    }

    @Test
    void sharedValidationIsVisibleThroughPaperFacade() {
        assertThrows(IllegalStateException.class, () -> PaperComponents.paginated().build());
        assertThrows(IllegalStateException.class, () -> PaperComponents.layout().build());
    }

    private record TestRenderable(String value) implements ViewRenderable {
    }
}
