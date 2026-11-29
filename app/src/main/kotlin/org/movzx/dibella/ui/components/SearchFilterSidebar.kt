package org.movzx.dibella.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.movzx.dibella.R

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SearchFilterSidebar(
    type: String,
    sort: String,
    baseModel: String?,
    onDismiss: () -> Unit,
    onFilterChange: (String, String, String?) -> Unit,
    onResetFilters: () -> Unit,
    amoledMode: Boolean = false,
) {
    val contentTypes = stringArrayResource(R.array.search_content_types)
    val sortOptions = stringArrayResource(R.array.search_sort_options)
    val imageBaseModels = stringArrayResource(R.array.image_base_models)
    val videoBaseModels = stringArrayResource(R.array.video_base_models)
    var currentType by remember(type) { mutableStateOf(type) }
    var currentSort by remember(sort) { mutableStateOf(sort) }
    var currentBaseModel by remember(baseModel) { mutableStateOf(baseModel) }

    val baseModelOptions = if (currentType == "video") videoBaseModels else imageBaseModels

    val selectedBaseModels =
        remember(currentBaseModel) {
            currentBaseModel?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
                ?: emptyList()
        }
    var showApplyConfirm by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    if (showApplyConfirm) {
        ConfirmationDialog(
            title = stringResource(R.string.dialog_apply_filters_title),
            message = stringResource(R.string.dialog_apply_filters_msg),
            onConfirm = {
                onFilterChange(currentType, currentSort, currentBaseModel)
                onDismiss()
                showApplyConfirm = false
            },
            onDismiss = { showApplyConfirm = false },
        )
    }

    if (showResetConfirm) {
        ConfirmationDialog(
            title = stringResource(R.string.dialog_reset_filters_title),
            message = stringResource(R.string.dialog_reset_filters_msg),
            onConfirm = {
                currentBaseModel = null
                onResetFilters()
                onDismiss()
                showResetConfirm = false
            },
            onDismiss = { showResetConfirm = false },
        )
    }

    BaseSidebar(
        title = stringResource(R.string.filters),
        onDismiss = onDismiss,
        amoledMode = amoledMode,
        footer = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { showApplyConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = colorResource(R.color.success),
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                ) {
                    Icon(Icons.Default.Check, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.btn_apply_settings))
                }

                Button(
                    onClick = { showResetConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = colorResource(R.color.error),
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                ) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))

                    Spacer(Modifier.width(8.dp))

                    Text(stringResource(R.string.btn_reset))
                }
            }
        },
    ) {
        SidebarSection(
            title = stringResource(R.string.content_type),
            icon = Icons.Default.FilterList,
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                contentTypes.forEach { option ->
                    FilterChip(
                        selected = currentType == option,
                        onClick = { currentType = option },
                        label = {
                            Text(
                                when (option) {
                                    "image" -> stringResource(R.string.opt_image)
                                    "video" -> stringResource(R.string.opt_video)
                                    else -> option
                                }
                            )
                        },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colorResource(R.color.primary),
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                    )
                }
            }
        }

        SidebarSection(
            title = stringResource(R.string.base_model),
            icon = Icons.Default.AutoAwesome,
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedBaseModels.isEmpty(),
                    onClick = { currentBaseModel = null },
                    label = { Text(stringResource(R.string.opt_any_model)) },
                    colors =
                        FilterChipDefaults.filterChipColors(
                            selectedContainerColor = colorResource(R.color.primary),
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                )

                baseModelOptions.forEach { option ->
                    val isSelected = selectedBaseModels.contains(option)

                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            val newList =
                                if (isSelected) selectedBaseModels - option
                                else selectedBaseModels + option

                            currentBaseModel =
                                if (newList.isEmpty()) null else newList.joinToString(",")
                        },
                        label = { Text(option) },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colorResource(R.color.primary),
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                    )
                }
            }
        }

        SidebarSection(
            title = stringResource(R.string.sort),
            icon = Icons.AutoMirrored.Filled.Sort,
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                sortOptions.forEach { option ->
                    FilterChip(
                        selected = currentSort == option,
                        onClick = { currentSort = option },
                        label = {
                            Text(
                                when (option) {
                                    "Relevancy" -> stringResource(R.string.opt_relevancy)
                                    "Most Reactions" -> stringResource(R.string.opt_most_reactions)
                                    "Most Comments" -> stringResource(R.string.opt_most_comments)
                                    "Most Collected" -> stringResource(R.string.opt_most_collected)
                                    "Most Buzz" -> stringResource(R.string.opt_most_buzz)
                                    "Newest" -> stringResource(R.string.opt_newest)
                                    else -> option
                                }
                            )
                        },
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colorResource(R.color.primary),
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                    )
                }
            }
        }
    }
}
