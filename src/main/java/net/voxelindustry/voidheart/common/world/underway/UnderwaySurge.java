package net.voxelindustry.voidheart.common.world.underway;

/**
 * A bay of a flooded fort that the water rose into and its door still holds, full to its vault, in its fort's frame. Burst, the water runs out across its gallery and along it,
 * the way it sweeps.
 *
 * @param bay        the bay held full of water
 * @param doorAlong  the first of the door's two leaves, along the frame
 * @param doorAcross the same leaf, across the frame
 * @param runsAlong  whether the second leaf stands one block further along the frame, rather than across it
 * @param faceAlong  the step along the frame out of the bay into its gallery
 * @param faceAcross the same step, across the frame
 * @param sweep      1 or -1, the way along its gallery the surge runs: along the frame for a door whose leaves lie along it, across it otherwise
 */
public record UnderwaySurge(UnderwayRoom bay, int doorAlong, int doorAcross, boolean runsAlong, int faceAlong, int faceAcross, int sweep)
{
    /** The leaves of a door, side by side, each as tall as a bay's doorway. */
    public static final int LEAVES = 2;

    /** @return where a leaf of the door stands along the frame, the first or the second */
    public int leafAlong(int leaf)
    {
        return doorAlong + (runsAlong ? leaf : 0);
    }

    /** @return where a leaf of the door stands across the frame */
    public int leafAcross(int leaf)
    {
        return doorAcross + (runsAlong ? 0 : leaf);
    }

    /** @return the step along the frame the surge runs along its gallery */
    public int sweepAlong()
    {
        return runsAlong ? sweep : 0;
    }

    /** @return the step across the frame the surge runs along its gallery */
    public int sweepAcross()
    {
        return runsAlong ? 0 : sweep;
    }

    /** @return whether a place lies in the bay */
    public boolean holds(int along, int y, int across)
    {
        return along >= bay.a0() && along <= bay.a1() && across >= bay.c0() && across <= bay.c1() && y > bay.floorY() && y <= bay.floorY() + bay.height();
    }
}
