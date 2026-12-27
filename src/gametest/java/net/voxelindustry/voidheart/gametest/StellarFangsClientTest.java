package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.StarScreen;
import net.voxelindustry.voidheart.common.content.armor.ArmorBalance;
import net.voxelindustry.voidheart.common.content.armor.ArmorGridKind;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids;
import net.voxelindustry.voidheart.common.content.armor.ArmorGrids.Placement;
import net.voxelindustry.voidheart.common.content.armor.ArmorModule;
import net.voxelindustry.voidheart.common.content.armor.ArmorModuleItem;
import net.voxelindustry.voidheart.common.content.armor.ArmorWear;
import net.voxelindustry.voidheart.common.content.armor.VoidArmorContent;
import net.voxelindustry.voidheart.common.energy.storage.RubrumContent;
import net.voxelindustry.voidheart.common.content.rune.AssaultStaff;
import net.voxelindustry.voidheart.common.content.rune.RuneBalance;
import net.voxelindustry.voidheart.common.content.rune.RuneContent;
import net.voxelindustry.voidheart.common.content.rune.RuneHolders;
import net.voxelindustry.voidheart.common.content.sin.Sin;
import net.voxelindustry.voidheart.common.content.star.Star;
import net.voxelindustry.voidheart.common.content.star.StarLink;
import net.voxelindustry.voidheart.common.content.star.StarTrait;
import net.voxelindustry.voidheart.common.content.star.Stars;
import net.voxelindustry.voidheart.common.content.star.litany.FangFlight;
import net.voxelindustry.voidheart.common.content.star.litany.FangMaking;
import net.voxelindustry.voidheart.common.content.star.litany.StellarFangsLitany;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Stellar Fangs from the link to the last strike: a staff used on a lit star's mouth answers to it and its screen says so; unlinked, spent or kept from its
 * caster, the star gives nothing and the staff keeps its charge; cast in survival, seven rise, leave and strike every foe about more than once, through one
 * another's grace and never the caster's own; each trait and sin changes them as it should; a wall stops them; and the Assault Staff casts them as a staff
 * does.
 */
public class StellarFangsClientTest implements FabricClientGameTest
{
    private static final int      Y      = FLAT_FEET;
    private static final double   HEALTH = 400;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        var saved = saveClient(context);
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            try
            {
                world.getConnection().waitForChunksRender();
                freezeTime(server, "midnight");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule show_advancement_messages false");
                server.runCommand("gamemode survival @a");
                server.runOnServer(minecraft ->
                {
                    knowledge(minecraft).attune(4);
                    Stars.get(minecraft).seed(player(minecraft).getUUID());
                });
                server.runCommand("execute as @p run voidheart rune litany learn " + StellarFangsLitany.ID);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));

                checkLinking(context, server);
                hideGui(context, true);
                checkRefusals(context, server);
                checkOneFoe(context, server);
                checkMany(context, server);
                checkNobody(context, server);
                checkWall(context, server);
                checkMakings(context, server);
                checkPride(context, server);
                checkCannon(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static Star star(MinecraftServer minecraft)
    {
        return Stars.get(minecraft).of(player(minecraft).getUUID());
    }

    /** An even star, lit and whole. */
    private static void even(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var stars = Stars.get(minecraft);
            stars.forget(player(minecraft).getUUID());
            stars.seed(player(minecraft).getUUID());
            star(minecraft).kindleTo(1, Stars.now(minecraft));
        });
    }

    private static double brilliance(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> star(minecraft).brilliance(Stars.now(minecraft)));
    }

    private static void giveStaff(TestServerContext server, UUID star)
    {
        server.runOnServer(minecraft ->
        {
            var staff = new ItemStack(RuneContent.RUNE_STAFF);
            staff.set(VoidHeartDataComponents.RUNE, StellarFangsLitany.ARRANGEMENT);
            RuneHolders.setCharge(staff, RuneHolders.element(staff), RuneHolders.capacity(staff));
            if (star != null)
                staff.set(VoidHeartDataComponents.STAR_LINK, new StarLink(star, "Somebody"));
            player(minecraft).getInventory().setItem(0, staff);
            player(minecraft).getInventory().setSelectedSlot(0);
        });
    }

    private static UUID self(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getUUID());
    }

    private static int charge(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> RuneHolders.charge(player(minecraft).getMainHandItem()));
    }

    /** Holds use through the windup, looking at a point. */
    private static void cast(ClientGameTestContext context, TestServerContext server, double x, double y, double z)
    {
        aimCamera(server, 0.5, Y, 0.5, x, y, z);
        context.waitTicks(3);
        context.getInput().holdKey(options -> options.keyUse);
        context.waitTicks(RuneBalance.CAST_WINDUP + 2);
        context.getInput().releaseKey(options -> options.keyUse);
    }

    private static int fangs(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntities(VoidHeartEntities.STELLAR_FANG, Entity::isAlive).size();
    }

    private static void reset(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft -> minecraft.overworld().getEntities(VoidHeartEntities.STELLAR_FANG, fang -> true).forEach(Entity::discard));
        clearScene(server);
        clearArea(server, 0);
        server.runCommand("effect clear @a");
        server.runOnServer(GameTestKit::heal);
        tp(server, 0.5, Y, 0.5);
        even(server);
        giveStaff(server, self(server));
        context.waitTicks(5);
    }

    private static int stand(TestServerContext server, net.minecraft.world.entity.EntityType<? extends Mob> type, double x, double z, double health)
    {
        return server.computeOnServer(minecraft ->
        {
            var mob = spawn(minecraft, type, x, Y, z);
            mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
            mob.setHealth((float) health);
            mob.setPersistenceRequired();
            mob.setNoAi(true);
            return mob.getId();
        });
    }

    private static double lost(TestServerContext server, int id)
    {
        return server.computeOnServer(minecraft -> minecraft.overworld().getEntity(id) instanceof LivingEntity living ? (double) (living.getMaxHealth() - living.getHealth()) : -1D);
    }

    private static void waitGone(ClientGameTestContext context, TestServerContext server)
    {
        waitFor(context, server, 260, "Expected the fangs to go out in the end", minecraft -> fangs(minecraft) == 0);
    }

    // Linking

    private static void checkLinking(ClientGameTestContext context, TestServerContext server)
    {
        clearArea(server, 0);
        server.runCommand("gamemode creative @a");
        server.runCommand("execute as @p positioned 0 0 0 run tp @s 0.5 " + Y + " -20.5 180 0");
        context.waitTicks(3);
        server.runCommand("execute as @p at @s run voidheart star build");
        context.waitTicks(30);
        server.runCommand("gamemode survival @a");
        giveStaff(server, null);
        var mouth = server.computeOnServer(minecraft ->
        {
            for (var pos : BlockPos.betweenClosed(-12, Y - 2, -45, 12, Y, -20))
            {
                if (minecraft.overworld().getBlockState(pos).is(net.voxelindustry.voidheart.common.content.star.nursery.NurseryContent.NURSERY_MOUTH))
                    return pos.immutable();
            }
            return null;
        });
        expect(mouth != null, "Expected the nursery's mouth open");
        // The first found is the corner nearest the north west: step in from it
        var middle = Vec3.atCenterOf(mouth).add(2, 0.4, 2);
        aimFrom(context, server, middle.x + 2, Y, middle.z + 2, middle.x + 0.5, Y - 0.5, middle.z + 0.5, 5);

        rightClick(context);
        context.waitTicks(5);
        expect(link(server) == null, "A seed should link nothing");
        expect(overlay(context).contains("seed"), "Expected to be told a seed has nothing to give, not: " + overlay(context));

        even(server);
        rightClick(context);
        context.waitTicks(5);
        var link = link(server);
        expect(link != null && link.owner().equals(self(server)), "Expected the staff linked to the player's own star, got " + link);
        expect(overlay(context).contains("answers to this star now"), "Expected to be told it is linked, not: " + overlay(context));
        expect(context.computeOnClient(minecraft -> minecraft.player.getMainHandItem()
                .getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(minecraft.level), minecraft.player, net.minecraft.world.item.TooltipFlag.NORMAL)
                .stream().anyMatch(line -> line.getString().contains(link.name()))), "Expected its tooltip to say whose star it answers to");
        context.waitTicks(10);
        rightClick(context);
        context.waitTicks(5);
        expect(overlay(context).contains("already"), "Expected to be told it was linked already, not: " + overlay(context));

        // An empty hand opens its screen, which says who carries a staff of its
        server.runOnServer(minecraft ->
        {
            var inventory = player(minecraft).getInventory();
            inventory.setItem(12, inventory.getItem(0).copy());
            inventory.setItem(0, ItemStack.EMPTY);
        });
        context.waitTicks(10);
        rightClick(context);
        context.waitFor(minecraft -> minecraft.gui.screen() instanceof StarScreen);
        context.waitTicks(5);
        var lines = context.computeOnClient(minecraft -> String.join(" / ", ((StarScreen) minecraft.gui.screen()).told().lines().stream().map(line -> line.getString()).toList()));
        expect(lines.contains("carries a staff linked"), "Expected the screen to name who carries a linked staff: " + lines);
        context.waitTicks(40);
        context.takeScreenshot("stellar-fangs-linked-screen");
        context.setScreen(() -> null);

        // An Assault Staff in hand links the same way, and keeps its star through the frame's grid
        server.runOnServer(minecraft ->
        {
            player(minecraft).getInventory().setItem(0, new ItemStack(VoidArmorContent.MODULES.get(ArmorModule.ASSAULT_STAFF)));
            player(minecraft).getInventory().setSelectedSlot(0);
        });
        context.waitTicks(10);
        rightClick(context);
        context.waitTicks(5);
        expect(link(server) != null, "Expected an Assault Staff to link");
        server.runOnServer(minecraft ->
        {
            var held = player(minecraft).getMainHandItem();
            var back = ArmorModuleItem.stackOf(ArmorModuleItem.placement(held, ArmorModule.ASSAULT_STAFF, 0, 0, 0));
            expect(ItemStack.isSameItemSameComponents(held, back), "Expected the cannon to come out of a frame linked as it went in");
        });
    }

    private static StarLink link(TestServerContext server)
    {
        return server.computeOnServer(minecraft -> player(minecraft).getMainHandItem().get(VoidHeartDataComponents.STAR_LINK));
    }

    // Casting

    /** Whatever keeps the star from answering costs the staff nothing. */
    private static void checkRefusals(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        giveStaff(server, null);
        refused(context, server, "no star");
        giveStaff(server, new UUID(9, 9));
        refused(context, server, "No star burns");
        server.runOnServer(minecraft ->
        {
            var stars = Stars.get(minecraft);
            stars.seed(new UUID(9, 9));
            stars.of(new UUID(9, 9)).kindleTo(1, Stars.now(minecraft));
        });
        refused(context, server, "closed to you");
        giveStaff(server, self(server));
        server.runOnServer(minecraft -> star(minecraft).draw(star(minecraft).brilliance(Stars.now(minecraft)) - 5, Stars.now(minecraft)));
        refused(context, server, "no brilliance");
        // Greed lends what isn't there
        server.runOnServer(minecraft -> star(minecraft).feedSin(Sin.GREED, 64));
        cast(context, server, 0.5, Y + 1.6, 9.5);
        waitFor(context, server, 10, "Expected a star bearing Greed to answer though spent", minecraft -> fangs(minecraft) > 0);
        expect(brilliance(server) < 0, "Expected it to owe what it lent, holding " + brilliance(server));
    }

    private static void refused(ClientGameTestContext context, TestServerContext server, String told)
    {
        int before = charge(server);
        cast(context, server, 0.5, Y + 1.6, 9.5);
        context.waitTicks(4);
        expect(overlay(context).contains(told), "Expected to be told '" + told + "', not: " + overlay(context));
        expect(server.computeOnServer(StellarFangsClientTest::fangs) == 0, "Expected no fangs when told " + told);
        expect(charge(server) == before, "Expected a refused cast to cost nothing");
    }

    /** One foe alone takes every strike of all seven, whatever grace each leaves, burning and Radiant. */
    private static void checkOneFoe(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        int target = stand(server, EntityTypes.ZOMBIE, 0.5, 9.5, HEALTH);
        int before = charge(server);
        cast(context, server, 0.5, Y + 1.6, 9.5);
        waitFor(context, server, 10, "Expected seven fangs", minecraft -> fangs(minecraft) == FangMaking.FANGS);
        expect(before - charge(server) == StellarFangsLitany.COST, "Expected the staff to pay " + StellarFangsLitany.COST + ", paid " + (before - charge(server)));
        double drawn = 1_000 - brilliance(server);
        expect(drawn > 20 && drawn <= 25, "Expected a fortieth of the star's brilliance drawn, drew " + drawn);
        waitForClient(context, 30, "Expected the client to see one risen by the staff before it leaves", minecraft -> seen(minecraft).stream()
                .anyMatch(fang -> fang.risen() && !fang.left() && fang.center(1).closerThan(minecraft.player.getEyePosition(), 3)));
        context.takeScreenshot("stellar-fangs-rise");
        waitForClient(context, 60, "Expected them seen in flight, leaving a trail", minecraft -> seen(minecraft).stream()
                .filter(fang -> fang.left() && fang.trail().size() > 3).count() >= 3);
        context.takeScreenshot("stellar-fangs-hunt");
        waitFor(context, server, 60, "Expected the zombie set alight and Radiant", minecraft ->
                minecraft.overworld().getEntity(target) instanceof LivingEntity living && living.getRemainingFireTicks() > 0 && living.hasEffect(VoidHeartEffects.RADIANT));
        waitGone(context, server);
        // Twenty-eight strikes of six, beside what fire and Radiant take; without passing the grace, a handful at most
        double lost = lost(server, target);
        System.out.println("STELLAR FANGS one foe lost " + lost);
        expect(lost > 20 * 6, "Expected most of twenty-eight strikes to land, lost " + lost);
        expect(server.computeOnServer(minecraft -> player(minecraft).getHealth() == player(minecraft).getMaxHealth()), "Expected the caster spared");
    }

    /** Every foe about is struck, and nobody else. */
    private static void checkMany(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        var foes = List.of(stand(server, EntityTypes.HUSK, -7.5, 8.5, HEALTH), stand(server, EntityTypes.HUSK, 0.5, 13.5, HEALTH),
                stand(server, EntityTypes.HUSK, 8.5, 6.5, HEALTH), stand(server, EntityTypes.HUSK, 4.5, -8.5, HEALTH));
        int cow = stand(server, EntityTypes.COW, 0.5, 6.5, 10);
        cast(context, server, 0.5, Y + 1.6, 9.5);
        context.waitTicks(30);
        aimCamera(server, 0.5, Y, 0.5, 0.5, Y + 1.6, 9.5);
        context.takeScreenshot("stellar-fangs-many");
        waitGone(context, server);
        for (int foe : foes)
            expect(lost(server, foe) >= 6, "Expected every foe struck, one lost " + lost(server, foe));
        expect(lost(server, cow) == 0, "Expected a cow in the way left alone");
    }

    private static void checkNobody(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        cast(context, server, 0.5, Y + 6, 9.5);
        context.waitTicks(45);
        var ahead = server.computeOnServer(minecraft -> minecraft.overworld().getEntities(VoidHeartEntities.STELLAR_FANG, Entity::isAlive).stream()
                .mapToDouble(Entity::getZ).average().orElse(-1));
        expect(ahead > 12, "Expected them to fly where their caster looks with nobody to hunt, at z " + ahead);
        waitGone(context, server);
    }

    /** A foe shut in stone all round is never struck. */
    private static void checkWall(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        server.runCommand("fill -2 " + Y + " 6 2 " + (Y + 4) + " 10 stone hollow");
        int shut = stand(server, EntityTypes.HUSK, 0.5, 8.5, HEALTH);
        cast(context, server, 0.5, Y + 1.6, 6);
        context.waitTicks(20);
        waitGone(context, server);
        expect(lost(server, shut) == 0, "Expected blocks to stop them, lost " + lost(server, shut));
        server.runCommand("fill -2 " + Y + " 6 2 " + (Y + 4) + " 10 air");
    }

    /** What a star is shows in its fangs. */
    private static void checkMakings(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        int target = stand(server, EntityTypes.HUSK, 0.5, 9.5, HEALTH);
        server.runOnServer(minecraft ->
        {
            star(minecraft).setTrait(StarTrait.HEAT, -1);
            star(minecraft).setTrait(StarTrait.WEIGHT, -1);
            star(minecraft).setTrait(StarTrait.VOICE, 1);
        });
        cast(context, server, 0.5, Y + 1.6, 9.5);
        waitFor(context, server, 10, "Expected a swollen star to make twelve", minecraft -> fangs(minecraft) == FangMaking.SWOLLEN_FANGS);
        context.waitTicks(28);
        context.takeScreenshot("stellar-fangs-cold-swollen");
        waitFor(context, server, 40, "Expected a cold raging star's to slow and bleed", minecraft -> minecraft.overworld().getEntity(target) instanceof LivingEntity living
                && living.hasEffect(net.minecraft.world.effect.MobEffects.SLOWNESS) && living.hasEffect(RuneContent.BLEEDING));

        // A dense, serene and gluttonous star, its caster hurt, and a foe a strike or two kills
        reset(context, server);
        for (int side = -3; side <= 3; side += 2)
            stand(server, EntityTypes.HUSK, side + 0.5, 8.5, 5);
        server.runOnServer(minecraft ->
        {
            star(minecraft).setTrait(StarTrait.HEAT, 1);
            star(minecraft).setTrait(StarTrait.WEIGHT, 1);
            star(minecraft).setTrait(StarTrait.VOICE, -1);
            star(minecraft).feedSin(Sin.GLUTTONY, 64);
            player(minecraft).setHealth(4);
            player(minecraft).getFoodData().setFoodLevel(10);
        });
        cast(context, server, 0.5, Y + 1.6, 9.5);
        waitFor(context, server, 10, "Expected a dense star to make four", minecraft -> fangs(minecraft) == FangMaking.DENSE_FANGS);
        double after = brilliance(server);
        context.waitTicks(26);
        context.takeScreenshot("stellar-fangs-hot-dense");
        waitGone(context, server);
        expect(server.computeOnServer(minecraft -> player(minecraft).getHealth()) > 4, "Expected a serene star's kills to mend their caster");
        expect(brilliance(server) > after + 30, "Expected Gluttony to give brilliance back for its kills, from " + after + " to " + brilliance(server));
        expect(brilliance(server) <= 1_000, "Expected no more than whole");
    }

    /** A blow breaks those of a proud star still hanging, and those already gone hunt on. */
    private static void checkPride(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        server.runOnServer(minecraft -> star(minecraft).feedSin(Sin.PRIDE, 8));
        cast(context, server, 0.5, Y + 6, 9.5);
        waitFor(context, server, 40, "Expected the first to leave", minecraft -> minecraft.overworld().getEntities(VoidHeartEntities.STELLAR_FANG,
                net.voxelindustry.voidheart.common.content.star.litany.StellarFang::left).size() == 2);
        server.runOnServer(minecraft -> player(minecraft).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 1));
        context.waitTicks(3);
        int left = server.computeOnServer(StellarFangsClientTest::fangs);
        expect(left >= 2 && left <= 3, "Expected a blow to break those still hanging, " + left + " left");
        waitGone(context, server);

        // A blow in the very tick of the cast
        reset(context, server);
        server.runOnServer(minecraft ->
        {
            star(minecraft).feedSin(Sin.PRIDE, 8);
            StellarFangsLitany.INSTANCE.cast(minecraft.overworld(), player(minecraft), InteractionHand.MAIN_HAND);
            expect(fangs(minecraft) == FangMaking.FANGS, "Expected fangs, not " + fangs(minecraft));
            player(minecraft).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 1);
        });
        context.waitTicks(3);
        expect(server.computeOnServer(StellarFangsClientTest::fangs) == 0, "Expected a blow right after the cast to break them all");

        // And one just before the first would leave
        reset(context, server);
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            star(minecraft).feedSin(Sin.PRIDE, 8);
            StellarFangsLitany.INSTANCE.cast(minecraft.overworld(), player(minecraft), InteractionHand.MAIN_HAND);
        });
        waitFor(context, server, 40, "Expected the first about to leave", minecraft ->
        {
            var hanging = minecraft.overworld().getEntities(VoidHeartEntities.STELLAR_FANG, fang -> true);
            if (hanging.stream().noneMatch(fang -> fang.tickCount == FangFlight.HANGS))
                return false;
            player(minecraft).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 1);
            return true;
        });
        context.waitTicks(3);
        expect(server.computeOnServer(StellarFangsClientTest::fangs) == 0, "Expected a blow to break the first as it was about to leave");

        // An even star's take a blow
        reset(context, server);
        cast(context, server, 0.5, Y + 6, 9.5);
        waitFor(context, server, 10, "Expected fangs", minecraft -> fangs(minecraft) > 0);
        server.runOnServer(minecraft -> player(minecraft).hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().generic(), 1));
        context.waitTicks(5);
        expect(server.computeOnServer(StellarFangsClientTest::fangs) == FangMaking.FANGS, "Expected a star without Pride to mind no blow");
    }

    /** The Assault Staff casts them off its muzzle, linked in the frame. */
    private static void checkCannon(ClientGameTestContext context, TestServerContext server)
    {
        reset(context, server);
        var self = self(server);
        server.runOnServer(minecraft ->
        {
            var grids = ArmorGrids.EMPTY.with(ArmorGridKind.CORE, new Placement(ArmorModule.BATTERY_CELL, 0, 0, 0))
                    .with(ArmorGridKind.LIMBS, new Placement(ArmorModule.ASSAULT_STAFF, 0, 0, 0, StellarFangsLitany.ARRANGEMENT, new StarLink(self, "Somebody")));
            var frame = new ItemStack(VoidArmorContent.VOID_ARMOR);
            frame.set(VoidArmorContent.ARMOR_GRIDS, grids);
            frame.set(RubrumContent.VOID_CHARGE, grids.stats().capacity());
            player(minecraft).getInventory().clearContent();
            ArmorWear.stepIn(player(minecraft), frame, new Vec3(0.5, Y, 0.5));
        });
        context.waitTicks(ArmorBalance.STEP_IN_TICKS + 5);
        int target = stand(server, EntityTypes.HUSK, 0.5, 10.5, HEALTH);
        server.runOnServer(minecraft -> AssaultStaff.arm(player(minecraft)));
        context.waitTicks(10);
        context.getInput().holdKey(options -> options.keyUse);
        waitFor(context, server, ArmorBalance.ASSAULT_WINDUP + 20, "Expected the cannon to cast them", minecraft -> fangs(minecraft) == FangMaking.FANGS);
        context.getInput().releaseKey(options -> options.keyUse);
        expect(brilliance(server) < 990, "Expected the cannon to draw on the star, holding " + brilliance(server));
        context.waitTicks(FangFlight.HANGS);
        context.takeScreenshot("stellar-fangs-cannon");
        waitGone(context, server);
        expect(lost(server, target) > 60, "Expected them to strike as a staff's do, lost " + lost(server, target));
    }

    private static List<net.voxelindustry.voidheart.common.content.star.litany.StellarFang> seen(Minecraft minecraft)
    {
        return minecraft.level.getEntities(VoidHeartEntities.STELLAR_FANG, minecraft.player.getBoundingBox().inflate(40), fang -> true);
    }
}
