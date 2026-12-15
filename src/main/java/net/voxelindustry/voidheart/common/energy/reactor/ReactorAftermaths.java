package net.voxelindustry.voidheart.common.energy.reactor;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.trawler.AnchorWaves;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonMobSpawner;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonReinforcements;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Runs the aftermaths of the scars standing in each level, only while their centre is loaded. Suffering disgorges waves of void dungeon mobs that
 * take shape out of sight around the scar ({@link ScarWaves}). Stillness thickens the air: creatures in it move and swing at a quarter, through a
 * modifier taken off once they leave or it ends, and random ticks run at a quarter ({@link #allowsRandomTick}). Fiery throws out green fire
 * ({@link WoundFireBlock}).
 */
public final class ReactorAftermaths
{
    private static final int TICKS     = 10;
    private static final int SPOT_TRIES = 12;

    private static final Identifier STILL_AIR = Identifier.fromNamespaceAndPath(MODID, "still_air");
    private static final List<Holder<Attribute>> SLOWED_ATTRIBUTES = List.of(Attributes.MOVEMENT_SPEED, Attributes.FLYING_SPEED,
            Attributes.ATTACK_SPEED, Attributes.JUMP_STRENGTH);

    /** Creatures slowed by still air, per level, so they are let go when they leave it. */
    private static final Map<ServerLevel, Set<UUID>> SLOWED = new WeakHashMap<>();
    /** Mobs of a wave still to take shape, waiting for a spot no one watches, by scar id. Never saved: a reload loses them. */
    private static final Map<ServerLevel, Map<Integer, List<AnchorWaves.Arrival>>> PENDING = new WeakHashMap<>();

    private ReactorAftermaths()
    {
    }

    public static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.getGameTime() % TICKS == 0)
                tick(level);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server ->
        {
            SLOWED.clear();
            PENDING.clear();
        });
    }

    /**
     * Whether a random tick at pos goes ahead: always, but in still air only one in four.
     */
    public static boolean allowsRandomTick(ServerLevel level, BlockPos pos, RandomSource random)
    {
        if (ReactorScars.standing(level).isEmpty())
            return true;
        return ReactorScars.aftermathAt(level, ReactorEssence.STILLNESS, pos.getX(), pos.getY(), pos.getZ()) == null
               || random.nextFloat() < ReactorBalance.STILL_AIR_PACE;
    }

    private static void tick(ServerLevel level)
    {
        var standing = ReactorScars.standing(level);
        var slowed = SLOWED.computeIfAbsent(level, key -> new HashSet<>());
        if (standing.isEmpty() && slowed.isEmpty())
            return;

        var tick = level.getGameTime();
        var stillNow = new HashSet<UUID>();
        for (var scar : standing)
        {
            if (!scar.aftermathAt(tick) || !level.isLoaded(new BlockPos(scar.x(), scar.y(), scar.z())))
                continue;
            switch (scar.aftermath())
            {
                case STILLNESS -> still(level, scar, tick, stillNow);
                case SUFFERING -> disgorge(level, scar, tick);
                case FIERY -> throwFire(level, scar, tick);
                case null, default ->
                {
                }
            }
        }

        for (var id : slowed)
            if (!stillNow.contains(id) && level.getEntity(id) instanceof LivingEntity living)
                quicken(living);
        slowed.clear();
        slowed.addAll(stillNow);
    }

    private static void still(ServerLevel level, ReactorScar scar, long tick, Set<UUID> stillNow)
    {
        var reach = ReactorBalance.AFTERMATH_RADIUS;
        var box = new AABB(scar.x() - reach, scar.y() - reach, scar.z() - reach, scar.x() + reach + 1, scar.y() + reach + 1, scar.z() + reach + 1);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, box, LivingEntity::isAlive))
        {
            var feet = living.blockPosition();
            if (!scar.aftermathCovers(feet.getX(), feet.getY(), feet.getZ(), tick))
                continue;
            if (living instanceof ServerPlayer player && (player.isSpectator() || player.isCreative()))
                continue;
            slow(living);
            stillNow.add(living.getUUID());
        }
    }

    private static void slow(LivingEntity living)
    {
        for (var attribute : SLOWED_ATTRIBUTES)
        {
            var instance = living.getAttribute(attribute);
            if (instance != null && !instance.hasModifier(STILL_AIR))
                instance.addTransientModifier(new AttributeModifier(STILL_AIR, ReactorBalance.STILL_AIR_PACE - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    private static void quicken(LivingEntity living)
    {
        for (var attribute : SLOWED_ATTRIBUTES)
        {
            var instance = living.getAttribute(attribute);
            if (instance != null)
                instance.removeModifier(STILL_AIR);
        }
    }

    /**
     * Whether a creature is held in still air now, for review.
     */
    public static boolean isStill(LivingEntity living)
    {
        var speed = living.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.hasModifier(STILL_AIR);
    }

    /**
     * Now and then the wound throws green fire onto the ground at random within the aftermath's reach, where it can stand; from there it spreads as
     * fire does. Nothing is thrown while fire ticks are off.
     */
    private static void throwFire(ServerLevel level, ReactorScar scar, long tick)
    {
        if (tick % ReactorBalance.WOUND_FIRE_THROW_TICKS >= TICKS)
            return;
        var fire = (WoundFireBlock) ContravoidReactorContent.WOUND_FIRE;
        var random = level.getRandom();
        for (int i = 0; i < ReactorBalance.WOUND_FIRE_THROWS; i++)
        {
            var angle = random.nextDouble() * Math.PI * 2;
            var distance = Math.sqrt(random.nextDouble()) * ReactorBalance.AFTERMATH_RADIUS;
            int x = scar.x() + (int) Math.round(Math.cos(angle) * distance);
            int z = scar.z() + (int) Math.round(Math.sin(angle) * distance);
            if (!level.isLoaded(new BlockPos(x, scar.y(), z)))
                continue;
            var pos = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z);
            if (!scar.aftermathCovers(pos.getX(), pos.getY(), pos.getZ(), tick) || !level.canSpreadFireAround(pos) || !level.isEmptyBlock(pos))
                continue;
            var state = fire.stateFor(level, pos, 0);
            if (state.canSurvive(level, pos))
                level.setBlockAndUpdate(pos, state);
        }
    }

    private static void disgorge(ServerLevel level, ReactorScar scar, long tick)
    {
        var scars = ReactorScars.get(level);
        var pending = PENDING.computeIfAbsent(level, key -> new HashMap<>());
        int due = ScarWaves.due(scar, tick);
        int sent = scars.wavesSent(scar);
        if (due > sent)
        {
            var random = RandomSource.create(level.getRandom().nextLong());
            var waiting = pending.computeIfAbsent(scar.id(), key -> new ArrayList<>());
            for (int wave = sent; wave < due; wave++)
                waiting.addAll(ScarWaves.compose(scar, random));
            scars.sentWave(scar, due);
        }

        var waiting = pending.get(scar.id());
        if (waiting == null || waiting.isEmpty())
            return;
        var players = level.players().stream().filter(player -> !player.isSpectator()).map(ServerPlayer.class::cast).toList();
        var random = level.getRandom();
        for (var iterator = waiting.iterator(); iterator.hasNext(); )
        {
            var arrival = iterator.next();
            var spot = spotFor(level, scar, arrival, players, random);
            if (spot == null)
                continue;
            DungeonMobSpawner.summon(level, arrival.mob(), arrival.elite(), spot);
            iterator.remove();
        }
    }

    /**
     * A spot a ring's walk from the scar where the mob can stand and no player sees it take shape, or null for now.
     */
    private static BlockPos spotFor(ServerLevel level, ReactorScar scar, AnchorWaves.Arrival arrival, List<ServerPlayer> players, RandomSource random)
    {
        for (int attempt = 0; attempt < SPOT_TRIES; attempt++)
        {
            var angle = random.nextDouble() * Math.PI * 2;
            var distance = ReactorBalance.SCAR_WAVE_NEAR + random.nextDouble() * (ReactorBalance.SCAR_WAVE_FAR - ReactorBalance.SCAR_WAVE_NEAR);
            int x = scar.x() + (int) Math.round(Math.cos(angle) * distance);
            int z = scar.z() + (int) Math.round(Math.sin(angle) * distance);
            for (int dy = 4; dy >= -6; dy--)
            {
                var pos = new BlockPos(x, scar.y() + dy, z);
                if (!level.isPositionEntityTicking(pos) || !DungeonMobSpawner.canStand(level, pos, arrival.mob()))
                    continue;
                if (DungeonReinforcements.isWatched(level, players, pos))
                    break;
                return pos;
            }
        }
        return null;
    }
}
