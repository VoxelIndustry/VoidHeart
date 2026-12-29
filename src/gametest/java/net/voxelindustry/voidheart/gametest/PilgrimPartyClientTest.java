package net.voxelindustry.voidheart.gametest;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.client.CameraType;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.AABB;
import net.voxelindustry.voidheart.common.content.shores.ShoresContent;
import net.voxelindustry.voidheart.common.content.shores.pilgrim.*;
import net.voxelindustry.voidheart.common.world.shores.ShoresCitadel;
import net.voxelindustry.voidheart.common.world.shores.ShoresPilgrim;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;

import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.IntStream;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * Each pilgrim against whoever keeps to its side, whom it drives off with a move of its own, and against three at once, of whom it aims at two. One saved
 * when it was weaker comes back as strong as it is now, as hurt as it was.
 */
public class PilgrimPartyClientTest implements FabricClientGameTest
{
    private static final int    CHUNK_TIMEOUT_TICKS = 1200;
    private static final int    RAISE_WAIT_TICKS    = 400;
    private static final int    SETTLE_TICKS        = 20;
    private static final double SIDE                = 2.2;
    /** Long enough to linger at its side, and for it to finish what it was at. */
    private static final int    DRIVEN_TICKS        = PilgrimRunes.LINGERS + 200;
    /** How far down the hall the three stand, and how far apart. */
    private static final double DOWN                = 12;
    private static final double APART               = 7;
    private static int          mates;

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            var saved = saveClient(context);
            try
            {
                server.runCommand("voidheart shores weep calm 600");
                server.runCommand("voidheart shores tide low");
                world.getConnection().waitForChunksRender();
                server.runCommand("gamemode creative @a");
                server.runCommand("execute as @a run voidheart shores pilgrim seen precentor");
                hideGui(context, true);
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.THIRD_PERSON_BACK));
                var plan = ShoresPlan.of(server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed()));
                for (var kind : ShoresPilgrim.values())
                {
                    if (PilgrimHalls.type(kind) == null)
                        continue;
                    int dominion = IntStream.range(0, VoidShores.DOMINIONS).filter(at -> plan.pilgrim(at) == kind).findFirst().orElseThrow();
                    var citadel = plan.citadel(dominion);
                    server.runCommand("execute as @a run voidheart shores pilgrim " + dominion);
                    context.waitTicks(SETTLE_TICKS);
                    world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                    waitFor(context, server, RAISE_WAIT_TICKS, kind + " should hang in its hall", minecraft -> pilgrim(minecraft, citadel) != null);
                    server.runCommand("effect give @a minecraft:resistance 1000 4 true");
                    server.runCommand("effect give @a minecraft:saturation 1000 0 true");
                    rebuilt(server, citadel, kind);
                    side(context, server, citadel, kind);
                    party(context, server, citadel, kind);
                    server.runCommand("gamemode creative @a");
                    server.runOnServer(minecraft -> pilgrim(minecraft, citadel).layOut(VoidShores.level(minecraft)));
                }
            }
            finally
            {
                restoreClient(context, server, saved);
            }
        }
    }

    /** One saved with the health it once had loads with what it has now, keeping its share. */
    private static void rebuilt(TestServerContext server, ShoresCitadel citadel, ShoresPilgrim kind)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            var type = PilgrimHalls.type(kind);
            var old = type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            double now = kind == ShoresPilgrim.PRECENTOR ? Precentor.HEALTH : Pilgrim.HEALTH;
            expect(old.getMaxHealth() == now, kind + " should have " + now + " health, it has " + old.getMaxHealth());
            old.getAttribute(Attributes.MAX_HEALTH).setBaseValue(660);
            old.setHealth(165);
            loads(level, kind, old, true, now, now / 4);
            // Never fought, it was saved with its health alone, its max health left out
            var unfought = type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            unfought.setHealth(660);
            loads(level, kind, unfought, true, now, now);
            // Saved as it is now, it keeps the health it has
            var hurt = type.create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
            hurt.setHealth(660);
            loads(level, kind, hurt, false, now, 660);
        });
    }

    /** Saves a pilgrim, as before they were strengthened or as now, and checks the health it loads with. */
    private static void loads(ServerLevel level, ShoresPilgrim kind, Pilgrim saved, boolean before, double max, double health)
    {
        var output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        saved.saveWithoutId(output);
        var tag = output.buildResult();
        if (before)
            tag.remove("stood_at");
        var attributes = tag.getListOrEmpty("attributes");
        if (before && saved.getAttribute(Attributes.MAX_HEALTH).getBaseValue() == max)
            attributes.removeIf(each -> each.asCompound().flatMap(one -> one.getString("id")).orElse("").equals("minecraft:max_health"));
        var loaded = PilgrimHalls.type(kind).create(level, net.minecraft.world.entity.EntitySpawnReason.COMMAND);
        loaded.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        expect(loaded.getMaxHealth() == max && Math.abs(loaded.getHealth() - health) < 1,
                kind + " should load with " + health + " of " + max + ", it has " + loaded.getHealth() + " of " + loaded.getMaxHealth());
    }

    /** A player who stays at its side is driven off by its own move for it. */
    private static void side(ClientGameTestContext context, TestServerContext server, ShoresCitadel citadel, ShoresPilgrim kind)
    {
        byte close = close(kind);
        server.runOnServer(minecraft ->
        {
            player(minecraft).setGameMode(GameType.SURVIVAL);
            beside(minecraft, citadel);
            pilgrim(minecraft, citadel).wake(VoidShores.level(minecraft));
        });
        Predicate<MinecraftServer> staying = minecraft ->
        {
            beside(minecraft, citadel);
            return true;
        };
        waitFor(context, server, DRIVEN_TICKS, kind + " should drive off a player who keeps to its side", minecraft ->
                staying.test(minecraft) && pilgrim(minecraft, citadel).move() == close);
        // Its move at its height, seen over the player's shoulder
        for (int tick = 0; tick < Pilgrim.TELEGRAPH + 9; tick++)
        {
            server.runOnServer(staying::test);
            context.waitTick();
        }
        context.takeScreenshot("pilgrim-side-" + kind.name().toLowerCase(java.util.Locale.ROOT));
        // Nobody at its side any more, and it goes back to its pattern
        waitFor(context, server, DRIVEN_TICKS, kind + " should be done driving off", minecraft ->
                staying.test(minecraft) && pilgrim(minecraft, citadel).move() != close);
    }

    /** With three in its hall, its move finds two of them. */
    private static void party(ClientGameTestContext context, TestServerContext server, ShoresCitadel citadel, ShoresPilgrim kind)
    {
        byte move = switch (kind)
        {
            case WEEPER -> Weeper.WEEP;
            case FERRYMAN -> Ferryman.CURRENT;
            case TALLYMAN -> Tallyman.MARK;
            case ALMONER -> Almoner.FLING;
            case PRECENTOR -> PrecentorPattern.encode(PrecentorPattern.Echo.WEEP, null);
            default -> Pilgrim.RESTING;
        };
        if (move == Pilgrim.RESTING && kind != ShoresPilgrim.LAMPLIGHTER)
            return;
        server.runOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            var pilgrim = pilgrim(minecraft, citadel);
            pilgrim.layOut(level);
            clear(level, citadel);
            double floor = citadel.hall()[1];
            place(player(minecraft), citadel, 0, floor);
            for (int side : new int[] { -1, 1 })
            {
                var id = UUID.nameUUIDFromBytes(("pilgrim-party-mate-" + ++mates).getBytes());
                var mate = FakePlayer.get(level, new GameProfile(id, "pilgrimmate" + mates));
                mate.setGameMode(GameType.SURVIVAL);
                place(mate, citadel, side * APART, floor);
                level.addFreshEntity(mate);
            }
            pilgrim.wake(level);
        });
        waitFor(context, server, SETTLE_TICKS, "Three should fight in the hall of the " + kind, minecraft -> VoidShores.level(minecraft).players().size() == 3);
        if (kind != ShoresPilgrim.LAMPLIGHTER && kind != ShoresPilgrim.TALLYMAN)
            server.runOnServer(minecraft ->
            {
                clear(VoidShores.level(minecraft), citadel);
                if (pilgrim(minecraft, citadel) instanceof Precentor precentor)
                    precentor.echo(PrecentorPattern.Echo.WEEP, null, player(minecraft));
                else
                    pilgrim(minecraft, citadel).startMove(move, player(minecraft));
            });
        int[] found = { 0 };
        waitFor(context, server, 400, () -> kind + " should aim at two of three, it found " + found[0], minecraft ->
        {
            place(player(minecraft), citadel, 0, citadel.hall()[1]);
            found[0] = Math.max(found[0], aimedAt(minecraft, citadel, kind));
            return found[0] >= 2;
        });
        context.waitTicks(4);
        context.takeScreenshot("pilgrim-party-" + kind.name().toLowerCase(java.util.Locale.ROOT));
        server.runOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            for (var player : List.copyOf(level.players()))
                if (player instanceof FakePlayer)
                    minecraft.schedule(new net.minecraft.server.TickTask(0, player::discard));
        });
        context.waitTicks(3);
    }

    /** How many of those in its hall its move found. */
    private static int aimedAt(MinecraftServer minecraft, ShoresCitadel citadel, ShoresPilgrim kind)
    {
        var level = VoidShores.level(minecraft);
        var pilgrim = pilgrim(minecraft, citadel);
        return switch (kind)
        {
            case WEEPER, PRECENTOR -> under(level, citadel, WeeperTear.class);
            case ALMONER -> under(level, citadel, BitingCoin.class);
            case FERRYMAN -> level.getEntitiesOfClass(FerrymanCurrent.class, hall(citadel)).size();
            case TALLYMAN -> (int) level.players().stream().filter(player -> ((Tallyman) pilgrim).markOn(player) != null).count();
            case LAMPLIGHTER -> (int) ((Lamplighter) pilgrim).lamps().stream().filter(lamp ->
            {
                var state = level.getBlockState(new net.minecraft.core.BlockPos(lamp[0], lamp[1], lamp[2]));
                return state.is(ShoresContent.NAVE_LAMP) && state.getValue(NaveLampBlock.FLAME) == LamplighterPattern.GUTTERING;
            }).count();
            default -> 0;
        };
    }

    /** How many in the hall have one of these laid right under them. */
    private static int under(ServerLevel level, ShoresCitadel citadel, Class<? extends Entity> type)
    {
        var laid = level.getEntitiesOfClass(type, hall(citadel));
        return (int) level.players().stream().filter(player -> laid.stream().anyMatch(each -> Math.hypot(each.getX() - player.getX(), each.getZ() - player.getZ()) < 0.75))
                .count();
    }

    private static void clear(ServerLevel level, ShoresCitadel citadel)
    {
        for (var type : List.of(WeeperTear.class, BitingCoin.class, FerrymanCurrent.class))
            level.getEntitiesOfClass(type, hall(citadel)).forEach(Entity::discard);
    }

    private static AABB hall(ShoresCitadel citadel)
    {
        int[] hall = citadel.hall();
        return new AABB(hall[0], hall[1] - 1, hall[2], hall[3] + 1, hall[4] + 1, hall[5] + 1);
    }

    private static byte close(ShoresPilgrim kind)
    {
        return switch (kind)
        {
            case WEEPER -> Weeper.POUR;
            case FERRYMAN -> Ferryman.SWEEP;
            case LAMPLIGHTER -> Lamplighter.CLUTCH;
            case TALLYMAN -> Tallyman.STROKE;
            case ALMONER -> Almoner.SCATTER;
            case THURIFER -> Thurifer.PEAL;
            default -> PrecentorPattern.encode(PrecentorPattern.Echo.OAR, null);
        };
    }

    private static Pilgrim pilgrim(MinecraftServer minecraft, ShoresCitadel citadel)
    {
        return PilgrimHalls.find(VoidShores.level(minecraft), citadel, null);
    }

    private static void beside(MinecraftServer minecraft, ShoresCitadel citadel)
    {
        var player = player(minecraft);
        var pilgrim = pilgrim(minecraft, citadel);
        heal(minecraft);
        double x = pilgrim.getX(), z = pilgrim.getZ() + SIDE;
        double top = HymnRing.floorTop(VoidShores.level(minecraft), x, pilgrim.getY() + 0.5, z);
        if (Double.isNaN(top) || player.position().distanceTo(new net.minecraft.world.phys.Vec3(x, top, z)) < 0.3)
            return;
        player.teleportTo(VoidShores.level(minecraft), x, top, z, java.util.Set.of(), 180, 15, false);
    }

    private static void place(net.minecraft.server.level.ServerPlayer player, ShoresCitadel citadel, double aside, double floor)
    {
        var throne = citadel.stations().getFirst();
        double x = throne[0] + 0.5 + aside, z = throne[2] + DOWN + 0.5;
        if (player instanceof FakePlayer)
            player.snapTo(x, floor, z, 180, 0);
        else if (Math.hypot(player.getX() - x, player.getZ() - z) > 0.3)
            player.teleportTo(player.level(), x, floor, z, java.util.Set.of(), 180, 5, false);
    }
}
