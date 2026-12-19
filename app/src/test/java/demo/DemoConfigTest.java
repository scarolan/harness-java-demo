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
    void loadsDefaultHeroEmojiFromApplicationConfiguration() {
        assertEquals("🚀", DemoConfig.heroEmoji());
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
