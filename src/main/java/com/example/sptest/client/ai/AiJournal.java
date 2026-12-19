package com.example.sptest.client.ai;

import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.Normalizer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Local gameplay observations. Callers authenticate the owner before disclosing entries. */
public final class AiJournal {
    private static final int MAX_ENTRIES = 96;
    private static final int MAX_FILE_BYTES = 160 * 1024;
    private static final int MAX_OUTCOME = 240;
    private static final int MAX_REFLECTION = 120;
    private static final int MAX_RECALL_ENTRIES = 5;
    private static final int MAX_RECALL_LENGTH = 2200;
    private static final String HEADER = "sptest-ai-journal-v1\t";
    private static final Pattern KIND = Pattern.compile("[a-z0-9_-]{1,40}");
    private static final Pattern UNSAFE = Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Cs}\\p{Zl}\\p{Zp}§]");
    private static final Pattern CREDENTIAL = Pattern.compile(
            "\\b(?:authorization|token|secret|cookie)\\s*[:=]|\\b[a-z0-9_-]+_(?:api_key|password|token|secret)\\b"
                    + "|/(?:l|login|reg|register|changepassword)\\b|\\b(?:xox[a-z]-|glpat-)[a-z0-9_-]{8,}");
    private static final Pattern WORD = Pattern.compile("\\p{IsHan}+|[\\p{L}\\p{N}_:-]+");
    private static final Set<String> GENERIC_WORDS = Set.of("what", "when", "where", "which", "did", "does", "have",
            "you", "the", "with", "that", "for", "can", "please", "earlier", "before", "recently", "remember");
    private static final Object FILE_LOCK = new Object();

    public record Entry(long time, String kind, String observedOutcome, String reflection) {}
    private record Match(Entry entry, int score) {}

    private final Path file;
    private final String server;
    private final String header;
    private List<Entry> entries = List.of();
    private boolean readOnly;

    private AiJournal(Path file, String server, String header) {
        this.file = file;
        this.server = server;
        this.header = header;
        if (file == null) return;
        try {
            entries = read();
        } catch (IOException | RuntimeException e) {
            blockUnreadableFile();
        }
    }

    /** Open the exact owner/alt/server history on login or reconnect. Invalid scopes are inert. */
    public static AiJournal open(String owner, String alt, String server) {
        return open(FabricLoader.getInstance().getConfigDir().resolve("sptest_ai_journal"), owner, alt, server);
    }

    static AiJournal open(Path directory, String owner, String alt, String server) {
        if (server == null) return new AiJournal(null, "", "");
        AiMemory.Identity identity;
        String address;
        try {
            identity = new AiMemory.Identity(owner, alt);
            address = new AiMemory.Scope(server, "minecraft:overworld").server();
        } catch (IllegalArgumentException e) {
            return new AiJournal(null, "", "");
        }
        String scope = identity.owner() + "\t" + identity.alt() + "\t" + address;
        String key = digest(scope);
        return new AiJournal(directory.resolve(key + ".txt"), address, HEADER + key);
    }

    public String server() { return server; }

    public synchronized boolean isReadOnly() { return readOnly; }

    /** Stores only code-owned results, never chat, raw prompts, commands, errors or configuration. */
    public boolean record(String kind, String observedOutcome) {
        return record(kind, observedOutcome, null);
    }

    /** Optional subjective text is omitted when invalid; the valid observation is still stored. */
    public synchronized boolean record(String kind, String observedOutcome, String reflection) {
        if (file == null || readOnly || !validKind(kind)) return false;
        String outcome = checkedText(observedOutcome, MAX_OUTCOME);
        if (outcome == null) return false;
        String note = checkedText(reflection, MAX_REFLECTION);
        synchronized (FILE_LOCK) {
            List<Entry> next = readForUpdate();
            if (next == null) return false;
            if (next.size() == MAX_ENTRIES) next.removeFirst();
            next.add(new Entry(System.currentTimeMillis(), kind, outcome, note == null ? "" : note));
            return commit(next);
        }
    }

    /** Add a note to the last matching observation without writing a second observation. */
    public synchronized boolean reflectLatest(String kind, String observedOutcome, String reflection) {
        if (file == null || readOnly || !validKind(kind)) return false;
        String outcome = checkedText(observedOutcome, MAX_OUTCOME);
        String note = checkedText(reflection, MAX_REFLECTION);
        if (outcome == null || note == null) return false;
        synchronized (FILE_LOCK) {
            List<Entry> next = readForUpdate();
            if (next == null || next.isEmpty()) return false;
            Entry latest = next.getLast();
            if (!latest.kind.equals(kind) || !latest.observedOutcome.equals(outcome) || !latest.reflection.isEmpty()) return false;
            next.set(next.size() - 1, new Entry(latest.time, kind, outcome, note));
            return commit(next);
        }
    }

    /** Newest first, for the local owner GUI. */
    public synchronized List<Entry> entries() { return entries.reversed(); }

    public synchronized List<String> recent() { return entries.reversed().stream().map(AiJournal::describe).toList(); }

    /** A bounded prompt excerpt for a verified owner; use recent entries if nothing matches. */
    public synchronized String recall(String query) {
        String needle = query == null ? "" : fold(query.substring(0, Math.min(query.length(), 256)));
        Set<String> keywords = keywords(needle);
        List<Entry> newest = entries.reversed();
        List<Entry> matches = newest.stream().map(entry -> new Match(entry, score(entry, needle, keywords)))
                .filter(match -> match.score > 0).sorted(Comparator.comparingInt(Match::score).reversed())
                .map(Match::entry).toList();
        StringBuilder excerpt = new StringBuilder();
        for (Entry entry : (matches.isEmpty() ? newest : matches).stream().limit(MAX_RECALL_ENTRIES).toList()) {
            String line = describe(entry);
            if (excerpt.length() + line.length() + 1 > MAX_RECALL_LENGTH) break;
            if (!excerpt.isEmpty()) excerpt.append('\n');
            excerpt.append(line);
        }
        return excerpt.toString();
    }

    private List<Entry> readForUpdate() {
        try {
            // Reload before mutation so overlapping handles cannot overwrite each other's entries.
            return new ArrayList<>(read());
        } catch (IOException | RuntimeException e) {
            blockUnreadableFile();
            return null;
        }
    }

    private boolean commit(List<Entry> next) {
        if (!save(next)) return false;
        entries = List.copyOf(next);
        return true;
    }

    private List<Entry> read() throws IOException {
        try (var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
            byte[] bytes = input.readNBytes(MAX_FILE_BYTES + 1);
            if (bytes.length > MAX_FILE_BYTES) throw new IOException("Oversize journal");
            String document = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
            String[] lines = document.split("\n", -1);
            if (!header.equals(lines[0]) || !lines[lines.length - 1].isEmpty() || lines.length - 2 > MAX_ENTRIES) {
                throw new IOException("Invalid journal header or size");
            }
            List<Entry> loaded = new ArrayList<>();
            for (int i = 1; i < lines.length - 1; i++) {
                String[] columns = lines[i].split("\t", -1);
                if (columns.length != 4 || !validKind(columns[1])
                        || !columns[2].equals(checkedText(columns[2], MAX_OUTCOME))
                        || !columns[3].isEmpty() && !columns[3].equals(checkedText(columns[3], MAX_REFLECTION))) {
                    throw new IOException("Invalid journal row");
                }
                long time = Long.parseLong(columns[0]);
                if (time <= 0 || !Long.toString(time).equals(columns[0])) throw new IOException("Invalid journal time");
                loaded.add(new Entry(time, columns[1], columns[2], columns[3]));
            }
            return List.copyOf(loaded);
        } catch (NoSuchFileException ignored) {
            return List.of();
        }
    }

    private boolean save(List<Entry> next) {
        StringBuilder document = new StringBuilder(header).append('\n');
        for (Entry entry : next) {
            document.append(entry.time).append('\t').append(entry.kind).append('\t').append(entry.observedOutcome)
                    .append('\t').append(entry.reflection).append('\n');
        }
        byte[] bytes = document.toString().getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_FILE_BYTES) return false;
        Path temporary = null;
        try {
            Files.createDirectories(file.getParent());
            temporary = Files.createTempFile(file.getParent(), ".journal-", ".tmp");
            Files.write(temporary, bytes);
            Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException | RuntimeException e) {
            System.err.println("[Sptest-AI] 无法保存个人经历日记");
            return false;
        } finally {
            if (temporary != null) {
                try { Files.deleteIfExists(temporary); } catch (IOException ignored) { }
            }
        }
    }

    private void blockUnreadableFile() {
        entries = List.of();
        readOnly = true;
        System.err.println("[Sptest-AI] 无法读取个人经历日记，已保留原文件");
    }

    private static boolean validKind(String kind) {
        return kind != null && KIND.matcher(kind).matches() && checkedText(kind, 40) != null;
    }

    private static String checkedText(String value, int limit) {
        if (value == null || value.length() > 2 * limit || UNSAFE.matcher(value).find()) return null;
        String clean = value.strip();
        String normalized = fold(clean);
        if (clean.isEmpty() || clean.codePointCount(0, clean.length()) > limit || !AiMemory.safeTeachingText(clean)
                || normalized.startsWith("/") || CREDENTIAL.matcher(normalized).find()) return null;
        return clean;
    }

    private static String describe(Entry entry) {
        String fact = Instant.ofEpochMilli(entry.time) + " [" + entry.kind + "] 观察结果：" + entry.observedOutcome;
        return entry.reflection.isEmpty() ? fact : fact + " ｜ 主观反思（仅供参考）：" + entry.reflection;
    }

    private static int score(Entry entry, String needle, Set<String> keywords) {
        if (keywords.isEmpty()) return 0;
        String haystack = fold(entry.kind + " " + entry.observedOutcome);
        int score = haystack.contains(needle) ? 16 : 0;
        for (String keyword : keywords) if (haystack.contains(keyword)) score++;
        return score;
    }

    private static Set<String> keywords(String needle) {
        Set<String> words = new LinkedHashSet<>();
        var matcher = WORD.matcher(needle);
        while (matcher.find()) {
            String word = matcher.group();
            int[] chars = word.codePoints().toArray();
            if (Character.UnicodeScript.of(chars[0]) == Character.UnicodeScript.HAN) {
                words.add(word);
                for (int i = 0; i + 1 < chars.length; i++) words.add(new String(chars, i, 2));
            } else if (chars.length >= 3 && !GENERIC_WORDS.contains(word)) {
                words.add(word);
            }
        }
        return words;
    }

    private static String fold(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC).strip().toLowerCase(Locale.ROOT);
    }

    private static String digest(String scope) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(scope.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is unavailable", e);
        }
    }
}
