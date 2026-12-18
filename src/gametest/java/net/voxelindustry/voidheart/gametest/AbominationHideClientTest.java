package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.OrganStop;
import net.voxelindustry.voidheart.common.content.abomination.Wounds;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorGridKind;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.ParkedArmor;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.armor.WornArmor;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * How a creature shows its hurts and its joins. Wounds open in three stages on each form as its health falls; a Metal body fed lead nuggets keeps a
 * plate over each rent it had; stitched cuffs ring its legs, neck and tail; a Medium or Large wing folds in two at rest and opens to twice its span; and
 * Jade names its form, calling, blood, maker and where it keeps.
 */
public class AbominationHideClientTest implements FabricClientGameTest
{
    private static final double ROW_X   = 400.5;
    private static final double ROW_Z   = 0.5;
    private static final double SPACING = 5;
    private static final double WING_X  = 440.5;
    private static final double LIFT    = 3;
    private static final String TAG     = "hide_body";

    private static final List<AbominationPart> KIT = List.of(AbominationPart.CLAWS, AbominationPart.MAW, AbominationPart.HORNS);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode creative @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                wounds(context, server);
                patches(context, server);
                seams(context, server);
                wings(context, server);
                jade(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** Each form stands side on at full health, then at each stage's health, its wounds opening further each time. */
    private static void wounds(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, ROW_X + SPACING, FLAT_FEET + 2, ROW_Z + 9, ROW_X + SPACING, FLAT_FEET + 1, ROW_Z, 10);
        var forms = ownForms();
        for (int i = 0; i < forms.length; i++)
            stand(context, server, FrameSize.LARGE, forms[i], KIT, ROW_X + i * SPACING, FLAT_FEET, 90);
        context.waitTicks(5);
        context.takeScreenshot("abomination-hide-whole");
        float[] shares = { 0.7F, 0.45F, 0.2F };
        for (int stage = 1; stage <= Wounds.DEEPEST; stage++)
        {
            float share = shares[stage - 1];
            server.runOnServer(minecraft -> bodies(minecraft).forEach(body -> body.setHealth(body.getMaxHealth() * share)));
            int expected = stage;
            waitForClient(context, 20, "Expected the client to see every body at wound stage " + stage, minecraft -> clientBodies(minecraft).size() == forms.length
                    && clientBodies(minecraft).stream().allMatch(body -> Wounds.stage(body.getHealth(), body.getMaxHealth()) == expected));
            context.takeScreenshot("abomination-hide-wounds-" + stage);
        }
        aimFrom(context, server, ROW_X + 2 * SPACING, FLAT_FEET + 1.2, ROW_Z + 3.2, ROW_X + 2 * SPACING, FLAT_FEET + 1, ROW_Z, 5);
        context.takeScreenshot("abomination-hide-wounds-metal-close");
        clear(server);
    }

    /** A badly torn Metal body is fed nuggets by its maker until whole: it keeps the deepest plating, which the client draws over its mended hide. */
    private static void patches(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, FrameSize.LARGE, FrameForm.METAL, KIT, ROW_X, FLAT_FEET, 90);
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft ->
        {
            var body = bodies(minecraft).getFirst();
            body.setHealth(body.getMaxHealth() * 0.2F);
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AbominationContent.LISTLESS_LEAD_NUGGET, 16));
            for (int i = 0; i < 12 && body.getHealth() < body.getMaxHealth(); i++)
                body.interact(player, InteractionHand.MAIN_HAND, body.position());
            expect(body.getHealth() >= body.getMaxHealth(), "Expected the nuggets to mend the Metal body whole, at " + body.getHealth());
            expect(body.patched() == Wounds.DEEPEST, "Expected the body to keep plates over its deepest rents, kept " + body.patched());

            // A Void Armor's wearer holds only its racks, so the frame takes the nugget from their pack
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.getInventory().setItem(20, new ItemStack(AbominationContent.LISTLESS_LEAD_NUGGET, 4));
            var frame = new ItemStack(VoidArmorContent.VOID_ARMOR);
            frame.set(VoidArmorContent.ARMOR_GRIDS, ArmorGrids.EMPTY.with(ArmorGridKind.CORE, new ArmorGrids.Placement(ArmorModule.BATTERY_CELL, 0, 0, 0)));
            ArmorWear.stepIn(player, frame, player.position());
        });
        // Clicks are refused while the frame closes, so wait until it is on
        waitFor(context, server, ArmorBalance.STEP_IN_TICKS + 20, "Expected the frame closed round its wearer", minecraft ->
        {
            var worn = ArmorWear.worn(player(minecraft));
            return worn != null && worn.phase() == WornArmor.Phase.WORN;
        });
        server.runOnServer(minecraft ->
        {
            var body = bodies(minecraft).getFirst();
            var player = player(minecraft);
            body.setHealth(body.getMaxHealth() * 0.2F);
            float before = body.getHealth();
            body.interact(player, InteractionHand.MAIN_HAND, body.position());
            expect(body.getHealth() > before, "Expected a wearer to patch the Metal body from their pack, at " + body.getHealth());
            expect(player.getInventory().getItem(20).getCount() == 3, "Expected the nugget taken from the pack, left "
                    + player.getInventory().getItem(20).getCount());
            ArmorWear.stepOut(player);
            player.level().getEntities(EntityTypeTest.forClass(ParkedArmor.class), parked -> true).forEach(ParkedArmor::discard);
            player.getInventory().clearContent();
            // Whole again, so the screenshot below shows the plates over a mended hide
            body.setHealth(body.getMaxHealth());
        });
        server.runCommand("gamemode creative @a");
        waitForClient(context, 20, "Expected the client to see the plates", minecraft -> !clientBodies(minecraft).isEmpty()
                && clientBodies(minecraft).getFirst().patched() == Wounds.DEEPEST);
        aimFrom(context, server, ROW_X, FLAT_FEET + 1.4, ROW_Z + 3.4, ROW_X, FLAT_FEET + 1, ROW_Z, 5);
        context.takeScreenshot("abomination-hide-patched");
        clear(server);
    }

    /** Close on a tailed Large Flesh body's flank and on its neck, where the cuffs ring the legs, the head and the tail's root. */
    private static void seams(ClientGameTestContext context, TestServerContext server)
    {
        for (var form : ownForms())
        {
            stand(context, server, FrameSize.LARGE, form, List.of(AbominationPart.ARMS), ROW_X, FLAT_FEET, 90);
            aimFrom(context, server, ROW_X - 0.8, FLAT_FEET + 0.6, ROW_Z + 3.2, ROW_X, FLAT_FEET + 0.8, ROW_Z, 5);
            context.takeScreenshot("abomination-hide-seams-" + form.getSerializedName());
            clear(server);
        }
    }

    /** A Medium and a Large winged body folded on the ground, then held in the air with their wings open to twice their folded reach. */
    private static void wings(ClientGameTestContext context, TestServerContext server)
    {
        var parts = List.of(AbominationPart.WINGS);
        stand(context, server, FrameSize.MEDIUM, FrameForm.FLESH, parts, WING_X, FLAT_FEET, 0);
        stand(context, server, FrameSize.LARGE, FrameForm.EARTH, parts, WING_X + SPACING + 1, FLAT_FEET, 0);
        aimFrom(context, server, WING_X + 3, FLAT_FEET + 2.5, ROW_Z + 9, WING_X + 3, FLAT_FEET + 1, ROW_Z, 10);
        context.waitTicks(5);
        context.takeScreenshot("abomination-hide-wings-folded");
        aimFrom(context, server, WING_X + 3, FLAT_FEET + 4.5, ROW_Z - 6, WING_X + 3, FLAT_FEET + 1.5, ROW_Z, 5);
        context.takeScreenshot("abomination-hide-wings-folded-behind");
        server.runOnServer(minecraft -> bodies(minecraft).forEach(body ->
        {
            body.setNoGravity(true);
            body.teleportTo(body.getX(), FLAT_FEET + LIFT, body.getZ());
        }));
        waitForClient(context, 40, "Expected the lifted bodies to open their wings", minecraft -> clientBodies(minecraft).size() == 2
                && clientBodies(minecraft).stream().allMatch(body -> !body.onGround() && body.wingSpread(1) > 0.99F));
        aimFrom(context, server, WING_X + 3, FLAT_FEET + LIFT + 2, ROW_Z + 11, WING_X + 3, FLAT_FEET + LIFT + 1, ROW_Z, 5);
        context.takeScreenshot("abomination-hide-wings-open");
        aimFrom(context, server, WING_X + 3, FLAT_FEET + LIFT + 8, ROW_Z + 2, WING_X + 3, FLAT_FEET + LIFT, ROW_Z, 5);
        context.takeScreenshot("abomination-hide-wings-open-above");
        clear(server);
    }

    /** Jade over a guardian of Quickened Blood standing where it was let out. */
    private static void jade(ClientGameTestContext context, TestServerContext server)
    {
        stand(context, server, FrameSize.MEDIUM, FrameForm.EARTH, KIT, ROW_X, FLAT_FEET, 180, BloodTier.QUICKENED, Calling.GUARDIAN);
        hideGui(context, false);
        aimFrom(context, server, ROW_X, FLAT_FEET, ROW_Z - 3.5, ROW_X, FLAT_FEET + 0.7, ROW_Z, 10);
        context.waitTicks(20);
        context.takeScreenshot("abomination-hide-jade");
        hideGui(context, true);
        clear(server);
    }

    private static void stand(ClientGameTestContext context, TestServerContext server, FrameSize size, FrameForm form, List<AbominationPart> parts, double x,
                              double y, float yaw)
    {
        stand(context, server, size, form, parts, x, y, yaw, size == FrameSize.SMALL ? BloodTier.MAKER : BloodTier.ICHOR, Calling.COMPANION);
    }

    /** Forms a still body of this design for the player, past the roster, so several of one size may stand at once. */
    private static void stand(ClientGameTestContext context, TestServerContext server, FrameSize size, FrameForm form, List<AbominationPart> parts, double x,
                              double y, float yaw, BloodTier blood, Calling calling)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var body = Abomination.typeOf(size).create(level, EntitySpawnReason.COMMAND);
            expect(body != null, "Expected a " + size + " body");
            body.form(new AbominationDesign(size, form, blood, parts, Set.<OrganStop>of(), calling, 7), player(minecraft));
            body.snapTo(x, y, ROW_Z, yaw, 0);
            body.setYHeadRot(yaw);
            body.setYBodyRot(yaw);
            body.setNoAi(true);
            body.addTag(TAG);
            level.addFreshEntity(body);
            body.settle(level);
        });
        waitForClient(context, 40, "Expected the client to see the " + size + " " + form.getSerializedName() + " body",
                minecraft -> clientBodies(minecraft).stream().anyMatch(body -> body.design().size() == size && body.design().form() == form
                        && Math.abs(body.getX() - x) < 0.6));
    }

    private static List<Abomination> bodies(MinecraftServer minecraft)
    {
        return List.copyOf(minecraft.overworld().getEntities(EntityTypeTest.forClass(Abomination.class),
                body -> body.isAlive() && body.entityTags().contains(TAG)));
    }

    private static List<Abomination> clientBodies(Minecraft minecraft)
    {
        var level = minecraft.level;
        if (level == null)
            return List.of();
        var found = new ArrayList<Abomination>();
        for (var entity : level.entitiesForRendering())
            if (entity instanceof Abomination body && body.isAlive())
                found.add(body);
        return found;
    }

    private static void clear(TestServerContext server)
    {
        server.runOnServer(minecraft -> bodies(minecraft).forEach(Abomination::discard));
    }
}
