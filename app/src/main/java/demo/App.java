package demo;

import io.javalin.Javalin;
import io.javalin.http.staticfiles.Location;

import java.util.Map;

public class App {
    public static Javalin createApp() {
        PrometheusMetrics metrics = new PrometheusMetrics();
        String startTimeAttribute = PrometheusMetrics.class.getName() + ".startTime";
        return Javalin.create(config -> {
            if (App.class.getResource("/static") != null) {
                config.staticFiles.add(staticFiles -> {
                    staticFiles.hostedPath = "/static";
                    staticFiles.directory = "/static";
                    staticFiles.location = Location.CLASSPATH;
                });
            }
            // Javalin 7 declares routes in the config, not on the Javalin instance
            config.routes
                .before(ctx -> ctx.attribute(startTimeAttribute, System.nanoTime()))
                .after(ctx -> {
                    long started = ctx.attribute(startTimeAttribute);
                    String path = ctx.statusCode() == 404 ? "unmatched" : ctx.path();
                    metrics.record(ctx.method().name(), path, ctx.statusCode(), System.nanoTime() - started);
                })
                .get("/metrics", ctx -> {
                    ctx.contentType(PrometheusMetrics.CONTENT_TYPE);
                    ctx.result(metrics.scrape());
                })
                .get("/", ctx -> ctx.redirect("/workbench"))
                .get("/about", ctx -> {
                    ctx.contentType("text/html");
                    ctx.result(IndexPage.render());
                })
                .get("/health", ctx -> ctx.json(Map.of(
                    "status", "healthy",
                    "uptime", Uptime.format()
                )))
                .get("/version", ctx -> ctx.json(Map.of(
                    "version", HostInfo.getVersion(),
                    "hostname", HostInfo.getHostname()
                )))
                .get("/runtime", ctx -> ctx.json(RuntimeInfo.snapshot()))
                .get("/workbench", ctx -> {
                    ctx.contentType("text/html");
                    ctx.result(WorkbenchPage.render());
                })
                .get("/api/verticals", ctx -> ctx.json(Verticals.all()))
                .get("/api/release-passport", ctx -> ctx.json(ReleasePassport.snapshot()))
                .get("/api/canary", ctx -> ctx.json(Canary.status()));
        });
    }

    public static void main(String[] args) {
        int port = getPort();
        createApp().start(port);
    }

    public static int getPort() {
        String portEnv = System.getenv("PORT");
        if (portEnv != null && !portEnv.isBlank()) {
            try {
                return Integer.parseInt(portEnv);
            } catch (NumberFormatException ignored) {
            }
        }
        return 8080;
    }
}
