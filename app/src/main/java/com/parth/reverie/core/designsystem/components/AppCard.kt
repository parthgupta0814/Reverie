package com.parth.reverie.core.designsystem.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.parth.reverie.core.designsystem.theme.ReverieSpacing
import com.parth.reverie.core.designsystem.theme.ReverieThemeDefaults

@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    selected: Boolean = false,
    shape: Shape = MaterialTheme.shapes.large,
    containerColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(ReverieSpacing.CardPadding),
    elevation: Dp = 1.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val extended = ReverieThemeDefaults.colors
    val resolvedContainerColor = containerColor
        ?: if (selected) extended.cardBackground else extended.secondaryBackground
    val borderColor = if (selected) extended.accent else extended.subtleBorder
    val borderWidth = if (selected) 1.5.dp else 1.dp

    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(
                containerColor = resolvedContainerColor,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            border = BorderStroke(borderWidth, borderColor),
            elevation = CardDefaults.cardElevation(defaultElevation = elevation),
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content,
            )
        }
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            colors = CardDefaults.cardColors(
                containerColor = resolvedContainerColor,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            border = BorderStroke(borderWidth, borderColor),
            elevation = CardDefaults.cardElevation(defaultElevation = elevation),
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content,
            )
        }
    }
}
