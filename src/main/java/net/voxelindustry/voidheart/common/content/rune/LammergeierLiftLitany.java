package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * Lammergeier's Lift: Void as a Touch, Deep and Searing. Talons no one sees close on the creature the caster looks at, a ring of the script round it where
 * they grip, and haul it straight up under the shadow of wings on the ground, hold it a moment and let it fall. A boss only takes the talons' grip.
 */
public final class LammergeierLiftLitany implements LitanyCast
{
    public static final LammergeierLiftLitany INSTANCE = new LammergeierLiftLitany();

    // The Touch beside the Void, Deep off the Touch's end and Searing under the Void
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(VOID, 0, 0, 0),
            new Placement(TOUCH, 3, 0, 0),
            new Placement(DEEP, 4, 0, 1),
            new Placement(SEARING, 0, 2, 0)));

    public static final int    COST     = 120;
    public static final int    COOLDOWN = 120;
    public static final double REACH    = 16;
    /** What the talons' grip deals, how high they haul and in how many ticks, and how long they hold there. */
    public static final float  TALONS   = 4;
    public static final double HEIGHT   = 9;
    public static final int    HAULS    = 15;
    public static final int    HOLDS    = 5;
    /** Glyphs in the talons' ring, and the wings' shadow: its half span in blocks and its colour. */
    private static final int   RING     = 10;
    private static final float WINGSPAN = 2.2F;
    private static final int   SHADOW   = 0x0A0610;
    /** How far under it the shadow looks for the floor. */
    private static final int   SHADOW_SCAN = 16;

    private LammergeierLiftLitany()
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

    private static @Nullable LivingEntity prey(ServerLevel level, Player caster)
    {
        var creature = BossLitanies.sight(level, caster, REACH).creature();
        return creature == null || !creature.isAlive() ? null : creature;
    }

    @Override
    public @Nullable String refusal(ServerLevel level, Player caster)
    {
        return prey(level, caster) == null ? "no_prey" : null;
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        var act = BossLitanies.act(level, caster, hand);
        var prey = prey(level, caster);
        if (act == null || prey == null || !act.reaches(prey))
            return;
        ring(level, prey);
        level.playSound(null, prey.getX(), prey.getY(), prey.getZ(), SoundEvents.PHANTOM_FLAP, SoundSource.PLAYERS, 1.2F, 0.6F);
        level.playSound(null, prey.getX(), prey.getY(), prey.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 0.8F, 0.8F);
        if (!act.lands(prey, caster, TALONS) || RuneAct.boss(prey) || !prey.isAlive())
            return;
        LitanyWorks.start(new Lift(level, prey));
    }

    /** The talons' ring of the script round the creature, at its middle. */
    private static void ring(ServerLevel level, LivingEntity prey)
    {
        var center = prey.getBoundingBox().getCenter();
        double radius = prey.getBbWidth() * 0.5 + 0.4;
        var random = level.getRandom();
        for (int i = 0; i < RING; i++)
        {
            double angle = i * Mth.TWO_PI / RING;
            var options = new RuneGlyphParticleOptions(random.nextInt(RuneScript.CHARACTERS), RuneCasting.rgb(VOID), 0.18F, 14,
                    RuneGlyphParticleOptions.FACING_CAMERA);
            level.sendParticles(options, center.x + Math.cos(angle) * radius, center.y, center.z + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
        }
    }

    private static final class Lift implements LitanyWorks.Work
    {
        private final ServerLevel  level;
        private final LivingEntity prey;
        private int                age;
        private boolean            ceiling;

        Lift(ServerLevel level, LivingEntity prey)
        {
            this.level = level;
            this.prey = prey;
        }

        @Override
        public boolean tick()
        {
            if (!prey.isAlive() || prey.isRemoved() || prey.level() != level)
                return false;
            age++;
            if (age > HAULS + HOLDS)
                return false;
            // Straight up, then hanging still: it moves by this before gravity is taken off, so none needs paying back. A ceiling stops the haul, the ground it
            // starts on never does
            if (age > 1 && prey.verticalCollision && !prey.onGround())
                ceiling = true;
            double up = age <= HAULS && !ceiling ? HEIGHT / HAULS : 0;
            prey.setDeltaMovement(0, up, 0);
            prey.fallDistance = 0;
            prey.syncVelocity = true;
            if (age % 2 == 0)
                shadow();
            if (age == HAULS + HOLDS)
                level.playSound(null, prey.getX(), prey.getY(), prey.getZ(), SoundEvents.PHANTOM_SWOOP, SoundSource.PLAYERS, 1, 0.7F);
            return true;
        }

        /** The wings' shadow sweeping on the ground under it: two dark arcs. */
        private void shadow()
        {
            // The floor under it, not the heightmap's top, which a roof or a mod block it skips would put elsewhere
            double ground = Double.NaN;
            var pos = prey.blockPosition().mutable();
            for (int down = 0; down <= SHADOW_SCAN && Double.isNaN(ground); down++, pos.move(0, -1, 0))
            {
                var shape = level.getBlockState(pos).getCollisionShape(level, pos);
                if (!shape.isEmpty() && pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y) <= prey.getY() + 0.5)
                    ground = pos.getY() + shape.max(net.minecraft.core.Direction.Axis.Y);
            }
            if (Double.isNaN(ground))
                return;
            var dust = new DustParticleOptions(SHADOW, 2.5F);
            float spread = Mth.sin(age * 0.6F) * 0.3F + 0.7F;
            for (int i = -4; i <= 4; i++)
            {
                double along = i / 4.0 * WINGSPAN * spread;
                double sweep = Math.abs(i) / 4.0 * 0.6;
                level.sendParticles(dust, prey.getX() + along, ground + 0.1, prey.getZ() + sweep, 1, 0.05, 0, 0.05, 0);
            }
        }
    }
}
