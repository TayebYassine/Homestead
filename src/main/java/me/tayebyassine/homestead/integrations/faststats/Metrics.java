package me.tayebyassine.homestead.integrations.faststats;

import dev.faststats.FastStatsContext;
import dev.faststats.bukkit.FastStatsBukkit;
import me.tayebyassine.homestead.Homestead;

public class Metrics {
    public Metrics(Homestead plugin) {
        FastStatsContext context = FastStatsBukkit.builder(plugin)
                .token("f8be7c43060ca8494ee5c93b3e551261")
                .metrics(dev.faststats.Metrics.Factory::create)
                .build();

        context.ready();
    }
}
