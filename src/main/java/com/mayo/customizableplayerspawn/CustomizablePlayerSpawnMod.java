package com.mayo.customizableplayerspawn;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class CustomizablePlayerSpawnMod implements ModInitializer {
    public static final String MODID = "customizableplayerspawn";
    public static final Logger LOGGER = LoggerFactory.getLogger(MODID);

    public static final Identifier PLAYER_SPAWN_MARKER_ID = id("player_spawn_marker");
    public static final Block PLAYER_SPAWN_MARKER = registerMarkerBlock();
    public static final BlockItem PLAYER_SPAWN_MARKER_ITEM = registerMarkerItem();

    @Override
    public void onInitialize() {
        Config.load();
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS)
                .register(entries -> entries.accept(PLAYER_SPAWN_MARKER_ITEM));
        SpawnStructureManager.registerEvents();
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    private static Block registerMarkerBlock() {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, PLAYER_SPAWN_MARKER_ID);
        Block block = new PlayerSpawnMarkerBlock(BlockBehaviour.Properties.of()
                .setId(key)
                .mapColor(MapColor.COLOR_RED)
                .strength(1.0F)
                .sound(SoundType.METAL));
        return Registry.register(BuiltInRegistries.BLOCK, PLAYER_SPAWN_MARKER_ID, block);
    }

    private static BlockItem registerMarkerItem() {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, PLAYER_SPAWN_MARKER_ID);
        BlockItem item = new BlockItem(
                PLAYER_SPAWN_MARKER,
                new Item.Properties().setId(key).useBlockDescriptionPrefix()
        );
        return Registry.register(BuiltInRegistries.ITEM, PLAYER_SPAWN_MARKER_ID, item);
    }
}
