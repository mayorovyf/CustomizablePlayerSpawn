package com.mayo.customizableplayerspawn;

import com.mojang.serialization.Codec;
import java.util.Optional;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;

public class SpawnStructureSavedData extends SavedData {
    private static final String FILE_ID = CustomizablePlayerSpawnMod.MODID + "_spawn_structure";
    private static final String GENERATED_TAG = "generated";
    private static final String DIMENSION_TAG = "dimension";
    private static final String SPAWN_X_TAG = "spawnX";
    private static final String SPAWN_Y_TAG = "spawnY";
    private static final String SPAWN_Z_TAG = "spawnZ";
    private static final String SPAWN_ANGLE_TAG = "spawnAngle";
    private static final String ORIGIN_X_TAG = "originX";
    private static final String ORIGIN_Y_TAG = "originY";
    private static final String ORIGIN_Z_TAG = "originZ";
    private static final String INITIAL_SPAWN_PLAYERS_TAG = "initialSpawnPlayers";
    private static final Codec<SpawnStructureSavedData> CODEC = CompoundTag.CODEC.xmap(
            SpawnStructureSavedData::load,
            SpawnStructureSavedData::save
    );
    private static final SavedDataType<SpawnStructureSavedData> TYPE = new SavedDataType<>(
            FILE_ID,
            SpawnStructureSavedData::new,
            CODEC,
            null
    );

    private boolean generated;
    private String dimensionId = Level.OVERWORLD.identifier().toString();
    private BlockPos spawnPos = BlockPos.ZERO;
    private float spawnAngle;
    private BlockPos structureOrigin = BlockPos.ZERO;
    private final Set<UUID> initialSpawnPlayers = new LinkedHashSet<>();

    public static SpawnStructureSavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    private static SpawnStructureSavedData load(CompoundTag tag) {
        SpawnStructureSavedData data = new SpawnStructureSavedData();
        data.generated = tag.getBooleanOr(GENERATED_TAG, false);
        data.dimensionId = tag.getStringOr(DIMENSION_TAG, Level.OVERWORLD.identifier().toString());
        data.spawnPos = new BlockPos(
                tag.getIntOr(SPAWN_X_TAG, 0),
                tag.getIntOr(SPAWN_Y_TAG, 0),
                tag.getIntOr(SPAWN_Z_TAG, 0)
        );
        data.spawnAngle = tag.getFloatOr(SPAWN_ANGLE_TAG, 0.0F);
        data.structureOrigin = new BlockPos(
                tag.getIntOr(ORIGIN_X_TAG, 0),
                tag.getIntOr(ORIGIN_Y_TAG, 0),
                tag.getIntOr(ORIGIN_Z_TAG, 0)
        );
        long[] playerUuids = tag.getLongArray(INITIAL_SPAWN_PLAYERS_TAG).orElseGet(() -> new long[0]);
        for (int index = 0; index + 1 < playerUuids.length; index += 2) {
            data.initialSpawnPlayers.add(new UUID(playerUuids[index], playerUuids[index + 1]));
        }
        return data;
    }

    private CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean(GENERATED_TAG, generated);
        tag.putString(DIMENSION_TAG, dimensionId);
        tag.putInt(SPAWN_X_TAG, spawnPos.getX());
        tag.putInt(SPAWN_Y_TAG, spawnPos.getY());
        tag.putInt(SPAWN_Z_TAG, spawnPos.getZ());
        tag.putFloat(SPAWN_ANGLE_TAG, spawnAngle);
        tag.putInt(ORIGIN_X_TAG, structureOrigin.getX());
        tag.putInt(ORIGIN_Y_TAG, structureOrigin.getY());
        tag.putInt(ORIGIN_Z_TAG, structureOrigin.getZ());
        long[] playerUuids = new long[initialSpawnPlayers.size() * 2];
        int index = 0;
        for (UUID uuid : initialSpawnPlayers) {
            playerUuids[index++] = uuid.getMostSignificantBits();
            playerUuids[index++] = uuid.getLeastSignificantBits();
        }
        tag.putLongArray(INITIAL_SPAWN_PLAYERS_TAG, playerUuids);
        return tag;
    }

    public boolean isGenerated() {
        return generated;
    }

    public boolean hasInitialSpawnBeenApplied(UUID playerUuid) {
        return initialSpawnPlayers.contains(playerUuid);
    }

    public void markInitialSpawnApplied(UUID playerUuid) {
        if (initialSpawnPlayers.add(playerUuid)) {
            setDirty();
        }
    }

    public void setGenerated(ResourceKey<Level> dimension, BlockPos spawnPos, float spawnAngle, BlockPos structureOrigin) {
        this.generated = true;
        this.dimensionId = dimension.identifier().toString();
        this.spawnPos = spawnPos.immutable();
        this.spawnAngle = spawnAngle;
        this.structureOrigin = structureOrigin.immutable();
        setDirty();
    }

    public Optional<ResolvedSpawn> resolve(MinecraftServer server) {
        if (!generated) {
            return Optional.empty();
        }

        Identifier dimensionLocation = Identifier.tryParse(dimensionId);
        if (dimensionLocation == null) {
            return Optional.empty();
        }

        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, dimensionLocation));
        if (level == null) {
            return Optional.empty();
        }

        return Optional.of(new ResolvedSpawn(level, spawnPos, spawnAngle, structureOrigin));
    }

    public record ResolvedSpawn(ServerLevel level, BlockPos spawnPos, float spawnAngle, BlockPos structureOrigin) {
        public Vec3 teleportPosition() {
            return Vec3.atBottomCenterOf(spawnPos);
        }
    }
}
