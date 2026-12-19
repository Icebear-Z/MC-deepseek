package com.example.sptest.client.mixin;

import com.example.sptest.client.alt.AltManager;
import com.example.sptest.client.alt.AltTakeoverManager;
import com.example.sptest.client.world.WorldSwitchManager;
import java.lang.reflect.Field;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_364;
import net.minecraft.class_4185;
import net.minecraft.class_433;
import net.minecraft.class_5244;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {class_433.class},
   priority = 1000
)
public abstract class GameMenuScreenMixin {
   @Shadow
   @Final
   private boolean field_19319;

   @Redirect(
      method = {"method_20543"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_5244;method_71951(Z)Lnet/minecraft/class_2561;"
      ),
      require = 0
   )
   private class_2561 sptest$replaceExitButtonText(boolean singleplayer) {
      if (WorldSwitchManager.isInSinglePlayer() && WorldSwitchManager.isRemoteWorld()) {
         return class_2561.method_43470("回到服务器");
      } else {
         return (class_2561)(WorldSwitchManager.isInSinglePlayer() ? class_2561.method_43470("返回服务器") : class_5244.method_71951(singleplayer));
      }
   }

   @Redirect(
      method = {"method_20543"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_310;method_73360(Lnet/minecraft/class_2561;)V"
      ),
      require = 0
   )
   private void sptest$replaceDisconnect(class_310 client, class_2561 reason) {
      if (WorldSwitchManager.isInSinglePlayer() && WorldSwitchManager.isRemoteWorld()) {
         System.out.println("[Sptest-Mixin] GameMenuScreen exitButton(远程): returnToServer(false)");
         WorldSwitchManager.returnToServer(false);
      } else if (WorldSwitchManager.isInSinglePlayer()) {
         System.out.println("[Sptest-Mixin] GameMenuScreen exitButton(单人测试): returnToServer(true)");
         WorldSwitchManager.returnToServer(true);
      } else {
         AltManager.disconnectAll();
         AltTakeoverManager.reset();
         client.method_73360(reason);
      }
   }

   @Inject(
      method = {"method_25426"},
      at = {@At("TAIL")},
      require = 0
   )
   private void sptest$hideExitButton(CallbackInfo ci) {
      if (this.field_19319) {
         if (WorldSwitchManager.isInSinglePlayer()) {
            if (!WorldSwitchManager.isRemoteWorld()) {
               class_433 self = ((class_433)(Object) this);
               class_4185 exitBtn = null;
               String[] fieldNames = new String[]{"exitButton", "field_2727", "a"};

               for (String fname : fieldNames) {
                  try {
                     Field f = class_433.class.getDeclaredField(fname);
                     f.setAccessible(true);
                     if (f.get(self) instanceof class_4185 bw) {
                        exitBtn = bw;
                        System.out.println("[Sptest-Mixin] 找到 exitButton 字段: " + fname);
                        break;
                     }
                  } catch (NoSuchFieldException var12) {
                  } catch (Throwable var13) {
                     System.err.println("[Sptest-Mixin] 读取字段 " + fname + " 失败: " + var13.getMessage());
                  }
               }

               if (exitBtn == null) {
                  int maxY = -1;

                  for (class_364 child : self.method_25396()) {
                     if (child instanceof class_4185 bw && bw.method_25368() == 204 && bw.method_46427() > maxY) {
                        maxY = bw.method_46427();
                        exitBtn = bw;
                     }
                  }

                  if (exitBtn == null) {
                     System.err.println("[Sptest-Mixin] ❌ 无法找到 exitButton，无法隐藏");
                     return;
                  }

                  System.out.println("[Sptest-Mixin] 通过兜底方式找到 exitButton: Y=" + exitBtn.method_46427() + ", msg=" + exitBtn.method_25369().getString());
               }

               exitBtn.field_22764 = false;
               exitBtn.field_22763 = false;
               System.out.println("[Sptest-Mixin] GameMenuScreen: 已隐藏单人测试 exitButton @Y=" + exitBtn.method_46427());
            }
         }
      }
   }
}
