package net.voxelindustry.voidheart.common.content.atelier;

import lombok.Getter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.voxelindustry.steamlayer.tile.TileBase;

/**
 * The master block of a tube door or gate: whether its lattice stands still, opens or closes, and since when. Opened, it clears the doorway
 * once the last tube is home, and takes itself with it.
 */
public class TubeLatticeTile extends TileBase
{
    public enum Motion
    {
        STILL,
        OPENING,
        CLOSING
    }

    private static final float STEAM_SPEED = 0.02F;

    @Getter
    private Motion motion = Motion.STILL;
    @Getter
    private long since;

    public TubeLatticeTile(BlockPos pos, BlockState state)
    {
        super(AtelierContent.TUBE_LATTICE_TILE, pos, state);
    }

    public TubeLattice lattice()
    {
        return ((TubeLatticeBlock) getBlockState().getBlock()).lattice();
    }

    /** @return whether it began to open, standing shut or turning back from where its closing had come to */
    public boolean open(long now)
    {
        if (motion == Motion.OPENING)
            return false;
        long from = motion == Motion.CLOSING ? Math.max(0, lattice().duration() - (now - since)) : 0;
        start(Motion.OPENING, now - from);
        return true;
    }

    void close(long now)
    {
        start(Motion.CLOSING, now);
    }

    /** @return whether an opening lattice turned back to close from where it had come to */
    public boolean shutAgain(long now)
    {
        if (motion != Motion.OPENING)
            return false;
        long opened = Math.min(lattice().duration(), now - since);
        start(Motion.CLOSING, now - (lattice().duration() - opened));
        return true;
    }

    private void start(Motion next, long now)
    {
        motion = next;
        since = now;
        setChanged();
        sync();
    }

    /** Stops it where it stands shut, so an opening it had begun never clears the doorway. */
    void standShut()
    {
        if (motion != Motion.STILL)
            start(Motion.STILL, 0);
    }

    /** @return how far into its motion it is, counted as opening, so a closing lattice counts down */
    public float progress(float ticks)
    {
        return switch (motion)
        {
            case STILL -> 0;
            case OPENING -> ticks;
            case CLOSING -> Math.max(0, lattice().duration() - ticks);
        };
    }

    public static void tick(Level level, BlockPos pos, BlockState state, TubeLatticeTile tile)
    {
        if (!(level instanceof ServerLevel server) || tile.motion == Motion.STILL)
            return;
        var lattice = tile.lattice();
        long age = level.getGameTime() - tile.since;
        if (tile.motion == Motion.OPENING)
        {
            if (age == lattice.clunk())
                tile.clunk(server);
            if (age == lattice.acrossStart() || age == lattice.uprightStart())
                tile.sound(server, SoundEvents.PISTON_CONTRACT, 0.55F);
            if (age == lattice.splitStart())
                tile.sound(server, SoundEvents.VAULT_OPEN_SHUTTER, 0.6F);
            if (age >= lattice.duration())
            {
                tile.sound(server, SoundEvents.IRON_DOOR_OPEN, 0.5F);
                AtelierLattices.remove(level, pos, state);
            }
            return;
        }
        if (age == 0)
            tile.sound(server, SoundEvents.PISTON_EXTEND, 0.6F);
        if (age >= lattice.duration())
        {
            tile.clunk(server);
            tile.motion = Motion.STILL;
            tile.setChanged();
            tile.sync();
        }
    }

    /** The collars lock or unlock: a deep thud, a hiss, and steam from every crossing. */
    private void clunk(ServerLevel level)
    {
        sound(level, SoundEvents.HEAVY_CORE_PLACE, 0.5F);
        sound(level, SoundEvents.FIRE_EXTINGUISH, 0.7F);
        var facing = getBlockState().getValue(TubeLatticeBlock.FACING);
        var lattice = lattice();
        for (int column = 0; column < lattice.width; column++)
        {
            for (int row = 0; row < lattice.height; row++)
            {
                var at = AtelierLattices.world(worldPosition, facing, column + 0.5, row + 0.5, 0.35);
                level.sendParticles(ParticleTypes.CLOUD, at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, STEAM_SPEED);
            }
        }
    }

    private void sound(ServerLevel level, net.minecraft.sounds.SoundEvent sound, float pitch)
    {
        var lattice = lattice();
        var facing = getBlockState().getValue(TubeLatticeBlock.FACING);
        var centre = AtelierLattices.world(worldPosition, facing, lattice.width / 2.0, lattice.height / 2.0, 0);
        level.playSound(null, centre.x, centre.y, centre.z, sound, SoundSource.BLOCKS, 1.5F, pitch);
    }

    @Override
    protected void loadAdditional(ValueInput tag)
    {
        super.loadAdditional(tag);
        motion = Motion.values()[Math.clamp(tag.getIntOr("motion", 0), 0, Motion.values().length - 1)];
        since = tag.getLongOr("since", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput tag)
    {
        tag.putInt("motion", motion.ordinal());
        tag.putLong("since", since);
        super.saveAdditional(tag);
    }
}
