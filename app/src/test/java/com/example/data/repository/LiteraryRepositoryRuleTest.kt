package com.example.data.repository

import com.example.base.FirestoreEmulatorTestBase
import com.example.data.model.PostType
import com.example.ui.auth.linkEmailPasswordToCurrentUser
import com.example.ui.auth.linkedProviderIds
import com.example.ui.auth.registerWithEmail
import com.example.ui.auth.sendPasswordReset
import com.example.ui.auth.signInWithEmail
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.UUID

class LiteraryRepositoryRuleTest : FirestoreEmulatorTestBase() {

    private suspend fun acceptDefaultConsent(repo: LiteraryRepository) {
        withTimeout(DEFAULT_TIMEOUT_MS) {
            val activeDocs = repo.observeLegalDocuments().first()
            repo.recordUserConsent(
                termsAccepted = true,
                guidelinesAccepted = true,
                privacyAcknowledged = true,
                activeDocs = activeDocs,
                existingStatus = null,
                context = "initial_consent"
            ).getOrThrow()
        }
    }

    @Test
    fun ensureProfileAndPublishPoem_authenticatedAuthor_persistsAndStreams() = runBlocking {
        val uid = signInTestUser("poet_${UUID.randomUUID().toString().take(6)}@test.com")
        val repo = LiteraryRepository(firestore, auth)

        val profileResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.ensureAuthorProfileAndPrivateInfo("Fakir Mohan", "fakir@test.com")
        }
        assertTrue("Profile creation failed: ${profileResult.exceptionOrNull()}", profileResult.isSuccess)
        val profile = profileResult.getOrThrow()
        acceptDefaultConsent(repo)

        val postResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.publishPost(
                author = profile,
                postType = PostType.POETRY.code,
                category = "Poetry",
                language = "Odia",
                title = "ଉତ୍କଳ ଗୌରବ",
                body = "ଜୟ ଉତ୍କଳ ଜନନୀ,\nସାହିତ୍ୟର ପୁଣ୍ୟ ଭୂମି।",
                tags = listOf("odia", "poetry"),
                imageBase64 = null
            )
        }
        assertTrue("Publish post failed: ${postResult.exceptionOrNull()}", postResult.isSuccess)
        val postId = postResult.getOrThrow()

        val posts = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observePublishedPosts().first { list -> list.any { it.id == postId } }
        }
        val created = posts.first { it.id == postId }
        assertEquals("ଉତ୍କଳ ଗୌରବ", created.title)
        assertEquals(uid, created.authorId)
        assertEquals("POETRY", created.postType)
    }

    @Test
    fun appreciateAndComment_crossUser_updatesCountsAtomically() = runBlocking {
        val aliceUid = signInTestUser("alice_${UUID.randomUUID().toString().take(6)}@test.com")
        val aliceRepo = LiteraryRepository(firestore, auth)
        val aliceProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.ensureAuthorProfileAndPrivateInfo("Alice Poet", "alice@test.com").getOrThrow()
        }
        acceptDefaultConsent(aliceRepo)
        val postId = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.publishPost(
                author = aliceProfile,
                postType = PostType.STORY.code,
                category = "Short Story",
                language = "Bilingual",
                title = "Chilika Morning",
                body = "Calm boats drifted across Chilika at dawn.",
                tags = listOf("story"),
                imageBase64 = null
            ).getOrThrow()
        }

        val bobUid = signInTestUser("bob_${UUID.randomUUID().toString().take(6)}@test.com")
        val bobRepo = LiteraryRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.ensureAuthorProfileAndPrivateInfo("Bob Reader", "bob@test.com").getOrThrow()
        }
        acceptDefaultConsent(bobRepo)

        val appResult = withTimeout(DEFAULT_TIMEOUT_MS) { bobRepo.toggleAppreciation(postId) }
        assertTrue("Appreciation failed: ${appResult.exceptionOrNull()}", appResult.isSuccess)
        assertTrue(appResult.getOrThrow())

        val commentResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.addComment(postId, "Bob Reader", "Reader", "Beautiful imagery!")
        }
        assertTrue("Comment failed: ${commentResult.exceptionOrNull()}", commentResult.isSuccess)

        val followResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.toggleFollow(aliceProfile.copy(id = aliceUid, authorId = aliceUid))
        }
        assertTrue("Follow failed: ${followResult.exceptionOrNull()}", followResult.isSuccess)
        assertTrue(followResult.getOrThrow())

        val observedPost = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observePost(postId).first { it != null && it.appreciationCount == 1L && it.commentCount == 1L }
        }
        assertNotNull(observedPost)
        assertEquals(1L, observedPost?.appreciationCount)
        assertEquals(1L, observedPost?.commentCount)

        val following = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeFollowingList(bobUid).first { list -> list.any { it.targetAuthorId == aliceUid } }
        }
        assertFalse(following.isEmpty())
    }

    @Test
    fun crossUserPostDelete_isRejectedWithPermissionDenied() = runBlocking {
        signInTestUser("author_${UUID.randomUUID().toString().take(6)}@test.com")
        val authorRepo = LiteraryRepository(firestore, auth)
        val authorProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
            authorRepo.ensureAuthorProfileAndPrivateInfo("Author One", "a1@test.com").getOrThrow()
        }
        acceptDefaultConsent(authorRepo)
        val postId = withTimeout(DEFAULT_TIMEOUT_MS) {
            authorRepo.publishPost(
                author = authorProfile,
                postType = PostType.ARTICLE.code,
                category = "Essay & Thought",
                language = "English",
                title = "Odia Print History",
                body = "Early printing presses transformed Odisha's literary landscape.",
                tags = listOf("history"),
                imageBase64 = null
            ).getOrThrow()
        }

        signInTestUser("intruder_${UUID.randomUUID().toString().take(6)}@test.com")
        val intruderRepo = LiteraryRepository(firestore, auth)
        val deleteResult = withTimeout(DEFAULT_TIMEOUT_MS) { intruderRepo.deletePost(postId) }
        assertTrue(deleteResult.isFailure)
        val firestoreException = deleteResult.exceptionOrNull()?.unwrapFirestoreException()
        assertNotNull(firestoreException)
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, firestoreException?.code)
    }

    @Test
    fun observePublishedPosts_unauthenticated_failsWithPermissionDenied() = runBlocking {
        auth.signOut()
        val repo = LiteraryRepository(firestore, auth)

        var caught: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                repo.observePublishedPosts().first()
            }
        } catch (t: Throwable) {
            caught = t
        }
        assertNotNull("Expected exception for unauthenticated caller", caught)
        assertTrue(caught is IllegalStateException || caught?.unwrapFirestoreException()?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED)
    }

    @Test
    fun rawUnauthenticatedQuery_failsWithPermissionDenied() = runBlocking {
        auth.signOut()
        var caught: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                firestore.collection("posts")
                    .whereEqualTo("status", "published")
                    .snapshots()
                    .first()
            }
        } catch (t: Throwable) {
            caught = t
        }
        assertNotNull(caught)
        val fsEx = caught?.unwrapFirestoreException()
        assertNotNull("Expected FirebaseFirestoreException, got $caught", fsEx)
        assertEquals(FirebaseFirestoreException.Code.PERMISSION_DENIED, fsEx?.code)
    }

    @Test
    fun nonAdminCalls_adminOperations_areRejectedWithPermissionDenied() = runBlocking {
        val authorUid = signInTestUser("writer_${UUID.randomUUID().toString().take(6)}@test.com")
        val authorRepo = LiteraryRepository(firestore, auth)
        val authorProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
            authorRepo.ensureAuthorProfileAndPrivateInfo("Writer One", "w1@test.com").getOrThrow()
        }
        acceptDefaultConsent(authorRepo)
        val postId = withTimeout(DEFAULT_TIMEOUT_MS) {
            authorRepo.publishPost(
                author = authorProfile,
                postType = PostType.POETRY.code,
                category = "Poetry",
                language = "Odia",
                title = "ମହାନଦୀ",
                body = "ଶାନ୍ତ ନଦୀ ବହେ ଧୀରେ।",
                tags = listOf("odia"),
                imageBase64 = null
            ).getOrThrow()
        }

        val regularUid = signInTestUser("reader_${UUID.randomUUID().toString().take(6)}@test.com")
        val regularRepo = LiteraryRepository(firestore, auth)

        val isAdminDoc = withTimeout(FLOW_TIMEOUT_MS) {
            regularRepo.observeIsAdminDoc(regularUid).first()
        }
        assertFalse(isAdminDoc)

        val grantResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            regularRepo.grantAdmin(authorProfile.copy(id = authorUid, authorId = authorUid))
        }
        assertTrue(grantResult.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            grantResult.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val moderatePostResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            regularRepo.updatePostStatusAsAdmin(postId, "flagged")
        }
        assertTrue(moderatePostResult.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            moderatePostResult.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        val adminDeleteResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            regularRepo.deletePostAsAdmin(postId)
        }
        assertTrue(adminDeleteResult.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            adminDeleteResult.exceptionOrNull()?.unwrapFirestoreException()?.code
        )

        var listAdminsCaught: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                regularRepo.observeAdminMembers().first()
            }
        } catch (t: Throwable) {
            listAdminsCaught = t
        }
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            listAdminsCaught?.unwrapFirestoreException()?.code
        )

        var listAllPostsCaught: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                regularRepo.observeAllPostsForAdmin().first()
            }
        } catch (t: Throwable) {
            listAllPostsCaught = t
        }
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            listAllPostsCaught?.unwrapFirestoreException()?.code
        )
    }

    @Test
    fun authorToAuthorMessaging_ensureSendRead_enforcesPrivacyAndUnreadCounts() = runBlocking {
        val aliceEmail = "msg_alice_${UUID.randomUUID().toString().take(6)}@test.com"
        val bobEmail = "msg_bob_${UUID.randomUUID().toString().take(6)}@test.com"
        val charlieEmail = "msg_charlie_${UUID.randomUUID().toString().take(6)}@test.com"

        val aliceUid = signInTestUser(aliceEmail)
        val aliceRepo = LiteraryRepository(firestore, auth)
        val aliceProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.ensureAuthorProfileAndPrivateInfo("Alice Poet", aliceEmail).getOrThrow()
        }
        acceptDefaultConsent(aliceRepo)

        val bobUid = signInTestUser(bobEmail)
        val bobRepo = LiteraryRepository(firestore, auth)
        val bobProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.ensureAuthorProfileAndPrivateInfo("Bob Writer", bobEmail).getOrThrow()
        }
        acceptDefaultConsent(bobRepo)

        // Bob starts a private conversation with Alice and sends an Odia text message
        val convResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.ensureConversation(bobProfile, aliceProfile)
        }
        assertTrue("ensureConversation failed: ${convResult.exceptionOrNull()}", convResult.isSuccess)
        val convId = convResult.getOrThrow()

        val sendResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.sendDirectMessage(convId, bobProfile, aliceProfile, "ନମସ୍କାର, ଆପଣଙ୍କ କବିତା ବହୁତ ସୁନ୍ଦର!")
        }
        assertTrue("sendDirectMessage failed: ${sendResult.exceptionOrNull()}", sendResult.isSuccess)
        val msgId = sendResult.getOrThrow()

        // Alice logs in, sees unreadCount == 1, reads the message, and marks the conversation read
        signInTestUser(aliceEmail)
        val aliceConvUnread = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeConversations(aliceUid).first { list ->
                list.firstOrNull { it.id == convId }?.unreadCountFor(aliceUid) == 1
            }.first { it.id == convId }
        }
        assertEquals(1, aliceConvUnread.unreadCountFor(aliceUid))

        val aliceMessages = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeMessages(convId, aliceUid).first { list -> list.any { it.id == msgId } }
        }
        assertEquals("ନମସ୍କାର, ଆପଣଙ୍କ କବିତା ବହୁତ ସୁନ୍ଦର!", aliceMessages.first { it.id == msgId }.text)
        assertFalse(aliceMessages.first { it.id == msgId }.isRead)

        val markReadResult = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.markConversationRead(convId, aliceMessages)
        }
        assertTrue("markConversationRead failed: ${markReadResult.exceptionOrNull()}", markReadResult.isSuccess)

        val aliceReadMessages = withTimeout(FLOW_TIMEOUT_MS) {
            aliceRepo.observeMessages(convId, aliceUid).first { list ->
                list.firstOrNull { it.id == msgId }?.isRead == true
            }
        }
        assertTrue(aliceReadMessages.first { it.id == msgId }.isRead)

        // Third party Charlie cannot read Alice & Bob's conversation or messages
        val charlieUid = signInTestUser(charlieEmail)
        val charlieRepo = LiteraryRepository(firestore, auth)
        var charlieCaught: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) {
                charlieRepo.observeConversation(convId).first()
            }
        } catch (t: Throwable) {
            charlieCaught = t
        }
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            charlieCaught?.unwrapFirestoreException()?.code
        )
        assertTrue(withTimeout(FLOW_TIMEOUT_MS) { charlieRepo.observeConversations(charlieUid).first() }.none { it.id == convId })

        // Alice blocks Bob and submits a user safety report; Bob cannot message Alice while blocked
        signInTestUser(aliceEmail)
        assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { aliceRepo.blockAuthor(bobUid, "Bob Writer") }.isSuccess)
        assertTrue(
            withTimeout(DEFAULT_TIMEOUT_MS) {
                aliceRepo.submitUserReport(
                    reportedUserId = bobUid,
                    reportedUserName = "Bob Writer",
                    conversationId = convId,
                    reason = "Spam or Unwanted Solicitation",
                    details = "Automated rule verification report"
                )
            }.isSuccess
        )

        signInTestUser(bobEmail)
        assertTrue(withTimeout(FLOW_TIMEOUT_MS) { bobRepo.observeIsBlockedBy(aliceUid, bobUid).first { it } })
        val blockedSend = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.sendDirectMessage(convId, bobProfile, aliceProfile, "Blocked message attempt")
        }
        assertTrue(blockedSend.isFailure)
        val directBlockedWriteResult = runCatching {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("conversations").document(convId)
                    .collection("messages").document()
                    .set(
                        mapOf(
                            "conversationId" to convId,
                            "memberUids" to if (bobUid < aliceUid) listOf(bobUid, aliceUid) else listOf(aliceUid, bobUid),
                            "senderId" to bobUid,
                            "senderName" to "Bob Writer",
                            "senderPhotoUrl" to "",
                            "recipientId" to aliceUid,
                            "text" to "Direct rule check",
                            "isRead" to false,
                            "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                        )
                    ).await()
            }
        }
        assertTrue(directBlockedWriteResult.isFailure)
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            directBlockedWriteResult.exceptionOrNull()?.unwrapFirestoreException()?.code
        )
    }

    @Test
    fun profilePicturePersistence_saveReplaceRemoveAndReloadAfterRelogin_preservesUserData() = runBlocking {
        val email = "avatar_${UUID.randomUUID().toString().take(6)}@test.com"
        val uid = signInTestUser(email)
        val repo1 = LiteraryRepository(firestore, auth)

        val initialProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo1.ensureAuthorProfileAndPrivateInfo("Kabi Samrat", email).getOrThrow()
        }
        assertEquals("", initialProfile.photoUrl)

        withTimeout(DEFAULT_TIMEOUT_MS) {
            repo1.updateAuthorProfile(
                displayName = "Kabi Samrat",
                odiaName = "କବି ସମ୍ରାଟ",
                handle = initialProfile.handle,
                role = "Poet",
                bio = "Preserved literary bio",
                location = "Bhanjanagar, Odisha"
            ).getOrThrow()
        }

        // 1. Save valid HTTPS Storage download URL into existing /authors/{uid} document
        val firstUrl = "https://firebasestorage.googleapis.com/v0/b/test-bucket/o/profile_pictures%2F$uid%2Favatar_1.jpg?alt=media&token=tok1"
        val saveFirstResult = withTimeout(DEFAULT_TIMEOUT_MS) { repo1.updateAuthorPhotoUrl(firstUrl) }
        assertTrue("Saving photoUrl failed: ${saveFirstResult.exceptionOrNull()}", saveFirstResult.isSuccess)

        // Verify immediate observation reflects new URL while keeping existing fields intact
        val updatedImmediately = withTimeout(FLOW_TIMEOUT_MS) {
            repo1.observeAuthorProfile(uid).first { it?.photoUrl == firstUrl }
        }
        assertNotNull(updatedImmediately)
        assertEquals("Preserved literary bio", updatedImmediately?.bio)
        assertEquals("କବି ସମ୍ରାଟ", updatedImmediately?.odiaName)
        assertEquals("Bhanjanagar, Odisha", updatedImmediately?.location)

        // 2. Simulate closing and reopening the app / logging in again with a fresh repository instance
        auth.signOut()
        val reloginUid = signInTestUser(email)
        assertEquals(uid, reloginUid)
        val repoAfterRestart = LiteraryRepository(firestore, auth)
        val ensuredAfterRestart = withTimeout(DEFAULT_TIMEOUT_MS) {
            repoAfterRestart.ensureAuthorProfileAndPrivateInfo("Kabi Samrat", email).getOrThrow()
        }
        assertEquals(firstUrl, ensuredAfterRestart.photoUrl)
        assertEquals("Preserved literary bio", ensuredAfterRestart.bio)

        val observedAfterRestart = withTimeout(FLOW_TIMEOUT_MS) {
            repoAfterRestart.observeAuthorProfile(uid).first { it != null }
        }
        assertEquals(firstUrl, observedAfterRestart?.photoUrl)

        // Verify no duplicate author documents were created for this user
        val authorMatches = withTimeout(DEFAULT_TIMEOUT_MS) {
            repoAfterRestart.observeAuthorsDirectory().first { list -> list.any { it.authorId == uid } }
        }.filter { it.authorId == uid }
        assertEquals(1, authorMatches.size)

        // 3. Replace profile picture with a new URL
        val secondUrl = "https://firebasestorage.googleapis.com/v0/b/test-bucket/o/profile_pictures%2F$uid%2Favatar_2.jpg?alt=media&token=tok2"
        assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { repoAfterRestart.updateAuthorPhotoUrl(secondUrl) }.isSuccess)
        val replaced = withTimeout(FLOW_TIMEOUT_MS) {
            repoAfterRestart.observeAuthorProfile(uid).first { it?.photoUrl == secondUrl }
        }
        assertEquals(secondUrl, replaced?.photoUrl)

        // 4. Reject temporary local file/content URIs (never store local paths in Firestore)
        val localUriAttempt = withTimeout(DEFAULT_TIMEOUT_MS) {
            repoAfterRestart.updateAuthorPhotoUrl("content://media/picker/0/media/999")
        }
        assertTrue(localUriAttempt.isFailure)

        // 5. Cross-user update to another author's photoUrl must be rejected by Firestore rules
        signInTestUser("other_${UUID.randomUUID().toString().take(6)}@test.com")
        var crossUserCaught: Throwable? = null
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                com.google.android.gms.tasks.Tasks.await(
                    firestore.collection("authors").document(uid)
                        .update("photoUrl", "https://evil.example/hijack.jpg")
                )
            }
        } catch (t: Throwable) {
            crossUserCaught = t
        }
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            crossUserCaught?.unwrapFirestoreException()?.code
        )

        // 6. Owner removes profile picture cleanly
        signInTestUser(email)
        val removeResult = withTimeout(DEFAULT_TIMEOUT_MS) { repoAfterRestart.removeProfilePhoto() }
        assertTrue("removeProfilePhoto failed: ${removeResult.exceptionOrNull()}", removeResult.isSuccess)
        val afterRemoval = withTimeout(FLOW_TIMEOUT_MS) {
            repoAfterRestart.observeAuthorProfile(uid).first { it != null && it.photoUrl == "" }
        }
        assertEquals("", afterRemoval?.photoUrl)
        assertEquals("Preserved literary bio", afterRemoval?.bio)
    }

    @Test
    fun emailProfilePhoto_autoSyncsForNewAndExistingBlankProfilesAndPersists() = runBlocking {
        // 1. New user receives their Google email profile photo immediately on creation
        val newEmail = "gphoto_new_${UUID.randomUUID().toString().take(6)}@test.com"
        val newUid = signInTestUser(newEmail)
        val repo = LiteraryRepository(firestore, auth)
        val googlePhoto1 = "https://lh3.googleusercontent.com/a/ACg8ocSampleNewUser=s96-c"

        val createdProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.ensureAuthorProfileAndPrivateInfo("Radhanath Ray", newEmail, authPhotoUrl = googlePhoto1).getOrThrow()
        }
        assertEquals(googlePhoto1, createdProfile.photoUrl)

        val observedNew = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeAuthorProfile(newUid).first { it != null }
        }
        assertEquals(googlePhoto1, observedNew?.photoUrl)

        // 2. Existing user whose profile had blank photoUrl receives email photo without overwriting bio
        val existingEmail = "gphoto_old_${UUID.randomUUID().toString().take(6)}@test.com"
        val existingUid = signInTestUser(existingEmail)
        val legacyCreated = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.ensureAuthorProfileAndPrivateInfo("Madhusudan Rao", existingEmail).getOrThrow()
        }
        assertEquals("", legacyCreated.photoUrl)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.updateAuthorProfile(
                displayName = "Madhusudan Rao",
                odiaName = "ମଧୁସୂଦନ ରାଓ",
                handle = legacyCreated.handle,
                role = "Poet",
                bio = "Existing biography stays intact",
                location = "Puri, Odisha"
            ).getOrThrow()
        }

        val googlePhoto2 = "https://lh3.googleusercontent.com/a/ACg8ocSampleExistingUser=s96-c"
        val syncedExisting = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.ensureAuthorProfileAndPrivateInfo(
                displayName = "Madhusudan Rao",
                email = existingEmail,
                authPhotoUrl = googlePhoto2,
                autoSyncEmailPhoto = true
            ).getOrThrow()
        }
        assertEquals(googlePhoto2, syncedExisting.photoUrl)
        assertEquals("Existing biography stays intact", syncedExisting.bio)
        assertEquals("ମଧୁସୂଦନ ରାଓ", syncedExisting.odiaName)

        // 3. Explicit removal + autoSyncEmailPhoto = false keeps it cleared across reopen
        assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { repo.removeProfilePhoto() }.isSuccess)
        auth.signOut()
        signInTestUser(existingEmail)
        val afterRestartRemoved = withTimeout(DEFAULT_TIMEOUT_MS) {
            repo.ensureAuthorProfileAndPrivateInfo(
                displayName = "Madhusudan Rao",
                email = existingEmail,
                authPhotoUrl = googlePhoto2,
                autoSyncEmailPhoto = false
            ).getOrThrow()
        }
        assertEquals("", afterRestartRemoved.photoUrl)
        assertEquals("Existing biography stays intact", afterRestartRemoved.bio)

        // 4. User can re-apply email photo directly at any time
        assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { repo.updateAuthorPhotoUrl(googlePhoto2) }.isSuccess)
        val restored = withTimeout(FLOW_TIMEOUT_MS) {
            repo.observeAuthorProfile(existingUid).first { it?.photoUrl == googlePhoto2 }
        }
        assertEquals(googlePhoto2, restored?.photoUrl)
    }

    @Test
    fun authorFollowLists_populateCleanupBackfillAndPreventSpoofing() = runBlocking {
        val aliceEmail = "follow_alice_${UUID.randomUUID().toString().take(6)}@test.com"
        val bobEmail = "follow_bob_${UUID.randomUUID().toString().take(6)}@test.com"
        val charlieEmail = "follow_charlie_${UUID.randomUUID().toString().take(6)}@test.com"

        val aliceUid = signInTestUser(aliceEmail)
        val aliceRepo = LiteraryRepository(firestore, auth)
        val aliceProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
            aliceRepo.ensureAuthorProfileAndPrivateInfo("Alice Poet", aliceEmail).getOrThrow()
        }
        acceptDefaultConsent(aliceRepo)

        val bobUid = signInTestUser(bobEmail)
        val bobRepo = LiteraryRepository(firestore, auth)
        withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.ensureAuthorProfileAndPrivateInfo("Bob Writer", bobEmail).getOrThrow()
        }
        acceptDefaultConsent(bobRepo)

        // Bob follows Alice -> both /authors/{aliceUid}/followers/{bobUid} and /authors/{bobUid}/following/{aliceUid} populate
        val followRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.toggleFollow(aliceProfile.copy(id = aliceUid, authorId = aliceUid))
        }
        assertTrue("toggleFollow failed: ${followRes.exceptionOrNull()}", followRes.isSuccess)
        assertTrue(followRes.getOrThrow())

        val aliceFollowers = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeAuthorFollowers(aliceUid).first { list -> list.any { it.followerId == bobUid } }
        }
        assertEquals(1, aliceFollowers.size)
        assertEquals("Bob Writer", aliceFollowers.first().followerName)

        val bobFollowing = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeAuthorFollowing(bobUid).first { list -> list.any { it.targetAuthorId == aliceUid } }
        }
        assertEquals(1, bobFollowing.size)
        assertEquals("Alice Poet", bobFollowing.first().targetName)

        // Third user Charlie can inspect both Alice's followers and Bob's following lists
        val charlieUid = signInTestUser(charlieEmail)
        val charlieRepo = LiteraryRepository(firestore, auth)
        val charlieProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
            charlieRepo.ensureAuthorProfileAndPrivateInfo("Charlie Reader", charlieEmail).getOrThrow()
        }
        acceptDefaultConsent(charlieRepo)
        val charlieSeesFollowers = withTimeout(FLOW_TIMEOUT_MS) {
            charlieRepo.observeAuthorFollowers(aliceUid).first { list -> list.any { it.followerId == bobUid } }
        }
        assertTrue(charlieSeesFollowers.any { it.followerId == bobUid })
        val charlieSeesFollowing = withTimeout(FLOW_TIMEOUT_MS) {
            charlieRepo.observeAuthorFollowing(bobUid).first { list -> list.any { it.targetAuthorId == aliceUid } }
        }
        assertTrue(charlieSeesFollowing.any { it.targetAuthorId == aliceUid })

        // Charlie cannot spoof a follower entry claiming Bob followed Charlie or write into Bob's following list
        var spoofFollowerCaught: Throwable? = null
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                com.google.android.gms.tasks.Tasks.await(
                    firestore.collection("authors").document(charlieUid)
                        .collection("followers").document(bobUid)
                        .set(
                            mapOf(
                                "followerId" to bobUid,
                                "followerName" to "Bob Writer",
                                "followerRole" to "Writer",
                                "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                            )
                        )
                )
            }
        } catch (t: Throwable) {
            spoofFollowerCaught = t
        }
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            spoofFollowerCaught?.unwrapFirestoreException()?.code
        )

        var spoofFollowingCaught: Throwable? = null
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                com.google.android.gms.tasks.Tasks.await(
                    firestore.collection("authors").document(bobUid)
                        .collection("following").document(charlieUid)
                        .set(
                            mapOf(
                                "targetAuthorId" to charlieUid,
                                "targetName" to "Charlie Reader",
                                "targetRole" to "Writer",
                                "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                            )
                        )
                )
            }
        } catch (t: Throwable) {
            spoofFollowingCaught = t
        }
        assertEquals(
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            spoofFollowingCaught?.unwrapFirestoreException()?.code
        )

        // Legacy backfill: write only /users/{charlieUid}/following/{aliceUid} and verify syncLegacyFollowEdges mirrors it
        withTimeout(DEFAULT_TIMEOUT_MS) {
            com.google.android.gms.tasks.Tasks.await(
                firestore.collection("users").document(charlieUid)
                    .collection("following").document(aliceUid)
                    .set(
                        mapOf(
                            "targetAuthorId" to aliceUid,
                            "targetName" to "Alice Poet",
                            "targetRole" to "Poet",
                            "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                        )
                    )
            )
        }
        withTimeout(DEFAULT_TIMEOUT_MS) {
            charlieRepo.syncLegacyFollowEdges(charlieProfile.copy(id = charlieUid, authorId = charlieUid))
        }
        val backfilledAliceFollowers = withTimeout(FLOW_TIMEOUT_MS) {
            charlieRepo.observeAuthorFollowers(aliceUid).first { list -> list.any { it.followerId == charlieUid } }
        }
        assertTrue(backfilledAliceFollowers.any { it.followerId == charlieUid })
        val backfilledCharlieFollowing = withTimeout(FLOW_TIMEOUT_MS) {
            charlieRepo.observeAuthorFollowing(charlieUid).first { list -> list.any { it.targetAuthorId == aliceUid } }
        }
        assertTrue(backfilledCharlieFollowing.any { it.targetAuthorId == aliceUid })

        // Bob unfollows Alice -> removes both mirror edges cleanly
        signInTestUser(bobEmail)
        val unfollowRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            bobRepo.toggleFollow(aliceProfile.copy(id = aliceUid, authorId = aliceUid))
        }
        assertTrue("Unfollow failed: ${unfollowRes.exceptionOrNull()}", unfollowRes.isSuccess)
        assertFalse(unfollowRes.getOrThrow())

        val aliceFollowersAfterUnfollow = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeAuthorFollowers(aliceUid).first { list -> list.none { it.followerId == bobUid } }
        }
        assertFalse(aliceFollowersAfterUnfollow.any { it.followerId == bobUid })
        val bobFollowingAfterUnfollow = withTimeout(FLOW_TIMEOUT_MS) {
            bobRepo.observeAuthorFollowing(bobUid).first { list -> list.none { it.targetAuthorId == aliceUid } }
        }
        assertFalse(bobFollowingAfterUnfollow.any { it.targetAuthorId == aliceUid })

        // Unauthenticated caller fails cleanly on both follower & following streams
        auth.signOut()
        var unauthFollowersCaught: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) { bobRepo.observeAuthorFollowers(aliceUid).first() }
        } catch (t: Throwable) {
            unauthFollowersCaught = t
        }
        assertTrue(
            unauthFollowersCaught is IllegalStateException ||
                unauthFollowersCaught?.unwrapFirestoreException()?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        )

        var unauthFollowingCaught: Throwable? = null
        try {
            withTimeout(FLOW_TIMEOUT_MS) { bobRepo.observeAuthorFollowing(bobUid).first() }
        } catch (t: Throwable) {
            unauthFollowingCaught = t
        }
        assertTrue(
            unauthFollowingCaught is IllegalStateException ||
                unauthFollowingCaught?.unwrapFirestoreException()?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        )
    }

    @Test
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun followAndUnfollow_resolvesRealAuthorNamesPhotosAndExcludesDeletedUsers() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            val userAEmail = "conn_a_${UUID.randomUUID().toString().take(6)}@test.com"
            val userBEmail = "conn_b_${UUID.randomUUID().toString().take(6)}@test.com"
            val deletedEmail = "conn_del_${UUID.randomUUID().toString().take(6)}@test.com"

            val userAUid = signInTestUser(userAEmail)
            val userARepo = LiteraryRepository(firestore, auth)
            val userAPhoto = "https://firebasestorage.googleapis.com/v0/b/test-bucket/o/profile_pictures%2F$userAUid%2Fa.jpg?alt=media&token=a1"
            val userAProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
                userARepo.ensureAuthorProfileAndPrivateInfo(
                    displayName = "Sarala Das",
                    email = userAEmail,
                    authPhotoUrl = userAPhoto
                ).getOrThrow()
            }
            acceptDefaultConsent(userARepo)

            val deletedUid = signInTestUser(deletedEmail)
            val deletedRepo = LiteraryRepository(firestore, auth)
            withTimeout(DEFAULT_TIMEOUT_MS) {
                deletedRepo.ensureAuthorProfileAndPrivateInfo("Deleted Author", deletedEmail).getOrThrow()
            }
            acceptDefaultConsent(deletedRepo)

            val userBUid = signInTestUser(userBEmail)
            val userBRepo = LiteraryRepository(firestore, auth)
            val userBPhoto = "https://firebasestorage.googleapis.com/v0/b/test-bucket/o/profile_pictures%2F$userBUid%2Fb.jpg?alt=media&token=b1"
            val userBProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
                userBRepo.ensureAuthorProfileAndPrivateInfo(
                    displayName = "Gangadhar Meher",
                    email = userBEmail,
                    authPhotoUrl = userBPhoto
                ).getOrThrow()
            }
            acceptDefaultConsent(userBRepo)

            // Deleted Author follows User B, then deletes their own /authors/{deletedUid} document (orphaning follower edge)
            signInTestUser(deletedEmail)
            assertTrue(
                withTimeout(DEFAULT_TIMEOUT_MS) {
                    deletedRepo.toggleFollow(userBProfile.copy(id = userBUid, authorId = userBUid))
                }.getOrThrow()
            )
            withTimeout(DEFAULT_TIMEOUT_MS) {
                com.google.android.gms.tasks.Tasks.await(
                    firestore.collection("authors").document(deletedUid).delete()
                )
            }

            // Scenario 1: User A follows User B
            signInTestUser(userAEmail)
            assertTrue(
                withTimeout(DEFAULT_TIMEOUT_MS) {
                    userARepo.toggleFollow(userBProfile.copy(id = userBUid, authorId = userBUid))
                }.getOrThrow()
            )

            // Verify from User A's Following list that User B shows real name + photo
            val storeA = androidx.lifecycle.ViewModelStore()
            val vmA = com.example.ui.viewmodel.JagrutiViewModel(
                repository = userARepo,
                currentUserId = userAUid,
                userDisplayName = "Sarala Das",
                userEmail = userAEmail,
                isEmailVerified = true,
                userPhotoUrl = userAPhoto
            )
            storeA.put("vmA", vmA)
            vmA.setConnectionsAuthor(userAUid)
            val aFollowing = withTimeout(FLOW_TIMEOUT_MS) {
                vmA.connectionsFollowingState.first { state ->
                    state is com.example.ui.viewmodel.UiState.Success && state.data.isNotEmpty()
                } as com.example.ui.viewmodel.UiState.Success
            }
            assertEquals(1, aFollowing.data.size)
            assertEquals(userBUid, aFollowing.data.first().authorId)
            assertEquals("Gangadhar Meher", aFollowing.data.first().displayName)
            assertEquals(userBPhoto, aFollowing.data.first().photoUrl)
            storeA.clear()

            // Scenario 3: User B opens Followers screen -> sees User A with name & photo; deleted author is excluded
            signInTestUser(userBEmail)
            val storeB1 = androidx.lifecycle.ViewModelStore()
            val vmB1 = com.example.ui.viewmodel.JagrutiViewModel(
                repository = userBRepo,
                currentUserId = userBUid,
                userDisplayName = "Gangadhar Meher",
                userEmail = userBEmail,
                isEmailVerified = true,
                userPhotoUrl = userBPhoto
            )
            storeB1.put("vmB1", vmB1)
            vmB1.setConnectionsAuthor(userBUid)
            val bFollowers = withTimeout(FLOW_TIMEOUT_MS) {
                vmB1.connectionsFollowersState.first { state ->
                    state is com.example.ui.viewmodel.UiState.Success && state.data.isNotEmpty()
                } as com.example.ui.viewmodel.UiState.Success
            }
            assertEquals(1, bFollowers.data.size)
            assertEquals(userAUid, bFollowers.data.first().authorId)
            assertEquals("Sarala Das", bFollowers.data.first().displayName)
            assertEquals(userAProfile.handle, bFollowers.data.first().handle)
            assertEquals(userAPhoto, bFollowers.data.first().photoUrl)
            assertFalse(bFollowers.data.any { it.authorId == deletedUid })
            storeB1.clear()

            // Scenario 2: User A unfollows User B -> follower list & count update immediately to 0
            signInTestUser(userAEmail)
            assertFalse(
                withTimeout(DEFAULT_TIMEOUT_MS) {
                    userARepo.toggleFollow(userBProfile.copy(id = userBUid, authorId = userBUid))
                }.getOrThrow()
            )

            // Scenario 6: Simulate closing and reopening the app for User B -> count & list remain 0
            auth.signOut()
            signInTestUser(userBEmail)
            val freshRepoB = LiteraryRepository(firestore, auth)
            val storeB2 = androidx.lifecycle.ViewModelStore()
            val vmB2 = com.example.ui.viewmodel.JagrutiViewModel(
                repository = freshRepoB,
                currentUserId = userBUid,
                userDisplayName = "Gangadhar Meher",
                userEmail = userBEmail,
                isEmailVerified = true,
                userPhotoUrl = userBPhoto
            )
            storeB2.put("vmB2", vmB2)
            vmB2.setConnectionsAuthor(userBUid)
            val bFollowersAfterUnfollow = withTimeout(FLOW_TIMEOUT_MS) {
                vmB2.connectionsFollowersState.first { state ->
                    state is com.example.ui.viewmodel.UiState.Success
                } as com.example.ui.viewmodel.UiState.Success
            }
            assertEquals(0, bFollowersAfterUnfollow.data.size)
            storeB2.clear()
            kotlinx.coroutines.delay(50)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun worksCount_publishThreeDeleteOneArchiveExcludeAndPersistAfterRestart() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            val email = "works_${UUID.randomUUID().toString().take(6)}@test.com"
            val uid = signInTestUser(email)
            val repo = LiteraryRepository(firestore, auth)
            val profile = withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.ensureAuthorProfileAndPrivateInfo("Jagannath Das", email).getOrThrow()
            }
            acceptDefaultConsent(repo)

            // Scenario 4: Publish 3 works -> Works count shows 3
            val post1 = withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.publishPost(profile, PostType.POETRY.code, "Poetry", "Odia", "Work One", "Body one", listOf("odia"), null).getOrThrow()
            }
            val post2 = withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.publishPost(profile, PostType.STORY.code, "Short Story", "English", "Work Two", "Body two", listOf("story"), null).getOrThrow()
            }
            val post3 = withTimeout(DEFAULT_TIMEOUT_MS) {
                repo.publishPost(profile, PostType.ARTICLE.code, "Essay & Thought", "Bilingual", "Work Three", "Body three", listOf("essay"), null).getOrThrow()
            }

            val store1 = androidx.lifecycle.ViewModelStore()
            val vm1 = com.example.ui.viewmodel.JagrutiViewModel(
                repository = repo,
                currentUserId = uid,
                userDisplayName = "Jagannath Das",
                userEmail = email,
                isEmailVerified = true
            )
            store1.put("vm1", vm1)

            val myPostsThree = withTimeout(FLOW_TIMEOUT_MS) {
                vm1.myPostsState.first { state ->
                    state is com.example.ui.viewmodel.UiState.Success && state.data.size == 3
                } as com.example.ui.viewmodel.UiState.Success
            }
            assertEquals(3, myPostsThree.data.size)

            // Non-published (archived) work is excluded from active Works count immediately
            assertTrue(
                withTimeout(DEFAULT_TIMEOUT_MS) {
                    repo.updatePost(post2, "Work Two", "Body two", "Short Story", "English", listOf("story"), "archived")
                }.isSuccess
            )
            val myPostsAfterArchive = withTimeout(FLOW_TIMEOUT_MS) {
                vm1.myPostsState.first { state ->
                    state is com.example.ui.viewmodel.UiState.Success && state.data.size == 2
                } as com.example.ui.viewmodel.UiState.Success
            }
            assertEquals(2, myPostsAfterArchive.data.size)
            assertFalse(myPostsAfterArchive.data.any { it.id == post2 })

            // Restore archived work back to published -> back to 3
            assertTrue(
                withTimeout(DEFAULT_TIMEOUT_MS) {
                    repo.updatePost(post2, "Work Two", "Body two", "Short Story", "English", listOf("story"), "published")
                }.isSuccess
            )
            val myPostsRestored = withTimeout(FLOW_TIMEOUT_MS) {
                vm1.myPostsState.first { state ->
                    state is com.example.ui.viewmodel.UiState.Success && state.data.size == 3
                } as com.example.ui.viewmodel.UiState.Success
            }
            assertEquals(3, myPostsRestored.data.size)

            // Scenario 5: Delete 1 work -> Works count becomes 2 immediately
            assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { repo.deletePost(post3) }.isSuccess)
            val myPostsAfterDelete = withTimeout(FLOW_TIMEOUT_MS) {
                vm1.myPostsState.first { state ->
                    state is com.example.ui.viewmodel.UiState.Success && state.data.size == 2
                } as com.example.ui.viewmodel.UiState.Success
            }
            assertEquals(2, myPostsAfterDelete.data.size)
            assertEquals(setOf(post1, post2), myPostsAfterDelete.data.map { it.id }.toSet())
            store1.clear()

            // Scenario 6: Close and reopen the app -> Works count remains 2
            auth.signOut()
            val reloginUid = signInTestUser(email)
            assertEquals(uid, reloginUid)
            val freshRepo = LiteraryRepository(firestore, auth)
            val store2 = androidx.lifecycle.ViewModelStore()
            val vm2 = com.example.ui.viewmodel.JagrutiViewModel(
                repository = freshRepo,
                currentUserId = uid,
                userDisplayName = "Jagannath Das",
                userEmail = email,
                isEmailVerified = true
            )
            store2.put("vm2", vm2)
            vm2.setActiveAuthor(uid)

            val persistedMyPosts = withTimeout(FLOW_TIMEOUT_MS) {
                vm2.myPostsState.first { state ->
                    state is com.example.ui.viewmodel.UiState.Success && state.data.size == 2
                } as com.example.ui.viewmodel.UiState.Success
            }
            assertEquals(2, persistedMyPosts.data.size)

            val persistedInspectedPosts = withTimeout(FLOW_TIMEOUT_MS) {
                vm2.inspectedAuthorPosts.first { state ->
                    state is com.example.ui.viewmodel.UiState.Success && state.data.size == 2
                } as com.example.ui.viewmodel.UiState.Success
            }
            assertEquals(2, persistedInspectedPosts.data.size)

            val persistedDirectoryCount = withTimeout(FLOW_TIMEOUT_MS) {
                vm2.publishedPostCountsByAuthor.first { counts -> counts[uid] == 2 }
            }
            assertEquals(2, persistedDirectoryCount[uid])
            store2.clear()
            kotlinx.coroutines.delay(50)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun verifiedAuthorBadge_onlyAdminCanGrantOrRemove_persistsAndRejectsNonAdmin() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            val authorEmail = "kabi_${UUID.randomUUID().toString().take(6)}@test.com"
            val authorUid = signInTestUser(authorEmail)
            val authorRepo = LiteraryRepository(firestore, auth)
            val authorProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
                authorRepo.ensureAuthorProfileAndPrivateInfo("Dinakrushna Das", authorEmail).getOrThrow()
            }
            assertFalse(authorProfile.isVerified)

            // Ordinary author cannot grant themselves or anyone else a blue tick
            val selfVerifyAttempt = withTimeout(DEFAULT_TIMEOUT_MS) {
                authorRepo.setAuthorVerification(authorUid, true)
            }
            assertTrue(selfVerifyAttempt.isFailure)
            assertEquals(
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                selfVerifyAttempt.exceptionOrNull()?.unwrapFirestoreException()?.code
            )

            // Reader follows author before verification
            val followerEmail = "reader_${UUID.randomUUID().toString().take(6)}@test.com"
            val followerUid = signInTestUser(followerEmail)
            val followerRepo = LiteraryRepository(firestore, auth)
            withTimeout(DEFAULT_TIMEOUT_MS) {
                followerRepo.ensureAuthorProfileAndPrivateInfo("Subhadra Devi", followerEmail).getOrThrow()
            }
            acceptDefaultConsent(followerRepo)
            assertTrue(
                withTimeout(DEFAULT_TIMEOUT_MS) {
                    followerRepo.toggleFollow(authorProfile.copy(id = authorUid, authorId = authorUid))
                }.isSuccess
            )

            // Another ordinary registered author cannot grant or remove verification either
            val peerVerifyAttempt = withTimeout(DEFAULT_TIMEOUT_MS) {
                followerRepo.setAuthorVerification(authorUid, true)
            }
            assertTrue(peerVerifyAttempt.isFailure)
            assertEquals(
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                peerVerifyAttempt.exceptionOrNull()?.unwrapFirestoreException()?.code
            )

            // Sign in as primary admin email; verify email on Auth Emulator if not already verified
            val adminEmail = "jagruti.emagazine@gmail.com"
            val adminUid = signInTestUser(adminEmail)
            val adminRepo = LiteraryRepository(firestore, auth)
            withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo.ensureAuthorProfileAndPrivateInfo("Jagruti Admin", adminEmail).getOrThrow()
            }
            if (auth.currentUser?.isEmailVerified != true) {
                val unverifiedAdminAttempt = withTimeout(DEFAULT_TIMEOUT_MS) {
                    adminRepo.setAuthorVerification(authorUid, true)
                }
                assertTrue(unverifiedAdminAttempt.isFailure)
                assertEquals(
                    FirebaseFirestoreException.Code.PERMISSION_DENIED,
                    unverifiedAdminAttempt.exceptionOrNull()?.unwrapFirestoreException()?.code
                )
                verifyCurrentUserEmailInEmulator()
            }
            val adminStore = androidx.lifecycle.ViewModelStore()
            val adminVm = com.example.ui.viewmodel.JagrutiViewModel(
                repository = adminRepo,
                currentUserId = adminUid,
                userDisplayName = "Jagruti Admin",
                userEmail = adminEmail,
                isEmailVerified = true
            )
            adminStore.put("adminVm", adminVm)

            val loadedTarget = withTimeout(FLOW_TIMEOUT_MS) {
                adminVm.authorsDirectoryState.first { state ->
                    state is com.example.ui.viewmodel.UiState.Success &&
                        state.data.any { it.authorId == authorUid }
                } as com.example.ui.viewmodel.UiState.Success
            }.data.first { it.authorId == authorUid }

            adminVm.setAuthorVerification(loadedTarget, true)

            val verifiedInDirectory = withTimeout(FLOW_TIMEOUT_MS) {
                adminVm.authorsById.first { map -> map[authorUid]?.isVerified == true }
            }[authorUid]
            assertNotNull(verifiedInDirectory)
            assertEquals(true, verifiedInDirectory?.isVerified)
            assertEquals(adminUid, verifiedInDirectory?.verifiedBy)
            assertNotNull(verifiedInDirectory?.verifiedAt)
            adminStore.clear()

            // Sign back in as the author -> ensureAuthorProfileAndPrivateInfo preserves verification across restarts
            auth.signOut()
            assertEquals(authorUid, signInTestUser(authorEmail))
            val freshAuthorRepo = LiteraryRepository(firestore, auth)
            val persistedOnEnsure = withTimeout(DEFAULT_TIMEOUT_MS) {
                freshAuthorRepo.ensureAuthorProfileAndPrivateInfo("Dinakrushna Das", authorEmail).getOrThrow()
            }
            assertTrue(persistedOnEnsure.isVerified)
            assertEquals(adminUid, persistedOnEnsure.verifiedBy)

            val authorStore = androidx.lifecycle.ViewModelStore()
            val authorVm = com.example.ui.viewmodel.JagrutiViewModel(
                repository = freshAuthorRepo,
                currentUserId = authorUid,
                userDisplayName = "Dinakrushna Das",
                userEmail = authorEmail,
                isEmailVerified = true
            )
            authorStore.put("authorVm", authorVm)
            val liveMyProfile = withTimeout(FLOW_TIMEOUT_MS) {
                authorVm.myProfile.first { it?.isVerified == true }
            }
            assertTrue(liveMyProfile?.isVerified == true)

            // Following connections resolution carries verified flag cleanly
            auth.signOut()
            assertEquals(followerUid, signInTestUser(followerEmail))
            val freshFollowerRepo = LiteraryRepository(firestore, auth)
            val followerStore = androidx.lifecycle.ViewModelStore()
            val followerVm = com.example.ui.viewmodel.JagrutiViewModel(
                repository = freshFollowerRepo,
                currentUserId = followerUid,
                userDisplayName = "Subhadra Devi",
                userEmail = followerEmail,
                isEmailVerified = true
            )
            followerStore.put("followerVm", followerVm)
            val followingConnections = withTimeout(FLOW_TIMEOUT_MS) {
                followerVm.myFollowingState.first { state ->
                    state is com.example.ui.viewmodel.UiState.Success &&
                        state.data.any { it.authorId == authorUid && it.isVerified }
                } as com.example.ui.viewmodel.UiState.Success
            }.data
            assertTrue(followingConnections.any { it.authorId == authorUid && it.isVerified })
            followerStore.clear()
            authorStore.clear()

            // Admin removes verification -> clears badge and persists
            auth.signOut()
            assertEquals(adminUid, signInTestUser(adminEmail))
            if (auth.currentUser?.isEmailVerified != true) {
                verifyCurrentUserEmailInEmulator()
            }
            val adminRepo2 = LiteraryRepository(firestore, auth)
            assertTrue(
                withTimeout(DEFAULT_TIMEOUT_MS) {
                    adminRepo2.setAuthorVerification(authorUid, false)
                }.isSuccess
            )
            val unverifiedSnap = withTimeout(FLOW_TIMEOUT_MS) {
                adminRepo2.observeAuthorProfile(authorUid).first { it != null && !it.isVerified }
            }
            assertNotNull(unverifiedSnap)
            assertFalse(unverifiedSnap!!.isVerified)
            assertEquals(null, unverifiedSnap.verifiedBy)
            kotlinx.coroutines.delay(50)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun adminPostNotifications_draftPublishReadAllPushToggleAndDeviceTokens_enforcesRulesAndRealtimeSync() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            // 1. Register an author + two devices
            val authorEmail = "notif_author_${UUID.randomUUID().toString().take(6)}@test.com"
            val authorUid = signInTestUser(authorEmail)
            val authorRepo = LiteraryRepository(firestore, auth)
            val authorProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
                authorRepo.ensureAuthorProfileAndPrivateInfo("Utkal Kabi", authorEmail).getOrThrow()
            }
            acceptDefaultConsent(authorRepo)
            val dev1Res = withTimeout(DEFAULT_TIMEOUT_MS) {
                authorRepo.upsertDeviceToken("dev_phone_1", "fcm_tok_phone_123456", "Pixel 8", true)
            }
            assertTrue("dev1 upsert failed: ${dev1Res.exceptionOrNull()}", dev1Res.isSuccess)
            val dev2Res = withTimeout(DEFAULT_TIMEOUT_MS) {
                authorRepo.upsertDeviceToken("dev_tablet_2", "fcm_tok_tablet_654321", "Pixel Tablet", true)
            }
            assertTrue("dev2 upsert failed: ${dev2Res.exceptionOrNull()}", dev2Res.isSuccess)

            // Ordinary user cannot publish an official Admin announcement notification
            val ordinaryNotifAttempt = withTimeout(DEFAULT_TIMEOUT_MS) {
                authorRepo.publishPost(
                    author = authorProfile,
                    postType = PostType.TEXT.code,
                    category = "Culture & Heritage",
                    language = "Odia",
                    title = "Unauthorized Broadcast",
                    body = "Should fail security rules.",
                    tags = listOf("notice"),
                    imageBase64 = null,
                    status = "published",
                    announcementType = "Announcement",
                    isAdminAnnouncement = true,
                    notifyAllAuthors = true
                )
            }
            assertTrue(ordinaryNotifAttempt.isFailure)
            assertEquals(
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                ordinaryNotifAttempt.exceptionOrNull()?.unwrapFirestoreException()?.code
            )

            // 2. Sign in as Primary Admin and save a Draft announcement (must NOT trigger any notification)
            val adminEmail = "jagruti.emagazine@gmail.com"
            val adminUid = signInTestUser(adminEmail)
            if (auth.currentUser?.isEmailVerified != true) {
                verifyCurrentUserEmailInEmulator()
            }
            val adminRepo = LiteraryRepository(firestore, auth)
            val adminProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo.ensureAuthorProfileAndPrivateInfo("Jagruti Editorial", adminEmail).getOrThrow()
            }
            acceptDefaultConsent(adminRepo)

            val draftId = withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo.publishPost(
                    author = adminProfile,
                    postType = PostType.TEXT.code,
                    category = "Culture & Heritage",
                    language = "Odia",
                    title = "Annual Odia Open Mic (Draft)",
                    body = "Preparing details for upcoming Bhubaneswar open mic gathering.",
                    tags = listOf("openmic"),
                    imageBase64 = null,
                    status = "draft",
                    announcementType = "Open Mic",
                    isAdminAnnouncement = true,
                    notifyAllAuthors = false
                ).getOrThrow()
            }

            val notifsBeforePublish = withTimeout(FLOW_TIMEOUT_MS) {
                adminRepo.observeAdminNotifications().first()
            }
            assertFalse(notifsBeforePublish.any { it.postId == draftId })

            // Admin publishes direct live announcement -> triggers real-time notification
            val livePostId = withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo.publishPost(
                    author = adminProfile,
                    postType = PostType.TEXT.code,
                    category = "Culture & Heritage",
                    language = "Bilingual",
                    title = "Jagruti Patrika Spring Issue",
                    body = "Our Spring edition featuring Odia poetry and essays is now live.",
                    tags = listOf("magazine", "announcement"),
                    imageBase64 = null,
                    status = "published",
                    announcementType = "Magazine Publication",
                    isAdminAnnouncement = true,
                    notifyAllAuthors = true
                ).getOrThrow()
            }

            // Admin promotes the saved draft to published + notify -> creates its notification once
            val draftPostObj = withTimeout(FLOW_TIMEOUT_MS) {
                adminRepo.observePost(draftId).first { it != null }!!
            }
            val draftPubRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo.publishDraftPostAndNotify(
                    post = draftPostObj,
                    title = "Annual Odia Open Mic — Cuttack",
                    body = "Join poets and storytellers live this Saturday evening.",
                    category = "Culture & Heritage",
                    language = "Odia",
                    tags = listOf("openmic", "event"),
                    announcementType = "Open Mic",
                    notifyAllAuthors = true,
                    authorName = adminProfile.displayName
                )
            }
            assertTrue("publishDraftPostAndNotify failed: ${draftPubRes.exceptionOrNull()}", draftPubRes.isSuccess)

            // Admin edits the published post -> must NOT create duplicate notifications
            assertTrue(
                withTimeout(DEFAULT_TIMEOUT_MS) {
                    adminRepo.updatePost(
                        postId = livePostId,
                        title = "Jagruti Patrika Spring Issue (Revised)",
                        body = "Updated editorial note in the Spring edition.",
                        category = "Culture & Heritage",
                        language = "Bilingual",
                        tags = listOf("magazine"),
                        status = "published"
                    )
                }.isSuccess
            )

            // 3. Author receives both real-time notifications, disables push while keeping in-app feed, marks read & marks all read
            auth.signOut()
            assertEquals(authorUid, signInTestUser(authorEmail))
            val freshAuthorRepo = LiteraryRepository(firestore, auth)
            val authorStore = androidx.lifecycle.ViewModelStore()
            val authorVm = com.example.ui.viewmodel.JagrutiViewModel(
                repository = freshAuthorRepo,
                currentUserId = authorUid,
                userDisplayName = "Utkal Kabi",
                userEmail = authorEmail,
                isEmailVerified = true
            )
            authorStore.put("authorVm", authorVm)

            val receivedFeed = withTimeout(FLOW_TIMEOUT_MS) {
                authorVm.notificationsState.first { state ->
                    state is com.example.ui.viewmodel.UiState.Success &&
                        state.data.any { it.postId == livePostId } &&
                        state.data.any { it.postId == draftId }
                } as com.example.ui.viewmodel.UiState.Success
            }.data
            assertTrue(receivedFeed.count { it.postId == livePostId } == 1)
            assertTrue(receivedFeed.count { it.postId == draftId } == 1)
            assertEquals(2, receivedFeed.count { !it.isRead })

            // Pause push alerts while still keeping in-app notification visibility
            assertTrue(
                withTimeout(DEFAULT_TIMEOUT_MS) {
                    freshAuthorRepo.updatePushNotificationsEnabled(false, "dev_phone_1")
                }.isSuccess
            )
            val updatedDevices = withTimeout(FLOW_TIMEOUT_MS) {
                authorVm.userDevices.first { list -> list.firstOrNull { it.deviceId == "dev_phone_1" }?.pushEnabled == false }
            }
            assertEquals(2, updatedDevices.size)

            // Mark single notification read
            authorVm.markNotificationRead(livePostId)
            val unreadAfterSingle = withTimeout(FLOW_TIMEOUT_MS) {
                authorVm.unreadNotificationsCount.first { it == 1 }
            }
            assertEquals(1, unreadAfterSingle)

            // Mark all remaining notifications read
            authorVm.markAllNotificationsRead()
            val unreadAfterAll = withTimeout(FLOW_TIMEOUT_MS) {
                authorVm.unreadNotificationsCount.first { it == 0 }
            }
            assertEquals(0, unreadAfterAll)

            // Remove one device token cleanly on sign-out
            assertTrue(
                withTimeout(DEFAULT_TIMEOUT_MS) {
                    freshAuthorRepo.removeDeviceToken("dev_phone_1")
                }.isSuccess
            )
            val devicesAfterSignOut = withTimeout(FLOW_TIMEOUT_MS) {
                freshAuthorRepo.observeUserDevices(authorUid).first { list -> list.none { it.deviceId == "dev_phone_1" } }
            }
            assertEquals(1, devicesAfterSignOut.size)

            authorStore.clear()
            kotlinx.coroutines.delay(50)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun emailRegistration_uniqueUsernames_caseInsensitiveCollisionAtomicSwapAndPasswordReset() = runBlocking {
        val suffix = UUID.randomUUID().toString().take(6)
        val emailA = "sarala_$suffix@test.com"
        val emailB = "madhu_$suffix@test.com"
        val handleA = "Sarala_Poet_$suffix"
        val handleALower = handleA.lowercase()

        // 1. Register User A via Email/Password + atomic unique username reservation
        val userA = withTimeout(DEFAULT_TIMEOUT_MS) {
            registerWithEmail(emailA, "Patrika2025", "Sarala Devi", auth).getOrThrow()
        }
        val uidA = userA.uid
        val repoA = LiteraryRepository(firestore, auth)
        val profileA = withTimeout(DEFAULT_TIMEOUT_MS) {
            repoA.registerAuthorProfileWithUsername(
                fullName = "Sarala Devi",
                rawUsername = handleA,
                email = emailA,
                authProviders = userA.linkedProviderIds().ifEmpty { listOf("password") },
                emailVerified = userA.isEmailVerified
            ).getOrThrow()
        }
        assertEquals(uidA, profileA.authorId)
        assertEquals(handleA, profileA.handle)
        assertEquals(handleALower, profileA.usernameLowercase)
        assertTrue(profileA.usernameConfirmed)

        // Verify public author doc has NO email or password fields, and private info stores email cleanly without password
        val authorDocA = withTimeout(DEFAULT_TIMEOUT_MS) {
            firestore.collection("authors").document(uidA).get().await()
        }
        assertFalse(authorDocA.contains("email"))
        assertFalse(authorDocA.contains("password"))
        assertFalse(authorDocA.contains("passwordHash"))

        val privateDocA = withTimeout(DEFAULT_TIMEOUT_MS) {
            firestore.collection("users").document(uidA).collection("private").document("info").get().await()
        }
        assertEquals(emailA, privateDocA.getString("email"))
        assertFalse(privateDocA.contains("password"))
        assertFalse(privateDocA.contains("passwordHash"))

        // Duplicate email registration must fail cleanly
        auth.signOut()
        val dupEmailRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            registerWithEmail(emailA, "AnotherPass1", "Duplicate User", auth)
        }
        assertTrue(dupEmailRes.isFailure)
        assertTrue(dupEmailRes.exceptionOrNull()?.cause is FirebaseAuthUserCollisionException || dupEmailRes.exceptionOrNull()?.localizedMessage?.contains("account", ignoreCase = true) == true)

        // 2. User B tries claiming case-insensitive duplicate username -> must fail cleanly
        val userB = withTimeout(DEFAULT_TIMEOUT_MS) {
            registerWithEmail(emailB, "Patrika2025", "Madhusudan Rao", auth).getOrThrow()
        }
        val repoB = LiteraryRepository(firestore, auth)
        val availUpper = withTimeout(DEFAULT_TIMEOUT_MS) {
            repoB.checkUsernameAvailability(handleA.uppercase(), userB.uid).getOrThrow()
        }
        assertFalse(availUpper)

        val dupUsernameRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repoB.registerAuthorProfileWithUsername(
                fullName = "Madhusudan Rao",
                rawUsername = handleA.uppercase(),
                email = emailB
            )
        }
        assertTrue(dupUsernameRes.isFailure)
        assertTrue(dupUsernameRes.exceptionOrNull() is UsernameAlreadyTakenException)

        // User B registers with unique username first
        val altHandleB = "Madhu_Poet_$suffix"
        withTimeout(DEFAULT_TIMEOUT_MS) {
            repoB.registerAuthorProfileWithUsername("Madhusudan Rao", altHandleB, emailB).getOrThrow()
        }

        // 3. Sign back in as User A with Email & Password and atomically swap handle -> releases old username
        auth.signOut()
        val loggedInA = withTimeout(DEFAULT_TIMEOUT_MS) {
            signInWithEmail(emailA, "Patrika2025", auth).getOrThrow()
        }
        assertEquals(uidA, loggedInA.uid)
        val newHandleA = "Sarala_Odia_$suffix"
        val swapRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            LiteraryRepository(firestore, auth).updateAuthorProfile(
                displayName = "Sarala Devi",
                odiaName = "ସରଳା ଦେବୀ",
                handle = newHandleA,
                role = "Poet",
                bio = "Updated biography",
                location = "Cuttack"
            )
        }
        assertTrue("Handle swap failed: ${swapRes.exceptionOrNull()}", swapRes.isSuccess)

        // Released handleA is now available to User B
        auth.signOut()
        withTimeout(DEFAULT_TIMEOUT_MS) { signInWithEmail(emailB, "Patrika2025", auth).getOrThrow() }
        val repoB2 = LiteraryRepository(firestore, auth)
        assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { repoB2.checkUsernameAvailability(handleA, userB.uid).getOrThrow() })
        assertTrue(
            withTimeout(DEFAULT_TIMEOUT_MS) {
                repoB2.updateAuthorProfile("Madhusudan Rao", "", handleA, "Poet", "Bio", "Cuttack")
            }.isSuccess
        )

        // 4. Password reset email generates PASSWORD_RESET OOB code in Auth Emulator
        auth.signOut()
        assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { sendPasswordReset(emailA, auth) }.isSuccess)
    }

    @Test
    fun accountLinking_andLegacyBackfill_preserveSameUidWorksFollowersAndMessages() = runBlocking {
        val suffix = UUID.randomUUID().toString().take(6)
        val primaryEmail = "legacy_$suffix@test.com"
        val peerEmail = "peer_$suffix@test.com"

        // 1. Existing user signs in cleanly and creates post + conversation + follower
        val primaryUid = signInTestUser(primaryEmail)
        val primaryRepo = LiteraryRepository(firestore, auth)
        val legacyHandle = "Kabi_Legacy_$suffix"
        val createdProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
            primaryRepo.ensureAuthorProfileAndPrivateInfo("Gangadhar Meher", primaryEmail).getOrThrow()
        }
        primaryRepo.updateAuthorProfile("Gangadhar Meher", "", legacyHandle, "Poet", "Original Bio", "Sambalpur").getOrThrow()
        acceptDefaultConsent(primaryRepo)
        val primaryProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
            primaryRepo.observeAuthorProfile(primaryUid).first { it != null && it.handle == legacyHandle }!!
        }
        val postId = withTimeout(DEFAULT_TIMEOUT_MS) {
            primaryRepo.publishPost(
                author = primaryProfile,
                postType = PostType.POETRY.code,
                category = "Poetry",
                language = "Odia",
                title = "Tapaswini",
                body = "Sacred river verses preserved across credential linking.",
                tags = listOf("odia"),
                imageBase64 = null
            ).getOrThrow()
        }

        // Peer follows & chats with primary author
        auth.signOut()
        val peerUid = signInTestUser(peerEmail)
        val peerRepo = LiteraryRepository(firestore, auth)
        val peerProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
            peerRepo.ensureAuthorProfileAndPrivateInfo("Nandini Satpathy", peerEmail).getOrThrow()
        }
        acceptDefaultConsent(peerRepo)
        assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { peerRepo.toggleFollow(primaryProfile) }.isSuccess)
        val convId = withTimeout(DEFAULT_TIMEOUT_MS) {
            peerRepo.ensureConversation(peerProfile, primaryProfile).getOrThrow()
        }
        assertTrue(
            withTimeout(DEFAULT_TIMEOUT_MS) {
                peerRepo.sendDirectMessage(convId, peerProfile, primaryProfile, "Namaskar!").isSuccess
            }
        )

        // 2. Primary author signs back in, verifies legacy backfill keeps exact existing bio/handle/works,
        // and syncs linked providers without resetting or duplicating any data.
        auth.signOut()
        val signedBackUid = signInTestUser(primaryEmail)
        assertEquals(primaryUid, signedBackUid)
        val freshPrimaryRepo = LiteraryRepository(firestore, auth)
        val ensuredAfterRestart = withTimeout(DEFAULT_TIMEOUT_MS) {
            freshPrimaryRepo.ensureAuthorProfileAndPrivateInfo(
                displayName = "Different Name Should Not Overwrite",
                email = primaryEmail,
                authProviders = listOf("password", "google.com"),
                emailVerified = true
            ).getOrThrow()
        }
        assertEquals(primaryUid, ensuredAfterRestart.authorId)
        assertEquals("Gangadhar Meher", ensuredAfterRestart.displayName)
        assertEquals(legacyHandle, ensuredAfterRestart.handle)
        assertEquals("Original Bio", ensuredAfterRestart.bio)
        assertEquals(listOf("password", "google.com"), ensuredAfterRestart.authProviders)

        // Works, followers, and DM conversation remain completely intact under same UID
        val postsAfter = withTimeout(FLOW_TIMEOUT_MS) {
            freshPrimaryRepo.observeAuthorPosts(primaryUid).first { list -> list.any { it.id == postId } }
        }
        assertTrue(postsAfter.any { it.id == postId })
        val followersAfter = withTimeout(FLOW_TIMEOUT_MS) {
            freshPrimaryRepo.observeAuthorFollowers(primaryUid).first { list -> list.any { it.followerId == peerUid } }
        }
        assertEquals(1, followersAfter.size)
        val msgsAfter = withTimeout(FLOW_TIMEOUT_MS) {
            freshPrimaryRepo.observeMessages(convId, primaryUid).first { list -> list.any { it.text == "Namaskar!" } }
        }
        assertEquals(1, msgsAfter.size)

        // Calling linkEmailPasswordToCurrentUser when password is already linked fails gracefully without losing UID
        val dupLink = withTimeout(DEFAULT_TIMEOUT_MS) {
            linkEmailPasswordToCurrentUser("Patrika2025", "Patrika2025", auth)
        }
        assertTrue(dupLink.isFailure)
        assertEquals(primaryUid, auth.currentUser?.uid)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun mandatoryConsentFlow_blocksUnconsentedActionsPersistsAcrossRestartAndSupportsSelectiveReconsent() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        try {
            val suffix = UUID.randomUUID().toString().take(6)
            val writerEmail = "consent_writer_$suffix@test.com"
            val peerEmail = "consent_peer_$suffix@test.com"

            // Seed a peer author cleanly for follow/messaging checks
            val peerUid = signInTestUser(peerEmail)
            val peerRepo = LiteraryRepository(firestore, auth)
            val peerProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
                peerRepo.ensureAuthorProfileAndPrivateInfo("Madhusudan Rao", peerEmail).getOrThrow()
            }
            acceptDefaultConsent(peerRepo)

            // 1. Existing/new unconsented user signs in with existing profile data intact
            auth.signOut()
            val writerUid = signInTestUser(writerEmail)
            val writerRepo = LiteraryRepository(firestore, auth)
            val writerProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
                writerRepo.ensureAuthorProfileAndPrivateInfo("Bhimsen Bhoi", writerEmail).getOrThrow()
            }
            writerRepo.updateAuthorProfile(
                displayName = "Bhimsen Bhoi",
                odiaName = "ଭୀମସେନ ଭୋଇ",
                handle = "Bhimsen_$suffix",
                role = "Poet",
                bio = "Original profile preserved across consent",
                location = "Rairakhol"
            ).getOrThrow()

            val vm1Store = androidx.lifecycle.ViewModelStore()
            val vm1 = com.example.ui.viewmodel.JagrutiViewModel(
                repository = writerRepo,
                currentUserId = writerUid,
                userDisplayName = "Bhimsen Bhoi",
                userEmail = writerEmail,
                isEmailVerified = true
            )
            vm1Store.put("vm1", vm1)

            // Initial requirement must force Consent Screen (all 3 required)
            val req1 = withTimeout(FLOW_TIMEOUT_MS) {
                vm1.consentRequirementState.first { it is com.example.ui.viewmodel.UiState.Success }
                    as com.example.ui.viewmodel.UiState.Success
            }
            assertTrue(req1.data.requiresConsentScreen)
            assertTrue(req1.data.isFirstConsent)
            assertTrue(req1.data.needsTerms && req1.data.needsGuidelines && req1.data.needsPrivacy)

            // Posting, following, messaging must be blocked while unconsented
            val blockedPost = withTimeout(DEFAULT_TIMEOUT_MS) {
                writerRepo.publishPost(writerProfile, PostType.POETRY.code, "Poetry", "Odia", "Blocked", "Body", listOf("odia"), null)
            }
            assertTrue(blockedPost.exceptionOrNull() is ConsentRequiredException)
            val blockedFollow = withTimeout(DEFAULT_TIMEOUT_MS) {
                writerRepo.toggleFollow(peerProfile.copy(id = peerUid, authorId = peerUid))
            }
            assertTrue(blockedFollow.exceptionOrNull() is ConsentRequiredException)
            val blockedDm = withTimeout(DEFAULT_TIMEOUT_MS) {
                writerRepo.ensureConversation(writerProfile, peerProfile.copy(id = peerUid, authorId = peerUid))
            }
            assertTrue(blockedDm.exceptionOrNull() is ConsentRequiredException)

            // Partial consent MUST fail
            val partialConsent = withTimeout(DEFAULT_TIMEOUT_MS) {
                writerRepo.recordUserConsent(
                    termsAccepted = true,
                    guidelinesAccepted = false,
                    privacyAcknowledged = true,
                    activeDocs = com.example.data.model.LegalDocumentsCatalog.defaultBundle(),
                    existingStatus = null
                )
            }
            assertTrue(partialConsent.isFailure)

            // Non-admin cannot publish updated legal documents
            val nonAdminLegalAttempt = withTimeout(DEFAULT_TIMEOUT_MS) {
                writerRepo.publishLegalDocument(
                    docType = com.example.data.model.LegalDocType.TERMS,
                    title = "Terms & Conditions",
                    version = "1.1.0",
                    effectiveDate = "2026-12-01",
                    content = "Unauthorized terms edit attempt by a normal member with fifty characters.",
                    summaryOfChanges = "Unauthorized edit",
                    requiresReacceptance = true
                )
            }
            assertTrue(nonAdminLegalAttempt.isFailure)
            assertEquals(
                FirebaseFirestoreException.Code.PERMISSION_DENIED,
                nonAdminLegalAttempt.exceptionOrNull()?.unwrapFirestoreException()?.code
            )

            // 2. Accept all 3 agreements via ViewModel -> saves immutable record & unblocks community actions
            vm1.submitUserConsent(termsAccepted = true, guidelinesAccepted = true, privacyAcknowledged = true)
            val reqAfterAccept = withTimeout(FLOW_TIMEOUT_MS) {
                vm1.consentRequirementState.first {
                    it is com.example.ui.viewmodel.UiState.Success && !it.data.requiresConsentScreen
                } as com.example.ui.viewmodel.UiState.Success
            }
            assertFalse(reqAfterAccept.data.requiresConsentScreen)

            val firstRecords = withTimeout(FLOW_TIMEOUT_MS) {
                vm1.consentRecords.first { it.isNotEmpty() }
            }
            assertEquals(1, firstRecords.size)
            assertEquals("1.0.0", firstRecords.first().termsVersion)
            assertNotNull(firstRecords.first().termsAcceptedAt)
            assertNotNull(firstRecords.first().guidelinesAcceptedAt)

            // Existing profile data remains untouched and posting succeeds now
            val refreshedProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
                writerRepo.observeAuthorProfile(writerUid).first { it != null }!!
            }
            assertEquals("Original profile preserved across consent", refreshedProfile.bio)
            assertEquals("ଭୀମସେନ ଭୋଇ", refreshedProfile.odiaName)
            val firstPostRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                writerRepo.publishPost(refreshedProfile, PostType.POETRY.code, "Poetry", "Odia", "Stuti", "Sacred lines saved after consent.", listOf("odia"), null)
            }
            assertTrue("Post after consent failed: ${firstPostRes.exceptionOrNull()}", firstPostRes.isSuccess)
            vm1Store.clear()

            // 3. Re-login persists consent state and skips ConsentScreen
            auth.signOut()
            assertEquals(writerUid, signInTestUser(writerEmail))
            val writerRepo2 = LiteraryRepository(firestore, auth)
            val vm2Store = androidx.lifecycle.ViewModelStore()
            val vm2 = com.example.ui.viewmodel.JagrutiViewModel(
                repository = writerRepo2,
                currentUserId = writerUid,
                userDisplayName = "Bhimsen Bhoi",
                userEmail = writerEmail,
                isEmailVerified = true
            )
            vm2Store.put("vm2", vm2)
            val reqOnRestart = withTimeout(FLOW_TIMEOUT_MS) {
                vm2.consentRequirementState.first { it is com.example.ui.viewmodel.UiState.Success }
                    as com.example.ui.viewmodel.UiState.Success
            }
            assertFalse(reqOnRestart.data.requiresConsentScreen)
            vm2Store.clear()

            // 4. Primary Admin publishes minor Privacy edit (requiresReacceptance = false) AND material Terms v1.1.0 (requiresReacceptance = true)
            auth.signOut()
            val adminEmail = "jagruti.emagazine@gmail.com"
            signInTestUser(adminEmail)
            if (auth.currentUser?.isEmailVerified != true) {
                verifyCurrentUserEmailInEmulator()
            }
            val adminRepo = LiteraryRepository(firestore, auth)

            val minorPrivacyRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo.publishLegalDocument(
                    docType = com.example.data.model.LegalDocType.PRIVACY,
                    title = "Privacy Policy",
                    version = "1.0.1",
                    effectiveDate = "2026-11-25",
                    content = com.example.data.model.LegalDocumentsCatalog.DEFAULT_PRIVACY_CONTENT + "\nClarification note.",
                    summaryOfChanges = "Clarified formatting without material change.",
                    requiresReacceptance = false
                )
            }
            assertTrue("Admin minor privacy publish failed: ${minorPrivacyRes.exceptionOrNull()}", minorPrivacyRes.isSuccess)

            // Verify minor Privacy edit does NOT force re-consent for writer
            auth.signOut()
            signInTestUser(writerEmail)
            val writerRepoAfterMinor = LiteraryRepository(firestore, auth)
            val minorReqCheck = com.example.data.model.evaluateConsentRequirement(
                status = withTimeout(FLOW_TIMEOUT_MS) { writerRepoAfterMinor.observeConsentStatus(writerUid).first() },
                docs = withTimeout(FLOW_TIMEOUT_MS) { writerRepoAfterMinor.observeLegalDocuments().first { it.privacy.version == "1.0.1" } }
            )
            assertFalse(minorReqCheck.requiresConsentScreen)

            // Admin publishes material Terms v1.1.0 (requiresReacceptance = true)
            auth.signOut()
            signInTestUser(adminEmail)
            if (auth.currentUser?.isEmailVerified != true) {
                verifyCurrentUserEmailInEmulator()
            }
            val majorTermsRes = withTimeout(DEFAULT_TIMEOUT_MS) {
                adminRepo.publishLegalDocument(
                    docType = com.example.data.model.LegalDocType.TERMS,
                    title = "Terms & Conditions",
                    version = "1.1.0",
                    effectiveDate = "2026-12-01",
                    content = com.example.data.model.LegalDocumentsCatalog.DEFAULT_TERMS_CONTENT + "\nSection 22: Revised Moderation Appeal Process.",
                    summaryOfChanges = "Added Section 22 Moderation Appeal Process.",
                    requiresReacceptance = true
                )
            }
            assertTrue("Admin major terms publish failed: ${majorTermsRes.exceptionOrNull()}", majorTermsRes.isSuccess)

            // 5. Writer signs in -> blocked until re-accepting ONLY Terms v1.1.0; Guidelines & Privacy stay untouched
            auth.signOut()
            signInTestUser(writerEmail)
            val writerRepo3 = LiteraryRepository(firestore, auth)
            val vm3Store = androidx.lifecycle.ViewModelStore()
            val vm3 = com.example.ui.viewmodel.JagrutiViewModel(
                repository = writerRepo3,
                currentUserId = writerUid,
                userDisplayName = "Bhimsen Bhoi",
                userEmail = writerEmail,
                isEmailVerified = true
            )
            vm3Store.put("vm3", vm3)

            val reconsentReq = withTimeout(FLOW_TIMEOUT_MS) {
                vm3.consentRequirementState.first {
                    it is com.example.ui.viewmodel.UiState.Success && it.data.requiresConsentScreen
                } as com.example.ui.viewmodel.UiState.Success
            }
            assertFalse(reconsentReq.data.isFirstConsent)
            assertTrue(reconsentReq.data.needsTerms)
            assertFalse(reconsentReq.data.needsGuidelines)
            assertFalse(reconsentReq.data.needsPrivacy)

            // Blocked from posting again until updated Terms accepted
            val blockedByUpdate = withTimeout(DEFAULT_TIMEOUT_MS) {
                writerRepo3.publishPost(refreshedProfile, PostType.POETRY.code, "Poetry", "Odia", "Blocked Update", "Body", listOf("odia"), null)
            }
            assertTrue(blockedByUpdate.exceptionOrNull() is ConsentRequiredException)

            // Submit selective re-acceptance -> unblocks & appends 2nd immutable ConsentRecord preserving original guidelines timestamp
            vm3.submitUserConsent(termsAccepted = true, guidelinesAccepted = true, privacyAcknowledged = true)
            val clearedReq = withTimeout(FLOW_TIMEOUT_MS) {
                vm3.consentRequirementState.first {
                    it is com.example.ui.viewmodel.UiState.Success && !it.data.requiresConsentScreen
                } as com.example.ui.viewmodel.UiState.Success
            }
            assertFalse(clearedReq.data.requiresConsentScreen)

            val auditRecords = withTimeout(FLOW_TIMEOUT_MS) {
                vm3.consentRecords.first { it.size == 2 }
            }
            assertEquals(2, auditRecords.size)
            val latestRecord = auditRecords.first()
            val persistedInitialRecord = auditRecords.last()
            assertEquals("1.1.0", latestRecord.termsVersion)
            assertEquals("1.0.0", latestRecord.guidelinesVersion)
            assertEquals(persistedInitialRecord.guidelinesAcceptedAt, latestRecord.guidelinesAcceptedAt)
            assertEquals("reconsent_update", latestRecord.context)

            val postAfterReconsent = withTimeout(DEFAULT_TIMEOUT_MS) {
                writerRepo3.publishPost(refreshedProfile, PostType.POETRY.code, "Poetry", "Odia", "Resumed", "Writing freely after re-consent.", listOf("odia"), null)
            }
            assertTrue("Post after re-consent failed: ${postAfterReconsent.exceptionOrNull()}", postAfterReconsent.isSuccess)

            vm3Store.clear()
            kotlinx.coroutines.delay(50)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun textOnlyPostsPolicy_rejectsImagesAndPhotoType_preservesLegacyPostsAndProfilePhotos() = runBlocking {
        val writerEmail = "textonly_${UUID.randomUUID().toString().take(6)}@test.com"
        val writerUid = signInTestUser(writerEmail)
        val writerRepo = LiteraryRepository(firestore, auth)
        val writerProfile = withTimeout(15_000L) {
            writerRepo.ensureAuthorProfileAndPrivateInfo("Manas Poet", writerEmail).getOrThrow()
        }
        acceptDefaultConsent(writerRepo)

        // 1. Users can publish text-only poetry, stories, and articles
        val poemId = withTimeout(DEFAULT_TIMEOUT_MS) {
            writerRepo.publishPost(
                author = writerProfile,
                postType = PostType.POETRY.code,
                category = "Poetry",
                language = "Odia",
                title = "ପ୍ରଭାତୀ",
                body = "ନୂତନ ସୂର୍ଯ୍ୟର ଆଲୋକେ ଜାଗେ ଓଡ଼ିଆ ମାଟି।",
                tags = listOf("odia", "poetry")
            ).getOrThrow()
        }
        val storyId = withTimeout(DEFAULT_TIMEOUT_MS) {
            writerRepo.publishPost(
                author = writerProfile,
                postType = PostType.STORY.code,
                category = "Short Story",
                language = "English",
                title = "River Ferry",
                body = "At dusk the ferryman recited verses across the Mahanadi.",
                tags = listOf("story")
            ).getOrThrow()
        }
        val articleId = withTimeout(DEFAULT_TIMEOUT_MS) {
            writerRepo.publishPost(
                author = writerProfile,
                postType = PostType.ARTICLE.code,
                category = "Essay & Thought",
                language = "Bilingual",
                title = "Odia Script Heritage",
                body = "Preserving palm-leaf manuscripts in Unicode.",
                tags = listOf("essay")
            ).getOrThrow()
        }

        // 2. Image attachments, PHOTO format, blank body, and untitled poems are rejected for users
        val userImageRejected = withTimeout(DEFAULT_TIMEOUT_MS) {
            writerRepo.publishPost(
                author = writerProfile,
                postType = PostType.POETRY.code,
                category = "Poetry",
                language = "Odia",
                title = "Attempted Image",
                body = "Poem with image",
                tags = emptyList(),
                imageBase64 = "fakeBase64Payload=="
            )
        }
        assertTrue(userImageRejected.isFailure)

        val userPhotoTypeRejected = withTimeout(DEFAULT_TIMEOUT_MS) {
            writerRepo.publishPost(
                author = writerProfile,
                postType = PostType.PHOTO.code,
                category = "Photo Essay",
                language = "Odia",
                title = "Attempted Photo Post",
                body = "Caption",
                tags = emptyList()
            )
        }
        assertTrue(userPhotoTypeRejected.isFailure)

        val blankBodyRejected = withTimeout(DEFAULT_TIMEOUT_MS) {
            writerRepo.publishPost(
                author = writerProfile,
                postType = PostType.TEXT.code,
                category = "Poetry",
                language = "Odia",
                title = "No Body",
                body = "   ",
                tags = emptyList()
            )
        }
        assertTrue(blankBodyRejected.isFailure)

        val untitledPoemRejected = withTimeout(DEFAULT_TIMEOUT_MS) {
            writerRepo.publishPost(
                author = writerProfile,
                postType = PostType.POETRY.code,
                category = "Poetry",
                language = "Odia",
                title = "   ",
                body = "Poem body without title",
                tags = emptyList()
            )
        }
        assertTrue(untitledPoemRejected.isFailure)

        // 3. Direct Firestore write bypassing repository is ALSO rejected by security rules
        var rawImageDenied = false
        try {
            withTimeout(DEFAULT_TIMEOUT_MS) {
                firestore.collection("posts").document("raw_img_${UUID.randomUUID().toString().take(6)}").set(
                    mapOf(
                        "authorId" to writerUid,
                        "authorName" to writerProfile.displayName,
                        "authorHandle" to writerProfile.handle,
                        "authorRole" to writerProfile.role,
                        "postType" to "POETRY",
                        "category" to "Poetry",
                        "language" to "Odia",
                        "title" to "Bypass Attempt",
                        "body" to "Raw image write",
                        "tags" to emptyList<String>(),
                        "imageBase64" to "rawBase64==",
                        "readingMinutes" to 1L,
                        "appreciationCount" to 0L,
                        "commentCount" to 0L,
                        "status" to "published",
                        "createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                        "updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()
                    )
                ).await()
            }
        } catch (e: FirebaseFirestoreException) {
            rawImageDenied = e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        }
        assertTrue("Direct Firestore post with imageBase64 must be denied", rawImageDenied)

        // 4. Newly published poem, story, and article appear in feed, and profile photos work independently
        val publishedFeed = withTimeout(FLOW_TIMEOUT_MS) {
            writerRepo.observePublishedPosts().first { posts ->
                posts.any { it.id == poemId } && posts.any { it.id == storyId } && posts.any { it.id == articleId }
            }
        }
        assertEquals(null, publishedFeed.first { it.id == poemId }.imageBase64)

        val avatarUrl = "https://firebasestorage.googleapis.com/v0/b/demo/o/profile_pictures%2F$writerUid%2Favatar.jpg?alt=media"
        assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { writerRepo.updateAuthorPhotoUrl(avatarUrl) }.isSuccess)
        val refreshedAuthor = withTimeout(FLOW_TIMEOUT_MS) {
            writerRepo.observeAuthorProfile(writerUid).first { it?.photoUrl == avatarUrl }
        }
        assertEquals(avatarUrl, refreshedAuthor?.photoUrl)
        assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { writerRepo.removeProfilePhoto() }.isSuccess)

        // 5. Admin follows the exact same text-only post policy while interactions remain functional
        val adminEmail = "jagruti.emagazine@gmail.com"
        signInTestUser(adminEmail)
        if (auth.currentUser?.isEmailVerified != true) {
            verifyCurrentUserEmailInEmulator()
        }
        val adminRepo = LiteraryRepository(firestore, auth)
        val adminProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.ensureAuthorProfileAndPrivateInfo("Jagruti Admin", adminEmail).getOrThrow()
        }
        acceptDefaultConsent(adminRepo)

        val adminImageRejected = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.publishPost(
                author = adminProfile,
                postType = PostType.ARTICLE.code,
                category = "Essay & Thought",
                language = "Odia",
                title = "Admin Image Attempt",
                body = "Admin post with image",
                tags = emptyList(),
                imageBase64 = "adminFakeBase64=="
            )
        }
        assertTrue(adminImageRejected.isFailure)

        val adminPhotoTypeRejected = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.publishPost(
                author = adminProfile,
                postType = PostType.PHOTO.code,
                category = "Photo Essay",
                language = "Odia",
                title = "Admin Photo Type",
                body = "Admin photo post",
                tags = emptyList()
            )
        }
        assertTrue(adminPhotoTypeRejected.isFailure)

        val appRes = withTimeout(DEFAULT_TIMEOUT_MS) { adminRepo.toggleAppreciation(poemId) }
        assertTrue("toggleAppreciation failed: ${appRes.exceptionOrNull()}", appRes.isSuccess)
        val commentRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            adminRepo.addComment(poemId, adminProfile.displayName, adminProfile.role, "ସୁନ୍ଦର କବିତା!")
        }
        assertTrue("addComment failed: ${commentRes.exceptionOrNull()}", commentRes.isSuccess)
    }

    @Test
    fun optionalProfilePictureAndDefaultAvatarSystem_endToEndScenarios() = runBlocking {
        // Scenario 1: New Google user WITH Google photo (not copied to Storage, displayed immediately)
        val googleWithPhotoEmail = "gwith_${UUID.randomUUID().toString().take(6)}@test.com"
        val gWithUid = signInTestUser(googleWithPhotoEmail)
        val gWithRepo = LiteraryRepository(firestore, auth)
        val googlePhotoUrl = "https://lh3.googleusercontent.com/a/ACg8ocGooglePhoto=s96-c"
        val gWithProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
            gWithRepo.ensureAuthorProfileAndPrivateInfo(
                displayName = "Google Writer",
                email = googleWithPhotoEmail,
                authPhotoUrl = googlePhotoUrl,
                authProviders = listOf("google.com")
            ).getOrThrow()
        }
        assertEquals(gWithUid, gWithProfile.uid)
        assertEquals(googlePhotoUrl, gWithProfile.googlePhotoUrl)
        assertEquals("", gWithProfile.profilePictureStoragePath)
        assertEquals(
            com.example.data.model.ProfilePictureSource.GOOGLE_ACCOUNT,
            gWithProfile.resolvedAvatar().source
        )

        // Scenario 6 & 9: Google user uploads custom photo (overrides Google photo), then removes it -> restores Google photo
        val customStorageUrl = "https://firebasestorage.googleapis.com/v0/b/test-bucket/o/profile_pictures%2F$gWithUid%2Favatar_custom.jpg?alt=media"
        assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { gWithRepo.updateAuthorPhotoUrl(customStorageUrl) }.isSuccess)
        val withCustomOverride = withTimeout(FLOW_TIMEOUT_MS) {
            gWithRepo.observeAuthorProfile(gWithUid).first { it?.profilePictureUrl == customStorageUrl }
        }
        assertEquals(
            com.example.data.model.ProfilePictureSource.CUSTOM_UPLOAD,
            withCustomOverride?.resolvedAvatar()?.source
        )
        assertEquals(googlePhotoUrl, withCustomOverride?.googlePhotoUrl)

        assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { gWithRepo.removeProfilePhoto() }.isSuccess)
        val restoredToGoogle = withTimeout(FLOW_TIMEOUT_MS) {
            gWithRepo.observeAuthorProfile(gWithUid).first { it != null && it.profilePictureUrl == "" }
        }
        assertEquals(googlePhotoUrl, restoredToGoogle?.photoUrl)
        assertEquals(
            com.example.data.model.ProfilePictureSource.GOOGLE_ACCOUNT,
            restoredToGoogle?.resolvedAvatar()?.source
        )

        // Scenario 2: New Google user WITHOUT Google photo falls back to selected default avatar cleanly
        val googleNoPhotoEmail = "gno_${UUID.randomUUID().toString().take(6)}@test.com"
        val gNoUid = signInTestUser(googleNoPhotoEmail)
        val gNoRepo = LiteraryRepository(firestore, auth)
        val gNoProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
            gNoRepo.ensureAuthorProfileAndPrivateInfo(
                displayName = "Plain Google User",
                email = googleNoPhotoEmail,
                authPhotoUrl = null,
                authProviders = listOf("google.com")
            ).getOrThrow()
        }
        assertEquals("", gNoProfile.googlePhotoUrl)
        assertEquals(
            com.example.data.model.ProfilePictureSource.FALLBACK_MONOGRAM,
            gNoProfile.resolvedAvatar().source
        )
        assertTrue(
            withTimeout(DEFAULT_TIMEOUT_MS) {
                gNoRepo.selectDefaultAvatar(com.example.data.model.DefaultAvatarType.FEMALE)
            }.isSuccess
        )
        val gNoFemale = withTimeout(FLOW_TIMEOUT_MS) {
            gNoRepo.observeAuthorProfile(gNoUid).first { it?.defaultAvatarType == "female" }
        }
        assertEquals(
            com.example.data.model.ProfilePictureSource.DEFAULT_FEMALE,
            gNoFemale?.resolvedAvatar()?.source
        )

        // Scenario 3, 4, 5, 10, 11: New Email/Password user selects Male -> Female, uploads & removes custom, persists across logout/login
        val emailUserAddr = "ep_avatar_${UUID.randomUUID().toString().take(6)}@test.com"
        val emailUid = signInTestUser(emailUserAddr)
        val emailRepo = LiteraryRepository(firestore, auth)
        val createdEmailProfile = withTimeout(DEFAULT_TIMEOUT_MS) {
            emailRepo.registerAuthorProfileWithUsername(
                fullName = "Patrika Writer",
                rawUsername = "patrika_${emailUid.take(6).lowercase()}",
                email = emailUserAddr,
                authProviders = listOf("password"),
                emailVerified = true,
                defaultAvatarType = com.example.data.model.DefaultAvatarType.MALE
            ).getOrThrow()
        }
        assertEquals("male", createdEmailProfile.defaultAvatarType)
        assertEquals("", createdEmailProfile.profilePictureStoragePath)
        assertEquals(
            com.example.data.model.ProfilePictureSource.DEFAULT_MALE,
            createdEmailProfile.resolvedAvatar().source
        )

        // Switch to Female default avatar
        assertTrue(
            withTimeout(DEFAULT_TIMEOUT_MS) {
                emailRepo.selectDefaultAvatar(com.example.data.model.DefaultAvatarType.FEMALE)
            }.isSuccess
        )
        val switchedFemale = withTimeout(FLOW_TIMEOUT_MS) {
            emailRepo.observeAuthorProfile(emailUid).first { it?.defaultAvatarType == "female" }
        }
        assertEquals(
            com.example.data.model.ProfilePictureSource.DEFAULT_FEMALE,
            switchedFemale?.resolvedAvatar()?.source
        )

        // Custom upload then removal returns to Female default avatar (since no Google photo exists)
        val emailCustomUrl = "https://firebasestorage.googleapis.com/v0/b/test-bucket/o/profile_pictures%2F$emailUid%2Favatar_ep.jpg?alt=media"
        assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { emailRepo.updateAuthorPhotoUrl(emailCustomUrl) }.isSuccess)
        assertTrue(withTimeout(DEFAULT_TIMEOUT_MS) { emailRepo.removeProfilePhoto() }.isSuccess)
        val restoredToDefault = withTimeout(FLOW_TIMEOUT_MS) {
            emailRepo.observeAuthorProfile(emailUid).first { it != null && it.profilePictureUrl == "" && it.photoUrl == "" }
        }
        assertEquals(
            com.example.data.model.ProfilePictureSource.DEFAULT_FEMALE,
            restoredToDefault?.resolvedAvatar()?.source
        )

        // Logout & re-login preserves selected defaultAvatarType without creating duplicates
        auth.signOut()
        signInTestUser(emailUserAddr)
        val repoAfterRelogin = LiteraryRepository(firestore, auth)
        val reloaded = withTimeout(DEFAULT_TIMEOUT_MS) {
            repoAfterRelogin.ensureAuthorProfileAndPrivateInfo("Patrika Writer", emailUserAddr).getOrThrow()
        }
        assertEquals("female", reloaded.defaultAvatarType)
        assertEquals(
            com.example.data.model.ProfilePictureSource.DEFAULT_FEMALE,
            reloaded.resolvedAvatar().source
        )

        // Scenario 14: Invalid format & oversized image rejected before touching Storage or Firestore
        val gifRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repoAfterRelogin.uploadAndSetProfilePhoto("GIF89a...".toByteArray())
        }
        assertTrue(gifRes.isFailure)
        val tooBigBytes = ByteArray((5 * 1024 * 1024) + 128).apply {
            this[0] = 0xFF.toByte()
            this[1] = 0xD8.toByte()
            this[2] = 0xFF.toByte()
        }
        val oversizedRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            repoAfterRelogin.uploadAndSetProfilePhoto(tooBigBytes)
        }
        assertTrue(oversizedRes.isFailure)

        // Scenario 15: Network interruption during Storage upload fails gracefully and preserves existing profile data
        val brokenStorage = com.google.firebase.storage.FirebaseStorage.getInstance(
            com.google.firebase.FirebaseApp.getInstance(),
            "gs://demo-no-project.appspot.com"
        ).apply {
            maxUploadRetryTimeMillis = 500L
            runCatching { useEmulator("127.0.0.1", 59999) }
        }
        val offlineStorageRepo = LiteraryRepository(firestore, auth, brokenStorage)
        val validJpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10)
        val networkErrRes = withTimeout(DEFAULT_TIMEOUT_MS) {
            offlineStorageRepo.uploadAndSetProfilePhoto(validJpegBytes)
        }
        assertTrue("Expected failure on unreachable Storage endpoint", networkErrRes.isFailure)
        val preservedProfile = withTimeout(FLOW_TIMEOUT_MS) {
            repoAfterRelogin.observeAuthorProfile(emailUid).first { it != null }
        }
        assertEquals("female", preservedProfile?.defaultAvatarType)
        assertEquals("", preservedProfile?.profilePictureUrl)
    }

    private companion object {
        const val DEFAULT_TIMEOUT_MS = 15_000L
        const val FLOW_TIMEOUT_MS = 10_000L
    }
}

