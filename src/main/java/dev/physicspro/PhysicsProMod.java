package dev.physicspro;

import com.mojang.brigadier.Command;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.commands.Commands;

/**
 * UNVERIFIED against 26.3: written from knowledge of Mojang-mapped APIs up to 26.1.
 * The physics in dev.physicspro.physics is verified; this glue may need small name fixes.
 */
public class PhysicsProMod implements ModInitializer {
    public static final String MOD_ID = "physics_pro";

    @Override
    public void onInitialize() {
        // /ragdoll  -> toggles ragdoll on yourself (replaces the Bedrock settings-menu item + triggers)
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
            dispatcher.register(Commands.literal("ragdoll").executes(ctx -> {
                var player = ctx.getSource().getPlayerOrException();
                if (PlayerRagdollManager.isActive(player)) PlayerRagdollManager.stop(player);
                else PlayerRagdollManager.start(player);
                return Command.SINGLE_SUCCESS;
            })));

        ServerTickEvents.END_SERVER_TICK.register(PlayerRagdollManager::tick);
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> PlayerRagdollManager.stop(handler.getPlayer()));
    }
}
