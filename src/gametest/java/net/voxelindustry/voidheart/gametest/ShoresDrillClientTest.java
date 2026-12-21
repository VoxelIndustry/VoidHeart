package net.voxelindustry.voidheart.gametest;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.client.CameraType;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEventListener;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.voxelindustry.voidheart.common.content.shores.army.ArmyMob;
import net.voxelindustry.voidheart.common.content.shores.army.MusterStirring;
import net.voxelindustry.voidheart.common.content.shores.army.Novice;
import net.voxelindustry.voidheart.common.content.shores.army.Taken;
import net.voxelindustry.voidheart.common.setup.VoidHeartSounds;
import net.voxelindustry.voidheart.common.world.shores.MusterDrill;
import net.voxelindustry.voidheart.common.world.shores.ShoresArmy;
import net.voxelindustry.voidheart.common.world.shores.ShoresMuster;
import net.voxelindustry.voidheart.common.world.shores.ShoresPlan;
import net.voxelindustry.voidheart.common.world.shores.VoidShores;
import org.jspecify.annotations.Nullable;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import static net.voxelindustry.voidheart.gametest.GameTestKit.*;

/**
 * A muster astir while someone unseen stands in it: its yard's companies drill on the drums' call, pacing forward off their posts, turning about, pacing
 * back, turning again and presenting arms, then stand at ease on their posts; a Novice stokes a kiln, the fire flaring out of its mouth; a carrier takes up
 * its burden at its barrack and walks it to its kiln, setting it down there; and the drums, the companies' stamps, the kiln's roar and a pen's murmur are
 * heard. Takes pictures of the company paced forward, turned about and presenting arms, the stoker at its kiln and the carrier laden.
 */
public class ShoresDrillClientTest implements FabricClientGameTest
{
    private static final int DOMINION            = 2;
    private static final int CHUNK_TIMEOUT_TICKS = 1200;
    private static final int SETTLE_TICKS        = 20;
    /** How many of a company's fifteen must keep step for the drill to count as kept. */
    private static final int KEEPING_STEP        = 11;
    private static final double AT_SPOT          = 0.8;
    /** How far before the company, and to its side, the camera stands, and how near the carrier it follows. */
    private static final double FRONT            = 12.5;
    private static final int STOKE_TICKS         = 200;
    private static final int CARRY_TICKS         = 2400;
    private static final int FOLLOW_EVERY        = 20;
    private static final double FOLLOW_OFF       = 7;
    private static final int SOUND_TICKS         = 400;

    private static final Set<Identifier> HEARD = ConcurrentHashMap.newKeySet();

    @Override
    public void runTest(ClientGameTestContext context)
    {
        try (var world = context.worldBuilder().create())
        {
            var server = world.getServer();
            server.runCommand("voidheart shores weep calm 600");
            server.runCommand("voidheart shores muster drill calm 60");
            world.getConnection().waitForChunksRender();
            var saved = saveClient(context);
            HEARD.clear();
            SoundEventListener listener = (SoundInstance sound, WeighedSoundEvents events, float range) -> HEARD.add(sound.getIdentifier());
            context.runOnClient(minecraft -> minecraft.getSoundManager().addListener(listener));
            try
            {
                context.runOnClient(minecraft -> minecraft.options.setCameraType(CameraType.FIRST_PERSON));
                server.runCommand("gamemode spectator @a");
                server.runCommand("execute as @a run voidheart shores army " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runCommand("execute as @a run voidheart shores fret stop");
                server.runCommand("voidheart shores tide low");
                server.runCommand("voidheart curse stop @a");
                hideGui(context, true);
                // Unseen but near, so the camp stays awake and nobody turns on the player
                server.runCommand("gamemode survival @a");
                server.runCommand("voidheart corruption set 0 @a");
                server.runCommand("effect give @a minecraft:invisibility 1000 0 true");
                server.runCommand("effect give @a minecraft:resistance 1000 4 true");

                long seed = server.computeOnServer(minecraft -> VoidShores.level(minecraft).getSeed());
                var plan = ShoresPlan.of(seed);
                var muster = plan.muster(DOMINION);
                var army = plan.army(DOMINION);
                var yard = muster.terraces().getLast();
                var company = army.posts().stream().filter(post -> post.kind() == ShoresArmy.Kind.YARD && post.x() > muster.axis()).toList();
                int middleX = (company.stream().mapToInt(ShoresArmy.Post::x).min().orElseThrow() + company.stream().mapToInt(ShoresArmy.Post::x).max().orElseThrow()) / 2;
                int middleZ = (company.stream().mapToInt(ShoresArmy.Post::z).min().orElseThrow() + company.stream().mapToInt(ShoresArmy.Post::z).max().orElseThrow()) / 2;

                // Before the drill, every one of the company knows it drills and stands at ease on its post
                frame(context, world, server, middleX - 3.5, yard.level(), middleZ - FRONT, middleX + 0.5, yard.level() + 1.2, middleZ + 0.5);
                server.runOnServer(minecraft ->
                {
                    for (var post : company)
                    {
                        var taken = takenOf(minecraft, post);
                        expect(taken != null, "A Taken should stand at its post " + post);
                        expect(taken.chore() == ArmyMob.Chore.DRILL, "A Taken of the yard's company should drill, not " + taken.chore());
                    }
                });
                expectNoDrums("before the drill");

                // The drums call the drill: paced forward off their posts, halted
                server.runCommand("execute as @a run voidheart shores muster drill " + DOMINION);
                waitForAge(context, server, MusterDrill.HALT + 6);
                server.runOnServer(minecraft -> keepStep(minecraft, company, MusterDrill.PACES, false, "paced forward"));
                context.takeScreenshot("shores-drill-forward");

                // Turned about, facing the sea
                waitForAge(context, server, MusterDrill.BACK - 2);
                server.runOnServer(minecraft -> keepStep(minecraft, company, MusterDrill.PACES, true, "turned about"));
                context.takeScreenshot("shores-drill-about");

                // Back on their posts, presenting arms, from close beside the front rank
                waitForAge(context, server, MusterDrill.PRESENT + 30);
                server.runOnServer(minecraft ->
                {
                    keepStep(minecraft, company, 0, false, "presenting");
                    long presenting = company.stream().map(post -> takenOf(minecraft, post)).filter(taken -> taken != null && taken.bearing() == ArmyMob.PRESENTING).count();
                    expect(presenting >= KEEPING_STEP, "The company should present arms, only " + presenting + " do");
                });
                context.takeScreenshot("shores-drill-present");
                var front = company.stream().min(Comparator.comparingInt(ShoresArmy.Post::z)).orElseThrow();
                frame(context, world, server, front.x() - 2.5, yard.level() + 0.2, front.z() - 3.5, front.x() + 0.5, yard.level() + 1.6, front.z() + 0.5);
                context.takeScreenshot("shores-drill-present-close");

                // Dismissed: at ease on their posts
                waitForAge(context, server, -1);
                context.waitTicks(SETTLE_TICKS * 2);
                server.runOnServer(minecraft ->
                {
                    keepStep(minecraft, company, 0, false, "dismissed");
                    long easy = company.stream().map(post -> takenOf(minecraft, post)).filter(taken -> taken != null && taken.bearing() == ArmyMob.AT_EASE).count();
                    expect(easy == company.size(), "The whole company should stand at ease after the drill, only " + easy + " do");
                });
                expectHeard(VoidHeartSounds.MUSTER_DRUM.location(), "the drums beating the drill");
                expectHeard(VoidHeartSounds.MUSTER_STAMP.location(), "the companies stamping");
                expectHeard(VoidHeartSounds.MUSTER_PRESENT.location(), "the companies presenting arms");

                // A Novice before the first kiln's mouth stokes it, the fire flaring out at each heave, and the kiln roars
                var stoker = army.posts().stream().filter(post -> post.kind() == ShoresArmy.Kind.STOKER).min(Comparator.comparingInt(post ->
                        Math.abs(post.z() - muster.kilns().getFirst()[2]) + Math.abs(post.x() - muster.kilns().getFirst()[0]))).orElseThrow();
                var ahead = Direction.fromYRot(stoker.yaw());
                double stokerX = stoker.x() + 0.5, stokerZ = stoker.z() + 0.5;
                frame(context, world, server, stokerX - ahead.getStepX() * 3 + ahead.getStepZ() * 3.5, stoker.y() + 1, stokerZ - ahead.getStepZ() * 3
                                                                                                                       + ahead.getStepX() * 3.5,
                        stokerX + ahead.getStepX() * 1.5, stoker.y() + 1.2, stokerZ + ahead.getStepZ() * 1.5);
                waitFor(context, server, STOKE_TICKS, "A Novice should stoke the kiln at " + stoker, minecraft ->
                {
                    var novice = noviceOf(minecraft, stoker);
                    return novice != null && novice.chore() == ArmyMob.Chore.STOKE && novice.act() == Novice.STOKING;
                });
                waitForClient(context, Novice.STOKE_EVERY * 2, "The client should see the stoker heave", minecraft ->
                        minecraft.level.getEntitiesOfClass(Novice.class, new AABB(stoker.x(), stoker.y(), stoker.z(), stoker.x() + 1, stoker.y() + 2, stoker.z() + 1).inflate(1),
                                novice -> novice.act() == Novice.STOKING && novice.tickCount % Novice.STOKE_EVERY == Novice.STOKE_FLARE + 2).size() == 1);
                context.takeScreenshot("shores-drill-stoker");
                waitForHeard(context, VoidHeartSounds.KILN_ROAR.location(), "the kiln roaring");

                // A carrier takes up its burden at its barrack, walks it to its kiln and sets it down there
                var carry = army.carries().getFirst();
                var store = carry.store();
                var kiln = new BlockPos(carry.kilnX(), carry.kilnY(), carry.kilnZ());
                int[] carrierId = new int[1];
                server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(store.x() + 0.5 - Integer.signum(store.x() - muster.axis()) * 4,
                        store.y(), store.z() + 3.5, store.x() + 0.5, store.y() + 1, store.z() + 0.5));
                context.waitTicks(SETTLE_TICKS);
                world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
                server.runOnServer(minecraft ->
                {
                    var carrier = carrierOf(minecraft, store);
                    expect(carrier != null, "A carrier should stand at its barrack door at " + store);
                    expect(carrier.chore() == ArmyMob.Chore.CARRY, "The carrier should carry, not " + carrier.chore());
                    carrierId[0] = carrier.getId();
                });
                waitFor(context, server, Taken.CARRY_PAUSE * 3, "The carrier should take up its burden and set off", minecraft ->
                {
                    var carrier = (Taken) VoidShores.level(minecraft).getEntity(carrierId[0]);
                    return carrier != null && carrier.burden() != Taken.EMPTY_HANDED && kiln.equals(carrier.post());
                });
                context.waitTicks(SETTLE_TICKS * 2);
                follow(context, server, carrierId[0]);
                context.waitTicks(SETTLE_TICKS);
                context.takeScreenshot("shores-drill-carrier");
                boolean[] setDown = new boolean[1];
                for (int waited = 0; waited < CARRY_TICKS && !setDown[0]; waited += FOLLOW_EVERY)
                {
                    context.waitTicks(FOLLOW_EVERY);
                    follow(context, server, carrierId[0]);
                    setDown[0] = server.computeOnServer(minecraft ->
                    {
                        var carrier = (Taken) VoidShores.level(minecraft).getEntity(carrierId[0]);
                        return carrier != null && carrier.burden() == Taken.EMPTY_HANDED && new BlockPos(store.x(), store.y(), store.z()).equals(carrier.post());
                    });
                }
                expect(setDown[0], "The carrier should walk its burden to its kiln at " + kiln + " and set it down, but is at "
                                   + server.computeOnServer(minecraft -> String.valueOf(VoidShores.level(minecraft).getEntity(carrierId[0]))));

                // A pen with captives in it murmurs
                server.runCommand("execute as @a run voidheart shores pen " + DOMINION);
                context.waitTicks(SETTLE_TICKS);
                waitForHeard(context, VoidHeartSounds.MUSTER_PEN.location(), "a pen murmuring");

                server.runCommand("effect clear @a");
                server.runCommand("gamemode creative @a");
            }
            finally
            {
                context.runOnClient(minecraft -> minecraft.getSoundManager().removeListener(listener));
                restoreClient(context, server, saved);
            }
        }
    }

    /** Waits until the dominion's drill has come to an age, or with -1 until it is over. */
    private static void waitForAge(ClientGameTestContext context, TestServerContext server, int age)
    {
        waitFor(context, server, MusterDrill.LENGTH + SETTLE_TICKS, () -> "The drill should come to " + age, minecraft ->
        {
            int now = MusterStirring.drillAge(VoidShores.level(minecraft), DOMINION);
            return age < 0 ? now < 0 : now >= age;
        });
    }

    /** Most of the company stands where its drill has it, so far forward of its post and turned about or not. */
    private static void keepStep(MinecraftServer minecraft, List<ShoresArmy.Post> company, int forward, boolean about, String what)
    {
        int keeping = 0;
        var wrong = new StringBuilder();
        for (var post : company)
        {
            var taken = takenOf(minecraft, post);
            if (taken == null)
                continue;
            var spot = Vec3.atBottomCenterOf(new BlockPos(post.x(), post.y(), post.z()).relative(Direction.fromYRot(post.yaw()), forward));
            float facing = post.yaw() + (about ? 180 : 0);
            boolean there = taken.position().distanceTo(spot) <= AT_SPOT;
            boolean faced = Math.abs(Mth.wrapDegrees(taken.getYRot() - facing)) < 30;
            if (there && faced)
                keeping++;
            else if (wrong.length() < 300)
                wrong.append(' ').append(post.x()).append(',').append(post.z()).append(" at ").append(taken.blockPosition().toShortString())
                        .append(" yaw ").append((int) taken.getYRot());
        }
        expect(keeping >= KEEPING_STEP, "The company should keep step " + what + ", only " + keeping + " do;" + wrong);
    }

    /** The Taken posted at a post, wherever on the yard its drill has it. */
    private static @Nullable Taken takenOf(MinecraftServer minecraft, ShoresArmy.Post post)
    {
        var at = new BlockPos(post.x(), post.y(), post.z());
        return VoidShores.level(minecraft).getEntitiesOfClass(Taken.class, new AABB(at).inflate(MusterDrill.PACES + 1.5), taken -> taken.isAlive() && at.equals(taken.post()))
                .stream().findFirst().orElse(null);
    }

    private static @Nullable Novice noviceOf(MinecraftServer minecraft, ShoresArmy.Post post)
    {
        var at = new BlockPos(post.x(), post.y(), post.z());
        return VoidShores.level(minecraft).getEntitiesOfClass(Novice.class, new AABB(at).inflate(2), novice -> novice.isAlive() && at.equals(novice.post()))
                .stream().findFirst().orElse(null);
    }

    private static @Nullable Taken carrierOf(MinecraftServer minecraft, ShoresArmy.Post store)
    {
        var at = new BlockPos(store.x(), store.y(), store.z());
        return VoidShores.level(minecraft).getEntitiesOfClass(Taken.class, new AABB(at).inflate(3), taken -> taken.isAlive() && taken.round() != null
                                                                                                            && at.equals(taken.round()[0])).stream().findFirst().orElse(null);
    }

    /** Stands the player off to the side of the carrier, looking at it, near enough to keep it awake. */
    private static void follow(ClientGameTestContext context, TestServerContext server, int carrier)
    {
        server.runOnServer(minecraft ->
        {
            var level = VoidShores.level(minecraft);
            if (!(level.getEntity(carrier) instanceof Taken taken))
                return;
            double yaw = Math.toRadians(taken.getYRot() + 60);
            double x = taken.getX() - Math.sin(yaw) * FOLLOW_OFF;
            double z = taken.getZ() + Math.cos(yaw) * FOLLOW_OFF;
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
            if (y > taken.getY() + 4)
                y = (int) Math.floor(taken.getY());
            minecraft.getCommands().performPrefixedCommand(minecraft.createCommandSourceStack(), "execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a "
                                                                                              + aimedPose(x, y, z, taken.getX(), taken.getY() + 1.2, taken.getZ()));
        });
    }

    private static void frame(ClientGameTestContext context, net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext world, TestServerContext server,
                              double feetX, double feetY, double feetZ, double x, double y, double z)
    {
        server.runCommand("execute in " + VoidShores.WORLD_KEY.identifier() + " run tp @a " + aimedPose(feetX, feetY, feetZ, x, y, z));
        context.waitTicks(SETTLE_TICKS);
        world.getConnection().waitForChunksRender(false, CHUNK_TIMEOUT_TICKS);
    }

    private static void expectNoDrums(String when)
    {
        expect(!HEARD.contains(VoidHeartSounds.MUSTER_DRUM.location()), "No drill drums should sound " + when);
    }

    private static void expectHeard(Identifier sound, String what)
    {
        expect(HEARD.contains(sound), "The client should have heard " + what + " (" + sound + ")");
    }

    private static void waitForHeard(ClientGameTestContext context, Identifier sound, String what)
    {
        for (int waited = 0; waited < SOUND_TICKS && !HEARD.contains(sound); waited += 10)
            context.waitTicks(10);
        expectHeard(sound, what);
    }
}
