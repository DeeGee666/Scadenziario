package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.SummaryCounts
import com.example.ui.theme.LocalStatusColors
import com.example.ui.theme.StatusPalette

@Composable
fun SummaryCardsRow(
    counts: SummaryCounts,
    modifier: Modifier = Modifier,
) {
    val statusColors = LocalStatusColors.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SummaryStatCard(
            title = stringResource(R.string.group_expired),
            count = counts.expired,
            icon = Icons.Rounded.ErrorOutline,
            palette = statusColors.red,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("summary_card_expired"),
        )
        SummaryStatCard(
            title = stringResource(R.string.group_within_30_days),
            count = counts.within30Days,
            icon = Icons.Rounded.Schedule,
            palette = statusColors.amber,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("summary_card_within_30"),
        )
        SummaryStatCard(
            title = stringResource(R.string.group_later),
            count = counts.later,
            icon = Icons.Rounded.CheckCircleOutline,
            palette = statusColors.green,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .testTag("summary_card_later"),
        )
    }
}

@Composable
private fun SummaryStatCard(
    title: String,
    count: Int,
    icon: ImageVector,
    palette: StatusPalette,
    modifier: Modifier = Modifier,
) {
    val spoken = stringResource(R.string.summary_card_content_description, title, count)
    Surface(
        modifier = modifier.semantics(mergeDescendants = true) {
            contentDescription = spoken
        },
        shape = RoundedCornerShape(14.dp),
        color = palette.bg,
        contentColor = palette.content,
        border = BorderStroke(1.dp, palette.border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = palette.content,
                )
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    color = palette.content,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = palette.content,
            )
        }
    }
}
