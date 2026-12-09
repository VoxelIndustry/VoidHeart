package net.voxelindustry.voidheart.common.content.voidtemple;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.steamlayer.tile.TileBase;
import net.voxelindustry.voidheart.common.content.voidtemple.MasonryPhase.Phase;

/**
 * Follows {@link MasonryPhase}: the server sets the tile's phase as its clock turns, and as it comes back lifts onto it whatever fell into the pit under it,
 * so a tile never shuts anything in. The client hums as it fades and sheds motes as it goes.
 */
public class PhasingVoidstoneTile extends TileBase
{
    /** How far under the tile a creature that fell through is still found and lifted back: the pit a dungeon digs under it. */
    public static final int PIT_DEPTH = 1;

    private final long seed;

    public PhasingVoidstoneTile(BlockPos pos, BlockState state)
    {
        super(VoidTempleContent.PHASING_VOIDSTONE_TILE, pos, state);
        seed = MasonryPhase.seed(pos);
    }

    public long seed()
    {
        return seed;
    }

    void tick(Level level, BlockState state)
    {
        long time = level.getGameTime();
        var phase = MasonryPhase.phase(seed, time);
        if (level.isClientSide())
        {
            effects(level, phase, time);
            return;
        }
        var current = state.getValue(PhasingVoidstoneBlock.PHASE);
        if (current == phase)
            return;
        // Fading collides as solid does, so a tile that skips from gone straight to fading, as one reloading late does, lifts out too
        if (phase == Phase.SOLID || current == Phase.GONE)
            liftOut(level);
        level.setBlock(getBlockPos(), state.setValue(PhasingVoidstoneBlock.PHASE, phase), Block.UPDATE_CLIENTS);
    }

    /**
     * Sets whatever stands in the tile's cell or the pit under it on top of the returning tile.
     */
    private void liftOut(Level level)
    {
        var pos = getBlockPos();
        var pit = new AABB(pos.getX(), pos.getY() - PIT_DEPTH, pos.getZ(), pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1).deflate(0.01, 0, 0.01);
        for (var entity : level.getEntities((Entity) null, pit, entity -> !entity.isSpectator() && !entity.isPassenger()))
        {
            if (entity.getY() < pos.getY() + 1)
                entity.teleportTo(entity.getX(), pos.getY() + 1, entity.getZ());
        }
    }

    private void effects(Level level, Phase phase, long time)
    {
        var pos = getBlockPos();
        var random = level.getRandom();
        double cx = pos.getX() + 0.5, top = pos.getY() + 1.02, cz = pos.getZ() + 0.5;
        boolean fading = phase == Phase.FADING && MasonryPhase.phase(seed, time - 1) != Phase.FADING;
        boolean returning = phase == Phase.SOLID && MasonryPhase.phase(seed, time - 1) == Phase.GONE;
        boolean voices = (fading || returning) && TempleClock.voicesPatch(level, pos);
        if (fading && voices)
            level.playLocalSound(cx, top, cz, VoidTempleSounds.MASONRY_FADE, SoundSource.BLOCKS, 0.8F, 1.3F + random.nextFloat() * 0.2F, false);
        if (returning && voices)
            level.playLocalSound(cx, top, cz, VoidTempleSounds.MASONRY_RETURN, SoundSource.BLOCKS, 0.7F, 1.4F + random.nextFloat() * 0.2F, false);
        if (phase == Phase.FADING && random.nextInt(4) == 0)
            level.addParticle(ParticleTypes.REVERSE_PORTAL, pos.getX() + random.nextDouble(), top, pos.getZ() + random.nextDouble(), 0, 0.03, 0);
        if (phase == Phase.GONE && MasonryPhase.phase(seed, time - 1) == Phase.FADING)
        {
            for (int i = 0; i < 4; i++)
                level.addParticle(ParticleTypes.REVERSE_PORTAL, pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(),
                        0, -0.02, 0);
        }
    }
}
