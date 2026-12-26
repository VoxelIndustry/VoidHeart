package net.voxelindustry.voidheart.common.content.rune.face;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.RuneFace;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Graving black blood over a laid rune: a bottle used on one of its faces pours into its complex's ink, once its pourer has studied Blood Graving.
 */
public final class BloodInking
{
    public static final Identifier RESEARCH = Identifier.fromNamespaceAndPath(MODID, "blood_graving");

    private BloodInking()
    {
    }

    public static void register()
    {
        UseBlockCallback.EVENT.register(BloodInking::use);
    }

    private static InteractionResult use(Player player, Level level, InteractionHand hand, BlockHitResult hit)
    {
        var held = player.getItemInHand(hand);
        if (player.isSpectator() || player.isSecondaryUseActive() || !held.is(VoidHeartItems.BLACK_BLOOD))
            return InteractionResult.PASS;
        var face = new RuneFace(hit.getBlockPos(), hit.getDirection());
        if (level.isClientSide())
            return RuneKeying.gravedOnClient.test(face) ? InteractionResult.SUCCESS : InteractionResult.PASS;
        if (!(level instanceof ServerLevel server) || !(player instanceof ServerPlayer pourer))
            return InteractionResult.PASS;
        var laid = LaidComplexes.get(server);
        var graved = laid.gravedOn(face);
        if (graved == null)
            return InteractionResult.PASS;
        var power = laid.power(graved.complex().id());
        if (power == null)
            return InteractionResult.FAIL;
        if (!Knowledge.hasCompleted(server.getServer(), pourer.getUUID(), RESEARCH))
        {
            pourer.sendOverlayMessage(Component.translatable(MODID + ".blood_ink.unknown"));
            return InteractionResult.FAIL;
        }
        // A ruin pays for itself and drinks nothing
        if (power.ruined())
        {
            pourer.sendOverlayMessage(Component.translatable(MODID + ".blood_ink.ruined"));
            return InteractionResult.FAIL;
        }
        if (power.fillInk(RuneBalance.BLOOD_INK, FacePower.inkCapacity(graved.complex().nodes().size())) == 0)
        {
            pourer.sendOverlayMessage(Component.translatable(MODID + ".blood_ink.full"));
            return InteractionResult.FAIL;
        }
        pourer.setItemInHand(hand, ItemUtils.createFilledResult(held, pourer, new ItemStack(Items.GLASS_BOTTLE)));
        pourer.sendOverlayMessage(Component.translatable(MODID + ".blood_ink.inked"));
        var at = hit.getLocation();
        server.playSound(null, at.x, at.y, at.z, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.8F, 0.7F);
        server.playSound(null, at.x, at.y, at.z, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.BLOCKS, 0.6F, 0.6F);
        laid.powerChanged(server, graved.complex().id());
        return InteractionResult.SUCCESS_SERVER;
    }
}
