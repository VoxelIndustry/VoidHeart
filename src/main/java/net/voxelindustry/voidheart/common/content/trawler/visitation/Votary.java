package net.voxelindustry.voidheart.common.content.trawler.visitation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.fight.FightParties;
import net.voxelindustry.voidheart.common.content.fight.FightParty;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.content.mob.VoidMonster;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorEntity;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds.MobSounds;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The veiled one's visitation's head: a tall hooded figure with no face under its hood, its arms folded in its sleeves, a halo behind its head and
 * glyphs at its hem. It never strikes the anchor. It keeps to a ring round it and unwinds it, see {@link VotaryUnwinding}: its arms open and threads
 * run from its sleeves to the anchor, turning the charge back. A blow cuts the threads a while, and every third one it veils itself and steps away round
 * the anchor. It lays glyphs under the players near it, each smouldering a moment on the floor before it bursts.
 */
public class Votary extends VoidMonster implements PartyBoss
{
    public static final float WIDTH  = 0.8F;
    public static final float HEIGHT = 2.3F;

    public static final int HEALTH    = 160;
    public static final float DAMAGE  = 8;
    private static final double ARMOR = 6;
    private static final double SPEED = 0.22;
    private static final double FOLLOW = 40;
    private static final int EXPERIENCE = 40;

    private static final int REPATH_TICKS = 20;
    private static final double WALK_SPEED = 1.0;
    private static final int VEIL_TRIES = 12;
    private static final int UNWIND_SOUND_TICKS = 40;
    private static final int GLYPH_MARK_TICKS = 4;
    private static final int RING_POINTS = 14;
    private static final DustParticleOptions GLYPH_DUST = new DustParticleOptions(0xFF9A5CFF, 1.1F);

    public static final byte EVENT_CAST = 76;
    public static final byte EVENT_VEIL = 77;
    public static final byte EVENT_CUT  = 78;

    private static final EntityDataAccessor<Integer> DATA_UNWINDING = SynchedEntityData.defineId(Votary.class, EntityDataSerializers.INT);

    /** A glyph laid on the floor, bursting once its fuse burns down. */
    private record Glyph(Vec3 at, int fuse)
    {
    }

    private final FightParty fightParty = new FightParty();
    private final List<Glyph> glyphs = new ArrayList<>();
    private int cutTicks;
    private int blows;
    private int glyphCooldown = VotaryUnwinding.GLYPH_INTERVAL / 2;
    private int repath;

    /** Client only: ticks since its threads last reached the anchor, or -1 with none out. */
    public int unwindAge = -1;
    /** Client only: ticks since it last cast glyphs, or -1. */
    public int castAge = -1;
    /** Client only: ticks since it last stepped out of its veil, or -1. */
    public int veilAge = -1;

    public Votary(EntityType<? extends Votary> type, Level level)
    {
        super(type, level);
        xpReward = EXPERIENCE;
    }

    public static AttributeSupplier.Builder createAttributes()
    {
        return attributes(HEALTH, DAMAGE, SPEED)
                .add(Attributes.ARMOR, ARMOR)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.5)
                .add(Attributes.FOLLOW_RANGE, FOLLOW);
    }

    @Override
    protected MobSounds sounds()
    {
        return VoidHeartSounds.VOTARY;
    }

    @Override
    protected void registerGoals()
    {
        addIdleGoals(6);
        addPlayerTarget(false);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        super.defineSynchedData(builder);
        builder.define(DATA_UNWINDING, -1);
    }

    @Override
    public FightParty fightParty()
    {
        return fightParty;
    }

    /** Its strength comes from the bubble's depth, and its followers carry the party's size, so it doesn't grow with them. */
    @Override
    public double healthPerMate()
    {
        return 0;
    }

    /** @return the entity id of the anchor its threads are on, or -1 */
    public int unwindingId()
    {
        return entityData.get(DATA_UNWINDING);
    }

    public boolean isCut()
    {
        return cutTicks > 0;
    }

    /** The anchor it was sent at, while it stands in this level. */
    private @Nullable TrawlAnchorEntity anchor(ServerLevel level)
    {
        var id = getAttached(Visitations.ANCHOR);
        return id != null && level.getEntity(id) instanceof TrawlAnchorEntity anchor && anchor.isAlive() ? anchor : null;
    }

    @Override
    protected void customServerAiStep(ServerLevel level)
    {
        super.customServerAiStep(level);
        FightParties.tick(this);
        var anchor = anchor(level);
        if (cutTicks > 0)
            cutTicks--;
        tickUnwinding(level, anchor);
        tickGlyphs(level);
        keepRing(anchor);
    }

    private void tickUnwinding(ServerLevel level, @Nullable TrawlAnchorEntity anchor)
    {
        boolean holds = anchor != null && !anchor.isLocked() && cutTicks == 0 && distanceTo(anchor) <= VotaryUnwinding.REACH && hasLineOfSight(anchor);
        if (!holds)
        {
            if (unwindingId() >= 0)
                entityData.set(DATA_UNWINDING, -1);
            return;
        }
        if (unwindingId() != anchor.getId())
            entityData.set(DATA_UNWINDING, anchor.getId());
        getLookControl().setLookAt(anchor, 30, 30);
        anchor.unwind(1);
        if (tickCount % UNWIND_SOUND_TICKS == 0)
            level.playSound(null, anchor.getX(), anchor.getY(), anchor.getZ(), VoidHeartSounds.VOTARY_UNWIND, SoundSource.HOSTILE, 1.2F, 0.8F + random.nextFloat() * 0.1F);
    }

    /** Lays a glyph under each of the nearest players now and then, and burns down those it laid. */
    private void tickGlyphs(ServerLevel level)
    {
        for (int i = 0; i < glyphs.size(); i++)
        {
            var glyph = glyphs.get(i);
            int fuse = glyph.fuse() - 1;
            if (fuse <= 0)
            {
                burst(level, glyph.at());
                glyphs.remove(i--);
                continue;
            }
            glyphs.set(i, new Glyph(glyph.at(), fuse));
            if (fuse % GLYPH_MARK_TICKS == 0)
                mark(level, glyph.at(), fuse);
        }

        if (--glyphCooldown > 0)
            return;
        var players = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(VotaryUnwinding.GLYPH_REACH), EntitySelector.NO_CREATIVE_OR_SPECTATOR.and(
                player -> hasLineOfSight(player) && !UsherSeats.isSeated(player)));
        if (players.isEmpty())
        {
            glyphCooldown = VotaryUnwinding.GLYPH_INTERVAL / 4;
            return;
        }
        players.sort(Comparator.comparingDouble(this::distanceToSqr));
        for (var player : players.subList(0, Math.min(VotaryUnwinding.GLYPHS_AT_ONCE, players.size())))
            glyphs.add(new Glyph(player.position(), VotaryUnwinding.GLYPH_FUSE));
        glyphCooldown = VotaryUnwinding.GLYPH_INTERVAL;
        level.broadcastEntityEvent(this, EVENT_CAST);
        playSound(VoidHeartSounds.VOTARY_CAST, 1.4F, 0.9F + random.nextFloat() * 0.2F);
    }

    /** A ring of violet dust on the floor round the glyph, drawing in as its fuse burns down. */
    private void mark(ServerLevel level, Vec3 at, int fuse)
    {
        double radius = VotaryUnwinding.GLYPH_RADIUS * (0.6 + 0.4 * fuse / (double) VotaryUnwinding.GLYPH_FUSE);
        for (int point = 0; point < RING_POINTS; point++)
        {
            double angle = point * Mth.TWO_PI / RING_POINTS + fuse * 0.15;
            level.sendParticles(GLYPH_DUST, at.x + Math.cos(angle) * radius, at.y + 0.1, at.z + Math.sin(angle) * radius, 1, 0, 0, 0, 0);
        }
        level.sendParticles(ParticleTypes.WITCH, at.x, at.y + 0.2, at.z, 2, 0.3, 0.05, 0.3, 0);
    }

    /** The glyph bursts: whoever still stands in it is struck through their armour. */
    private void burst(ServerLevel level, Vec3 at)
    {
        float damage = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
        var zone = new AABB(at.x - VotaryUnwinding.GLYPH_RADIUS, at.y - 0.5, at.z - VotaryUnwinding.GLYPH_RADIUS,
                at.x + VotaryUnwinding.GLYPH_RADIUS, at.y + 2, at.z + VotaryUnwinding.GLYPH_RADIUS);
        for (var player : level.getEntitiesOfClass(Player.class, zone, EntitySelector.NO_CREATIVE_OR_SPECTATOR.and(player -> !UsherSeats.isSeated(player))))
        {
            if (player.position().multiply(1, 0, 1).distanceTo(at.multiply(1, 0, 1)) <= VotaryUnwinding.GLYPH_RADIUS)
                player.hurtServer(level, damageSources().indirectMagic(this, this), damage);
        }
        level.sendParticles(GLYPH_DUST, at.x, at.y + 0.6, at.z, 30, 0.6, 0.5, 0.6, 0.05);
        level.sendParticles(ParticleTypes.WITCH, at.x, at.y + 0.6, at.z, 16, 0.5, 0.6, 0.5, 0.1);
        level.playSound(null, at.x, at.y, at.z, VoidHeartSounds.VOTARY_BURST, SoundSource.HOSTILE, 1.3F, 0.9F + random.nextFloat() * 0.2F);
    }

    /** Walks back onto the ring round the anchor, its nearest point, whenever it strays off it or loses sight of the anchor. */
    private void keepRing(@Nullable TrawlAnchorEntity anchor)
    {
        if (anchor == null || --repath > 0)
            return;
        repath = REPATH_TICKS;
        var out = position().subtract(anchor.position()).multiply(1, 0, 1);
        double distance = out.length();
        if (distance >= VotaryUnwinding.KEEP_MIN && distance <= VotaryUnwinding.KEEP_MAX && hasLineOfSight(anchor))
        {
            getNavigation().stop();
            return;
        }
        var way = distance < 1e-3 ? new Vec3(1, 0, 0) : out.scale(1 / distance);
        var spot = anchor.position().add(way.scale((VotaryUnwinding.KEEP_MIN + VotaryUnwinding.KEEP_MAX) / 2));
        getNavigation().moveTo(spot.x, anchor.getY(), spot.z, WALK_SPEED);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage)
    {
        boolean hurt = super.hurtServer(level, source, damage);
        if (!hurt || isDeadOrDying() || source.getEntity() == null)
            return hurt;
        cutTicks = VotaryUnwinding.CUT_TICKS;
        if (unwindingId() >= 0)
        {
            entityData.set(DATA_UNWINDING, -1);
            level.broadcastEntityEvent(this, EVENT_CUT);
            playSound(VoidHeartSounds.VOTARY_CUT, 1.2F, 1.0F + random.nextFloat() * 0.2F);
        }
        if (VotaryUnwinding.veils(++blows))
            veil(level);
        return hurt;
    }

    /** Steps away round the anchor in a fold of its veil, to a spot it can stand on the ring. */
    public void veil(ServerLevel level)
    {
        var anchor = anchor(level);
        var around = anchor != null ? anchor.position() : position();
        var from = position();
        for (int attempt = 0; attempt < VEIL_TRIES; attempt++)
        {
            double angle = random.nextDouble() * Mth.TWO_PI;
            double radius = VotaryUnwinding.KEEP_MIN + random.nextDouble() * (VotaryUnwinding.KEEP_MAX - VotaryUnwinding.KEEP_MIN);
            var spot = standingSpot(level, around.x + Math.cos(angle) * radius, around.y, around.z + Math.sin(angle) * radius);
            if (spot == null || spot.distanceToSqr(from) < 9 || !mayGoTo(spot))
                continue;
            level.sendParticles(ParticleTypes.WITCH, from.x, from.y + 1.1, from.z, 24, 0.3, 0.7, 0.3, 0.05);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, from.x, from.y + 1.1, from.z, 30, 0.3, 0.7, 0.3, 0.05);
            teleportTo(spot.x, spot.y, spot.z);
            getNavigation().stop();
            level.broadcastEntityEvent(this, EVENT_VEIL);
            level.playSound(null, from.x, from.y, from.z, VoidHeartSounds.VOTARY_VEIL, SoundSource.HOSTILE, 1.4F, 1);
            playSound(VoidHeartSounds.VOTARY_VEIL, 1.4F, 1.2F);
            return;
        }
    }

    /** @return where it can stand at that column, near that height, or null */
    private @Nullable Vec3 standingSpot(ServerLevel level, double x, double y, double z)
    {
        var pos = BlockPos.containing(x, y + 3, z).mutable();
        for (int step = 0; step < 8; step++, pos.move(0, -1, 0))
        {
            var below = pos.below();
            if (level.getBlockState(below).getCollisionShape(level, below).isEmpty())
                continue;
            var feet = new Vec3(x, pos.getY(), z);
            if (level.noCollision(this, getDimensions(getPose()).makeBoundingBox(feet)) && level.getFluidState(pos).isEmpty())
                return feet;
        }
        return null;
    }

    @Override
    public void handleEntityEvent(byte event)
    {
        switch (event)
        {
            case EVENT_CAST -> castAge = 0;
            case EVENT_VEIL -> veilAge = 0;
            case EVENT_CUT -> unwindAge = -1;
            default -> super.handleEntityEvent(event);
        }
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor)
    {
        super.onSyncedDataUpdated(accessor);
        if (DATA_UNWINDING.equals(accessor))
            unwindAge = unwindingId() >= 0 ? 0 : -1;
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!level().isClientSide())
            return;
        if (unwindAge >= 0)
            unwindAge++;
        if (castAge >= 0 && ++castAge > 20)
            castAge = -1;
        if (veilAge >= 0 && ++veilAge > 20)
            veilAge = -1;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output)
    {
        super.addAdditionalSaveData(output);
        output.putInt("CutTicks", cutTicks);
        output.putInt("Blows", blows);
        output.store("Party", FightParty.CODEC, fightParty);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input)
    {
        super.readAdditionalSaveData(input);
        cutTicks = input.getIntOr("CutTicks", 0);
        blows = input.getIntOr("Blows", 0);
        input.read("Party", FightParty.CODEC).ifPresent(fightParty::copyFrom);
    }
}
