package demo;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

final class DemoConfig {
    static final String DEFAULT_HERO_EMOJI = "🚀";

    private DemoConfig() {
    }

    static String heroEmoji() {
        return heroEmoji(DemoConfig.class.getResourceAsStream("/demo.properties"));
    }

    static String heroEmoji(InputStream input) {
        try (input) {
            if (input == null) {
                throw new IllegalStateException("demo.properties not found");
            }
            return heroEmoji(new InputStreamReader(input, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException("Could not read demo.properties", e);
        }
    }

    static String heroEmoji(Reader reader) throws IOException {
        Properties properties = new Properties();
        properties.load(reader);
        return properties.getProperty("demo.heroEmoji", DEFAULT_HERO_EMOJI);
    }
}
