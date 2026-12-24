package net.voxelindustry.voidheart.common.content.shores.pilgrim;

import eu.pb4.trinkets.api.TrinketsApi;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;

/**
 * The one relic slot each player has, in the chest group: whichever pilgrim's relic they carry goes there, so someone who has earned several picks which
 * to carry. A relic works only from that slot, and the masks of the palatine halls' keepers share it.
 */
public final class PilgrimRelics
{
    public static final String SLOT = "chest/relic";

    private PilgrimRelics()
    {
    }

    /** Whether someone carries a relic in their relic slot. */
    public static boolean carries(LivingEntity entity, Item relic)
    {
        var attachment = TrinketsApi.getAttachment(entity);
        return attachment != null && !attachment.equipped(stack -> stack.is(relic), true).isEmpty();
    }
}
