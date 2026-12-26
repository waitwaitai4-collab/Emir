package ru.alphabet;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.event.TickEvent;
import org.lwjgl.glfw.GLFW;

public class AlphabetClient {
    public static void init() {
        KeyMapping key = new KeyMapping("Меню игры «Алфавит»", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K,
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath("alphabetblocks", "main")));
        RegisterKeyMappingsEvent.BUS.addListener(event -> event.register(key));
        TickEvent.ClientTickEvent.Post.BUS.addListener(event -> {
            while (key.consumeClick()) Minecraft.getInstance().setScreen(new MenuScreen());
        });
    }
}
