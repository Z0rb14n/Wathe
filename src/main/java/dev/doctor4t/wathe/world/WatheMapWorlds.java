package dev.doctor4t.wathe.world;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.doctor4t.wathe.Wathe;
import dev.doctor4t.wathe.cca.MapVariablesWorldComponent;
import dev.doctor4t.wathe.mixin.MinecraftServerAccessor;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtSizeTracker;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.WorldGenerationProgressListener;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ChunkTicketType;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Unit;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.TeleportTarget;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.dimension.DimensionOptions;
import net.minecraft.world.level.storage.LevelStorage;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.Executor;

public class WatheMapWorlds {
    public static final String MAP_KEY_NAMESPACE = "wathe";
    public static final String MAP_KEY_PREFIX = "map/";
    private static final Path STATE_FILE = FabricLoader.getInstance().getConfigDir().resolve("wathe").resolve("server-state.json");
    private static final Gson GSON = new Gson();

    private static String currentMapName = null;
    private static final Set<MinecraftServer> SWAPPING = Collections.newSetFromMap(new IdentityHashMap<>());

    public static boolean beginSwap(MinecraftServer server) {
        return SWAPPING.add(server);
    }

    public static void endSwap(MinecraftServer server) {
        SWAPPING.remove(server);
    }

    private static final Map<ServerWorld, LevelStorage.Session> SESSIONS = new IdentityHashMap<>();

    private static void validateFolder(MinecraftServer server, String name) throws IOException {
        if (name == null || !name.matches("[a-z0-9_.-]+") || name.equals(".") || name.equals(".."))
            throw new IOException("Map names must be direct, lowercase world folder names");
        Path root = server.getRunDirectory().toRealPath();
        Path folder = root.resolve(name);
        if (!Files.isDirectory(folder) || !folder.toRealPath().getParent().equals(root)
                || Files.isSymbolicLink(folder) || !Files.isRegularFile(folder.resolve("level.dat")))
            throw new IOException("Map folder must be a direct non-symlink world folder containing level.dat");
        if (name.equals(getHubFolderName(server))) throw new IOException("Use the existing overworld for the hub");
    }

    public static void closeSessions() {
        for (var session : SESSIONS.values()) {
            try { session.close(); } catch (IOException e) { Wathe.LOGGER.error("Closing map session", e); }
        }
        SESSIONS.clear();
        currentMapName = null;
        SWAPPING.clear();
    }


    private static final WorldGenerationProgressListener NOOP_LISTENER = new WorldGenerationProgressListener() {
        @Override
        public void start(ChunkPos spawnPos) {
        }

        @Override
        public void setChunkStatus(ChunkPos pos, ChunkStatus status) {
        }

        @Override
        public void start() {
        }

        @Override
        public void stop() {
        }
    };

    /**
     * Called on SERVER_STARTED. Loads the last used map world and teleports all players there.
     * If no last map is recorded, does nothing and players stay in the hub.
     */
    public static void autoLoad(MinecraftServer server) {
        String lastName = readLastMapName();
        if (lastName == null) return;
        File folder = server.getRunDirectory().resolve(lastName).toFile();
        if (!folder.isDirectory() || !new File(folder, "level.dat").exists()) {
            Wathe.LOGGER.warn("Last map world '{}' no longer exists, skipping auto-load.", lastName);
            return;
        }
        try {
            ServerWorld world = load(server, lastName);
            currentMapName = lastName;
            teleportAll(server, world);
        } catch (Exception e) {
            Wathe.LOGGER.error("Failed to auto-load last map world '{}'", lastName, e);
        }
    }

    /**
     * Scans the server root and returns folder names of available (not necessarily loaded) map worlds, including the hub world.
     */
    public static List<String> scan(MinecraftServer server) {
        String hub = getHubFolderName(server);
        SortedSet<String> names = new TreeSet<>();
        names.add(hub);
        File[] dirs = server.getRunDirectory().toAbsolutePath().toFile().listFiles(f -> new File(f, "level.dat").isFile());
        if (dirs != null) {
            for (File dir : dirs) {
                String name = dir.getName();
                if (name.equals(hub)) continue;
                try {
                    validateFolder(server, name);
                    names.add(name);
                } catch (IOException ignored) {
                    // Only suggest folders the swap command accepts.
                }
            }
        } else {
            Wathe.LOGGER.warn("Could not list map folders in {}", server.getRunDirectory().toAbsolutePath());
        }
        return List.copyOf(names);
    }

    /**
     * Loads a world folder from the server root as a new ServerWorld on demand.
     */
    public static ServerWorld load(MinecraftServer server, String folderName) throws IOException {
        validateFolder(server, folderName);
        RegistryKey<World> worldKey = keyFor(folderName);
        Map<RegistryKey<World>, ServerWorld> worlds = ((MinecraftServerAccessor) server).getWorlds();

        if (worlds.containsKey(worldKey)) return worlds.get(worldKey);

        Executor workerExecutor = ((MinecraftServerAccessor) server).getWorkerExecutor();
        LevelStorage.Session session = LevelStorage.create(server.getRunDirectory()).createSessionWithoutSymlinkCheck(folderName);

        ServerWorld mapWorld = null;
        try {
            // Read before construction: CCA can log a component error and continue with defaults.
            Path componentFile = server.getRunDirectory().resolve(folderName).resolve("data/cardinal_world_components.dat");
            NbtCompound savedMapVariables = null;
            if (Files.exists(componentFile)) {
                NbtCompound root = NbtIo.readCompressed(componentFile, NbtSizeTracker.ofUnlimitedBytes());
                NbtCompound components = root.getCompound("data").getCompound("cardinal_components");
                if (components.contains("wathe:mapvariables", 10)) savedMapVariables = components.getCompound("wathe:mapvariables");
            }
            ServerWorld overworld = server.getOverworld();
            DimensionOptions dimensionOptions = new DimensionOptions(overworld.getDimensionEntry(), overworld.getChunkManager().getChunkGenerator());

            mapWorld = new ServerWorld(server, workerExecutor, session, new MapWorldProperties(folderName, overworld.getGameRules(), server.getSaveProperties().getDifficulty()), worldKey, dimensionOptions, NOOP_LISTENER, false, overworld.getSeed(), Collections.emptyList(), true, null);

            if (savedMapVariables != null) {
                var expected = new MapVariablesWorldComponent(mapWorld);
                expected.readFromNbt(savedMapVariables, mapWorld.getRegistryManager());
                var expectedTag = new NbtCompound();
                expected.writeToNbt(expectedTag, mapWorld.getRegistryManager());
                var actualTag = new NbtCompound();
                MapVariablesWorldComponent.KEY.get(mapWorld).writeToNbt(actualTag, mapWorld.getRegistryManager());
                if (!expectedTag.equals(actualTag)) {
                    throw new IOException("Saved map variables were not restored for '" + folderName
                            + "'; refusing to load or save fallback values. Check component loading errors.");
                }
            }

            worlds.put(worldKey, mapWorld);
            SESSIONS.put(mapWorld, session);

            // Force-load spawn chunks, same as vanilla does for the overworld.
            // This keeps the train template, scenery, and play area chunks always loaded.
            mapWorld.getChunkManager().addTicket(ChunkTicketType.START, new ChunkPos(mapWorld.getSpawnPos()), 11, Unit.INSTANCE);

            Wathe.LOGGER.info("Loaded map world '{}'.", folderName);
            return mapWorld;
        } catch (IOException | RuntimeException | Error e) {
            if (mapWorld != null && !worlds.containsKey(worldKey)) {
                try { mapWorld.close(); } catch (IOException closing) { e.addSuppressed(closing); }
            }
            try { session.close(); } catch (IOException closing) { e.addSuppressed(closing); }
            throw e;
        }
    }

    /**
     * Saves and unloads a map world, freeing its memory. Does nothing for non-map worlds.
     */
    public static void unload(MinecraftServer server, ServerWorld world) {
        RegistryKey<World> key = world.getRegistryKey();
        if (!isMapWorldKey(key)) return;

        Map<RegistryKey<World>, ServerWorld> worlds = ((MinecraftServerAccessor) server).getWorlds();
        if (!world.getPlayers().isEmpty()) throw new IllegalStateException("Cannot unload an occupied map world");
        if (worlds.get(key) != world) return;
        worlds.remove(key);
        try {
            // flush=false queues chunk writes asynchronously instead of blocking
            // the server thread. flush=true causes CompletableFuture.join() on the
            // main thread which triggers watchdog crashes.
            world.save(null, false, false);
            world.close();
            Wathe.LOGGER.info("Unloaded map world '{}'.", folderNameFrom(key));
        } catch (IOException e) {
            Wathe.LOGGER.error("Error closing map world '{}': {}", folderNameFrom(key), e.getMessage());
        } finally {
            LevelStorage.Session session = SESSIONS.remove(world);
            if (session != null) try { session.close(); } catch (IOException e) { Wathe.LOGGER.error("Closing map session", e); }
        }
    }

    /**
     * Records the current map name in memory and persists it to {@code config/wathe/server-state.json}
     * so it can be restored on next server start. Pass {@code null} to clear (back to hub).
     */
    public static void setCurrentMap(MinecraftServer server, String folderName) {
        currentMapName = folderName;
        saveLastMapName(folderName);
    }

    public static String getCurrentMapName() {
        return currentMapName;
    }

    public static Optional<ServerWorld> getLoaded(MinecraftServer server, String folderName) {
        return Optional.ofNullable(((MinecraftServerAccessor) server).getWorlds().get(keyFor(folderName)));
    }

    private static void teleportAll(MinecraftServer server, ServerWorld world) {
        for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
            teleportOne(player, world);
        }
    }

    private static void teleportOne(ServerPlayerEntity player, ServerWorld world) {
        MapVariablesWorldComponent.PosWithOrientation spawn = MapVariablesWorldComponent.KEY.get(world).getSpawnPos();
        player.teleportTo(new TeleportTarget(world, spawn.pos, Vec3d.ZERO, spawn.yaw, spawn.pitch, TeleportTarget.NO_OP));
    }

    private static void saveLastMapName(String name) {
        try {
            Files.createDirectories(STATE_FILE.getParent());
            JsonObject json = new JsonObject();
            if (name != null) json.addProperty("lastMap", name);
            Files.writeString(STATE_FILE, GSON.toJson(json));
        } catch (IOException e) {
            Wathe.LOGGER.error("Failed to save server state: {}", e.getMessage());
        }
    }

    private static String readLastMapName() {
        if (!Files.exists(STATE_FILE)) return null;
        try {
            JsonObject json = JsonParser.parseString(Files.readString(STATE_FILE)).getAsJsonObject();
            if (!json.has("lastMap") || json.get("lastMap").isJsonNull()) return null;
            String name = json.get("lastMap").getAsString().strip();
            return name.isEmpty() ? null : name;
        } catch (Exception e) {
            Wathe.LOGGER.error("Failed to read server state: {}", e.getMessage());
            return null;
        }
    }

    public static RegistryKey<World> keyFor(String folderName) {
        return RegistryKey.of(RegistryKeys.WORLD, net.minecraft.util.Identifier.of("wathe", MAP_KEY_PREFIX + folderName));
    }

    public static boolean isMapWorldKey(RegistryKey<World> key) {
        return key.getValue().getNamespace().equals(MAP_KEY_NAMESPACE) && key.getValue().getPath().startsWith(MAP_KEY_PREFIX);
    }

    public static String folderNameFrom(RegistryKey<World> key) {
        return key.getValue().getPath().substring(MAP_KEY_PREFIX.length());
    }

    /**
     * Returns true if the given world is a playable game world (the hub overworld or a dynamically loaded map).
     */
    public static boolean isGameWorld(ServerWorld world) {
        return world.getServer().getOverworld().equals(world) || isMapWorldKey(world.getRegistryKey());
    }

    /**
     * Returns the folder name of the hub world (the server.properties level-name).
     */
    public static String getHubFolderName(MinecraftServer server) {
        return ((MinecraftServerAccessor) server).getSession().getDirectoryName();
    }
}
