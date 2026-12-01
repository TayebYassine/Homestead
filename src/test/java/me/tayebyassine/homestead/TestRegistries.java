package me.tayebyassine.homestead;

import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import org.bukkit.*;
import org.mockito.Mockito;

/** Registries that answer every key with a mock, so that sounds and items can be named without a server. */
public final class TestRegistries implements RegistryAccess {

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public <T extends Keyed> Registry<T> getRegistry(Class<T> type) {
        return Mockito.mock(Registry.class, call -> Keyed.class.isAssignableFrom(call.getMethod().getReturnType())
                ? Mockito.mock((Class) type) : Mockito.RETURNS_DEFAULTS.answer(call));
    }

    @Override
    @SuppressWarnings({"unchecked", "rawtypes"})
    public <T extends Keyed> Registry<T> getRegistry(RegistryKey<T> key) {
        return (Registry) getRegistry((Class) (key == RegistryKey.SOUND_EVENT ? Sound.class
                : key == RegistryKey.ITEM ? org.bukkit.inventory.ItemType.class : Keyed.class));
    }
}
