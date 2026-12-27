package me.tayebyassine.homestead;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.*;
import org.bukkit.block.BlockType;
import org.bukkit.damage.DamageType;
import org.mockito.Mockito;

import java.lang.reflect.Proxy;
import java.util.List;

/** Registries that answer every key with a mock, so that sounds and items can be named without a server. */
public final class TestRegistries implements RegistryAccess {

    /** Block names that do not react to a click, and item names that are no blocks; every other block reacts. */
    private static final List<String> PLAIN = List.of("stone", "dirt", "grass_block", "oak_planks");
    private static final List<String> ITEMS = List.of("stick", "shears", "glass_bottle", "flint_and_steel",
            "fire_charge", "ender_pearl", "oak_boat", "painting", "cow_spawn_egg");

    /**
     * Made on first use, not when this provider is made: the provider is made while a registry constant is
     * being read, and mocking {@link Registry} at that moment would read the provider that is not there yet.
     */
    private static final class Made {
        private static final Registry<?> BLOCKS = Mockito.mock(Registry.class, call -> {
            if (!Keyed.class.isAssignableFrom(call.getMethod().getReturnType())) return Mockito.RETURNS_DEFAULTS.answer(call);
            final String name = ((NamespacedKey) call.getArgument(0)).getKey();
            if (ITEMS.contains(name)) return null;
            // a proxy, because the constants of this interface are read while it is being made
            return Proxy.newProxyInstance(BlockType.class.getClassLoader(), new Class<?>[]{BlockType.Typed.class},
                    (type, method, arguments) -> switch (method.getName()) {
                        case "isInteractable" -> !PLAIN.contains(name);
                        case "isAir" -> name.equals("air");
                        default -> throw new UnsupportedOperationException(method.getName());
                    });
        });

        private static final Registry<?> DAMAGE_TYPES = Mockito.mock(Registry.class, call ->
                Keyed.class.isAssignableFrom(call.getMethod().getReturnType())
                        ? Proxy.newProxyInstance(DamageType.class.getClassLoader(), new Class<?>[]{DamageType.class},
                                (type, method, arguments) -> null)
                        : Mockito.RETURNS_DEFAULTS.answer(call));
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public <T extends Keyed> Registry<T> getRegistry(Class<T> type) {
        return Mockito.mock(Registry.class, call -> Keyed.class.isAssignableFrom(call.getMethod().getReturnType())
                ? Mockito.mock((Class) type) : Mockito.RETURNS_DEFAULTS.answer(call));
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public <T extends Keyed> Registry<T> getRegistry(RegistryKey<T> key) {
        if (key == RegistryKey.DAMAGE_TYPE) return (Registry) Made.DAMAGE_TYPES;
        if (key == RegistryKey.BLOCK) return (Registry) Made.BLOCKS;
        return (Registry) getRegistry((Class) (key == RegistryKey.SOUND_EVENT ? Sound.class
                : key == RegistryKey.MOB_EFFECT ? org.bukkit.potion.PotionEffectType.class
                : key == RegistryKey.ATTRIBUTE ? org.bukkit.attribute.Attribute.class
                : key == RegistryKey.ITEM ? org.bukkit.inventory.ItemType.class : Keyed.class));
    }
}
