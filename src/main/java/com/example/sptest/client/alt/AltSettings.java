package com.example.sptest.client.alt;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public final class AltSettings {
   public static final int DEFAULT_INTERVAL_MS = 600;
   public static final int MIN_INTERVAL_MS = 20;
   public static final int MAX_INTERVAL_MS = 20000;
   public static final double MIN_CPS = 0.05;
   public static final double MAX_CPS = 50.0;
   private static final File FILE = new File("sptest_alt_attack.json");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final Map<String, AltSettings.Entry> ENTRIES = new LinkedHashMap<>();
   private static boolean loaded;

   private AltSettings() {
   }

   public static synchronized void load() {
      loaded = true;
      if (FILE.exists()) {
         try (FileReader reader = new FileReader(FILE)) {
            Type type = (new TypeToken<Map<String, AltSettings.Entry>>() {}).getType();
            Map<String, AltSettings.Entry> stored = (Map<String, AltSettings.Entry>)GSON.fromJson(reader, type);
            ENTRIES.clear();
            if (stored != null) {
               for (Map.Entry<String, AltSettings.Entry> e : stored.entrySet()) {
                  if (e.getKey() != null && e.getValue() != null) {
                     AltSettings.Entry entry = e.getValue();
                     if (entry.intervalMs < 20 || entry.intervalMs > 20000) {
                        entry.intervalMs = 600;
                     }

                     if (entry.rightClickIntervalMs < 20 || entry.rightClickIntervalMs > 20000) {
                        entry.rightClickIntervalMs = 600;
                     }

                     if (entry.leftClickIntervalMs < 20 || entry.leftClickIntervalMs > 20000) {
                        entry.leftClickIntervalMs = 600;
                     }

                     if (entry.mode == null) {
                        entry.mode = AltSettings.AttackMode.NEAREST;
                     }

                     ENTRIES.put(key(e.getKey()), entry);
                  }
               }
            }
         } catch (Exception var8) {
            System.err.println("[Sptest-Alt] 读取 sptest_alt_attack.json 失败: " + var8.getMessage());
         }
      }
   }

   public static synchronized boolean isAutoAttack(String name) {
      ensureLoaded();
      AltSettings.Entry entry = ENTRIES.get(key(name));
      return entry != null && entry.enabled;
   }

   public static synchronized int getIntervalMs(String name) {
      ensureLoaded();
      AltSettings.Entry entry = ENTRIES.get(key(name));
      return entry == null ? 600 : entry.intervalMs;
   }

   public static synchronized double getCps(String name) {
      return 1000.0 / Math.max(1, getIntervalMs(name));
   }

   public static synchronized void setCps(String name, double cps) {
      double clamped = Math.max(0.05, Math.min(50.0, cps));
      setIntervalMs(name, (int)Math.round(1000.0 / clamped));
   }

   public static synchronized boolean isRightClick(String name) {
      ensureLoaded();
      AltSettings.Entry entry = ENTRIES.get(key(name));
      return entry != null && entry.rightClick;
   }

   public static synchronized void setRightClick(String name, boolean enabled) {
      ensureLoaded();
      entry(name).rightClick = enabled;
      save();
   }

   public static synchronized int getRightClickIntervalMs(String name) {
      ensureLoaded();
      AltSettings.Entry entry = ENTRIES.get(key(name));
      return entry == null ? 600 : entry.rightClickIntervalMs;
   }

   public static synchronized void setRightClickIntervalMs(String name, int intervalMs) {
      ensureLoaded();
      entry(name).rightClickIntervalMs = Math.max(20, Math.min(20000, intervalMs));
      save();
   }

   public static synchronized double getRightClickCps(String name) {
      return 1000.0 / Math.max(1, getRightClickIntervalMs(name));
   }

   public static synchronized boolean isLeftClick(String name) {
      ensureLoaded();
      AltSettings.Entry entry = ENTRIES.get(key(name));
      return entry != null && entry.leftClick;
   }

   public static synchronized void setLeftClick(String name, boolean enabled) {
      ensureLoaded();
      entry(name).leftClick = enabled;
      save();
   }

   public static synchronized int getLeftClickIntervalMs(String name) {
      ensureLoaded();
      AltSettings.Entry entry = ENTRIES.get(key(name));
      return entry == null ? 600 : entry.leftClickIntervalMs;
   }

   public static synchronized void setLeftClickIntervalMs(String name, int intervalMs) {
      ensureLoaded();
      entry(name).leftClickIntervalMs = Math.max(20, Math.min(20000, intervalMs));
      save();
   }

   public static synchronized double getLeftClickCps(String name) {
      return 1000.0 / Math.max(1, getLeftClickIntervalMs(name));
   }

   public static synchronized void setLeftClickCps(String name, double cps) {
      double clamped = Math.max(0.05, Math.min(50.0, cps));
      setLeftClickIntervalMs(name, (int)Math.round(1000.0 / clamped));
   }

   public static synchronized void setRightClickCps(String name, double cps) {
      double clamped = Math.max(0.05, Math.min(50.0, cps));
      setRightClickIntervalMs(name, (int)Math.round(1000.0 / clamped));
   }

   public static synchronized AltSettings.AttackMode getMode(String name) {
      ensureLoaded();
      AltSettings.Entry entry = ENTRIES.get(key(name));
      return entry == null ? AltSettings.AttackMode.NEAREST : entry.mode;
   }

   public static synchronized String getPassword(String name) {
      ensureLoaded();
      AltSettings.Entry entry = ENTRIES.get(key(name));
      return entry != null && entry.password != null ? entry.password : "";
   }

   public static synchronized void setPassword(String name, String password) {
      ensureLoaded();
      entry(name).password = password == null ? "" : password.trim();
      save();
   }

   public static synchronized void setAutoAttack(String name, boolean enabled) {
      ensureLoaded();
      entry(name).enabled = enabled;
      save();
   }

   public static synchronized void setIntervalMs(String name, int intervalMs) {
      ensureLoaded();
      entry(name).intervalMs = Math.max(20, Math.min(20000, intervalMs));
      save();
   }

   public static synchronized void setMode(String name, AltSettings.AttackMode mode) {
      ensureLoaded();
      entry(name).mode = mode == null ? AltSettings.AttackMode.NEAREST : mode;
      save();
   }

   private static void ensureLoaded() {
      if (!loaded) {
         load();
      }
   }

   private static AltSettings.Entry entry(String name) {
      return ENTRIES.computeIfAbsent(key(name), k -> new AltSettings.Entry());
   }

   private static String key(String name) {
      return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
   }

   private static void save() {
      try (FileWriter writer = new FileWriter(FILE)) {
         GSON.toJson(ENTRIES, writer);
      } catch (Exception var5) {
         System.err.println("[Sptest-Alt] 保存 sptest_alt_attack.json 失败: " + var5.getMessage());
      }
   }

   public static enum AttackMode {
      NEAREST("最近敌对生物"),
      CROSSHAIR("准星优先");

      private final String label;

      private AttackMode(String label) {
         this.label = label;
      }

      public String getLabel() {
         return this.label;
      }

      public static AltSettings.AttackMode parse(String value) {
         if (value == null) {
            return NEAREST;
         } else {
            String v = value.trim().toLowerCase(Locale.ROOT);
            return !v.equals("crosshair") && !v.equals("xhair") && !v.equals("准星") && !v.equals("当前准星") ? NEAREST : CROSSHAIR;
         }
      }
   }

   public static final class Entry {
      boolean enabled;
      int intervalMs = 600;
      AltSettings.AttackMode mode = AltSettings.AttackMode.NEAREST;
      boolean rightClick;
      int rightClickIntervalMs = 600;
      boolean leftClick;
      int leftClickIntervalMs = 600;
      String password;
   }
}
