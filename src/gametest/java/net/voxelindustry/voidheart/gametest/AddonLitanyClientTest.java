package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.CameraType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.api.VoidHeartApi;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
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
 * The test addon's litany through the API: the Tidal Call, Brine and a Harpoon touching, its arrangement the addon's data and its cast the addon's code.
 * Unknown, a staff of it casts its glyphs; once Tide Lore teaches it, the staff answers as the litany, foretold and refused in the addon's words, and draws
 * the litany's cost.
 */
public class AddonLitanyClientTest implements FabricClientGameTest
{
    private static final int GROUND_Y = -60;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var litany = TestAddon.tidalCall;
        expect(litany.equals(Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "tidal_call")) && Litanies.castOf(litany) != null,
                "The addon's Tidal Call should have its cast registered");
        var brine = Glyph.byId(TestAddon.brineGlyph);
        var harpoon = Glyph.byId(TestAddon.harpoonGlyph);
        var rune = new Rune(SlateSize.LESSER, List.of(new Placement(brine, 0, 0, 0), new Placement(harpoon, 0, 2, 0)));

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
            server.runOnServer(minecraft -> knowledge(minecraft).attune(1));

            server.runOnServer(minecraft ->
            {
                var player = player(minecraft);
                expect(Litanies.matching(minecraft.registryAccess(), rune, RuneCarrier.STAFF, id -> true) != null,
                        "Brine touching a Harpoon should be the addon's litany by its data");
                expect(!VoidHeartApi.runes().knowsLitany(player, litany), "The Tidal Call should be unknown before Tide Lore");
                knowledge(minecraft).grant(Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "deep_husk"));
                knowledge(minecraft).grant(Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "tide_lore"));
                Litanies.tell(player);
                expect(VoidHeartApi.runes().knowsLitany(player, litany), "Tide Lore should teach the Tidal Call");
                expect(Litanies.answering(player, rune, RuneCarrier.STAFF) != null, "The rune should answer as the Tidal Call to one who knows it");

                // Standing in fire, it refuses in the addon's words
                player.setRemainingFireTicks(100);
                var refused = Litanies.castOf(litany).refusalMessage(minecraft.overworld(), player);
                expect(refused != null && refused.getString().equals("The tide won't come into fire"), "The Tidal Call should refuse one on fire, got " + refused);
                player.clearFire();
            });
            context.waitTicks(5);
            var foretold = context.computeOnClient(minecraft -> RuneForetelling.lines(rune, RuneCarrier.STAFF, new ItemStack(RuneContent.RUNE_STAFF), false,
                    litany, null).stream().map(Component::getString).collect(Collectors.joining("\n")));
            expect(foretold.contains("Tidal Call") && foretold.contains("breathe under water"),
                    "The foretelling should name the addon's litany and what it does, got:\n" + foretold);

            tp(server, 0.5, GROUND_Y, 0.5);
            server.runOnServer(minecraft ->
            {
                var staff = new ItemStack(RuneContent.RUNE_STAFF);
                staff.set(VoidHeartDataComponents.RUNE, rune);
                RuneHolders.setCharge(staff, brine, RuneHolders.capacity(staff));
                var player = player(minecraft);
                player.getInventory().setItem(0, staff);
                player.getInventory().setSelectedSlot(0);
            });
            int full = server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getMainHandItem()));
            context.waitTicks(5);
            context.getInput().holdKey(options -> options.keyUse);
            context.waitTicks(RuneBalance.CAST_WINDUP + 2);
            context.getInput().releaseKey(options -> options.keyUse);
            waitFor(context, server, 60, "A staff of the Tidal Call should cast the addon's litany",
                    minecraft -> player(minecraft).entityTags().contains(TestAddon.TIDE_CALLED));
            expect(server.computeOnServer(minecraft -> player(minecraft).hasEffect(MobEffects.WATER_BREATHING)), "The Tidal Call should let its caster breathe under water");
            int left = server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getMainHandItem()));
            expect(full - left == 30, "The litany should draw its own cost of 30, drew " + (full - left));
        }
        finally
        {
            context.runOnClient(minecraft -> minecraft.options.setCameraType(camera));
        }
    }
}
