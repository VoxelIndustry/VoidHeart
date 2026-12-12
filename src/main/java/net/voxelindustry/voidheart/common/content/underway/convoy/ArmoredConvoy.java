package net.voxelindustry.voidheart.common.content.underway.convoy;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import net.voxelindustry.voidheart.common.world.underway.ConvoyHaunt;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.ContravoidField;
import net.voxelindustry.voidheart.common.content.underway.convoy.pylon.ContravoidFields;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;

import static net.voxelindustry.voidheart.common.content.underway.convoy.ConvoyBalance.*;

/**
 * The Armored Convoy: a train of the Underway's fallen, fused with the void and mangled into a many-legged thing of plate and flesh. It forms out of a
 * haunt's walls, hunts whoever is in its haunt and never leaves it, and comes apart into the walls once nobody is left. Nothing harms it: it is only kept
 * from forming, by Contravoid fields. Its head leads and its cars follow the way the head came, by {@link ConvoyTrail}; {@link ConvoyHauntings} forms
 * it, tells it whom to hunt and takes it away.
 */
public class ArmoredConvoy extends VoidMonster
{
    public enum Stage
    {
        ASSEMBLING,
        HUNTING,
        COMING_APART
    }

    private static final EntityDataAccessor<Byte> DATA_STAGE       = SynchedEntityData.defineId(ArmoredConvoy.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Long> DATA_STAGE_START = SynchedEntityData.defineId(ArmoredConvoy.class, EntityDataSerializers.LONG);

    private static final float VOLUME = 3;
    private static final int GRIND_EVERY = 16;
    private static final int PARTS_EVERY = 2;
    private static final int PARTS_REACH = 10;
    private static final double STILL = 1e-3;

    private @Nullable ConvoyHaunt haunt;
    private final ConvoyTrail trail = new ConvoyTrail();
    private final List<ServerPlayer> hunted = new ArrayList<>();
    private int biteCooldown;
    private final ServerBossEvent bossEvent = new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);

    public ArmoredConvoy(EntityType<? extends ArmoredConvoy> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, BITE_DAMAGE, 0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.FOLLOW_RANGE, 64);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_STAGE, (byte) 0);
        builder.define(DATA_STAGE_START, 0L);
    }

    @Override
    protected void registerGoals()
    {
        // It is moved by its haunting alone
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.ARMORED_CONVOY;
    }

    @Override
    protected float getSoundVolume()
    {
        return VOLUME;
    }

    /**
     * Sets it in a haunt, its body lying along the tunnel's middle with its head toward {@code heading} (+1 down the haunt, -1 up it).
     */
    public void form(ConvoyHaunt haunt, double middle, int heading)
    {
        this.haunt = haunt;
        double head = middle + heading * (BODY_LENGTH / 2D - HEAD_HALF);
        var laid = new ArrayList<double[]>();
        for (double back = 0; back <= BODY_LENGTH; back += 1)
            laid.add(haunt.point(head - heading * back));
        trail.lay(laid);
        double[] at = laid.getFirst();
        int[] step = haunt.heading(head);
        float yaw = (float) Math.toDegrees(Math.atan2(-step[0] * heading, step[1] * heading));
        snapTo(at[0], haunt.feetY(), at[1], yaw, 0);
        setYHeadRot(yaw);
        setYBodyRot(yaw);
        stage(Stage.ASSEMBLING);
    }

    public void hunt()
    {
        stage(Stage.HUNTING);
    }

    public void comeApart()
    {
        stage(Stage.COMING_APART);
        setTarget(null);
        level().playSound(null, getX(), getY(), getZ(), VoidHeartSounds.ARMORED_CONVOY_COME_APART, SoundSource.HOSTILE, VOLUME, 0.8F);
    }

    /** The players in its haunt, whom it hunts and shows its bar to. */
    public void huntAmong(Collection<ServerPlayer> players)
    {
        hunted.clear();
        hunted.addAll(players);
        var shown = new HashSet<>(bossEvent.getPlayers());
        for (var player : players)
        {
            if (!shown.remove(player))
                bossEvent.addPlayer(player);
        }
        shown.forEach(bossEvent::removePlayer);
    }

    public Stage stage()
    {
        return Stage.values()[Math.clamp(entityData.get(DATA_STAGE), 0, Stage.values().length - 1)];
    }

    /** @return ticks since its stage began, by the server's clock */
    public long stageAge()
    {
        return level().getGameTime() - entityData.get(DATA_STAGE_START);
    }

    public @Nullable ConvoyHaunt haunt()
    {
        return haunt;
    }

    /** @return where the middle of each of its segments lies, head first, as {x, z, yaw} */
    public double[][] segments()
    {
        var segments = new double[SEGMENTS][];
        for (int i = 0; i < SEGMENTS; i++)
            segments[i] = trail.at(i * SEGMENT_LENGTH, getYRot());
        return segments;
    }

    private void stage(Stage stage)
    {
        entityData.set(DATA_STAGE, (byte) stage.ordinal());
        entityData.set(DATA_STAGE_START, level().getGameTime());
    }

    @Override
    public void tick()
    {
        super.tick();
        if (level().isClientSide())
        {
            trail.advance(getX(), getZ());
            return;
        }
        if (!(level() instanceof ServerLevel server) || haunt == null || !ConvoyHauntings.owns(server, this))
        {
            bossEvent.removeAllPlayers();
            discard();
            return;
        }
        if (stage() != Stage.COMING_APART && inField(ContravoidFields.in(server)))
        {
            ConvoyHauntings.banish(server, this);
            return;
        }
        switch (stage())
        {
            case ASSEMBLING -> tearParts(server, true);
            case HUNTING -> chase(server);
            case COMING_APART -> tearParts(server, false);
        }
    }

    @Override
    public void aiStep()
    {
        // On the server its haunting moves it: no goal, gravity or push takes a hand. The client only follows where it is sent
        if (level().isClientSide())
            super.aiStep();
    }

    @Override
    public void move(MoverType type, Vec3 delta)
    {
        if (type == MoverType.SELF)
            super.move(type, delta);
    }

    /** Plates, rails and ribs tear out of the walls round it and fly into its body, or out of it back into the walls. */
    private void tearParts(ServerLevel level, boolean inward)
    {
        if (tickCount % PARTS_EVERY != 0)
            return;
        var parts = new BlockParticleOption(ParticleTypes.BLOCK, VoidHeartBlocks.UNDERWAY_ARMOUR.defaultBlockState());
        for (var segment : segments())
        {
            double angle = random.nextDouble() * Math.PI * 2;
            double wallX = segment[0] + Math.cos(angle) * PARTS_REACH * 0.5, wallZ = segment[1] + Math.sin(angle) * PARTS_REACH * 0.5;
            double wallY = getY() + random.nextDouble() * HEIGHT * 1.5;
            double toX = segment[0] - wallX, toY = getY() + HEIGHT / 2 - wallY, toZ = segment[1] - wallZ;
            if (inward)
                level.sendParticles(parts, wallX, wallY, wallZ, 0, toX, toY, toZ, 0.15);
            else
                level.sendParticles(parts, segment[0], getY() + HEIGHT / 2, segment[1], 0, -toX, -toY, -toZ, 0.15);
            level.sendParticles(ParticleTypes.SQUID_INK, segment[0], getY() + HEIGHT / 2, segment[1], 2, 1.2, 1, 1.2, 0.02);
        }
    }

    /** Turns slowly toward its quarry, runs on when it faces them and keeps to its haunt; bites what its head reaches, and its cars shove what they pass. */
    private void chase(ServerLevel level)
    {
        var target = quarry();
        setTarget(target);
        if (target != null)
            steerAt(target.getX(), target.getZ());
        if (biteCooldown > 0)
            biteCooldown--;
        if (target != null && biteCooldown == 0 && inBite(target) && doHurtTarget(level, target))
        {
            biteCooldown = BITE_EVERY;
            if (target instanceof ServerPlayer player)
                ConvoyHauntings.recall(player);
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.ARMORED_CONVOY_BITE, SoundSource.HOSTILE, VOLUME, 0.9F + random.nextFloat() * 0.2F);
        }
        if (tickCount % CAR_EVERY == 0)
            shoveWithCars(level);
        if (tickCount % GRIND_EVERY == 0 && getDeltaMovement().horizontalDistanceSqr() > STILL)
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.ARMORED_CONVOY_GRIND, SoundSource.HOSTILE, VOLUME, 0.8F + random.nextFloat() * 0.2F);
    }

    private @Nullable Player quarry()
    {
        Player nearest = null;
        double best = Double.MAX_VALUE;
        for (var player : hunted)
        {
            if (!player.isAlive() || player.level() != level())
                continue;
            double away = distanceToSqr(player);
            if (away < best)
            {
                best = away;
                nearest = player;
            }
        }
        return nearest;
    }

    private void steerAt(double x, double z)
    {
        float wanted = (float) Math.toDegrees(Math.atan2(-(x - getX()), z - getZ()));
        float turn = Mth.clamp(Mth.wrapDegrees(wanted - getYRot()), -TURN_DEGREES, TURN_DEGREES);
        float yaw = getYRot() + turn;
        setYRot(yaw);
        setYHeadRot(yaw);
        setYBodyRot(yaw);

        double facing = Math.cos(Math.toRadians(Mth.wrapDegrees(wanted - yaw)));
        double reach = Math.max(0, Math.hypot(x - getX(), z - getZ()) - WIDTH / 2D - BITE_REACH / 2);
        double speed = Math.min(SPEED * Math.max(0, facing), reach);
        double nextX = getX() - Math.sin(Math.toRadians(yaw)) * speed;
        double nextZ = getZ() + Math.cos(Math.toRadians(yaw)) * speed;
        double[] held = haunt.clamp(nextX, nextZ, HEAD_HALF);
        // A field's edge is a wall to it, kept far enough off that its bite never reaches in
        if (ContravoidField.walls(ContravoidFields.in((ServerLevel) level()), getX(), getZ(), held[0], held[1], getY() + HEIGHT / 2, WALL_MARGIN))
            held = new double[]{getX(), getZ()};
        setDeltaMovement(held[0] - getX(), 0, held[1] - getZ());
        setPos(held[0], haunt.feetY(), held[1]);
        trail.advance(held[0], held[1]);
    }

    /** @return whether a field reaches the middle of any of its segments, which only one rising round it can do */
    private boolean inField(List<ContravoidField> fields)
    {
        if (fields.isEmpty())
            return false;
        for (var segment : segments())
        {
            if (ContravoidField.anyReaches(fields, segment[0], getY() + HEIGHT / 2, segment[1], 0))
                return true;
        }
        return false;
    }

    private boolean inBite(LivingEntity target)
    {
        double snoutX = getX() - Math.sin(Math.toRadians(getYRot())) * WIDTH / 2;
        double snoutZ = getZ() + Math.cos(Math.toRadians(getYRot())) * WIDTH / 2;
        var bite = new AABB(snoutX - BITE_REACH, getY(), snoutZ - BITE_REACH, snoutX + BITE_REACH, getY() + HEIGHT, snoutZ + BITE_REACH);
        return bite.intersects(target.getBoundingBox());
    }

    private void shoveWithCars(ServerLevel level)
    {
        var segments = segments();
        for (int i = 1; i < segments.length; i++)
        {
            double[] car = segments[i];
            double half = WIDTH / 2D;
            var box = new AABB(car[0] - half, getY(), car[1] - half, car[0] + half, getY() + HEIGHT, car[1] + half);
            for (Entity struck : level.getEntities(this, box, entity -> entity instanceof Player player && !player.isSpectator() && !player.isCreative()))
            {
                if (!struck.hurtServer(level, damageSources().mobAttack(this), CAR_DAMAGE))
                    continue;
                double carYaw = Math.toRadians(car[2]);
                double sideX = Math.cos(carYaw), sideZ = Math.sin(carYaw);
                double sign = Math.signum((struck.getX() - car[0]) * sideX + (struck.getZ() - car[1]) * sideZ);
                struck.push(sideX * sign * CAR_SHOVE, 0.1, sideZ * sign * CAR_SHOVE);
                struck.needsSync = true;
                if (struck instanceof ServerPlayer player)
                    ConvoyHauntings.recall(player);
            }
        }
    }

    /** Nothing harms it: blows ring off its plate. */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY))
            return super.hurtServer(level, source, damage);
        var at = source.getSourcePosition() != null ? source.getSourcePosition() : position().add(0, HEIGHT / 2, 0);
        level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.ARMORED_CONVOY_CLANG, SoundSource.HOSTILE, 1, 0.7F + random.nextFloat() * 0.3F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 6, 0.2, 0.2, 0.2, 0.1);
        return false;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    public boolean isPushedByFluid()
    {
        return false;
    }

    @Override
    protected boolean restsUnwatched()
    {
        return false;
    }

    @Override
    public boolean canBeLeashed()
    {
        return false;
    }

    @Override
    public void remove(RemovalReason reason)
    {
        bossEvent.removeAllPlayers();
        super.remove(reason);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player)
    {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }
}
