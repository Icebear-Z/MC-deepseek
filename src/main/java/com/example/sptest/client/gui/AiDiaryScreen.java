package com.example.sptest.client.gui;

import com.example.sptest.client.ai.AiJournal;
import com.example.sptest.client.ai.AiMemory;
import com.example.sptest.client.alt.AltTakeoverManager;
import com.example.sptest.client.world.WorldSwitchManager;
import net.minecraft.class_2561;
import net.minecraft.class_310;
import net.minecraft.class_332;
import net.minecraft.class_4185;
import net.minecraft.class_437;
import net.minecraft.class_5481;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Supplier;

/** Local, owner-account-only diary. No alt connection is needed. */
public final class AiDiaryScreen extends class_437 {
    private static final int LINE_HEIGHT = 12;
    private static final int CONTENT_TOP = 60;
    private static final int NAV_STEP = 23;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm:ss", Locale.ROOT)
            .withZone(ZoneId.systemDefault());

    private enum Tab {
        EXPERIENCES("个人经历"), TEACHINGS("教过的话"), LOCATIONS("家点与容器"), EVENTS("存取记录");
        final String label;
        Tab(String label) { this.label = label; }
    }

    private record Entry(long time, Supplier<List<String>> lines, String teachingId) {}

    private final class_437 parent;
    private final String altName;
    private final AiMemory.Identity identity;
    private final AiMemory memory;
    private Tab tab = Tab.EXPERIENCES;
    private String displayedServer;
    private int entryIndex;
    private int detailPage;
    private String confirmDelete;
    private String status = "";
    private List<class_5481> lines = List.of();
    private int bodyStart;
    private int bodyEnd;
    private int panelX;
    private int panelWidth;
    private int footerY;
    private String detailLabel = "";
    private String entryLabel = "";

    private AiDiaryScreen(class_437 parent, String altName, AiMemory.Identity identity) {
        super(class_2561.method_43470("鲸鲸的日记"));
        this.parent = parent;
        this.altName = altName;
        this.identity = identity;
        this.memory = AiMemory.get();
    }

    public static boolean canOpen(class_310 client, String altName) {
        return localIdentity(client, altName) != null;
    }

    public static boolean open(class_310 client, class_437 parent, String altName) {
        AiMemory.Identity identity = localIdentity(client, altName);
        if (identity == null) return false;
        client.method_1507(new AiDiaryScreen(parent, altName, identity));
        return true;
    }

    private static AiMemory.Identity localIdentity(class_310 client, String altName) {
        if (client == null) return null;
        var session = client.method_1548();
        String owner = AltTakeoverManager.isActive() ? AltTakeoverManager.getMainName()
                : session == null ? null : session.method_1676();
        try {
            return new AiMemory.Identity(owner, altName);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private boolean authorized() { return identity.equals(localIdentity(this.field_22787, altName)); }

    private String currentServer() {
        var handler = AltTakeoverManager.isActive() ? AltTakeoverManager.getMainHandler()
                : (WorldSwitchManager.isInSinglePlayer() || WorldSwitchManager.isEnteringSinglePlayer())
                ? WorldSwitchManager.getServerNetworkHandler() : this.field_22787.method_1562();
        if (handler == null) return null;
        var info = handler.method_45734();
        String address = info == null ? null : info.field_3761;
        if (address == null || address.isBlank()) {
            var current = this.field_22787.method_1558();
            address = current == null ? null : current.field_3761;
        }
        return address;
    }

    @Override protected void method_25426() {
        if (!authorized()) return;
        AiMemory.Diary diary = tab == Tab.EXPERIENCES ? null : memory.diary(identity);
        AiJournal journal = null;
        String emptyText = "这一栏还没有记录。";
        if (tab == Tab.EXPERIENCES) {
            displayedServer = currentServer();
            journal = AiJournal.open(identity.owner(), identity.alt(), displayedServer);
            if (journal.server().isEmpty()) emptyText = "请进入多人服务器以查看该服务器的个人经历。";
            else emptyText = journal.server() + " · 暂无个人经历。";
        }
        List<Entry> entries = entries(diary, journal);
        entryIndex = Math.clamp(entryIndex, 0, Math.max(0, entries.size() - 1));
        Entry selected = entries.isEmpty() ? null : entries.get(entryIndex);
        panelWidth = Math.min(520, this.field_22789 - 20);
        panelX = (this.field_22789 - panelWidth) / 2;
        footerY = this.field_22790 - 35;
        int tabWidth = panelWidth / Tab.values().length;
        for (Tab option : Tab.values()) {
            button(option.label, panelX + option.ordinal() * tabWidth, 30, tabWidth - 3, option != tab, () -> {
                tab = option;
                entryIndex = 0;
                detailPage = 0;
                resetConfirmation();
                this.method_41843();
            });
        }

        List<String> body = selected == null ? List.of(emptyText) : selected.lines.get();
        lines = body.stream().flatMap(line -> this.field_22793.method_1728(class_2561.method_43470(line), panelWidth - 20).stream()).toList();
        int center = this.field_22789 / 2;
        int navY = footerY - NAV_STEP;
        int detailY = navY - NAV_STEP;
        int rows = Math.max(1, (navY - CONTENT_TOP) / LINE_HEIGHT);
        boolean hasDetailPages = lines.size() > rows;
        if (hasDetailPages) rows = Math.max(1, (detailY - CONTENT_TOP) / LINE_HEIGHT);
        int detailPages = Math.max(1, (lines.size() + rows - 1) / rows);
        detailPage = Math.clamp(detailPage, 0, detailPages - 1);
        bodyStart = detailPage * rows;
        bodyEnd = Math.min(lines.size(), bodyStart + rows);
        detailLabel = hasDetailPages ? (detailPage + 1) + " / " + detailPages : "";
        if (hasDetailPages) {
            button("上一段", center - 102, detailY, 60, detailPage > 0, () -> changeDetail(-1));
            button("下一段", center + 42, detailY, 60, detailPage + 1 < detailPages, () -> changeDetail(1));
        }

        button("上一条", center - 102, navY, 60, entryIndex > 0, () -> changeEntry(-1));
        button("下一条", center + 42, navY, 60, entryIndex + 1 < entries.size(), () -> changeEntry(1));
        entryLabel = (entries.isEmpty() ? 0 : entryIndex + 1) + " / " + entries.size();
        if (diary != null && selected != null && selected.teachingId != null && !diary.readOnly()) {
            boolean confirming = selected.teachingId.equals(confirmDelete);
            button(confirming ? "确认删除" : "删除此条", panelX, footerY, 92, true, () -> deleteTeaching(selected.teachingId));
        }
        button("返回", panelX + panelWidth - 72, footerY, 72, true, this::method_25419);
        if ((journal != null && journal.isReadOnly()) || (diary != null && diary.readOnly())) {
            status = "日记文件无法读取，原文件已保留。";
        }
    }

    private void button(String text, int x, int y, int width, boolean enabled, Runnable action) {
        class_4185 widget = class_4185.method_46430(class_2561.method_43470(text), b -> action.run())
                .method_46434(x, y, width, 20).method_46431();
        widget.field_22763 = enabled;
        this.method_37063(widget);
    }

    private void changeEntry(int delta) {
        entryIndex += delta;
        detailPage = 0;
        resetConfirmation();
        this.method_41843();
    }

    private void changeDetail(int delta) {
        detailPage += delta;
        resetConfirmation();
        this.method_41843();
    }

    private void resetConfirmation() {
        confirmDelete = null;
        status = "";
        detailLabel = "";
    }

    private void deleteTeaching(String id) {
        if (!authorized()) return;
        if (id.equals(confirmDelete)) {
            confirmDelete = null;
            status = memory.removeTeaching(identity, id) ? "已删除这条本地文字记忆。" : "删除失败，记录未更改。";
        } else {
            confirmDelete = id;
            status = "再次点击确认删除此条。";
        }
        this.method_41843();
    }

    private List<Entry> entries(AiMemory.Diary diary, AiJournal journal) {
        return switch (tab) {
            case EXPERIENCES -> journal.entries().stream().map(e -> new Entry(e.time(),
                    () -> experienceLines(journal.server(), e), null)).toList();
            case TEACHINGS -> diary.teachings().stream().map(t -> new Entry(t.time(),
                    () -> List.of("记于 " + displayTime(t.time()), "", t.text()), t.id())).toList();
            case EVENTS -> diary.events().stream().map(e -> new Entry(e.time(), () -> eventLines(e), null)).toList();
            case LOCATIONS -> {
                List<Entry> places = new ArrayList<>();
                diary.homes().forEach(h -> places.add(new Entry(h.time(), () -> List.of("家点 · " + h.name(),
                        scopeLine(h.scope()), (h.awaitingReturnVerification() ? "拟设坐标 " : "坐标 ") + xyz(h.position()),
                        homeStatus(h), "记录于 " + displayTime(h.time())), null)));
                diary.warehouses().forEach(w -> places.add(new Entry(w.time(), () -> List.of("仓库 · " + w.alias(),
                        scopeLine(w.scope()), "容器坐标 " + xyz(w.containerPosition()), linkedHomeLine(diary, w),
                        "登记于 " + displayTime(w.time())), null)));
                diary.containers().forEach(c -> places.add(new Entry(c.time(), () -> containerLines(c), null)));
                places.sort(Comparator.comparingLong(Entry::time).reversed());
                yield places;
            }
        };
    }

    private static List<String> experienceLines(String server, AiJournal.Entry entry) {
        List<String> result = new ArrayList<>(List.of(server, "记录于 " + displayTime(entry.time()),
                "观察结果：" + entry.observedOutcome()));
        if (!entry.reflection().isEmpty()) result.add("主观反思（仅供参考）：" + entry.reflection());
        return result;
    }

    private static String linkedHomeLine(AiMemory.Diary diary, AiMemory.Warehouse warehouse) {
        if (warehouse.homeName() == null) return "未关联家点";
        return diary.homes().stream().filter(home -> home.scope().equals(warehouse.scope()) && home.name().equals(warehouse.homeName()))
                .findFirst().map(home -> "关联家点 " + home.name() + " · " + homeStatus(home)).orElse("未找到关联家点");
    }

    private static String homeStatus(AiMemory.Home home) {
        return home.awaitingReturnVerification() ? "已发送设置命令，待返回验证" : "已确认";
    }

    private static List<String> containerLines(AiMemory.Container container) {
        var snapshot = container.snapshot();
        List<String> result = new ArrayList<>();
        result.add("容器 · " + snapshot.get("方块").getAsString());
        result.add(scopeLine(container.scope()));
        result.add("标准坐标 " + xyz(container.position()));
        if (snapshot.has("另一半")) {
            result.add("双箱坐标 " + snapshot.get("xyz") + " / " + snapshot.get("另一半"));
        }
        result.add("最终确认于 " + displayTime(container.time()));
        var items = snapshot.getAsJsonArray("内容");
        result.add(items.isEmpty() ? "最后确认内容为空。" : "最后确认内容");
        for (var item : items) {
            var line = item.getAsJsonObject();
            String id = line.get("物品").getAsString();
            String name = line.get("名称").getAsString();
            result.add((name.isBlank() || name.equals(id) ? id : name + "（" + id + "）") + " × " + line.get("数量").getAsInt());
        }
        return result;
    }

    private static List<String> eventLines(AiMemory.Event event) {
        String outcome = switch (event.outcome()) {
            case CONFIRMED -> "已确认";
            case REGISTERED -> "已登记";
            case PARTIAL -> "部分完成";
            case UNKNOWN -> "结果未确认";
            case FAILED -> "失败";
        };
        String operation = switch (event.operation()) {
            case "container_open" -> "查看容器";
            case "container_deposit" -> "存入物品";
            case "container_withdraw" -> "取出物品";
            case "warehouse_register" -> "登记仓库";
            case "sethome", "home_set" -> "设置家点";
            case "home", "home_go" -> "返回家点";
            case "container_delivery", "tpa", "deliver", "delivery" -> "交付物品";
            default -> event.operation();
        };
        List<String> result = new ArrayList<>(List.of(operation + " · " + outcome, scopeLine(event.scope()),
                "记录于 " + displayTime(event.time())));
        if (event.position() != null) result.add("坐标 " + xyz(event.position()));
        if (!event.item().isBlank()) result.add("物品 " + event.item());
        if (event.requested() >= 0) result.add("请求数量 " + event.requested());
        if (event.actual() >= 0) result.add("已确认数量 " + event.actual());
        if (!event.detail().isBlank()) result.add(event.detail());
        return result;
    }

    private static String displayTime(long time) { return DATE.format(Instant.ofEpochMilli(time)); }
    private static String scopeLine(AiMemory.Scope scope) { return scope.server() + " · " + scope.dimension(); }
    private static String xyz(AiMemory.Position pos) { return pos.x() + ", " + pos.y() + ", " + pos.z(); }

    @Override public void method_25394(class_332 context, int mouseX, int mouseY, float delta) {
        if (!authorized() || (tab == Tab.EXPERIENCES && !Objects.equals(displayedServer, currentServer()))) return;
        super.method_25394(context, mouseX, mouseY, delta);
        int center = this.field_22789 / 2;
        context.method_27534(this.field_22793, class_2561.method_43470("鲸鲸的日记 · " + altName), center, 12, 0xfff2f5fa);
        for (int i = bodyStart; i < bodyEnd; i++) {
            context.method_35719(this.field_22793, lines.get(i), panelX + 10, CONTENT_TOP + (i - bodyStart) * LINE_HEIGHT, 0xffe5edf5);
        }
        context.method_27534(this.field_22793, class_2561.method_43470(entryLabel), center, footerY - NAV_STEP + 6, 0xffbbc7d1);
        if (!detailLabel.isEmpty()) {
            context.method_27534(this.field_22793, class_2561.method_43470(detailLabel), center, footerY - 2 * NAV_STEP + 6, 0xffbbc7d1);
        }
        if (!status.isEmpty()) {
            context.method_27534(this.field_22793, class_2561.method_43470(status), center, this.field_22790 - 12, 0xffffcf8a);
        }
    }

    @Override public void method_25393() {
        if (!authorized()) {
            this.method_25419();
        } else if (tab == Tab.EXPERIENCES && !Objects.equals(displayedServer, currentServer())) {
            entryIndex = 0;
            detailPage = 0;
            resetConfirmation();
            this.method_41843();
        }
    }

    @Override public boolean method_25421() { return false; }

    @Override public void method_25419() {
        if (this.field_22787 != null) this.field_22787.method_1507(parent);
    }
}
