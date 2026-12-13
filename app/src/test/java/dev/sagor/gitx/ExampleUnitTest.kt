package dev.sagor.gitx

import dev.sagor.gitx.data.remote.graphql.GitHubGraphQL
import dev.sagor.gitx.ui.components.common.parseUnifiedDiff
import dev.sagor.gitx.util.NaClSealedBox
import dev.sagor.gitx.util.TimeUtils
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class ExampleUnitTest {

    @Test
    fun formatBytes_formatsReadableUnits() {
        assertEquals("512 B", TimeUtils.formatBytes(512))
        assertTrue(TimeUtils.formatBytes(2048).contains("KB"))
        assertTrue(TimeUtils.formatBytes(3 * 1024 * 1024).contains("MB"))
    }

    @Test
    fun parseUnifiedDiff_extractsHunksAndLines() {
        val patch = """
            @@ -10,3 +10,4 @@ fun main()
             println("hello")
            -println("old")
            +println("new")
            +println("extra")
        """.trimIndent()
        val hunks = parseUnifiedDiff(patch)
        assertEquals(1, hunks.size)
        assertEquals(4, hunks[0].lines.size)
        assertEquals(dev.sagor.gitx.ui.components.common.DiffLineType.REMOVED, hunks[0].lines[1].type)
        assertEquals(dev.sagor.gitx.ui.components.common.DiffLineType.ADDED, hunks[0].lines[2].type)
    }

    @Test
    fun naclSealedBox_producesExpectedSealedPayloadLength() {
        val recipientPub = ByteArray(32) { (it + 1).toByte() }
        val pubB64 = Base64.getEncoder().encodeToString(recipientPub)
        val secret = "super-secret-token"
        val sealedB64 = NaClSealedBox.sealToBase64(secret, pubB64)
        val sealedBytes = Base64.getDecoder().decode(sealedB64)
        // Ephemeral pubkey (32) + Poly1305 MAC (16) + ciphertext (secret.length)
        assertEquals(32 + 16 + secret.length, sealedBytes.size)
    }

    @Test
    fun graphqlParsers_handleJsonNullAndMissingFieldsSafely() {
        assertEquals(0, GitHubGraphQL.parseContributionCalendar(null).totalContributions)
        assertEquals(0, GitHubGraphQL.parseContributionCalendar(JsonNull).totalContributions)
        assertTrue(GitHubGraphQL.parsePinnedRepos(JsonNull).isEmpty())
        assertTrue(GitHubGraphQL.parseBlame(JsonNull).isEmpty())
        assertTrue(GitHubGraphQL.parseDiscussions(JsonNull).third.isEmpty())
        assertTrue(GitHubGraphQL.parseProjectsV2(JsonNull).isEmpty())

        val partialJson = Json.parseToJsonElement(
            """
            {
              "user": {
                "contributionsCollection": {
                  "contributionCalendar": {
                    "totalContributions": 5,
                    "weeks": [
                      null,
                      {
                        "contributionDays": [
                          null,
                          { "date": "2026-01-01", "contributionCount": 5, "contributionLevel": null }
                        ]
                      }
                    ]
                  }
                },
                "pinnedItems": {
                  "nodes": [
                    null,
                    {
                      "databaseId": null,
                      "name": "demo",
                      "nameWithOwner": "octocat/demo",
                      "description": null,
                      "isPrivate": null,
                      "isFork": false,
                      "isArchived": false,
                      "stargazerCount": 12,
                      "forkCount": 3,
                      "url": null,
                      "primaryLanguage": null,
                      "owner": { "login": "octocat", "avatarUrl": null },
                      "defaultBranchRef": null
                    }
                  ]
                }
              },
              "repository": {
                "id": "R_1",
                "discussionCategories": { "nodes": [ null, { "id": "C_1", "name": "General", "emoji": null } ] },
                "discussions": { "nodes": [ null, { "id": "D_1", "number": 1, "title": "Hi", "body": null, "upvoteCount": 2, "viewerHasUpvoted": false, "createdAt": "2026-01-01", "category": null, "author": null, "comments": null } ] },
                "projectsV2": { "nodes": [ null, { "id": "P_1", "title": "Board", "number": 1, "fields": { "nodes": [ null, { "id": "F_1", "name": "Status", "options": [ null, { "id": "O_1", "name": "Todo" } ] } ] }, "items": { "nodes": [ null, { "id": "I_1", "fieldValues": { "nodes": [ null ] }, "content": null } ] } } ] },
                "object": { "blame": { "ranges": [ null, { "startingLine": 1, "endingLine": 2, "commit": { "abbreviatedOid": "abc1234", "messageHeadline": "init", "committedDate": "2026-01-01", "author": { "user": null, "name": "Octo" } } } ] } }
              }
            }
            """.trimIndent()
        )

        val cal = GitHubGraphQL.parseContributionCalendar(partialJson)
        assertEquals(5, cal.totalContributions)
        assertEquals(1, cal.weeks.size)

        val pinned = GitHubGraphQL.parsePinnedRepos(partialJson)
        assertEquals(1, pinned.size)
        assertEquals("main", pinned[0].defaultBranch)

        val blame = GitHubGraphQL.parseBlame(partialJson)
        assertEquals(1, blame.size)
        assertEquals("Octo", blame[0].authorLogin)

        val discussions = GitHubGraphQL.parseDiscussions(partialJson)
        assertEquals(1, discussions.second.size)
        assertEquals(1, discussions.third.size)
        assertEquals("ghost", discussions.third[0].authorLogin)

        val projects = GitHubGraphQL.parseProjectsV2(partialJson)
        assertEquals(1, projects.size)
        assertEquals("Draft item", projects[0].cards[0].title)
    }
}
