package net.voxelindustry.voidheart.gametest;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Hud;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.client.screen.PinnedPage;
import net.voxelindustry.voidheart.common.config.VoidHeartConfig;
import net.voxelindustry.voidheart.common.content.essence.EssenceStorage;
import net.voxelindustry.voidheart.common.content.essence.EssenceType;
import net.voxelindustry.voidheart.common.content.essence.RavenousStorageTile;
import net.voxelindustry.voidheart.common.content.research.Knowledge;
import net.voxelindustry.voidheart.common.content.research.PlayerKnowledge;
import net.voxelindustry.voidheart.common.curse.CurseKind;
import net.voxelindustry.voidheart.common.curse.Curses;
import net.voxelindustry.voidheart.common.setup.VoidHeartBlocks;
import net.voxelindustry.voidheart.common.setup.VoidHeartDataComponents;
import net.voxelindustry.voidheart.common.world.daedalus.DaedalusTheme;
import net.voxelindustry.voidheart.common.world.daedalus.DistrictPos;

import java.util.Locale;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import static net.voxelindustry.voidheart.VoidHeart.MODID;

/**
 * Helpers shared by the client game tests, imported statically. Every test runs with a single player.
 */
public final class GameTestKit
{
    /**
     * Grass level of the default superflat world the tests create.
     */
    public static final int FLAT_GROUND = -61;
    public static final int FLAT_FEET   = FLAT_GROUND + 1;

    private static final double EYE_HEIGHT = 1.62;

    private GameTestKit()
    {
    }

    public static Identifier id(String path)
    {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    public static ServerPlayer player(MinecraftServer minecraft)
    {
        return minecraft.getPlayerList().getPlayers().getFirst();
    }

    public static void expect(boolean condition, String message)
    {
        if (!condition)
            throw new AssertionError(message);
    }

    public static void expectClient(ClientGameTestContext context, String message, Predicate<Minecraft> condition)
    {
        if (!context.computeOnClient(condition::test))
            throw new AssertionError(message);
    }

    public static void waitForClient(ClientGameTestContext context, int maxTicks, String message, Predicate<Minecraft> condition)
    {
        for (int tick = 0; tick < maxTicks; tick++)
        {
            if (context.computeOnClient(condition::test))
                return;
            context.waitTick();
        }
        throw new AssertionError(message + " within " + maxTicks + " ticks");
    }

    public static void waitFor(ClientGameTestContext context, TestServerContext server, int maxTicks, String message, Predicate<MinecraftServer> condition)
    {
        waitFor(context, server, maxTicks, () -> message, condition);
    }

    public static void waitFor(ClientGameTestContext context, TestServerContext server, int maxTicks, Supplier<String> message, Predicate<MinecraftServer> condition)
    {
        for (int tick = 0; tick < maxTicks; tick++)
        {
            if (server.computeOnServer(condition::test))
                return;
            context.waitTick();
        }
        throw new AssertionError(message.get() + " within " + maxTicks + " ticks");
    }

    /**
     * Hides or shows the HUD, hand and chat, whatever the last test left it as, where pressing F1 would only flip it.
     */
    public static void hideGui(ClientGameTestContext context, boolean hidden)
    {
        context.runOnClient(minecraft ->
        {
            if (minecraft.gui.hud.isHidden() != hidden)
                minecraft.gui.hud.toggle();
        });
    }

    /**
     * Stops the day cycle at the given time, such as {@code noon} or {@code midnight}.
     */
    public static void freezeTime(TestServerContext server, String time)
    {
        server.runCommand("time set " + time);
        server.runCommand("gamerule advance_time false");
    }

    // Moving and aiming the player

    public static void tp(TestServerContext server, double x, double y, double z)
    {
        server.runCommand("tp @a " + x + " " + y + " " + z);
    }

    /** Puts the player in the air and keeps them flying there, since a creative player not flying falls during the waits that follow. */
    public static void tpFlying(TestServerContext server, double x, double y, double z)
    {
        tp(server, x, y, z);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
    }

    /**
     * The arguments of a {@code tp} that puts the player's feet at one point and their eyes on another. Written out in plain decimals, since the
     * command refuses a number like {@code -4.9E-13}, which a level aim gives, and the camera then silently stays where it was.
     */
    public static String aimedPose(double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        double dx = x - feetX;
        double dy = y - (feetY + EYE_HEIGHT);
        double dz = z - feetZ;
        double yaw = Math.toDegrees(Math.atan2(-dx, dz));
        double pitch = -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        return String.format(Locale.ROOT, "%.5f %.5f %.5f %.5f %.5f", feetX, feetY, feetZ, yaw, pitch);
    }

    public static void aimCamera(TestServerContext server, double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand("tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
    }

    public static void aimFrom(ClientGameTestContext context, TestServerContext server, double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        aimFrom(context, server, feetX, feetY, feetZ, x, y, z, 3);
    }

    /**
     * Aims the player and keeps them flying there, since landing ends creative flight and they would fall away from the framing.
     */
    public static void aimFrom(ClientGameTestContext context, TestServerContext server, double feetX, double feetY, double feetZ, double x, double y, double z, int settleTicks)
    {
        aimCamera(server, feetX, feetY, feetZ, x, y, z);
        server.runOnServer(minecraft ->
        {
            var player = player(minecraft);
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
        });
        context.waitTicks(settleTicks);
    }

    public static void heal(MinecraftServer minecraft)
    {
        var player = player(minecraft);
        player.setHealth(player.getMaxHealth());
    }

    // Entities and the world

    public static void clearScene(TestServerContext server)
    {
        server.runCommand("kill @e[type=!player]");
    }

    /**
     * Clears a 41 block wide slice of the superflat world around x, leaving only the grass.
     */
    public static void clearArea(TestServerContext server, double x)
    {
        int from = (int) x - 20;
        int to = (int) x + 20;
        server.runCommand("fill " + from + " " + FLAT_FEET + " -20 " + to + " " + (FLAT_FEET + 8) + " 20 air");
        server.runCommand("fill " + from + " " + FLAT_GROUND + " -20 " + to + " " + FLAT_GROUND + " 20 grass_block");
    }

    public static <T extends Mob> T spawn(MinecraftServer minecraft, EntityType<T> type, double x, double y, double z)
    {
        var level = minecraft.overworld();
        var mob = type.create(level, EntitySpawnReason.COMMAND);
        mob.snapTo(x, y, z, 90, 0);
        level.addFreshEntity(mob);
        return mob;
    }

    public static <T extends Entity> T first(MinecraftServer minecraft, EntityType<T> type)
    {
        var found = minecraft.overworld().getEntities(type, Entity::isAlive);
        if (found.isEmpty())
            throw new AssertionError("Expected a living " + type);
        return found.getFirst();
    }

    public static void useOn(ServerPlayer player, BlockPos pos)
    {
        var hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        player.gameMode.useItemOn(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    /**
     * Sets a private int field, for skipping a mob's cooldowns or timers.
     */
    public static void setIntField(Object target, Class<?> owner, String name, int value)
    {
        try
        {
            var field = owner.getDeclaredField(name);
            field.setAccessible(true);
            field.setInt(target, value);
        }
        catch (ReflectiveOperationException e)
        {
            throw new AssertionError(e);
        }
    }

    // Input and screens

    public static void resize(ClientGameTestContext context, int width, int height, int scale)
    {
        context.getInput().resizeWindow(width, height);
        context.runOnClient(minecraft ->
        {
            minecraft.options.guiScale().set(scale);
            minecraft.resizeGui();
        });
        context.waitTicks(4);
    }

    public static void hover(ClientGameTestContext context, int[] guiPosition)
    {
        double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
        context.getInput().setCursorPos(guiPosition[0] * scale, guiPosition[1] * scale);
        context.waitTicks(3);
    }

    public static void click(ClientGameTestContext context, int[] guiPosition)
    {
        click(context, guiPosition[0], guiPosition[1], 2);
    }

    /**
     * Left clicks at a position in GUI units, then waits for the screen to react.
     */
    public static void click(ClientGameTestContext context, float x, float y, int afterTicks)
    {
        double scale = context.computeOnClient(minecraft -> minecraft.getWindow().getGuiScale());
        context.getInput().setCursorPos(x * scale, y * scale);
        context.waitTicks(2);
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
        context.waitTicks(afterTicks);
    }

    /**
     * The client settings a test may change and must hand back, since every test shares one client.
     */
    public record ClientSettings(net.minecraft.client.CameraType camera, boolean hudHidden, int width, int height, int guiScale)
    {
        /** Only the camera and the HUD, for a test that leaves the window as it found it. */
        public ClientSettings(net.minecraft.client.CameraType camera, boolean hudHidden)
        {
            this(camera, hudHidden, 0, 0, 0);
        }
    }

    /** Every setting a test may change, the window's size and GUI scale included. */
    public static ClientSettings saveClient(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft -> new ClientSettings(minecraft.options.getCameraType(), minecraft.gui.hud.isHidden(),
                minecraft.getWindow().getScreenWidth(), minecraft.getWindow().getScreenHeight(), minecraft.options.guiScale().get()));
    }

    /**
     * Puts the settings back and lets the game run again, whether the test passed or not.
     */
    public static void restoreClient(ClientGameTestContext context, TestServerContext server, ClientSettings saved)
    {
        server.runCommand("tick unfreeze");
        context.runOnClient(minecraft ->
        {
            minecraft.options.setCameraType(saved.camera());
            if (minecraft.gui.hud.isHidden() != saved.hudHidden())
                minecraft.gui.hud.toggle();
        });
        if (saved.width() > 0)
            resize(context, saved.width(), saved.height(), saved.guiScale());
    }

    /** What the player's config pins, for a test that pins or unpins to hand back. */
    public record Pins(String page, String litany, String guide, String pattern)
    {
    }

    public static Pins savePins(ClientGameTestContext context)
    {
        return context.computeOnClient(minecraft ->
        {
            var config = VoidHeartConfig.HANDLER.instance();
            return new Pins(config.researchPinnedPage, config.researchPinnedLitany, config.researchPinnedGuide, config.researchPinnedPattern);
        });
    }

    public static void restorePins(ClientGameTestContext context, Pins saved)
    {
        context.runOnClient(minecraft ->
        {
            // Unpinning first forgets the card last drawn
            PinnedPage.unpin();
            var config = VoidHeartConfig.HANDLER.instance();
            config.researchPinnedPage = saved.page();
            config.researchPinnedLitany = saved.litany();
            config.researchPinnedGuide = saved.guide();
            config.researchPinnedPattern = saved.pattern();
            VoidHeartConfig.HANDLER.save();
        });
    }

    public static void rightClick(ClientGameTestContext context)
    {
        context.getInput().pressMouse(InputConstants.MOUSE_BUTTON_RIGHT);
        context.waitTicks(5);
    }

    /**
     * Clicks an entity by hand from so far off a point of it, once the client says that is what the player aims at.
     */
    public static void clickOn(ClientGameTestContext context, TestServerContext server, Function<MinecraftServer, Vec3> at, Vec3 off, int settleTicks, int button, String what, Predicate<Entity> which)
    {
        var point = server.computeOnServer(at::apply);
        aimFrom(context, server, point.x + off.x, point.y + off.y - EYE_HEIGHT, point.z + off.z, point.x, point.y, point.z, settleTicks);
        String aimed = "";
        for (int tick = 0; tick < 40; tick++)
        {
            aimed = context.computeOnClient(minecraft -> minecraft.hitResult instanceof EntityHitResult hit ? which.test(hit.getEntity()) ? "" : hit.getEntity().toString()
                    : minecraft.hitResult == null ? "nothing" : minecraft.hitResult.getType() + " at " + minecraft.hitResult.getLocation());
            if (aimed.isEmpty())
                break;
            context.waitTick();
        }
        expect(aimed.isEmpty(), "the player aims at " + aimed + ", not at " + what + " at " + point);
        context.getInput().pressMouse(button);
        context.waitTicks(5);
    }

    /**
     * The action bar message showing, or an empty string.
     */
    public static String overlay(ClientGameTestContext context)
    {
        return context.computeOnClient(GameTestKit::overlay);
    }

    /**
     * The action bar message showing, or an empty string, read on the client thread.
     */
    public static String overlay(Minecraft minecraft)
    {
        try
        {
            var field = Hud.class.getDeclaredField("overlayMessageString");
            field.setAccessible(true);
            var message = (Component) field.get(minecraft.gui.hud);
            return message == null ? "" : message.getString();
        }
        catch (ReflectiveOperationException e)
        {
            throw new AssertionError(e);
        }
    }

    // Mod state

    /**
     * Feeds the deeper rites of an altar: a full Ravenous Storage of each aspect west of it, out of the pillars' way, and a relay between them and the
     * altar. Relays link on their own within a couple of seconds.
     */
    public static void essenceForAltar(ServerLevel level, BlockPos altar, EssenceType... aspects)
    {
        level.setBlockAndUpdate(altar.offset(-5, 0, 0), VoidHeartBlocks.RAVENOUS_RELAY.defaultBlockState());
        for (int index = 0; index < aspects.length; index++)
        {
            var stored = new EssenceStorage(aspects[index], RavenousStorageTile.CAPACITY);
            stored.fill(aspects[index], RavenousStorageTile.CAPACITY);
            var stack = new ItemStack(VoidHeartBlocks.RAVENOUS_STORAGE);
            stack.set(VoidHeartDataComponents.ESSENCE_STORAGE, stored);
            var pos = altar.offset(-7, 0, 2 * index - (aspects.length - 1));
            level.setBlockAndUpdate(pos, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState());
            VoidHeartBlocks.RAVENOUS_STORAGE.setPlacedBy(level, pos, VoidHeartBlocks.RAVENOUS_STORAGE.defaultBlockState(), null, stack);
        }
    }

    public static PlayerKnowledge knowledge(MinecraftServer minecraft)
    {
        return Knowledge.of(minecraft, player(minecraft).getUUID());
    }

    public static boolean advanced(MinecraftServer minecraft, String advancement)
    {
        var holder = minecraft.getAdvancements().get(id(advancement));
        return holder != null && player(minecraft).getAdvancements().getOrStartProgress(holder).isDone();
    }

    public static boolean discovered(MinecraftServer minecraft, String what)
    {
        return knowledge(minecraft).getDiscovered().contains(id(what));
    }

    public static void expectRunning(TestServerContext server, CurseKind expected, String what)
    {
        var actual = server.computeOnServer(minecraft -> Curses.running(player(minecraft)));
        if (actual != expected)
            throw new AssertionError("Expected " + what + ", the server runs " + actual);
    }

    /**
     * The district of a theme closest to the middle of the Daedalus.
     */
    public static DistrictPos closestDistrict(DaedalusTheme theme)
    {
        for (int radius = 0; radius < 64; radius++)
        {
            for (int z = -radius; z <= radius; z++)
            {
                for (int x = -radius; x <= radius; x++)
                {
                    if (Math.max(Math.abs(x), Math.abs(z)) == radius && DaedalusTheme.at(new DistrictPos(x, z)) == theme)
                        return new DistrictPos(x, z);
                }
            }
        }
        throw new AssertionError("No district of " + theme);
    }

    /**
     * @return how many of the item the covenant's ledger counts under the member for that kind of move, across every period
     */
    public static long logged(MinecraftServer minecraft, java.util.UUID covenant, java.util.UUID member,
                              net.voxelindustry.voidheart.common.content.hoard.HoardLedger.Kind kind, net.minecraft.world.item.Item item)
    {
        return net.voxelindustry.voidheart.common.content.hoard.HoardLogs.get(minecraft).of(covenant)
                .map(ledger -> ledger.page(null, Integer.MAX_VALUE).stream()
                        .filter(event -> event.member().equals(member))
                        .flatMap(event -> event.lines().stream())
                        .filter(line -> line.kind() == kind && line.subject().left().filter(variant -> variant.getItem() == item).isPresent())
                        .mapToLong(line -> line.count()).sum())
                .orElse(0L);
    }

    /** The mod's own frame forms, leaving out those the test addon, loaded in every game test, registers. */
    public static net.voxelindustry.voidheart.common.content.abomination.FrameForm[] ownForms()
    {
        return java.util.Arrays.stream(net.voxelindustry.voidheart.common.content.abomination.FrameForm.values()).filter(form -> form.kind() != null)
                .toArray(net.voxelindustry.voidheart.common.content.abomination.FrameForm[]::new);
    }
}
