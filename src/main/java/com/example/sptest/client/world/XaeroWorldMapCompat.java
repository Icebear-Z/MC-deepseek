package com.example.sptest.client.world;

import java.lang.reflect.Method;
import net.minecraft.class_634;

public final class XaeroWorldMapCompat {
   private static final String WORLD_MAP_CLASS = "xaero.map.WorldMap";
   private static final String CORE_CLASS = "xaero.map.core.XaeroWorldMapCore";
   private static final String SESSION_CLASS = "xaero.map.WorldMapSession";
   private static final String HANDLER_INTERFACE = "xaero.map.core.IWorldMapClientPlayNetHandler";
   private static boolean warned;

   private XaeroWorldMapCompat() {
   }

   public static void onFakeWorldReturn(class_634 staleHandler, class_634 serverHandler) {
      try {
         Class<?> worldMapClass = Class.forName("xaero.map.WorldMap");
         Object loaded = worldMapClass.getField("loaded").get(null);
         if (!(loaded instanceof Boolean) || !(Boolean)loaded) {
            return;
         }

         Class<?> coreClass = Class.forName("xaero.map.core.XaeroWorldMapCore");
         Method cleanup = coreClass.getMethod("onPlayNetHandlerCleanup", class_634.class);
         if (staleHandler != null) {
            cleanup.invoke(null, staleHandler);
         }

         if (serverHandler != null && serverHandler != staleHandler) {
            cleanup.invoke(null, serverHandler);
         }

         if (serverHandler == null) {
            return;
         }

         Class<?> sessionClass = Class.forName("xaero.map.WorldMapSession");
         Object session = sessionClass.getConstructor().newInstance();
         sessionClass.getMethod("init", class_634.class, long.class).invoke(session, serverHandler, 0L);
         Class<?> handlerInterface = Class.forName("xaero.map.core.IWorldMapClientPlayNetHandler");
         handlerInterface.getMethod("setXaero_worldmapSession", sessionClass).invoke(serverHandler, session);
         coreClass.getField("currentSession").set(null, session);
         updateRegionCacheHash(worldMapClass);
         System.out.println("[Sptest] 已重置 Xaero 世界地图会话（服务器连接已重建）");
      } catch (ClassNotFoundException var9) {
      } catch (Throwable var10) {
         if (!warned) {
            warned = true;
            System.err.println("[Sptest] 重置 Xaero 世界地图会话失败: " + var10);
         }
      }
   }

   private static void updateRegionCacheHash(Class<?> worldMapClass) {
      try {
         Object settings = worldMapClass.getField("settings").get(null);
         if (settings != null) {
            settings.getClass().getMethod("updateRegionCacheHashCode").invoke(settings);
         }
      } catch (Throwable var2) {
      }
   }
}
