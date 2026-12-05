package me.rockquiet.spawn;

import me.rockquiet.spawn.configuration.SpawnConfig;

import java.util.List;
import java.util.Locale;

/**
 * Pure policy decisions for world lists, gamemode restrictions, and automatic teleport triggers.
 */
public final class SpawnPolicy {

    private static final double VOID_MOVE_THRESHOLD_SQUARED = 0.01;

    private SpawnPolicy() {
    }

    public static boolean isWorldEnabled(SpawnConfig config, String dimensionId) {
        String listType = config.plugin().listType().toLowerCase(Locale.ROOT);
        List<String> worldList = config.plugin().worldList();
        return switch (listType) {
            case "whitelist" -> containsWorld(worldList, dimensionId);
            case "blacklist" -> !containsWorld(worldList, dimensionId);
            default -> true;
        };
    }

    public static boolean containsWorld(List<String> worldList, String dimensionId) {
        if (worldList == null || dimensionId == null) {
            return false;
        }
        String shortName = stripNamespace(dimensionId);
        for (String entry : worldList) {
            if (entry == null) {
                continue;
            }
            if (entry.equals(dimensionId) || (!entry.contains(":") && entry.equals(shortName))) {
                return true;
            }
        }
        return false;
    }

    public static boolean sameDimension(String first, String second) {
        if (first == null || second == null) {
            return false;
        }
        return normalizeDimension(first).equals(normalizeDimension(second));
    }

    public static String normalizeDimension(String raw) {
        return raw.contains(":") ? raw : "minecraft:" + raw;
    }

    private static String stripNamespace(String dimensionId) {
        int colon = dimensionId.indexOf(':');
        return colon >= 0 ? dimensionId.substring(colon + 1) : dimensionId;
    }

    public static boolean isAllowedGameMode(SpawnConfig config, String gameModeName, boolean bypass) {
        if (bypass || !config.plugin().gamemodeRestricted()) {
            return true;
        }
        return config.plugin().gamemodeList().stream()
                .anyMatch(entry -> entry != null && entry.equalsIgnoreCase(gameModeName));
    }

    public static boolean shouldTeleportOnJoin(
            boolean enabled,
            boolean onlyFirstJoin,
            boolean bypassJoin,
            boolean worldAllowed,
            boolean bypassWorldList,
            boolean hasPlayedBefore
    ) {
        if (bypassJoin || !enabled) {
            return false;
        }
        if (!bypassWorldList && !worldAllowed) {
            return false;
        }
        return !(hasPlayedBefore && onlyFirstJoin);
    }

    public static boolean shouldTeleportOnWorldChange(
            boolean enabled,
            boolean checkOnJoin,
            String playerDimension,
            String spawnDimension,
            boolean worldAllowed,
            boolean bypassWorldChange,
            boolean bypassWorldList,
            boolean isJoining
    ) {
        if (bypassWorldChange || !enabled) {
            return false;
        }
        if (!bypassWorldList && !worldAllowed) {
            return false;
        }
        if (sameDimension(playerDimension, spawnDimension)) {
            return false;
        }
        return !(isJoining && !checkOnJoin);
    }

    public static boolean shouldTeleportOutOfVoid(
            boolean enabled,
            int checkHeight,
            boolean worldAllowed,
            boolean bypassVoid,
            boolean bypassWorldList,
            double fromY,
            double toY,
            double distanceSquared,
            int blockY
    ) {
        if (bypassVoid || !enabled || fromY == toY || distanceSquared < VOID_MOVE_THRESHOLD_SQUARED) {
            return false;
        }
        if (!bypassWorldList && !worldAllowed) {
            return false;
        }
        return blockY <= checkHeight;
    }
}
