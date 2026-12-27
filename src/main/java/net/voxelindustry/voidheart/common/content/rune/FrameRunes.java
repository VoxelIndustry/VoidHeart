package net.voxelindustry.voidheart.common.content.rune;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.voxelindustry.voidheart.common.content.armor.ArmorDrain;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.ArmorModuleItem;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.armor.WornArmor;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarks;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * The Void Armor's runes, each on a slate set in a Rune Mount in the frame's core. A Cast mount lets its rune go on its key after the racks', aimed where the
 * wearer looks as a staff casts; a Wound mount answers a creature that hurts the wearer, as an armor piece does. Each answer is paid in void energy from the
 * frame's battery, {@value net.voxelindustry.voidheart.common.content.armor.ArmorBalance#RUNE_DRAIN_PER_CHARGE} for each point of essence a staff would
 * spend, a Wound rune's half that, so every rune is sortie time given up. A Void rune still answers only where the void reaches.
 * <p>
 * The Assault Staff, raised in place of the frame's arm, holds a staff's slate and casts it as a staff does, after a short windup, at a fifth of a mount's price: see
 * {@link AssaultStaff}.
 * <p>
 * Only a frame fully on answers, and it cuts its runes with the arc as it runs low. A rune heavier than its wearer bears doesn't answer them. Each mount
 * rests after answering: a Cast as long as a staff would, a Wound as long as an armor piece.
 */
public final class FrameRunes
{
    /** When each wearer's mounts may answer again. */
    private static final Map<UUID, Map<Placement, Long>> READY_AT = new HashMap<>();

    private FrameRunes()
    {
    }

    /**
     * Lets a Cast mount's rune go, if the frame is on and can pay for it and the mount has rested.
     *
     * @return whether it was cast
     */
    public static boolean cast(ServerPlayer player, Placement mount)
    {
        var rune = mount.rune();
        if (rune == null || rune.single(GlyphRole.TRIGGER).orElse(null) != Glyph.CAST || !on(player))
            return false;
        var level = player.level();
        if (!ArmorWear.stage(player).keeps(ArmorModule.RUNE_MOUNT))
            return refuse(player, "void_armor.rune.cut");
        long now = level.getGameTime();
        if (now < readyAt(player, mount))
            return false;
        var cast = RuneEffects.resolve(rune, RuneCarrier.VOID_ARMOR);
        if (cast == null)
            return refuse(player, "rune_staff.silent");
        var refusal = pay(player, rune, cast.element(), ArmorDrain.mountPrice(rune));
        if (refusal != null)
            return refuse(player, refusal);
        rest(player, mount, now + RuneBalance.cooldown(rune));
        RuneCasting.cast(level, player, ArmorModuleItem.stackOf(mount), cast);
        return true;
    }

    /**
     * Answers a creature that hurt the wearer with every Wound mount that has rested.
     */
    static void wound(ServerLevel level, ServerPlayer wearer, LivingEntity attacker)
    {
        if (!on(wearer))
            return;
        var grids = ArmorWear.worn(wearer).frame().getOrDefault(VoidArmorContent.ARMOR_GRIDS, ArmorGrids.EMPTY);
        long now = level.getGameTime();
        for (var mount : grids.mounts())
        {
            // The Assault Staff only fires by hand, whatever slate was set in it
            if (mount.module() != ArmorModule.RUNE_MOUNT)
                continue;
            var rune = mount.rune();
            if (rune.single(GlyphRole.TRIGGER).orElse(null) != Glyph.WOUND || now < readyAt(wearer, mount))
                continue;
            // An earlier mount's answer may have drawn the frame low enough to cut them
            if (!ArmorWear.stage(wearer).keeps(ArmorModule.RUNE_MOUNT))
                return;
            var cast = RuneEffects.resolve(rune, RuneCarrier.VOID_ARMOR);
            if (cast == null)
                continue;
            if (!GearRunes.answerFoe(level, wearer, ArmorModuleItem.stackOf(mount), cast, attacker, () -> pay(wearer, rune, cast.element(), ArmorDrain.mountPrice(rune)) == null))
                continue;
            int rest = GearTriggers.rest(Glyph.WOUND);
            // A Searing rune lets go all at once and rests the longer for it, as on any armor
            rest(wearer, mount, now + (rune.has(Glyph.SEARING) ? Math.round(rest * RuneBalance.SEARING_REST) : rest));
        }
    }

    static boolean on(ServerPlayer player)
    {
        var worn = ArmorWear.worn(player);
        return worn != null && worn.phase() == WornArmor.Phase.WORN;
    }

    /**
     * Takes the answer's price from the frame, and the corruption a Fouled rune asks.
     *
     * @param drain the void energy it costs
     * @return null once paid, else the key of what the wearer is told, empty when they were already told
     */
    static @Nullable String pay(ServerPlayer wearer, Rune rune, Glyph element, long drain)
    {
        var refusal = refusal(wearer, rune, element, drain);
        if (refusal != null)
            return refusal;
        if (!wearer.hasInfiniteMaterials())
            ArmorWear.draw(wearer, drain);
        RunePayment.foul(wearer, rune);
        return null;
    }

    /**
     * Why the frame can't pay for an answer, or null when it can, without taking anything or telling the wearer.
     */
    static @Nullable String quietRefusal(ServerPlayer wearer, Rune rune, Glyph element, long drain)
    {
        if (rune.weight() > GravenMarks.bearable(wearer))
            return "";
        if (element == Glyph.VOID && !RunePayment.voidReaches(wearer.level(), wearer.blockPosition()))
            return "rune_staff.unfolded";
        if (!wearer.hasInfiniteMaterials() && ArmorWear.charge(wearer) < drain)
            return "void_armor.rune.spent";
        return null;
    }

    /**
     * Why the frame can't pay for an answer, or null when it can, without taking anything.
     */
    static @Nullable String refusal(ServerPlayer wearer, Rune rune, Glyph element, long drain)
    {
        if (!GearRunes.bears(wearer, rune))
            return "";
        if (element == Glyph.VOID && !RunePayment.voidReaches(wearer.level(), wearer.blockPosition()))
            return "rune_staff.unfolded";
        if (!wearer.hasInfiniteMaterials() && ArmorWear.charge(wearer) < drain)
            return "void_armor.rune.spent";
        return null;
    }

    static boolean refuse(ServerPlayer player, String key)
    {
        return refuse(player, key.isEmpty() ? null : Component.translatable(MODID + "." + key));
    }

    /**
     * @param told what the wearer is told, or null when they were already
     */
    static boolean refuse(ServerPlayer player, @Nullable Component told)
    {
        if (told != null)
            player.sendOverlayMessage(told);
        player.level().playSound(null, player.getX(), player.getY() + 1.5, player.getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.6F, 1.6F);
        return false;
    }

    static long readyAt(ServerPlayer player, Placement mount)
    {
        var ready = READY_AT.get(player.getUUID());
        return ready == null ? Long.MIN_VALUE : ready.getOrDefault(mount, Long.MIN_VALUE);
    }

    static void rest(ServerPlayer player, Placement mount, long until)
    {
        READY_AT.computeIfAbsent(player.getUUID(), uuid -> new HashMap<>()).put(mount, until);
    }

    static void onLeave(ServerPlayer player)
    {
        READY_AT.remove(player.getUUID());
        AssaultStaff.onLeave(player);
    }

    static void clear()
    {
        READY_AT.clear();
        AssaultStaff.clear();
    }
}
