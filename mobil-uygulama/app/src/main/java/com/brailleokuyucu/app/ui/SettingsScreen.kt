package com.brailleokuyucu.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.brailleokuyucu.app.ConnectionTest
import com.brailleokuyucu.app.R
import com.brailleokuyucu.app.settings.AppSettings
import com.brailleokuyucu.app.settings.Source
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    settings: AppSettings,
    connectionTest: ConnectionTest?,
    onChange: (AppSettings.() -> AppSettings) -> Unit,
    onTestConnection: () -> Unit,
    onPreviewRate: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        Modifier.fillMaxSize().background(Ink).safeDrawingPadding(),
    ) {
        Row(
            Modifier.padding(start = 6.dp, top = 8.dp, end = ScreenMargin),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onBack, Modifier.size(56.dp)) {
                Icon(painterResource(R.drawable.ic_back), "Kameraya dön", Modifier.size(28.dp), tint = Paper)
            }
            ScreenTitle("Ayarlar", Modifier.padding(start = 4.dp))
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = ScreenMargin).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Section("Seslendirme")
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).toggleable(
                    value = settings.readAutomatically,
                    role = Role.Switch,
                    onValueChange = { onChange { copy(readAutomatically = it) } },
                ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Sonucu kendiliğinden oku",
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Switch(checked = settings.readAutomatically, onCheckedChange = null)
            }
            RateSlider(settings.speechRate, { onChange { copy(speechRate = it) } }, onPreviewRate)

            HorizontalDivider(Modifier.padding(top = 12.dp))
            Section("Fotoğrafı okuyan")
            Column(Modifier.selectableGroup()) {
                SourceOption(
                    "Bu telefon",
                    "İnternet gerekmez, fotoğraf telefondan çıkmaz.",
                    selected = settings.source == Source.DEVICE,
                ) { onChange { copy(source = Source.DEVICE) } }
                SourceOption(
                    "Sunucu",
                    "Fotoğraf yazdığınız adrese gönderilir.",
                    selected = settings.source == Source.SERVER,
                ) { onChange { copy(source = Source.SERVER) } }
                SourceOption(
                    "Örnek mod",
                    "Fotoğraf okunmaz, hazır bir metin gösterilir.",
                    selected = settings.source == Source.DEMO,
                ) { onChange { copy(source = Source.DEMO) } }
            }
            if (settings.source == Source.SERVER) {
                // Metin alanı kendi değerini tutar; kaydedilen değer onu geriden izler.
                var address by remember { mutableStateOf(settings.serverAddress) }
                OutlinedTextField(
                    value = address,
                    onValueChange = {
                        address = it
                        onChange { copy(serverAddress = it) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Sunucu adresi") },
                    supportingText = { Text("Örnek: 192.168.1.20:8000") },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                    ),
                )
                val running = connectionTest is ConnectionTest.Running
                SecondaryButton(
                    if (running) "Deneniyor" else "Bağlantıyı dene",
                    onTestConnection,
                    Modifier.fillMaxWidth(),
                    enabled = !running,
                )
                if (connectionTest is ConnectionTest.Done) {
                    Notice(
                        connectionTest.message,
                        Modifier.fillMaxWidth(),
                        color = if (connectionTest.ok) Paper else Alert,
                    )
                }
            }
        }
    }
}

@Composable
private fun Section(title: String) = Text(
    title,
    Modifier.padding(top = 12.dp).semantics { heading() },
    style = MaterialTheme.typography.titleMedium,
    color = Paper,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RateSlider(rate: Float, onChange: (Float) -> Unit, onFinished: () -> Unit) {
    val label = String.format(Locale("tr"), "%.2f kat", rate)
    Row(Modifier.fillMaxWidth()) {
        Text("Okuma hızı", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
    Slider(
        value = rate,
        onValueChange = { onChange((it * 4).roundToInt() / 4f) },
        onValueChangeFinished = onFinished,
        valueRange = 0.5f..2.5f,
        steps = 7, // çeyrek adımlar
        track = {
            SliderDefaults.Track(
                it,
                colors = SliderDefaults.colors(
                    inactiveTrackColor = Line.copy(alpha = 0.6f),
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent,
                ),
                drawStopIndicator = null,
            )
        },
        modifier = Modifier.semantics {
            contentDescription = "Okuma hızı"
            stateDescription = label
        },
    )
}

@Composable
private fun SourceOption(title: String, detail: String, selected: Boolean, onSelect: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 64.dp)
        .selectable(selected, role = Role.RadioButton, onClick = onSelect)
        .padding(vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    RadioButton(selected = selected, onClick = null)
    Column {
        Text(title, style = MaterialTheme.typography.labelLarge)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = PaperDim)
    }
}
