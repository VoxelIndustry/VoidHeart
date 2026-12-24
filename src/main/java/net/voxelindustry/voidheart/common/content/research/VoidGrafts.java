package net.voxelindustry.voidheart.common.content.research;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.voxelindustry.voidheart.VoidHeart;
import net.voxelindustry.voidheart.common.world.daedalus.VoidDaedalus;
import net.voxelindustry.voidheart.common.world.dungeon.VoidDungeons;
import net.voxelindustry.voidheart.common.world.palatine.VoidPalatine;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.UUID;

/**
 * What each graft eaten does to the body: a flaw away from the void, and a gift inside it. The Vein is the second step of attunement, the Marrow the third,
 * the second heart the fourth and the Skin of the Void the fifth.
 */
public final class VoidGrafts
{
    public static final int VEIN   = 2;
    public static final int MARROW = 3;
    /** The second heart, earned through the Twin Ventricle's rite rather than eaten. */
    public static final int SECOND_HEART = 4;
    public static final int SKIN         = 5;

    private static final float VEIN_HUNGER_OUTSIDE  = 1.5F;
    private static final float VEIN_HUNGER_INSIDE   = 0.5F;
    private static final float MARROW_HEAL_OUTSIDE  = 0.5F;
    private static final float MARROW_HEAL_INSIDE   = 1.5F;

    /** The Skin's gift in the void, unless the Void Armor is worn: a share more speed on the ground, and more jump, about a block higher. */
    public static final double SKIN_SPEED = 0.2;
    public static final double SKIN_JUMP  = 0.18;
    /** Its flaw away from it: how much of their push a swimmer keeps, and how many times as fast air runs out under water. */
    public static final float  SKIN_WATER_PUSH = 0.6F;
    public static final int    SKIN_AIR_LOSS   = 2;

    private VoidGrafts()
    {
    }

    /** How fast hunger drains. */
    public static float hungerFactor(int attunement, boolean inVoid)
    {
        if (attunement < VEIN)
            return 1;
        return inVoid ? VEIN_HUNGER_INSIDE : VEIN_HUNGER_OUTSIDE;
    }

    /** How much natural regeneration heals. */
    public static float healFactor(int attunement, boolean inVoid)
    {
        if (attunement < MARROW)
            return 1;
        return inVoid ? MARROW_HEAL_INSIDE : MARROW_HEAL_OUTSIDE;
    }

    /** Whether the Skin quickens its wearer here: in the void, while the Void Armor doesn't carry them at its own pace. */
    public static boolean skinQuickens(int attunement, boolean inVoid, boolean armored)
    {
        return attunement >= SKIN && inVoid && !armored;
    }

    /** Whether the Skin drags at its wearer here: anywhere away from the void. */
    public static boolean skinDrags(int attunement, boolean inVoid)
    {
        return attunement >= SKIN && !inVoid;
    }

    /** The air left after a breath under water, given what was left before and what plain lungs would have left. */
    public static int airAfter(int before, int plain, boolean dragged)
    {
        return dragged ? before - (before - plain) * SKIN_AIR_LOSS : plain;
    }

    /** The pockets, the dungeons, the Daedalus, the Shores and the palatine halls, which lie over the void. */
    public static boolean isVoid(ResourceKey<Level> dimension)
    {
        return dimension.equals(VoidHeart.VOID_WORLD_KEY) || dimension.equals(VoidDungeons.WORLD_KEY) || dimension.equals(VoidDaedalus.WORLD_KEY)
               || dimension.equals(VoidShores.WORLD_KEY) || dimension.equals(VoidPalatine.WORLD_KEY);
    }

    /** Read without settling, since this is asked many times a second. */
    public static int attunementOf(ServerPlayer player)
    {
        return attunementOf(player.level().getServer(), player.getUUID());
    }

    /** As {@link #attunementOf(ServerPlayer)}, also for players who are away. */
    public static int attunementOf(MinecraftServer server, UUID player)
    {
        return KnowledgeState.get(server).of(player).getAttunement();
    }
}
