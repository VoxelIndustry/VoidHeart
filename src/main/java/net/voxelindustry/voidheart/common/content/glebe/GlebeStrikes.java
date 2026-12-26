package net.voxelindustry.voidheart.common.content.glebe;

import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.voxelindustry.voidheart.api.glebe.TemperContact;
import net.voxelindustry.voidheart.common.advancement.Milestone;
import net.voxelindustry.voidheart.common.content.fight.TerrainFire;
import net.voxelindustry.voidheart.common.content.oil.OilCoating;
import net.voxelindustry.voidheart.common.content.rune.RuneAllies;
import net.voxelindustry.voidheart.common.content.shores.natives.Gleaner;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * An Armed strain's heads striking, each at the nearest foe its {@link HeadStrike} reaches, then set back to ripen again. Foes are hostile creatures, mobs
 * hunting the planter's side, and players outside it whom the world lets players harm. A Nourishing strain's heads mend the planter's wounded instead. No
 * strike names a player, so none counts as the planter's kill or turns a mob on them. Heads take turns on a foe rather than all spending themselves at once.
 * A canopy's strikes everything under it at once, and a root's throws a thicket up in its foe's way ({@link GlebeThickets}). What a strike does lands
 * as clients see it arrive ({@link GlebeStrikePayload}), a few ticks after its head lets go, wherever its target has got to by then.
 */
public final class GlebeStrikes
{
    public static final ResourceKey<DamageType> DAMAGE = ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath(MODID, "glebe_strike"));

    /** When a head last struck each creature. */
    private static final Map<LivingEntity, Long> STRUCK = new WeakHashMap<>();

    /** A strike on its way, from a glebe's head or a potted one. */
    private record Flying(HeadStrike strike, @Nullable UUID owner, BlockPos head, @Nullable GlebePot pot, Vec3 from, LivingEntity target, long lands)
    {
    }

    /** Strikes on their way, not saved: one a restart catches in flight lands on nobody. */
    private static final Map<ServerLevel, List<Flying>> FLYING = new WeakHashMap<>();

    private GlebeStrikes()
    {
    }

    /** Looks round the heads of every Armed planting whose turn it is, a few strikes a tick across the level. */
    static void tick(ServerLevel level, GlebeState state)
    {
        long now = level.getGameTime();
        int left = GlebeBalance.STRIKES_PER_TICK;
        for (var planting : state.glebe().plantings())
        {
            if (planting.genome().expressed(Locus.YIELD) != Allele.ARMED || (now + planting.id()) % GlebeBalance.STRIKE_LOOK_TICKS != 0)
                continue;
            left -= look(level, state, planting, now, left);
            if (left <= 0)
                return;
        }
    }

    /** Lands the strikes whose time it is. */
    static void land(ServerLevel level)
    {
        var flying = FLYING.get(level);
        if (flying == null || flying.isEmpty())
            return;
        long now = level.getGameTime();
        var landing = flying.stream().filter(strike -> strike.lands <= now).toList();
        flying.removeAll(landing);
        var burst = new HashSet<BlockPos>();
        for (var strike : landing)
        {
            var target = strike.target;
            if (strike.strike.bursts() && burst.add(strike.head))
                level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.SWEET_BERRY_BUSH_BREAK, SoundSource.BLOCKS, 1, 0.7F);
            if (!target.isAlive() || target.isRemoved() || target.level() != level || !stillMeant(level, strike, target))
                continue;
            if (strike.strike.habit() == Allele.STALK)
                level.playSound(null, target.getX(), target.getY(0.5), target.getZ(), SoundEvents.ARROW_HIT, SoundSource.BLOCKS, 0.6F, 1.3F);
            // A head that devoured its foe is fed by it, and stands ripe again
            if (land(level, strike.strike, strike.from, target))
                feast(level, strike.head, strike.pot);
            answer(strike.strike, strike.head, strike.pot, target);
        }
    }

    /** Whether a strike may still land on whom it was let go at, who may have changed sides, game mode or been shielded by the world's rules meanwhile. */
    private static boolean stillMeant(ServerLevel level, Flying strike, LivingEntity target)
    {
        if (target.isInvulnerable())
            return false;
        return strike.strike.mends() ? !target.isSpectator() && allied(level, strike.owner, target) : !spared(level, strike.owner, target);
    }

    /** Ripens the head that devoured a foe again, a potted one or a glebe's. */
    static void feast(ServerLevel level, BlockPos head, @Nullable GlebePot pot)
    {
        if (pot != null)
            pot.feast();
        else
            GlebeState.get(level).feast(level, head);
    }

    /** Lets whoever a strike landed on and didn't slay turn on its head: any creature on a potted one, only some on a glebe's. */
    static void answer(HeadStrike strike, BlockPos head, @Nullable GlebePot pot, LivingEntity target)
    {
        if (strike.mends() || !target.isAlive())
            return;
        if (pot != null)
            pot.provoke(target);
        else if (target instanceof GlebeHewer hewer)
            hewer.struckByHead(head);
    }

    /** Has the planting's heads strike what they reach, at most so many of them, and returns how many did. */
    private static int look(ServerLevel level, GlebeState state, Glebe.Planting planting, long now, int most)
    {
        long[] heads = state.glebe().heads(planting.id());
        AABB round = null;
        for (long head : heads)
        {
            boolean great = state.glebe().great(head);
            if (level.isLoaded(BlockPos.of(head)))
                GlebeState.showGreat(level, BlockPos.of(head), great);
            var strike = HeadStrike.of(planting.genome(), great);
            var box = bounds(strike, BlockPos.of(head)).inflate(1);
            round = round == null ? box : round.minmax(box);
        }
        if (round == null)
            return 0;
        var owner = state.ownerOf(planting.lineage());
        boolean mends = HeadStrike.of(planting.genome(), false).seeksWounded();
        var near = level.getEntitiesOfClass(LivingEntity.class, round,
                living -> living.isAlive() && !living.isInvulnerable() && (mends ? wounded(level, owner, living) : foe(level, owner, living)));
        if (near.isEmpty())
            return 0;

        int struck = 0;
        for (long head : heads)
        {
            if (struck >= most)
                break;
            var pos = BlockPos.of(head);
            if (!level.shouldTickBlocksAt(ChunkPos.pack(pos)))
                continue;
            var strike = HeadStrike.of(planting.genome(), state.glebe().great(head));
            // A root strikes from the ground over it, not from in the soil
            var out = strike.habit() == Allele.ROOT ? LevelGlebeGround.surfaceOver(level, pos) : pos;
            if (out == null)
                continue;
            var from = mouth(strike, out);
            var targets = inReach(level, strike, out, 0, from, near, now);
            if (targets.isEmpty())
                continue;
            if (strike.habit() == Allele.ROOT)
            {
                if (!raise(level, owner, planting.genome().expressed(Locus.FEED), strike, pos, null, out, targets, now))
                    continue;
            }
            else
                loose(level, owner, strike, pos, null, planting.genome().expressed(Locus.FEED), from, targets, now);
            state.strike(level, pos);
            // One that mends strikes its planter's own side
            if (strike.great() && !mends)
                Milestone.GREAT_HEAD.reach(level.getServer(), owner);
            struck++;
        }
        return struck;
    }

    /** Has a potted head strike what it reaches, as a glebe's of its strain would; false when nothing is there for it. */
    static boolean strike(ServerLevel level, GlebePot pot)
    {
        var strike = pot.cutting().strike();
        if (strike == null)
            return false;
        var owner = pot.ownerId();
        var foot = pot.blockPosition();
        // A canopy's roof spreads over its pot
        var out = strike.habit() == Allele.CANOPY ? foot.above() : foot;
        long now = level.getGameTime();
        var near = level.getEntitiesOfClass(LivingEntity.class, bounds(strike, out).inflate(1 + potted(strike)), living -> living != pot && living.isAlive() && !living.isInvulnerable()
                && (strike.seeksWounded() ? wounded(level, owner, living) : foe(level, owner, living)));
        if (near.isEmpty())
            return false;
        var from = pot.mouth();
        var targets = inReach(level, strike, out, potted(strike), from, near, now);
        if (targets.isEmpty())
            return false;
        if (strike.habit() == Allele.ROOT)
            return raise(level, owner, pot.cutting().feed(), strike, foot, pot, foot, targets, now);
        loose(level, owner, strike, foot, pot, pot.cutting().feed(), from, targets, now);
        return true;
    }

    /** Lets a head's strike go at the nearest of its targets, or at all of them for one that bursts. */
    private static void loose(ServerLevel level, @Nullable UUID owner, HeadStrike strike, BlockPos head, @Nullable GlebePot pot, Allele feed, Vec3 from,
                              List<LivingEntity> targets, long now)
    {
        sound(level, strike, from);
        for (var target : strike.bursts() ? targets : targets.subList(0, 1))
        {
            STRUCK.put(target, now);
            int after = strike.landsAfter(Math.sqrt(distance(from, target)));
            // A pod bursts once, however many it falls among
            if (target == targets.getFirst())
                show(level, strike, head, pot, feed, target, after);
            FLYING.computeIfAbsent(level, any -> new ArrayList<>()).add(new Flying(strike, owner, head, pot, from, target, now + after));
        }
    }

    /** Throws a root's thicket up before the nearest foe it can stand in the way of, a potted one's a block out from its pot. */
    private static boolean raise(ServerLevel level, @Nullable UUID owner, Allele feed, HeadStrike strike, BlockPos head, @Nullable GlebePot pot, BlockPos out,
                                 List<LivingEntity> foes, long now)
    {
        for (var foe : foes)
        {
            var surface = pot == null ? out : out.relative(Direction.getApproximateNearest(foe.getX() - pot.getX(), 0, foe.getZ() - pot.getZ()));
            if (!GlebeThickets.raise(level, owner, feed, strike, head, pot, surface, foe))
                continue;
            STRUCK.put(foe, now);
            return true;
        }
        return false;
    }

    /** How much further a potted head looks round it: a root's thicket stands a block out from its pot, so it watches a block further to raise it in time. */
    private static double potted(HeadStrike strike)
    {
        return strike.habit() == Allele.ROOT ? 1 : 0;
    }

    /** Where a strike leaves its head: a stalk's from its tip, a canopy's from under its roof, a creeper's from its mat, the rest from just over the ground. */
    private static Vec3 mouth(HeadStrike strike, BlockPos pos)
    {
        double height = switch (strike.habit().kind())
        {
            case STALK -> 0.9;
            case CANOPY -> 0.8;
            case CREEPER -> 0.5;
            default -> 0.3;
        };
        return Vec3.atBottomCenterOf(pos).add(0, height, 0);
    }

    /** What the head at a position reaches, from the nearest out. */
    private static List<LivingEntity> inReach(ServerLevel level, HeadStrike strike, BlockPos out, double further, Vec3 from, List<LivingEntity> near, long now)
    {
        return near.stream()
                .filter(living -> living.isAlive() && reaches(strike, out, further, from, living.getBoundingBox())
                                  && !justStruck(living, now) && (strike.habit() == Allele.ROOT || worth(level, strike, living)) && clear(level, from, living))
                .sorted(Comparator.comparingDouble(living -> distance(from, living)))
                .toList();
    }

    /** Whether a head at a position, striking from a point of it, reaches a box, whatever stands between them. */
    public static boolean reaches(HeadStrike strike, BlockPos pos, Vec3 from, AABB box)
    {
        return reaches(strike, pos, 0, from, box);
    }

    private static boolean reaches(HeadStrike strike, BlockPos pos, double further, Vec3 from, AABB box)
    {
        return bounds(strike, pos).inflate(further, 0, further).intersects(box) && (!ranged(strike) || box.getCenter().distanceToSqr(from) <= strike.reach() * strike.reach());
    }

    private static double distance(Vec3 from, LivingEntity living)
    {
        return living.getBoundingBox().getCenter().distanceToSqr(from);
    }

    /** Whether it reaches as far every way round its head, rather than over the ground round it or under it. */
    private static boolean ranged(HeadStrike strike)
    {
        return strike.habit() == Allele.STALK || strike.habit() == Allele.CREEPER;
    }

    /** The box a head at a position reaches into. */
    private static AABB bounds(HeadStrike strike, BlockPos pos)
    {
        var cell = new AABB(pos);
        return switch (strike.habit().kind())
        {
            case STALK, CREEPER -> cell.inflate(strike.reach());
            case CANOPY -> cell.inflate(strike.reach(), 0, strike.reach()).expandTowards(0, -strike.drop(), 0);
            // Up to as much soil over a root as it grows under
            case ROOT -> cell.inflate(strike.reach(), 1, strike.reach()).expandTowards(0, LevelGlebeGround.ROOT_DEPTH, 0);
            default -> cell.inflate(strike.reach(), 1, strike.reach());
        };
    }

    /** Whether nothing solid stands between a head and its target's middle or eyes. */
    static boolean clear(ServerLevel level, Vec3 from, LivingEntity living)
    {
        return open(level, from, living.getBoundingBox().getCenter()) || open(level, from, living.getEyePosition());
    }

    private static boolean open(ServerLevel level, Vec3 from, Vec3 to)
    {
        return sight(level, from, to).getType() == HitResult.Type.MISS;
    }

    /** The first solid thing between two points, but a glebe's own thickets, which its strikes grow through. */
    static BlockHitResult sight(ServerLevel level, Vec3 from, Vec3 to)
    {
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())
        {
            @Override
            public VoxelShape getBlockShape(BlockState state, BlockGetter getter, BlockPos pos)
            {
                return state.is(GlebeContent.GLEBE_THICKET) ? Shapes.empty() : super.getBlockShape(state, getter, pos);
            }
        });
    }

    private static boolean justStruck(LivingEntity living, long now)
    {
        var last = STRUCK.get(living);
        return last != null && now - last < GlebeBalance.STRIKE_LOOK_TICKS && now >= last;
    }

    /** Whether the strike would do anything to it now, so no head spends itself on one already held, or whom its temper can't touch. */
    static boolean worth(ServerLevel level, HeadStrike strike, LivingEntity living)
    {
        boolean boss = TerrainFire.shrugsOff(living);
        if (strike.mends())
            return living.getMaxHealth() - living.getHealth() >= Math.min(strike.mend(), living.getMaxHealth() / 2);
        if (strike.temper() == Allele.SNARING)
            return strike.rootTicks(boss) > 0 && OilCoating.mayRoot(living);
        if (strike.temper() == Allele.SOPORIFIC)
        {
            var lull = new MobEffectInstance(MobEffects.WEAKNESS, strike.lullTicks());
            return living.canBeAffected(lull) && !living.hasEffect(MobEffects.WEAKNESS);
        }
        return strike.harm(boss) <= 0 || !living.isInvulnerableTo(level, source(level, living.position()));
    }

    /** Lays the strike on its target; true when it devoured it. */
    static boolean land(ServerLevel level, HeadStrike strike, Vec3 from, LivingEntity target)
    {
        boolean boss = TerrainFire.shrugsOff(target);
        if (strike.mends())
        {
            target.heal(strike.mend());
            return false;
        }
        if (strike.push() > 0)
        {
            target.knockback(strike.push(), from.x - target.getX(), from.z - target.getZ(), source(level, from), 0);
            target.needsSync = true;
        }
        if (strike.rootTicks(boss) > 0)
            OilCoating.root(target, strike.rootTicks(boss));
        if (strike.lullTicks() > 0)
        {
            target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, strike.lullTicks(), 1));
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, strike.lullTicks()));
        }
        var brought = strike.temper().brought();
        if (brought != null)
            brought.effect().touch(new TemperContact(level, target, false, true, boss, strike.great() ? GlebeBalance.GREAT_STRENGTH : 1, TemperContact.Source.STRIKE));
        if (strike.harm(boss) <= 0)
            return false;

        var lying = strike.temper() == Allele.HUNGRY ? lyingRound(level, target) : null;
        hurt(level, target, from, strike.harm(boss));
        if (lying == null || !mayDevour(target) || !strike.devours(target.getHealth(), target.getMaxHealth(), boss))
            return false;
        if (target.isAlive())
            hurt(level, target, from, Float.MAX_VALUE);
        if (target.isAlive())
            return false;
        for (var item : itemsRound(level, target))
        {
            if (item.getAge() <= GlebeBalance.CORPSE_DROP_AGE && !lying.contains(item.getUUID()))
                item.discard();
        }
        level.playSound(null, target.getX(), target.getY(), target.getZ(), SoundEvents.GENERIC_EAT.value(), SoundSource.BLOCKS, 1, 0.5F);
        return true;
    }

    /** No player's body is eaten, nor a Gleaner's, which carries what it snatched from one. */
    private static boolean mayDevour(LivingEntity target)
    {
        return !(target instanceof Player) && !(target instanceof Gleaner);
    }

    /** Hurts the target past the grace of the thorns it may be standing in, giving that grace back if it takes nothing. */
    private static void hurt(ServerLevel level, LivingEntity target, Vec3 from, float harm)
    {
        int grace = target.damageCooldownTime;
        target.damageCooldownTime = 0;
        if (!target.hurtServer(level, source(level, from), harm))
            target.damageCooldownTime = grace;
    }

    private static DamageSource source(ServerLevel level, Vec3 from)
    {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(DAMAGE), from);
    }

    private static HashSet<UUID> lyingRound(ServerLevel level, LivingEntity target)
    {
        var lying = new HashSet<UUID>();
        itemsRound(level, target).forEach(item -> lying.add(item.getUUID()));
        return lying;
    }

    private static List<ItemEntity> itemsRound(ServerLevel level, LivingEntity target)
    {
        return level.getEntitiesOfClass(ItemEntity.class, target.getBoundingBox().inflate(1), item -> !item.isRemoved());
    }

    private static boolean allied(ServerLevel level, @Nullable UUID owner, LivingEntity living)
    {
        return owner != null && RuneAllies.allied(level, owner, living);
    }

    static boolean wounded(ServerLevel level, @Nullable UUID owner, LivingEntity living)
    {
        return living.getHealth() < living.getMaxHealth() && !living.isSpectator() && allied(level, owner, living);
    }

    /** Whether a planter's heads may not harm it: one of their side, or a player no strike of theirs may reach. Heads nobody planted harm no player. */
    private static boolean spared(ServerLevel level, @Nullable UUID owner, LivingEntity living)
    {
        if (allied(level, owner, living))
            return true;
        return living instanceof Player player && (owner == null || player.isCreative() || player.isSpectator() || !RuneAllies.mayHarm(level, owner, player));
    }

    /** Whether a planter's heads strike it. Heads nobody planted strike no player. */
    public static boolean foe(ServerLevel level, @Nullable UUID owner, LivingEntity living)
    {
        if (spared(level, owner, living))
            return false;
        return living instanceof Player || living instanceof Enemy || living instanceof Mob mob && mob.getTarget() != null && allied(level, owner, mob.getTarget());
    }

    /** The sound of a head letting go. */
    private static void sound(ServerLevel level, HeadStrike strike, Vec3 from)
    {
        var sound = switch (strike.habit().kind())
        {
            case STALK -> SoundEvents.CROSSBOW_SHOOT;
            case CREEPER -> SoundEvents.PLAYER_ATTACK_SWEEP;
            case CANOPY -> SoundEvents.SLIME_BLOCK_BREAK;
            default -> SoundEvents.EVOKER_FANGS_ATTACK;
        };
        level.playSound(null, from.x, from.y, from.z, sound, SoundSource.BLOCKS, strike.great() ? 1 : 0.6F, strike.habit() == Allele.CANOPY ? 0.8F : 1.5F);
    }

    /** Has whoever sees a strike draw it; a root's as its thicket pricks someone, landing at once. */
    static void show(ServerLevel level, HeadStrike strike, BlockPos head, @Nullable GlebePot pot, Allele feed, Entity target, int after)
    {
        var payload = new GlebeStrikePayload(head, Optional.ofNullable(pot).map(GlebePot::against), target.getId(), strike, feed, after, level.getRandom().nextInt());
        PlayerLookup.tracking(level, head).forEach(player -> ServerPlayNetworking.send(player, payload));
    }
}
