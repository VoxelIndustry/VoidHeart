package net.voxelindustry.voidheart.common.content.rune;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorDrain;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.ArmorKeys;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.ArmorModuleItem;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;

import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Void Armor's flak cannon, set in the frame's limbs. It holds a staff's slate and lets its rune go as a staff does, aimed where the wearer looks. Its key
 * on the frame's hotbar arms it: the frame's main arm becomes the cannon, its rack's weapon is put away, and while the use key is held it winds up for
 * {@value ArmorBalance#ASSAULT_WINDUP} ticks, fires and recoils each time it has rested as long as a Rune Staff would. Each cast is paid from the frame's
 * battery at a fifth of what a Rune Mount pays. Selecting a rack again, by its key or the wheel, puts the cannon down.
 * <p>
 * Whether it is armed and when its windup last started are synced to every client, which draw the arm, glow the breech through the windup and run the
 * barrels back after.
 */
public final class AssaultStaff
{
    /** The game time the staff last started winding up, or none while it never has since its wearer stepped in. */
    public static final AttachmentType<Long> SHOT = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "armor_assault_shot"),
            builder -> builder.syncWith(ByteBufCodecs.VAR_LONG, AttachmentSyncPredicate.all()));

    /** Whether the frame's main arm is the cannon, its key the hotbar's selection. */
    public static final AttachmentType<Boolean> ARMED = AttachmentRegistry.create(Identifier.fromNamespaceAndPath(MODID, "armor_assault_armed"),
            builder -> builder.syncWith(ByteBufCodecs.BOOL, AttachmentSyncPredicate.all()));

    private record Winding(Placement staff, long firesAt)
    {
    }

    private static final Map<UUID, Winding> WINDING = new HashMap<>();

    private AssaultStaff()
    {
    }

    /**
     * Registers the synced shot with the game before any world loads, as every synced attachment must be.
     */
    public static void register()
    {
        SHOT.identifier();
        ARMED.identifier();
    }

    public static boolean armed(Player player)
    {
        return Boolean.TRUE.equals(player.getAttached(ARMED));
    }

    /**
     * Raises the cannon in place of the frame's main arm, if the frame is on and holds it.
     */
    public static void arm(ServerPlayer player)
    {
        if (armed(player) || staff(player) == null || !FrameRunes.on(player))
            return;
        player.setAttached(ARMED, true);
        player.stopUsingItem();
        var muzzle = muzzle(player, 0.5);
        player.level().playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.PISTON_EXTEND, SoundSource.PLAYERS, 0.7F, 0.8F);
        player.level().playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.PLAYERS, 0.6F, 1.3F);
    }

    /**
     * Puts the cannon down, giving the frame's arm and its rack back.
     */
    public static void disarm(ServerPlayer player)
    {
        if (!armed(player))
            return;
        player.removeAttached(ARMED);
        var muzzle = muzzle(player, 0.5);
        player.level().playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.6F, 0.9F);
    }

    /**
     * The wearer holds the use key with the cannon raised: it winds up if it has rested. Only the first tick of a hold is told why it won't, so holding
     * through a refusal doesn't repeat it every tick.
     */
    public static void trigger(ServerPlayer player, boolean fresh)
    {
        var staff = staff(player);
        if (!armed(player) || staff == null)
            return;
        windUp(player, staff, fresh);
    }

    /**
     * The Assault Staff working in the worn frame, with its rune, or null.
     */
    static @Nullable Placement staff(ServerPlayer player)
    {
        var worn = ArmorWear.worn(player);
        if (worn == null)
            return null;
        for (var mount : worn.frame().getOrDefault(VoidArmorContent.ARMOR_GRIDS, ArmorGrids.EMPTY).mounts())
            if (mount.module() == ArmorModule.ASSAULT_STAFF)
                return mount;
        return null;
    }

    /**
     * Starts the staff winding up, if the frame is on, has rested and could pay for the cast now.
     *
     * @return whether it started
     */
    static boolean windUp(ServerPlayer player, Placement staff, boolean announce)
    {
        var rune = staff.rune();
        if (rune == null || !ArmorKeys.casts(staff) || !FrameRunes.on(player) || WINDING.containsKey(player.getUUID()))
            return false;
        var level = player.level();
        long now = level.getGameTime();
        if (now < FrameRunes.readyAt(player, staff))
            return false;
        String refusal;
        var cast = RuneEffects.resolve(rune, RuneCarrier.ASSAULT_STAFF);
        if (!ArmorWear.stage(player).keeps(ArmorModule.ASSAULT_STAFF))
            refusal = "void_armor.rune.cut";
        else if (cast == null)
            refusal = "rune_staff.silent";
        else
            refusal = announce ? FrameRunes.refusal(player, rune, cast.element(), ArmorDrain.assaultCost(RuneBalance.castCost(rune)))
                               : FrameRunes.quietRefusal(player, rune, cast.element(), ArmorDrain.assaultCost(RuneBalance.castCost(rune)));
        if (refusal != null)
            return announce && FrameRunes.refuse(player, refusal);

        WINDING.put(player.getUUID(), new Winding(staff, now + ArmorBalance.ASSAULT_WINDUP));
        FrameRunes.rest(player, staff, now + ArmorBalance.ASSAULT_WINDUP + RuneBalance.cooldown(rune));
        player.setAttached(SHOT, now);
        var muzzle = muzzle(player, 0.6);
        level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.PLAYERS, 0.8F, 1.5F);
        return true;
    }

    /**
     * Fires the staff whose windup is over, if its wearer still wears it and can still pay.
     */
    public static void tick(ServerPlayer player)
    {
        // Stepped out, cut off or refitted without it: the arm comes back
        if (armed(player) && (staff(player) == null || !FrameRunes.on(player)))
            player.removeAttached(ARMED);
        var winding = WINDING.get(player.getUUID());
        if (winding == null)
            return;
        var level = player.level();
        if (level.getGameTime() < winding.firesAt())
            return;
        WINDING.remove(player.getUUID());

        var staff = winding.staff();
        var rune = staff.rune();
        var worn = ArmorWear.worn(player);
        // Stepped out, put down, cut or refitted while it wound up: it never fires
        if (rune == null || !armed(player) || !FrameRunes.on(player) || !ArmorWear.stage(player).keeps(ArmorModule.ASSAULT_STAFF)
                || !worn.frame().getOrDefault(VoidArmorContent.ARMOR_GRIDS, ArmorGrids.EMPTY).mounts().contains(staff))
        {
            player.removeAttached(SHOT);
            return;
        }
        var cast = RuneEffects.resolve(rune, RuneCarrier.ASSAULT_STAFF);
        var refusal = cast == null ? "rune_staff.silent" : FrameRunes.pay(player, rune, cast.element(), ArmorDrain.assaultCost(RuneBalance.castCost(rune)));
        if (refusal != null)
        {
            player.removeAttached(SHOT);
            FrameRunes.refuse(player, refusal);
            return;
        }
        RuneCasting.cast(level, player, ArmorModuleItem.stackOf(staff), cast);

        var muzzle = muzzle(player, REACH);
        var look = player.getLookAngle();
        level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.PLAYERS, 1, 0.55F);
        level.playSound(null, muzzle.x, muzzle.y, muzzle.z, SoundEvents.PISTON_CONTRACT, SoundSource.PLAYERS, 0.6F, 0.7F);
        level.sendParticles(net.minecraft.core.particles.ColorParticleOption.create(ParticleTypes.FLASH, 0xFFF0C080), muzzle.x + look.x * 0.3, muzzle.y + look.y * 0.3, muzzle.z + look.z * 0.3, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, muzzle.x, muzzle.y, muzzle.z, 6, 0.08, 0.08, 0.08, 0.03);
        var breech = muzzle(player, 0.4);
        level.sendParticles(ParticleTypes.SMOKE, breech.x, breech.y, breech.z, 4, 0.05, 0.05, 0.05, 0.01);
    }

    /**
     * About where the cannon's muzzle stands, or a point along its barrels: at the frame's main shoulder, raised where the wearer looks.
     *
     * @param forward blocks ahead of the shoulder along the look
     */
    public static Vec3 muzzle(Player player, double forward)
    {
        var look = player.getLookAngle();
        var body = Vec3.directionFromRotation(0, player.yBodyRot);
        var right = new Vec3(-body.z, 0, body.x).scale(player.getMainArm() == HumanoidArm.RIGHT ? 1 : -1);
        return player.position().add(0, player.getBbHeight() * SHOULDER, 0).add(right.scale(SIDE)).add(look.scale(forward));
    }

    /** Where the frame's shoulder sits: a share of its height up, and blocks to its side. */
    private static final double SHOULDER = 0.69;
    private static final double SIDE     = 0.44;
    /** How far ahead of the shoulder the raised barrels end. */
    public static final double REACH     = 1.7;

    static void onLeave(ServerPlayer player)
    {
        WINDING.remove(player.getUUID());
    }

    static void clear()
    {
        WINDING.clear();
    }
}
