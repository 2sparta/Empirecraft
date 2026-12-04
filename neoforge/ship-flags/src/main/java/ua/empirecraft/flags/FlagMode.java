package ua.empirecraft.flags;

public enum FlagMode {
    PIRATE, PEACEFUL, STATE, NONE;

    public static FlagMode parse(String raw) {
        for (var value : values()) if (value.name().equals(raw)) return value;
        return PIRATE;
    }
}
