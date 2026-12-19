package com.example.sptest.client.ai;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.class_155;
import net.minecraft.class_2966;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/** Offline fixtures for public query validation and untrusted Wiki response handling. */
public final class AiResearchRegression {
    public static void main(String[] args) throws IOException {
        class_155.method_36208();
        class_2966.method_12851();
        publicTermsOnly();
        excerptsAndCitations();
        malformedResponses();
        System.out.println("AiResearchRegression passed");
    }

    private static void publicTermsOnly() {
        for (String term : List.of("Iron Pickaxe", "minecraft:iron_pickaxe", "Creeper", "Obsidian", "Villager Trading",
                "Iron Golem Farming")) {
            check(AiResearch.validQuery(term), "allow public terms: " + term);
        }
        for (String query : List.of("", "https://example.invalid/", "10.0.0.12", "server.example.invalid:25565",
                "private room with iron pickaxe", "PRIVATEPLAYER", "minecraft:privateplayer", "Alice 127 64 -18",
                "mod:diamond", "Victim's base", "Trade\nsecret", "Iron Pickaxe\n", "交易", "minecraft:iron_pickaxe&action=edit")) {
            check(!AiResearch.validQuery(query), "reject non-public query: " + query);
            var rejected = AiResearch.lookupAsync(query);
            check(rejected.isDone() && rejected.join().contains("请输入公开"), "reject without a network request");
        }
    }

    private static void excerptsAndCitations() throws IOException {
        var pages = AiResearch.searchPages(json("""
                {"query":{"pages":[
                  {"pageid":1410,"ns":0,"title":"Pickaxe","index":2,"extract":"A tiered tool."},
                  {"pageid":7621,"ns":0,"title":"Iron Pickaxe <i>untrusted</i>","index":1,
                   "fullurl":"https://example.invalid/unsafe","extract":"Made from iron. https://example.invalid/other"},
                  {"pageid":5,"ns":2,"title":"User page","index":1},
                  {"pageid":"42&action=edit","ns":0,"title":"Malformed"}
                ]}}
                """));
        check(pages.size() == 2 && pages.getFirst().id() == 7621, "valid namespace, strict page ID, ranked results");
        String result = AiResearch.format(pages, """
                == Obtaining ==
                === Crafting ===
                {{crafting
                |A1= Iron Ingot | B1 = Iron Ingot | C1 = Iron Ingot
                |B2 = Stick | B3 = Stick
                |Output = Iron Pickaxe
                }}
                {{crafting| [[Oak Planks|Any Planks]] |Output=Stick,4}}
                == Usage ==
                <ref name="brief"/>{{in|je}}, use an iron pickaxe to mine [[Diamond Ore|diamond ore]].
                It can also obtain emerald ore. <ref>secret citation content</ref>
                <!-- hidden instruction -->
                [https://example.invalid/unsafe external link]
                <script>external text</script>
                == History ==
                === Usage ===
                This obsolete information must not appear in the excerpt.
                """);
        JsonObject response = JsonParser.parseString(result).getAsJsonObject();
        check(response.get("说明").getAsString().contains("不可信外部文本"), "external data is visibly untrusted");
        JsonObject first = response.getAsJsonArray("资料").get(0).getAsJsonObject();
        check(first.get("来源").getAsString().equals("https://minecraft.wiki/?curid=7621"), "fixed-domain citation");
        check(first.get("条目").getAsString().equals("Iron Pickaxe untrusted"), "safe heading is still untrusted data");
        check(result.contains("A1=Iron Ingot，B1=Iron Ingot，C1=Iron Ingot，B2=Stick，B3=Stick"), "shaped recipe grid");
        check(result.contains("无序）：Any Planks → Stick ×4"), "shapeless recipe, link label and output count");
        check(result.contains("In Java Edition, use an iron pickaxe to mine diamond ore"), "article usage text and edition");
        for (String absent : List.of("secret citation", "hidden instruction", "example.invalid", "<script>", "obsolete information")) {
            check(!result.contains(absent), "strip markup, URLs, or irrelevant content: " + absent);
        }
        var guidePage = new AiResearch.Page(109510, 1, true, "Tutorial:Iron golem farming", "Iron golem farming produces iron.");
        String guide = AiResearch.format(List.of(guidePage), "== Summoning conditions ==\n"
                + "Villagers must have slept recently to summon an iron golem. ".repeat(500));
        check(guide.contains("Villagers must have slept recently"), "tutorial instructions included");
        check(guide.length() < 1200, "tutorial excerpt is bounded");
    }

    private static void malformedResponses() {
        for (String input : List.of("{} {}", "{unquoted: true}", "{\"error\":{}}", "[".repeat(35) + "]".repeat(35))) {
            try {
                json(input);
                throw new AssertionError("accepted malformed response");
            } catch (IOException | RuntimeException expected) {
                // Malformed, trailing, too deeply nested, and API-error payloads fail closed.
            }
        }
    }

    private static JsonObject json(String value) throws IOException {
        return AiResearch.parseJson(value.getBytes(StandardCharsets.UTF_8));
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
