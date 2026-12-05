package me.rockquiet.spawn.commands;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.*;

class CooldownAndDelayTest {

    @Test
    void tracksAndExpiresCooldownDeterministically() {
        AtomicLong clock = new AtomicLong(1000L);
        CooldownTracker tracker = new CooldownTracker(clock::get);
        UUID player = UUID.randomUUID();

        assertTrue(tracker.isCooldownDone(player, 10));
        tracker.setCooldown(player);
        assertFalse(tracker.isCooldownDone(player, 10));
        assertEquals(10L, tracker.getRemainingCooldown(player, 10));

        clock.set(1007L);
        assertFalse(tracker.isCooldownDone(player, 10));
        assertEquals(3L, tracker.getRemainingCooldown(player, 10));

        clock.set(1010L);
        assertTrue(tracker.isCooldownDone(player, 10));

        tracker.setCooldown(player);
        tracker.clear(player);
        assertTrue(tracker.isCooldownDone(player, 10));
    }

    @Test
    void ticksPerPlayerCountdownAndTeleportsAtExactInterval() {
        DelayManager manager = new DelayManager();
        UUID player = UUID.randomUUID();
        List<String> events = new ArrayList<>();

        assertTrue(manager.start(player, 3, 0.0, 64.0, 0.0));
        assertFalse(manager.start(player, 3, 0.0, 64.0, 0.0), "duplicate start must be ignored");

        DelayManager.TickCallbacks callbacks = new DelayManager.TickCallbacks() {
            @Override
            public void onCountdown(UUID id, int secondsRemaining) {
                events.add("countdown:" + secondsRemaining);
            }

            @Override
            public void onComplete(UUID id) {
                events.add("complete");
            }
        };

        // Tick 0..59: 3 countdown messages at 0, 20, 40; not completed before tick 60
        for (int tick = 0; tick < 60; tick++) {
            manager.tick(callbacks);
            assertFalse(events.contains("complete"), "must not complete at tick " + tick);
        }
        // Tick 60 completes teleport
        manager.tick(callbacks);
        assertEquals(List.of("countdown:3", "countdown:2", "countdown:1", "complete"), events);
        assertFalse(manager.isPending(player));
    }

    @Test
    void cancelsDelayOnlyWhenMovedAtLeastPointOneBlock() {
        DelayManager manager = new DelayManager();
        UUID player = UUID.randomUUID();
        manager.start(player, 3, 10.0, 64.0, 10.0);

        // Micro movement (< 0.01 squared) does not cancel
        assertFalse(manager.handleMove(player, 10.05, 64.0, 10.05, true, false));
        assertTrue(manager.isPending(player));

        // Bypass ignores movement
        assertFalse(manager.handleMove(player, 12.0, 64.0, 10.0, true, true));
        assertTrue(manager.isPending(player));

        // Movement >= 0.01 squared cancels when cancelOnMove=true
        assertTrue(manager.handleMove(player, 12.2, 64.0, 10.0, true, false));
        assertFalse(manager.isPending(player));
    }
}
