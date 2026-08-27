package com.mayo.customizableplayerspawn;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public final class Config {
    private static final List<ConfigValue<?>> VALUES = new ArrayList<>();

    public static final ConfigValue<String> TARGET_DIMENSION = string(
            "targetDimension", "minecraft:the_end", Config::validateIdentifier,
            "Dimension where the configured start spawn is created. Example: minecraft:overworld"
    );
    public static final ConfigValue<List<String>> ALLOWED_BIOMES = stringList(
            "allowedBiomes", List.of(), Config::validateIdentifier,
            "Allowed biome ids for the start search. Leave empty to allow any biome."
    );
    public static final ConfigValue<String> SELECTED_PROFILE = string(
            "selectedProfile", "", value -> true,
            "Optional profile id from config/customizableplayerspawn/profiles. Leave empty for priority selection."
    );
    public static final ConfigValue<String> STRUCTURE_TEMPLATE = string(
            "structureTemplate", "minecraft:end_city/ship",
            value -> value.isBlank() || validateIdentifier(value),
            "Structure template id. Leave empty together with externalStructureFile to disable placement."
    );
    public static final ConfigValue<String> EXTERNAL_STRUCTURE_FILE = string(
            "externalStructureFile", "", Config::validateOptionalExternalStructureFile,
            "Optional .nbt path relative to config/customizableplayerspawn/structures."
    );
    public static final ConfigValue<String> SPAWN_MARKER_BLOCK = string(
            "spawnMarkerBlock", CustomizablePlayerSpawnMod.MODID + ":player_spawn_marker",
            value -> value.isBlank() || validateIdentifier(value),
            "Optional block id used as the spawn anchor inside the structure."
    );
    public static final ConfigValue<Boolean> REMOVE_SPAWN_MARKER_BLOCK = bool(
            "removeSpawnMarkerBlock", true,
            "Remove the configured marker block after placing the structure."
    );
    public static final ConfigValue<String> DATA_MARKER = string(
            "dataMarker", "Elytra", value -> true,
            "Optional DATA structure marker name used as a spawn anchor."
    );
    public static final ConfigValue<Integer> SEARCH_RADIUS = integer(
            "searchRadius", 0, 0, 30_000_000,
            "Maximum search radius in blocks around 0 0."
    );
    public static final ConfigValue<Integer> SEARCH_ATTEMPTS = integer(
            "searchAttempts", 1, 1, 100_000,
            "Number of candidate positions checked before placement fails."
    );
    public static final ConfigValue<String> SURFACE_SEARCH_MODE = string(
            "surfaceSearchMode", SurfaceSearchMode.HEIGHTMAP.name(),
            value -> SurfaceSearchMode.tryParse(value).isPresent(),
            "Placement height mode: HEIGHTMAP, SMART, or ABSOLUTE_Y."
    );
    public static final ConfigValue<Integer> ABSOLUTE_Y = integer(
            "absoluteY", 96, Integer.MIN_VALUE, Integer.MAX_VALUE,
            "Base Y used by ABSOLUTE_Y mode."
    );
    public static final ConfigValue<Integer> PLACEMENT_Y = integer(
            "placementY", 0, Integer.MIN_VALUE, Integer.MAX_VALUE,
            "Y offset from the selected surface."
    );
    public static final ConfigValue<Integer> SURFACE_Y_OFFSET = integer(
            "surfaceYOffset", 0, Integer.MIN_VALUE, Integer.MAX_VALUE,
            "Additional legacy Y offset."
    );
    public static final ConfigValue<Integer> SMART_SEARCH_TOP_OFFSET = integer(
            "smartSearchTopOffset", 0, Integer.MIN_VALUE, Integer.MAX_VALUE,
            "Top-bound offset for SMART surface scanning."
    );
    public static final ConfigValue<Integer> SMART_SEARCH_BOTTOM_OFFSET = integer(
            "smartSearchBottomOffset", 0, Integer.MIN_VALUE, Integer.MAX_VALUE,
            "Bottom-bound offset for SMART surface scanning."
    );
    public static final ConfigValue<Integer> MAX_SURFACE_STEP = integer(
            "maxSurfaceStep", 3, 0, Integer.MAX_VALUE,
            "Maximum height difference over the checked footprint."
    );
    public static final ConfigValue<Boolean> ALLOW_FLUIDS_BELOW = bool(
            "allowFluidsBelow", false, "Allow fluids as supporting floor blocks."
    );
    public static final ConfigValue<Boolean> ALLOW_REPLACEABLE_AT_FEET = bool(
            "allowReplaceableAtFeet", true, "Allow replaceable blocks at feet level."
    );
    public static final ConfigValue<Boolean> ALLOW_REPLACEABLE_AT_HEAD = bool(
            "allowReplaceableAtHead", true, "Allow replaceable blocks at head level."
    );
    public static final ConfigValue<List<String>> FORBIDDEN_SURFACE_BLOCKS = stringList(
            "forbiddenSurfaceBlocks", List.of("minecraft:lava", "minecraft:magma_block"),
            Config::validateIdentifier,
            "Block ids that cannot be used as supporting surface blocks."
    );
    public static final ConfigValue<String> TERRAIN_PREPARATION_MODE = string(
            "terrainPreparationMode", TerrainPreparationMode.NONE.name(),
            value -> TerrainPreparationMode.tryParse(value).isPresent(),
            "Terrain preparation mode: NONE or ISLAND."
    );
    public static final ConfigValue<Integer> TERRAIN_PADDING = integer(
            "terrainPadding", 10, 0, 64, "Horizontal padding used by ISLAND preparation."
    );
    public static final ConfigValue<String> TERRAIN_TOP_BLOCK = string(
            "terrainTopBlock", "minecraft:grass_block", Config::validateBlockIdentifier,
            "Top block used by ISLAND terrain preparation."
    );
    public static final ConfigValue<String> TERRAIN_FILL_BLOCK = string(
            "terrainFillBlock", "minecraft:dirt", Config::validateBlockIdentifier,
            "Subsurface block used by ISLAND terrain preparation."
    );
    public static final ConfigValue<String> TERRAIN_CORE_BLOCK = string(
            "terrainCoreBlock", "minecraft:stone", Config::validateBlockIdentifier,
            "Deep core block used by ISLAND terrain preparation."
    );
    public static final ConfigValue<Boolean> TERRAIN_EDGE_NOISE = bool(
            "terrainEdgeNoise", true, "Use deterministic noise around ISLAND terrain edges."
    );
    public static final ConfigValue<Boolean> CLEAR_STRUCTURE_VOLUME = bool(
            "clearStructureVolume", true, "Clear the occupied structure volume before placement."
    );
    public static final ConfigValue<Integer> CLEAR_VOLUME_PADDING = integer(
            "clearVolumePadding", 2, 0, 32, "Extra clearance around the structure volume."
    );
    public static final ConfigValue<Boolean> FILL_SUPPORT_VOIDS = bool(
            "fillSupportVoids", true, "Fill small voids under real structure support columns."
    );
    public static final ConfigValue<Integer> SUPPORT_VOID_MAX_FILL_DEPTH = integer(
            "supportVoidMaxFillDepth", 8, 0, 32, "Maximum support-void fill depth."
    );
    public static final ConfigValue<Integer> ISLAND_MAX_DROP = integer(
            "islandMaxDrop", 8, 0, 64, "Maximum drop from the structure floor to the ISLAND edge."
    );
    public static final ConfigValue<Integer> ISLAND_EDGE_FALLOFF = integer(
            "islandEdgeFalloff", 6, 1, 64, "Width of the main ISLAND edge slope."
    );
    public static final ConfigValue<Integer> SPAWN_OFFSET_X = integer(
            "spawnOffsetX", 0, Integer.MIN_VALUE, Integer.MAX_VALUE, "Spawn X offset from the anchor."
    );
    public static final ConfigValue<Integer> SPAWN_OFFSET_Y = integer(
            "spawnOffsetY", -1, Integer.MIN_VALUE, Integer.MAX_VALUE, "Spawn Y offset from the anchor."
    );
    public static final ConfigValue<Integer> SPAWN_OFFSET_Z = integer(
            "spawnOffsetZ", 1, Integer.MIN_VALUE, Integer.MAX_VALUE, "Spawn Z offset from the anchor."
    );
    public static final ConfigValue<Integer> SPAWN_ANGLE = integer(
            "spawnAngle", 180, -360, 360, "Yaw angle used for the saved spawn."
    );

    private Config() {
    }

    public static synchronized void load() {
        Path configPath = FabricLoader.getInstance().getConfigDir().resolve(CustomizablePlayerSpawnMod.MODID + "-common.toml");
        try {
            Files.createDirectories(configPath.getParent());
        } catch (IOException exception) {
            CustomizablePlayerSpawnMod.LOGGER.error("Unable to create the configuration directory for {}.", configPath, exception);
            return;
        }

        try (CommentedFileConfig config = CommentedFileConfig.builder(configPath).build()) {
            config.load();
            for (ConfigValue<?> value : VALUES) {
                value.load(config);
            }
            config.save();
        } catch (RuntimeException exception) {
            CustomizablePlayerSpawnMod.LOGGER.error("Unable to load configuration {}. Defaults will be used.", configPath, exception);
            VALUES.forEach(ConfigValue::reset);
        }
    }

    public static ResourceKey<Level> targetDimensionKey() {
        return ResourceKey.create(Registries.DIMENSION, parseIdentifier(TARGET_DIMENSION.get(), Level.OVERWORLD.identifier()));
    }

    public static Identifier structureTemplateId() {
        return parseIdentifier(STRUCTURE_TEMPLATE.get(), CustomizablePlayerSpawnMod.id("start_spawn"));
    }

    public static boolean hasStructureTemplate() {
        return !STRUCTURE_TEMPLATE.get().trim().isEmpty();
    }

    public static boolean hasExternalStructureFile() {
        return !EXTERNAL_STRUCTURE_FILE.get().trim().isEmpty();
    }

    public static boolean usesStructurePlacement() {
        return hasExternalStructureFile() || hasStructureTemplate();
    }

    public static String externalStructureFileName() {
        return EXTERNAL_STRUCTURE_FILE.get().trim();
    }

    public static Path externalStructureBaseDirectory() {
        return FabricLoader.getInstance().getConfigDir().resolve(CustomizablePlayerSpawnMod.MODID).resolve("structures");
    }

    public static Optional<Path> externalStructureTemplatePath() {
        return resolveExternalStructurePath(EXTERNAL_STRUCTURE_FILE.get());
    }

    public static String spawnMarkerBlockName() {
        return SPAWN_MARKER_BLOCK.get().trim();
    }

    public static Set<Identifier> allowedBiomeIds() {
        return resourceLocationSet(ALLOWED_BIOMES.get());
    }

    public static boolean allowsAnyBiome() {
        return ALLOWED_BIOMES.get().isEmpty();
    }

    public static SurfaceSearchMode surfaceSearchMode() {
        return SurfaceSearchMode.byName(SURFACE_SEARCH_MODE.get());
    }

    public static Set<Identifier> forbiddenSurfaceBlockIds() {
        return resourceLocationSet(FORBIDDEN_SURFACE_BLOCKS.get());
    }

    public static TerrainPreparationMode terrainPreparationMode() {
        return TerrainPreparationMode.byName(TERRAIN_PREPARATION_MODE.get());
    }

    public static BlockState terrainTopBlockState() {
        return blockStateByName(TERRAIN_TOP_BLOCK.get(), Blocks.GRASS_BLOCK);
    }

    public static BlockState terrainFillBlockState() {
        return blockStateByName(TERRAIN_FILL_BLOCK.get(), Blocks.DIRT);
    }

    public static BlockState terrainCoreBlockState() {
        return blockStateByName(TERRAIN_CORE_BLOCK.get(), Blocks.STONE);
    }

    public static String dataMarkerName() {
        return DATA_MARKER.get().trim();
    }

    public static float spawnAngle() {
        return SPAWN_ANGLE.get().floatValue();
    }

    private static Set<Identifier> resourceLocationSet(List<String> entries) {
        Set<Identifier> ids = new LinkedHashSet<>();
        for (String entry : entries) {
            Identifier id = Identifier.tryParse(entry);
            if (id != null) {
                ids.add(id);
            }
        }
        return ids;
    }

    private static Identifier parseIdentifier(String value, Identifier fallback) {
        Identifier parsed = Identifier.tryParse(value);
        return parsed != null ? parsed : fallback;
    }

    private static Optional<Path> resolveExternalStructurePath(String value) {
        String normalizedFileName = normalizeExternalStructureFileName(value);
        if (normalizedFileName.isEmpty()) {
            return Optional.empty();
        }

        try {
            Path relativePath = Paths.get(normalizedFileName).normalize();
            if (relativePath.isAbsolute() || relativePath.startsWith("..")) {
                return Optional.empty();
            }
            return Optional.of(externalStructureBaseDirectory().resolve(relativePath).normalize());
        } catch (InvalidPathException exception) {
            return Optional.empty();
        }
    }

    private static String normalizeExternalStructureFileName(String value) {
        String trimmed = value.trim();
        if (trimmed.isEmpty()) {
            return "";
        }
        return trimmed.endsWith(".nbt") ? trimmed : trimmed + ".nbt";
    }

    private static boolean validateIdentifier(String value) {
        return Identifier.tryParse(value) != null;
    }

    private static boolean validateOptionalExternalStructureFile(String value) {
        return value.isBlank() || resolveExternalStructurePath(value).isPresent();
    }

    private static boolean validateBlockIdentifier(String value) {
        Identifier id = Identifier.tryParse(value);
        return id != null && BuiltInRegistries.BLOCK.containsKey(id);
    }

    private static BlockState blockStateByName(String name, Block fallback) {
        Identifier id = Identifier.tryParse(name);
        if (id == null) {
            return fallback.defaultBlockState();
        }
        return BuiltInRegistries.BLOCK.getOptional(id)
                .map(Block::defaultBlockState)
                .orElseGet(fallback::defaultBlockState);
    }

    private static ConfigValue<String> string(String key, String defaultValue, Predicate<String> validator, String comment) {
        return register(new ConfigValue<>(key, defaultValue, raw -> {
            if (raw instanceof String string && validator.test(string)) {
                return Optional.of(string);
            }
            return Optional.empty();
        }, comment));
    }

    private static ConfigValue<Boolean> bool(String key, boolean defaultValue, String comment) {
        return register(new ConfigValue<>(key, defaultValue, raw -> raw instanceof Boolean value
                ? Optional.of(value)
                : Optional.empty(), comment));
    }

    private static ConfigValue<Integer> integer(String key, int defaultValue, int min, int max, String comment) {
        return register(new ConfigValue<>(key, defaultValue, raw -> {
            if (!(raw instanceof Number number)) {
                return Optional.empty();
            }
            long value = number.longValue();
            if (value < min || value > max) {
                return Optional.empty();
            }
            return Optional.of((int) value);
        }, comment));
    }

    private static ConfigValue<List<String>> stringList(
            String key,
            List<String> defaultValue,
            Predicate<String> validator,
            String comment
    ) {
        return register(new ConfigValue<>(key, List.copyOf(defaultValue), raw -> {
            if (!(raw instanceof List<?> list)) {
                return Optional.empty();
            }
            List<String> values = new ArrayList<>();
            for (Object entry : list) {
                if (!(entry instanceof String string) || !validator.test(string)) {
                    return Optional.empty();
                }
                values.add(string);
            }
            return Optional.of(List.copyOf(values));
        }, comment));
    }

    private static <T> ConfigValue<T> register(ConfigValue<T> value) {
        VALUES.add(value);
        return value;
    }

    public static final class ConfigValue<T> {
        private final String key;
        private final T defaultValue;
        private final Function<Object, Optional<T>> decoder;
        private final String comment;
        private T value;

        private ConfigValue(String key, T defaultValue, Function<Object, Optional<T>> decoder, String comment) {
            this.key = key;
            this.defaultValue = defaultValue;
            this.decoder = decoder;
            this.comment = comment;
            this.value = defaultValue;
        }

        public T get() {
            return value;
        }

        private void load(CommentedFileConfig config) {
            Object raw = config.get(key);
            Optional<T> decoded = raw == null ? Optional.empty() : decoder.apply(raw);
            if (decoded.isPresent()) {
                value = decoded.get();
            } else {
                value = defaultValue;
                config.set(key, defaultValue);
                if (raw != null) {
                    CustomizablePlayerSpawnMod.LOGGER.warn("Invalid value for config key {}; restored default {}.", key, defaultValue);
                }
            }
            config.setComment(key, comment);
        }

        private void reset() {
            value = defaultValue;
        }
    }

    public enum SurfaceSearchMode {
        HEIGHTMAP,
        SMART,
        ABSOLUTE_Y;

        public static SurfaceSearchMode byName(String name) {
            return tryParse(name).orElse(HEIGHTMAP);
        }

        public static Optional<SurfaceSearchMode> tryParse(String name) {
            if (name != null) {
                for (SurfaceSearchMode mode : values()) {
                    if (mode.name().equalsIgnoreCase(name.trim())) {
                        return Optional.of(mode);
                    }
                }
            }
            return Optional.empty();
        }
    }

    public enum TerrainPreparationMode {
        NONE,
        ISLAND;

        public static TerrainPreparationMode byName(String name) {
            return tryParse(name).orElse(NONE);
        }

        public static Optional<TerrainPreparationMode> tryParse(String name) {
            if (name != null) {
                for (TerrainPreparationMode mode : values()) {
                    if (mode.name().equalsIgnoreCase(name.trim())) {
                        return Optional.of(mode);
                    }
                }
            }
            return Optional.empty();
        }
    }
}
