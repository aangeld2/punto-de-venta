package com.vendofacil.app.ui.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CardMembership
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vendofacil.app.BuildConfig
import com.vendofacil.app.R
import com.vendofacil.app.data.sync.SyncEngine
import com.vendofacil.app.ui.asString
import com.vendofacil.app.ui.components.Banner
import com.vendofacil.app.ui.components.BannerTone
import com.vendofacil.app.ui.components.IconBadge
import com.vendofacil.app.ui.components.Panel
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.text
import com.vendofacil.app.ui.theme.Emphasis
import com.vendofacil.app.ui.theme.Space
import kotlin.math.max
import org.koin.androidx.compose.koinViewModel

/** Inicio de sesión con Google: marca, qué hace la app y aviso legal con enlaces. */
@Composable
fun LoginScreen(vm: LoginViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding().readableWidth().widthIn(max = 480.dp)
            .padding(horizontal = Space.xl, vertical = Space.xxl),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Primera impresión: el ícono aparece una sola vez al abrir.
        IconBadge(size = 112.dp, pop = true) { Icon(Icons.Filled.EventAvailable, contentDescription = null, modifier = Modifier.size(48.dp)) }
        Text(stringResource(R.string.app_name), style = Emphasis.figure, color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = Space.xl))
        Text(stringResource(R.string.tagline), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Space.s))

        Panel(Modifier.fillMaxWidth().padding(top = Space.xxl), shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.padding(vertical = Space.s)) {
                Feature(Icons.Outlined.CalendarMonth, R.string.login_feature_agenda)
                Feature(Icons.Outlined.CardMembership, R.string.login_feature_memberships)
                Feature(Icons.Outlined.PointOfSale, R.string.login_feature_sales)
            }
        }

        Button(onClick = { vm.signIn(context) }, enabled = !ui.working, modifier = Modifier.fillMaxWidth().padding(top = Space.xxl).height(56.dp)) {
            if (ui.working) CircularProgressIndicator(Modifier.size(24.dp), color = LocalContentColor.current, strokeWidth = 3.dp)
            else Text(stringResource(R.string.login_continue_google), style = MaterialTheme.typography.labelLarge)
        }
        ui.message?.let { Banner(it.asString(), BannerTone.ERROR, Modifier.padding(top = Space.l)) }

        val linkStyle = TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline))
        val terms = stringResource(R.string.legal_terms)
        val privacy = stringResource(R.string.legal_privacy)
        val prefix = stringResource(R.string.login_legal_prefix)
        val middle = stringResource(R.string.login_legal_middle)
        Text(
            buildAnnotatedString {
                append(prefix)
                withLink(LinkAnnotation.Url(BuildConfig.TERMS_URL, linkStyle)) { append(terms) }
                append(middle)
                withLink(LinkAnnotation.Url(BuildConfig.PRIVACY_URL, linkStyle)) { append(privacy) }
                append(".")
            },
            style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Space.xl),
        )
    }
}

@Composable
private fun Feature(icon: ImageVector, text: Int) {
    ListItem(
        leadingContent = { IconBadge(size = 40.dp) { Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp)) } },
        headlineContent = { Text(stringResource(text), style = MaterialTheme.typography.bodyLarge) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

private fun stageLabel(stage: String): Int = when (stage) {
    SyncEngine.STAGE_SETTINGS -> R.string.stage_settings
    SyncEngine.STAGE_BUSINESS -> R.string.stage_business
    SyncEngine.STAGE_PRODUCTS -> R.string.stage_products
    SyncEngine.STAGE_SALES -> R.string.stage_sales
    SyncEngine.STAGE_STOCK -> R.string.stage_stock
    else -> R.string.stage_photos
}

/** Restauración en un teléfono nuevo: avanza sola; al terminar, la raíz cambia de pantalla. */
@Composable
fun RestoreScreen(vm: RestoreViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize().safeDrawingPadding().readableWidth().widthIn(max = 480.dp).padding(Space.xl),
        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Outlined.CloudDownload, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
        Text(stringResource(R.string.restore_title), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = Space.l))
        Spacer(Modifier.height(Space.xl))
        val p = ui.progress
        val error = ui.error
        if (error != null) {
            Banner(error.asString(), BannerTone.ERROR)
            Button(onClick = vm::start, modifier = Modifier.padding(top = Space.l)) { Text(stringResource(R.string.action_retry)) }
        } else {
            if (p != null && p.total > 0) LinearProgressIndicator(progress = { (p.done.toFloat() / p.total).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            else LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(
                when {
                    p == null -> stringResource(R.string.restore_preparing)
                    p.total > 0 -> stringResource(R.string.restore_progress, stringResource(stageLabel(p.stage)), p.done, p.total)
                    else -> stringResource(stageLabel(p.stage))
                },
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Space.m),
            )
        }
    }
}
