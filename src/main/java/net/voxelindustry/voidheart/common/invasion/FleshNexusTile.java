package net.voxelindustry.voidheart.common.invasion;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.sanctum.BilePool;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A nexus at work. It turns the land round it to flesh a column at a time out to {@link InvasionBalance#NEXUS_RADIUS}, ragged as a breach's front, then
 * stops. Small creatures standing on its flesh dissolve; bigger ones that stay turn into gorgers for its breach. Everything it turns gives its matter to
 * that breach. One planted on the water is a buoy: tethered to the sea floor, it lays an islet of raft round it as it goes, takes the sea floor under its
 * reach, and turns what swims over it, the bigger ones into lampreys.
 */
public class FleshNexusTile extends BlockEntity
{
    private final Map<UUID, Integer> turning = new HashMap<>();
    private       boolean            hurry;

    public FleshNexusTile(BlockPos pos, BlockState state)
    {
        super(InvasionContent.FLESH_NEXUS_TILE, pos, state);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, FleshNexusTile nexus)
    {
        if (level instanceof ServerLevel server)
            nexus.serverTick(server);
    }

    /**
     * Spreads all it will at once on its next tick, for review.
     */
    public void hurry()
    {
        hurry = true;
    }

    private void serverTick(ServerLevel level)
    {
        var infestation = InfestationState.get(level).at(worldPosition);
        if (infestation == null)
            return;
        spread(level, infestation);
        Arteries.grow(level, infestation, false);
        if (level.getGameTime() % InvasionBalance.NEXUS_DISSOLVE_TICKS == 0)
            consume(level, infestation);
        if (level.getGameTime() % 30 == 0)
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), worldPosition.getX() + 0.5,
                    worldPosition.getY() + 1.1, worldPosition.getZ() + 0.5, 3, 0.3, 0.05, 0.3, 0.02);
    }

    /**
     * Whether it floats on the water, planted by a spreader that found no land: a buoy, tethered to the sea floor, laying an islet of raft round it.
     */
    public boolean isBuoy()
    {
        if (level == null)
            return false;
        var below = level.getBlockState(worldPosition.below());
        return BreachTethers.isWater(below) || below.is(InvasionContent.RIB_SINEW);
    }

    /**
     * Over water, which columns round it the infestation lays raft over: an islet half as wide as its reach, ragged as a breach's raft.
     */
    private FleshBlocks.@org.jspecify.annotations.Nullable RaftRule raft()
    {
        if (!isBuoy())
            return null;
        long seed = worldPosition.asLong() * 0x9E3779B97F4A7C15L;
        float islet = InvasionBalance.NEXUS_RADIUS / 2F;
        return (x, z) ->
        {
            int dx = x - worldPosition.getX(), dz = z - worldPosition.getZ();
            return dx * dx + dz * dz <= islet * islet && RaftFront.rafted(seed, dx, dz);
        };
    }

    private void spread(ServerLevel level, InfestationState.Infestation infestation)
    {
        // A buoy ties itself to the sea floor whenever it is found untied, as one planted before breaches knew of water, or loaded only after its
        // breach's refit; one that had already grown walks its ground again to lay its islet
        if (level.getBlockState(worldPosition.below()).getFluidState().is(net.minecraft.tags.FluidTags.WATER))
        {
            BreachTethers.layUnder(level, worldPosition);
            if (infestation.front() > 0)
            {
                infestation.setFront(0);
                InfestationState.get(level).changed();
            }
        }
        var front = BreachShapes.nexusFront(worldPosition);
        int target = front.within(InvasionBalance.NEXUS_RADIUS);
        if (infestation.front() >= target)
            return;
        int rate = hurry ? Integer.MAX_VALUE : level.getGameTime() % InvasionBalance.NEXUS_COLUMN_TICKS == 0 ? 1 : 0;
        hurry = false;
        int changed = 0;
        for (int taken = 0; taken < rate && infestation.front() < target; taken++)
        {
            int index = infestation.front();
            int x = worldPosition.getX() + front.dx(index), z = worldPosition.getZ() + front.dz(index);
            if (!level.isLoaded(new BlockPos(x, worldPosition.getY(), z)))
                break;
            changed += FleshBlocks.takeColumn(level, x, z, InvasionBalance.VEIN_SEED_CHANCE, raft());
            infestation.setFront(index + 1);
        }
        if (changed > 0 || rate > 0)
            InfestationState.get(level).changed();
        Infestations.feedFrom(level, infestation, changed * InvasionBalance.NEXUS_BLOCK_MASS);
    }

    /**
     * Small creatures on its flesh or swimming over it dissolve; a bigger one that stays long enough turns into a gorger, or a lamprey if it swims, its
     * matter going to the breach.
     */
    private void consume(ServerLevel level, InfestationState.Infestation infestation)
    {
        double radius = InvasionBalance.NEXUS_RADIUS;
        var box = new AABB(worldPosition).inflate(radius, 16, radius);
        var seen = new HashMap<UUID, Integer>();
        for (var mob : level.getEntitiesOfClass(Mob.class, box, mob -> mob.isAlive() && !BreachPustuleBlock.ofTheVoid(mob)
                && !mob.getType().builtInRegistryHolder().is(VoidHeartTags.MOBS_BOSSES) && infestation.covers(mob.getX(), mob.getZ())
                && (FleshBlocks.isFlesh(level.getBlockState(mob.getOnPos())) || mob.isInWater())))
        {
            // An abomination dissolves too, whatever its size, so whoever keeps it sees it dying and can lead it off
            if (mob instanceof Abomination || mob.getMaxHealth() <= InvasionBalance.NEXUS_SMALL_HEALTH)
            {
                mob.hurtServer(level, level.damageSources().source(BilePool.DAMAGE), InvasionBalance.NEXUS_DISSOLVE);
                continue;
            }
            int stood = turning.getOrDefault(mob.getUUID(), 0) + InvasionBalance.NEXUS_DISSOLVE_TICKS;
            if (stood >= InvasionBalance.NEXUS_TURN_TICKS)
                turn(level, infestation, mob);
            else
                seen.put(mob.getUUID(), stood);
        }
        turning.clear();
        turning.putAll(seen);
    }

    private void turn(ServerLevel level, InfestationState.Infestation infestation, LivingEntity mob)
    {
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, InvasionContent.BREACH_FLESH.defaultBlockState()), mob.getX(),
                mob.getY() + mob.getBbHeight() * 0.5, mob.getZ(), 40, mob.getBbWidth() * 0.4, mob.getBbHeight() * 0.4, mob.getBbWidth() * 0.4, 0.15);
        level.playSound(null, mob.blockPosition(), SoundEvents.SLIME_SQUISH, SoundSource.HOSTILE, 1.4F, 0.5F);
        var breach = BreachState.get(level).breach(infestation.node());
        // A swimmer turns into the sea's feeder, anything else the land's
        if (mob.isInWater())
        {
            var lamprey = InvasionContent.LAMPREY.create(level, EntitySpawnReason.CONVERSION);
            if (lamprey != null)
            {
                lamprey.snapTo(mob.getX(), mob.getY(), mob.getZ(), mob.getYRot(), 0);
                if (breach != null && breach.isFormed())
                    lamprey.bindTo(breach);
                level.addFreshEntity(lamprey);
            }
        }
        else
        {
            var gorger = InvasionContent.GORGER.create(level, EntitySpawnReason.CONVERSION);
            if (gorger != null)
            {
                gorger.snapTo(mob.getX(), mob.getY(), mob.getZ(), mob.getYRot(), 0);
                if (breach != null && breach.isFormed())
                    gorger.bindTo(breach);
                level.addFreshEntity(gorger);
            }
        }
        Infestations.feedFrom(level, infestation, mob.getMaxHealth() * InvasionBalance.ACID_LIFE_MASS);
        mob.discard();
    }
}
