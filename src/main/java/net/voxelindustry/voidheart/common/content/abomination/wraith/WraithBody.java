package net.voxelindustry.voidheart.common.content.abomination.wraith;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.mob.WraithStain;
import net.voxelindustry.voidheart.common.content.salt.SaltWard;
import net.voxelindustry.voidheart.common.content.saltpits.SaltPitsContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;

/**
 * What a body on a Wraith frame does out of phase. A blow it sees coming goes through it, then not another for a while. After a foe it lost sight of, its
 * maker or its chime, it goes through the wall between by a stain, as a wraith does, one wall at a time. Pressed against a wall at a sprint by its rider,
 * or by the player looking out of it, it carries them straight through. Salt holds it in phase, and what bars a wraith bars it.
 * <p>
 * A crossing moves it from here rather than from a goal, so nothing that stops a goal leaves it in stone; where it is to come out is saved with it. Its way
 * out shut before it gets there, it goes back the way it came, and with that shut too it comes out at the nearest place with room.
 */
public final class WraithBody
{
    private static final double FARTHEST_RESCUE = 32;
    /** Moved farther than this from its way by something else, it lets the crossing go. */
    private static final double ASTRAY          = 4;
    /** How far round a shut way out it looks for room. */
    private static final int    ROOM_REACH      = 8;
    private static final float  STAIN_LARGEST   = 1.6F;
    private static final int    CRACKLE_REST    = 20;

    private static final float  SLIP_ALPHA      = 0.22F;
    private static final float  CROSS_ALPHA     = 0.32F;
    private static final float  FADE_STEP       = 0.25F;

    /** A crossing under way: held at the start until the stain has spread, then out. */
    private record Way(Vec3 start, Vec3 inside, Vec3 exit, int gather, int emerge, boolean burst, boolean back)
    {
        Vec3 at(int ticks)
        {
            return ticks <= gather ? start.lerp(inside, ticks / (double) gather) : inside.lerp(exit, Math.min(1, (ticks - gather) / (double) emerge));
        }

        int length()
        {
            return gather + emerge;
        }
    }

    private final Abomination body;
    private       int         slipTicks;
    private       int         slipCooldown;
    private       int         crossCooldown;
    private       int         unseen;
    private       int         stranded;
    private       int         pressed;
    private @Nullable Way     way;
    private       int         wayTicks;
    private       Vec3        expected = Vec3.ZERO;
    /** Saved halfway through a wall, where it was to come out. */
    private @Nullable Vec3    wayOut;

    // On a client, how much of it is there to be seen, and how far to its side it has slipped
    private       float       presence  = 1;
    private       float       presenceO = 1;
    private       float       shift;
    private       float       shiftO;
    private       int         side      = 1;

    public WraithBody(Abomination body)
    {
        this.body = body;
    }

    public static boolean isWraith(Abomination body)
    {
        return body.design().form() == FrameForm.WRAITH;
    }

    // On the server ---------------------------------------------------------------------------------------------------

    public void tick(ServerLevel level)
    {
        if (wayOut != null)
        {
            if (!fits(level, body.position(), body.getBbHeight()) && body.position().distanceTo(wayOut) <= FARTHEST_RESCUE)
                body.setPos(roomNear(level, wayOut, body.getBbHeight()));
            wayOut = null;
        }
        if (slipCooldown > 0)
            slipCooldown--;
        if (crossCooldown > 0)
            crossCooldown--;
        if (way != null)
        {
            cross(level, way);
            return;
        }
        if (slipTicks > 0 && --slipTicks == 0)
            body.setPhase(WraithPhase.SOLID);
        if (body.isStunned() || SaltWard.isOn(body))
            return;
        watchMissiles(level);
        if (crossCooldown > 0 || body.isPassenger())
        {
            pressed = 0;
            return;
        }
        var heading = driven();
        if (heading != null)
            press(level, heading);
        else
        {
            pressed = 0;
            lookForAWay(level);
        }
    }

    // Slipping --------------------------------------------------------------------------------------------------------

    /** Whether this blow goes through it, which starts it slipping if it was not already out of phase. */
    public boolean slips(ServerLevel level, DamageSource source, float amount)
    {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return false;
        if (body.phase() != WraithPhase.SOLID)
            return true;
        // Only what somebody deals it, and not what the last blow already shields it from
        if (amount <= 0 || !slipReady() || source.getEntity() == null && source.getDirectEntity() == null || body.damageCooldownTime > 10)
            return false;
        slip(level);
        return true;
    }

    private boolean slipReady()
    {
        return slipCooldown == 0 && body.isAlive() && !body.isStunned() && !SaltWard.isOn(body);
    }

    private void slip(ServerLevel level)
    {
        slipTicks = WraithRules.SLIP_TICKS;
        slipCooldown = WraithRules.SLIP_TICKS + WraithRules.SLIP_COOLDOWN;
        body.setPhase(WraithPhase.SLIPPING);
        body.playSound(VoidHeartSounds.ABOMINATION_WRAITH_SLIP, 1, body.getVoicePitch());
        ink(level, body.position(), 6);
    }

    /** A missile that glances off what it can't hurt would never look as if it went through, so it slips just before one lands. */
    private void watchMissiles(ServerLevel level)
    {
        if (body.phase() != WraithPhase.SOLID || !slipReady())
            return;
        var box = body.getBoundingBox();
        for (var missile : level.getEntitiesOfClass(Projectile.class, box.inflate(WraithRules.MISSILE_WATCH), this::hostile))
        {
            var from = missile.position();
            var ahead = from.add(missile.getDeltaMovement().scale(WraithRules.MISSILE_AHEAD));
            if (box.inflate(0.3).clip(from, ahead).isEmpty())
                continue;
            slip(level);
            return;
        }
    }

    private boolean hostile(Projectile missile)
    {
        return missile.getDeltaMovement().lengthSqr() > 0.01 && missile.getOwner() != body
               && (!(missile.getOwner() instanceof LivingEntity owner) || body.wantsToAttack(owner));
    }

    // Crossing --------------------------------------------------------------------------------------------------------

    /** Goes after what a wall keeps from it: a foe out of its sight, or whoever or wherever it keeps to when no way there is open. */
    private void lookForAWay(ServerLevel level)
    {
        var foe = body.getTarget();
        unseen = foe == null || body.getSensing().hasLineOfSight(foe) ? 0 : unseen + 1;
        if (body.tickCount % WraithRules.LOOK_INTERVAL != 0)
            return;
        if (body.isStaying() || body.isVehicle() || body.isRamming() || body.indweller() != null || body.phase() != WraithPhase.SOLID)
            return;
        Vec3 toward = null;
        if (foe != null)
        {
            if (unseen >= WraithRules.UNSEEN_TICKS)
                toward = foe.getEyePosition();
        }
        else
        {
            toward = keepsFrom();
            stranded = toward == null ? 0 : stranded + 1;
            // A path may be late or change its mind, so it waits to be sure there is none
            if (stranded < 3)
                toward = null;
        }
        if (toward == null)
            return;
        var ground = ground(level, body.getBbHeight());
        var found = WraithRules.crossing(body.position(), body.getEyePosition(), toward, body.getBbWidth(), body.getBbHeight(), ground);
        if (found == null)
            return;
        var salt = SaltWard.wardBelow(level, BlockPos.containing(found.exit()));
        if (salt != null)
        {
            SaltWard.crackle(level, salt);
            crossCooldown = CRACKLE_REST;
            return;
        }
        begin(new Way(body.position(), found.inside(), found.exit(), WraithRules.STAIN_TICKS, WraithRules.EMERGE_TICKS, false, false));
        stain(level, found.mark(), found.face(), WraithRules.STAIN_TICKS, WraithRules.EMERGE_TICKS);
    }

    /** Where it wants to be and finds no path to: by whoever it follows, or at the home it keeps, or null when it needs no wall crossed. */
    private @Nullable Vec3 keepsFrom()
    {
        // A labourer stands still at its chore, with no path though nothing bars its way home
        if (body.labour().working())
            return null;
        var path = body.getNavigation().getPath();
        if (path != null && path.canReach())
            return null;
        if (body.shouldFollowMaker())
        {
            var owner = body.followed();
            return owner == null || body.distanceTo(owner) < AbominationBalance.FOLLOW_START || body.getSensing().hasLineOfSight(owner) ? null
                    : owner.getEyePosition();
        }
        var home = body.roamCenter();
        return home == null || body.position().distanceTo(home) <= AbominationBalance.GUARD_HOME ? null : home.add(0, body.getEyeHeight(), 0);
    }

    /** Where a player drives it at a sprint, along the ground, or null when none does. */
    private @Nullable Vec3 driven()
    {
        if (body.indweller() != null)
        {
            var yaw = body.sprintDriven();
            return yaw == null ? null : Vec3.directionFromRotation(0, yaw);
        }
        return body.getControllingPassenger() instanceof Player rider && rider.isSprinting() ? Vec3.directionFromRotation(0, body.getYRot()) : null;
    }

    private void press(ServerLevel level, Vec3 heading)
    {
        var ahead = body.getBoundingBox().move(heading.scale(WraithRules.PRESS_AHEAD));
        // A step it would walk up is no wall
        if (level.noBlockCollision(body, ahead) || level.noBlockCollision(body, ahead.move(0, body.maxUpStep(), 0)))
        {
            pressed = 0;
            return;
        }
        if (++pressed < WraithRules.PRESS_TICKS)
            return;
        pressed = 0;
        double height = heightRidden();
        var exit = WraithRules.burst(body.position(), heading, body.getBbWidth(), height, body.wingsOpen(), ground(level, height));
        var salt = exit == null ? null : SaltWard.wardBelow(level, BlockPos.containing(exit));
        if (exit == null || salt != null)
        {
            if (salt != null)
                SaltWard.crackle(level, salt);
            crossCooldown = WraithRules.REFUSED_TICKS;
            body.playSound(VoidHeartSounds.ABOMINATION_WRAITH_REFUSED, 0.8F, body.getVoicePitch());
            ink(level, body.position().add(heading.scale(body.getBbWidth() / 2)), 5);
            return;
        }
        int ticks = Math.max(4, Mth.ceil(exit.distanceTo(body.position()) / WraithRules.BURST_SPEED));
        ink(level, body.position(), 16);
        body.playSound(VoidHeartSounds.ABOMINATION_WRAITH_SLIP, 1, body.getVoicePitch() * 0.8F);
        begin(new Way(body.position(), exit, exit, ticks, 1, true, false));
        var face = Direction.getApproximateNearest(heading);
        var mark = exit.subtract(heading.scale(body.getBbWidth() / 2)).add(0, body.getBbHeight() / 2, 0);
        stain(level, mark, face, ticks, 4);
    }

    private void begin(Way begun)
    {
        way = begun;
        wayTicks = 0;
        slipTicks = 0;
        unseen = 0;
        stranded = 0;
        expected = body.position();
        body.getNavigation().stop();
        body.setDeltaMovement(Vec3.ZERO);
        body.setPhase(WraithPhase.CROSSING);
    }

    private void cross(ServerLevel level, Way way)
    {
        if (body.position().distanceTo(expected) > ASTRAY)
        {
            // Carried off by something else, a portal or its maker's call
            end(way);
            return;
        }
        wayTicks++;
        if (wayTicks >= way.gather() && !fits(level, way.exit(), heightRidden()))
        {
            shutIn(level, way);
            return;
        }
        var at = way.at(wayTicks);
        var heading = at.subtract(body.position());
        if (!way.burst() && heading.horizontalDistanceSqr() > 1.0E-4)
        {
            float yaw = (float) (Mth.atan2(heading.z, heading.x) * Mth.RAD_TO_DEG) - 90;
            body.setYRot(yaw);
            body.setYHeadRot(yaw);
            body.setYBodyRot(yaw);
        }
        body.setPos(at);
        body.setDeltaMovement(Vec3.ZERO);
        body.resetFallDistance();
        for (var rider : body.getIndirectPassengers())
            rider.resetFallDistance();
        body.needsSync = true;
        expected = at;
        if (wayTicks == way.gather())
        {
            body.playSound(VoidHeartSounds.WRAITH_EMERGE, 1, body.getVoicePitch());
            ink(level, way.exit(), 18);
        }
        if (wayTicks >= way.length())
            end(way);
    }

    /** Its way out was shut while it was in the stone. */
    private void shutIn(ServerLevel level, Way way)
    {
        body.playSound(VoidHeartSounds.ABOMINATION_WRAITH_REFUSED, 0.8F, body.getVoicePitch());
        if (!way.back())
        {
            int ticks = Math.max(4, Mth.ceil(way.start().distanceTo(body.position()) / WraithRules.BURST_SPEED));
            begin(new Way(body.position(), way.start(), way.start(), ticks, 1, way.burst(), true));
            return;
        }
        body.setPos(roomNear(level, way.exit(), heightRidden()));
        body.needsSync = true;
        end(way);
    }

    private void end(Way ended)
    {
        way = null;
        crossCooldown = ended.burst() ? WraithRules.BURST_COOLDOWN : WraithRules.CROSS_COOLDOWN;
        body.setPhase(WraithPhase.SOLID);
        body.resetFallDistance();
    }

    /** Where it comes out of the wall it is in, for whoever is set down where it is on the way, kept too while it is loaded but hasn't ticked yet. */
    public @Nullable Vec3 exit()
    {
        return way == null ? wayOut : way.exit();
    }

    /** Where someone leaving it inside a wall is set down: where it comes out or, with no room for them there, where it went in. */
    public @Nullable Vec3 exitFor(LivingEntity leaving)
    {
        var exit = exit();
        if (exit == null || way == null)
            return exit;
        var box = leaving.getDimensions(Pose.STANDING).makeBoundingBox(exit).deflate(1.0E-4);
        return leaving.level().noBlockCollision(leaving, box) || !leaving.level().noBlockCollision(leaving, box.move(way.start().subtract(exit))) ? exit : way.start();
    }

    private void stain(ServerLevel level, Vec3 mark, Direction face, int grow, int linger)
    {
        float halfU = Math.min(STAIN_LARGEST, body.getBbWidth() * 0.6F + 0.35F);
        float halfV = face.getAxis().isVertical() ? halfU : Math.min(STAIN_LARGEST, body.getBbHeight() * 0.5F + 0.25F);
        WraithStain.onFace(level, mark, face, halfU, halfV, grow, linger);
    }

    private void ink(ServerLevel level, Vec3 feet, int count)
    {
        double wide = body.getBbWidth() * 0.35;
        level.sendParticles(ParticleTypes.SQUID_INK, feet.x, feet.y + body.getBbHeight() / 2, feet.z, count, wide, body.getBbHeight() * 0.3, wide, 0.02);
    }

    /** How tall it is with whoever rides it. */
    private double heightRidden()
    {
        double top = body.getBoundingBox().maxY;
        for (var rider : body.getIndirectPassengers())
            top = Math.max(top, rider.getBoundingBox().maxY);
        return top - body.getY();
    }

    private boolean fits(Level level, Vec3 feet, double height)
    {
        double half = body.getBbWidth() / 2;
        return level.noBlockCollision(body, new AABB(feet.x - half, feet.y, feet.z - half, feet.x + half, feet.y + height, feet.z + half).deflate(1.0E-4));
    }

    /** This place, or the nearest round it with room for it and something to stand on, past nothing that bars it, or this place still when there is none. */
    private Vec3 roomNear(ServerLevel level, Vec3 wanted, double height)
    {
        if (fits(level, wanted, height))
            return wanted;
        var ground = ground(level, height);
        for (var pos : BlockPos.withinManhattan(BlockPos.containing(wanted), ROOM_REACH))
        {
            var feet = Vec3.atBottomCenterOf(pos);
            if (level.isLoaded(pos) && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty() && fits(level, feet, height)
                && !WraithRules.barred(wanted, feet, body.getBbWidth(), height, ground))
                return feet;
        }
        return wanted;
    }

    private WraithRules.Ground ground(ServerLevel level, double height)
    {
        return new WraithRules.Ground()
        {
            @Override
            public boolean open(BlockPos pos)
            {
                return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
            }

            @Override
            public boolean barred(BlockPos pos)
            {
                if (level.isOutsideBuildHeight(pos) || !level.isLoaded(pos))
                    return true;
                var state = level.getBlockState(pos);
                // Unbreakable too, but only light
                if (state.is(Blocks.LIGHT))
                    return false;
                return state.is(VoidHeartBlocks.POCKET_WALL) || state.is(SaltPitsContent.WRAITH_PROOF) || state.getDestroySpeed(level, pos) < 0;
            }

            @Override
            public boolean fits(Vec3 feet)
            {
                return WraithBody.this.fits(level, feet, height);
            }
        };
    }

    // On a client -----------------------------------------------------------------------------------------------------

    public void clientTick()
    {
        var phase = body.phase();
        presenceO = presence;
        shiftO = shift;
        float wanted = phase == WraithPhase.SOLID ? 1 : phase == WraithPhase.SLIPPING ? SLIP_ALPHA : CROSS_ALPHA;
        presence += Mth.clamp(wanted - presence, -FADE_STEP, FADE_STEP);
        // Under a rider it only fades, or it would slip out from under them
        shift += Mth.clamp((phase == WraithPhase.SLIPPING && !body.isVehicle() ? side : 0) - shift, -FADE_STEP, FADE_STEP);
        if (phase == WraithPhase.SOLID)
            return;
        var random = body.getRandom();
        for (int i = 0; i < 1 + body.design().size().ordinal(); i++)
            if (random.nextInt(2) == 0)
                body.level().addParticle(ParticleTypes.SQUID_INK, body.getRandomX(0.6), body.getY() + random.nextDouble() * body.getBbHeight(), body.getRandomZ(0.6),
                        0, 0.01, 0);
    }

    /** On a client, told as its phase changes. */
    public void phaseSeen(WraithPhase phase)
    {
        if (phase == WraithPhase.SLIPPING)
            side = body.getRandom().nextBoolean() ? 1 : -1;
    }

    /** From 1 when it is wholly there down to the faint shape of it out of phase. */
    public float presence(float partialTick)
    {
        return Mth.lerp(partialTick, presenceO, presence);
    }

    /** How far to its left it has slipped, from -1 to 1. */
    public float shift(float partialTick)
    {
        return Mth.lerp(partialTick, shiftO, shift);
    }

    // Saving ----------------------------------------------------------------------------------------------------------

    public void save(ValueOutput output)
    {
        output.storeNullable("WayOut", Vec3.CODEC, exit());
    }

    public void read(ValueInput input)
    {
        wayOut = input.read("WayOut", Vec3.CODEC).orElse(null);
    }

    /** Keeps every other goal still while it goes through a wall. */
    public static final class Hold extends Goal
    {
        private final Abomination body;

        public Hold(Abomination body)
        {
            this.body = body;
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP));
        }

        @Override
        public boolean canUse()
        {
            return body.phase() == WraithPhase.CROSSING;
        }

        @Override
        public boolean isInterruptable()
        {
            return false;
        }
    }

    /** The body carrying this entity through a wall, or this entity itself when it is one going through. */
    public static @Nullable Abomination crossingUnder(Entity seen)
    {
        return seen.getRootVehicle() instanceof Abomination body && body.phase() == WraithPhase.CROSSING ? body : null;
    }
}
