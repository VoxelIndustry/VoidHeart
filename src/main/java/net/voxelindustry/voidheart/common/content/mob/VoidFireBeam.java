package net.voxelindustry.voidheart.common.content.mob;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.content.oil.Elixirs;

import java.util.function.Predicate;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The void fire beam the Kernacian Dragoon pours from its head and the Kernacian Mess from its core: charged, then fired along a line that turns
 * slowly after its target, burning whoever it crosses every few ticks. Cover stops it and it leaves blocks be, but for the Mess, which burns through what is built in its hall. Each shooter keeps its own count
 * of ticks, from 1 as it starts to charge, and says where the beam leaves and which way it points.
 */
public final class VoidFireBeam
{
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "dragoon_beam"));

    public static final int CHARGE_TICKS = 30;
    public static final int FIRE_TICKS = 40;
    public static final int HIT_INTERVAL = 5;
    public static final float HIT_DAMAGE = 14;
    public static final double RANGE = 24;
    // About as fast as a sprinting player circles it from a few blocks away, so running sideways only just stays ahead
    private static final double TURN = Math.toRadians(2.5);
    private static final double HIT_RADIUS = 0.35;
    private static final int BURN_SECONDS = 5;
    // Fire Protection counts double against the beam, as against fire, which the beam isn't tagged as so that Fire Resistance can't stop it
    private static final float FIRE_PROTECTION_PER_LEVEL = 2F / 25;
    private static final float FIRE_PROTECTION_CAP = 0.8F;

    private VoidFireBeam()
    {
    }

    /** @return whether the beam fires, rather than charges, at this tick */
    public static boolean isFiring(int ticks)
    {
        return ticks > CHARGE_TICKS;
    }

    /** @return whether the beam is over by this tick */
    public static boolean isOver(int ticks)
    {
        return ticks > CHARGE_TICKS + FIRE_TICKS;
    }

    /** @return which way the beam points at this tick: straight at its target while charging, then turning after it no faster than it may */
    public static Vec3 aim(Vec3 current, Vec3 wanted, int ticks)
    {
        return aim(current, wanted, ticks, TURN);
    }

    /** As {@link #aim(Vec3, Vec3, int)}, turning at most this many radians a tick once it fires. */
    public static Vec3 aim(Vec3 current, Vec3 wanted, int ticks, double turn)
    {
        if (ticks <= CHARGE_TICKS || current.lengthSqr() < 1e-6)
            return wanted;
        double angle = Math.acos(Mth.clamp(current.dot(wanted), -1, 1));
        if (angle <= turn)
            return wanted;
        return current.lerp(wanted, turn / angle).normalize();
    }

    /** @return where the beam stops: at its full range, or at the first block in its way */
    public static Vec3 end(Level level, Entity shooter, Vec3 from, Vec3 direction)
    {
        return end(level, shooter, from, direction, RANGE);
    }

    /** As {@link #end(Level, Entity, Vec3, Vec3)}, for a shooter whose beam reaches further, from a keep's height. */
    public static Vec3 end(Level level, Entity shooter, Vec3 from, Vec3 direction, double range)
    {
        var end = from.add(direction.scale(range));
        return level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter)).getLocation();
    }

    /** @return whether the beam burns what it crosses at this tick */
    public static boolean burnsAt(int ticks)
    {
        return isFiring(ticks) && (ticks - CHARGE_TICKS) % HIT_INTERVAL == 1;
    }

    /** Burns every player the beam crosses and sets them alight. */
    public static void burn(ServerLevel level, Entity shooter, Vec3 from, Vec3 to, Predicate<Player> canAttack)
    {
        net.voxelindustry.voidheart.common.content.saltpits.FiredampTile.lineThrough(level, from, to);
        for (var player : level.getEntitiesOfClass(Player.class, new AABB(from, to).inflate(1), EntitySelector.NO_CREATIVE_OR_SPECTATOR))
        {
            if (!canAttack.test(player) || player.getBoundingBox().inflate(HIT_RADIUS).clip(from, to).isEmpty())
                continue;
            if (player.hurtServer(level, shooter.damageSources().source(DAMAGE, shooter), Elixirs.againstVoidFire(player, againstFireProtection(player, HIT_DAMAGE))))
                player.igniteForSeconds(BURN_SECONDS);
        }
    }

    /** Burns every creature the beam crosses that it means to, players and others alike, and sets them alight. */
    public static void burnLiving(ServerLevel level, Entity shooter, Vec3 from, Vec3 to, Predicate<LivingEntity> foe)
    {
        net.voxelindustry.voidheart.common.content.saltpits.FiredampTile.lineThrough(level, from, to);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1), EntitySelector.NO_CREATIVE_OR_SPECTATOR))
        {
            if (living == shooter || !foe.test(living) || living.getBoundingBox().inflate(HIT_RADIUS).clip(from, to).isEmpty())
                continue;
            float damage = living instanceof Player player ? Elixirs.againstVoidFire(player, againstFireProtection(player, HIT_DAMAGE))
                    : againstFireProtection(living, HIT_DAMAGE);
            if (living.hurtServer(level, shooter.damageSources().source(DAMAGE, shooter), damage))
                living.igniteForSeconds(BURN_SECONDS);
        }
    }

    public static float againstFireProtection(LivingEntity target, float damage)
    {
        var fireProtection = target.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.FIRE_PROTECTION);
        int levels = 0;
        for (var slot : EquipmentSlot.values())
        {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR)
                levels += EnchantmentHelper.getItemEnchantmentLevel(fireProtection, target.getItemBySlot(slot));
        }
        return damage * (1 - Math.min(FIRE_PROTECTION_CAP, levels * FIRE_PROTECTION_PER_LEVEL));
    }

    /** On the client, while it charges: heat smoke off its source, then void fire licking at it and embers spilling forward. */
    public static void charging(Level level, RandomSource random, Vec3 source, Vec3 forward, int ticks)
    {
        if (ticks % 2 == 0)
            level.addParticle(ParticleTypes.SMOKE, source.x + spread(random, 0.3), source.y + 0.2, source.z + spread(random, 0.3), 0, 0.04, 0);
        if (ticks < 8)
            return;
        level.addParticle(VoidHeart.VOID_FLAME_PARTICLE, source.x + spread(random, 0.15), source.y + spread(random, 0.15), source.z + spread(random, 0.15), 0, 0, 0);
        if (random.nextFloat() < ticks / (float) CHARGE_TICKS)
            level.addParticle(VoidHeart.VOID_EMBER_PARTICLE, source.x, source.y - 0.1, source.z, forward.x * 0.08 + spread(random, 0.05), 0.02,
                    forward.z * 0.08 + spread(random, 0.05));
    }

    /** On the client, while it fires: void fire, embers, smoke and the dust of what it burns where it lands, and smouldering along its length. */
    public static void firing(Level level, RandomSource random, Vec3 from, Vec3 to, int ticks)
    {
        var along = to.subtract(from);
        if (along.lengthSqr() < 1e-4)
            return;
        var direction = along.normalize();
        for (int i = 0; i < 4; i++)
            level.addParticle(VoidHeart.VOID_FLAME_PARTICLE, to.x + spread(random, 0.4), to.y + spread(random, 0.2), to.z + spread(random, 0.4), spread(random, 0.02), 0.02,
                    spread(random, 0.02));
        for (int i = 0; i < 3; i++)
            level.addParticle(VoidHeart.VOID_EMBER_PARTICLE, to.x, to.y + 0.05, to.z, spread(random, 0.3) - direction.x * 0.1, 0.12 + random.nextFloat() * 0.15,
                    spread(random, 0.3) - direction.z * 0.1);
        if (ticks % 3 == 0)
            level.addParticle(ParticleTypes.LARGE_SMOKE, to.x, to.y + 0.2, to.z, 0, 0.05, 0);

        var block = level.getBlockState(BlockPos.containing(to.add(direction.scale(0.1))));
        if (!block.isAir())
        {
            var dust = new BlockParticleOption(ParticleTypes.BLOCK, block);
            for (int i = 0; i < 2; i++)
                level.addParticle(dust, to.x + spread(random, 0.3), to.y + 0.1, to.z + spread(random, 0.3), 0, 0.1, 0);
        }
        var somewhere = from.add(along.scale(random.nextDouble()));
        level.addParticle(VoidHeart.VOID_FLAME_PARTICLE, somewhere.x, somewhere.y, somewhere.z, 0, 0, 0);
    }

    private static double spread(RandomSource random, double amount)
    {
        return (random.nextDouble() - 0.5) * 2 * amount;
    }
}
