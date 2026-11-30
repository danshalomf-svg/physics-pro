# Physics Pro - Fabric port (Minecraft Java 26.3) - core only

Unofficial port of the Bedrock add-on "Physics Pro 1.0" by Nexoriz / Team Workbench.
Get the original author's permission before distributing this.

## Status
| Piece | State |
|---|---|
| `physics/` (Ragdoll, TumbleBody, CollisionWorld) | Pure Java, **compiled and smoke-tested** (`PhysicsSmokeTest`) |
| `/ragdoll` command + player ragdoll loop | Written, **not compiled** (no network in the build sandbox) |
| Tumbling item visuals | **Not done**: needs a client renderer; see below |
| Mob death ragdolls, snoozeberry content, settings menu | Not ported (out of the chosen scope) |

## Build
Java 25, Gradle 9.6+: `./gradlew build`. If a mapping name has changed in 26.3, fix it in
`PlayerRagdollManager` (the only file that touches Minecraft classes besides the entrypoint).

## What changed vs. Bedrock
- cannon-es rigid bodies -> a Verlet point/stick skeleton (lighter, server-friendly).
- Bedrock pushed bone transforms to the client through entity properties. Java has no equivalent, so
  the player is simply moved to the pelvis point. Rendering a *posed* player model needs a client
  renderer hook that I did not write blind.
- Bedrock `inputPermissions` -> the player is re-teleported every tick. Add a client mixin if you
  want true input locking.
- Item physics: `TumbleBody` gives position/rotation per tick. It needs a client-side
  ItemEntity renderer mixin (26.x uses render states) to display the tumble.
