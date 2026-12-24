package org.movzx.dibella.ui.components

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.delay
import org.movzx.dibella.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lock screen modelled on modern Android lock screens: clock and date at the
 * top, PIN dots in the middle, a large numeric keypad below, backspace at the
 * bottom right and the fingerprint button centred under the keypad. The PIN
 * submits automatically on the last digit, like the system lock screen. All
 * colors come from the app theme.
 */
@Composable
fun LockScreen(
    fingerprintEnabled: Boolean,
    pinLength: Int,
    onVerify: suspend (String) -> Boolean,
    onUnlock: () -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    var biometricMessage by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme

    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val dateFormat = remember { SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()) }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(500L)
            nowMs = System.currentTimeMillis()
        }
    }

    val time = remember(nowMs) { timeFormat.format(Date(nowMs)) }
    val date = remember(nowMs) { dateFormat.format(Date(nowMs)) }

    val launchBiometric: () -> Unit = {
        biometricMessage = null

        promptFingerprint(
            context = context,
            onSuccess = onUnlock,
            onFailed = {
                biometricMessage = context.getString(R.string.lock_fingerprint_failed)
            },
            onError = { errorCode, _ ->
                biometricMessage =
                    when (errorCode) {
                        BiometricPrompt.ERROR_NEGATIVE_BUTTON,
                        BiometricPrompt.ERROR_USER_CANCELED,
                        BiometricPrompt.ERROR_CANCELED ->
                            context.getString(R.string.lock_fingerprint_cancelled)
                        else -> context.getString(R.string.lock_fingerprint_error)
                    }
            },
        )
    }

    BackHandler(onBack = {})

    LaunchedEffect(fingerprintEnabled) { if (fingerprintEnabled) launchBiometric() }

    LaunchedEffect(pin, pinLength) {
        if (pinLength > 0 && pin.length == pinLength) {
            if (onVerify(pin)) onUnlock()
            else {
                wrong = true
                pin = ""
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val metrics = pinPadMetrics(maxWidth, maxHeight, headerHeight = 152.dp)

        Column(
            modifier =
                Modifier.fillMaxSize()
                    .background(Brush.verticalGradient(listOf(colors.surface, colors.background)))
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(metrics.leftover * 0.375f))

            Text(
                text = time,
                style = MaterialTheme.typography.displayLarge,
                color = colors.onBackground,
            )
            Text(
                text = date,
                style = MaterialTheme.typography.titleMedium,
                color = colors.onSurfaceVariant,
            )

            Spacer(Modifier.height(metrics.leftover * 0.25f))

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(pinLength.coerceAtLeast(1)) { index ->
                    Box(
                        modifier =
                            Modifier.size(12.dp)
                                .background(
                                    color =
                                        if (index < pin.length) colors.primary
                                        else colors.outlineVariant,
                                    shape = CircleShape,
                                ),
                    )
                }
            }

            val errorText =
                if (wrong) stringResource(R.string.lock_wrong_pin) else biometricMessage

            Box(modifier = Modifier.height(40.dp), contentAlignment = Alignment.Center) {
                if (errorText != null) {
                    Text(text = errorText, color = colors.error)
                }
            }

            Spacer(Modifier.height(24.dp))

            PinKeypad(
                metrics = metrics,
                bottomLeading = {
                    if (fingerprintEnabled) {
                        Box(
                            modifier =
                                Modifier.size(metrics.keySize)
                                    .clip(CircleShape)
                                    .background(colors.surfaceVariant)
                                    .clickable { launchBiometric() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = stringResource(R.string.lock_fingerprint),
                                tint = colorResource(R.color.primary),
                                modifier = Modifier.size(metrics.keySize * 0.39f),
                            )
                        }
                    } else {
                        Spacer(Modifier.size(metrics.keySize))
                    }
                },
                onDigit = { digit ->
                    if (pin.length < pinLength) {
                        pin += digit
                        wrong = false
                        biometricMessage = null
                    }
                },
                onBackspace = {
                    pin = pin.dropLast(1)
                    wrong = false
                    biometricMessage = null
                },
            )

            Spacer(Modifier.height(metrics.leftover * 0.375f))
        }
    }
}

/**
 * Full-screen PIN setup dialog with the same keypad as the lock screen. The
 * user enters the PIN twice; the second entry confirms it.
 */
@Composable
fun SetPinDialog(onDismiss: () -> Unit, onSetPin: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    var first by remember { mutableStateOf<String?>(null) }
    var wrong by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(pin) {
        if (pin.length == 4) {
            val previous = first
            if (previous == null) {
                first = pin
                pin = ""
            } else if (previous == pin) {
                onSetPin(pin)
            } else {
                wrong = true
                first = null
                pin = ""
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val metrics = pinPadMetrics(maxWidth, maxHeight, headerHeight = 124.dp)

            Column(
                modifier =
                    Modifier.fillMaxSize()
                        .background(
                            Brush.verticalGradient(listOf(colors.surface, colors.background))
                        )
                        .verticalScroll(rememberScrollState())
                        .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(metrics.leftover * 0.5f))

                Text(
                    text =
                        stringResource(
                            if (first == null) R.string.lock_set_title
                            else R.string.lock_confirm_title
                        ),
                    style = MaterialTheme.typography.headlineSmall,
                    color = colors.onBackground,
                )

                Spacer(Modifier.height(24.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    repeat(4) { index ->
                        Box(
                            modifier =
                                Modifier.size(12.dp)
                                    .background(
                                        color =
                                            if (index < pin.length) colors.primary
                                            else colors.outlineVariant,
                                        shape = CircleShape,
                                    ),
                        )
                    }
                }

                Box(modifier = Modifier.height(40.dp), contentAlignment = Alignment.Center) {
                    if (wrong) {
                        Text(text = stringResource(R.string.lock_mismatch), color = colors.error)
                    }
                }

                Spacer(Modifier.height(24.dp))

                PinKeypad(
                    metrics = metrics,
                    bottomLeading = { Spacer(Modifier.size(metrics.keySize)) },
                    onDigit = { digit ->
                        if (pin.length < 4) {
                            pin += digit
                            wrong = false
                        }
                    },
                    onBackspace = {
                        pin = pin.dropLast(1)
                        wrong = false
                    },
                )

                Spacer(Modifier.height(metrics.leftover * 0.5f))
            }
        }
    }
}

private data class PinPadMetrics(
    val keySize: Dp,
    val keyGap: Dp,
    val rowGap: Dp,
    val leftover: Dp,
)

private fun pinPadMetrics(maxWidth: Dp, maxHeight: Dp, headerHeight: Dp): PinPadMetrics {
    val availableWidth = (maxWidth.value - 48f).coerceAtLeast(0f)
    val availableHeight = (maxHeight.value - 48f).coerceAtLeast(0f)
    val widthScale = if (availableWidth > 0f) availableWidth / 272f else 0f
    val heightScale =
        if (availableHeight > headerHeight.value) {
            (availableHeight - headerHeight.value) / 348f
        } else 0f
    val scale = minOf(1f, widthScale, heightScale).coerceAtLeast(0.45f)
    val keySize = (72f * scale).dp
    val keyGap = (28f * scale).dp
    val rowGap = (20f * scale).dp
    val fixedHeight = headerHeight.value + 4f * keySize.value + 3f * rowGap.value
    val leftover = (availableHeight - fixedHeight).coerceAtLeast(0f).dp

    return PinPadMetrics(keySize = keySize, keyGap = keyGap, rowGap = rowGap, leftover = leftover)
}

@Composable
private fun PinKeypad(
    metrics: PinPadMetrics,
    bottomLeading: @Composable () -> Unit,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
) {
    val digitRows =
        listOf(listOf('1', '2', '3'), listOf('4', '5', '6'), listOf('7', '8', '9'))

    digitRows.forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(metrics.keyGap)) {
            row.forEach { digit ->
                KeypadKey(size = metrics.keySize, label = digit.toString()) { onDigit(digit) }
            }
        }
        Spacer(Modifier.height(metrics.rowGap))
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(metrics.keyGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        bottomLeading()
        KeypadKey(size = metrics.keySize, label = "0") { onDigit('0') }
        KeypadKey(
            size = metrics.keySize,
            icon = Icons.AutoMirrored.Filled.Backspace,
            iconContentDescription = stringResource(R.string.lock_backspace),
        ) { onBackspace() }
    }
}

@Composable
private fun KeypadKey(
    size: Dp,
    label: String? = null,
    icon: ImageVector? = null,
    iconContentDescription: String? = null,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme

    Box(
        modifier =
            Modifier.size(size)
                .clip(CircleShape)
                .background(colors.surfaceVariant)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = iconContentDescription,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(size * 0.39f),
            )
        } else {
            Text(
                text = label.orEmpty(),
                style = MaterialTheme.typography.headlineMedium,
                color = colors.onBackground,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun promptFingerprint(
    context: Context,
    onSuccess: () -> Unit,
    onFailed: () -> Unit = {},
    onError: (Int, String) -> Unit = { _, _ -> },
) {
    val activity = context as? FragmentActivity ?: return

    val prompt =
        BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult
                ) {
                    onSuccess()
                }

                override fun onAuthenticationFailed() {
                    onFailed()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onError(errorCode, errString.toString())
                }
            },
        )

    val info =
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(R.string.lock_biometric_title))
            .setSubtitle(activity.getString(R.string.lock_biometric_subtitle))
            .setNegativeButtonText(activity.getString(R.string.btn_cancel))
            .build()

    prompt.authenticate(info)
}
