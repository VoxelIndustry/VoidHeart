package net.voxelindustry.voidheart.common.content.palatine.footman;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.palatine.wreck.DisruptionFields;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.common.content.palatine.footman.FootmanBalance.*;

/**
 * The Footmen hunting one foe, who fight as one: a few round it, the others waiting behind them to take the place of any that falls, all striking on one
 * beat ({@link FootmanVolley}), their blows landing as a single one as heavy as all of them. One alone keeps its distance. Never saved, it is made anew by
 * whichever of them hunts first.
 */
final class FootmanFight
{
    private static final Map<LivingEntity, FootmanFight> FIGHTS = new WeakHashMap<>();
    private static final int    PLACE_TICKS = 6;
    /** How much nearer another must be to take the place of one already in the ring. */
    private static final double KEEPS_PLACE = 1.5;

    private final FootmanVolley       volley  = new FootmanVolley();
    private final Map<Footman, Vec3>  places  = new IdentityHashMap<>();
    private List<Footman>             ring    = List.of();
    private List<Footman>             raising = List.of();
    private long                      ticked;
    private int                       age, alone;

    private FootmanFight()
    {
    }

    static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(server ->
        {
            // Nobody hunts them any more, and whatever was still raised comes down. Held by its Footmen, a foe would never be let go of otherwise
            FIGHTS.entrySet().removeIf(entry -> entry.getValue().isLeftOff(entry.getKey().level().getGameTime()));
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> FIGHTS.clear());
    }

    /** Whether none of its Footmen has asked after it for a while, which ends it. */
    private boolean isLeftOff(long now)
    {
        boolean leftOff = now - ticked > PLACE_TICKS || now < ticked;
        if (leftOff)
        {
            raising.forEach(Footman::bringDown);
            raising = List.of();
        }
        return leftOff;
    }

    /** The fight against a foe, moved on to this tick by whichever of its Footmen asks first. */
    static FootmanFight of(ServerLevel level, LivingEntity foe)
    {
        var fight = FIGHTS.computeIfAbsent(foe, f -> new FootmanFight());
        long now = level.getGameTime();
        if (fight.ticked != now)
        {
            fight.ticked = now;
            fight.tick(level, foe);
        }
        return fight;
    }

    /** Where one should stand now, or null to go straight for its foe. */
    @Nullable Vec3 place(Footman footman)
    {
        return places.get(footman);
    }

    private void tick(ServerLevel level, LivingEntity foe)
    {
        if (age++ % PLACE_TICKS == 0 || ring.stream().anyMatch(footman -> !footman.isHunting(foe)))
            arrange(level, foe);
        boolean presses = ring.size() > 1 || alone > ALONE_TICKS || ring.stream().anyMatch(footman -> footman.reaches(foe, 0));
        var ready = ring.stream().filter(footman -> footman.isReady() && footman.reaches(foe, 0)).toList();
        switch (volley.tick(presses ? ready.size() : 0, ring.size()))
        {
            case RAISE ->
            {
                raising = ready;
                for (var footman : ready)
                    footman.raise(foe);
                level.playSound(null, foe.blockPosition(), VoidHeartSounds.FOOTMAN_RAISE, SoundSource.HOSTILE, 0.7F + 0.1F * ready.size(), 1);
            }
            case LAND -> land(level, foe);
            case NONE ->
            {
            }
        }
    }

    /** Settles who stands round their foe and where, and where the others wait. */
    private void arrange(ServerLevel level, LivingEntity foe)
    {
        var hunting = new ArrayList<>(level.getEntitiesOfClass(Footman.class, foe.getBoundingBox().inflate(LEASH / 2), footman -> footman.isHunting(foe)));
        var before = ring;
        hunting.sort(Comparator.comparingDouble(footman -> footman.distanceTo(foe) - (before.contains(footman) ? KEEPS_PLACE : 0)));
        long together = hunting.stream().filter(footman -> footman.distanceToSqr(foe) < TOGETHER * TOGETHER).count();
        alone = together > 1 ? 0 : alone + PLACE_TICKS;
        ring = List.copyOf(hunting.subList(0, Math.min(RING, hunting.size())));
        places.clear();
        boolean holdsBack = together <= 1 && alone <= ALONE_TICKS;
        spread(level, foe, ring, holdsBack ? ALONE_OFF : RING_OFF);
        spread(level, foe, hunting.subList(ring.size(), hunting.size()), WAIT_OFF);
    }

    private void spread(ServerLevel level, LivingEntity foe, List<Footman> footmen, double off)
    {
        double[] bearings = footmen.stream().mapToDouble(footman -> Math.atan2(footman.getZ() - foe.getZ(), footman.getX() - foe.getX())).toArray();
        double[] to = FootmanRing.places(bearings);
        for (int n = 0; n < to.length; n++)
        {
            var at = standing(level, foe.position().add(Math.cos(to[n]) * off, 0, Math.sin(to[n]) * off));
            // With no ground there, as on a flight or a bridge, those in the ring come straight on and the others stay where they are
            if (at == null && off > RING_OFF)
                at = footmen.get(n).position();
            if (at != null)
                places.put(footmen.get(n), at);
        }
    }

    /** The ground at a place, within a step or two up or down, or null where nothing could stand. */
    private static @Nullable Vec3 standing(ServerLevel level, Vec3 at)
    {
        for (int step : new int[] { 0, 1, -1, 2, -2 })
        {
            var pos = BlockPos.containing(at.x, at.y + 0.01 + step, at.z);
            if (level.isLoaded(pos) && !level.getBlockState(pos.below()).getCollisionShape(level, pos.below()).isEmpty()
                    && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty() && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty())
                return new Vec3(at.x, pos.getY(), at.z);
        }
        return null;
    }

    /** All that are still up and still reach come down at once. A shield only stops those it faces. */
    private void land(ServerLevel level, LivingEntity foe)
    {
        var landing = raising.stream().filter(footman -> footman.isHunting(foe) && footman.isRaised()).toList();
        raising = List.of();
        landing.forEach(Footman::bringDown);
        // Whoever slipped into a disruption field meanwhile is out of their reach
        if (DisruptionFields.shelters(foe))
            return;
        var struck = landing.stream().filter(footman -> footman.reaches(foe, REACH_LEEWAY)).toList();
        if (!landing.isEmpty())
            level.playSound(null, foe.blockPosition(), VoidHeartSounds.FOOTMAN_STRIKE, SoundSource.HOSTILE, 0.6F + 0.12F * landing.size(), 1);
        var facing = foe.isBlocking() ? struck.stream().filter(footman -> isFaced(foe, footman)).toList() : List.<Footman>of();
        strike(level, foe, struck.stream().filter(footman -> !facing.contains(footman)).toList());
        strike(level, foe, facing);
    }

    private static boolean isFaced(LivingEntity foe, Footman footman)
    {
        var look = Vec3.directionFromRotation(0, foe.getYHeadRot());
        var to = footman.position().subtract(foe.position());
        return look.x * to.x + look.z * to.z > 0;
    }

    /** One blow, as heavy as those of everyone in it: landing apart, the grace a blow leaves would let all but one of them go by. */
    private static void strike(ServerLevel level, LivingEntity foe, List<Footman> footmen)
    {
        if (footmen.isEmpty() || !foe.isAlive())
            return;
        float damage = 0;
        for (var footman : footmen)
            damage += footman.blow();
        var first = footmen.getFirst();
        var source = first.damageSources().mobAttack(first);
        if (foe.hurtServer(level, source, damage))
            EnchantmentHelper.doPostAttackEffects(level, foe, source);
    }
}
