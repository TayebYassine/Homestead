package me.tayebyassine.homestead.gui.menus.region;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.region.*;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.*;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.sessions.PlayerInputSession;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.java.StringUtils;
import me.tayebyassine.homestead.util.minecraft.chat.ColorTranslator;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerSound;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

/**
 * Region miscellaneous settings menu.
 */
public final class MiscellaneousSettingsMenu {
    private static final String MENU_KEY = "miscellaneous_settings";

    private static final Map<UUID, Long> DELETE_CONFIRM_REGION = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> DELETE_CONFIRM_TIME = new ConcurrentHashMap<>();
    private static final long DELETE_CONFIRM_WINDOW_MS = 6000L;

    /* Creates the miscellaneous settings menu. */
    public MiscellaneousSettingsMenu(Player player, Region region) {
        Placeholder placeholder = new Placeholder()
                .add("{region}", region.getName())
                .add("{region-displayname}", region.getDisplayName() == null ? Formatter.getNone() : region.getDisplayName())
                .add("{region-description}", region.getDescription() == null ? Formatter.getNone() : region.getDescription());

        Menu.builder(MENU_KEY, 9 * 3)
                .requires(() -> PlayerUtility.belongsToRegion(region, player))
                .button(10, MenuButtons.getButton(MENU_KEY, 0, placeholder), handleRename(player, region))
                .button(11, MenuButtons.getButton(MENU_KEY, 1, placeholder), handleDisplayName(player, region))
                .button(12, MenuButtons.getButton(MENU_KEY, 2, placeholder), handleDescription(player, region))
                .button(13, MenuButtons.getButton(MENU_KEY, 3, placeholder), handleSetSpawn(player, region))
                .button(14, MenuButtons.getButton(MENU_KEY, 4, placeholder), handleTransferOwnership(player, region))
                .button(15, MenuButtons.getButton(MENU_KEY, 5, placeholder), handleDynamicMapConfig(player, region))
                .button(16, MenuButtons.getButton(MENU_KEY, 6, placeholder), handleDeleteRegion(player, region))
                .button(18, MenuButtons.getBackButton(), handleBack(player, region))
                .fillEmptySlots()
                .build()
                .open(player);
    }

    /* Handles the rename action. */
    private static BiConsumer<Player, InventoryClickEvent> handleRename(Player player, Region region) {
        return (_player, event) -> {
            if (RegionManager.findRegion(region.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;
            if (onCooldown(player, Cooldown.Type.REGION_RENAME_CHANGE)) return;

            if (!player.hasPermission("homestead.actions.regions.update.name")) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (!PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.RENAME_REGION, true)) {
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            PlayerInputSession.builder(Homestead.getInstance(), player)
                    .prompt(1)
                    .validator(msg -> validateRename(player, region, msg))
                    .requires(() -> PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.RENAME_REGION, true))
                    .callback((p, input) -> {
                        String oldName = region.getName();
                        Cooldown.startCooldown(player, Cooldown.Type.REGION_RENAME_CHANGE);
                        RegionManager.renameRegion(region, input);
                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

                        LogManager.addLog(region, player, LogManager.PredefinedLog.UPDATE_REGION_NAME, input);

                        Homestead.callEvent(new RegionNameUpdateEvent(region, oldName, input));

                        Homestead.getInstance().runSyncTask(() -> new MiscellaneousSettingsMenu(player, region));
                    })
                    .onCancel(p -> Homestead.getInstance().runSyncTask(() -> new MiscellaneousSettingsMenu(player, region)))
                    .build();
        };
    }

    /* Handles the display name action. */
    private static BiConsumer<Player, InventoryClickEvent> handleDisplayName(Player player, Region region) {
        return (_player, event) -> {
            if (RegionManager.findRegion(region.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;
            if (onCooldown(player, Cooldown.Type.REGION_RENAME_CHANGE)) return;

            if (!player.hasPermission("homestead.actions.regions.update.displayname")) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (!PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.RENAME_REGION, true)) {
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            PlayerInputSession.builder(Homestead.getInstance(), player)
                    .prompt(2)
                    .validator(msg -> validateDisplayName(player, region, msg))
                    .requires(() -> PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.RENAME_REGION, true))
                    .callback((p, input) -> {
                        String oldDisplayname = region.getDisplayName();
                        Cooldown.startCooldown(player, Cooldown.Type.REGION_RENAME_CHANGE);
                        region.setDisplayName(input);
                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

                        LogManager.addLog(region, player, LogManager.PredefinedLog.UPDATE_REGION_DISPLAYNAME, input);

                        Homestead.callEvent(new RegionDisplaynameUpdateEvent(region, oldDisplayname, input));

                        Homestead.getInstance().runSyncTask(() -> new MiscellaneousSettingsMenu(player, region));
                    })
                    .onCancel(p -> Homestead.getInstance().runSyncTask(() -> new MiscellaneousSettingsMenu(player, region)))
                    .build();
        };
    }

    /* Handles the description action. */
    private static BiConsumer<Player, InventoryClickEvent> handleDescription(Player player, Region region) {
        return (_player, event) -> {
            if (RegionManager.findRegion(region.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;
            if (onCooldown(player, Cooldown.Type.REGION_DESCRIPTION_CHANGE)) return;

            if (!player.hasPermission("homestead.actions.regions.update.description")) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (!PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.SET_DESCRIPTION, true)) {
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            PlayerInputSession.builder(Homestead.getInstance(), player)
                    .prompt(3)
                    .validator(msg -> validateDescription(player, region, msg))
                    .requires(() -> PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.SET_DESCRIPTION, true))
                    .callback((p, input) -> {
                        String oldDescription = region.getDescription();
                        Cooldown.startCooldown(player, Cooldown.Type.REGION_DESCRIPTION_CHANGE);
                        region.setDescription(input);
                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

                        LogManager.addLog(region, player, LogManager.PredefinedLog.UPDATE_REGION_DESCRIPTION, input);

                        Homestead.callEvent(new RegionDescriptionUpdateEvent(region, oldDescription, input));

                        Homestead.getInstance().runSyncTask(() -> new MiscellaneousSettingsMenu(player, region));
                    })
                    .onCancel(p -> Homestead.getInstance().runSyncTask(() -> new MiscellaneousSettingsMenu(player, region)))
                    .build();
        };
    }

    /* Handles the set spawn action. */
    private static BiConsumer<Player, InventoryClickEvent> handleSetSpawn(Player player, Region region) {
        return (_player, event) -> {
            if (RegionManager.findRegion(region.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;
            if (onCooldown(player, Cooldown.Type.REGION_SPAWN_CHANGE)) return;

            if (!player.hasPermission("homestead.actions.regions.update.spawn")) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (!PlayerUtility.hasControlPermissionFlag(region, player, ControlFlag.SET_SPAWN, true)) {
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            Location location = player.getLocation();
            Chunk chunk = location.getChunk();

            if (!ChunkManager.isChunkClaimedByRegion(region, chunk)) {
                Messages.send(player, "commands.setspawn.2");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            Cooldown.startCooldown(player, Cooldown.Type.REGION_SPAWN_CHANGE);

            final Location oldLocation = region.getLocation() == null ? null : region.getLocation().toBukkit();

            region.setLocation(location);

            LogManager.addLog(region, player, LogManager.PredefinedLog.UPDATE_REGION_SPAWN);

            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

            Homestead.callEvent(new RegionLocationUpdateEvent(region, oldLocation, location));
        };
    }

    /* Handles the transfer ownership action. */
    private static BiConsumer<Player, InventoryClickEvent> handleTransferOwnership(Player player, Region region) {
        return (_player, event) -> {
            if (RegionManager.findRegion(region.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;
            if (onCooldown(player, Cooldown.Type.REGION_TRANSFER_OWNERSHIP)) return;

            if (!player.hasPermission("homestead.actions.regions.change_owner")) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (!PlayerUtility.isOperator(player) && !region.isOwner(player)) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            PlayerInputSession.builder(Homestead.getInstance(), player)
                    .prompt(4)
                    .validator(msg -> validateTransferOwnership(player, region, msg))
                    .requires(() -> RegionManager.findRegion(region.getUniqueId()) != null
                            && (PlayerUtility.isOperator(player) || region.isOwner(player)))
                    .callback((p, input) -> {
                        OfflinePlayer targetPlayer = Homestead.getInstance().getOfflinePlayerSync(input);

                        if (targetPlayer == null) return;

                        final OfflinePlayer oldOwner = region.getOwner();

                        Cooldown.startCooldown(player, Cooldown.Type.REGION_TRANSFER_OWNERSHIP);

                        region.setOwner(targetPlayer);

                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

                        if (MemberManager.isMemberOfRegion(region, targetPlayer)) {
                            MemberManager.removeMemberFromRegion(targetPlayer, region);
                        }

                        if (InviteManager.isInvited(region, targetPlayer)) {
                            InviteManager.deleteInvitesOfPlayer(region, targetPlayer);
                        }

                        Homestead.callEvent(new RegionOwnerUpdateEvent(region, oldOwner, targetPlayer));

                        Homestead.getInstance().runSyncTask(() -> new AllRegionsMenu(player));
                    })
                    .onCancel(p -> Homestead.getInstance().runSyncTask(() -> new MiscellaneousSettingsMenu(player, region)))
                    .build();
        };
    }

    /* Handles the dynamic map config action. */
    private static BiConsumer<Player, InventoryClickEvent> handleDynamicMapConfig(Player player, Region region) {
        return (_player, event) -> {
            if (RegionManager.findRegion(region.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!PlayerUtility.isOperator(_player) && !region.isOwner(_player)) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (!Resources.<ConfigFile>get(ResourceType.Config).isDynamicMapsEnabled()) {
                Messages.send(player, "commands.setmapcolor.1");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (event.isRightClick()) {
                new MapColorMenu(player, region);
            } else if (event.isLeftClick()) {
                if (!Resources.<ConfigFile>get(ResourceType.Config).isDynamicMapsIconsEnabled()) {
                    PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                    Messages.send(player, "commands.setmapicon.1");
                    return;
                }

                new MapIconMenu(player, region);
            }
        };
    }

    /**
     * Forgets the pending confirmation of a player who left.
     *
     * @param player the player
     */
    public static void forget(Player player) {
        DELETE_CONFIRM_REGION.remove(player.getUniqueId());
        DELETE_CONFIRM_TIME.remove(player.getUniqueId());
    }

    /* Handles the delete region action. */
    private static BiConsumer<Player, InventoryClickEvent> handleDeleteRegion(Player player, Region region) {
        return (_player, event) -> {
            if (RegionManager.findRegion(region.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!(event.isRightClick() && event.isShiftClick())) return;

            final UUID ownerId = region.getOwnerId();

            if (!PlayerUtility.isOperator(_player) && !region.isOwner(_player)) {
                Messages.send(player, "common.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (WarManager.isRegionInWar(region)) {
                Messages.send(player, "commands.delete.5");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            UUID pid = _player.getUniqueId();
            long now = System.currentTimeMillis();
            long pendingRegionId = (DELETE_CONFIRM_REGION.get(pid) == null ? -1L : DELETE_CONFIRM_REGION.get(pid));
            Long ts = DELETE_CONFIRM_TIME.get(pid);

            if (pendingRegionId == region.getUniqueId()
                    && ts != null && (now - ts) <= DELETE_CONFIRM_WINDOW_MS) {
                DELETE_CONFIRM_REGION.remove(pid);
                DELETE_CONFIRM_TIME.remove(pid);

                RegionDeleteEvent deleteEvent = new RegionDeleteEvent(region);
                Homestead.callEvent(deleteEvent);
                if (deleteEvent.isCancelled()) return;

                if (!RegionManager.payBankToOwner(region, ownerId)) {
                    Messages.send(player, "commands.delete.4");
                    PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                    return;
                }
                RegionManager.deleteRegion(region.getUniqueId());

                PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

                TargetRegionSession.randomizeRegion(player);

                new AllRegionsMenu(_player);

                return;
            }

            DELETE_CONFIRM_REGION.put(pid, region.getUniqueId());
            DELETE_CONFIRM_TIME.put(pid, now);
        };
    }

    /* Returns to the previous menu. */
    private static BiConsumer<Player, InventoryClickEvent> handleBack(Player player, Region region) {
        return (_player, event) -> {
            if (!event.isLeftClick()) return;
            new SelectedRegionMainMenu(player, region);
        };
    }

    /* Validates the new region name. */
    private static boolean validateRename(Player player, Region region, String message) {
        if (!StringUtils.isValidRegionName(message)) {
            Messages.send(player, "commands.rename.3");
            return false;
        }
        if (message.equalsIgnoreCase(region.getName())) {
            Messages.send(player, "commands.rename.4");
            return false;
        }
        if (RegionManager.isNameUsed(message)) {
            Messages.send(player, "commands.rename.5");
            return false;
        }
        if (ColorTranslator.containsMiniMessageTag(message)) {
            Messages.send(player, "commands.rename.6");
            return false;
        }
        return true;
    }

    /* Validates the display name. */
    private static boolean validateDisplayName(Player player, Region region, String message) {
        if (!StringUtils.isValidRegionDisplayName(message)) {
            Messages.send(player, "commands.setdisplayname.3");
            return false;
        }
        if (region.getDisplayName() != null && region.getDisplayName().equals(message)) {
            Messages.send(player, "commands.setdisplayname.4");
            return false;
        }
        if (ColorTranslator.containsMiniMessageTag(message)) {
            Messages.send(player, "commands.setdisplayname.5");
            return false;
        }
        return true;
    }

    /* Validates the description. */
    private static boolean validateDescription(Player player, Region region, String message) {
        if (!StringUtils.isValidRegionDescription(message)) {
            Messages.send(player, "commands.setdescription.3");
            return false;
        }
        if (region.getDescription() != null && region.getDescription().equals(message)) {
            Messages.send(player, "commands.setdescription.4");
            return false;
        }
        if (ColorTranslator.containsMiniMessageTag(message)) {
            Messages.send(player, "commands.setdescription.5");
            return false;
        }
        return true;
    }

    /* Validates the new owner. */
    private static boolean validateTransferOwnership(Player player, Region region, String message) {
        OfflinePlayer target = Homestead.getInstance().getOfflinePlayerSync(message);
        if (target == null) {
            Messages.send(player, "commands.player.0", message);
            return false;
        }
        if (BanManager.isBanned(region, target)) {
            Messages.send(player, "commands.trust.3");
            return false;
        }
        if (region.isOwner(target)) {
            Messages.send(player, "common.no_permission");
            return false;
        }
        return true;
    }

    /* Checks whether the player has a cooldown. */
    private static boolean onCooldown(Player player, Cooldown.Type type) {
        if (Cooldown.hasCooldown(player, type)) {
            Cooldown.sendCooldownMessage(player);
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return true;
        }
        return false;
    }
}
