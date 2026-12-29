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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.gc3.myourai.R
import io.github.gc3.myourai.agent.Formality
import io.github.gc3.myourai.ui.design.Spacing

/** One row per choice, so it holds at the largest font size. */
@Composable
fun FormalityPicker(chosen: Formality, choose: (Formality) -> Unit) {
    Column(Modifier.fillMaxWidth().selectableGroup()) {
        Text(stringResource(R.string.formality_title), style = MaterialTheme.typography.titleMedium)
        Formality.entries.forEach { choice ->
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
                            Formality.CASUAL -> R.string.formality_casual
                            Formality.BALANCED -> R.string.formality_balanced
                            Formality.FORMAL -> R.string.formality_formal
                        },
                    ),
                )
            }
        }
    }
}
