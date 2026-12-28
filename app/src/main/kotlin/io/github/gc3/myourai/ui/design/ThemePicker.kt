package io.github.gc3.myourai.ui.design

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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.gc3.myourai.R

/** One row per choice, so it holds at the largest font size. */
@Composable
fun ThemePicker(chosen: ThemeChoice, choose: (ThemeChoice) -> Unit) {
    Column(Modifier.fillMaxWidth().selectableGroup()) {
        Text(stringResource(R.string.theme_title), style = MaterialTheme.typography.titleMedium)
        ThemeChoice.entries.forEach { choice ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .selectable(selected = choice == chosen, role = Role.RadioButton) { choose(choice) }
                    .padding(vertical = Spacing.medium),
                horizontalArrangement = Arrangement.spacedBy(Spacing.medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = choice == chosen, onClick = null)
                Text(
                    stringResource(
                        when (choice) {
                            ThemeChoice.PHONE -> R.string.theme_phone
                            ThemeChoice.LIGHT -> R.string.theme_light
                            ThemeChoice.DARK -> R.string.theme_dark
                        },
                    ),
                )
            }
        }
    }
}
