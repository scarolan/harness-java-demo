package demo;

public final class Doom {
    public static final String DEFAULT_URL = "http://localhost:30666";

    private Doom() {
    }

    public static String url() {
        return url(System.getenv("DOOM_URL"));
    }

    static String url(String configuredUrl) {
        return configuredUrl == null || configuredUrl.isBlank() ? DEFAULT_URL : configuredUrl;
    }
}
