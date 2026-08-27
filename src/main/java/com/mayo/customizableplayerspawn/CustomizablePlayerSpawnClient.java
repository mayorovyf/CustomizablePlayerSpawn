package com.mayo.customizableplayerspawn;

import net.fabricmc.api.ClientModInitializer;

public final class CustomizablePlayerSpawnClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        // Client-only hooks are intentionally empty. Fabric does not require a client
        // entry point for the server-side spawn logic or the marker block model.
    }
}
