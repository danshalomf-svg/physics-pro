package dev.physicspro.physics;

/** Abstraction over the world. The Fabric glue implements this on top of a Level. */
@FunctionalInterface
public interface CollisionWorld {
    boolean isSolid(int x, int y, int z);
}
