package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.chunk.ChunkUnclaimEvent;
import me.tayebyassine.homestead.borders.ChunkBorder;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.exceptions.ChunkException;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.ButtonData;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Chunk;
import me.tayebyassine.homestead.database.models.LandType;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.MenusFile;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.chunk.PersistentChunkTicket;
import me.tayebyassine.homestead.utility.limit.Limits;
import me.tayebyassine.homestead.utility.player.OwedMoney;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;
import me.tayebyassine.homestead.utility.player.PlayerTeleport;

/**
 * Paginated claimed chunks manager for a land.
 */
public final class ClaimedChunksMenu {
    private static final String MENU_KEY = "land_claimed_chunks";

    private List<Chunk> chunks;

    /* Creates the claimed chunks menu. */
    public ClaimedChunksMenu(Player player, Land land) {
        if (Homestead.CLAIM_TYPE != LandType.CHUNK) return;

        this.chunks = ChunkManager.getChunksOfLand(land);

        PaginationMenu.builder(MENU_KEY, 9 * 5)
                .requires(() -> Homestead.CLAIM_TYPE == LandType.CHUNK
                        && PlayerPermissions.hasPermissionToManageLand(land, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player, land))
                .fillEmptySlots()
                .goBack((_player, event) -> new SelectedLandMainMenu(player, land))
                .onClick((_player, context) -> handleChunkClick(player, land, context))
                .actionButton(1, MenuButtons.getButton(MENU_KEY, "information", new Placeholder()
                        .add("{max-chunks}", Limits.getLandLimit(land, Limits.LimitType.CHUNKS_PER_LAND))), null)
                .build()
                .open(player);
    }

    /* Checks whether the chunk is still claimed. */
    private static boolean isStillClaimed(Land land, Chunk chunk) {
        return Homestead.CHUNK_CACHE.get(chunk.getUniqueId()) == chunk && chunk.getLandId() == land.getUniqueId();
    }

    /* Handles the chunk click action. */
    private void handleChunkClick(Player player, Land land, PaginationMenu.ClickContext context) {
        if (context.index() >= chunks.size()) return;

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        final Chunk chunk = chunks.get(context.index());

        if (!isStillClaimed(land, chunk)) {
            chunks = ChunkManager.getChunksOfLand(land);
            context.instance().setItems(getItems(player, land));
            return;
        }

        if (context.event().isRightClick()) {
            handleTeleport(player, land, chunk);
        } else if (context.event().isShiftClick() && context.event().isLeftClick()) {
            handleToggleForceLoad(player, land, chunk, context);
        } else {
            handleUnclaim(player, land, chunk, context);
        }
    }

    /* Handles the teleport action. */
    private void handleTeleport(Player player, Land land, Chunk chunk) {
        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!player.hasPermission("homestead.actions.lands.teleport")) {
            Messages.send(player, MenusFile.class, "menus.land_claimed_chunks.messages.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!PlayerPermissions.isOperator(player)
                && !land.isOwner(player)
                && !(MemberManager.isMemberOfLand(land, player)
                && PlayerPermissions.hasPlayerFlagPermission(land, player, PlayerFlag.TELEPORT_SPAWN))) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        player.closeInventory();

        PlayerTeleport.teleportPlayerToChunkSafely(player, chunk, null);
    }

    /* Handles the toggle force load action. */
    private void handleToggleForceLoad(Player player, Land land, Chunk chunk, PaginationMenu.ClickContext context) {
        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, MenusFile.class, "menus.land_claimed_chunks.messages.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        final int totalForcedLoadedChunks = ChunkManager.getChunksOfLand(land).stream()
                .filter(Chunk::isForceLoaded).toList().size();
        final int maxForceLoadedChunks = Limits.getLandLimit(land, Limits.LimitType.MAX_FORCE_LOADED_CHUNKS);

        if (totalForcedLoadedChunks >= maxForceLoadedChunks && !chunk.isForceLoaded()) {
            Messages.send(player, MenusFile.class, "menus.land_claimed_chunks.messages.force_load_limit");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        Homestead.getInstance().runLocationTask(chunk.toBukkitDisplayLocation(), () -> {
            final org.bukkit.Chunk bukkitChunk = chunk.toBukkit();
            if (bukkitChunk == null || !isStillClaimed(land, chunk)) return;

            // Changes may have been refused since the click.
            if (Database.refusesChanges(player)) return;

            final boolean newState = !chunk.isForceLoaded();
            chunk.setForceLoaded(newState);

            if (newState) {
                PersistentChunkTicket.addPersistent(Homestead.getInstance(), bukkitChunk);
            } else {
                PersistentChunkTicket.removePersistent(Homestead.getInstance(), bukkitChunk);
            }

            Homestead.getInstance().runPlayerTask(player, () -> {
                PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);
                chunks = ChunkManager.getChunksOfLand(land);
                context.instance().setItems(getItems(player, land));
            });
        });
    }

    /* Handles the unclaim action. */
    private void handleUnclaim(Player player, Land land, Chunk chunk, PaginationMenu.ClickContext context) {
        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_UNCLAIM)) {
            Cooldown.sendCooldownMessage(player);
            return;
        }

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!player.hasPermission("homestead.actions.lands.chunks.unclaim")) {
            Messages.send(player, MenusFile.class, "menus.land_claimed_chunks.messages.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        Homestead.getInstance().runLocationTask(chunk.toBukkitDisplayLocation(), () -> {
            final org.bukkit.Chunk bukkitChunk = chunk.toBukkit();
            if (bukkitChunk == null) return;

            if (Database.refusesChanges(player)) return;

            if (!ChunkManager.isChunkClaimed(bukkitChunk) || !ChunkManager.isChunkClaimedByLand(land, bukkitChunk)) {
                return;
            }

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.UNCLAIM_CHUNKS)) {
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            Cooldown.startCooldown(player, Cooldown.Type.LAND_UNCLAIM);

            final ChunkUnclaimEvent unclaimEvent = new ChunkUnclaimEvent(land, bukkitChunk);
            Homestead.callEvent(unclaimEvent);
            if (unclaimEvent.isCancelled()) return;

            try {
                ChunkManager.unclaimChunk(land.getUniqueId(), bukkitChunk);

                final double chunkPrice = Resources.<LandsFile>get(ResourceType.Lands).getChunkPrice();
                if (chunkPrice > 0) OwedMoney.pay(land.getOwnerId(), chunkPrice);
            } catch (ChunkException ignored) {
            }

            Homestead.getInstance().runPlayerTask(player, () -> {
                PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);
                ChunkBorder.show(player);
            });

            Homestead.getInstance().runPlayerTask(player, () -> {
                chunks = ChunkManager.getChunksOfLand(land);
                context.instance().setItems(getItems(player, land));
            });
        });
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player, Land land) {
        final List<ItemStack> items = new ArrayList<>();

        for (int i = 0; i < chunks.size(); i++) {
            final Chunk chunk = chunks.get(i);

            final Placeholder placeholder = new Placeholder()
                    .add("{land}", land.getName())
                    .add("{index}", i + 1)
                    .add("{chunk-claimedat}", Formatter.getDate(chunk.getClaimedAt()))
                    .add("{chunk-location}", Formatter.getLocation(Objects.requireNonNull(chunk.toBukkitDisplayLocation())))
                    .add("{chunk-is-loaded}", Formatter.getBoolean(chunk.isForceLoaded()));

            final ButtonData data = MenuButtons.getButtonData(MENU_KEY, "chunk");

            final World world = chunk.getWorld();

            if (data.getOriginalType().equals("CUSTOM::GETBYWORLD") && world != null) {
                data.setOriginalType(switch (world.getEnvironment()) {
                    case NETHER -> Resources.<MenusFile>get(ResourceType.Menus).get("button-types.world.nether");
                    case THE_END -> Resources.<MenusFile>get(ResourceType.Menus).get("button-types.world.the_end");
                    default -> Resources.<MenusFile>get(ResourceType.Menus).get("button-types.world.overworld");
                });
            }

            items.add(MenuButtons.getButton(data, placeholder));
        }

        return items;
    }
}
