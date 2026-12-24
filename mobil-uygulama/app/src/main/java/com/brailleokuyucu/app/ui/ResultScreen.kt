package com.brailleokuyucu.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.brailleokuyucu.app.Messages
import com.brailleokuyucu.app.R
import com.brailleokuyucu.app.recognition.RecognitionResult
import com.brailleokuyucu.app.speech.SpeechState
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ProcessingScreen(onCancel: () -> Unit) {
    // Noktalar sırayla kabarır: 1'den 6'ya bir Braille hücresi yazılıyormuş gibi.
    val phase by rememberInfiniteTransition(label = "hücre").animateFloat(
        initialValue = 0f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(tween(2_000, easing = LinearEasing)),
        label = "nokta",
    )
    Column(
        Modifier.fillMaxSize().background(Ink).safeDrawingPadding().padding(ScreenMargin),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            Modifier.weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        ) {
            BrailleCell(height = 220.dp, color = Paper) { dot -> (phase - (dot - 1)).coerceIn(0f, 1f) }
            Text(
                Messages.PROCESSING,
                Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleLarge,
            )
        }
        SecondaryButton("İptal et", onCancel, Modifier.fillMaxWidth())
    }
}

@Composable
fun ResultScreen(
    result: RecognitionResult,
    elapsedMs: Long,
    speech: SpeechState,
    onToggleReading: () -> Unit,
    onReadFromStart: () -> Unit,
    onNewPhoto: () -> Unit,
    onInstallVoice: () -> Unit,
) {
    val scroll = rememberScrollState()
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }

    // Okunan satır görünür alanın üst üçte birinde kalsın.
    LaunchedEffect(speech.currentWord?.first) {
        val word = speech.currentWord?.first ?: return@LaunchedEffect
        val textLayout = layout ?: return@LaunchedEffect
        val offset = word.coerceAtMost(textLayout.layoutInput.text.length)
        val lineTop = textLayout.getLineTop(textLayout.getLineForOffset(offset))
        scroll.animateScrollTo((lineTop - scroll.viewportSize / 3f).roundToInt().coerceAtLeast(0))
    }

    val text = buildAnnotatedString {
        append(result.text)
        result.uncertainRanges.forEach {
            addStyle(
                SpanStyle(color = Alert, textDecoration = TextDecoration.Underline),
                it.first, it.last + 1,
            )
        }
        speech.currentWord?.let {
            val end = (it.last + 1).coerceAtMost(result.text.length)
            if (it.first < end) addStyle(SpanStyle(color = Ink, background = Signal), it.first, end)
        }
    }

    ScreenFrame(
        action = {
            ActionSlab(
                when {
                    speech.isReading -> "Durdur"
                    speech.resumeAt > 0 -> "Devam et"
                    else -> "Sesli oku"
                },
                onToggleReading,
            ) {
                val icon = if (speech.isReading) R.drawable.ic_pause else R.drawable.ic_play
                Icon(painterResource(icon), null, Modifier.size(40.dp))
            }
        },
    ) {
        ScreenTitle("Okunan metin", Modifier.padding(top = 20.dp, bottom = 4.dp))
        Messages.noticeFor(result)?.let { Notice(it, Modifier.fillMaxWidth()) }
        SpeechProblem(speech.availability, onInstallVoice)

        // Kutu boş yeri doldurur; düğmeler metin kısa da olsa hep ekranın altında kalır.
        Box(Modifier.weight(1f).fillMaxWidth()) {
            SelectionContainer {
                Text(
                    text,
                    Modifier.verticalScroll(scroll).semantics { liveRegion = LiveRegionMode.Polite },
                    style = ReadingStyle,
                    onTextLayout = { layout = it },
                )
            }
        }

        Text(
            summary(result, elapsedMs),
            style = MaterialTheme.typography.bodyMedium,
            color = PaperDim,
        )
        ToolRow {
            SecondaryButton("Baştan oku", onReadFromStart, Modifier.weight(1f).fillMaxHeight(), R.drawable.ic_restart)
            SecondaryButton("Yeni sayfa", onNewPhoto, Modifier.weight(1f).fillMaxHeight(), R.drawable.ic_page)
        }
    }
}

@Composable
private fun SpeechProblem(availability: SpeechState.Availability, onInstallVoice: () -> Unit) {
    val problem = when (availability) {
        SpeechState.Availability.NO_TURKISH_VOICE -> "Telefonda Türkçe ses yüklü değil."
        SpeechState.Availability.NO_ENGINE -> "Telefonda konuşma motoru bulunamadı."
        else -> return
    }
    Notice(problem, Modifier.fillMaxWidth(), color = Alert)
    if (availability == SpeechState.Availability.NO_TURKISH_VOICE) {
        SecondaryButton("Türkçe sesi yükle", onInstallVoice, Modifier.fillMaxWidth())
    }
}

private fun summary(result: RecognitionResult, elapsedMs: Long): String {
    val seconds = String.format(Locale("tr"), "%.1f saniye", elapsedMs / 1000.0)
    val confidence = result.confidence?.let { "Güven: yüzde ${(it * 100).roundToInt()}" }
        ?: "Güven bilgisi yok"
    return "$confidence. Süre: $seconds."
}
