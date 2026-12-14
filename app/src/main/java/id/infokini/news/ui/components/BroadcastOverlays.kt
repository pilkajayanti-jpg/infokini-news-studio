package id.infokini.news.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.viewinterop.AndroidView
import android.widget.ImageView
import android.net.Uri
import androidx.compose.foundation.Image
import id.infokini.news.R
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
                fontSize = 7.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.background(Color(0xD9070F1E), RoundedCornerShape(3.dp)).padding(3.dp)
            )
        }
    }
}

/**
 * Editable lower-third preview. The surrounding canvas remains transparent so this
 * graphic can be composited over footage without a rectangular background.
 */
@Composable
fun BroadcastLowerThirdOverlay(
    template: TvTemplate?,
    headline: String,
    lowerThirdTitle: String,
    lowerThirdSubtitle: String,
    runningText: String,
    reporterPhotoUri: Uri? = null,
    modifier: Modifier = Modifier
) {
    val accent = template?.let { Color(it.accentHex) } ?: Color(0xFF087BFF)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF061B58), Color(0xFF087BFF), Color(0xFF061B58))
                    )
                )
                .border(1.dp, Color(0xFF25D8FF)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .width(108.dp)
                    .height(52.dp)
                    .padding(start = 6.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_infokini_logo),
                    contentDescription = "Logo InfoKini",
                    modifier = Modifier.size(31.dp)
                )
                Spacer(Modifier.width(3.dp))
                Column(verticalArrangement = Arrangement.Center) {
                    Row {
                        Text("info", color = Color(0xFF35D8FF), fontWeight = FontWeight.Black, fontSize = 12.sp)
                        Text("kini", color = Color.White, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                    Text("NEWS", color = Color.White, fontSize = 5.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFF9FCFF), Color(0xFFDCE8F5), Color(0xFFB8CBE0))
                        )
                    )
                    .border(1.dp, Color.White, RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp)),
                contentAlignment = Alignment.CenterStart
            ) {
                if (headline.isNotBlank()) {
                    Text(
                        headline,
                        color = Color(0xFF071A3C),
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = FontWeight.Black,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(78.dp)
                    .height(58.dp)
                    .padding(start = 4.dp, end = 5.dp, top = 2.dp, bottom = 2.dp)
                    .background(Color(0xFF0754D8), RoundedCornerShape(4.dp))
                    .border(2.dp, Color.White, RoundedCornerShape(4.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (reporterPhotoUri != null) {
                    AndroidView(
                        factory = { context -> ImageView(context).apply { scaleType = ImageView.ScaleType.CENTER_CROP } },
                        update = { view -> view.setImageURI(reporterPhotoUri) },
                        modifier = Modifier.size(70.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = "Foto reporter belum dipilih",
                        tint = Color(0xFF06122D),
                        modifier = Modifier.size(47.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color(0xFF06133D), Color(0xFF082B72), Color(0xFF06133D))
                    )
                )
                .border(1.dp, accent),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(82.dp)
                    .height(15.dp)
                    .background(Color(0xFF078DFF)),
                contentAlignment = Alignment.Center
            ) {
                Text("INFO KINI", color = Color.White, fontWeight = FontWeight.Black, fontSize = 6.sp)
            }
            if (lowerThirdTitle.isNotBlank() || lowerThirdSubtitle.isNotBlank()) {
                Text(
                    listOf(lowerThirdTitle, lowerThirdSubtitle).filter { it.isNotBlank() }.joinToString(" • "),
                    color = Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(horizontal = 7.dp)
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            if (runningText.isNotBlank()) {
                Text(
                    runningText,
                    color = Color.White,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).basicMarquee(iterations = Int.MAX_VALUE).padding(end = 6.dp)
                )
            }
        }
    }
}
