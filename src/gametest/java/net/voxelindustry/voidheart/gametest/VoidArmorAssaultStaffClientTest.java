package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.render.KleinStarRender;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorDrain;
import net.voxelindustry.voidheart.common.content.armor.ArmorGridKind;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.ArmorHotbar;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.content.armor.WornArmor;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStar;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarBalance;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarLitany;
import net.voxelindustry.voidheart.common.content.rune.AssaultStaff;
import net.voxelindustry.voidheart.common.content.rune.Glyph;
import net.voxelindustry.voidheart.common.content.rune.GravingMenu;
import net.voxelindustry.voidheart.common.content.rune.GravingTableBlock;
import net.voxelindustry.voidheart.common.content.rune.GravingTableTile;
import net.voxelindustry.voidheart.common.content.rune.Litanies;
import net.voxelindustry.voidheart.common.content.rune.Rune;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneCarrier;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneEffects;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.rune.SlateSize;
import net.voxelindustry.voidheart.common.content.rune.TallymansCountLitany;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The Void Armor's Assault Staff. Laid on the Graving Table it is read as its own carrier and takes a staff's slate, a Supreme one included, with no memoriam
 * or ink. Set in the frame's limbs and worn, it takes a key after the racks'; pressed, it winds up without casting or paying, then lets a Fiery Bolt go at a
 * zombie for a fifth of a mount's price, and rests. Captures show the cannon on the frame from behind and before it, recoiling, and its key in the hotbar. Every
 * litany reads on it: a Tallyman's Count marks the zombie it looks at and a Klein Star grows on its muzzle, each at the litany's price and rest.
 */
public class VoidArmorAssaultStaffClientTest implements FabricClientGameTest
{
    private static final Vec3     STAND = new Vec3(0.5, FLAT_FEET, 0.5);
    private static final BlockPos TABLE = new BlockPos(-6, FLAT_FEET, 0);

    /** A staff's slate: no trigger glyph, as a staff needs none. */
    private static final Rune BOLT    = GearRuneClientTest.rune(SlateSize.GREATER, RuneCarrier.STAFF, Glyph.FIERY, Glyph.BOLT);
    private static final Rune SUPREME = GearRuneClientTest.rune(SlateSize.SUPREME, RuneCarrier.STAFF, Glyph.FIERY, Glyph.BOLT);

    private static final Identifier TALLY = Identifier.fromNamespaceAndPath("voidheart", "tallymans_count");

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden()));
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "noon");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                clearArea(server, 0);
                clearScene(server);
                server.runOnServer(minecraft -> knowledge(minecraft).attune(3));
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                tp(server, STAND.x, STAND.y, STAND.z);
                context.waitTicks(10);

                lore(context);
                graving(context, server);
                stepIn(context, server);
                arm(context, server);
                looks(context, server);
                fire(context, server);
                disarm(context, server);
                swordHits(context, server);
                litanies(context, server);
                clearScene(server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void graving(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            minecraft.overworld().setBlockAndUpdate(TABLE, RuneContent.GRAVING_TABLE.defaultBlockState());
            ((GravingTableTile) minecraft.overworld().getBlockEntity(TABLE)).setOwner(UUID.randomUUID());
            ((GravingTableTile) minecraft.overworld().getBlockEntity(TABLE)).work().setItem(0, staff(null));
            player(minecraft).getInventory().clearContent();
            GravingTableBlock.open(player(minecraft), TABLE);
        });
        context.waitTicks(5);
        server.runOnServer(minecraft ->
        {
            var menu = (GravingMenu) player(minecraft).containerMenu;
            expect(menu.carrier() == RuneCarrier.ASSAULT_STAFF, "An Assault Staff on the table should be read as its own carrier, got " + menu.carrier());
            var slate = new ItemStack(RuneContent.slate(SUPREME.slate()));
            slate.set(VoidHeartDataComponents.RUNE, SUPREME);
            menu.setCarried(slate);
            expect(menu.setRefusal() == null, "The staff should take a Supreme staff slate with no memoriam or ink, refused for " + menu.setRefusal());
            menu.clickMenuButton(player(minecraft), GravingMenu.setSlateButton());
            expect(SUPREME.equals(menu.workStack().get(VoidHeartDataComponents.RUNE)), "The staff should take the slate's rune");
            expect(!RuneHolders.keepsCharge(menu.workStack()), "The staff keeps no charge of its own for a pedestal to fill");
            menu.setCarried(ItemStack.EMPTY);
            player(minecraft).closeContainer();
        });
        context.waitTicks(2);
    }

    /**
     * Every module, the staff among them, says what it belongs to first, under its name.
     */
    private static void lore(ClientGameTestContext context)
    {
        for (var module : ArmorModule.values())
        {
            var lines = context.computeOnClient(minecraft -> new ItemStack(VoidArmorContent.MODULES.get(module))
                    .getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(minecraft.level), minecraft.player,
                            net.minecraft.world.item.TooltipFlag.NORMAL).stream().map(line -> line.getString()).toList());
            expect(lines.size() > 1 && lines.get(1).equals("Void Armor module"), "Expected " + module + " to say it is a Void Armor module, got " + lines);
        }
    }

    private static ItemStack frame()
    {
        return frame(BOLT);
    }

    private static ItemStack frame(Rune rune)
    {
        var grids = ArmorGrids.EMPTY
                .with(ArmorGridKind.CORE, new Placement(ArmorModule.BATTERY_CELL, 0, 0, 0))
                .with(ArmorGridKind.LIMBS, new Placement(ArmorModule.ASSAULT_STAFF, 0, 0, 0, rune));
        expect(grids.mounts().size() == 1, "The test frame should hold the staff, holds " + grids);
        var frame = new ItemStack(VoidArmorContent.VOID_ARMOR);
        frame.set(VoidArmorContent.ARMOR_GRIDS, grids);
        frame.set(RubrumContent.VOID_CHARGE, grids.stats().capacity());
        return frame;
    }

    private static void stepIn(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, STAND.x, STAND.y, STAND.z);
        server.runOnServer(minecraft -> ArmorWear.stepIn(player(minecraft), frame(), STAND));
        context.waitTicks(ArmorBalance.STEP_IN_TICKS + 5);
        var phase = server.computeOnServer(minecraft -> ArmorWear.worn(player(minecraft)) == null ? null : ArmorWear.worn(player(minecraft)).phase());
        expect(phase == WornArmor.Phase.WORN, "Expected the frame worn, got " + phase);
        var keys = server.computeOnServer(minecraft -> ArmorHotbar.capabilities(ArmorWear.worn(player(minecraft)).frame()));
        expect(keys.size() == 1 && keys.getFirst().module() == ArmorModule.ASSAULT_STAFF && BOLT.equals(keys.getFirst().mount().rune()),
                "The staff should take the first key, keys " + keys);
    }

    /**
     * Its key raises the cannon in place of the main arm, putting the rack's sword out of sight, and fires nothing yet.
     */
    private static void arm(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            player(minecraft).getInventory().setItem(0, new ItemStack(Items.IRON_SWORD));
            player(minecraft).getInventory().setSelectedSlot(0);
        });
        context.waitTicks(3);
        long before = charge(server);
        context.getInput().pressKey(options -> options.keyHotbarSlots[ArmorHotbar.RACKS]);
        waitFor(context, server, 10, "The staff's key should raise the cannon", minecraft -> AssaultStaff.armed(player(minecraft)));
        waitForClient(context, 10, "The client should see the cannon raised", minecraft -> AssaultStaff.armed(minecraft.player));
        context.waitTicks(ArmorBalance.ASSAULT_WINDUP + 2);
        expect(server.computeOnServer(minecraft -> player(minecraft).getAttached(AssaultStaff.SHOT)) == null, "Raising the cannon should not fire it");
        expect(before - charge(server) < ArmorDrain.assaultCost(RuneBalance.castCost(BOLT)), "Raising the cannon should not pay for a cast");
        expect(server.computeOnServer(minecraft -> player(minecraft).getInventory().getSelectedSlot()) == 0, "The rack should stay selected under the cannon");
    }

    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, STAND.x, STAND.y, STAND.z, 0.5, FLAT_FEET + 1.4, 9.5, 5);
        // Hiding the HUD hides the hand too, so first person is seen with it
        context.takeScreenshot("void-armor-assault-armed-first");
        hideGui(context, true);
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(3);
        context.takeScreenshot("void-armor-assault-armed-back");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(3);
        context.takeScreenshot("void-armor-assault-armed-front");
        aimFrom(context, server, STAND.x, STAND.y, STAND.z, 9.5, FLAT_FEET + 1.4, 0.5, 5);
        context.waitTicks(3);
        context.takeScreenshot("void-armor-assault-armed-side");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        hideGui(context, false);
    }

    /**
     * Held, the use key winds the cannon up without paying, fires a Fiery Bolt for a fifth of a mount's price, and fires again once it has rested; let go,
     * it stops.
     */
    private static void fire(ClientGameTestContext context, TestServerContext server)
    {
        var zombie = zombie(server, 0.5, 7.5);
        aimFrom(context, server, STAND.x, STAND.y, STAND.z, 0.5, FLAT_FEET + 0.6, 7.5, 5);
        long before = charge(server);
        long price = ArmorDrain.assaultCost(RuneBalance.castCost(BOLT));
        long mountPrice = ArmorDrain.runeCost(RuneBalance.castCost(BOLT));
        expect(price * 4 < mountPrice, "A cast should cost a fifth of a mount's " + mountPrice + ", costs " + price);

        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        // Frozen, the game's clock holds still, so the windup is caught before it ends
        server.runCommand("tick freeze");
        context.getInput().holdKey(options -> options.keyUse);
        waitFor(context, server, 10, "Holding the use key should wind the staff up", minecraft -> player(minecraft).getAttached(AssaultStaff.SHOT) != null);
        context.waitTicks(3);
        expect(before - charge(server) < price, "Winding up should not pay yet, cost " + (before - charge(server)));
        expect(!server.computeOnServer(minecraft -> living(minecraft, zombie).isOnFire()), "Winding up should not cast yet");
        hideGui(context, true);
        server.runCommand("tick unfreeze");
        long shot = server.computeOnServer(minecraft -> player(minecraft).getAttached(AssaultStaff.SHOT));
        waitForClient(context, 20, "The client should reach the shot", minecraft -> minecraft.level.getGameTime() >= shot + ArmorBalance.ASSAULT_WINDUP + 1);
        context.takeScreenshot("void-armor-assault-recoil");
        waitFor(context, server, 40, "The staff's Fiery Bolt should set the zombie alight", minecraft -> living(minecraft, zombie).isOnFire());
        long cost = before - charge(server);
        expect(cost >= price && cost < price + 500, "The bolt should cost the frame " + price + ", cost " + cost);

        // Still held, it fires again once rested, and not before
        int rest = ArmorBalance.ASSAULT_WINDUP + RuneBalance.cooldown(BOLT);
        waitFor(context, server, rest + 20, "Held, the staff should fire again once rested",
                minecraft -> player(minecraft).getAttached(AssaultStaff.SHOT) > shot);
        long again = server.computeOnServer(minecraft -> player(minecraft).getAttached(AssaultStaff.SHOT));
        expect(again - shot >= rest, "The staff should rest " + rest + " ticks between shots, fired again after " + (again - shot));
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(rest + 10);
        long last = server.computeOnServer(minecraft -> player(minecraft).getAttached(AssaultStaff.SHOT));
        expect(last == again, "Let go, the staff should stop firing");
        expect(server.computeOnServer(minecraft -> player(minecraft).getInventory().getItem(0).getDamageValue()) == 0,
                "The rack's sword should not be swung or used while the cannon is raised");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        hideGui(context, false);
    }

    /**
     * A rack's key puts the cannon down and gives the arm and its weapon back.
     */
    private static void disarm(ClientGameTestContext context, TestServerContext server)
    {
        context.getInput().pressKey(options -> options.keyHotbarSlots[1]);
        waitFor(context, server, 10, "A rack's key should put the cannon down", minecraft -> !AssaultStaff.armed(player(minecraft)));
        waitForClient(context, 10, "The client should see the cannon put down", minecraft -> !AssaultStaff.armed(minecraft.player));
        waitFor(context, server, 10, "The rack's key should still select its rack", minecraft -> player(minecraft).getInventory().getSelectedSlot() == 1);
        context.getInput().pressKey(options -> options.keyHotbarSlots[0]);
        context.waitTicks(10);
        context.takeScreenshot("void-armor-assault-disarmed-first");
    }

    /**
     * The frame's weight is behind the rack's sword, an exoskeleton or none.
     */
    private static void swordHits(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        var golem = server.computeOnServer(minecraft ->
        {
            var spawned = spawn(minecraft, EntityTypes.IRON_GOLEM, 0.5, FLAT_FEET, 3.5);
            spawned.setNoAi(true);
            return spawned.getUUID();
        });
        aimFrom(context, server, STAND.x, STAND.y, STAND.z, 0.5, FLAT_FEET + 1.2, 3.5, 20);
        float before = server.computeOnServer(minecraft -> living(minecraft, golem).getHealth());
        context.getInput().pressKey(options -> options.keyAttack);
        waitFor(context, server, 10, "The sword should strike the golem", minecraft -> living(minecraft, golem).getHealth() < before);
        float lost = before - server.computeOnServer(minecraft -> living(minecraft, golem).getHealth());
        // An iron sword's 6, with the frame's weight behind it
        expect(Math.abs(lost - 6 * (1 + ArmorBalance.FRAME_HIT)) < 0.01, "The frame should put its weight behind the sword, struck for " + lost);
    }

    private static void litanies(ClientGameTestContext context, TestServerContext server)
    {
        clearScene(server);
        server.runOnServer(minecraft ->
        {
            knowledge(minecraft).attune(4);
            var registries = minecraft.registryAccess();
            registries.lookupOrThrow(Litanies.REGISTRY).listElements().forEach(entry ->
            {
                var id = entry.key().identifier();
                var example = Litanies.castOf(id) == null ? null : Litanies.castOf(id).example();
                if (example == null)
                    return;
                var answer = Litanies.matching(registries, example, RuneCarrier.ASSAULT_STAFF, any -> true);
                expect(answer != null && answer.id().equals(id), "The Assault Staff should answer as " + id + ", answers " + answer);
                expect((RuneEffects.resolve(example, RuneCarrier.ASSAULT_STAFF) == null) == (RuneEffects.resolve(example, RuneCarrier.STAFF) == null),
                        id + " should read on the Assault Staff as on a Rune Staff");
            });
        });
        for (var id : List.of(TALLY, KleinStarLitany.ID))
            server.runCommand("execute as @p run voidheart rune litany learn " + id);
        waitForClient(context, 60, "The client should be told it knows the litanies",
                minecraft -> Litanies.knows(minecraft.player, TALLY) && Litanies.knows(minecraft.player, KleinStarLitany.ID));

        // With nobody to count over it refuses, and takes nothing
        load(context, server, TallymansCountLitany.ARRANGEMENT);
        aimFrom(context, server, STAND.x, STAND.y, STAND.z, 0.5, FLAT_FEET + 0.4, 6.5, 5);
        long refused = paidOver(server, () -> press(context));
        expect(refused == 0 && server.computeOnServer(minecraft -> player(minecraft).getAttached(AssaultStaff.SHOT)) == null,
                "A litany with no prey should not be paid for, paid " + refused);
        var counted = zombie(server, 0.5, 6.5);
        aimFrom(context, server, STAND.x, STAND.y, STAND.z, 0.5, FLAT_FEET + 0.4, 6.5, 5);
        paidFor(context, server, server.computeOnServer(minecraft -> TallymansCountLitany.INSTANCE.cost(minecraft.overworld())), "Tallyman's Count");
        waitFor(context, server, 10, "The cannon should count over the zombie", minecraft ->
                !minecraft.overworld().getEntities(VoidHeartEntities.TALLY_MARK, mark -> mark.countsDown(living(minecraft, counted))).isEmpty());

        // The star grows on the muzzle, not on a hand's staff, and leaves for the zombie
        clearScene(server);
        load(context, server, KleinStarLitany.ARRANGEMENT);
        var target = zombie(server, 0.5, 14.5);
        aimFrom(context, server, STAND.x, STAND.y, STAND.z, 0.5, FLAT_FEET + 0.4, 14.5, 5);
        waitForClient(context, 20, "Where a star would burst should show with the cannon raised", minecraft -> KleinStarRender.idleAim() != null);
        paidFor(context, server, server.computeOnServer(minecraft -> KleinStarLitany.INSTANCE.cost(minecraft.overworld())), "Klein Star");
        waitFor(context, server, 10, "The cannon should call a Klein Star", minecraft -> stars(minecraft) == 1);
        captureStar(context, KleinStarBalance.APPEAR_TICKS, "start");
        double off = server.computeOnServer(minecraft ->
        {
            var star = minecraft.overworld().getEntities(VoidHeartEntities.KLEIN_STAR, found -> true).getFirst();
            return star.center().distanceTo(AssaultStaff.muzzle(player(minecraft), AssaultStaff.REACH + KleinStarBalance.MUZZLE_AHEAD));
        });
        expect(off < 0.2, "The star should grow on the cannon's muzzle, is " + off + " off");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
        context.waitTicks(3);
        context.takeScreenshot("void-armor-assault-klein-back");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT));
        context.waitTicks(3);
        context.takeScreenshot("void-armor-assault-klein-front");
        context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
        captureStar(context, KleinStarBalance.GROW_TICKS / 2, "middle");
        // It leaves the tick it is full grown, so just before then is both its largest and its last on the muzzle
        captureStar(context, KleinStarBalance.GROW_TICKS - 3, "grown");
        waitFor(context, server, KleinStarBalance.GROW_TICKS + KleinStarBalance.MAX_FLIGHT_TICKS + 20, "The star should burst on the zombie",
                minecraft -> stars(minecraft) == 0 && (!(minecraft.overworld().getEntity(target) instanceof LivingEntity struck) || struck.getHealth() < 200));

        // Resting as long as the litany asks, not as long as its glyphs would
        press(context);
        context.waitTicks(5);
        expect(server.computeOnServer(VoidArmorAssaultStaffClientTest::stars) == 0, "The cannon should rest as long as the star asks");
    }

    /** Sets the rune in the worn frame's staff, full, and raises it. */
    private static void load(ClientGameTestContext context, TestServerContext server, Rune rune)
    {
        server.runOnServer(minecraft ->
        {
            player(minecraft).setAttached(ArmorWear.WORN, ArmorWear.worn(player(minecraft)).withFrame(frame(rune)));
            ArmorWear.setCharge(player(minecraft), Long.MAX_VALUE);
            player(minecraft).removeAttached(AssaultStaff.SHOT);
            AssaultStaff.arm(player(minecraft));
        });
        waitForClient(context, 10, "The client should see the cannon raised", minecraft -> AssaultStaff.armed(minecraft.player));
    }

    private static void press(ClientGameTestContext context)
    {
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(3);
        context.getInput().releaseKey(options -> options.keyUse);
        context.waitTicks(ArmorBalance.ASSAULT_WINDUP + 2);
    }

    private static void paidFor(ClientGameTestContext context, TestServerContext server, int cost, String litany)
    {
        long price = ArmorDrain.assaultCost(cost);
        long paid = paidOver(server, () -> press(context));
        expect(paid == price, litany + " should cost the frame " + price + ", cost " + paid);
    }

    private record Reading(long charge, long time, long drain)
    {
    }

    /** What the frame spends while this runs, besides its steady drain. */
    private static long paidOver(TestServerContext server, Runnable work)
    {
        var before = read(server);
        work.run();
        var after = read(server);
        return before.charge() - after.charge() - before.drain() * (after.time() - before.time());
    }

    private static Reading read(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            return new Reading(ArmorWear.charge(player), minecraft.overworld().getGameTime(), ArmorDrain.perTick(ArmorWear.load(player)));
        });
    }

    /** Captures the star on the muzzle once the client has seen it grow this long. */
    private static void captureStar(ClientGameTestContext context, int age, String moment)
    {
        waitForClient(context, KleinStarBalance.GROW_TICKS, "The star should reach its " + moment, minecraft -> starAge(minecraft) >= age);
        context.takeScreenshot("void-armor-assault-klein-" + moment);
        int captured = context.computeOnClient(VoidArmorAssaultStaffClientTest::starAge);
        expect(captured >= age, "The star should still be on the muzzle at its " + moment);
    }

    /** How long the star on the client's muzzle has grown, or -1 with none or once it has left. */
    private static int starAge(net.minecraft.client.Minecraft minecraft)
    {
        for (var entity : minecraft.level.entitiesForRendering())
        {
            if (entity instanceof KleinStar star && !star.launched())
                return star.tickCount;
        }
        return -1;
    }

    private static int stars(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(VoidHeartEntities.KLEIN_STAR, star -> true).size();
    }

    private static ItemStack staff(@Nullable Rune rune)
    {
        var stack = new ItemStack(VoidArmorContent.MODULES.get(ArmorModule.ASSAULT_STAFF));
        if (rune != null)
            stack.set(VoidHeartDataComponents.RUNE, rune);
        return stack;
    }

    private static UUID zombie(TestServerContext server, double x, double z)
    {
        return server.computeOnServer(minecraft ->
        {
            var zombie = spawn(minecraft, EntityTypes.ZOMBIE, x, FLAT_FEET, z);
            zombie.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
            zombie.setHealth(200);
            zombie.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            zombie.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(0);
            zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET));
            zombie.setPersistenceRequired();
            return zombie.getUUID();
        });
    }

    private static LivingEntity living(MinecraftServer minecraft, UUID id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof LivingEntity living))
            throw new AssertionError("Expected the creature " + id + " to be there");
        return living;
    }

    private static long charge(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> ArmorWear.charge(player(minecraft)));
    }
}
