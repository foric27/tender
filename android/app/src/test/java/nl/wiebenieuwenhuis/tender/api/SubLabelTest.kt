package nl.wiebenieuwenhuis.tender.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM acceptance tests for Frigate `sub_label` translation helpers (SPEC §3.1, §5).
 *
 * The testable surface is the two top-level pure functions in Format.kt:
 * `subLabelSlug(raw)` and `subLabelResolve(raw, lookup)`. No Android framework or Robolectric
 * is involved; `Format.subLabelName` touches TenderApplication.context and is not JVM-testable.
 */
class SubLabelTest {
    private val slugPattern = Regex("^label_[a-z0-9_]*$")

    // --- subLabelSlug: species names from Frigate's bird classification sub_labels ---

    @Test fun slugKeepsApostropheAsSeparateToken() {
        assertEquals("label_brewer_s_blackbird", subLabelSlug("Brewer's Blackbird"))
    }

    @Test fun slugSimpleSpecies() {
        assertEquals("label_canada_goose", subLabelSlug("Canada Goose"))
    }

    @Test fun slugNestedParenthesesSpecies() {
        assertEquals("label_northern_harrier_american", subLabelSlug("Northern Harrier (American)"))
        assertEquals("label_silvereye_ssp_lateralis", subLabelSlug("Silvereye (ssp. lateralis)"))
    }

    @Test fun slugPacificBlackDuckLiteralEscape() {
        // Frigate's labels file contains the literal 4-character text \xd7, not the × character.
        assertEquals("label_pacific_black_duck_xd7_mallard_hybrid", subLabelSlug("Pacific Black Duck \\xd7 Mallard hybrid"))
    }

    @Test fun slugPacificBlackDuckNormalizedDisplay() {
        // Normalized display form (×) must have a slug too, so both wire forms resolve.
        assertEquals("label_pacific_black_duck_mallard_hybrid", subLabelSlug("Pacific Black Duck × Mallard hybrid"))
    }

    @Test fun slugCollapsesPunctuationAndWhitespaceRuns() {
        assertEquals("label_x_y_z", subLabelSlug("X-Y  Z"))
        assertEquals("label_a_b_c", subLabelSlug("A--B__C"))
        assertEquals("label_spaced", subLabelSlug("  spaced  "))
        assertEquals("label_123", subLabelSlug("123"))
    }

    @Test fun slugEmptyString() {
        assertEquals("label_", subLabelSlug(""))
    }

    @Test fun slugOutputAlwaysMatchesResourceNamePattern() {
        val inputs = listOf(
            "Brewer's Blackbird",
            "Canada Goose",
            "Northern Harrier (American)",
            "Silvereye (ssp. lateralis)",
            "Pacific Black Duck \\xd7 Mallard hybrid",
            "Pacific Black Duck × Mallard hybrid",
            "X-Y  Z",
            "A--B__C",
            "  spaced  ",
            "123",
            ""
        )
        for (raw in inputs) {
            val slug = subLabelSlug(raw)
            assertTrue("slug '$slug' for raw '$raw' must match $slugPattern", slugPattern.matches(slug))
        }
    }

    // --- subLabelResolve: translated value on hit, raw byte-for-byte on miss ---

    @Test fun resolveTranslatesKnownSpeciesViaSlug() {
        val map = mapOf(
            "label_brewer_s_blackbird" to "Чёрный дрозд",
            "label_canada_goose" to "Канадская казарка"
        )
        assertEquals("Чёрный дрозд", subLabelResolve("Brewer's Blackbird") { map[it] })
        assertEquals("Канадская казарка", subLabelResolve("Canada Goose") { map[it] })
    }

    @Test fun resolvePassesSlugToLookup() {
        var seen: String? = null
        val result = subLabelResolve("Brewer's Blackbird") { name ->
            seen = name
            "Чёрный дрозд"
        }
        assertEquals("label_brewer_s_blackbird", seen)
        assertEquals("Чёрный дрозд", result)
    }

    @Test fun resolveMissReturnsRawCustomLabelUnchanged() {
        assertEquals("My custom label", subLabelResolve("My custom label") { null })
    }

    @Test fun resolveMissReturnsRawCyrillicAndEmptyUnchanged() {
        assertEquals("Чёрный дрозд", subLabelResolve("Чёрный дрозд") { null })
        assertEquals("", subLabelResolve("") { null })
    }

    @Test fun resolveMissNeverAltersRaw() {
        val raw = "My custom label's  text"
        val result = subLabelResolve(raw) { null }
        assertEquals(raw, result)
        assertSame("resolve must return the raw argument instance on miss", raw, result)
        assertEquals("Пользовательская метка 'тест'  x", subLabelResolve("Пользовательская метка 'тест'  x") { null })
        assertEquals("user's label", subLabelResolve("user's label") { null })
    }
}
