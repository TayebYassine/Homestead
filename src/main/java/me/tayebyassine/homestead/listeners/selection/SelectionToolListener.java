package me.tayebyassine.homestead.listeners.selection;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.borders.particles.SelectedAreaParticlesSpawner;
import me.tayebyassine.homestead.integrations.NexoMC;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.item.ItemUtility;
import me.tayebyassine.homestead.utility.platform.PlatformBridge;
import me.tayebyassine.homestead.utility.thread.TaskHandle;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemHeldEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Manages the land selection tool: left/right-clicking sets the first/second corner of a selection,
 * shows a particle outline, and cancels the session when the tool is swapped out.
 */
public final class SelectionToolListener implements Listener {

    private static final Set<UUID> COOLDOWN = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Selection> SESSIONS = new ConcurrentHashMap<>();
    private static final Map<UUID, TaskHandle> TASKS = new ConcurrentHashMap<>();

    /**
     * Cancels the active selection session for the given player and stops the particle outline.
     *
     * @param player Player to check.
     */
    public static void cancelPlayerSession(Player player) {
        if (SESSIONS.containsKey(player.getUniqueId())) {
            SESSIONS.remove(player.getUniqueId());
            SelectedAreaParticlesSpawner.cancelTask(player);
        }
        cancelTask(player);
    }

    /* Cancels the task. */
    public static void cancelTask(TaskHandle task, Player player) {
        if (task != null) {
            TASKS.remove(player.getUniqueId());
            task.cancel();
        }
    }

    /* Cancels the task. */
    public static void cancelTask(Player player) {
        final TaskHandle task = TASKS.get(player.getUniqueId());
        if (task != null) {
            TASKS.remove(player.getUniqueId());
            task.cancel();
        }
    }

    /**
     * Returns the player's selection if both corners have been set, otherwise {@code null}.
     *
     * @param player Target player.
     * @return Player's selection if both corners have been set, otherwise {@code null}.
     */
    public static Selection getPlayerSession(Player player) {
        final Selection selection = SESSIONS.get(player.getUniqueId());
        if (selection == null || selection.getSecondPosition() == null || selection.getFirstPosition() == null) {
            return null;
        }
        return selection;
    }

    /* Returns the selection tool item. */
    public static ItemStack getSelectionToolItem() {
        final String itemName = Resources.<LandsFile>get(ResourceType.Lands).getSelectionToolItemName();
        final List<String> itemLore = Resources.<LandsFile>get(ResourceType.Lands).getSelectionToolItemLore();
        final String itemType = Resources.<LandsFile>get(ResourceType.Lands).getSelectionToolItemType();


        if (itemType.startsWith("NEXOMC-") || itemType.startsWith("NEXO-")) {
            final String itemId = itemType.split("-", 2)[1];
            return NexoMC.getNexoItem(itemId, itemName, itemLore);
        }

        final Material material = Material.getMaterial(itemType);

        return ItemUtility.getItem(itemName, itemLore, material != null ? material : Material.BARRIER);
    }

    /* Handles the player interact event. */
    @EventHandler
    public void onPlayerInteract(PlayerInteractEvent event) {
        final Player player = event.getPlayer();
        final ItemStack item = player.getInventory().getItemInMainHand();

        if (item != null && item.isSimilar(getSelectionToolItem())) {
            final UUID playerId = player.getUniqueId();
            SESSIONS.putIfAbsent(playerId, new Selection());
            final Selection selection = SESSIONS.get(playerId);

            if (event.getAction() == Action.LEFT_CLICK_BLOCK) {
                event.setCancelled(true);

                if (COOLDOWN.contains(player.getUniqueId())) return;

                final Block firstPosition = event.getClickedBlock();

                if (selection.getSecondPosition() != null && !sameWorld(selection.getSecondPosition(), firstPosition)) {
                    return;
                }

                selection.setFirstPosition(firstPosition);
                COOLDOWN.add(player.getUniqueId());
                Homestead.getInstance().runAsyncTaskLater(() -> COOLDOWN.remove(player.getUniqueId()), 1);

                sendActionBarMessage(player, "firstCorner");

                if (selection.getSecondPosition() != null && selection.getFirstPosition() != null) {
                    sendActionBarMessage(player, "selectionDone");
                    new SelectedAreaParticlesSpawner(player, new SeBlock(selection.getFirstPosition()),
                            new SeBlock(selection.getSecondPosition()));
                }

            } else if (event.getAction() == Action.RIGHT_CLICK_BLOCK) {
                event.setCancelled(true);

                if (COOLDOWN.contains(player.getUniqueId())) return;

                final Block secondPosition = event.getClickedBlock();

                if (selection.getFirstPosition() != null && !sameWorld(selection.getFirstPosition(), secondPosition)) {
                    return;
                }

                selection.setSecondPosition(secondPosition);
                COOLDOWN.add(player.getUniqueId());
                Homestead.getInstance().runAsyncTaskLater(() -> COOLDOWN.remove(player.getUniqueId()), 1);

                sendActionBarMessage(player, "secondCorner");

                if (selection.getSecondPosition() != null && selection.getFirstPosition() != null) {
                    sendActionBarMessage(player, "selectionDone");
                    new SelectedAreaParticlesSpawner(player, new SeBlock(selection.getFirstPosition()),
                            new SeBlock(selection.getSecondPosition()));
                }
            }
        }
    }

    /* Handles the player item held event. */
    @EventHandler
    public void onPlayerItemHeld(PlayerItemHeldEvent event) {
        final Player player = event.getPlayer();
        final ItemStack newItem = player.getInventory().getItem(event.getNewSlot());
        final UUID playerId = player.getUniqueId();

        if (newItem == null || !newItem.isSimilar(getSelectionToolItem())) {
            cancelPlayerSession(player);
        } else {
            SESSIONS.putIfAbsent(playerId, new Selection());
            sendActionBarMessage(player, "none");
        }
    }

    /* Handles the player quit event. */
    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        cancelPlayerSession(event.getPlayer());
        COOLDOWN.remove(event.getPlayer().getUniqueId());
    }

    /* Sends the action bar message. */
    private void sendActionBarMessage(Player player, String path) {
        cancelTask(player);

        final TaskHandle task = Homestead.getInstance().runSyncTimerTask(
                () -> PlatformBridge.get().sendActionBar(player, Resources.<LandsFile>get(ResourceType.Lands).getSelectionToolMessage(path)), 20);

        TASKS.put(player.getUniqueId(), task);
    }

    /* Checks whether both locations are in the same world. */
    private boolean sameWorld(Block loc1, Block loc2) {
        if (loc1.getWorld() == null || loc2.getWorld() == null) return false;
        return loc1.getWorld().getUID().equals(loc2.getWorld().getUID());
    }

    /**
     * Holds the two corners of a land selection.
     */
    public static class Selection {
        private Block firstPosition;
        private Block secondPosition;

        /* Returns the first position. */
        public Block getFirstPosition() {
            return firstPosition;
        }

        /* Sets the first position. */
        public void setFirstPosition(Block firstPosition) {
            this.firstPosition = firstPosition;
        }

        /* Returns the second position. */
        public Block getSecondPosition() {
            return secondPosition;
        }

        /* Sets the second position. */
        public void setSecondPosition(Block secondPosition) {
            this.secondPosition = secondPosition;
        }
    }
}