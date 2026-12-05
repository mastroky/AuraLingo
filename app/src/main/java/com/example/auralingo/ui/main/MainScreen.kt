package com.example.auralingo.ui.main

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auralingo.R
import com.example.auralingo.ui.live.LiveSessionScreen
import com.example.auralingo.ui.live.LiveSessionViewModel
import com.example.auralingo.ui.profile.ProfileScreen
import com.example.auralingo.ui.profile.ProfileViewModel
import com.example.auralingo.ui.review.ReviewScreen
import com.example.auralingo.ui.review.ReviewViewModel
import com.example.auralingo.ui.speech.SpeechViewModel
import com.example.auralingo.ui.theme.CardElevated
import com.example.auralingo.ui.theme.NeonViolet
import com.example.auralingo.ui.theme.ObsidianDark
import com.example.auralingo.ui.theme.SlateVioletSurface
import com.example.auralingo.ui.theme.TextMuted
import com.example.auralingo.ui.vocabulary.VocabularyScreen
import com.example.auralingo.ui.vocabulary.VocabularyViewModel

sealed class Screen(val route: String, val titleResId: Int, val icon: ImageVector) {
    object Live : Screen("live", R.string.nav_live, Icons.Default.Mic)
    object Vocabulary : Screen("vocabulary", R.string.nav_vocabulary, Icons.Default.Book)
    object Review : Screen("review", R.string.nav_review, Icons.Default.School)
    object Profile : Screen("profile", R.string.nav_profile, Icons.Default.Person)
}

private class KeyedViewModelFactory<VM : ViewModel>(
    private val creator: () -> VM,
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return creator() as T
    }
}

/**
 * Shell principale dell'applicazione con barra di navigazione inferiore Material 3 che ospita Live, Vocabulary, Review e Profile.
 */
@Composable
fun MainScreen(userId: Long) {
    val context = LocalContext.current.applicationContext as Application
    val items = listOf(
        Screen.Live,
        Screen.Vocabulary,
        Screen.Review,
        Screen.Profile,
    )
    var selectedRoute by rememberSaveable { mutableStateOf(Screen.Live.route) }
    val selectedScreen = items.firstOrNull { it.route == selectedRoute } ?: Screen.Live

    val speechViewModel: SpeechViewModel = viewModel(key = "speech_$userId")

    Scaffold(
        bottomBar = {
            NavigationBar(
                containerColor = SlateVioletSurface,
                tonalElevation = 8.dp,
            ) {
                items.forEach { screen ->
                    val selected = selectedScreen == screen
                    val title = stringResource(screen.titleResId)
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = title) },
                        label = { Text(title) },
                        selected = selected,
                        onClick = { selectedRoute = screen.route },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = NeonViolet,
                            unselectedIconColor = TextMuted,
                            selectedTextColor = NeonViolet,
                            unselectedTextColor = TextMuted,
                            indicatorColor = CardElevated,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(ObsidianDark),
        ) {
            when (selectedScreen) {
                is Screen.Live -> LiveSessionScreen(
                    speechViewModel = speechViewModel,
                    liveSessionViewModel = viewModel(
                        key = "live_$userId",
                        factory = KeyedViewModelFactory { LiveSessionViewModel(context, userId) },
                    ),
                )
                is Screen.Vocabulary -> VocabularyScreen(
                    viewModel = viewModel(
                        key = "vocab_$userId",
                        factory = KeyedViewModelFactory { VocabularyViewModel(context, userId) },
                    ),
                )
                is Screen.Review -> ReviewScreen(
                    viewModel = viewModel(
                        key = "review_$userId",
                        factory = KeyedViewModelFactory { ReviewViewModel(context, userId) },
                    ),
                )
                is Screen.Profile -> ProfileScreen(
                    speechViewModel = speechViewModel,
                    viewModel = viewModel(
                        key = "profile_$userId",
                        factory = KeyedViewModelFactory { ProfileViewModel(context) },
                    ),
                )
            }
        }
    }
}
