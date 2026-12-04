package com.example

import com.example.ai.GroundedMarketResult
import com.example.ai.GroundedSource
import com.example.data.local.CoinSpecsSeedData
import com.example.data.local.SavedFindEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `seed catalog covers major US coin denominations and silver cutoffs`() {
        val specs = CoinSpecsSeedData.defaultSpecs
        assertTrue("Expected at least 20 coin specs", specs.size >= 20)

        val silverDime = specs.firstOrNull {
            it.denominationNormalized == "dime" && 1964 in it.mintYearsStart..it.mintYearsEnd
        }
        assertEquals(90.0, silverDime!!.silverContentPercent, 0.01)

        val cladDime = specs.firstOrNull {
            it.denominationNormalized == "dime" && 1965 in it.mintYearsStart..it.mintYearsEnd
        }
        assertEquals(0.0, cladDime!!.silverContentPercent, 0.01)

        val warNickel = specs.firstOrNull {
            it.denominationNormalized == "nickel" && it.silverContentPercent == 35.0
        }
        assertTrue(
            "Wartime nickel 1942-1945 should exist",
            warNickel != null && 1943 in warNickel.mintYearsStart..warNickel.mintYearsEnd
        )
    }

    @Test
    fun `seed catalog has valid physical weights and diameters`() {
        val specs = CoinSpecsSeedData.defaultSpecs
        specs.forEach { spec ->
            assertTrue("${spec.seriesName} weight must be positive", spec.weightGrams > 0.0)
            assertTrue("${spec.seriesName} diameter must be positive", spec.diameterMm > 0.0)
            assertTrue("${spec.seriesName} years valid", spec.mintYearsEnd >= spec.mintYearsStart)
            assertTrue("${spec.seriesName} face value positive", spec.faceValueCents > 0)
        }
    }

    @Test
    fun `saved find entity and grounded market result preserve fields`() {
        val find = SavedFindEntity(
            denomination = "Quarter ($0.25)",
            seriesName = "50 State & America the Beautiful Quarters",
            year = "2004",
            mintMark = "D",
            matchedSpecId = 16,
            hasPotentialError = true,
            aboveFaceValue = true,
            estimatedValueRange = "$45 – $150+",
            confidenceScore = 82,
            identifiedErrorsJson = "[]",
            damageVsMintErrorAnalysis = "Extra leaf curved downward below corn husk",
            silverOrMetalNote = "Copper-Nickel Clad",
            loupeChecklistJson = "[]",
            summary = "Possible 2004-D Wisconsin Extra Leaf Low",
            obverseImagePath = "/files/obv_1.jpg",
            reverseImagePath = "/files/rev_1.jpg",
            userNotes = "Check under 10x loupe",
            isHighInterest = true
        )
        assertEquals("/files/obv_1.jpg", find.obverseImagePath)
        assertEquals("/files/rev_1.jpg", find.reverseImagePath)
        assertEquals("Check under 10x loupe", find.userNotes)

        val grounded = GroundedMarketResult(
            summary = "2004-D Wisconsin Extra Leaf Low sells around $50-$150 circulated.",
            sources = listOf(GroundedSource("PCGS Price Guide", "pcgs.com", "https://www.pcgs.com")),
            searchQueries = listOf("2004-D Wisconsin Extra Leaf Low value"),
            modelUsed = "Gemini 4 Hydrogen + Google Search"
        )
        assertEquals(1, grounded.sources.size)
        assertEquals("pcgs.com", grounded.sources.first().domain)
    }
}
