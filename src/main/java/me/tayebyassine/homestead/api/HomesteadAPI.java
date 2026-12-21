package me.tayebyassine.homestead.api;

import me.tayebyassine.homestead.Homestead;

/* Public API of the plugin. */
public interface HomesteadAPI {
    /* Returns the version. */
    String getVersion();

    /* Returns the plugin instance. */
    Homestead getInstance();
}