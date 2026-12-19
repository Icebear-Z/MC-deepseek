package com.example.sptest.client.mixin;

import net.minecraft.class_1132;
import net.minecraft.class_2535;
import net.minecraft.class_310;
import net.minecraft.class_638;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({class_310.class})
public interface MinecraftClientAccessor {
   @Accessor("field_1766")
   class_1132 getServerField();

   @Accessor("field_1766")
   void setServerField(class_1132 var1);

   @Accessor("field_1746")
   class_2535 getIntegratedServerConnection();

   @Accessor("field_1746")
   void setIntegratedServerConnection(class_2535 var1);

   @Accessor("field_1759")
   boolean isIntegratedServerRunning();

   @Accessor("field_1759")
   void setIntegratedServerRunning(boolean var1);

   @Accessor("field_1687")
   void setWorldDirect(class_638 var1);

   @Invoker("method_76796")
   void sptest$setWorld(class_638 var1);
}
