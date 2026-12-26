package org.movzx.dibella.ui.components

import androidx.compose.foundation.layout.*

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource

import androidx.compose.ui.unit.dp
import org.movzx.dibella.R

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsSheet(
    cacheSize: String,
    apiKey: String,
    backendBaseUrl: String,
    downloadPath: String?,
    favoritesPath: String?,
    debugEnabled: Boolean,
    hidePlayerControls: Boolean,
    alwaysEnableHD: Boolean,
    alwaysMuteVideo: Boolean,
    feedVideoAutoplay: Boolean,
    onDismiss: () -> Unit,
    onClearCache: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onSaveBackendBaseUrl: (String) -> Unit,
    onUpdateDownloadPath: (String?) -> Unit,
    onUpdateFavoritesPath: (String?) -> Unit,
    onPickDirectory: () -> Unit,
    onPickFavoritesDirectory: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onToggleDebug: (Boolean) -> Unit,
    onHidePlayerControls: (Boolean) -> Unit,
    onAlwaysEnableHD: (Boolean) -> Unit,
    onAlwaysMuteVideo: (Boolean) -> Unit,
    onFeedVideoAutoplay: (Boolean) -> Unit,
    amoledMode: Boolean = false,
    onToggleAmoled: (Boolean) -> Unit = {},
    cacheLimitGb: Int = 2,
    onUpdateCacheLimit: (Int) -> Unit = {},
    memoryLimitMb: Int = 512,
    onUpdateMemoryLimit: (Int) -> Unit = {},
    lockPinSet: Boolean = false,
    lockFingerprint: Boolean = false,
    onSetLockPin: (String) -> Unit = {},
    onSetLockFingerprint: (Boolean) -> Unit = {},
) {
    var key by remember(apiKey) { mutableStateOf(apiKey) }
    var backendUrl by remember(backendBaseUrl) { mutableStateOf(backendBaseUrl) }
    var showSetPin by remember { mutableStateOf(false) }
    var path by remember(downloadPath) { mutableStateOf(downloadPath ?: "") }
    var favPath by remember(favoritesPath) { mutableStateOf(favoritesPath ?: "") }
    var showAutoplayDialog by remember { mutableStateOf(false) }
    var showHDDialog by remember { mutableStateOf(false) }
    var showClearCacheConfirm by remember { mutableStateOf(false) }
    var showImportConfirm by remember { mutableStateOf(false) }
    var showRemovePinConfirm by remember { mutableStateOf(false) }

    if (showAutoplayDialog) {
        ConfirmationDialog(
            title = stringResource(R.string.dialog_autoplay_title),
            message = stringResource(R.string.dialog_autoplay_msg),
            onConfirm = {
                onFeedVideoAutoplay(true)
                showAutoplayDialog = false
            },
            onDismiss = { showAutoplayDialog = false },
        )
    }

    if (showHDDialog) {
        ConfirmationDialog(
            title = stringResource(R.string.dialog_hd_title),
            message = stringResource(R.string.dialog_hd_msg),
            onConfirm = {
                onAlwaysEnableHD(true)
                showHDDialog = false
            },
            onDismiss = { showHDDialog = false },
        )
    }

    if (showClearCacheConfirm) {
        ConfirmationDialog(
            title = stringResource(R.string.dialog_clear_cache_title),
            message = stringResource(R.string.dialog_clear_cache_msg),
            onConfirm = {
                onClearCache()
                showClearCacheConfirm = false
            },
            onDismiss = { showClearCacheConfirm = false },
        )
    }

    if (showImportConfirm) {
        ConfirmationDialog(
            title = stringResource(R.string.dialog_import_title),
            message = stringResource(R.string.dialog_import_msg),
            onConfirm = {
                onImport()
                showImportConfirm = false
            },
            onDismiss = { showImportConfirm = false },
        )
    }

    BaseSheet(
        title = stringResource(R.string.settings),
    ) {
        SheetSection(
            title = stringResource(R.string.section_appearance),
            icon = Icons.Outlined.Palette,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.label_amoled_mode),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(checked = amoledMode, onCheckedChange = onToggleAmoled)
            }
        }

        SheetSection(
            title = stringResource(R.string.section_player),
            icon = Icons.Outlined.PlayCircle,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.label_hide_player_controls),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(checked = hidePlayerControls, onCheckedChange = onHidePlayerControls)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.label_always_enable_hd),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(
                    checked = alwaysEnableHD,
                    onCheckedChange = { checked ->
                        if (checked) showHDDialog = true else onAlwaysEnableHD(false)
                    },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.label_always_mute_video),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(checked = alwaysMuteVideo, onCheckedChange = onAlwaysMuteVideo)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.label_feed_video_autoplay),
                    style = MaterialTheme.typography.bodyLarge,
                )

                Switch(
                    checked = feedVideoAutoplay,
                    onCheckedChange = { checked ->
                        if (checked) showAutoplayDialog = true else onFeedVideoAutoplay(false)
                    },
                )
            }
        }

        SheetSection(title = stringResource(R.string.section_api), icon = Icons.Outlined.Key) {
            OutlinedTextField(
                value = backendUrl,
                onValueChange = { backendUrl = it },
                label = { Text(stringResource(R.string.label_backend_url)) },
                placeholder = { Text(stringResource(R.string.placeholder_backend_url)) },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
            )

            Button(
                onClick = { onSaveBackendBaseUrl(backendUrl) },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = colorResource(R.color.success),
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
            ) {
                Icon(Icons.Default.Save, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.btn_save_backend_url))
            }

            OutlinedTextField(
                value = key,
                onValueChange = { key = it },
                label = { Text(stringResource(R.string.label_api_key)) },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
            )

            Button(
                onClick = { onSaveApiKey(key) },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                enabled = key.isNotBlank(),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = colorResource(R.color.success),
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
            ) {
                Icon(Icons.Default.Save, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.btn_save_api_key))
            }

        }

        SheetSection(title = stringResource(R.string.section_lock), icon = Icons.Outlined.Lock) {
            Button(
                onClick = { showSetPin = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    stringResource(
                        if (lockPinSet) R.string.label_change_pin else R.string.label_set_pin
                    )
                )
            }

            if (lockPinSet) {
                OutlinedButton(
                    onClick = { showRemovePinConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.label_remove_pin))
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.label_use_fingerprint),
                    modifier = Modifier.weight(1f),
                    color =
                        if (lockPinSet) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Switch(
                    checked = lockPinSet && lockFingerprint,
                    onCheckedChange = onSetLockFingerprint,
                    enabled = lockPinSet,
                )
            }

            if (!lockPinSet) {
                Text(
                    stringResource(R.string.label_fingerprint_requires_pin),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (showRemovePinConfirm) {
            ConfirmationDialog(
                title = stringResource(R.string.dialog_remove_pin_title),
                message = stringResource(R.string.dialog_remove_pin_msg),
                onConfirm = {
                    onSetLockPin("")
                    showRemovePinConfirm = false
                },
                onDismiss = { showRemovePinConfirm = false },
            )
        }

        if (showSetPin) {
            SetPinDialog(
                onDismiss = { showSetPin = false },
                onSetPin = { pin ->
                    onSetLockPin(pin)
                    showSetPin = false
                },
            )
        }

        SheetSection(
            title = stringResource(R.string.section_storage),
            icon = Icons.Outlined.Folder,
        ) {
            OutlinedTextField(
                value = path,
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.label_gallery_location)) },
                placeholder = { Text(stringResource(R.string.placeholder_default_gallery)) },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                trailingIcon = {
                    IconButton(onClick = onPickDirectory) {
                        Icon(
                            Icons.Default.FolderOpen,
                            contentDescription = stringResource(R.string.btn_choose),
                        )
                    }
                },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onPickDirectory,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Icon(Icons.Default.Folder, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.btn_choose))
                }

                OutlinedButton(
                    onClick = {
                        path = ""
                        onUpdateDownloadPath(null)
                    },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small,
                    colors =
                        ButtonDefaults.outlinedButtonColors(
                            contentColor = colorResource(R.color.error)
                        ),
                    border =
                        androidx.compose.foundation.BorderStroke(1.dp, colorResource(R.color.error)),
                ) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.btn_reset))
                }
            }

            Spacer(Modifier.height(8.dp))

            OutlinedTextField(
                value = favPath,
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.label_favorite_location)) },
                placeholder = { Text(stringResource(R.string.placeholder_default_favorite)) },
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
                trailingIcon = {
                    IconButton(onClick = onPickFavoritesDirectory) {
                        Icon(
                            Icons.Default.FolderOpen,
                            contentDescription = stringResource(R.string.btn_choose),
                        )
                    }
                },
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onPickFavoritesDirectory,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small,
                ) {
                    Icon(Icons.Default.Folder, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.btn_choose))
                }

                OutlinedButton(
                    onClick = {
                        favPath = ""
                        onUpdateFavoritesPath(null)
                    },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small,
                    colors =
                        ButtonDefaults.outlinedButtonColors(
                            contentColor = colorResource(R.color.error)
                        ),
                    border =
                        androidx.compose.foundation.BorderStroke(1.dp, colorResource(R.color.error)),
                ) {
                    Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.btn_reset))
                }
            }
        }

        SheetSection(
            title = stringResource(R.string.section_backup),
            icon = Icons.Outlined.Backup,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { showImportConfirm = true },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = colorResource(R.color.success),
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                ) {
                    Icon(Icons.Default.Download, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.btn_import))
                }

                Button(
                    onClick = onExport,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small,
                    colors =
                        ButtonDefaults.buttonColors(
                            containerColor = colorResource(R.color.error),
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                ) {
                    Icon(Icons.Default.Upload, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.btn_export))
                }
            }
        }

        SheetSection(
            title = stringResource(R.string.section_developer),
            icon = Icons.Outlined.Code,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(R.string.label_debug_logging),
                    style = MaterialTheme.typography.bodyLarge,
                )

                Switch(checked = debugEnabled, onCheckedChange = onToggleDebug)
            }
        }

        SheetSection(
            title = stringResource(R.string.section_cache),
            icon = Icons.Outlined.Storage,
        ) {
            Text(
                stringResource(R.string.label_cache_size_limit),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(1, 2, 4, 8).forEach { sizeGb ->
                    FilterChip(
                        selected = cacheLimitGb == sizeGb,
                        onClick = { onUpdateCacheLimit(sizeGb) },
                        label = {
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("$sizeGb GB", textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors =
                            FilterChipDefaults.filterChipColors(
                                selectedContainerColor = colorResource(R.color.primary),
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                    )
                }
            }

            Text(
                stringResource(R.string.label_memory_cache_limit),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(
                        512 to "512 MB",
                        1024 to "1 GB",
                        2048 to "2 GB",
                        4096 to "4 GB",
                    )
                    .forEach { (sizeMb, label) ->
                        FilterChip(
                            selected = memoryLimitMb == sizeMb,
                            onClick = { onUpdateMemoryLimit(sizeMb) },
                            label = {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        label,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    )
                                }
                            },
                            modifier = Modifier.weight(1f),
                            colors =
                                FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = colorResource(R.color.primary),
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                        )
                    }
            }

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
            ) {
                Text(
                    stringResource(R.string.label_image_cache_size, cacheSize),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                )
            }

            Button(
                onClick = { showClearCacheConfirm = true },
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = colorResource(R.color.error),
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small,
            ) {
                Icon(Icons.Default.Delete, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.btn_clear_image_cache))
            }
        }
    }
}
