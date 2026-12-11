package com.jetoh.trackdeck.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.jetoh.trackdeck.core.domain.library.TrackHealth

/** "File missing" or "File damaged" for a flagged track; nothing for a healthy one (spec 002, AC-11). */
@Composable
fun TrackHealth.flagText(): String? =
    when (this) {
        TrackHealth.MISSING -> stringResource(R.string.flag_file_missing)
        TrackHealth.DAMAGED -> stringResource(R.string.flag_file_damaged)
        TrackHealth.OK, TrackHealth.CHECKING -> null
    }

/** "File missing" or "File damaged": an icon and words, never colour alone (NFR-7). */
@Composable
fun FileFlag(
    text: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .padding(top = 4.dp)
                .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_file_problem),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(4.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
    }
}
