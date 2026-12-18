package demo;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.StringReader;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
}
