package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.land.*;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.input.ChoiceInputMenu;
import me.tayebyassine.homestead.gui.input.TextInputMenu;
import me.tayebyassine.homestead.managers.*;
import me.tayebyassine.homestead.database.models.Area;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.resources.files.MenusFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.Location;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;
import me.tayebyassine.homestead.managers.LandManager;

/**
 * Land miscellaneous settings menu.
 */
public final class MiscellaneousSettingsMenu {
    private static final String MENU_KEY = "miscellaneous_settings";

    private static final Map<UUID, Long> DELETE_CONFIRM_LAND = new ConcurrentHashMap<>();
    private static final Map<UUID, Long> DELETE_CONFIRM_TIME = new ConcurrentHashMap<>();
    private static final long DELETE_CONFIRM_WINDOW_MS = 6000L;

    /* Creates the miscellaneous settings menu. */
    public MiscellaneousSettingsMenu(Player player, Land land) {
        final Placeholder placeholder = new Placeholder()
                .add("{land}", land.getName())
                .add("{land-displayname}", land.getDisplayName() == null ? Formatter.getNone() : land.getDisplayName())
                .add("{land-description}", land.getDescription() == null ? Formatter.getNone() : land.getDescription());

        Menu.builder(MENU_KEY, 9 * 3)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .button(10, MenuButtons.getButton(MENU_KEY, "rename_land", placeholder), handleRename(player, land))
                .button(11, MenuButtons.getButton(MENU_KEY, "set_displayname", placeholder), handleDisplayName(player, land))
                .button(12, MenuButtons.getButton(MENU_KEY, "set_description", placeholder), handleDescription(player, land))
                .button(13, MenuButtons.getButton(MENU_KEY, "set_location", placeholder), handleSetSpawn(player, land))
                .button(14, MenuButtons.getButton(MENU_KEY, "transfer_ownership", placeholder), handleTransferOwnership(player, land))
                .button(15, MenuButtons.getButton(MENU_KEY, "dynamic_map", placeholder), handleDynamicMapConfig(player, land))
                .button(16, MenuButtons.getButton(MENU_KEY, "delete_land", placeholder), handleDeleteLand(player, land))
                .button(18, MenuButtons.getBackButton(), handleBack(player, land))
                .fillEmptySlots()
                .build()
                .open(player);
    }

    /* Handles the rename action. */
    private static BiConsumer<Player, InventoryClickEvent> handleRename(Player player, Land land) {
        return (_player, event) -> {
            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;
            if (onCooldown(player, Cooldown.Type.LAND_RENAME_CHANGE)) return;

            if (!player.hasPermission("homestead.actions.lands.update.name")) {
                Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.RENAME_LAND)) {
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            TextInputMenu.builder(player)
                    .input("land_rename")
                    .defaultValue(land.getName())
                    .validator(msg -> validateRenameInput(land, msg))
                    .requires(() -> LandManager.findLand(land.getUniqueId()) != null && PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.RENAME_LAND))
                    .callback((p, input) -> {
                        final String oldName = land.getName();
                        Cooldown.startCooldown(player, Cooldown.Type.LAND_RENAME_CHANGE);
                        LandManager.renameLand(land, input);
                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

                        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_LAND_NAME, input);

                        Homestead.callEvent(new LandNameUpdateEvent(land, oldName, input));
                    })
                    .returnMenu(() -> new MiscellaneousSettingsMenu(player, land))
                    .build();
        };
    }

    /* Handles the display name action. */
    private static BiConsumer<Player, InventoryClickEvent> handleDisplayName(Player player, Land land) {
        return (_player, event) -> {
            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;
            if (onCooldown(player, Cooldown.Type.LAND_RENAME_CHANGE)) return;

            if (!player.hasPermission("homestead.actions.lands.update.displayname")) {
                Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.RENAME_LAND)) {
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            TextInputMenu.builder(player)
                    .input("land_displayname")
                    .defaultValue(land.getDisplayName() == null ? land.getName() : land.getDisplayName())
                    .validator(msg -> validateDisplayName(land, msg))
                    .requires(() -> PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.RENAME_LAND))
                    .callback((p, input) -> {
                        final String oldDisplayname = land.getDisplayName();
                        Cooldown.startCooldown(player, Cooldown.Type.LAND_RENAME_CHANGE);
                        land.setDisplayName(input);
                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

                        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_LAND_DISPLAYNAME, input);

                        Homestead.callEvent(new LandDisplaynameUpdateEvent(land, oldDisplayname, input));
                    })
                    .returnMenu(() -> new MiscellaneousSettingsMenu(player, land))
                    .build();
        };
    }

    /* Handles the description action. */
    private static BiConsumer<Player, InventoryClickEvent> handleDescription(Player player, Land land) {
        return (_player, event) -> {
            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;
            if (onCooldown(player, Cooldown.Type.LAND_DESCRIPTION_CHANGE)) return;

            if (!player.hasPermission("homestead.actions.lands.update.description")) {
                Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.SET_DESCRIPTION)) {
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            TextInputMenu.builder(player)
                    .input("land_description")
                    .defaultValue(land.getDescription() == null ? "" : land.getDescription())
                    .validator(msg -> validateDescription(land, msg))
                    .requires(() -> PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.SET_DESCRIPTION))
                    .callback((p, input) -> {
                        final String oldDescription = land.getDescription();
                        Cooldown.startCooldown(player, Cooldown.Type.LAND_DESCRIPTION_CHANGE);
                        land.setDescription(input);
                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

                        LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_LAND_DESCRIPTION, input);

                        Homestead.callEvent(new LandDescriptionUpdateEvent(land, oldDescription, input));
                    })
                    .returnMenu(() -> new MiscellaneousSettingsMenu(player, land))
                    .build();
        };
    }

    /* Handles the set spawn action. */
    private static BiConsumer<Player, InventoryClickEvent> handleSetSpawn(Player player, Land land) {
        return (_player, event) -> {
            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;
            if (onCooldown(player, Cooldown.Type.LAND_SPAWN_CHANGE)) return;

            if (!player.hasPermission("homestead.actions.lands.update.spawn")) {
                Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.SET_SPAWN)) {
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final Location location = player.getLocation();

            final boolean insideLand;

            if (land.isArea()) {
                final Area area = AreaManager.findAreaAt(location);
                insideLand = area != null && area.getLandId() == land.getUniqueId();
            } else {
                insideLand = ChunkManager.isChunkClaimedByLand(land, location.getChunk());
            }

            if (!insideLand) {
                Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.spawn_outside_land");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            Cooldown.startCooldown(player, Cooldown.Type.LAND_SPAWN_CHANGE);

            final Location oldLocation = land.getLocation() == null ? null : land.getLocation().toBukkit();

            land.setLocation(location);

            LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_LAND_SPAWN);

            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

            Homestead.callEvent(new LandLocationUpdateEvent(land, oldLocation, location));
        };
    }

    /* Handles the transfer ownership action. */
    private static BiConsumer<Player, InventoryClickEvent> handleTransferOwnership(Player player, Land land) {
        return (_player, event) -> {
            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!event.isLeftClick()) return;
            if (onCooldown(player, Cooldown.Type.LAND_TRANSFER_OWNERSHIP)) return;

            if (!player.hasPermission("homestead.actions.lands.change_owner")) {
                Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
                Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final List<Player> candidates = Homestead.getInstance().getOnlinePlayersSync();
            final List<ItemStack> options = new ArrayList<>();

            for (Player candidate : candidates) {
                options.add(MenuButtons.getButton(MENU_KEY, "transfer_target",
                        new Placeholder().add("{playername}", candidate.getName()), candidate));
            }

            if (options.isEmpty()) {
                Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.no_players_available");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            player.closeInventory();

            ChoiceInputMenu.builder(player)
                    .input("transfer_ownership")
                    .options(options)
                    .onChoose((p, index) -> {
                        if (LandManager.findLand(land.getUniqueId()) == null) return;
                        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) return;
                        if (index < 0 || index >= candidates.size()) return;

                        final OfflinePlayer targetPlayer = candidates.get(index);

                        if (!validateTransferOwnership(player, land, targetPlayer)) {
                            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                            Homestead.getInstance().runSyncTask(() -> new MiscellaneousSettingsMenu(player, land));
                            return;
                        }

                        final OfflinePlayer oldOwner = land.getOwner();

                        Cooldown.startCooldown(player, Cooldown.Type.LAND_TRANSFER_OWNERSHIP);

                        land.setOwner(targetPlayer);

                        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

                        if (MemberManager.isMemberOfLand(land, targetPlayer)) {
                            MemberManager.removeMemberFromLand(targetPlayer, land);
                        }

                        if (InviteManager.isInvited(land, targetPlayer)) {
                            InviteManager.deleteInvitesOfPlayer(land, targetPlayer);
                        }

                        Homestead.callEvent(new LandOwnerUpdateEvent(land, oldOwner, targetPlayer));

                        Homestead.getInstance().runSyncTask(() -> new AllLandsMenu(player));
                    })
                    .onCancel(p -> Homestead.getInstance().runSyncTask(() -> new MiscellaneousSettingsMenu(player, land)))
                    .build();
        };
    }

    /* Handles the dynamic map config action. */
    private static BiConsumer<Player, InventoryClickEvent> handleDynamicMapConfig(Player player, Land land) {
        return (_player, event) -> {
            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!PlayerPermissions.isOperator(_player) && !land.isOwner(_player)) {
                Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (!Resources.<ConfigFile>get(ResourceType.Config).isDynamicMapsEnabled()) {
                Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.feature_disabled");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (event.isRightClick()) {
                new MapColorMenu(player, land);
            } else if (event.isLeftClick()) {
                if (!Resources.<ConfigFile>get(ResourceType.Config).isDynamicMapsIconsEnabled()) {
                    PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                    Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.feature_disabled");
                    return;
                }

                new MapIconMenu(player, land);
            }
        };
    }

    /**
     * Forgets the pending confirmation of a player who left.
     *
     * @param player Target player.
     */
    public static void forget(Player player) {
        DELETE_CONFIRM_LAND.remove(player.getUniqueId());
        DELETE_CONFIRM_TIME.remove(player.getUniqueId());
    }

    /* Handles the delete land action. */
    private static BiConsumer<Player, InventoryClickEvent> handleDeleteLand(Player player, Land land) {
        return (_player, event) -> {
            if (LandManager.findLand(land.getUniqueId()) == null) {
                player.closeInventory();
                return;
            }
            if (!(event.isRightClick() && event.isShiftClick())) return;

            final UUID ownerId = land.getOwnerId();

            if (!PlayerPermissions.isOperator(_player) && !land.isOwner(_player)) {
                Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (WarManager.isLandInWar(land)) {
                Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.land_in_war");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            final UUID pid = _player.getUniqueId();
            final long now = System.currentTimeMillis();
            final long pendingLandId = (DELETE_CONFIRM_LAND.get(pid) == null ? -1L : DELETE_CONFIRM_LAND.get(pid));
            final Long ts = DELETE_CONFIRM_TIME.get(pid);

            if (pendingLandId == land.getUniqueId()
                    && ts != null && (now - ts) <= DELETE_CONFIRM_WINDOW_MS) {
                DELETE_CONFIRM_LAND.remove(pid);
                DELETE_CONFIRM_TIME.remove(pid);

                final LandDeleteEvent deleteEvent = new LandDeleteEvent(land);
                Homestead.callEvent(deleteEvent);
                if (deleteEvent.isCancelled()) return;

                if (!LandManager.payBankToOwner(land, ownerId)) {
                    Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.bank_payout_failed");
                    PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                    return;
                }
                LandManager.deleteLand(land.getUniqueId());

                PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

                SelectedLandSession.randomize(player);

                new AllLandsMenu(_player);

                return;
            }

            DELETE_CONFIRM_LAND.put(pid, land.getUniqueId());
            DELETE_CONFIRM_TIME.put(pid, now);
        };
    }

    /* Returns to the previous menu. */
    private static BiConsumer<Player, InventoryClickEvent> handleBack(Player player, Land land) {
        return (_player, event) -> {
            if (!event.isLeftClick()) return;
            new SelectedLandMainMenu(player, land);
        };
    }

    /* Validates the new land name and returns an error message when invalid. */
    private static String validateRenameInput(Land land, String message) {
        if (!LandManager.isValidLandName(message)) {
            return Messages.get(MenusFile.class, "menus.miscellaneous_settings.messages.invalid_name");
        }
        if (message.equalsIgnoreCase(land.getName())) {
            return Messages.get(MenusFile.class, "menus.miscellaneous_settings.messages.name_unchanged");
        }
        if (LandManager.isNameUsed(message)) {
            return Messages.get(MenusFile.class, "menus.miscellaneous_settings.messages.name_in_use");
        }
        if (ColorTranslator.containsMiniMessageTag(message)) {
            return Messages.get(MenusFile.class, "menus.miscellaneous_settings.messages.minimessage_forbidden");
        }
        return null;
    }

    /* Validates the display name. */
    private static String validateDisplayName(Land land, String message) {
        if (!LandManager.isValidLandDisplayName(message)) {
            return Messages.get(MenusFile.class, "menus.miscellaneous_settings.messages.invalid_display_name");
        }
        if (land.getDisplayName() != null && land.getDisplayName().equals(message)) {
            return Messages.get(MenusFile.class, "menus.miscellaneous_settings.messages.no_changes");
        }
        if (ColorTranslator.containsMiniMessageTag(message)) {
            return Messages.get(MenusFile.class, "menus.miscellaneous_settings.messages.minimessage_forbidden");
        }
        return null;
    }

    /* Validates the description. */
    private static String validateDescription(Land land, String message) {
        if (!LandManager.isValidLandDescription(message)) {
            return Messages.get(MenusFile.class, "menus.miscellaneous_settings.messages.invalid_description");
        }
        if (land.getDescription() != null && land.getDescription().equals(message)) {
            return Messages.get(MenusFile.class, "menus.miscellaneous_settings.messages.no_changes");
        }
        if (ColorTranslator.containsMiniMessageTag(message)) {
            return Messages.get(MenusFile.class, "menus.miscellaneous_settings.messages.minimessage_forbidden");
        }
        return null;
    }

    /* Validates the new owner. */
    private static boolean validateTransferOwnership(Player player, Land land, OfflinePlayer target) {
        if (target == null) {
            Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.player_not_found", "");
            return false;
        }
        if (BanManager.isBanned(land, target)) {
            Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.player_banned");
            return false;
        }
        if (land.isOwner(target)) {
            Messages.send(player, MenusFile.class, "menus.miscellaneous_settings.messages.no_permission");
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
