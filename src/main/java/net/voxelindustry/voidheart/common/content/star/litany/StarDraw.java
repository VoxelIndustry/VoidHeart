package net.voxelindustry.voidheart.common.content.star.litany;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.ArmorModuleItem;
import net.voxelindustry.voidheart.common.content.rune.AssaultStaff;
import net.voxelindustry.voidheart.common.content.rune.RuneStaffItem;
import net.voxelindustry.voidheart.common.content.star.Star;
import net.voxelindustry.voidheart.common.content.star.StarLink;
import net.voxelindustry.voidheart.common.content.star.Stars;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.ToDoubleFunction;

/** How a litany draws on the star its staff answers to, and what its caster's own state is to a star that bears Pride. */
public final class StarDraw
{
    private record Hurt(long at, int blows)
    {
    }

    /** When each player was last hurt, and how often since they joined. Not saved: one who just joined has gone unhurt since then. */
    private static final Map<UUID, Hurt> HURT = new HashMap<>();

    private StarDraw()
    {
    }

    public static void register()
    {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) ->
        {
            if (taken > 0 && entity instanceof ServerPlayer player)
                HURT.put(player.getUUID(), new Hurt(player.level().getGameTime(), blows(player) + 1));
        });
    }

    public static void clear()
    {
        HURT.clear();
    }

    public static void onLeave(ServerPlayer player)
    {
        HURT.remove(player.getUUID());
    }

    /** Whether a stack can be linked to a star: a Rune Staff, or an Assault Staff not yet set in a frame. */
    public static boolean links(ItemStack stack)
    {
        return stack.getItem() instanceof RuneStaffItem || stack.getItem() instanceof ArmorModuleItem module && module.module() == ArmorModule.ASSAULT_STAFF;
    }

    /** The star the staff this player casts from answers to: the Assault Staff firing now, or the staff in the hand they use. */
    public static @Nullable StarLink link(Player caster)
    {
        var firing = AssaultStaff.firing(caster);
        var staff = firing != null ? firing : caster.getItemInHand(caster.getUsedItemHand());
        return staff.get(VoidHeartDataComponents.STAR_LINK);
    }

    /** The lit star this player's staff answers to and they may draw on, or null. */
    private static @Nullable Star star(MinecraftServer server, Player caster)
    {
        var link = link(caster);
        var star = link == null ? null : Stars.get(server).of(link.owner());
        return star != null && star.lit() && Stars.get(server).mayUse(server, caster.getUUID(), link.owner()) ? star : null;
    }

    /**
     * Why no star answers a cast, or null when one does. The key follows {@code voidheart.rune_staff.}.
     *
     * @param draws brilliance the cast would draw from a star
     */
    public static @Nullable String refusal(ServerLevel level, Player caster, ToDoubleFunction<Star> draws)
    {
        var server = level.getServer();
        var link = link(caster);
        if (link == null)
            return "star.unlinked";
        var star = star(server, caster);
        if (star == null)
        {
            var hung = Stars.get(server).of(link.owner());
            return hung == null || !hung.lit() ? "star.gone" : "star.kept";
        }
        return caster.hasInfiniteMaterials() || star.holds(draws.applyAsDouble(star), Stars.now(server)) ? null : "star.spent";
    }

    /** Draws a cast's brilliance. @return the star it came from, or null if none gave it */
    public static @Nullable Star draw(ServerLevel level, Player caster, ToDoubleFunction<Star> draws)
    {
        var server = level.getServer();
        var star = star(server, caster);
        if (star == null || caster.hasInfiniteMaterials())
            return star;
        if (!star.draw(draws.applyAsDouble(star), Stars.now(server)))
            return null;
        Stars.get(server).setDirty();
        return star;
    }

    /** Gives a star some of its brilliance back, if it still hangs. */
    public static void giveBack(MinecraftServer server, UUID owner, double brilliance)
    {
        var star = Stars.get(server).of(owner);
        if (star == null || !star.lit())
            return;
        star.restore(brilliance, Stars.now(server));
        Stars.get(server).setDirty();
    }

    /** How long a player has gone unhurt, in ticks. */
    public static long unhurt(Player player)
    {
        var hurt = HURT.get(player.getUUID());
        return hurt == null ? player.tickCount : Math.min(player.tickCount, player.level().getGameTime() - hurt.at());
    }

    /** How many blows a player has taken since they joined. More than there were tells of one since, even within the same tick. */
    public static int blows(Player player)
    {
        var hurt = HURT.get(player.getUUID());
        return hurt == null ? 0 : hurt.blows();
    }
}
