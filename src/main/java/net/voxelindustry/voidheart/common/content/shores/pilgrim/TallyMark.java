package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.rune.RuneAct;
import net.voxelindustry.voidheart.common.content.shores.mark.TallyFields;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.FieldCount;
import org.jspecify.annotations.Nullable;

/**
 * The Tallyman's mark on a player: a count of five strokes over their head that runs down a stroke at a time, as {@link TallymanPattern} times it. Struck
 * off at a lit tally stone ({@link Tallyman}), it is gone; run out, it becomes the blow, the stroke across the count, raised over where they stood for a
 * beat and then brought down on whoever is still there. It follows its player as it counts and is still once it falls. It is never saved and nothing can
 * strike it.
 * <p>
 * The Tallyman's Ledger keeps its count of its carrier's blows the same way ({@link TallymansLedger}): over the foe they strike, a stroke a blow, the line
 * drawn across at the fifth before it strikes again.
 * <p>
 * The Tallyman's stelae fields count whoever lingers among them with it too ({@link TallyFields}): the same count, fading once its player leaves the
 * field, and run out, telling the dominion's muster where they stood rather than falling.
 */
public class TallyMark extends Entity
{
    private static final EntityDataAccessor<Integer> DATA_TARGET   = SynchedEntityData.defineId(TallyMark.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STROKES  = SynchedEntityData.defineId(TallyMark.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_STRIKING = SynchedEntityData.defineId(TallyMark.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_FALLING  = SynchedEntityData.defineId(TallyMark.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_LEDGER   = SynchedEntityData.defineId(TallyMark.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> DATA_LITANY   = SynchedEntityData.defineId(TallyMark.class, EntityDataSerializers.BOOLEAN);

    /** A litany's count: ticks a stroke lasts, and the blow it brings down. */
    public static final int   LITANY_STROKE_TICKS = 16;
    public static final float LITANY_DAMAGE       = 12;

    /** Green motes along the way from a struck-off count to the stone that took it, and dust thrown up where the blow lands. */
    private static final int    GLINT      = 0x9CF6B5;
    private static final int    LITANY_GLINT = 0x7FB8FF;
    private static final int    TRAIL      = 12;
    private static final int    DUST       = 24;
    private static final double HEAD_ABOVE = 0.7;

    private @Nullable Tallyman keeper;
    /** For a field's count, whether it is one, and how long its player has stood off the field. */
    private boolean            field;
    private int                offField;
    /** For a litany's count, the rune that laid it, which judges whom its blow reaches and how hard it lands. */
    private @Nullable RuneAct  litany;
    /** For a ledger's count, whose it is, when their last counted blow landed, and when and how hard its fifth strikes again. */
    private @Nullable Player   carrier;
    private long               lastBlow;
    private long               closedAt;
    private long               againAt;
    private float              againDamage;
    private int                strokeIn;
    private int                blowAge;
    /** On the client, the tick it was first seen falling, or -1. */
    private int                fellAt = -1;
    /** On the client, how many strokes it last had, and the tick it last lost one. */
    private int                seenStrokes = TallymanPattern.STROKES;
    private int                lostAt      = Integer.MIN_VALUE / 2;

    public TallyMark(EntityType<? extends TallyMark> type, Level level)
    {
        super(type, level);
        noPhysics = true;
    }

    /** Marks a player for a keeper, a whole count over their head. */
    public static TallyMark mark(ServerLevel level, Tallyman keeper, Player target)
    {
        var mark = new TallyMark(VoidHeartEntities.TALLY_MARK, level);
        mark.keeper = keeper;
        mark.entityData.set(DATA_TARGET, target.getId());
        mark.strokeIn = TallymanPattern.strokeTicks(keeper.broken());
        mark.setPos(target.getX(), target.getY(), target.getZ());
        level.addFreshEntity(mark);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), VoidHeartSounds.TALLYMAN_MARK, SoundSource.HOSTILE, 1.5F, 1);
        return mark;
    }

    /** The blow alone, with no count before it: raised over a place for its beat, then brought down. */
    public static TallyMark stroke(ServerLevel level, Tallyman keeper, Vec3 at)
    {
        var mark = new TallyMark(VoidHeartEntities.TALLY_MARK, level);
        mark.keeper = keeper;
        mark.entityData.set(DATA_STROKES, 0);
        mark.seenStrokes = 0;
        mark.setPos(at);
        mark.fall(level);
        level.addFreshEntity(mark);
        return mark;
    }

    /** A ledger's count of a carrier's blows on a foe, its first stroke laid. */
    public static TallyMark ledger(ServerLevel level, Player carrier, Entity foe)
    {
        var mark = new TallyMark(VoidHeartEntities.TALLY_MARK, level);
        mark.carrier = carrier;
        mark.lastBlow = level.getGameTime();
        mark.entityData.set(DATA_LEDGER, true);
        mark.entityData.set(DATA_TARGET, foe.getId());
        mark.entityData.set(DATA_STROKES, 1);
        mark.setPos(foe.getX(), foe.getY(), foe.getZ());
        level.addFreshEntity(mark);
        return mark;
    }

    /** A stelae field's count on a player lingering among its stelae, a whole count over their head. */
    public static TallyMark field(ServerLevel level, Player target)
    {
        var mark = new TallyMark(VoidHeartEntities.TALLY_MARK, level);
        mark.field = true;
        mark.entityData.set(DATA_TARGET, target.getId());
        mark.strokeIn = FieldCount.STROKE_TICKS;
        mark.setPos(target.getX(), target.getY(), target.getZ());
        level.addFreshEntity(mark);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), VoidHeartSounds.TALLYMAN_MARK, SoundSource.HOSTILE, 1, 1.1F);
        return mark;
    }

    /** Whether it is a stelae field's count rather than the Tallyman's own mark; known on the server only. */
    public boolean isField()
    {
        return field;
    }

    /** The Tallyman's Count, a litany's mark on any creature: its count runs down on its own, then its blow falls from the caster's rune. */
    public static TallyMark litany(ServerLevel level, RuneAct act, LivingEntity target)
    {
        var mark = new TallyMark(VoidHeartEntities.TALLY_MARK, level);
        mark.litany = act;
        mark.entityData.set(DATA_LITANY, true);
        mark.entityData.set(DATA_TARGET, target.getId());
        mark.strokeIn = LITANY_STROKE_TICKS;
        mark.setPos(target.getX(), target.getY(), target.getZ());
        level.addFreshEntity(mark);
        level.playSound(null, target.getX(), target.getY(), target.getZ(), VoidHeartSounds.TALLYMAN_MARK, SoundSource.PLAYERS, 1.2F, 1.3F);
        return mark;
    }

    /** Whether it is the Tallyman's Count a litany laid rather than the Tallyman's own mark. */
    public boolean isLitany()
    {
        return entityData.get(DATA_LITANY);
    }

    /** Whether a litany's count already hangs over this creature. */
    public boolean countsDown(Entity creature)
    {
        return isLitany() && !falling() && !isRemoved() && entityData.get(DATA_TARGET) == creature.getId();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_TARGET, -1);
        builder.define(DATA_STROKES, TallymanPattern.STROKES);
        builder.define(DATA_STRIKING, 0);
        builder.define(DATA_FALLING, false);
        builder.define(DATA_LEDGER, false);
        builder.define(DATA_LITANY, false);
    }

    /** Whether it is a ledger's count of its carrier's blows rather than the Tallyman's mark. */
    public boolean isLedger()
    {
        return entityData.get(DATA_LEDGER);
    }

    /** A ledger's count: whether it is a carrier's count of a foe. */
    public boolean counts(Player carrier, Entity foe)
    {
        return isLedger() && !isRemoved() && this.carrier == carrier && entityData.get(DATA_TARGET) == foe.getId();
    }

    /** A ledger's count: when its last blow landed, whether it closed on its fifth, and whether that fifth is yet to strike again. */
    public long lastBlow()
    {
        return lastBlow;
    }

    public boolean closed()
    {
        return closedAt != 0;
    }

    public boolean owesAgain()
    {
        return againAt != 0;
    }

    /** A ledger's count: another blow lands, to this count. */
    public void counted(int strokes, long now)
    {
        entityData.set(DATA_STROKES, strokes);
        lastBlow = now;
    }

    /** A ledger's count closes on its fifth blow: the line drawn across it, it strikes again a moment later as hard. */
    public void close(long now, float damage)
    {
        closedAt = now;
        againAt = now + LedgerCount.AGAIN_AFTER;
        againDamage = damage;
        entityData.set(DATA_STRIKING, TallymanPattern.STRIKE_TICKS);
    }

    /** Whom it marks, while it counts. */
    public @Nullable Entity target()
    {
        int id = entityData.get(DATA_TARGET);
        return id < 0 ? null : level().getEntity(id);
    }

    public boolean marks(Player player)
    {
        return !falling() && !isLedger() && !isLitany() && entityData.get(DATA_TARGET) == player.getId();
    }

    /** How many strokes its count has left. */
    public int strokes()
    {
        return entityData.get(DATA_STROKES);
    }

    /** How long its player has stood at a lit stone striking it off, out of {@link TallymanPattern#STRIKE_TICKS}. */
    public int striking()
    {
        return entityData.get(DATA_STRIKING);
    }

    /** Whether its count ran out and it is the blow now. */
    public boolean falling()
    {
        return entityData.get(DATA_FALLING);
    }

    /** On the client, ticks since it was first seen falling, with the part of the next one passed; on the server, since its count ran out. */
    public float blowAge(float partialTicks)
    {
        if (!level().isClientSide())
            return blowAge + partialTicks;
        return fellAt < 0 ? 0 : tickCount - fellAt + partialTicks;
    }

    /** On the client, how much is left of the stroke it lost last, fading out over a few ticks from 1. */
    public float lostFade(float partialTicks, int fadeTicks)
    {
        return Math.clamp(1 - (tickCount - lostAt + partialTicks) / fadeTicks, 0F, 1F);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (!(level() instanceof ServerLevel level))
        {
            if (falling() && fellAt < 0)
                fellAt = tickCount;
            if (strokes() < seenStrokes)
                lostAt = tickCount;
            seenStrokes = strokes();
            return;
        }
        if (isLedger())
        {
            tickLedger(level);
            return;
        }
        if (isLitany())
        {
            tickLitany(level);
            return;
        }
        if (field)
        {
            tickField(level);
            return;
        }
        if (keeper == null || !keeper.isAlive() || !keeper.isAwake())
        {
            discard();
            return;
        }
        if (falling())
        {
            blowAge++;
            if (blowAge == TallymanPattern.BLOW_BEAT + TallymanPattern.BLOW_FALL)
                slam(level);
            if (blowAge >= TallymanPattern.BLOW_BEAT + TallymanPattern.BLOW_FALL + TallymanPattern.BLOW_LIES)
                discard();
            return;
        }
        if (!(target() instanceof Player player) || !player.isAlive() || player.isSpectator())
        {
            discard();
            return;
        }
        setPos(player.getX(), player.getY(), player.getZ());
        if (--strokeIn > 0)
            return;
        int strokes = strokes() - 1;
        entityData.set(DATA_STROKES, strokes);
        strokeIn = TallymanPattern.strokeTicks(keeper.broken());
        if (strokes > 0)
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.TALLY_STROKE, SoundSource.HOSTILE, 1, 1.4F - strokes * 0.08F);
        else
            fall(level);
    }

    /** A litany's count rides its creature until it runs out, then falls where the creature stands; a creature gone before then takes its count with it. */
    private void tickLitany(ServerLevel level)
    {
        if (litany == null)
        {
            discard();
            return;
        }
        if (falling())
        {
            blowAge++;
            if (blowAge == TallymanPattern.BLOW_BEAT + TallymanPattern.BLOW_FALL)
                slam(level);
            if (blowAge >= TallymanPattern.BLOW_BEAT + TallymanPattern.BLOW_FALL + TallymanPattern.BLOW_LIES)
                discard();
            return;
        }
        if (!(target() instanceof LivingEntity living) || !living.isAlive() || living.isSpectator())
        {
            discard();
            return;
        }
        setPos(living.getX(), living.getY(), living.getZ());
        if (--strokeIn > 0)
            return;
        int strokes = strokes() - 1;
        entityData.set(DATA_STROKES, strokes);
        strokeIn = LITANY_STROKE_TICKS;
        if (strokes > 0)
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.TALLY_STROKE, SoundSource.PLAYERS, 0.9F, 1.6F - strokes * 0.08F);
        else
            fall(level);
    }

    /** A field's count rides its player while they stay on the field and fades once they leave it a moment; run out, it tells the muster of them. */
    private void tickField(ServerLevel level)
    {
        if (!(target() instanceof ServerPlayer player) || !player.isAlive() || player.isSpectator() || player.isCreative())
        {
            discard();
            return;
        }
        setPos(player.getX(), player.getY(), player.getZ());
        offField = TallyFields.among(level, player) ? 0 : offField + 1;
        if (offField >= FieldCount.FADE_TICKS)
        {
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.TALLY_STRUCK, SoundSource.HOSTILE, 0.6F, 0.7F);
            discard();
            return;
        }
        if (--strokeIn > 0)
            return;
        int strokes = strokes() - 1;
        entityData.set(DATA_STROKES, strokes);
        strokeIn = FieldCount.STROKE_TICKS;
        if (strokes > 0)
        {
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.TALLY_STROKE, SoundSource.HOSTILE, 1, 1.4F - strokes * 0.08F);
            return;
        }
        TallyFields.tallied(level, player);
        discard();
    }

    /** A ledger's count rides its foe until it lapses, or its fifth strikes again and it stays a moment closed. */
    private void tickLedger(ServerLevel level)
    {
        var foe = target();
        if (carrier == null || carrier.isRemoved() || !(foe instanceof net.minecraft.world.entity.LivingEntity living) || !living.isAlive())
        {
            discard();
            return;
        }
        setPos(foe.getX(), foe.getY(), foe.getZ());
        long now = level.getGameTime();
        if (againAt != 0 && now >= againAt)
        {
            againAt = 0;
            TallymansLedger.strikeAgain(level, carrier, living, againDamage);
        }
        if (closed() ? now - closedAt >= LedgerCount.AGAIN_AFTER + LedgerCount.CLOSES : now - lastBlow > LedgerCount.LAPSE)
            discard();
    }

    /** Its count ran out: it stops where its player stood, raised over the place for a beat. */
    private void fall(ServerLevel level)
    {
        entityData.set(DATA_FALLING, true);
        entityData.set(DATA_STRIKING, 0);
        blowAge = 0;
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.TALLY_FALL, isLitany() ? SoundSource.PLAYERS : SoundSource.HOSTILE, 2, 0.7F);
    }

    /** It comes down on every player still within its reach, from its keeper's hand. */
    private void slam(ServerLevel level)
    {
        if (litany != null)
        {
            slamLitany(level, litany);
            return;
        }
        var box = new AABB(position(), position()).inflate(TallymanPattern.BLOW_REACH, TallymanPattern.BLOW_ABOVE, TallymanPattern.BLOW_REACH);
        DamageSource source = keeper != null && keeper.isAlive() ? keeper.blow(this) : level.damageSources().magic();
        for (var player : level.getEntitiesOfClass(Player.class, box, player -> player.isAlive() && !player.isSpectator() && !player.isCreative()))
        {
            if (!TallymanPattern.hits(getX(), getY(), getZ(), player.getX(), player.getY(), player.getZ()))
                continue;
            player.hurtServer(level, source, TallymanPattern.BLOW_DAMAGE);
            var away = new Vec3(player.getX() - getX(), 0, player.getZ() - getZ());
            away = away.lengthSqr() < 0.01 ? Vec3.ZERO : away.normalize().scale(TallymanPattern.BLOW_THROW);
            player.push(away.x, 0.3, away.z);
            player.syncVelocity = true;
        }
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.1, getZ(), DUST, TallymanPattern.BLOW_REACH * 0.5, 0.05, TallymanPattern.BLOW_REACH * 0.5,
                0.05);
        level.sendParticles(new DustParticleOptions(GLINT, 1.2F), getX(), getY() + 0.3, getZ(), DUST, TallymanPattern.BLOW_REACH * 0.6, 0.2,
                TallymanPattern.BLOW_REACH * 0.6, 0.02);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.TALLY_SLAM, SoundSource.HOSTILE, 2.5F, 0.8F);
    }

    /** A litany's blow comes down on every creature its rune reaches still standing where its count ran out. */
    private void slamLitany(ServerLevel level, RuneAct act)
    {
        var box = new AABB(position(), position()).inflate(TallymanPattern.BLOW_REACH, TallymanPattern.BLOW_ABOVE, TallymanPattern.BLOW_REACH);
        for (var living : level.getEntitiesOfClass(LivingEntity.class, box, act::reaches))
        {
            if (!TallymanPattern.hits(getX(), getY(), getZ(), living.getX(), living.getY(), living.getZ()))
                continue;
            if (act.lands(living, this, LITANY_DAMAGE))
            {
                var away = new Vec3(living.getX() - getX(), 0, living.getZ() - getZ());
                away = away.lengthSqr() < 0.01 ? Vec3.ZERO : away.normalize().scale(TallymanPattern.BLOW_THROW);
                living.push(away.x, 0.3, away.z);
                living.syncVelocity = true;
            }
        }
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.1, getZ(), DUST, TallymanPattern.BLOW_REACH * 0.5, 0.05, TallymanPattern.BLOW_REACH * 0.5,
                0.05);
        level.sendParticles(new DustParticleOptions(LITANY_GLINT, 1.2F), getX(), getY() + 0.3, getZ(), DUST, TallymanPattern.BLOW_REACH * 0.6, 0.2,
                TallymanPattern.BLOW_REACH * 0.6, 0.02);
        level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.TALLY_SLAM, SoundSource.PLAYERS, 2, 0.95F);
    }

    /** Its keeper marked its player again: the count runs on a couple of strokes. */
    public void hasten()
    {
        if (falling() || keeper == null)
            return;
        entityData.set(DATA_STROKES, TallymanPattern.hasten(strokes()));
        strokeIn = TallymanPattern.strokeTicks(keeper.broken());
        if (level() instanceof ServerLevel level)
            level.playSound(null, getX(), getY(), getZ(), VoidHeartSounds.TALLYMAN_MARK, SoundSource.HOSTILE, 1.5F, 1.3F);
    }

    /** Its player stands at a lit stone this tick, or doesn't, and their striking runs on or fades. */
    public void strike(boolean atStone)
    {
        int striking = striking();
        entityData.set(DATA_STRIKING, atStone ? striking + 1 : Math.max(0, striking - TallymanPattern.STRIKE_FADES));
    }

    /** Its count is struck off at a stone: green motes run from over its player's head to the stone, and it is gone. */
    public void strikeOff(ServerLevel level, BlockPos stone)
    {
        double fromY = getY() + (target() != null ? target().getBbHeight() : 1.8) + HEAD_ABOVE;
        for (int i = 0; i <= TRAIL; i++)
        {
            double t = i / (double) TRAIL;
            level.sendParticles(new DustParticleOptions(GLINT, 0.8F), getX() + (stone.getX() + 0.5 - getX()) * t, fromY + (stone.getY() + 0.5 - fromY) * t,
                    getZ() + (stone.getZ() + 0.5 - getZ()) * t, 1, 0.03, 0.03, 0.03, 0);
        }
        level.playSound(null, stone.getX() + 0.5, stone.getY() + 0.5, stone.getZ() + 0.5, VoidHeartSounds.TALLY_STRUCK, SoundSource.BLOCKS, 1.5F, 1.2F);
        discard();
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
