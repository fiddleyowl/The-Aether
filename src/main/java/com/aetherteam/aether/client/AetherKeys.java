package com.aetherteam.aether.client;

import com.aetherteam.aether.Aether;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class AetherKeys {
    private static final KeyMapping.Category AETHER_CATEGORY = new KeyMapping.Category(Identifier.fromNamespaceAndPath(Aether.MODID, "category"));
    public final static KeyMapping OPEN_ACCESSORY_INVENTORY = new KeyMapping("key.aether.open_accessories.desc", GLFW.GLFW_KEY_I, AETHER_CATEGORY);
    public final static KeyMapping GRAVITITE_JUMP_ABILITY = new KeyMapping("key.aether.gravitite_jump_ability.desc", GLFW.GLFW_KEY_SPACE, AETHER_CATEGORY);
    public final static KeyMapping INVISIBILITY_TOGGLE = new KeyMapping("key.aether.invisibility_toggle.desc", GLFW.GLFW_KEY_V, AETHER_CATEGORY);

    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.registerCategory(AETHER_CATEGORY);
        event.register(OPEN_ACCESSORY_INVENTORY);
        event.register(GRAVITITE_JUMP_ABILITY);
        event.register(INVISIBILITY_TOGGLE);
    }
}
