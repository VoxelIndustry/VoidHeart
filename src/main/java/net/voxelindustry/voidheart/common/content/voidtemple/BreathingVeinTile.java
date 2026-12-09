package net.voxelindustry.voidheart.common.content.voidtemple;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.voidtemple.VeinBreath.Phase;

/**
 * Follows {@link VeinBreath}: while it exhales, lifts whatever stands over this block, a player by their own client and anything else by the server, as a
 * belt carries. The client draws motes in as it inhales and up as it exhales.
 */
public class BreathingVeinTile extends TileBase
{
    private static final int MOTES_EVERY_TICKS = 2;

    private final long seed;

    public BreathingVeinTile(BlockPos pos, BlockState state)
    {
        super(VoidTempleContent.BREATHING_VEIN_TILE, pos, state);
        seed = VeinBreath.seed(pos);
    }

    public long seed()
    {
        return seed;
    }

    /**
     * The column over a vein the breath reaches, from its top up past the height it lifts to.
     */
    public static AABB column(BlockPos pos)
    {
        return new AABB(pos.getX(), pos.getY() + 0.75, pos.getZ(), pos.getX() + 1, pos.getY() + 2 + VeinBreath.LIFT_HEIGHT, pos.getZ() + 1);
    }

    void tick(Level level)
    {
        long time = level.getGameTime();
        var phase = VeinBreath.phase(seed, time);
        if (phase == Phase.EXHALE)
            lift(level);
        if (level.isClientSide())
            effects(level, phase, time);
    }

    private void lift(Level level)
    {
        var pos = getBlockPos();
        double top = pos.getY() + 1;
        for (var entity : level.getEntities((Entity) null, column(pos), entity -> lifts(level, entity)))
        {
            entity.setDeltaMovement(VeinBreath.lifted(entity.getDeltaMovement(), entity.getY() - top));
            entity.resetFallDistance();
        }
    }

    /**
     * Whether this block lifts the creature this tick: only the block under its middle does, so standing across two never lifts it twice, and only the
     * side that moves it.
     */
    private boolean lifts(Level level, Entity entity)
    {
        if (entity.isSpectator() || entity.isPassenger() || entity.noPhysics)
            return false;
        var pos = getBlockPos();
        if (entity.getBlockX() != pos.getX() || entity.getBlockZ() != pos.getZ())
            return false;
        if (entity instanceof Player player)
            return level.isClientSide() && player.isLocalInstanceAuthoritative() && !player.getAbilities().flying;
        return !level.isClientSide();
    }

    private void effects(Level level, Phase phase, long time)
    {
        var pos = getBlockPos();
        var random = level.getRandom();
        double cx = pos.getX() + 0.5, top = pos.getY() + 1.02, cz = pos.getZ() + 0.5;
        boolean voices = (VeinBreath.starts(seed, time, Phase.INHALE) || VeinBreath.starts(seed, time, Phase.EXHALE)) && TempleClock.voicesPatch(level, pos);
        if (VeinBreath.starts(seed, time, Phase.INHALE) && voices)
            level.playLocalSound(cx, top, cz, VoidTempleSounds.VEIN_INHALE, SoundSource.BLOCKS, 0.9F, 0.55F + random.nextFloat() * 0.15F, false);
        if (VeinBreath.starts(seed, time, Phase.EXHALE) && voices)
            level.playLocalSound(cx, top, cz, VoidTempleSounds.VEIN_EXHALE, SoundSource.BLOCKS, 1.0F, 0.5F + random.nextFloat() * 0.15F, false);
        if (time % MOTES_EVERY_TICKS != 0)
            return;
        if (phase == Phase.INHALE)
        {
            // Portal motes start where their motion points and close on the spot they were set at: drawn into the vein
            for (int i = 0; i < 2; i++)
                level.addParticle(ParticleTypes.PORTAL, cx + (random.nextDouble() - 0.5) * 0.6, top, cz + (random.nextDouble() - 0.5) * 0.6,
                        (random.nextDouble() - 0.5) * 3, random.nextDouble() * 2.5, (random.nextDouble() - 0.5) * 3);
        }
        else if (phase == Phase.EXHALE)
        {
            level.addParticle(ParticleTypes.REVERSE_PORTAL, cx + (random.nextDouble() - 0.5) * 0.8, top, cz + (random.nextDouble() - 0.5) * 0.8,
                    0, 0.25 + random.nextDouble() * 0.2, 0);
            if (random.nextInt(3) == 0)
                level.addParticle(ParticleTypes.WHITE_ASH, cx + (random.nextDouble() - 0.5), top + random.nextDouble() * 3, cz + (random.nextDouble() - 0.5),
                        0, 0.2, 0);
        }
        else if (random.nextInt(40) == 0)
            level.addParticle(ParticleTypes.REVERSE_PORTAL, cx + (random.nextDouble() - 0.5) * 0.8, top, cz + (random.nextDouble() - 0.5) * 0.8, 0, 0.02, 0);
    }
}
