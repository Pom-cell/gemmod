package com.gems.mod;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class GemMod implements ModInitializer {
    public static final String ID = "gemmod";
    public static final Logger LOG = LoggerFactory.getLogger(ID);

    @Override
    public void onInitialize() {
        GemItems.register();
        Events.register();
        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            GemData.load();
            Rituals.restore(s);
            Mythics.ensureAltars(s);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> GemData.save());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            Scheduler.tick(server);
            Cooldowns.tick(server);
            Rituals.tick(server);
            Events.tick(server);
        });

        CommandRegistrationCallback.EVENT.register((dispatcher, ctx, env) -> {
            dispatcher.register(Commands.literal("ability")
                .then(Commands.argument("slot", IntegerArgumentType.integer(1, 2))
                    .executes(c -> Abilities.use(c.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(c, "slot")))));
            dispatcher.register(Commands.literal("ultimate").executes(c -> Abilities.use(c.getSource().getPlayerOrException(), 3)));
            dispatcher.register(Commands.literal("recipes").executes(c -> { RecipesMenu.openMain(c.getSource().getPlayerOrException()); return 1; }));

            dispatcher.register(Commands.literal("trust")
                .then(Commands.literal("add").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer me = c.getSource().getPlayerOrException(), other = EntityArgument.getPlayer(c, "player");
                    GemData.INSTANCE.addTrust(me.getUUID(), other.getUUID());
                    me.sendSystemMessage(Component.literal("Now trusting " + other.getName().getString())); return 1; })))
                .then(Commands.literal("remove").then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                    ServerPlayer me = c.getSource().getPlayerOrException(), other = EntityArgument.getPlayer(c, "player");
                    GemData.INSTANCE.removeTrust(me.getUUID(), other.getUUID());
                    me.sendSystemMessage(Component.literal("No longer trusting " + other.getName().getString())); return 1; }))));
        });
    }

    /** true if `owner`'s abilities must not affect `other` */
    public static boolean isTrusted(ServerPlayer owner, ServerPlayer other) {
        return owner.getUUID().equals(other.getUUID()) || GemData.INSTANCE.trusts(owner.getUUID(), other.getUUID());
    }
}
