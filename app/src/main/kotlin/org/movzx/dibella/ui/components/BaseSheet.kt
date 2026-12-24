@file:OptIn(ExperimentalMaterial3Api::class)

package org.movzx.dibella.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.filterNotNull
import org.movzx.dibella.util.scrollbar

val LocalSheetState = compositionLocalOf<SheetState?> { null }

val LocalSheetColor = compositionLocalOf<Color> { Color.Unspecified }

@Composable
fun BaseSheet(
    title: String,
    footer: @Composable ColumnScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val scrollState = rememberScrollState()
    val sheetState = LocalSheetState.current
    var sheetOffsetPx by remember(sheetState) { mutableFloatStateOf(0f) }
    val density = LocalDensity.current

    if (sheetState != null) {
        LaunchedEffect(sheetState) {
            snapshotFlow { runCatching { sheetState.requireOffset() }.getOrNull() }
                .filterNotNull()
                .collect { sheetOffsetPx = it }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
        val visibleHeight =
            (maxHeight - with(density) { sheetOffsetPx.toDp() }).coerceAtLeast(0.dp)

        Column(
            modifier =
                Modifier.align(Alignment.TopStart)
                    .fillMaxWidth()
                    .height(visibleHeight)
                    .padding(horizontal = 24.dp)
                    .padding(top = 4.dp, bottom = 16.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
                color = MaterialTheme.colorScheme.primary,
            )

            Column(
                modifier = Modifier.weight(1f).scrollbar(scrollState).verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(20.dp),
                content = content,
            )

            Spacer(modifier = Modifier.height(16.dp))

            footer()
        }
    }
}
