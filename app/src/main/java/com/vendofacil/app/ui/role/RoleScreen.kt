package com.vendofacil.app.ui.role

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Face
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vendofacil.app.R
import com.vendofacil.app.data.repo.RoleRepository
import com.vendofacil.app.ui.components.Banner
import com.vendofacil.app.ui.components.BannerTone
import com.vendofacil.app.ui.components.IconBadge
import com.vendofacil.app.ui.components.LeadCard
import com.vendofacil.app.ui.components.apiErrorText
import com.vendofacil.app.ui.components.readableWidth
import com.vendofacil.app.ui.theme.Space
import kotlin.math.max
import org.koin.androidx.compose.koinViewModel

/** Elegir cómo usar la app: como dueño de un negocio o como cliente. */
@Composable
fun RoleScreen(vm: RoleViewModel = koinViewModel()) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).safeDrawingPadding().readableWidth().widthIn(max = 560.dp)
            .padding(horizontal = Space.xl, vertical = Space.xxl),
        verticalArrangement = Arrangement.spacedBy(Space.l),
    ) {
        Text(stringResource(R.string.role_title), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
        Text(stringResource(R.string.role_body), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        RoleCard(Icons.Outlined.Storefront, R.string.role_owner_title, R.string.role_owner_body, enabled = !ui.working,
            container = MaterialTheme.colorScheme.primaryContainer, content = MaterialTheme.colorScheme.primary) { vm.choose(RoleRepository.OWNER) }
        RoleCard(Icons.Outlined.Face, R.string.role_client_title, R.string.role_client_body, enabled = !ui.working,
            container = MaterialTheme.colorScheme.tertiaryContainer, content = MaterialTheme.colorScheme.tertiary) { vm.choose(RoleRepository.CLIENT) }
        if (ui.working) LinearProgressIndicator(Modifier.fillMaxWidth())
        ui.error?.let { Banner(apiErrorText(it), BannerTone.ERROR) }
        Text(stringResource(R.string.role_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Opción de rol: ícono a la izquierda | qué hace cada rol. */
@Composable
private fun RoleCard(icon: ImageVector, title: Int, body: Int, enabled: Boolean, container: Color, content: Color, onClick: () -> Unit) {
    LeadCard(
        lead = { IconBadge(size = 52.dp, tint = content) { Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp)) } },
        leadWidth = 88.dp,
        onClick = if (enabled) onClick else null,
    ) {
        Text(stringResource(title), style = MaterialTheme.typography.titleLarge)
        Text(stringResource(body), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
