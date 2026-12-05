package me.rockquiet.spawn.test;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Captures system messages, sound packets, and particle packets sent to players in GameTests.
 */
public final class TestCapture {

    public record CapturedMessage(UUID playerId, Component component, boolean overlay) {
        public String text() {
            return component.getString();
        }
    }

    public record CapturedSound(UUID playerId, String soundId) {
    }

    public record CapturedParticle(UUID playerId, String particleId, int count) {
    }

    private static final List<CapturedMessage> MESSAGES = new CopyOnWriteArrayList<>();
    private static final List<CapturedSound> SOUNDS = new CopyOnWriteArrayList<>();
    private static final List<CapturedParticle> PARTICLES = new CopyOnWriteArrayList<>();

    private TestCapture() {
    }

    public static void clear() {
        MESSAGES.clear();
        SOUNDS.clear();
        PARTICLES.clear();
    }

    public static void recordMessage(ServerPlayer player, Component component, boolean overlay) {
        MESSAGES.add(new CapturedMessage(player.getUUID(), component, overlay));
    }

    public static void recordSound(ServerPlayer player, String soundId) {
        SOUNDS.add(new CapturedSound(player.getUUID(), soundId));
    }

    public static void recordParticle(ServerPlayer player, String particleId, int count) {
        PARTICLES.add(new CapturedParticle(player.getUUID(), particleId, count));
    }

    public static List<String> textsFor(ServerPlayer player) {
        return MESSAGES.stream()
                .filter(m -> m.playerId().equals(player.getUUID()) && !m.overlay())
                .map(CapturedMessage::text)
                .toList();
    }

    public static List<String> soundsFor(ServerPlayer player) {
        return SOUNDS.stream()
                .filter(s -> s.playerId().equals(player.getUUID()))
                .map(CapturedSound::soundId)
                .toList();
    }

    public static List<CapturedParticle> particlesFor(ServerPlayer player) {
        return PARTICLES.stream()
                .filter(p -> p.playerId().equals(player.getUUID()))
                .toList();
    }
}
