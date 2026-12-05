package me.rockquiet.spawn;

import java.util.Locale;

/**
 * Matches Bukkit enum-style names (e.g. {@code PORTAL}, {@code ENTITY_ENDERMAN_TELEPORT})
 * as well as Minecraft resource locations against registry entries.
 */
public final class ResourceNames {

    private ResourceNames() {
    }

    public static boolean matches(String configured, String namespace, String path) {
        if (configured == null || configured.isBlank()) {
            return false;
        }
        String trimmed = configured.trim();
        if (trimmed.contains(":")) {
            return trimmed.equalsIgnoreCase(namespace + ":" + path);
        }
        if (trimmed.contains(".")) {
            return "minecraft".equals(namespace) && trimmed.equalsIgnoreCase(path);
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        return "minecraft".equals(namespace)
                && (path.equals(lower) || path.replace('.', '_').equals(lower));
    }
}
