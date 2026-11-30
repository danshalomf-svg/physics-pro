package dev.physicspro.physics;

/** Minimal immutable 3D vector so the physics core has no Minecraft dependency. */
public record Vec3(double x, double y, double z) {
    public static final Vec3 ZERO = new Vec3(0, 0, 0);
    public Vec3 add(Vec3 o) { return new Vec3(x + o.x, y + o.y, z + o.z); }
    public Vec3 sub(Vec3 o) { return new Vec3(x - o.x, y - o.y, z - o.z); }
    public Vec3 scale(double s) { return new Vec3(x * s, y * s, z * s); }
    public double dot(Vec3 o) { return x * o.x + y * o.y + z * o.z; }
    public double length() { return Math.sqrt(dot(this)); }
    public double dist(Vec3 o) { return sub(o).length(); }
}
