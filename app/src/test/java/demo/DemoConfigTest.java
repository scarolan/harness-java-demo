package demo;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DemoConfigTest {
    @Test
    void loadsHeroEmojiFromApplicationConfiguration() throws IOException {
        // demo.heroEmoji is the value the demo changes each time, so read it from the file
        // rather than pinning one emoji here.
        java.util.Properties properties = new java.util.Properties();
        try (InputStream in = DemoConfig.class.getResourceAsStream("/demo.properties")) {
            properties.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
        }
        String configured = properties.getProperty("demo.heroEmoji");
        org.junit.jupiter.api.Assertions.assertFalse(configured == null || configured.isBlank());
        assertEquals(configured, DemoConfig.heroEmoji());
    }

    @Test
    void readsConfiguredUtf8HeroEmoji() throws IOException {
        StringReader config = new StringReader("demo.heroEmoji=🛠️\n");

        assertEquals("🛠️", DemoConfig.heroEmoji(config));
    }

    @Test
    void fallsBackToRocketWhenPropertyIsMissing() throws IOException {
        assertEquals("🚀", DemoConfig.heroEmoji(new StringReader("")));
    }

    @Test
    void reportsMissingApplicationConfiguration() {
        IllegalStateException error = assertThrows(IllegalStateException.class,
            () -> DemoConfig.heroEmoji((InputStream) null));

        assertEquals("demo.properties not found", error.getMessage());
    }

    @Test
    void wrapsApplicationConfigurationReadErrors() {
        IOException failure = new IOException("read failed");
        InputStream config = new InputStream() {
            @Override
            public int read() throws IOException {
                throw failure;
            }
        };

        IllegalStateException error = assertThrows(IllegalStateException.class,
            () -> DemoConfig.heroEmoji(config));

        assertEquals("Could not read demo.properties", error.getMessage());
        assertSame(failure, error.getCause());
    }
}
