package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.rune.FormDelivery;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GlyphRole;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneForetelling;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.testmod.TestAddon;

import java.util.List;
import java.util.stream.Collectors;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The test addon's glyphs through the API: Brine, an element graved with the addon's essence, and Harpoon, a form carried as a Bolt. Its research teaches
 * them, the Graving Table foretells the addon's own effect in its words, and a staff of Brine Harpoon flies at a zombie twice a bolt's reach, soaking it
 * through the addon's effect and slowing it.
 */
public class AddonGlyphClientTest implements FabricClientGameTest
{
    private static final int GROUND_Y = -60;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var brine = Glyph.byId(Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "brine"));
        var harpoon = Glyph.byId(Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "harpoon"));
        expect(brine != null && brine.role() == GlyphRole.ELEMENT && !brine.isBuiltIn(), "The addon's Brine should be registered as an element");
        expect(harpoon != null && harpoon.role() == GlyphRole.FORM && harpoon.delivery() == FormDelivery.BOLT, "The addon's Harpoon should be carried as a Bolt");
        expect(brine.element().essence() == TestAddon.brine, "Brine should be graved with the addon's essence");
        var rune = new Rune(SlateSize.LESSER, List.of(new Placement(brine, 0, 0, 0), new Placement(harpoon, 0, 2, 0)));

        var camera = context.computeOnClient(minecraft -> minecraft.options.getCameraType());
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
            freezeTime(server, "midnight");
            server.runCommand("gamerule spawn_mobs false");
            server.runCommand("gamemode survival @a");
            server.runCommand("clear @a");
            server.runOnServer(minecraft -> knowledge(minecraft).attune(1));

            server.runOnServer(minecraft ->
            {
                var data = knowledge(minecraft);
                var tree = Knowledge.tree(minecraft.registryAccess());
                expect(!data.knowsGlyph(brine, tree), "Brine should be unknown before the addon's research");
                data.grant(Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "deep_husk"));
                expect(data.knowsGlyph(brine, tree) && data.knowsGlyph(harpoon, tree), "The addon's research should teach Brine and Harpoon");
            });

            // The table foretells it in the addon's words: its glyphs named, its own effect described by its handler
            var foretold = context.computeOnClient(minecraft -> RuneForetelling.lines(rune, RuneCarrier.STAFF, new ItemStack(RuneContent.RUNE_STAFF), false,
                    null, null).stream().map(Component::getString).collect(Collectors.joining("\n")));
            expect(foretold.contains("soaks it through"), "The foretelling should describe the addon's effect, got:\n" + foretold);
            var named = context.computeOnClient(minecraft -> Component.translatable(brine.translationKey()).getString());
            expect(named.equals("Brine"), "Brine should be named by the addon's translations, got " + named);

            tp(server, 0.5, GROUND_Y, 0.5);
            server.runOnServer(minecraft ->
            {
                var staff = new ItemStack(RuneContent.RUNE_STAFF);
                staff.set(VoidHeartDataComponents.RUNE, rune);
                RuneHolders.setCharge(staff, brine, RuneBalance.STAFF_CHARGE);
                var player = player(minecraft);
                player.getInventory().setItem(0, staff);
                player.getInventory().setSelectedSlot(0);
            });
            // Further than a plain bolt flies, which the Harpoon's doubled reach still makes
            double distance = RuneBalance.BOLT_RANGE * 1.5;
            var zombie = server.computeOnServer(minecraft ->
            {
                var mob = spawn(minecraft, EntityTypes.ZOMBIE, 0.5, GROUND_Y, 0.5 + distance);
                mob.setNoAi(true);
                return mob.getUUID();
            });
            aimCamera(server, 0.5, GROUND_Y, 0.5, 0.5, GROUND_Y + 1.5, 0.5 + distance);
            context.waitTicks(5);
            context.getInput().holdKey(options -> options.keyUse);
            context.waitTicks(RuneBalance.CAST_WINDUP + 2);
            context.getInput().releaseKey(options -> options.keyUse);
            context.waitTicks(4);
            context.takeScreenshot("addon-glyph-harpoon");
            waitFor(context, server, 100, "A Brine Harpoon should reach a zombie past a bolt's range and soak it through the addon's effect",
                    minecraft -> minecraft.overworld().getEntity(zombie) instanceof LivingEntity mob && mob.entityTags().contains(TestAddon.SOAKED));
            expect(server.computeOnServer(minecraft -> minecraft.overworld().getEntity(zombie) instanceof LivingEntity mob && mob.hasEffect(MobEffects.SLOWNESS)),
                    "Brine should slow what it soaks");
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }
}
