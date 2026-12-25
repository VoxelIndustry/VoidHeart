package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.AmalgamationOrganScreen;
import net.voxelindustry.voidheart.common.content.abomination.Abomination;
import net.voxelindustry.voidheart.common.content.abomination.AbominationBalance;
import net.voxelindustry.voidheart.common.content.abomination.AbominationContent;
import net.voxelindustry.voidheart.common.content.abomination.AbominationDesign;
import net.voxelindustry.voidheart.common.content.abomination.AbominationPart;
import net.voxelindustry.voidheart.common.content.abomination.AbominationRoster;
import net.voxelindustry.voidheart.common.content.abomination.BipedArms;
import net.voxelindustry.voidheart.common.content.abomination.BipedBuild;
import net.voxelindustry.voidheart.common.content.abomination.BloodTier;
import net.voxelindustry.voidheart.common.content.abomination.BodyShape;
import net.voxelindustry.voidheart.common.content.abomination.Calling;
import net.voxelindustry.voidheart.common.content.abomination.CombatStance;
import net.voxelindustry.voidheart.common.content.abomination.FrameForm;
import net.voxelindustry.voidheart.common.content.abomination.FrameSize;
import net.voxelindustry.voidheart.common.content.abomination.jar.GlassJarItem;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganBlock;
import net.voxelindustry.voidheart.common.content.abomination.organ.AmalgamationOrganTile;

import java.util.List;
import java.util.Set;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * The upright bodies. The organ's shape plate shows only to who has studied In Our Image and stands the laid body up; its maker arms it by using a sword, a
 * shield, a bow or a crossbow on it and takes them back with an empty hand; it strikes harder armed, blocks a blow behind its shield and shoots a foe
 * from afar with either bow, its arrows sparing its maker's side, a Wraith's shots as much further apart as its blows; what it holds stays with it in its jar and falls whole when it dies, unworn. Every
 * build is looked at in every size, bare, armed and with parts on.
 */
public class AbominationBipedClientTest implements FabricClientGameTest
{
    private static final BlockPos CONSOLE = new BlockPos(0, FLAT_FEET, -3);
    private static final double   ARM_X   = 100.5;
    private static final double   FIGHT_X = 140.5;
    private static final double   SHOOT_X = 180.5;
    private static final double   LOOKS_X = 240.5;
    private static final double   SCENE_Z = 0.5;

    // The middles of the shape and recast plates on the organ's panel
    private static final int SHAPE_X = 156 + 4 + 20;
    private static final int SHAPE_Y = 20 + 78 - 4 - 6;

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
                server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 0");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);
                context.waitTicks(10);
                server.runOnServer(minecraft ->
                {
                    for (var research : List.of("maker_of_life", "sinew_and_joint", "tooth_and_talon", "burden_and_hand"))
                        knowledge(minecraft).grant(id(research));
                });

                looks(context, server);
                arming(context, server);
                clicking(context, server);
                striking(context, server);
                guarding(context, server);
                shooting(context, server, Items.BOW);
                shooting(context, server, Items.CROSSBOW);
                pacing(context, server, Items.BOW);
                pacing(context, server, Items.CROSSBOW);
                keeping(context, server);
                plate(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    // Looks -----------------------------------------------------------------------------------------------------------

    private static void looks(ClientGameTestContext context, TestServerContext server)
    {
        // Every build and form in each size, from the front, the side and behind
        for (var size : FrameSize.values())
        {
            double apart = 1.2 + size.ordinal() * 0.6;
            server.runOnServer(minecraft ->
            {
                int place = 0;
                for (var build : BipedBuild.values())
                    for (var form : ownForms())
                    {
                        var body = stand(minecraft, design(size, form, build, place % 2 == 1, List.of(), place), LOOKS_X + (place - 4) * apart, SCENE_Z, 0, false);
                        body.setNoAi(true);
                        place++;
                    }
            });
            var name = "biped-" + size.getSerializedName();
            double away = 3.6 + size.ordinal() * 2.6;
            double up = 0.7 + size.ordinal() * 0.5;
            // A build at a time, one of each form
            for (var build : BipedBuild.values())
            {
                double x = LOOKS_X + (build.ordinal() * ownForms().length + (ownForms().length - 1) / 2.0 - 4) * apart;
                aimFrom(context, server, x + away * 0.25, FLAT_FEET, SCENE_Z + away * 0.62, x, FLAT_FEET + up, SCENE_Z, 8);
                context.takeScreenshot(name + "-" + build.name().toLowerCase(java.util.Locale.ROOT));
                aimFrom(context, server, x + away * 0.4, FLAT_FEET + up * 0.4, SCENE_Z - away * 0.55, x, FLAT_FEET + up, SCENE_Z, 8);
                context.takeScreenshot(name + "-" + build.name().toLowerCase(java.util.Locale.ROOT) + "-behind");
            }
            clear(server);
        }

        // Armed: sword and shield, a bow, an axe and a crossbow, one of each build, then turned to the side
        var weapons = List.of(Items.IRON_SWORD, Items.BOW, Items.DIAMOND_AXE, Items.CROSSBOW, Items.TRIDENT, Items.MACE);
        for (var size : FrameSize.values())
        {
            double apart = 1.5 + size.ordinal() * 0.8;
            server.runOnServer(minecraft ->
            {
                for (int place = 0; place < weapons.size(); place++)
                {
                    var body = stand(minecraft, design(size, ownForms()[place % ownForms().length], BipedBuild.values()[place % 3], place >= 3, List.of(), 40 + place),
                            LOOKS_X + (place - 2.5) * apart, SCENE_Z, 0, false);
                    body.setNoAi(true);
                    body.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(weapons.get(place)));
                    if (place % 2 == 0)
                        body.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
                }
            });
            double away = 3.4 + size.ordinal() * 2.2;
            double up = 0.7 + size.ordinal() * 0.5;
            aimFrom(context, server, LOOKS_X, FLAT_FEET + up * 0.5, SCENE_Z + away, LOOKS_X, FLAT_FEET + up, SCENE_Z, 8);
            context.takeScreenshot("biped-armed-" + size.getSerializedName());
            aimFrom(context, server, LOOKS_X + 2.5 * apart + away * 0.5, FLAT_FEET + up * 0.5, SCENE_Z + away * 0.3, LOOKS_X + 1.5 * apart, FLAT_FEET + up, SCENE_Z, 8);
            context.takeScreenshot("biped-armed-" + size.getSerializedName() + "-side");
            clear(server);
        }

        // Parts, on each build
        var parts = List.of(List.of(AbominationPart.CLAWS, AbominationPart.MAW, AbominationPart.HORNS), List.of(AbominationPart.LEGS, AbominationPart.ARMS, AbominationPart.EYES),
                List.of(AbominationPart.WINGS, AbominationPart.POUCH), List.of(AbominationPart.SPINES, AbominationPart.CARAPACE, AbominationPart.EARS),
                List.of(AbominationPart.FINS, AbominationPart.SPIT, AbominationPart.HOOKED_LEGS), List.of(AbominationPart.BELLOWS, AbominationPart.FEEDING_MOUTH));
        for (var build : BipedBuild.values())
        {
            server.runOnServer(minecraft ->
            {
                for (int place = 0; place < parts.size(); place++)
                    stand(minecraft, design(FrameSize.MEDIUM, ownForms()[place % ownForms().length], build, false, parts.get(place), 80 + place), LOOKS_X + (place - 2.5) * 2.2, SCENE_Z, 0,
                            false).setNoAi(true);
            });
            var name = "biped-parts-" + build.name().toLowerCase(java.util.Locale.ROOT);
            for (int half = -1; half <= 1; half += 2)
            {
                aimFrom(context, server, LOOKS_X + half * 3.3, FLAT_FEET + 0.3, SCENE_Z + 3.6, LOOKS_X + half * 3.3, FLAT_FEET + 1.1, SCENE_Z, 8);
                context.takeScreenshot(name + (half < 0 ? "-1" : "-2"));
            }
            aimFrom(context, server, LOOKS_X, FLAT_FEET + 1, SCENE_Z - 5, LOOKS_X, FLAT_FEET + 1.1, SCENE_Z, 8);
            context.takeScreenshot(name + "-behind");
            clear(server);
        }
    }

    // Arming ----------------------------------------------------------------------------------------------------------

    private static void arming(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, ARM_X, FLAT_FEET, SCENE_Z + 2.5);
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            var upright = stand(minecraft, design(FrameSize.MEDIUM, FrameForm.FLESH, BipedBuild.STRETCHED, false, List.of(), 1), ARM_X, SCENE_Z, 0, true);
            expect(upright.getMaxHealth() < stand(minecraft, new AbominationDesign(FrameSize.LARGE, FrameForm.FLESH, BloodTier.MAKER, List.of(), Set.of(), Calling.COMPANION, 1),
                    ARM_X + 6, SCENE_Z, 0, true).getMaxHealth(), "Expected an upright medium body to hold less health than a large beast");
            expect(upright.getBbHeight() > 1.8 && upright.getBbWidth() < 1, "Expected an upright body tall and narrow, is " + upright.getDimensions(upright.getPose()));
        });
        server.runOnServer(minecraft ->
        {
            var body = bodies(minecraft, FrameSize.MEDIUM).getFirst();
            use(minecraft, body, new ItemStack(Items.IRON_SWORD));
            expect(body.getMainHandItem().is(Items.IRON_SWORD), "Expected the body to take the sword, holds " + body.getMainHandItem());
            use(minecraft, body, new ItemStack(Items.SHIELD));
            expect(body.getOffhandItem().is(Items.SHIELD), "Expected the body to take the shield, holds " + body.getOffhandItem());
            use(minecraft, body, new ItemStack(Items.STICK));
            expect(body.getMainHandItem().is(Items.IRON_SWORD), "Expected a stick to be no weapon");
            // Another weapon takes the first one's place, which goes back to its maker's pack
            player(minecraft).getInventory().clearContent();
            creative(minecraft, false);
            use(minecraft, body, new ItemStack(Items.BOW));
            expect(body.getMainHandItem().is(Items.BOW), "Expected the bow in the sword's place, holds " + body.getMainHandItem());
            expect(player(minecraft).getInventory().hasAnyMatching(stack -> stack.is(Items.IRON_SWORD)), "Expected the sword back in its maker's hands");
            player(minecraft).getInventory().clearContent();
            use(minecraft, body, ItemStack.EMPTY);
            expect(body.getMainHandItem().isEmpty() && player(minecraft).getMainHandItem().is(Items.BOW), "Expected an empty hand to take the bow back");
            use(minecraft, body, ItemStack.EMPTY);
            expect(body.getOffhandItem().isEmpty() && player(minecraft).getMainHandItem().is(Items.SHIELD), "Expected an empty hand to take the shield back after it");

            var beast = bodies(minecraft, FrameSize.LARGE).getFirst();
            use(minecraft, beast, new ItemStack(Items.IRON_SWORD));
            expect(beast.getMainHandItem().isEmpty(), "Expected a beast to take no weapon");
            player(minecraft).getInventory().clearContent();
            creative(minecraft, true);
        });
        clear(server);
    }

    /** Arms it with the use key, as a player does, since a client that let the click pass would go on to try the off hand with it. */
    private static void clicking(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            creative(minecraft, false);
            player(minecraft).getInventory().clearContent();
            stand(minecraft, design(FrameSize.MEDIUM, FrameForm.FLESH, BipedBuild.STRETCHED, false, List.of(), 1), ARM_X, SCENE_Z, 0, true).setNoAi(true);
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        });
        aimCamera(server, ARM_X, FLAT_FEET, SCENE_Z + 2, ARM_X, FLAT_FEET + 1, SCENE_Z);
        context.waitTicks(10);
        use(context);
        server.runOnServer(minecraft ->
        {
            var body = bodies(minecraft, FrameSize.MEDIUM).getFirst();
            expect(body.getMainHandItem().is(Items.IRON_SWORD) && player(minecraft).getOffhandItem().isEmpty(), "Expected a click to leave the sword with the body, holds "
                    + body.getMainHandItem() + ", its maker's off hand " + player(minecraft).getOffhandItem());
            body.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
        });
        context.waitTicks(5);
        use(context);
        server.runOnServer(minecraft ->
        {
            var body = bodies(minecraft, FrameSize.MEDIUM).getFirst();
            expect(body.getMainHandItem().is(Items.IRON_SWORD) && body.getOffhandItem().is(Items.SHIELD), "Expected a stick to take nothing from the body, holds "
                    + body.getMainHandItem() + " and " + body.getOffhandItem());
            player(minecraft).setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
        context.waitTicks(5);
        use(context);
        server.runOnServer(minecraft ->
        {
            var body = bodies(minecraft, FrameSize.MEDIUM).getFirst();
            expect(player(minecraft).getMainHandItem().is(Items.IRON_SWORD) && body.getMainHandItem().isEmpty() && body.getOffhandItem().is(Items.SHIELD),
                    "Expected one click to take back the sword alone, the body holds " + body.getMainHandItem() + " and " + body.getOffhandItem());
            player(minecraft).getInventory().clearContent();
            creative(minecraft, true);
        });
        clear(server);
    }

    private static void use(ClientGameTestContext context)
    {
        context.getInput().pressKey(options -> options.keyUse);
        context.waitTicks(6);
    }

    /** Sets its maker to survival to see what a hand spends, or back to creative. */
    private static void creative(MinecraftServer minecraft, boolean creative)
    {
        player(minecraft).setGameMode(creative ? net.minecraft.world.level.GameType.CREATIVE : net.minecraft.world.level.GameType.SURVIVAL);
    }

    // Fighting --------------------------------------------------------------------------------------------------------

    private static void striking(ClientGameTestContext context, TestServerContext server)
    {
        float bare = blow(context, server, ItemStack.EMPTY, "biped-strike-bare");
        float armed = blow(context, server, new ItemStack(Items.DIAMOND_SWORD), "biped-strike-sword");
        expect(armed > bare + 4, "Expected a diamond sword to add its damage to the blow, bare " + bare + ", armed " + armed);
        expect(BipedArms.blowInterval(new ItemStack(Items.DIAMOND_AXE)) > BipedArms.blowInterval(new ItemStack(Items.DIAMOND_SWORD)),
                "Expected an axe to swing slower than a sword");
    }

    /** What one blow takes from a husk standing by, by a body holding this. */
    private static float blow(ClientGameTestContext context, TestServerContext server, ItemStack weapon, String shot)
    {
        aimFrom(context, server, FIGHT_X + 3.5, FLAT_FEET + 0.6, SCENE_Z + 1, FIGHT_X, FLAT_FEET + 0.9, SCENE_Z + 1, 3);
        server.runOnServer(minecraft ->
        {
            var body = stand(minecraft, design(FrameSize.MEDIUM, FrameForm.FLESH, BipedBuild.LOPSIDED, false, List.of(), 2), FIGHT_X, SCENE_Z, 0, true);
            body.setItemInHand(InteractionHand.MAIN_HAND, weapon.copy());
            var foe = foe(minecraft, FIGHT_X, SCENE_Z + 3);
            body.setTarget(foe);
        });
        waitFor(context, server, 100, "Expected the body to strike the husk holding " + weapon, minecraft -> husk(minecraft).getHealth() < husk(minecraft).getMaxHealth());
        context.waitTicks(2);
        context.takeScreenshot(shot);
        float dealt = server.computeOnServer(minecraft -> husk(minecraft).getMaxHealth() - husk(minecraft).getHealth());
        server.runOnServer(minecraft -> expect(bodies(minecraft, FrameSize.MEDIUM).getFirst().getMainHandItem().getDamageValue() == 0, "Expected its weapon unworn"));
        clear(server);
        return dealt;
    }

    private static void guarding(ClientGameTestContext context, TestServerContext server)
    {
        aimFrom(context, server, FIGHT_X + 3.5, FLAT_FEET + 0.8, SCENE_Z + 3, FIGHT_X, FLAT_FEET + 0.9, SCENE_Z + 0.5, 3);
        server.runOnServer(minecraft ->
        {
            var body = stand(minecraft, design(FrameSize.MEDIUM, FrameForm.METAL, BipedBuild.TOP_HEAVY, false, List.of(), 3), FIGHT_X, SCENE_Z, 0, true);
            body.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_AXE));
            body.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            var foe = foe(minecraft, FIGHT_X, SCENE_Z + 5);
            foe.setNoAi(true);
            body.setTarget(foe);
        });
        waitFor(context, server, 100, "Expected the body to raise its shield at a foe near", minecraft -> bodies(minecraft, FrameSize.MEDIUM).getFirst().isBlocking());
        server.runOnServer(minecraft ->
        {
            var body = bodies(minecraft, FrameSize.MEDIUM).getFirst();
            float before = body.getHealth();
            var foe = husk(minecraft);
            body.hurtServer(minecraft.overworld(), foe.damageSources().mobAttack(foe), 8);
            expect(body.getHealth() == before, "Expected its shield to take the blow, health " + before + " -> " + body.getHealth());
            expect(body.getOffhandItem().getDamageValue() == 0, "Expected its shield unworn");
        });
        context.waitTicks(3);
        context.takeScreenshot("biped-guard");
        waitFor(context, server, 200, "Expected it to lower its shield and strike", minecraft -> husk(minecraft).getHealth() < husk(minecraft).getMaxHealth());
        clear(server);
    }

    private static void shooting(ClientGameTestContext context, TestServerContext server, Item bow)
    {
        var name = bow == Items.BOW ? "bow" : "crossbow";
        aimFrom(context, server, SHOOT_X + 3.2, FLAT_FEET + 0.8, SCENE_Z + 2.5, SHOOT_X, FLAT_FEET + 1, SCENE_Z, 3);
        server.runOnServer(minecraft ->
        {
            var body = stand(minecraft, design(FrameSize.MEDIUM, FrameForm.EARTH, BipedBuild.STRETCHED, false, List.of(), 4), SHOOT_X, SCENE_Z, 0, true);
            // One use from breaking, which its shots must never spend
            var worn = new ItemStack(bow);
            worn.setDamageValue(worn.getMaxDamage() - 1);
            body.setItemInHand(InteractionHand.MAIN_HAND, worn);
            var foe = foe(minecraft, SHOOT_X, SCENE_Z + 11);
            foe.setNoAi(true);
            foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
            foe.setHealth(400);
            body.setTarget(foe);
        });
        waitFor(context, server, 100, "Expected the body to draw its " + name, minecraft -> bodies(minecraft, FrameSize.MEDIUM).getFirst().getTicksUsingItem() > 12);
        context.waitTicks(2);
        context.takeScreenshot("biped-" + name);
        waitFor(context, server, 400, "Expected a shot of its " + name + " to hit the husk", minecraft -> husk(minecraft).getHealth() < 400);
        server.runOnServer(minecraft ->
        {
            var body = bodies(minecraft, FrameSize.MEDIUM).getFirst();
            expect(body.distanceTo(husk(minecraft)) > AbominationBalance.BIPED_CLOSE, "Expected it to shoot from where it stood");
            expect(body.getMainHandItem().is(bow) && body.getMainHandItem().getDamageValue() == body.getMainHandItem().getMaxDamage() - 1,
                    "Expected its " + name + " no more worn than it was given, holds " + body.getMainHandItem());
            expect(minecraft.overworld().getEntitiesOfClass(AbstractArrow.class, new AABB(husk(minecraft).blockPosition()).inflate(20)).stream()
                    .allMatch(arrow -> arrow.pickup == AbstractArrow.Pickup.DISALLOWED), "Expected its arrows not to be gathered");
            // An arrow of its own spares its maker's other creatures and bites a monster
            var ally = stand(minecraft, new AbominationDesign(FrameSize.SMALL, FrameForm.FLESH, BloodTier.MAKER, List.of(), Set.of(), Calling.COMPANION, 5), SHOOT_X + 6,
                    SCENE_Z, 0, true);
            var arrow = new Arrow(EntityTypes.ARROW, minecraft.overworld());
            arrow.setOwner(body);
            float before = ally.getHealth();
            ally.hurtServer(minecraft.overworld(), body.damageSources().arrow(arrow, body), 4);
            expect(ally.getHealth() == before, "Expected its arrow to spare its maker's other creature");
        });
        // A foe that closes on it is struck instead
        server.runOnServer(minecraft ->
        {
            var body = bodies(minecraft, FrameSize.MEDIUM).getFirst();
            husk(minecraft).teleportTo(body.getX(), body.getY(), body.getZ() + 1.4);
            husk(minecraft).setHealth(400);
            minecraft.overworld().getEntitiesOfClass(AbstractArrow.class, new AABB(body.blockPosition()).inflate(30)).forEach(arrow -> arrow.discard());
        });
        waitFor(context, server, 100, "Expected it to strike a foe up close with its " + name + " in hand", minecraft -> husk(minecraft).getHealth() < 400);
        clear(server);
    }

    /** A Wraith body's whole round from one shot to the next is longer than an Earth one's, not only its rest. */
    private static void pacing(ClientGameTestContext context, TestServerContext server, Item bow)
    {
        int plain = betweenShots(context, server, FrameForm.EARTH, bow);
        int wraith = betweenShots(context, server, FrameForm.WRAITH, bow);
        expect(Math.abs(wraith - plain * AbominationBalance.WRAITH_INTERVAL) <= 4,
                "Expected a Wraith's shots with a " + bow + " " + AbominationBalance.WRAITH_INTERVAL + " times as far apart as an Earth body's " + plain + ", were " + wraith);
    }

    private static int betweenShots(ClientGameTestContext context, TestServerContext server, FrameForm form, Item bow)
    {
        server.runOnServer(minecraft ->
        {
            var body = stand(minecraft, design(FrameSize.MEDIUM, form, BipedBuild.STRETCHED, false, List.of(), 4), SHOOT_X, SCENE_Z, 0, true);
            body.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(bow));
            var foe = foe(minecraft, SHOOT_X, SCENE_Z + 11);
            foe.setNoAi(true);
            foe.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(400);
            foe.setHealth(400);
            body.setTarget(foe);
        });
        long first = shotAt(context, server, 0);
        long second = shotAt(context, server, first);
        clear(server);
        server.runCommand("kill @e[type=arrow]");
        return (int) (second - first);
    }

    /** The game time at which the next arrow after {@code since} was let go. */
    private static long shotAt(ClientGameTestContext context, TestServerContext server, long since)
    {
        var at = new long[1];
        waitFor(context, server, 300, "Expected a shot", minecraft ->
        {
            var level = minecraft.overworld();
            for (var arrow : level.getEntities(EntityTypes.ARROW, arrow -> level.getGameTime() - arrow.tickCount > since + 3))
                at[0] = level.getGameTime() - arrow.tickCount;
            return at[0] > 0;
        });
        return at[0];
    }

    // Keeping ---------------------------------------------------------------------------------------------------------

    private static void keeping(ClientGameTestContext context, TestServerContext server)
    {
        tpFlying(server, ARM_X, FLAT_FEET, SCENE_Z + 2.5);
        context.waitTicks(10);
        server.runOnServer(minecraft ->
        {
            // A creative hand's filled jar goes to the pack instead
            creative(minecraft, false);
            var body = stand(minecraft, design(FrameSize.SMALL, FrameForm.FLESH, BipedBuild.TOP_HEAVY, true, List.of(), 6), ARM_X, SCENE_Z, 0, true);
            use(minecraft, body, new ItemStack(Items.GOLDEN_SWORD));
            use(minecraft, body, new ItemStack(Items.SHIELD));
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(AbominationContent.GLASS_JAR));
            player.interactOn(body, InteractionHand.MAIN_HAND, body.position());
            var jarred = GlassJarItem.jarred(player.getMainHandItem());
            expect(jarred != null && jarred.design().biped(), "Expected the upright body in the jar, holds " + jarred);
            useOn(player, BlockPos.containing(ARM_X, FLAT_FEET - 1, SCENE_Z));
            var out = bodies(minecraft, FrameSize.SMALL).getFirst();
            expect(out.design().biped() && out.isLeftHanded() && out.getBbHeight() > 1.2, "Expected it to come out of its jar upright and left handed");
            expect(out.getMainHandItem().is(Items.GOLDEN_SWORD) && out.getOffhandItem().is(Items.SHIELD), "Expected it to come out of its jar armed, holds "
                    + out.getMainHandItem() + " and " + out.getOffhandItem());
            out.kill(minecraft.overworld());
            player.getInventory().clearContent();
            creative(minecraft, true);
        });
        waitFor(context, server, 40, "Expected its death to free its maker's place",
                minecraft -> AbominationRoster.get(minecraft).keptBy(player(minecraft).getUUID(), FrameSize.SMALL).isEmpty());
        server.runOnServer(minecraft ->
        {
            for (var item : List.of(Items.GOLDEN_SWORD, Items.SHIELD))
            {
                var dropped = minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(BlockPos.containing(ARM_X, FLAT_FEET, SCENE_Z)).inflate(6),
                        drop -> drop.getItem().is(item));
                expect(dropped.size() == 1 && dropped.getFirst().getItem().getDamageValue() == 0, "Expected it to drop its " + item + " whole, dropped " + dropped.size());
            }
        });
        clear(server);
        server.runCommand("kill @e[type=item]");
    }

    // The organ -------------------------------------------------------------------------------------------------------

    private static void plate(ClientGameTestContext context, TestServerContext server)
    {
        server.runCommand("tp @a 0.5 " + FLAT_FEET + " 0.5 180 0");
        context.waitTicks(3);
        server.runCommand("execute as @a at @a run voidheart abomination organ 1");
        waitFor(context, server, 40, "Expected the organ to stand", minecraft -> minecraft.overworld().getBlockEntity(CONSOLE) instanceof AmalgamationOrganTile);
        server.runOnServer(minecraft ->
        {
            var organ = organ(minecraft);
            organ.setItem(AmalgamationOrganTile.FRAME, new ItemStack(AbominationContent.frameItem(FrameSize.SMALL, FrameForm.FLESH)));
            organ.setItem(AmalgamationOrganTile.JAR, new ItemStack(AbominationContent.GLASS_JAR));
            var player = player(minecraft);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.gameMode.useItemOn(player, minecraft.overworld(), ItemStack.EMPTY, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(CONSOLE), minecraft.overworld().getBlockState(CONSOLE).getValue(AmalgamationOrganBlock.FACING), CONSOLE, false));
        });
        waitForClient(context, 40, "Expected the organ's screen to open", minecraft -> minecraft.gui.screen() instanceof AmalgamationOrganScreen);
        context.waitTicks(4);
        // Unstudied, there is no plate to press
        pressShape(context);
        expect(!server.computeOnServer(minecraft -> organ(minecraft).laidDesign() != null && organ(minecraft).laidDesign().biped()), "Expected no shape plate before its research");
        context.takeScreenshot("biped-organ-unstudied");

        server.runOnServer(minecraft -> knowledge(minecraft).grant(AmalgamationOrganTile.IN_OUR_IMAGE));
        waitForClient(context, 20, "Expected the menu to know its viewer studied it",
                minecraft -> minecraft.gui.screen() instanceof AmalgamationOrganScreen screen && screen.getMenu().viewerStandsBodies());
        context.waitTicks(2);
        pressShape(context);
        waitForClient(context, 20, "Expected the shape plate to stand the laid body up, with nothing to refuse it",
                minecraft -> minecraft.gui.screen() instanceof AmalgamationOrganScreen screen && screen.getMenu().shape() == BodyShape.BIPED
                        && screen.getMenu().refusals() == 0);
        context.waitTicks(3);
        context.takeScreenshot("biped-organ-upright-tooltip");
        hover(context, new int[] { 2, 2 });
        context.takeScreenshot("biped-organ-upright");

        // An upright mount is refused, and the plate says so
        server.runOnServer(minecraft ->
        {
            var organ = organ(minecraft);
            while (organ.laidDesign().calling() != Calling.MOUNT)
                organ.press(player(minecraft), AmalgamationOrganTile.BUTTON_CALLING);
        });
        context.waitTicks(6);
        context.takeScreenshot("biped-organ-mount");
        context.setScreen(() -> null);
        context.waitTicks(2);
    }

    private static void pressShape(ClientGameTestContext context)
    {
        click(context, context.computeOnClient(minecraft -> new int[] {
                (minecraft.getWindow().getGuiScaledWidth() - 248) / 2 + SHAPE_X, (minecraft.getWindow().getGuiScaledHeight() - 232) / 2 + SHAPE_Y }));
        context.waitTicks(4);
    }

    private static AmalgamationOrganTile organ(MinecraftServer minecraft)
    {
        if (minecraft.overworld().getBlockEntity(CONSOLE) instanceof AmalgamationOrganTile organ)
            return organ;
        throw new AssertionError("Expected an organ at " + CONSOLE);
    }

    // Helpers ---------------------------------------------------------------------------------------------------------

    /** An upright design whose seed, the first from {@code from} on, gives this build and hand. */
    private static AbominationDesign design(FrameSize size, FrameForm form, BipedBuild build, boolean leftHanded, List<AbominationPart> parts, int from)
    {
        long seed = from * 1000L;
        while (BipedBuild.of(seed) != build || BipedBuild.leftHanded(seed) != leftHanded)
            seed++;
        return new AbominationDesign(size, form, BloodTier.MAKER, parts, Set.of(), Calling.COMPANION, seed).withShape(BodyShape.BIPED);
    }

    private static Abomination stand(MinecraftServer minecraft, AbominationDesign design, double x, double z, float yaw, boolean kept)
    {
        var level = minecraft.overworld();
        var body = Abomination.typeOf(design.size()).create(level, EntitySpawnReason.COMMAND);
        if (body == null)
            throw new AssertionError("Expected a body of " + design);
        body.snapTo(x, FLAT_FEET, z, yaw, 0);
        body.form(design, kept ? player(minecraft) : null);
        level.addFreshEntity(body);
        turn(body, yaw);
        if (kept)
        {
            AbominationRoster.get(minecraft).keep(player(minecraft).getUUID(), design.size(), body.getUUID());
            body.settle(level);
            body.setCombat(CombatStance.DEFENSIVE);
        }
        return body;
    }

    private static void turn(LivingEntity body, float yaw)
    {
        body.setYRot(yaw);
        body.setYHeadRot(yaw);
        body.setYBodyRot(yaw);
    }

    private static void use(MinecraftServer minecraft, Abomination body, ItemStack stack)
    {
        var player = player(minecraft);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.interactOn(body, InteractionHand.MAIN_HAND, body.position());
    }

    private static List<Abomination> bodies(MinecraftServer minecraft, FrameSize size)
    {
        return List.copyOf(minecraft.overworld().getEntities(Abomination.typeOf(size), Abomination::isAlive));
    }

    private static Husk foe(MinecraftServer minecraft, double x, double z)
    {
        var husk = spawn(minecraft, EntityTypes.HUSK, x, FLAT_FEET, z);
        husk.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 20000, 9, false, false));
        husk.setPersistenceRequired();
        return husk;
    }

    private static Husk husk(MinecraftServer minecraft)
    {
        var husks = minecraft.overworld().getEntities(EntityTypes.HUSK, LivingEntity::isAlive);
        if (husks.size() != 1)
            throw new AssertionError("Expected one husk, found " + husks.size());
        return husks.getFirst();
    }

    private static void clear(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            for (var size : FrameSize.values())
                bodies(minecraft, size).forEach(Abomination::discard);
            minecraft.overworld().getEntities(EntityTypes.HUSK, LivingEntity::isAlive).forEach(Husk::discard);
        });
    }
}
