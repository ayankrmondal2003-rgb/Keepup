package com.ayan.keepup.debug

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ayan.keepup.R
import com.ayan.keepup.core.designsystem.theme.StoicColors
import com.ayan.keepup.core.designsystem.theme.StoicTheme
import com.ayan.keepup.core.designsystem.theme.StoicType

/**
 * Debug builds only: the real launcher icon (`R.mipmap.ic_launcher`), drawn by Android itself with
 * this phone's icon mask, at home-screen sizes on a light and a dark background, plus a themed
 * (Android 13+) version made from its monochrome layer. Nothing on the home screen is touched.
 * `adb shell am start -n com.ayan.keepup/.debug.IconPreviewActivity`
 */
class IconPreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { StoicTheme { IconPreview() } }
    }
}

@Composable
private fun IconPreview() {
    Column(
        Modifier
            .fillMaxSize()
            .background(StoicColors.Background)
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text("App icon · this phone's mask", style = StoicType.SectionTitle, color = StoicColors.Ink)
        IconRow("On a light home", Color(0xFFE9E4DA), Color(0xFF252D26))
        IconRow("On a dark home", Color(0xFF1E2420), Color(0xFFF0F3ED))
        if (Build.VERSION.SDK_INT >= 33) {
            ThemedRow("Themed, light", background = Color(0xFFDCE7D4), symbol = Color(0xFF2B3B2E))
            ThemedRow("Themed, dark", background = Color(0xFF2B3B2E), symbol = Color(0xFFC9DCC1))
        }
    }
}

@Composable
private fun IconRow(label: String, home: Color, text: Color) {
    val context = LocalContext.current
    Column(
        Modifier
            .fillMaxWidth()
            .background(home)
            .padding(14.dp),
    ) {
        Text(label, style = StoicType.Label, color = text)
        Row(
            Modifier.padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            for (size in listOf(108.dp, 72.dp, 56.dp, 40.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    DrawableImage(remember { context.getDrawable(R.mipmap.ic_launcher)!! }, size)
                    Text("Stoic", style = StoicType.Label, color = text, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
}

@Composable
private fun ThemedRow(label: String, background: Color, symbol: Color) {
    if (Build.VERSION.SDK_INT < 33) return
    val context = LocalContext.current
    val themed = remember {
        val icon = context.getDrawable(R.mipmap.ic_launcher) as AdaptiveIconDrawable
        val monochrome = icon.monochrome!!.mutate().apply { setTint(symbol.toArgb()) }
        AdaptiveIconDrawable(ColorDrawable(background.toArgb()), monochrome)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        DrawableImage(themed, 72.dp)
        Text(label, style = StoicType.Label, color = StoicColors.Muted)
    }
}

/** Draws a Drawable into a bitmap of [size], as a launcher does. */
@Composable
private fun DrawableImage(drawable: Drawable, size: Dp) {
    val px = with(LocalDensity.current) { size.roundToPx() }
    val bitmap = remember(drawable, px) {
        Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888).also { bitmap ->
            drawable.setBounds(0, 0, px, px)
            drawable.draw(Canvas(bitmap))
        }
    }
    Image(bitmap.asImageBitmap(), contentDescription = null, modifier = Modifier.size(size))
}
