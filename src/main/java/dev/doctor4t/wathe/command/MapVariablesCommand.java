package dev.doctor4t.wathe.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import dev.doctor4t.wathe.Wathe;
import dev.doctor4t.wathe.api.GameMode;
import dev.doctor4t.wathe.api.MapEffect;
import dev.doctor4t.wathe.api.WatheGameModes;
import dev.doctor4t.wathe.api.WatheMapEffects;
import dev.doctor4t.wathe.cca.GameWorldComponent;
import dev.doctor4t.wathe.cca.MapVariablesWorldComponent;
import dev.doctor4t.wathe.command.argument.GameModeArgumentType;
import dev.doctor4t.wathe.command.argument.MapEffectArgumentType;
import net.minecraft.command.argument.PosArgument;
import net.minecraft.command.argument.RotationArgumentType;
import net.minecraft.command.argument.Vec3ArgumentType;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec2f;
import net.minecraft.util.math.Vec3d;
import org.jetbrains.annotations.NotNull;

import java.util.function.Consumer;

public class MapVariablesCommand {
    public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
        dispatcher.register(
                CommandManager.literal("wathe:mapVariables")
                        .requires(source -> source.hasPermissionLevel(2))
                        .then(CommandManager.literal("help")
                                .executes(
                                        context -> sendHelp(
                                                context.getSource()
                                        )
                                )
                        )
                        .then(CommandManager.literal("set")
                                .then(CommandManager.literal("gameModeAndMapEffect")
                                        .then(CommandManager.argument("gameMode", GameModeArgumentType.gameMode())
                                                .then(CommandManager.argument("mapEffect", MapEffectArgumentType.mapEffect())
                                                        .executes(context -> setDefaultGameModeAndMapEffect(
                                                                        context.getSource(),
                                                                        GameModeArgumentType.getGameModeArgument(context, "gameMode"),
                                                                        MapEffectArgumentType.getMapEffectArgument(context, "mapEffect")
                                                                )
                                                        )
                                                )
                                        )
                                )
                                .then(CommandManager.literal("spawnPosition")
                                        .then(CommandManager.argument("location", Vec3ArgumentType.vec3())
                                                .then(CommandManager.argument("rotation", RotationArgumentType.rotation())
                                                        .executes(
                                                                context -> setPosWithOrientation(
                                                                        context.getSource(), "spawnPosition",
                                                                        Vec3ArgumentType.getPosArgument(context, "location"),
                                                                        RotationArgumentType.getRotation(context, "rotation"),
                                                                        posWithOrientation -> getMapVarsComponent(context).setSpawnPos(posWithOrientation)
                                                                )
                                                        )
                                                )
                                        )
                                )
                                .then(CommandManager.literal("spectatorSpawnPosition")
                                        .then(CommandManager.argument("location", Vec3ArgumentType.vec3())
                                                .then(CommandManager.argument("rotation", RotationArgumentType.rotation())
                                                        .executes(
                                                                context -> setPosWithOrientation(
                                                                        context.getSource(), "spectatorSpawnPosition",
                                                                        Vec3ArgumentType.getPosArgument(context, "location"),
                                                                        RotationArgumentType.getRotation(context, "rotation"),
                                                                        posWithOrientation -> getMapVarsComponent(context).setSpectatorSpawnPos(posWithOrientation)
                                                                )
                                                        )
                                                )
                                        )
                                )
                                .then(CommandManager.literal("readyArea")
                                        .then(CommandManager.argument("from", Vec3ArgumentType.vec3())
                                                .then(CommandManager.argument("to", Vec3ArgumentType.vec3())
                                                        .executes(
                                                                context -> setBox(
                                                                        context.getSource(), "readyArea",
                                                                        Vec3ArgumentType.getPosArgument(context, "from"),
                                                                        Vec3ArgumentType.getPosArgument(context, "to"),
                                                                        box -> getMapVarsComponent(context).setReadyArea(box)
                                                                )
                                                        )
                                                )
                                        )
                                )
                                .then(CommandManager.literal("playAreaOffset")
                                        .then(CommandManager.argument("offset", Vec3ArgumentType.vec3(true))
                                                .executes(
                                                        context -> setValue(
                                                                context.getSource(), "playAreaOffset",
                                                                BlockPos.ofFloored(Vec3ArgumentType.getVec3(context, "offset")),
                                                                blockPos -> getMapVarsComponent(context).setPlayAreaOffset(blockPos)
                                                        )
                                                )
                                        )
                                )
                                .then(CommandManager.literal("playArea")
                                        .then(CommandManager.argument("from", Vec3ArgumentType.vec3())
                                                .then(CommandManager.argument("to", Vec3ArgumentType.vec3())
                                                        .executes(
                                                                context -> setBox(
                                                                        context.getSource(), "playArea",
                                                                        Vec3ArgumentType.getPosArgument(context, "from"),
                                                                        Vec3ArgumentType.getPosArgument(context, "to"),
                                                                        box -> getMapVarsComponent(context).setPlayArea(box)
                                                                )
                                                        )
                                                )
                                        )
                                )
                                .then(CommandManager.literal("resetTemplateArea")
                                        .then(CommandManager.argument("from", Vec3ArgumentType.vec3())
                                                .then(CommandManager.argument("to", Vec3ArgumentType.vec3())
                                                        .executes(
                                                                context -> setBox(
                                                                        context.getSource(), "resetTemplateArea",
                                                                        Vec3ArgumentType.getPosArgument(context, "from"),
                                                                        Vec3ArgumentType.getPosArgument(context, "to"),
                                                                        box -> getMapVarsComponent(context).setResetTemplateArea(box)
                                                                )
                                                        )
                                                )
                                        )
                                )
                                .then(CommandManager.literal("resetPasteOffset")
                                        .then(CommandManager.argument("offset", Vec3ArgumentType.vec3(true))
                                                .executes(
                                                        context -> setValue(
                                                                context.getSource(), "resetPasteOffset",
                                                                BlockPos.ofFloored(Vec3ArgumentType.getVec3(context, "offset")),
                                                                blockPos -> getMapVarsComponent(context).setResetPasteOffset(blockPos)
                                                        )
                                                )
                                        )
                                )
                                .then(CommandManager.literal("hornBlockMapEffectId")
                                        .then(CommandManager.argument("id", StringArgumentType.string())
                                                .executes(
                                                        context -> setValue(
                                                                context.getSource(), "hornBlockMapEffectId",
                                                                StringArgumentType.getString(context, "id"),
                                                                id -> getMapVarsComponent(context).setHornBlockMapEffectId(id)
                                                        )
                                                )
                                        )
                                )
                                .then(CommandManager.literal("customMapHasTimeOfDay")
                                        .then(CommandManager.argument("value", BoolArgumentType.bool())
                                                .executes(context -> setValue(context.getSource(), "customMapHasTimeOfDay",
                                                        BoolArgumentType.getBool(context, "value"),
                                                        v -> getMapVarsComponent(context).setCustomMapHasTimeOfDay(v)))))
                                .then(CommandManager.literal("customMapTimeOfDay")
                                        .then(CommandManager.argument("value", IntegerArgumentType.integer(0))
                                                .executes(context -> setValue(context.getSource(), "customMapTimeOfDay",
                                                        IntegerArgumentType.getInteger(context, "value"),
                                                        v -> getMapVarsComponent(context).setCustomMapTimeOfDay(v)))))
                                .then(CommandManager.literal("customMapHasWeather")
                                        .then(CommandManager.argument("value", BoolArgumentType.bool())
                                                .executes(context -> setValue(context.getSource(), "customMapHasWeather",
                                                        BoolArgumentType.getBool(context, "value"),
                                                        v -> getMapVarsComponent(context).setCustomMapHasWeather(v)))))
                                .then(CommandManager.literal("customMapRaining")
                                        .then(CommandManager.argument("value", BoolArgumentType.bool())
                                                .executes(context -> setValue(context.getSource(), "customMapRaining",
                                                        BoolArgumentType.getBool(context, "value"),
                                                        v -> getMapVarsComponent(context).setCustomMapRaining(v)))))
                                .then(CommandManager.literal("customMapThundering")
                                        .then(CommandManager.argument("value", BoolArgumentType.bool())
                                                .executes(context -> setValue(context.getSource(), "customMapThundering",
                                                        BoolArgumentType.getBool(context, "value"),
                                                        v -> getMapVarsComponent(context).setCustomMapThundering(v)))))
                                .then(CommandManager.literal("customMapUniqueKeys")
                                        .then(CommandManager.argument("value", StringArgumentType.greedyString())
                                                .executes(context -> setValue(context.getSource(), "customMapUniqueKeys",
                                                        StringArgumentType.getString(context, "value"),
                                                        v -> getMapVarsComponent(context).setCustomMapUniqueKeys(v)))))
                                .then(CommandManager.literal("customMapGuaranteedKeys")
                                        .then(CommandManager.argument("value", StringArgumentType.greedyString())
                                                .executes(context -> setValue(context.getSource(), "customMapGuaranteedKeys",
                                                        StringArgumentType.getString(context, "value"),
                                                        v -> getMapVarsComponent(context).setCustomMapGuaranteedKeys(v)))))
                                .then(CommandManager.literal("customMapNumRoomKeys")
                                        .then(CommandManager.argument("value", IntegerArgumentType.integer(0))
                                                .executes(context -> setValue(context.getSource(), "customMapNumRoomKeys",
                                                        IntegerArgumentType.getInteger(context, "value"),
                                                        v -> getMapVarsComponent(context).setCustomMapNumRoomKeys(v)))))
                                .then(CommandManager.literal("customMapRoomKeyString")
                                        .then(CommandManager.argument("value", StringArgumentType.greedyString())
                                                .executes(context -> setValue(context.getSource(), "customMapRoomKeyString",
                                                        StringArgumentType.getString(context, "value"),
                                                        v -> getMapVarsComponent(context).setCustomMapRoomKeyString(v)))))
                                .then(CommandManager.literal("customMapUseRoomKeyList")
                                        .then(CommandManager.argument("value", BoolArgumentType.bool())
                                                .executes(context -> setValue(context.getSource(), "customMapUseRoomKeyList",
                                                        BoolArgumentType.getBool(context, "value"),
                                                        v -> getMapVarsComponent(context).setCustomMapUseRoomKeyList(v)))))
                                .then(CommandManager.literal("customMapRoomKeyList")
                                        .then(CommandManager.argument("value", StringArgumentType.greedyString())
                                                .executes(context -> setValue(context.getSource(), "customMapRoomKeyList",
                                                        StringArgumentType.getString(context, "value"),
                                                        v -> getMapVarsComponent(context).setCustomMapRoomKeyList(v)))))
                                .then(CommandManager.literal("lobbyHasTimeOfDay")
                                        .then(CommandManager.argument("value", BoolArgumentType.bool())
                                                .executes(context -> setValue(context.getSource(), "lobbyHasTimeOfDay",
                                                        BoolArgumentType.getBool(context, "value"),
                                                        v -> getMapVarsComponent(context).setLobbyHasTimeOfDay(v)))))
                                .then(CommandManager.literal("lobbyTimeOfDay")
                                        .then(CommandManager.argument("value", IntegerArgumentType.integer(0))
                                                .executes(context -> setValue(context.getSource(), "lobbyTimeOfDay",
                                                        IntegerArgumentType.getInteger(context, "value"),
                                                        v -> getMapVarsComponent(context).setLobbyTimeOfDay(v)))))
                        )
                        .then(CommandManager.literal("get")
                                .then(CommandManager.literal("gameMode").executes(context -> sendVar(context.getSource(), "gameMode",
                                        GameWorldComponent.KEY.get(context.getSource().getWorld()).getGameMode().identifier)))
                                .then(CommandManager.literal("mapEffect").executes(context -> sendVar(context.getSource(), "mapEffect",
                                        GameWorldComponent.KEY.get(context.getSource().getWorld()).getMapEffect().identifier)))
                                .then(CommandManager.literal("spawnPosition").executes(context -> sendVar(context.getSource(), "spawnPosition",
                                        getMapVarsComponent(context).getSpawnPos())))
                                .then(CommandManager.literal("spectatorSpawnPosition").executes(context -> sendVar(context.getSource(), "spectatorSpawnPosition",
                                        getMapVarsComponent(context).getSpectatorSpawnPos())))
                                .then(CommandManager.literal("readyArea").executes(context -> sendVar(context.getSource(), "readyArea",
                                        getMapVarsComponent(context).getReadyArea())))
                                .then(CommandManager.literal("playAreaOffset").executes(context -> sendVar(context.getSource(), "playAreaOffset",
                                        getMapVarsComponent(context).getPlayAreaOffset())))
                                .then(CommandManager.literal("playArea").executes(context -> sendVar(context.getSource(), "playArea",
                                        getMapVarsComponent(context).getPlayArea())))
                                .then(CommandManager.literal("resetTemplateArea").executes(context -> sendVar(context.getSource(), "resetTemplateArea",
                                        getMapVarsComponent(context).getResetTemplateArea())))
                                .then(CommandManager.literal("resetPasteOffset").executes(context -> sendVar(context.getSource(), "resetPasteOffset",
                                        getMapVarsComponent(context).getResetPasteOffset())))
                                .then(CommandManager.literal("hornBlockMapEffectId").executes(context -> sendVar(context.getSource(), "hornBlockMapEffectId",
                                        getMapVarsComponent(context).getHornBlockMapEffectId())))
                                .then(CommandManager.literal("customMapHasTimeOfDay")
                                        .executes(context -> sendVar(context.getSource(), "customMapHasTimeOfDay",
                                                getMapVarsComponent(context).isCustomMapHasTimeOfDay())))
                                .then(CommandManager.literal("customMapTimeOfDay")
                                        .executes(context -> sendVar(context.getSource(), "customMapTimeOfDay",
                                                getMapVarsComponent(context).getCustomMapTimeOfDay())))
                                .then(CommandManager.literal("customMapHasWeather")
                                        .executes(context -> sendVar(context.getSource(), "customMapHasWeather",
                                                getMapVarsComponent(context).isCustomMapHasWeather())))
                                .then(CommandManager.literal("customMapRaining")
                                        .executes(context -> sendVar(context.getSource(), "customMapRaining",
                                                getMapVarsComponent(context).isCustomMapRaining())))
                                .then(CommandManager.literal("customMapThundering")
                                        .executes(context -> sendVar(context.getSource(), "customMapThundering",
                                                getMapVarsComponent(context).isCustomMapThundering())))
                                .then(CommandManager.literal("customMapUniqueKeys")
                                        .executes(context -> sendVar(context.getSource(), "customMapUniqueKeys",
                                                getMapVarsComponent(context).getCustomMapUniqueKeys())))
                                .then(CommandManager.literal("customMapGuaranteedKeys")
                                        .executes(context -> sendVar(context.getSource(), "customMapGuaranteedKeys",
                                                getMapVarsComponent(context).getCustomMapGuaranteedKeys())))
                                .then(CommandManager.literal("customMapNumRoomKeys")
                                        .executes(context -> sendVar(context.getSource(), "customMapNumRoomKeys",
                                                getMapVarsComponent(context).getCustomMapNumRoomKeys())))
                                .then(CommandManager.literal("customMapRoomKeyString")
                                        .executes(context -> sendVar(context.getSource(), "customMapRoomKeyString",
                                                getMapVarsComponent(context).getCustomMapRoomKeyString())))
                                .then(CommandManager.literal("customMapUseRoomKeyList")
                                        .executes(context -> sendVar(context.getSource(), "customMapUseRoomKeyList",
                                                getMapVarsComponent(context).isCustomMapUseRoomKeyList())))
                                .then(CommandManager.literal("customMapRoomKeyList")
                                        .executes(context -> sendVar(context.getSource(), "customMapRoomKeyList",
                                                getMapVarsComponent(context).getCustomMapRoomKeyList())))
                                .then(CommandManager.literal("lobbyHasTimeOfDay")
                                        .executes(context -> sendVar(context.getSource(), "lobbyHasTimeOfDay",
                                                getMapVarsComponent(context).isLobbyHasTimeOfDay())))
                                .then(CommandManager.literal("lobbyTimeOfDay")
                                        .executes(context -> sendVar(context.getSource(), "lobbyTimeOfDay",
                                                getMapVarsComponent(context).getLobbyTimeOfDay())))
                        )
        );
    }

    private static @NotNull MapVariablesWorldComponent getMapVarsComponent(CommandContext<ServerCommandSource> context) {
        return MapVariablesWorldComponent.KEY.get(context.getSource().getWorld());
    }

    private static int sendHelp(ServerCommandSource source) {
        source.sendMessage(Text.translatable("wathe.map_variables.help"));
        return 1;
    }

    private static int sendVar(ServerCommandSource source, String var, Object toString) {
        source.sendMessage(Text.literal("Variable " + var + " is " + toString));
        return 1;
    }

    private static int setDefaultGameModeAndMapEffect(ServerCommandSource source, GameMode gameMode, MapEffect mapEffect) {
        GameWorldComponent gameWorldComponent = GameWorldComponent.KEY.get(source.getWorld());
        if (gameWorldComponent.isRunning()) {
            source.sendError(Text.translatable("game.start_error.game_running"));
            return -1;
        }
        if (gameMode == WatheGameModes.LOOSE_ENDS || gameMode == WatheGameModes.DISCOVERY || mapEffect == WatheMapEffects.HARPY_EXPRESS_SUNDOWN || mapEffect == WatheMapEffects.HARPY_EXPRESS_DAY) {
            return Wathe.executeSupporterCommand(source, () -> setGameModeAndMapEffect(source, gameMode, mapEffect, gameWorldComponent));
        } else {
            setGameModeAndMapEffect(source, gameMode, mapEffect, gameWorldComponent);
            return 1;
        }
    }

    private static void setGameModeAndMapEffect(ServerCommandSource source, GameMode gameMode, MapEffect mapEffect, GameWorldComponent gameWorldComponent) {
        gameWorldComponent.setGameMode(gameMode);
        gameWorldComponent.setMapEffect(mapEffect);
        mapEffect.initializeMapEffects(source.getWorld(), source.getWorld().getPlayers());
    }

    private static <T> int setValue(ServerCommandSource source, String valueName, T value, Consumer<T> consumer) {
        consumer.accept(value);
        source.sendMessage(Text.translatable("wathe.map_variables.set", valueName, value.toString()));
        return 1;
    }

    private static int setPosWithOrientation(ServerCommandSource source, String valueName, PosArgument location, PosArgument rotation, Consumer<MapVariablesWorldComponent.PosWithOrientation> consumer) {
        Vec3d absolutePos = location.toAbsolutePos(source);
        Vec2f absoluteRotation = rotation.toAbsoluteRotation(source);
        setValue(source, valueName, new MapVariablesWorldComponent.PosWithOrientation(absolutePos, absoluteRotation.y, absoluteRotation.x), consumer);
        return 1;
    }

    private static int setBox(ServerCommandSource source, String valueName, PosArgument from, PosArgument to, Consumer<Box> consumer) {
        setValue(source, valueName, new Box(from.toAbsolutePos(source), to.toAbsolutePos(source)), consumer);
        return 1;
    }

}
