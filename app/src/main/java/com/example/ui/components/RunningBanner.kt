package com.example.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.MarqueeAnimationMode
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.theme.PlusJakartaSans

/**
 * Permanent running marquee ticker banner required at the top of the app.
 * Always displays " CATATAN TABUNGAN ROHMAN " scrolling smoothly and continuously.
 */
@Composable
fun PermanentRunningBanner(
    modifier: Modifier = Modifier,
) {
    val ledgerColors = LocalLedgerColors.current
    val bannerLabel = stringResource(R.string.running_banner_text)
    val bannerCd = stringResource(R.string.cd_running_banner)
    val marqueeText = "   ✦   $bannerLabel   ✦   $bannerLabel   ✦   $bannerLabel   ✦   "

    val pulseTransition = rememberInfiniteTransition(label = "banner_pulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "banner_dot_alpha",
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ledgerColors.bannerBackground)
            .semantics { contentDescription = bannerCd }
            .testTag("permanent_running_banner"),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(ledgerColors.bannerDot.copy(alpha = 0.35f)),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .padding(start = 12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(dotAlpha)
                    .background(ledgerColors.bannerText, CircleShape),
            )
            Text(
                text = marqueeText,
                color = ledgerColors.bannerText,
                fontFamily = PlusJakartaSans,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 12.5.sp,
                letterSpacing = 1.6.sp,
                maxLines = 1,
                softWrap = false,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 8.dp)
                    .basicMarquee(
                        iterations = Int.MAX_VALUE,
                        animationMode = MarqueeAnimationMode.Immediately,
                        initialDelayMillis = 0,
                        repeatDelayMillis = 0,
                        velocity = 56.dp,
                    ),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.5.dp)
                .background(ledgerColors.bannerDot.copy(alpha = 0.55f)),
        )
    }
}
