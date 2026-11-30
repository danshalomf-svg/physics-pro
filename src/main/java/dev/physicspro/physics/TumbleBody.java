package dev.physicspro.physics;

/**
 * Single tumbling body used for "physics items": a dropped item spins in the air,
 * bounces, and settles flat on the ground. Angles are radians.
 */
public final class TumbleBody {
    public static final double GRAVITY = 32.0;
    public double x, y, z, vx, vy, vz;
    public double pitch, yaw, roll;
    public double spinPitch, spinRoll;
    private boolean onGround;
    private int restTicks;
    private final double halfHeight;

    public TumbleBody(double x, double y, double z, double vx, double vy, double vz,
                      double yaw, double spinPitch, double spinRoll) {
        this.x = x; this.y = y; this.z = z; this.vx = vx; this.vy = vy; this.vz = vz;
        this.yaw = yaw; this.spinPitch = spinPitch; this.spinRoll = spinRoll;
        this.halfHeight = 0.125;
    }

    public void tick(CollisionWorld w) {
        double dt = 1.0 / 20.0;
        vy -= GRAVITY * dt;
        double nx = x + vx * dt, ny = y + vy * dt, nz = z + vz * dt;
        onGround = false;
        if (w.isSolid(fl(nx), fl(y), fl(z))) { vx *= -0.3; nx = x; }
        if (w.isSolid(fl(x), fl(y), fl(nz))) { vz *= -0.3; nz = z; }
        if (vy <= 0 && w.isSolid(fl(nx), fl(ny - halfHeight), fl(nz))) {
            ny = Math.floor(ny - halfHeight) + 1 + halfHeight;
            if (-vy > 4) { vy = -vy * 0.3; } else { vy = 0; onGround = true; }
            vx *= 0.6; vz *= 0.6;
            spinPitch *= 0.5; spinRoll *= 0.5;
        } else if (vy > 0 && w.isSolid(fl(nx), fl(ny + halfHeight), fl(nz))) {
            vy = 0;
        }
        x = nx; y = ny; z = nz;
        if (onGround) { // ease onto the nearest flat orientation
            double target = Math.round(pitch / (Math.PI / 2)) * (Math.PI / 2);
            pitch += (target - pitch) * 0.35; roll += (0 - roll) * 0.35;
            spinPitch *= 0.5; spinRoll *= 0.5;
        }
        pitch += spinPitch * dt; roll += spinRoll * dt;
        restTicks = (onGround && Math.abs(vx) + Math.abs(vz) < 0.05 && Math.abs(spinPitch) < 0.05) ? restTicks + 1 : 0;
    }

    private static int fl(double v) { return (int) Math.floor(v); }
    public boolean isOnGround() { return onGround; }
    public boolean isResting() { return restTicks >= 10; }
}
