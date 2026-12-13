package com.sd.nithyadharma.util

import android.os.SystemClock
import android.util.Log
import com.sd.nithyadharma.model.TempleItem

data class TempleQuizOption(val text: String, val isCorrect: Boolean)

data class TempleQuizQuestion(
    val prompt: String,
    val options: List<TempleQuizOption>,
    val explanation: String,
    val temple: TempleItem,
    val category: String
)

object QuizUtil {

    fun eligibleTemples(temples: List<TempleItem>): List<TempleItem> =
        temples.asSequence()
            .filter { !it.dm.isNullOrBlank() }
            .distinctBy { it.temple_id }
            .toList()

    fun generateRound(
        allTemples: List<TempleItem>,
        questionCount: Int = 10
    ): List<TempleQuizQuestion> {
        val temples = eligibleTemples(allTemples).shuffled()
        if (temples.size < 4) return emptyList()

        val deityValues = temples.mapNotNull { it.deity.clean() }
            .distinctBy { it.lowercase() }
        val placeValues = temples.mapNotNull { it.place.clean() }
            .distinctBy { it.lowercase() }

        val deityWrongOptions = mutableMapOf<String, List<String>>()
        val placeWrongOptions = mutableMapOf<String, List<String>>()

// Parse tags once for every temple.
        val tagsByTempleId = temples.associate {
            it.temple_id to it.tags.toTags()
        }

// Build a reverse index: tag -> temple labels carrying that tag.
        val labelsByTag = mutableMapOf<String, MutableSet<String>>()
        val allTempleLabels = temples
            .mapNotNull { temple ->
                templeLabel(temple).takeIf { it.isNotBlank() }
            }
            .distinctBy { it.lowercase() }

        temples.forEach { temple ->
            val label = templeLabel(temple)

            tagsByTempleId[temple.temple_id].orEmpty().forEach { tag ->
                labelsByTag
                    .getOrPut(tag.lowercase()) { mutableSetOf() }
                    .add(label)
            }
        }

        val tagWrongOptions = mutableMapOf<String, List<String>>()

        val pool = mutableListOf<TempleQuizQuestion>()

        pool += buildTownProximityQuestions(temples)
        val loopStart = SystemClock.elapsedRealtime()

        var tagGenerationNanos = 0L
        var tagCacheMisses = 0

        temples.forEach { temple ->
            val deity = temple.deity.clean()
            if (deity != null) {
                val wrong = deityWrongOptions.getOrPut(deity.lowercase()) {
                    randomWrongOptions(deityValues, deity)
                }
                buildDeityQuestion(temple, deity, wrong)?.let(pool::add)
            }

            val place = temple.place.clean()
            if (place != null) {
                val wrong = placeWrongOptions.getOrPut(place.lowercase()) {
                    randomWrongOptions(placeValues, place)
                }
                buildPlaceQuestion(temple, place, wrong)?.let(pool::add)
            }

            val tag = tagsByTempleId[temple.temple_id].orEmpty().randomOrNull()

            if (tag != null) {
                val tagKey = tag.lowercase()

                val wrong = tagWrongOptions.getOrPut(tagKey) {
                    val taggedLabels = labelsByTag[tagKey].orEmpty()

                    allTempleLabels
                        .filterNot { it in taggedLabels }
                        .shuffled()
                        .take(3)
                }

                buildTagQuestion(temple, tag, wrong)?.let(pool::add)
            }
        }
        Log.d(
            "QuizGeneration",
            "Tag generation: ${tagGenerationNanos / 1_000_000} ms, " +
                    "cache misses: $tagCacheMisses"
        )

        val loopEnd = SystemClock.elapsedRealtime()

        Log.d(
            "QuizGeneration",
            "Temple question loop: ${loopEnd - loopStart} ms"
        )

        pool += buildTownCountQuestions(temples)

        // Database-wide frequency questions. Each eligible temple record counts
        // once per value; a tag repeated within one row is counted only once.
        buildMostCommonQuestion(
            temples,
            "Which deity appears most often?",
            "Most common deity",
            "temple records"
        ) { listOfNotNull(it.deity.clean()) }?.let(pool::add)

        buildMostCommonQuestion(
            temples,
            "Which temple name occurs most often?",
            "Most common temple name",
            "temple records"
        ) { listOfNotNull(it.name.clean()) }?.let(pool::add)

        buildMostCommonQuestion(
            temples,
            "Which place has the most temples?",
            "Most common place",
            "temples"
        ) { listOfNotNull(it.place.clean()) }?.let(pool::add)

        buildMostCommonQuestion(
            temples,
            "Which tag occurs most often?",
            "Most common tag",
            "temple records"
        ) { tagsByTempleId[it.temple_id].orEmpty() }?.let(pool::add)

        // Repeated temple subjects are allowed; only the requested round size is limited.
//        return pool.shuffled().take(questionCount.coerceAtLeast(1))
        return selectBalancedQuestions(pool, questionCount)
    }

    private fun selectBalancedQuestions(
        pool: List<TempleQuizQuestion>,
        questionCount: Int
    ): List<TempleQuizQuestion> {

        val buckets = pool
            .groupBy { question ->
                when (question.category) {
                    "Deity", "Most common deity" -> "Deity"

                    "Location", "Most common place" -> "Location"

                    "Temple tags", "Most common tag" -> "Temple knowledge"

                    "Geography", "Town & distance" -> "Geography"

                    "Most common temple name" -> "Temple identification"

                    else -> question.category
                }
            }
            .mapValues { it.value.shuffled().toMutableList() }
            .toMutableMap()

        val selected = mutableListOf<TempleQuizQuestion>()
        val limit = questionCount.coerceAtLeast(1)

        while (selected.size < limit) {
            val availableBuckets = buckets
                .filterValues { it.isNotEmpty() }
                .keys
                .shuffled()

            if (availableBuckets.isEmpty()) break

            for (key in availableBuckets) {
                if (selected.size >= limit) break

                selected += buckets.getValue(key).removeAt(0)
            }
        }

        return selected.shuffled()
    }

    private fun randomWrongOptions(
        values: List<String>,
        answer: String
    ): List<String> {

        if (values.size < 4) return emptyList()

        val selected = linkedMapOf<String, String>()
        val answerKey = answer.lowercase()

        while (selected.size < 3) {
            val candidate = values.random()
            val key = candidate.lowercase()

            if (key != answerKey) {
                selected.putIfAbsent(key, candidate)
            }
        }

        return selected.values.toList()
    }

    private fun buildDeityQuestion(
        temple: TempleItem,
        answer: String,
        wrong: List<String>
    ): TempleQuizQuestion? {
        if (wrong.size != 3) return null
        return make(
            "Which deity is associated with ${templeLabel(temple)}?",
            answer,
            wrong,
            "${templeLabel(temple)} is associated with $answer.",
//            "${temple.name} is associated with $answer.",
            temple,
            "Deity"
        )
    }

    private fun buildPlaceQuestion(
        temple: TempleItem,
        answer: String,
        wrong: List<String>
    ): TempleQuizQuestion? {
        if (wrong.size != 3) return null
        return make(
            "In which place is ${temple.name} located?",
            answer,
            wrong,
            "${temple.name} is located at $answer.",
            temple,
            "Location"
        )
    }

    private fun buildTagQuestion(
        temple: TempleItem,
        tag: String,
        wrong: List<String>
    ): TempleQuizQuestion? {
//        val answer = temple.name.clean() ?: return null
        val answer = templeLabel(temple)
        if (wrong.size != 3) return null
        return make(
            "Which temple is associated with the tag \"$tag\"?",
            answer,
            wrong,
            "$answer has the tag \"$tag\" in your temple data.",
            temple,
            "Temple tags"
        )
    }

    /**
     * Builds a single-answer frequency question. Values are trimmed and grouped
     * case-insensitively. Tied leaders are skipped, as are categories without
     * three distinct distractors.
     */
    private fun buildMostCommonQuestion(
        temples: List<TempleItem>,
        prompt: String,
        category: String,
        explanationLabel: String,
        values: (TempleItem) -> List<String>
    ): TempleQuizQuestion? {
        val buckets = linkedMapOf<String, AggregateBucket>()

        temples.forEach { temple ->
            values(temple)
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinctBy { it.lowercase() }
                .forEach { value ->
                    val bucket = buckets.getOrPut(value.lowercase()) {
                        AggregateBucket(value)
                    }
                    bucket.rows += temple
                }
        }

        val ranked = buckets.values
            .map { AggregateCount(it.value, it.rows.size, it.rows) }
            .sortedWith(
                compareByDescending<AggregateCount> { it.count }
                    .thenBy { it.value.lowercase() }
            )

        val most = ranked.firstOrNull() ?: return null
        if (ranked.getOrNull(1)?.count == most.count) return null

        val wrong = ranked.drop(1).shuffled().take(3).map { it.value }
        if (wrong.size != 3) return null

        return make(
            prompt = prompt,
            answer = most.value,
            wrong = wrong,
            explanation = "\"${most.value}\" appears in ${most.count} $explanationLabel in your temple data.",
            temple = most.rows.first(),
            category = category
        )
    }

    // Uses nearby_town + distance: among temples assigned to a town, ask which
    // one is recorded as closest to that town. Choice labels include place.
    private fun buildTownProximityQuestions(
        temples: List<TempleItem>
    ): List<TempleQuizQuestion> {
        val result = mutableListOf<TempleQuizQuestion>()
        val groups = temples
            .filter { it.nearby_town.clean() != null && (it.distance ?: -1) >= 0 }
            .groupBy { it.nearby_town.clean()!! }

        groups.forEach { (town, entries) ->
            val ranked = entries.distinctBy { it.temple_id }
                .sortedBy { it.distance ?: Int.MAX_VALUE }

            if (ranked.size < 4) return@forEach
            if (ranked[1].distance == ranked[0].distance) return@forEach

            val nearest = ranked.first()
            val choices = listOf(nearest) + ranked.drop(1).shuffled().take(3)
            val labels = choices.map { templeLabel(it) }
            if (labels.distinctBy { it.lowercase() }.size != 4) return@forEach

            result += make(
                "Which of these temples is closest to $town?",
                templeLabel(nearest),
                labels.drop(1),
                "${templeLabel(nearest)} is recorded as closest, at ${nearest.distance} km from $town.",
                nearest,
                "Geography"
            )
        }
        return result
    }

    // Counts temple records with recorded distance <= radius from their nearby_town.
    // Only towns represented by qualifying records are counted; tied extremes skip.
    private fun buildTownCountQuestions(
        temples: List<TempleItem>
    ): List<TempleQuizQuestion> {
        val result = mutableListOf<TempleQuizQuestion>()

        listOf(5, 10, 25, 50, 100).forEach { radius ->
            val counts = temples.asSequence()
                .filter { temple -> temple.distance?.let { it in 0..radius } == true }
                .mapNotNull { temple ->
                    temple.nearby_town.clean()?.let { town -> town to temple }
                }
                .groupBy({ it.first }, { it.second })
                .mapValues { (_, rows) -> rows.distinctBy { it.temple_id } }

            if (counts.size < 4) return@forEach

            val ranked = counts.map { (town, rows) ->
                TownCount(town, rows.size, rows)
            }.sortedByDescending { it.count }

            val most = ranked.first()
            if (ranked.getOrNull(1)?.count != most.count) {
                val wrong = ranked.drop(1)
                    .map { it.town }
                    .distinctBy { it.lowercase() }
                    .shuffled()
                    .take(3)

                if (wrong.size == 3) {
                    result += make(
                        "According to your temple data, which town has the most temples within $radius km?",
                        most.town,
                        wrong,
                        "${most.town} has ${most.count} recorded temples within $radius km.",
                        most.rows.minBy { it.distance ?: Int.MAX_VALUE },
                        "Town & distance"
                    )
                }
            }

            val leastCount = ranked.last().count
            val leastMatches = ranked.filter { it.count == leastCount }
            if (leastMatches.size == 1) {
                val least = leastMatches.first()
                val wrong = ranked
                    .filterNot { it.town.equals(least.town, ignoreCase = true) }
                    .map { it.town }
                    .distinctBy { it.lowercase() }
                    .shuffled()
                    .take(3)

                if (wrong.size == 3) {
                    result += make(
                        "According to your temple data, which town has the fewest temples within $radius km?",
                        least.town,
                        wrong,
                        "${least.town} has ${least.count} recorded temples within $radius km.",
                        least.rows.minBy { it.distance ?: Int.MAX_VALUE },
                        "Town & distance"
                    )
                }
            }
        }
        return result
    }

    private data class AggregateBucket(
        val value: String,
        val rows: MutableList<TempleItem> = mutableListOf()
    )

    private data class AggregateCount(
        val value: String,
        val count: Int,
        val rows: List<TempleItem>
    )

    private data class TownCount(
        val town: String,
        val count: Int,
        val rows: List<TempleItem>
    )

    private fun make(
        prompt: String,
        answer: String,
        wrong: List<String>,
        explanation: String,
        temple: TempleItem,
        category: String
    ): TempleQuizQuestion {
        val cleanAnswer = answer.trim()
        val cleanWrong = wrong.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals(cleanAnswer, ignoreCase = true) }
            .distinctBy { it.lowercase() }
            .take(3)
            .map { TempleQuizOption(it, false) }
            .toList()

        val options = (cleanWrong + TempleQuizOption(cleanAnswer, true)).shuffled()
        return TempleQuizQuestion(prompt, options, explanation, temple, category)
    }

    private fun templeLabel(temple: TempleItem): String {
        val name = temple.name.trim()
        val place = temple.place.clean()
        return if (place == null) name else "$name, $place"
    }

    private fun String?.toTags(): List<String> = orEmpty()
        .split(',')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }

    private fun String?.clean(): String? = this
        ?.trim()
        ?.takeIf { it.isNotEmpty() }
}
