package com.example.sptest.client.ai;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.LinkedHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 读取物品里装着的容器（潜影盒）内容。
 *
 * 1.21 的潜影盒内容存在物品数据组件里，这里通过 ItemStack.method_57353()
 * 拿到组件表（Iterable&lt;class_9336&gt;），再逐个把值的文本里出现的物品抠出来。
 */
public final class AiItemContents {

    private static final Pattern ITEM = Pattern.compile("minecraft:([a-z0-9_]+)");

    private AiItemContents() {
    }

    /** @return "diamond×64, apple×3"；读不到返回 null。 */
    public static String describe(Object stack) {
        if (stack == null) {
            return null;
        }
        try {
            Object components = null;
            for (Method m : stack.getClass().getMethods()) {
                if (m.getParameterCount() == 0 && m.getReturnType().getName().equals("net.minecraft.class_9323")) {
                    components = m.invoke(stack);
                    break;
                }
            }
            if (!(components instanceof Iterable<?> entries)) {
                return null;
            }
            LinkedHashMap<String, Integer> counts = new LinkedHashMap<>();
            int scanned = 0;
            for (Object entry : entries) {
                scanned++;
                if (scanned > 64) {
                    break;
                }
                Object value = readValue(entry);
                if (value == null) {
                    continue;
                }
                collect(value.toString(), counts);
            }
            if (counts.isEmpty()) {
                return null;
            }
            StringBuilder sb = new StringBuilder();
            for (var e : counts.entrySet()) {
                if (sb.length() > 0) {
                    sb.append(", ");
                }
                sb.append(e.getKey()).append("×").append(e.getValue());
            }
            return sb.toString();
        } catch (Throwable t) {
            return null;
        }
    }


    /** 完整组件文本：附魔、自定义名、属性、NBT 等。读不到返回 null。 */
    public static String components(Object stack) {
        if (stack == null) {
            return null;
        }
        try {
            Object components = null;
            for (Method m : stack.getClass().getMethods()) {
                if (m.getParameterCount() == 0 && m.getReturnType().getName().equals("net.minecraft.class_9323")) {
                    components = m.invoke(stack);
                    break;
                }
            }
            if (!(components instanceof Iterable<?> entries)) {
                return null;
            }
            StringBuilder sb = new StringBuilder();
            int n = 0;
            for (Object entry : entries) {
                if (n++ > 40) {
                    break;
                }
                Object type = readPart(entry, "comp_2443");
                Object value = readPart(entry, "comp_2444");
                String t = type == null ? "" : type.toString().replace("minecraft:", "");
                String v = value == null ? "" : value.toString();
                if (v.isBlank()) {
                    continue;
                }
                if (sb.length() > 0) {
                    sb.append("; ");
                }
                sb.append(t).append('=').append(v);
                if (sb.length() > 320) {
                    sb.append("…");
                    break;
                }
            }
            return sb.length() == 0 ? null : sb.toString();
        } catch (Throwable t) {
            return null;
        }
    }

    private static Object readPart(Object entry, String fieldName) {
        if (entry == null) {
            return null;
        }
        try {
            for (Field f : entry.getClass().getDeclaredFields()) {
                if (f.getName().equals(fieldName)) {
                    f.setAccessible(true);
                    return f.get(entry);
                }
            }
            for (Method m : entry.getClass().getMethods()) {
                if (m.getParameterCount() == 0 && m.getName().equals(fieldName)) {
                    return m.invoke(entry);
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
    /** 组件条目里的 值（comp_2444）。 */
    private static Object readValue(Object entry) {
        if (entry == null) {
            return null;
        }
        try {
            for (Field f : entry.getClass().getDeclaredFields()) {
                if (f.getName().equals("comp_2444")) {
                    f.setAccessible(true);
                    return f.get(entry);
                }
            }
            for (Method m : entry.getClass().getMethods()) {
                if (m.getParameterCount() == 0 && m.getName().equals("comp_2444")) {
                    return m.invoke(entry);
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static void collect(String text, LinkedHashMap<String, Integer> counts) {
        if (text == null || text.isBlank()) {
            return;
        }
        Matcher m = ITEM.matcher(text);
        while (m.find()) {
            String id = m.group(1);
            if (id.equals("container") || id.equals("air") || id.equals("item")) {
                continue;
            }
            counts.merge(id, 1, Integer::sum);
        }
    }
}
