package me.rockquiet.spawn.commands;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Per-player teleport delay countdown and movement-cancellation tracker.
 */
public final class DelayManager {

    private static final double MOVE_THRESHOLD_SQUARED = 0.01;
    private static final int TICKS_PER_SECOND = 20;

    private final Map<UUID, PendingDelay> pending = new HashMap<>();

    public interface TickCallbacks {
        void onCountdown(UUID playerId, int secondsRemaining);

        void onComplete(UUID playerId);
    }

    private static final class PendingDelay {
        final double startX;
        final double startY;
        final double startZ;
        int secondsRemaining;
        int ticksUntilNextStep;

        PendingDelay(int secondsRemaining, double startX, double startY, double startZ) {
            this.secondsRemaining = secondsRemaining;
            this.startX = startX;
            this.startY = startY;
            this.startZ = startZ;
            this.ticksUntilNextStep = 0;
        }
    }

    public boolean start(UUID playerId, int delaySeconds, double x, double y, double z) {
        if (delaySeconds <= 0 || pending.containsKey(playerId)) {
            return false;
        }
        pending.put(playerId, new PendingDelay(delaySeconds, x, y, z));
        return true;
    }

    public boolean isPending(UUID playerId) {
        return pending.containsKey(playerId);
    }

    public boolean hasPending() {
        return !pending.isEmpty();
    }

    public List<UUID> pendingPlayerIds() {
        return new ArrayList<>(pending.keySet());
    }

    public void tick(TickCallbacks callbacks) {
        if (pending.isEmpty()) {
            return;
        }
        for (UUID playerId : pendingPlayerIds()) {
            PendingDelay entry = pending.get(playerId);
            if (entry == null) {
                continue;
            }
            if (entry.ticksUntilNextStep > 0) {
                entry.ticksUntilNextStep--;
                continue;
            }
            if (entry.secondsRemaining >= 1) {
                callbacks.onCountdown(playerId, entry.secondsRemaining);
                entry.secondsRemaining--;
                entry.ticksUntilNextStep = TICKS_PER_SECOND - 1;
            } else {
                pending.remove(playerId);
                callbacks.onComplete(playerId);
            }
        }
    }

    public boolean handleMove(UUID playerId, double x, double y, double z, boolean cancelOnMove, boolean bypassCancel) {
        if (!cancelOnMove || bypassCancel) {
            return false;
        }
        PendingDelay entry = pending.get(playerId);
        if (entry == null) {
            return false;
        }
        double dx = x - entry.startX;
        double dy = y - entry.startY;
        double dz = z - entry.startZ;
        if (dx * dx + dy * dy + dz * dz < MOVE_THRESHOLD_SQUARED) {
            return false;
        }
        pending.remove(playerId);
        return true;
    }

    public boolean clear(UUID playerId) {
        return pending.remove(playerId) != null;
    }

    public void clearAll() {
        pending.clear();
    }
}
