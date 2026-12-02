package id.infokini.news.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import id.infokini.news.R
import id.infokini.news.data.model.SportsOverlayState
import id.infokini.news.data.model.TvTemplate
import id.infokini.news.ui.theme.BroadcastRed
import id.infokini.news.ui.theme.CyanBroadcast
import id.infokini.news.ui.theme.CyanLight
import id.infokini.news.ui.theme.NavyDeep
import id.infokini.news.ui.theme.NavyPrimary
import id.infokini.news.ui.theme.NavySurface
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun InfoKiniBroadcastHeaderBug(
    modifier: Modifier = Modifier,
    showClock: Boolean = true
) {
    var clockText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }

    LaunchedEffect(showClock) {
        val timeFmt = SimpleDateFormat("HH:mm:ss", Locale("id", "ID"))
        val dateFmt = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))
        while (true) {
            val now = Date()
            clockText = "${timeFmt.format(now)} WIB"
            dateText = dateFmt.format(now)
            delay(1000L)
        }
    }

    Column(modifier = modifier, horizontalAlignment = Alignment.End) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(4.dp))
                .background(NavyPrimary.copy(alpha = 0.90f))
                .border(1.dp, CyanBroadcast.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(
                painter = painterResource(id = R.drawable.ic_infokini_logo),
                contentDescription = "Logo InfoKini",
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "INFOKINI TV",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp
            )
        }
        if (showClock && clockText.isNotEmpty()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "$dateText · $clockText",
                color = CyanLight,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .background(NavyDeep.copy(alpha = 0.85f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
fun BroadcastLowerThirdOverlay(
    template: TvTemplate,
    headline: String,
    lowerThirdTitle: String,
    lowerThirdSubtitle: String,
    runningText: String,
    modifier: Modifier = Modifier
) {
    val accent = Color(template.accentHex)
    Column(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp)) {
            Box(
                modifier = Modifier
                    .background(accent, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = template.badgeText,
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                )
            }
            if (headline.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    NavyPrimary.copy(alpha = 0.96f),
                                    NavySurface.copy(alpha = 0.90f)
                                )
                            )
                        )
                        .border(1.dp, accent.copy(alpha = 0.5f))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = headline,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (lowerThirdTitle.isNotBlank() || lowerThirdSubtitle.isNotBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.White.copy(alpha = 0.95f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(18.dp)
                            .background(accent)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        if (lowerThirdTitle.isNotBlank()) {
                            Text(
                                text = lowerThirdTitle,
                                color = NavyDeep,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (lowerThirdSubtitle.isNotBlank()) {
                            Text(
                                text = lowerThirdSubtitle,
                                color = Color(0xFF475569),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
        if (runningText.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            BroadcastRunningTextTicker(text = runningText)
        }
    }
}

@Composable
fun BroadcastRunningTextTicker(text: String, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "ticker")
    val shift by transition.animateFloat(
        initialValue = 1f,
        targetValue = -1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "ticker_shift"
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(26.dp)
            .background(NavyDeep.copy(alpha = 0.95f))
            .border(0.5.dp, CyanBroadcast.copy(alpha = 0.4f)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .background(CyanBroadcast)
                .padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = "INFO KINI",
                color = NavyDeep,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .clipToBounds()
                .padding(horizontal = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = text,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.offset {
                    IntOffset(x = (shift * 420f).roundToInt(), y = 0)
                }
            )
        }
    }
}

@Composable
fun FootballScorebugOverlay(
    state: SportsOverlayState,
    modifier: Modifier = Modifier
) {
    if (!state.showSportsOverlay) return
    val minutes = state.matchSeconds / 60
    val seconds = state.matchSeconds % 60
    val clockFormatted = String.format(Locale.US, "%02d:%02d", minutes, seconds)

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(NavyDeep.copy(alpha = 0.94f))
                .border(1.dp, CyanBroadcast.copy(alpha = 0.65f), RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (state.competitionLogoUri != null) {
                Image(
                    painter = rememberAsyncImagePainter(state.competitionLogoUri),
                    contentDescription = "Logo Kompetisi",
                    modifier = Modifier.size(18.dp).clip(RoundedCornerShape(3.dp)),
                    contentScale = ContentScale.Crop
                )
            }
            Text(
                text = state.period.label,
                color = CyanLight,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = clockFormatted,
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .background(CyanBroadcast.copy(alpha = 0.22f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 5.dp, vertical = 1.dp)
            )
            if (state.homeLogoUri != null) {
                Image(
                    painter = rememberAsyncImagePainter(state.homeLogoUri),
                    contentDescription = "Logo Tuan Rumah",
                    modifier = Modifier.size(18.dp),
                    contentScale = ContentScale.Crop
                )
            }
            Text(
                text = state.homeTeamName.take(10).uppercase(),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${state.homeScore} - ${state.awayScore}",
                color = NavyDeep,
                fontSize = 12.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier
                    .background(CyanBroadcast, RoundedCornerShape(4.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            )
            Text(
                text = state.awayTeamName.take(10).uppercase(),
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
            if (state.awayLogoUri != null) {
                Image(
                    painter = rememberAsyncImagePainter(state.awayLogoUri),
                    contentDescription = "Logo Tim Tamu",
                    modifier = Modifier.size(18.dp),
                    contentScale = ContentScale.Crop
                )
            }
        }
        if (state.homeYellowCards + state.awayYellowCards + state.homeRedCards + state.awayRedCards > 0) {
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                modifier = Modifier
                    .background(NavyPrimary.copy(alpha = 0.85f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "${state.homeTeamName}: K ${state.homeYellowCards} | M ${state.homeRedCards}",
                    color = Color(0xFFFDE047),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${state.awayTeamName}: K ${state.awayYellowCards} | M ${state.awayRedCards}",
                    color = BroadcastRed.copy(alpha = 0.9f),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun StudioBrandingFooter(modifier: Modifier = Modifier) {
    Text(
        text = "InfoKini Studio powered by Wandi Azis",
        color = Color(0xFF94A3B8),
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        modifier = modifier
    )
}
