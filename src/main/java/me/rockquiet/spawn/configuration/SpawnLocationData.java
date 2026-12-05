package me.rockquiet.spawn.configuration;

/**
 * Persisted spawn coordinates and dimension identifier.
 */
public record SpawnLocationData(
        String world,
        double x,
        double y,
        double z,
        float yaw,
        float pitch
) {
    public static final SpawnLocationData EMPTY = new SpawnLocationData(null, 0, 0, 0, 0, 0);

    public boolean isValid() {
        return world != null && !world.isBlank()
                && Double.isFinite(x) && Double.isFinite(y) && Double.isFinite(z)
                && Float.isFinite(yaw) && Float.isFinite(pitch);
    }
}
