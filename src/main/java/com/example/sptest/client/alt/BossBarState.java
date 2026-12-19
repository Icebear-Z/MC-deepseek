package com.example.sptest.client.alt;

import com.example.sptest.client.mixin.BossBarHudAccessor;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.class_2561;
import net.minecraft.class_2629;
import net.minecraft.class_310;
import net.minecraft.class_337;
import net.minecraft.class_345;
import net.minecraft.class_1259.class_1260;
import net.minecraft.class_1259.class_1261;
import net.minecraft.class_2629.class_5881;

public final class BossBarState implements class_5881 {
   private final Map<UUID, class_345> bars = new LinkedHashMap<>();

   public synchronized void handle(class_2629 packet) {
      packet.method_34091(this);
   }

   public synchronized void clear() {
      this.bars.clear();
   }

   public synchronized void method_34103(
      UUID uuid, class_2561 name, float percent, class_1260 color, class_1261 style, boolean darkenSky, boolean dragonMusic, boolean thickenFog
   ) {
      this.bars.put(uuid, new class_345(uuid, name, percent, color, style, darkenSky, dragonMusic, thickenFog));
   }

   public synchronized void method_34099(UUID uuid) {
      this.bars.remove(uuid);
   }

   public synchronized void method_34100(UUID uuid, float percent) {
      class_345 bar = this.bars.get(uuid);
      if (bar != null) {
         bar.method_5408(percent);
      }
   }

   public synchronized void method_34102(UUID uuid, class_2561 name) {
      class_345 bar = this.bars.get(uuid);
      if (bar != null) {
         bar.method_5413(name);
      }
   }

   public synchronized void method_34101(UUID uuid, class_1260 color, class_1261 style) {
      class_345 bar = this.bars.get(uuid);
      if (bar != null) {
         bar.method_5416(color);
         bar.method_5409(style);
      }
   }

   public synchronized void method_34104(UUID uuid, boolean darkenSky, boolean dragonMusic, boolean thickenFog) {
      class_345 bar = this.bars.get(uuid);
      if (bar != null) {
         bar.method_5406(darkenSky);
         bar.method_5410(dragonMusic);
         bar.method_5411(thickenFog);
      }
   }

   public synchronized void captureFromHud() {
      this.bars.clear();
      Map<UUID, class_345> hud = hudBars();
      if (hud != null) {
         this.bars.putAll(hud);
      }
   }

   public synchronized void applyToHud() {
      Map<UUID, class_345> hud = hudBars();
      if (hud != null) {
         hud.clear();
         hud.putAll(this.bars);
      }
   }

   public static void clearHud() {
      Map<UUID, class_345> hud = hudBars();
      if (hud != null) {
         hud.clear();
      }
   }

   private static Map<UUID, class_345> hudBars() {
      class_310 client = class_310.method_1551();
      if (client != null && client.field_1705 != null) {
         class_337 hud = client.field_1705.method_1740();
         return ((BossBarHudAccessor)hud).sptest$getBossBars();
      } else {
         return null;
      }
   }
}
