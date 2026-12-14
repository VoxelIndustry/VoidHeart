package net.voxelindustry.voidheart.common.invasion.worm;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import net.voxelindustry.voidheart.common.world.belly.BellyPlan;

import java.util.Comparator;
import java.util.List;

import static net.voxelindustry.voidheart.common.invasion.worm.JormungandrBalance.*;

/**
 * The worm's heart, beating on the island in the middle of its belly. It never strikes, but every blow on it stirs the belly: at each share of its
 * health lost, a wave of the breach's creatures rises out of the bile at whoever is inside, lampreys and skates in the sea and gorgers climbing onto the
 * island. Broken, it kills its worm outside and opens the way out; its worm killed outside, it bursts.
 */
public class JormungandrHeart extends Mob implements PartyBoss
{
    /** Marks the creatures it raised, so it knows them. */
    public static final String DEFENDER = "voidheart_belly_defender";

    private static final int CHECK_TICKS = 20;
    private static final int BEAT_TICKS  = 24;

    private final ServerBossEvent bossEvent = new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private final FightParty      party     = new FightParty();
    private int waves;

    public JormungandrHeart(EntityType<? extends JormungandrHeart> type, Level level)
    {
        super(type, level);
        setPersistenceRequired();
        bossEvent.setVisible(true);
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, HEART_HEALTH)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1)
                .add(Attributes.MOVEMENT_SPEED, 0);
    }

    @Override
    public FightParty fightParty()
    {
        return party;
    }

    @Override
    public double healthPerMate()
    {
        return HEART_HEALTH_PER_MATE;
    }

    /** @return the belly it beats in, by where it stands */
    public int belly()
    {
        return level() instanceof ServerLevel level ? Bellies.at(level, getX(), getZ()) : -1;
    }

    @Override
    public boolean isPushable()
    {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distanceSqr)
    {
        return false;
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        FightParties.tick(this);
        bossEvent.setProgress(getHealth() / getMaxHealth());
        if (tickCount % BEAT_TICKS == 0)
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 3, waves > HEART_WAVES / 2 ? 0.8F : 0.55F);
        if (tickCount % CHECK_TICKS != 0)
            return;
        int belly = belly();
        var entry = BellyState.get(level.getServer()).get(belly);
        if (entry != null && entry.heartBroken())
        {
            // Its worm died outside
            hurtServer(level, damageSources().genericKill(), Float.MAX_VALUE);
            return;
        }
        var players = inside(level);
        for (var player : level.players())
        {
            if (players.contains(player))
                bossEvent.addPlayer(player);
            else
                bossEvent.removePlayer(player);
        }
        urgeDefenders(level, players);
    }

    /** @return the players in its belly */
    List<ServerPlayer> inside(ServerLevel level)
    {
        int belly = belly();
        return level.players().stream().filter(p -> Bellies.at(level, p.getX(), p.getZ()) == belly && belly >= 0 && !p.isSpectator()).toList();
    }

    private AABB bellyBox()
    {
        var origin = Bellies.origin(belly());
        return new AABB(origin.getX(), origin.getY(), origin.getZ(), origin.getX() + BellyPlan.WIDTH, origin.getY() + BellyPlan.HEIGHT, origin.getZ() + BellyPlan.LENGTH);
    }

    private List<Mob> defenders(ServerLevel level)
    {
        // Summoned outside a belly, it has nothing to raise
        if (belly() < 0)
            return List.of();
        return level.getEntitiesOfClass(Mob.class, bellyBox(), mob -> mob.isAlive() && mob.entityTags().contains(DEFENDER));
    }

    /** Keeps what it raised on whoever is inside, nearest first. */
    private void urgeDefenders(ServerLevel level, List<ServerPlayer> players)
    {
        var targets = players.stream().filter(p -> !p.isCreative()).toList();
        if (targets.isEmpty())
            return;
        var offIsland = targets.stream().filter(p -> !wellAshore(p)).toList();
        for (var mob : defenders(level))
        {
            // Lampreys and skates keep to the bile, so they go after whoever is in it or near its edge
            var reachable = mob.getType() == InvasionContent.GORGER ? targets : offIsland;
            if (mob.getTarget() instanceof ServerPlayer target && target.isAlive() && reachable.contains(target))
                continue;
            reachable.stream().min(Comparator.comparingDouble(p -> p.distanceToSqr(mob))).ifPresent(mob::setTarget);
        }
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        if (source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN) || source.is(DamageTypeTags.IS_FALL))
            return false;
        boolean hurt = super.hurtServer(level, source, damage);
        if (hurt && isAlive() && source.getEntity() != null)
        {
            float lost = 1 - getHealth() / getMaxHealth();
            int due = Math.min(HEART_WAVES, (int) Math.floor(lost * HEART_WAVES) + 1);
            while (waves < due)
                raiseWave(level, waves++);
        }
        return hurt;
    }

    /**
     * One wave out of the bile, bigger with each. Lampreys and skates only reach whoever is in the bile or near its edge, so while every fighter stands
     * well up on the island, all of it is gorgers, which walk up its shore.
     */
    void raiseWave(ServerLevel level, int wave)
    {
        int room = DEFENDERS_MAX - defenders(level).size();
        int count = Math.min(room, WAVE_FIRST + wave * WAVE_GROWTH);
        var spots = BellyPlan.risings();
        if (spots.isEmpty() || count <= 0 || belly() < 0)
            return;
        var origin = Bellies.origin(belly());
        var players = inside(level);
        boolean anyOffIsland = players.stream().anyMatch(p -> !p.isCreative() && !wellAshore(p));
        for (int i = 0; i < count; i++)
        {
            var spot = spots.get(random.nextInt(spots.size()));
            float roll = random.nextFloat();
            EntityType<? extends Mob> kind = !anyOffIsland || roll >= 0.7F ? InvasionContent.GORGER : roll < 0.45F ? InvasionContent.LAMPREY : InvasionContent.SKATE;
            var mob = kind.create(level, EntitySpawnReason.EVENT);
            if (mob == null)
                continue;
            double x = origin.getX() + spot[0] + 0.5, z = origin.getZ() + spot[1] + 0.5;
            double y = origin.getY() + (kind == InvasionContent.GORGER ? BellyPlan.SEA_Y + 0.2 : BellyPlan.SEA_Y - 1);
            mob.snapTo(x, y, z, random.nextFloat() * 360, 0);
            mob.addTag(DEFENDER);
            mob.setPersistenceRequired();
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(mob.blockPosition()), EntitySpawnReason.EVENT, null);
            level.addFreshEntity(mob);
            players.stream().filter(p -> !p.isCreative() && (kind == InvasionContent.GORGER || !wellAshore(p)))
                    .min(Comparator.comparingDouble(p -> p.distanceToSqr(mob))).ifPresent(mob::setTarget);
            level.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, x, origin.getY() + BellyPlan.SEA_Y + 0.5, z, 20, 0.5, 0.3, 0.5, 0.1);
        }
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.BUBBLE_COLUMN_WHIRLPOOL_INSIDE, SoundSource.HOSTILE, 3, 0.4F);
    }

    /** @return whether a player stands up on the island, out of the bile and beyond a skate's leap from it */
    private boolean wellAshore(ServerPlayer player)
    {
        var origin = Bellies.origin(belly());
        double x = player.getX() - origin.getX() - BellyPlan.CX - 0.5, z = player.getZ() - origin.getZ() - BellyPlan.CZ - 0.5;
        return !player.isInWater() && player.getY() >= origin.getY() + BellyPlan.GROUND_Y + 1 && Math.hypot(x, z) <= BellyPlan.ISLAND_RADIUS - 2;
    }

    @Override
    public void die(DamageSource source)
    {
        super.die(source);
        if (!(level() instanceof ServerLevel level))
            return;
        bossEvent.removeAllPlayers();
        for (var mob : defenders(level))
        {
            level.sendParticles(ParticleTypes.BUBBLE_POP, mob.getX(), mob.getY() + 0.5, mob.getZ(), 10, 0.3, 0.3, 0.3, 0.05);
            mob.discard();
        }
        int belly = belly();
        var state = BellyState.get(level.getServer());
        state.fought(belly, party.participants());
        WormEnds.heartDied(level, belly);
    }

    @Override
    protected void tickDeath()
    {
        if (!level().isClientSide() && !isRemoved())
            remove(RemovalReason.KILLED);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player)
    {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("Waves", waves);
        output.store("fight_party", FightParty.CODEC, party);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        waves = input.getIntOr("Waves", 0);
        input.read("fight_party", FightParty.CODEC).ifPresent(party::copyFrom);
    }
}
