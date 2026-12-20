package net.voxelindustry.voidheart.common.content.trawler.visitation;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Prediction;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.voxelindustry.voidheart.common.content.armillary.ArmillaryConnections;
import net.voxelindustry.voidheart.common.content.fight.PartyBoss;
import net.voxelindustry.voidheart.common.content.mob.EliteMobs;
import net.voxelindustry.voidheart.common.content.mob.EyeMaw;
import net.voxelindustry.voidheart.common.content.trawler.TrawlAnchorEntity;
import net.voxelindustry.voidheart.common.content.trawler.TrawlHauls;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.util.VoidVoice;
import net.voxelindustry.voidheart.common.world.dungeon.DungeonAddress;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Brings a visitation into the world at its anchor: each visitor taken shape, its head strengthened for the bubble's depth and tied to the anchor, and
 * the head's fall told to the anchor and rewarded to everyone who fought it.
 */
public final class Visitations
{
    /** The anchor a visitation's head was sent at, so its fall can be told to it. */
    public static final AttachmentType<UUID> ANCHOR = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "visitation_anchor"),
            builder -> builder.persistent(UUIDUtil.CODEC));

    private static final Identifier HEALTH_MODIFIER = Identifier.fromNamespaceAndPath(MODID, "visitation_health");
    private static final Identifier DAMAGE_MODIFIER = Identifier.fromNamespaceAndPath(MODID, "visitation_damage");
    /** How far from the anchor players hear the visitation called and are told whose it is. */
    private static final double ANNOUNCE_RANGE = 64;
    /** Ticks between looks for what the ledger keeps in bubbles that have closed. */
    private static final int FORGET_INTERVAL = 200;

    // Maws loaded since the last tick, looked up in the ledger once the level ticks rather than while it loads them
    private static final List<EyeMaw> LOADED = new ArrayList<>();

    private Visitations()
    {
    }

    public static void register()
    {
        ServerLivingEntityEvents.AFTER_DEATH.register(Visitations::onDeath);
        ServerEntityEvents.ENTITY_LOAD.register((entity, level) ->
        {
            if (entity instanceof EyeMaw maw && maw.wasSpat() && level.dimension() == VoidDungeons.WORLD_KEY)
                LOADED.add(maw);
        });
        ServerTickEvents.END_LEVEL_TICK.register(level ->
        {
            if (level.dimension() == VoidDungeons.WORLD_KEY)
                settle(level);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> LOADED.clear());
        UsherSeats.register();
    }

    public static EntityType<? extends Mob> type(Visitor visitor)
    {
        return switch (visitor)
        {
            case GLUTTON -> VoidHeartEntities.GLUTTON;
            case LESSER_SHOGGOTH -> VoidHeartEntities.LESSER_SHOGGOTH;
            case GYRE -> VoidHeartEntities.GYRE;
            case EYE_MAW -> VoidHeartEntities.EYE_MAW;
            case LARGE_EYE_MAW -> VoidHeartEntities.LARGE_EYE_MAW;
            case VOTARY -> VoidHeartEntities.VOTARY;
            case FALLEN_GUARD -> VoidHeartEntities.FALLEN_GUARD;
            case FALLEN_HALLEBARDIER -> VoidHeartEntities.FALLEN_HALLEBARDIER;
            case FALLEN_KNIGHT -> VoidHeartEntities.FALLEN_KNIGHT;
            case USHER -> VoidHeartEntities.USHER;
            case WRAITH -> VoidHeartEntities.WRAITH;
            case WRAITH_SCARAB -> VoidHeartEntities.WRAITH_SCARAB;
            case WRAITH_BEAST -> VoidHeartEntities.WRAITH_BEAST;
        };
    }

    /** Whether a visitor has room to take shape here, out of fire and fluid. */
    public static boolean canStand(ServerLevel level, BlockPos pos, Visitor visitor)
    {
        var ground = level.getBlockState(pos.below());
        if (ground.is(Blocks.MAGMA_BLOCK) || ground.is(BlockTags.CAMPFIRES) || !level.getFluidState(pos).isEmpty() || !level.getFluidState(pos.above()).isEmpty())
            return false;
        return level.noCollision(type(visitor).getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5));
    }

    /**
     * @return the visitor, already in the world, or null if it could not take shape
     */
    public static @Nullable Mob summon(ServerLevel level, Visitation.Arrival arrival, BlockPos pos, int depth, TrawlAnchorEntity anchor)
    {
        var mob = type(arrival.visitor()).create(level, EntitySpawnReason.EVENT);
        if (mob == null)
            return null;
        float yaw = level.getRandom().nextFloat() * 360;
        mob.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        mob.setPersistenceRequired();
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), EntitySpawnReason.EVENT, null);
        if (arrival.elite() != null)
            EliteMobs.make(mob, arrival.elite());
        if (arrival.visitor().head)
        {
            strengthen(mob, depth);
            mob.setAttached(ANCHOR, anchor.getUUID());
            if (mob instanceof Gyre gyre)
                gyre.setDepth(depth);
            else if (mob instanceof Usher usher)
                usher.setDepth(depth);
        }
        level.addFreshEntityWithPassengers(mob);
        return mob;
    }

    /** Raises a head's health and blows for a bubble that deep, before it joins the world. */
    public static void strengthen(Mob mob, int depth)
    {
        addModifier(mob, Attributes.MAX_HEALTH, HEALTH_MODIFIER, Visitation.headHealth(depth) - 1);
        addModifier(mob, Attributes.ATTACK_DAMAGE, DAMAGE_MODIFIER, Visitation.headDamage(depth) - 1);
        mob.setHealth(mob.getMaxHealth());
    }

    private static void addModifier(Mob mob, Holder<Attribute> attribute, Identifier id, double amount)
    {
        var instance = mob.getAttribute(attribute);
        if (instance == null || amount <= 0)
            return;
        instance.removeModifier(id);
        instance.addPermanentModifier(new AttributeModifier(id, amount, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    /** Sounds the power's horn through the bubble and tells everyone near whose visitation comes. */
    public static void announce(ServerLevel level, TrawlAnchorEntity anchor, DungeonAddress address, Visitation power)
    {
        level.playSound(null, anchor.getX(), anchor.getY(), anchor.getZ(), VoidHeartSounds.visitationHorn(power), SoundSource.HOSTILE, 8, 1);
        var line = VoidVoice.line("voidheart.trawl_anchor.visitation." + power.getSerializedName());
        for (var player : level.players())
        {
            if (player.distanceToSqr(anchor) < ANNOUNCE_RANGE * ANNOUNCE_RANGE && address.equals(DungeonAddress.at(player.getBlockX(), player.getBlockZ())))
                VoidVoice.sendUrgent(player, line);
        }
    }

    /**
     * A head fell: everyone who fought it is given their Epiphany, and its anchor learns whether it was slain or only lost.
     */
    private static void onDeath(LivingEntity entity, DamageSource source)
    {
        var anchorId = entity.getAttached(ANCHOR);
        if (anchorId == null || !(entity.level() instanceof ServerLevel level))
            return;
        // Fallen out of the world or put out by a command, it was lost rather than slain, whoever struck it before
        boolean lost = source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypes.GENERIC_KILL);
        var fought = !lost && entity instanceof PartyBoss boss ? boss.fightParty().participants() : Set.<UUID>of();
        for (var id : fought)
        {
            var player = level.getServer().getPlayerList().getPlayer(id);
            if (player != null)
                reward(player);
        }
        if (level.getEntity(anchorId) instanceof TrawlAnchorEntity anchor)
        {
            if (fought.isEmpty())
                anchor.headGone(level);
            else
                anchor.headSlain(level);
        }
        else if (!fought.isEmpty())
        {
            // Its anchor already gone into the haul it called, the haul itself still swells; with none yet, the anchor only lies unloaded and is told
            // once it loads
            var address = DungeonAddress.at(entity.getBlockX(), entity.getBlockZ());
            if (address != null && !TrawlHauls.get(level.getServer()).visit(address))
                VisitationLedger.get(level).slainAway(anchorId, address);
        }
    }

    /** Withers the maws of a fallen Gyre's brood as they load, and now and then forgets what was left in bubbles that have closed. */
    private static void settle(ServerLevel level)
    {
        if (LOADED.isEmpty() && level.getGameTime() % FORGET_INTERVAL != 0)
            return;
        var ledger = VisitationLedger.get(level);
        if (!LOADED.isEmpty())
        {
            var loaded = List.copyOf(LOADED);
            LOADED.clear();
            for (var maw : loaded)
            {
                if (maw.isAlive() && maw.level() == level && ledger.takeWithering(maw.getUUID()))
                    Gyre.wither(level, maw);
            }
        }
        if (!ledger.isEmpty() && level.getGameTime() % FORGET_INTERVAL == 0)
        {
            var connections = ArmillaryConnections.get(level.getServer());
            ledger.forgetClosed(address -> connections.get(address) != null);
        }
    }

    private static void reward(ServerPlayer player)
    {
        player.getInventory().placeItemBackInInventory(new ItemStack(VoidHeartItems.EPIPHANY, VisitationBalance.EPIPHANIES), Prediction.SERVER_ONLY);
        player.level().playSound(null, player.blockPosition(), net.minecraft.sounds.SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 0.6F);
        player.sendSystemMessage(Component.translatable("voidheart.trawl_anchor.visitation.slain").withColor(VoidVoice.COLOR));
    }
}
