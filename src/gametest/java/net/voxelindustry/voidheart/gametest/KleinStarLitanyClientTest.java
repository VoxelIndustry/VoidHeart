package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.network.chat.Component;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.client.render.KleinStarRender;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarBalance;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarLitany;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.RuneStaffItem;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import static net.voxelindustry.voidheart.VoidHeart.MODID;
import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Rune Staff holding the Klein Star's arrangement, cast by a survival player: while they know the litany but can't bear its weight it refuses them; once
 * attuned it calls a star, paid in the staff's Contravoid at the star's own cost, shows where it would burst and names the litany in its tooltip; forgotten,
 * the same staff casts an ordinary Contravoid Burst; and finishing the Klein Star research teaches the litany again.
 */
public class KleinStarLitanyClientTest implements FabricClientGameTest
{
    private static final int   Y                = FLAT_FEET;
    private static final int   COST             = 300;
    private static final float COOLDOWN_SECONDS = 2;
    private static final float DAMAGE           = 1;
    private static final float RADIUS           = 4;
    private static final int   TOLD_TICKS       = 30;
    private static final Rune  SECOND_STAFF     = GearRuneClientTest.rune(SlateSize.LESSER, RuneCarrier.STAFF, Glyph.FIERY, Glyph.BOLT);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var config = VoidHeartConfig.get();
        float savedDamage = config.kleinStarDamage;
        float savedRadius = config.kleinStarRadius;
        float savedCooldown = config.kleinStarCooldownSeconds;
        int savedCost = config.kleinStarContravoidCost;
        config.kleinStarDamage = DAMAGE;
        config.kleinStarRadius = RADIUS;
        config.kleinStarCooldownSeconds = COOLDOWN_SECONDS;
        config.kleinStarContravoidCost = COST;
        // Shot from the player's eyes, and the camera handed back to the tests after this one however it ends
        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());

        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            freezeTime(server, "noon");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            clearArea(server, 0);
            // Something to aim the stars at, well away from their caster
            server.runOnServer(minecraft ->
            {
                var husk = spawn(minecraft, EntityTypes.HUSK, 0.5, Y, 12.5);
                husk.setNoAi(true);
                husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
                husk.setHealth(500);
                husk.setPersistenceRequired();
            });
            // Long enough for every client to hear the star's cost from its server
            context.waitTicks(45);

            // Known, but heavier than an unattuned player can bear
            server.runCommand("execute as @p run voidheart rune litany learn voidheart:klein_star");
            waitForClient(context, TOLD_TICKS, "Expected the client told it knows the litany", minecraft -> Litanies.knows(minecraft.player, KleinStarLitany.ID));
            giveStaff(server);
            int capacity = server.computeOnServer(minecraft -> RuneHolders.capacity(player(minecraft).getMainHandItem()));
            expect(capacity == RuneBalance.STAFF_CASTS * COST, "Expected the staff to hold twelve stars' worth of Contravoid, holds up to " + capacity);
            castAt(context, server);
            expect(stars(server) == 0, "Expected no star for a player who can't bear the litany's weight");
            expect(charge(server) == RuneBalance.STAFF_CHARGE, "Expected nothing paid for a refused cast, holds " + charge(server));
            var foreign = context.computeOnClient(minecraft -> Component.translatable(MODID + ".rune_staff.foreign").getString());
            expect(overlay(context).equals(foreign), "Expected the staff to say it does not know its holder's hand, said " + overlay(context));

            // Attuned, the staff calls a star, shown first where it would burst
            server.runOnServer(minecraft -> knowledge(minecraft).attune(4));
            context.waitTicks(3);
            expectClient(context, "Expected the tooltip to name the litany", minecraft ->
                    Litanies.shown(minecraft.level.registryAccess(), RuneHolders.rune(minecraft.player.getMainHandItem()), RuneCarrier.STAFF) != null);
            expectClient(context, "Expected where a star would burst shown while holding the staff", minecraft -> KleinStarRender.idleAim() != null);
            context.takeScreenshot("klein-star-litany-preview");
            castAt(context, server);
            waitFor(context, server, 10, "Expected the staff to call a Klein Star", minecraft -> starsIn(minecraft) == 1);
            expect(charge(server) == RuneBalance.STAFF_CHARGE - COST, "Expected one star's Contravoid drawn from the staff, holds " + charge(server));
            expect(server.computeOnServer(minecraft -> RuneStaffItem.resting(player(minecraft).getMainHandItem(), minecraft.overworld())),
                    "Expected the staff on the star's cooldown");

            // The rest is the staff's own: a second staff answers at once
            int bolt = RuneBalance.castCost(SECOND_STAFF);
            server.runOnServer(minecraft ->
            {
                var second = new ItemStack(RuneContent.RUNE_STAFF);
                second.set(VoidHeartDataComponents.RUNE, SECOND_STAFF);
                RuneHolders.setCharge(second, Glyph.FIERY, RuneBalance.STAFF_CHARGE);
                player(minecraft).getInventory().setItem(1, second);
                player(minecraft).getInventory().setSelectedSlot(1);
            });
            castAt(context, server);
            expect(charge(server) == RuneBalance.STAFF_CHARGE - bolt, "Expected a second staff to cast while the first rests, holds " + charge(server));
            server.runOnServer(minecraft -> player(minecraft).getInventory().setSelectedSlot(0));
            context.takeScreenshot("klein-star-litany-grow");
            waitFor(context, server, KleinStarBalance.GROW_TICKS + KleinStarBalance.MAX_FLIGHT_TICKS + 20, "Expected the star to burst", minecraft -> starsIn(minecraft) == 0);
            settle(context, server);

            // Forgotten, the same staff answers as an ordinary Contravoid Burst
            server.runCommand("execute as @p run voidheart rune litany forget voidheart:klein_star");
            waitForClient(context, TOLD_TICKS, "Expected the client told it forgot the litany", minecraft -> !Litanies.knows(minecraft.player, KleinStarLitany.ID));
            giveStaff(server);
            int ordinary = server.computeOnServer(minecraft -> RuneBalance.castCost(KleinStarLitany.ARRANGEMENT));
            castAt(context, server);
            expect(stars(server) == 0, "Expected no star once the litany is forgotten");
            expect(charge(server) == RuneBalance.STAFF_CHARGE - ordinary, "Expected an ordinary cast's charge drawn, holds " + charge(server));
            expectClient(context, "Expected the tooltip to name no litany once forgotten", minecraft ->
                    Litanies.shown(minecraft.level.registryAccess(), RuneHolders.rune(minecraft.player.getMainHandItem()), RuneCarrier.STAFF) == null);
            settle(context, server);

            // The Klein Star research teaches it again
            server.runOnServer(minecraft -> knowledge(minecraft).grant(id("klein_star")));
            waitForClient(context, TOLD_TICKS, "Expected the finished research to teach the litany", minecraft -> Litanies.knows(minecraft.player, KleinStarLitany.ID));
            giveStaff(server);
            castAt(context, server);
            waitFor(context, server, 10, "Expected the staff to call a star for whoever finished the research", minecraft -> starsIn(minecraft) == 1);
            waitFor(context, server, KleinStarBalance.GROW_TICKS + KleinStarBalance.MAX_FLIGHT_TICKS + 20, "Expected the star to burst", minecraft -> starsIn(minecraft) == 0);
            settle(context, server);
        }
        finally
        {
            config.kleinStarDamage = savedDamage;
            config.kleinStarRadius = savedRadius;
            config.kleinStarCooldownSeconds = savedCooldown;
            config.kleinStarContravoidCost = savedCost;
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }

    private static void giveStaff(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var staff = new ItemStack(RuneContent.RUNE_STAFF);
            staff.set(VoidHeartDataComponents.RUNE, KleinStarLitany.ARRANGEMENT);
            RuneHolders.setCharge(staff, Glyph.CONTRAVOID, RuneBalance.STAFF_CHARGE);
            var player = player(minecraft);
            player.getInventory().setItem(0, staff);
            player.getInventory().setSelectedSlot(0);
        });
    }

    /**
     * Aims at the husk from the player's spot and holds use through the staff's windup.
     */
    private static void castAt(ClientGameTestContext context, TestServerContext server)
    {
        aimCamera(server, 0.5, Y, 0.5, 0.5, Y + 1, 12.5);
        context.waitTicks(3);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(RuneBalance.CAST_WINDUP + 3);
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(4);
    }

    private static void settle(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("effect clear @a");
        server.runOnServer(GameTestKit::heal);
        context.waitTicks(5);
    }

    private static int charge(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getMainHandItem()));
    }

    private static int stars(TestServerContext server)
    {
        return server.computeOnServer(KleinStarLitanyClientTest::starsIn);
    }

    private static int starsIn(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(VoidHeartEntities.KLEIN_STAR, star -> true).size();
    }
}
