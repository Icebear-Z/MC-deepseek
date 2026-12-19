package com.example.sptest.client.alt;

import com.example.sptest.client.mixin.ClientInteractionManagerAccessor;
import com.example.sptest.client.mixin.ClientPlayNetworkHandlerAccessor;
import java.util.Map;
import java.util.UUID;
import net.minecraft.class_1934;
import net.minecraft.class_2703;
import net.minecraft.class_634;
import net.minecraft.class_636;
import net.minecraft.class_640;
import net.minecraft.class_746;
import net.minecraft.class_7828;
import net.minecraft.class_2703.class_2705;
import net.minecraft.class_2703.class_5893;

final class BackgroundPlayerState {
   private BackgroundPlayerState() {
   }

   static void setGameModes(class_636 manager, class_1934 mode, class_1934 previous, class_746 player) {
      ClientInteractionManagerAccessor accessor = (ClientInteractionManagerAccessor)manager;
      accessor.sptest$setGameModeField(mode);
      accessor.sptest$setPreviousGameMode(previous);
      manager.method_2903(player);
   }

   static void setGameMode(class_636 manager, class_1934 mode, class_746 player) {
      ClientInteractionManagerAccessor accessor = (ClientInteractionManagerAccessor)manager;
      if (mode != accessor.sptest$getGameMode()) {
         accessor.sptest$setPreviousGameMode(accessor.sptest$getGameMode());
      }

      accessor.sptest$setGameModeField(mode);
      manager.method_2903(player);
   }

   static void applyPlayerList(class_634 handler, class_2703 packet, class_746 player) {
      ClientPlayNetworkHandlerAccessor accessor = (ClientPlayNetworkHandlerAccessor)handler;
      Map<UUID, class_640> entries = accessor.sptest$getPlayerListEntries();

      for (class_2705 entry : packet.method_46330()) {
         entries.putIfAbsent(entry.comp_1106(), new class_640(entry.comp_1107(), false));
      }

      for (class_2705 entry : packet.method_46329()) {
         class_640 current = entries.get(entry.comp_1106());
         if (current != null) {
            for (class_5893 action : packet.method_46327()) {
               if (action == class_5893.field_29137 && player.method_5667().equals(entry.comp_1106()) && current.method_2958() != entry.comp_1110()) {
                  player.method_51889(entry.comp_1110());
               }

               accessor.sptest$handlePlayerListAction(action, entry, current);
            }
         }
      }
   }

   static void applyPlayerRemove(class_634 handler, class_7828 packet) {
      ClientPlayNetworkHandlerAccessor accessor = (ClientPlayNetworkHandlerAccessor)handler;
      Map<UUID, class_640> entries = accessor.sptest$getPlayerListEntries();

      for (UUID id : packet.comp_1105()) {
         class_640 removed = entries.remove(id);
         if (removed != null) {
            accessor.sptest$getListedPlayerListEntries().remove(removed);
         }
      }
   }
}
