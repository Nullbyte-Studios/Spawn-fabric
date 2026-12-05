package me.rockquiet.spawn.commands;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;

/**
 * Tracks per-player command cooldown timestamps in epoch seconds.
 */
public final class CooldownTracker {

    private final Map<UUID, Long> cooldowns = new HashMap<>();
    private final LongSupplier clockSeconds;

    public CooldownTracker() {
        this(() -> Instant.now().getEpochSecond());
    }

    public CooldownTracker(LongSupplier clockSeconds) {
        this.clockSeconds = clockSeconds;
    }

    public void setCooldown(UUID playerId) {
        cooldowns.put(playerId, clockSeconds.getAsLong());
    }

    public long getElapsedSeconds(UUID playerId) {
        Long startedAt = cooldowns.get(playerId);
        if (startedAt == null) {
            return Long.MAX_VALUE;
        }
        return Math.max(0L, clockSeconds.getAsLong() - startedAt);
    }

    public long getRemainingCooldown(UUID playerId, int cooldownSeconds) {
        return Math.max(0L, cooldownSeconds - getElapsedSeconds(playerId));
    }

    public boolean isCooldownDone(UUID playerId, int cooldownSeconds) {
        if (!cooldowns.containsKey(playerId)) {
            return true;
        }
        return getElapsedSeconds(playerId) >= cooldownSeconds;
    }

    public void clear(UUID playerId) {
        cooldowns.remove(playerId);
    }

    public void clearAll() {
        cooldowns.clear();
    }
}
