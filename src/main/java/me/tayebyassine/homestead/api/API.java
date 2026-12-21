package me.tayebyassine.homestead.api;

import me.tayebyassine.homestead.Homestead;

/* Default implementation of the public API. */
public class API implements HomesteadAPI {
    /* Returns the version. */
    public String getVersion() {
        return Homestead.getVersion();
    }

    /* Returns the plugin instance. */
    public Homestead getInstance() {
        return Homestead.getInstance();
    }
}
