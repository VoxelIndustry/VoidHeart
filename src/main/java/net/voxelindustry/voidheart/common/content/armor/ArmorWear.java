package net.voxelindustry.voidheart.common.content.armor;

import net.voxelindustry.voidheart.common.curse.VoidExposure;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.EntitySleepEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.apparatus.ShieldStats;
import net.voxelindustry.voidheart.common.content.apparatus.ShieldingApparatus;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Putting the Void Armor on, wearing it and taking it off. A worn frame lives on its wearer, who keeps moving and fighting as themselves: the frame only
 * changes their size, speed, reach, jump and hit through attribute modifiers, put back every tick so they survive a relog. Holding sneak standing still steps out, onto an
 * empty base if the wearer stands on one, otherwise leaving the frame parked where they stood. On a real death the frame goes back to the last base it
 * docked on.
 * <p>
 * Worn, the frame spends its charge every tick and on each step, powered jump, powered hit and fall it takes, sheds its modules as it runs low
 * ({@link LoadShedding}) and goes limp when empty. What it spends is counted here and written back to the frame now and then, so clients aren't sent the
 * whole frame every tick.
 * <p>
 * A Shielding Apparatus in the frame's socket gives its wearer that apparatus's shield, which the frame refills faster than the apparatus would, a little
 * even under fire, and pays for by the point. The frame itself takes a share of each blow before it ({@link FrameGuard}).
 */
public final class ArmorWear
{
    public static final AttachmentType<WornArmor> WORN = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(MODID, "void_armor"),
            builder -> builder.persistent(WornArmor.CODEC).copyOnDeath().syncWith(WornArmor.STREAM_CODEC, AttachmentSyncPredicate.all()));

    private static final Identifier SCALE_ID        = id("scale");
    private static final Identifier SPEED_ID        = id("speed");
    private static final Identifier JUMP_ID         = id("jump");
    private static final Identifier ENTITY_REACH_ID = id("entity_reach");
    private static final Identifier BLOCK_REACH_ID  = id("block_reach");
    private static final Identifier HIT_ID          = id("hit");
    private static final Identifier WEIGHT_ID       = id("weight");
    private static final Identifier KNOCKBACK_ID    = id("knockback");
    private static final Identifier STEP_ID         = id("step");
    private static final Identifier FALL_ID         = id("fall");

    private static final List<Identifier> MODIFIERS = List.of(SCALE_ID, SPEED_ID, JUMP_ID, ENTITY_REACH_ID, BLOCK_REACH_ID, HIT_ID, WEIGHT_ID,
            KNOCKBACK_ID, STEP_ID, FALL_ID);

    private static final List<Holder<Attribute>> TOUCHED = List.of(Attributes.SCALE, Attributes.MOVEMENT_SPEED, Attributes.JUMP_STRENGTH,
            Attributes.ENTITY_INTERACTION_RANGE, Attributes.BLOCK_INTERACTION_RANGE, Attributes.ATTACK_DAMAGE, Attributes.ATTACK_KNOCKBACK,
            Attributes.STEP_HEIGHT, Attributes.SAFE_FALL_DISTANCE);

    /** A step longer than this in one move is a correction or a teleport, not walking. */
    private static final double MOST_STEP = 2;
    /** A step shorter than this is standing still, for holding sneak to step out. */
    private static final double STILL_STEP = 0.01;

    /**
     * What the server keeps about a wearer between ticks and doesn't save.
     */
    private static final class Wearer
    {
        /** How long sneak has been held, in ticks. */
        int    sneak;
        /** How long a mount too weak for the frame has held it, in ticks. */
        int    strained;
        /** The id of what they last sat on, as each new mount holds the frame up from the start, or -1. */
        int    mount = -1;
        /** Charge spent since it was last written back to the frame. */
        long   drawn;
        /** Walking and shield drain not yet a whole unit. */
        double owed;
        /** Blocks run since the last puff of steam. */
        double stride;
        /** What the intakes have breathed in and not yet given the frame. */
        double gathered;
        /** What the intakes breathe a tick where the wearer last stood, read again each second. */
        double intakeRate;
        long   intakeReadAt = -20;
        net.minecraft.resources.@Nullable ResourceKey<net.minecraft.world.level.Level> intakeLevel;
        long   writtenAt;
        LoadShedding.@Nullable Stage stage;
        final PlatingWindow plating = new PlatingWindow();
    }

    private static final Map<UUID, Wearer> WEARERS = new HashMap<>();

    private ArmorWear()
    {
    }

    private static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath(MODID, "void_armor_" + path);
    }

    public static void register()
    {
        ServerTickEvents.END_SERVER_TICK.register(server ->
        {
            for (var player : server.getPlayerList().getPlayers())
                tick(player);
        });
        ArcConductor.register();
        InertialAnchor.register();
        AblativePlating.register();
        net.voxelindustry.voidheart.common.content.rune.AssaultStaff.register();
        ServerLivingEntityEvents.AFTER_DEATH.register(ArmorWear::onDeath);
        ServerLivingEntityEvents.AFTER_DAMAGE.register(ArmorWear::onHurt);
        ArmorPayloads.register();
        ShoulderRide.register();
        ServerPlayerEvents.LEAVE.register(player ->
        {
            writeBack(player);
            WEARERS.remove(player.getUUID());
        });
        EntitySleepEvents.ALLOW_SLEEPING.register((player, pos) ->
                wearing(player) ? new Player.BedSleepingProblem(Component.translatable(MODID + ".void_armor.no_bed")) : null);

        UseItemCallback.EVENT.register((player, level, hand) -> moving(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> moving(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> moving(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> moving(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) ->
        {
            if (moving(player))
                return InteractionResult.FAIL;
            // A fall can take the charge below the cutoff since the last refresh, so the hit's bonus is brought in line with what the frame runs now
            applyModifiers(player, player.getAttached(WORN));
            if (player instanceof ServerPlayer serverPlayer && load(player).exoskeleton())
                draw(serverPlayer, load(player).exoskeletons() * ArmorBalance.POWERED_HIT_DRAIN);
            return InteractionResult.PASS;
        });
    }

    /**
     * The frame the player has on, stepping in and out included, or null.
     */
    public static @Nullable WornArmor worn(Player player)
    {
        var worn = player.getAttached(WORN);
        return worn != null && worn.isOn() ? worn : null;
    }

    public static boolean wearing(Player player)
    {
        return worn(player) != null;
    }

    /**
     * Whether the player is stepping in or out, so can't act.
     */
    public static boolean moving(Player player)
    {
        var worn = worn(player);
        return worn != null && worn.isMoving();
    }

    // Charge

    /**
     * What the worn frame has left. Clients hear of it now and then, and straight away when the frame cuts a module or goes limp.
     */
    public static long charge(Player player)
    {
        // A failed reactor's pulse stalls the frame: it runs as though empty until it wears off
        return player.hasEffect(VoidHeartEffects.VOID_STALL) ? 0 : stored(player);
    }

    /** What the frame holds, less what was spent since it was last written, stalled or not. */
    private static long stored(Player player)
    {
        var worn = worn(player);
        if (worn == null)
            return 0;
        var wearer = player instanceof ServerPlayer ? WEARERS.get(player.getUUID()) : null;
        return Math.max(0, worn.charge() - (wearer == null ? 0 : wearer.drawn));
    }

    public static LoadShedding.Stage stage(Player player)
    {
        var worn = worn(player);
        if (worn == null)
            return LoadShedding.Stage.FULL;
        return LoadShedding.stage(charge(player), VoidArmorItem.stats(worn.frame()).capacity());
    }

    /**
     * What the worn frame runs right now, after its wearer's switches and what it has cut.
     */
    public static ArmorLoad load(Player player)
    {
        var worn = worn(player);
        if (worn == null)
            return ArmorLoad.NONE;
        var stats = VoidArmorItem.stats(worn.frame());
        return ArmorLoad.of(stats, worn.on(), LoadShedding.stage(charge(player), stats.capacity()));
    }

    /**
     * Whether the worn frame has working wings that can lift its wearer: fitted, not cut, and the frame fully closed.
     */
    public static boolean wings(Player player)
    {
        var worn = worn(player);
        return worn != null && worn.phase() == WornArmor.Phase.WORN && load(player).levitation();
    }

    public static boolean limp(Player player)
    {
        return wearing(player) && load(player).limp();
    }

    /**
     * Whether the frame keeps water out, so its wearer loses no breath under it: fully closed, and with charge left.
     */
    public static boolean sealed(Player player)
    {
        var worn = worn(player);
        return worn != null && worn.phase() == WornArmor.Phase.WORN && !limp(player);
    }

    /**
     * Takes up to the amount from the worn frame.
     *
     * @return what it had to give
     */
    public static long draw(ServerPlayer player, long amount)
    {
        var worn = worn(player);
        if (worn == null || amount <= 0 || player.hasEffect(VoidHeartEffects.VOID_STALL))
            return 0;
        var wearer = wearer(player);
        long taken = Math.min(amount, Math.max(0, worn.charge() - wearer.drawn));
        wearer.drawn += taken;
        return taken;
    }

    public static void setCharge(ServerPlayer player, long charge)
    {
        var worn = worn(player);
        if (worn == null)
            return;
        var wearer = wearer(player);
        wearer.drawn = 0;
        wearer.owed = 0;
        long capacity = VoidArmorItem.stats(worn.frame()).capacity();
        long clamped = Math.clamp(charge, 0, capacity);
        player.setAttached(WORN, worn.withCharge(clamped));
        wearer.stage = LoadShedding.stage(clamped, capacity);
        wearer.writtenAt = player.level().getGameTime();
    }

    /**
     * Switches one of the frame's sights on or off. Cut sights stay dark whatever their switch says.
     *
     * @return false when the frame has no such sight working
     */
    public static boolean toggle(ServerPlayer player, ArmorModule module)
    {
        var worn = worn(player);
        if (worn == null || worn.isMoving())
            return false;
        var stats = VoidArmorItem.stats(worn.frame());
        boolean fitted = switch (module)
        {
            case NIGHT_VISION -> stats.nightVision();
            case SPECTRAL_LENS -> stats.spectralLens();
            case WALKING_PYLON -> stats.walkingPylon();
            default -> false;
        };
        if (!fitted)
            return false;
        writeBack(player);
        var toggled = worn(player).toggled(module);
        player.setAttached(WORN, toggled);
        boolean on = toggled.on().contains(module);
        if (module == ArmorModule.WALKING_PYLON)
            player.level().playSound(null, player.getX(), player.getY() + 1, player.getZ(), on ? SoundEvents.BEACON_ACTIVATE : SoundEvents.BEACON_DEACTIVATE,
                    SoundSource.PLAYERS, 0.6F, 1.4F);
        else
            player.level().playSound(null, player.getX(), player.getEyeY(), player.getZ(), on ? SoundEvents.SPYGLASS_USE : SoundEvents.SPYGLASS_STOP_USING,
                    SoundSource.PLAYERS, 0.8F, module == ArmorModule.SPECTRAL_LENS ? 0.7F : 1.1F);
        return true;
    }

    // The apparatus socket

    /**
     * The Shielding Apparatus in the worn frame's socket, or an empty stack.
     */
    public static ItemStack socketed(Player player)
    {
        var worn = worn(player);
        return worn == null ? ItemStack.EMPTY : VoidArmorItem.socketed(worn.frame());
    }

    /**
     * Puts the socketed apparatus back into the worn frame once something it holds changed, such as a Grudge Ward taking up a new grudge: what
     * {@link #socketed} gives is a copy.
     */
    public static void setSocketed(Player player, ItemStack apparatus)
    {
        var worn = worn(player);
        if (worn == null)
            return;
        var frame = worn.frame().copy();
        var slots = net.minecraft.core.NonNullList.withSize(ArmorBalance.FRAME_SLOTS, ItemStack.EMPTY);
        frame.getOrDefault(VoidArmorContent.ARMOR_SLOTS, net.minecraft.world.item.component.ItemContainerContents.EMPTY).copyInto(slots);
        slots.set(ArmorBalance.SOCKET_SLOT, apparatus);
        frame.set(VoidArmorContent.ARMOR_SLOTS, net.minecraft.world.item.component.ItemContainerContents.fromItems(slots));
        player.setAttached(WORN, worn.withFrame(frame));
    }

    /**
     * The socketed apparatus's stats as the frame runs it: refilling faster, and slowly under fire, while the frame can spare the charge, not at all once it can't.
     */
    public static ShieldStats shieldStats(Player player, ShieldStats stats)
    {
        // Only a frame that is fully on refills it: while stepping in or out it spends nothing, so it pays for nothing either
        var worn = worn(player);
        if (worn == null || worn.phase() != WornArmor.Phase.WORN)
            return stats.withRegen(0);
        return stats.withRegen(ArmorDrain.shieldRegen(stats.regenPerTick(), stage(player))).refillingUnderFire(ArmorBalance.REFILL_UNDER_FIRE);
    }

    static PlatingWindow platingWindow(ServerPlayer player)
    {
        return wearer(player).plating;
    }

    public static void payForShield(ServerPlayer player, float refilled)
    {
        if (refilled > 0 && wearing(player))
            wearer(player).owed += ArmorDrain.shieldCost(refilled);
    }

    /**
     * Stepping in or out changes which apparatus holds the shield, and a new one starts empty.
     */
    private static void restartShield(ServerPlayer player)
    {
        if (player.hasAttached(ShieldingApparatus.SHIELD))
            player.removeAttached(ShieldingApparatus.SHIELD);
    }

    private static Wearer wearer(ServerPlayer player)
    {
        return WEARERS.computeIfAbsent(player.getUUID(), uuid -> new Wearer());
    }

    /**
     * Writes what the frame spent back onto it, which also tells clients.
     */
    private static void writeBack(ServerPlayer player)
    {
        var wearer = WEARERS.get(player.getUUID());
        var worn = worn(player);
        if (wearer == null || worn == null)
            return;
        if (wearer.drawn != 0)
            player.setAttached(WORN, worn.withCharge(worn.charge() - wearer.drawn));
        wearer.drawn = 0;
        wearer.writtenAt = player.level().getGameTime();
    }

    // Stepping in

    /**
     * The box a wearer fills standing at a spot, at the frame's size.
     */
    public static AABB wearerBox(Vec3 feet)
    {
        double half = ArmorBalance.WEARER_WIDTH / 2 - 1.0E-3;
        return new AABB(feet.x - half, feet.y + 1.0E-3, feet.z - half, feet.x + half, feet.y + ArmorBalance.WEARER_HEIGHT, feet.z + half);
    }

    /**
     * The box a wearer fills crouching at a spot, at the frame's size, low enough for a two-high passage.
     */
    public static AABB crouchedBox(Vec3 feet)
    {
        return wearerBox(feet).setMaxY(feet.y + ArmorBalance.CROUCH_HEIGHT * ArmorBalance.SCALE);
    }

    /**
     * Why the player can't step into the frame standing at a spot, or null when they can.
     */
    public static @Nullable Component refusal(ServerPlayer player, ItemStack frame, Vec3 feet)
    {
        if (player.getAttached(WORN) != null)
            return Component.translatable(MODID + ".void_armor.already_worn");
        var owner = frame.get(VoidArmorContent.ARMOR_OWNER);
        // Fitted to a body, it is lent only within that wearer's covenant
        if (owner != null && !net.voxelindustry.voidheart.common.content.covenant.Allies.allied(player, owner))
            return Component.translatable(MODID + ".void_armor.fitted_to_another");
        // Where it can't stand, as before a two-high door, it closes crouched
        if (!player.level().noCollision(player, crouchedBox(feet)))
            return Component.translatable(MODID + ".void_armor.no_room");
        return null;
    }

    /**
     * Closes the frame around the player, standing them where it stood. The caller has checked {@link #refusal} and taken the frame from where it was.
     */
    public static void stepIn(ServerPlayer player, ItemStack frame, Vec3 feet)
    {
        var fitted = frame.copyWithCount(1);
        if (!fitted.has(VoidArmorContent.ARMOR_OWNER))
            fitted.set(VoidArmorContent.ARMOR_OWNER, player.getUUID());
        player.stopRiding();
        fitted = ArmorHotbar.take(player, fitted);
        player.teleportTo(player.level(), feet.x, feet.y, feet.z, Set.of(), player.getYRot(), player.getXRot(), true);
        player.setDeltaMovement(Vec3.ZERO);
        player.setAttached(WORN, new WornArmor(fitted, WornArmor.Phase.STEPPING_IN, player.level().getGameTime()));
        if (!player.level().noCollision(player, wearerBox(feet)))
            player.setPose(Pose.CROUCHING);
        WEARERS.remove(player.getUUID());
        restartShield(player);
        applyModifiers(player, player.getAttached(WORN));
        player.level().playSound(null, feet.x, feet.y, feet.z, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 1, 0.7F);
    }

    // Each tick

    private static void tick(ServerPlayer player)
    {
        // Every tick, so a cannon raised as the frame steps out, parks or is lost is put down with it
        net.voxelindustry.voidheart.common.content.rune.AssaultStaff.tick(player);
        var worn = player.getAttached(WORN);
        if (worn == null)
        {
            applyModifiers(player, null);
            // A tick after stepping out, so the client already knows the frame is off and lets the selection leave the racks
            ArmorHotbar.restoreSelection(player);
            return;
        }
        if (worn.isOn())
        {
            var wearer = wearer(player);
            var vehicle = player.getVehicle();
            int mount = vehicle == null ? -1 : vehicle.getId();
            wearer.strained = FrameBurden.tick(player, mount == wearer.mount ? wearer.strained : 0);
            wearer.mount = mount;
        }
        long time = player.level().getGameTime();
        long elapsed = time - worn.since();
        switch (worn.phase())
        {
            case HOMELESS ->
            {
                // It waits with its wearer until there is room near them to stand where they can step back in
                if (player.isAlive() && (time - worn.since()) % PARK_RETRY == 0)
                {
                    var spot = roomNear(player.level(), player.position(), player.getYRot());
                    if (spot != null)
                    {
                        player.removeAttached(WORN);
                        park(player.level(), spot, player.getYRot(), worn.frame());
                    }
                }
            }
            case STEPPING_IN ->
            {
                closingSounds(player, elapsed);
                if (elapsed >= ArmorBalance.STEP_IN_TICKS)
                    player.setAttached(WORN, worn.in(WornArmor.Phase.WORN, time));
            }
            case WORN ->
            {
                spend(player);
                var wearer = wearer(player);
                // Only held standing on something: in the air sneak sinks a flying wearer, and a fading lift is no place to open the frame. Sneaking
                // also crouches the frame, so it counts only standing still (onMoved starts it over) with room to stand: a crouch through a low
                // passage never opens it
                boolean holding = player.isShiftKeyDown() && player.onGround() && !player.getAbilities().flying
                        && player.level().noCollision(player, wearerBox(player.position()));
                wearer.sneak = holding ? wearer.sneak + 1 : 0;
                if (wearer.sneak >= ArmorBalance.STEP_OUT_HOLD_TICKS)
                {
                    wearer.sneak = 0;
                    writeBack(player);
                    player.setAttached(WORN, worn(player).in(WornArmor.Phase.STEPPING_OUT, time));
                    player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 1, 0.6F);
                }
            }
            case STEPPING_OUT ->
            {
                if (elapsed >= ArmorBalance.STEP_OUT_TICKS)
                {
                    stepOut(player);
                    return;
                }
            }
        }
        applyModifiers(player, player.getAttached(WORN));
    }

    /** Ticks into stepping in when each chest row drops, the shoulder guards fall and the mask closes, as the frame's model closes. */
    private static final int[] ROW_CLACKS   = { 11, 14, 17, 20 };
    private static final int   GUARDS_FALL  = 25;
    private static final int   MASK_CLOSES  = 29;

    /**
     * A clack as each chest row drops, a heavier one as the shoulder guards fall, and the mask shutting with a burst of steam from the back.
     */
    private static void closingSounds(ServerPlayer player, long elapsed)
    {
        var level = player.level();
        for (int clack : ROW_CLACKS)
            if (elapsed == clack)
                level.playSound(null, player.getX(), player.getY() + 1.5, player.getZ(), SoundEvents.CHAIN_PLACE, SoundSource.PLAYERS, 0.7F, 0.8F + clack * 0.02F);
        if (elapsed == GUARDS_FALL)
            level.playSound(null, player.getX(), player.getY() + 2, player.getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.PLAYERS, 0.9F, 0.7F);
        if (elapsed == MASK_CLOSES)
        {
            level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.PLAYERS, 0.8F, 0.6F);
            level.playSound(null, player.getX(), player.getY() + 1.5, player.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.5F, 1.3F);
            var back = Vec3.directionFromRotation(0, player.yBodyRot).reverse().scale(0.5);
            level.sendParticles(ParticleTypes.CLOUD, player.getX() + back.x, player.getY() + 1.9, player.getZ() + back.z, 10, 0.15, 0.25, 0.15, 0.02);
        }
    }

    /**
     * Takes the tick's steady drain and its walking, then writes the charge back if the frame cut a module or it's been a while.
     */
    private static void spend(ServerPlayer player)
    {
        var wearer = wearer(player);
        var load = load(player);
        breathe(player, wearer);
        var under = UnderFrames.of(player);
        draw(player, ArmorDrain.perTick(load, under));
        if (under.strideReach() > 0 && TideStride.wading(player))
            draw(player, ArmorBalance.STRIDE_DRAIN);
        if (load.limp())
            wearer.owed = 0;
        long owed = (long) wearer.owed;
        wearer.owed -= owed;
        draw(player, owed);

        var stage = stage(player);
        if (stage != wearer.stage)
        {
            if (wearer.stage != null && stage.compareTo(wearer.stage) > 0)
                shedSound(player, stage);
            wearer.stage = stage;
            writeBack(player);
        }
        else if (wearer.drawn != 0 && player.level().getGameTime() - wearer.writtenAt >= ArmorBalance.CHARGE_SYNC)
            writeBack(player);
    }

    /**
     * Gives the frame what its void intakes breathed in this tick, more the denser the void where the wearer stands. A limp frame, or one that cut a
     * module, banks it until it can wake it with room to spare. Nothing is breathed while a reactor's pulse stalls the frame, nor past a full charge.
     */
    private static void breathe(ServerPlayer player, Wearer wearer)
    {
        var worn = worn(player);
        if (worn == null || player.hasEffect(VoidHeartEffects.VOID_STALL))
            return;
        var stats = VoidArmorItem.stats(worn.frame());
        // A full Firmament set breathes the void as one more intake, in no grid and past the limit
        int intakes = stats.intakes();
        boolean heartline = UnderFrames.of(player).heartline() && VoidExposure.depthAt(player) != null;
        if (heartline)
            intakes++;
        if (intakes == 0)
        {
            wearer.gathered = 0;
            return;
        }
        long time = player.level().getGameTime();
        // Read again at once on reaching another level, so the old depth's pace doesn't carry over
        if (time - wearer.intakeReadAt >= 20 || wearer.intakeLevel != player.level().dimension())
        {
            wearer.intakeReadAt = time;
            wearer.intakeLevel = player.level().dimension();
            var depth = VoidExposure.depthAt(player);
            wearer.intakeRate = VoidIntake.perTick(intakes, depth);
            if (player.level() instanceof ServerLevel level && charge(player) < stats.capacity())
            {
                // Motes drawn into the frame's ribs, thicker the denser the void it breathes
                int motes = (int) Math.round(intakes * VoidIntake.density(depth));
                level.sendParticles(ParticleTypes.REVERSE_PORTAL, player.getX(), player.getY() + player.getBbHeight() * 0.6, player.getZ(), motes,
                        player.getBbWidth() * 0.6, 0.35, player.getBbWidth() * 0.6, 0.01);
            }
        }
        long charge = charge(player);
        long room = stats.capacity() - charge;
        if (room <= 0)
        {
            wearer.gathered = 0;
            return;
        }
        wearer.gathered += wearer.intakeRate;
        long released = VoidIntake.released(wearer.gathered, charge, stats.capacity());
        if (released <= 0)
            return;
        wearer.gathered -= released;
        wearer.drawn -= Math.min(released, room);
    }

    private static void shedSound(ServerPlayer player, LoadShedding.Stage stage)
    {
        SoundEvent sound = stage.limp() ? SoundEvents.ARMOR_EQUIP_NETHERITE.value() : SoundEvents.BEACON_DEACTIVATE;
        float pitch = stage.limp() ? 0.4F : 0.6F + stage.ordinal() * 0.15F;
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, stage == LoadShedding.Stage.LOW ? 0.4F : 0.8F, pitch);
    }

    /**
     * Lets the wearer out at once: onto the empty base they stand on, or leaving the frame parked where they stood.
     */
    public static void stepOut(ServerPlayer player)
    {
        writeBack(player);
        releaseHotbar(player);
        var worn = worn(player);
        if (worn == null)
            return;
        player.removeAttached(WORN);
        WEARERS.remove(player.getUUID());
        restartShield(player);
        applyModifiers(player, null);

        var level = player.level();
        for (var pos : List.of(player.blockPosition(), player.blockPosition().below()))
            if (level.getBlockEntity(pos) instanceof VoidArmorBaseTile base && !base.hasFrame())
            {
                base.dock(worn.frame());
                return;
            }
        park(level, player.position(), player.getYRot(), worn.frame());
    }

    // The body in the frame

    /**
     * A wearer's step, from the server's movement check. Walking is paid by the block, so standing still costs only the frame's hum.
     */
    public static void onMoved(ServerPlayer player, double dx, double dz)
    {
        var worn = worn(player);
        // In the air the wings carry the frame and pay for it, and there are no heavy steps to vent
        if (worn == null || worn.phase() != WornArmor.Phase.WORN || player.isPassenger() || player.getAbilities().flying)
            return;
        double blocks = Math.sqrt(dx * dx + dz * dz);
        if (blocks > MOST_STEP)
            return;
        var wearer = wearer(player);
        // Sneak held while crouching along is a crouch, not a wish to step out
        if (blocks > STILL_STEP)
            wearer.sneak = 0;
        wearer.owed += ArmorDrain.walking(blocks, player.isSprinting(), UnderFrames.of(player));
        // Heavy steps vent a puff of steam now and then, more often at a run
        if (player.isSprinting() && !limp(player))
        {
            wearer.stride += blocks;
            if (wearer.stride >= STEAM_STRIDE)
            {
                wearer.stride = player.getRandom().nextFloat() * STEAM_STRIDE / 3;
                steam(player, ParticleTypes.WHITE_SMOKE, 2 + player.getRandom().nextInt(2));
            }
        }
    }

    /** Blocks run between puffs of steam, a third of it random. */
    private static final double STEAM_STRIDE = 4.5;

    /**
     * A small cloud from the vents between the frame's shoulder blades.
     */
    private static void steam(ServerPlayer player, net.minecraft.core.particles.SimpleParticleType kind, int puffs)
    {
        var back = Vec3.directionFromRotation(0, player.yBodyRot).reverse().scale(0.5);
        player.level().sendParticles(kind, player.getX() + back.x, player.getY() + 2.1, player.getZ() + back.z, puffs, 0.12, 0.1, 0.12, 0.015);
    }

    /**
     * Sparks fly from the frame's joints where a blow lands.
     */
    private static void onHurt(LivingEntity entity, DamageSource source, float baseDamage, float damage, boolean blocked)
    {
        if (!(entity instanceof ServerPlayer player) || !wearing(player) || baseDamage <= 0 || source.is(ShieldingApparatus.BYPASSES))
            return;
        var from = source.getSourcePosition();
        var center = player.getBoundingBox().getCenter();
        var toward = from == null ? Vec3.ZERO : from.subtract(center).multiply(1, 0, 1).normalize().scale(0.45);
        player.level().sendParticles(ParticleTypes.ELECTRIC_SPARK, center.x + toward.x, center.y + 0.3, center.z + toward.z,
                8, 0.2, 0.4, 0.2, 0.1);
        player.level().playSound(null, player.getX(), center.y, player.getZ(), SoundEvents.CHAIN_HIT, SoundSource.PLAYERS, 0.7F, 0.8F);
    }

    public static void onJumped(ServerPlayer player)
    {
        var worn = worn(player);
        if (worn != null && worn.phase() == WornArmor.Phase.WORN && load(player).exoskeleton())
            draw(player, load(player).exoskeletons() * ArmorBalance.POWERED_JUMP_DRAIN);
    }

    /**
     * Whether the frame feeds its wearer's walking and jumping, so they don't tire from them.
     */
    public static boolean paysForMoving(Player player)
    {
        return wearing(player) && charge(player) > 0;
    }

    /**
     * The legs take what they can of a fall from the battery, in whole points of damage.
     *
     * @return the damage left for the wearer
     */
    public static int takeFall(LivingEntity entity, int damage)
    {
        if (!(entity instanceof ServerPlayer player) || damage <= 0 || !wearing(player))
            return damage;
        int taken = ArmorDrain.fallTaken(damage, charge(player));
        if (taken <= 0)
            return damage;
        draw(player, ArmorDrain.fallCost(taken));
        if (taken == damage)
            player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NETHERITE_BLOCK_FALL, SoundSource.PLAYERS, 1, 0.6F);
        // The legs vent the landing
        steam(player, ParticleTypes.CLOUD, 4 + taken / 3);
        return damage - taken;
    }

    /**
     * Whether a wearer can't sprint: the frame is stepping, limp, or wading. In the saddle it is the mount that sprints, whatever state the frame is in.
     */
    public static boolean holdsBackSprint(LivingEntity entity)
    {
        return entity instanceof Player player && wearing(player) && !player.isPassenger()
               && (moving(player) || entity.isInWater() || limp(player) && !UnderFrames.of(player).limpSprints());
    }

    /**
     * Puts the racks back on the worn frame from the hotbar and gives the wearer their own back, before they step out or their inventory drops on death.
     */
    public static void releaseHotbar(ServerPlayer player)
    {
        var worn = worn(player);
        if (worn != null && player.getAttached(ArmorHotbar.STASH) != null)
            player.setAttached(WORN, worn.withFrame(ArmorHotbar.give(player, worn.frame())));
    }

    // Death

    private static void onDeath(LivingEntity entity, DamageSource source)
    {
        if (!(entity instanceof ServerPlayer player))
            return;
        var worn = worn(player);
        if (worn == null)
            return;
        // A Firmament chestplate carries the charge through the death, as it carries itself; read before the wearer's spending is forgotten
        long kept = UnderFrames.keptChargeAtDeath(player) ? stored(player) : 0;
        WEARERS.remove(player.getUUID());
        releaseHotbar(player);
        var frame = worn(player).frame().copy();
        frame.set(RubrumContent.VOID_CHARGE, kept);
        if (sendHome(player.level().getServer(), frame))
            player.removeAttached(WORN);
        else
            player.setAttached(WORN, new WornArmor(frame, WornArmor.Phase.HOMELESS, player.level().getGameTime()));
    }

    /**
     * Docks the frame back on the last base it stood on, loading that base's chunk if it must.
     *
     * @return false when that base is gone or holds another frame
     */
    public static boolean sendHome(MinecraftServer server, ItemStack frame)
    {
        var home = frame.get(VoidArmorContent.ARMOR_HOME);
        if (home == null)
            return false;
        var level = server.getLevel(home.dimension());
        if (level == null)
            return false;
        level.getChunkAt(home.pos());
        if (!(level.getBlockEntity(home.pos()) instanceof VoidArmorBaseTile base) || base.hasFrame())
            return false;
        base.dock(frame);
        return true;
    }

    /**
     * A free spot a step from the respawned player, ahead of them first, then to either side, then behind, so the frame doesn't stand inside them.
     */
    /** How far out, in blocks, a frame looks for room to stand when the spots beside the player are shut. */
    private static final int PARK_SEARCH  = 6;
    /** How far up and down it looks, for respawns on stairs and slopes. */
    private static final int PARK_RISE    = 2;
    /** Ticks between looks for room while a homeless frame waits for its wearer to reach some. */
    private static final int PARK_RETRY   = 20;

    /**
     * A spot near there with room for a wearer to step into the frame and ground under it: a step ahead, to either side or behind, then the nearest
     * further out. Null when there is none within reach.
     */
    public static @Nullable Vec3 roomNear(ServerLevel level, Vec3 around, float yaw)
    {
        for (float turn : new float[] { 0, 90, -90, 180 })
        {
            var look = Vec3.directionFromRotation(0, yaw + turn);
            var spot = around.add(look.x * ArmorBalance.PARK_BESIDE, 0, look.z * ArmorBalance.PARK_BESIDE);
            if (standable(level, spot))
                return spot;
        }
        var centre = BlockPos.containing(around);
        for (int radius = 1; radius <= PARK_SEARCH; radius++)
            for (int dy : new int[] { 0, 1, -1, 2, -2 })
            {
                if (Math.abs(dy) > PARK_RISE)
                    continue;
                for (int dx = -radius; dx <= radius; dx++)
                    for (int dz = -radius; dz <= radius; dz++)
                    {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != radius)
                            continue;
                        var spot = Vec3.atBottomCenterOf(centre.offset(dx, dy, dz));
                        if (standable(level, spot))
                            return spot;
                    }
            }
        return null;
    }

    private static boolean standable(ServerLevel level, Vec3 feet)
    {
        return level.noCollision(wearerBox(feet)) && !level.noCollision(wearerBox(feet).move(0, -0.5, 0).setMaxY(feet.y));
    }

    public static void park(ServerLevel level, Vec3 feet, float yaw, ItemStack frame)
    {
        var parked = new ParkedArmor(VoidArmorContent.PARKED_ARMOR, level);
        parked.setFrame(frame);
        parked.snapTo(feet.x, feet.y, feet.z, yaw, 0);
        level.addFreshEntity(parked);
    }

    // What the frame does to its wearer

    private static void applyModifiers(Player player, @Nullable WornArmor worn)
    {
        if (worn == null || !worn.isOn())
        {
            // The modifiers always go on together, so a player without the scale one has none to take off
            var scale = player.getAttribute(Attributes.SCALE);
            if (scale == null || scale.getModifier(SCALE_ID) == null)
                return;
            for (var attribute : TOUCHED)
            {
                var instance = player.getAttribute(attribute);
                if (instance != null)
                    for (var id : MODIFIERS)
                        instance.removeModifier(id);
            }
            return;
        }

        var load = load(player);
        var total = AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
        set(player, Attributes.SCALE, SCALE_ID, ArmorBalance.SCALE - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        if (worn.isMoving())
        {
            set(player, Attributes.MOVEMENT_SPEED, SPEED_ID, -1, total);
            set(player, Attributes.JUMP_STRENGTH, JUMP_ID, -1, total);
        }
        else if (load.limp())
        {
            // Chthonian legs under the frame carry its dead weight
            set(player, Attributes.MOVEMENT_SPEED, SPEED_ID, -UnderFrames.of(player).limpSlow(), total);
            set(player, Attributes.JUMP_STRENGTH, JUMP_ID, -1, total);
        }
        else
        {
            // Each exoskeleton fitted adds its boost again, and its cost
            float speed = ArmorBalance.FRAME_SPEED + load.exoskeletons() * ArmorBalance.EXOSKELETON_SPEED;
            set(player, Attributes.MOVEMENT_SPEED, SPEED_ID, speed, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
            set(player, Attributes.JUMP_STRENGTH, JUMP_ID, load.exoskeletons() * ArmorBalance.EXOSKELETON_JUMP_STRENGTH,
                    AttributeModifier.Operation.ADD_VALUE);
        }
        set(player, Attributes.ENTITY_INTERACTION_RANGE, ENTITY_REACH_ID, ArmorBalance.ENTITY_REACH, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.BLOCK_INTERACTION_RANGE, BLOCK_REACH_ID, ArmorBalance.BLOCK_REACH, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.ATTACK_DAMAGE, HIT_ID, load.exoskeletons() * ArmorBalance.EXOSKELETON_HIT, AttributeModifier.Operation.ADD_VALUE);
        // Over the whole blow, so a heavy weapon gains as much for its weight as a light one; a limp frame puts nothing behind it
        set(player, Attributes.ATTACK_DAMAGE, WEIGHT_ID, load.limp() ? 0 : ArmorBalance.FRAME_HIT, AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
        set(player, Attributes.ATTACK_KNOCKBACK, KNOCKBACK_ID, load.exoskeletons() * ArmorBalance.EXOSKELETON_KNOCKBACK,
                AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.STEP_HEIGHT, STEP_ID, ArmorBalance.STEP_HEIGHT_BONUS, AttributeModifier.Operation.ADD_VALUE);
        set(player, Attributes.SAFE_FALL_DISTANCE, FALL_ID, ArmorBalance.SAFE_FALL_BONUS, AttributeModifier.Operation.ADD_VALUE);
    }

    private static void set(Player player, Holder<Attribute> attribute, Identifier id, double amount, AttributeModifier.Operation operation)
    {
        var instance = player.getAttribute(attribute);
        if (instance == null)
            return;
        var current = instance.getModifier(id);
        if (current != null && current.amount() == amount && current.operation() == operation)
            return;
        // Updating a modifier in place leaves its old copy counted under its old operation, so one changing operation is taken off first
        if (current != null && current.operation() != operation)
            instance.removeModifier(id);
        instance.addOrUpdateTransientModifier(new AttributeModifier(id, amount, operation));
    }

    /**
     * Where a frame goes home to, set each time it docks.
     */
    public static GlobalPos home(ServerLevel level, BlockPos pos)
    {
        return GlobalPos.of(level.dimension(), pos);
    }
}
