package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firestore.unwrapFirestoreException
import com.example.data.model.AccountModerationAction
import com.example.data.model.AccountModerationActionType
import com.example.data.model.AdminMember
import com.example.data.model.AdminNotification
import com.example.data.model.AppealStatus
import com.example.data.model.AppealType
import com.example.data.model.AuthFormValidator
import com.example.data.model.AuthorProfile
import com.example.data.model.BlockedUser
import com.example.data.model.BookmarkItem
import com.example.data.model.ConsentRecord
import com.example.data.model.ConsentRequirement
import com.example.data.model.ConsentStatus
import com.example.data.model.ContentModerationStatus
import com.example.data.model.Conversation
import com.example.data.model.CopyrightComplaint
import com.example.data.model.DefaultAvatarType
import com.example.data.model.DirectMessage
import com.example.data.model.FollowConnectionItem
import com.example.data.model.FollowRelation
import com.example.data.model.FollowerRelation
import com.example.data.model.LegalDocType
import com.example.data.model.LegalDocumentRevision
import com.example.data.model.LegalDocumentsCatalog
import com.example.data.model.LiteraryComment
import com.example.data.model.LiteraryPost
import com.example.data.model.ModerationAppeal
import com.example.data.model.ModerationAuditLog
import com.example.data.model.ModerationReport
import com.example.data.model.NotificationFeedItem
import com.example.data.model.NotificationPreferences
import com.example.data.model.PostType
import com.example.data.model.ReportDialogRequest
import com.example.data.model.ReportPriority
import com.example.data.model.ReportReason
import com.example.data.model.ReportStatus
import com.example.data.model.ResolvedLegalDocuments
import com.example.data.model.SafetyNotification
import com.example.data.model.SafetyReport
import com.example.data.model.UserDeviceToken
import com.example.data.model.UserNotificationState
import com.example.data.model.UserReport
import com.example.data.model.UserSafetyState
import com.example.data.model.UsernameValidationResult
import com.example.data.model.UsernameValidator
import com.example.data.model.evaluateConsentRequirement
import com.example.data.model.resolveNotificationFeedItems
import com.example.data.repository.LiteraryRepository
import com.example.data.repository.SafetyModerationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface PhotoUploadState {
    data object Idle : PhotoUploadState
    data class Uploading(val stepMessage: String) : PhotoUploadState
    data class Error(val message: String) : PhotoUploadState
}

enum class FeedFilter(val label: String) {
    ALL("All Works"),
    FOLLOWING("Following"),
    POETRY("କବିତା • Poetry"),
    STORY("ଗଳ୍ପ • Stories"),
    ARTICLE("ପ୍ରବନ୍ଧ • Articles"),
    TEXT("ମୁକ୍ତ ଲେଖା • Text")
}

@OptIn(ExperimentalCoroutinesApi::class)
class JagrutiViewModel(
    private val repository: LiteraryRepository,
    val currentUserId: String,
    private val userDisplayName: String?,
    private val userEmail: String?,
    val isEmailVerified: Boolean,
    userPhotoUrl: String? = null,
    private val autoSyncEmailPhoto: Boolean = true,
    private val onEmailPhotoRemovedChange: (Boolean) -> Unit = {},
    private val authProviders: List<String> = emptyList(),
    private val requireUsernameConfirmationIfNew: Boolean = false
) : ViewModel() {

    private val safetyRepository = SafetyModerationRepository(
        db = repository.firestoreDb,
        auth = repository.firebaseAuth
    )

    val emailPhotoUrl: String? = userPhotoUrl?.trim()?.takeIf {
        (it.startsWith("https://") || it.startsWith("http://")) && it.length <= 2048
    }

    val isPrimaryAdmin: Boolean =
        isEmailVerified && userEmail.equals("jagruti.emagazine@gmail.com", ignoreCase = true)

    val isAdminUser: StateFlow<Boolean> = if (isPrimaryAdmin) {
        MutableStateFlow(true)
    } else {
        repository.observeIsAdminDoc(currentUserId)
            .catch { e -> handleStreamCatch(e, "isAdminDoc"); emit(false) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)
    }

    private val _selectedFeedFilter = MutableStateFlow(FeedFilter.ALL)
    val selectedFeedFilter: StateFlow<FeedFilter> = _selectedFeedFilter.asStateFlow()

    private val _selectedLanguage = MutableStateFlow("All")
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _activePostId = MutableStateFlow<String?>(null)
    private val _activeAuthorId = MutableStateFlow<String?>(null)
    private val _connectionsAuthorId = MutableStateFlow<String?>(null)
    private val _activeConversationId = MutableStateFlow<String?>(null)

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _photoUploadState = MutableStateFlow<PhotoUploadState>(PhotoUploadState.Idle)
    val photoUploadState: StateFlow<PhotoUploadState> = _photoUploadState.asStateFlow()

    private val _legalRetryTick = MutableStateFlow(0)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureAuthorProfileAndPrivateInfo(
                displayName = userDisplayName,
                email = userEmail,
                authPhotoUrl = emailPhotoUrl,
                autoSyncEmailPhoto = autoSyncEmailPhoto,
                authProviders = authProviders,
                emailVerified = isEmailVerified,
                requireUsernameConfirmationIfNew = requireUsernameConfirmationIfNew
            )
                .onSuccess { profile ->
                    repository.syncLegacyFollowEdges(profile)
                }
                .onFailure { e ->
                    Log.w(TAG, "Profile initialization warning: ${e.message}")
                }
        }
    }

    val myProfile: StateFlow<AuthorProfile?> = repository.observeAuthorProfile(currentUserId)
        .catch { e -> handleStreamCatch(e, "myProfile") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val blockedUsers: StateFlow<List<BlockedUser>> = repository.observeBlockedUsers(currentUserId)
        .catch { e -> handleStreamCatch(e, "blockedUsers") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val blockedAuthorIds: StateFlow<Set<String>> = blockedUsers
        .map { list -> list.map { it.blockedAuthorId.ifBlank { it.id } }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val allPostsState: StateFlow<UiState<List<LiteraryPost>>> = combine(
        repository.observePublishedPosts().toUiState("posts"),
        blockedAuthorIds
    ) { postsUiState, blocked ->
        when (postsUiState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> postsUiState
            is UiState.Success -> UiState.Success(
                postsUiState.data
                    .filter { it.id.isNotBlank() && it.status == "published" && it.authorId !in blocked }
                    .distinctBy { it.id }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val publishedPostCountsByAuthor: StateFlow<Map<String, Int>> = allPostsState
        .map { state ->
            when (state) {
                is UiState.Success -> state.data
                    .filter { it.authorId.isNotBlank() && it.status == "published" }
                    .distinctBy { it.id }
                    .groupingBy { it.authorId }
                    .eachCount()
                else -> emptyMap()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    private val rawMyPostsState: StateFlow<UiState<List<LiteraryPost>>> = repository.observeAuthorPosts(currentUserId)
        .toUiState("myPosts")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val myPostsState: StateFlow<UiState<List<LiteraryPost>>> = rawMyPostsState
        .map { state ->
            when (state) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> state
                is UiState.Success -> UiState.Success(
                    state.data.filter { it.id.isNotBlank() && it.status == "published" }.distinctBy { it.id }
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val myModeratedPosts: StateFlow<List<LiteraryPost>> = rawMyPostsState
        .map { state ->
            when (state) {
                is UiState.Success -> state.data
                    .filter { it.id.isNotBlank() && ContentModerationStatus.isRestricted(it.status) }
                    .distinctBy { it.id }
                else -> emptyList()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val allAuthorsForAdminState: StateFlow<UiState<List<AuthorProfile>>> = repository.observeAuthorsDirectory()
        .map { authors ->
            authors.filter { (it.authorId.ifBlank { it.id }).isNotBlank() && it.displayName.isNotBlank() }
                .distinctBy { it.authorId.ifBlank { it.id } }
        }
        .toUiState("authors")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val authorsDirectoryState: StateFlow<UiState<List<AuthorProfile>>> = combine(
        allAuthorsForAdminState,
        blockedAuthorIds
    ) { state, blocked ->
        when (state) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> state
            is UiState.Success -> UiState.Success(
                state.data.filter { author ->
                    val aid = author.authorId.ifBlank { author.id }
                    val hiddenAccount = aid != currentUserId &&
                        author.accountStatus.lowercase() in setOf("suspended", "terminated")
                    aid !in blocked && !hiddenAccount
                }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val authorsById: StateFlow<Map<String, AuthorProfile>> = combine(
        allAuthorsForAdminState,
        myProfile
    ) { state, me ->
        val map = when (state) {
            is UiState.Success -> state.data.associateBy { it.authorId.ifBlank { it.id } }.toMutableMap()
            else -> mutableMapOf()
        }
        if (me != null) {
            val myKey = me.authorId.ifBlank { me.id }.ifBlank { currentUserId }
            if (myKey.isNotBlank()) {
                map[myKey] = me
            }
        }
        map.toMap()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val conversationsState: StateFlow<UiState<List<Conversation>>> = repository.observeConversations(currentUserId)
        .toUiState("conversations")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val totalUnreadMessages: StateFlow<Int> = conversationsState
        .map { state ->
            when (state) {
                is UiState.Success -> state.data.sumOf { it.unreadCountFor(currentUserId) }
                else -> 0
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val activeConversation: StateFlow<Conversation?> = combine(
        conversationsState,
        _activeConversationId
    ) { convState, activeId ->
        if (activeId == null || convState !is UiState.Success) null
        else convState.data.firstOrNull { it.id == activeId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val activeMessagesState: StateFlow<UiState<List<DirectMessage>>> = _activeConversationId
        .flatMapLatest { convId ->
            if (convId == null) flowOf(UiState.Success(emptyList()))
            else repository.observeMessages(convId, currentUserId).toUiState("messages")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activePeerBlockedMe: StateFlow<Boolean> = activeConversation
        .map { it?.otherParticipantId(currentUserId) ?: "" }
        .flatMapLatest { peerId ->
            if (peerId.isBlank()) flowOf(false)
            else repository.observeIsBlockedBy(peerId, currentUserId)
                .catch { e -> handleStreamCatch(e, "peerBlockedMe"); emit(false) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val followingList: StateFlow<List<FollowRelation>> = repository.observeFollowingList(currentUserId)
        .catch { e -> handleStreamCatch(e, "following") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val followingIds: StateFlow<Set<String>> = followingList
        .map { list -> list.map { it.targetAuthorId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val bookmarksList: StateFlow<List<BookmarkItem>> = repository.observeBookmarks(currentUserId)
        .catch { e -> handleStreamCatch(e, "bookmarks") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val bookmarkedPostIds: StateFlow<Set<String>> = bookmarksList
        .map { list -> list.map { it.postId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val filteredFeedState: StateFlow<UiState<List<LiteraryPost>>> = combine(
        allPostsState,
        selectedFeedFilter,
        selectedLanguage,
        followingIds
    ) { postsState, filter, language, followed ->
        when (postsState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> postsState
            is UiState.Success -> {
                val filtered = postsState.data.filter { post ->
                    val matchesScope = when (filter) {
                        FeedFilter.ALL -> true
                        FeedFilter.FOLLOWING -> post.authorId in followed || post.authorId == currentUserId
                        FeedFilter.POETRY -> post.postType == "POETRY"
                        FeedFilter.STORY -> post.postType == "STORY"
                        FeedFilter.ARTICLE -> post.postType == "ARTICLE"
                        FeedFilter.TEXT -> post.postType == "TEXT"
                    }
                    val matchesLang = language == "All" || post.language.equals(language, ignoreCase = true)
                    matchesScope && matchesLang
                }
                UiState.Success(filtered)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activePostState: StateFlow<UiState<LiteraryPost?>> = _activePostId
        .flatMapLatest { postId ->
            if (postId == null) flowOf(UiState.Success(null))
            else repository.observePost(postId).toUiState("activePost")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val activePostAppreciated: StateFlow<Boolean> = _activePostId
        .flatMapLatest { postId ->
            if (postId == null) flowOf(false)
            else repository.observeIsAppreciated(postId, currentUserId)
                .catch { e -> handleStreamCatch(e, "appreciation"); emit(false) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val activePostComments: StateFlow<UiState<List<LiteraryComment>>> = combine(
        _activePostId.flatMapLatest { postId ->
            if (postId == null) flowOf(UiState.Success(emptyList()))
            else repository.observeComments(postId).toUiState("comments")
        },
        blockedAuthorIds
    ) { commentsState, blocked ->
        when (commentsState) {
            is UiState.Success -> UiState.Success(commentsState.data.filter { it.authorId !in blocked })
            else -> commentsState
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val inspectedAuthorProfile: StateFlow<AuthorProfile?> = _activeAuthorId
        .flatMapLatest { authorId ->
            if (authorId == null) flowOf(null)
            else repository.observeAuthorProfile(authorId)
                .catch { e -> handleStreamCatch(e, "inspectedAuthor") }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val inspectedAuthorPosts: StateFlow<UiState<List<LiteraryPost>>> = _activeAuthorId
        .flatMapLatest { authorId ->
            if (authorId == null) flowOf(UiState.Success(emptyList()))
            else repository.observeAuthorPosts(authorId)
                .map { posts -> posts.filter { it.id.isNotBlank() && it.status == "published" }.distinctBy { it.id } }
                .toUiState("inspectedAuthorPosts")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val connectionsAuthorProfile: StateFlow<AuthorProfile?> = _connectionsAuthorId
        .flatMapLatest { authorId ->
            if (authorId == null) flowOf(null)
            else repository.observeAuthorProfile(authorId)
                .catch { e -> handleStreamCatch(e, "connectionsAuthor") }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private fun resolveFollowerConnections(
        relationsState: UiState<List<FollowerRelation>>,
        directoryState: UiState<List<AuthorProfile>>,
        directory: Map<String, AuthorProfile>,
        ownerAuthorId: String
    ): UiState<List<FollowConnectionItem>> {
        if (relationsState is UiState.Error) return relationsState
        if (directoryState is UiState.Error) return UiState.Error(directoryState.message)
        if (relationsState is UiState.Loading || directoryState is UiState.Loading) return UiState.Loading
        val relations = (relationsState as UiState.Success).data
        val resolved = relations.mapNotNull { rel ->
            val uid = rel.followerId.ifBlank { rel.id }.trim()
            if (uid.isBlank() || uid == ownerAuthorId) return@mapNotNull null
            val full = directory[uid] ?: return@mapNotNull null
            val cleanName = full.displayName.trim()
            if (cleanName.isBlank()) return@mapNotNull null
            FollowConnectionItem(
                authorId = uid,
                displayName = cleanName,
                odiaName = full.odiaName.trim(),
                handle = full.handle.trim(),
                role = full.role.ifBlank { "Writer" },
                photoUrl = full.photoUrl.trim(),
                profilePictureUrl = full.profilePictureUrl.trim(),
                googlePhotoUrl = full.googlePhotoUrl.trim(),
                defaultAvatarType = full.defaultAvatarType.trim(),
                isVerified = full.isVerified,
                profile = full
            )
        }.distinctBy { it.authorId }
        return UiState.Success(resolved)
    }

    private fun resolveFollowingConnections(
        relationsState: UiState<List<FollowRelation>>,
        directoryState: UiState<List<AuthorProfile>>,
        directory: Map<String, AuthorProfile>,
        ownerAuthorId: String
    ): UiState<List<FollowConnectionItem>> {
        if (relationsState is UiState.Error) return relationsState
        if (directoryState is UiState.Error) return UiState.Error(directoryState.message)
        if (relationsState is UiState.Loading || directoryState is UiState.Loading) return UiState.Loading
        val relations = (relationsState as UiState.Success).data
        val resolved = relations.mapNotNull { rel ->
            val uid = rel.targetAuthorId.ifBlank { rel.id }.trim()
            if (uid.isBlank() || uid == ownerAuthorId) return@mapNotNull null
            val full = directory[uid] ?: return@mapNotNull null
            val cleanName = full.displayName.trim()
            if (cleanName.isBlank()) return@mapNotNull null
            FollowConnectionItem(
                authorId = uid,
                displayName = cleanName,
                odiaName = full.odiaName.trim(),
                handle = full.handle.trim(),
                role = full.role.ifBlank { "Writer" },
                photoUrl = full.photoUrl.trim(),
                profilePictureUrl = full.profilePictureUrl.trim(),
                googlePhotoUrl = full.googlePhotoUrl.trim(),
                defaultAvatarType = full.defaultAvatarType.trim(),
                isVerified = full.isVerified,
                profile = full
            )
        }.distinctBy { it.authorId }
        return UiState.Success(resolved)
    }

    val myFollowersState: StateFlow<UiState<List<FollowConnectionItem>>> = combine(
        repository.observeAuthorFollowers(currentUserId).toUiState("myFollowers"),
        allAuthorsForAdminState,
        authorsById
    ) { state, dirState, directory ->
        resolveFollowerConnections(state, dirState, directory, currentUserId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val myFollowingState: StateFlow<UiState<List<FollowConnectionItem>>> = combine(
        repository.observeFollowingList(currentUserId).toUiState("myFollowing"),
        allAuthorsForAdminState,
        authorsById
    ) { state, dirState, directory ->
        resolveFollowingConnections(state, dirState, directory, currentUserId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val inspectedAuthorFollowersState: StateFlow<UiState<List<FollowConnectionItem>>> = combine(
        _activeAuthorId,
        _activeAuthorId.flatMapLatest { authorId ->
            if (authorId == null) flowOf(UiState.Success(emptyList()))
            else repository.observeAuthorFollowers(authorId).toUiState("authorFollowers")
        },
        allAuthorsForAdminState,
        authorsById
    ) { authorId, state, dirState, directory ->
        if (authorId == null) UiState.Success(emptyList())
        else resolveFollowerConnections(state, dirState, directory, authorId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val inspectedAuthorFollowingState: StateFlow<UiState<List<FollowConnectionItem>>> = combine(
        _activeAuthorId,
        _activeAuthorId.flatMapLatest { authorId ->
            when (authorId) {
                null -> flowOf(UiState.Success(emptyList()))
                currentUserId -> repository.observeFollowingList(currentUserId).toUiState("myFollowing")
                else -> repository.observeAuthorFollowing(authorId).toUiState("authorFollowing")
            }
        },
        allAuthorsForAdminState,
        authorsById
    ) { authorId, state, dirState, directory ->
        if (authorId == null) UiState.Success(emptyList())
        else resolveFollowingConnections(state, dirState, directory, authorId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val connectionsFollowersState: StateFlow<UiState<List<FollowConnectionItem>>> = combine(
        _connectionsAuthorId,
        _connectionsAuthorId.flatMapLatest { authorId ->
            if (authorId == null) flowOf(UiState.Success(emptyList()))
            else repository.observeAuthorFollowers(authorId).toUiState("connectionsFollowers")
        },
        allAuthorsForAdminState,
        authorsById
    ) { authorId, state, dirState, directory ->
        if (authorId == null) UiState.Success(emptyList())
        else resolveFollowerConnections(state, dirState, directory, authorId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val connectionsFollowingState: StateFlow<UiState<List<FollowConnectionItem>>> = combine(
        _connectionsAuthorId,
        _connectionsAuthorId.flatMapLatest { authorId ->
            when (authorId) {
                null -> flowOf(UiState.Success(emptyList()))
                currentUserId -> repository.observeFollowingList(currentUserId).toUiState("myFollowing")
                else -> repository.observeAuthorFollowing(authorId).toUiState("connectionsFollowing")
            }
        },
        allAuthorsForAdminState,
        authorsById
    ) { authorId, state, dirState, directory ->
        if (authorId == null) UiState.Success(emptyList())
        else resolveFollowingConnections(state, dirState, directory, authorId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    // --- Task 3: User Safety, Reporting, Copyright & Admin Moderation Streams ---

    val mySafetyState: StateFlow<UserSafetyState?> = safetyRepository.observeMySafetyState(currentUserId)
        .catch { e -> handleStreamCatch(e, "mySafetyState") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val myModerationActions: StateFlow<List<AccountModerationAction>> = safetyRepository.observeMyModerationActions(currentUserId)
        .catch { e -> handleStreamCatch(e, "myModerationActions") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val myAppeals: StateFlow<List<ModerationAppeal>> = safetyRepository.observeMyAppeals(currentUserId)
        .catch { e -> handleStreamCatch(e, "myAppeals") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val mySafetyNotifications: StateFlow<List<SafetyNotification>> = safetyRepository.observeMySafetyNotifications(currentUserId)
        .catch { e -> handleStreamCatch(e, "mySafetyNotifications") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val unreadSafetyNotificationsCount: StateFlow<Int> = mySafetyNotifications
        .map { list -> list.count { !it.isRead } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val mySafetyReports: StateFlow<List<SafetyReport>> = safetyRepository.observeMySafetyReports(currentUserId)
        .catch { e -> handleStreamCatch(e, "mySafetyReports") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val myCopyrightComplaints: StateFlow<List<CopyrightComplaint>> = safetyRepository.observeMyCopyrightComplaints(currentUserId)
        .catch { e -> handleStreamCatch(e, "myCopyrightComplaints") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val adminSafetyReports: StateFlow<List<SafetyReport>> = isAdminUser
        .flatMapLatest { isAdmin ->
            if (!isAdmin) flowOf(emptyList())
            else safetyRepository.observeAllSafetyReportsForAdmin()
                .catch { e -> handleStreamCatch(e, "adminSafetyReports") }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val adminCopyrightComplaints: StateFlow<List<CopyrightComplaint>> = isAdminUser
        .flatMapLatest { isAdmin ->
            if (!isAdmin) flowOf(emptyList())
            else safetyRepository.observeAllCopyrightComplaintsForAdmin()
                .catch { e -> handleStreamCatch(e, "adminCopyrightComplaints") }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val adminModerationActions: StateFlow<List<AccountModerationAction>> = isAdminUser
        .flatMapLatest { isAdmin ->
            if (!isAdmin) flowOf(emptyList())
            else safetyRepository.observeAllModerationActionsForAdmin()
                .catch { e -> handleStreamCatch(e, "adminModerationActions") }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val adminModerationAppeals: StateFlow<List<ModerationAppeal>> = isAdminUser
        .flatMapLatest { isAdmin ->
            if (!isAdmin) flowOf(emptyList())
            else safetyRepository.observeAllAppealsForAdmin()
                .catch { e -> handleStreamCatch(e, "adminModerationAppeals") }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val adminModerationAuditLogs: StateFlow<List<ModerationAuditLog>> = isAdminUser
        .flatMapLatest { isAdmin ->
            if (!isAdmin) flowOf(emptyList())
            else safetyRepository.observeAuditLogsForAdmin()
                .catch { e -> handleStreamCatch(e, "adminModerationAuditLogs") }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val myReports: StateFlow<List<ModerationReport>> = repository.observeMyReports(currentUserId)
        .catch { e -> handleStreamCatch(e, "myReports") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val adminReports: StateFlow<List<ModerationReport>> = isAdminUser
        .flatMapLatest { isAdmin ->
            if (!isAdmin) flowOf(emptyList())
            else repository.observeAllReportsForAdmin()
                .catch { e -> handleStreamCatch(e, "adminReports") }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val adminPostsState: StateFlow<UiState<List<LiteraryPost>>> = isAdminUser
        .flatMapLatest { isAdmin ->
            if (!isAdmin) flowOf(UiState.Success(emptyList()))
            else repository.observeAllPostsForAdmin().toUiState("adminPosts")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val adminUserReports: StateFlow<List<UserReport>> = isAdminUser
        .flatMapLatest { isAdmin ->
            if (!isAdmin) flowOf(emptyList())
            else repository.observeAllUserReportsForAdmin()
                .catch { e -> handleStreamCatch(e, "adminUserReports") }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val adminMembers: StateFlow<List<AdminMember>> = if (isPrimaryAdmin) {
        repository.observeAdminMembers()
            .catch { e -> handleStreamCatch(e, "adminMembers") }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())
    } else {
        MutableStateFlow(emptyList())
    }

    val adminDraftAnnouncements: StateFlow<List<LiteraryPost>> = combine(
        adminPostsState,
        isAdminUser
    ) { state, isAdmin ->
        if (!isAdmin || state !is UiState.Success) emptyList()
        else state.data.filter { it.status == "draft" && it.authorId == currentUserId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val adminSentNotifications: StateFlow<List<AdminNotification>> = repository.observeAdminNotifications()
        .catch { e -> handleStreamCatch(e, "adminNotifications"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val userNotificationStates: StateFlow<Map<String, UserNotificationState>> =
        repository.observeUserNotificationStates(currentUserId)
            .catch { e -> handleStreamCatch(e, "userNotificationStates"); emit(emptyMap()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyMap())

    val notificationPreferences: StateFlow<NotificationPreferences> =
        repository.observeNotificationPreferences(currentUserId)
            .catch { e -> handleStreamCatch(e, "notificationPrefs"); emit(NotificationPreferences(userId = currentUserId)) }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                NotificationPreferences(userId = currentUserId)
            )

    val userDevices: StateFlow<List<UserDeviceToken>> =
        repository.observeUserDevices(currentUserId)
            .catch { e -> handleStreamCatch(e, "userDevices"); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val notificationsState: StateFlow<UiState<List<NotificationFeedItem>>> = combine(
        repository.observeAdminNotifications().toUiState("notifications"),
        userNotificationStates,
        notificationPreferences
    ) { notifState, statesMap, prefs ->
        when (notifState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> notifState
            is UiState.Success -> UiState.Success(
                resolveNotificationFeedItems(
                    notifications = notifState.data,
                    statesById = statesMap,
                    allReadBeforeAt = prefs.allReadBeforeAt
                )
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val unreadNotificationsCount: StateFlow<Int> = notificationsState
        .map { state ->
            when (state) {
                is UiState.Success -> state.data.count { !it.isRead }
                else -> 0
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val legalDocumentsState: StateFlow<UiState<ResolvedLegalDocuments>> = _legalRetryTick
        .flatMapLatest { repository.observeLegalDocuments().toUiState("legalDocuments") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val consentStatusState: StateFlow<UiState<ConsentStatus?>> = _legalRetryTick
        .flatMapLatest { repository.observeConsentStatus(currentUserId).toUiState("consentStatus") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val consentRecords: StateFlow<List<ConsentRecord>> = repository.observeConsentRecords(currentUserId)
        .catch { e -> handleStreamCatch(e, "consentRecords") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val consentRequirementState: StateFlow<UiState<ConsentRequirement>> = combine(
        legalDocumentsState,
        consentStatusState
    ) { docsState, statusState ->
        when {
            docsState is UiState.Error -> UiState.Error(docsState.message)
            statusState is UiState.Error -> UiState.Error(statusState.message)
            docsState is UiState.Loading || statusState is UiState.Loading -> UiState.Loading
            else -> {
                val docs = (docsState as UiState.Success).data
                val status = (statusState as UiState.Success).data
                UiState.Success(evaluateConsentRequirement(status, docs))
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val termsRevisions: StateFlow<List<LegalDocumentRevision>> = adminRevisionsFlow(LegalDocType.TERMS)
    val privacyRevisions: StateFlow<List<LegalDocumentRevision>> = adminRevisionsFlow(LegalDocType.PRIVACY)
    val guidelinesRevisions: StateFlow<List<LegalDocumentRevision>> = adminRevisionsFlow(LegalDocType.GUIDELINES)

    private fun adminRevisionsFlow(docType: LegalDocType): StateFlow<List<LegalDocumentRevision>> =
        isAdminUser
            .flatMapLatest { isAdmin ->
                if (!isAdmin) flowOf(emptyList())
                else repository.observeLegalDocumentRevisions(docType)
                    .catch { e -> handleStreamCatch(e, "revisions_${docType.code}") }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    fun retryLegalStreams() {
        _legalRetryTick.value += 1
    }

    fun submitUserConsent(
        termsAccepted: Boolean,
        guidelinesAccepted: Boolean,
        privacyAcknowledged: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        val docs = (legalDocumentsState.value as? UiState.Success)?.data
            ?: LegalDocumentsCatalog.defaultBundle()
        val existingStatus = (consentStatusState.value as? UiState.Success)?.data
        val consentContext = when {
            existingStatus == null || !existingStatus.termsAccepted || !existingStatus.guidelinesAccepted || !existingStatus.privacyAcknowledged ->
                if (requireUsernameConfirmationIfNew) "signup_consent" else "initial_consent"
            else -> "reconsent_update"
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.recordUserConsent(
                termsAccepted = termsAccepted,
                guidelinesAccepted = guidelinesAccepted,
                privacyAcknowledged = privacyAcknowledged,
                activeDocs = docs,
                existingStatus = existingStatus,
                context = consentContext
            ).onSuccess {
                myProfile.value?.let { repository.syncLegacyFollowEdges(it) }
                emitEvent("Thank you for accepting Jagruti Patrika's agreements.")
                onSuccess()
            }.onFailure { e ->
                emitEvent(e.localizedMessage ?: "Could not save consent. Please check your connection and try again.")
            }
            _isBusy.value = false
        }
    }

    fun publishLegalDocument(
        docType: LegalDocType,
        title: String,
        version: String,
        effectiveDate: String,
        content: String,
        summaryOfChanges: String,
        requiresReacceptance: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        if (!isAdminUser.value) {
            emitEvent("Only authorized Editorial Administrators can publish legal documents.")
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.publishLegalDocument(
                docType = docType,
                title = title,
                version = version,
                effectiveDate = effectiveDate,
                content = content,
                summaryOfChanges = summaryOfChanges,
                requiresReacceptance = requiresReacceptance
            ).onSuccess {
                emitEvent("${docType.title} v${version.trim()} published.")
                onSuccess()
            }.onFailure { e ->
                emitEvent(e.localizedMessage ?: "Could not publish legal document.")
            }
            _isBusy.value = false
        }
    }

    fun selectFeedFilter(filter: FeedFilter) {
        _selectedFeedFilter.value = filter
    }

    fun selectLanguage(language: String) {
        _selectedLanguage.value = language
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setActivePost(postId: String?) {
        _activePostId.value = postId
    }

    fun setActiveAuthor(authorId: String?) {
        _activeAuthorId.value = authorId
    }

    fun setConnectionsAuthor(authorId: String?) {
        _connectionsAuthorId.value = authorId
    }

    fun setActiveConversation(conversationId: String?) {
        _activeConversationId.value = conversationId
    }

    fun clearPhotoUploadError() {
        if (_photoUploadState.value is PhotoUploadState.Error) {
            _photoUploadState.value = PhotoUploadState.Idle
        }
    }

    fun useEmailProfilePhoto(onSuccess: () -> Unit = {}) {
        val url = myProfile.value?.googlePhotoUrl?.trim()?.takeIf { it.isNotBlank() } ?: emailPhotoUrl ?: run {
            emitEvent("No profile picture found on your Google account.")
            return
        }
        if (_photoUploadState.value is PhotoUploadState.Uploading) return
        viewModelScope.launch {
            _isBusy.value = true
            _photoUploadState.value = PhotoUploadState.Uploading("Applying your Google account photo...")
            val result = if (myProfile.value?.hasCustomProfilePicture() == true) {
                // Removing custom photo cleanly deletes Storage copy and restores Google photo
                repository.removeProfilePhoto(
                    onStageChange = { stage ->
                        _photoUploadState.value = PhotoUploadState.Uploading(stage)
                    }
                ).let { removeResult ->
                    if (removeResult.isSuccess && myProfile.value?.googlePhotoUrl.isNullOrBlank()) {
                        repository.updateAuthorPhotoUrl(url)
                    } else {
                        removeResult
                    }
                }
            } else {
                repository.updateAuthorPhotoUrl(url)
            }
            result
                .onSuccess {
                    onEmailPhotoRemovedChange(false)
                    _photoUploadState.value = PhotoUploadState.Idle
                    emitEvent("Google profile picture applied.")
                    onSuccess()
                }
                .onFailure { e ->
                    val message = e.localizedMessage ?: "Could not apply Google profile picture."
                    _photoUploadState.value = PhotoUploadState.Error(message)
                    emitEvent(message)
                }
            _isBusy.value = false
        }
    }

    fun selectDefaultAvatar(avatarType: DefaultAvatarType, onSuccess: () -> Unit = {}) {
        if (_photoUploadState.value is PhotoUploadState.Uploading) return
        viewModelScope.launch {
            _isBusy.value = true
            _photoUploadState.value = PhotoUploadState.Uploading("Saving built-in avatar preference...")
            repository.selectDefaultAvatar(avatarType)
                .onSuccess {
                    _photoUploadState.value = PhotoUploadState.Idle
                    val msg = when (avatarType) {
                        DefaultAvatarType.MALE -> "Default Male Avatar selected."
                        DefaultAvatarType.FEMALE -> "Default Female Avatar selected."
                        DefaultAvatarType.NONE -> "Reverted to literary monogram fallback."
                    }
                    emitEvent(msg)
                    onSuccess()
                }
                .onFailure { e ->
                    val message = e.localizedMessage ?: "Could not save default avatar preference."
                    _photoUploadState.value = PhotoUploadState.Error(message)
                    emitEvent(message)
                }
            _isBusy.value = false
        }
    }

    fun uploadProfilePhoto(jpegBytes: ByteArray, onSuccess: () -> Unit = {}) {
        if (_photoUploadState.value is PhotoUploadState.Uploading) return
        viewModelScope.launch {
            _isBusy.value = true
            _photoUploadState.value = PhotoUploadState.Uploading("Uploading photo to Firebase Storage...")
            repository.uploadAndSetProfilePhoto(
                jpegBytes = jpegBytes,
                onStageChange = { stage ->
                    _photoUploadState.value = PhotoUploadState.Uploading(stage)
                }
            )
                .onSuccess {
                    onEmailPhotoRemovedChange(false)
                    _photoUploadState.value = PhotoUploadState.Idle
                    emitEvent("Profile picture saved.")
                    onSuccess()
                }
                .onFailure { e ->
                    val message = e.localizedMessage ?: "Could not save profile picture."
                    _photoUploadState.value = PhotoUploadState.Error(message)
                    emitEvent(message)
                }
            _isBusy.value = false
        }
    }

    fun removeProfilePhoto(onSuccess: () -> Unit = {}) {
        if (_photoUploadState.value is PhotoUploadState.Uploading) return
        viewModelScope.launch {
            _isBusy.value = true
            _photoUploadState.value = PhotoUploadState.Uploading("Removing custom profile picture...")
            repository.removeProfilePhoto(
                onStageChange = { stage ->
                    _photoUploadState.value = PhotoUploadState.Uploading(stage)
                }
            )
                .onSuccess {
                    onEmailPhotoRemovedChange(true)
                    _photoUploadState.value = PhotoUploadState.Idle
                    emitEvent("Custom profile picture removed.")
                    onSuccess()
                }
                .onFailure { e ->
                    val message = e.localizedMessage ?: "Could not remove profile picture."
                    _photoUploadState.value = PhotoUploadState.Error(message)
                    emitEvent(message)
                }
            _isBusy.value = false
        }
    }

    suspend fun checkUsernameAvailability(rawUsername: String): Result<Boolean> =
        repository.checkUsernameAvailability(rawUsername, currentUserId)

    fun syncLinkedAuthState(
        providers: List<String>,
        email: String?,
        emailVerified: Boolean,
        googlePhotoUrl: String? = null
    ) {
        viewModelScope.launch {
            repository.syncLinkedProvidersToProfile(
                authProviders = providers,
                email = email,
                emailVerified = emailVerified,
                googlePhotoUrl = googlePhotoUrl
            )
        }
    }

    fun completeNewGoogleProfile(
        displayName: String,
        username: String,
        role: String,
        location: String,
        bio: String,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        val nameErr = AuthFormValidator.validateFullName(displayName)
        if (nameErr != null) {
            onError(nameErr)
            emitEvent(nameErr)
            return
        }
        val usernameCheck = UsernameValidator.validate(username)
        if (usernameCheck is UsernameValidationResult.Invalid) {
            onError(usernameCheck.reason)
            emitEvent(usernameCheck.reason)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val existing = myProfile.value
            repository.updateAuthorProfile(
                displayName = displayName,
                odiaName = existing?.odiaName ?: "",
                handle = username,
                role = role.ifBlank { existing?.role ?: "Poet" },
                bio = bio.ifBlank { existing?.bio ?: "Sharing literature, poetry, and stories on Jagruti Patrika." },
                location = location.ifBlank { existing?.location ?: "Odisha" },
                confirmUsername = true
            )
                .onSuccess {
                    emitEvent("Author identity confirmed as @${(usernameCheck as UsernameValidationResult.Valid).username}.")
                    onSuccess()
                }
                .onFailure { e ->
                    val msg = e.localizedMessage ?: "Could not save username."
                    onError(msg)
                    emitEvent(msg)
                }
            _isBusy.value = false
        }
    }

    fun updateProfile(
        displayName: String,
        odiaName: String,
        handle: String,
        role: String,
        bio: String,
        location: String,
        onError: (String) -> Unit = {},
        onSuccess: () -> Unit = {}
    ) {
        AuthFormValidator.validateFullName(displayName)?.let { msg ->
            onError(msg)
            emitEvent(msg)
            return
        }
        val usernameValidation = UsernameValidator.validate(handle)
        if (usernameValidation is UsernameValidationResult.Invalid) {
            onError(usernameValidation.reason)
            emitEvent(usernameValidation.reason)
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateAuthorProfile(displayName, odiaName, handle, role, bio, location, confirmUsername = true)
                .onSuccess {
                    emitEvent("Author profile updated.")
                    onSuccess()
                }
                .onFailure { e ->
                    val msg = e.localizedMessage ?: "Failed to update profile."
                    onError(msg)
                    emitEvent(msg)
                }
            _isBusy.value = false
        }
    }

    fun publishLiteraryWork(
        postType: String,
        category: String,
        language: String,
        title: String,
        body: String,
        tagsRaw: String,
        notifyAllAuthors: Boolean = false,
        announcementType: String = "",
        onPublished: (String) -> Unit
    ) {
        if (mySafetyState.value?.isPublishingBlocked() == true) {
            emitEvent("Your account is currently restricted from publishing. View Account Safety & Appeals in your profile.")
            return
        }
        if (postType !in PostType.creatableCodes) {
            emitEvent("Only text-based literary formats (Poetry, Story, Article, Text Post) are permitted.")
            return
        }
        if (body.isBlank()) {
            emitEvent("Please write your literary text before publishing.")
            return
        }
        if (postType in PostType.titleRequiredCodes && title.isBlank()) {
            emitEvent("Please provide a title for your poetry, story, or article.")
            return
        }

        val author = myProfile.value ?: AuthorProfile(
            id = currentUserId,
            authorId = currentUserId,
            displayName = userDisplayName?.takeIf { it.isNotBlank() } ?: "Odia Writer",
            handle = "writer_${currentUserId.take(4)}",
            role = "Poet"
        )
        val tags = tagsRaw.split(",")
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
            .take(5)

        val effectiveBroadcast = isAdminUser.value && notifyAllAuthors

        viewModelScope.launch {
            _isBusy.value = true
            repository.publishPost(
                author = author,
                postType = postType,
                category = category,
                language = language,
                title = title,
                body = body,
                tags = tags,
                imageBase64 = null,
                status = "published",
                announcementType = if (effectiveBroadcast) announcementType.ifBlank { category } else "",
                isAdminAnnouncement = effectiveBroadcast,
                notifyAllAuthors = effectiveBroadcast
            ).onSuccess { postId ->
                emitEvent(
                    if (effectiveBroadcast) "Published & notified all registered authors!"
                    else "Published to Jagruti Patrika!"
                )
                onPublished(postId)
            }.onFailure { e ->
                emitEvent(e.localizedMessage ?: "Could not publish post.")
            }
            _isBusy.value = false
        }
    }

    fun publishAdminAnnouncement(
        announcementType: String,
        language: String,
        title: String,
        body: String,
        tagsRaw: String,
        saveAsDraft: Boolean,
        notifyAllAuthors: Boolean,
        existingDraft: LiteraryPost? = null,
        onDone: (String) -> Unit = {}
    ) {
        if (!isAdminUser.value) return
        if (title.isBlank()) {
            emitEvent("Please enter an announcement title.")
            return
        }
        if (body.isBlank()) {
            emitEvent("Please write the announcement details.")
            return
        }

        val author = myProfile.value ?: AuthorProfile(
            id = currentUserId,
            authorId = currentUserId,
            displayName = userDisplayName?.takeIf { it.isNotBlank() } ?: "Editorial Desk",
            handle = "editorial_${currentUserId.take(4)}",
            role = "Established Author"
        )
        val tags = tagsRaw.split(",")
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
            .take(5)
            .ifEmpty { listOf("announcement", "notice") }

        val targetStatus = if (saveAsDraft) "draft" else "published"
        val effectiveBroadcast = !saveAsDraft && notifyAllAuthors

        viewModelScope.launch {
            _isBusy.value = true
            if (existingDraft != null && !saveAsDraft) {
                repository.publishDraftPostAndNotify(
                    post = existingDraft,
                    title = title,
                    body = body,
                    category = "Culture & Heritage",
                    language = language,
                    tags = tags,
                    announcementType = announcementType,
                    notifyAllAuthors = effectiveBroadcast,
                    authorName = author.displayName
                ).onSuccess {
                    emitEvent(
                        if (effectiveBroadcast) "Announcement published & sent to all authors!"
                        else "Announcement published."
                    )
                    onDone(existingDraft.id)
                }.onFailure { e ->
                    emitEvent(e.localizedMessage ?: "Could not publish draft announcement.")
                }
            } else if (existingDraft != null && saveAsDraft) {
                repository.updatePost(
                    postId = existingDraft.id,
                    title = title,
                    body = body,
                    category = existingDraft.category,
                    language = language,
                    tags = tags,
                    status = "draft"
                ).onSuccess {
                    emitEvent("Draft announcement updated.")
                    onDone(existingDraft.id)
                }.onFailure { e ->
                    emitEvent(e.localizedMessage ?: "Could not update draft.")
                }
            } else {
                repository.publishPost(
                    author = author,
                    postType = "TEXT",
                    category = "Culture & Heritage",
                    language = language,
                    title = title,
                    body = body,
                    tags = tags,
                    imageBase64 = null,
                    status = targetStatus,
                    announcementType = announcementType,
                    isAdminAnnouncement = true,
                    notifyAllAuthors = effectiveBroadcast
                ).onSuccess { postId ->
                    emitEvent(
                        when {
                            saveAsDraft -> "Announcement saved as draft (no notifications sent)."
                            effectiveBroadcast -> "Announcement published & sent to all registered authors!"
                            else -> "Announcement published without broadcast."
                        }
                    )
                    onDone(postId)
                }.onFailure { e ->
                    emitEvent(e.localizedMessage ?: "Could not save announcement.")
                }
            }
            _isBusy.value = false
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(notificationId)
        }
    }

    fun markAllNotificationsRead() {
        val currentFeed = (notificationsState.value as? UiState.Success)?.data ?: emptyList()
        val unreadIds = currentFeed.filter { !it.isRead }.map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            repository.markAllNotificationsRead(unreadIds)
                .onSuccess { emitEvent("All notifications marked as read.") }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Could not mark all notifications as read.") }
        }
    }

    fun setPushNotificationsEnabled(enabled: Boolean, deviceId: String? = null) {
        viewModelScope.launch {
            repository.updatePushNotificationsEnabled(enabled, deviceId)
                .onSuccess {
                    emitEvent(
                        if (enabled) "Push notifications enabled for this device."
                        else "Push notifications paused. You will still receive in-app notifications."
                    )
                }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Could not update notification settings.") }
        }
    }

    fun registerDeviceToken(deviceId: String, fcmToken: String, deviceLabel: String) {
        val pushEnabled = notificationPreferences.value.pushEnabled
        viewModelScope.launch {
            repository.upsertDeviceToken(
                deviceId = deviceId,
                fcmToken = fcmToken,
                deviceLabel = deviceLabel,
                pushEnabled = pushEnabled
            )
        }
    }

    suspend fun removeDeviceTokenOnSignOut(deviceId: String) {
        repository.removeDeviceToken(deviceId)
    }

    fun updateLiteraryWork(
        postId: String,
        title: String,
        body: String,
        category: String,
        language: String,
        tagsRaw: String,
        status: String,
        onDone: () -> Unit = {}
    ) {
        val tags = tagsRaw.split(",")
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotBlank() }
            .take(5)
        viewModelScope.launch {
            _isBusy.value = true
            repository.updatePost(postId, title, body, category, language, tags, status)
                .onSuccess {
                    emitEvent("Publication updated.")
                    onDone()
                }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Update failed.") }
            _isBusy.value = false
        }
    }

    fun deletePost(postId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deletePost(postId)
                .onSuccess {
                    emitEvent("Publication removed.")
                    onDeleted()
                }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Could not delete post.") }
            _isBusy.value = false
        }
    }

    fun toggleAppreciation(postId: String) {
        viewModelScope.launch {
            repository.toggleAppreciation(postId)
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Could not update appreciation.") }
        }
    }

    fun addComment(postId: String, body: String, onAdded: () -> Unit = {}) {
        if (mySafetyState.value?.isPublishingBlocked() == true) {
            emitEvent("Commenting is restricted on your account. View Account Safety in your profile.")
            return
        }
        if (body.isBlank()) return
        val profile = myProfile.value
        val name = profile?.displayName?.ifBlank { userDisplayName ?: "Reader" } ?: (userDisplayName ?: "Reader")
        val role = profile?.role?.ifBlank { "Reader" } ?: "Reader"
        viewModelScope.launch {
            repository.addComment(postId, name, role, body)
                .onSuccess { onAdded() }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Could not post comment.") }
        }
    }

    fun deleteComment(postId: String, commentId: String) {
        viewModelScope.launch {
            repository.deleteComment(postId, commentId)
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Could not delete comment.") }
        }
    }

    fun toggleFollow(author: AuthorProfile) {
        if (author.authorId == currentUserId || author.id == currentUserId) return
        viewModelScope.launch {
            repository.toggleFollow(author)
                .onSuccess { followed ->
                    emitEvent(if (followed) "Following ${author.displayName}" else "Unfollowed ${author.displayName}")
                }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Follow update failed.") }
        }
    }

    fun toggleBookmark(post: LiteraryPost) {
        val isBookmarked = post.id in bookmarkedPostIds.value
        viewModelScope.launch {
            repository.toggleBookmark(post, isBookmarked)
                .onSuccess { saved ->
                    emitEvent(if (saved) "Saved to Reading List" else "Removed from Reading List")
                }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Bookmark update failed.") }
        }
    }

    fun submitReport(post: LiteraryPost, reason: String, details: String) {
        viewModelScope.launch {
            repository.submitReport(
                postId = post.id,
                postTitle = post.title.ifBlank { post.body.take(40) },
                reason = reason,
                details = details
            ).onSuccess {
                emitEvent("Report submitted to editorial moderation.")
            }.onFailure { e ->
                emitEvent(e.localizedMessage ?: "Could not submit report.")
            }
        }
    }

    fun moderateReport(report: ModerationReport, flagPost: Boolean) {
        if (!isAdminUser.value) return
        viewModelScope.launch {
            repository.moderateReportAndPost(
                reportId = report.id,
                postId = report.postId,
                reportStatus = if (flagPost) "reviewed" else "dismissed",
                postStatus = if (flagPost) "flagged" else null
            ).onSuccess {
                emitEvent(if (flagPost) "Post flagged and report resolved." else "Report dismissed.")
            }.onFailure { e ->
                emitEvent(e.localizedMessage ?: "Moderation action failed.")
            }
        }
    }

    fun setPostModerationStatus(postId: String, newStatus: String) {
        if (!isAdminUser.value) return
        viewModelScope.launch {
            repository.updatePostStatusAsAdmin(postId, newStatus)
                .onSuccess {
                    emitEvent(
                        if (newStatus == "flagged") "Publication flagged and hidden from feed."
                        else "Publication restored to public feed."
                    )
                }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Status update failed.") }
        }
    }

    fun deletePostAsAdmin(postId: String) {
        if (!isAdminUser.value) return
        viewModelScope.launch {
            repository.deletePostAsAdmin(postId)
                .onSuccess { emitEvent("Publication permanently deleted by admin.") }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Admin delete failed.") }
        }
    }

    fun grantAdmin(author: AuthorProfile) {
        if (!isPrimaryAdmin) return
        viewModelScope.launch {
            repository.grantAdmin(author)
                .onSuccess { emitEvent("${author.displayName} granted Editorial Admin access.") }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Could not grant admin role.") }
        }
    }

    fun revokeAdmin(adminId: String, displayName: String) {
        if (!isPrimaryAdmin) return
        viewModelScope.launch {
            repository.revokeAdmin(adminId)
                .onSuccess { emitEvent("Revoked Editorial Admin access for $displayName.") }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Could not revoke admin role.") }
        }
    }

    fun setAuthorVerification(author: AuthorProfile, verify: Boolean) {
        if (!isAdminUser.value) return
        val targetId = author.authorId.ifBlank { author.id }
        if (targetId.isBlank()) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.setAuthorVerification(targetId, verify)
                .onSuccess {
                    emitEvent(
                        if (verify) "${author.displayName} is now a Verified Author."
                        else "Removed verification badge from ${author.displayName}."
                    )
                }
                .onFailure { e ->
                    emitEvent(e.localizedMessage ?: "Could not update author verification status.")
                }
            _isBusy.value = false
        }
    }

    fun startConversationWith(otherAuthor: AuthorProfile, onReady: (String) -> Unit) {
        if (mySafetyState.value?.isMessagingBlocked() == true) {
            emitEvent("Direct messaging is currently restricted on your account. View Account Safety to appeal.")
            return
        }
        val otherUid = otherAuthor.authorId.ifBlank { otherAuthor.id }
        if (otherUid.isBlank() || otherUid == currentUserId) return

        val existing = (conversationsState.value as? UiState.Success)?.data
            ?.firstOrNull { otherUid in it.participantIds }
        if (existing != null) {
            onReady(existing.id)
            return
        }
        if (otherUid in blockedAuthorIds.value) {
            emitEvent("Unblock ${otherAuthor.displayName} in Profile → Policy & Safety to start a conversation.")
            return
        }

        val me = myProfile.value ?: AuthorProfile(
            id = currentUserId,
            authorId = currentUserId,
            displayName = userDisplayName?.takeIf { it.isNotBlank() } ?: "Odia Writer",
            handle = "writer_${currentUserId.take(4)}",
            role = "Poet"
        )
        viewModelScope.launch {
            _isBusy.value = true
            repository.ensureConversation(me, otherAuthor)
                .onSuccess { convId -> onReady(convId) }
                .onFailure { e ->
                    emitEvent(e.localizedMessage ?: "Unable to start private conversation.")
                }
            _isBusy.value = false
        }
    }

    fun sendDirectMessage(conversationId: String, rawText: String, onSent: () -> Unit = {}) {
        if (mySafetyState.value?.isMessagingBlocked() == true) {
            emitEvent("Direct messaging is currently restricted on your account.")
            return
        }
        val cleanText = rawText.trim()
        if (cleanText.isBlank()) return
        val conv = activeConversation.value ?: run {
            emitEvent("Conversation is still loading.")
            return
        }
        val otherUid = conv.otherParticipantId(currentUserId)
        if (otherUid.isBlank()) return
        if (otherUid in blockedAuthorIds.value) {
            emitEvent("You blocked this author. Unblock them to send messages.")
            return
        }
        if (activePeerBlockedMe.value) {
            emitEvent("You cannot send messages to this author.")
            return
        }

        val me = myProfile.value ?: AuthorProfile(
            id = currentUserId,
            authorId = currentUserId,
            displayName = userDisplayName?.takeIf { it.isNotBlank() } ?: "Odia Writer",
            handle = "writer_${currentUserId.take(4)}"
        )
        val other = authorsById.value[otherUid] ?: AuthorProfile(
            id = otherUid,
            authorId = otherUid,
            displayName = conv.participantNames[otherUid] ?: "Author",
            handle = conv.participantHandles[otherUid] ?: "writer",
            photoUrl = conv.participantPhotos[otherUid] ?: ""
        )

        viewModelScope.launch {
            repository.sendDirectMessage(conversationId, me, other, cleanText)
                .onSuccess { onSent() }
                .onFailure { e ->
                    emitEvent(e.localizedMessage ?: "Could not send message.")
                }
        }
    }

    fun markActiveConversationRead(conversationId: String, messages: List<DirectMessage>) {
        val conv = activeConversation.value
        val hasUnreadCounter = (conv?.unreadCountFor(currentUserId) ?: 0) > 0
        val hasUnreadMessages = messages.any { !it.isRead && it.recipientId == currentUserId }
        if (!hasUnreadCounter && !hasUnreadMessages) return

        viewModelScope.launch {
            repository.markConversationRead(conversationId, messages)
        }
    }

    fun blockAuthor(authorId: String, authorName: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            repository.blockAuthor(authorId, authorName)
                .onSuccess {
                    emitEvent("$authorName has been blocked.")
                    onDone()
                }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Could not block user.") }
        }
    }

    fun unblockAuthor(authorId: String, authorName: String) {
        viewModelScope.launch {
            repository.unblockAuthor(authorId)
                .onSuccess { emitEvent("$authorName unblocked.") }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Could not unblock user.") }
        }
    }

    fun reportAuthor(
        reportedUserId: String,
        reportedUserName: String,
        conversationId: String,
        reason: String,
        details: String
    ) {
        viewModelScope.launch {
            repository.submitUserReport(
                reportedUserId = reportedUserId,
                reportedUserName = reportedUserName,
                conversationId = conversationId,
                reason = reason,
                details = details
            ).onSuccess {
                emitEvent("Author report submitted for editorial review.")
            }.onFailure { e ->
                emitEvent(e.localizedMessage ?: "Could not submit user report.")
            }
        }
    }

    fun moderateUserReport(report: UserReport, reviewed: Boolean) {
        if (!isAdminUser.value) return
        viewModelScope.launch {
            repository.moderateUserReport(
                reportId = report.id,
                status = if (reviewed) "reviewed" else "dismissed"
            ).onSuccess {
                emitEvent(if (reviewed) "User report marked reviewed." else "User report dismissed.")
            }.onFailure { e ->
                emitEvent(e.localizedMessage ?: "Could not update user report.")
            }
        }
    }

    // --- Task 3 Actions ---

    fun submitSafetyReport(
        request: ReportDialogRequest,
        reason: ReportReason,
        description: String,
        onSuccess: (String) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            safetyRepository.submitSafetyReport(request, reason, description)
                .onSuccess { reportId ->
                    emitEvent("Report submitted confidentially for editorial review (Ref: ${reportId.take(8)}).")
                    onSuccess(reportId)
                }
                .onFailure { e ->
                    val msg = e.localizedMessage ?: "Could not submit report."
                    onError(msg)
                    emitEvent(msg)
                }
            _isBusy.value = false
        }
    }

    fun submitCopyrightComplaint(
        complainantName: String,
        contactEmail: String,
        originalWorkDescription: String,
        infringingTargetId: String,
        infringingTargetUrlOrTitle: String,
        infringementExplanation: String,
        evidenceReference: String,
        reportedUserId: String,
        reportedAuthorName: String,
        goodFaithDeclared: Boolean,
        onSuccess: (String) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            safetyRepository.submitCopyrightComplaint(
                complainantName = complainantName,
                contactEmail = contactEmail,
                originalWorkDescription = originalWorkDescription,
                infringingTargetId = infringingTargetId,
                infringingTargetUrlOrTitle = infringingTargetUrlOrTitle,
                infringementExplanation = infringementExplanation,
                evidenceReference = evidenceReference,
                reportedUserId = reportedUserId,
                reportedAuthorName = reportedAuthorName,
                goodFaithDeclared = goodFaithDeclared
            )
                .onSuccess { complaintId ->
                    emitEvent("Copyright complaint filed (Ref: ${complaintId.take(8)}).")
                    onSuccess(complaintId)
                }
                .onFailure { e ->
                    val msg = e.localizedMessage ?: "Could not file copyright complaint."
                    onError(msg)
                    emitEvent(msg)
                }
            _isBusy.value = false
        }
    }

    fun updateSafetyReport(
        report: SafetyReport,
        newStatus: ReportStatus,
        newPriority: ReportPriority,
        resolutionReason: String,
        onDone: () -> Unit = {}
    ) {
        if (!isAdminUser.value) return
        viewModelScope.launch {
            _isBusy.value = true
            safetyRepository.updateSafetyReport(report, newStatus, newPriority, resolutionReason)
                .onSuccess {
                    emitEvent("Report ${report.effectiveId.take(8)} updated to ${newStatus.displayLabel}.")
                    onDone()
                }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Could not update report.") }
            _isBusy.value = false
        }
    }

    fun moderatePostWithReason(
        postId: String,
        postTitle: String,
        authorId: String,
        previousStatus: String,
        newStatus: ContentModerationStatus,
        reason: String,
        relatedReportId: String = "",
        onDone: () -> Unit = {}
    ) {
        if (!isAdminUser.value) return
        viewModelScope.launch {
            _isBusy.value = true
            safetyRepository.moderatePostWithReason(
                postId = postId,
                postTitle = postTitle,
                authorId = authorId,
                previousStatus = previousStatus,
                newStatus = newStatus,
                reason = reason,
                relatedReportId = relatedReportId
            )
                .onSuccess {
                    emitEvent("Publication status updated to ${newStatus.displayLabel}.")
                    onDone()
                }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Moderation action failed.") }
            _isBusy.value = false
        }
    }

    fun deleteReportedCommentWithAudit(
        postId: String,
        commentId: String,
        commentAuthorId: String,
        reason: String,
        relatedReportId: String = "",
        onDone: () -> Unit = {}
    ) {
        if (!isAdminUser.value) return
        viewModelScope.launch {
            _isBusy.value = true
            safetyRepository.deleteReportedCommentWithAudit(
                postId = postId,
                commentId = commentId,
                commentAuthorId = commentAuthorId,
                reason = reason,
                relatedReportId = relatedReportId
            )
                .onSuccess {
                    emitEvent("Reported comment removed and logged.")
                    onDone()
                }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Could not remove comment.") }
            _isBusy.value = false
        }
    }

    fun applyAccountModerationAction(
        targetUserId: String,
        actionType: AccountModerationActionType,
        reason: String,
        durationDays: Int = 7,
        relatedReportId: String = "",
        relatedPostId: String = "",
        relatedComplaintId: String = "",
        onDone: () -> Unit = {}
    ) {
        if (!isAdminUser.value) return
        viewModelScope.launch {
            _isBusy.value = true
            safetyRepository.applyAccountModerationAction(
                targetUserId = targetUserId,
                actionType = actionType,
                reason = reason,
                durationDays = durationDays,
                relatedReportId = relatedReportId,
                relatedPostId = relatedPostId,
                relatedComplaintId = relatedComplaintId
            )
                .onSuccess {
                    emitEvent("Account action (${actionType.displayLabel}) applied.")
                    onDone()
                }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Could not apply moderation action.") }
            _isBusy.value = false
        }
    }

    fun restoreAccountStanding(targetUserId: String, reason: String, onDone: () -> Unit = {}) {
        if (!isAdminUser.value) return
        viewModelScope.launch {
            _isBusy.value = true
            safetyRepository.restoreAccountStanding(targetUserId, reason)
                .onSuccess {
                    emitEvent("Account standing restored to Active.")
                    onDone()
                }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Could not restore account.") }
            _isBusy.value = false
        }
    }

    fun reviewCopyrightComplaint(
        complaint: CopyrightComplaint,
        newStatus: String,
        adminNotes: String,
        onDone: () -> Unit = {}
    ) {
        if (!isAdminUser.value) return
        viewModelScope.launch {
            _isBusy.value = true
            safetyRepository.reviewCopyrightComplaint(complaint, newStatus, adminNotes)
                .onSuccess {
                    emitEvent("Copyright complaint updated to $newStatus.")
                    onDone()
                }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Could not update copyright complaint.") }
            _isBusy.value = false
        }
    }

    fun submitModerationAppeal(
        appealType: AppealType,
        explanation: String,
        actionId: String = "",
        postId: String = "",
        complaintId: String = "",
        evidenceReference: String = "",
        goodFaithStatement: Boolean = false,
        onSuccess: (String) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val appellantName = myProfile.value?.displayName?.ifBlank { userDisplayName ?: "Author" }
            ?: (userDisplayName ?: "Author")
        viewModelScope.launch {
            _isBusy.value = true
            safetyRepository.submitModerationAppeal(
                appealType = appealType,
                explanation = explanation,
                appellantName = appellantName,
                actionId = actionId,
                postId = postId,
                complaintId = complaintId,
                evidenceReference = evidenceReference,
                goodFaithStatement = goodFaithStatement
            )
                .onSuccess { appealId ->
                    emitEvent("Appeal submitted for editorial review (Ref: ${appealId.take(8)}).")
                    onSuccess(appealId)
                }
                .onFailure { e ->
                    val msg = e.localizedMessage ?: "Could not submit appeal."
                    onError(msg)
                    emitEvent(msg)
                }
            _isBusy.value = false
        }
    }

    fun decideModerationAppeal(
        appeal: ModerationAppeal,
        decision: AppealStatus,
        decisionReason: String,
        onDone: () -> Unit = {}
    ) {
        if (!isAdminUser.value) return
        viewModelScope.launch {
            _isBusy.value = true
            safetyRepository.decideModerationAppeal(appeal, decision, decisionReason)
                .onSuccess {
                    emitEvent("Appeal marked ${decision.displayLabel}.")
                    onDone()
                }
                .onFailure { e -> emitEvent(e.localizedMessage ?: "Could not decide appeal.") }
            _isBusy.value = false
        }
    }

    fun markSafetyNotificationRead(notificationId: String) {
        viewModelScope.launch {
            safetyRepository.markSafetyNotificationRead(notificationId)
        }
    }

    fun notifyMessage(message: String) {
        emitEvent(message)
    }

    private fun emitEvent(message: String) {
        _events.tryEmit(message)
    }

    private fun <T> Flow<T>.toUiState(streamName: String): Flow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreException(error)
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Stream error on $streamName", rootError)
                emit(UiState.Error(rootError.message ?: "Unable to load $streamName"))
            }

    private suspend fun handleStreamCatch(error: Throwable, streamName: String) {
        val firestoreError = unwrapFirestoreException(error)
        if (firestoreError == null && error is CancellationException) throw error
        Log.w(TAG, "Non-fatal stream error on $streamName", firestoreError ?: error)
    }

    private companion object {
        const val TAG = "JagrutiVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
