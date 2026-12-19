package com.example.sptest.client.mixin;

import java.util.Map;
import net.minecraft.class_1297;
import net.minecraft.class_22;
import net.minecraft.class_5582;
import net.minecraft.class_638;
import net.minecraft.class_7202;
import net.minecraft.class_9209;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({class_638.class})
public interface ClientWorldMapAccessor {
   @Invoker("method_35754")
   Map<class_9209, class_22> sptest$getMapStates();

   @Invoker("method_35753")
   void sptest$putMapStates(Map<class_9209, class_22> var1);

   @Invoker("method_41925")
   class_7202 sptest$getPendingUpdateManager();

   @Accessor("field_27734")
   class_5582<class_1297> sptest$getEntityManager();
}
