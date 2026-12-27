package me.tayebyassine.homestead.integrations.faststats;

import dev.faststats.FastStatsContext;
import dev.faststats.bukkit.FastStatsBukkit;
import me.tayebyassine.homestead.Homestead;

/* Creates the FastStats metrics context. */
public class Metrics {
    /* Creates a new Metrics instance. */
    public Metrics(Homestead plugin) {
        final FastStatsContext context = FastStatsBukkit.builder(plugin)
                .token("f8be7c43060ca8494ee5c93b3e551261")
                .metrics(dev.faststats.Metrics.Factory::create)
                .build();

        context.ready();
    }
}
