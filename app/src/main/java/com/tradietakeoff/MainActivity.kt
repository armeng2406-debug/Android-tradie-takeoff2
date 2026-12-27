package com.tradietakeoff

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.tradietakeoff.ui.dashboard.DashboardScreen
import com.tradietakeoff.ui.dashboard.DashboardViewModel
import com.tradietakeoff.ui.planviewer.PlanViewerScreen
import com.tradietakeoff.ui.planviewer.PlanViewerViewModel
import com.tradietakeoff.ui.project.ProjectDetailScreen
import com.tradietakeoff.ui.project.ProjectDetailViewModel
import com.tradietakeoff.ui.showcase.EditorialHomeScreen
import com.tradietakeoff.ui.theme.TradieTakeoffTheme
import kotlinx.serialization.Serializable

@Serializable
data object EditorialHomeRoute

@Serializable
data object DashboardRoute

@Serializable
data class ProjectDetailRoute(val projectId: String)

@Serializable
data class PlanViewerRoute(
    val projectId: String,
    val fileId: String,
    val openFindings: Boolean = false
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val repository = (application as TradieTakeoffApp).container.repository

        setContent {
            TradieTakeoffTheme {
                val navController = rememberNavController()

                NavHost(
                    navController = navController,
                    startDestination = EditorialHomeRoute
                ) {
                    composable<EditorialHomeRoute> {
                        val vm: DashboardViewModel = viewModel(
                            factory = DashboardViewModel.Factory(repository)
                        )
                        EditorialHomeScreen(
                            dashboardViewModel = vm,
                            onOpenAllProjects = {
                                navController.navigate(DashboardRoute)
                            },
                            onOpenProject = { projectId ->
                                navController.navigate(ProjectDetailRoute(projectId))
                            }
                        )
                    }

                    composable<DashboardRoute> {
                        val vm: DashboardViewModel = viewModel(
                            factory = DashboardViewModel.Factory(repository)
                        )
                        DashboardScreen(
                            viewModel = vm,
                            onOpenProject = { projectId ->
                                navController.navigate(ProjectDetailRoute(projectId))
                            }
                        )
                    }

                    composable<ProjectDetailRoute> { entry ->
                        val route = entry.toRoute<ProjectDetailRoute>()
                        val vm: ProjectDetailViewModel = viewModel(
                            key = "project_${route.projectId}",
                            factory = ProjectDetailViewModel.Factory(route.projectId, repository)
                        )
                        ProjectDetailScreen(
                            viewModel = vm,
                            onBack = { navController.popBackStack() },
                            onOpenPlan = { fileId, openFindings ->
                                navController.navigate(
                                    PlanViewerRoute(
                                        projectId = route.projectId,
                                        fileId = fileId,
                                        openFindings = openFindings
                                    )
                                )
                            }
                        )
                    }

                    composable<PlanViewerRoute> { entry ->
                        val route = entry.toRoute<PlanViewerRoute>()
                        val vm: PlanViewerViewModel = viewModel(
                            key = "plan_${route.fileId}",
                            factory = PlanViewerViewModel.Factory(
                                projectId = route.projectId,
                                fileId = route.fileId,
                                openFindingsInitially = route.openFindings,
                                repository = repository
                            )
                        )
                        PlanViewerScreen(
                            viewModel = vm,
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
