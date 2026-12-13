package com.sd.nithyadharma.cards

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sd.nithyadharma.model.NDLanguage
import com.sd.nithyadharma.util.LocalAppLanguage
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

@Composable
fun PanchangamNotificationCardContent(
    paramsMap: Map<String, JsonElement>,
    textColor: Color,
    icon: ImageVector = Icons.Outlined.Notifications
) {
    val currentLang = LocalAppLanguage.current

    val title = paramsMap["title"]?.jsonPrimitive?.contentOrNull ?: "Notification"
    val untilTime = paramsMap["untilTime"]?.jsonPrimitive?.contentOrNull
    val score = paramsMap["score"]?.jsonPrimitive?.intOrNull ?: 0

    val scoreInfo = getScoreLabelColor(score, currentLang)

    val rawMessage = paramsMap["message"]?.jsonPrimitive?.contentOrNull ?: ""

    val displayMessage = if (rawMessage.contains("|")) {
        val (oldKey, newKey) = rawMessage.split("|")
        val oldText = LocaleManager.getString(oldKey.trim(), currentLang)
        val newText = LocaleManager.getString(newKey.trim(), currentLang)
        "$oldText  →  $newText"
    } else {
        LocaleManager.getString(rawMessage.trim(), currentLang)
    }

    // ---------------------------------------------------------
    // OUTER COLUMN:
    //   Row 1 = Full-width title
    //   Row 2 = Message/Until (left) + Score (right)
    // ---------------------------------------------------------
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 12.dp,
                end = 12.dp,
                top = 8.dp,
                bottom = 8.dp
            )
    ) {
        // ---------------------------------------------------------
        // ROW 1: Full-width title row
        // ---------------------------------------------------------
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .background(
                        color = textColor.copy(alpha = 0.12f),
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = textColor,
                    modifier = Modifier.size(16.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = LocaleManager.getString(title, currentLang),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = textColor.copy(alpha = 0.8f),
//                    fontSize = 15.sp
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        // ---------------------------------------------------------
        // ROW 2: Message + Until Time (left) | Score Canvas (right)
        // ---------------------------------------------------------
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {

            // Left column: message + until time
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.Start
            ) {
                // Message
                Text(
                    text = displayMessage,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = textColor.copy(alpha = 0.9f),
                        lineHeight = 18.sp,
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Until time
                if (!untilTime.isNullOrBlank()) {
                    Text(
                        text = LocaleManager.getString("str_score_valid_until", currentLang, untilTime),
                        style = MaterialTheme.typography.labelSmall.copy(
                            color = textColor.copy(alpha = 0.7f),
//                            fontSize = 12.sp
                        )
                    )
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            // Right: score canvas
            Box(
                modifier = Modifier
                    .size(80.dp)
                    .padding(2.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(2.dp)
                ) {
                    val strokeWidth = 6.dp.toPx()
                    val radius = (size.minDimension - strokeWidth) / 2f

                    drawArc(
                        color = scoreInfo.color,
                        startAngle = -90f,
                        sweepAngle = (score / 100f) * 360f,
                        useCenter = false,
                        topLeft = Offset(
                            strokeWidth / 2,
                            strokeWidth / 2
                        ),
                        size = Size(
                            radius * 2,
                            radius * 2
                        ),
                        style = Stroke(
                            strokeWidth,
                            cap = StrokeCap.Round
                        )
                    )
                }

                Text(
                    text = score.toString(),
                    fontWeight = FontWeight.Bold,
                    color = scoreInfo.color,
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }
    }

    // new changes
//    Column(
//        modifier = Modifier
//            .fillMaxWidth()
//            .padding(horizontal = 14.dp, vertical = 10.dp)
//    ) {
//        // Row 1: Column 1 = Title + untilTime | Column 2 = Score arc
//        Row(
//            modifier = Modifier.fillMaxWidth(),
//            verticalAlignment = Alignment.CenterVertically
//        ) {
//            Column(
//                modifier = Modifier
//                    .weight(1f)
//                    .padding(end = 10.dp),
//                verticalArrangement = Arrangement.spacedBy(6.dp)
//            ) {
//                Row(
//                    verticalAlignment = Alignment.CenterVertically,
//                    horizontalArrangement = Arrangement.spacedBy(9.dp)
//                ) {
//                    Box(
//                        modifier = Modifier
//                            .size(30.dp)
//                            .background(
//                                textColor.copy(alpha = 0.10f),
//                                CircleShape
//                            ),
//                        contentAlignment = Alignment.Center
//                    ) {
//                        Icon(
//                            imageVector = icon,
//                            contentDescription = null,
//                            tint = textColor,
//                            modifier = Modifier.size(17.dp)
//                        )
//                    }
//
//                    Text(
//                        text = LocaleManager.getString(title, currentLang),
//                        style = MaterialTheme.typography.titleMedium.copy(
//                            fontWeight = FontWeight.Bold,
//                            color = textColor.copy(alpha = 0.85f)
//                        )
//                    )
//                }
//
//                Spacer(modifier = Modifier.height(10.dp))
//
//                // Row 2: Transition message
//                Text(
//                    text = displayMessage,
//                    modifier = Modifier.fillMaxWidth(),
//                    style = MaterialTheme.typography.bodyMedium.copy(
//                        color = textColor.copy(alpha = 0.9f),
//                        lineHeight = 20.sp,
//                        fontWeight = FontWeight.Medium
//                    )
//                )
//                Spacer(modifier = Modifier.height(10.dp))
//
//                if (!untilTime.isNullOrBlank()) {
//                    Row(
//                        verticalAlignment = Alignment.CenterVertically,
//                        horizontalArrangement = Arrangement.spacedBy(4.dp),
//                        modifier = Modifier.padding(start = 39.dp)
//                    ) {
//                        Icon(
//                            imageVector = Icons.Outlined.AccessTime,
//                            contentDescription = null,
//                            tint = scoreInfo.color,
//                            modifier = Modifier.size(13.dp)
//                        )
//
//                        Text(
//                            text = LocaleManager.getString("str_score_valid_until", currentLang,untilTime),
//                            color = textColor.copy(alpha = 0.72f),
//                            fontSize = 11.sp
//                        )
//
//                        Text(
//                            text = untilTime,
//                            color = scoreInfo.color,
//                            fontSize = 11.sp,
//                            fontWeight = FontWeight.SemiBold
//                        )
//
//                        Text(
//                            text = "→",
//                            color = scoreInfo.color,
//                            fontSize = 13.sp,
//                            fontWeight = FontWeight.Bold
//                        )
//                    }
//                }
//            }
//
//            // Column 2: Score arc with label
//            Column(
//                horizontalAlignment = Alignment.CenterHorizontally
//            ) {
//                Box(
//                    modifier = Modifier.size(76.dp),
//                    contentAlignment = Alignment.Center
//                ) {
//                    Canvas(
//                        modifier = Modifier.fillMaxSize()
//                    ) {
//                        val strokeWidth = 6.dp.toPx()
//                        val diameter = size.minDimension - strokeWidth
//                        val topLeft = Offset(
//                            (size.width - diameter) / 2,
//                            (size.height - diameter) / 2
//                        )
//
//                        drawArc(
//                            color = scoreInfo.color.copy(alpha = 0.15f),
//                            startAngle = 0f,
//                            sweepAngle = 360f,
//                            useCenter = false,
//                            topLeft = topLeft,
//                            size = Size(diameter, diameter),
//                            style = Stroke(strokeWidth)
//                        )
//
//                        drawArc(
//                            color = scoreInfo.color,
//                            startAngle = -90f,
//                            sweepAngle = (score.coerceIn(0, 100) / 100f) * 360f,
//                            useCenter = false,
//                            topLeft = topLeft,
//                            size = Size(diameter, diameter),
//                            style = Stroke(
//                                strokeWidth,
//                                cap = StrokeCap.Round
//                            )
//                        )
//                    }
//
//                    Text(
//                        text = score.toString(),
//                        fontWeight = FontWeight.Bold,
//                        color = scoreInfo.color,
//                        style = MaterialTheme.typography.titleLarge
//                    )
//                }
//
//                Text(
//                    text = scoreInfo.label,
//                    color = scoreInfo.color,
//                    style = MaterialTheme.typography.labelMedium.copy(
//                        fontWeight = FontWeight.Bold
//                    )
//                )
//            }
//        }
//    }
}

// aint the right place but as a small scope helper item , its okay
data class ScoreInfo(
    val label: String,
    val color: Color
)

fun getScoreLabelColor(
    score: Int,
    currentLang: NDLanguage
): ScoreInfo {

    val scoreColor = when {
        score >= 75 -> Color(0xFF4CAF50) // Green
        score >= 50 -> Color(0xFFCDDC39) // Lime
        score >= 25 -> Color(0xFF2196F3) // Blue
        else -> Color(0xFFFF5722)        // Deep Orange
    }

    val scoreLabel = when {
        score >= 75 -> LocaleManager.getString("str_ex", currentLang)
        score >= 50 -> LocaleManager.getString("str_gd", currentLang)
        score >= 25 -> LocaleManager.getString("str_av", currentLang)
        else -> LocaleManager.getString("str_pr", currentLang)
    }

    return ScoreInfo(
        label = scoreLabel,
        color = scoreColor
    )
}