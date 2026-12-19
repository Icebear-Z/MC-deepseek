package com.example.sptest.client.world;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.class_310;

public class WorldSaveManager {
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final List<WorldSaveManager.SaveEntry> saves = new ArrayList<>();
   private static volatile boolean loaded = false;

   public static List<WorldSaveManager.SaveEntry> getSaves() {
      if (!loaded) {
         load();
      } else {
         scanSavesDir();
      }

      return saves;
   }

   public static List<WorldSaveManager.SaveEntry> rescan() {
      saves.clear();
      loaded = false;
      load();
      return saves;
   }

   public static boolean isLoaded() {
      return loaded;
   }

   public static File getSavesDir() {
      class_310 client = class_310.method_1551();
      if (client != null) {
         try {
            try {
               Method m = class_310.class.getMethod("getRunDirectory");
               if (m.invoke(client) instanceof File f && f.exists()) {
                  return new File(f, "saves");
               }
            } catch (Throwable var7) {
            }

            try {
               Field f = class_310.class.getField("runDirectory");
               if (f.get(client) instanceof File fd && fd.exists()) {
                  return new File(fd, "saves");
               }
            } catch (Throwable var6) {
            }

            try {
               Method m = class_310.class.getDeclaredMethod("getRunDir");
               m.setAccessible(true);
               if (m.invoke(client) instanceof File f && f.exists()) {
                  return new File(f, "saves");
               }
            } catch (Throwable var5) {
            }

            try {
               Field f = class_310.class.getDeclaredField("gameDir");
               f.setAccessible(true);
               if (f.get(client) instanceof File gd && gd.exists()) {
                  return new File(gd, "saves");
               }
            } catch (Throwable var4) {
            }
         } catch (Throwable var8) {
            System.err.println("[Sptest] getSavesDir 反射链异常: " + var8.getMessage());
         }
      }

      File fallback = new File("saves");
      System.err.println("[Sptest] ⚠️  getSavesDir 全部反射失败，回退到相对路径: " + fallback.getAbsolutePath());
      return fallback;
   }

   private static File getSaveFile() {
      File savesDir = getSavesDir();
      return new File(savesDir.getParentFile(), "sptest_saves.json");
   }

   public static void load() {
      if (!WorldSaveManager.loaded) {
         WorldSaveManager.loaded = true;

         try {
            File saveFile = getSaveFile();
            if (saveFile.exists()) {
               Type type = (new TypeToken<List<WorldSaveManager.SaveEntry>>() {}).getType();

               try (FileReader r = new FileReader(saveFile)) {
                  List<WorldSaveManager.SaveEntry> loaded = (List<WorldSaveManager.SaveEntry>)GSON.fromJson(r, type);
                  if (loaded != null) {
                     for (WorldSaveManager.SaveEntry e : loaded) {
                        migrateLegacy(e);
                        saves.add(e);
                     }
                  }
               }
            }
         } catch (Exception var8) {
            System.err.println("[Sptest] 加载存档列表失败: " + var8.getMessage());
         }

         scanSavesDir();
      }
   }

   private static void migrateLegacy(WorldSaveManager.SaveEntry e) {
      if (e.worldType == null) {
         e.worldType = "flat";
      }

      if (e.flatLayers == null || e.flatLayers.isEmpty()) {
         e.flatLayers = new ArrayList<>();
         e.flatLayers.add("minecraft:smooth_stone");
      }

      if (e.seed == null) {
         e.seed = "";
      }
   }

   private static void scanSavesDir() {
      try {
         File savesDir = getSavesDir();
         System.out.println("[Sptest] 扫描 saves 目录: " + savesDir.getAbsolutePath() + " (存在=" + savesDir.exists() + ", isDir=" + savesDir.isDirectory() + ")");
         if (!savesDir.exists()) {
            savesDir.mkdirs();
            System.out.println("[Sptest] saves 目录不存在，已创建: " + savesDir.getAbsolutePath());
         }

         if (!savesDir.isDirectory()) {
            return;
         }

         File[] children = savesDir.listFiles();
         if (children == null) {
            System.err.println("[Sptest] listFiles() 返回 null，可能是权限问题");
            return;
         }

         System.out.println("[Sptest] saves 目录下共有 " + children.length + " 个子项");

         for (File dir : children) {
            if (dir.isDirectory()) {
               String name = dir.getName();
               File levelDat = new File(dir, "level.dat");
               boolean hasLevel = levelDat.exists();
               System.out.println("[Sptest]   · 目录 \"" + name + "\" level.dat=" + hasLevel);
               if (hasLevel) {
                  boolean exists = false;

                  for (WorldSaveManager.SaveEntry e : saves) {
                     if (e.id.equals(name)) {
                        exists = true;
                        break;
                     }
                  }

                  if (!exists) {
                     WorldSaveManager.SaveEntry ex = new WorldSaveManager.SaveEntry();
                     ex.id = name;
                     ex.name = name;
                     ex.worldType = "flat";
                     ex.seed = "";
                     ex.flatLayers = new ArrayList<>();
                     ex.flatLayers.add("minecraft:smooth_stone");
                     ex.antiAfk = false;
                     ex.isOriginal = !name.startsWith("sptest_");
                     saves.add(ex);
                     System.out.println("[Sptest]   → 新增到列表: " + name + (ex.isOriginal ? " (原版)" : " (sptest_)"));
                  }
               }
            }
         }

         System.out
            .println(
               "[Sptest] 扫描完成，当前列表共 "
                  + saves.size()
                  + " 个存档（原版"
                  + saves.stream().filter(ex -> ex.isOriginal).count()
                  + " / sptest_"
                  + saves.stream().filter(ex -> !ex.isOriginal).count()
                  + "）"
            );
         save();
      } catch (Exception var12) {
         System.err.println("[Sptest] 扫描 saves 目录失败: " + var12.getMessage());
         var12.printStackTrace();
      }
   }

   public static void save() {
      try (FileWriter w = new FileWriter(getSaveFile())) {
         List<WorldSaveManager.SaveEntry> toSave = new ArrayList<>();

         for (WorldSaveManager.SaveEntry e : saves) {
            if (!e.isOriginal) {
               toSave.add(e);
            }
         }

         GSON.toJson(toSave, w);
      } catch (Exception var6) {
         System.err.println("[Sptest] 保存存档列表失败: " + var6.getMessage());
      }
   }

   public static WorldSaveManager.SaveEntry createFlat(String name, List<String> layers, boolean antiAfk) {
      WorldSaveManager.SaveEntry e = new WorldSaveManager.SaveEntry();
      e.id = "sptest_" + UUID.randomUUID().toString().substring(0, 8);
      e.name = name;
      e.worldType = "flat";
      e.seed = "";
      e.flatLayers = new ArrayList<>();
      if (layers != null && !layers.isEmpty()) {
         for (String b : layers) {
            String bid = b != null && !b.isEmpty() ? b.trim() : "minecraft:smooth_stone";
            if (!bid.contains(":")) {
               bid = "minecraft:" + bid;
            }

            e.flatLayers.add(bid);
         }
      } else {
         e.flatLayers.add("minecraft:smooth_stone");
      }

      e.antiAfk = antiAfk;
      e.isOriginal = false;
      saves.add(e);
      save();
      return e;
   }

   public static WorldSaveManager.SaveEntry createDefault(String name, String seed, boolean antiAfk) {
      WorldSaveManager.SaveEntry e = new WorldSaveManager.SaveEntry();
      e.id = "sptest_" + UUID.randomUUID().toString().substring(0, 8);
      e.name = name;
      e.worldType = "default";
      e.seed = seed == null ? "" : seed.trim();
      e.flatLayers = new ArrayList<>();
      e.antiAfk = antiAfk;
      e.isOriginal = false;
      saves.add(e);
      save();
      return e;
   }

   public static void delete(String id) {
      saves.removeIf(ex -> ex.id.equals(id));
      save();

      try {
         File dir = getWorldDir(id);
         if (dir.exists()) {
            for (int attempt = 0; attempt < 5; attempt++) {
               if (deleteRecursive(dir)) {
                  System.out.println("[Sptest] 已删除存档目录: " + dir.getAbsolutePath());
                  return;
               }

               try {
                  Thread.sleep(200L);
               } catch (InterruptedException var6) {
               }
            }

            System.err.println("[Sptest] 删除存档目录失败（重试5次后仍有残留）: " + dir.getAbsolutePath());

            for (File f : dir.listFiles()) {
               f.delete();
            }

            dir.delete();
         }
      } catch (Exception var7) {
         System.err.println("[Sptest] 删除存档目录失败: " + var7.getMessage());
      }
   }

   private static boolean deleteRecursive(File f) {
      if (f.isDirectory()) {
         File[] children = f.listFiles();
         if (children != null) {
            for (File c : children) {
               if (!deleteRecursive(c)) {
                  return false;
               }
            }
         }
      }

      return f.delete();
   }

   public static WorldSaveManager.SaveEntry get(String id) {
      for (WorldSaveManager.SaveEntry e : saves) {
         if (e.id.equals(id)) {
            return e;
         }
      }

      return null;
   }

   public static File getWorldDir(String id) {
      return new File(getSavesDir(), id);
   }

   public static class SaveEntry {
      public String id;
      public String name;
      public String worldType;
      public String seed;
      public List<String> flatLayers;
      public boolean antiAfk;
      public boolean isOriginal;
   }
}
