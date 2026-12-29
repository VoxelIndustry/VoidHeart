package net.voxelindustry.voidheart.common.invasion.overgrowth;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.Allele;
import net.voxelindustry.voidheart.common.content.glebe.Locus;
import net.voxelindustry.voidheart.common.content.glebe.SickleItem;
import net.voxelindustry.voidheart.common.invasion.InvasionContent;
import org.jspecify.annotations.Nullable;

/**
 * What stands in the world for a garden's bud: its stem, its head being a {@link GardenBudHead} of its own. {@link OvergrowthState} keeps the bud itself and
 * tells this how it fares, and each client goes on from what it was last told. Never saved.
 */
public class GardenBud extends Entity implements Headed
{
    private static final EntityDataAccessor<Integer> DATA_GROWN  = SynchedEntityData.defineId(GardenBud.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FALLEN = SynchedEntityData.defineId(GardenBud.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_HELD   = SynchedEntityData.defineId(GardenBud.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_SEED   = SynchedEntityData.defineId(GardenBud.class, EntityDataSerializers.INT);
    /** Its three strains' feeds by their places among them, a byte each. */
    private static final EntityDataAccessor<Integer> DATA_FEEDS  = SynchedEntityData.defineId(GardenBud.class, EntityDataSerializers.INT);

    /** How often clients are told how far it has grown, how fast it turns to face somebody, in degrees a tick, and how much of the way a client eases. */
    private static final int   TOLD_EVERY = 20;
    private static final float TURNS = 2.5F, EASES = 0.2F;
    private static final float STEM_WIDE = 0.8F;
    /** How small a head nobody bumps into, half its width in blocks. */
    private static final float SOLID_FROM = 0.45F;

    private int   grown, fallen = -1;
    private float yaw, yawBefore, gaze, gazeBefore;
    private @Nullable GardenBudHead head;

    public GardenBud(EntityType<? extends GardenBud> type, Level level)
    {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static GardenBud stand(ServerLevel level, OvergrowthState.Bud bud)
    {
        var standing = new GardenBud(InvasionContent.GARDEN_BUD, level);
        standing.snapTo(Vec3.atBottomCenterOf(bud.spot), Math.floorMod(bud.seed, 360) - 180, 0);
        int feeds = 0;
        for (int i = 0; i < 3; i++)
            feeds |= (Allele.of(Locus.FEED).indexOf(bud.strains.get(Math.min(i, bud.strains.size() - 1)).expressed(Locus.FEED)) & 0xFF) << i * 8;
        standing.entityData.set(DATA_FEEDS, feeds);
        standing.entityData.set(DATA_SEED, bud.seed);
        standing.follow(bud);
        level.addFreshEntity(standing);
        return standing;
    }

    /** Takes after the bud it stands for. */
    void follow(OvergrowthState.Bud bud)
    {
        boolean jumped = Math.abs(bud.grown - entityData.get(DATA_GROWN)) >= TOLD_EVERY;
        grown = bud.grown;
        fallen = bud.fallen;
        if (jumped || bud.held != entityData.get(DATA_HELD))
            entityData.set(DATA_GROWN, bud.grown);
        entityData.set(DATA_HELD, bud.held);
        if (bud.fallen < 0 != entityData.get(DATA_FALLEN) < 0 || bud.fallen % TOLD_EVERY == 0)
            entityData.set(DATA_FALLEN, bud.fallen);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder)
    {
        builder.define(DATA_GROWN, 0);
        builder.define(DATA_FALLEN, -1);
        builder.define(DATA_HELD, false);
        builder.define(DATA_SEED, 0);
        builder.define(DATA_FEEDS, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key)
    {
        super.onSyncedDataUpdated(key);
        if (!level().isClientSide())
            return;
        // A client a tick or two ahead or behind goes on as it was
        if (DATA_GROWN.equals(key) && (held() || Math.abs(grown - entityData.get(DATA_GROWN)) > 5))
            grown = entityData.get(DATA_GROWN);
        if (DATA_FALLEN.equals(key) && (fallen < 0 || entityData.get(DATA_FALLEN) < 0))
            fallen = entityData.get(DATA_FALLEN);
    }

    @Override
    public void tick()
    {
        super.tick();
        if (tickCount == 1)
        {
            yaw = yawBefore = getYRot();
            gaze = gazeBefore = -getXRot();
        }
        if (level() instanceof ServerLevel level)
        {
            face(level);
            // Its box and its head's go by where it really looks
            yaw = yawBefore = getYRot();
            gaze = gazeBefore = -getXRot();
            if (fallen < 0 && (head == null || head.isRemoved()))
                head = GardenBudHead.on(level, this);
        }
        else
        {
            yawBefore = yaw;
            gazeBefore = gaze;
            yaw = Mth.rotLerp(EASES, yaw, getYRot());
            gaze = Mth.lerp(EASES, gaze, -getXRot());
            if (fallen >= 0)
                fallen++;
            else if (!held() && grown < BudPosture.GROWS)
                grown++;
        }
        if (tickCount % 10 == 0)
            refreshDimensions();
    }

    /** Turns on the nearest player in its last minute, slowly. */
    private void face(ServerLevel level)
    {
        if (fallen >= 0 || grown < BudPosture.GROWS - BudPosture.FACES)
            return;
        var from = headAt();
        var player = GardenBuds.faced(level, from);
        if (player == null)
            return;
        var to = player.getEyePosition().subtract(from);
        setYRot(Mth.approachDegrees(getYRot(), (float) Math.toDegrees(Math.atan2(-to.x, to.z)), TURNS));
        setXRot(Mth.approach(getXRot(), (float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())), TURNS));
    }

    public BudPosture posture(float partialTicks)
    {
        return BudPosture.at(grown(partialTicks), Mth.lerp(partialTicks, gazeBefore, gaze));
    }

    public float grown(float partialTicks)
    {
        return held() || fallen >= 0 || level().isClientSide() && grown >= BudPosture.GROWS ? grown : grown + partialTicks;
    }

    /** What its swelling goes by: its growth, or its own age while it is kept as it is. */
    public float beat(float partialTicks)
    {
        return held() ? tickCount + partialTicks : grown(partialTicks);
    }

    /** For how long it has been cut, or below 0 while it stands. */
    public float fallen(float partialTicks)
    {
        return fallen < 0 ? -1 : fallen + partialTicks;
    }

    public float yaw(float partialTicks)
    {
        return Mth.rotLerp(partialTicks, yawBefore, yaw);
    }

    public int seed()
    {
        return entityData.get(DATA_SEED);
    }

    /** The feed of one of its three strains. */
    public Allele feed(int strain)
    {
        var feeds = Allele.of(Locus.FEED);
        return feeds.get(Math.min(entityData.get(DATA_FEEDS) >> strain * 8 & 0xFF, feeds.size() - 1));
    }

    private boolean held()
    {
        return entityData.get(DATA_HELD);
    }

    private BudPosture stands()
    {
        return BudPosture.at(grown, gaze);
    }

    @Override
    public Vec3 headAt()
    {
        var posture = stands();
        return position().add(ahead(posture.headOut())).add(0, posture.headUp(), 0);
    }

    /** Where its head comes to lie once cut: under where it hung, a little to one side. */
    Vec3 fallenAt()
    {
        var posture = stands();
        return position().add(ahead(posture.headOut())).add(ahead(1).yRot(-Mth.HALF_PI).scale(BudFall.rolls(posture.radius()))).add(0, posture.radius() / 16, 0);
    }

    private Vec3 ahead(float far)
    {
        return new Vec3(0, 0, far).yRot(-yaw * Mth.DEG_TO_RAD);
    }

    @Override
    public EntityDimensions headSize()
    {
        var posture = stands();
        return EntityDimensions.scalable(posture.radius() * 2.2F / 16, posture.headTall());
    }

    @Override
    public boolean headed()
    {
        return fallen < 0;
    }

    @Override
    public boolean headSolid()
    {
        return headSize().width() / 2 >= SOLID_FROM;
    }

    @Override
    public EntityDimensions getDimensions(Pose pose)
    {
        return EntityDimensions.scalable(STEM_WIDE, stands().stemTall());
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount)
    {
        return GardenBuds.struck(level, this, source, amount);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 at)
    {
        var held = player.getItemInHand(hand);
        if (fallen >= 0 || !(held.getItem() instanceof SickleItem))
            return super.interact(player, hand, at);
        if (!(level() instanceof ServerLevel level))
            return InteractionResult.SUCCESS;
        if (!GardenBuds.cut(level, this))
            return InteractionResult.FAIL;
        held.hurtAndBreak(1, player, hand.asEquipmentSlot());
        return InteractionResult.SUCCESS_SERVER;
    }

    @Override
    public boolean isPickable()
    {
        return fallen < 0;
    }

    @Override
    public boolean isPushable()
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
