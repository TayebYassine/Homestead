package me.tayebyassine.homestead.gui.menus.land;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.database.models.Area;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandType;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.ButtonData;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.AreaManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.resources.files.MenusFile;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.chunk.ChunkUtility;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.player.DelayedTeleport;
import me.tayebyassine.homestead.utility.player.OwedMoney;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * Paginated claimed areas manager for an area land.
 */
public final class ClaimedAreasMenu {
    private static final String MENU_KEY = "land_claimed_areas";

    private List<Area> areas;

    /* Creates the claimed areas menu. */
    public ClaimedAreasMenu(Player player, Land land) {
        if (Homestead.CLAIM_TYPE != LandType.AREA) return;

        this.areas = AreaManager.getAreasOfLand(land);

        PaginationMenu.builder(MENU_KEY, new Placeholder().add("{land}", land.getName()), 9 * 5)
                .requires(() -> Homestead.CLAIM_TYPE == LandType.AREA
                        && PlayerPermissions.hasPermissionToManageLand(land, player))
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(getItems(player, land))
                .fillEmptySlots()
                .goBack((_player, event) -> new SelectedLandMainMenu(player, land))
                .onClick((_player, context) -> handleAreaClick(player, land, context))
                .actionButton(1, MenuButtons.getButton(MENU_KEY, "information", new Placeholder()
                        .add("{land}", land.getName())
                        .add("{land-areas}", AreaManager.getAreaCount(land))), null)
                .build()
                .open(player);
    }

    /* Checks whether the area is still claimed. */
    private static boolean isStillClaimed(Land land, Area area) {
        return Homestead.AREA_CACHE.get(area.getUniqueId()) == area && area.getLandId() == land.getUniqueId();
    }

    /* Returns the center x coordinate of an area. */
    private static int getCenterX(Area area) {
        return area.getMinX() + (area.getMaxX() - area.getMinX()) / 2;
    }

    /* Returns the center z coordinate of an area. */
    private static int getCenterZ(Area area) {
        return area.getMinZ() + (area.getMaxZ() - area.getMinZ()) / 2;
    }

    /* Returns the display location of an area center. */
    private static Location getCenterLocation(Area area) {
        final World world = area.getWorld();
        final int x = getCenterX(area);
        final int z = getCenterZ(area);
        final int y = world == null ? 0 : world.getHighestBlockYAt(x, z);

        return new Location(world, x, y, z);
    }

    /* Handles the area click action. */
    private void handleAreaClick(Player player, Land land, PaginationMenu.ClickContext context) {
        if (context.index() >= areas.size()) return;

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        final Area area = areas.get(context.index());

        if (!isStillClaimed(land, area)) {
            areas = AreaManager.getAreasOfLand(land);
            context.instance().setItems(getItems(player, land));
            return;
        }

        if (context.event().isRightClick()) {
            handleTeleport(player, land, area);
        } else if (context.event().isLeftClick()) {
            handleDelete(player, land, area, context);
        }
    }

    /* Handles the teleport action. */
    private void handleTeleport(Player player, Land land, Area area) {
        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!player.hasPermission("homestead.actions.lands.teleport")) {
            Messages.send(player, MenusFile.class, "menus.land_claimed_areas.messages.no_permission");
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

        final World world = area.getWorld();

        if (world == null) {
            Messages.send(player, MenusFile.class, "menus.land_claimed_areas.messages.teleport_error_null");
            return;
        }

        final int centerX = getCenterX(area);
        final int centerZ = getCenterZ(area);

        player.closeInventory();

        Homestead.getInstance().runLocationTask(new Location(world, centerX, 64, centerZ), () -> {
            final Location location;

            if (world.getEnvironment() == World.Environment.NETHER) {
                location = ChunkUtility.findSafeNetherLocation(world, centerX, centerZ);
            } else {
                location = new Location(world, centerX + 0.5,
                        world.getHighestBlockYAt(centerX, centerZ) + 2, centerZ + 0.5);
            }

            if (location == null) return;

            location.setYaw(player.getLocation().getYaw());
            location.setPitch(player.getLocation().getPitch());

            Homestead.getInstance().runPlayerTask(player, () -> new DelayedTeleport(player, location));
        });
    }

    /* Handles the delete action. */
    private void handleDelete(Player player, Land land, Area area, PaginationMenu.ClickContext context) {
        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_UNCLAIM)) {
            Cooldown.sendCooldownMessage(player);
            return;
        }

        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!player.hasPermission("homestead.actions.lands.chunks.unclaim")) {
            Messages.send(player, MenusFile.class, "menus.land_claimed_areas.messages.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.UNCLAIM_CHUNKS)) {
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (Database.refusesChanges(player)) return;

        if (!isStillClaimed(land, area)) {
            areas = AreaManager.getAreasOfLand(land);
            context.instance().setItems(getItems(player, land));
            return;
        }

        Cooldown.startCooldown(player, Cooldown.Type.LAND_UNCLAIM);

        final long coveredChunks = countCoveredChunks(area);

        AreaManager.deleteArea(area.getUniqueId());

        final double chunkPrice = Resources.<LandsFile>get(ResourceType.Lands).getChunkPrice();
        final double refund = chunkPrice * coveredChunks;

        if (refund > 0) {
            OwedMoney.pay(land.getOwnerId(), refund);
        }

        Messages.send(player, MenusFile.class, "menus.land_claimed_areas.messages.area_unclaimed", land.getName(), Formatter.getBalance(refund));

        LogManager.addLog(land, player, LogManager.PredefinedLog.UNCLAIM_AREA);

        PlayerSound.play(player, PlayerSound.PredefinedSound.SUCCESS);

        areas = AreaManager.getAreasOfLand(land);
        context.instance().setItems(getItems(player, land));
    }

    /* Returns how many chunks an area touches. */
    private static long countCoveredChunks(Area area) {
        final long width = ((long) area.getMaxX() >> 4) - ((long) area.getMinX() >> 4) + 1;
        final long depth = ((long) area.getMaxZ() >> 4) - ((long) area.getMinZ() >> 4) + 1;

        return width * depth;
    }

    /* Returns the menu items. */
    private List<ItemStack> getItems(Player player, Land land) {
        final List<ItemStack> items = new ArrayList<>();

        for (int i = 0; i < areas.size(); i++) {
            final Area area = areas.get(i);

            final Placeholder placeholder = new Placeholder()
                    .add("{land}", land.getName())
                    .add("{index}", i + 1)
                    .add("{area-claimedat}", Formatter.getDate(area.getClaimedAt()))
                    .add("{area-center}", Formatter.getLocation(getCenterLocation(area)))
                    .add("{area-size}", area.getWidth() + "x" + area.getDepth());

            final ButtonData data = MenuButtons.getButtonData(MENU_KEY, "area");

            final World world = area.getWorld();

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
