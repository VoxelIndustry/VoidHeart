package net.voxelindustry.voidheart.common.content.rune;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import org.jspecify.annotations.Nullable;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.common.content.rune.Glyph.*;

/**
 * The worm's gulp, taught by a breach's worm: Hunger through a Gullet, Deep and Wrung. A maw rises out of the ground round the creature the caster looks at
 * and closes on it. A creature no bigger than a man and not of great strength is swallowed whole, held a few seconds out of the world, then spat out on the
 * ground far off, away from the caster, out of the fight; anything bigger, a boss or a player is only bitten and thrown up. Being swallowed harms nothing,
 * and a creature held when the world closes is spat out as it next loads.
 */
public final class WormsGulpLitany implements LitanyCast
{
    public static final WormsGulpLitany INSTANCE = new WormsGulpLitany();

    // Hunger in the corner, the Gullet beside it, Wrung under the Hunger and the Deep along the foot, all knotted to the Gullet
    public static final Rune ARRANGEMENT = new Rune(SlateSize.GREATER, List.of(
            new Placement(HUNGER, 0, 0, 0),
            new Placement(GULLET, 2, 1, 0),
            new Placement(DEEP, 1, 4, 0),
            new Placement(WRUNG, 0, 2, 1)));

    public static final int    COST     = 140;
    public static final int    COOLDOWN = 200;
    public static final double REACH    = 10;
    /** The bite on what it can't swallow, and how hard that is thrown up. */
    public static final float  BITE_DAMAGE = 5;
    public static final double THROW_UP    = 0.9;
    /** The biggest it swallows: as wide and as tall, and as much health at most. */
    public static final float  SWALLOWS_WIDTH  = 1.0F;
    public static final float  SWALLOWS_HEIGHT = 2.2F;
    public static final float  SWALLOWS_HEALTH = 60;
    /** How long a swallowed creature is held, and how far off it is spat out. */
    public static final int    HOLD_TICKS  = 80;
    public static final double SPIT_NEAR   = 18;
    public static final double SPIT_FAR    = 28;
    private static final int   SPIT_TRIES  = 8;

    /** What a swallowed creature was before it was held, to give it back as it was, and when it is spat out. */
    record Held(long releaseAt, boolean noAi, boolean invisible, boolean invulnerable, boolean noGravity)
    {
        static final Codec<Held> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("release_at").forGetter(Held::releaseAt),
                Codec.BOOL.fieldOf("no_ai").forGetter(Held::noAi),
                Codec.BOOL.fieldOf("invisible").forGetter(Held::invisible),
                Codec.BOOL.fieldOf("invulnerable").forGetter(Held::invulnerable),
                Codec.BOOL.fieldOf("no_gravity").forGetter(Held::noGravity)
        ).apply(instance, Held::new));
    }

    private static AttachmentType<Held> HELD;
    // The creatures held now, in loaded levels
    private static final Set<UUID> HOLDING = new HashSet<>();

    private WormsGulpLitany()
    {
    }

    public static void register()
    {
        HELD = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "gulped"), builder -> builder.persistent(Held.CODEC));
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) ->
        {
            if (entity.hasAttached(HELD))
                HOLDING.add(entity.getUUID());
        });
        ServerTickEvents.END_LEVEL_TICK.register(WormsGulpLitany::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> HOLDING.clear());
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
        return creature == null || !creature.isAlive() || creature.hasAttached(HELD) ? null : creature;
    }

    @Override
    public @Nullable String refusal(ServerLevel level, Player caster)
    {
        var act = BossLitanies.act(level, caster, caster.getUsedItemHand());
        var target = prey(level, caster);
        return target == null || act != null && !act.reaches(target) ? "no_prey" : null;
    }

    @Override
    public void cast(ServerLevel level, Player caster, InteractionHand hand)
    {
        var act = BossLitanies.act(level, caster, hand);
        var target = prey(level, caster);
        if (act == null || target == null)
            return;
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.RAVAGER_ROAR, SoundSource.PLAYERS, 0.7F, 1.4F);
        var ground = new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(target.blockPosition().below()));
        level.sendParticles(ground, target.getX(), target.getY(), target.getZ(), 30, target.getBbWidth() * 0.6, 0.1, target.getBbWidth() * 0.6, 0.15);
        DevouringMaw.open(level, caster, target, prey -> gulp(level, act, caster, prey));
    }

    /**
     * The maw closes: what it can swallow is gone into it, and the rest is bitten and thrown. Tells whether it swallowed.
     */
    static boolean gulp(ServerLevel level, RuneAct act, Player caster, LivingEntity prey)
    {
        // Two maws may close on one creature: the second finds it already gone into the first
        if (prey.hasAttached(HELD) || !act.reaches(prey) || caster.distanceToSqr(prey) > (REACH + 3) * (REACH + 3))
            return false;
        if (swallowable(prey))
        {
            swallow(level, caster, prey);
            return true;
        }
        level.playSound(null, prey.getX(), prey.getY(), prey.getZ(), SoundEvents.PLAYER_ATTACK_CRIT, SoundSource.PLAYERS, 1, 0.5F);
        float lost = act.hurt(prey, caster, BITE_DAMAGE);
        act.devoured(lost);
        if (prey.isAlive())
        {
            prey.push(0, THROW_UP * (1 - prey.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE)), 0);
            prey.needsSync = true;
        }
        return false;
    }

    /** What the maw swallows whole: no bigger than a man, of no great strength, never a boss nor a player. */
    static boolean swallowable(LivingEntity prey)
    {
        if (prey instanceof Player || RuneAct.boss(prey) || prey.isPassenger() || prey.isVehicle())
            return false;
        return prey.getBbWidth() <= SWALLOWS_WIDTH && prey.getBbHeight() <= SWALLOWS_HEIGHT && prey.getMaxHealth() <= SWALLOWS_HEALTH;
    }

    /** Takes it out of the world for a while, to be spat out far off. */
    private static void swallow(ServerLevel level, Player caster, LivingEntity prey)
    {
        var center = prey.getBoundingBox().getCenter();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.NETHER_WART_BLOCK.defaultBlockState()), center.x, center.y, center.z,
                24, prey.getBbWidth() * 0.4, prey.getBbHeight() * 0.3, prey.getBbWidth() * 0.4, 0.1);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.PLAYER_BURP, SoundSource.PLAYERS, 1, 0.5F);

        var spot = spitSpot(level, caster, prey);
        boolean noAi = prey instanceof Mob mob && mob.isNoAi();
        prey.setAttached(HELD, new Held(level.getGameTime() + HOLD_TICKS, noAi, prey.isInvisible(), prey.isPermanentlyInvulnerable(), prey.isNoGravity()));
        if (prey instanceof Mob mob)
        {
            mob.setNoAi(true);
            mob.setTarget(null);
        }
        prey.setInvisible(true);
        prey.setPermanentlyInvulnerable(true);
        prey.setNoGravity(true);
        prey.setDeltaMovement(Vec3.ZERO);
        prey.teleportTo(spot.x, spot.y, spot.z);
        HOLDING.add(prey.getUUID());
    }

    /** Somewhere on the ground far off, away from the caster, or failing that where it was. */
    private static Vec3 spitSpot(ServerLevel level, Player caster, LivingEntity prey)
    {
        var away = prey.position().subtract(caster.position()).multiply(1, 0, 1);
        if (away.lengthSqr() < 1e-4)
            away = new Vec3(1, 0, 0);
        double heading = Math.atan2(away.z, away.x);
        var random = level.getRandom();
        for (int i = 0; i < SPIT_TRIES; i++)
        {
            double angle = heading + (random.nextDouble() - 0.5) * Math.PI * 0.8;
            double distance = SPIT_NEAR + random.nextDouble() * (SPIT_FAR - SPIT_NEAR);
            double x = prey.getX() + Math.cos(angle) * distance, z = prey.getZ() + Math.sin(angle) * distance;
            var column = BlockPos.containing(x, prey.getY(), z);
            if (!level.isLoaded(column))
                continue;
            int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ());
            // Not up in the open sky of the void, nor far above or below where it stood
            if (top <= level.getMinY() || Math.abs(top - prey.getY()) > 24)
                continue;
            // The heightmap passes through blocks missing from the motion tag, as many of the mod's are: never spit it inside one
            var standing = new BlockPos.MutableBlockPos(column.getX(), top, column.getZ());
            for (int up = 0; up < 8 && !level.getBlockState(standing).getCollisionShape(level, standing).isEmpty(); up++)
                standing.move(0, 1, 0);
            // Its whole body must fit there, not only its feet
            var box = prey.getBoundingBox().move(x - prey.getX(), standing.getY() - prey.getY(), z - prey.getZ());
            if (!level.noCollision(prey, box))
                continue;
            return new Vec3(x, standing.getY(), z);
        }
        return prey.position();
    }

    private static void tick(ServerLevel level)
    {
        if (HOLDING.isEmpty() || level.getGameTime() % 5 != 0)
            return;
        HOLDING.removeIf(id ->
        {
            var entity = level.getEntity(id);
            if (!(entity instanceof LivingEntity prey))
                return false;
            var held = prey.getAttached(HELD);
            if (held == null)
                return true;
            if (level.getGameTime() < held.releaseAt() && held.releaseAt() - level.getGameTime() <= HOLD_TICKS)
                return false;
            spit(level, prey, held);
            return true;
        });
    }

    /** Gives a held creature back as it was, spat out onto the ground. */
    private static void spit(ServerLevel level, LivingEntity prey, Held held)
    {
        prey.removeAttached(HELD);
        if (prey instanceof Mob mob)
            mob.setNoAi(held.noAi());
        prey.setInvisible(held.invisible());
        prey.setPermanentlyInvulnerable(held.invulnerable());
        prey.setNoGravity(held.noGravity());
        prey.setDeltaMovement(new Vec3(0, 0.45, 0));
        prey.needsSync = true;
        var center = prey.getBoundingBox().getCenter();
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.NETHER_WART_BLOCK.defaultBlockState()), center.x, center.y, center.z,
                30, 0.5, 0.4, 0.5, 0.15);
        level.sendParticles(ParticleTypes.ITEM_SLIME, center.x, center.y, center.z, 20, 0.5, 0.4, 0.5, 0.1);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.LLAMA_SPIT, SoundSource.PLAYERS, 1.5F, 0.5F);
    }

    /** Whether a creature is held in a gulp now. */
    public static boolean isHeld(LivingEntity entity)
    {
        return entity.hasAttached(HELD);
    }
}
