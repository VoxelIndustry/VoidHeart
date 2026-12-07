package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.core.Direction;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.blight.BlightBalance;
import net.voxelindustry.voidheart.common.content.blight.SpearHole;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A rune's field lingering on the ground: a Ward, acting on everyone inside every pulse until it fades, or the hole a Void Burst opens, pulling everything around
 * inward. Fiery lays embers, Stillness stills the air so projectiles stop, Suffering feeds its carrier from those who die inside, Contravoid lets no effect hold
 * and burns void creatures, Void folds projectiles away and Offering makes a shrine that mends. A field of one element quenches a rune of its opposite that
 * meets it, and both are gone.
 * <p>
 * Its element, radius and whether it is a hole are synced so clients draw its ring of glyphs. Never saved: a field outlives no reload.
 */
public class RuneWard extends Entity
{
    /** How high above its ground a field reaches. */
    static final double         HEIGHT       = 2.5;
    /** The widest a field can be, Deep included, so searches for the fields around a point reach them all. */
    private static final double WIDEST       = RuneBalance.WARD_WIDEST;

    private static final EntityDataAccessor<Integer> ELEMENT  = SynchedEntityData.defineId(RuneWard.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float>   RADIUS   = SynchedEntityData.defineId(RuneWard.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> HOLE     = SynchedEntityData.defineId(RuneWard.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> LIFETIME = SynchedEntityData.defineId(RuneWard.class, EntityDataSerializers.INT);

    private @Nullable RuneAct act;
    /** The creatures whose death inside has already fed a Suffering field. */
    private final Set<Integer> fed = new HashSet<>();

    public RuneWard(EntityType<? extends RuneWard> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    private RuneWard(RuneAct act, Vec3 at, boolean hole)
    {
        this(RuneContent.RUNE_WARD, act.level());
        this.act = act;
        entityData.set(ELEMENT, act.element().ordinal());
        entityData.set(HOLE, hole);
        entityData.set(RADIUS, (float) Math.min(WIDEST, act.tempering().reach(hole ? BlightBalance.HOLE_PULL_RANGE : RuneBalance.WARD_RADIUS)));
        entityData.set(LIFETIME, act.tempering().ticks(hole ? RuneBalance.HOLE_TICKS : RuneBalance.WARD_TICKS));
        setPos(at.x, at.y, at.z);
    }

    /**
     * Lays a field where a Ward lands, or opens a Void Burst's hole. An opposed field already there, or overlapping it, quenches it and is gone with it.
     */
    public static void lay(RuneAct act, Vec3 at, boolean hole)
    {
        var level = act.level();
        var ward = new RuneWard(act, at, hole);
        for (var other : around(level, at, ward.radius() + WIDEST))
        {
            if (!RuneEffects.quenches(act.element(), other.element()))
                continue;
            // Each field stands from half a block under it to HEIGHT over it, as covers() reads it
            if (horizontal(other.position(), at) <= ward.radius() + other.radius() && Math.abs(other.getY() - at.y) <= HEIGHT + 0.5)
            {
                other.quench();
                RuneCasting.puff(level, at);
                return;
            }
        }
        level.addFreshEntity(ward);
        RuneCasting.drawRing(level, act.element(), at, ward.radius());
        level.playSound(null, at.x, at.y, at.z, hole ? SoundEvents.PORTAL_TRIGGER : SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, hole ? 0.3F : 0.8F, 1.6F);
    }

    /**
     * Whether an opposed field covers this point: it is quenched, and whatever came to meet it with it.
     */
    public static boolean quenchAt(ServerLevel level, Vec3 point, Glyph element)
    {
        for (var ward : around(level, point, WIDEST))
            if (RuneEffects.quenches(element, ward.element()) && ward.covers(point))
            {
                ward.quench();
                return true;
            }
        return false;
    }

    /**
     * An opposed field a line runs into, and where along the line it enters it.
     */
    public record Crossing(RuneWard ward, Vec3 at)
    {
    }

    /**
     * The nearest field opposed to this element that the line from one point to the other passes through, and where it enters it, or null.
     */
    public static @Nullable Crossing firstOpposedOn(ServerLevel level, Vec3 from, Vec3 to, Glyph element)
    {
        var line = to.subtract(from);
        RuneWard first = null;
        double firstAt = Double.MAX_VALUE;
        for (var ward : level.getEntitiesOfClass(RuneWard.class, new AABB(from, to).inflate(WIDEST),
                ward -> ward.isAlive() && RuneEffects.quenches(element, ward.element())))
        {
            double at = ward.entry(from, line);
            if (!Double.isNaN(at) && at < firstAt)
            {
                first = ward;
                firstAt = at;
            }
        }
        return first == null ? null : new Crossing(first, from.add(line.scale(firstAt)));
    }

    /**
     * How far along the segment, from 0 to 1, it enters this field's upright cylinder, the same one {@link #covers} reads, or NaN when it misses it. Found
     * exactly, so a line grazing the field's edge is caught.
     */
    private double entry(Vec3 from, Vec3 line)
    {
        double enter = 0;
        double leave = 1;
        double fx = from.x - getX();
        double fz = from.z - getZ();
        double a = line.x * line.x + line.z * line.z;
        double c = fx * fx + fz * fz - radius() * radius();
        if (a < 1.0E-12)
        {
            if (c > 0)
                return Double.NaN;
        }
        else
        {
            double b = 2 * (fx * line.x + fz * line.z);
            double disc = b * b - 4 * a * c;
            if (disc < 0)
                return Double.NaN;
            double root = Math.sqrt(disc);
            enter = Math.max(enter, (-b - root) / (2 * a));
            leave = Math.min(leave, (-b + root) / (2 * a));
        }
        double bottom = getY() - 0.5;
        double top = getY() + HEIGHT;
        if (Math.abs(line.y) < 1.0E-12)
        {
            if (from.y < bottom || from.y > top)
                return Double.NaN;
        }
        else
        {
            double one = (bottom - from.y) / line.y;
            double other = (top - from.y) / line.y;
            enter = Math.max(enter, Math.min(one, other));
            leave = Math.min(leave, Math.max(one, other));
        }
        return enter <= leave ? enter : Double.NaN;
    }

    private static List<RuneWard> around(ServerLevel level, Vec3 point, double reach)
    {
        return level.getEntitiesOfClass(RuneWard.class, AABB.ofSize(point, reach * 2, reach * 2 + HEIGHT * 2, reach * 2), Entity::isAlive);
    }

    private static double horizontal(Vec3 one, Vec3 other)
    {
        return Math.hypot(one.x - other.x, one.z - other.z);
    }

    public boolean covers(Vec3 point)
    {
        return horizontal(position(), point) <= radius() && point.y >= getY() - 0.5 && point.y <= getY() + HEIGHT;
    }

    public void quench()
    {
        if (level() instanceof ServerLevel level)
            RuneCasting.puff(level, position().add(0, 0.3, 0));
        discard();
    }

    public Glyph element()
    {
        var glyphs = Glyph.values();
        return glyphs[Math.floorMod(entityData.get(ELEMENT), glyphs.length)];
    }

    public double radius()
    {
        return entityData.get(RADIUS);
    }

    public boolean hole()
    {
        return entityData.get(HOLE);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(ELEMENT, Glyph.FIERY.ordinal());
        builder.define(RADIUS, (float) RuneBalance.WARD_RADIUS);
        builder.define(HOLE, false);
        builder.define(LIFETIME, RuneBalance.WARD_TICKS);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level() instanceof ServerLevel level)
        {
            if (act == null || tickCount >= entityData.get(LIFETIME))
            {
                discard();
                return;
            }
            if (hole())
                pull(level);
            else
                hold(level);
        }
        else
            draw();
    }

    /**
     * A ward holds its ground: projectiles inside are stopped or folded away, those who die inside feed a Suffering field, and every pulse it acts on those
     * inside.
     */
    private void hold(ServerLevel level)
    {
        var center = position();
        double radius = radius();
        var element = element();
        if ((element == Glyph.STILLNESS || element == Glyph.VOID) && act.tempering().harms())
            for (var projectile : level.getEntitiesOfClass(Projectile.class, getBoundingBox().inflate(radius, HEIGHT, radius), this::coversEntity))
                turn(projectile, element);

        if (element == Glyph.SUFFERING)
            for (var living : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, HEIGHT, radius),
                    living -> living.isDeadOrDying() && coversEntity(living)))
                if (fed.add(living.getId()))
                {
                    act.pourBack(RuneBalance.SUFFERING_DEATH_FEED);
                    RuneCasting.markCreature(level, element, living);
                }

        if (tickCount % RuneBalance.WARD_PULSE != 1)
            return;
        // Only those standing in the field, not one whose head reaches up into it from below
        for (var living : RuneCasting.inside(level, center, radius, HEIGHT))
            if (coversEntity(living) && act.reaches(living))
                RuneCasting.pulse(act, living, this);
    }

    private boolean coversEntity(Entity entity)
    {
        return covers(entity.position());
    }

    /**
     * Still air stops a projectile where it is; a fold turns it back the way it came in.
     */
    private void turn(Projectile projectile, Glyph element)
    {
        if (projectile instanceof RuneBolt bolt && bolt.element() == element)
            return;
        var motion = projectile.getDeltaMovement();
        if (motion.lengthSqr() < 1.0E-4)
            return;
        if (element == Glyph.STILLNESS)
            projectile.setDeltaMovement(Vec3.ZERO);
        else
        {
            var center = position();
            // Come in through the field's top or floor, it is sent back up or down, since turning from its middle only bends what came in through its side
            var before = projectile.oldPosition();
            if (horizontal(before, center) <= radius() && (before.y > getY() + HEIGHT && motion.y < 0 || before.y < getY() - 0.5 && motion.y > 0))
            {
                projectile.setDeltaMovement(motion.x, -motion.y, motion.z);
                projectile.needsSync = true;
                return;
            }
            var outward = new Vec3(projectile.getX() - center.x, 0, projectile.getZ() - center.z);
            if (outward.lengthSqr() < 1.0E-6)
                outward = new Vec3(-motion.x, 0, -motion.z);
            var normal = outward.normalize();
            double into = motion.dot(normal);
            if (into >= 0)
                return;
            projectile.setDeltaMovement(motion.subtract(normal.scale(2 * into)));
        }
        projectile.needsSync = true;
    }

    /**
     * A hole pulls everything around inward, as the thrown spear's does.
     */
    private void pull(ServerLevel level)
    {
        var center = position().add(0, 0.8, 0);
        double reach = radius();
        // Scoured, the hole pulls no one and only cleanses those around it each pulse
        if (!act.tempering().harms())
        {
            if (tickCount % RuneBalance.WARD_PULSE == 1)
                for (var living : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(center, reach * 2, reach * 2, reach * 2), act::reaches))
                    if (center.distanceTo(living.getBoundingBox().getCenter()) <= reach)
                        RuneCasting.pulse(act, living, this);
            return;
        }
        for (var living : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(center, reach * 2, reach * 2, reach * 2),
                act::reaches))
        {
            if (RuneAct.boss(living))
                continue;
            var offset = center.subtract(living.getBoundingBox().getCenter());
            if (offset.length() > reach)
                continue;
            living.setDeltaMovement(SpearHole.pulled(offset, living.getDeltaMovement()));
            living.needsSync = true;
        }
    }

    /**
     * Glyphs light flat round the field's edge and burn out; a hole's light ever nearer its middle.
     */
    private void draw()
    {
        var random = level().getRandom();
        if (random.nextInt(2) != 0)
            return;
        double radius = radius();
        var element = element();
        double angle = random.nextDouble() * Math.PI * 2;
        double at = hole() ? radius * (1 - (tickCount % 20) / 20D) : radius;
        level().addParticle(new RuneGlyphParticleOptions(random.nextInt(RuneScript.CHARACTERS), RuneCasting.rgb(element), 0.18F, 16, Direction.UP.ordinal()),
                getX() + Math.cos(angle) * at, getY() + 0.06, getZ() + Math.sin(angle) * at, 0, 0, 0);
        if (random.nextInt(6) == 0)
            level().addParticle(new RuneGlyphParticleOptions(RuneCasting.character(element), RuneCasting.rgb(element), 0.5F, 24, Direction.UP.ordinal()),
                    getX(), getY() + 0.05, getZ(), 0, 0, 0);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return false;
    }

    @Override
    public boolean isPickable()
    {
        return false;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
    }
}
