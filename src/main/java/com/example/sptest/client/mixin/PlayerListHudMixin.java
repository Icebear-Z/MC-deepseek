package com.example.sptest.client.mixin;

import com.example.sptest.client.world.WorldSwitchManager;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.class_355;
import net.minecraft.class_634;
import net.minecraft.class_640;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(
   value = {class_355.class},
   priority = 1000
)
public abstract class PlayerListHudMixin {
   @Redirect(
      method = {"method_48213"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_634;getListedPlayerListEntries()Ljava/util/List;"
      ),
      require = 0
   )
   private List<class_640> sptest$useServerEntries(class_634 handler) {
      class_634 serverHandler = WorldSwitchManager.getServerNetworkHandler();
      return WorldSwitchManager.isInSinglePlayer() && serverHandler != null
         ? new ArrayList<>(serverHandler.method_45732())
         : new ArrayList<>(handler.method_45732());
   }
}
