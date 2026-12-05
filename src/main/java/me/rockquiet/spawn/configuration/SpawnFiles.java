package me.rockquiet.spawn.configuration;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.StandardCopyOption;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Loads, merges defaults, reloads, and persists {@code config.json}, {@code messages.json},
 * and {@code location.json} inside the mod's config directory.
 */
public final class SpawnFiles {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Type STRING_MAP_TYPE = new TypeToken<Map<String, String>>() {
    }.getType();

    private final Path configDir;
    private volatile SpawnConfig config = SpawnConfig.defaults();
    private volatile SpawnMessages messages = SpawnMessages.defaults();
    private volatile SpawnLocationData location = SpawnLocationData.EMPTY;

    public SpawnFiles(Path configDir) {
        this.configDir = configDir;
    }

    public void loadAll() throws IOException {
        Files.createDirectories(configDir);
        SpawnConfig newConfig;
        SpawnMessages newMessages;
        SpawnLocationData newLocation;
        try {
            newConfig = loadConfig();
            newMessages = loadMessages();
            newLocation = loadLocation();
        } catch (RuntimeException e) { // Gson parse errors / wrong JSON shape
            throw new IOException("Invalid JSON in " + configDir + ": " + e.getMessage(), e);
        }
        // Swap only after every file parsed, so a broken file never leaves a half-reloaded state.
        this.config = newConfig;
        this.messages = newMessages;
        this.location = newLocation;
    }

    public void saveLocation(SpawnLocationData locationData) throws IOException {
        Files.createDirectories(configDir);
        JsonObject root = new JsonObject();
        boolean valid = locationData != null && locationData.isValid();
        if (valid) {
            root.add("spawn", GSON.toJsonTree(locationData));
        }
        write(configDir.resolve("location.json"), GSON.toJson(root));
        this.location = valid ? locationData : SpawnLocationData.EMPTY;
    }

    /** Write to a temp file and move it over the target, so a crash mid-write never truncates the file. */
    private static void write(Path path, String content) throws IOException {
        Path tmp = path.resolveSibling(path.getFileName() + ".tmp");
        Files.writeString(tmp, content);
        try {
            Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    public SpawnConfig getConfig() {
        return config;
    }

    public SpawnMessages getMessages() {
        return messages;
    }

    public SpawnLocationData getLocation() {
        return location;
    }

    /** Replaces the in-memory config (intended for tests). */
    public void setConfig(SpawnConfig config) {
        this.config = config;
    }

    /** Replaces the in-memory location (intended for tests). */
    public void setLocation(SpawnLocationData location) {
        this.location = location == null ? SpawnLocationData.EMPTY : location;
    }

    private SpawnConfig loadConfig() throws IOException {
        Path path = configDir.resolve("config.json");
        JsonObject defaultTree = GSON.toJsonTree(SpawnConfig.defaults()).getAsJsonObject();
        if (Files.notExists(path)) {
            write(path, GSON.toJson(defaultTree));
            return SpawnConfig.defaults();
        }
        JsonObject loaded = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
        boolean changed = mergeMissingDefaults(loaded, defaultTree);
        SpawnConfig parsed = GSON.fromJson(loaded, SpawnConfig.class).withDefaults();
        if (changed) {
            write(path, GSON.toJson(loaded));
        }
        return parsed;
    }

    private SpawnMessages loadMessages() throws IOException {
        Path path = configDir.resolve("messages.json");
        Map<String, String> defaults = SpawnMessages.defaultMap();
        if (Files.notExists(path)) {
            write(path, GSON.toJson(defaults));
            return new SpawnMessages(defaults);
        }
        Map<String, String> loaded = GSON.fromJson(Files.readString(path), STRING_MAP_TYPE);
        Map<String, String> merged = new LinkedHashMap<>();
        if (loaded != null) {
            merged.putAll(loaded);
        }
        boolean changed = false;
        for (Map.Entry<String, String> entry : defaults.entrySet()) {
            if (!merged.containsKey(entry.getKey()) || merged.get(entry.getKey()) == null) {
                merged.put(entry.getKey(), entry.getValue());
                changed = true;
            }
        }
        if (changed) {
            write(path, GSON.toJson(merged));
        }
        return new SpawnMessages(merged);
    }

    private SpawnLocationData loadLocation() throws IOException {
        Path path = configDir.resolve("location.json");
        if (Files.notExists(path)) {
            write(path, "{}");
            return SpawnLocationData.EMPTY;
        }
        JsonObject root = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
        if (!root.has("spawn") || !root.get("spawn").isJsonObject()) {
            return SpawnLocationData.EMPTY;
        }
        JsonObject spawnObj = root.getAsJsonObject("spawn");
        if (!spawnObj.has("world") || !spawnObj.has("x") || !spawnObj.has("y")
                || !spawnObj.has("z") || !spawnObj.has("yaw") || !spawnObj.has("pitch")) {
            return SpawnLocationData.EMPTY;
        }
        SpawnLocationData data = GSON.fromJson(spawnObj, SpawnLocationData.class);
        return data != null && data.isValid() ? data : SpawnLocationData.EMPTY;
    }

    private static boolean mergeMissingDefaults(JsonObject target, JsonObject defaults) {
        boolean changed = false;
        for (Map.Entry<String, JsonElement> entry : defaults.entrySet()) {
            String key = entry.getKey();
            JsonElement defVal = entry.getValue();
            if (!target.has(key) || target.get(key).isJsonNull()) {
                target.add(key, defVal.deepCopy());
                changed = true;
            } else if (defVal.isJsonObject() && target.get(key).isJsonObject()) {
                if (mergeMissingDefaults(target.getAsJsonObject(key), defVal.getAsJsonObject())) {
                    changed = true;
                }
            }
        }
        return changed;
    }
}
