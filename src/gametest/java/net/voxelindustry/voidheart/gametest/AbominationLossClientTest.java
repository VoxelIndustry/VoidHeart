package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.voxelindustry.voidheart.client.abomination.CreatureHealthHud;
import net.voxelindustry.voidheart.client.screen.AmalgamationOrganScreen;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationLegacy;
import net.voxelindustry.voidheart.common.content.abomination.AbominationMemoir;
import net.voxelindustry.voidheart.common.content.abomination.AbominationMemoir.Moment;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.ImpureReincarnation;
import net.voxelindustry.voidheart.common.content.abomination.MakingIngredients;
import net.voxelindustry.voidheart.common.content.abomination.Perennials;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import net.voxelindustry.voidheart.common.content.abomination.jar.LostJars;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganMenu;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;
import net.voxelindustry.voidheart.common.content.abomination.perennial.PerennialSeed;
import net.voxelindustry.voidheart.common.content.covenant.Covenants;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.mixin.client.ChatComponentAccessor;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * How a creature's health is shown and its loss told. Ridden, a Large mount's bar stands where the mount hearts would, and looked at, a creature's stands
 * under the crosshair. A long descent in flight is not struck as a fall once its wings fold near the ground. Each way of losing one is told in chat with
 * its cause: slain, spent for its player, lost with its jar and taken out of the world; and a mate's is told as the mate's. The organ's Legacy list then
 * holds each of the player's own, takes one released while it is open, lets go of one grown back meanwhile, and lays a lost one's making again from what the player carries.
 */
public class AbominationLossClientTest implements FabricClientGameTest
{
    private static final UUID MATE = UUID.fromString("5f0c6f3e-6a3b-4a51-9a55-0d6a2f6f7c11");
    private static final BlockPos CONSOLE = new BlockPos(0, FLAT_FEET, -3);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            world.getConnection().waitForChunksRender();
            try
            {
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode survival @a");
                server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
                hideGui(context, false);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                context.waitTicks(10);
                shown(context, server);
                descent(context, server);
                told(context, server);
                legacy(context, server);
                recreated(context, server);
            }
            finally
            {
                context.getInput().releaseKey(options -> options.keyUp);
                context.getInput().releaseKey(options -> options.keyJump);
                restoreClient(context, server, saved);
            }
        }
    }

    private static void shown(ClientGameTestContext context, TestServerContext server)
    {
        spawn(context, server, "large flesh wings+saddle_back mount", "Gruk");
        server.runOnServer(minecraft -> body(minecraft).setHealth(body(minecraft).getMaxHealth() * 0.6F));
        aimFrom(context, server, 0.5, FLAT_FEET, 0.5, 0.5, FLAT_FEET + 0.8, 6.5, 5);
        waitForClient(context, 40, "Expected the health of a creature looked at shown", minecraft -> CreatureHealthHud.seen() != null
                && Math.abs(CreatureHealthHud.seen().getHealth() / CreatureHealthHud.seen().getMaxHealth() - 0.6F) < 0.05F);
        context.takeScreenshot("abomination-health-looked-at");
        look(context, 180, 0);
        waitForClient(context, 40, "Expected its health hidden once looked away from", minecraft -> CreatureHealthHud.seen() == null);

        server.runOnServer(minecraft -> expect(player(minecraft).startRiding(body(minecraft)), "Expected the player seated"));
        look(context, 0, 0);
        waitForClient(context, 40, "Expected the client seated", minecraft -> minecraft.player.getVehicle() instanceof Abomination);
        context.waitTicks(15);
        context.takeScreenshot("abomination-health-ridden");
        server.runOnServer(minecraft -> body(minecraft).setHealth(body(minecraft).getMaxHealth() * 0.15F));
        context.waitTicks(5);
        context.takeScreenshot("abomination-health-ridden-low");
    }

    /** Up thirty blocks and nearly all the way down again, then its lift goes: only the last few blocks may count. */
    private static void descent(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> body(minecraft).setHealth(body(minecraft).getMaxHealth()));
        context.getInput().holdKey(options -> options.keyJump);
        waitFor(context, server, 300, "Expected it to rise", minecraft -> body(minecraft).getY() > FLAT_FEET + 30);
        context.getInput().releaseKey(options -> options.keyJump);
        look(context, 0, 90);
        context.getInput().holdKey(options -> options.keyUp);
        waitFor(context, server, 300, "Expected it to come down", minecraft -> body(minecraft).getY() < FLAT_FEET + 5);
        context.getInput().releaseKey(options -> options.keyUp);
        float before = server.computeOnServer(minecraft ->
        {
            expect(!body(minecraft).onGround(), "Expected it still in the air as its lift goes");
            body(minecraft).addEffect(new MobEffectInstance(VoidHeartEffects.STOLEN_LIFT, 60, 2));
            return body(minecraft).getHealth();
        });
        waitFor(context, server, 100, "Expected it to land", minecraft -> body(minecraft).onGround());
        context.waitTicks(3);
        float lost = before - server.computeOnServer(minecraft -> body(minecraft).getHealth());
        System.out.println("Landing after a long descent cost " + lost);
        expect(lost <= 5, "Expected only the drop since its wings folded to hurt it, lost " + lost);
        server.runOnServer(minecraft -> player(minecraft).stopRiding());
    }

    private static void told(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> body(minecraft).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().inWall(), 10_000));
        expectChat(context, "Your creature is gone. Gruk suffocated in a wall");
        context.waitTicks(30);

        spawn(context, server, "medium flesh", "Mote");
        server.runOnServer(minecraft ->
        {
            var jar = GlassJarItem.holding(body(minecraft));
            body(minecraft).enterJar();
            LostJars.lose(minecraft.overworld(), jar);
            LostJars.lose(minecraft.overworld(), jar);
        });
        expectChat(context, "Your creature is gone. Mote was lost when its jar was destroyed");

        spawn(context, server, "medium flesh", "Wisp");
        server.runOnServer(minecraft -> body(minecraft).discard());
        expectChat(context, "Your creature is gone. Wisp was taken out of the world without a blow");

        spawn(context, server, "medium flesh", "Husk");
        server.runOnServer(minecraft ->
        {
            for (var research : List.of("maker_of_life", "impure_reincarnation"))
                knowledge(minecraft).grant(id(research));
            expect(ImpureReincarnation.host(player(minecraft)) != null, "Expected the creature to stand ready to take its player's death");
            player(minecraft).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().magic(), 10_000);
        });
        String name = context.computeOnClient(minecraft -> minecraft.player.getScoreboardName());
        expectChat(context, "Your creature is gone. Husk gave its body so that " + name + " could stand up again");

        // A mate's, whose name this server never knew
        server.runOnServer(minecraft ->
        {
            var self = player(minecraft).getUUID();
            var covenants = Covenants.get(minecraft);
            expect(covenants.change(book -> book.invite(self, MATE)).done() && covenants.change(book -> book.accept(MATE, self)).done(), "Expected a covenant founded");
            var body = Abomination.typeOf(FrameSize.SMALL).create(minecraft.overworld(), EntitySpawnReason.COMMAND);
            body.formFor(body.design(), MATE);
            body.snapTo(3.5, FLAT_FEET, 3.5, 0, 0);
            body.setCustomName(Component.literal("Lent"));
            minecraft.overworld().addFreshEntity(body);
            AbominationRoster.get(minecraft).keep(MATE, FrameSize.SMALL, body.getUUID());
            body.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().lava(), 10_000);
        });
        expectChat(context, "A creature of your covenant is gone. Lent tried to swim in lava");
        context.takeScreenshot("abomination-losses-told");
        var lines = chat(context);
        expect(lines.stream().filter(line -> line.contains(" is gone. ")).count() == 5, "Expected each loss told once, chat " + lines);
    }

    private static void legacy(ClientGameTestContext context, TestServerContext server)
    {
        spawn(context, server, "medium flesh", "Tallow");
        server.runOnServer(minecraft ->
        {
            var maker = player(minecraft).getUUID();
            var legacy = AbominationLegacy.get(minecraft);
            expect(names(legacy.of(maker)).equals(List.of("Husk", "Wisp", "Mote", "Gruk")), "Expected the player's own losses newest first, got " + names(legacy.of(maker)));
            expect(legacy.of(maker).stream().allMatch(entry -> entry.lived().filter(ticks -> ticks > 0).isPresent()), "Expected each to have lived a while");
            expect(names(legacy.of(MATE)).equals(List.of("Lent")), "Expected the mate's loss kept for the mate");
            body(minecraft).sight(false);
            // One that lived long, with a blow's whole sentence to fit
            var gruk = legacy.of(maker).getLast();
            var life = new java.util.ArrayList<>(gruk.life());
            life.add(new AbominationMemoir.Event(Moment.GREAT_KILL, 20L * 60 * 48, Optional.of(Component.translatable("entity.minecraft.wither"))));
            life.add(new AbominationMemoir.Event(Moment.WEARY, AbominationMemoir.WEARY, Optional.empty()));
            life.add(new AbominationMemoir.Event(Moment.DAEDALUS, 20L * 60 * 95, Optional.empty()));
            legacy.record(maker, new AbominationLegacy.Entry(gruk.body(), gruk.design(), gruk.name(), gruk.cause(), Optional.of(20L * 60 * (3 * 60 + 12)), life));
            for (var entry : legacy.of(maker))
                System.out.println("Memoir of " + entry.name().orElse("") + ": " + AbominationMemoir.of(entry).stream()
                        .map(told -> told.moment() + " " + told.title().getString() + " / " + told.words().getString()).toList());
            expect(moments(gruk).containsAll(List.of(Moment.BREATH, Moment.MAKER, Moment.NAMED, Moment.RIDDEN)), "Expected Gruk's life kept, got " + moments(gruk));
            expect(moments(legacy.of(maker).getLast()).contains(Moment.JARRED), "Expected Mote to remember its jar, got " + moments(legacy.of(maker).getLast()));
            player(minecraft).getInventory().clearContent();
        });
        server.runCommand("execute as @a at @a run tp @s 0.5 " + FLAT_FEET + " 0.5 180 0");
        context.waitTicks(5);
        server.runCommand("execute as @a at @a run voidheart abomination organ 3");
        context.waitTicks(5);
        openOrgan(context, server);
        press(context, 181, 11);
        waitForClient(context, 20, "Expected the Legacy list shown with four", minecraft -> menu(minecraft).legacyShown() && menu(minecraft).getLegacy().size() == 4);
        // Over the advancements its losses earned
        context.runOnClient(minecraft -> minecraft.gui.toastManager().clear());
        hover(context, panelPoint(context, -30, 200));
        context.takeScreenshot("abomination-legacy-list");
        hover(context, panelPoint(context, 60, 35));
        context.waitTicks(3);
        context.takeScreenshot("abomination-legacy");

        life(context);

        // Released while the organ is open
        press(context, 223, 11);
        waitForClient(context, 20, "Expected the Kept list shown", minecraft -> menu(minecraft).rosterShown());
        press(context, 211, 54);
        press(context, 211, 54);
        waitForClient(context, 40, "Expected the one released listed at once", minecraft -> names(menu(minecraft).getLegacy()).getFirst().equals("Tallow"));
        expect(context.computeOnClient(minecraft -> moments(menu(minecraft).getLegacy().getFirst())).contains(Moment.NAMED), "Expected one released to keep its life");
        expectChat(context, "Your creature is gone. Tallow was released at the organ by its maker");

        // Gruk again, with its frame and wings carried but neither a saddle back nor a jar, over a stray item laid before
        server.runOnServer(minecraft ->
        {
            var design = AbominationLegacy.get(minecraft).of(player(minecraft).getUUID()).stream().filter(entry -> entry.name().equals(Optional.of("Gruk")))
                    .findFirst().orElseThrow().design();
            player(minecraft).getInventory().add(MakingIngredients.frame(design));
            player(minecraft).getInventory().add(MakingIngredients.reagent(design, AbominationPart.WINGS));
            organ(minecraft).setItem(AmalgamationOrganTile.REAGENT, new ItemStack(Items.STICK));
        });
        press(context, 181, 11);
        waitForClient(context, 20, "Expected the Legacy list shown again", minecraft -> menu(minecraft).legacyShown());
        hover(context, panelPoint(context, 207, 28 + 26));
        context.waitTicks(3);
        context.takeScreenshot("abomination-legacy-recreate");
        press(context, 207, 28 + 26);
        waitForClient(context, 40, "Expected the slots shown with Gruk's frame laid", minecraft -> menu(minecraft).makingShown() && !menu(minecraft).frame().isEmpty());
        hover(context, panelPoint(context, -30, 200));
        context.takeScreenshot("abomination-legacy-lacking");
        hover(context, panelPoint(context, 50 + 18 + 8, 46));
        context.waitTicks(3);
        context.takeScreenshot("abomination-legacy-laid");
        server.runOnServer(minecraft ->
        {
            var laid = organ(minecraft).laidDesign();
            var design = AbominationLegacy.get(minecraft).of(player(minecraft).getUUID()).get(1).design();
            expect(laid != null && laid.size() == FrameSize.LARGE && laid.form() == design.form() && laid.parts().equals(List.of(AbominationPart.WINGS)),
                    "Expected its frame and wings laid and the stick gone, got " + laid);
            expect(laid.seed() == design.seed() && laid.calling() == Calling.MOUNT && laid.stops().equals(design.stops()), "Expected its look, calling and stops set, got " + laid);
            var pack = player(minecraft).getInventory();
            expect(pack.countItem(Items.STICK) == 1, "Expected the stray stick handed back");
            expect(pack.getNonEquipmentItems().stream().filter(stack -> !stack.isEmpty()).count() == 1, "Expected nothing else left in the pack");
            pack.add(MakingIngredients.reagent(design, AbominationPart.SADDLE_BACK));
            pack.add(new ItemStack(AbominationContent.GLASS_JAR));
        });
        // Asked again with the rest at hand, it completes what is laid
        press(context, 181, 11);
        press(context, 207, 28 + 26);
        waitFor(context, server, 40, "Expected the making whole", minecraft ->
        {
            var laid = organ(minecraft).laidDesign();
            var design = AbominationLegacy.get(minecraft).of(player(minecraft).getUUID()).get(1).design();
            return laid != null && Set.copyOf(laid.parts()).equals(Set.copyOf(design.parts())) && AmalgamationOrganTile.isEmptyJar(organ(minecraft).getItem(AmalgamationOrganTile.JAR));
        });
        context.waitTicks(3);
        context.takeScreenshot("abomination-legacy-whole");

        // One made is known at once, before it first ticks; slain with a seed cut of it, it is listed until it grows back, the organ open throughout
        var seed = server.computeOnServer(minecraft ->
        {
            var maker = player(minecraft);
            minecraft.getCommands().performPrefixedCommand(minecraft.createCommandSourceStack(),
                    "execute as @a at @a positioned 0.5 " + FLAT_FEET + " 8.5 run voidheart abomination spawn medium earth");
            var body = body(minecraft);
            var roster = AbominationRoster.get(minecraft);
            expect(body.tickCount == 0 && roster.lastSeen(body.getUUID()).isPresent(), "Expected a new creature sighted before its first tick");
            var cut = new PerennialSeed(maker.getUUID(), body.getUUID(), body.design(), roster.cutSeed(body.getUUID()), Optional.empty());
            body.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().genericKill(), 10_000);
            return cut;
        });
        waitForClient(context, 40, "Expected the one slain listed in the open organ", minecraft -> lists(minecraft, seed.body()));
        waitFor(context, server, 60, "Expected it to lie fallow", minecraft -> Perennials.canRegrow(minecraft.overworld(), seed, new BlockPos(0, FLAT_FEET, 12)));
        server.runOnServer(minecraft -> expect(Perennials.regrow(minecraft.overworld(), seed, new BlockPos(0, FLAT_FEET, 12)), "Expected it to grow back"));
        waitForClient(context, 40, "Expected the one grown back off the open organ's list", minecraft -> !lists(minecraft, seed.body()));
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    /** Reads the newest lost creature's life, long enough to scroll, and the oldest's, and leaves it by each way back. */
    private static void life(ClientGameTestContext context)
    {
        press(context, 60, 20 + 13);
        waitForClient(context, 20, "Expected a life shown over the inventory", minecraft -> menu(minecraft).lifeShown()
                && menu(minecraft).slots.stream().noneMatch(net.minecraft.world.inventory.Slot::isActive));
        expect(context.computeOnClient(minecraft -> menu(minecraft).getLegacy().getFirst().body().equals(screen(minecraft).readBody()) && !screen(minecraft).readToEnd()),
                "Expected the newest one's life shown from its making");
        hover(context, panelPoint(context, 200, 150));
        context.takeScreenshot("abomination-life");
        for (int notch = 0; notch < 30; notch++)
            context.getInput().scroll(-1);
        context.waitTicks(3);
        expect(context.computeOnClient(minecraft -> screen(minecraft).readToEnd()), "Expected the wheel to scroll its life to the end");
        context.takeScreenshot("abomination-life-end");
        context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_RETURN);
        context.getInput().pressKey(com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE);
        waitForClient(context, 20, "Expected Escape to lead back to the list", minecraft -> menu(minecraft).legacyShown() && !menu(minecraft).playing());
        expect(context.computeOnClient(minecraft -> minecraft.gui.screen().getFocused() == null), "Expected no row left lit by the click that opened a life");
        hover(context, panelPoint(context, 60, 35));
        for (int notch = 0; notch < 2; notch++)
            context.getInput().scroll(-1);
        context.waitTicks(2);
        press(context, 60, 20 + 26 * 2 + 13);
        waitForClient(context, 20, "Expected the oldest one's life shown", minecraft -> menu(minecraft).getLegacy().getLast().body().equals(screen(minecraft).readBody()));
        hover(context, panelPoint(context, 200, 150));
        context.takeScreenshot("abomination-life-oldest");
        press(context, 217, 32);
        waitForClient(context, 20, "Expected the Back plate to lead back to the list", minecraft -> menu(minecraft).legacyShown());
        hover(context, panelPoint(context, 60, 35));
        for (int notch = 0; notch < 2; notch++)
            context.getInput().scroll(1);
        context.waitTicks(2);
    }

    /** A lost creature stood up again by its name, in any case, with its life going on; refused while its place is held, or for a name nobody bore. */
    private static void recreated(ClientGameTestContext context, TestServerContext server)
    {
        // The one grown back holds the Medium place, so nobody finds one until it falls
        server.runCommand("execute as @a at @a run voidheart abomination recreate Mote");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var maker = player(minecraft).getUUID();
            expect(names(AbominationLegacy.get(minecraft).of(maker)).contains("Mote"), "Expected Mote kept on the list with no place free");
            var holder = AbominationRoster.get(minecraft).keptBy(maker, FrameSize.MEDIUM).map(minecraft.overworld()::getEntity).orElseThrow();
            ((Abomination) holder).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().genericKill(), 10_000);
        });
        waitFor(context, server, 60, "Expected the Medium place free", minecraft -> AbominationRoster.get(minecraft).keptBy(player(minecraft).getUUID(), FrameSize.MEDIUM).isEmpty());

        // The organ stands where it would, so it is refused with nothing lost
        server.runCommand("execute as @a at @a run voidheart abomination recreate Mote");
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var maker = player(minecraft).getUUID();
            expect(AbominationRoster.get(minecraft).keptBy(maker, FrameSize.MEDIUM).isEmpty() && names(AbominationLegacy.get(minecraft).of(maker)).contains("Mote"),
                    "Expected Mote kept on the list with no room to stand");
        });
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
        context.waitTicks(5);

        // Mote takes it, so Husk finds none
        for (var name : List.of("mote", "Husk", "Nobody"))
            server.runCommand("execute as @a at @a run voidheart abomination recreate " + name);
        context.waitTicks(25);
        server.runOnServer(minecraft ->
        {
            var maker = player(minecraft).getUUID();
            var roster = AbominationRoster.get(minecraft);
            var id = roster.keptBy(maker, FrameSize.MEDIUM).orElseThrow(() -> new AssertionError("Expected the Medium place held again"));
            expect(minecraft.overworld().getEntity(id) instanceof Abomination mote && mote.isAlive() && mote.getName().getString().equals("Mote")
                    && maker.equals(mote.makerId()), "Expected Mote standing by its name");
            expect(roster.remembers(id, Moment.JARRED) && roster.lastSeen(id).flatMap(AbominationRoster.Sighting::born).isPresent(), "Expected its life to go on");
            var left = names(AbominationLegacy.get(minecraft).of(maker));
            expect(!left.contains("Mote") && left.contains("Husk"), "Expected Mote alone off the list, got " + left);

            // Released, its old body is doomed, yet it can be stood up again and stays
            minecraft.overworld().getEntity(id).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().genericKill(), 10_000);
        });
        context.waitTicks(30);
        server.runCommand("execute as @a at @a run voidheart abomination recreate Tallow");
        context.waitTicks(25);
        server.runOnServer(minecraft -> expect(AbominationRoster.get(minecraft).keptBy(player(minecraft).getUUID(), FrameSize.MEDIUM)
                .map(minecraft.overworld()::getEntity).filter(body -> body.isAlive() && body.getName().getString().equals("Tallow")).isPresent(),
                "Expected the one released standing again"));

        // Lying fallow, it takes its own place back and its seed withers
        var seed = server.computeOnServer(minecraft ->
        {
            var maker = player(minecraft).getUUID();
            var roster = AbominationRoster.get(minecraft);
            var body = (Abomination) minecraft.overworld().getEntity(roster.keptBy(maker, FrameSize.MEDIUM).orElseThrow());
            var cut = new PerennialSeed(maker, body.getUUID(), body.design(), roster.cutSeed(body.getUUID()), Optional.empty());
            body.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().genericKill(), 10_000);
            return cut;
        });
        waitFor(context, server, 60, "Expected it to lie fallow", minecraft -> AbominationRoster.get(minecraft).isFallow(seed.body()));
        server.runCommand("execute as @a at @a run voidheart abomination recreate Tallow");
        context.waitTicks(25);
        server.runOnServer(minecraft ->
        {
            var held = AbominationRoster.get(minecraft).keptBy(player(minecraft).getUUID(), FrameSize.MEDIUM);
            expect(held.filter(id -> !id.equals(seed.body())).map(minecraft.overworld()::getEntity).filter(net.minecraft.world.entity.Entity::isAlive).isPresent(),
                    "Expected the fallow one standing again in its place");
            expect(!Perennials.canRegrow(minecraft.overworld(), seed, new BlockPos(0, FLAT_FEET, 12)), "Expected its seed withered");
        });
        makerDies(context, server);
    }

    /** Its maker's death is remembered only by a creature that saw it, not by one behind a wall. */
    private static void makerDies(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("gamerule immediate_respawn true");
        for (boolean walled : List.of(true, false))
        {
            server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 0 0");
            server.runCommand("fill -6 " + FLAT_FEET + " 3 6 " + (FLAT_FEET + 6) + " 3 " + (walled ? "stone" : "air"));
            server.runOnServer(minecraft ->
            {
                var body = kept(minecraft);
                body.setNoAi(true);
                body.snapTo(0.5, FLAT_FEET, 6.5, 180, 0);
            });
            context.waitTicks(5);
            server.runOnServer(minecraft -> player(minecraft).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().genericKill(), 10_000));
            waitFor(context, server, 100, "Expected the player to respawn", minecraft -> player(minecraft).isAlive());
            context.waitTicks(10);
            server.runOnServer(minecraft -> expect(AbominationRoster.get(minecraft).remembers(kept(minecraft).getUUID(), Moment.MAKER_DIED) != walled,
                    walled ? "Expected a death behind a wall unseen" : "Expected a death in sight remembered"));
        }
    }

    private static Abomination kept(MinecraftServer minecraft)
    {
        return (Abomination) AbominationRoster.get(minecraft).keptBy(player(minecraft).getUUID(), FrameSize.MEDIUM).map(minecraft.overworld()::getEntity).orElseThrow();
    }

    private static List<Moment> moments(AbominationLegacy.Entry entry)
    {
        return entry.life().stream().map(AbominationMemoir.Event::moment).toList();
    }

    private static boolean lists(net.minecraft.client.Minecraft minecraft, UUID body)
    {
        return menu(minecraft).getLegacy().stream().anyMatch(entry -> entry.body().equals(body));
    }

    private static List<String> names(List<AbominationLegacy.Entry> entries)
    {
        return entries.stream().map(entry -> entry.name().orElse("")).toList();
    }

    private static AmalgamationOrganMenu menu(net.minecraft.client.Minecraft minecraft)
    {
        return ((AmalgamationOrganScreen) minecraft.gui.screen()).getMenu();
    }

    private static AmalgamationOrganScreen screen(net.minecraft.client.Minecraft minecraft)
    {
        return (AmalgamationOrganScreen) minecraft.gui.screen();
    }

    private static AmalgamationOrganTile organ(MinecraftServer minecraft)
    {
        return (AmalgamationOrganTile) minecraft.overworld().getBlockEntity(CONSOLE);
    }

    private static void openOrgan(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, 0.5, FLAT_FEET, -1.5, 0.5, FLAT_FEET + 0.5, CONSOLE.getZ() + 0.5, 3);
        rightClick(context);
        waitForClient(context, 40, "Expected the organ's screen to open", minecraft -> minecraft.gui.screen() instanceof AmalgamationOrganScreen);
    }

    private static void press(ClientGameTestContext context, int x, int y)
    {
        var at = panelPoint(context, x, y);
        click(context, at[0], at[1], 4);
    }

    /** A point on the organ's panel, in GUI units, from its place on the 248 by 232 panel centred on the screen. */
    private static int[] panelPoint(ClientGameTestContext context, int x, int y)
    {
        return context.computeOnClient(minecraft -> new int[] {
                (minecraft.getWindow().getGuiScaledWidth() - 248) / 2 + x,
                (minecraft.getWindow().getGuiScaledHeight() - 232) / 2 + y });
    }

    private static void expectChat(ClientGameTestContext context, String line)
    {
        waitForClient(context, 40, "Expected the chat to say \"" + line + "\"", minecraft -> lines(minecraft).contains(line));
    }

    private static List<String> chat(ClientGameTestContext context)
    {
        return context.computeOnClient(AbominationLossClientTest::lines);
    }

    private static List<String> lines(net.minecraft.client.Minecraft minecraft)
    {
        return ((ChatComponentAccessor) minecraft.gui.hud.getChat()).voidheart$allMessages().stream().map(message -> message.content().getString()).toList();
    }

    private static void spawn(ClientGameTestContext context, TestServerContext server, String design, String name)
    {
        server.runCommand("execute as @a at @a run voidheart abomination spawn " + design);
        context.waitTicks(2);
        server.runOnServer(minecraft ->
        {
            var body = body(minecraft);
            body.rename(name);
            body.setStaying(true);
            body.teleportTo(0.5, FLAT_FEET, 6.5);
        });
        context.waitTicks(10);
    }

    private static void look(ClientGameTestContext context, float yaw, float pitch)
    {
        context.runOnClient(minecraft ->
        {
            minecraft.player.setYRot(yaw);
            minecraft.player.setXRot(pitch);
        });
    }

    private static Abomination body(MinecraftServer minecraft)
    {
        for (var size : FrameSize.values())
            for (var body : minecraft.overworld().getEntities(Abomination.typeOf(size), Abomination::isAlive))
                return body;
        throw new AssertionError("Expected a creature in the overworld");
    }
}
