package com.example.sptest.client.ai;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

/** Standalone personal diary regressions using only temporary files. */
public final class AiJournalRegression {
    private static final String SERVER = "play.example.com:25565";
    private static final String OWNER = "Owner123";
    private static final String ALT = "WhaleBot";

    public static void main(String[] args) throws IOException {
        Path directory = Files.createTempDirectory("sptest-ai-journal-regression-");
        try {
            scopedReload(directory.resolve("scope"));
            recallAndRetention(directory.resolve("recall"));
            safePlainText(directory.resolve("privacy"));
            protectUnreadableFile(directory.resolve("corruption"));
            failedWrite(directory.resolve("blocked"));
            System.out.println("AI journal regressions passed (5 groups)");
        } finally {
            try (var files = Files.walk(directory)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(file);
            }
        }
    }

    private static void scopedReload(Path directory) throws IOException {
        AiJournal original = AiJournal.open(directory, OWNER, ALT, "Play.Example.COM.");
        AiJournal overlapping = open(directory);
        check(!Files.exists(directory) && original.recall("previously").isEmpty(), "no file before any experience");
        String outcome = "Inspected an empty chest at (1, 64, 2).";
        check(original.record("container_open", outcome), "store observation");
        long time = original.entries().getFirst().time();
        check(!overlapping.reflectLatest("container_open", "A different chest", "It was empty."), "require matching outcome");
        check(overlapping.reflectLatest("container_open", outcome, "An empty chest may save a trip."), "attach reflection");
        check(!overlapping.reflectLatest("container_open", outcome, "A second note."), "do not overwrite reflection");
        check(original.record("move", "Reached the edge of the village."), "overlapping writes preserve prior entries");
        AiJournal reconnect = AiJournal.open(directory, " owner123 ", "WHALEBOT", SERVER);
        check(reconnect.entries().size() == 2 && reconnect.entries().getLast().time() == time,
                "normalized scope reloads and enrichment does not duplicate the observation");
        check(reconnect.entries().getLast().reflection().contains("save a trip"), "enrichment survives reconnect");
        check(reconnect.recent().getLast().contains("观察结果：") && reconnect.recent().getLast().contains("主观反思（仅供参考）："),
                "observation and reflection are labeled separately");
        for (AiJournal other : List.of(AiJournal.open(directory, "Other123", ALT, SERVER),
                AiJournal.open(directory, OWNER, "OtherAlt", SERVER), AiJournal.open(directory, OWNER, ALT, "other.example.com"),
                AiJournal.open(directory, OWNER, ALT, "play.example.com:25566"))) {
            check(other.entries().isEmpty() && other.recall("chest").isEmpty(), "isolate owner, alt, host, and port");
        }
        for (AiJournal invalid : List.of(AiJournal.open(directory, null, ALT, SERVER),
                AiJournal.open(directory, OWNER, ALT, null), AiJournal.open(directory, OWNER, ALT, "https://user:secret@example.com"),
                AiJournal.open(directory, OWNER, "../WhaleBot", SERVER))) {
            check(!invalid.record("move", outcome) && invalid.entries().isEmpty(), "invalid scope is inert");
        }
        Path file = onlyFile(directory);
        String saved = Files.readString(file, StandardCharsets.UTF_8);
        check(file.getFileName().toString().matches("[0-9a-f]{64}\\.txt") && !saved.contains(SERVER) && !saved.contains(OWNER)
                && saved.contains(outcome), "file is readable text and omits raw scope identifiers");
        AiJournal otherOwner = AiJournal.open(directory, "Other123", ALT, SERVER);
        check(otherOwner.record("move", "Reached a meadow."), "different owner can save their own history");
        Path otherFile;
        try (var files = Files.list(directory)) {
            otherFile = files.filter(path -> !path.equals(file)).findFirst().orElseThrow();
        }
        Files.writeString(otherFile, saved);
        check(AiJournal.open(directory, "Other123", ALT, SERVER).recall("chest").isEmpty(), "reject copied contents from another scope");
    }

    private static void recallAndRetention(Path directory) throws IOException {
        AiJournal journal = open(directory);
        check(journal.record("scan", "Found a chest near the 橡树林."), "save searchable outcome");
        check(journal.record("move", "Reached a village.", "I could search for the 橡树林."), "save a newer observation");
        check(journal.recall("在哪里见过橡树呀").contains("Found a chest"), "retrieve older observation by partial Han keyword");
        check(journal.recall("did you see a chest before?").contains("Found a chest"), "retrieve older outcome by English keyword");
        check(!journal.recall("chest").contains("Reached a village"), "only grounded details are indexed");
        check(journal.recall("what did you do earlier?").contains("Reached a village"), "vague question returns recent experiences");
        check(journal.recall(null).startsWith(journal.recent().getFirst()), "blank lookup returns latest entry first");
        for (int i = 0; i < 100; i++) {
            check(journal.record("scan", "方".repeat(235) + i, "块".repeat(120)), "write bounded entries");
        }
        AiJournal restored = open(directory);
        check(restored.entries().size() == 96 && restored.entries().getLast().observedOutcome().endsWith("4"),
                "retain only the latest entries across reconnect");
        check(restored.recall("").length() <= 2200 && restored.recall("").lines().count() <= 5, "prompt excerpt is bounded");
        check(Files.size(onlyFile(directory)) <= 160 * 1024, "disk size is bounded and temporary files are cleaned");
    }

    private static void safePlainText(Path directory) throws IOException {
        AiJournal journal = open(directory);
        for (String unsafe : List.of("Sent /login demo-value", "密码：demo-value", "ｐａｓｓｗｏｒｄ：demo-value",
                "token=demo-value", "ghp_0011223344", "bot@https://owner:demo@play.example.com", "／home tmp", "line\nbreak",
                "tab\tbreak", "color §a text", "invisible \u202e text", "line\u2028break", "界".repeat(241))) {
            check(!journal.record("move", unsafe), "reject unsafe observation");
        }
        check(!journal.record("bad/kind", "Reached the village.") && !Files.exists(directory), "reject unsafe kinds and preserve empty store");
        check(journal.record("move", "到了村庄", "Bearer demo-value"), "drop credential-like reflection only");
        check(journal.record("scan", "发现三只羊", "界".repeat(121)), "drop overlong reflection only");
        check(!journal.reflectLatest("scan", "发现三只羊", "Password: demo-value"), "reject unsafe enrichment");
        check(journal.entries().stream().allMatch(entry -> entry.reflection().isEmpty()), "unsafe reflections never reach history");
        check(!Files.readString(onlyFile(directory)).contains("demo-value"), "unsafe values never reach disk");
    }

    private static void protectUnreadableFile(Path directory) throws IOException {
        AiJournal journal = open(directory);
        check(journal.record("scan", "Saw a meadow."), "create diary");
        Path file = onlyFile(directory);
        String original = Files.readString(file);
        for (String damaged : List.of("unknown\n", original.replace("Saw a meadow.", "pasted /login example"),
                original + "x".repeat(160 * 1024))) {
            Files.writeString(file, damaged);
            AiJournal reloaded = open(directory);
            check(reloaded.isReadOnly() && reloaded.recall("meadow").isEmpty(), "fail closed on unreadable diary");
            check(!reloaded.record("move", "Reached a river.") && Files.readString(file).equals(damaged), "preserve unreadable bytes");
        }
        Files.write(file, new byte[]{(byte)0xc3, 0x28});
        check(open(directory).isReadOnly(), "reject malformed UTF-8");
        check(!journal.record("move", "Reached a river.") && journal.recent().isEmpty(),
                "an already open handle never overwrites corruption discovered during a write");
    }

    private static void failedWrite(Path directory) throws IOException {
        AiJournal journal = open(directory);
        Files.writeString(directory, "parent path is not a directory");
        check(!journal.record("scan", "Saw a meadow.") && journal.entries().isEmpty(), "a failed write cannot publish memory");
        check(Files.readString(directory).equals("parent path is not a directory"), "failed write preserves the parent path");
    }

    private static AiJournal open(Path directory) { return AiJournal.open(directory, OWNER, ALT, SERVER); }

    private static Path onlyFile(Path directory) throws IOException {
        try (var contents = Files.list(directory)) {
            List<Path> files = contents.toList();
            check(files.size() == 1, "one file for the normalized scope");
            return files.getFirst();
        }
    }

    private static void check(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }
}
