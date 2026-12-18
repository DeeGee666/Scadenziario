package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.DeadlineStatus
import com.example.domain.StatusLabelKind
import com.example.domain.StatusSeverity
import com.example.ui.theme.LocalStatusColors

@Composable
fun StatusBadge(
    status: DeadlineStatus,
    modifier: Modifier = Modifier,
) {
    val palette = LocalStatusColors.current.forSeverity(status.severity)
    val icon = when (status.severity) {
        StatusSeverity.RED -> Icons.Rounded.ErrorOutline
        StatusSeverity.AMBER -> Icons.Rounded.Schedule
        StatusSeverity.GREEN -> Icons.Rounded.CheckCircleOutline
    }
    val labelText = statusLabelResourceText(status.labelKind)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(8.dp),
        color = palette.bg,
        contentColor = palette.content,
        border = BorderStroke(1.dp, palette.border),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = palette.content,
            )
            Text(
                text = labelText,
                style = MaterialTheme.typography.labelMedium,
                color = palette.content,
            )
        }
    }
}

@Composable
fun statusLabelResourceText(labelKind: StatusLabelKind): String =
    when (labelKind) {
        StatusLabelKind.ExpiredYesterday -> stringResource(R.string.status_expired_yesterday)
        is StatusLabelKind.ExpiredDaysAgo -> stringResource(R.string.status_expired_days_ago, labelKind.days)
        StatusLabelKind.DueToday -> stringResource(R.string.status_due_today)
        StatusLabelKind.DueTomorrow -> stringResource(R.string.status_due_tomorrow)
        is StatusLabelKind.DueInDays -> stringResource(R.string.status_due_in_days, labelKind.days)
    }

@Composable
fun statusSpokenText(labelKind: StatusLabelKind): String =
    when (labelKind) {
        StatusLabelKind.ExpiredYesterday -> stringResource(R.string.talkback_status_expired_yesterday)
        is StatusLabelKind.ExpiredDaysAgo -> stringResource(R.string.talkback_status_expired_days_ago, labelKind.days)
        StatusLabelKind.DueToday -> stringResource(R.string.talkback_status_due_today)
        StatusLabelKind.DueTomorrow -> stringResource(R.string.talkback_status_due_tomorrow)
        is StatusLabelKind.DueInDays -> stringResource(R.string.talkback_status_due_in_days, labelKind.days)
    }
