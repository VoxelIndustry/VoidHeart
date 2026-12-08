package net.voxelindustry.voidheart.common.content.rune;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.voxelindustry.voidheart.common.block.StateProperties;
import net.voxelindustry.voidheart.common.content.mausoleum.Mausoleums;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.KnowledgePayloads;
import net.voxelindustry.voidheart.common.content.research.KnowledgeState;
import net.voxelindustry.voidheart.common.content.underway.UnderwayPropBlock;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.world.underway.UnderwayProp;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Reading the walls: using a carved surface in a ruin, without sneaking, teaches the glyphs it holds that the player does not know yet, once the ley script is
 * researched. The glyphs light on the face as they are learned. Only what the world built counts, so a broken monolith, which never drops itself, and glyph
 * walls inside a mausoleum, not the voidstone glyphs anyone can cut.
 */
public final class GlyphReading
{
    /** The research that teaches the first glyphs, and without which the carvings mean nothing. */
    public static final Identifier LEY_GLYPHS = Identifier.fromNamespaceAndPath(MODID, "ley_glyphs");

    private static final int   LEY_RGB  = 0x6FD6C4;
    private static final float SIZE     = 0.45F;
    private static final int   LIFETIME = 40;

    private GlyphReading()
    {
    }

    public static void register()
    {
        UseBlockCallback.EVENT.register(GlyphReading::use);
    }

    /**
     * The carving a block holds where it stands, or null.
     */
    public static @Nullable GlyphCarving carvingAt(ServerLevel level, BlockPos pos, BlockState state)
    {
        if (state.is(VoidHeartBlocks.VOID_MONOLITH) && state.getValue(StateProperties.BROKEN) || state.is(VoidHeartBlocks.OLD_ANCHOR))
            return GlyphCarving.MONOLITH;
        if (state.getBlock() instanceof UnderwayPropBlock prop && prop.prop() == UnderwayProp.WARD_STELE)
            return GlyphCarving.WARD_STELE;
        if (state.is(VoidHeartBlocks.VOIDSTONE_GLYPHS) && Mausoleums.inMausoleum(level, pos))
            return GlyphCarving.GLYPH_WALL;
        if (state.is(VoidHeartBlocks.UNDERWAY_MOSAIC))
            return GlyphCarving.MOSAIC;
        return null;
    }

    private static InteractionResult use(Player player, Level level, InteractionHand hand, BlockHitResult hit)
    {
        // Sneaking leaves the face to what is held, as a slate laid on it
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || player.isSecondaryUseActive() || !(level instanceof ServerLevel serverLevel)
            || !(player instanceof ServerPlayer reader))
            return InteractionResult.PASS;
        var pos = hit.getBlockPos();
        var carving = carvingAt(serverLevel, pos, level.getBlockState(pos));
        if (carving == null)
            return InteractionResult.PASS;
        // The glyphs are learned on the way; an anchor still answers as an anchor, and what is held is still used on the face
        boolean anchor = level.getBlockState(pos).is(VoidHeartBlocks.OLD_ANCHOR);
        boolean learned = !read(reader, carving, hit, !anchor).isEmpty();
        return learned && !anchor && reader.getMainHandItem().isEmpty() ? InteractionResult.SUCCESS_SERVER : InteractionResult.PASS;
    }

    /**
     * Teaches a player what a carving holds that they do not know yet, lighting each glyph on the face they read it from.
     *
     * @return the glyphs learned, none if they knew them all or cannot read the script yet
     */
    public static List<Glyph> read(ServerPlayer player, GlyphCarving carving, BlockHitResult hit)
    {
        return read(player, carving, hit, true);
    }

    /**
     * As {@link #read(ServerPlayer, GlyphCarving, BlockHitResult)}, telling an empty-handed player who cannot read the script yet only if {@code hint}.
     */
    static List<Glyph> read(ServerPlayer player, GlyphCarving carving, BlockHitResult hit, boolean hint)
    {
        var server = player.level().getServer();
        var data = Knowledge.of(server, player.getUUID());
        if (!data.getCompleted().contains(LEY_GLYPHS))
        {
            if (hint && player.getMainHandItem().isEmpty())
                player.sendOverlayMessage(Component.translatable(MODID + ".rune.carving.unread"));
            return List.of();
        }
        var tree = Knowledge.tree(server.registryAccess());
        var learned = carving.unknownTo(glyph -> data.knowsGlyph(glyph, tree));
        if (learned.isEmpty())
            return learned;

        learned.forEach(data::learnGlyph);
        KnowledgeState.get(server).setDirty();
        Knowledge.sendSnapshot(player);
        KnowledgePayloads.GlyphsGained.send(player, learned);
        glow(player.level(), learned, hit);
        player.level().playSound(null, hit.getBlockPos(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, 0.8F);
        var names = ComponentUtils.formatList(learned, glyph -> Component.translatable(MODID + ".glyph." + glyph.getSerializedName()));
        player.sendOverlayMessage(Component.translatable(MODID + ".rune.carving.learned", names));
        return learned;
    }

    /** Each glyph learned lights on the face, side by side, then burns out. */
    private static void glow(ServerLevel level, List<Glyph> glyphs, BlockHitResult hit)
    {
        var face = hit.getDirection();
        var across = face.getAxis().isVertical() ? Direction.EAST : face.getClockWise();
        var at = hit.getLocation().add(face.getStepX() * 0.02, face.getStepY() * 0.02, face.getStepZ() * 0.02);
        for (int i = 0; i < glyphs.size(); i++)
        {
            double shift = (i - (glyphs.size() - 1) / 2D) * SIZE * 1.2;
            var options = new RuneGlyphParticleOptions(RuneScript.characters(glyphs.get(i))[0], LEY_RGB, SIZE, LIFETIME, face.ordinal());
            level.sendParticles(options, at.x + across.getStepX() * shift, at.y, at.z + across.getStepZ() * shift, 1, 0, 0, 0, 0);
        }
    }
}
