package me.tayebyassine.homestead.util.minecraft.commands;

import me.tayebyassine.homestead.util.java.ListUtils;

import java.util.ArrayList;
import java.util.List;

/* Filters command tab completions. */
public final class AutoCompleteFilter {
    /* Creates a new AutoCompleteFilter instance. */
    private AutoCompleteFilter() {
    }

    /* Filters the tab completion suggestions. */
    public static List<String> filter(List<String> suggestions, String[] args) {
        suggestions = ListUtils.removeDuplications(suggestions);

        List<String> filtered = new ArrayList<String>();

        for (String suggestion : suggestions) {
            if (suggestion == null) {
                continue;
            }

            if (suggestion.toLowerCase().startsWith(args[args.length - 1].toLowerCase())) {
                filtered.add(suggestion);
            }
        }

        if (filtered.isEmpty()) {
            filtered.add("?");
        }

        return filtered;
    }
}
