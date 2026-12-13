package com.sd.nithyadharma.cards

import LocaleManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brightness5
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Start
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sd.nithyadharma.model.HinduCalendarAttr
import com.sd.nithyadharma.model.HinduCalendarAttr.HinduCalendar
import com.sd.nithyadharma.model.HinduCalendarAttr.ayanamName
import com.sd.nithyadharma.model.HinduCalendarAttr.karanaName
import com.sd.nithyadharma.model.HinduCalendarAttr.lunarMaasamName
import com.sd.nithyadharma.model.HinduCalendarAttr.maasamName
import com.sd.nithyadharma.model.HinduCalendarAttr.nakshatraName
import com.sd.nithyadharma.model.HinduCalendarAttr.pakshaName
import com.sd.nithyadharma.model.HinduCalendarAttr.rasiName
import com.sd.nithyadharma.model.HinduCalendarAttr.ruthuName
import com.sd.nithyadharma.model.HinduCalendarAttr.samvatsaraName
import com.sd.nithyadharma.model.HinduCalendarAttr.thithiName
import com.sd.nithyadharma.model.HinduCalendarAttr.vaaraName
import com.sd.nithyadharma.model.HinduCalendarAttr.yogaName
import com.sd.nithyadharma.model.TimeWindow
import com.sd.nithyadharma.util.CommonFunctions
import com.sd.nithyadharma.util.LocalAppLanguage
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale


@Composable
fun DailyCalendarCardContent(
    hindCal: HinduCalendar?,
    selectedDate: LocalDate,
    isLoading: Boolean,
    canMovePrevious: Boolean,
    canMoveNext: Boolean,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    textColor: Color
) {
    val currentLang = LocalAppLanguage.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        // -------------------------------------------------
        // DATE HEADER WITH PREVIOUS / NEXT NAVIGATION
        // -------------------------------------------------

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            if (canMovePrevious) {
                IconButton(onClick = onPrevious) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowLeft,
                        contentDescription = "Previous day",
                        tint = textColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(48.dp))
            }

            Text(
                text = selectedDate.format(
                    DateTimeFormatter.ofPattern(
                        "dd MMM yyyy, EEEE",
                        Locale.getDefault()
                    )
                ),
                color = textColor,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f)
            )

            if (canMoveNext) {
                IconButton(onClick = onNext) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowRight,
                        contentDescription = "Next day",
                        tint = textColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.size(48.dp))
            }
        }

        // -------------------------------------------------
        // LOADING STATE
        // -------------------------------------------------

        if (isLoading || hindCal == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = textColor,
                    strokeWidth = 2.dp
                )
            }

            return
        }

        // -------------------------------------------------
        // TODAYS OBSERVANCE EVENTS
        // -------------------------------------------------
        val displayEvents = buildList {
            hindCal.observances.forEach { event ->
                add(
                    LocaleManager.getString(
                        "hc_${event.name.lowercase(Locale.ROOT)}",
                        currentLang
                    )
                )
            }

            if (hindCal.muhurthaDay == true) {
                add(LocaleManager.getString("str_muhurtha", currentLang))
            }
        }

        Surface(
            color = textColor.copy(alpha = 0.08f),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.CalendarMonth,
                        contentDescription = null,
                        tint = textColor.copy(alpha = 0.7f),
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .size(15.dp)
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = LocaleManager.getString(
                                "hc_todays_observances", currentLang
                            ),
                            color = textColor.copy(alpha = 0.75f),
                            fontSize = MaterialTheme.typography.bodyMedium.fontSize,
                            fontWeight = FontWeight.Medium
                        )

                        if (displayEvents.isNotEmpty()) {

                            val eventColors = listOf(
                                Color(0xFFD8B8E8), // Purple
                                Color(0xFFB8DCC5), // Green
                                Color(0xFFE8C9A8), // Orange
                                Color(0xFFB8CCE8), // Blue
                                Color(0xFFE8B8C9), // Pink
                                Color(0xFFE8C0B0)  // Coral
                            )

                            Text(
                                text = buildAnnotatedString {
                                    displayEvents.forEachIndexed { index, event ->

                                        if (index > 0) {
                                            withStyle(SpanStyle(color = Color.White)) {
                                                append(", ")
                                            }
                                        }

                                        withStyle(
                                            SpanStyle(
                                                color = eventColors[index % eventColors.size],
                                                fontWeight = FontWeight.Medium
                                            )
                                        ) {
                                            append(event)
                                        }
                                    }
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Black,
                                lineHeight = 15.sp
                            )
                        }
                        else {
                            Text(
                                text = LocaleManager.getString(
                                    "hc_no_observances", currentLang
                                ),
                                color = textColor.copy(alpha = 0.6f),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }

        // -------------------------------------------------
        // RAHU KALAM / YAMAGANDAM
        // -------------------------------------------------

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {

            TimingCapsule(
                label = LocaleManager.getString(
                    "str_rg",
                    currentLang
                ),
                value = hindCal.rahuKalam?.toDisplayString() ?: "—",
                textColor = textColor,
                modifier = Modifier.weight(1f)
            )

            TimingCapsule(
                label = LocaleManager.getString(
                    "str_ya",
                    currentLang
                ),
                value = hindCal.yamaGandam?.toDisplayString() ?: "—",
                textColor = textColor,
                modifier = Modifier.weight(1f)
            )
        }

        // -------------------------------------------------
        // NALLA NERAM
        // -------------------------------------------------

        val nallaNeramStr = formatTimeWindows(hindCal.nallaNeram!!)
//        Log.d("NallaNeram 2", "Friday windows: ${hindCal.nallaNeram}")

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {

            TimingCapsule(
                label = LocaleManager.getString(
                    "str_nn",
                    currentLang
                ),
                value = nallaNeramStr,
                textColor = textColor,
                modifier = Modifier.weight(1f)
            )
        }

        // -------------------------------------------------
        // SUNRISE / SUNSET
        // -------------------------------------------------

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {

            TimingCapsule(
                label = LocaleManager.getString(
                    "str_sunrisefull",
                    currentLang
                ),
                value = hindCal.sunrise?.format(timeFormatter) ?: "—",
                textColor = textColor,
//                icon = Icons.Default.WbSunny,
                modifier = Modifier.weight(1f)
            )

            TimingCapsule(
                label = LocaleManager.getString(
                    "str_sunsetfull",
                    currentLang
                ),
                value = hindCal.sunset?.format(timeFormatter) ?: "—",
                textColor = textColor,
                modifier = Modifier.weight(1f)
            )
        }

        // -------------------------------------------------
        // PANCHANGAM DETAILS
        // -------------------------------------------------
        val samvatsara =
            hindCal.samvatsara?.let {
                samvatsaraName(it, currentLang)
            } ?: "—"

        val ayanam =
            hindCal.ayanam?.let {
                ayanamName(it, currentLang)
            } ?: "—"

        val ruthu =
            hindCal.ruthu?.let {
                ruthuName(it, currentLang)
            } ?: "—"

        val maasam =
            hindCal.maasam?.let {
                maasamName(it, currentLang)
            } ?: "—"

        val maasamDay = hindCal.tamilDay

        val lunarMaasam =
            hindCal.lunarMaasam?.let {
                lunarMaasamName(it, currentLang)
            } ?: "—"

        val paksha =
            hindCal.paksha?.let {
                pakshaName(it, currentLang)
            } ?: "—"

        val vaara =
            hindCal.vaara?.let {
                vaaraName(it, currentLang)
            } ?: "—"

        val thithi =
            hindCal.thithi?.let {
                thithiName(it, currentLang)
            } ?: "—"

        val nakshatra =
            hindCal.nakshatra?.let {
                nakshatraName(it, currentLang)
            } ?: "—"

        val thithiNext = with(HinduCalendarAttr) {
            hindCal.thithi?.next(hindCal.paksha)?.let { thithiName(it, currentLang) } ?: "Tithi: Calculating..."
        }

        val nakshatraNext = with(HinduCalendarAttr) {
            hindCal.nakshatra?.next()?.let { nakshatraName(it, currentLang) }
                ?: "Nakshatra: Calculating..."
        }

        val yoga =
            hindCal.yoga?.let {
                yogaName(it, currentLang)
            } ?: "—"

        val karana =
            hindCal.karana?.let {
                karanaName(it, currentLang)
            } ?: "—"

        val chandrashtamam =
            hindCal.chandrashtamaRasi?.let {
                rasiName(it, currentLang)
            } ?: "—"

        Surface(
            color = textColor.copy(alpha = 0.08f),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = 14.dp,
                    vertical = 12.dp
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                ElegantDetailRow(
                    icon = Icons.Default.Grain,
                    label = LocaleManager.getString(
                        "str_samvatsara",
                        currentLang
                    ),
                    value = samvatsara,
                    textColor = textColor
                )

                ElegantDetailRow(
                    icon = Icons.Default.AcUnit,
                    label = LocaleManager.getString(
                        "str_ayana",
                        currentLang
                    ),
                    value = ayanam,
                    textColor = textColor
                )

                ElegantDetailRow(
                    icon = Icons.Default.Start,
                    label = LocaleManager.getString(
                        "str_ruthu",
                        currentLang
                    ),
                    value = ruthu,
                    textColor = textColor
                )

                ElegantDetailRow(
                    icon = Icons.Default.CalendarMonth,
                    label = LocaleManager.getString(
                        "str_month",
                        currentLang
                    ),
                    value = maasam + " - " + maasamDay,
                    textColor = textColor
                )

                ElegantDetailRow(
                    icon = Icons.Default.CalendarMonth,
                    label = LocaleManager.getString(
                        "str_lunar_month",
                        currentLang
                    ),
                    value = lunarMaasam,
                    textColor = textColor
                )

                ElegantDetailRow(
                    icon = Icons.Default.Brightness5,
                    label = LocaleManager.getString(
                        "str_pk",
                        currentLang
                    ),
                    value = paksha,
                    textColor = textColor
                )

                ElegantDetailRow(
                    icon = Icons.Default.AutoAwesome,
                    label = LocaleManager.getString(
                        "str_nk",
                        currentLang
                    ),
                    value = CommonFunctions.getPanchangaTimesStringLegacyStyle(
                        nakshatra,
                        hindCal.nakshatraEndTime!!,
                        nakshatraNext,
                        selectedDate,
                        currentLang
                    ),
                    textColor = textColor
                )

                ElegantDetailRow(
                    icon = Icons.Default.Brightness5,
                    label = LocaleManager.getString(
                        "str_tt",
                        currentLang
                    ),
//
                    value = CommonFunctions.getPanchangaTimesStringLegacyStyle(
                        thithi,
                        hindCal.thithiEndTime!!,
                        thithiNext,
                        selectedDate,
                        currentLang
                    ),
                    textColor = textColor
                )

                ElegantDetailRow(
                    icon = Icons.Default.SelfImprovement,
                    label = LocaleManager.getString(
                        "str_yg",
                        currentLang
                    ),
                    value = CommonFunctions.getPanchangaTimesString(
                        yoga,
                        hindCal.yogaEndTime!!,
                        selectedDate,
                        currentLang
                    ),
                    textColor = textColor
                )

                ElegantDetailRow(
                    icon = Icons.Default.Grain,
                    label = LocaleManager.getString(
                        "str_kr",
                        currentLang
                    ),
                    value = CommonFunctions.getPanchangaTimesString(
                        karana,
                        hindCal.karanaEndTime!!,
                        selectedDate,
                        currentLang
                    ),
                    textColor = textColor
                )

                ElegantDetailRow(
                    icon = Icons.Default.Shield,
                    label = LocaleManager.getString(
                        "str_cr",
                        currentLang
                    ),
                    value = chandrashtamam,
                    textColor = textColor
                )
            }
        }

    }
}

private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a")

fun formatTimeWindows(windows: List<TimeWindow>, separator: String = ", "): String {
    if (windows.isEmpty()) return ""
    return windows.joinToString(separator) { window ->
        "${window.start.format(timeFormatter)} - ${window.end.format(timeFormatter)}"
    }
}

// for empty card display string
fun formatMillisToHoursMins(millis: Long): String {
    val hours = millis / (1000 * 60 * 60)
    val mins = (millis / (1000 * 60)) % 60
    return String.format("%d:%02d hours", hours, mins)
}

@Composable
private fun ElegantDetailRow(
    icon: ImageVector,
    label: String,
    value: String,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top, // Align icon to top when text wraps to multiple lines
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Icon aligned at the top of multi-line text
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = textColor.copy(alpha = 0.7f),
            modifier = Modifier
                .padding(top = 2.dp) // Subtle alignment tweak with the first line of text
                .size(15.dp)
        )

        // Continuous Flowing Text
        Text(
            text = buildAnnotatedString {
                // Label (Medium weight, muted opacity)
                withStyle(
                    style = SpanStyle(
                        color = textColor.copy(alpha = 0.75f),
                        fontWeight = FontWeight.Medium,
                        fontSize = MaterialTheme.typography.bodyMedium.fontSize
                    )
                ) {
                    append("$label: ")
                }

                // Value (Bold weight, full opacity)
                withStyle(
                    style = SpanStyle(
                        color = textColor.copy(alpha = 0.87f),
                        fontWeight = FontWeight.Medium,
                        fontSize = MaterialTheme.typography.bodyMedium.fontSize
                    )
                ) {
                    append(value)
                }
            },
            modifier = Modifier.weight(1f),
            lineHeight = 16.sp // Gives comfortable spacing when text wraps into 2 lines
        )
    }
}

@Composable
private fun TimingCapsule(
    label: String,
    value: String,
    textColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = textColor.copy(alpha = 0.08f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = textColor.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                lineHeight = 13.sp
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = textColor.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                lineHeight = 13.sp
            )
        }
    }
}
