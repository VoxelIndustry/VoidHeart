package net.voxelindustry.voidheart.common.content.atelier.mess;

import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.voxelindustry.voidheart.common.content.underway.security.UnderwayShots;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.world.atelier.AtelierPlan;
import net.voxelindustry.voidheart.mixin.LivingEntityLastHurtAccessor;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.atelier.mess.AtelierBalance.*;

/**
 * One of the hall's rotary guns, which come out of the drum's wall over the star chart while the Kernacian Mess fights: it opens its port, lays a
 * line on the floor through a player, holds it still a moment, then walks its rounds down it and draws back in. Only what stands by the line as a
 * round lands on it is struck, so stepping off it is the way out, and whatever stands between the gun and the line stops its rounds. When and where
 * is {@link GunStrafe}'s. Never saved, nothing strikes it, and it goes back in once the Mess no longer fights.
 */
public class AtelierGun extends Entity
{
    /** Its rounds pass armour but not Protection, nor a raised shield. */
    public static final ResourceKey<DamageType> ROUND = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "atelier_gun"));

    private static final EntityDataAccessor<Vector3fc> DATA_FROM = SynchedEntityData.defineId(AtelierGun.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Vector3fc> DATA_TO = SynchedEntityData.defineId(AtelierGun.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> DATA_DELAY = SynchedEntityData.defineId(AtelierGun.class, EntityDataSerializers.INT);
    /** The age it was called back in at, or -1. */
    private static final EntityDataAccessor<Integer> DATA_CALLED_IN = SynchedEntityData.defineId(AtelierGun.class, EntityDataSerializers.INT);
    /** How large it stands to its model, how far in from its wall it turns once it is out, and how far its muzzle is from there. */
    public static final double SCALE = 1.6, PIVOT = 0.9 * SCALE, BARREL = 1.5 * SCALE;
    /** How near the middle its port is looked for, so that nothing built or hung over the chart is taken for the wall. */
    private static final double LOOKS_FROM = AtelierPlan.ARENA_RADIUS - 6, LOOKS_TO = AtelierPlan.ARENA_RADIUS + 1.5;
    private static final double SEEN_FROM = 96;
    /** How far over the ground a player still counts as jumping rather than flying. */
    private static final double JUMP = 2;

    private @Nullable KernacianMess mess;
    private @Nullable Player target;
    private Vec3 middle = Vec3.ZERO;
    private double turn;

    public AtelierGun(EntityType<? extends AtelierGun> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /**
     * Has a volley come out at players from ports that can see them, each player drawing one before any draws two. Whoever no port sees isn't counted,
     * so a mate under cover takes no gun off those in the open.
     *
     * @param middle the star chart's middle, on its floor
     * @return how many guns came out
     */
    static int volley(ServerLevel level, KernacianMess mess, Vec3 middle, List<Player> players)
    {
        var ports = new ArrayList<Vec3>();
        for (int port = 0; port < GUN_PORTS; port++)
        {
            var at = port(level, mess, middle, port);
            if (at != null)
                ports.add(at);
        }
        var random = level.getRandom();
        Collections.shuffle(ports, new java.util.Random(random.nextLong()));
        var marks = new ArrayList<>(players);
        marks.removeIf(player -> ports.stream().noneMatch(at -> sees(level, mess, muzzle(at, middle, player.position()), player)));
        Collections.shuffle(marks, new java.util.Random(random.nextLong()));
        int out = 0;
        for (int gun = 0; gun < GunStrafe.guns(marks.size()); gun++)
        {
            var mark = marks.get(gun % marks.size());
            var port = ports.stream().filter(at -> sees(level, mess, muzzle(at, middle, mark.position()), mark)).findFirst().orElse(null);
            if (port == null)
                continue;
            ports.remove(port);
            var made = new AtelierGun(VoidHeartEntities.ATELIER_GUN, level);
            made.mess = mess;
            made.target = mark;
            made.middle = middle;
            // The ends are swapped as often as not, so its rounds come from either side
            made.turn = (random.nextDouble() * 2 - 1) * GUN_TURN + (random.nextBoolean() ? 180 : 0);
            made.entityData.set(DATA_DELAY, out * GUN_STAGGER);
            made.setPos(port);
            made.setYRot((float) Math.toDegrees(Math.atan2(-(middle.x - port.x), middle.z - port.z)));
            made.layLine();
            level.addFreshEntity(made);
            out++;
        }
        return out;
    }

    /** @return where a port opens on the drum's wall, on its face, or null where the wall is gone or something stands before it */
    private static @Nullable Vec3 port(ServerLevel level, KernacianMess mess, Vec3 middle, int port)
    {
        double angle = Math.PI * 2 * port / GUN_PORTS;
        var way = new Vec3(Math.cos(angle), 0, Math.sin(angle));
        var from = middle.add(way.scale(LOOKS_FROM)).add(0, GUN_HEIGHT + 0.5, 0);
        var hit = level.clip(new ClipContext(from, from.add(way.scale(LOOKS_TO - LOOKS_FROM)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mess));
        return hit.getType() == HitResult.Type.BLOCK && hit.getLocation().distanceTo(from) > PIVOT + BARREL ? hit.getLocation() : null;
    }

    private static boolean sees(ServerLevel level, KernacianMess mess, Vec3 muzzle, Player player)
    {
        return level.clip(new ClipContext(muzzle, player.getBoundingBox().getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mess)).getType() == HitResult.Type.MISS;
    }

    /** @return where the muzzle of a gun out of its port is as it aims at a spot */
    private static Vec3 muzzle(Vec3 port, Vec3 middle, Vec3 spot)
    {
        var pivot = port.add(new Vec3(middle.x - port.x, 0, middle.z - port.z).normalize().scale(PIVOT));
        return pivot.add(spot.subtract(pivot).normalize().scale(BARREL));
    }

    /**
     * Lays its line through its target as they stand, on the ground under them, or at their feet if they fly. It never lies lower than the chart, so
     * whoever stands in a broken tile's pit is raked over its edge rather than under it.
     */
    private void layLine()
    {
        if (target == null)
            return;
        double[] line = GunStrafe.line(getX() - middle.x, getZ() - middle.z, target.getX() - middle.x, target.getZ() - middle.z, turn, AtelierPlan.ARENA_RADIUS - 0.5);
        float height = (float) Math.max(ground(target), middle.y);
        entityData.set(DATA_FROM, new Vector3f((float) (middle.x + line[0]), height, (float) (middle.z + line[1])));
        entityData.set(DATA_TO, new Vector3f((float) (middle.x + line[2]), height, (float) (middle.z + line[3])));
    }

    /** @return how high the ground is that a player stands on or has jumped from, or their feet with none that near under them */
    private double ground(Player player)
    {
        // Under the whole of them, so whoever stands on a ledge's edge is on it
        var box = player.getBoundingBox();
        double down = Shapes.collide(Direction.Axis.Y, box, level().getBlockCollisions(player, box.expandTowards(0, -JUMP, 0)), -JUMP);
        return down > -JUMP ? player.getY() + down : player.getY();
    }

    /** @return how long it has been coming out, below 0 while it still waits in its wall; once called in it goes on from where it draws back */
    public float age(float partialTicks)
    {
        float age = tickCount - entityData.get(DATA_DELAY) + partialTicks;
        int calledIn = entityData.get(DATA_CALLED_IN);
        if (calledIn < 0)
            return age;
        // As far out as it was when it was called
        double out = GunStrafe.out(calledIn);
        return (float) (GunStrafe.GONE - out * GUN_FOLD + age - calledIn);
    }

    /** @return the age its aim and its barrels are at: its own, or the one it was called in at, as it stops where it was */
    public float workedTo(float age)
    {
        int calledIn = entityData.get(DATA_CALLED_IN);
        return calledIn < 0 ? age : calledIn;
    }

    /** @return whether it fired a round at an age, which one called in before it was through its line didn't */
    public boolean fired(int age)
    {
        return entityData.get(DATA_CALLED_IN) < 0 && GunStrafe.shoots(age);
    }

    /** @return where the line it rakes starts and ends */
    public Vec3 lineFrom()
    {
        return UnderwayShots.vec(entityData.get(DATA_FROM));
    }

    public Vec3 lineTo()
    {
        return UnderwayShots.vec(entityData.get(DATA_TO));
    }

    /** @return where on its line it aims at an age: its start until it fires, then wherever its rounds have walked to */
    public Vec3 aim(float age)
    {
        return lineFrom().lerp(lineTo(), GunStrafe.along(workedTo(age)));
    }

    /** @return the point it turns about once it is so far out of its port, from 0 to 1 */
    public Vec3 pivot(double out)
    {
        double yaw = Math.toRadians(getYRot());
        return position().add(new Vec3(-Math.sin(yaw), 0, Math.cos(yaw)).scale(PIVOT * out - BARREL * (1 - out)));
    }

    public Vec3 muzzle(float age)
    {
        var pivot = pivot(GunStrafe.out(age));
        return pivot.add(aim(age).subtract(pivot).normalize().scale(BARREL));
    }

    /** @return where a round fired at a spot stops: there, or short of it at what stands in between */
    public Vec3 stops(Vec3 muzzle, Vec3 spot)
    {
        // Just short of the floor, which the line lies on
        var hit = level().clip(new ClipContext(muzzle, spot.add(muzzle.subtract(spot).normalize().scale(0.1)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        return hit.getType() == HitResult.Type.MISS ? spot : hit.getLocation();
    }

    /** Has it stop where it is and draw back in. */
    private void callIn()
    {
        if (entityData.get(DATA_CALLED_IN) < 0)
            entityData.set(DATA_CALLED_IN, Math.max(0, tickCount - entityData.get(DATA_DELAY)));
    }

    @Override
    public void tick()
    {
        super.tick();
        int age = (int) age(0);
        if (!(level() instanceof ServerLevel level))
        {
            if (GunStrafe.shoots(age))
            {
                var stop = stops(muzzle(age), aim(age));
                for (int spark = 0; spark < 3; spark++)
                    level().addParticle(ParticleTypes.CRIT, stop.x, stop.y + 0.1, stop.z, (random.nextDouble() - 0.5) * 0.5, 0.25 + random.nextDouble() * 0.3, (random.nextDouble() - 0.5) * 0.5);
                level().addParticle(ParticleTypes.SMOKE, stop.x, stop.y + 0.1, stop.z, 0, 0.04, 0);
            }
            return;
        }
        if (mess == null || mess.isRemoved() || !mess.worksGuns())
        {
            if (mess == null || age < 0)
            {
                discard();
                return;
            }
            callIn();
            age = (int) age(0);
        }
        if (age >= GunStrafe.GONE)
        {
            discard();
            return;
        }
        if (age < GunStrafe.LOCKS && target != null && mess != null && mess.valid(target))
            layLine();
        sounds(level, age);
        if (GunStrafe.shoots(age))
            shoot(level, age);
    }

    private void sounds(ServerLevel level, int age)
    {
        // Its first tick is its first age, so one that doesn't wait is never at 0 here
        if (age == 1)
        {
            play(level, SoundEvents.IRON_TRAPDOOR_OPEN, 2, 0.6F);
            play(level, SoundEvents.PISTON_EXTEND, 2, 0.7F);
        }
        // Its barrels spin up, clicking faster and higher until it fires
        else if (age >= GUN_DEPLOY && age < GunStrafe.FIRES && (age - GUN_DEPLOY) % (age < GunStrafe.LOCKS ? 4 : 2) == 0)
            play(level, SoundEvents.COMPARATOR_CLICK, 1.6F, 0.6F + 0.9F * (age - GUN_DEPLOY) / GUN_WARNING);
        else if (age == GunStrafe.FOLDS)
        {
            play(level, SoundEvents.PISTON_CONTRACT, 2, 0.7F);
            play(level, SoundEvents.FIRE_EXTINGUISH, 0.8F, 1.4F);
        }
    }

    private void play(ServerLevel level, SoundEvent sound, float volume, float pitch)
    {
        level.playSound(null, getX(), getY(), getZ(), sound, SoundSource.HOSTILE, volume, pitch);
    }

    private void shoot(ServerLevel level, int age)
    {
        var muzzle = muzzle(age);
        var spot = aim(age);
        play(level, SoundEvents.FIREWORK_ROCKET_BLAST, 2, 1.1F + random.nextFloat() * 0.15F);
        if (mess == null || stops(muzzle, spot).distanceToSqr(spot) > 0.25)
            return;
        for (var body : UnderwayShots.bodiesIn(level, new AABB(spot, spot).inflate(GUN_HIT_RADIUS + 1, 2.5, GUN_HIT_RADIUS + 1)))
        {
            if (!GunStrafe.strikes(body.getX() - spot.x, body.getZ() - spot.z, body.getY() - spot.y, body.getBbWidth() / 2, body.getBbHeight()))
                continue;
            // A round gives no moment of grace, or being raked would shelter a body from the Mess's bolt and beam and from the steam
            var last = (LivingEntityLastHurtAccessor) body;
            int grace = body.damageCooldownTime;
            float worst = last.voidheart$getLastHurt();
            UnderwayShots.strike(level, mess, this, body, ROUND, GUN_DAMAGE);
            body.damageCooldownTime = grace;
            last.voidheart$setLastHurt(worst);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_FROM, new Vector3f());
        builder.define(DATA_TO, new Vector3f());
        builder.define(DATA_DELAY, 0);
        builder.define(DATA_CALLED_IN, -1);
    }

    /** A client that starts seeing it late starts at its age, so its rounds land where they strike. */
    @Override
    public Packet<ClientGamePacketListener> getAddEntityPacket(ServerEntity serverEntity)
    {
        return new ClientboundAddEntityPacket(this, serverEntity, tickCount);
    }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet)
    {
        super.recreateFromPacket(packet);
        tickCount = packet.getData();
    }

    /** Lit as the hall before its port is, not as the wall it is set in. */
    @Override
    public Vec3 getLightProbePosition(float partialTicks)
    {
        return pivot(1);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance)
    {
        return distance < SEEN_FROM * SEEN_FROM;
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
    public boolean shouldBeSaved()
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
