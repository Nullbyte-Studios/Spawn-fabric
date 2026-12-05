package me.rockquiet.spawn.updater;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import me.rockquiet.spawn.SpawnMod;
import net.fabricmc.loader.api.FabricLoader;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * Checks Modrinth asynchronously at server startup and logs available updates to console.
 */
public final class UpdateChecker {

    private static final String PROJECT_SLUG = "spawn-fabric";
    private static final String VERSIONS_URL =
            "https://api.modrinth.com/v2/project/" + PROJECT_SLUG + "/version?loaders=%5B%22fabric%22%5D";
    private static final String DOWNLOAD_URL = "https://modrinth.com/mod/" + PROJECT_SLUG;
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private UpdateChecker() {
    }

    public static void checkAsync() {
        String currentVersion = FabricLoader.getInstance().getModContainer(SpawnMod.MOD_ID)
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("0.0.0");
        CompletableFuture.runAsync(() -> check(currentVersion));
    }

    private static void check(String currentVersion) {
        try (HttpClient client = HttpClient.newBuilder().connectTimeout(TIMEOUT).build()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(VERSIONS_URL))
                    .header("User-Agent", "spawn-fabric/" + currentVersion + " (Modrinth update check)")
                    .timeout(TIMEOUT)
                    .GET()
                    .build();

            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                SpawnMod.LOGGER.debug("Unable to check for updates: HTTP {}", response.statusCode());
                return;
            }

            JsonArray versions = JsonParser.parseString(response.body()).getAsJsonArray();
            if (versions.isEmpty()) {
                return;
            }
            JsonObject latest = versions.get(0).getAsJsonObject();
            String candidate = latest.get("version_number").getAsString();
            if (Versions.isNewer(candidate, currentVersion)) {
                SpawnMod.LOGGER.info("An update is available! Latest version: {}, you are using: {} ({})",
                        candidate, currentVersion, DOWNLOAD_URL);
            }
        } catch (Exception e) {
            SpawnMod.LOGGER.debug("Unable to check for updates: {}", e.getMessage());
        }
    }
}
