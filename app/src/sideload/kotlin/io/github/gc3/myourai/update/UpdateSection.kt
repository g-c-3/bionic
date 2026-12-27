package io.github.gc3.myourai.update

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import io.github.gc3.myourai.R
import kotlin.concurrent.thread

internal object UpdateStatus {
    var message by mutableStateOf<Int?>(null)
}

@Composable
fun UpdateSection() {
    val context = LocalContext.current.applicationContext
    val message = UpdateStatus.message
    Button(
        enabled = message != R.string.update_checking,
        onClick = {
            UpdateStatus.message = R.string.update_checking
            thread { UpdateStatus.message = Updater.run(context) }
        },
    ) {
        Text(stringResource(R.string.update_button))
    }
    message?.let { Text(stringResource(it), textAlign = TextAlign.Center) }
}
