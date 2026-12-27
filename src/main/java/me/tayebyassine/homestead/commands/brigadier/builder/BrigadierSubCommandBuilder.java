package me.tayebyassine.homestead.commands.brigadier.builder;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;

import java.util.ArrayList;
import java.util.List;

/**
 * A single literal node (and its optional arguments and nested literals) of a Brigadier command tree.
 * Instances are obtained through {@link BrigadierCommandBuilder#literalSub(String)}.
 */
public final class BrigadierSubCommandBuilder {

    private final BrigadierCommandBuilder parent;
    private final LiteralArgumentBuilder<Object> builder;

    private final List<ArgumentNode> arguments = new ArrayList<>();
    private final List<BrigadierSubCommandBuilder> nestedSubs = new ArrayList<>();
    private BrigadierSubCommandBuilder parentSub;

    /* Creates a new BrigadierSubCommandBuilder instance. */
    BrigadierSubCommandBuilder(BrigadierCommandBuilder parent, String name) {
        this.parent = parent;
        this.builder = LiteralArgumentBuilder.literal(name);
    }

    /**
     * Appends a free-form string argument.
     */
    public BrigadierSubCommandBuilder stringArg(String name) {
        arguments.add(new ArgumentNode(name, StringArgumentType.string()));
        return this;
    }

    /**
     * Appends a greedy string argument (consumes the remainder of the input).
     */
    public BrigadierSubCommandBuilder greedyStringArg(String name) {
        arguments.add(new ArgumentNode(name, StringArgumentType.greedyString()));
        return this;
    }

    /**
     * Appends an integer argument.
     */
    public BrigadierSubCommandBuilder intArg(String name) {
        arguments.add(new ArgumentNode(name, IntegerArgumentType.integer()));
        return this;
    }

    /**
     * Appends an integer argument restricted to the given range (inclusive).
     */
    public BrigadierSubCommandBuilder intArg(String name, int min, int max) {
        arguments.add(new ArgumentNode(name, IntegerArgumentType.integer(min, max)));
        return this;
    }

    /**
     * Appends a nested literal to this node.
     */
    public BrigadierSubCommandBuilder literalSub(String name) {
        final BrigadierSubCommandBuilder nested = new BrigadierSubCommandBuilder(parent, name);
        nested.parentSub = this;
        nestedSubs.add(nested);
        return nested;
    }

    /**
     * Ends the current chain and returns the root {@link BrigadierCommandBuilder}.
     */
    public BrigadierCommandBuilder end() {
        return parent;
    }

    /**
     * Ends a nested literal and returns its parent node.
     */
    public BrigadierSubCommandBuilder endNested() {
        return parentSub;
    }

    /* Builds the result. */
    LiteralArgumentBuilder<Object> build() {
        if (arguments.isEmpty()) {
            for (BrigadierSubCommandBuilder nested : nestedSubs) {
                builder.then(nested.build());
            }
            return builder;
        }

        RequiredArgumentBuilder<Object, ?> current = null;

        for (int i = arguments.size() - 1; i >= 0; i--) {
            final ArgumentNode arg = arguments.get(i);
            final RequiredArgumentBuilder<Object, ?> argBuilder =
                    RequiredArgumentBuilder.argument(arg.name, arg.type);

            if (current == null && !nestedSubs.isEmpty()) {
                for (BrigadierSubCommandBuilder nested : nestedSubs) {
                    argBuilder.then(nested.build());
                }
            }

            if (current != null) {
                argBuilder.then(current);
            }

            current = argBuilder;
        }

        builder.then(current);
        return builder;
    }

    /**
     * Holds an argument name and its Brigadier {@link ArgumentType}.
     */
    private record ArgumentNode(String name, ArgumentType<?> type) {
    }
}
