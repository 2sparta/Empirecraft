package xox.labvorty.weaversparadise.data.initializers;

/**
 * Stand-in for the upstream tie-dye dye-type set, which the Empirecraft policy removes.
 * Kept as a no-op so BuiltInDyeTypes.register can still call it.
 */
public final class TieDyeBuiltInDyeTypes {
    private TieDyeBuiltInDyeTypes() {
    }

    public static void init() {
    }
}
