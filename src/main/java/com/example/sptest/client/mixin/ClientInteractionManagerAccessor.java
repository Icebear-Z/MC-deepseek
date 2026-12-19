package com.example.sptest.client.mixin;

import net.minecraft.class_1934;
import net.minecraft.class_636;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({class_636.class})
public interface ClientInteractionManagerAccessor {
   @Accessor("field_3719")
   class_1934 sptest$getGameMode();

   @Accessor("field_3719")
   void sptest$setGameModeField(class_1934 var1);

   @Accessor("field_24608")
   void sptest$setPreviousGameMode(class_1934 var1);
}
