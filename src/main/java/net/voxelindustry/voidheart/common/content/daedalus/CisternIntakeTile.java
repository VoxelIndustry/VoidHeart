package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.mob.CorruptedBarnacle;
import net.voxelindustry.voidheart.common.content.mob.CorruptedCrab;
import net.voxelindustry.voidheart.common.content.mob.Diver;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartTiles;
import net.voxelindustry.voidheart.common.world.daedalus.IntakeCycle;
import net.voxelindustry.voidheart.common.world.daedalus.IntakeCycle.Phase;

/**
 * Keeps an intake's clock. The server shows its phase on the block, which the client reads, and while it draws each side pulls what it moves: a player
 * by their own client, anything else by the server. Crabs and barnacles belong in the deep and are left alone. The client stirs bubbles off the grate
 * as it warns, and while it draws sends currents down the column and wheels bubbles round under the surface.
 */
public class CisternIntakeTile extends BlockEntity
{
    private static final int THROB_EVERY_TICKS = 30;
    private static final int SURFACE_RECOUNT_TICKS = 100;
    /** How far up the client looks for the surface its swirl turns under. */
    private static final int SURFACE_SEARCH = 12;
    private static final float SWIRL_TURN = 0.35F;

    private final IntakeCycle cycle;
    /** How far its clock was moved on for review. */
    private long shift;

    private boolean settled;
    private int surface = -1;

    public CisternIntakeTile(BlockPos pos, BlockState state)
    {
        super(VoidHeartTiles.CISTERN_INTAKE, pos, state);
        cycle = new IntakeCycle(IntakeCycle.seed(pos.getX(), pos.getY(), pos.getZ()));
    }

    void tick(Level level, BlockState state)
    {
        long time = level.getGameTime();
        Phase phase;
        if (level instanceof ServerLevel server)
        {
            phase = cycle.phase(time + shift);
            var shown = state.getValue(CisternIntakeBlock.PHASE);
            if (phase != shown)
            {
                level.setBlock(worldPosition, state.setValue(CisternIntakeBlock.PHASE, phase), Block.UPDATE_CLIENTS);
                // Fresh from the generator or a long unload, it takes up its phase in silence
                if (settled && phase == Phase.STIR)
                    sound(server, VoidHeartSounds.CISTERN_INTAKE_STIR, 0.9F);
                else if (settled && phase == Phase.DRAW)
                    sound(server, VoidHeartSounds.CISTERN_INTAKE_DRAW, 1);
            }
            else if (phase == Phase.DRAW && time % THROB_EVERY_TICKS == 0)
                sound(server, VoidHeartSounds.CISTERN_INTAKE_THROB, 0.8F);
            settled = true;
        }
        else
        {
            phase = state.getValue(CisternIntakeBlock.PHASE);
            effects(level, phase, time);
        }
        if (phase == Phase.DRAW)
            draw(level);
    }

    /** The water over the grate its draw reaches. */
    public static AABB reach(BlockPos pos)
    {
        double x = pos.getX() + 0.5, z = pos.getZ() + 0.5;
        return new AABB(x - IntakeCycle.REACH, pos.getY() + 0.5, z - IntakeCycle.REACH, x + IntakeCycle.REACH, pos.getY() + 1 + IntakeCycle.DEPTH, z + IntakeCycle.REACH);
    }

    private void draw(Level level)
    {
        double x = worldPosition.getX() + 0.5, top = worldPosition.getY() + 1, z = worldPosition.getZ() + 0.5;
        for (var entity : level.getEntities((Entity) null, reach(worldPosition), entity -> draws(level, entity)))
        {
            var motion = entity.getDeltaMovement();
            var drawn = IntakeCycle.drawn(motion, entity.getX() - x, entity.getY() - top, entity.getZ() - z);
            if (drawn != motion)
                entity.setDeltaMovement(drawn);
        }
    }

    /** Whether the intake pulls on it this tick, on the side that moves it. */
    private static boolean draws(Level level, Entity entity)
    {
        if (entity.isSpectator() || entity.isPassenger() || entity.noPhysics || !entity.isInWater())
            return false;
        if (entity instanceof CorruptedCrab || entity instanceof CorruptedBarnacle || entity instanceof Diver)
            return false;
        if (entity instanceof Player player)
            return level.isClientSide() && player.isLocalInstanceAuthoritative() && !player.getAbilities().flying;
        return !level.isClientSide();
    }

    private void sound(ServerLevel level, SoundEvent sound, float volume)
    {
        level.playSound(null, worldPosition.above(), sound, SoundSource.BLOCKS, volume, 0.85F + level.getRandom().nextFloat() * 0.15F);
    }

    /** The height of the water's top over the grate, looked for now and then since nothing in the pool should change it. */
    private int surface(Level level, long time)
    {
        if (surface < 0 || time % SURFACE_RECOUNT_TICKS == 0)
        {
            var at = worldPosition.mutable();
            int top = worldPosition.getY();
            for (int up = 1; up <= SURFACE_SEARCH; up++)
            {
                if (!level.getFluidState(at.setY(worldPosition.getY() + up)).is(FluidTags.WATER))
                    break;
                top = worldPosition.getY() + up;
            }
            surface = top;
        }
        return surface;
    }

    private void effects(Level level, Phase phase, long time)
    {
        if (phase == Phase.REST)
            return;
        var random = level.getRandom();
        double x = worldPosition.getX() + 0.5, bottom = worldPosition.getY() + 1.05, z = worldPosition.getZ() + 0.5;
        int surface = surface(level, time);
        if (surface <= worldPosition.getY())
            return;
        if (phase == Phase.STIR)
        {
            // Bubbles shaken off the grate, rising faster as the warning runs out
            if (random.nextInt(2) == 0)
                level.addParticle(ParticleTypes.BUBBLE, x + (random.nextDouble() - 0.5) * 0.8, bottom, z + (random.nextDouble() - 0.5) * 0.8,
                        0, 0.1 + random.nextDouble() * 0.2, 0);
            return;
        }
        // Currents running down the column toward the grate
        for (int i = 0; i < 2; i++)
        {
            double angle = random.nextDouble() * Mth.TWO_PI;
            double across = random.nextDouble() * IntakeCycle.REACH * 0.6;
            level.addParticle(ParticleTypes.CURRENT_DOWN, x + Math.cos(angle) * across, bottom + random.nextDouble() * (surface - bottom), z + Math.sin(angle) * across, 0, 0, 0);
        }
        // Wakes wheeling round on the surface, drawn in as they turn, and bubbles under them
        double turn = time * SWIRL_TURN;
        for (int arm = 0; arm < 3; arm++)
        {
            double angle = turn + arm * Mth.TWO_PI / 3 + random.nextDouble() * 0.5;
            double across = 0.6 + random.nextDouble() * (IntakeCycle.REACH - 1);
            double px = x + Math.cos(angle) * across, pz = z + Math.sin(angle) * across;
            double vx = -Math.sin(angle) * 0.12 - Math.cos(angle) * 0.04;
            double vz = Math.cos(angle) * 0.12 - Math.sin(angle) * 0.04;
            level.addParticle(ParticleTypes.FISHING, px, surface + 0.9, pz, vx, 0, vz);
            if (random.nextInt(2) == 0)
                level.addParticle(ParticleTypes.BUBBLE, px, surface + 0.5, pz, vx * 2, -0.1, vz * 2);
        }
        if (random.nextInt(3) == 0)
            level.addParticle(ParticleTypes.BUBBLE_POP, x + (random.nextDouble() - 0.5), surface + 0.9, z + (random.nextDouble() - 0.5), 0, 0, 0);
    }

    /**
     * Moves its clock on so the phase starts now: for review.
     */
    public void skipTo(ServerLevel level, Phase phase)
    {
        shift = (shift + cycle.shiftTo(level.getGameTime() + shift, phase));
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
