package com.example.sptest.client.alt;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;
import net.minecraft.class_11407;
import net.minecraft.class_11411;
import net.minecraft.class_11417;
import net.minecraft.class_11419;
import net.minecraft.class_11424;
import net.minecraft.class_11426;
import net.minecraft.class_11444;
import net.minecraft.class_11519;
import net.minecraft.class_11521;
import net.minecraft.class_2558;
import net.minecraft.class_2596;
import net.minecraft.class_7472;
import net.minecraft.class_11521.class_11522;
import net.minecraft.class_2558.class_10609;
import net.minecraft.class_2558.class_11506;

public final class DialogAutoLogin {
   private static final String[] LOGIN_HINTS = new String[]{"登录", "登陆", "密码", "验证", "login", "password", "auth", "sign in"};
   private static final String[] CANCEL_HINTS = new String[]{"取消", "关闭", "返回", "退出", "cancel", "close", "back", "exit"};
   private static final String[] CONFIRM_HINTS = new String[]{"确定", "确认", "登录", "登陆", "提交", "进入", "ok", "confirm", "login", "submit", "continue"};

   private DialogAutoLogin() {
   }

   public static boolean submit(class_11407 packet, String password, Consumer<class_2596<?>> sender) {
      if (packet != null && sender != null && password != null && !password.isEmpty()) {
         class_11419 dialog = (class_11419)packet.comp_4281().comp_349();
         if (dialog instanceof class_11426 multi) {
            class_11417 common = multi.comp_4305();
            List<class_11424> inputs = (List<class_11424>) common.comp_4394();
            HashMap values = new HashMap();
            boolean hasTextInput = false;
            boolean passwordLike = containsAny(common.comp_4301().getString(), LOGIN_HINTS);

            for (class_11424 input : inputs) {
               if (input.comp_4313() instanceof class_11444 text) {
                  hasTextInput = true;
                  if (containsAny(text.comp_4352().getString(), LOGIN_HINTS)) {
                     passwordLike = true;
                  }

                  values.put(input.comp_4312(), class_11522.method_72070(password));
               }
            }

            if (hasTextInput && passwordLike) {
               class_11521 action = chooseAction(multi);
               if (action == null) {
                  return false;
               } else {
                  Optional<class_2558> event = action.method_72068(values);
                  return event.isEmpty() ? false : execute(event.get(), sender);
               }
            } else {
               return false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private static class_11521 chooseAction(class_11426 multi) {
      class_11521 fallback = null;

      for (class_11519 entry : multi.comp_4317()) {
         Optional<class_11521> action = entry.comp_4391();
         if (!action.isEmpty()) {
            String label = entry.comp_4390().comp_4298().getString();
            if (!containsAny(label, CANCEL_HINTS)) {
               if (fallback == null) {
                  fallback = action.get();
               }

               if (containsAny(label, CONFIRM_HINTS)) {
                  return action.get();
               }
            }
         }
      }

      return fallback;
   }

   private static boolean execute(class_2558 event, Consumer<class_2596<?>> sender) {
      if (event instanceof class_10609 run) {
         String command = run.comp_3506();
         if (command == null) {
            return false;
         } else {
            String cmd = command.startsWith("/") ? command.substring(1) : command;
            if (cmd.isBlank()) {
               return false;
            } else {
               sender.accept(new class_7472(cmd));
               return true;
            }
         }
      } else if (event instanceof class_11506 custom) {
         sender.accept(new class_11411(custom.comp_4378(), custom.comp_4379()));
         return true;
      } else {
         return false;
      }
   }

   private static boolean containsAny(String text, String[] hints) {
      if (text != null && !text.isEmpty()) {
         String lower = text.toLowerCase(Locale.ROOT);

         for (String hint : hints) {
            if (lower.contains(hint)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }
}
