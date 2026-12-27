package dev.mckelle.gui.core.component.virtual.data;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

final class VirtualContainerDataSourceTest {

    @Test
    void fixedSourceMutatesAndNotifiesSubscribers() {
        final FixedSizeDataSource<String> source = new FixedSizeDataSource<>(3);
        final AtomicInteger notifications = new AtomicInteger();
        final VirtualContainerDataSource.Subscription subscription = source.subscribe(notifications::incrementAndGet);

        source.setItem(1, "value");

        assertEquals("value", source.getItem(1));
        assertEquals(Arrays.asList(null, "value", null), source.getItems());
        assertEquals(1, notifications.get());

        source.unsubscribe(subscription);
        source.setItem(1, null);
        assertEquals(1, notifications.get());
        assertNull(source.getItem(1));
    }

    @Test
    void listAndMapSourcesPreserveTheirExpectedOrdering() {
        final ListDataSource<String> list = new ListDataSource<>(List.of("a", "b"));
        final MapDataSource<String, String> map = new MapDataSource<>((value) -> value);

        list.setItem(2, "c");
        map.put("first", "first");
        map.put("second", "second");

        assertEquals(List.of("a", "b", "c"), list.getItems());
        assertEquals(List.of("first", "second"), map.getItems());
    }
}
