package com.example.data.model

import com.example.data.local.MemoryFactEntity

enum class MemoryDeckType(
    val id: String,
    val label: String,
    val shortLabel: String,
    val subtitle: String
) {
    SQUARES("SQUARES", "Squares", "x²", "1² to 30² instant recall"),
    CUBES("CUBES", "Cubes", "x³", "1³ to 20³ exam staples"),
    TABLES("TABLES", "Tables", "×", "Individual tables 2–25 & custom practice"),
    FRACTIONS("FRACTIONS", "Fractions ↔ %", "%", "Competitive DI conversion table"),
    POWERS2("POWERS2", "Powers of 2", "2ⁿ", "2¹ to 2¹² computer & exam powers")
}

enum class TableTierGroup(
    val label: String,
    val rangeLabel: String,
    val bases: List<Int>
) {
    CORE("Core", "2–11", (2..11).toList()),
    EXAM("Exam", "12–19", (12..19).toList()),
    PRO("Pro", "20–25", (20..25).toList())
}

enum class FactMasteryTier {
    UNSEEN,
    NEEDS_WORK,
    HESITANT,
    INSTANT
}

data class MemoryFactItem(
    val key: String,
    val deck: MemoryDeckType,
    val gridLabel: String,
    val prompt: String,
    val answerDisplay: String,
    val numericAnswer: Int? = null, // Non-null -> numpad entry; null -> 4-choice MCQ (e.g. 16.67%)
    val distractors: List<String> = emptyList(),
    val memoryCue: String = ""
)

object MemoryCatalog {

    val allTableBases: List<Int> = (2..25).toList()
    val fullTableMultipliers: List<Int> = (1..10).toList()
    val coreTableMultipliers: List<Int> = (2..9).toList()

    val squaresFacts: List<MemoryFactItem> = (1..30).map { n ->
        val sq = n * n
        val cue = when {
            n % 10 == 5 -> "Ends in 5: ${n / 10}×${n / 10 + 1} then 25"
            n in 11..19 -> "Anchor: ${n}² = ${(n - 10) * 20 + 100} + ${(n - 10) * (n - 10)}"
            n in 21..29 -> "Base 25: ${(n - 25)} from 25 → ${(25 + (n - 25)) * 20}..."
            else -> "Direct muscle memory: $n × $n = $sq"
        }
        MemoryFactItem(
            key = "sq_$n",
            deck = MemoryDeckType.SQUARES,
            gridLabel = "${n}²",
            prompt = "${n}²",
            answerDisplay = "$sq",
            numericAnswer = sq,
            memoryCue = if (n in 21..29) {
                "Symmetric around 25: ${n}² = $sq"
            } else cue
        )
    }

    val cubesFacts: List<MemoryFactItem> = (1..20).map { n ->
        val cb = n * n * n
        MemoryFactItem(
            key = "cb_$n",
            deck = MemoryDeckType.CUBES,
            gridLabel = "${n}³",
            prompt = "${n}³",
            answerDisplay = "$cb",
            numericAnswer = cb,
            memoryCue = "${n}² × $n = ${n * n} × $n = $cb"
        )
    }

    private fun buildTableFact(base: Int, mult: Int): MemoryFactItem {
        val prod = base * mult
        val cue = when {
            mult == 1 -> "Identity: any number × 1 stays itself"
            mult == 2 -> "Double $base = $prod"
            mult == 5 -> "Half of ${base * 10} = $prod"
            mult == 9 -> "${base}×10 − $base = ${base * 10} − $base = $prod"
            mult == 10 -> "Append 0: ${base}0"
            base >= 11 -> {
                val tens = (base / 10) * 10
                val ones = base % 10
                if (ones == 0) "${base / 10}×$mult then ×10 = $prod"
                else "$tens×$mult + $ones×$mult = ${tens * mult} + ${ones * mult}"
            }
            else -> "$base×${mult - 1} + $base = ${base * (mult - 1)} + $base"
        }
        return MemoryFactItem(
            key = "tbl_${base}_$mult",
            deck = MemoryDeckType.TABLES,
            gridLabel = "${base}×$mult",
            prompt = "$base × $mult",
            answerDisplay = "$prod",
            numericAnswer = prod,
            memoryCue = cue
        )
    }

    private val tableFactsByBase: Map<Int, List<MemoryFactItem>> = allTableBases.associateWith { base ->
        fullTableMultipliers.map { mult -> buildTableFact(base, mult) }
    }

    /**
     * Returns sorted facts for a single multiplication table (2..25).
     * @param includeTrivial true returns ×1..×10 (ideal for glancing & learning);
     *                       false returns ×2..×9 (core speed-recall facts).
     */
    fun factsForTable(base: Int, includeTrivial: Boolean = true): List<MemoryFactItem> {
        val full = tableFactsByBase[base] ?: fullTableMultipliers.map { buildTableFact(base, it) }
        return if (includeTrivial) full else full.filter { item ->
            val mult = item.key.substringAfterLast('_').toIntOrNull() ?: 0
            mult in 2..9
        }
    }

    // High-yield exam tables set (12..25 × 2..9) used for overall deck mastery & mixed warmups
    val tablesFacts: List<MemoryFactItem> = (12..25).flatMap { base ->
        factsForTable(base, includeTrivial = false)
    }

    val fractionsFacts: List<MemoryFactItem> = listOf(
        frac("1_2", "1/2", "50%", listOf("25%", "40%", "60%"), "Half = 50%"),
        frac("1_3", "1/3", "33.33%", listOf("30%", "36.67%", "16.67%"), "100 ÷ 3 = 33.33%"),
        frac("2_3", "2/3", "66.67%", listOf("62.5%", "60%", "75%"), "Double of 33.33%"),
        frac("1_4", "1/4", "25%", listOf("20%", "24%", "12.5%"), "Quarter = 25%"),
        frac("3_4", "3/4", "75%", listOf("72.5%", "80%", "66.67%"), "3 × 25% = 75%"),
        frac("1_5", "1/5", "20%", listOf("25%", "15%", "16.67%"), "100 ÷ 5 = 20%"),
        frac("2_5", "2/5", "40%", listOf("45%", "35%", "37.5%"), "2 × 20% = 40%"),
        frac("3_5", "3/5", "60%", listOf("62.5%", "55%", "66.67%"), "3 × 20% = 60%"),
        frac("4_5", "4/5", "80%", listOf("83.33%", "75%", "85%"), "4 × 20% = 80%"),
        frac("1_6", "1/6", "16.67%", listOf("14.28%", "12.5%", "18.33%"), "Half of 1/3 (33.33%)"),
        frac("5_6", "5/6", "83.33%", listOf("87.5%", "80%", "85.7%"), "100% − 16.67% = 83.33%"),
        frac("1_7", "1/7", "14.28%", listOf("12.5%", "16.67%", "11.11%"), "Anchor: 14.28% (7 × 14 ≈ 98)"),
        frac("2_7", "2/7", "28.57%", listOf("25%", "33.33%", "22.22%"), "Double of 14.28%"),
        frac("3_7", "3/7", "42.85%", listOf("37.5%", "44.44%", "45%"), "3 × 14.28% ≈ 42.85%"),
        frac("1_8", "1/8", "12.5%", listOf("14.28%", "11.11%", "16.67%"), "Half of 25% = 12.5%"),
        frac("3_8", "3/8", "37.5%", listOf("33.33%", "42.85%", "35%"), "3 × 12.5% = 37.5%"),
        frac("5_8", "5/8", "62.5%", listOf("66.67%", "60%", "57.5%"), "5 × 12.5% = 62.5%"),
        frac("7_8", "7/8", "87.5%", listOf("83.33%", "85%", "91.67%"), "100% − 12.5% = 87.5%"),
        frac("1_9", "1/9", "11.11%", listOf("9.09%", "12.5%", "10%"), "1/9 is all 1s: 11.11%"),
        frac("1_11", "1/11", "9.09%", listOf("11.11%", "8.33%", "9.5%"), "1/11 is 09 repeating: 9.09%"),
        frac("1_12", "1/12", "8.33%", listOf("9.09%", "6.67%", "7.5%"), "Half of 1/6 (16.67%)"),
        frac("1_15", "1/15", "6.67%", listOf("6.25%", "7.14%", "8.33%"), "1/3 of 20% = 6.67%"),
        frac("1_16", "1/16", "6.25%", listOf("6.67%", "5.5%", "8.33%"), "Half of 12.5% = 6.25%"),
        frac("1_20", "1/20", "5%", listOf("4%", "6.25%", "8%"), "100 ÷ 20 = 5%")
    )

    val powers2Facts: List<MemoryFactItem> = (1..12).map { p ->
        val value = 1 shl p
        MemoryFactItem(
            key = "pow2_$p",
            deck = MemoryDeckType.POWERS2,
            gridLabel = "2^$p",
            prompt = "2^$p",
            answerDisplay = "$value",
            numericAnswer = value,
            memoryCue = if (p == 10) "Classic anchor: 2¹⁰ = 1024 (1 KB)" else "Double of 2^${p - 1} (${value / 2})"
        )
    }

    val allFacts: List<MemoryFactItem> = squaresFacts + cubesFacts + tablesFacts + fractionsFacts + powers2Facts

    fun factsForDeck(deck: MemoryDeckType): List<MemoryFactItem> = when (deck) {
        MemoryDeckType.SQUARES -> squaresFacts
        MemoryDeckType.CUBES -> cubesFacts
        MemoryDeckType.TABLES -> tablesFacts
        MemoryDeckType.FRACTIONS -> fractionsFacts
        MemoryDeckType.POWERS2 -> powers2Facts
    }

    fun classifyMastery(record: MemoryFactEntity?): FactMasteryTier {
        if (record == null || record.attempts == 0) return FactMasteryTier.UNSEEN
        val acc = record.correct.toDouble() / record.attempts.coerceAtLeast(1)
        return when {
            record.streak == 0 || acc < 0.65 -> FactMasteryTier.NEEDS_WORK
            record.streak >= 2 && record.avgResponseMs in 1L..1750L -> FactMasteryTier.INSTANT
            else -> FactMasteryTier.HESITANT
        }
    }

    /**
     * Spaced-repetition queue builder: prioritizes missed/needs-work, overdue reviews,
     * hesitant facts, and fresh unseen facts (in natural progression order).
     */
    fun buildDrillQueue(
        deck: MemoryDeckType?,
        progressMap: Map<String, MemoryFactEntity>,
        count: Int = 12,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MemoryFactItem> {
        val pool = if (deck != null) factsForDeck(deck) else (squaresFacts + cubesFacts + powers2Facts + tablesFacts.take(30))
        return prioritizePool(pool, progressMap, count, ordered = false, nowMillis = nowMillis)
    }

    /**
     * Custom multiplication table drill builder for one or multiple user-selected tables.
     * Supports sequential ascending order (great for first-time memorization) or spaced-repetition shuffle.
     */
    fun buildCustomTablesDrillQueue(
        selectedBases: Set<Int>,
        progressMap: Map<String, MemoryFactEntity>,
        count: Int = 12,
        ordered: Boolean = false,
        includeTrivialEnds: Boolean = false,
        nowMillis: Long = System.currentTimeMillis()
    ): List<MemoryFactItem> {
        val sortedBases = selectedBases.filter { it in 2..25 }.sorted()
        if (sortedBases.isEmpty()) return emptyList()
        val pool = sortedBases.flatMap { base -> factsForTable(base, includeTrivial = includeTrivialEnds) }
        val limit = if (count <= 0) pool.size else count.coerceAtMost(pool.size)
        return prioritizePool(pool, progressMap, limit, ordered = ordered, nowMillis = nowMillis)
    }

    private fun prioritizePool(
        pool: List<MemoryFactItem>,
        progressMap: Map<String, MemoryFactEntity>,
        count: Int,
        ordered: Boolean,
        nowMillis: Long
    ): List<MemoryFactItem> {
        if (pool.isEmpty()) return emptyList()
        val limit = count.coerceIn(1, pool.size)
        if (ordered) {
            return pool.take(limit)
        }
        val scored = pool.mapIndexed { idx, item ->
            val rec = progressMap[item.key]
            val priority = when {
                rec != null && rec.streak == 0 -> 0 // Just missed — drill first
                rec != null && rec.nextReviewAtMillis <= nowMillis -> 1 // Overdue spaced review
                rec != null && classifyMastery(rec) == FactMasteryTier.HESITANT -> 2 // Hesitant
                rec == null -> 3 // New fact in natural order
                else -> 4 // Already instant — light refresh
            }
            Triple(priority, idx, item)
        }
        return scored
            .sortedWith(compareBy<Triple<Int, Int, MemoryFactItem>> { it.first }.thenBy { it.second })
            .take(limit)
            .map { it.third }
            .shuffled()
    }

    private fun frac(
        keySuffix: String,
        label: String,
        answer: String,
        distractors: List<String>,
        cue: String
    ): MemoryFactItem = MemoryFactItem(
        key = "frac_$keySuffix",
        deck = MemoryDeckType.FRACTIONS,
        gridLabel = label,
        prompt = "$label = ?%",
        answerDisplay = answer,
        numericAnswer = null,
        distractors = distractors,
        memoryCue = cue
    )
}
