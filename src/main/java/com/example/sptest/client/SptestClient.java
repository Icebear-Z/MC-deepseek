package com.example.sptest.client;

import com.example.sptest.client.alt.AltBaritoneManager;
import com.example.sptest.client.alt.AltManager;
import com.example.sptest.client.alt.AltSettings;
import com.example.sptest.client.alt.AltTakeoverManager;
import com.example.sptest.client.antiafk.AntiAfkManager;
import com.example.sptest.client.command.ClientCommands;
import com.example.sptest.client.gui.MainScreen;
import com.example.sptest.client.gui.ReturnScreen;
import com.example.sptest.client.view.ViewManager;
import com.example.sptest.client.world.ConnectManager;
import com.example.sptest.client.world.WorldSaveManager;
import com.example.sptest.client.world.WorldSwitchManager;
import java.lang.reflect.Field;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.class_2960;
import net.minecraft.class_304;
import net.minecraft.class_442;
import net.minecraft.class_304.class_11900;
import net.minecraft.class_3675.class_307;

public class SptestClient implements ClientModInitializer {
   public static final String MOD_ID = "sptest";
   public static class_304 openKey;

   public void onInitializeClient() {
      com.example.sptest.client.ai.AiHud.register();
      try {
         ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
            if (!WorldSaveManager.isLoaded()) {
               try {
                  WorldSaveManager.load();
               } catch (Throwable var2x) {
                  System.err.println("[Sptest] 加载存档列表失败: " + var2x.getMessage());
               }
            }
         });
      } catch (Throwable var10) {
         System.err.println("[Sptest] 初始化存档列表失败: " + var10.getMessage());
      }

      try {
         ConnectManager.load();
      } catch (Throwable var9) {
         System.err.println("[Sptest] 加载服务器列表失败: " + var9.getMessage());
      }

      try {
         AltManager.load();
      } catch (Throwable var8) {
         System.err.println("[Sptest] 加载小号列表失败: " + var8.getMessage());
      }

      try {
         AltSettings.load();
      } catch (Throwable var7) {
         System.err.println("[Sptest] 加载小号自动攻击设置失败: " + var7.getMessage());
      }

      AntiAfkManager.init();

      try {
         ClientCommandRegistrationCallback.EVENT
            .register((ClientCommandRegistrationCallback)(dispatcher, registryAccess) -> ClientCommands.register(dispatcher));
      } catch (Throwable var6) {
         System.err.println("[Sptest] 注册客户端指令失败: " + var6.getMessage());
      }

      try {
         class_11900 category = class_11900.method_74698(class_2960.method_60655("sptest", "main"));
         openKey = KeyBindingHelper.registerKeyBinding(new class_304("key.sptest.open", class_307.field_1668, 74, category));
      } catch (Throwable var5) {
         System.err.println("[Sptest] 注册按键分类失败，使用默认: " + var5.getMessage());

         class_11900 fallbackCategory;
         try {
            Field f = class_11900.class.getDeclaredField("MISC");
            f.setAccessible(true);
            fallbackCategory = (class_11900)f.get(null);
         } catch (Throwable var4) {
            fallbackCategory = class_11900.method_74698(class_2960.method_60656("misc"));
         }

         openKey = KeyBindingHelper.registerKeyBinding(new class_304("key.sptest.open", class_307.field_1668, 74, fallbackCategory));
      }

      class_304 finalOpenKey = openKey;
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         if (finalOpenKey != null && client != null) {
            if (client.field_1755 == null) {
               try {
                  while (finalOpenKey.method_1436()) {
                     if (WorldSwitchManager.isInSinglePlayer()) {
                        client.method_1507(new ReturnScreen());
                     } else if (client.field_1687 != null && client.field_1724 != null && client.method_1562() != null && !client.method_1542()) {
                        client.method_1507(new MainScreen());
                     }
                  }
               } catch (Throwable var4x) {
                  System.err.println("[Sptest] 按键处理异常: " + var4x.getMessage());
               }
            }

            try {
               AntiAfkManager.tick(client);
            } catch (Throwable var3x) {
            }
         }
      });
      ClientTickEvents.START_CLIENT_TICK.register(AltBaritoneManager::tickStart);
      ClientTickEvents.END_CLIENT_TICK
         .register(
            (EndTick)client -> {
               try {
                  AltBaritoneManager.tickEnd(client);
               } catch (Throwable var6x) {
                  System.err.println("[Sptest] 小号 Baritone tick 异常: " + var6x.getMessage());
               }

               try {
                  AltManager.tick(client);
               } catch (Throwable var5x) {
                  System.err.println("[Sptest] 小号 tick 异常: " + var5x.getMessage());
               }

               try {
                  AltTakeoverManager.tick(client);
               } catch (Throwable var4x) {
                  System.err.println("[Sptest] 小号接管 tick 异常: " + var4x.getMessage());
               }

               try {
                  ViewManager.tick(client);
               } catch (Throwable var3x) {
                  System.err.println("[Sptest] 视角 tick 异常: " + var3x.getMessage());
               }

               try {
                  if (client.field_1687 == null
                     && !WorldSwitchManager.isInSinglePlayer()
                     && !WorldSwitchManager.isEnteringSinglePlayer()
                     && !AltTakeoverManager.isMainParkedRecoverable()
                     && client.field_1755 instanceof class_442) {
                     AltManager.disconnectAll();
                     AltTakeoverManager.reset();
                     ViewManager.reset();
                  }
               } catch (Throwable var2x) {
               }
            }
         );
      System.out.println("[Sptest] 初始化完成");
   }
}
