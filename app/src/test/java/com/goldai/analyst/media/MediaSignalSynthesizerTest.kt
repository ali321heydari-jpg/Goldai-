package com.goldai.analyst.media

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * JVM tests for the media signal synthesizer: parsing, verdict math (BUY/SELL/WAIT with
 * SL/TP estimates), strategy naming, honest abstentions and cross-image aggregation.
 */
class MediaSignalSynthesizerTest {

    private fun assessment(
        trend: String,
        visiblePrice: String?,
        levels: List<Triple<String, String, Double>> = emptyList()
    ): JSONObject {
        val json = JSONObject().put("trend", trend).put("observations", JSONArray())
        if (visiblePrice != null) json.put("visiblePriceText", visiblePrice)
        val arr = JSONArray()
        levels.forEach { (label, priceText, confidence) ->
            arr.put(JSONObject().put("label", label).put("priceText", priceText).put("confidence", confidence))
        }
        json.put("possibleLevels", arr)
        return json
    }

    // ---------- price parsing ----------

    @Test
    fun `parsePriceText handles ascii comma format`() {
        assertEquals(2354.30, MediaSignalSynthesizer.parsePriceText("2,354.30")!!, 1e-9)
    }

    @Test
    fun `parsePriceText handles persian digits and separators`() {
        assertEquals(2354.30, MediaSignalSynthesizer.parsePriceText("۲٬۳۵۴٫۳۰")!!, 1e-9)
    }

    @Test
    fun `parsePriceText extracts first number from labeled text`() {
        assertEquals(2338.0, MediaSignalSynthesizer.parsePriceText("حمایت ۲۳۳۸")!!, 1e-9)
        assertEquals(2350.0, MediaSignalSynthesizer.parsePriceText("$2350")!!, 1e-9)
    }

    @Test
    fun `parsePriceText returns null on garbage and blank`() {
        assertNull(MediaSignalSynthesizer.parsePriceText("بدون عدد"))
        assertNull(MediaSignalSynthesizer.parsePriceText(""))
        assertNull(MediaSignalSynthesizer.parsePriceText(null))
    }

    // ---------- BUY happy path (trend continuation) ----------

    @Test
    fun `two up providers with readable levels produce a valid buy signal`() {
        val unit = MediaSignalSynthesizer.synthesizeUnit(
            listOf(
                assessment("UP", "2,350.00", listOf(
                    Triple("حمایت", "2338.00", 0.8),
                    Triple("مقاومت", "2366.00", 0.7),
                    Triple("مقاومت", "2380.00", 0.6)
                )),
                assessment("UP", "2350.00", emptyList())
            )
        )
        assertEquals(MediaSignalSynthesizer.MediaSignalDirection.BUY, unit.direction)
        assertEquals(2350.0, unit.referencePrice!!, 1e-9)
        // SL = 2338 - 2350*0.0025 = 2332.125 (distance 17.875 is above the 0.4% floor, below the 4% cap)
        assertEquals(2332.125, unit.stopLoss!!, 1e-9)
        assertEquals(2366.0, unit.takeProfit1!!, 1e-9)
        assertEquals(2380.0, unit.takeProfit2!!, 1e-9)
        assertEquals(16.0 / 17.875, unit.riskRewardRatio!!, 1e-9)
        assertEquals("ادامهٔ روند صعودی پس از اصلاح", unit.strategyLabel)
        assertTrue(unit.abstentionReasons.isEmpty())
        assertTrue(unitValid(unit))
    }

    @Test
    fun `down provider mirrors the sell math exactly`() {
        val unit = MediaSignalSynthesizer.synthesizeUnit(
            listOf(
                assessment("DOWN", "2350.00", listOf(
                    Triple("مقاومت", "2362.00", 0.7),
                    Triple("حمایت", "2334.00", 0.8),
                    Triple("حمایت", "2320.00", 0.6)
                )),
                assessment("DOWN", "2350", emptyList())
            )
        )
        assertEquals(MediaSignalSynthesizer.MediaSignalDirection.SELL, unit.direction)
        // SL = 2362 + 2350*0.0025 = 2367.875
        assertEquals(2367.875, unit.stopLoss!!, 1e-9)
        assertEquals(2334.0, unit.takeProfit1!!, 1e-9)
        assertEquals(2320.0, unit.takeProfit2!!, 1e-9)
        assertEquals(16.0 / 17.875, unit.riskRewardRatio!!, 1e-9)
        assertTrue(unitValid(unit))
    }

    @Test
    fun `up trend with a level just above reference is named a breakout`() {
        val unit = MediaSignalSynthesizer.synthesizeUnit(
            listOf(assessment("UP", "2350.00", listOf(Triple("مقاومت", "2353.00", 0.9))))
        )
        assertEquals(MediaSignalSynthesizer.MediaSignalDirection.BUY, unit.direction)
        assertEquals("شکست مقاومت در روند صعودی", unit.strategyLabel)
        // No usable resistance beyond the noise band → R-multiple fallback (risk = 1% default SL).
        val risk = 2350.0 * 0.01
        assertEquals(2350.0 + 1.5 * risk, unit.takeProfit1!!, 1e-9)
        assertEquals(2350.0 + 3.0 * risk, unit.takeProfit2!!, 1e-9)
    }

    // ---------- honest abstentions ----------

    @Test
    fun `up versus down conflict degrades to wait without picking a side`() {
        val unit = MediaSignalSynthesizer.synthesizeUnit(
            listOf(assessment("UP", "2350.00"), assessment("DOWN", "2350.00"))
        )
        assertEquals(MediaSignalSynthesizer.MediaSignalDirection.WAIT, unit.direction)
        assertTrue(unit.conflictingEvidence.isNotEmpty())
        assertTrue(unit.abstentionReasons.isNotEmpty())
        assertNull(unit.stopLoss)
    }

    @Test
    fun `unreadable reference price waits without fabricating levels`() {
        val unit = MediaSignalSynthesizer.synthesizeUnit(
            listOf(assessment("UP", null, listOf(Triple("حمایت", "2338", 0.8))))
        )
        assertEquals(MediaSignalSynthesizer.MediaSignalDirection.WAIT, unit.direction)
        assertTrue(unit.abstentionReasons.any { it.contains("قیمت مرجع") })
        assertNull(unit.stopLoss)
    }

    @Test
    fun `no valid provider assessments waits`() {
        val unit = MediaSignalSynthesizer.synthesizeUnit(
            listOf(JSONObject().put("trend", "GARBAGE"))
        )
        assertEquals(MediaSignalSynthesizer.MediaSignalDirection.WAIT, unit.direction)
        assertTrue(unit.abstentionReasons.isNotEmpty())
    }

    @Test
    fun `risk reward below the gate abstains`() {
        // support 3.2% below, nearest real resistance only 0.51% above → RR = 12 / 75.875 < 0.5
        val unit = MediaSignalSynthesizer.synthesizeUnit(
            listOf(assessment("UP", "2350.00", listOf(
                Triple("حمایت", "2280.00", 0.9),
                Triple("مقاومت", "2362.00", 0.9)
            )))
        )
        assertEquals(MediaSignalSynthesizer.MediaSignalDirection.WAIT, unit.direction)
        assertTrue(unit.abstentionReasons.any { it.contains("کمینهٔ مجاز") })
    }

    @Test
    fun `support farther than four percent abstains`() {
        val unit = MediaSignalSynthesizer.synthesizeUnit(
            listOf(assessment("UP", "2350.00", listOf(Triple("حمایت", "2200.00", 0.9))))
        )
        assertEquals(MediaSignalSynthesizer.MediaSignalDirection.WAIT, unit.direction)
        assertTrue(unit.abstentionReasons.any { it.contains("۴٪") })
    }

    // ---------- range strategy ----------

    @Test
    fun `range with price at the top edge sells back toward the bottom`() {
        val unit = MediaSignalSynthesizer.synthesizeUnit(
            listOf(assessment("RANGE", "103.50", listOf(
                Triple("کف محدوده", "95.00", 0.8),
                Triple("سقف محدوده", "105.00", 0.8)
            )))
        )
        assertEquals(MediaSignalSynthesizer.MediaSignalDirection.SELL, unit.direction)
        assertEquals("برگشت از سقف محدوده (برگشت میانگین)", unit.strategyLabel)
        // SL = max(105 + 103.5*0.0025, 103.5*1.004) = 105.25875
        assertEquals(105.25875, unit.stopLoss!!, 1e-9)
        assertEquals(102.50, unit.takeProfit1!!, 1e-9)
        assertEquals(95.00, unit.takeProfit2!!, 1e-9)
        assertTrue(unitValid(unit))
    }

    @Test
    fun `range with price in the middle waits`() {
        val unit = MediaSignalSynthesizer.synthesizeUnit(
            listOf(assessment("RANGE", "100.00", listOf(
                Triple("کف محدوده", "95.00", 0.8),
                Triple("سقف محدوده", "105.00", 0.8)
            )))
        )
        assertEquals(MediaSignalSynthesizer.MediaSignalDirection.WAIT, unit.direction)
        assertTrue(unit.abstentionReasons.any { it.contains("میانهٔ محدوده") })
    }

    // ---------- aggregation across images / frames ----------

    @Test
    fun `agreement of two buy units aggregates to buy with median levels`() {
        val first = MediaSignalSynthesizer.synthesizeUnit(
            listOf(assessment("UP", "2350.00", listOf(
                Triple("حمایت", "2338.00", 0.8), Triple("مقاومت", "2366.00", 0.7), Triple("مقاومت", "2380.00", 0.6)
            )))
        )
        val second = MediaSignalSynthesizer.synthesizeUnit(
            listOf(assessment("UP", "2352.00", listOf(
                Triple("حمایت", "2340.00", 0.8), Triple("مقاومت", "2368.00", 0.7), Triple("مقاومت", "2382.00", 0.6)
            )))
        )
        val result = MediaSignalSynthesizer.aggregate(listOf(first, second))
        assertEquals(MediaSignalSynthesizer.MediaSignalDirection.BUY, result.direction)
        assertEquals(2351.0, result.referencePrice!!, 1e-9)
        // Median of the two BUFFERED SLs: (2332.125 + 2334.12) / 2
        assertEquals(2333.1225, result.stopLoss!!, 1e-9)
        assertEquals(2367.0, result.takeProfit1!!, 1e-9)
        assertEquals(2381.0, result.takeProfit2!!, 1e-9)
        assertEquals(2, result.unitCount)
        assertEquals(2, result.actionableCount)
        assertTrue(result.validationErrors().isEmpty())
    }

    @Test
    fun `buy versus sell across images degrades to wait`() {
        val buy = MediaSignalSynthesizer.synthesizeUnit(
            listOf(assessment("UP", "2350.00", listOf(
                Triple("حمایت", "2338.00", 0.8), Triple("مقاومت", "2366.00", 0.7), Triple("مقاومت", "2380.00", 0.6)
            )))
        )
        val sell = MediaSignalSynthesizer.synthesizeUnit(
            listOf(assessment("DOWN", "2350.00", listOf(
                Triple("مقاومت", "2362.00", 0.7), Triple("حمایت", "2334.00", 0.8), Triple("حمایت", "2320.00", 0.6)
            )))
        )
        val result = MediaSignalSynthesizer.aggregate(listOf(buy, sell))
        assertEquals(MediaSignalSynthesizer.MediaSignalDirection.WAIT, result.direction)
        assertTrue(result.conflictingEvidence.isNotEmpty())
    }

    @Test
    fun `single actionable unit among three waits for majority agreement`() {
        val buy = MediaSignalSynthesizer.synthesizeUnit(
            listOf(assessment("UP", "2350.00", listOf(
                Triple("حمایت", "2338.00", 0.8), Triple("مقاومت", "2366.00", 0.7), Triple("مقاومت", "2380.00", 0.6)
            )))
        )
        val waiting = MediaSignalSynthesizer.synthesizeUnit(listOf(assessment("UNCLEAR", null)))
        val result = MediaSignalSynthesizer.aggregate(listOf(buy, waiting, waiting))
        assertEquals(MediaSignalSynthesizer.MediaSignalDirection.WAIT, result.direction)
        assertTrue(result.abstentionReasons.any { it.contains("فقط ۱ از ۳") })
    }

    @Test
    fun `two actionable buys with one waiting frame still conclude buy`() {
        val buy = MediaSignalSynthesizer.synthesizeUnit(
            listOf(assessment("UP", "2350.00", listOf(
                Triple("حمایت", "2338.00", 0.8), Triple("مقاومت", "2366.00", 0.7), Triple("مقاومت", "2380.00", 0.6)
            )))
        )
        val waiting = MediaSignalSynthesizer.synthesizeUnit(listOf(assessment("UNCLEAR", null)))
        val result = MediaSignalSynthesizer.aggregate(listOf(buy, buy, waiting))
        assertEquals(MediaSignalSynthesizer.MediaSignalDirection.BUY, result.direction)
        assertEquals(3, result.unitCount)
        assertEquals(2, result.actionableCount)
    }

    @Test
    fun `raised agreement floor from the self-improvement engine demands stronger agreement`() {
        val buy = MediaSignalSynthesizer.synthesizeUnit(
            listOf(assessment("UP", "2350.00", listOf(
                Triple("حمایت", "2338.00", 0.8), Triple("مقاومت", "2366.00", 0.7), Triple("مقاومت", "2380.00", 0.6)
            )))
        )
        val waiting = MediaSignalSynthesizer.synthesizeUnit(listOf(assessment("UNCLEAR", null)))
        // Default floor 0.5: two actionable of three conclude BUY.
        assertEquals(MediaSignalSynthesizer.MediaSignalDirection.BUY,
            MediaSignalSynthesizer.aggregate(listOf(buy, buy, waiting)).direction)
        // Floor 0.67 (weak-strategy lesson): ceil(3 × 0.67) = 3 — two actionable are no longer enough.
        assertEquals(MediaSignalSynthesizer.MediaSignalDirection.WAIT,
            MediaSignalSynthesizer.aggregate(listOf(buy, buy, waiting), 0.67).direction)
    }

    // ---------- validation invariants ----------

    @Test
    fun `validation catches a buy with stop above the reference`() {
        val broken = MediaSignalSynthesizer.MediaSignalResult(
            direction = MediaSignalSynthesizer.MediaSignalDirection.BUY,
            strategyLabel = "تست", referencePrice = 100.0, stopLoss = 101.0,
            takeProfit1 = 102.0, takeProfit2 = 103.0, riskRewardRatio = 2.0,
            levelsBasis = "تست", agreementSummary = "تست", evidence = listOf("تست"),
            conflictingEvidence = emptyList(), abstentionReasons = emptyList(),
            unitCount = 1, actionableCount = 1, disclaimer = MediaSignalSynthesizer.DISCLAIMER
        )
        assertTrue(broken.validationErrors().isNotEmpty())
    }

    @Test
    fun `validation requires abstention reasons for wait`() {
        val broken = MediaSignalSynthesizer.MediaSignalResult(
            direction = MediaSignalSynthesizer.MediaSignalDirection.WAIT,
            strategyLabel = "تست", referencePrice = null, stopLoss = null,
            takeProfit1 = null, takeProfit2 = null, riskRewardRatio = null,
            levelsBasis = "تست", agreementSummary = "تست", evidence = emptyList(),
            conflictingEvidence = emptyList(), abstentionReasons = emptyList(),
            unitCount = 1, actionableCount = 0, disclaimer = MediaSignalSynthesizer.DISCLAIMER
        )
        assertTrue(broken.validationErrors().any { it.contains("دلیل صرف‌نظر") })
    }
}

/** Builds the full-result contract from a unit and runs the real invariant checks. */
private fun unitValid(unit: MediaSignalSynthesizer.MediaSignalUnitResult): Boolean {
    val asResult = MediaSignalSynthesizer.MediaSignalResult(
        direction = unit.direction, strategyLabel = unit.strategyLabel,
        referencePrice = unit.referencePrice, stopLoss = unit.stopLoss,
        takeProfit1 = unit.takeProfit1, takeProfit2 = unit.takeProfit2,
        riskRewardRatio = unit.riskRewardRatio, levelsBasis = unit.levelsBasis,
        agreementSummary = "تست", evidence = unit.evidence,
        conflictingEvidence = unit.conflictingEvidence, abstentionReasons = unit.abstentionReasons,
        unitCount = 1, actionableCount = 1, disclaimer = MediaSignalSynthesizer.DISCLAIMER
    )
    return asResult.validationErrors().isEmpty()
}
