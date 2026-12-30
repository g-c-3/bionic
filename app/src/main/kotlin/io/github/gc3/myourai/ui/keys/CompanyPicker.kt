package io.github.gc3.myourai.ui.keys

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.gc3.myourai.R
import io.github.gc3.myourai.providers.Endpoint
import io.github.gc3.myourai.ui.chat.AUTO
import io.github.gc3.myourai.ui.chat.ScreenPrefs
import io.github.gc3.myourai.ui.design.Spacing

/** Which company answers. Shown once there is more than one to choose from. */
@Composable
fun CompanyPicker(usable: List<Endpoint>) {
    if (usable.size < 2) return
    val context = LocalContext.current
    val prefs = remember { ScreenPrefs(context) }
    var chosen by remember { mutableStateOf(prefs.company) }
    // A company whose keys were deleted leaves Auto in charge.
    val shown = if (usable.any { it.id == chosen }) chosen else AUTO
    val choices = listOf(AUTO to stringResource(R.string.company_auto)) + usable.map { it.id to it.name }
    Column(Modifier.fillMaxWidth().selectableGroup()) {
        Text(stringResource(R.string.company_title), style = MaterialTheme.typography.titleMedium)
        choices.forEach { (id, name) ->
            val pick = {
                chosen = id
                prefs.company = id
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = id == shown, role = Role.RadioButton, onClick = pick)
                    .padding(vertical = Spacing.medium),
                horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = id == shown, onClick = null)
                Text(name)
            }
        }
    }
}
