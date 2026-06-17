package com.example.cape

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.cape.ui.*
import com.example.cape.viewmodel.CapeViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    CapeApp()
                }
            }
        }
    }
}

@Composable
fun CapeApp() {
    val navController = rememberNavController()
    val viewModel: CapeViewModel = viewModel()
    val isLoggedIn by viewModel.isLoggedIn.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()
    val authError by viewModel.authError.collectAsState()

    val startDestination = if (isLoggedIn) "home" else "login"

    NavHost(navController = navController, startDestination = startDestination) {
        composable("login") {
            LoginScreen(
                onLogin = { username, password ->
                    viewModel.login(username, password)
                },
                onGoRegister = {
                    viewModel.clearAuthError()
                    navController.navigate("register")
                },
                errorMessage = authError
            )

            LaunchedEffect(isLoggedIn) {
                if (isLoggedIn) {
                    navController.navigate("home") {
                        popUpTo("login") { inclusive = true }
                    }
                }
            }
        }

        composable("register") {
            RegisterScreen(
                onRegister = { username, password, nickname ->
                    viewModel.register(username, password, nickname) { success ->
                        if (success) {
                            viewModel.login(username, password)
                        }
                    }
                },
                onGoLogin = {
                    viewModel.clearAuthError()
                    navController.popBackStack()
                },
                errorMessage = authError
            )

            LaunchedEffect(isLoggedIn) {
                if (isLoggedIn) {
                    navController.navigate("home") {
                        popUpTo("login") { inclusive = true }
                    }
                }
            }
        }

        composable("home") {
            val posts by viewModel.posts.collectAsState()
            var selectedTab by remember { mutableIntStateOf(0) }
            val topics = listOf("首页", "交易", "失物招领", "留言板")

            LaunchedEffect(Unit) {
                viewModel.loadPosts(topics[selectedTab])
            }

            HomeScreen(
                posts = posts,
                onPostClick = { postId ->
                    navController.navigate("detail/$postId")
                },
                onLikeClick = { postId ->
                    viewModel.toggleLike(postId)
                    viewModel.loadPosts(topics[selectedTab])
                },
                onFabClick = {
                    if (isLoggedIn) {
                        navController.navigate("create")
                    } else {
                        navController.navigate("login")
                    }
                },
                onProfileClick = {
                    navController.navigate("profile")
                }
            )
        }

        composable(
            "detail/{postId}",
            arguments = listOf(navArgument("postId") { type = NavType.LongType })
        ) { backStackEntry ->
            val postId = backStackEntry.arguments?.getLong("postId") ?: return@composable
            val post by viewModel.currentPost.collectAsState()
            val comments by viewModel.comments.collectAsState()

            LaunchedEffect(postId) {
                viewModel.loadPost(postId)
            }

            PostDetailScreen(
                postAuthor = post?.displayAuthor ?: "",
                postContent = post?.content ?: "",
                postImageUri = post?.imageUri,
                postTime = post?.time ?: 0L,
                postLikeCount = post?.likeCount ?: 0,
                postCommentCount = post?.commentCount ?: 0,
                postIsLiked = post?.isLiked ?: false,
                comments = comments,
                onBack = { navController.popBackStack() },
                onLikeClick = {
                    viewModel.toggleLike(postId)
                },
                onSendComment = { text ->
                    viewModel.addComment(postId, text)
                }
            )
        }

        composable("create") {
            PostCreateScreen(
                onBack = { navController.popBackStack() },
                onPublish = { content, topicName, isAnonymous, imageUri ->
                    viewModel.createPost(content, topicName, isAnonymous, imageUri)
                    navController.popBackStack()
                }
            )
        }

        composable("profile") {
            ProfileScreen(
                user = currentUser,
                onLogout = {
                    viewModel.logout()
                    navController.navigate("login") {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onLogin = {
                    navController.navigate("login")
                }
            )
        }
    }
}
