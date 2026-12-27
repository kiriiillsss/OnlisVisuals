package io.github.kiriiillsss.skyhook;

import net.minecraft.world.entity.player.Player;

/** Implemented only on the physical client. Each bobber owns one local cast. */
public interface LocalHook {
    void skyhook$reel(Player player);
}
