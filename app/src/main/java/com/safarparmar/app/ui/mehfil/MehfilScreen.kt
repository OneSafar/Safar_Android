package com.safarparmar.app.ui.mehfil

import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable

import androidx.compose.ui.platform.LocalResources

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.safarparmar.app.domain.model.MehfilPost
import com.safarparmar.app.ui.butterfly.ButterflyTourState
import com.safarparmar.app.ui.components.rememberFeatureTabBackStack
import com.safarparmar.app.ui.navigation.Routes
import com.safarparmar.app.ui.studyplanner.components.LocalPlannerIsDarkTheme
import com.safarparmar.app.ui.tour.TourManager
import com.safarparmar.app.ui.tour.mehfilTourSteps

@Composable
fun MehfilScreen(
    currentRoute: String = Routes.MEHFIL,
    isDarkTheme: Boolean = false,
    onNavigate: (String) -> Unit = {},
    onToggleDarkTheme: () -> Unit = {},
    viewModel: MehfilViewModel = hiltViewModel(),
    wordDraft: String? = null,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val localizedResources by rememberUpdatedState(LocalResources.current)

    val tabBackStack = rememberFeatureTabBackStack(MehfilTab.COMMUNITY)
    val selectedTab = tabBackStack.currentTab
    var showSandeshSheet by remember { mutableStateOf(false) }
    var sandeshTargetId by remember { mutableStateOf<String?>(null) }
    var showCreatePostSheet by rememberSaveable(wordDraft) { mutableStateOf(wordDraft != null) }
    var currentDraft by rememberSaveable(wordDraft) { mutableStateOf(wordDraft.orEmpty()) }
    var showGuidelinesSheet by remember { mutableStateOf(false) }
    var tourState by remember { mutableStateOf<ButterflyTourState?>(null) }
    var commentPost by remember { mutableStateOf<MehfilPost?>(null) }
    var commentInput by remember { mutableStateOf("") }
    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val dmChatNavigated = remember { mutableStateOf(false) }
    com.safarparmar.app.ui.tutorial.ScreenPracticeEntry(
        com.safarparmar.app.ui.tutorial.TitliFeature.MEHFIL, isDarkTheme,
        eligible = !uiState.isInitializing && !uiState.isPosting && !uiState.isPostingComment &&
            !showSandeshSheet && !showCreatePostSheet && !showGuidelinesSheet && commentPost == null &&
            !uiState.showPremiumGate && uiState.dmState !is DmState.Open)


    BackHandler(enabled = tabBackStack.hasHistory) {
        tabBackStack.goBack()
    }

    LaunchedEffect(uiState.postSuccess) {
        if (uiState.postSuccess) {
            showCreatePostSheet = false
            currentDraft = ""
            Toast.makeText(context, localizedResources.getString(com.safarparmar.app.R.string.mehfil_post_shared), Toast.LENGTH_SHORT).show()
            viewModel.clearPostSuccess()
        }
    }

    LaunchedEffect(uiState.postError) {
        uiState.postError?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearPostError()
        }
    }

    LaunchedEffect(uiState.userMessage) {
        uiState.userMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearUserMessage()
        }
    }

    LaunchedEffect(uiState.dmState) {
        if (uiState.dmState is DmState.Waiting) {
            Toast.makeText(context, localizedResources.getString(com.safarparmar.app.R.string.mehfil_connection_sent), Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(uiState.dmError) {
        uiState.dmError?.let { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
    }

    LaunchedEffect(uiState.dmState is DmState.Open) {
        if (uiState.dmState is DmState.Open && !dmChatNavigated.value) {
            dmChatNavigated.value = true
            onNavigate(Routes.DM_CHAT)
        }
    }

    LaunchedEffect(selectedTab) {
        when (selectedTab) {
            MehfilTab.ANALYTICS -> viewModel.loadActivity()
            MehfilTab.SAVED -> viewModel.loadSavedPosts()
            MehfilTab.COMMUNITY -> viewModel.loadPosts(refresh = true)
            MehfilTab.CONNECTIONS -> Unit
        }
    }

    CompositionLocalProvider(LocalPlannerIsDarkTheme provides isDarkTheme,
        com.safarparmar.app.ui.theme.LocalSafarComposablesAccent provides MehfilFlatColors.Primary) {
    com.safarparmar.app.ui.theme.SafarComposablesTheme {
    if (showSandeshSheet && uiState.sandeshes.isNotEmpty()) {
        SandeshBottomSheet(
            sandesh = uiState.latestSandesh ?: uiState.sandeshes.first(),
            sandeshes = uiState.sandeshes,
            reactedSandeshIds = uiState.reactedSandeshIds,
            sandeshComments = uiState.sandeshComments,
            isLoadingSandeshComments = uiState.isLoadingSandeshComments,
            isLoadingMoreSandeshComments = uiState.isLoadingMoreSandeshComments,
            hasMoreSandeshComments = uiState.hasMoreSandeshComments,
            initialCommentTargetId = sandeshTargetId,
            onReact = viewModel::reactSandesh,
            onLoadComments = viewModel::loadSandeshComments,
            onLoadMoreComments = { viewModel.loadSandeshComments(it, loadMore = true) },
            onPostComment = viewModel::postSandeshComment,
            onDismiss = {
                showSandeshSheet = false
                sandeshTargetId = null
            },
        )
    }

    commentPost?.let { post ->
        CommentsBottomSheet(
            post = post,
            comments = uiState.comments,
            isLoading = uiState.isLoadingComments,
            isLoadingMore = uiState.isLoadingMoreComments,
            hasMore = uiState.hasMoreComments,
            isPosting = uiState.isPostingComment,
            errorMessage = uiState.commentError,
            commentInput = commentInput,
            onCommentChange = { commentInput = it },
            onPost = {
                viewModel.postComment(post.id, commentInput) {
                    commentInput = ""
                }
            },
            onLoadMore = { viewModel.loadComments(uiState.currentCommentPostId, loadMore = true) },
            onDismiss = {
                commentPost = null
                commentInput = ""
            },
        )
    }

    if (showCreatePostSheet) {
        CreatePostSheet(
            selectedSpace = if (currentDraft.isNotBlank()) "ACADEMIC" else uiState.selectedSpace,
            isPosting = uiState.isPosting,
            initialContent = currentDraft,
            onPost = { content, space, isAnonymous ->
                viewModel.createPost(content, space, isAnonymous)
            },
            onDismiss = {
                if (!uiState.isPosting) {
                    showCreatePostSheet = false
                    currentDraft = ""
                }
            },
        )
    }

    if (showGuidelinesSheet) {
        GuidelinesSheet(onDismiss = { showGuidelinesSheet = false })
    }

    if (uiState.showPremiumGate) {
        PremiumGateSheet(
            onDismiss = viewModel::dismissPremiumGate,
            onViewPlans = {
                viewModel.dismissPremiumGate()
                onNavigate(Routes.PREMIUM)
            },
        )
    }

    MehfilContent(
        uiState = uiState,
        selectedTab = selectedTab,
        currentRoute = currentRoute,
        isDarkTheme = isDarkTheme,
        searchActive = searchActive,
        searchQuery = searchQuery,
        onNavigate = onNavigate,
        onToggleDarkTheme = onToggleDarkTheme,
        onTabSelected = { tabBackStack.select(it) },
        dataStore = viewModel.dataStore,
        onSearchActiveChange = {
            searchActive = it
            if (!it) searchQuery = ""
        },
        onSearchQueryChange = { searchQuery = it },
        onClearSearch = { searchQuery = "" },
        onTourClick = { tourState?.start() },
        onGuidelinesClick = { showGuidelinesSheet = true },
        onCreatePostClick = { showCreatePostSheet = true },
        onLoadPosts = viewModel::loadPosts,
        onLoadSavedPage = viewModel::loadSavedPosts,
        onJoinRoom = viewModel::joinRoom,
        onReactSandesh = viewModel::reactSandesh,
        onLikePost = viewModel::toggleLike,
        onSavePost = viewModel::savePost,
        onUnsavePost = viewModel::unsavePost,
        onCommentClick = { post ->
            commentPost = post
            viewModel.loadComments(post.id)
        },
        onOpenSandesh = { sandeshTargetId = null; showSandeshSheet = true },
        onSandeshCommentClick = { id ->
            sandeshTargetId = id
            showSandeshSheet = true
        },
        onConnect = { post ->
            dmChatNavigated.value = false
            viewModel.sendDmRequest(
                targetUserId = post.userId,
                targetUserName = post.authorName,
                contextPostId = post.id,
                contextPreview = post.content.take(60),
            )
            tabBackStack.select(MehfilTab.CONNECTIONS)
        },
        onAcceptDm = { userId ->
            dmChatNavigated.value = false
            viewModel.acceptDm(userId)
        },
        onDeclineDm = viewModel::declineDm,
        onOpenDmChat = { onNavigate(Routes.DM_CHAT) },
    )

    TourManager(
        dataStore = viewModel.dataStore,
        steps = mehfilTourSteps(),
        section = "mehfil",
        askOnFirstVisit = false,
        onTourStateReady = { tourState = it },
    )
    }
    }
}
