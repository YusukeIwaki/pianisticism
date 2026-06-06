package ai.pianisticism.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ai.pianisticism.data.AppGraph
import ai.pianisticism.ui.screens.HistoryScreen
import ai.pianisticism.ui.screens.HomeScreen
import ai.pianisticism.ui.screens.LessonScreen
import ai.pianisticism.ui.screens.PlanScreen
import ai.pianisticism.ui.screens.SelfPracticeScreen
import ai.pianisticism.ui.screens.SetupScreen

object Routes {
    const val SETUP = "setup"
    const val HOME = "home"
    const val LESSON = "lesson"
    const val SELF = "self"
    const val PLAN = "plan"
    const val HISTORY = "history"
}

@Composable
fun PianisticismApp() {
    val navController = rememberNavController()
    val goal by AppGraph.repository.goal.collectAsStateWithLifecycle()
    val start = if (goal == null) Routes.SETUP else Routes.HOME

    NavHost(navController = navController, startDestination = start) {
        composable(Routes.SETUP) {
            SetupScreen(onStarted = {
                navController.navigate(Routes.HOME) {
                    popUpTo(Routes.SETUP) { inclusive = true }
                }
            })
        }
        composable(Routes.HOME) {
            HomeScreen(
                onStartLesson = { navController.navigate(Routes.LESSON) },
                onSelfPractice = { navController.navigate(Routes.SELF) },
                onOpenPlan = { navController.navigate(Routes.PLAN) },
                onOpenHistory = { navController.navigate(Routes.HISTORY) },
            )
        }
        composable(Routes.LESSON) {
            LessonScreen(onExit = { navController.popBackStack() })
        }
        composable(Routes.SELF) {
            SelfPracticeScreen(onExit = { navController.popBackStack() })
        }
        composable(Routes.PLAN) {
            PlanScreen(onExit = { navController.popBackStack() })
        }
        composable(Routes.HISTORY) {
            HistoryScreen(onExit = { navController.popBackStack() })
        }
    }
}
