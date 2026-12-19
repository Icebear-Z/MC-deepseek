package com.example.sptest.client.world;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;

public class ConnectManager {
   private static final File SAVE_FILE = new File("sptest_servers.json");
   private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
   private static final List<ConnectManager.ServerEntry> servers = new ArrayList<>();

   public static List<ConnectManager.ServerEntry> getServers() {
      return servers;
   }

   public static void load() {
      try {
         if (SAVE_FILE.exists()) {
            Type type = (new TypeToken<List<ConnectManager.ServerEntry>>() {}).getType();

            try (FileReader r = new FileReader(SAVE_FILE)) {
               List<ConnectManager.ServerEntry> loaded = (List<ConnectManager.ServerEntry>)GSON.fromJson(r, type);
               if (loaded != null) {
                  servers.addAll(loaded);
               }
            }
         }
      } catch (Exception var6) {
         System.err.println("[Sptest] 加载服务器列表失败: " + var6.getMessage());
      }
   }

   public static void save() {
      try (FileWriter w = new FileWriter(SAVE_FILE)) {
         GSON.toJson(servers, w);
      } catch (Exception var5) {
         System.err.println("[Sptest] 保存服务器列表失败: " + var5.getMessage());
      }
   }

   public static void add(String name, String address) {
      ConnectManager.ServerEntry e = new ConnectManager.ServerEntry();
      e.name = name != null && !name.isEmpty() ? name : address;
      e.address = address;
      servers.add(e);
      save();
   }

   public static void delete(int index) {
      if (index >= 0 && index < servers.size()) {
         servers.remove(index);
         save();
      }
   }

   public static void connect(String address) {
      WorldSwitchManager.enterRemoteWorld(address);
   }

   public static class ServerEntry {
      public String name;
      public String address;
   }
}
