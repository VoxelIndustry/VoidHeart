package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.client.CameraType;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.banner.CovenantBanner;
import net.voxelindustry.voidheart.common.content.shores.banner.CovenantBanners;
import net.voxelindustry.voidheart.common.setup.VoidHeartEntities;
import net.voxelindustry.voidheart.common.setup.VoidHeartItems;

import java.util.List;
import java.util.UUID;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A Covenant Banner planted by a survival player: it stands where it was planted, facing them, and takes part of a zombie's blow dealt its owner near
 * it but not harm no creature dealt, nor a blow dealt them out of its reach. Its owner's blows, a zombie's and a blast leave it standing, while a stranger's blow
 * breaks it and it drops as itself. Its owner takes it up with an empty hand. Planting a second furls the first where it stood, and one no longer
 * its owner's standing banner furls once it notices. Takes pictures of it beside the army's rune banner by day and night, and of it in the hotbar.
 */
public class CovenantBannerClientTest implements FabricClientGameTest
{
    private static final int Y = FLAT_FEET;
    private static final int G = FLAT_GROUND;
    private static final BlockPos FIRST  = new BlockPos(5, G, 0);
    private static final BlockPos SECOND = new BlockPos(12, G, 0);
    private static final BlockPos ARMY   = new BlockPos(3, G, 0);
    private static final float BLOW = 10, FALL = 4;
    private static final int NOTICE_TICKS = 60;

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
                server.runCommand("difficulty normal");
                server.runCommand("gamemode survival @a");
                server.runCommand("clear @a");
                server.runCommand("fill -4 " + G + " -6 30 " + G + " 10 stone");
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                hideGui(context, true);

                planting(context, server);
                warding(context, server);
                breaking(server);
                takingUp(server);
                oneStanding(context, server);
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    private static void planting(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, 5.5, Y, 3.5);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setItem(0, new ItemStack(VoidHeartItems.COVENANT_BANNER));
            player.getInventory().setSelectedSlot(0);
            useOn(player, FIRST);
            var banners = banners(minecraft);
            expect(banners.size() == 1, "The banner should be planted, found " + banners.size());
            var banner = banners.getFirst();
            expect(banner.blockPosition().equals(FIRST.above()), "It should stand on the block it was planted on, stands at " + banner.blockPosition());
            expect(player.getUUID().equals(banner.owner()), "It should be its planter's");
            expect(banner.getUUID().equals(CovenantBanners.get(minecraft).standing(player.getUUID())), "It should be its planter's standing banner");
            expect(player.getMainHandItem().isEmpty(), "Planting should spend it");

            var army = VoidHeartEntities.RUNE_BANNER.create(minecraft.overworld(), EntitySpawnReason.COMMAND);
            army.snapTo(ARMY.getX() + 0.5, ARMY.getY() + 1, ARMY.getZ() + 0.5, banner.getYRot(), 0);
            army.setYBodyRot(banner.getYRot());
            minecraft.overworld().addFreshEntity(army);
        });
        aimFrom(context, server, 4.5, Y + 0.6, 4.5, 4.5, Y + 1.6, 0.5, 10);
        context.takeScreenshot("covenant-banner-day");
        freezeTime(server, "midnight");
        aimFrom(context, server, 4.5, Y + 0.6, 4.5, 4.5, Y + 1.6, 0.5, 10);
        context.takeScreenshot("covenant-banner-night");
        freezeTime(server, "noon");
    }

    private static void warding(ClientGameTestContext context, TestServerContext server)
    {
        tp(server, 5.5, Y, 3.5);
        var zombie = server.computeOnServer(minecraft ->
        {
            var spawned = spawn(minecraft, EntityTypes.ZOMBIE, 8.5, Y, 3.5);
            spawned.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
            spawned.setNoAi(true);
            return spawned.getUUID();
        });
        float near = hurt(server, zombie, false);
        expect(Math.abs(near - BLOW * CovenantBanner.WARDED) < 0.01, "A blow near the banner should be warded, took " + near);
        context.waitTicks(2);
        context.takeScreenshot("covenant-banner-ward");
        float fall = hurt(server, null, true);
        expect(Math.abs(fall - FALL) < 0.01, "Harm no creature dealt should not be warded, took " + fall);

        tp(server, 5.5, Y, 3.5 + CovenantBanner.WARD_RADIUS + 4);
        server.runOnServer(minecraft -> zombieOf(minecraft, zombie).teleportTo(8.5, Y, 3.5 + CovenantBanner.WARD_RADIUS + 4));
        float far = hurt(server, zombie, false);
        expect(Math.abs(far - BLOW) < 0.01, "A blow out of the banner's reach should land whole, took " + far);
        server.runOnServer(minecraft -> zombieOf(minecraft, zombie).discard());
    }

    /** How much health a zombie's blow, or harm no creature dealt, takes from the player at full health. */
    private static float hurt(TestServerContext server, UUID zombie, boolean fall)
    {
        return server.computeOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.setHealth(player.getMaxHealth());
            player.damageCooldownTime = 0;
            var sources = minecraft.overworld().damageSources();
            player.hurtServer(minecraft.overworld(), fall ? sources.generic() : sources.mobAttack(zombieOf(minecraft, zombie)), fall ? FALL : BLOW);
            return player.getMaxHealth() - player.getHealth();
        });
    }

    private static void breaking(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var level = minecraft.overworld();
            var banner = banners(minecraft).getFirst();
            var sources = level.damageSources();
            var zombie = spawn(minecraft, EntityTypes.ZOMBIE, 8.5, Y, 0.5);
            expect(!banner.hurtServer(level, sources.playerAttack(player(minecraft)), 100), "Its owner's blow should not harm it");
            expect(!banner.hurtServer(level, sources.mobAttack(zombie), 100), "A zombie's blow should not harm it");
            expect(!banner.hurtServer(level, sources.explosion(null, null), 100), "A blast should not harm it");
            expect(banner.isAlive(), "It should still stand");
            zombie.discard();

            banner.hurtServer(level, sources.playerAttack(FakePlayer.get(level)), 100);
            expect(!banner.isAlive(), "A stranger's blow should break it");
            expect(dropped(minecraft, FIRST) == 1, "It should drop as itself");
            expect(CovenantBanners.get(minecraft).standing(player(minecraft).getUUID()) == null, "Its owner should have none standing");
            clearDrops(minecraft);
        });
    }

    private static void takingUp(TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setItem(0, new ItemStack(VoidHeartItems.COVENANT_BANNER));
            useOn(player, FIRST);
            var banner = banners(minecraft).getFirst();
            player.interactOn(banner, InteractionHand.MAIN_HAND, banner.position());
            expect(!banner.isAlive(), "Its owner should take it up with an empty hand");
            expect(player.getMainHandItem().is(VoidHeartItems.COVENANT_BANNER), "It should come back to its owner's hand");
            expect(CovenantBanners.get(minecraft).standing(player.getUUID()) == null, "Its owner should have none standing");
        });
    }

    private static void oneStanding(ClientGameTestContext context, TestServerContext server)
    {
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getInventory().setItem(0, new ItemStack(VoidHeartItems.COVENANT_BANNER, 1));
            player.getInventory().setItem(1, new ItemStack(VoidHeartItems.COVENANT_BANNER, 1));
            useOn(player, FIRST);
            player.getInventory().setSelectedSlot(1);
            useOn(player, SECOND);
            player.getInventory().setSelectedSlot(0);
            var banners = banners(minecraft);
            expect(banners.size() == 1 && banners.getFirst().blockPosition().equals(SECOND.above()), "Planting a second should furl the first");
            expect(dropped(minecraft, FIRST) == 1, "The first should drop where it stood");
            clearDrops(minecraft);
            CovenantBanners.get(minecraft).plant(player.getUUID(), UUID.randomUUID());
        });
        context.waitTicks(2);
        expect(overlay(context).contains("furls"), "It should say the first furled, got " + overlay(context));
        waitFor(context, server, NOTICE_TICKS, "A banner no longer standing for its owner should furl", minecraft -> banners(minecraft).isEmpty());
        expect(server.computeOnServer(minecraft -> dropped(minecraft, SECOND)) == 1, "It should drop where it stood");

        server.runOnServer(minecraft -> clearDrops(minecraft));
        server.runOnServer(minecraft -> player(minecraft).getInventory().setItem(0, new ItemStack(VoidHeartItems.COVENANT_BANNER)));
        hideGui(context, false);
        context.waitTicks(5);
        context.takeScreenshot("covenant-banner-hotbar");
        hideGui(context, true);
    }

    private static List<CovenantBanner> banners(MinecraftServer minecraft)
    {
        return List.copyOf(minecraft.overworld().getEntities(VoidHeartEntities.COVENANT_BANNER, CovenantBanner::isAlive));
    }

    private static int dropped(MinecraftServer minecraft, BlockPos at)
    {
        return minecraft.overworld().getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(2),
                item -> item.getItem().is(VoidHeartItems.COVENANT_BANNER)).stream().mapToInt(item -> item.getItem().getCount()).sum();
    }

    private static void clearDrops(MinecraftServer minecraft)
    {
        minecraft.overworld().getEntities(EntityTypes.ITEM, item -> true).forEach(item -> item.discard());
    }

    private static Zombie zombieOf(MinecraftServer minecraft, UUID id)
    {
        if (!(minecraft.overworld().getEntity(id) instanceof Zombie zombie))
            throw new AssertionError("Expected the zombie " + id);
        return zombie;
    }
}
