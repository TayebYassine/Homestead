package me.tayebyassine.homestead.listeners.borders;

import me.tayebyassine.homestead.borders.ChunkBorder;
import me.tayebyassine.homestead.borders.blocks.BorderBlockRenderer;
import me.tayebyassine.homestead.borders.blocks.FakeBorderRegistry;
import me.tayebyassine.homestead.borders.glow.ChunkGlowSpawner;
import me.tayebyassine.homestead.borders.glow.GlowEntityCleanup;
import me.tayebyassine.homestead.borders.glow.SelectedAreaGlowSpawner;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.world.ChunkLoadEvent;

/**
 * Protects the plugin's visual border blocks from being broken or dropped, and cleans up a player's
 * rendered borders when the block is removed or the player quits.
 */
public final class BorderBreakListener implements Listener {

    /* Handles the break event. */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        final FakeBorderRegistry.FakeBorderBlock fbb = FakeBorderRegistry.getByLocation(e.getBlock().getLocation());
        if (fbb == null) return;

        e.setCancelled(true);
    }

    /* Handles the drop event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDrop(BlockDropItemEvent e) {
        if (FakeBorderRegistry.getByLocation(e.getBlock().getLocation()) != null) {
            e.setCancelled(true);
        }
    }

    /* Handles the break monitor event. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onBreakMonitor(BlockBreakEvent e) {
        if (e.isCancelled()) return;
        final FakeBorderRegistry.FakeBorderBlock fbb = FakeBorderRegistry.getByLocation(e.getBlock().getLocation());
        if (fbb == null) return;

        BorderBlockRenderer.removeLand(fbb.landId());
    }

    /* Handles the player quit event. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerQuit(PlayerQuitEvent e) {
        BorderBlockRenderer.removeAll(e.getPlayer());
        ChunkBorder.stop(e.getPlayer());
    }

    /* Handles the player join event. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent e) {
        ChunkGlowSpawner.hideForeignTo(e.getPlayer());
        SelectedAreaGlowSpawner.hideForeignTo(e.getPlayer());
    }

    /* Handles the chunk load event. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onChunkLoad(ChunkLoadEvent e) {
        GlowEntityCleanup.removeTagged(e.getChunk().getEntities());
    }
}