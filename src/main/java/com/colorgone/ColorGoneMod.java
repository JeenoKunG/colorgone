package com.colorgone;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

public class ColorGoneMod implements ModInitializer {
	public static final String MOD_ID = "colorgone";

	@Override
	public void onInitialize() {
		Config.load();

		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			Game.reset();
			if (Config.get().autoStart) {
				Game.start();
			}
		});
		ServerLifecycleEvents.SERVER_STOPPED.register(server -> Game.reset());
		ServerTickEvents.END_SERVER_TICK.register(Game::tick);

		// /colorgone start | stop
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
			dispatcher.register(Commands.literal("colorgone")
				.then(Commands.literal("start").executes(ctx -> {
					Game.start();
					ctx.getSource().sendSuccess(() -> Component.literal("Color Gone: เริ่มเกมแล้ว"), true);
					return 1;
				}))
				.then(Commands.literal("stop").executes(ctx -> {
					Game.stop();
					ctx.getSource().sendSuccess(() -> Component.literal("Color Gone: หยุดเกมแล้ว"), true);
					return 1;
				}))));
	}
}
