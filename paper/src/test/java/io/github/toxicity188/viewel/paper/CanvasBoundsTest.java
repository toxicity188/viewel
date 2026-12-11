package io.github.toxicity188.viewel.paper;

import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CanvasBoundsTest {
    @Test
    void rejectsUnsupportedSizesAndInvalidAdvancesAfterRetry() {
        var fixed = new PaperCanvas.Icon(Component.text("fixed"), 24, 12, 25);
        assertNull(PaperCanvas.fitIcon(h -> fixed, 16, 12, 0));
        assertNull(PaperCanvas.fitIcon(h -> fixed, 28, 8, 0));
        assertNull(PaperCanvas.fitIcon(h -> new PaperCanvas.Icon(Component.empty(), 4, 4, Integer.MAX_VALUE), 8, 8, 0));
        assertNull(PaperCanvas.fitIcon(h -> fixed, 24, 12, 4));
        assertSame(fixed, PaperCanvas.fitIcon(h -> fixed, 24, 12, 0));
        var fitted = PaperCanvas.fitIcon(h -> h == 12 ? fixed : new PaperCanvas.Icon(Component.empty(), 8, 4, 9), 16, 12, 4);
        assertNotNull(fitted);
        assertEquals(9, fitted.advance());
    }

    @Test
    void itemCountReservesSpaceAfterTheIconInk() {
        var shortAdvance = new PaperCanvas.Icon(Component.empty(), 12, 8, 8);
        assertNull(PaperCanvas.fitIcon(height -> shortAdvance, 15, 8, 4));
        assertSame(shortAdvance, PaperCanvas.fitIcon(height -> shortAdvance, 16, 8, 4));
    }
}
