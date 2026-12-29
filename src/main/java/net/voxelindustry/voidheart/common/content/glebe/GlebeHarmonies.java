package net.voxelindustry.voidheart.common.content.glebe;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Bellows;
import net.voxelindustry.voidheart.common.content.fight.TerrainFire;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Changelings;
import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * What a strain does round it by two of its genes working together ({@link Harmony}), where no other class already does it. A Glow and Hungry strain's
 * light draws idle monsters that see it, a Glow and Soporific one's dulls those standing in it, a Windborne one's harsh temper drifts a few blocks past its
 * edge, a Rhizome's sap wells up where it was planted, and what a canopy bears gathers in its trunk ({@link TrunkLarder}). Each planting looks in its turn.
 */
final class GlebeHarmonies
{
    private static final int SAP_COLOUR = 0xD8AE40;

    private GlebeHarmonies()
    {
    }

    static void tick(ServerLevel level, GlebeState state)
    {
        long now = level.getGameTime();
        for (var planting : state.glebe().plantings())
        {
            if ((now + planting.id()) % GlebeBalance.HARMONY_LOOK_TICKS != 0)
                continue;
            var genome = planting.genome();
            if (Harmony.FALSE_LANTERN.in(genome) != null)
                lure(level, state, planting);
            else if (Harmony.VESPER_LAMP.in(genome) != null)
                lull(level, state, planting);
            if (Harmony.ILL_WIND.in(genome) != null)
                blow(level, state, planting);
            if (Harmony.TAPROOT.in(genome) != null)
                well(level, state, planting);
        }
    }

    /** The ripe cells of a planting whose ground is ticking. */
    private static long[] ripe(ServerLevel level, GlebeState state, Glebe.Planting planting)
    {
        return Arrays.stream(state.glebe().ripe(planting.id())).filter(position -> level.shouldTickBlocksAt(ChunkPos.pack(BlockPos.of(position)))).toArray();
    }

    private static AABB round(long[] cells, double reach)
    {
        var box = new AABB(BlockPos.of(cells[0]));
        for (long cell : cells)
            box = box.minmax(new AABB(BlockPos.of(cell)));
        return box.inflate(reach);
    }

    /** Where what a cell gives off comes out: a root's through the ground over it, or null under a floor laid there. */
    private static @Nullable BlockPos over(ServerLevel level, Allele habit, BlockPos cell)
    {
        return habit == Allele.ROOT ? LevelGlebeGround.surfaceOver(level, cell) : cell;
    }

    /** Draws idle monsters that see the light of a ripe cell to it, but those nothing draws ({@link Bellows#drawable}). */
    private static void lure(ServerLevel level, GlebeState state, Glebe.Planting planting)
    {
        long[] cells = ripe(level, state, planting);
        if (cells.length == 0)
            return;
        var habit = planting.genome().expressed(Locus.HABIT);
        var idle = level.getEntitiesOfClass(Mob.class, round(cells, GlebeBalance.LURE_REACH),
                mob -> Bellows.drawable(level, mob) && mob.getTarget() == null && !mob.isPassenger());
        int drawn = 0;
        for (var mob : idle)
        {
            var light = seen(level, cells, habit, mob);
            if (light == null)
                continue;
            if (mob.distanceToSqr(Vec3.atBottomCenterOf(light)) > GlebeBalance.LURE_ARRIVES * GlebeBalance.LURE_ARRIVES)
                mob.getNavigation().moveTo(mob.getNavigation().createPath(light, 1), GlebeBalance.LURE_SPEED);
            if (++drawn >= GlebeBalance.HARMONY_MOST)
                return;
        }
    }

    /** Where a monster goes for the nearest light it sees, or null when it sees none. */
    private static @Nullable BlockPos seen(ServerLevel level, long[] cells, Allele habit, Mob mob)
    {
        var eye = mob.getEyePosition();
        return Arrays.stream(cells).mapToObj(BlockPos::of)
                .filter(pos -> pos.distToCenterSqr(eye) <= GlebeBalance.LURE_REACH * GlebeBalance.LURE_REACH)
                .sorted(Comparator.comparingDouble(pos -> pos.distToCenterSqr(eye)))
                .limit(GlebeBalance.LURE_SIGHTS)
                .map(pos -> over(level, habit, pos))
                .filter(pos -> pos != null && level.clip(new ClipContext(eye, Vec3.atCenterOf(pos), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mob))
                        .getType() == HitResult.Type.MISS)
                .map(pos -> habit == Allele.CANOPY ? pos.below(LevelGlebeGround.CANOPY_HEIGHT - 1) : pos)
                .findFirst().orElse(null);
    }

    /** Dulls the sight of monsters standing in the light of a ripe cell. */
    private static void lull(ServerLevel level, GlebeState state, Glebe.Planting planting)
    {
        long[] cells = ripe(level, state, planting);
        if (cells.length == 0)
            return;
        var owner = state.ownerOf(planting.lineage());
        var habit = planting.genome().expressed(Locus.HABIT);
        level.getEntitiesOfClass(Mob.class, round(cells, GlebeBalance.GLOW_LIGHT),
                        mob -> (mob instanceof Enemy || Changelings.hostile(mob)) && mob.isAlive() && !TerrainFire.shrugsOff(mob) && lit(level, cells, habit, mob)
                               && GlebeTempers.harms(level, owner, mob))
                .forEach(GlebeTempers::drowse);
    }

    /** Whether a monster stands in the light of one of the cells nearest it, no wall between them: another light may be all it stands in behind one. */
    private static boolean lit(ServerLevel level, long[] cells, Allele habit, Mob mob)
    {
        var at = mob.blockPosition();
        int brightness = level.getBrightness(LightLayer.BLOCK, at);
        return Arrays.stream(cells).mapToObj(BlockPos::of)
                .filter(cell -> cell.distManhattan(at) < GlebeBalance.GLOW_LIGHT && brightness >= GlebeBalance.GLOW_LIGHT - cell.distManhattan(at))
                .sorted(Comparator.comparingInt(cell -> cell.distManhattan(at)))
                .limit(GlebeBalance.LURE_SIGHTS)
                .map(cell -> over(level, habit, cell))
                .anyMatch(cell -> cell != null && GlebeStrikes.clear(level, Vec3.atCenterOf(cell), mob));
    }

    /** Carries a harsh temper to foes a few blocks past the ripe cells, as a grown cell's touch, but that no wall may stand between. */
    private static void blow(ServerLevel level, GlebeState state, Glebe.Planting planting)
    {
        long[] cells = ripe(level, state, planting);
        if (cells.length == 0)
            return;
        var owner = state.ownerOf(planting.lineage());
        var temper = planting.genome().expressed(Locus.TEMPER);
        var habit = planting.genome().expressed(Locus.HABIT);
        var dust = new DustParticleOptions(StrainSketch.temperColour(temper), 0.9F);
        var random = level.getRandom();
        // A little of it is always adrift, so its reach shows
        var adrift = over(level, habit, BlockPos.of(cells[random.nextInt(cells.length)]));
        double way = random.nextDouble() * Math.TAU;
        if (adrift != null)
        {
            var from = Vec3.atCenterOf(adrift);
            drift(level, dust, from, from.add(Math.cos(way) * GlebeBalance.WIND_REACH, 0.2, Math.sin(way) * GlebeBalance.WIND_REACH));
        }

        int touched = 0;
        for (var living : level.getEntitiesOfClass(LivingEntity.class, round(cells, GlebeBalance.WIND_REACH), living -> living.isAlive() && GlebeTempers.harms(level, owner, living)))
        {
            var middle = living.getBoundingBox().getCenter();
            var cell = Arrays.stream(cells).mapToObj(BlockPos::of).min(Comparator.comparingDouble(pos -> pos.distToCenterSqr(middle))).orElseThrow();
            if (!new AABB(cell).inflate(GlebeBalance.WIND_REACH).intersects(living.getBoundingBox()))
                continue;
            var open = over(level, habit, cell);
            if (open == null)
                continue;
            var out = Vec3.atCenterOf(open);
            if (GlebeStrikes.clear(level, out, living))
            {
                // Only a ripe Hungry cell gnaws, so its wind does as one
                var touch = new TemperTouch(temper, temper == Allele.HUNGRY, TerrainFire.shrugsOff(living));
                GlebeTempers.lay(level, owner, touch, living);
                GlebeTempers.hurt(level, owner, touch, living, cell);
                drift(level, dust, out, middle);
                if (++touched >= GlebeBalance.HARMONY_MOST)
                    return;
            }
        }
    }

    private static void drift(ServerLevel level, DustParticleOptions dust, Vec3 from, Vec3 to)
    {
        int motes = 6;
        for (int i = 1; i <= motes; i++)
        {
            var at = from.lerp(to, (double) i / motes);
            level.sendParticles(dust, at.x, at.y + Math.sin(Math.PI * i / motes) * 0.3, at.z, 1, 0.12, 0.08, 0.12, 0);
        }
    }

    /** Wells a little sap up where a planting's all comes up, while any of it is ripe. */
    private static void well(ServerLevel level, GlebeState state, Glebe.Planting planting)
    {
        long tap = state.glebe().tapOf(planting.id());
        if (tap == Glebe.NOWHERE || state.glebe().tapped(planting.id()) == Glebe.NOWHERE)
            return;
        var pos = BlockPos.of(tap);
        if (!level.isLoaded(pos))
            return;
        var habit = planting.genome().expressed(Locus.HABIT);
        var over = over(level, habit, pos);
        if (over != null)
            level.sendParticles(new DustParticleOptions(SAP_COLOUR, 1.1F), over.getX() + 0.5, over.getY() + (habit == Allele.CANOPY ? 0.6 : 0.35), over.getZ() + 0.5,
                    3, 0.18, 0.15, 0.18, 0);
    }

    /**
     * Gathers what a canopy bears in the trunks of its lineage, each ripe and fed cell giving a little now and then without being picked, while one has room.
     * Returns the cells of a Void-fed strain that give, which draw for it as an Essence strain's do while they pour.
     */
    static LongSet larder(ServerLevel level, GlebeState state, Glebe.@Nullable Planting planting, GlebeGround ground)
    {
        if (planting == null || Harmony.LARDER_TRUNK.in(planting.genome()) == null)
            return LongSets.EMPTY_SET;
        var genome = planting.genome();
        long[] ripe = state.glebe().ripe(planting.id());
        TrunkStorage larder = null;
        BlockPos canopy = null;
        for (var kin : ripe.length == 0 ? List.<Glebe.Planting>of() : state.glebe().plantings())
        {
            if (kin.lineage() != planting.lineage())
                continue;
            for (long position : kin.cells())
            {
                var under = BlockPos.of(position).below();
                if (!level.isLoaded(under) || !level.getBlockState(under).is(GlebeContent.GLEBE_TRUNK))
                    continue;
                var trunk = state.larder(level, under);
                if (trunk == null)
                    continue;
                swell(level, under, trunk.holds());
                if (larder == null && trunk.holds().room(genome) > 0)
                {
                    larder = trunk;
                    canopy = under;
                }
            }
        }
        if (larder == null)
            return LongSets.EMPTY_SET;
        int given = 0;
        double odds = GlebeBalance.LARDER_ODDS * state.glebe().turns(planting, ground);
        for (long cell : ripe)
        {
            if (level.getRandom().nextDouble() < odds && state.glebe().fed(cell, planting, ground))
                given++;
        }
        if (given > 0)
        {
            larder.set(larder.holds().filled(genome, given));
            swell(level, canopy, larder.holds());
        }
        return genome.expressed(Locus.FEED) == Allele.VOID ? new LongOpenHashSet(ripe) : LongSets.EMPTY_SET;
    }

    /** Swells the trunk under a canopy cell once it holds enough. */
    private static void swell(ServerLevel level, BlockPos trunk, TrunkLarder holds)
    {
        var state = level.getBlockState(trunk);
        if (state.is(GlebeContent.GLEBE_TRUNK) && state.getValue(GlebeTrunkBlock.SWOLLEN) != holds.swells())
            level.setBlock(trunk, state.setValue(GlebeTrunkBlock.SWOLLEN, holds.swells()), Block.UPDATE_CLIENTS);
    }

    /** Takes fruit out of a trunk by hand, as much as one stack of it; false when it holds none. */
    static boolean pick(ServerLevel level, BlockPos trunk, Player player)
    {
        var larder = GlebeState.get(level).larder(level, trunk);
        if (larder == null || larder.holds().held() == 0 || larder.holds().sap())
            return false;
        var fruit = TrunkStorage.one(larder.holds());
        fruit.setCount(Math.min(fruit.getMaxStackSize(), larder.holds().held()));
        larder.set(larder.holds().less(fruit.getCount()));
        player.getInventory().placeItemBackInInventory(fruit, Prediction.SERVER_ONLY);
        level.playSound(null, trunk, SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1F, 0.7F);
        swell(level, top(level, trunk), larder.holds());
        return true;
    }

    /** Draws a bottle of sap out of a trunk by hand; false when it holds none. */
    static boolean tap(ServerLevel level, BlockPos trunk, Player player, InteractionHand hand)
    {
        var larder = GlebeState.get(level).larder(level, trunk);
        if (larder == null || !larder.holds().sap())
            return false;
        var sap = TrunkStorage.one(larder.holds());
        larder.set(larder.holds().less(1));
        player.setItemInHand(hand, ItemUtils.createFilledResult(player.getItemInHand(hand), player, sap));
        level.playSound(null, trunk, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1F, 0.8F);
        swell(level, top(level, trunk), larder.holds());
        return true;
    }

    /** The segment of a trunk right under its canopy. */
    private static BlockPos top(ServerLevel level, BlockPos trunk)
    {
        var at = trunk;
        while (level.getBlockState(at.above()).is(GlebeContent.GLEBE_TRUNK))
            at = at.above();
        return at;
    }

    /** Spills what a trunk held where it stood, now that it went: its fruit, its sap as far as there were bottles for it, and the bottles left. */
    static void spill(ServerLevel level, BlockPos trunk)
    {
        var holds = GlebeState.get(level).clearLarder(trunk.above());
        if (holds.isEmpty())
            return;
        int whole = holds.sap() ? Math.min(holds.held(), holds.bottles()) : holds.held();
        for (int left = whole; left > 0; )
        {
            var stack = TrunkStorage.one(holds);
            stack.setCount(Math.min(left, stack.getMaxStackSize()));
            left -= stack.getCount();
            Block.popResource(level, trunk, stack);
        }
        int bottles = holds.sap() ? holds.bottles() - whole : holds.bottles();
        if (bottles > 0)
            Block.popResource(level, trunk, new ItemStack(Items.GLASS_BOTTLE, bottles));
    }
}
