package net.voxelindustry.voidheart.common.content.armor;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.ArmorType;
import net.voxelindustry.voidheart.common.content.chthonian.ChthonianContent;
import net.voxelindustry.voidheart.common.content.chthonian.Firmament;

/**
 * Reads the {@link UnderFrame} off a player's armour slots. Only a frame closed round its wearer is lent anything: stepping in or out, the pieces under it
 * aren't seated yet.
 */
public final class UnderFrames
{
    private UnderFrames()
    {
    }

    /** What the player's worn frame is lent by the armour under it, or {@link UnderFrame#NONE} when they have no frame closed round them. */
    public static UnderFrame of(Player player)
    {
        var worn = ArmorWear.worn(player);
        if (worn == null || worn.phase() != WornArmor.Phase.WORN)
            return UnderFrame.NONE;
        return worn(player);
    }

    /** What the armour the entity wears would lend a frame, frame or not, as the base's screen shows to whoever stands at it. */
    public static UnderFrame worn(LivingEntity entity)
    {
        return new UnderFrame(seat(entity, ArmorType.HELMET), seat(entity, ArmorType.CHESTPLATE), seat(entity, ArmorType.LEGGINGS),
                seat(entity, ArmorType.BOOTS));
    }

    /**
     * Whether a dying wearer's frame keeps its charge: they died in a Firmament chestplate, which {@link Firmament#stow} has already set aside by the time
     * the frame hears of the death, so the stowed pieces are read too.
     */
    public static boolean keptChargeAtDeath(Player player)
    {
        var worn = ArmorWear.worn(player);
        if (worn == null || worn.phase() != WornArmor.Phase.WORN)
            return false;
        if (of(player).keptCharge())
            return true;
        var kept = player.getAttached(Firmament.KEPT);
        int chest = ChthonianContent.PIECES.indexOf(ArmorType.CHESTPLATE);
        return kept != null && kept.size() > chest && ChthonianContent.isFirmament(kept.get(chest));
    }

    public static UnderFrame.Seat seat(ItemStack stack)
    {
        if (ChthonianContent.isFirmament(stack))
            return UnderFrame.Seat.FIRMAMENT;
        if (ChthonianContent.isChthonian(stack) && !ChthonianContent.wornOut(stack))
            return UnderFrame.Seat.CHTHONIAN;
        return UnderFrame.Seat.NONE;
    }

    private static UnderFrame.Seat seat(LivingEntity entity, ArmorType type)
    {
        return seat(entity.getItemBySlot(type.getSlot()));
    }
}
