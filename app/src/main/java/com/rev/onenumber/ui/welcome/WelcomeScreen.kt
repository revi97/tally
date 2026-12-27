package com.rev.onenumber.ui.welcome

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rev.onenumber.data.AppCurrency
import com.rev.onenumber.data.ReminderTime
import com.rev.onenumber.reminder.ReminderScheduler
import com.rev.onenumber.reminder.ReminderWorker
import com.rev.onenumber.ui.components.CurrencyPickerSheet
import com.rev.onenumber.ui.theme.OneNumberTheme

private enum class WelcomePickerTarget {
    LOCAL,
    ADDING
}

@Composable
fun WelcomeScreen(
    localCurrency: AppCurrency,
    addingCurrency: AppCurrency,
    reminderTime: ReminderTime,
    onSetLocalCurrency: (AppCurrency) -> Unit,
    onSetAddingCurrency: (AppCurrency) -> Unit,
    onSetReminderEnabled: (Boolean) -> Unit,
    onMarkNotificationPermissionAsked: () -> Unit,
    onSuppressNextLock: () -> Unit,
    onFinish: () -> Unit
) {
    val context = LocalContext.current
    var stepIndex by remember { mutableIntStateOf(0) }
    var activePicker by remember { mutableStateOf<WelcomePickerTarget?>(null) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            ReminderWorker.ensureChannel(context)
            onSetReminderEnabled(true)
            ReminderScheduler.scheduleDaily(context, reminderTime.hour, reminderTime.minute)
        }
        onFinish()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Tally",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                TextButton(
                    onClick = onFinish,
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(
                        text = "Skip",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.Center
            ) {
                when (stepIndex) {
                    0 -> {
                        Text(
                            text = "Track daily spends cleanly",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "One monthly number at a glance, fast logging with decimals, payment method, and what you paid for.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(28.dp))
                        WelcomeInfoCard(
                            title = "Local currency (Home)",
                            value = "${localCurrency.symbol} · ${localCurrency.displayName} (${localCurrency.code})",
                            caption = "Used for Spent this month, balance, and History · Tap to change",
                            onClick = { activePicker = WelcomePickerTarget.LOCAL }
                        )
                    }

                    1 -> {
                        Text(
                            text = "Two clear currencies",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Choose how you enter new spends without changing your saved totals or older spends.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        WelcomeInfoCard(
                            title = "Local currency (Home)",
                            value = "${localCurrency.symbol} · ${localCurrency.code}",
                            caption = "Everything on Home, totals, and older spends stays in your local currency.",
                            onClick = { activePicker = WelcomePickerTarget.LOCAL }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        WelcomeInfoCard(
                            title = "Adding currency",
                            value = "${addingCurrency.symbol} · ${addingCurrency.code}",
                            caption = "Used only when entering a spend or adding money, then converted live into ${localCurrency.code}. Tap to change.",
                            onClick = { activePicker = WelcomePickerTarget.ADDING }
                        )
                    }

                    else -> {
                        Text(
                            text = "Daily spend check-in",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Get one calm notification at ${reminderTime.formatLabel()} so you never forget to log a spend. You can change the time anytime in Settings.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        WelcomeInfoCard(
                            title = "Check-in schedule",
                            value = "Daily at ${reminderTime.formatLabel()}",
                            caption = "Stored offline on your phone in SQLite with live rate snapshots on launch.",
                            onClick = null
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(3) { idx ->
                        val active = idx == stepIndex
                        Box(
                            modifier = Modifier
                                .size(width = if (active) 20.dp else 8.dp, height = 8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (active) {
                                        MaterialTheme.colorScheme.onBackground
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    }
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                if (stepIndex < 2) {
                    Button(
                        onClick = { stepIndex += 1 },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Text(
                            text = "Next",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                } else {
                    Button(
                        onClick = {
                            onMarkNotificationPermissionAsked()
                            if (
                                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                !ReminderWorker.hasPostNotificationPermission(context)
                            ) {
                                onSuppressNextLock()
                                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                ReminderWorker.ensureChannel(context)
                                onSetReminderEnabled(true)
                                ReminderScheduler.scheduleDaily(
                                    context,
                                    reminderTime.hour,
                                    reminderTime.minute
                                )
                                onFinish()
                            }
                        },
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OneNumberTheme.colors.credit,
                            contentColor = OneNumberTheme.colors.onCredit
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                    ) {
                        Text(
                            text = "Allow reminders & start",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    TextButton(
                        onClick = onFinish,
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    ) {
                        Text(
                            text = "Maybe later",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    val picker = activePicker
    if (picker != null) {
        val current = if (picker == WelcomePickerTarget.LOCAL) localCurrency else addingCurrency
        val title = if (picker == WelcomePickerTarget.LOCAL) {
            "Local currency (Home)"
        } else {
            "Adding currency"
        }
        CurrencyPickerSheet(
            title = title,
            selectedCurrency = current,
            priorityCodes = listOf(localCurrency.code, addingCurrency.code),
            onSelect = { selected ->
                if (picker == WelcomePickerTarget.LOCAL) {
                    onSetLocalCurrency(selected)
                } else {
                    onSetAddingCurrency(selected)
                }
                activePicker = null
            },
            onDismiss = { activePicker = null }
        )
    }
}

@Composable
private fun WelcomeInfoCard(
    title: String,
    value: String,
    caption: String,
    onClick: (() -> Unit)?
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
