package net.voxelindustry.voidheart.common.invasion.overgrowth;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.voxelindustry.voidheart.common.content.fight.TerrainFire;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.GlebeContent;
import net.voxelindustry.voidheart.common.content.glebe.GlebeState;
import net.voxelindustry.voidheart.common.content.glebe.GlebeTempers;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.TemperTouch;
import net.voxelindustry.voidheart.common.content.salt.SaltWard;
import net.voxelindustry.voidheart.common.invasion.BreachVeinBlock;
import net.voxelindustry.voidheart.common.invasion.FleshBlocks;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.invasion.overgrowth.VerdureBlock.Part;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.ToLongFunction;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * How the Verdure of an overgrowth creeps over the land, its patches doing so by themselves on random ticks as far as its {@code spread} has come, and what
 * it does to whoever stands in it. It takes no block with a body: air and plants alone, which are kept and left as they were once it goes, and what glebes
 * don't hold their ground against it. Salt and wards keep it off, and a patch cut stays bare a while.
 */
public final class Verdures
{
    /** How far the edge of it comes on in a tick: as far as a stage reaches past the one before in a quarter of an hour. */
    static final float         EDGE        = 24F / (15 * 60 * 20);
    /** How far a patch creeps at once, the odds that one does as it ticks, and for each place it could take that it does. */
    private static final int   CREEP       = 2;
    private static final float CREEPS      = 0.3F, TAKES = 0.5F;
    /** The odds that a patch has those round it ripen as it ticks, all at once so that their chunk is drawn anew but once, and each that it does. */
    private static final float RIPENS      = 0.09F, EACH_RIPENS = 0.5F;
    /** How long a patch cut stays bare, in ticks. */
    static final int           BARE        = 5 * 60 * 20;
    /** How often whoever stands in it mends, in ticks, and by how much. */
    static final int           MENDS_EVERY = 40;
    private static final float MENDS       = 1;
    /** How many cuts are kept before those long healed are let go. */
    private static final int   CUTS        = 512;

    public static Block VERDURE;

    /** How far under a place it is pressed down as well, in blocks. */
    private static final int PRESSED_UNDER = 2;
    /** When it next mends a creature, by game time. Never saved. */
    private static final AttachmentType<Long> MENDED = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "verdure_mended"));

    /** Until when each cut patch of a level stays bare. Never saved. */
    private static final Map<ServerLevel, Long2LongOpenHashMap> CUT = new WeakHashMap<>();

    private Verdures()
    {
    }

    public static void register()
    {
        VerdureSown.register();
        var id = Identifier.fromNamespaceAndPath(MODID, "verdure");
        VERDURE = net.minecraft.core.Registry.register(BuiltInRegistries.BLOCK, id, new VerdureBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.PLANT)
                .lightLevel(state -> state.getValue(VerdureBlock.LIT) ? VerdureBlock.LIGHT : 0)
                .noCollision()
                .noOcclusion()
                .instabreak()
                .replaceable()
                .noLootTable()
                .randomTicks()
                .dynamicShape()
                .pushReaction(PushReaction.POPPED)
                .sound(SoundType.AZALEA_LEAVES)
                .setId(ResourceKey.create(Registries.BLOCK, id))));
    }

    /** Whether it lies on the neighbour a side of its block. */
    public static boolean clings(BlockGetter level, BlockPos pos, Direction on)
    {
        var under = pos.relative(on);
        var state = level.getBlockState(under);
        return !state.isAir() && !state.is(VERDURE) && !InvasionContent.isWork(state) && (thin(state) || BreachVeinBlock.clingsTo(level, on, under, state));
    }

    /** Whether it is but a post, which it hangs on all the same. */
    private static boolean thin(BlockState state)
    {
        return state.is(BlockTags.FENCES) || state.is(BlockTags.WALLS);
    }

    /** How it lies on the neighbour a side of its block that it clings to. */
    public static VerdureGrowth.Lie lie(BlockGetter level, BlockPos pos, Direction on)
    {
        var under = pos.relative(on);
        var state = level.getBlockState(under);
        if (!thin(state))
            return VerdureGrowth.Lie.flat(on);
        var bounds = state.getShape(level, under).bounds();
        double gap = on.getAxisDirection() == Direction.AxisDirection.POSITIVE ? bounds.min(on.getAxis()) : 1 - bounds.max(on.getAxis());
        return new VerdureGrowth.Lie(on, (float) gap * 16, true);
    }

    static boolean clings(LevelReader level, BlockPos pos)
    {
        for (var on : Direction.values())
            if (clings(level, pos, on))
                return true;
        return false;
    }

    /** The ground of one overgrowth, as it creeps. */
    private record Land(ServerLevel level, OvergrowthState.Overgrowth overgrowth) implements VerdureCreep.Ground
    {
        @Override
        public boolean open(long at)
        {
            var pos = BlockPos.of(at);
            if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos))
                return false;
            var state = level.getBlockState(pos);
            if (!state.getFluidState().isEmpty())
                return false;
            return state.getCollisionShape(level, pos).isEmpty() || state.getBlock() instanceof DoorBlock && state.getValue(DoorBlock.OPEN)
                    || state.getBlock() instanceof TrapDoorBlock && state.getValue(TrapDoorBlock.OPEN)
                    || state.getBlock() instanceof FenceGateBlock && state.getValue(FenceGateBlock.OPEN);
        }

        @Override
        public boolean takes(long at)
        {
            var pos = BlockPos.of(at);
            var state = level.getBlockState(pos);
            return !state.is(VERDURE) && overgrowth.reaches(pos) && !others(level, pos, overgrowth) && yields(state) && lit(level, pos) && !bare(level, pos) && !barred(level, pos)
                    && (clings(level, pos) || GlebeContent.isCell(state));
        }

        /** Whether what stands there is nothing with a body, or a plant it is far enough along for. */
        private boolean yields(BlockState state)
        {
            if (state.isAir())
                return true;
            if (!state.getFluidState().isEmpty() || state.hasBlockEntity() || state.is(GlebeContent.GLEBE_ROOT) || InvasionContent.isWork(state))
                return false;
            if (GlebeContent.isCell(state))
                return true;
            boolean turns = overgrowth.tally.stage().ordinal() >= OvergrowthStage.ORCHARD.ordinal();
            if (crop(state) || GlebeContent.wildSource(state) != null || state.is(GlebeContent.HEDGE_CROSS))
                return turns;
            if (state.getBlock() instanceof DoublePlantBlock)
                return !state.is(BlockTags.CROPS) && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER;
            return state.getBlock() instanceof VegetationBlock || state.getBlock() instanceof VineBlock
                    || state.is(Blocks.SNOW) && state.getValue(SnowLayerBlock.LAYERS) == 1;
        }
    }

    private static boolean crop(BlockState state)
    {
        var block = state.getBlock();
        return !(block instanceof DoublePlantBlock) && (state.is(BlockTags.CROPS) || block instanceof CropBlock || block instanceof StemBlock || block instanceof AttachedStemBlock
                || block instanceof NetherWartBlock || block instanceof SweetBerryBushBlock);
    }

    /** It keeps out of caves, and comes indoors only as far as daylight does. */
    private static boolean lit(ServerLevel level, BlockPos pos)
    {
        return !level.dimensionType().hasSkyLight() || level.getBrightness(LightLayer.SKY, pos) > 0;
    }

    static boolean barred(ServerLevel level, BlockPos pos)
    {
        return SaltWard.isWarded(level, pos) || FleshBlocks.warded(level, pos.getX(), pos.getY(), pos.getZ());
    }

    private static boolean bare(ServerLevel level, BlockPos pos)
    {
        var cuts = CUT.get(level);
        return cuts != null && cuts.getOrDefault(pos.asLong(), Long.MIN_VALUE) > level.getGameTime();
    }

    /** An overgrowth's edge comes on while it is watched, and its first patches come up at its foot, or again if all were cut. */
    static void tick(ServerLevel level, OvergrowthState.Overgrowth overgrowth, boolean sprouts)
    {
        comesOn(overgrowth, 1);
        if (sprouts)
            creep(level, new Land(level, overgrowth), overgrowth.spot, level.getRandom());
    }

    static void comesOn(OvergrowthState.Overgrowth overgrowth, long ticks)
    {
        int reach = overgrowth.tally.stage().reach;
        if (overgrowth.spread < reach)
            overgrowth.spread = Math.min(reach, overgrowth.spread + EDGE * ticks);
    }

    /** What a patch does as it ticks: creeps on, ripens those round it, climbs, or withers with nothing left for it to be of. */
    static void creep(ServerLevel level, BlockPos pos, BlockState state, RandomSource random)
    {
        var overgrowth = of(level, pos);
        // What is left of one closed goes as its turn comes
        if (overgrowth == null && OvergrowthState.get(level).turning(pos, level.getGameTime()) != null)
            return;
        if (overgrowth == null || barred(level, pos))
        {
            lift(level, pos);
            return;
        }
        if (state.getValue(VerdureBlock.PART) != Part.PATCH)
        {
            climb(level, pos, overgrowth);
            return;
        }
        if (VerdureBlock.ripe(state) && climb(level, pos, overgrowth))
            return;
        if (random.nextFloat() < CREEPS)
            creep(level, new Land(level, overgrowth), pos, random);
        if (random.nextFloat() < RIPENS)
            for (var near : BlockPos.betweenClosed(pos.offset(-CREEP, -CREEP, -CREEP), pos.offset(CREEP, CREEP, CREEP)))
                if (level.isLoaded(near) && random.nextFloat() < EACH_RIPENS && !others(level, near, overgrowth))
                    ripen(level, near, overgrowth, level.getBlockState(near));
    }

    private static void creep(ServerLevel level, Land land, BlockPos from, RandomSource random)
    {
        for (long at : VerdureCreep.around(land, from.asLong(), CREEP))
            if (random.nextFloat() < TAKES)
                take(level, BlockPos.of(at), land.overgrowth);
    }

    /** Lies down in a place that gives way to it, minding the plant that stood there. */
    private static boolean take(ServerLevel level, BlockPos pos, OvergrowthState.Overgrowth overgrowth)
    {
        var there = level.getBlockState(pos);
        if (GlebeContent.isCell(there))
        {
            if (!GlebeState.get(level).yieldsTo(level, pos, overgrowth.devours, overgrowth.strains))
                return false;
        }
        else if (!there.isAir() && !there.is(GlebeContent.HEDGE_CROSS))
        {
            var chunk = level.getChunkAt(pos);
            chunk.getAttachedOrCreate(VerdureSown.BENEATH).put(pos.immutable(), there);
            chunk.markUnsaved();
            if (there.getBlock() instanceof DoublePlantBlock && level.getBlockState(pos.above()).is(there.getBlock()))
                level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        }
        var hung = there.is(Blocks.VINE) ? vinesUnder(level, pos) : Map.<BlockPos, BlockState>of();
        // Where only a taken glebe stood in the air, as a canopy does, there is nothing for it to lie on
        boolean lies = clings(level, pos), changed;
        if (lies)
        {
            sow(level, pos, overgrowth);
            changed = level.setBlock(pos, VERDURE.defaultBlockState(), there.isAir() ? Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE : Block.UPDATE_CLIENTS | Block.UPDATE_SUPPRESS_DROPS);
        }
        else
            changed = level.removeBlock(pos, false);
        // Those that hung from the vine alone went with it, and come back with it
        hung.forEach((at, vine) ->
        {
            if (level.isEmptyBlock(at))
                level.getChunkAt(at).getAttachedOrCreate(VerdureSown.BENEATH).put(at, vine);
        });
        return changed;
    }

    private static Map<BlockPos, BlockState> vinesUnder(ServerLevel level, BlockPos pos)
    {
        var vines = new LinkedHashMap<BlockPos, BlockState>();
        for (var at = pos.below(); level.getBlockState(at).is(Blocks.VINE); at = at.below())
            vines.put(at.immutable(), level.getBlockState(at));
        return vines;
    }

    /** The overgrowth whose Verdure lies at a place: the one its chunk is sown by, however near another stands, or the nearest that reaches there, or null. */
    private static OvergrowthState.@Nullable Overgrowth of(ServerLevel level, BlockPos pos)
    {
        var state = OvergrowthState.get(level);
        var sown = level.getChunkAt(pos).getAttached(VerdureSown.SOWN);
        var sower = sown == null ? null : state.founded(sown.from());
        return sower != null && sower.reaches(pos) ? sower : state.over(pos);
    }

    /** Whether another overgrowth's grows in a place's chunk, which keeps this one out: a chunk tells of one strain alone. One gone altogether has no hold on it. */
    private static boolean others(ServerLevel level, BlockPos pos, OvergrowthState.Overgrowth overgrowth)
    {
        var sown = level.getChunkAt(pos).getAttached(VerdureSown.SOWN);
        if (sown == null || sown.from().equals(overgrowth.spot))
            return false;
        var state = OvergrowthState.get(level);
        return state.founded(sown.from()) != null || state.scar(sown.from()) != null;
    }

    private static void sow(ServerLevel level, BlockPos pos, OvergrowthState.Overgrowth overgrowth)
    {
        var chunk = level.getChunkAt(pos);
        var sown = chunk.getAttached(VerdureSown.SOWN);
        if (sown == null || !sown.from().equals(overgrowth.spot))
            chunk.setAttached(VerdureSown.SOWN, new VerdureSown(overgrowth.strains.getFirst(), overgrowth.spot));
    }

    private static void ripen(ServerLevel level, BlockPos pos, OvergrowthState.Overgrowth overgrowth, BlockState state)
    {
        if (!state.is(VERDURE) || VerdureBlock.ripe(state))
            return;
        var next = state.setValue(VerdureBlock.STAGE, state.getValue(VerdureBlock.STAGE) + 1);
        level.setBlock(pos, next.setValue(VerdureBlock.LIT, glows(overgrowth) && VerdureBlock.ripe(next) && VerdureSite.bears(pos.getX(), pos.getY(), pos.getZ())),
                Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    private static boolean glows(OvergrowthState.Overgrowth overgrowth)
    {
        return overgrowth.strains.getFirst().expressed(Locus.YIELD) == Allele.GLOW;
    }

    /** Has a stem come up out of a patch lying on the ground, or a crown climb a block, if one grows there and it isn't as tall as it gets. */
    private static boolean climb(ServerLevel level, BlockPos pos, OvergrowthState.Overgrowth overgrowth)
    {
        var state = level.getBlockState(pos);
        var part = state.getValue(VerdureBlock.PART);
        var site = VerdureSite.at(pos.getX(), pos.getZ());
        if (site == null || part == Part.STEM || part == Part.PATCH && !clings(level, pos, Direction.DOWN))
            return false;
        int stands = 0;
        while (stands < VerdureSite.TREE_MOST && VerdureBlock.climbs(level.getBlockState(pos.below(stands))))
            stands++;
        var above = pos.above();
        if (stands >= site.height(overgrowth.tally.stage()) || !level.isEmptyBlock(above) || bare(level, above) || barred(level, above) || others(level, above, overgrowth))
            return false;
        sow(level, above, overgrowth);
        level.setBlock(above, VERDURE.defaultBlockState().setValue(VerdureBlock.STAGE, VerdureBlock.RIPE).setValue(VerdureBlock.PART, Part.CROWN)
                .setValue(VerdureBlock.LIT, glows(overgrowth)), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        if (part == Part.CROWN)
            level.setBlock(pos, state.setValue(VerdureBlock.PART, Part.STEM).setValue(VerdureBlock.LIT, false), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        return true;
    }

    /**
     * Has it lie low round a place, every stem down and every patch as it first crept there, so that what stands in it can be seen.
     *
     * @param off how far out it is off the ground altogether, in blocks, or 0 for nowhere
     */
    static void press(ServerLevel level, BlockPos about, float off, int reach)
    {
        for (var at : BlockPos.betweenClosed(about.offset(-reach, -PRESSED_UNDER, -reach), about.offset(reach, VerdureSite.TREE_MOST + 1, reach)))
        {
            int x = at.getX() - about.getX(), z = at.getZ() - about.getZ();
            if (x * x + z * z > reach * reach + 1 || !level.isLoaded(at))
                continue;
            var state = level.getBlockState(at);
            if (VerdureBlock.climbs(state))
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            else if (state.getBlock() instanceof VerdureBlock && off > 0 && x * x + z * z <= off * off)
            {
                lift(level, at.immutable());
                keepBare(level, at.immutable());
            }
            else if (state.getBlock() instanceof VerdureBlock && state.getValue(VerdureBlock.STAGE) > 0)
                level.setBlock(at, state.getBlock().defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** Takes a patch away and leaves what it lay over as it was, crops too. */
    static void lift(ServerLevel level, BlockPos pos)
    {
        var plant = beneath(level, pos);
        level.removeBlock(pos, false);
        if (plant != null)
            putBack(level, pos, plant);
        putBackUnder(level, pos);
    }

    /** The plant kept for a place, forgotten from there on, or null. */
    private static @Nullable BlockState beneath(ServerLevel level, BlockPos pos)
    {
        var chunk = level.getChunkAt(pos);
        var beneath = chunk.getAttached(VerdureSown.BENEATH);
        var plant = beneath == null ? null : beneath.remove(pos);
        if (plant != null)
            chunk.markUnsaved();
        return plant;
    }

    /** Stands a plant in its place again, or keeps it on for as long as what is over it isn't back or gone yet. */
    private static void putBack(ServerLevel level, BlockPos pos, BlockState plant)
    {
        if (waits(level, pos, plant))
        {
            var chunk = level.getChunkAt(pos);
            chunk.getAttachedOrCreate(VerdureSown.BENEATH).put(pos.immutable(), plant);
            chunk.markUnsaved();
            return;
        }
        if (!plant.canSurvive(level, pos))
            return;
        if (!(plant.getBlock() instanceof DoublePlantBlock))
            level.setBlock(pos, plant, Block.UPDATE_ALL);
        else if (level.isEmptyBlock(pos.above()))
            DoublePlantBlock.placeAt(level, plant, pos, Block.UPDATE_ALL);
    }

    /** Whether a plant can't stand again only for a patch still lying over its upper half, or for a vine it hung from that isn't back. */
    private static boolean waits(ServerLevel level, BlockPos pos, BlockState plant)
    {
        if (plant.getBlock() instanceof DoublePlantBlock)
            return level.getBlockState(pos.above()).is(VERDURE);
        var beneath = level.getChunkAt(pos).getAttached(VerdureSown.BENEATH);
        return plant.is(Blocks.VINE) && beneath != null && beneath.containsKey(pos.above()) && !plant.canSurvive(level, pos);
    }

    /** Whatever waited under a place for it to be cleared, or for its vine to be back, all the way down. */
    private static void putBackUnder(ServerLevel level, BlockPos pos)
    {
        for (var at = pos.below(); level.isEmptyBlock(at); at = at.below())
        {
            var beneath = level.getChunkAt(at).getAttached(VerdureSown.BENEATH);
            var plant = beneath == null ? null : beneath.get(at);
            if (plant == null || !plant.canSurvive(level, at) || waits(level, at, plant))
                return;
            beneath(level, at);
            putBack(level, at, plant);
        }
    }

    /** A patch is gone other than by itself: the ground stays bare a while, a crop it took gives its seeds, and any other plant stands there again. */
    static void uncovered(ServerLevel level, BlockPos pos)
    {
        boolean empty = level.isEmptyBlock(pos);
        if (empty && OvergrowthState.get(level).over(pos) != null)
            keepBare(level, pos);
        var plant = beneath(level, pos);
        if (plant != null && crop(plant))
            for (var drop : Block.getDrops(plant.getBlock().defaultBlockState(), level, pos, null))
                Block.popResource(level, pos, drop);
        else if (plant != null && empty)
            putBack(level, pos, plant);
        putBackUnder(level, pos);
    }

    private static void keepBare(ServerLevel level, BlockPos pos)
    {
        long now = level.getGameTime();
        var cuts = CUT.computeIfAbsent(level, any -> new Long2LongOpenHashMap());
        if (cuts.size() >= CUTS)
            cuts.values().removeIf(until -> until <= now);
        cuts.put(pos.asLong(), now + BARE);
    }

    /** A player cuts it, which it doesn't forgive: a sickle takes all round what it strikes, and the blow itself the rest. */
    public static void cut(ServerLevel level, BlockPos pos, ServerPlayer cutter, boolean wide)
    {
        OvergrowthTruce.get(level).breaks(cutter);
        if (!wide)
            return;
        for (var near : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1)))
            if (!near.equals(pos) && level.getBlockState(near).is(VERDURE))
                level.removeBlock(near.immutable(), false);
    }

    /** A sickle used on it, rather than swung. */
    public static void reap(ServerLevel level, BlockPos pos, @Nullable ServerPlayer cutter)
    {
        if (cutter != null)
            cut(level, pos, cutter, true);
        level.removeBlock(pos, false);
        level.playSound(null, pos, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 0.8F, 0.9F);
    }

    /** Whoever stands in it mends. Its founder's temper is laid on them too, but for those the overgrowth spares and what is its own. */
    static void touch(ServerLevel level, BlockPos pos, BlockState state, LivingEntity living)
    {
        if (state.getValue(VerdureBlock.TURN) > 0)
            return;
        long now = level.getGameTime();
        if (living.getAttachedOrElse(MENDED, 0L) <= now)
        {
            living.setAttached(MENDED, now + MENDS_EVERY);
            living.heal(MENDS);
        }
        if (state.getValue(VerdureBlock.STAGE) == 0 || spares(level, living))
            return;
        var sown = level.getChunkAt(pos).getAttached(VerdureSown.SOWN);
        var temper = sown == null ? Allele.INERT : sown.strain().expressed(Locus.TEMPER);
        if (temper == Allele.INERT)
            return;
        var touch = new TemperTouch(temper, VerdureBlock.ripe(state), TerrainFire.shrugsOff(living));
        GlebeTempers.lay(level, null, touch, living);
        float health = living.getHealth();
        GlebeTempers.hurt(level, null, touch, living, pos);
        // What it gnaws or pricks it doesn't mend meanwhile, or the one would undo the other
        if (living.getHealth() < health)
            living.setAttached(MENDED, now + MENDS_EVERY);
    }

    /** A prick would wake whoever a Suitor leads through it, and stop a Nuncio's hands. */
    private static boolean spares(ServerLevel level, LivingEntity living)
    {
        if (living instanceof ServerPlayer player)
            return OvergrowthTruce.get(level).spares(player.getUUID());
        return living instanceof Suitor || living instanceof Nuncio || living instanceof Espalier || Changelings.asleep(living) && !Blessing.lent(living);
    }

    /** Whether someone stands in it while it lives. */
    public static boolean holds(Entity entity)
    {
        var state = entity.level().getBlockState(entity.blockPosition());
        return state.is(VERDURE) && state.getValue(VerdureBlock.TURN) == 0;
    }

    /** How far along the overgrowth is whose Verdure someone stands in, or null outside any. */
    public static @Nullable OvergrowthStage under(ServerLevel level, Entity entity)
    {
        if (!holds(entity))
            return null;
        var overgrowth = of(level, entity.blockPosition());
        return overgrowth == null ? null : overgrowth.tally.stage();
    }

    /**
     * Brings what lies in a chunk as far along its turn as it is by now. False with none of it left there.
     *
     * @param aged for how long the turn has been past a place, in ticks
     */
    static boolean turn(ServerLevel level, LevelChunk chunk, ToLongFunction<BlockPos> aged)
    {
        boolean left = false;
        var gone = new ArrayList<BlockPos>();
        int x = chunk.getPos().getMinBlockX(), z = chunk.getPos().getMinBlockZ();
        for (int i = 0; i < chunk.getSectionsCount(); i++)
        {
            if (!chunk.getSection(i).maybeHas(state -> state.is(VERDURE)))
                continue;
            int bottom = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
            for (var pos : BlockPos.betweenClosed(x, bottom, z, x + 15, bottom + 15, z + 15))
            {
                var state = chunk.getBlockState(pos);
                if (!state.is(VERDURE))
                    continue;
                // A stem goes all at once
                boolean climbs = VerdureBlock.climbs(state);
                int turn = AutumnRules.turn(aged.applyAsLong(pos), VerdureSite.roll(pos.getX(), climbs ? 0 : pos.getY(), pos.getZ()));
                // Only what lies on the ground is left lying there
                if (turn == AutumnRules.GONE || turn == AutumnRules.LITTER && (climbs || !clings(level, pos, Direction.DOWN)))
                {
                    gone.add(pos.immutable());
                    continue;
                }
                left = true;
                if (turn > state.getValue(VerdureBlock.TURN))
                    level.setBlock(pos.immutable(), state.setValue(VerdureBlock.TURN, turn).setValue(VerdureBlock.LIT, false), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
        }
        // From the top down, or a stem would try to put out crowns
        for (var pos : gone.reversed())
            if (level.getBlockState(pos).is(VERDURE))
                lift(level, pos);
        return left;
    }

    /** Takes all of an overgrowth's away at once where it is loaded, leaving everything as it was, for review. */
    static void clear(ServerLevel level, OvergrowthState.Overgrowth overgrowth)
    {
        // Its edge is stretched in places
        int chunks = OvergrowthStage.EDEN.reach * 2 >> 4;
        var at = overgrowth.spot;
        for (int x = (at.getX() >> 4) - chunks; x <= (at.getX() >> 4) + chunks; x++)
            for (int z = (at.getZ() >> 4) - chunks; z <= (at.getZ() >> 4) + chunks; z++)
            {
                var chunk = level.getChunkSource().getChunkNow(x, z);
                var sown = chunk == null ? null : chunk.getAttached(VerdureSown.SOWN);
                if (sown == null || !sown.from().equals(at))
                    continue;
                for (int i = 0; i < chunk.getSectionsCount(); i++)
                {
                    if (!chunk.getSection(i).maybeHas(state -> state.is(VERDURE)))
                        continue;
                    int bottom = SectionPos.sectionToBlockCoord(chunk.getSectionYFromSectionIndex(i));
                    for (var pos : BlockPos.betweenClosed(x << 4, bottom, z << 4, (x << 4) + 15, bottom + 15, (z << 4) + 15))
                        if (level.getBlockState(pos).is(VERDURE))
                            lift(level, pos.immutable());
                }
                chunk.setAttached(VerdureSown.SOWN, null);
            }
        CUT.remove(level);
    }

    /** Has it cover all there is within a reach at once, as ripe as asked and, once ripe, as tall as it gets, for review. Gives back how many patches lie there. */
    static int cover(ServerLevel level, OvergrowthState.Overgrowth overgrowth, float reach, int stage)
    {
        overgrowth.spread = reach;
        var land = new Land(level, overgrowth);
        var from = new LongArrayFIFOQueue();
        var lies = new LongArrayList();
        from.enqueue(overgrowth.spot.asLong());
        while (!from.isEmpty())
            for (long at : VerdureCreep.around(land, from.dequeueLong(), CREEP))
                if (take(level, BlockPos.of(at), overgrowth))
                {
                    from.enqueue(at);
                    lies.add(at);
                }
        for (long at : lies)
        {
            var pos = BlockPos.of(at);
            while (level.getBlockState(pos).is(VERDURE) && level.getBlockState(pos).getValue(VerdureBlock.STAGE) < stage)
                ripen(level, pos, overgrowth, level.getBlockState(pos));
        }
        if (stage < VerdureBlock.RIPE)
            return lies.size();
        for (long at : lies)
            for (var pos = BlockPos.of(at); level.getBlockState(pos).is(VERDURE) && climb(level, pos, overgrowth); )
                pos = pos.above();
        return lies.size();
    }
}
