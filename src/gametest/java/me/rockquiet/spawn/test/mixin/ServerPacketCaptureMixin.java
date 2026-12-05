package me.rockquiet.spawn.test.mixin;

import me.rockquiet.spawn.test.TestCapture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class ServerPacketCaptureMixin {

    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;)V", at = @At("HEAD"))
    private void spawnTest$capturePackets(Packet<?> packet, CallbackInfo ci) {
        if (!((Object) this instanceof ServerGamePacketListenerImpl game)) {
            return;
        }
        if (packet instanceof ClientboundSoundPacket sound) {
            TestCapture.recordSound(game.player, sound.getSound().getRegisteredName());
        } else if (packet instanceof ClientboundLevelParticlesPacket particles) {
            //? if >=26.1 {
            var particleType = particles.particle().getType();
            int count = particles.count();
            //?} else {
            /*var particleType = particles.getParticle().getType();
            int count = particles.getCount();
            *///?}
            var key = BuiltInRegistries.PARTICLE_TYPE.getKey(particleType);
            if (key != null) {
                TestCapture.recordParticle(game.player, key.toString(), count);
            }
        }
    }
}
