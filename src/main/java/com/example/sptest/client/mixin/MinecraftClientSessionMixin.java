package com.example.sptest.client.mixin;

import com.example.sptest.client.alt.MinecraftClientSessionAccessor;
import net.minecraft.class_310;
import net.minecraft.class_320;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;

@Mixin({class_310.class})
public abstract class MinecraftClientSessionMixin implements MinecraftClientSessionAccessor {
   @Shadow
   @Final
   @Mutable
   private class_320 field_1726;

   @Override
   public void sptest$setSession(class_320 session) {
      this.field_1726 = session;
   }
}
