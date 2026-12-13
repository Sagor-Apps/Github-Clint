package dev.sagor.gitx.data.remote.graphql

import dev.sagor.gitx.data.remote.dto.GraphQLRequest
import dev.sagor.gitx.domain.model.*
import kotlinx.serialization.json.*

object GitHubGraphQL {

    fun contributionAndPinnedQuery(login: String, fromIso: String, toIso: String): GraphQLRequest {
        val query = """
            query(${'$'}login: String!, ${'$'}from: DateTime!, ${'$'}to: DateTime!) {
              user(login: ${'$'}login) {
                status { emoji message }
                contributionsCollection(from: ${'$'}from, to: ${'$'}to) {
                  contributionCalendar {
                    totalContributions
                    weeks {
                      contributionDays {
                        date
                        contributionCount
                        contributionLevel
                      }
                    }
                  }
                }
                pinnedItems(first: 6, types: REPOSITORY) {
                  nodes {
                    ... on Repository {
                      databaseId
                      name
                      nameWithOwner
                      description
                      isPrivate
                      isFork
                      isArchived
                      stargazerCount
                      forkCount
                      url
                      primaryLanguage { name }
                      owner { login avatarUrl }
                      defaultBranchRef { name }
                    }
                  }
                }
              }
            }
        """.trimIndent()
        return GraphQLRequest(
            query = query,
            variables = mapOf(
                "login" to JsonPrimitive(login),
                "from" to JsonPrimitive(fromIso),
                "to" to JsonPrimitive(toIso)
            )
        )
    }

    fun blameQuery(owner: String, repo: String, branch: String, path: String): GraphQLRequest {
        val query = """
            query(${'$'}owner: String!, ${'$'}name: String!, ${'$'}expr: String!, ${'$'}path: String!) {
              repository(owner: ${'$'}owner, name: ${'$'}name) {
                object(expression: ${'$'}expr) {
                  ... on Commit {
                    blame(path: ${'$'}path) {
                      ranges {
                        startingLine
                        endingLine
                        commit {
                          abbreviatedOid
                          messageHeadline
                          committedDate
                          author { user { login } name }
                        }
                      }
                    }
                  }
                }
              }
            }
        """.trimIndent()
        return GraphQLRequest(
            query = query,
            variables = mapOf(
                "owner" to JsonPrimitive(owner),
                "name" to JsonPrimitive(repo),
                "expr" to JsonPrimitive(branch),
                "path" to JsonPrimitive(path)
            )
        )
    }

    fun discussionsQuery(owner: String, repo: String): GraphQLRequest {
        val query = """
            query(${'$'}owner: String!, ${'$'}name: String!) {
              repository(owner: ${'$'}owner, name: ${'$'}name) {
                id
                discussionCategories(first: 20) {
                  nodes { id name emoji }
                }
                discussions(first: 30, orderBy: { field: UPDATED_AT, direction: DESC }) {
                  nodes {
                    id
                    number
                    title
                    body
                    upvoteCount
                    viewerHasUpvoted
                    createdAt
                    category { name }
                    author { login avatarUrl }
                    comments { totalCount }
                  }
                }
              }
            }
        """.trimIndent()
        return GraphQLRequest(
            query = query,
            variables = mapOf(
                "owner" to JsonPrimitive(owner),
                "name" to JsonPrimitive(repo)
            )
        )
    }

    fun createDiscussionMutation(repoId: String, categoryId: String, title: String, body: String): GraphQLRequest {
        val query = """
            mutation(${'$'}repoId: ID!, ${'$'}categoryId: ID!, ${'$'}title: String!, ${'$'}body: String!) {
              createDiscussion(input: {repositoryId: ${'$'}repoId, categoryId: ${'$'}categoryId, title: ${'$'}title, body: ${'$'}body}) {
                discussion { id number title }
              }
            }
        """.trimIndent()
        return GraphQLRequest(
            query = query,
            variables = mapOf(
                "repoId" to JsonPrimitive(repoId),
                "categoryId" to JsonPrimitive(categoryId),
                "title" to JsonPrimitive(title),
                "body" to JsonPrimitive(body)
            )
        )
    }

    fun addDiscussionCommentMutation(discussionId: String, body: String): GraphQLRequest {
        val query = """
            mutation(${'$'}discussionId: ID!, ${'$'}body: String!) {
              addDiscussionComment(input: {discussionId: ${'$'}discussionId, body: ${'$'}body}) {
                comment { id }
              }
            }
        """.trimIndent()
        return GraphQLRequest(
            query = query,
            variables = mapOf(
                "discussionId" to JsonPrimitive(discussionId),
                "body" to JsonPrimitive(body)
            )
        )
    }

    fun toggleUpvoteMutation(subjectId: String, remove: Boolean): GraphQLRequest {
        val op = if (remove) "removeUpvote" else "addUpvote"
        val query = """
            mutation(${'$'}id: ID!) {
              $op(input: {subjectId: ${'$'}id}) {
                subject { id }
              }
            }
        """.trimIndent()
        return GraphQLRequest(query = query, variables = mapOf("id" to JsonPrimitive(subjectId)))
    }

    fun projectsV2Query(owner: String, repo: String): GraphQLRequest {
        val query = """
            query(${'$'}owner: String!, ${'$'}name: String!) {
              repository(owner: ${'$'}owner, name: ${'$'}name) {
                projectsV2(first: 10) {
                  nodes {
                    id
                    title
                    number
                    fields(first: 20) {
                      nodes {
                        ... on ProjectV2SingleSelectField {
                          id
                          name
                          options { id name }
                        }
                      }
                    }
                    items(first: 50) {
                      nodes {
                        id
                        fieldValues(first: 10) {
                          nodes {
                            ... on ProjectV2ItemFieldSingleSelectValue {
                              name
                              optionId
                              field { ... on ProjectV2SingleSelectField { id name } }
                            }
                          }
                        }
                        content {
                          ... on DraftIssue { title }
                          ... on Issue { title number }
                          ... on PullRequest { title number }
                        }
                      }
                    }
                  }
                }
              }
            }
        """.trimIndent()
        return GraphQLRequest(
            query = query,
            variables = mapOf("owner" to JsonPrimitive(owner), "name" to JsonPrimitive(repo))
        )
    }

    fun moveProjectItemMutation(projectId: String, itemId: String, fieldId: String, optionId: String): GraphQLRequest {
        val query = """
            mutation(${'$'}projectId: ID!, ${'$'}itemId: ID!, ${'$'}fieldId: ID!, ${'$'}optionId: String!) {
              updateProjectV2ItemFieldValue(input: {
                projectId: ${'$'}projectId,
                itemId: ${'$'}itemId,
                fieldId: ${'$'}fieldId,
                value: { singleSelectOptionId: ${'$'}optionId }
              }) {
                projectV2Item { id }
              }
            }
        """.trimIndent()
        return GraphQLRequest(
            query = query,
            variables = mapOf(
                "projectId" to JsonPrimitive(projectId),
                "itemId" to JsonPrimitive(itemId),
                "fieldId" to JsonPrimitive(fieldId),
                "optionId" to JsonPrimitive(optionId)
            )
        )
    }

    fun addProjectDraftItemMutation(projectId: String, title: String, body: String): GraphQLRequest {
        val query = """
            mutation(${'$'}projectId: ID!, ${'$'}title: String!, ${'$'}body: String!) {
              addProjectV2DraftIssue(input: {projectId: ${'$'}projectId, title: ${'$'}title, body: ${'$'}body}) {
                projectItem { id }
              }
            }
        """.trimIndent()
        return GraphQLRequest(
            query = query,
            variables = mapOf(
                "projectId" to JsonPrimitive(projectId),
                "title" to JsonPrimitive(title),
                "body" to JsonPrimitive(body)
            )
        )
    }

    private fun JsonElement?.asObj(): JsonObject? = this as? JsonObject
    private fun JsonElement?.asArr(): JsonArray? = this as? JsonArray
    private fun JsonElement?.asPrim(): JsonPrimitive? = this as? JsonPrimitive

    fun parseContributionCalendar(data: JsonElement?): ContributionCalendar {
        val calendar = data.asObj()?.get("user").asObj()
            ?.get("contributionsCollection").asObj()
            ?.get("contributionCalendar").asObj() ?: return ContributionCalendar(0, emptyList(), 0, 0)

        val total = calendar["totalContributions"].asPrim()?.intOrNull ?: 0
        val weeksJson = calendar["weeks"].asArr() ?: JsonArray(emptyList())
        val weeks = weeksJson.mapNotNull { weekEl ->
            val weekObj = weekEl.asObj() ?: return@mapNotNull null
            val daysJson = weekObj["contributionDays"].asArr() ?: JsonArray(emptyList())
            daysJson.mapNotNull { dayEl ->
                val obj = dayEl.asObj() ?: return@mapNotNull null
                val levelStr = obj["contributionLevel"].asPrim()?.contentOrNull ?: "NONE"
                val level = when (levelStr) {
                    "FIRST_QUARTILE" -> 1
                    "SECOND_QUARTILE" -> 2
                    "THIRD_QUARTILE" -> 3
                    "FOURTH_QUARTILE" -> 4
                    else -> 0
                }
                ContributionDay(
                    date = obj["date"].asPrim()?.contentOrNull.orEmpty(),
                    count = obj["contributionCount"].asPrim()?.intOrNull ?: 0,
                    level = level
                )
            }
        }
        val flat = weeks.flatten()
        var longest = 0
        var run = 0
        flat.forEach { day ->
            if (day.count > 0) {
                run++
                if (run > longest) longest = run
            } else {
                run = 0
            }
        }
        var current = 0
        for (i in flat.indices.reversed()) {
            if (flat[i].count > 0) current++
            else if (i < flat.lastIndex) break
        }
        return ContributionCalendar(total, weeks, current, longest)
    }

    fun parsePinnedRepos(data: JsonElement?): List<Repository> {
        val nodes = data.asObj()?.get("user").asObj()
            ?.get("pinnedItems").asObj()
            ?.get("nodes").asArr() ?: return emptyList()
        return nodes.mapNotNull { el ->
            val obj = el.asObj() ?: return@mapNotNull null
            val nameWithOwner = obj["nameWithOwner"].asPrim()?.contentOrNull ?: return@mapNotNull null
            val ownerObj = obj["owner"].asObj()
            val ownerLogin = ownerObj?.get("login").asPrim()?.contentOrNull ?: nameWithOwner.substringBefore('/')
            Repository(
                id = obj["databaseId"].asPrim()?.longOrNull ?: nameWithOwner.hashCode().toLong(),
                name = obj["name"].asPrim()?.contentOrNull.orEmpty(),
                fullName = nameWithOwner,
                ownerLogin = ownerLogin,
                ownerAvatarUrl = ownerObj?.get("avatarUrl").asPrim()?.contentOrNull.orEmpty(),
                description = obj["description"].asPrim()?.contentOrNull.orEmpty(),
                isPrivate = obj["isPrivate"].asPrim()?.booleanOrNull ?: false,
                isFork = obj["isFork"].asPrim()?.booleanOrNull ?: false,
                isArchived = obj["isArchived"].asPrim()?.booleanOrNull ?: false,
                language = obj["primaryLanguage"].asObj()?.get("name").asPrim()?.contentOrNull,
                stargazersCount = obj["stargazerCount"].asPrim()?.intOrNull ?: 0,
                forksCount = obj["forkCount"].asPrim()?.intOrNull ?: 0,
                watchersCount = 0,
                openIssuesCount = 0,
                defaultBranch = obj["defaultBranchRef"].asObj()?.get("name").asPrim()?.contentOrNull ?: "main",
                topics = emptyList(),
                licenseName = null,
                homepage = "",
                sizeKb = 0,
                updatedAt = "",
                pushedAt = "",
                htmlUrl = obj["url"].asPrim()?.contentOrNull.orEmpty(),
                cloneUrl = "https://github.com/$nameWithOwner.git",
                sshUrl = "git@github.com:$nameWithOwner.git"
            )
        }
    }

    fun parseBlame(data: JsonElement?): List<BlameRangeItem> {
        val ranges = data.asObj()?.get("repository").asObj()
            ?.get("object").asObj()
            ?.get("blame").asObj()
            ?.get("ranges").asArr() ?: return emptyList()
        return ranges.mapNotNull { el ->
            val obj = el.asObj() ?: return@mapNotNull null
            val commit = obj["commit"].asObj()
            val authorObj = commit?.get("author").asObj()
            val login = authorObj?.get("user").asObj()?.get("login").asPrim()?.contentOrNull
                ?: authorObj?.get("name").asPrim()?.contentOrNull.orEmpty()
            BlameRangeItem(
                startingLine = obj["startingLine"].asPrim()?.intOrNull ?: 1,
                endingLine = obj["endingLine"].asPrim()?.intOrNull ?: 1,
                commitSha = commit?.get("abbreviatedOid").asPrim()?.contentOrNull.orEmpty(),
                commitMessage = commit?.get("messageHeadline").asPrim()?.contentOrNull.orEmpty(),
                authorLogin = login,
                committedDate = commit?.get("committedDate").asPrim()?.contentOrNull.orEmpty()
            )
        }
    }

    fun parseDiscussions(data: JsonElement?): Triple<String, List<DiscussionCategory>, List<DiscussionItem>> {
        val repoObj = data.asObj()?.get("repository").asObj() ?: return Triple("", emptyList(), emptyList())
        val repoId = repoObj["id"].asPrim()?.contentOrNull.orEmpty()
        val categories = repoObj["discussionCategories"].asObj()?.get("nodes").asArr()?.mapNotNull { el ->
            val o = el.asObj() ?: return@mapNotNull null
            DiscussionCategory(
                id = o["id"].asPrim()?.contentOrNull.orEmpty(),
                name = o["name"].asPrim()?.contentOrNull.orEmpty(),
                emoji = o["emoji"].asPrim()?.contentOrNull.orEmpty()
            )
        } ?: emptyList()

        val items = repoObj["discussions"].asObj()?.get("nodes").asArr()?.mapNotNull { el ->
            val o = el.asObj() ?: return@mapNotNull null
            val author = o["author"].asObj()
            DiscussionItem(
                id = o["id"].asPrim()?.contentOrNull.orEmpty(),
                number = o["number"].asPrim()?.intOrNull ?: 0,
                title = o["title"].asPrim()?.contentOrNull.orEmpty(),
                body = o["body"].asPrim()?.contentOrNull.orEmpty(),
                categoryName = o["category"].asObj()?.get("name").asPrim()?.contentOrNull.orEmpty(),
                authorLogin = author?.get("login").asPrim()?.contentOrNull ?: "ghost",
                authorAvatarUrl = author?.get("avatarUrl").asPrim()?.contentOrNull.orEmpty(),
                upvoteCount = o["upvoteCount"].asPrim()?.intOrNull ?: 0,
                viewerHasUpvoted = o["viewerHasUpvoted"].asPrim()?.booleanOrNull ?: false,
                commentsCount = o["comments"].asObj()?.get("totalCount").asPrim()?.intOrNull ?: 0,
                createdAt = o["createdAt"].asPrim()?.contentOrNull.orEmpty()
            )
        } ?: emptyList()

        return Triple(repoId, categories, items)
    }

    fun parseProjectsV2(data: JsonElement?): List<ProjectV2Board> {
        val nodes = data.asObj()?.get("repository").asObj()
            ?.get("projectsV2").asObj()
            ?.get("nodes").asArr() ?: return emptyList()

        return nodes.mapNotNull { pEl ->
            val pObj = pEl.asObj() ?: return@mapNotNull null
            var statusFieldId: String? = null
            val columns = mutableListOf<ProjectV2Column>()
            pObj["fields"].asObj()?.get("nodes").asArr()?.forEach { fEl ->
                val fObj = fEl.asObj() ?: return@forEach
                if (fObj["name"].asPrim()?.contentOrNull.equals("Status", ignoreCase = true)) {
                    statusFieldId = fObj["id"].asPrim()?.contentOrNull
                    fObj["options"].asArr()?.forEach { optEl ->
                        val o = optEl.asObj() ?: return@forEach
                        columns.add(
                            ProjectV2Column(
                                id = o["id"].asPrim()?.contentOrNull.orEmpty(),
                                name = o["name"].asPrim()?.contentOrNull.orEmpty()
                            )
                        )
                    }
                }
            }
            val cards = pObj["items"].asObj()?.get("nodes").asArr()?.mapNotNull { iEl ->
                val iObj = iEl.asObj() ?: return@mapNotNull null
                var statusName = "No Status"
                var optionId: String? = null
                iObj["fieldValues"].asObj()?.get("nodes").asArr()?.forEach { fvEl ->
                    val fv = fvEl.asObj() ?: return@forEach
                    val fieldName = fv["field"].asObj()?.get("name").asPrim()?.contentOrNull
                    if (fieldName.equals("Status", ignoreCase = true)) {
                        statusName = fv["name"].asPrim()?.contentOrNull ?: "No Status"
                        optionId = fv["optionId"].asPrim()?.contentOrNull
                    }
                }
                val content = iObj["content"].asObj()
                val title = content?.get("title").asPrim()?.contentOrNull ?: "Draft item"
                val number = content?.get("number").asPrim()?.intOrNull
                ProjectV2Card(
                    id = iObj["id"].asPrim()?.contentOrNull.orEmpty(),
                    title = title,
                    statusName = statusName,
                    statusOptionId = optionId,
                    contentType = if (number != null) "Issue/PR" else "Draft",
                    number = number
                )
            } ?: emptyList()

            ProjectV2Board(
                id = pObj["id"].asPrim()?.contentOrNull.orEmpty(),
                title = pObj["title"].asPrim()?.contentOrNull.orEmpty(),
                number = pObj["number"].asPrim()?.intOrNull ?: 0,
                statusFieldId = statusFieldId,
                columns = columns,
                cards = cards
            )
        }
    }
}
