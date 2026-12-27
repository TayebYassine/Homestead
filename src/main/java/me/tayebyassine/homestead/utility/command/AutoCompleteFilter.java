package me.tayebyassine.homestead.utility.command;

import me.tayebyassine.homestead.utility.java.ListUtility;

import java.util.ArrayList;
import java.util.List;

/* Filters command tab completions. */
public final class AutoCompleteFilter {
    private AutoCompleteFilter() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Filters the tab completion suggestions. */
    public static List<String> filter(List<String> suggestions, String[] args) {
        suggestions = ListUtility.removeDuplications(suggestions);

        final List<String> filtered = new ArrayList<String>();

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
