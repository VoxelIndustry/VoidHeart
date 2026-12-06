package net.voxelindustry.voidheart.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.PlayerChunkSender;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.level.chunk.LevelChunk;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Sends a player the rune complexes homed in each chunk right after the chunk itself, so they only ever know of complexes in chunks they see.
 */
@Mixin(PlayerChunkSender.class)
public class MixinPlayerChunkSenderRunes
{
    @Inject(method = "sendChunk", at = @At("TAIL"))
    private static void voidheart$sendComplexes(ServerGamePacketListenerImpl connection, ServerLevel level, LevelChunk chunk, CallbackInfo callbackInfo)
    {
        LaidComplexes.chunkSent(connection.player, level, chunk);
    }
}
