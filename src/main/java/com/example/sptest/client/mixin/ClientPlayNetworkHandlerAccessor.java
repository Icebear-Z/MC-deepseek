package com.example.sptest.client.mixin;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.class_2666;
import net.minecraft.class_2818;
import net.minecraft.class_634;
import net.minecraft.class_638;
import net.minecraft.class_640;
import net.minecraft.class_6606;
import net.minecraft.class_2703.class_2705;
import net.minecraft.class_2703.class_5893;
import net.minecraft.class_638.class_5271;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({class_634.class})
public interface ClientPlayNetworkHandlerAccessor {
   @Accessor("field_3699")
   class_638 getWorldField();

   @Accessor("field_3699")
   void setWorldField(class_638 var1);

   @Accessor("field_24321")
   void sptest$setWorldProperties(class_5271 var1);

   @Accessor("field_64674")
   void sptest$setLoaded(boolean var1);

   @Accessor("field_19144")
   int sptest$getChunkLoadDistance();

   @Accessor("field_19144")
   void sptest$setChunkLoadDistance(int var1);

   @Accessor("field_35164")
   int sptest$getSimulationDistance();

   @Accessor("field_35164")
   void sptest$setSimulationDistance(int var1);

   @Accessor("field_3693")
   Map<UUID, class_640> sptest$getPlayerListEntries();

   @Accessor("field_40489")
   Set<class_640> sptest$getListedPlayerListEntries();

   @Invoker("method_45726")
   void sptest$handlePlayerListAction(class_5893 var1, class_2705 var2, class_640 var3);

   @Invoker("method_38543")
   void sptest$readLightData(int var1, int var2, class_6606 var3, boolean var4);

   @Invoker("method_38541")
   void sptest$scheduleRenderChunk(class_2818 var1, int var2, int var3);

   @Invoker("method_51684")
   void sptest$unloadChunk(class_2666 var1);
}
