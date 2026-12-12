package net.voxelindustry.voidheart.common.content.daedalus;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.mob.Automaton;
import net.voxelindustry.voidheart.common.content.mob.Conductor;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartTags;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.world.daedalus.ArcCycle;
import net.voxelindustry.voidheart.common.world.daedalus.ArcCycle.Phase;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusArcs;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Keeps a pair of collars' clock from the leading collar. The server shows its phase on all eight collars, which the client reads, and while it arcs strikes
 * each creature in the aisle, or in reach of the line wearing metal, once: hurt, slowed, and an automaton overloaded, though a Conductor drinks the arc
 * instead. A made Metal creature in its reach is a lightning rod: the arc jumps to the nearest one alone, sparing everyone else, and stuns it a moment.
 * A pair missing a collar from either face stays dark. The client sends sparks climbing the collars as they charge, faster as the charge runs out,
 * and the renderer draws the arc.
 */
public class ArcCollarTile extends BlockEntity
{
    private static final int CRACKLE_EVERY_TICKS = 10;
    private static final int RECONCILE_EVERY_TICKS = 10;
    private static final float CRACKLE_PITCH_LOW = 0.9F;
    private static final float CRACKLE_PITCH_RISE = 1.0F;

    private final ArcCycle cycle;
    /** How far its clock was moved on for review. */
    private long shift;

    private boolean settled;
    private final IntSet struck = new IntOpenHashSet();
    /** The turn of the cycle whose arc {@link #struck} was dealt in. */
    private long struckTurn = Long.MIN_VALUE;
    /** On the client, when it was first seen charging, which the sparks climb faster from. */
    private long chargeSeen = -1;

    public ArcCollarTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.ARC_COLLAR, pos, state);
        cycle = new ArcCycle(ArcCycle.seed(pos.getX(), pos.getY(), pos.getZ()));
    }

    private static DaedalusArcs.Pair pair(BlockPos lead, boolean alongX)
    {
        return new DaedalusArcs.Pair(lead.getX(), lead.getY(), lead.getZ(), alongX);
    }

    public static boolean alongX(BlockState state)
    {
        return state.getValue(ArcCollarBlock.AXIS) == Direction.Axis.X;
    }

    void tick(Level level, BlockState state)
    {
        long time = level.getGameTime();
        boolean alongX = alongX(state);
        if (level instanceof ServerLevel server)
        {
            var phase = intact(level, worldPosition, alongX) ? cycle.phase(time + shift) : Phase.REST;
            var shown = state.getValue(ArcCollarBlock.PHASE);
            // Now and then even without a change, so a collar set back in mid-phase takes it up
            if (phase != shown || time % RECONCILE_EVERY_TICKS == 0)
                showPair(level, worldPosition, alongX, phase);
            // Fresh from the generator or a long unload, it takes up its phase in silence
            if (phase != shown && settled && phase == Phase.ARC)
                sound(server, middle(alongX), VoidHeartSounds.ARC_COLLAR_ARC, 1, 1);
            if (settled && phase == Phase.CHARGE && time % CRACKLE_EVERY_TICKS == 0)
                sound(server, middle(alongX), VoidHeartSounds.ARC_COLLAR_CRACKLE, 0.8F, CRACKLE_PITCH_LOW + CRACKLE_PITCH_RISE * cycle.charge(time + shift));
            if (phase == Phase.ARC)
            {
                long turn = cycle.turn(time + shift);
                if (turn != struckTurn)
                {
                    struck.clear();
                    struckTurn = turn;
                }
                strike(server, alongX);
            }
            settled = true;
        }
        else
            effects(level, state.getValue(ArcCollarBlock.PHASE), alongX, time);
    }

    /** Whether both faces the arc runs between still have all their collars. */
    public static boolean intact(Level level, BlockPos lead, boolean alongX)
    {
        int near = DaedalusArcs.COLUMN_WIDTH - 1;
        int far = DaedalusArcs.COLUMN_WIDTH + DaedalusArcs.GAP;
        for (int across = 0; across < DaedalusArcs.COLUMN_WIDTH; across++)
        {
            for (int face : new int[] { near, far })
            {
                var at = alongX ? lead.offset(face, 0, across) : lead.offset(across, 0, face);
                if (!(level.getBlockState(at).getBlock() instanceof ArcCollarBlock))
                    return false;
            }
        }
        return true;
    }

    /** Shows the phase on every collar of the pair led from here. */
    static void showPair(Level level, BlockPos lead, boolean alongX, Phase phase)
    {
        var at = new BlockPos.MutableBlockPos();
        pair(lead, alongX).forEachCollar((x, y, z, leads) ->
        {
            var state = level.getBlockState(at.set(x, y, z));
            if (state.getBlock() instanceof ArcCollarBlock && state.getValue(ArcCollarBlock.PHASE) != phase)
                level.setBlock(at, state.setValue(ArcCollarBlock.PHASE, phase), Block.UPDATE_CLIENTS);
        });
    }

    public Vec3 from(boolean alongX)
    {
        return ArcCycle.from(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), alongX);
    }

    public Vec3 to(boolean alongX)
    {
        return ArcCycle.to(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), alongX);
    }

    private Vec3 middle(boolean alongX)
    {
        return from(alongX).add(to(alongX)).scale(0.5);
    }

    /** Everything the arc might strike, for the server to strike it and the client to draw its forks. */
    public AABB reach(boolean alongX)
    {
        int x = worldPosition.getX(), y = worldPosition.getY(), z = worldPosition.getZ();
        return ArcCycle.reach(x, y, z, alongX).minmax(ArcCycle.aisle(x, y, z, alongX));
    }

    public boolean strikes(LivingEntity entity, boolean alongX)
    {
        if (!entity.isAlive() || entity.isSpectator() || entity instanceof Player player && player.isCreative())
            return false;
        return ArcCycle.strikes(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), alongX, entity.getBoundingBox(), isMetal(entity));
    }

    /** Whether the arc jumps to it from beyond the aisle: an automaton, a made Metal creature, or anything wearing metal. */
    public static boolean isMetal(LivingEntity entity)
    {
        if (entity instanceof Automaton || Abomination.isLightningRod(entity))
            return true;
        for (var slot : EquipmentSlot.values())
        {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR && entity.getItemBySlot(slot).is(VoidHeartTags.CONDUCTS_ARCS))
                return true;
        }
        return false;
    }

    /** The Metal creature the arc goes to ground through: of those it reaches, the nearest to the aisle's middle. */
    public Optional<LivingEntity> rod(List<LivingEntity> reached, boolean alongX)
    {
        var middle = middle(alongX);
        return reached.stream().filter(Abomination::isLightningRod).min(Comparator.comparingDouble(entity -> entity.position().distanceToSqr(middle)));
    }

    private void strike(ServerLevel level, boolean alongX)
    {
        var reached = level.getEntitiesOfClass(LivingEntity.class, reach(alongX), entity -> strikes(entity, alongX));
        var rod = rod(reached, alongX);
        if (rod.isPresent())
        {
            // The arc goes to ground through it, and no one else is touched while it stands in reach
            var body = (Abomination) rod.get();
            if (struck.add(body.getId()))
            {
                body.hurtServer(level, level.damageSources().lightningBolt(), ArcCycle.DAMAGE);
                body.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ArcCycle.SLOW_TICKS, ArcCycle.SLOW_AMPLIFIER));
                body.stun(AbominationBalance.STUN_TICKS);
                sound(level, body.position(), VoidHeartSounds.ARC_COLLAR_STRIKE, 0.9F, 0.8F);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, body.getX(), body.getY(0.5), body.getZ(), 20, body.getBbWidth() * 0.5, body.getBbHeight() * 0.4,
                        body.getBbWidth() * 0.5, 0.15);
            }
            return;
        }
        for (var entity : reached)
        {
            if (!struck.add(entity.getId()))
                continue;
            // A Conductor takes the arc into its mast unhurt
            if (entity instanceof Conductor conductor)
            {
                conductor.drink(level);
                continue;
            }
            entity.hurtServer(level, level.damageSources().lightningBolt(), ArcCycle.DAMAGE);
            entity.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ArcCycle.SLOW_TICKS, ArcCycle.SLOW_AMPLIFIER));
            if (entity instanceof Automaton automaton)
                automaton.overload(ArcCycle.OVERLOAD_TICKS);
            sound(level, entity.position(), VoidHeartSounds.ARC_COLLAR_STRIKE, 0.9F, 1);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, entity.getX(), entity.getY(0.5), entity.getZ(), 14, entity.getBbWidth() * 0.5, entity.getBbHeight() * 0.4,
                    entity.getBbWidth() * 0.5, 0.15);
        }
    }

    private void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch)
    {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.BLOCKS, volume, pitch * (0.92F + level.getRandom().nextFloat() * 0.12F));
    }

    private void effects(Level level, Phase phase, boolean alongX, long time)
    {
        var random = level.getRandom();
        if (phase != Phase.CHARGE)
            chargeSeen = -1;
        if (phase == Phase.CHARGE)
        {
            if (chargeSeen < 0)
                chargeSeen = time;
            float charge = Math.min(1, (time - chargeSeen) / (float) ArcCycle.CHARGE_TICKS);
            // Sparks climbing the collars' faces, thicker as the charge runs out
            int sparks = random.nextFloat() < 0.4F + charge ? 1 + (int) (charge * 3) : 0;
            for (int spark = 0; spark < sparks; spark++)
            {
                var face = randomCollarFace(level, alongX);
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, face.x, face.y, face.z, 0, 0.03 + random.nextDouble() * 0.06 + charge * 0.05, 0);
            }
        }
        else if (phase == Phase.ARC)
        {
            var from = from(alongX);
            var line = to(alongX).subtract(from);
            for (int spark = 0; spark < 3; spark++)
            {
                var at = from.add(line.scale(random.nextDouble()));
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + (random.nextDouble() - 0.5) * 0.4, at.z,
                        (random.nextDouble() - 0.5) * 0.3, (random.nextDouble() - 0.3) * 0.2, (random.nextDouble() - 0.5) * 0.3);
            }
        }
    }

    /** A point on the outside of one of the pair's collars, low on the band so its spark can climb it. */
    private Vec3 randomCollarFace(Level level, boolean alongX)
    {
        var random = level.getRandom();
        boolean partner = random.nextBoolean();
        double baseX = worldPosition.getX() + (partner && alongX ? DistrictPos.CELL : 0);
        double baseZ = worldPosition.getZ() + (partner && !alongX ? DistrictPos.CELL : 0);
        int side = random.nextInt(4);
        double along = random.nextDouble() * DaedalusArcs.COLUMN_WIDTH;
        double out = 0.05;
        double x = switch (side)
        {
            case 0 -> baseX - out;
            case 1 -> baseX + DaedalusArcs.COLUMN_WIDTH + out;
            default -> baseX + along;
        };
        double z = switch (side)
        {
            case 2 -> baseZ - out;
            case 3 -> baseZ + DaedalusArcs.COLUMN_WIDTH + out;
            default -> baseZ + along;
        };
        return new Vec3(x, worldPosition.getY() + random.nextDouble() * 0.5, z);
    }

    /** Moves its clock on so the phase starts now: for review. */
    public void skipTo(ServerLevel level, Phase phase)
    {
        shift = shift + cycle.shiftTo(level.getGameTime() + shift, phase);
        setChanged();
    }

    public Phase phase(long gameTime)
    {
        return cycle.phase(gameTime + shift);
    }

    @Override
    protected void saveAdditional(ValueOutput output)
    {
        super.saveAdditional(output);
        output.putLong("shift", shift);
    }

    @Override
    protected void loadAdditional(ValueInput input)
    {
        super.loadAdditional(input);
        shift = input.getLongOr("shift", 0);
    }
}
