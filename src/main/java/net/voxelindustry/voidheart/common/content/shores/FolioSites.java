package net.voxelindustry.voidheart.common.content.shores;

import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.atelier.AtelierContent;
import net.voxelindustry.voidheart.common.content.atelier.AtelierPayloads;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.PilgrimState;
import net.voxelindustry.voidheart.common.world.atelier.AtelierProp;
import net.voxelindustry.voidheart.common.world.shores.ShoresCampBlocks;
import net.voxelindustry.voidheart.common.world.shores.ShoresFolio;
import net.voxelindustry.voidheart.common.world.shores.ShoresLanding;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Where the folios lie on the Shores: using a lectern or table holding one reads it and, the first time, gives its reader a copy to keep; opening a
 * wreck's chest holding one slips it into its opener's pack the first time, and the chest opens as ever. Holders are found by place in the plan, so
 * nobody but a creative player may break one, or the folio would be lost to everyone after.
 */
public final class FolioSites
{
    private FolioSites()
    {
    }

    public static void register()
    {
        UseBlockCallback.EVENT.register(FolioSites::use);
        PlayerBlockBreakEvents.BEFORE.register((level, player, pos, state, entity) -> player.isCreative() || folioAt(level, pos) == null);
    }

    private static InteractionResult use(Player player, Level level, InteractionHand hand, BlockHitResult hit)
    {
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !(player instanceof ServerPlayer reader))
            return InteractionResult.PASS;
        var pos = hit.getBlockPos();
        var folio = folioAt(level, pos);
        if (folio == null)
            return InteractionResult.PASS;
        boolean inChest = folio.pilgrim() != null;
        if (inChest && !opens(reader, level, pos))
            return InteractionResult.PASS;
        if (PilgrimState.get(reader.level().getServer()).take(reader.getUUID(), folio))
        {
            reader.getInventory().placeItemBackInInventory(FolioItem.of(folio), Prediction.SERVER_ONLY);
            reader.sendOverlayMessage(Component.translatable(MODID + ".shores.folio." + (inChest ? "found" : "taken")));
        }
        if (inChest)
            return InteractionResult.PASS;
        ServerPlayNetworking.send(reader, new AtelierPayloads.Read(folio.leaf()));
        level.playSound(null, pos, SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1, 0.8F);
        return InteractionResult.SUCCESS;
    }

    /** Whether the use about to run opens the chest, as vanilla does: not past a block or cat over it, nor by a sneaking player holding something. */
    private static boolean opens(ServerPlayer player, Level level, BlockPos pos)
    {
        boolean holding = !player.getMainHandItem().isEmpty() || !player.getOffhandItem().isEmpty();
        return !(player.isSecondaryUseActive() && holding) && level.getBlockState(pos).getMenuProvider(level, pos) != null;
    }

    private static @Nullable ShoresFolio folioAt(Level level, BlockPos pos)
    {
        if (!(level instanceof ServerLevel server) || server.dimension() != VoidShores.WORLD_KEY)
            return null;
        var plan = ShoresPlan.of(server.getSeed());
        var folio = ShoresFolio.at(plan, pos.getX(), pos.getY(), pos.getZ());
        return folio != null && level.getBlockState(pos).is(holder(plan, folio, pos)) ? folio : null;
    }

    /** The block the Shores were written with where a folio lies: a wreck's chest, a piece of a camp prop, or a dais lectern. */
    private static Block holder(ShoresPlan plan, ShoresFolio folio, BlockPos pos)
    {
        if (folio.pilgrim() != null)
            return Blocks.CHEST;
        int camp = plan.camp(ShoresLanding.SEALED).code(pos.getX(), pos.getY(), pos.getZ());
        return camp != 0 ? ShoresCampBlocks.state(camp).getBlock() : AtelierContent.prop(AtelierProp.CHAINED_LECTERN);
    }
}
