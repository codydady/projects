package com.sd.nithyadharma.cards

import android.os.SystemClock
import android.util.Log
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sd.nithyadharma.dao.TempleDao
import com.sd.nithyadharma.model.TempleItem
import com.sd.nithyadharma.util.FirebaseAppAnalytics
import com.sd.nithyadharma.util.QuizUtil
import com.sd.nithyadharma.util.TempleQuizQuestion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Use questionCount = 1 from the greeting ("Quiz of the day").
 * Use questionCount = 10 from the floating menu.
 * Pass the current card-slot color as containerColor.
 */
@Composable
fun QuizCardContent(
    templeDao: TempleDao,
    questionCount: Int = 10,
    textColor: Color,
    containerColor: Color,
    onDismiss: () -> Unit
) {
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf(false) }
    var reloadToken by remember { mutableIntStateOf(0) }

    var questions by remember { mutableStateOf<List<TempleQuizQuestion>>(emptyList()) }
    var questionIndex by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var selectedOption by remember { mutableIntStateOf(-1) }
    var roundFinished by remember { mutableStateOf(false) }

    // Fetch Room data off the UI thread, then build the question pool on a
    // background dispatcher. Both operations happen once per load/retry.
    LaunchedEffect(templeDao, reloadToken, questionCount) {
        isLoading = true
        loadError = false
        questions = emptyList()
        questionIndex = 0
        score = 0
        selectedOption = -1
        roundFinished = false

        try {
            val loadStart = SystemClock.elapsedRealtime()

            // The temple list is static for this app process, so read it only once.
            // Each quiz still gets a newly randomized question round.
            val loadedTemples = QuizTempleCache.get(templeDao)
            val afterLoad = SystemClock.elapsedRealtime()

            val generatedQuestions = withContext(Dispatchers.Default) {
                QuizUtil.generateRound(
                    loadedTemples,
                    questionCount.coerceAtLeast(1)
                )
            }
            val afterGeneration = SystemClock.elapsedRealtime()

            Log.d("TempleQuizTiming",
                "Cache: ${afterLoad - loadStart} ms, " +
                        "Generation: ${afterGeneration - afterLoad} ms, " +
                        "Total: ${afterGeneration - loadStart} ms"
            )
            questions = generatedQuestions
            isLoading = false
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            loadError = true
            isLoading = false
        }
    }


    Box {
        Column(
            modifier = Modifier.fillMaxWidth(), //.padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            when {
                isLoading -> Box(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }

                loadError -> {
                    Text("Unable to load temple data. Please try again.", fontSize = 13.sp)
                    OutlinedButton(onClick = { reloadToken++ }) { Text("Retry") }
                }

                questions.isEmpty() -> {
                    Text("Not enough distinct temple data to create a quiz yet.", fontSize = 13.sp)
                    OutlinedButton(onClick = { reloadToken++ }) { Text("Try again") }
                }

                roundFinished || questionIndex >= questions.size -> {
                    Text(
                        if (questionCount == 1) "Quiz of the day completed!" else "Round complete!",
                        style = MaterialTheme.typography.titleMedium,
                        color = textColor,
                        )
                    Text(
                        if (questionCount == 1) {
                            if (score == 10) "You got it right! +10 points" else "You scored $score / 10"
                        } else "$score / ${questions.size * 10} points",
                        style = MaterialTheme.typography.titleSmall,
                        color = textColor,
                        )
                    if (questionCount > 1) {
                        val ansStatus = "You answered ${score / 10} of ${questions.size} questions correctly."
                        Text(
                            ansStatus,
                            fontSize = 12.sp,
                            color = textColor,
                            )
                        FirebaseAppAnalytics.logCardLiked(
                            CardType.QUIZ.toString().lowercase(),
                            ansStatus
                        )
                    }
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = containerColor,
                            contentColor = textColor
                        )
                    ) {
                        Text("Close the Quiz", fontSize = 12.sp,
                            color = textColor,)
                    }
                }

                else -> {
                    Spacer(Modifier.height(5.dp))

                    val question = questions[questionIndex]
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Question ${questionIndex + 1}/${questions.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 12.sp,
                            color = textColor,
                            )
                        Text(
                            "Score: $score",
                            style = MaterialTheme.typography.labelMedium,
                            fontSize = 12.sp,
                            color = textColor
                            )
                    }

                    Spacer(Modifier.height(5.dp))

                    LinearProgressIndicator(
                        progress = (questionIndex + 1).toFloat() / questions.size,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(5.dp))

                    Text(question.prompt,  color = textColor,
                        style = MaterialTheme.typography.bodyMedium)


// Answer options are grouped separately so their spacing can be
// controlled without affecting the rest of the quiz.
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp) // GAP BETWEEN ANSWERS: increase to 2.dp or 3.dp if needed
                    ) {
                        question.options.forEachIndexed { index, option ->

                            val isSelected = selectedOption == index
                            val revealed = selectedOption >= 0

                            // ALPHA CONTROL:
                            val optionBackgroundAlpha = 0.22f

                            val optionBackgroundColor = androidx.compose.ui.graphics.lerp(
                                containerColor,
                                Color.White,
                                0.70f
                            ).copy(alpha = optionBackgroundAlpha)

                            // Revealed answers use solid colours, independent of the slot colour.
                            val answerColor = when {
                                revealed && option.isCorrect -> Color(0xFF6AA66D) // Correct: green
                                isSelected && !option.isCorrect -> Color(0xFFE57373) // Wrong: red
                                else -> optionBackgroundColor //Color.Transparent
                            }

                            Surface(
                                onClick = {
                                    if (selectedOption == -1) {
                                        selectedOption = index
                                        if (option.isCorrect) score += 10
                                    }
                                },
                                enabled = !revealed,
                                modifier = Modifier.fillMaxWidth()
                                    .defaultMinSize(minHeight = 52.dp),
                                shape = RoundedCornerShape(10.dp),
                                color = answerColor,
                                tonalElevation = 0.dp
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(
                                            horizontal = 11.dp,
                                            vertical = 2.dp // HEIGHT/PADDING INSIDE EACH ANSWER
                                        ),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        "${'A' + index}.",
                                        color = textColor,
                                        style = MaterialTheme.typography.bodyMedium
                                    )

                                    Spacer(Modifier.width(5.dp))

                                    Text(
                                        text = option.text,
                                        color = textColor,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }

                    if (selectedOption >= 0) {
                        val correct = question.options[selectedOption].isCorrect

                        val correctOption = question.options.indexOfFirst { it.isCorrect }
                            .let { ('A' + it).toString() }

                        Text(
                            if (correct) "Correct! +10 points"
                            else "Not quite. Correct answer: Option $correctOption",
                            style = MaterialTheme.typography.labelLarge,
                            fontSize = 12.sp,
                            color = textColor
                        )

                        TempleInfoPanel(question.temple, containerColor, textColor)

                        Button(
                            onClick = {
                                if (questionIndex == questions.lastIndex) {
                                    roundFinished = true
//                                    onDismiss()
                                } else {
                                    questionIndex++
                                    selectedOption = -1
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = containerColor,
                                contentColor = textColor
                            )
                        ) {
                            Text(
                                when {
//                                    questionIndex == questions.lastIndex && questionCount == 1 -> "Done"
                                    questionIndex == questions.lastIndex -> "See score"
                                    else -> "Next question"
                                }
                            )
                        }
                    }
                }
            }
        }

        if (
            !roundFinished && questionIndex < questions.size && selectedOption >= 0 &&
            questions[questionIndex].options.getOrNull(selectedOption)?.isCorrect == true
        ) {
            ConfettiBurst(
                trigger = questionIndex * 100 + selectedOption + 1,
                modifier = Modifier.matchParentSize()
            )
        }
    }

}

@Composable
private fun TempleInfoPanel(temple: TempleItem, containerColor: Color, textColor: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
//            .background(MaterialTheme.colorScheme.surfaceVariant)
//            .background(containerColor.copy(alpha = 0.99f))
            .padding(horizontal = 2.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        CompositionLocalProvider(LocalContentColor provides textColor) {
            Text("About this temple", fontSize = 11.sp,
                style = MaterialTheme.typography.labelLarge)

            temple.name.takeIf { it.isNotBlank() }?.let {
                Text("Name: $it", fontSize = 11.sp, lineHeight = 12.sp)
            }
            temple.deity.takeIf { it.isNotBlank() }?.let {
                Text("Deity: $it", fontSize = 11.sp, lineHeight = 12.sp)
            }
            val place = temple.place?.trim()?.takeIf { it.isNotBlank() }
            val town = temple.nearby_town?.trim()?.takeIf { it.isNotBlank() }

            when {
                place != null && town != null -> {
                    val location = if (similarNames(place, town)) {
                        place
                    } else {
                        "$place near $town"
                    }

                    Text("Place: $location", fontSize = 11.sp, lineHeight = 12.sp)
                }
            }
            temple.tags     // this replacin , with ', ' is to display tags in the same line as tags.
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it.isNotBlank() }
                ?.joinToString(", ")
                ?.takeIf { it.isNotBlank() }
                ?.let {
                    Text(
                        "Tags: $it",
                        fontSize = 11.sp,
                        lineHeight = 12.sp
                    )
                }
        }
    }
}

private fun similarNames(a: String, b: String): Boolean {
    val s1 = a.lowercase().filter { it.isLetterOrDigit() }
    val s2 = b.lowercase().filter { it.isLetterOrDigit() }

    if (s1 == s2) return true

    val distance = levenshteinDistance(s1, s2)
    val maxLength = maxOf(s1.length, s2.length)

    return maxLength > 0 && distance.toFloat() / maxLength <= 0.20f
}

private fun levenshteinDistance(a: String, b: String): Int {
    val dp = Array(a.length + 1) { IntArray(b.length + 1) }

    for (i in 0..a.length) dp[i][0] = i
    for (j in 0..b.length) dp[0][j] = j

    for (i in 1..a.length) {
        for (j in 1..b.length) {
            dp[i][j] = minOf(
                dp[i - 1][j] + 1,
                dp[i][j - 1] + 1,
                dp[i - 1][j - 1] +
                        if (a[i - 1] == b[j - 1]) 0 else 1
            )
        }
    }

    return dp[a.length][b.length]
}

@Composable
private fun ConfettiBurst(
    trigger: Int,
    modifier: Modifier = Modifier
) {
    val progress = remember { Animatable(0f) }
    val particles = remember(trigger) {
        List(60) {
            ConfettiParticle(
                driftX = Random.nextFloat() * 0.9f - 0.45f,
                speed = 0.82f + Random.nextFloat() * 0.42f,
                width = 5f + Random.nextFloat() * 6f,
                height = 8f + Random.nextFloat() * 8f,
                rotation = Random.nextFloat() * 360f,
                color = listOf(
                    Color(0xFF168447), Color(0xFFFFC857), Color(0xFFE76F51),
                    Color(0xFF3978D4), Color(0xFFB565A7), Color(0xFF00A6A6)
                ).random()
            )
        }
    }

    LaunchedEffect(trigger) {
        progress.snapTo(0f)
        progress.animateTo(1f, animationSpec = tween(durationMillis = 1700))
    }

    // This Canvas covers the entire card, not just a narrow strip at the top.
    Canvas(
        modifier = modifier.clip(RoundedCornerShape(18.dp))
    ) {
        val p = progress.value
        val originX = size.width * 0.5f
        val originY = size.height * 0.035f
        val burst = (p * 2.5f).coerceAtMost(1f)

        particles.forEach { particle ->
            val x = originX + particle.driftX * size.width * burst
            val y = originY + p * size.height * particle.speed

            rotate(particle.rotation + p * 540f, pivot = Offset(x, y)) {
                drawRect(
                    color = particle.color.copy(alpha = (1f - p * 0.28f).coerceIn(0f, 1f)),
                    topLeft = Offset(x, y),
                    size = Size(particle.width, particle.height)
                )
            }
        }
    }
}


/**
 * Keeps the static temple list in memory for the lifetime of the app process.
 * The question round itself is still regenerated each time the quiz is opened.
 *
 * If temple rows are ever modified while the app is running, call invalidate().
 */
private object QuizTempleCache {
    @Volatile
    private var cachedTemples: List<TempleItem>? = null

    private val mutex = Mutex()

    suspend fun get(templeDao: TempleDao): List<TempleItem> {
        cachedTemples?.let { return it }

        return mutex.withLock {
            cachedTemples?.let { return@withLock it }

            withContext(Dispatchers.IO) {
                templeDao.getQuizTemples().first()
            }.also { loaded ->
                cachedTemples = loaded
            }
        }
    }

//    fun invalidate() {
//        cachedTemples = null
//    }
}


private data class ConfettiParticle(
    val driftX: Float,
    val speed: Float,
    val width: Float,
    val height: Float,
    val rotation: Float,
    val color: Color
)
