package org.movzx.dibella.ui.components

import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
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
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme

    val time = remember { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()) }
    val date = remember { SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date()) }

    LaunchedEffect(fingerprintEnabled) {
        if (fingerprintEnabled) promptFingerprint(context, onUnlock)
    }

    LaunchedEffect(pin, pinLength) {
        if (pinLength > 0 && pin.length == pinLength) {
            if (onVerify(pin)) onUnlock()
            else {
                wrong = true
                pin = ""
            }
        }
    }

    Column(
        modifier =
            Modifier.fillMaxSize()
                .background(
                    Brush.verticalGradient(listOf(colors.surface, colors.background))
                )
                .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(0.6f))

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

        Spacer(Modifier.weight(0.4f))

        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(pinLength.coerceAtLeast(1)) { index ->
                Box(
                    modifier =
                        Modifier.size(12.dp)
                            .background(
                                color =
                                    if (index < pin.length) colors.primary else colors.outlineVariant,
                                shape = CircleShape,
                            ),
                )
            }
        }

        Box(
            modifier = Modifier.height(24.dp).padding(top = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (wrong) {
                Text(text = stringResource(R.string.lock_wrong_pin), color = colors.error)
            }
        }

        Spacer(Modifier.height(24.dp))

        listOf(listOf('1', '2', '3'), listOf('4', '5', '6'), listOf('7', '8', '9')).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                row.forEach { digit ->
                    KeypadKey(label = digit.toString()) {
                        if (pin.length < pinLength) {
                            pin += digit
                            wrong = false
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (fingerprintEnabled) {
                Box(
                    modifier =
                        Modifier.size(72.dp)
                            .clip(CircleShape)
                            .background(colors.surfaceVariant)
                            .clickable { promptFingerprint(context, onUnlock) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Fingerprint,
                        contentDescription = stringResource(R.string.lock_fingerprint),
                        tint = colors.secondary,
                        modifier = Modifier.size(28.dp),
                    )
                }
            } else {
                Spacer(Modifier.size(72.dp))
            }
            KeypadKey(label = "0") {
                if (pin.length < pinLength) {
                    pin += '0'
                    wrong = false
                }
            }
            KeypadKey(icon = Icons.AutoMirrored.Filled.Backspace) {
                pin = pin.dropLast(1)
                wrong = false
            }
        }

        Spacer(Modifier.weight(0.6f))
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
        Column(
            modifier =
                Modifier.fillMaxSize()
                    .background(Brush.verticalGradient(listOf(colors.surface, colors.background)))
                    .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.5f))

            Text(
                text =
                    stringResource(
                        if (first == null) R.string.lock_set_title else R.string.lock_confirm_title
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

            Box(
                modifier = Modifier.height(24.dp).padding(top = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (wrong) {
                    Text(text = stringResource(R.string.lock_mismatch), color = colors.error)
                }
            }

            Spacer(Modifier.height(24.dp))

            listOf(listOf('1', '2', '3'), listOf('4', '5', '6'), listOf('7', '8', '9')).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(28.dp)) {
                    row.forEach { digit ->
                        KeypadKey(label = digit.toString()) {
                            if (pin.length < 4) {
                                pin += digit
                                wrong = false
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(28.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.size(72.dp))
                KeypadKey(label = "0") {
                    if (pin.length < 4) {
                        pin += '0'
                        wrong = false
                    }
                }
                KeypadKey(icon = Icons.AutoMirrored.Filled.Backspace) {
                    pin = pin.dropLast(1)
                    wrong = false
                }
            }

            Spacer(Modifier.weight(0.5f))
        }
    }
}

@Composable
private fun KeypadKey(label: String? = null, icon: ImageVector? = null, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme

    Box(
        modifier =
            Modifier.size(72.dp)
                .clip(CircleShape)
                .background(colors.surfaceVariant)
                .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(28.dp),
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

private fun promptFingerprint(context: android.content.Context, onSuccess: () -> Unit) {
    val activity = context as? FragmentActivity ?: return

    val prompt =
        BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            },
        )

    val info =
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(activity.getString(R.string.lock_fingerprint))
            .setNegativeButtonText("Cancel")
            .build()

    prompt.authenticate(info)
}