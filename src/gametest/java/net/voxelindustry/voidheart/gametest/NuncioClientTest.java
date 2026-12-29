package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.glebe.ScionItem;
import net.voxelindustry.voidheart.common.content.kleinstar.KleinStarTargeting;
import net.voxelindustry.voidheart.common.invasion.overgrowth.BarrenGraft;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Changelings;
import net.voxelindustry.voidheart.common.invasion.overgrowth.GardenBudHead;
import net.voxelindustry.voidheart.common.invasion.overgrowth.Nuncio;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioBrood;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioEgg;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioRules;
import net.voxelindustry.voidheart.common.invasion.overgrowth.NuncioRules.Move;
import net.voxelindustry.voidheart.common.invasion.overgrowth.OvergrowthTruce;
import net.voxelindustry.voidheart.common.setup.VoidHeartEffects;
import org.jspecify.annotations.Nullable;

import java.util.List;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * What dies near a Nuncio gets up as two half its size, once, and nobody's pet, namesake or villager does; its eggs are struck off from afar and by hand only
 * as it bows; a full halo falls and hatches, each egg stopped by a blow; a blow stops it splitting a creature; its blessing sheds a few hatchlings and its clap
 * tells only before it; it sees only where its palms face and lobs eggs at whoever keeps off; it comes at the Choir, one at a time, spares planters until
 * struck, minds whoever comes at a graft but not the graft, and falls with its brood, leaving a seed, or dries as its ground turns.
 */
public class NuncioClientTest implements FabricClientGameTest
{
    private static final int  G   = FLAT_FEET;
    private static final AABB ALL = new AABB(-80, G - 5, -80, 80, G + 40, 80);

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
                server.runCommand("gamerule random_tick_speed 0");
                server.runCommand("gamerule spawn_mobs false");
                server.runCommand("gamerule natural_health_regeneration false");
                server.runCommand("difficulty normal");
                server.runCommand("gamemode creative @a");
                server.runCommand("attribute @p minecraft:max_health base set 1000");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                clearArea(server, 0);
                tpFlying(server, 0.5, G + 12, -20);
                context.waitTicks(20);
                getsUp(context, server);
                eggs(context, server);
                gives(context, server);
                hands(context, server);
                blessesAndClaps(context, server);
                sees(context, server);
                belongs(context, server);
                minds(context, server);
                dries(context, server);
            }
            finally
            {
                server.runCommand("gamemode creative @a");
                server.runCommand("attribute @p minecraft:max_health base reset");
                restoreClient(context, server, saved);
            }
        }
    }

    private static void run(TestServerContext server, String command)
    {
        server.runCommand("execute positioned 0.5 " + G + " 0.5 rotated 0 0 run voidheart invasion overgrowth " + command);
    }

    private static List<Nuncio> all(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntitiesOfClass(Nuncio.class, ALL);
    }

    private static @Nullable Nuncio nuncio(MinecraftServer minecraft)
    {
        return all(minecraft).isEmpty() ? null : all(minecraft).getFirst();
    }

    private static List<Mob> brood(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntitiesOfClass(Mob.class, ALL, NuncioBrood::holds);
    }

    private static List<NuncioEgg> eggsAbout(MinecraftServer minecraft)
    {
        return minecraft.overworld().getEntitiesOfClass(NuncioEgg.class, ALL);
    }

    private static String told(TestServerContext server)
    {
        return server.computeOnServer(minecraft ->
        {
            var one = nuncio(minecraft);
            return (one == null ? "no Nuncio" : "a Nuncio at " + one.move() + " with " + one.eggs() + " eggs and " + one.getHealth() + " health at " + one.position() + " turned " + one.getYRot()
                    + " after " + one.getTarget()) + ", a brood of " + brood(minecraft).size() + ", " + eggsAbout(minecraft).size() + " eggs about, the player at " + player(minecraft).position()
                    + " with " + player(minecraft).getHealth();
        });
    }

    /** One standing alone where the middle is, turned to positive Z, nobody to fight. */
    private static void fresh(ClientGameTestContext context, TestServerContext server, int eggs)
    {
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> minecraft.overworld().getEntitiesOfClass(net.minecraft.world.entity.Entity.class, ALL,
                entity -> !(entity instanceof net.minecraft.world.entity.player.Player)).forEach(net.minecraft.world.entity.Entity::discard));
        context.waitTicks(3);
        run(server, "nuncio stand");
        run(server, "nuncio eggs " + eggs);
        context.waitTicks(3);
    }

    private static void survival(TestServerContext server, double x, double y, double z)
    {
        tp(server, x, y, z);
        server.runCommand("gamemode survival @a");
        server.runOnServer(minecraft -> player(minecraft).setHealth(player(minecraft).getMaxHealth()));
    }

    /** A blow by the player's hand, with nothing left of the last one's grace. */
    private static void blow(MinecraftServer minecraft, LivingEntity at, float harm)
    {
        at.damageCooldownTime = 0;
        at.hurtServer(player(minecraft).level(), player(minecraft).damageSources().playerAttack(player(minecraft)), harm);
    }

    private static Mob summoned(MinecraftServer minecraft, EntityType<? extends Mob> type, double x, double z)
    {
        var mob = spawn(minecraft, type, x, G, z);
        mob.setNoAi(true);
        return mob;
    }

    private static void getsUp(ClientGameTestContext context, TestServerContext server)
    {
        fresh(context, server, 3);
        server.runOnServer(minecraft -> blow(minecraft, summoned(minecraft, EntityTypes.COW, 4.5, 4.5), 100));
        waitFor(context, server, 60, () -> "a cow slain near it didn't get up as two: " + told(server), minecraft -> brood(minecraft).size() == 2);
        server.runOnServer(minecraft ->
        {
            for (var twin : brood(minecraft))
            {
                expect(twin.getType() == EntityTypes.COW, "a cow got up as " + twin.getType());
                expect(twin.getBbHeight() < 0.8, "a twin is " + twin.getBbHeight() + " tall");
                expect(twin.getMaxHealth() <= 20 && twin.getHealth() >= 3, "a twin has " + twin.getHealth() + " of " + twin.getMaxHealth());
                expect(Changelings.hostile(twin), "a twin isn't told for a foe");
            }
            // A star goes for them, and no longer for one that is only a cow, though it was seen before
            var level = minecraft.overworld();
            var star = new Vec3(4.5, G + 4, 4.5);
            var cow = summoned(minecraft, EntityTypes.COW, 7.5, 4.5);
            var seen = KleinStarTargeting.visible(level, star, player(minecraft));
            expect(seen.containsAll(brood(minecraft)) && !seen.contains(cow), "a star sees " + seen);
            expect(KleinStarTargeting.target(level, star, player(minecraft), seen, 4).anchor() != null, "a star goes for no twin");
            expect(KleinStarTargeting.target(level, star, player(minecraft), List.of(cow), 4).anchor() == null, "a star goes for a cow at peace");
            cow.discard();
        });
        int dropped = server.computeOnServer(minecraft -> minecraft.overworld().getEntities(EntityTypes.ITEM, ALL, any -> true).size());
        server.runOnServer(minecraft -> List.copyOf(brood(minecraft)).forEach(twin -> blow(minecraft, twin, 100)));
        context.waitTicks(40);
        server.runOnServer(minecraft ->
        {
            expect(brood(minecraft).isEmpty(), "what got up once got up again");
            expect(minecraft.overworld().getEntities(EntityTypes.ITEM, ALL, any -> true).size() == dropped, "a twin left something");
            blow(minecraft, summoned(minecraft, EntityTypes.VILLAGER, 4.5, 4.5), 100);
            var named = summoned(minecraft, EntityTypes.PIG, -3.5, 4.5);
            named.setCustomName(net.minecraft.network.chat.Component.literal("Ham"));
            blow(minecraft, named, 100);
            var wolf = (net.minecraft.world.entity.animal.wolf.Wolf) summoned(minecraft, EntityTypes.WOLF, -3.5, 2.5);
            wolf.tame(player(minecraft));
            wolf.hurtServer(minecraft.overworld(), minecraft.overworld().damageSources().lava(), 200);
            blow(minecraft, summoned(minecraft, EntityTypes.COW, 0.5, 15.5), 100);
        });
        context.waitTicks(40);
        server.runOnServer(minecraft -> expect(brood(minecraft).isEmpty(), "a villager, a pet, somebody with a name or something far off got up: " + brood(minecraft)));
    }

    private static void eggs(ClientGameTestContext context, TestServerContext server)
    {
        fresh(context, server, 8);
        run(server, "nuncio still");
        float whole = server.computeOnServer(minecraft -> nuncio(minecraft).getHealth());
        server.runOnServer(minecraft -> player(minecraft).getInventory().clearContent());
        atHalo(context, server, 10);
        server.runOnServer(minecraft -> expect(nuncio(minecraft).eggs() == 8, "a blade reached its halo as it stood"));
        float struck = server.computeOnServer(minecraft -> nuncio(minecraft).getHealth());
        expect(struck < whole, "a blow at its neck told on nothing");
        context.waitTicks(20);
        server.runOnServer(minecraft ->
        {
            var one = nuncio(minecraft);
            var at = one.headAt();
            var arrow = new Arrow(minecraft.overworld(), player(minecraft), new ItemStack(Items.ARROW), null);
            arrow.setPos(at.add(0, 0, 5));
            arrow.shoot(0, 0, -1, 2.5F, 0);
            minecraft.overworld().addFreshEntity(arrow);
        });
        waitFor(context, server, 30, () -> "an arrow broke no egg: " + told(server), minecraft -> nuncio(minecraft).eggs() == 7);
        server.runOnServer(minecraft -> expect(Math.abs(struck - nuncio(minecraft).getHealth() - 15) < 4, "an egg cost it " + (struck - nuncio(minecraft).getHealth())));
        run(server, "nuncio free");
        // Bowed, a blade comes to them too
        server.runOnServer(minecraft -> summoned(minecraft, EntityTypes.COW, 0.5, 2.6));
        run(server, "nuncio lay");
        waitFor(context, server, 200, () -> "it never bowed: " + told(server), minecraft -> nuncio(minecraft).move() == Move.LAYS && nuncio(minecraft).posture(0).bowed());
        run(server, "nuncio still");
        atHalo(context, server, 5);
        server.runOnServer(minecraft -> expect(nuncio(minecraft).posture(0).bowed() && nuncio(minecraft).eggs() == 6, "a blade broke none of them as it bowed: " + nuncio(minecraft).eggs()));
        run(server, "nuncio free");
    }

    /** A blow by hand at its halo, from before it. */
    private static void atHalo(ClientGameTestContext context, TestServerContext server, int settleTicks)
    {
        clickOn(context, server, minecraft -> nuncio(minecraft).headAt(), new Vec3(0, 0.5, 2.6), settleTicks, InputConstants.MOUSE_BUTTON_LEFT, "its halo", entity -> entity instanceof GardenBudHead || entity instanceof Nuncio);
    }

    private static void gives(ClientGameTestContext context, TestServerContext server)
    {
        fresh(context, server, 12);
        context.waitTicks(40);
        server.runOnServer(minecraft -> expect(nuncio(minecraft).eggs() == 12 && nuncio(minecraft).move() == Move.STANDS, "it gave its eggs to nobody"));
        survival(server, 0.5, G, 8.5);
        waitFor(context, server, 60, () -> "it never raised its hands: " + told(server), minecraft -> nuncio(minecraft).move() == Move.GIVES);
        server.runOnServer(minecraft -> expect(nuncio(minecraft).eggs() == 12, "they fell before its hands were up"));
        waitFor(context, server, 90, () -> "they never fell: " + told(server), minecraft -> eggsAbout(minecraft).size() >= 6);
        server.runOnServer(minecraft ->
        {
            var egg = eggsAbout(minecraft).getFirst();
            egg.hurtServer(minecraft.overworld(), player(minecraft).damageSources().playerAttack(player(minecraft)), 1);
            expect(egg.isRemoved(), "a blow didn't break an egg on the ground");
        });
        waitFor(context, server, 120, () -> "they never hatched: " + told(server), minecraft -> brood(minecraft).size() >= 8 && eggsAbout(minecraft).isEmpty());
        server.runOnServer(minecraft ->
        {
            expect(brood(minecraft).size() <= 11, "a broken egg hatched: " + brood(minecraft).size());
            expect(brood(minecraft).stream().allMatch(one -> one.getMaxHealth() == 6), "a hatchling has more than 6 health");
        });
        // It stands by, and whatever it did meanwhile is mended, so that a bite is its brood's
        run(server, "nuncio still");
        context.waitTicks(2);
        server.runOnServer(minecraft -> player(minecraft).setHealth(player(minecraft).getMaxHealth()));
        waitFor(context, server, 200, () -> "its brood never bit: " + told(server), minecraft -> player(minecraft).getHealth() < player(minecraft).getMaxHealth());
        server.runCommand("gamemode creative @a");
        run(server, "nuncio fall");
        waitFor(context, server, 10, () -> "its brood outlived it: " + told(server), minecraft -> brood(minecraft).isEmpty());
        waitFor(context, server, 140, () -> "it never went: " + told(server), minecraft -> nuncio(minecraft) == null);
    }

    private static void hands(ClientGameTestContext context, TestServerContext server)
    {
        fresh(context, server, 3);
        int cow = server.computeOnServer(minecraft -> summoned(minecraft, EntityTypes.COW, 0.5, 3).getId());
        run(server, "nuncio lay");
        waitFor(context, server, 200, () -> "it never bowed over a cow: " + told(server), minecraft -> nuncio(minecraft).move() == Move.LAYS && nuncio(minecraft).posture(0).age() > 10);
        server.runOnServer(minecraft -> blow(minecraft, nuncio(minecraft), 5));
        context.waitTicks(60);
        server.runOnServer(minecraft -> expect(minecraft.overworld().getEntity(cow) instanceof Mob mob && mob.isAlive() && brood(minecraft).isEmpty(), "a blow didn't stop it"));
        fresh(context, server, 3);
        server.runOnServer(minecraft -> summoned(minecraft, EntityTypes.COW, 0.5, 3));
        run(server, "nuncio lay");
        waitFor(context, server, 300, () -> "it never split a cow: " + told(server), minecraft -> brood(minecraft).size() == 2);
    }

    private static void blessesAndClaps(ClientGameTestContext context, TestServerContext server)
    {
        fresh(context, server, 3);
        survival(server, 0.5, G, 9.5);
        run(server, "nuncio bless");
        waitFor(context, server, 60, () -> "it blessed nobody: " + told(server), minecraft -> player(minecraft).hasEffect(VoidHeartEffects.BLESSED));
        for (int blow = 0; blow < 5; blow++)
        {
            server.runOnServer(minecraft -> blow(minecraft, nuncio(minecraft), 2));
            context.waitTicks(2);
        }
        server.runOnServer(minecraft ->
        {
            expect(brood(minecraft).size() == 3, "five blessed blows shed " + brood(minecraft).size());
            expect(!player(minecraft).hasEffect(VoidHeartEffects.BLESSED), "its blessing goes on once it is spent");
        });
        for (boolean before : new boolean[] { true, false })
        {
            fresh(context, server, 3);
            survival(server, 0.5, G, 2.9);
            run(server, "nuncio clap");
            context.waitTicks(12);
            if (!before)
                tp(server, 0.5, G, -2.5);
            float had = server.computeOnServer(minecraft -> player(minecraft).getHealth());
            context.waitTicks(8);
            float has = server.computeOnServer(minecraft -> player(minecraft).getHealth());
            expect(before ? had - has > 8 : has == had, (before ? "a clap before it cost " : "a clap behind it cost ") + (had - has));
        }
    }

    private static void sees(ClientGameTestContext context, TestServerContext server)
    {
        fresh(context, server, 3);
        run(server, "nuncio still");
        survival(server, 0.5, G, -8.5);
        run(server, "nuncio free");
        // It strolls and turns, but not in so short a while
        context.waitTicks(12);
        server.runOnServer(minecraft -> expect(nuncio(minecraft).getTarget() == null || Math.abs(nuncio(minecraft).getYRot()) > 100, "it saw somebody behind it"));
        fresh(context, server, 6);
        server.runOnServer(minecraft ->
        {
            for (int up = 0; up < 6; up++)
                minecraft.overworld().setBlockAndUpdate(new BlockPos(0, G + up, 9), Blocks.STONE.defaultBlockState());
        });
        survival(server, 0.5, G + 6, 9.5);
        waitFor(context, server, 500, () -> "it lobbed no egg at somebody it can't come to: " + told(server), minecraft -> nuncio(minecraft).move() == Move.LOBS);
        waitFor(context, server, 40, () -> "no egg flew: " + told(server), minecraft -> !eggsAbout(minecraft).isEmpty());
        waitFor(context, server, 100, () -> "it hatched nowhere near them: " + told(server), minecraft -> brood(minecraft).stream().anyMatch(one ->
                one.position().subtract(player(minecraft).position()).horizontalDistance() < 4));
        server.runOnServer(minecraft ->
        {
            for (int up = 0; up < 6; up++)
            {
                expect(minecraft.overworld().getBlockState(new BlockPos(0, G + up, 9)).is(Blocks.STONE), "something of it broke a block");
                minecraft.overworld().setBlockAndUpdate(new BlockPos(0, G + up, 9), Blocks.AIR.defaultBlockState());
            }
        });
    }

    private static void belongs(ClientGameTestContext context, TestServerContext server)
    {
        fresh(context, server, 3);
        server.runOnServer(minecraft -> nuncio(minecraft).discard());
        run(server, "bud mixed");
        run(server, "open");
        run(server, "monstrance at 100");
        run(server, "monstrance free");
        run(server, "monstrance stage orchard");
        run(server, "verdure cover 16");
        context.waitTicks(40);
        server.runOnServer(minecraft -> expect(nuncio(minecraft) == null, "it came before the Choir"));
        server.runCommand("execute as @p run voidheart invasion overgrowth truce spare");
        run(server, "monstrance stage choir");
        waitFor(context, server, NuncioRules.FIRST + 40, () -> "none came at the Choir", minecraft -> nuncio(minecraft) != null);
        waitFor(context, server, 120, () -> "it never came up: " + told(server), minecraft -> nuncio(minecraft).move() == Move.STANDS);
        survival(server, 0.5, G, 7.5);
        context.waitTicks(100);
        server.runOnServer(minecraft ->
        {
            expect(all(minecraft).size() == 1, all(minecraft).size() + " of them stand");
            expect(nuncio(minecraft).getTarget() == null && player(minecraft).getHealth() == player(minecraft).getMaxHealth(), "it goes for somebody it spares");
            blow(minecraft, nuncio(minecraft), 5);
            expect(!OvergrowthTruce.get(minecraft.overworld()).spares(player(minecraft).getUUID()), "it still spares whoever struck it");
        });
        waitFor(context, server, 60, () -> "it never turned on whoever struck it: " + told(server), minecraft -> nuncio(minecraft).getTarget() == player(minecraft));
        // Out of its Verdure it follows nobody
        tp(server, 0.5, G, 27.5);
        for (int i = 0; i < 20; i++)
        {
            context.waitTicks(20);
            server.runOnServer(minecraft -> expect(nuncio(minecraft).position().horizontalDistance() < 19, "it left its Verdure: " + nuncio(minecraft).position()));
        }
        server.runCommand("clear @a");
        server.runCommand("gamemode creative @a");
        server.runOnServer(minecraft -> blow(minecraft, nuncio(minecraft), 100_000));
        waitFor(context, server, 40, () -> "it left no seed: " + told(server), minecraft -> player(minecraft).getInventory().contains(stack -> stack.getItem() instanceof ScionItem));
        waitFor(context, server, 140, () -> "it never went: " + told(server), minecraft -> nuncio(minecraft) == null);
        context.waitTicks(200);
        server.runOnServer(minecraft -> expect(nuncio(minecraft) == null, "another came at once"));
    }

    /** It comes for whoever is about while a graft takes, laying its hands on creatures there, and never harms the graft itself. */
    private static void minds(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "nuncio come");
        waitFor(context, server, 120, () -> "it never came up: " + told(server), minecraft -> nuncio(minecraft) != null && nuncio(minecraft).move() == Move.STANDS);
        server.runOnServer(minecraft -> expect(nuncio(minecraft).getHealth() == nuncio(minecraft).getMaxHealth(), "the next came hurt: " + nuncio(minecraft).getHealth()));
        server.runCommand("execute as @p positioned 0.5 " + G + " 0.5 run voidheart invasion overgrowth graft set");
        server.runOnServer(minecraft -> summoned(minecraft, EntityTypes.COW, 0.5, 6.5));
        waitFor(context, server, 600, () -> "it split nothing beside a graft: " + told(server), minecraft -> brood(minecraft).size() >= 2);
        server.runOnServer(minecraft -> expect(!(nuncio(minecraft).getTarget() instanceof BarrenGraft), "it goes for the graft itself"));
        run(server, "graft lose");
    }

    private static void dries(ClientGameTestContext context, TestServerContext server)
    {
        run(server, "nuncio eggs 6");
        run(server, "autumn");
        waitFor(context, server, 400, () -> "it never dried: " + told(server), minecraft -> nuncio(minecraft) == null || nuncio(minecraft).move() == Move.FALLS);
        waitFor(context, server, 200, () -> "it never went: " + told(server), minecraft -> nuncio(minecraft) == null);
        server.runOnServer(minecraft -> expect(brood(minecraft).isEmpty(), "its brood outlived its ground"));
    }
}
