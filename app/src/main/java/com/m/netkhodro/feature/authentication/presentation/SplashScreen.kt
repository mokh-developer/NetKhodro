package com.m.netkhodro.feature.authentication.presentation

import com.m.netkhodro.core.navigation.AppViewModel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.m.netkhodro.core.designsystem.character.CharacterMood
import com.m.netkhodro.core.designsystem.character.NatiCharacter
import com.m.netkhodro.core.designsystem.theme.NkColors

@Composable
fun SplashScreen(appViewModel: AppViewModel = hiltViewModel()) {
    val state by appViewModel.appState.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NkColors.Primary)
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        NatiCharacter(mood = CharacterMood.HAPPY, size = 130)
        Spacer(Modifier.height(16.dp))
        Text("نت خودرو", style = MaterialTheme.typography.displayMedium, color = Color.White, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text("همراه هوشمند مراقبت از خودرو", style = MaterialTheme.typography.bodyMedium, color = NkColors.PrimaryLight)
        Spacer(Modifier.height(24.dp))
        CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
    }
}
