package me.tayebyassine.homestead.integrations;

import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.database.models.War;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.economy.UpkeepUtility;
import me.tayebyassine.homestead.utility.limit.Limits;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

/* Integration with PlaceholderAPI. */
public final class PlaceholderAPI extends PlaceholderExpansion {
    /* Creates a new PlaceholderAPI instance. */
    public PlaceholderAPI() {
    }

    /* Returns the identifier. */
    @Override
    public @NotNull String getIdentifier() {
        return "Homestead";
    }

    /* Returns the author. */
    @Override
    public @NotNull String getAuthor() {
        return "TayebYassine";
    }

    /* Returns the version. */
    @Override
    public @NotNull String getVersion() {
        return Homestead.getVersion();
    }

    /* Persists the value. */
    @Override
    public boolean persist() {
        return true;
    }

    /* Checks whether the placeholder hook can register. */
    @Override
    public boolean canRegister() {
        return true;
    }

    /* Handles the placeholder request event. */
    @Override
    public String onPlaceholderRequest(Player player, @NotNull String params) {
        if (player == null) {
            return "";
        }

        final Land land = SelectedLandSession.get(player);
        final Location location = player.getLocation();
        final Chunk chunk = location.getChunk();
        final Land currentLand = ChunkManager.getLandOwnsTheChunk(chunk);

        return switch (params.toLowerCase()) {
            case "land_bank" -> {
                if (land == null) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("land_bank");
                }

                yield Formatter.getBalance(land.getBank());
            }
            case "land_name" -> {
                if (land == null) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("land_name");
                }

                yield land.getName();
            }
            case "land_rank" -> {
                if (land == null) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("land_rank");
                }

                yield String.valueOf(LandManager.getGlobalRank(land.getUniqueId()));
            }
            case "land_claimed_chunks" -> {
                if (land == null) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("land_claimed_chunks");
                }

                yield String.valueOf(ChunkManager.getChunksOfLand(land).size());
            }
            case "land_max_chunks" -> {
                if (land == null) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("land_max_chunks");
                }

                yield String.valueOf(Limits.getLandLimit(land, Limits.LimitType.CLAIMS_PER_LAND));
            }
            case "land_trusted_members" -> {
                if (land == null) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("land_trusted_members");
                }

                yield String.valueOf(MemberManager.getMembersOfLand(land).size());
            }
            case "land_max_members" -> {
                if (land == null) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("land_max_members");
                }

                yield String.valueOf(Limits.getLandLimit(land, Limits.LimitType.MEMBERS_PER_LAND));
            }
            case "land_subsetareas" -> {
                if (land == null || !Resources.<LandsFile>get(ResourceType.Lands).isSubsetAreasEnabled()) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("land_subsetareas");
                }

                yield String.valueOf(MemberManager.getMembersOfLand(land).size());
            }
            case "land_max_subsetareas" -> {
                if (land == null || !Resources.<LandsFile>get(ResourceType.Lands).isSubsetAreasEnabled()) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("land_max_subsetareas");
                }

                yield String.valueOf(Limits.getLandLimit(land, Limits.LimitType.SUBSETAREAS_PER_LAND));
            }
            case "land_current" -> {
                if (currentLand == null) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("land_current");
                }

                yield currentLand.getName();
            }
            case "upkeep_amount" -> {
                if (land == null || !Resources.<LandsFile>get(ResourceType.Lands).isUpkeepEnabled()) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("upkeep_amount");
                }

                yield Formatter.getBalance(UpkeepUtility.getAmountToPay(land));
            }
            case "upkeep_at" -> {
                if (land == null || !Resources.<LandsFile>get(ResourceType.Lands).isUpkeepEnabled()) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("upkeep_at");
                }

                yield Formatter.getRemainingTime(land.getUpkeepAt());
            }
            case "tax_amount" -> {
                if (land == null || !Resources.<LandsFile>get(ResourceType.Lands).isTaxesEnabled()) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("tax_amount");
                }

                yield Formatter.getBalance(land.getTaxes());
            }
            case "tax_at" -> {
                if (land == null || !Resources.<LandsFile>get(ResourceType.Lands).isTaxesEnabled()) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("tax_at_date");
                }

                final Member member = MemberManager.getMemberOfLand(land, player);

                if (member == null) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("tax_at_date");
                }

                yield Formatter.getDuration(member.getTaxesAt());
            }
            case "war_name" -> {
                final War war = land == null ? null : WarManager.findWarByLand(land.getUniqueId());

                if (war == null || !Resources.<LandsFile>get(ResourceType.Lands).isWarsEnabled()) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("war_name");
                }

                yield war.getName();
            }
            case "war_prize" -> {
                final War war = land == null ? null : WarManager.findWarByLand(land.getUniqueId());

                if (war == null || !Resources.<LandsFile>get(ResourceType.Lands).isWarsEnabled()) {
                    yield Resources.<ConfigFile>get(ResourceType.Config).getPlaceholderDefault("war_prize");
                }

                yield Formatter.getBalance(war.getPrize());
            }
            default -> null;
        };
    }
}