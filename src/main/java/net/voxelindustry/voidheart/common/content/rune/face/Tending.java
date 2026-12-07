package net.voxelindustry.voidheart.common.content.rune.face;

import net.fabricmc.fabric.api.transfer.v1.item.ItemVariant;
import net.fabricmc.fabric.api.transfer.v1.storage.Storage;
import net.fabricmc.fabric.api.transfer.v1.storage.StorageUtil;
import net.fabricmc.fabric.api.transfer.v1.transaction.Transaction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Predicate;

/**
 * Offering on blocks: a rune on a container plants what it holds on open ground the rune's form reaches, and grows the plants it reaches with the
 * container's bone meal, one per plant. It is paid in what it spends, never in charge.
 */
public final class Tending
{
    private Tending()
    {
    }

    public static boolean paidInItems(Rune rune)
    {
        return rune.single(GlyphRole.ELEMENT).orElse(null) == Glyph.OFFERING && rune.single(GlyphRole.TARGET).orElse(null) == Glyph.BLOCK;
    }

    /**
     * Plants and grows on the blocks the rune's form reaches from its fronts, or on those a rune upstream touched.
     *
     * @return the blocks it planted on or grew, empty when its container held nothing to spend
     */
    public static List<BlockPos> tend(ServerLevel level, RuneEffects.Cast cast, @Nullable List<BlockPos> aimed, List<BlockPos> fronts, Direction out,
                                      Set<BlockPos> own, Carrying.Place place)
    {
        var store = Carrying.storage(level, place);
        if (store == null)
            return List.of();
        boolean meal = holdsBoneMeal(store);
        Predicate<BlockPos> tends = pos -> level.isLoaded(pos) && (meal && grows(level, cast, place, pos) || seed(level, store, place, pos) != null);
        var reached = reached(level, cast, aimed, fronts, out, own, tends);
        var tended = new ArrayList<BlockPos>();
        for (var pos : reached)
        {
            if (meal && grows(level, cast, place, pos))
            {
                // Bone meal is spent whether or not the plant takes, as it is from a hand
                if (!spend(store, ItemVariant.of(Items.BONE_MEAL)))
                    continue;
                var state = level.getBlockState(pos);
                if (state.getBlock() instanceof BonemealableBlock grows && grows.isBonemealSuccess(level, level.getRandom(), pos, state, BonemealSource.INTERACTION))
                    grows.performBonemeal(level, level.getRandom(), pos, state, BonemealSource.INTERACTION);
                level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, pos, 15);
                tended.add(pos);
                continue;
            }
            var kind = seed(level, store, place, pos);
            if (kind == null || !spend(store, kind))
                continue;
            var state = planted(kind);
            level.setBlockAndUpdate(pos, state);
            level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(state));
            var sound = state.getSoundType();
            level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1) / 2, sound.getPitch() * 0.8F);
            tended.add(pos);
        }
        return tended;
    }

    /**
     * The blocks a tending rune would plant on or grow, without spending anything: what its container would let it plant, and the plants it reaches.
     */
    public static List<BlockPos> reached(ServerLevel level, RuneEffects.Cast cast, @Nullable List<BlockPos> aimed, List<BlockPos> fronts, Direction out,
                                         Set<BlockPos> own, Carrying.Place place)
    {
        var store = Carrying.storage(level, place);
        if (store == null)
            return List.of();
        boolean meal = holdsBoneMeal(store);
        return reached(level, cast, aimed, fronts, out, own, pos -> level.isLoaded(pos) && (meal && grows(level, cast, place, pos) || seed(level, store, place, pos) != null));
    }

    /**
     * Whether the container has bone meal to grow with. With none, the plants it would grow are passed over, so a line or a burst reaches on to open ground
     * to plant rather than stop on plants it can do nothing for.
     */
    private static boolean holdsBoneMeal(Storage<ItemVariant> store)
    {
        return StorageUtil.simulateExtract(store, ItemVariant.of(Items.BONE_MEAL), 1, null) == 1;
    }

    private static List<BlockPos> reached(ServerLevel level, RuneEffects.Cast cast, @Nullable List<BlockPos> aimed, List<BlockPos> fronts, Direction out,
                                          Set<BlockPos> own, Predicate<BlockPos> tends)
    {
        Predicate<BlockPos> walls = pos -> WorldVerbs.wall(level, pos);
        BiPredicate<BlockPos, BlockPos> alike = (from, to) -> level.getBlockState(from).getBlock() == level.getBlockState(to).getBlock();
        return aimed == null ? TargetReach.blocks(cast.form(), fronts, out, tends, walls, alike, own, WorldVerbs.reach(cast))
                             : TargetReach.from(cast.form(), aimed, out, tends, walls, alike, own, WorldVerbs.reach(cast));
    }

    private static boolean grows(ServerLevel level, RuneEffects.Cast cast, Carrying.Place place, BlockPos pos)
    {
        return WorldVerbs.keyed(level, place.key(), pos) && WorldVerbs.acts(level, cast, pos);
    }

    /** What the container holds, of the rune's key, that would stand on this block, or null when nothing would or the block isn't open. */
    private static @Nullable ItemVariant seed(ServerLevel level, Storage<ItemVariant> store, Carrying.Place place, BlockPos pos)
    {
        var there = level.getBlockState(pos);
        if (!there.canBeReplaced() || !there.getFluidState().isEmpty())
            return null;
        try (var transaction = Transaction.openOuter())
        {
            return StorageUtil.findExtractableResource(store, kind -> place.takes(kind) && stands(level, pos, kind), transaction);
        }
    }

    private static boolean stands(ServerLevel level, BlockPos pos, ItemVariant kind)
    {
        // Only a plain block item is laid by its block's default state: one that places a state of its own, as a coalesced essence fills its vessel, or a
        // stack carrying more, as a filled shulker box, would lose it
        if (kind.getItem().getClass() != BlockItem.class || kind.hasComponents())
            return false;
        var state = planted(kind);
        // A block of two halves or a bed would be laid as one
        return !state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF) && !state.hasProperty(BlockStateProperties.BED_PART) && state.canSurvive(level, pos)
               && level.isUnobstructed(state, pos, CollisionContext.empty());
    }

    private static BlockState planted(ItemVariant kind)
    {
        return ((BlockItem) kind.getItem()).getBlock().defaultBlockState();
    }

    private static boolean spend(Storage<ItemVariant> store, ItemVariant kind)
    {
        try (var transaction = Transaction.openOuter())
        {
            if (store.extract(kind, 1, transaction) != 1)
                return false;
            transaction.commit();
            return true;
        }
    }
}
