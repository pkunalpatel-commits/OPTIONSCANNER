package com.nseoi.surgescanner.presentation.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun LiveOiScannerScreen() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Live OI Scanner", style = MaterialTheme.typography.headlineSmall)
            Text("Connect credentials → load instrument master → subscribe prioritized contracts.")
            Text("Table with sort/filter for OI Change, OI%, OI×LTP will appear here.")
        }
    }
}
