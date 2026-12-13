package com.example

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.example.domain.model.AccountSession
import com.example.util.DeepLinkParser
import com.example.util.DeepLinkTarget
import com.example.util.SecureTokenStore
import com.example.util.IntentUtils.findActivity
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @Test
    fun readAppName_matchesGitGlass() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("GitGlass", appName)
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
    fun deepLinkParser_parsesGitGlassScheme() {
        assertEquals(DeepLinkTarget.Inbox, DeepLinkParser.parse(Uri.parse("gitglass://inbox")))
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
    fun applicationContainer_initializesCleanly() {
        val app = ApplicationProvider.getApplicationContext<Context>() as GitGlassApplication
        assertNotNull(app.container)
        assertNotNull(app.container.tokenStore)
        assertNotNull(app.container.gitHubRepository)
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
