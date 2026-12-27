package me.tayebyassine.homestead.utility.http;

import me.tayebyassine.homestead.Homestead;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;

/* Checks for new plugin versions. */
public final class UpdateChecker {
    private UpdateChecker() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Fetches the latest version available from the GitHub repository.
     *
     * @return Latest version available from the GitHub repository.
     */
    public static FetchedUpdateData fetch() {
        try {
            final URI uri = URI.create("https://raw.githubusercontent.com/TayebYassine/Homestead/main/version.yml");
            final URL url = uri.toURL();
            final HttpURLConnection connection = (HttpURLConnection) url.openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(5_000);
            connection.setReadTimeout(5_000);

            try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream()))) {
                final String response = reader.readLine();

                return new FetchedUpdateData(Homestead.getVersion(), response, false);
            }
        } catch (IOException e) {
            return new FetchedUpdateData(Homestead.getVersion(), null, true);
        }
    }

    /**
     * Holds the result of an update check against the remote repository.
     *
     * @param current Currently installed version.
     * @param latest Latest available version.
     * @param errored {@code true} if the update check failed.
     */
    public record FetchedUpdateData(String current, String latest, boolean errored) {
    }
}
