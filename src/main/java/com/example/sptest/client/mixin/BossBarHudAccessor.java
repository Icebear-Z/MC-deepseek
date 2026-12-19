package com.example.sptest.client.mixin;

import java.util.Map;
import java.util.UUID;
import net.minecraft.class_337;
import net.minecraft.class_345;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({class_337.class})
public interface BossBarHudAccessor {
   @Accessor("field_2060")
   Map<UUID, class_345> sptest$getBossBars();
}
