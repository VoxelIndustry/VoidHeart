package net.voxelindustry.voidheart.common.content.rune.face;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.essence.EssenceReceivers;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.IEssenceReceiver;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.RuneAct;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneCasting;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RunePayment;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplex;
import net.voxelindustry.voidheart.common.content.rune.complex.LaidComplexes;
import net.voxelindustry.voidheart.common.content.rune.complex.NodeSquare;
import net.voxelindustry.voidheart.common.curse.Corruption;
import net.voxelindustry.voidheart.common.energy.LeyPower;
import net.voxelindustry.voidheart.common.energy.VoidEnergy;
import net.voxelindustry.voidheart.mixin.ExperienceOrbAccessor;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The game side of runes graved on block faces, each a complex of one rune. Every few ticks each rune in a loaded chunk looks at what stands before it:
 * Tread answers what steps on a floor rune, Approach the nearest creature near it, Gaze a player who holds their look on it, Signal a rising redstone
 * signal on its block. Harm answers a creature hurt near it, from the damage event. A harming rune answers whoever isn't on its owner's side, an Offering
 * answers those who are, and a rune acting on blocks or items answers its owner's side as well. Each answer is paid from the rune's charge and followed by a rest; a rune whose block no longer holds its face is erased.
 * <p>
 * Charge comes from relays, slowly from ley under the rune, from void energy for Void, and from experience orbs drunk in front of it for Offering.
 */
public final class FaceRunes
{
    private static final Map<ResourceKey<Level>, Map<Integer, Watch>> WATCHES = new HashMap<>();

    /** Set while a rune acts, so its own harm never answers a Harm rune. */
    private static boolean acting;

    private FaceRunes()
    {
    }

    private static final class Watch
    {
        long readyAt = Long.MIN_VALUE;
        /** Whether the signal was read once, so one already on when the rune is first watched isn't taken for a rising one. */
        boolean primed;
        boolean signalled;
        /** Whether the signal rose since the rune last looked. */
        boolean rose;
        final Map<UUID, Integer> gazes = new HashMap<>();
        /** Whether the rune could pay when last scanned, unknown until its first scan so a rune found charged on load doesn't wake aloud. */
        @Nullable Boolean awake;
    }

    /** Where a rune lies: its middle on the face, the point half a block out from it, and the room just in front of its faces. */
    record Place(BlockPos block, Direction facing, Vec3 middle, Vec3 out, AABB front)
    {
        static Place of(LaidComplex.Node node)
        {
            var square = NodeSquare.of(node);
            int span = node.span();
            var middle = square.corner().add(square.across().add(square.down()).scale(span / 2.0));
            var facing = square.normal();
            var normal = unit(facing);
            AABB front = null;
            for (var face : node.faces())
            {
                var room = new AABB(face.block().relative(face.facing()));
                front = front == null ? room : front.minmax(room);
            }
            return new Place(node.faces().getFirst().block(), facing, middle, middle.add(normal.scale(0.5)), front);
        }

        Vec3 normal()
        {
            return unit(facing);
        }

        private static Vec3 unit(Direction direction)
        {
            return new Vec3(direction.getStepX(), direction.getStepY(), direction.getStepZ());
        }
    }

    public static void register()
    {
        ServerTickEvents.END_LEVEL_TICK.register(FaceRunes::tick);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(FaceRunes::onDamage);
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) ->
        {
            if (level instanceof ServerLevel server)
                LaidComplexes.get(server).eraseOn(server, pos);
        });
        EssenceReceivers.install(new EssenceReceivers.Unblocked()
        {
            @Override
            public @Nullable IEssenceReceiver at(ServerLevel level, BlockPos pos)
            {
                var laid = LaidComplexes.get(level);
                var runes = new ArrayList<Fed>();
                for (var complex : laid.inFront(pos))
                {
                    var power = laid.power(complex.id());
                    if (power != null)
                        runes.add(new Fed(complex, power));
                }
                return runes.isEmpty() ? null : new Receiver(level, laid, List.copyOf(runes));
            }

            @Override
            public List<BlockPos> within(ServerLevel level, BlockPos origin, int range)
            {
                return LaidComplexes.get(level).frontsWithin(origin, range);
            }
        });
    }

    public static void clear()
    {
        WATCHES.clear();
    }

    private static Watch watch(ServerLevel level, int complex)
    {
        return WATCHES.computeIfAbsent(level.dimension(), key -> new HashMap<>()).computeIfAbsent(complex, key -> new Watch());
    }

    /** A rune on a face is a complex of one rune laid by a player; complexes of several answer as a whole, which is not built yet. */
    private static LaidComplex.@Nullable Node single(LaidComplexes laid, LaidComplex complex)
    {
        return complex.nodes().size() == 1 && laid.power(complex.id()) != null ? complex.nodes().getFirst() : null;
    }

    private static void tick(ServerLevel level)
    {
        // A frozen world holds its runes still too, as it holds every block and creature
        if (!level.tickRateManager().runsNormally())
            return;
        var laid = LaidComplexes.get(level);
        if (laid.isEmpty())
            return;
        long now = level.getGameTime();
        boolean changed = false;
        for (var complex : laid.complexes())
        {
            var node = single(laid, complex);
            if (node == null || !loaded(level, node))
                continue;
            // A signal is watched every tick, so a pulse shorter than a scan still reaches the rune
            if (node.rune().single(GlyphRole.TRIGGER).orElse(null) == Glyph.SIGNAL)
                sampleSignal(level, complex, node);
            if (Math.floorMod(now + complex.id(), RuneBalance.FACE_SCAN_TICKS) != 0)
                continue;
            if (!standing(level, node))
            {
                laid.erase(level, complex.id());
                continue;
            }
            var power = laid.power(complex.id());
            var place = Place.of(node);
            if (Math.floorMod(now + complex.id(), RuneBalance.FACE_REFILL_TICKS) == 0)
                changed |= refill(level, node, power, place);
            changed |= drinkOrbs(level, node, power, place);
            wake(level, complex, node, power, place);
            changed |= look(level, complex, node, power, place, now);
        }
        if (changed)
            laid.powerChanged(level);
        var watches = WATCHES.get(level.dimension());
        if (watches != null && Math.floorMod(now, 200) == 0)
            watches.keySet().removeIf(id -> laid.power(id) == null);
    }

    /** A Greater rune may straddle a chunk edge; reading a face in an unloaded chunk would load it. */
    private static boolean loaded(ServerLevel level, LaidComplex.Node node)
    {
        return node.faces().stream().allMatch(face -> level.isLoaded(face.block()));
    }

    private static boolean standing(ServerLevel level, LaidComplex.Node node)
    {
        for (var face : node.faces())
            if (!level.getBlockState(face.block()).isFaceSturdy(level, face.block(), face.facing()))
                return false;
        return true;
    }

    /**
     * Looks at what stands before the rune and answers its trigger when something does. Signal and Gaze keep watching while the rune rests.
     */
    private static boolean look(ServerLevel level, LaidComplex complex, LaidComplex.Node node, FacePower power, Place place, long now)
    {
        var rune = node.rune();
        var cast = RuneEffects.resolveLaid(rune, RuneCarrier.FACE);
        var trigger = rune.single(GlyphRole.TRIGGER).orElse(null);
        if (cast == null || trigger == null)
            return false;
        var watch = watch(level, complex.id());
        var act = act(level, cast, power);
        boolean onWorld = rune.single(GlyphRole.TARGET).isPresent();
        boolean rested = FaceTriggers.rested(now, watch.readyAt);
        LivingEntity target = null;
        boolean answered = false;
        switch (trigger)
        {
            case SIGNAL ->
            {
                answered = watch.rose && rested;
                watch.rose = false;
                if (answered)
                    target = nearest(level, act, cast, onWorld, place, RuneBalance.FACE_SIGNAL_REACH, true);
            }
            case TREAD ->
            {
                if (rested && place.facing() == Direction.UP)
                    target = treading(level, act, cast, onWorld, place);
                answered = target != null;
            }
            case APPROACH ->
            {
                if (rested)
                    target = nearest(level, act, cast, onWorld, place, RuneBalance.APPROACH_RADIUS, false);
                answered = target != null;
            }
            case GAZE ->
            {
                target = gazing(level, act, cast, onWorld, node, place, watch);
                answered = target != null && rested;
                if (answered)
                    watch.gazes.remove(target.getUUID());
            }
            default ->
            {
            }
        }
        return answered && answer(level, complex, node, power, place, act, target, watch, now);
    }

    private static void onDamage(LivingEntity entity, DamageSource source, float baseDamage, float damage, boolean blocked)
    {
        if (acting || RuneAct.isLanding() || blocked || damage <= 0 || !(entity.level() instanceof ServerLevel level))
            return;
        var laid = LaidComplexes.get(level);
        if (laid.isEmpty())
            return;
        long now = level.getGameTime();
        var hurt = entity.getBoundingBox().getCenter();
        boolean changed = false;
        for (var complex : laid.complexes())
        {
            var node = single(laid, complex);
            if (node == null || node.rune().single(GlyphRole.TRIGGER).orElse(null) != Glyph.HARM || !loaded(level, node))
                continue;
            var place = Place.of(node);
            var cast = RuneEffects.resolveLaid(node.rune(), RuneCarrier.FACE);
            var watch = watch(level, complex.id());
            if (cast == null || place.middle().distanceTo(hurt) > RuneBalance.HARM_RADIUS || !FaceTriggers.rested(now, watch.readyAt))
                continue;
            var power = laid.power(complex.id());
            var act = act(level, cast, power);
            boolean onWorld = node.rune().single(GlyphRole.TARGET).isPresent();
            var attacker = source.getEntity() instanceof LivingEntity living && living != entity && answers(act, cast, onWorld, living) ? living : null;
            LivingEntity target;
            if (onWorld)
                target = answers(act, cast, true, entity) ? entity : attacker;
            else if (cast.gives())
                target = answers(act, cast, false, entity) ? entity : null;
            else
                target = attacker;
            if (target != null)
                changed |= answer(level, complex, node, power, place, act, target, watch, now);
        }
        if (changed)
            laid.powerChanged(level);
    }

    private static RuneAct act(ServerLevel level, RuneEffects.Cast cast, FacePower power)
    {
        var laid = LaidComplexes.get(level);
        return RuneAct.laid(level, cast, power.owner(), amount ->
        {
            if (power.fill(cast.element(), amount, FacePower.capacity(1)) > 0)
                laid.powerChanged(level);
        });
    }

    /**
     * Lets the rune go at its target, or where its form spreads, when it can pay: a Touch only reaches so far, a Touch or Chain needs someone to land on,
     * a Void rune answers only where the void reaches, and a profane one, Fouled or holding a Deities glyph, only while its owner is about to be corrupted by it.
     */
    private static boolean answer(ServerLevel level, LaidComplex complex, LaidComplex.Node node, FacePower power, Place place, RuneAct act,
                                  @Nullable LivingEntity target, Watch watch, long now)
    {
        var cast = act.cast();
        var rune = node.rune();
        var aimsAt = rune.single(GlyphRole.TARGET).orElse(null);
        var aim = aimsAt == null ? aim(level, cast, place, target) : null;
        if (aimsAt == null && aim == null)
            return false;
        if (cast.element() == Glyph.VOID && !RunePayment.voidReaches(level, place.block()))
            return false;
        var owner = level.getServer().getPlayerList().getPlayer(power.owner());
        int corruption = RuneBalance.corruption(rune);
        if (corruption > 0 && owner == null || !power.canPay(rune))
            return false;
        acting = true;
        try
        {
            if (aimsAt == null)
            {
                // Paid before it goes, as a staff is, so what Wrung or Suffering pour back lands on what is left
                power.pay(rune);
                RuneCasting.release(act, aim);
            }
            else if (actOnWorld(level, cast, aimsAt, node, place))
                power.pay(rune);
            else
                return false;
        }
        finally
        {
            acting = false;
        }
        if (corruption > 0)
        {
            RunePayment.fouledSound(level, place.out().x, place.out().y, place.out().z);
            if (!owner.isCreative())
                Corruption.raise(owner, corruption);
        }
        watch.readyAt = now + FaceTriggers.rest(rune);
        // Told now whether paying left it dark, so charge brought back before the next scan still wakes it aloud
        watch.awake = power.canPay(rune);
        LaidComplexes.fire(level, complex, 0);
        level.playSound(null, place.out().x, place.out().y, place.out().z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 0.7F, 1.3F);
        return true;
    }

    /**
     * Acts on the blocks or items its form reaches, for a rune naming a target.
     *
     * @return whether it found anything to act on, which is all it pays for
     */
    private static boolean actOnWorld(ServerLevel level, RuneEffects.Cast cast, Glyph aimsAt, LaidComplex.Node node, Place place)
    {
        if (aimsAt == Glyph.ITEM)
            return WorldVerbs.onItems(level, cast, place.front(), place.out(), place.facing());
        var own = new HashSet<BlockPos>();
        node.faces().forEach(face -> own.add(face.block()));
        return WorldVerbs.onBlocks(level, cast, place.block().relative(place.facing()), place.facing(), own);
    }

    private static RuneCasting.@Nullable Aim aim(ServerLevel level, RuneEffects.Cast cast, Place place, @Nullable LivingEntity target)
    {
        var normal = place.normal();
        var heading = target == null ? normal : target.getBoundingBox().getCenter().subtract(place.out());
        return switch (cast.form())
        {
            case TOUCH -> target != null && target.getBoundingBox().getCenter().distanceTo(place.middle()) <= RuneBalance.FACE_TOUCH_REACH + target.getBbWidth() / 2
                          ? new RuneCasting.Aim(place.out(), null, target, place.out(), heading) : null;
            case CHAIN -> target == null ? null : new RuneCasting.Aim(place.out(), null, target, place.out(), heading);
            case WARD -> new RuneCasting.Aim(place.out(), null, target, ground(level, place), heading);
            default -> new RuneCasting.Aim(place.out(), null, target, place.out(), heading);
        };
    }

    /** Where a Ward lies: on the rune itself on a floor, else on the ground below the point in front of it. */
    private static Vec3 ground(ServerLevel level, Place place)
    {
        if (place.facing() == Direction.UP)
            return place.middle();
        var below = level.clip(new ClipContext(place.out(), place.out().add(0, -6, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, (Entity) null));
        return below.getType() == HitResult.Type.MISS ? place.out() : below.getLocation();
    }

    private static boolean answers(RuneAct act, RuneEffects.Cast cast, boolean onWorld, LivingEntity living)
    {
        if (!living.isAlive() || living.isSpectator())
            return false;
        if (living.getType().getCategory() == MobCategory.MISC && !(living instanceof Player))
            return false;
        boolean allied = act.allied(living);
        if (!allied && living instanceof Player player && player.isCreative())
            return false;
        return FaceTriggers.answers(cast.gives(), allied, onWorld);
    }

    private static @Nullable LivingEntity nearest(ServerLevel level, RuneAct act, RuneEffects.Cast cast, boolean onWorld, Place place, double radius,
                                                  boolean inFront)
    {
        var normal = place.normal();
        return level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(place.middle(), radius * 2, radius * 2, radius * 2), living -> answers(act, cast, onWorld, living))
                .stream()
                .filter(living -> living.getBoundingBox().getCenter().distanceTo(place.middle()) <= radius)
                .filter(living -> !inFront || living.getBoundingBox().getCenter().subtract(place.middle()).dot(normal) > 0)
                .min(Comparator.comparingDouble(living -> living.getBoundingBox().getCenter().distanceToSqr(place.middle())))
                .orElse(null);
    }

    private static @Nullable LivingEntity treading(ServerLevel level, RuneAct act, RuneEffects.Cast cast, boolean onWorld, Place place)
    {
        var top = place.front().minY;
        var step = new AABB(place.front().minX, top - 0.01, place.front().minZ, place.front().maxX, top + 0.25, place.front().maxZ);
        return level.getEntitiesOfClass(LivingEntity.class, step, living -> living.onGround() && answers(act, cast, onWorld, living)).stream().findFirst().orElse(null);
    }

    /**
     * Counts the ticks each player near the rune has held their look on it, and gives back the one who held it long enough.
     */
    private static @Nullable LivingEntity gazing(ServerLevel level, RuneAct act, RuneEffects.Cast cast, boolean onWorld, LaidComplex.Node node, Place place,
                                                 Watch watch)
    {
        ServerPlayer held = null;
        var seen = new HashSet<UUID>();
        for (var player : level.players())
        {
            if (player.distanceToSqr(place.middle()) > RuneBalance.GAZE_RANGE * RuneBalance.GAZE_RANGE || !answers(act, cast, onWorld, player))
                continue;
            boolean looking = player.pick(RuneBalance.GAZE_RANGE, 1, false) instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                              && hit.getDirection() == place.facing() && node.faces().stream().anyMatch(face -> face.block().equals(hit.getBlockPos()));
            int gazed = FaceTriggers.gazed(watch.gazes.getOrDefault(player.getUUID(), 0), looking, RuneBalance.FACE_SCAN_TICKS);
            if (gazed > 0)
            {
                watch.gazes.put(player.getUUID(), gazed);
                seen.add(player.getUUID());
            }
            if (held == null && FaceTriggers.gazeHeld(gazed))
                held = player;
        }
        watch.gazes.keySet().retainAll(seen);
        return held;
    }

    private static void sampleSignal(ServerLevel level, LaidComplex complex, LaidComplex.Node node)
    {
        var watch = watch(level, complex.id());
        boolean signalled = signalled(level, node);
        if (watch.primed && FaceTriggers.signalRose(watch.signalled, signalled))
            watch.rose = true;
        watch.signalled = signalled;
        watch.primed = true;
    }

    private static boolean signalled(ServerLevel level, LaidComplex.Node node)
    {
        for (var face : node.faces())
            if (level.hasNeighborSignal(face.block()))
                return true;
        return false;
    }

    private static boolean refill(ServerLevel level, LaidComplex.Node node, FacePower power, Place place)
    {
        var element = node.rune().single(GlyphRole.ELEMENT).orElse(null);
        if (element == null)
            return false;
        int capacity = FacePower.capacity(1);
        if (power.spaceFor(element, capacity) <= 0)
            return false;
        if (GravingTableTile.essenceOf(element) != null)
        {
            float met = LeyPower.supply(level, place.block(), RuneBalance.FACE_LEY_NEED);
            return power.fill(element, Math.round(RuneBalance.FACE_LEY_CHARGE * met), capacity) > 0;
        }
        if (element != Glyph.VOID)
            return false;
        long affordable = VoidEnergy.available(level, place.block()) / RuneBalance.PEDESTAL_VOID_PER_CHARGE;
        int pour = (int) Math.min(Math.min(RuneBalance.FACE_VOID_POUR, power.spaceFor(element, capacity)), affordable);
        if (pour <= 0)
            return false;
        long drawn = VoidEnergy.draw(level, place.block(), pour * RuneBalance.PEDESTAL_VOID_PER_CHARGE);
        return power.fill(element, (int) (drawn / RuneBalance.PEDESTAL_VOID_PER_CHARGE), capacity) > 0;
    }

    /** A dark rune that can pay again lights with a beacon's hum. */
    private static void wake(ServerLevel level, LaidComplex complex, LaidComplex.Node node, FacePower power, Place place)
    {
        var watch = watch(level, complex.id());
        boolean awake = power.canPay(node.rune());
        if (Boolean.FALSE.equals(watch.awake) && awake)
            level.playSound(null, place.out().x, place.out().y, place.out().z, SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 0.5F, 1.6F);
        watch.awake = awake;
    }

    /** An Offering rune drinks the experience orbs that come to rest before it, whole or not at all. */
    private static boolean drinkOrbs(ServerLevel level, LaidComplex.Node node, FacePower power, Place place)
    {
        if (node.rune().single(GlyphRole.ELEMENT).orElse(null) != Glyph.OFFERING)
            return false;
        boolean drank = false;
        int capacity = FacePower.capacity(1);
        for (var orb : level.getEntitiesOfClass(ExperienceOrb.class, place.front()))
        {
            // A merged orb stands for several of its value, all drunk with it
            long points = (long) orb.getValue() * ((ExperienceOrbAccessor) orb).voidheart$count();
            int charge = (int) Math.min(Integer.MAX_VALUE, (long) Math.floor(points / RuneBalance.OFFERING_POINTS_PER_CHARGE));
            if (orb.isRemoved() || charge > power.spaceFor(Glyph.OFFERING, capacity))
                continue;
            power.fill(Glyph.OFFERING, charge, capacity);
            orb.discard();
            drank = true;
        }
        if (drank)
            level.playSound(null, place.out().x, place.out().y, place.out().z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.4F, 0.8F);
        return drank;
    }

    /** One rune fed through the open block in front of it. */
    private record Fed(LaidComplex complex, FacePower power)
    {
        private @Nullable Glyph element(EssenceType type)
        {
            var node = complex.nodes().getFirst();
            var element = node.rune().single(GlyphRole.ELEMENT).orElse(null);
            return element != null && GravingTableTile.essenceOf(element) == type ? element : null;
        }

        int spaceFor(EssenceType type)
        {
            var element = element(type);
            return element == null ? 0 : power.spaceFor(element, FacePower.capacity(complex.nodes().size()));
        }

        int receive(EssenceType type, int amount)
        {
            var element = element(type);
            return element == null || amount <= 0 ? 0 : power.fill(element, amount, FacePower.capacity(complex.nodes().size()));
        }
    }

    /**
     * The runes on faces as relays see them, answering for the open block in front of them: each takes the essence of its element until full, and none
     * gives any back.
     */
    private record Receiver(ServerLevel level, LaidComplexes laid, List<Fed> runes) implements IEssenceReceiver
    {
        @Override
        public int spaceFor(EssenceType type)
        {
            int space = 0;
            for (var rune : runes)
                space += rune.spaceFor(type);
            return space;
        }

        @Override
        public int receive(EssenceType type, int amount)
        {
            int taken = 0;
            for (var rune : runes)
                taken += rune.receive(type, amount - taken);
            if (taken > 0)
                laid.powerChanged(level);
            return taken;
        }

        @Override
        public int amountOf(EssenceType type)
        {
            return 0;
        }

        @Override
        public int extract(EssenceType type, int amount)
        {
            return 0;
        }
    }
}
