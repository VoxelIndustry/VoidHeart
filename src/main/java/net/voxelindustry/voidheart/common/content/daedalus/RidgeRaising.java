package net.voxelindustry.voidheart.common.content.daedalus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.daedalus.IngrownRidge;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * One ridge of living stone rising along an {@link IngrownRidge} line, whoever raised it: the Ingrown's slam or the litany taken from it. It ripples the floor
 * through its tell, then throws what stands over each cell and raises the cell, ending where something set in its way since the line was drawn stops it.
 */
public final class RidgeRaising
{
    private final ServerLevel               level;
    private final Vec3                      from;
    private final Vec3                      toward;
    private final Predicate<LivingEntity>   throwable;
    private final BiConsumer<LivingEntity, double[]> thrower;
    private final Consumer<BlockPos>        raised;
    private final Set<Integer>              thrown = new HashSet<>();
    private List<IngrownRidge.Cell>         cells;

    /**
     * @param throwable which creatures over a rising cell it throws
     * @param thrower   what befalls one it throws, given the velocity {@link IngrownRidge#throwOf} gives it
     * @param raised    told of each block of stone it raises
     */
    public RidgeRaising(ServerLevel level, List<IngrownRidge.Cell> cells, Vec3 from, Vec3 toward, Predicate<LivingEntity> throwable,
                        BiConsumer<LivingEntity, double[]> thrower, Consumer<BlockPos> raised)
    {
        this.level = level;
        this.cells = cells;
        this.from = from;
        this.toward = toward;
        this.throwable = throwable;
        this.thrower = thrower;
        this.raised = raised;
    }

    /** The floor as a ridge sees it: sturdy tops to rise from, and room that is air or as slight as a plant. */
    public static IngrownRidge.Ground ground(ServerLevel level)
    {
        return new IngrownRidge.Ground()
        {
            @Override
            public boolean isFloor(int x, int y, int z)
            {
                var pos = new BlockPos(x, y, z);
                return level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP);
            }

            @Override
            public boolean isOpen(int x, int y, int z)
            {
                var state = level.getBlockState(new BlockPos(x, y, z));
                return state.getFluidState().isEmpty() && (state.isAir() || state.canBeReplaced());
            }
        };
    }

    /** Whether a creature may be thrown at all: alive, not watching from creative or spectating, and not flying. */
    public static boolean canBeThrown(Entity entity)
    {
        return entity.isAlive() && EntitySelector.NO_CREATIVE_OR_SPECTATOR.test(entity) && !(entity instanceof Player player && player.getAbilities().flying);
    }

    public List<IngrownRidge.Cell> cells()
    {
        return cells;
    }

    /**
     * The tell: the floor stirs along the line, further toward its end as it gathers.
     *
     * @param ticks  ticks into the tell
     * @param windup how long the tell lasts
     */
    public void ripple(int ticks, int windup)
    {
        int reached = Math.max(1, cells.size() * ticks / windup);
        for (int index = 0; index < Math.min(reached, cells.size()); index++)
        {
            var cell = cells.get(index);
            var floor = level.getBlockState(new BlockPos(cell.x(), cell.y() - 1, cell.z()));
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, floor), cell.x() + 0.5, cell.y() + 0.05, cell.z() + 0.5, 2, 0.3, 0.02, 0.3, 0.05);
        }
    }

    /**
     * Throws and raises what falls due this many ticks after the ridge began to rise.
     */
    public void land(int landed)
    {
        var ground = ground(level);
        for (int index = 0; index < cells.size(); index++)
        {
            var cell = cells.get(index);
            if (cell.throwAt() != landed && cell.risesAt() != landed)
                continue;
            // A block set in its way since the line was drawn ends the ridge there, as it would have had it stood there then
            if (!IngrownRidge.passes(ground, cell.x(), cell.y(), cell.z()))
            {
                cells = List.copyOf(cells.subList(0, index));
                break;
            }
            if (cell.throwAt() == landed)
                throwOver(cell);
            if (cell.risesAt() == landed)
                rise(cell);
        }
    }

    /** Whether every cell has had its turn. */
    public boolean risen(int landed)
    {
        return landed >= IngrownRidge.duration(cells);
    }

    private void throwOver(IngrownRidge.Cell cell)
    {
        var column = new AABB(cell.x(), cell.y(), cell.z(), cell.x() + 1, cell.y() + IngrownRidge.HEIGHT, cell.z() + 1);
        for (var creature : level.getEntitiesOfClass(LivingEntity.class, column, living -> canBeThrown(living) && throwable.test(living)))
        {
            if (!thrown.add(creature.getId()))
                continue;
            thrower.accept(creature, IngrownRidge.throwOf(from.x, from.z, toward.x, toward.z, creature.getX(), creature.getZ()));
        }
    }

    private void rise(IngrownRidge.Cell cell)
    {
        var ground = ground(level);
        for (int up = 0; up < IngrownRidge.HEIGHT; up++)
        {
            if (!ground.isOpen(cell.x(), cell.y() + up, cell.z()))
                return;
        }
        // A cell someone still stands in stays open, rather than closing over them
        var column = new AABB(cell.x(), cell.y(), cell.z(), cell.x() + 1, cell.y() + IngrownRidge.HEIGHT, cell.z() + 1);
        if (!level.getEntitiesOfClass(LivingEntity.class, column, LivingEntity::isAlive).isEmpty())
            return;

        var ridge = VoidHeartBlocks.INGROWN_RIDGE.defaultBlockState();
        for (int up = 0; up < IngrownRidge.HEIGHT; up++)
        {
            var pos = new BlockPos(cell.x(), cell.y() + up, cell.z());
            level.setBlockAndUpdate(pos, ridge);
            raised.accept(pos);
        }
        // Out of its top, since dust inside the new stone is drawn unlit
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ridge), cell.x() + 0.5, cell.y() + IngrownRidge.HEIGHT + 0.1, cell.z() + 0.5, 10, 0.35, 0.05, 0.35, 0.15);
        level.playSound(null, cell.x() + 0.5, cell.y() + 1, cell.z() + 0.5, VoidHeartSounds.INGROWN_RIDGE_RISE, SoundSource.HOSTILE, 1, 0.85F + level.getRandom().nextFloat() * 0.3F);
    }
}
