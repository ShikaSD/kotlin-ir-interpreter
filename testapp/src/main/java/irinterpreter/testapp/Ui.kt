package irinterpreter.testapp

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.Button
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

@Composable
fun Screen(connected: Boolean, onReconnect: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(Modifier) {
            Text("Hello", Modifier.align(Alignment.CenterHorizontally))
            Button(onReconnect, Modifier.align(Alignment.CenterHorizontally)) {
                Text(if (connected) "Disconnect" else "Connect")
            }
        }
    }
}