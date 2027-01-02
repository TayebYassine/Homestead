package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.resources.files.MenusFile;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.player.PlayerLeftLandEvent;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.menus.flag.GlobalPlayerFlagsMenu;
import me.tayebyassine.homestead.gui.menus.flag.LandWorldFlagsMenu;
import me.tayebyassine.homestead.gui.menus.member.PlayersManagementMenu;
import me.tayebyassine.homestead.gui.menus.rent.RentConfigMenu;
import me.tayebyassine.homestead.gui.menus.subsetarea.SubsetAreasMenu;
import me.tayebyassine.homestead.managers.*;
import me.tayebyassine.homestead.managers.LandManager.LandSorting;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandType;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.economy.UpkeepUtility;
import me.tayebyassine.homestead.utility.limit.Limits;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import me.tayebyassine.homestead.utility.time.LandTime;
import me.tayebyassine.homestead.utility.weather.LandWeather;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryClickEvent;

import java.util.function.BiConsumer;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * The main land management hub menu.
 */
public final class SelectedLandMainMenu {
    private static final String MENU_KEY = "land_menu";

    /* Creates the selected land main menu. */
    public SelectedLandMainMenu(Player player, Land land) {
        final boolean isEconomyEnabled = Homestead.VAULT.isEconomyReady();
        final boolean isUpkeepEnabled = isEconomyEnabled && Resources.<LandsFile>get(ResourceType.Lands).isUpkeepEnabled();
        final boolean isRentEnabled = isEconomyEnabled && Resources.<LandsFile>get(ResourceType.Lands).isRentingEnabled();
        final boolean isSubsetAreasEnabled = Resources.<LandsFile>get(ResourceType.Lands).isSubsetAreasEnabled();

        final Placeholder placeholder = new Placeholder()
                .add("{land}", land.getName())
                .add("{land-owner}", land.getOwnerName())
                .add("{land-bank}", Formatter.getBalance(land.getBank()))
                .add("{land-createdat}", Formatter.getDate(land.getCreatedAt()))
                .add("{land-chunks}", ChunkManager.getChunksOfLand(land).size())
                .add("{land-claims-max}", Limits.getLandLimit(land, Limits.LimitType.CLAIMS_PER_LAND))
                .add("{land-chunks-max}", Limits.getLandLimit(land, Limits.LimitType.CLAIMS_PER_LAND))
                .add("{land-areas}", AreaManager.getAreaCount(land))
                .add("{land-members}", MemberManager.getMembersOfLand(land).size())
                .add("{land-members-max}", Limits.getLandLimit(land, Limits.LimitType.MEMBERS_PER_LAND))
                .add("{upkeep-enabled}", Formatter.getToggle(isUpkeepEnabled))
                .add("{upkeep-date}", isUpkeepEnabled ? Formatter.getRemainingTime(land.getUpkeepAt()) : Formatter.getNever())
                .add("{upkeep-amount}", Formatter.getBalance(UpkeepUtility.getAmountToPay(land)))
                .add("{land-global-rank}", LandManager.getGlobalRank(land.getUniqueId()))
                .add("{land-rank-bank}", LandManager.getRank(LandSorting.BANK, land.getUniqueId()))
                .add("{land-rank-chunks}", LandManager.getRank(LandSorting.CHUNKS_COUNT, land.getUniqueId()))
                .add("{land-rank-members}", LandManager.getRank(LandSorting.MEMBERS_COUNT, land.getUniqueId()))
                .add("{land-rank-rating}", LandManager.getRank(LandSorting.RATING, land.getUniqueId()))
                .add("{land-logs}", LogManager.getLogs(land).size())
                .add("{land-logs-unread}", LogManager.getLogs(land).stream().filter(log -> !log.isRead()).count())
                .add("{land-mails}", MailManager.getMailCount(land))
                .add("{land-mails-unread}", MailManager.getUnreadCount(land))
                .add("{land-weather}", LandWeather.from(land.getWeather()))
                .add("{land-time}", LandTime.from(land.getTime()))
                .add("{subsetareas-enabled}", Formatter.getToggle(isSubsetAreasEnabled))
                .add("{land-subsetareas}", SubsetAreaManager.getSubsetAreasOfLand(land.getUniqueId()).size())
                .add("{land-subsetareas-max}", Limits.getLandLimit(land, Limits.LimitType.SUBSETAREAS_PER_LAND))
                .add("{rent-enabled}", Formatter.getToggle(isRentEnabled));

        final String claimedButton = Homestead.CLAIM_TYPE == LandType.AREA ? "claimed_list.area" : "claimed_list.chunk";

        final Menu.Builder<?> builder = Menu.builder(MENU_KEY, new Placeholder().add("{land}", land.getName()), 9 * 5)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player))
                .button(10, MenuButtons.getButton(MENU_KEY, claimedButton, placeholder), handleClaimedAreas(player, land))
                .button(11, MenuButtons.getButton(MENU_KEY, "subset_areas", placeholder), handleSubsetAreas(player, land))
                .button(12, MenuButtons.getButton(MENU_KEY, "global_player_flags", placeholder), handleGlobalPlayerFlags(player, land))
                .button(13, MenuButtons.getButton(MENU_KEY, "environmental_flags", placeholder), handleEnvironmentalFlags(player, land))
                .button(14, MenuButtons.getButton(MENU_KEY, "manage_players", placeholder), handlePlayersManagement(player, land))
                .button(15, MenuButtons.getButton(MENU_KEY, "land_groups", placeholder), handleGroups(player, land))
                .button(16, MenuButtons.getButton(MENU_KEY, "rent", placeholder), handleOpenRentMenu(player, land))

                .button(28, MenuButtons.getButton(MENU_KEY, "miscellaneous_settings", placeholder), handleMiscSettings(player, land))
                .button(29, MenuButtons.getButton(MENU_KEY, "levels", placeholder), handleLevels(player, land))
                .button(30, MenuButtons.getButton(MENU_KEY, "rewards", placeholder), handleRewards(player, land))
                .button(31, MenuButtons.getButton(MENU_KEY, "logs", placeholder), handleLogs(player, land))
                .button(32, MenuButtons.getButton(MENU_KEY, "weather_time", placeholder), handleWeatherTime(player, land))

                .item(33, MenuButtons.getButton(MENU_KEY, "upkeep", placeholder))
                .item(34, MenuButtons.getButton(MENU_KEY, "rank_information", placeholder))

                .button(36, MenuButtons.getBackButton(), handleBack(player, land));

        if (MemberManager.isMemberOfLand(land, player)) {
            builder.button(35, MenuButtons.getButton(MENU_KEY, "leave", placeholder), handleLeaveLand(player, land));
        }

        builder.fillEmptySlots()
                .build()
                .open(player);
    }

    /* Handles the players management action. */
    private static BiConsumer<Player, InventoryClickEvent> handlePlayersManagement(Player player, Land land) {
        return (_player, event) -> {
            if (checkLandExists(player, land) && event.isLeftClick()) {
                new PlayersManagementMenu(player, land);
            }
        };
    }

    /* Handles the claimed areas or chunks action. */
    private static BiConsumer<Player, InventoryClickEvent> handleClaimedAreas(Player player, Land land) {
        return (_player, event) -> {
            if (!checkLandExists(player, land) || !event.isLeftClick()) return;

            if (Homestead.CLAIM_TYPE == LandType.AREA) {
                new ClaimedAreasMenu(player, land);
            } else {
                new ClaimedChunksMenu(player, land);
            }
        };
    }

    /* Handles the global player flags action. */
    private static BiConsumer<Player, InventoryClickEvent> handleGlobalPlayerFlags(Player player, Land land) {
        return (_player, event) -> {
            if (!checkLandExists(player, land)) return;

            if (event.isLeftClick()) {
                new GlobalPlayerFlagsMenu(player, land);
            }
        };
    }

    /* Handles the environment flags action. */
    private static BiConsumer<Player, InventoryClickEvent> handleEnvironmentalFlags(Player player, Land land) {
        return (_player, event) -> {
            if (!checkLandExists(player, land)) return;

            if (event.isLeftClick()) {
                new LandWorldFlagsMenu(player, land);
            }
        };
    }

    /* Handles the misc settings action. */
    private static BiConsumer<Player, InventoryClickEvent> handleMiscSettings(Player player, Land land) {
        return (_player, event) -> {
            if (checkLandExists(player, land) && event.isLeftClick()) {
                new MiscellaneousSettingsMenu(player, land);
            }
        };
    }

    /* Handles the subset areas action. */
    private static BiConsumer<Player, InventoryClickEvent> handleSubsetAreas(Player player, Land land) {
        return (_player, event) -> {
            if (checkLandExists(player, land) && event.isLeftClick()) {
                new SubsetAreasMenu(player, land);
            }
        };
    }

    /* Handles the rewards action. */
    private static BiConsumer<Player, InventoryClickEvent> handleRewards(Player player, Land land) {
        return (_player, event) -> {
            if (checkLandExists(player, land) && event.isLeftClick()) {
                new Rewards(player, land, () -> new SelectedLandMainMenu(player, land));
            }
        };
    }

    /* Handles the open rent menu action. */
    private static BiConsumer<Player, InventoryClickEvent> handleOpenRentMenu(Player player, Land land) {
        return (_player, event) -> {
            if (!checkLandExists(player, land) || !event.isLeftClick()) return;

            if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
                Messages.send(player, MenusFile.class, "menus.land_menu.messages.no_permission");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            new RentConfigMenu(player, land, null);
        };
    }

    /* Handles the levels action. */
    private static BiConsumer<Player, InventoryClickEvent> handleLevels(Player player, Land land) {
        return (_player, event) -> {
            if (checkLandExists(player, land) && event.isLeftClick()) {
                new LandLevels(player, land, () -> new SelectedLandMainMenu(player, land));
            }
        };
    }

    /* Handles the land groups action. */
    private static BiConsumer<Player, InventoryClickEvent> handleGroups(Player player, Land land) {
        return (_player, event) -> {
            if (!checkLandExists(player, land) || !event.isLeftClick()) return;

            if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
                Messages.send(player, MenusFile.class, "menus.land_menu.messages.owner_only");
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            new LandGroupsMenu(player, land);
        };
    }

    /* Handles the logs action. */
    private static BiConsumer<Player, InventoryClickEvent> handleLogs(Player player, Land land) {
        return (_player, event) -> {
            if (!checkLandExists(player, land)) return;

            if (event.isLeftClick()) {
                new LandLogsMenu(player, land);
            } else if (event.isRightClick()) {
                new LandMailsMenu(player, land);
            }
        };
    }

    /* Handles the weather time action. */
    private static BiConsumer<Player, InventoryClickEvent> handleWeatherTime(Player player, Land land) {
        return (_player, event) -> {
            if (!checkLandExists(player, land)) return;

            if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.SET_WEATHER_AND_TIME)) {
                PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                return;
            }

            if (event.isLeftClick()) {
                if (!player.hasPermission("homestead.actions.lands.update.weather")) {
                    Messages.send(player, MenusFile.class, "menus.land_menu.messages.no_permission");
                    PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                    return;
                }

                final int newWeather = LandWeather.next(land.getWeather());

                land.setWeather(newWeather);
                LandManager.refreshWeather(land);

                LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_WEATHER, LandWeather.from(newWeather));
            } else if (event.isRightClick()) {
                if (!player.hasPermission("homestead.actions.lands.update.time")) {
                    Messages.send(player, MenusFile.class, "menus.land_menu.messages.no_permission");
                    PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
                    return;
                }

                final int newTime = LandTime.next(land.getTime());

                land.setTime(newTime);
                LandManager.refreshTime(land);

                LogManager.addLog(land, player, LogManager.PredefinedLog.UPDATE_TIME, LandTime.from(newTime));
            }

            PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);
            new SelectedLandMainMenu(player, land);
        };
    }

    /* Returns to the previous menu. */
    private static BiConsumer<Player, InventoryClickEvent> handleBack(Player player, Land land) {
        return (_player, event) -> {
            if (checkLandExists(player, land) && event.isLeftClick()) {
                new AllLandsMenu(player);
            }
        };
    }

    /* Handles the leave land action. */
    private static BiConsumer<Player, InventoryClickEvent> handleLeaveLand(Player player, Land land) {
        return (_player, event) -> {
            if (!checkLandExists(player, land) || !event.isLeftClick()) return;

            MemberManager.removeMemberFromLand(player, land);

            PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

            LogManager.addLog(land, player, LogManager.PredefinedLog.UNTRUST_PLAYER, player.getName());

            SelectedLandSession.randomize(player);

            Homestead.callEvent(new PlayerLeftLandEvent(land, player));

            new AllLandsMenu(player);
        };
    }

    /* Checks the land exists. */
    private static boolean checkLandExists(Player player, Land land) {
        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return false;
        }
        return true;
    }
}
