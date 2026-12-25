package dev.doctor4t.wathe.world;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtSizeTracker;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Validates saved map settings before a world can load and subsequently save them. */
public final class MapVariablesStorage {
    private MapVariablesStorage() {}

    public static NbtCompound read(Path file) throws IOException {
        final NbtCompound root;
        try {
            root = NbtIo.readCompressed(file, NbtSizeTracker.ofUnlimitedBytes());
        } catch (IOException e) {
            throw new IOException("Cannot read saved map variables from '" + file
                    + "'; map load cancelled to protect saved data. Restore the component file from a backup"
                    + " or configure a new map as the primary world first.", e);
        }
        NbtCompound components = root.getCompound("data").getCompound("cardinal_components");
        if (!components.contains("wathe:mapvariables", NbtElement.COMPOUND_TYPE)) {
            throw new IOException("Missing or invalid wathe:mapvariables in '" + file
                    + "'; map load cancelled to protect saved data. Restore the component file from a backup"
                    + " or configure a new map as the primary world first.");
        }
        NbtCompound variables = components.getCompound("wathe:mapvariables");
        List<String> errors = validate(variables);
        if (!errors.isEmpty()) {
            throw new IOException("Invalid saved map variables in '" + file + "': "
                    + String.join(", ", errors) + "; map load cancelled to protect saved data.");
        }
        return variables;
    }

    static List<String> validate(NbtCompound tag) {
        List<String> errors = new ArrayList<>();
        for (String name : List.of("spawnPos", "spectatorSpawnPos")) {
            for (String suffix : List.of("X", "Y", "Z", "Yaw", "Pitch")) {
                numeric(tag, name + suffix, true, errors);
            }
        }
        for (String name : List.of("readyArea", "playArea", "resetTemplateArea")) {
            for (String suffix : List.of("MinX", "MinY", "MinZ", "MaxX", "MaxY", "MaxZ")) {
                numeric(tag, name + suffix, true, errors);
            }
        }
        for (String name : List.of("playAreaOffset", "resetPasteOffset")) {
            for (String suffix : List.of("X", "Y", "Z")) {
                typed(tag, name + suffix, NbtElement.INT_TYPE, true, errors);
            }
        }
        // Later additions remain optional so older configured maps still load.
        for (String name : List.of("hornBlockMapEffectId", "customMapUniqueKeys",
                "customMapGuaranteedKeys", "customMapRoomKeyString", "customMapRoomKeyList")) {
            typed(tag, name, NbtElement.STRING_TYPE, false, errors);
        }
        for (String name : List.of("customMapHasTimeOfDay", "customMapHasWeather",
                "customMapRaining", "customMapThundering", "customMapUseRoomKeyList")) {
            typed(tag, name, NbtElement.BYTE_TYPE, false, errors);
            if (tag.contains(name, NbtElement.BYTE_TYPE) && tag.getByte(name) != 0 && tag.getByte(name) != 1) {
                errors.add(name + " must be 0 or 1");
            }
        }
        for (String name : List.of("customMapTimeOfDay", "customMapNumRoomKeys")) {
            typed(tag, name, NbtElement.INT_TYPE, false, errors);
        }
        return errors;
    }

    private static void numeric(NbtCompound tag, String name, boolean required, List<String> errors) {
        typed(tag, name, NbtElement.NUMBER_TYPE, required, errors);
        if (tag.contains(name, NbtElement.NUMBER_TYPE) && !Double.isFinite(tag.getDouble(name))) {
            errors.add(name + " must be finite");
        }
        if ((name.endsWith("Yaw") || name.endsWith("Pitch"))
                && tag.contains(name, NbtElement.NUMBER_TYPE) && !Float.isFinite(tag.getFloat(name))) {
            errors.add(name + " must fit a finite float");
        }
    }

    private static void typed(NbtCompound tag, String name, int type, boolean required, List<String> errors) {
        if (!tag.contains(name)) {
            if (required) errors.add(name + " is missing");
        } else if (!tag.contains(name, type)) {
            errors.add(name + " has an invalid NBT type (expected " + type + ")");
        }
    }
}
