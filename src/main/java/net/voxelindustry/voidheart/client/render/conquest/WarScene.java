package net.voxelindustry.voidheart.client.render.conquest;

import net.minecraft.client.renderer.texture.DynamicTexture;
import net.voxelindustry.voidheart.common.content.conquest.haul.Haul;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulFold;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulSight;
import net.voxelindustry.voidheart.common.content.conquest.war.Aid;
import net.voxelindustry.voidheart.common.content.conquest.war.Chronicle;
import net.voxelindustry.voidheart.common.content.conquest.war.Storm;
import net.voxelindustry.voidheart.common.content.conquest.war.WarSight;
import net.voxelindustry.voidheart.common.content.conquest.world.WorldPlan;
import org.jspecify.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.ObjIntConsumer;
import net.voxelindustry.voidheart.common.content.conquest.haul.HaulClock;

/** One war as a table shows it: the last the server told, eased from what it told before. */
final class WarScene implements AutoCloseable
{
    private static final float STEEPS_A_TICK  = 0.01F;
    private static final float HELD_TICKS     = 30;
    private static final float SCOUTED_TICKS  = 40;
    private static final float FOUGHT_TICKS   = 10;
    private static final float STORM_TICKS    = 25;
    private static final int   CHAIN_STEPS    = 65_536;
    private static final float TICKS_A_SECOND = 20;

    final long      war;
    final WarGround ground;
    final WarTroops troops = new WarTroops();
    final Morning   morning = new Morning();
    /** Only heard while somebody leans over it. */
    final Chronicle chronicle = new Chronicle();
    /** By territory, as the shader reads them. */
    final float[][] fields;
    /** The same for the rites poured on them: which one from 1, then its {@link RiteLook}'s growth, life and scar. */
    final float[][] rites;

    private final @Nullable Poured[]     poured;
    private final Map<Integer, RitePlot> plots = new HashMap<>();
    private       List<Integer>          kept  = List.of();

    private WarSight                 sight;
    private int                      pace;
    private boolean                  eased;
    private float                    storm;
    private float                    wasStorm;
    private @Nullable DynamicTexture chain;
    private boolean[]                chained = new boolean[0];
    private boolean                  chainMoved = true;
    private Optional<HaulSight>      haul       = Optional.empty();
    private final HaulClock          pulls      = new HaulClock();
    private @Nullable HaulBend       bend;

    /** A rite on a territory, whose clocks run on between two tellings. */
    private static final class Poured
    {
        private final Aid aid;
        private float     since;
        private float     left;
        private float     rests;
        private boolean   told;

        private Poured(Aid aid, float since)
        {
            this.aid = aid;
            this.since = since;
            this.told = since > 0;
        }
    }

    WarScene(long war, WarGround ground, WarSight sight, int pace)
    {
        this.war = war;
        this.ground = ground;
        this.fields = new float[sight.fields().size()][4];
        this.rites = new float[sight.fields().size()][4];
        this.poured = new Poured[sight.fields().size()];
        hear(sight, pace);
    }

    void hear(WarSight told, int newPace)
    {
        sight = told;
        pace = newPace;
        var joined = new boolean[told.fields().size()];
        for (int index = 0; index < joined.length; index++)
            joined[index] = told.fields().get(index).held() && told.fields().get(index).joined();
        chainMoved |= !Arrays.equals(joined, chained);
        chained = joined;
        troops.hear(told);
        for (int index = 0; index < poured.length; index++)
            hear(index, told.fields().get(index).rite().orElse(null));
    }

    private void hear(int territory, WarSight.@Nullable Rite rite)
    {
        var had = poured[territory];
        if (rite == null)
        {
            poured[territory] = null;
            return;
        }
        // One cast before anybody looked isn't played over
        if (had == null || had.aid != rite.aid() || rite.rests() > had.rests + Math.max(2, pace))
            had = poured[territory] = new Poured(rite.aid(), eased ? 0 : RiteLook.LONG_AGO);
        had.left = rite.left();
        had.rests = rite.rests();
    }

    /** Passes on each rite nobody was told of yet, with the territory it was poured on. */
    void eachPoured(ObjIntConsumer<Aid> each)
    {
        for (int index = 0; index < poured.length; index++)
            if (poured[index] != null && !poured[index].told)
            {
                poured[index].told = true;
                each.accept(poured[index].aid, index);
            }
    }

    @Nullable RiteLook look(int territory, float partial)
    {
        var rite = poured[territory];
        if (rite == null)
            return null;
        float passed = partial / TICKS_A_SECOND;
        return RiteLook.of(rite.aid, rite.since + passed, rite.left - passed * pace, rite.rests - passed * pace);
    }

    /** Whether nobody can move in a territory, once what was poured on it has spread. */
    boolean still(int territory)
    {
        var rite = territory < 0 ? null : poured[territory];
        return rite != null && rite.aid == Aid.STILLNESS && rite.left > 0 && rite.since > RiteLook.FALLS;
    }

    RitePlot plot(int territory)
    {
        return plots.computeIfAbsent(territory, at -> new RitePlot(ground.land(), at));
    }

    /** What is kept for each rite, or nothing for whoever may not cast them. */
    List<Integer> kept()
    {
        return kept;
    }

    void keep(List<Integer> told)
    {
        kept = told;
    }

    Optional<HaulSight> haul()
    {
        return haul;
    }

    void hearHaul(Optional<HaulSight> told)
    {
        haul = told;
        pulls.hear(told.map(HaulSight::pulled).orElse(Haul.NOT_BEGUN), pace);
    }

    boolean pulled()
    {
        return pulls.begun();
    }

    double pulledFor()
    {
        return pulls.now();
    }

    /** What its chains were just heard to do, or null. */
    HaulFold.@Nullable Cue cue()
    {
        return pulls.begun() ? HaulFold.cue(pulls.was(), pulls.now()) : null;
    }

    /** Whether the land has given in and there is none left to draw. */
    boolean gone()
    {
        return HaulFold.given(pulls.now()) >= 1;
    }

    /** How it lies as its chains pull it in, or null before they are thrown. */
    @Nullable HaulPose pose(float partial)
    {
        if (!pulls.begun() || ground.land() == null)
            return null;
        if (bend == null)
            bend = new HaulBend(ground.land().plan);
        return HaulPose.of(bend, pulls.at(partial));
    }

    WarSight sight()
    {
        return sight;
    }

    int pace()
    {
        return pace;
    }

    void tick()
    {
        pulls.tick(haul.filter(told -> told.stage() == HaulSight.Stage.SNAGGED).isPresent(), pace);
        for (int index = 0; index < fields.length; index++)
        {
            var field = sight.fields().get(index);
            var shown = fields[index];
            // What went on before anybody looked isn't played over
            shown[0] = eased ? toward(shown[0], field.steeped(), STEEPS_A_TICK * Math.max(1, pace / 10F)) : field.steeped();
            shown[1] = toward(shown[1], field.held(), HELD_TICKS);
            shown[2] = toward(shown[2], field.seen(), SCOUTED_TICKS);
            shown[3] = toward(shown[3], field.fought(), FOUGHT_TICKS);
        }
        wasStorm = storm;
        storm = toward(storm, sight.storm() != Storm.NONE, STORM_TICKS);
        boolean shown = eased;
        eased = true;
        for (var rite : poured)
        {
            if (rite == null)
                continue;
            rite.since += 1 / TICKS_A_SECOND;
            rite.left = Math.max(0, rite.left - pace / TICKS_A_SECOND);
            rite.rests = Math.max(0, rite.rests - pace / TICKS_A_SECOND);
        }
        var land = ground.land();
        if (land != null)
            troops.tick(land, sight, pace, this::still);
        var champion = troops.champion();
        morning.tick(champion == null ? null : new float[] { champion.x, champion.y, champion.z },
                sight.hosts().stream().anyMatch(host -> host.champion() && !host.marching()), shown && land != null);
    }

    /** How plainly the landing's edge warns of what is coming for it. */
    float storm(float partial)
    {
        return wasStorm + (storm - wasStorm) * partial;
    }

    void ease(float partial)
    {
        for (int index = 0; index < rites.length; index++)
        {
            var look = look(index, partial);
            rites[index] = look == null ? new float[4] : new float[] { look.aid().ordinal() + 1, look.grown(), look.live(), look.scar() };
        }
    }

    private float toward(float from, boolean to, float ticks)
    {
        return eased ? toward(from, to ? 1 : 0, 1 / ticks) : to ? 1 : 0;
    }

    private static float toward(float from, float to, float step)
    {
        return from < to ? Math.min(to, from + step) : Math.max(to, from - step);
    }

    DynamicTexture chain()
    {
        return chain;
    }

    /** No render pass may be open. */
    void upload()
    {
        ground.upload();
        if (haul.isPresent())
            ground.uploadRoots();
        var land = ground.land();
        if (land == null || !chainMoved)
            return;
        chainMoved = false;
        if (chain == null)
            chain = new DynamicTexture(() -> "Conquest chain", land.span, land.span, true);
        var pixels = chain.getPixels();
        for (int z = 0; z < land.span; z++)
            for (int x = 0; x < land.span; x++)
                pixels.setPixel(x, z, 0xFF000000);
        thread(land.plan, land.roads, (x, z, along) ->
        {
            int far = Math.round(along) % CHAIN_STEPS;
            pixels.setPixel(x, z, 0xFF00FF00 | (far & 0xFF) << 16 | far >> 8);
        });
        chain.upload();
    }

    private interface Link
    {
        void at(int x, int z, float along);
    }

    /** Runs the chain out from the landing along the roads, each territory on it linked to the one it is reached from. */
    private void thread(WorldPlan plan, Roads roads, Link link)
    {
        if (!chained[plan.landing()])
            return;
        var reached = new float[plan.size()];
        Arrays.fill(reached, -1);
        reached[plan.landing()] = 0;
        var open = new ArrayDeque<Integer>();
        open.add(plan.landing());
        while (!open.isEmpty())
        {
            int from = open.poll();
            for (int to : plan.territory(from).neighbours())
            {
                if (!chained[to] || reached[to] >= 0)
                    continue;
                var road = roads.between(from, to);
                for (float walked = 0; walked <= road.length(); walked += 0.4F)
                {
                    var spot = road.at(walked);
                    link.at((int) spot[0], (int) spot[1], reached[from] + walked);
                }
                reached[to] = reached[from] + road.length();
                open.add(to);
            }
        }
    }

    @Override
    public void close()
    {
        if (chain != null)
            chain.close();
        chain = null;
    }
}
