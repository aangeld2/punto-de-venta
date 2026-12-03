package com.vendofacil.app.ui.help

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CardMembership
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vendofacil.app.BuildConfig
import com.vendofacil.app.R
import com.vendofacil.app.data.repo.SettingsRepository
import com.vendofacil.app.ui.components.DetailScaffold
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.theme.Space
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

/** Ayuda: preguntas frecuentes y contacto de soporte. */
@Composable
fun HelpScreen(onBack: () -> Unit, onTutorial: (() -> Unit)?) {
    val uri = LocalUriHandler.current
    val questions = stringArrayResource(R.array.faq_questions)
    val answers = stringArrayResource(R.array.faq_answers)
    var open by remember { mutableStateOf<Int?>(null) }
    DetailScaffold(title = stringResource(R.string.help_title), onBack = onBack) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).readableWidth()) {
            questions.forEachIndexed { i, q ->
                val expanded = open == i
                val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "faq")
                ListItem(
                    headlineContent = { Text(q) },
                    supportingContent = if (expanded) { { Text(answers.getOrElse(i) { "" }, style = MaterialTheme.typography.bodyMedium) } } else null,
                    trailingContent = { Icon(Icons.Filled.ExpandMore, null, Modifier.rotate(rotation)) },
                    modifier = Modifier.animateContentSize().clickable(role = Role.Button, onClickLabel = q) { open = if (expanded) null else i },
                )
                HorizontalDivider(Modifier.padding(horizontal = Space.l), color = MaterialTheme.colorScheme.outlineVariant)
            }
            Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                Button(onClick = { uri.openUri("mailto:${BuildConfig.SUPPORT_EMAIL}") }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Email, null, Modifier.size(ButtonDefaults.IconSize))
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.help_contact))
                }
                if (onTutorial != null) OutlinedButton(onClick = onTutorial, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.help_show_tutorial)) }
                Text(stringResource(R.string.help_contact_note, BuildConfig.SUPPORT_EMAIL), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Bibliotecas de código abierto que usa la app y sus licencias. */
private val LIBRARIES = listOf(
    "AndroidX (Compose, Material 3, Room, WorkManager, Navigation, Lifecycle, AppCompat, Credentials, Browser)" to "Apache License 2.0",
    "Kotlin, kotlinx.coroutines, kotlinx.serialization" to "Apache License 2.0",
    "OkHttp" to "Apache License 2.0",
    "Coil" to "Apache License 2.0",
    "Koin" to "Apache License 2.0",
    "Firebase Cloud Messaging, Google Identity" to "Apache License 2.0",
)

@Composable
fun LicensesScreen(onBack: () -> Unit) {
    val uri = LocalUriHandler.current
    DetailScaffold(title = stringResource(R.string.licenses_title), onBack = onBack) { padding ->
        Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).readableWidth()) {
            Text(stringResource(R.string.licenses_intro), style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(Space.l))
            LIBRARIES.forEach { (name, license) -> ListItem(headlineContent = { Text(name) }, supportingContent = { Text(license) }) }
            TextButton(onClick = { uri.openUri("https://www.apache.org/licenses/LICENSE-2.0") }, modifier = Modifier.padding(horizontal = Space.s)) { Text("Apache License 2.0") }
        }
    }
}

/** Tutorial inicial del dueño: catálogo y servicios, agenda y clientes, ventas. */
@Composable
fun TutorialScreen(onDone: () -> Unit) {
    val settings: SettingsRepository = koinInject()
    val scope = rememberCoroutineScope()
    val titles = stringArrayResource(R.array.tutorial_titles)
    val bodies = stringArrayResource(R.array.tutorial_bodies)
    val icons = listOf(Icons.Outlined.Inventory2, Icons.Outlined.CalendarMonth, Icons.Outlined.CardMembership, Icons.Outlined.PointOfSale)
    val pager = rememberPagerState { titles.size }
    fun finish() { scope.launch { settings.update { it.copy(tutorialSeen = true) }; onDone() } }

    Column(Modifier.fillMaxSize().safeDrawingPadding().readableWidth().padding(Space.xl)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = ::finish) { Text(stringResource(R.string.tutorial_skip)) }
        }
        HorizontalPager(pager, Modifier.weight(1f)) { page ->
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(128.dp).background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.extraLarge), contentAlignment = Alignment.Center) {
                    Icon(icons[page % icons.size], null, Modifier.size(56.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                }
                Text(titles[page], style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = Space.xxl))
                Text(bodies[page], style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Space.m))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = Space.l), verticalAlignment = Alignment.CenterVertically) {
            val step = stringResource(R.string.tutorial_step, pager.currentPage + 1, titles.size)
            Row(Modifier.weight(1f).semantics(mergeDescendants = true) { contentDescription = step }, horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                repeat(titles.size) { i ->
                    Box(Modifier.size(if (i == pager.currentPage) 24.dp else 8.dp, 8.dp).clip(CircleShape)
                        .background(if (i == pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant))
                }
            }
            val last = pager.currentPage == titles.size - 1
            Button(onClick = { if (last) finish() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }) {
                Text(stringResource(if (last) R.string.tutorial_start else R.string.tutorial_next))
            }
        }
    }
}
