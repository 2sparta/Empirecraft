package ua.empirecraft.atlas;

public final class Waypoint {
    public String name;
    public int x;
    public int y;
    public int z;
    public int color;
    public String dimension;
    public boolean visible = true;
    public boolean death = false;

    public Waypoint() {
    }

    public Waypoint(String name, int x, int y, int z, int color, String dimension) {
        this.name = name;
        this.x = x;
        this.y = y;
        this.z = z;
        this.color = color;
        this.dimension = dimension;
    }
}
