
package com.sd.nithyadharma.cards

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sd.nithyadharma.NithyaDharmaApp
import com.sd.nithyadharma.R
import com.sd.nithyadharma.util.CommonFunctions.formatDateForHinduCalendarList
import com.sd.nithyadharma.util.Constants
import com.sd.nithyadharma.util.LocalAppLanguage
import java.time.LocalDate
import java.util.Locale

// Adjust this to control background image visibility.
// 0.10f = very subtle
// 0.22f = moderate
// 0.40f = prominent
private const val CALENDAR_BG_ALPHA = 0.70f

@Composable
fun HinduCalendarCardContent(
    textColor: Color
) {
    val context = LocalContext.current
    val app = context.applicationContext as NithyaDharmaApp
    val currentLang = LocalAppLanguage.current

    val today = remember {
        LocalDate.now(Constants.userLocation.zoneId)
    }

    var upcomingEvents by remember {
        mutableStateOf<List<Pair<String, String>>>(emptyList())
    }

    var isLoading by remember {
        mutableStateOf(true)
    }

    LaunchedEffect(today, currentLang) {

        isLoading = true

        val startDate = today.minusDays(
            Constants.DETAIL_CALENDAR_PRIOR_DAYS.toLong()
        )

        val totalDays = Constants.OBSERVANCE_CALC_DAYS +
                Constants.DETAIL_CALENDAR_PRIOR_DAYS

        val cachedObservances = app.observanceRepository
            .getCachedObservances(startDate, totalDays)

        upcomingEvents = cachedObservances.flatMap { (date, dayEvents) ->

            dayEvents.map { event ->

                val occasion = LocaleManager.getString(
                    "hc_${event.name.lowercase(Locale.ROOT)}",
                    currentLang
                )

                occasion to date.toString()
            }
        }

        isLoading = false
    }

    // Background image applies only to this content.
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
    ) {

        Image(
            painter = painterResource(R.drawable.gopuram),
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop,
            alpha = CALENDAR_BG_ALPHA
        )

        // Existing content
        when {

            isLoading -> {

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = textColor,
                        strokeWidth = 2.dp
                    )
                }
            }

            upcomingEvents.isEmpty() -> {

                Text(
                    text = "No upcoming events",
                    color = textColor.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }

            else -> {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {

                    upcomingEvents.forEach { (occasion, dateStr) ->

                        val itemDate = LocalDate.parse(dateStr)
                        val isToday = itemDate == today

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (isToday) textColor.copy(alpha = 0.15f)
                                    else Color.Transparent
                                )
                                .padding(
                                    horizontal = 8.dp,
                                    vertical = 2.dp
                                ),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            Text(
                                text = if (isToday) "👉 $occasion" else occasion,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isToday) {
                                    FontWeight.Bold
                                } else {
                                    FontWeight.Normal
                                },
                                color = textColor,
                                modifier = Modifier.weight(1f)
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = formatDateForHinduCalendarList(dateStr),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        }
    }
}
