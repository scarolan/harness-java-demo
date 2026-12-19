package demo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DoomTest {
    @Test
    void usesLocalPortForwardDemoByDefault() {
        assertEquals("http://localhost:30666", Doom.DEFAULT_URL);
        assertEquals(Doom.DEFAULT_URL, Doom.url(null));
        assertEquals(Doom.DEFAULT_URL, Doom.url(""));
        assertEquals(Doom.DEFAULT_URL, Doom.url("  "));
    }

    @Test
    void honorsConfiguredDoomUrl() {
        assertEquals("https://doom.example.test", Doom.url("https://doom.example.test"));
    }
}
