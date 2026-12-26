package ua.empirecraft.atlas;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import ua.empirecraft.atlas.realm.client.HereLayer;
import ua.empirecraft.atlas.realm.client.RealmBook;

@EventBusSubscriber(modid = AtlasMod.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.GAME)
public final class AtlasEvents {
    private static boolean wasDead;

    private AtlasEvents() {
    }

    @SubscribeEvent
    public static void onTick(ClientTickEvent.Post event) {
        Minecraft client = Minecraft.getInstance();
        LocalPlayer player = client.player;
        if (client.level == null || player == null) {
            return;
        }
        while (AtlasClientSetup.KEY_MAP.consumeClick()) {
            if (client.screen == null) {
                client.setScreen(new MapScreen());
            }
        }
        while (AtlasClientSetup.KEY_WAYPOINT.consumeClick()) {
            String dimension = client.level.dimension().location().toString();
            String name = WaypointStore.nextName(dimension);
            int x = (int) Math.floor(player.getX());
            int z = (int) Math.floor(player.getZ());
            int y = client.level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
            WaypointStore.add(name, x, y, z, dimension);
            player.displayClientMessage(Component.translatable("atlas.waypoint.added", name, x, z), false);
        }
        while (AtlasClientSetup.KEY_WAYPOINTS.consumeClick()) {
            if (client.screen == null) {
                client.setScreen(new WaypointListScreen(null));
            }
        }
        while (AtlasClientSetup.KEY_OPTIONS.consumeClick()) {
            if (client.screen == null) {
                client.setScreen(new AtlasOptionsScreen(null));
            }
        }
        while (AtlasClientSetup.KEY_MINIMAP.consumeClick()) {
            AtlasConfig config = AtlasConfig.get();
            config.minimap = !config.minimap;
            AtlasConfig.save();
            player.displayClientMessage(Component.translatable(config.minimap ? "atlas.minimap.on" : "atlas.minimap.off"), true);
        }
        AtlasConfig config = AtlasConfig.get();
        boolean dead = player.isDeadOrDying();
        if (dead && !wasDead && config.deathWaypoint) {
            String dimension = client.level.dimension().location().toString();
            int x = (int) Math.floor(player.getX());
            int z = (int) Math.floor(player.getZ());
            int y = (int) Math.floor(player.getY());
            Waypoint death = WaypointStore.addDeath(x, y, z, dimension);
            if (death != null) {
                player.displayClientMessage(Component.translatable("atlas.waypoint.death_added", x, z), false);
            }
        }
        if (!dead) {
            String dimension = client.level.dimension().location().toString();
            Waypoint reached = WaypointStore.removeReachedDeath(dimension, player.getX(), player.getZ(), 8.0);
            if (reached != null) {
                player.displayClientMessage(Component.translatable("atlas.waypoint.death_removed"), false);
            }
        }
        wasDead = dead;
        Terrain.tick();
        HereLayer.tick(client);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        RealmBook.INSTANCE.clear();
        HereLayer.clear();
        Terrain.clear();
        wasDead = false;
    }

    @SubscribeEvent
    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        Terrain.clear();
        WaypointStore.load();
        wasDead = false;
    }

    @SubscribeEvent
    public static void onCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(
            net.minecraft.commands.Commands.literal("atlas")
                .then(net.minecraft.commands.Commands.literal("waypoint")
                    .then(net.minecraft.commands.Commands.literal("add")
                        .then(net.minecraft.commands.Commands.argument("name", StringArgumentType.greedyString())
                            .executes(context -> {
                                LocalPlayer player = (LocalPlayer) context.getSource().getEntity();
                                String name = StringArgumentType.getString(context, "name");
                                int x = (int) Math.floor(player.getX());
                                int z = (int) Math.floor(player.getZ());
                                int y = (int) Math.floor(player.getY());
                                String dimension = player.level().dimension().location().toString();
                                WaypointStore.add(name, x, y, z, dimension);
                                context.getSource().sendSuccess(() -> Component.translatable("atlas.waypoint.added", name, x, z), false);
                                return 1;
                            }))
                        .then(net.minecraft.commands.Commands.argument("x", IntegerArgumentType.integer())
                            .then(net.minecraft.commands.Commands.argument("z", IntegerArgumentType.integer())
                                .then(net.minecraft.commands.Commands.argument("name", StringArgumentType.greedyString())
                                    .executes(context -> {
                                        LocalPlayer player = (LocalPlayer) context.getSource().getEntity();
                                        int x = IntegerArgumentType.getInteger(context, "x");
                                        int z = IntegerArgumentType.getInteger(context, "z");
                                        String name = StringArgumentType.getString(context, "name");
                                        int y = player.level().getHeight(Heightmap.Types.WORLD_SURFACE, x, z);
                                        String dimension = player.level().dimension().location().toString();
                                        WaypointStore.add(name, x, y, z, dimension);
                                        context.getSource().sendSuccess(() -> Component.translatable("atlas.waypoint.added", name, x, z), false);
                                        return 1;
                                    })))))
                    .then(net.minecraft.commands.Commands.literal("remove")
                        .then(net.minecraft.commands.Commands.argument("name", StringArgumentType.greedyString())
                            .executes(context -> {
                                String name = StringArgumentType.getString(context, "name");
                                String dimension = ((LocalPlayer) context.getSource().getEntity()).level().dimension().location().toString();
                                boolean removed = WaypointStore.remove(name, dimension);
                                context.getSource().sendSuccess(() -> Component.translatable(removed ? "atlas.waypoint.removed" : "atlas.waypoint.missing", name), false);
                                return removed ? 1 : 0;
                            })))
                    .then(net.minecraft.commands.Commands.literal("list")
                        .executes(context -> {
                            String dimension = ((LocalPlayer) context.getSource().getEntity()).level().dimension().location().toString();
                            var waypoints = WaypointStore.all(dimension);
                            if (waypoints.isEmpty()) {
                                context.getSource().sendSuccess(() -> Component.translatable("atlas.waypoint.none"), false);
                            }
                            for (Waypoint waypoint : waypoints) {
                                context.getSource().sendSuccess(() -> Component.literal(waypoint.name + " — " + waypoint.x + ", " + waypoint.z), false);
                            }
                            return Math.max(1, waypoints.size());
                        }))
                    .then(net.minecraft.commands.Commands.literal("death")
                        .executes(context -> {
                            LocalPlayer player = (LocalPlayer) context.getSource().getEntity();
                            int x = (int) Math.floor(player.getX());
                            int z = (int) Math.floor(player.getZ());
                            int y = (int) Math.floor(player.getY());
                            String dimension = player.level().dimension().location().toString();
                            Waypoint death = WaypointStore.addDeath(x, y, z, dimension);
                            context.getSource().sendSuccess(() -> Component.translatable("atlas.waypoint.death_added", x, z), false);
                            return death != null ? 1 : 0;
                        }))
                    .then(net.minecraft.commands.Commands.literal("clear")
                        .executes(context -> {
                            String dimension = ((LocalPlayer) context.getSource().getEntity()).level().dimension().location().toString();
                            WaypointStore.clear(dimension);
                            context.getSource().sendSuccess(() -> Component.translatable("atlas.waypoint.cleared"), false);
                            return 1;
                        })))
                .then(net.minecraft.commands.Commands.literal("minimap")
                    .executes(context -> {
                        AtlasConfig config = AtlasConfig.get();
                        config.minimap = !config.minimap;
                        AtlasConfig.save();
                        context.getSource().sendSuccess(() -> Component.translatable(config.minimap ? "atlas.minimap.on" : "atlas.minimap.off"), false);
                        return 1;
                    }))
        );
    }
}
