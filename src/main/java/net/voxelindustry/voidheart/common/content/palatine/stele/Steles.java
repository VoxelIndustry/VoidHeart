package net.voxelindustry.voidheart.common.content.palatine.stele;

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
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.content.atelier.AtelierPayloads;
import net.voxelindustry.voidheart.common.content.palatine.PalatineContent;
import net.voxelindustry.voidheart.common.world.palatine.HighStele;
import net.voxelindustry.voidheart.common.world.palatine.Palatine;
import net.voxelindustry.voidheart.common.world.palatine.PalatinePlans;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import org.jspecify.annotations.Nullable;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The high steles of the halls' stele fields, one to a field, its bands lit. Used, one is read, and the first time gives its reader a rubbing of what it holds
 * ({@link SteleLeaf}). The others only show a line to whoever looks at them, on that player's client alone.
 */
public final class Steles
{
    private Steles()
    {
    }

    public static void register()
    {
        UseBlockCallback.EVENT.register(Steles::use);
    }

    /** The high stele a block of the halls belongs to, or null. */
    public static @Nullable HighStele steleAt(ServerLevel halls, BlockPos pos)
    {
        return PalatinePlans.around(Palatine.key(halls.getSeed()), pos.getX(), pos.getZ(), HighStele.REACH).stream()
                .flatMap(plan -> plan.steles.stream()).filter(stele -> stele.holds(pos.getX(), pos.getY(), pos.getZ())).findFirst().orElse(null);
    }

    private static InteractionResult use(Player player, Level level, InteractionHand hand, BlockHitResult hit)
    {
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer reader) || player.isSpectator() || !(level instanceof ServerLevel halls)
                || halls.dimension() != VoidPalatine.WORLD_KEY || player.getMainHandItem().getItem() instanceof BlockItem)
            return InteractionResult.PASS;
        var state = level.getBlockState(hit.getBlockPos());
        if (!state.is(PalatineContent.GLYPH) && !state.is(PalatineContent.CARVED) && !state.is(PalatineContent.STONE))
            return InteractionResult.PASS;
        var stele = steleAt(halls, hit.getBlockPos());
        if (stele == null)
            return InteractionResult.PASS;
        read(reader, halls, stele);
        return InteractionResult.SUCCESS_SERVER;
    }

    private static void read(ServerPlayer reader, ServerLevel halls, HighStele stele)
    {
        var state = SteleState.get(halls);
        var foot = new BlockPos(stele.x0(), stele.y0(), stele.z0());
        var leaf = state.at(reader.getUUID(), foot);
        if (leaf == null)
        {
            var next = SteleLeaf.next(state.read(reader.getUUID()));
            leaf = next.orElseGet(() -> SteleLeaf.again(stele.x(), stele.z()));
            if (next.isPresent())
            {
                state.put(reader.getUUID(), foot, leaf);
                reader.getInventory().placeItemBackInInventory(SteleRubbingItem.of(leaf), Prediction.SERVER_ONLY);
                reader.sendOverlayMessage(Component.translatable(MODID + ".stele.taken"));
            }
        }
        ServerPlayNetworking.send(reader, new AtelierPayloads.Read(leaf.leaf()));
        halls.playSound(null, reader.blockPosition(), SoundEvents.BOOK_PAGE_TURN, SoundSource.BLOCKS, 1, 0.7F);
    }
}
