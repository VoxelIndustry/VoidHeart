package net.voxelindustry.voidheart.client.render.conquest;

import net.voxelindustry.voidheart.client.render.conquest.Voxels.Stuff;
import net.voxelindustry.voidheart.common.content.conquest.world.Land;
import net.voxelindustry.voidheart.common.content.conquest.world.People;
import net.voxelindustry.voidheart.common.content.conquest.world.Site;
import net.voxelindustry.voidheart.common.content.conquest.world.Territory;

import java.util.SplittableRandom;

import static net.voxelindustry.voidheart.client.render.conquest.WarLand.shade;

/** Stands each people's towns, dens and steads on a land, clear of its roads and of the square in their middle. */
final class WarTowns
{
    private static final int WINDOW     = 0xFFC765;
    private static final int SQUARE     = 2;
    private static final int TRIES      = 60;
    private static final int FIELD_WIDE = 5;
    private static final int FIELD_DEEP = 4;
    private static final int PORTAL_WIDE = 7;

    private final WarLand land;
    private final Voxels  voxels;
    private final People  people;
    private final int     wall;
    private final int     roof;

    private SplittableRandom random = new SplittableRandom(0);
    private Territory        territory;
    private int              base;
    private float[]          portal = new float[3];

    WarTowns(WarLand land)
    {
        this.land = land;
        this.voxels = land.voxels;
        this.people = land.plan.spec().people();
        this.wall = switch (people)
        {
            case FEUDAL -> 0xD9CDB2;
            case HOLY -> 0xEDEAE2;
            case MACHINES -> 0x6C7078;
            case WILDS -> 0xA9855A;
            case GIANTS -> 0x8E8C86;
        };
        this.roof = switch (people)
        {
            case FEUDAL -> 0xA5503A;
            case HOLY -> 0xD0A545;
            case MACHINES -> 0x8A5A34;
            case WILDS -> 0x7A5738;
            case GIANTS -> 0x6F7A5C;
        };
    }

    void build(Territory territory)
    {
        this.territory = territory;
        this.random = new SplittableRandom(land.plan.spec().seed() * 31 + territory.index());
        this.base = land.top(territory.x(), territory.z());
        int room = WarLand.roomOf(territory.site());
        switch (people)
        {
            case FEUDAL, HOLY -> town(room);
            case MACHINES -> works(room);
            case WILDS -> den(room);
            case GIANTS -> stones(room);
        }
    }

    private void town(int room)
    {
        var site = territory.site();
        if (site != Site.SETTLEMENT)
            ring(room, 3, 5);
        if (site == Site.CAPITAL)
            keep(room);
        else if (site == Site.CITY)
            tower(3, 6);
        else if (people == People.HOLY)
            tower(2, 5);
        int inside = site == Site.SETTLEMENT ? room : room - 1;
        for (int house = 0; house < (site == Site.SETTLEMENT ? 7 : site == Site.CITY ? 11 : 16); house++)
            scatter(inside, 2 + random.nextInt(2), 2, this::house);
        if (site != Site.CAPITAL)
            for (int field = 0; field < 3; field++)
                scatter(room + 4, FIELD_WIDE, FIELD_DEEP, this::field);
    }

    private void works(int room)
    {
        var site = territory.site();
        if (site != Site.SETTLEMENT)
            ring(room, 2, 4);
        if (site == Site.CAPITAL)
            scatter(room - 1, 6, 5, (x, z, wide, deep) ->
            {
                voxels.box(x, base, z, wide, 4, deep, wall, Stuff.BUILT);
                voxels.box(x + 1, base + 4, z + 1, wide - 2, 3, deep - 2, shade(wall, 0.88), Stuff.BUILT);
                voxels.box(x + 2, base + 7, z + 1, 2, 3, 2, roof, Stuff.BUILT);
                for (int lit = 1; lit < wide; lit += 2)
                {
                    voxels.set(x + lit, base + 2, z + deep - 1, WINDOW, Stuff.WINDOW);
                    voxels.set(x + lit, base + 2, z, WINDOW, Stuff.WINDOW);
                }
            });
        for (int hall = 0; hall < (site == Site.SETTLEMENT ? 5 : 11); hall++)
            scatter(room - 1, 3, 2, (x, z, wide, deep) ->
            {
                voxels.box(x, base, z, wide, 2, deep, wall, Stuff.BUILT);
                voxels.box(x, base + 2, z, wide, 1, deep, roof, Stuff.BUILT);
                voxels.box(x, base, z, 1, 5 + random.nextInt(3), 1, 0x4B4A50, Stuff.BUILT);
                voxels.set(x + 1, base + 1, z + deep - 1, WINDOW, Stuff.WINDOW);
            });
    }

    private void den(int room)
    {
        var site = territory.site();
        if (site == Site.CAPITAL)
            scatter(room - 1, 3, 3, (x, z, wide, deep) ->
            {
                voxels.box(x, base, z, wide, 9, deep, 0x5B4430, Stuff.BUILT);
                voxels.box(x - 3, base + 8, z - 3, 9, 3, 9, 0x35703A, Stuff.LEAF);
                voxels.box(x - 2, base + 11, z - 2, 7, 2, 7, 0x3F7F42, Stuff.LEAF);
                voxels.box(x - 1, base + 13, z - 1, 4, 2, 4, 0x4B8F4B, Stuff.LEAF);
            });
        for (int tent = 0; tent < (site == Site.CAPITAL ? 10 : 5); tent++)
            scatter(room, 3, 3, (x, z, wide, deep) ->
            {
                voxels.box(x, base, z, wide, 1, deep, wall, Stuff.BUILT);
                voxels.box(x + 1, base + 1, z, 1, 1, deep, shade(wall, 0.92), Stuff.BUILT);
                voxels.box(x, base + 1, z + 1, wide, 1, 1, shade(wall, 0.92), Stuff.BUILT);
                voxels.box(x + 1, base + 2, z + 1, 1, 2, 1, roof, Stuff.BUILT);
            });
        for (int totem = 0; totem < 3; totem++)
            scatter(room, 1, 1, (x, z, wide, deep) ->
            {
                voxels.box(x, base, z, 1, 4, 1, roof, Stuff.BUILT);
                voxels.set(x, base + 4, z, 0xE8E0CC, Stuff.BUILT);
            });
    }

    private void stones(int room)
    {
        int around = territory.site() == Site.CAPITAL ? 10 : 7;
        for (int stone = 0; stone < around; stone++)
        {
            double angle = stone * 2 * Math.PI / around;
            int x = territory.x() + (int) Math.round(Math.cos(angle) * (room - 1));
            int z = territory.z() + (int) Math.round(Math.sin(angle) * (room - 1));
            if (free(x, z, 2, 2))
                raise(x, z, 2, 2, (atX, atZ, wide, deep) -> voxels.box(atX, base, atZ, wide, 5 + random.nextInt(3), deep,
                        shade(wall, 0.9 + 0.2 * random.nextDouble()),
                        Stuff.BUILT));
        }
        for (int hall = 0; hall < (territory.site() == Site.CAPITAL ? 4 : 1); hall++)
            scatter(room - 2, 5, 3, (x, z, wide, deep) ->
            {
                int high = territory.site() == Site.CAPITAL ? 9 : 6;
                voxels.box(x, base, z, 1, high, deep, wall, Stuff.BUILT);
                voxels.box(x + wide - 1, base, z, 1, high, deep, wall, Stuff.BUILT);
                voxels.box(x, base + high, z, wide, 1, deep, roof, Stuff.BUILT);
            });
    }

    /** A wall round the town with a tower every so often, left open wherever a road goes through. */
    private void ring(int room, int high, int towerHigh)
    {
        int around = room * 12;
        for (int turn = 0; turn < around; turn++)
        {
            double angle = turn * 2 * Math.PI / around;
            int x = territory.x() + (int) Math.round(Math.cos(angle) * room);
            int z = territory.z() + (int) Math.round(Math.sin(angle) * room);
            if (!free(x, z, 1, 1) || nearRoad(x, z))
                continue;
            boolean tower = turn % 12 == 0;
            int foot = land.top(x, z);
            voxels.box(x, foot, z, 1, tower ? towerHigh : high, 1, shade(wall, 0.86), Stuff.BUILT);
            if (tower)
                voxels.set(x, foot + towerHigh, z, roof, Stuff.BUILT);
            land.taken[land.cell(x, z)] = true;
        }
    }

    private boolean nearRoad(int x, int z)
    {
        return land.trodden(x, z) || land.trodden(x + 1, z) || land.trodden(x - 1, z) || land.trodden(x, z + 1) || land.trodden(x, z - 1);
    }

    private void keep(int room)
    {
        scatter(room - 1, 5, 5, (x, z, wide, deep) ->
        {
            voxels.box(x, base, z, wide, 8, deep, wall, Stuff.BUILT);
            voxels.box(x + 1, base + 8, z + 1, wide - 2, 2, deep - 2, roof, Stuff.BUILT);
            voxels.set(x + 2, base + 10, z + 2, roof, Stuff.BUILT);
            for (int corner = 0; corner < 4; corner++)
            {
                int atX = corner % 2 == 0 ? x : x + wide - 1;
                int atZ = corner < 2 ? z : z + deep - 1;
                voxels.box(atX, base + 8, atZ, 1, 2, 1, shade(wall, 0.94), Stuff.BUILT);
                voxels.box(atX, base + 10, atZ, 1, people == People.HOLY ? 4 : 2, 1, roof, Stuff.BUILT);
            }
            for (int lit = 1; lit < wide; lit += 2)
            {
                voxels.set(x + lit, base + 4, z + deep - 1, WINDOW, Stuff.WINDOW);
                voxels.set(x, base + 4, z + lit, WINDOW, Stuff.WINDOW);
                voxels.set(x + lit, base + 6, z, WINDOW, Stuff.WINDOW);
                voxels.set(x + wide - 1, base + 6, z + lit, WINDOW, Stuff.WINDOW);
            }
        });
    }

    private void tower(int side, int high)
    {
        scatter(WarLand.roomOf(territory.site()) - 1, side, side, (x, z, wide, deep) ->
        {
            voxels.box(x, base, z, wide, high, deep, wall, Stuff.BUILT);
            voxels.box(x, base + high, z, wide, 1, deep, roof, Stuff.BUILT);
            voxels.box(x + wide / 2, base + high + 1, z + deep / 2, 1, people == People.HOLY ? 3 : 1, 1, roof, Stuff.BUILT);
            voxels.set(x + wide / 2, base + high - 2, z + deep - 1, WINDOW, Stuff.WINDOW);
            voxels.set(x, base + high - 2, z + deep / 2, WINDOW, Stuff.WINDOW);
        });
    }

    private void house(int x, int z, int wide, int deep)
    {
        voxels.box(x, base, z, wide, 2, deep, shade(wall, 0.92 + 0.12 * random.nextDouble()), Stuff.BUILT);
        voxels.box(x, base + 2, z, wide, 1, deep, shade(roof, 0.88 + 0.24 * random.nextDouble()), Stuff.BUILT);
        if (random.nextInt(2) == 0)
            voxels.set(x, base + 1, z + deep - 1, WINDOW, Stuff.WINDOW);
    }

    private void field(int x, int z, int wide, int deep)
    {
        boolean bare = land.plan.spec().land() == Land.FROZEN || land.plan.spec().land() == Land.VOLCANIC;
        for (int atX = x; atX < x + wide; atX++)
        {
            for (int atZ = z; atZ < z + deep; atZ++)
            {
                int top = land.top(atX, atZ);
                voxels.set(atX, top - 1, atZ, shade(atZ % 2 == 0 ? bare ? 0x8E8272 : 0xD6B85A : 0x8A6F42, 0.95 + 0.1 * WarLand.chance(atX, 12, atZ)),
                        Stuff.GROUND);
                land.taken[land.cell(atX, atZ)] = false;
            }
        }
    }

    /** The portal's frame, as near the middle as the roads out of there leave it room. */
    void landing()
    {
        territory = land.plan.territory(land.plan.landing());
        for (int away = SQUARE + 1; away < SQUARE + 1 + PORTAL_WIDE; away++)
        {
            for (int shift = 0; shift <= PORTAL_WIDE; shift++)
            {
                for (int turn = 0; turn < 8; turn++)
                {
                    boolean acrossX = (turn & 1) == 0;
                    int out = (turn & 2) == 0 ? -away : away;
                    int aside = ((turn & 4) == 0 ? shift : -shift) - PORTAL_WIDE / 2;
                    int x = territory.x() + (acrossX ? aside : out);
                    int z = territory.z() + (acrossX ? out : aside);
                    int wide = acrossX ? PORTAL_WIDE : 1;
                    int deep = acrossX ? 1 : PORTAL_WIDE;
                    if (!free(x, z, wide, deep))
                        continue;
                    raise(x, z, wide, deep, this::portal);
                    return;
                }
            }
        }
    }

    private void portal(int x, int z, int wide, int deep)
    {
        int foot = land.top(x + wide / 2, z + deep / 2);
        voxels.box(x, foot, z, wide, PORTAL_WIDE + 1, deep, 0x1A1420, Stuff.STONE);
        voxels.box(wide > 1 ? x + 1 : x, foot + 1, deep > 1 ? z + 1 : z, Math.max(1, wide - 2), PORTAL_WIDE - 1, Math.max(1, deep - 2), 0x3FE0B8, Stuff.PORTAL);
        portal = new float[] { x + wide / 2F, foot + 1, z + deep / 2F };
    }

    float[] portal()
    {
        return portal;
    }

    private interface Piece
    {
        void raise(int x, int z, int wide, int deep);
    }

    private void scatter(int within, int wide, int deep, Piece piece)
    {
        for (int tried = 0; tried < TRIES; tried++)
        {
            int x = territory.x() - within + random.nextInt(2 * within + 2 - wide);
            int z = territory.z() - within + random.nextInt(2 * within + 2 - deep);
            boolean inside = Math.hypot(x + (wide - 1) / 2D - territory.x(), z + (deep - 1) / 2D - territory.z()) + Math.max(wide, deep) / 2D <= within;
            if (!inside || !free(x, z, wide, deep))
                continue;
            raise(x, z, wide, deep, piece);
            return;
        }
    }

    private void raise(int x, int z, int wide, int deep, Piece piece)
    {
        for (int atX = x; atX < x + wide; atX++)
            for (int atZ = z; atZ < z + deep; atZ++)
                land.taken[land.cell(atX, atZ)] = true;
        piece.raise(x, z, wide, deep);
    }

    private boolean free(int x, int z, int wide, int deep)
    {
        for (int atX = x; atX < x + wide; atX++)
        {
            for (int atZ = z; atZ < z + deep; atZ++)
            {
                boolean square = Math.abs(atX - territory.x()) < SQUARE && Math.abs(atZ - territory.z()) < SQUARE;
                if (square || land.plan.owner(atX, atZ) != territory.index() || !land.open(atX, atZ) || land.trodden(atX,
                        atZ) || land.water[land.cell(atX, atZ)])
                    return false;
            }
        }
        return true;
    }
}
