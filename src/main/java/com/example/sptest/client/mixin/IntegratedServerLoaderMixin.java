package com.example.sptest.client.mixin;

import com.example.sptest.client.world.WorldSwitchManager;
import java.lang.reflect.Method;
import net.minecraft.class_310;
import net.minecraft.class_3283;
import net.minecraft.class_6904;
import net.minecraft.class_7196;
import net.minecraft.class_32.class_5143;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(
   value = {class_7196.class},
   priority = 1000
)
public abstract class IntegratedServerLoaderMixin {
   @Shadow
   @Final
   private class_310 field_37914;

   @Inject(
      method = {"method_57775(Lnet/minecraft/class_32$class_5143;Lnet/minecraft/class_6904;Lnet/minecraft/class_3283;Ljava/lang/Runnable;)V"},
      at = {@At("HEAD")},
      cancellable = true,
      require = 0
   )
   private void sptest$skipExperimentalWarning(class_5143 session, class_6904 saveLoader, class_3283 dataPackManager, Runnable onCancel, CallbackInfo ci) {
      if (WorldSwitchManager.isEnteringSinglePlayer() || WorldSwitchManager.isInSinglePlayer()) {
         System.out.println("[Sptest-Mixin] IntegratedServerLoader: 跳过实验性设置/备份检查");

         try {
            Method m = class_7196.class.getDeclaredMethod("method_54431", class_5143.class, class_6904.class, class_3283.class);
            m.setAccessible(true);
            m.invoke(this, session, saveLoader, dataPackManager);
            ci.cancel();
         } catch (Throwable var14) {
            System.out.println("[Sptest-Mixin] 反射mapping失败(" + var14.getMessage() + ")，尝试回退方案");

            for (Method mm : class_7196.class.getDeclaredMethods()) {
               Class<?>[] pts = mm.getParameterTypes();
               if (pts.length == 3
                  && class_5143.class.isAssignableFrom(pts[0])
                  && class_6904.class.isAssignableFrom(pts[1])
                  && class_3283.class.isAssignableFrom(pts[2])) {
                  try {
                     mm.setAccessible(true);
                     mm.invoke(this, session, saveLoader, dataPackManager);
                     ci.cancel();
                     return;
                  } catch (Throwable var13) {
                  }
               }
            }
         }
      }
   }
}
