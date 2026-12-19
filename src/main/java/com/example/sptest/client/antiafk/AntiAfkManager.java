package com.example.sptest.client.antiafk;

import com.example.sptest.client.world.WorldSwitchManager;
import net.minecraft.class_310;
import net.minecraft.class_634;
import net.minecraft.class_746;
import net.minecraft.class_2828.class_2831;

public class AntiAfkManager {
   private static boolean enabled = false;
   private static int tickCounter = 0;
   private static final int INTERVAL_TICKS = 200;

   public static void setEnabled(boolean v) {
      enabled = v;
      tickCounter = 0;
   }

   public static boolean isEnabled() {
      return enabled;
   }

   public static void init() {
   }

   public static void start() {
   }

   public static void stop() {
      enabled = false;
   }

   public static void tick(class_310 client) {
      if (enabled && WorldSwitchManager.isInSinglePlayer()) {
         class_634 serverHandler = WorldSwitchManager.getServerNetworkHandler();
         if (serverHandler != null) {
            tickCounter++;
            if (tickCounter >= 200) {
               tickCounter = 0;

               try {
                  class_746 player = WorldSwitchManager.getServerPlayer();
                  if (player != null) {
                     float yaw = player.method_36454();
                     float pitch = player.method_36455();
                     float delta = System.nanoTime() % 2L == 0L ? 0.1F : -0.1F;
                     serverHandler.method_52787(new class_2831(yaw + delta, pitch, false, false));
                  }
               } catch (Throwable var6) {
               }
            }
         }
      }
   }
}
