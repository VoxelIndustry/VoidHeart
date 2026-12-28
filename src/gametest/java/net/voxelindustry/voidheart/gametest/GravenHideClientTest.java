package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.voxelindustry.voidheart.api.VoidHeartApi;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.CombatStance;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.graven.GravenHide;
import net.voxelindustry.voidheart.common.content.abomination.graven.HideRules;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.Rune.Placement;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.mark.GravenMarks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;
import net.voxelindustry.voidheart.testmod.TestAddon;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Graven Hide in play, for a survival maker: a creature refuses a mark until its feeder studied the research, then eats one fed by hand, refuses a
 * Heartbreak mark and one more than its size holds. Its hide's weight is held back from its maker's other runes. A Wound mark answers a monster's blow from
 * the hide, paid in the creature's flesh, rests, and never pays below the floor; its maker's own blow gets no answer. Salt, sneaking, scours it out. An
 * addon's graven litany is carried by the hide and never answers.
 */
public class GravenHideClientTest implements FabricClientGameTest
{
    private static final int    Y = FLAT_FEET;
    private static final double X = 0.5;
    private static final double Z = 0.5;

    private static final Rune WOUND      = GearRuneClientTest.rune(RuneCarrier.BODY, Glyph.STILLNESS, Glyph.TOUCH, Glyph.WOUND);
    private static final Rune HEARTBREAK = GearRuneClientTest.rune(RuneCarrier.BODY, Glyph.FIERY, Glyph.BOLT, Glyph.HEARTBREAK);
    private static final Rune FIERY_WOUND    = GearRuneClientTest.rune(RuneCarrier.BODY, Glyph.FIERY, Glyph.TOUCH, Glyph.WOUND);
    private static final Rune SUFFERING_FALL = GearRuneClientTest.rune(RuneCarrier.BODY, Glyph.SUFFERING, Glyph.BURST, Glyph.FALL);

    @Override
    public void runTest(ClientGameTestContext context)
    {
        boolean gating = VoidHeartConfig.get().researchGating;
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                world.getConnection().waitForChunksRender();
                // Midnight, so the zombie never burns: fire quenches a Stillness rune
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                server.runOnServer(minecraft -> knowledge(minecraft).attune(2));
                tp(server, X, Y, Z);
                context.waitTicks(5);

                var body = spawnMedium(context, server);
                feeding(context, server, body);
                answering(context, server, body);
                scouring(context, server, body);
                litany(context, server, body);
                looks(context, server);
            }
            finally
            {
                VoidHeartConfig.get().researchGating = gating;
                server.runOnServer(minecraft -> GravenMarks.clear(player(minecraft)));
                restoreClient(context, server, saved);
            }
        }
    }

    private static UUID spawnMedium(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("execute as @a at @a run voidheart abomination spawn medium flesh");
        context.waitTicks(5);
        var id = server.computeOnServer(minecraft ->
        {
            var body = minecraft.overworld().getEntitiesOfClass(Abomination.class, player(minecraft).getBoundingBox().inflate(16), Abomination::isAlive).getLast();
            body.setStaying(true);
            body.setCombat(CombatStance.PASSIVE);
            body.snapTo(X + 3, Y, Z, 90, 0);
            body.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            return body.getUUID();
        });
        context.waitTicks(10);
        return id;
    }

    private static void feeding(ClientGameTestContext context, TestServerContext server, UUID body)
    {
        VoidHeartConfig.get().researchGating = true;
        server.runOnServer(minecraft -> knowledge(minecraft).getCompleted().remove(GravenHide.RESEARCH));
        expect(!feed(context, server, body, WOUND), "A feeder who never studied Graven Hide should be refused, the mark kept");

        server.runOnServer(minecraft -> knowledge(minecraft).getCompleted().add(GravenHide.RESEARCH));
        expect(!feed(context, server, body, HEARTBREAK), "A creature should refuse a Heartbreak mark");
        int bearsBefore = server.computeOnServer(minecraft -> GravenMarks.bearable(player(minecraft)));
        expect(feed(context, server, body, WOUND), "A creature should eat a Wound mark from its maker's hand");
        expect(hide(server, body) == 1, "Its hide should carry one mark");
        waitForClient(context, 40, "The client should see the mark in its hide", minecraft -> clientBody(minecraft, body) != null
                && GravenHide.shown(clientBody(minecraft, body)).equals(java.util.List.of(WOUND)));
        expect(server.computeOnServer(minecraft -> AbominationRoster.get(minecraft).keptOf(minecraft, player(minecraft).getUUID()).stream()
                .anyMatch(line -> line.size() == FrameSize.MEDIUM && line.graven().equals(java.util.List.of(WOUND)))), "The organ's Kept list should carry the mark");
        int bearsAfter = server.computeOnServer(minecraft -> GravenMarks.bearable(player(minecraft)));
        expect(bearsAfter == bearsBefore - WOUND.weight(), "The hide's weight should be held back from the maker: " + bearsBefore + " -> " + bearsAfter);
        expect(feed(context, server, body, WOUND), "A Medium hide should take a second mark");
        expect(!feed(context, server, body, WOUND), "A Medium hide should refuse a third mark");
        expect(hide(server, body) == 2, "Its hide should carry two marks");
        // Leave one, so the rest tests one at a time
        server.runOnServer(minecraft -> AbominationRoster.get(minecraft).scourNewest(body));
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
        VoidHeartConfig.get().researchGating = false;
    }

    private static void answering(ClientGameTestContext context, TestServerContext server, UUID body)
    {
        var zombie = server.computeOnServer(minecraft ->
        {
            var creature = abomination(minecraft, body);
            var mob = spawn(minecraft, EntityTypes.ZOMBIE, creature.getX(), Y, creature.getZ() + 2.5);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            mob.setHealth(200);
            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            mob.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);
            mob.setPersistenceRequired();
            return mob.getUUID();
        });
        context.waitTicks(5);

        // The maker's own blow gets no answer
        server.runOnServer(minecraft ->
        {
            var creature = abomination(minecraft, body);
            creature.setInvulnerableTime(0);
            creature.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().playerAttack(player(minecraft)), 1);
        });
        context.waitTicks(2);
        expect(!stilled(server, zombie), "The maker's blow should not set off the hide");

        server.runOnServer(minecraft -> abomination(minecraft, body).setHealth(abomination(minecraft, body).getMaxHealth()));
        float before = server.computeOnServer(minecraft -> abomination(minecraft, body).getHealth());
        hurtBy(server, body, zombie, 2);
        context.waitTicks(2);
        expect(stilled(server, zombie), "A monster's blow should answer the Wound mark from the hide and still it");
        float after = server.computeOnServer(minecraft -> abomination(minecraft, body).getHealth());
        // Armour softens the blow, never the price, so the creature lost at least the price besides
        float lost = before - after;
        expect(lost >= HideRules.price(WOUND) - 0.05F, "The answer should be paid in the creature's flesh: lost " + lost + ", price " + HideRules.price(WOUND));
        context.takeScreenshot("graven-hide-wound");

        server.runOnServer(minecraft -> living(minecraft, zombie).removeAllEffects());
        hurtBy(server, body, zombie, 1);
        context.waitTicks(2);
        expect(!stilled(server, zombie), "The mark should rest between answers");
        context.waitTicks(40);

        // At the floor, the hide pays nothing
        server.runOnServer(minecraft ->
        {
            var creature = abomination(minecraft, body);
            creature.setHealth(creature.getMaxHealth() * HideRules.FLOOR_SHARE + 1.5F);
        });
        hurtBy(server, body, zombie, 1);
        context.waitTicks(2);
        expect(!stilled(server, zombie), "A creature at its floor should get no answer from its hide");
        expect(server.computeOnServer(minecraft -> abomination(minecraft, body).isAlive()), "The hide should never kill its creature");
        server.runOnServer(minecraft ->
        {
            living(minecraft, zombie).discard();
            abomination(minecraft, body).setHealth(abomination(minecraft, body).getMaxHealth());
        });
        context.waitTicks(40);
    }

    private static void scouring(ClientGameTestContext context, TestServerContext server, UUID body)
    {
        standBack(context, server, body);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setItem(0, new ItemStack(VoidHeartItems.SALT, HideRules.SCOUR_SALT + 1));
            player.getInventory().setSelectedSlot(0);
        });
        aimAt(context, server, body);
        float before = server.computeOnServer(minecraft -> abomination(minecraft, body).getHealth());
        // Not sneaking, salt does nothing to the hide
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(3);
        expect(hide(server, body) == 1, "Salt used without sneaking should scour nothing");

        context.getInput().holdKey(options -> options.keyShift);
        context.waitTicks(3);
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(3);
        context.getInput().releaseKey(options -> options.keyShift);
        context.waitTicks(2);
        expect(hide(server, body) == 0, "Salt rubbed in sneaking should scour the mark from the hide");
        expect(server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().getCount()) == 1, "Scouring should take " + HideRules.SCOUR_SALT + " salt");
        expect(server.computeOnServer(minecraft -> abomination(minecraft, body).getHealth()) < before, "The salt should burn the creature");
        expect(server.computeOnServer(minecraft -> GravenMarks.hideWeight(minecraft, player(minecraft).getUUID())) == 0, "The maker should bear the weight again");
        waitForClient(context, 40, "The client should see the hide bare again", minecraft -> GravenHide.shown(clientBody(minecraft, body)).isEmpty());
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
    }

    /**
     * An addon's graven litany eaten by a creature: its hide carries it for the addon, which acts on it, only while its maker bears it, and never answers the
     * mark's trigger.
     */
    private static void litany(ClientGameTestContext context, TestServerContext server, UUID body)
    {
        var bond = new Rune(SlateSize.LESSER, List.of(new Placement(Glyph.byId(TestAddon.brineGlyph), 0, 0, 0), new Placement(Glyph.TOUCH, 3, 1, 0),
                new Placement(Glyph.STILL, 0, 2, 0), new Placement(Glyph.WOUND, 3, 3, 0)));
        standBack(context, server, body);
        expect(feed(context, server, body, bond), "A creature should eat the Brine Bond from its maker's hand");
        server.runOnServer(minecraft ->
        {
            expect(!VoidHeartApi.runes().carriesLitany(abomination(minecraft, body), TestAddon.brineBond), "A hide should carry no litany its maker never learned");
            knowledge(minecraft).getCompleted().add(Identifier.fromNamespaceAndPath(TestAddon.MOD_ID, "tide_lore"));
        });
        waitFor(context, server, TestAddon.BOND_PERIOD * 3, "The addon should let the creature carrying the Brine Bond breathe under water",
                minecraft -> abomination(minecraft, body).hasEffect(MobEffects.WATER_BREATHING));
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var creature = abomination(minecraft, body);
            expect(VoidHeartApi.runes().carriesLitany(creature, TestAddon.brineBond), "The API should tell the hide carries the Brine Bond");
            expect(!VoidHeartApi.runes().carriesLitany(player, TestAddon.brineBond), "Its maker should not carry it themselves");
            int attunement = knowledge(minecraft).getAttunement();
            knowledge(minecraft).setAttunement(0);
            boolean unborne = VoidHeartApi.runes().carriesLitany(creature, TestAddon.brineBond);
            knowledge(minecraft).setAttunement(attunement);
            expect(!unborne, "A hide should carry no litany its maker no longer bears");
        });

        var zombie = server.computeOnServer(minecraft ->
        {
            var creature = abomination(minecraft, body);
            var mob = spawn(minecraft, EntityTypes.ZOMBIE, creature.getX(), Y, creature.getZ() + 2.5);
            mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            mob.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);
            mob.setPersistenceRequired();
            return mob.getUUID();
        });
        context.waitTicks(5);
        hurtBy(server, body, zombie, 1);
        // Past the Still glyph's wait, so an answer it held back would have landed
        context.waitTicks(RuneBalance.STILL_WAIT_TICKS + 4);
        expect(!server.computeOnServer(minecraft -> living(minecraft, zombie).entityTags().contains(TestAddon.SOAKED)),
                "A graven litany in a hide should never answer its mark's trigger");
        server.runOnServer(minecraft -> living(minecraft, zombie).discard());
    }

    /**
     * A Large Flesh body with three marks of three elements, and a Medium Earth body with one, captured close from two sides; then Jade's tooltip on the
     * Large one listing its marks.
     */
    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(Abomination.class, player(minecraft).getBoundingBox().inflate(32)).forEach(Abomination::discard));
        context.waitTicks(5);
        var large = spawnAt(context, server, "large flesh", X + 4, Z);
        var medium = spawnAt(context, server, "medium earth", X + 4, Z + 5);
        server.runOnServer(minecraft ->
        {
            var roster = AbominationRoster.get(minecraft);
            var maker = player(minecraft).getUUID();
            roster.engrave(maker, FrameSize.LARGE, large, FIERY_WOUND);
            roster.engrave(maker, FrameSize.LARGE, large, WOUND);
            roster.engrave(maker, FrameSize.LARGE, large, SUFFERING_FALL);
            roster.engrave(maker, FrameSize.MEDIUM, medium, FIERY_WOUND);
        });
        waitForClient(context, 60, "The client should see every mark", minecraft -> clientBody(minecraft, large) != null && clientBody(minecraft, medium) != null
                && GravenHide.shown(clientBody(minecraft, large)).size() == 3 && GravenHide.shown(clientBody(minecraft, medium)).size() == 1);

        var at = server.computeOnServer(minecraft -> abomination(minecraft, large).getBoundingBox().getCenter());
        aimCamera(server, at.x - 2.6, Y, at.z - 1.2, at.x, at.y, at.z);
        context.waitTicks(10);
        context.takeScreenshot("graven-hide-large-left");
        aimCamera(server, at.x + 2.6, Y, at.z + 1.4, at.x, at.y, at.z);
        context.waitTicks(10);
        context.takeScreenshot("graven-hide-large-right");
        var earth = server.computeOnServer(minecraft -> abomination(minecraft, medium).getBoundingBox().getCenter());
        aimCamera(server, earth.x - 2.2, Y, earth.z - 0.8, earth.x, earth.y, earth.z);
        context.waitTicks(10);
        context.takeScreenshot("graven-hide-medium-earth");

        // Jade reads its marks from the server, so it waits for them
        hideGui(context, false);
        aimCamera(server, at.x - 3.2, Y, at.z, at.x, at.y, at.z);
        context.waitTicks(40);
        context.takeScreenshot("graven-hide-jade");
        hideGui(context, true);
    }

    private static UUID spawnAt(ClientGameTestContext context, TestServerContext server, String what, double x, double z)
    {
        server.runCommand("execute as @a at @a run voidheart abomination spawn " + what);
        context.waitTicks(5);
        var id = server.computeOnServer(minecraft ->
        {
            var body = minecraft.overworld().getEntitiesOfClass(Abomination.class, player(minecraft).getBoundingBox().inflate(16), Abomination::isAlive).getLast();
            body.setStaying(true);
            body.setCombat(CombatStance.PASSIVE);
            body.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            body.snapTo(x, Y, z, 120, 0);
            return body.getUUID();
        });
        context.waitTicks(10);
        return id;
    }

    private static Abomination clientBody(net.minecraft.client.Minecraft minecraft, UUID id)
    {
        for (var entity : minecraft.level.entitiesForRendering())
            if (entity.getUUID().equals(id) && entity instanceof Abomination body)
                return body;
        return null;
    }

    /**
     * Has the player use a mark holding this rune on the creature with a real click. A refused mark must stay in hand, and none may be eaten by the player.
     *
     * @return whether the creature took it
     */
    private static boolean feed(ClientGameTestContext context, TestServerContext server, UUID body, Rune rune)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            var stack = new ItemStack(RuneContent.GRAVEN_MARK);
            stack.set(VoidHeartDataComponents.RUNE, rune);
            player.getInventory().setItem(0, stack);
            player.getInventory().setSelectedSlot(0);
        });
        aimAt(context, server, body);
        int playerMarks = server.computeOnServer(minecraft -> GravenMarks.marks(player(minecraft)).size());
        context.getInput().holdKeyFor(options -> options.keyUse, 40);
        context.waitTicks(3);
        expect(server.computeOnServer(minecraft -> GravenMarks.marks(player(minecraft)).size()) == playerMarks,
                "The player should never eat a mark fed to a creature, " + server.computeOnServer(minecraft -> abomination(minecraft, body).distanceTo(player(minecraft))) + " blocks away");
        return server.computeOnServer(minecraft ->
        {
            var held = player(minecraft).getInventory().getItem(0);
            if (held.isEmpty())
                return true;
            expect(held.is(RuneContent.GRAVEN_MARK) && rune.equals(held.get(VoidHeartDataComponents.RUNE)), "A refused mark should be kept, held " + held);
            return false;
        });
    }

    /** Stands the creature back in reach, where blows and the salt's burn knock it out of. */
    private static void standBack(ClientGameTestContext context, TestServerContext server, UUID body)
    {
        server.runOnServer(minecraft ->
        {
            var creature = abomination(minecraft, body);
            creature.snapTo(X + 3, Y, Z, 90, 0);
            creature.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        });
        context.waitTicks(5);
    }

    private static void aimAt(ClientGameTestContext context, TestServerContext server, UUID body)
    {
        var at = server.computeOnServer(minecraft -> abomination(minecraft, body).getBoundingBox().getCenter());
        aimCamera(server, X, Y, Z, at.x, at.y, at.z);
        context.waitTicks(5);
    }

    private static int hide(TestServerContext server, UUID body)
    {
        return server.computeOnServer(minecraft -> AbominationRoster.get(minecraft).marksOf(body).size());
    }

    private static void hurtBy(TestServerContext server, UUID body, UUID attacker, float amount)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var creature = abomination(minecraft, body);
            creature.setInvulnerableTime(0);
            creature.hurtServer(level, level.damageSources().mobAttack(living(minecraft, attacker)), amount);
        });
    }

    private static Abomination abomination(MinecraftServer minecraft, UUID id)
    {
        return (Abomination) minecraft.overworld().getEntity(id);
    }

    private static LivingEntity living(MinecraftServer minecraft, UUID id)
    {
        return (LivingEntity) minecraft.overworld().getEntity(id);
    }

    private static boolean stilled(TestServerContext server, UUID id)
    {
        return server.computeOnServer(minecraft -> living(minecraft, id).hasEffect(RuneContent.STILLED));
    }
}
