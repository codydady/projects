package com.sd.nithyadharma.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sd.nithyadharma.model.NDLanguage
import com.sd.nithyadharma.util.LocalAppLanguage

@Composable
fun FloatingNavMenu(
    menuConfiguration: NavMenuConfiguration,
    onMenuItemClick: (NavMenuItem) -> Unit,
    cardColor: Color = MaterialTheme.colorScheme.surface,
    onLanguageSelected: (NDLanguage) -> Unit = {}
) {
    val currentLang = LocalAppLanguage.current
    var expanded by remember { mutableStateOf(false) }
    val configuration = LocalConfiguration.current
    val targetY = (configuration.screenHeightDp * 0.75f).dp
    val adaptiveCardBackground = cardColor.copy(alpha = 0.55f)

    // The parent owns menu definitions and actions; this file only renders the UI.
    val handleItemClick: (NavMenuItem) -> Unit = { item ->
        expanded = false
        onMenuItemClick(item)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (expanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.5f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { expanded = false }
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .fillMaxHeight(0.75f)
                .padding(end = 12.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.Bottom
        ) {
            AnimatedVisibility(
                visible = expanded,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = adaptiveCardBackground,
                    contentColor = contentColorFor(cardColor),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                    ),
                    tonalElevation = 8.dp,
                    shadowElevation = 12.dp,
                    modifier = Modifier
                        .widthIn(max = 240.dp)
                        .heightIn(max = 470.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .padding(vertical = 8.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        LanguageMenuItem(
                            selectedLang = currentLang,
                            onLangSelected = { newLang ->
                                onLanguageSelected(newLang)
                                expanded = false
                            },
                            textColor = Color.White.copy(alpha = 0.8f)
                        )

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 4.dp),
                            color = Color.White.copy(alpha = 0.4f)
                        )

                        menuConfiguration.floatingItems.forEach { item ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.title,
                                        tint = Color.White
                                    )
                                },
                                onClick = { handleItemClick(item) }
                            )
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .offset(y = targetY)
                .padding(end = 12.dp),
            horizontalAlignment = Alignment.End
        ) {
            Surface(
                onClick = { expanded = !expanded },
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                ),
                shadowElevation = 6.dp,
                modifier = Modifier.padding(16.dp)
            ) {
                Box(
                    modifier = Modifier.size(56.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.Close else Icons.Default.Menu,
                        contentDescription = "Toggle Navigation Menu"
                    )
                }
            }
        }
    }
}

@Composable
fun LanguageMenuItem(
    selectedLang: NDLanguage,
    onLangSelected: (NDLanguage) -> Unit,
    textColor: Color
) {
    val toggleBg = textColor.copy(alpha = 0.15f)
    val activeColor = textColor.copy(alpha = 0.30f)

    DropdownMenuItem(
        enabled = false,
        onClick = { /* Individual language pills handle selection. */ },
        colors = MenuDefaults.itemColors(
            disabledLeadingIconColor = Color.White
        ),
        text = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(toggleBg)
                    .padding(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NDLanguage.entries.forEach { language ->
                    val isSelected = language == selectedLang
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) activeColor else Color.Transparent
                            )
                            .clickable { onLangSelected(language) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = language.shortName,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) textColor else textColor.copy(alpha = 0.6f),
                            fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold
                        )
                    }
                }
            }
        }
    )
}
