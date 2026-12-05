package com.otectus.immersivejewelry.client.presentation;


/**
 * The optional client libraries: Ponder for the demonstrations, playerAnimator for the jeweler's body poses. Neither ships a
 * NeoForge 1.21.1 build, so the 1.21.1 port has no code that needs them and both report false; the handbook's Watch buttons
 * stay greyed out and nobody's body is posed at the stations.
 */
public final class OptionalLibraries {
    /** Whether Ponder runs: the demonstrations exist. Not ported: no Ponder build for NeoForge 1.21.1. */
    public static boolean ponder() {
        return false;
    }

    /** Whether playerAnimator runs: the jeweler's body poses exist. Not ported: no playerAnimator build for NeoForge 1.21.1. */
    public static boolean bodyPoses() {
        return false;
    }

    private OptionalLibraries() {}
}
