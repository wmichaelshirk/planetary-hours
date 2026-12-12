package dev.shirk.planetaryhours

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalScrollCaptureInProgress
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.TransformingLazyColumnItemScope
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.CardDefaults
import androidx.wear.compose.material3.ListHeader
import androidx.wear.compose.material3.ListHeaderDefaults
import androidx.wear.compose.material3.ListSubHeader
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.ScrollIndicator
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.TitleCard
import androidx.wear.compose.material3.lazy.TransformationSpec
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import androidx.wear.compose.ui.tooling.preview.WearPreviewDevices
import androidx.wear.compose.ui.tooling.preview.WearPreviewFontScales
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The liturgical day in full, opened by tapping the liturgical day complication ([LiturgicalDayComplicationService]):
 * the morning's day kept, its rank, commemorations, fast and notes, then the evening's ([LiturgicalDayDetail]).
 * The date comes from the tapped timeline entry ([EXTRA_DATE]), so it is the day the complication was showing; the
 * rite and the Final J setting are read from [KalendarSettings] as the complication reads them.
 */
class LiturgicalDayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val date = if (intent.hasExtra(EXTRA_DATE)) LocalDate.ofEpochDay(intent.getLongExtra(EXTRA_DATE, 0)) else LocalDate.now()
        val rite = KalendarSettings.rite(this) ?: Liturgy.Rite.SARUM
        val finalJ = KalendarSettings.finalJ(this)
        setContent {
            // Resolving a year of the kalendar (the first time) is too slow for the main thread.
            val detail by produceState<LiturgicalDayDetail?>(null) {
                value = withContext(Dispatchers.Default) { LiturgicalDayDetail.of(date, rite, finalJ) }
            }
            MaterialTheme {
                AppScaffold {
                    LiturgicalDayScreen(date, detail)
                }
            }
        }
    }

    companion object {
        /** The date shown, as an epoch day ([LocalDate.toEpochDay]). */
        const val EXTRA_DATE = "date"

        fun intent(context: Context, date: LocalDate): Intent =
            Intent(context, LiturgicalDayActivity::class.java).putExtra(EXTRA_DATE, date.toEpochDay())
    }
}

private val DATE_FORMAT = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ENGLISH)

@Composable
fun LiturgicalDayScreen(date: LocalDate, detail: LiturgicalDayDetail?) {
    val columnState = rememberTransformingLazyColumnState()
    val spec = rememberTransformationSpec()
    ScreenScaffold(
        scrollState = columnState,
        scrollIndicator = {
            if (!LocalScrollCaptureInProgress.current) {
                ScrollIndicator(state = columnState, modifier = Modifier.align(Alignment.CenterEnd))
            }
        },
    ) { contentPadding ->
        TransformingLazyColumn(
            state = columnState,
            contentPadding = contentPadding,
            modifier = Modifier.fillMaxSize(),
        ) {
            item {
                ListHeader(
                    modifier = Modifier
                        .fillMaxWidth()
                        .transformedHeight(this, spec)
                        .minimumVerticalContentPadding(
                            ListHeaderDefaults.minimumTopListContentPadding,
                            ListHeaderDefaults.minimumBottomListContentPadding,
                        ),
                    transformation = SurfaceTransformation(spec),
                ) {
                    Text(date.format(DATE_FORMAT), textAlign = TextAlign.Center)
                }
            }
            if (detail == null) return@TransformingLazyColumn
            item { SubHeader("Morning", spec) }
            item { OfficeCard(detail.morning, spec) }
            item { SubHeader(if (detail.evening.ofTomorrow) "Evening: First Vespers of tomorrow" else "Evening", spec) }
            item { OfficeCard(detail.evening, spec) }
        }
    }
}

@Composable
private fun TransformingLazyColumnItemScope.SubHeader(text: String, spec: TransformationSpec) {
    ListSubHeader(
        modifier = Modifier
            .fillMaxWidth()
            .transformedHeight(this, spec)
            .minimumVerticalContentPadding(
                ListHeaderDefaults.minimumTopListContentPadding,
                ListHeaderDefaults.minimumBottomListContentPadding,
            ),
        transformation = SurfaceTransformation(spec),
    ) {
        Text(text)
    }
}

/** One office: the day kept (red as on the face) and its rank, then the fast or abstinence, memories and notes. */
@Composable
private fun TransformingLazyColumnItemScope.OfficeCard(office: LiturgicalDayDetail.Office, spec: TransformationSpec) {
    val colors = MaterialTheme.colorScheme
    TitleCard(
        modifier = Modifier
            .fillMaxWidth()
            .transformedHeight(this, spec)
            .minimumVerticalContentPadding(CardDefaults.minimumVerticalListContentPadding),
        transformation = SurfaceTransformation(spec),
        // The face's red days; the theme's error colour is its red.
        title = { Text(office.name, color = if (office.red) colors.error else colors.onSurface) },
        subtitle = { Text(office.rank) },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(CardDefaults.ContentPadding.calculateTopPadding() / 2)) {
            office.discipline?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            office.commemorated.forEach { Text("Mem. $it", style = MaterialTheme.typography.bodyMedium) }
            office.notes.forEach {
                Text(it, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, color = colors.onSurfaceVariant)
            }
        }
    }
}

@WearPreviewDevices
@WearPreviewFontScales
@Composable
private fun LiturgicalDayScreenPreview() {
    val detail = LiturgicalDayDetail(
        date = LocalDate.of(2026, 12, 16),
        rite = Liturgy.Rite.SARUM,
        morning = LiturgicalDayDetail.Office(
            name = "Wednesday in Ember Week of Advent", rank = "Greater feria", red = false,
            commemorated = listOf("Advent iij"), discipline = "Fast and abstinence: Ember Day in Advent", notes = listOf("O Sapientia"),
        ),
        evening = LiturgicalDayDetail.Office(
            name = "S. Lazarus", rank = "Simple, iii lessons", red = false, commemorated = emptyList(), ofTomorrow = true,
        ),
    )
    MaterialTheme {
        AppScaffold {
            LiturgicalDayScreen(detail.date, detail)
        }
    }
}
