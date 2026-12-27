package me.tayebyassine.homestead.commands.standard.subcommands;

import java.util.List;

import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.storage.LandStorage;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Sub-command ({@code /hs storage}) that opens the storage of the current land.
 */
public final class StorageSubCmd extends SubCommandBuilder {

    /* Creates the storage subcommand. */
    public StorageSubCmd() {
        super("storage");
        setLandPermission("homestead.actions.lands.storage");
        setUsages(List.of("/hs storage"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (!Resources.<LandsFile>get(ResourceType.Lands).isLandStorageEnabled()) {
            Messages.send(player, "commands.storage.feature_disabled");
            return true;
        }

        final Land land = SelectedLandSession.get(player);

        if (land == null) {
            Messages.send(player, "commands.storage.no_selected_land");
            return true;
        }

        if (!(PlayerPermissions.isOperator(player) || land.isOwner(player) || MemberManager.isMemberOfLand(land, player))) {
            Messages.send(player, "commands.storage.not_member");
            return true;
        }

        if (!LandStorage.hasStorage(land)) {
            LandStorage.createStorage(land, Resources.<LandsFile>get(ResourceType.Lands).getLandStorageSize());
        }

        LandStorage.openStorage(land, player);

        return true;
    }
}
