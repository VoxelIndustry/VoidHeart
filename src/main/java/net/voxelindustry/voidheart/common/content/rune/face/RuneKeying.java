package net.voxelindustry.voidheart.common.content.rune.face;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.rune.GravenTabletItem;
import net.voxelindustry.voidheart.common.content.rune.RuneSlateItem;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Keying a laid rune: its owner sneaks and uses an item on one of its faces to key it to that item, or uses an empty hand to clear the key. A slate or a
 * tablet is left to grave as it does.
 */
public final class RuneKeying
{
    private RuneKeying()
    {
    }

    public static void register()
    {
        UseBlockCallback.EVENT.register(RuneKeying::use);
    }

    private static InteractionResult use(Player player, Level level, InteractionHand hand, BlockHitResult hit)
    {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !player.isSecondaryUseActive() || !(level instanceof ServerLevel server)
            || !(player instanceof ServerPlayer keyer))
            return InteractionResult.PASS;
        var held = keyer.getMainHandItem();
        if (held.getItem() instanceof RuneSlateItem || held.getItem() instanceof GravenTabletItem)
            return InteractionResult.PASS;
        var laid = LaidComplexes.get(server);
        var graved = laid.gravedOn(new RuneFace(hit.getBlockPos(), hit.getDirection()));
        if (graved == null)
            return InteractionResult.PASS;
        var power = laid.power(graved.complex().id());
        if (power == null || !power.owner().equals(keyer.getUUID()) && !keyer.isCreative())
        {
            keyer.sendOverlayMessage(Component.translatable(MODID + ".rune_key.foreign"));
            return InteractionResult.FAIL;
        }
        var key = held.isEmpty() ? null : RuneKeys.of(held.getItem());
        laid.rekey(server, graved.complex().id(), graved.node(), key);
        keyer.sendOverlayMessage(key == null ? Component.translatable(MODID + ".rune_key.cleared")
                                             : Component.translatable(MODID + ".rune_key.set", held.getHoverName()));
        var at = hit.getLocation();
        server.playSound(null, at.x, at.y, at.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.6F, key == null ? 0.8F : 1.4F);
        return InteractionResult.SUCCESS_SERVER;
    }
}
