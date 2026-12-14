package net.voxelindustry.voidheart.common.content.rune;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.mob.VoidFireBeam;
import net.voxelindustry.voidheart.common.content.oil.Elixirs;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;

import java.util.ArrayList;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * Dragoon's Beam: Fiery as a Beam, Searing and Deep. The Kernacian Dragoon's void fire, charged on the staff's head, then held on what the caster looks at. It
 * turns no faster than the Dragoon's own, so a foe running sideways can stay ahead of it, and it burns every creature it crosses but its caster.
 */
public final class DragoonBeamLitany implements LitanyCast
{
    public static final DragoonBeamLitany INSTANCE = new DragoonBeamLitany();

    // The beam along the top with Deep down from its end, the Fiery under the beam and Searing under the Fiery
    //   B B B B D
    //   F F . . D
    //   S F F . D
    //   S S . . D
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(BEAM, 0, 0, 0),
            new Placement(FIERY, 0, 1, 0),
            new Placement(SEARING, 0, 2, 0),
            new Placement(DEEP, 4, 0, 1)));

    public static final int   COST         = 200;
    public static final int   CHARGE_TICKS = 20;
    public static final int   FIRE_TICKS   = 40;
    public static final int   COOLDOWN     = CHARGE_TICKS + FIRE_TICKS + 100;
    // No shorter than a creature's hurt cooldown, or every other hit lands on its grace and does nothing
    public static final int   HIT_INTERVAL = 10;
    public static final float HIT_DAMAGE   = 10 * RuneBalance.CAST_DAMAGE_SCALE;
    public static final int   BURN_SECONDS = 4;
    private static final double HIT_RADIUS = 0.35;
    public static final int     VOID_FIRE  = 0x9B5CF0;

    private static final List<Run> RUNNING = new ArrayList<>();

    private DragoonBeamLitany()
    {
    }

    static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(DragoonBeamLitany::tickServer);
    }

    private static void tickServer(MinecraftServer server)
    {
        // Copied, so a beam cast from inside another's tick waits for the next
        for (var run : List.copyOf(RUNNING))
            if (!run.tick())
                RUNNING.remove(run);
    }

    /** On a server stopping. */
    public static void clear()
    {
        RUNNING.clear();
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
    public Rune example()
    {
        return ARRANGEMENT;
    }

    @Override
    public int cooldown()
    {
        return COOLDOWN;
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        level.playSound(null, caster.getX(), caster.getEyeY(), caster.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 1, 0.6F);
        RUNNING.add(new Run(level, caster));
    }

    /** One beam, ticked by the server until it is over or its caster is gone. */
    private static final class Run
    {
        private final ServerLevel level;
        private final Player      caster;
        private       Vec3        heading;
        private       int         ticks;

        Run(ServerLevel level, Player caster)
        {
            this.level = level;
            this.caster = caster;
            this.heading = caster.getLookAngle();
        }

        /** @return whether it goes on */
        boolean tick()
        {
            if (!caster.isAlive() || caster.isRemoved() || caster.level() != level || ticks >= CHARGE_TICKS + FIRE_TICKS)
                return false;
            ticks++;
            var eye = caster.getEyePosition();
            var head = eye.add(caster.getLookAngle().scale(0.6)).add(0, -0.15, 0);
            // Pressed against a wall, the beam leaves from the wall's face rather than from the head reaching past it
            var wall = level.clip(new ClipContext(eye, head, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
            if (wall.getType() == HitResult.Type.BLOCK)
                head = wall.getLocation().add(eye.subtract(head).normalize().scale(0.05));
            // The Dragoon's own turn, counted from where this beam's charge ends
            heading = VoidFireBeam.aim(heading, caster.getLookAngle(), ticks - CHARGE_TICKS + VoidFireBeam.CHARGE_TICKS);
            if (ticks <= CHARGE_TICKS)
            {
                level.sendParticles(VoidHeart.VOID_FLAME_PARTICLE, head.x, head.y, head.z, 2, 0.1, 0.1, 0.1, 0);
                if (ticks == CHARGE_TICKS)
                    level.playSound(null, head.x, head.y, head.z, SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.2F, 0.5F);
            }
            else
                fire(head);
            return true;
        }

        private void fire(Vec3 head)
        {
            var end = VoidFireBeam.end(level, caster, head, heading);
            // A Stillness ward on the line stops it there and is quenched, as with a plain Beam
            var quench = RuneWard.firstOpposedOn(level, head, end, FIERY);
            if (quench != null)
            {
                end = quench.at();
                quench.ward().quench();
            }
            if (ticks % 2 == 0)
                BossLitanies.drawLine(level, VOID_FIRE, head, end, 1.0, 0.12F, 4);
            var somewhere = head.add(end.subtract(head).scale(level.getRandom().nextDouble()));
            level.sendParticles(VoidHeart.VOID_FLAME_PARTICLE, somewhere.x, somewhere.y, somewhere.z, 1, 0, 0, 0, 0);
            level.sendParticles(VoidHeart.VOID_EMBER_PARTICLE, end.x, end.y, end.z, 3, 0.3, 0.1, 0.3, 0.05);
            if ((ticks - CHARGE_TICKS) % HIT_INTERVAL != 1)
                return;
            // Caused by the caster but not dealt by their hand, so the weapon they hold neither colours nor learns from it
            var source = level.damageSources().source(VoidFireBeam.DAMAGE, null, caster);
            for (var living : level.getEntitiesOfClass(LivingEntity.class, new AABB(head, end).inflate(1), living -> living != caster && living.isAlive() && !living.isSpectator()))
            {
                if (!RuneCasting.crosses(living.getBoundingBox(), HIT_RADIUS, head, end) || !RuneCasting.inSight(level, head, living.getBoundingBox()))
                    continue;
                if (living.hurtServer(level, source, Elixirs.againstVoidFire(living, VoidFireBeam.againstFireProtection(living, HIT_DAMAGE))))
                    living.igniteForSeconds(BURN_SECONDS);
            }
        }
    }
}
