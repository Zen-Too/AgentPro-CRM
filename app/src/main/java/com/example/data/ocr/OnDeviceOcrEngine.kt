package com.example.data.ocr

import android.graphics.Bitmap
import com.example.data.model.PremiumFrequency
import com.example.data.util.Formatters
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.tasks.await

data class OcrExtractedDraft(
    val rawTextPreview: String = "",
    val customerName: String = "",
    val policyNumber: String = "",
    val planName: String = "",
    val planNumber: String = "",
    val sumAssured: String = "",
    val premiumAmount: String = "",
    val frequency: PremiumFrequency = PremiumFrequency.UNKNOWN,
    val commencementDate: String = "",
    val nextDueDate: String = "",
    val maturityDate: String = "",
    val policyTermYears: String = "",
    val premiumPayingTermYears: String = "",
    val nomineeName: String = "",
    val nomineeRelation: String = "",
    val uncertainFields: List<String> = emptyList(),
)

/**
 * Pure on-device OCR using Google ML Kit Text Recognition (Latin script).
 * Document pixels never leave the device.
 */
class OnDeviceOcrEngine {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun extractFromBitmap(bitmap: Bitmap): OcrExtractedDraft {
        val image = InputImage.fromBitmap(bitmap, 0)
        val result = recognizer.process(image).await()
        val rawText = result.text.trim()
        return parsePolicyText(rawText)
    }

    fun parsePolicyText(rawText: String): OcrExtractedDraft {
        if (rawText.isBlank()) {
            return OcrExtractedDraft(
                rawTextPreview = "",
                uncertainFields = listOf(
                    "customerName", "policyNumber", "planName",
                    "sumAssured", "premiumAmount", "nextDueDate", "frequency"
                )
            )
        }

        val normalized = rawText.replace("\r", "\n")

        val policyNumber = findFirstMatch(
            normalized,
            listOf(
                Regex("(?i)(?:policy\\s*(?:no|number|#)[\\s.:\\-]*)([A-Z0-9\\-/]{6,20})"),
                Regex("\\b([0-9]{9})\\b"),
            )
        )

        val planNumber = findFirstMatch(
            normalized,
            listOf(
                Regex("(?i)(?:plan\\s*(?:no|code|number)?[\\s.:\\-]*)([0-9]{3})"),
                Regex("(?i)(?:table\\s*(?:no)?[\\s.:\\-]*)([0-9]{3})"),
            )
        )

        val planName = findFirstMatch(
            normalized,
            listOf(
                Regex("(?i)(?:plan\\s*name|name\\s*of\\s*plan)[ \\t.:\\-]*([A-Za-z0-9 '&\\-]{3,60})"),
                Regex("(?i)(Jeevan[ \\t]+[A-Za-z]{3,20}|New[ \\t]+Endowment|Bima[ \\t]+[A-Za-z]{3,20}|Aadhaar[ \\t]+[A-Za-z]{3,20})"),
            )
        ).trimEnd()

        val customerName = findFirstMatch(
            normalized,
            listOf(
                Regex("(?i)(?:life\\s*assured|proposer|policy\\s*holder|name\\s*of\\s*assured)[ \\t.:\\-]*(?:(?:Mrs|Shri|Smt|Ms|Mr)\\.?[ \\t]+)?([A-Za-z][A-Za-z .]{2,50})"),
            )
        ).lineSequence().firstOrNull()?.trim().orEmpty()

        val sumAssuredRaw = findFirstMatch(
            normalized,
            listOf(
                Regex("(?i)(?:sum\\s*assured|basic\\s*sum\\s*assured)[\\s.:\\-₹Rs.]*([0-9,]{4,14})"),
            )
        ).replace(",", "").filter { it.isDigit() }

        val premiumRaw = findFirstMatch(
            normalized,
            listOf(
                Regex("(?i)(?:instalment\\s*premium|installment\\s*premium|premium\\s*amount|total\\s*premium|modal\\s*premium)[\\s.:\\-₹Rs.]*([0-9,]+(?:\\.[0-9]{1,2})?)"),
            )
        ).replace(",", "").substringBefore(".").filter { it.isDigit() }

        val frequency = detectFrequency(normalized)

        val commencementDate = normalizeDate(
            findFirstMatch(
                normalized,
                listOf(
                    Regex("(?i)(?:date\\s*of\\s*commencement|d\\.o\\.c\\.?|doc|commencement\\s*date)[\\s.:\\-]*([0-9]{1,2}[/\\-.][0-9]{1,2}[/\\-.][0-9]{2,4}|[0-9]{4}-[0-9]{2}-[0-9]{2})"),
                )
            )
        )

        val nextDueDate = normalizeDate(
            findFirstMatch(
                normalized,
                listOf(
                    Regex("(?i)(?:next\\s*(?:premium\\s*)?due|due\\s*date|fup|first\\s*unpaid)[\\s.:\\-]*([0-9]{1,2}[/\\-.][0-9]{1,2}[/\\-.][0-9]{2,4}|[0-9]{4}-[0-9]{2}-[0-9]{2})"),
                )
            )
        )

        val maturityDate = normalizeDate(
            findFirstMatch(
                normalized,
                listOf(
                    Regex("(?i)(?:maturity\\s*date|date\\s*of\\s*maturity)[\\s.:\\-]*([0-9]{1,2}[/\\-.][0-9]{1,2}[/\\-.][0-9]{2,4}|[0-9]{4}-[0-9]{2}-[0-9]{2})"),
                )
            )
        )

        val term = findFirstMatch(
            normalized,
            listOf(
                Regex("(?i)(?:policy\\s*term|term)[\\s.:\\-]*([0-9]{1,2})\\s*(?:yrs?|years?)?"),
            )
        )

        val ppt = findFirstMatch(
            normalized,
            listOf(
                Regex("(?i)(?:premium\\s*paying\\s*term|ppt)[\\s.:\\-]*([0-9]{1,2})\\s*(?:yrs?|years?)?"),
            )
        )

        val nominee = findFirstMatch(
            normalized,
            listOf(
                Regex("(?i)(?:nominee(?:\\s*name)?)[ \\t.:\\-]*(?:(?:Mrs|Shri|Smt|Ms|Mr)\\.?[ \\t]+)?([A-Za-z][A-Za-z .]{2,45})"),
            )
        ).lineSequence().firstOrNull()?.trim().orEmpty()

        val uncertain = buildList {
            if (customerName.isBlank()) add("customerName")
            if (policyNumber.length < 6) add("policyNumber")
            if (planName.isBlank()) add("planName")
            if (sumAssuredRaw.isBlank()) add("sumAssured")
            if (premiumRaw.isBlank()) add("premiumAmount")
            if (frequency == PremiumFrequency.UNKNOWN) add("frequency")
            if (nextDueDate.isBlank()) add("nextDueDate")
            if (commencementDate.isBlank()) add("commencementDate")
            if (maturityDate.isBlank()) add("maturityDate")
            if (term.isBlank()) add("policyTermYears")
            if (ppt.isBlank()) add("premiumPayingTermYears")
            if (nominee.isBlank()) add("nomineeName")
        }

        return OcrExtractedDraft(
            rawTextPreview = rawText.take(1800),
            customerName = customerName,
            policyNumber = policyNumber,
            planName = planName,
            planNumber = planNumber,
            sumAssured = sumAssuredRaw,
            premiumAmount = premiumRaw,
            frequency = frequency,
            commencementDate = commencementDate,
            nextDueDate = nextDueDate,
            maturityDate = maturityDate,
            policyTermYears = term,
            premiumPayingTermYears = ppt,
            nomineeName = nominee,
            uncertainFields = uncertain,
        )
    }

    private fun findFirstMatch(text: String, patterns: List<Regex>): String {
        for (pattern in patterns) {
            val match = pattern.find(text)
            val group = match?.groupValues?.getOrNull(1)?.trim()
            if (!group.isNullOrBlank()) return group
        }
        return ""
    }

    private fun detectFrequency(text: String): PremiumFrequency {
        return when {
            Regex("(?i)half[\\s\\-]*yearly|semi[\\s\\-]*annual").containsMatchIn(text) -> PremiumFrequency.HALF_YEARLY
            Regex("(?i)\\bquarterly\\b|\\bqly\\b").containsMatchIn(text) -> PremiumFrequency.QUARTERLY
            Regex("(?i)\\bmonthly\\b|\\bmly\\b|\\bnach\\b").containsMatchIn(text) -> PremiumFrequency.MONTHLY
            Regex("(?i)\\bsingle\\s*premium\\b").containsMatchIn(text) -> PremiumFrequency.SINGLE
            Regex("(?i)\\byearly\\b|\\bannual\\b|\\byly\\b").containsMatchIn(text) -> PremiumFrequency.YEARLY
            else -> PremiumFrequency.UNKNOWN
        }
    }

    private fun normalizeDate(raw: String): String {
        if (raw.isBlank()) return ""
        val cleaned = raw.trim()
        Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").find(cleaned)?.let {
            return if (Formatters.isValidIsoDate(cleaned)) cleaned else ""
        }
        val parts = cleaned.split("/", "-", ".")
        if (parts.size == 3) {
            val d = parts[0].toIntOrNull() ?: return ""
            val m = parts[1].toIntOrNull() ?: return ""
            var y = parts[2].toIntOrNull() ?: return ""
            if (y < 100) y += if (y >= 50) 1900 else 2000
            if (y in 1950..2120) {
                val candidate = "%04d-%02d-%02d".format(y, m, d)
                return if (Formatters.isValidIsoDate(candidate)) candidate else ""
            }
        }
        return ""
    }
}
