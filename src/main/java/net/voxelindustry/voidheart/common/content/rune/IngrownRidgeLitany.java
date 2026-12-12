package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.daedalus.RidgeRaising;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.daedalus.IngrownRidge;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * Ingrown's Ridge: Suffering as a Beam, Still and Wrung. The floor ripples from the caster's feet toward where they look, then heaves up into the Ingrown's
 * living stone, throwing what stands on the line, and stands a while as cover before it crumbles from its far end back, dropping nothing.
 */
public final class IngrownRidgeLitany implements LitanyCast
{
    public static final IngrownRidgeLitany INSTANCE = new IngrownRidgeLitany();

    // Wrung down the Suffering's side, the beam standing past it and Still under the beam's foot
    //   . S S B .
    //   S S . B .
    //   W . . B .
    //   W W . B .
    //   W . S S S
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(SUFFERING, 0, 0, 0),
            new Placement(BEAM, 3, 0, 1),
            new Placement(STILL, 2, 4, 0),
            new Placement(WRUNG, 0, 2, 1)));

    public static final int    COST         = 120;
    public static final int    COOLDOWN     = 80;
    public static final double REACH        = 16;
    /** Ticks the floor ripples before the stone rises, shorter than the Ingrown's own tell. */
    public static final int    WINDUP       = 8;
    public static final int    RIPPLE_EVERY = 2;
    /** Ticks each block stands after it rises before crumbling, and how far either way of that its crumble wanders, so the ridge falls apart from its end. */
    public static final int    STANDS       = 120;
    public static final int    CRUMBLE_STEP = 2;
    public static final int    MIN_CELLS    = 2;
    public static final float  DAMAGE       = 7;

    private IngrownRidgeLitany()
    {
    }

    @Override
    public int cost(Level level)
    {
        return COST;
    }

    @Override
    public int demand()
    {
        return COST;
    }

    @Override
    public int cooldown()
    {
        return COOLDOWN;
    }

    @Override
    public Rune example()
    {
        return ARRANGEMENT;
    }

    private static List<IngrownRidge.Cell> line(ServerLevel level, Player caster)
    {
        var sight = BossLitanies.sight(level, caster, REACH);
        var toward = sight.creature() != null ? sight.creature().position() : sight.point();
        // Looking straight down, the line still runs the way the caster faces
        if (Math.abs(toward.x - caster.getX()) + Math.abs(toward.z - caster.getZ()) < 0.5)
            toward = caster.position().add(Vec3.directionFromRotation(0, caster.getYRot()).scale(REACH));
        return IngrownRidge.line(caster.getX(), caster.getZ(), caster.getBlockY(), toward.x, toward.z, RidgeRaising.ground(level));
    }

    @Override
    public @Nullable String refusal(ServerLevel level, Player caster)
    {
        return !caster.onGround() || line(level, caster).size() < MIN_CELLS ? "floorless" : null;
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        var act = BossLitanies.act(level, caster, hand);
        var cells = line(level, caster);
        if (act == null || cells.size() < MIN_CELLS)
            return;
        var from = caster.position();
        var last = cells.getLast();
        var toward = new Vec3(last.x() + 0.5, last.y(), last.z() + 0.5);
        var raised = new ArrayList<BlockPos>();
        var ridge = new RidgeRaising(level, cells, from, toward, living -> living != caster && act.reaches(living), (creature, velocity) ->
        {
            act.hurt(creature, caster, DAMAGE);
            creature.setDeltaMovement(velocity[0], velocity[1], velocity[2]);
            creature.syncVelocity = true;
            creature.needsSync = true;
        }, raised::add);
        level.playSound(null, caster.getX(), caster.getY(), caster.getZ(), VoidHeartSounds.INGROWN_GATHER, SoundSource.PLAYERS, 1.2F, 1.2F);
        LitanyWorks.start(new Rising(level, ridge, raised));
    }

    /** The ridge from its tell to its last block crumbling. */
    private static final class Rising implements LitanyWorks.Work
    {
        private final ServerLevel     level;
        private final RidgeRaising    ridge;
        private final List<BlockPos>  raised;
        private int                   ticks;
        private int                   risenAt = -1;

        private Rising(ServerLevel level, RidgeRaising ridge, List<BlockPos> raised)
        {
            this.level = level;
            this.ridge = ridge;
            this.raised = raised;
        }

        @Override
        public boolean tick()
        {
            ticks++;
            if (ticks <= WINDUP)
            {
                if (ticks % RIPPLE_EVERY == 0)
                {
                    ridge.ripple(ticks, WINDUP);
                    motes(ticks);
                }
                return true;
            }
            int landed = ticks - WINDUP - 1;
            if (risenAt < 0)
            {
                if (landed == 0)
                {
                    var first = ridge.cells().getFirst();
                    level.playSound(null, first.x() + 0.5, first.y(), first.z() + 0.5, VoidHeartSounds.INGROWN_SLAM, SoundSource.PLAYERS, 1.4F, 1.1F);
                }
                ridge.land(landed);
                if (ridge.risen(landed))
                    risenAt = ticks;
                return true;
            }
            // The stone raised last, at the far end, is the first to go: block i of n crumbles once the far end has stood its time
            int since = ticks - risenAt - STANDS;
            if (since < 0)
                return true;
            int columns = (raised.size() + IngrownRidge.HEIGHT - 1) / IngrownRidge.HEIGHT;
            int column = columns - 1 - since / CRUMBLE_STEP;
            if (since % CRUMBLE_STEP == 0 && column >= 0)
            {
                for (int up = 0; up < IngrownRidge.HEIGHT; up++)
                {
                    int index = column * IngrownRidge.HEIGHT + up;
                    if (index < raised.size() && level.getBlockState(raised.get(index)).is(VoidHeartBlocks.INGROWN_RIDGE))
                        level.destroyBlock(raised.get(index), false);
                }
            }
            return column > 0;
        }

        /** Suffering's glyphs running along the stirring floor, as far as the ripple has reached. */
        private void motes(int ticks)
        {
            var cells = ridge.cells();
            int reached = Math.max(1, cells.size() * ticks / WINDUP);
            var start = cells.getFirst();
            var end = cells.get(Math.min(reached, cells.size()) - 1);
            BossLitanies.drawLine(level, RuneCasting.rgb(SUFFERING), new Vec3(start.x() + 0.5, start.y() + 0.2, start.z() + 0.5),
                    new Vec3(end.x() + 0.5, end.y() + 0.2, end.z() + 0.5), 0.8, 0.1F, 8);
        }
    }
}
