package com.example.sptest.client.mixin;

import net.minecraft.class_243;
import net.minecraft.class_4184;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({class_4184.class})
public interface CameraAccessor {
   @Invoker("method_19322")
   void sptest$setPos(class_243 var1);

   @Invoker("method_19325")
   void sptest$setRotation(float var1, float var2);
}
