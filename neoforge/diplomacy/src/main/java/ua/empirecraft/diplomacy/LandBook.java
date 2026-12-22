package ua.empirecraft.diplomacy;

import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** The land a petition or a charter is about. The registry of settlements answers; without it there are no such papers. */
public interface LandBook {
    /** {@code title}: the title its holder bears («Князь Київ»); {@code lord}: who holds it now, or null. */
    record Land(int id, String label, String title, UUID lord) {}

    /** Every city, fortress and village of the country that can be given to somebody. */
    List<Land> all(UUID country);

    /** Whether the land is a fortress or a village somewhere under a city this player holds. */
    boolean under(int land, UUID prince);

    /** Null when {@code signer} may give the land to {@code target} now, otherwise why not. Changes nothing. */
    String check(ServerPlayer signer, int land, UUID target);

    /** Gives the land. Null on success, otherwise why not. */
    String grant(ServerPlayer signer, int land, UUID target);
}
