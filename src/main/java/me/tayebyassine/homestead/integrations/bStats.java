package me.tayebyassine.homestead.integrations;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.integrations.bstats.Metrics;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.managers.*;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.resources.files.LandsFile;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Callable;

/* Integration with bStats metrics. */
public final class bStats {
    /* Creates a new bStats instance. */
    public bStats(Homestead plugin) {
        try {
            final Metrics metrics = new Metrics(plugin, 25286);

            // Lands
            metrics.addCustomChart(new Metrics.SingleLineChart("lands", new Callable<Integer>() {
                /* Returns the number of lands. */
                @Override
                public Integer call() {
                    return LandManager.getAll().size();
                }
            }));

            // Subset-Areas
            metrics.addCustomChart(new Metrics.SingleLineChart("subset_areas", new Callable<Integer>() {
                /* Returns the number of subset areas. */
                @Override
                public Integer call() {
                    return SubsetAreaManager.getAll().size();
                }
            }));

            // Trusted Players
            metrics.addCustomChart(new Metrics.SingleLineChart("trusted_players", new Callable<Integer>() {
                /* Returns the number of trusted players. */
                @Override
                public Integer call() {
                    int players = 0;

                    for (Land land : LandManager.getAll()) {
                        players += MemberManager.getMembersOfLand(land).size();
                    }

                    return players;
                }
            }));

            // Chunks
            metrics.addCustomChart(new Metrics.SingleLineChart("chunks", new Callable<Integer>() {
                /* Returns the number of claimed chunks. */
                @Override
                public Integer call() {
                    int chunks = 0;

                    for (Land land : LandManager.getAll()) {
                        chunks += ChunkManager.getChunksOfLand(land).size();
                    }

                    return chunks;
                }
            }));

            // Database
            metrics.addCustomChart(new Metrics.AdvancedPie("database_provider", new Callable<Map<String, Integer>>() {
                /* Returns the database provider counts. */
                @Override
                public Map<String, Integer> call() {
                    final Map<String, Integer> map = new HashMap<>();

                    final Database database = Homestead.DATABASE;

                    if (database != null && database.getProvider() != null) {
                        map.put(database.getProvider().toString(), 1);
                    }

                    return map;
                }
            }));

            // Dynamic Maps
            metrics.addCustomChart(new Metrics.AdvancedPie("dynamic_maps", new Callable<Map<String, Integer>>() {
                /* Returns the enabled map plugin counts. */
                @Override
                public Map<String, Integer> call() {
                    final Map<String, Integer> map = new HashMap<>();

                    map.put("Dynmap", DynamicMaps.DYNMAP_INSTANCE == null ? 0 : 1);
                    map.put("Squaremap", DynamicMaps.SQUAREMAP_INSTANCE == null ? 0 : 1);
                    map.put("Pl3xMap", DynamicMaps.PL3XMAP_INSTANCE == null ? 0 : 1);
                    map.put("BlueMap", DynamicMaps.BLUEMAP_INSTANCE == null ? 0 : 1);

                    return map;
                }
            }));

            // Wars
            metrics.addCustomChart(new Metrics.SingleLineChart("wars", new Callable<Integer>() {
                /* Returns the number of wars. */
                @Override
                public Integer call() {
                    return WarManager.getAll().size();
                }
            }));

            // Land Storage
            metrics.addCustomChart(new Metrics.SimplePie("land_storage", () -> Resources.<LandsFile>get(ResourceType.Lands).isLandStorageEnabled() ? "Enabled" : "Disabled"));

            // Discord Webhook
            metrics.addCustomChart(new Metrics.SimplePie("discord_webhook", () -> Resources.<ConfigFile>get(ResourceType.Config).isDiscordEnabled() ? "Enabled" : "Disabled"));

        } catch (NoClassDefFoundError | IllegalStateException e) {
            Logger.error("Unable to communicate with bStats servers.");
        }
    }
}
