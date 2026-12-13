package dev.sagor.gitx

import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.util.Base64
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import dev.sagor.gitx.data.local.room.ApiCacheEntity
import dev.sagor.gitx.data.local.room.GitxDatabase
import dev.sagor.gitx.data.remote.api.GitHubRestApi
import dev.sagor.gitx.data.repository.OfflineRepositoryManager
import dev.sagor.gitx.data.repository.RepoEventBus
import dev.sagor.gitx.data.repository.SwrCacheHelper
import dev.sagor.gitx.domain.model.AccountSession
import dev.sagor.gitx.domain.model.OfflineChangeType
import dev.sagor.gitx.domain.model.OfflinePushResult
import dev.sagor.gitx.domain.model.RemoteConflictStatus
import dev.sagor.gitx.util.DeepLinkParser
import dev.sagor.gitx.util.DeepLinkTarget
import dev.sagor.gitx.util.IntentUtils.findActivity
import dev.sagor.gitx.util.SecureTokenStore
import dev.sagor.gitx.util.SettingsDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun appIdentityAndVersion_matchGitxV102() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("dev.sagor.gitx", BuildConfig.APPLICATION_ID)
        assertEquals("1.0.2", BuildConfig.VERSION_NAME)
        assertEquals(2, BuildConfig.VERSION_CODE)
        assertEquals("Gitx", context.getString(R.string.app_name))

        // Confirm Bengali locale override resources were removed
        val bnConfig = Configuration(context.resources.configuration).apply {
            setLocale(Locale.forLanguageTag("bn"))
        }
        val bnContext = context.createConfigurationContext(bnConfig)
        assertEquals("Gitx", bnContext.getString(R.string.app_name))
        assertEquals("Repos", bnContext.getString(R.string.nav_repos))
    }

    @Test
    fun deepLinkParser_parsesGitHubUrls() {
        val repo = DeepLinkParser.parse(Uri.parse("https://github.com/octocat/Hello-World"))
        assertEquals(DeepLinkTarget.Repo("octocat", "Hello-World"), repo)

        val issue = DeepLinkParser.parse(Uri.parse("https://github.com/octocat/Hello-World/issues/42"))
        assertEquals(DeepLinkTarget.Issue("octocat", "Hello-World", 42), issue)

        val pr = DeepLinkParser.parse(Uri.parse("https://github.com/octocat/Hello-World/pull/7"))
        assertEquals(DeepLinkTarget.PullRequest("octocat", "Hello-World", 7), pr)

        val run = DeepLinkParser.parse(Uri.parse("https://github.com/octocat/Hello-World/actions/runs/999"))
        assertEquals(DeepLinkTarget.WorkflowRun("octocat", "Hello-World", 999L), run)
    }

    @Test
    fun deepLinkParser_parsesGitxScheme() {
        assertEquals(DeepLinkTarget.Inbox, DeepLinkParser.parse(Uri.parse("gitx://inbox")))
    }

    @Test
    fun secureTokenStore_savesSwitchesRemovesAndVerifiesPin() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = SecureTokenStore(context)

        val acc1 = AccountSession(id = 101L, login = "alice", name = "Alice", avatarUrl = "", token = "ghp_1")
        val acc2 = AccountSession(id = 202L, login = "bob", name = "Bob", avatarUrl = "", token = "ghp_2")

        store.saveAccount(acc1)
        store.saveAccount(acc2)
        assertEquals(2, store.accounts.value.size)
        assertEquals(202L, store.activeAccount.value?.id)

        store.switchAccount(101L)
        assertEquals(101L, store.activeAccount.value?.id)

        store.setPin("4826")
        assertTrue(store.hasPin())
        assertTrue(store.verifyPin("4826"))
        assertFalse(store.verifyPin("0000"))

        store.setPin(null)
        assertFalse(store.hasPin())

        store.removeAccount(101L)
        assertEquals(1, store.accounts.value.size)
        assertEquals(202L, store.activeAccount.value?.id)

        store.removeAccount(202L)
        assertTrue(store.accounts.value.isEmpty())
        assertNull(store.activeAccount.value)
    }

    @Test
    fun settingsDataStore_persistsCornerRadiusAndCacheExpiry() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val settingsStore = SettingsDataStore(context)

        settingsStore.update {
            it.copy(cornerRadiusDp = 12f, cacheExpiryMinutes = 30)
        }
        val updated = settingsStore.settings.first()
        assertEquals(12f, updated.cornerRadiusDp, 0.01f)
        assertEquals(30, updated.cacheExpiryMinutes)

        // Reset defaults
        settingsStore.update {
            it.copy(cornerRadiusDp = 20f, cacheExpiryMinutes = 10)
        }
    }

    @Test
    fun swrCacheHelper_servesCacheRespectsForceRefreshAndFallsBackOnError() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GitxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
            val settingsStore = SettingsDataStore(context)
            val swr = SwrCacheHelper(db.apiCacheDao(), json, settingsStore)

            var fetchCalls = 0
            val firstResult = swr.fetchWithSwr<List<String>>(
                key = "repos:test",
                category = "repos",
                forceRefresh = false,
                fetcher = {
                    fetchCalls++
                    listOf("alpha", "beta")
                }
            ).getOrThrow()

            assertEquals(1, fetchCalls)
            assertFalse(firstResult.fromCache)
            assertEquals(listOf("alpha", "beta"), firstResult.data)

            // Fresh cache hit should skip fetcher
            val cachedResult = swr.fetchWithSwr<List<String>>(
                key = "repos:test",
                category = "repos",
                forceRefresh = false,
                fetcher = {
                    fetchCalls++
                    listOf("gamma")
                }
            ).getOrThrow()

            assertEquals(1, fetchCalls)
            assertTrue(cachedResult.fromCache)
            assertFalse(cachedResult.isStale)
            assertEquals(listOf("alpha", "beta"), cachedResult.data)

            // forceRefresh should invoke fetcher even when cache is fresh
            val refreshedResult = swr.fetchWithSwr<List<String>>(
                key = "repos:test",
                category = "repos",
                forceRefresh = true,
                fetcher = {
                    fetchCalls++
                    listOf("alpha", "beta", "gamma")
                }
            ).getOrThrow()

            assertEquals(2, fetchCalls)
            assertFalse(refreshedResult.fromCache)
            assertEquals(listOf("alpha", "beta", "gamma"), refreshedResult.data)

            // Stale cache fallback when network fetcher fails
            db.apiCacheDao().put(
                ApiCacheEntity(
                    cacheKey = "repos:stale",
                    category = "repos",
                    payloadJson = "[\"cached_item\"]",
                    cachedAtMillis = System.currentTimeMillis() - (60L * 60_000L)
                )
            )
            var emittedCached: List<String>? = null
            val fallbackResult = swr.fetchWithSwr<List<String>>(
                key = "repos:stale",
                category = "repos",
                forceRefresh = false,
                onCachedEmission = { emittedCached = it },
                fetcher = { throw IllegalStateException("offline") }
            ).getOrThrow()

            assertEquals(listOf("cached_item"), emittedCached)
            assertTrue(fallbackResult.fromCache)
            assertTrue(fallbackResult.isStale)
            assertEquals(listOf("cached_item"), fallbackResult.data)
        } finally {
            db.close()
        }
    }

    @Test
    fun offlineRepositoryManager_cloneEditDiffConflictPushAndRevertLifecycle() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, GitxDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val json = Json { ignoreUnknownKeys = true; coerceInputValues = true; encodeDefaults = true }
            val settingsStore = SettingsDataStore(context)
            val swr = SwrCacheHelper(db.apiCacheDao(), json, settingsStore)
            val eventBus = RepoEventBus()

            var remoteHeadSha = "commit_sha_1"
            var pushForceReceived: Boolean? = null
            val readmeBase64 = Base64.encodeToString("# Gitx\nLine 1".toByteArray(), Base64.NO_WRAP)
            val appKtBase64 = Base64.encodeToString("fun main() = println(\"hi\")".toByteArray(), Base64.NO_WRAP)

            val fakeClient = OkHttpClient.Builder()
                .addInterceptor { chain ->
                    val req = chain.request()
                    val path = req.url.encodedPath
                    val method = req.method
                    val bodyJson = when {
                        method == "GET" && path == "/repos/octo/demo" -> """
                            {
                              "id": 1,
                              "name": "demo",
                              "full_name": "octo/demo",
                              "owner": {"id": 10, "login": "octo", "avatar_url": ""},
                              "default_branch": "main",
                              "description": "Demo repo"
                            }
                        """.trimIndent()
                        method == "GET" && path == "/repos/octo/demo/git/ref/heads/main" -> """
                            {"ref": "refs/heads/main", "object": {"sha": "$remoteHeadSha", "type": "commit"}}
                        """.trimIndent()
                        method == "GET" && path.startsWith("/repos/octo/demo/git/commits/") -> """
                            {"sha": "$remoteHeadSha", "tree": {"sha": "tree_sha_1", "type": "tree"}}
                        """.trimIndent()
                        method == "GET" && path == "/repos/octo/demo/git/trees/tree_sha_1" -> """
                            {
                              "sha": "tree_sha_1",
                              "truncated": false,
                              "tree": [
                                {"path": "README.md", "mode": "100644", "type": "blob", "sha": "blob_readme", "size": 13},
                                {"path": "src/Main.kt", "mode": "100644", "type": "blob", "sha": "blob_main", "size": 25}
                              ]
                            }
                        """.trimIndent()
                        method == "GET" && path == "/repos/octo/demo/git/blobs/blob_readme" -> """
                            {"sha": "blob_readme", "size": 13, "content": "$readmeBase64", "encoding": "base64"}
                        """.trimIndent()
                        method == "GET" && path == "/repos/octo/demo/git/blobs/blob_main" -> """
                            {"sha": "blob_main", "size": 25, "content": "$appKtBase64", "encoding": "base64"}
                        """.trimIndent()
                        method == "POST" && path == "/repos/octo/demo/git/blobs" -> """{"sha": "new_blob_sha"}"""
                        method == "POST" && path == "/repos/octo/demo/git/trees" -> """{"sha": "new_tree_sha"}"""
                        method == "POST" && path == "/repos/octo/demo/git/commits" -> """{"sha": "commit_sha_2"}"""
                        method == "PATCH" && path == "/repos/octo/demo/git/refs/heads/main" -> {
                            val buf = okio.Buffer()
                            req.body?.writeTo(buf)
                            pushForceReceived = buf.readUtf8().contains("\"force\":true")
                            remoteHeadSha = "commit_sha_2"
                            """{"ref": "refs/heads/main", "object": {"sha": "commit_sha_2", "type": "commit"}}"""
                        }
                        else -> """{}"""
                    }
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(bodyJson.toResponseBody("application/json".toMediaType()))
                        .build()
                }
                .build()

            val api = Retrofit.Builder()
                .baseUrl("https://api.github.com/")
                .client(fakeClient)
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .build()
                .create(GitHubRestApi::class.java)

            val manager = OfflineRepositoryManager(
                context = context,
                api = api,
                dao = db.offlineRepoDao(),
                json = json,
                eventBus = eventBus,
                swrCache = swr
            )

            // 1. Download repo offline
            val cloned = manager.downloadRepoOffline("octo", "demo", "main").getOrThrow()
            assertEquals("octo/demo", cloned.repoFullName)
            assertEquals(2, cloned.fileCount)
            assertEquals(0, cloned.pendingCount)

            // 2. Browse root & nested folder offline
            val rootItems = manager.getOfflineDirectory("octo", "demo", "main", "").orEmpty()
            assertEquals(listOf("src", "README.md"), rootItems.map { it.name })
            val srcItems = manager.getOfflineDirectory("octo", "demo", "main", "src").orEmpty()
            assertEquals(listOf("Main.kt"), srcItems.map { it.name })

            // 3. Edit existing file, create new file, delete file offline
            manager.saveLocalEdit("octo", "demo", "main", "README.md", "# Gitx\nEdited", isNew = false).getOrThrow()
            manager.saveLocalEdit("octo", "demo", "main", "NOTES.md", "New note", isNew = true).getOrThrow()
            manager.deleteLocalFile("octo", "demo", "main", "src/Main.kt").getOrThrow()

            val repoAfterEdits = manager.getOfflineRepo("octo", "demo")
            assertNotNull(repoAfterEdits)
            assertEquals(3, repoAfterEdits?.pendingCount)

            val editedReadme = manager.getOfflineFile("octo", "demo", "main", "README.md")
            assertEquals("# Gitx\nEdited", editedReadme?.text)
            assertTrue(editedReadme?.contentMeta?.isLocallyModified == true)

            val updatedRoot = manager.getOfflineDirectory("octo", "demo", "main", "").orEmpty()
            val notesEntry = updatedRoot.firstOrNull { it.path == "NOTES.md" }
            assertNotNull(notesEntry)
            assertTrue(notesEntry?.isLocallyCreated == true)

            // 4. Verify pending diffs summary
            val diffs = manager.getPendingDiffs("octo", "demo").associateBy { it.path }
            assertEquals(OfflineChangeType.MODIFIED, diffs["README.md"]?.changeType)
            assertEquals(OfflineChangeType.ADDED, diffs["NOTES.md"]?.changeType)
            assertEquals(OfflineChangeType.DELETED, diffs["src/Main.kt"]?.changeType)

            // 5. Revert one change and verify pending count decrements
            val pendingFiles = manager.observePendingFiles("octo", "demo").first()
            val deletedKey = pendingFiles.first { it.path == "src/Main.kt" }.key
            manager.revertLocalChange("octo", "demo", deletedKey)
            assertEquals(2, manager.getOfflineRepo("octo", "demo")?.pendingCount)

            // 6. Conflict detection when remote moves ahead
            assertEquals(RemoteConflictStatus.UpToDate, manager.checkRemoteAhead("octo", "demo").getOrThrow())
            remoteHeadSha = "remote_ahead_sha"
            val aheadStatus = manager.checkRemoteAhead("octo", "demo").getOrThrow()
            assertTrue(aheadStatus is RemoteConflictStatus.RemoteAhead)

            val blockedPush = manager.pushPendingChanges("octo", "demo", "Offline sync", forceOverwrite = false).getOrThrow()
            assertTrue(blockedPush is OfflinePushResult.Conflict)
            assertEquals(2, manager.getOfflineRepo("octo", "demo")?.pendingCount)

            // 7. Force-push resolves and clears pending changes
            val forcedPush = manager.pushPendingChanges("octo", "demo", "Offline sync", forceOverwrite = true).getOrThrow()
            assertEquals(OfflinePushResult.Success("commit_sha_2", 2), forcedPush)
            assertEquals(true, pushForceReceived)
            assertEquals(0, manager.getOfflineRepo("octo", "demo")?.pendingCount)

            manager.removeOfflineRepo("octo", "demo")
            assertNull(manager.getOfflineRepo("octo", "demo"))
        } finally {
            db.close()
        }
    }

    @Test
    fun applicationContainer_initializesCleanly() {
        val app = ApplicationProvider.getApplicationContext<Context>() as GitxApplication
        assertNotNull(app.container)
        assertNotNull(app.container.tokenStore)
        assertNotNull(app.container.gitHubRepository)
        assertNotNull(app.container.offlineRepositoryManager)
        assertNotNull(app.container.swrCacheHelper)
    }

    @Test
    fun mainActivity_launchesWithoutCrashing() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).create().start()
        val activity = controller.get()
        assertNotNull(activity)
        assertEquals(activity, activity.findActivity())
        controller.stop().destroy()
    }
}
