package net.voxelindustry.voidheart.common.content.glebe;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.voxelindustry.voidheart.common.content.fight.TerrainFire;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * What a harsh strain's fruit does where it is thrown, to whoever its temper would touch if the thrower had planted it ({@link GlebeTempers#harms}), and
 * never through a wall. A Thorned one's thorns strike each foe round it once, as its thrower's blow. A Snaring one's runners lie on the ground and a
 * Soporific one's spores hang over it a while, each touching as a ripe cell does; neither is saved. A Hungry one lies open as {@link GapingBait}.
 */
public final class FruitBursts
{
    /** The harm of a fruit's thorns, naming who threw it. */
    private static final ResourceKey<DamageType> THORNS = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "glebe_burst"));

    /** How far over and under the runners' ground feet may be to be caught in them, for a step up or down. */
    private static final double RUNNERS_OVER  = 0.6;
    private static final double RUNNERS_UNDER = 1.1;
    /** How far over the ground runners reach out from, so a step doesn't hide a foe from them. */
    private static final double RUNNERS_RISE  = 0.6;

    /** Runners or spores staying where they were let out. */
    private record Patch(FruitTaste taste, Vec3 at, @Nullable UUID thrower, @Nullable Predicate<LivingEntity> touches, long start)
    {
    }

    private static final Map<ResourceKey<Level>, List<Patch>> PATCHES = new HashMap<>();

    private FruitBursts()
    {
    }

    static void register()
    {
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> PATCHES.clear());
    }

    /** Bursts a thrown fruit just out of what it struck, a creature or none. */
    static void burst(ServerLevel level, ThrownGlebeFruit fruit, FruitTaste taste, Vec3 at, @Nullable LivingEntity struck)
    {
        var thrower = fruit.throwerId();
        switch (taste)
        {
            case BARBED ->
            {
                sound(level, at, SoundEvents.SWEET_BERRY_BUSH_BREAK, 0.7F);
                show(level, taste, at);
                double reach = GlebeBalance.FRUIT_THORNS_REACH;
                var source = level.damageSources().source(THORNS, fruit, fruit.getOwner());
                for (var foe : level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(reach), LivingEntity::isAlive))
                {
                    if (foe.getBoundingBox().distanceToSqr(at) <= reach * reach && GlebeTempers.harms(level, thrower, foe) && (foe == struck || clear(level, at, foe)))
                        foe.hurtServer(level, source, GlebeBalance.FRUIT_THORNS);
                }
            }
            case CLINGING ->
            {
                sound(level, at, SoundEvents.CAVE_VINES_PLACE, 0.6F);
                var ground = level.clip(new ClipContext(at, at.add(0, -GlebeBalance.FRUIT_RUNNERS_FALL, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                        CollisionContext.empty()));
                if (ground.getType() != HitResult.Type.MISS)
                    lay(level, taste, ground.getLocation(), thrower);
            }
            case DROWSY ->
            {
                sound(level, at, SoundEvents.PUFFER_FISH_BLOW_OUT, 0.7F);
                lay(level, taste, at, thrower);
            }
            case GAPING ->
            {
                sound(level, at, SoundEvents.SLIME_BLOCK_PLACE, 0.6F);
                GapingBait.lay(level, at, thrower);
            }
            default ->
            {
            }
        }
    }

    private static void lay(ServerLevel level, FruitTaste taste, Vec3 at, @Nullable UUID thrower)
    {
        lay(level, new Patch(taste, at, thrower, null, level.getGameTime()));
    }

    private static void lay(ServerLevel level, Patch patch)
    {
        PATCHES.computeIfAbsent(level.dimension(), any -> new ArrayList<>()).add(patch);
        show(level, patch.taste, patch.at);
    }

    /** Leaves runners on the ground or spores in the air that nobody threw, such as a Changeling sheds, touching only those it picks. */
    public static void shed(ServerLevel level, FruitTaste taste, Vec3 at, Predicate<LivingEntity> touches)
    {
        lay(level, new Patch(taste, at, null, touches, level.getGameTime()));
    }

    private static void show(ServerLevel level, FruitTaste taste, Vec3 at)
    {
        var payload = new FruitBurstPayload(taste, at, level.getRandom().nextInt());
        PlayerLookup.tracking(level, BlockPos.containing(at)).forEach(player -> ServerPlayNetworking.send(player, payload));
    }

    private static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float pitch)
    {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, 1, pitch);
    }

    /** Touches whoever stands in what lies out. */
    static void tick(ServerLevel level)
    {
        var patches = PATCHES.get(level.dimension());
        if (patches == null)
            return;
        long now = level.getGameTime();
        patches.removeIf(patch -> now - patch.start >= GlebeBalance.FRUIT_STAYS_TICKS || now < patch.start);
        if (patches.isEmpty())
        {
            PATCHES.remove(level.dimension());
            return;
        }
        for (var patch : patches)
        {
            if ((now - patch.start) % GlebeBalance.FRUIT_TOUCH_EVERY != 0)
                continue;
            boolean runners = patch.taste == FruitTaste.CLINGING;
            double reach = runners ? GlebeBalance.FRUIT_RUNNERS_REACH : GlebeBalance.FRUIT_SPORES_REACH;
            var from = runners ? patch.at.add(0, RUNNERS_RISE, 0) : patch.at;
            for (var living : level.getEntitiesOfClass(LivingEntity.class, new AABB(patch.at, patch.at).inflate(reach), LivingEntity::isAlive))
            {
                if (patch.touches != null && !patch.touches.test(living))
                    continue;
                var box = living.getBoundingBox();
                if (!(runners ? caught(patch.at, box, reach) : box.distanceToSqr(patch.at) <= reach * reach) || !clear(level, from, living))
                    continue;
                GlebeTempers.lay(level, patch.thrower, new TemperTouch(patch.taste.temper(), true, TerrainFire.shrugsOff(living)), living);
            }
        }
    }

    /** Whether a body's feet are among runners lying round a point of the ground. */
    static boolean caught(Vec3 ground, AABB box, double reach)
    {
        double over = box.minY - ground.y;
        if (over > RUNNERS_OVER || over < -RUNNERS_UNDER)
            return false;
        double x = Math.max(Math.max(box.minX - ground.x, ground.x - box.maxX), 0);
        double z = Math.max(Math.max(box.minZ - ground.z, ground.z - box.maxZ), 0);
        return x * x + z * z <= reach * reach;
    }

    /** Whether no wall stands between a point and a creature's middle or its eyes. */
    private static boolean clear(ServerLevel level, Vec3 from, LivingEntity living)
    {
        return clear(level, from, living.getBoundingBox().getCenter()) || clear(level, from, living.getEyePosition());
    }

    private static boolean clear(ServerLevel level, Vec3 from, Vec3 to)
    {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getType() == HitResult.Type.MISS;
    }
}
