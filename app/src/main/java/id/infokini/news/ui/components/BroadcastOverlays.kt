package id.infokini.news.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.infokini.news.data.model.TvTemplate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun InfoKiniBroadcastHeaderBug(modifier: Modifier = Modifier, showClock: Boolean = true) {
    Column(modifier, horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier
                .background(Color(0xE60B162C), RoundedCornerShape(6.dp))
                .border(1.dp, Color(0xFF06B6D4), RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("INFO", color = Color.White, fontWeight = FontWeight.Black, fontSize = 11.sp)
            Text("KINI", color = Color(0xFF67E8F9), fontWeight = FontWeight.Black, fontSize = 11.sp)
            Text(" TV", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 9.sp)
        }
        if (showClock) {
            Text(
                SimpleDateFormat("dd MMM yyyy • HH:mm", Locale("id", "ID")).format(Date()) + " WIB",
                color = Color(0xFF67E8F9),
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.background(Color(0xD9070F1E), RoundedCornerShape(3.dp)).padding(3.dp)
            )
        }
    }
}

@Composable
fun BroadcastLowerThirdOverlay(
    template: TvTemplate?,
    headline: String,
    lowerThirdTitle: String,
    lowerThirdSubtitle: String,
    runningText: String,
    modifier: Modifier = Modifier
) {
    val accent = template?.let { Color(it.accentHex) } ?: Color(0xFF06B6D4)
    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(0.dp)) {
        if (template?.badgeText?.isNotBlank() == true) {
            Text(
                (if (template == TvTemplate.BREAKING_NEWS || template == TvTemplate.LAPORAN_LANGSUNG) "● " else "") + template!!.badgeText,
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.Black,
                modifier = Modifier.background(accent, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        if (headline.isNotBlank()) {
            Text(
                headline,
                color = Color.White,
                fontSize = 14.sp,
                lineHeight = 17.sp,
                fontWeight = FontWeight.Black,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().background(Color(0xEE0B162C))
                    .border(width = 1.dp, color = accent)
                    .padding(horizontal = 9.dp, vertical = 6.dp)
            )
        }
        if (lowerThirdTitle.isNotBlank() || lowerThirdSubtitle.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth().background(Color(0xF2F8FAFC))
                    .padding(horizontal = 9.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(lowerThirdTitle, color = Color(0xFF0B162C), fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                if (lowerThirdSubtitle.isNotBlank()) {
                    Text("• $lowerThirdSubtitle", color = Color(0xFF334155), fontSize = 9.sp, maxLines = 1)
                }
            }
        }
        if (runningText.isNotBlank()) {
            Text(
                runningText,
                color = Color.White,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().basicMarquee(iterations = Int.MAX_VALUE)
                    .background(Color(0xF5070F1E))
                    .padding(horizontal = 8.dp, vertical = 5.dp)
            )
        }
    }
}
