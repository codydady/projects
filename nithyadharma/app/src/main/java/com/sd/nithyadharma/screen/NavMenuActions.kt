package com.sd.nithyadharma.screen

import LocaleManager
import android.content.Context
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Grain
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.ui.graphics.vector.ImageVector
import com.sd.nithyadharma.cards.CardFactory
import com.sd.nithyadharma.cards.CardMode
import com.sd.nithyadharma.cards.CardModel
import com.sd.nithyadharma.cards.CardType
import com.sd.nithyadharma.cards.toEnglish
import com.sd.nithyadharma.model.NDLanguage
import com.sd.nithyadharma.util.CommonFunctions

sealed class NavMenuItemType {
    data class Navigation(val route: String) : NavMenuItemType()
    data class CreateCard(val createCard: () -> CardModel) : NavMenuItemType()
    data class ExecuteAction(val onExecute: () -> Unit) : NavMenuItemType()
}

data class NavMenuItem(
    val title: String,
    val icon: ImageVector,
    val type: NavMenuItemType
)

fun CardType.toNavMenuItem(
    icon: ImageVector,
    currentLang: NDLanguage
): NavMenuItem {
    val cardName = this.toEnglish()
    return NavMenuItem(
        title = LocaleManager.getString(cardName, currentLang),
        icon = icon,
        type = NavMenuItemType.CreateCard {
            CardFactory.makeCard(
                mode = CardMode.WRITE_FG,
                type = this,
                expiryOffsetMillis = CommonFunctions.getExpiryOffset(this)
            )
        }
    )
}

data class NavMenuConfiguration(
    val floatingItems: List<NavMenuItem>,
    val greetingItems: List<NavMenuItem>
)

/**
 * Shared menu definitions and click handling for FloatingNavMenu and GreetingCard.
 */
object NavMenuProvider {

    fun createConfiguration(
        currentLang: NDLanguage,
        onAddRasiPalanCard: () -> Unit,
        onReadMorningBriefing: () -> Unit
    ): NavMenuConfiguration {
        val hinduCalendar =
            CardType.HINDU_CALENDAR.toNavMenuItem(Icons.Default.DateRange, currentLang)
        val counter =
            CardType.COUNTER.toNavMenuItem(Icons.Default.Add, currentLang)

        val rasiPalan = NavMenuItem(
            title = LocaleManager.getString(
                CardType.RASI_PALAN.toEnglish(), currentLang
            ),
            icon = Icons.Default.Language,
            type = NavMenuItemType.ExecuteAction { onAddRasiPalanCard() }
        )

        val morningBriefing = NavMenuItem(
            title = LocaleManager.getString("morning_briefing", currentLang),
            icon = Icons.Default.MusicNote, // or Icons.AutoMirrored.Filled.VolumeUp
            type = NavMenuItemType.ExecuteAction { onReadMorningBriefing() }
        )

        val dailyCalendar =
            CardType.DAILY_CALENDAR.toNavMenuItem(Icons.Default.Lan, currentLang)
        val pujaStore =
            CardType.PUJA_STORE.toNavMenuItem(Icons.Default.ShoppingCart, currentLang)
        val lightALamp =
            CardType.LIGHT_A_LAMP.toNavMenuItem(Icons.Default.Star, currentLang)
        val templeNeeds =
            CardType.TEMPLE_NEEDS.toNavMenuItem(Icons.Default.HourglassEmpty, currentLang)
//        val gameTempleRun =
//            CardType.GAME_TEMPLE_RUN.toNavMenuItem(Icons.Default.Grain, currentLang)

        val quiz = NavMenuItem(
            title = LocaleManager.getString(CardType.QUIZ.toEnglish(), currentLang),
            icon = Icons.Default.Grain,
            type = NavMenuItemType.CreateCard {
                QuizConfig.count = 5
                CardFactory.makeCard(
                    mode = CardMode.WRITE_FG,
                    type = CardType.QUIZ,
                    expiryOffsetMillis = CommonFunctions.getExpiryOffset(CardType.QUIZ)
                )
            }
        )

        val greetingQuiz = quiz.copy(
            type = NavMenuItemType.CreateCard {
                QuizConfig.count = 1
                CardFactory.makeCard(
                    mode = CardMode.WRITE_FG,
                    type = CardType.QUIZ,
                    expiryOffsetMillis = CommonFunctions.getExpiryOffset(CardType.QUIZ)
                )
            }
        )

        return NavMenuConfiguration(
            floatingItems = listOf(
                hinduCalendar, counter, quiz,dailyCalendar,
                pujaStore, lightALamp, templeNeeds,
                // gameTempleRun , dailyCalendar todo will do in next release
            ),
            // Adjust this list independently to choose Greeting's quick actions.
            greetingItems = listOf(dailyCalendar, greetingQuiz,
                rasiPalan/*, morningBriefing*/)
        )
    }

    fun createClickHandler(
        context: Context,
        onNavigate: (String) -> Unit,
        onPushCard: (CardModel) -> Unit,
        onCloseMenu: () -> Unit = {}
    ): (NavMenuItem) -> Unit = { item ->
        onCloseMenu()
        when (val type = item.type) {
            is NavMenuItemType.Navigation -> onNavigate(type.route)
            is NavMenuItemType.CreateCard -> {
                onPushCard(type.createCard())
                Toast.makeText(
                    context,
                    "${item.title} 👆🏻🖐️!",
                    Toast.LENGTH_SHORT
                ).show()
            }
            is NavMenuItemType.ExecuteAction -> type.onExecute()
        }
    }

    object QuizConfig {
        var count = 5
    }
}
