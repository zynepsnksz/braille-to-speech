package com.brailleokuyucu.app.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.brailleokuyucu.app.R

val ScreenMargin = 20.dp

/**
 * Tüm ekranların ortak iskeleti. [action] kenar boşluğu almaz: ana işlem her ekranda aynı yerde,
 * alt kenarın tamamındadır ve ekrana bakmadan bulunabilir.
 */
@Composable
fun ScreenFrame(
    action: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) = Column(
    Modifier.fillMaxSize().background(Ink).windowInsetsPadding(
        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
    ),
) {
    Column(
        Modifier.weight(1f).fillMaxWidth().padding(horizontal = ScreenMargin).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
    action()
}

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) = Text(
    text,
    modifier.semantics { heading() },
    style = MaterialTheme.typography.titleLarge,
    color = Paper,
)

/** Ekranın altını, sistem çubuğunun arkası dahil, boydan boya kaplayan ana işlem. */
@Composable
fun ActionSlab(text: String, onClick: () -> Unit, symbol: (@Composable () -> Unit)? = null) {
    val systemBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp + systemBar),
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        contentPadding = PaddingValues(
            start = ScreenMargin, end = ScreenMargin, top = 16.dp, bottom = 16.dp + systemBar,
        ),
    ) {
        symbol?.invoke()
        Text(
            text,
            Modifier.padding(start = if (symbol != null) 16.dp else 0.dp),
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
    }
}

/** @param active açık kalan bir özelliği (ör. ışık) dolu renkle gösterir */
@Composable
fun SecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true,
    active: Boolean = false,
) = OutlinedButton(
    onClick = onClick,
    modifier = modifier.heightIn(min = 60.dp),
    enabled = enabled,
    shape = RoundedCornerShape(16.dp),
    border = BorderStroke(1.dp, if (active) Paper else Line),
    colors = ButtonDefaults.outlinedButtonColors(
        containerColor = if (active) Paper else InkRaised,
        contentColor = if (active) Ink else Paper,
        disabledContentColor = PaperDim,
    ),
    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
) {
    val label = @Composable {
        Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
    when {
        icon == null -> label()
        // Büyük yazıda simge üste çıkar; yan yana kalsa kelimeler ortadan bölünür.
        LocalDensity.current.fontScale > 1.3f -> Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(painterResource(icon), null, Modifier.size(28.dp))
            label()
        }
        else -> {
            Icon(painterResource(icon), null, Modifier.padding(end = 10.dp).size(24.dp))
            label()
        }
    }
}

/** Ana işlemin hemen üstündeki, eş yükseklikte yardımcı düğmeler. */
@Composable
fun ToolRow(content: @Composable RowScope.() -> Unit) = Row(
    Modifier.fillMaxWidth().height(IntrinsicSize.Min),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    content = content,
)

/** Değiştiğinde TalkBack'in kendiliğinden okuduğu bilgi kutusu. */
@Composable
fun Notice(text: String, modifier: Modifier = Modifier, color: Color = Paper) = Surface(
    modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    color = InkRaised,
    shape = RoundedCornerShape(12.dp),
) {
    Row(
        Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(painterResource(R.drawable.ic_info), null, Modifier.size(24.dp), tint = color)
        Text(text, color = color, style = MaterialTheme.typography.bodyMedium)
    }
}
/**
 * Altı noktalı Braille hücresi. [raised] 1-6 arası nokta numaralarıdır; sol sütun 1-2-3,
 * sağ sütun 4-5-6. [level] hareketli kullanım için noktanın kabarıklığını (0..1) verir.
 */
@Composable
fun BrailleCell(
    height: Dp,
    color: Color,
    modifier: Modifier = Modifier,
    level: (dot: Int) -> Float,
) = Canvas(modifier.size(width = height * 0.64f, height = height)) {
    val pitch = size.height * 0.36f
    val left = (size.width - pitch) / 2
    val top = (size.height - 2 * pitch) / 2
    for (dot in 1..6) {
        val column = (dot - 1) / 3
        val row = (dot - 1) % 3
        val amount = level(dot)
        drawCircle(
            color = color.copy(alpha = 0.35f + 0.65f * amount),
            radius = pitch * (0.13f + 0.23f * amount),
            center = Offset(left + column * pitch, top + row * pitch),
        )
    }
}

@Composable
fun BrailleCell(height: Dp, color: Color, raised: Set<Int>, modifier: Modifier = Modifier) =
    BrailleCell(height, color, modifier) { if (it in raised) 1f else 0f }
