package com.mayo.customizableplayerspawn.neoforge;

import com.mayo.customizableplayerspawn.CustomizablePlayerSpawnCommon;
import com.mayo.customizableplayerspawn.PlayerSpawnMarkerBlock;
import com.mayo.customizableplayerspawn.SpawnStructureInstance;
import com.mayo.customizableplayerspawn.command.CustomizablePlayerSpawnCommands;
import com.mayo.customizableplayerspawn.protection.StructureProtectionService;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(CustomizablePlayerSpawnCommon.MODID)
public final class CustomizablePlayerSpawnNeoForge {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(CustomizablePlayerSpawnCommon.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(CustomizablePlayerSpawnCommon.MODID);

    public static final DeferredBlock<Block> PLAYER_SPAWN_MARKER = BLOCKS.register("player_spawn_marker", PlayerSpawnMarkerBlock::new);
    public static final DeferredItem<BlockItem> PLAYER_SPAWN_MARKER_ITEM = ITEMS.registerSimpleBlockItem("player_spawn_marker", PLAYER_SPAWN_MARKER);

    public CustomizablePlayerSpawnNeoForge(IEventBus modEventBus) {
        CustomizablePlayerSpawnCommon.init(new NeoForgePlatformServices());

        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        modEventBus.addListener(this::addCreative);

        NeoForge.EVENT_BUS.register(this);
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
            event.accept(PLAYER_SPAWN_MARKER_ITEM);
        }
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        CustomizablePlayerSpawnCommon.spawnStructureManager().onServerStarting(event.getServer());
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        CustomizablePlayerSpawnCommon.spawnStructureManager().onServerStarted(event.getServer());
    }

    @SubscribeEvent
    public void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CustomizablePlayerSpawnCommon.spawnStructureManager().onPlayerLoggedIn(player);
        }
    }

    @SubscribeEvent
    public void onPlayerRespawnPosition(PlayerRespawnPositionEvent event) {
        if (event.isFromEndFight()) {
            return;
        }

        ServerPlayer player = (ServerPlayer) event.getEntity();
        Optional<SpawnStructureInstance.ResolvedSpawn> resolvedSpawn =
                CustomizablePlayerSpawnCommon.spawnStructureManager().resolveRespawnSpawn(player, false);
        if (resolvedSpawn.isEmpty()) {
            return;
        }

        SpawnStructureInstance.ResolvedSpawn spawn = resolvedSpawn.get();
        CustomizablePlayerSpawnCommon.spawnStructureManager().applyRespawnPosition(player, spawn);
        event.setDimensionTransition(new DimensionTransition(
                spawn.level(),
                spawn.teleportPosition(),
                Vec3.ZERO,
                spawn.spawnAngle(),
                0.0F,
                DimensionTransition.DO_NOTHING
        ));
        event.setCopyOriginalSpawnPosition(false);
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        CustomizablePlayerSpawnCommon.spawnStructureManager().onServerTickEnd();
    }

    @SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        CustomizablePlayerSpawnCommands.register(event.getDispatcher());
    }

    @SubscribeEvent
    public void onBlockBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player
                && event.getLevel() instanceof ServerLevel level
                && !StructureProtectionService.canBreakBlock(player, level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof ServerPlayer player
                && event.getLevel() instanceof ServerLevel level
                && !StructureProtectionService.canPlaceBlock(player, level, event.getPos())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        boolean canUse = StructureProtectionService.canUseBlock(player, level, event.getPos());
        boolean canPlace = StructureProtectionService.canPlaceBlock(player, level, event.getHitVec().getBlockPos().relative(event.getHitVec().getDirection()));
        if (!canUse || !canPlace) {
            event.setUseBlock(TriState.FALSE);
            event.setUseItem(TriState.FALSE);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onExplosionDetonate(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) {
            event.getAffectedBlocks().removeIf(pos -> !StructureProtectionService.canExplosionAffect(level, pos));
        }
    }

    @SubscribeEvent
    public void onFluidPlaceBlock(BlockEvent.FluidPlaceBlockEvent event) {
        if (event.getLevel() instanceof ServerLevel level && !StructureProtectionService.canFluidAffect(level, event.getPos())) {
            event.setNewState(event.getOriginalState());
        }
    }
}
