package ua.empirecraft.atlas.realm.client;

/** The part of the world on the screen: blocks to pixels and back. */
public record View(double centerX, double centerZ, double scale, double midX, double midY, int left, int top, int right, int bottom) {
    public double x(double blockX) {
        return midX + (blockX - centerX) * scale;
    }

    public double y(double blockZ) {
        return midY + (blockZ - centerZ) * scale;
    }

    public double blockX(double x) {
        return centerX + (x - midX) / scale;
    }

    public double blockZ(double y) {
        return centerZ + (y - midY) / scale;
    }

    public boolean inside(double x, double y) {
        return x >= left && x < right && y >= top && y < bottom;
    }
}
