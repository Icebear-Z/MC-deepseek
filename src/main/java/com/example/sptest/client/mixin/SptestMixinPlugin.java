package com.example.sptest.client.mixin;

import java.io.InputStream;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

public final class SptestMixinPlugin implements IMixinConfigPlugin {
   private static final String BARITONE_CONTEXT_CLASS = "baritone/gf.class";
   private static final String BARITONE_CONTEXT_INTERFACE = "baritone/api/utils/IPlayerContext";
   private Boolean baritoneContextCompatible;

   public void onLoad(String mixinPackage) {
   }

   public String getRefMapperConfig() {
      return null;
   }

   public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
      return mixinClassName.endsWith("BaritonePlayerContextMixin") ? this.baritoneContextCompatible() : true;
   }

   private boolean baritoneContextCompatible() {
      Boolean cached = this.baritoneContextCompatible;
      if (cached != null) {
         return cached;
      } else {
         boolean compatible = checkBaritoneContext();
         this.baritoneContextCompatible = compatible;
         if (compatible) {
            System.out.println("[Sptest-Mixin] 已启用 Baritone 后台上下文兼容");
         } else if (FabricLoader.getInstance().isModLoaded("baritone")) {
            System.err.println("[Sptest-Mixin] Baritone 版本不匹配，跳过后台上下文兼容");
         }

         return compatible;
      }
   }

   private static boolean checkBaritoneContext() {
      if (!FabricLoader.getInstance().isModLoaded("baritone")) {
         return false;
      } else {
         try {
            boolean var11;
            try (InputStream in = SptestMixinPlugin.class.getClassLoader().getResourceAsStream("baritone/gf.class")) {
               if (in == null) {
                  return false;
               }

               ClassNode node = new ClassNode();
               new ClassReader(in).accept(node, 7);
               if (!node.interfaces.contains("baritone/api/utils/IPlayerContext")) {
                  return false;
               }

               boolean player = false;
               boolean world = false;

               for (MethodNode method : node.methods) {
                  if ("player".equals(method.name)) {
                     player = true;
                  } else if ("world".equals(method.name)) {
                     world = true;
                  }
               }

               var11 = player && world;
            }

            return var11;
         } catch (Throwable var8) {
            return false;
         }
      }
   }

   public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
   }

   public List<String> getMixins() {
      return null;
   }

   public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
   }

   public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
   }
}
