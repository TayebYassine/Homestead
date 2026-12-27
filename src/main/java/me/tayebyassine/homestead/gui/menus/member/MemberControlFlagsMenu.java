package me.tayebyassine.homestead.gui.menus.member;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.FlagCalculator;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Group;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Per-member control flag configuration menu.
 */
public final class MemberControlFlagsMenu {
    private static final String MENU_KEY = "land_member_control_flags";

    /* Creates the member control flags menu. */
    public MemberControlFlagsMenu(Player player, Land land, Member member) {
        final List<ItemStack> items = new ArrayList<>();
        final Group group = member.getGroup();
        final long flags = group == null ? 0L : group.getControlFlags();

        for (String flagString : Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(ControlFlag.getFlags())) {
            final boolean value = FlagCalculator.isFlagSet(flags, ControlFlag.parse(flagString));
            items.add(MenuButtons.getFlagButton(MENU_KEY, 0, flagString, value));
        }

        PaginationMenu.builder(MENU_KEY, new Placeholder().add("{playername}", member.getPlayerName()), 9 * 5)
                .requires(() -> PlayerPermissions.hasPermissionToManageLand(land, player)
                        && Homestead.MEMBER_CACHE.get(member.getUniqueId()) == member)
                .nextPageItem(MenuButtons.getNextPageButton())
                .prevPageItem(MenuButtons.getPreviousPageButton())
                .items(items)
                .fillEmptySlots()
                .goBack((_player, event) -> new TrustedPlayersMenu(player, land))
                .onClick((_player, context) -> handleFlagClick(player, land, member, context))
                .build()
                .open(player);
    }

    /* Handles the flag click action. */
    private void handleFlagClick(Player player, Land land, Member member, PaginationMenu.ClickContext context) {
        if (LandManager.findLand(land.getUniqueId()) == null) {
            player.closeInventory();
            return;
        }

        if (!MemberManager.isMemberOfLand(land.getUniqueId(), member.getPlayerId())) {
            player.closeInventory();
            return;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE)) return;

        if (!player.hasPermission("homestead.actions.lands.update.flags.members")) {
            Messages.send(player, "common.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!PlayerPermissions.isOperator(player) && !land.isOwner(player)) {
            Messages.send(player, "common.no_permission");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        final String flagString = Resources.<FlagsFile>get(ResourceType.Flags).getMenuFlags(ControlFlag.getFlags()).get(context.index());

        if (Resources.<FlagsFile>get(ResourceType.Flags).isFlagDisabled(flagString)) {
            Messages.send(player, "commands.flags.flag_disabled");
            PlayerSound.play(player, PlayerSound.PredefinedSound.DENIED);
            return;
        }

        if (!context.event().isLeftClick()) return;

        final Group group = member.getGroup();

        if (group == null) return;

        final long flags = group.getControlFlags();
        final long flag = ControlFlag.parse(flagString);
        final boolean isSet = FlagCalculator.isFlagSet(flags, flag);

        Cooldown.startCooldown(player, Cooldown.Type.FLAG_CHANGE_STATE);

        group.setControlFlags(isSet
                ? FlagCalculator.removeFlag(flags, flag)
                : FlagCalculator.addFlag(flags, flag));

        PlayerSound.play(player, PlayerSound.PredefinedSound.CLICK);

        context.instance().replaceSlot(context.index(), MenuButtons.getFlagButton(MENU_KEY, 0, flagString, !isSet));
    }
}
