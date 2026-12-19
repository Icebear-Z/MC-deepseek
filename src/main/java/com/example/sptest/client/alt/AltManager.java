package com.example.sptest.client.alt;

import com.example.sptest.client.ai.AiRouter;
import com.example.sptest.client.world.WorldSwitchManager;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.class_310;
import net.minecraft.class_634;
import net.minecraft.class_639;
import net.minecraft.class_642;

public final class AltManager {
   private static final File SAVE_FILE = new File("sptest_alts.json");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final List<String> names = new ArrayList<>();
   private static final Map<String, AltSession> sessions = new LinkedHashMap<>();
   private static String lastError = "";
   private static String lastServerKey;

   private AltManager() {
   }

   public static void load() {
      try {
         if (SAVE_FILE.exists()) {
            Type type = (new TypeToken<List<String>>() {}).getType();

            try (FileReader reader = new FileReader(SAVE_FILE)) {
               List<String> loaded = (List<String>)GSON.fromJson(reader, type);
               if (loaded != null) {
                  names.clear();

                  for (String n : loaded) {
                     if (n != null) {
                        String trimmed = n.trim();
                        if (!trimmed.isEmpty() && names.stream().noneMatch(x -> x.equalsIgnoreCase(trimmed))) {
                           names.add(trimmed);
                        }
                     }
                  }

                  return;
               }
            }
         }
      } catch (Exception var8) {
         System.err.println("[Sptest-Alt] 读取 sptest_alts.json 失败: " + var8.getMessage());
      }
   }

   public static void save() {
      try (FileWriter writer = new FileWriter(SAVE_FILE)) {
         GSON.toJson(names, writer);
      } catch (Exception var5) {
         System.err.println("[Sptest-Alt] 保存 sptest_alts.json 失败: " + var5.getMessage());
      }
   }

   public static List<String> getNames() {
      return new ArrayList<>(names);
   }

   public static Collection<AltSession> getSessions() {
      return sessions.values();
   }

   public static AltSession getSession(String name) {
      return sessions.get(key(name));
   }

   public static boolean isAlt(String name) {
      return name == null ? false : names.stream().anyMatch(n -> n.equalsIgnoreCase(name));
   }

   public static String getLastError() {
      return lastError;
   }

   public static boolean add(String name) {
      lastError = "";
      if (!isValidName(name)) {
         lastError = "名字必须是 3-16 位字母、数字或下划线";
         return false;
      } else {
         String trimmed = name.trim();
         class_310 client = class_310.method_1551();
         String mainName = AltTakeoverManager.isActive()
            ? AltTakeoverManager.getMainName()
            : (client.method_1548() == null ? null : client.method_1548().method_1676());
         if (mainName != null && trimmed.equalsIgnoreCase(mainName)) {
            lastError = "不能使用当前玩家的名字";
            return false;
         } else if (names.stream().anyMatch(n -> n.equalsIgnoreCase(trimmed))) {
            lastError = "该小号已存在";
            return false;
         } else {
            names.add(trimmed);
            save();
            return true;
         }
      }
   }

   public static boolean remove(String name) {
      if (name != null && disconnect(name)) {
         String target = key(name);
         names.removeIf(n -> n.toLowerCase(Locale.ROOT).equals(target));
         save();
         return true;
      } else {
         return false;
      }
   }

   public static boolean ensureSaved(String name) {
      if (name != null && !name.isBlank()) {
         return names.stream().anyMatch(n -> n.equalsIgnoreCase(name)) ? true : add(name);
      } else {
         return false;
      }
   }

   public static boolean connect(String name) {
      lastError = "";
      if (!isValidName(name)) {
         lastError = "名字必须是 3-16 位字母、数字或下划线";
         return false;
      } else {
         String altName = name.trim();
         if (AltTakeoverManager.isActiveAlt(altName)) {
            lastError = "该小号正在前台接管，须先切回主号";
            return false;
         } else if (!ensureSaved(altName)) {
            return false;
         } else {
            AltSession existing = sessions.get(key(altName));
            if (existing != null && existing.isAlive()) {
               lastError = "该小号已经在连接中";
               return false;
            } else {
               class_310 client = class_310.method_1551();
               if (client.field_1687 != null && client.field_1724 != null) {
                  class_634 handler = getServerHandler(client);
                  if (handler == null) {
                     lastError = "当前没有可用的服务器连接";
                     return false;
                  } else {
                     class_642 info = handler.method_45734();
                     String address = info != null ? info.field_3761 : null;
                     if ((address == null || address.isBlank()) && client.method_1558() != null) {
                        address = client.method_1558().field_3761;
                     }

                     if (address != null && !address.isBlank()) {
                        String host;
                        int port;
                        try {
                           class_639 serverAddress = class_639.method_2950(address);
                           host = serverAddress.method_2952();
                           port = serverAddress.method_2954();
                        } catch (Throwable var10) {
                           lastError = "服务器地址无效: " + address;
                           return false;
                        }

                        if (host != null && !host.isBlank()) {
                           AltSession session = new AltSession(altName, host, port);
                           if (existing != null) {
                              AiRouter.detach(existing);
                           }
                           sessions.put(key(altName), session);
                           session.connect();
                           System.out.println("[Sptest-Alt] 正在连接小号 " + altName + " -> " + host + ":" + port);
                           return true;
                        } else {
                           lastError = "服务器地址无效: " + address;
                           return false;
                        }
                     } else {
                        lastError = "无法获取当前服务器地址";
                        return false;
                     }
                  }
               } else {
                  lastError = "当前不在游戏世界中";
                  return false;
               }
            }
         }
      }
   }

   public static boolean disconnect(String name) {
      if (name == null) {
         return false;
      } else {
         AltSession session = sessions.get(key(name));
         if (session != null && AltTakeoverManager.isActiveAlt(name) && !AltTakeoverManager.returnToMain()) {
            return false;
         } else {
            if (session != null) {
               AiRouter.detach(session);
               sessions.remove(key(name));
               session.disconnect();
            }

            return true;
         }
      }
   }

   /** 第一个在线小号的名字（私聊转发用）。 */
   public static String firstOnlineName() {
      for (AltSession s : sessions.values()) {
         if (s.isConnectionOpen()) return s.getName();
      }
      return null;
   }

   public static void disconnectAll() {
      for (AltSession session : new ArrayList<>(sessions.values())) {
         try {
            AiRouter.detach(session);
            session.disconnect();
         } catch (Throwable var3) {
         }
      }

      sessions.clear();
   }

   public static void tick(class_310 client) {
      String serverKey = currentServerKey(client);
      if (serverKey != null) {
         if (lastServerKey != null && !lastServerKey.equals(serverKey) && !sessions.isEmpty()) {
            // 主号跨服/换服不再影响小号，小号自己维持连接
            // disconnectAll();  // 已停用
         }

         lastServerKey = serverKey;
      } else if (!sessions.isEmpty() && !AltTakeoverManager.isActive()
         && !WorldSwitchManager.isInSinglePlayer() && !WorldSwitchManager.isEnteringSinglePlayer()
         && !WorldSwitchManager.isReturningToServer() && client.method_1562() == null) {
          // 主号退出服务器时保留小号（除非用户主动关闭）
          // disconnectAll();
         lastServerKey = null;
      }

      for (AltSession session : new ArrayList<>(sessions.values())) {
         try {
            session.tickConnection();
            session.tickBackgroundMovement();
            session.tickAutoAttack();
            session.tickAutoRightClick();
            session.tickAutoLeftClick();
         } catch (Throwable var5) {
         }
      }
      AiRouter.tick(client);
   }

   private static String currentServerKey(class_310 client) {
      class_634 handler = getServerHandler(client);
      if (handler == null) {
         return null;
      } else {
         class_642 info = handler.method_45734();
         return info != null ? info.field_3761 : null;
      }
   }

   private static class_634 getServerHandler(class_310 client) {
      if (AltTakeoverManager.isActive()) {
         return AltTakeoverManager.getMainHandler();
      } else {
         return !WorldSwitchManager.isInSinglePlayer() && !WorldSwitchManager.isEnteringSinglePlayer()
            ? client.method_1562()
            : WorldSwitchManager.getServerNetworkHandler();
      }
   }

   private static boolean isValidName(String name) {
      return name != null && name.trim().matches("[A-Za-z0-9_]{3,16}");
   }

   private static String key(String name) {
      return name == null ? "" : name.trim().toLowerCase(Locale.ROOT);
   }
}
