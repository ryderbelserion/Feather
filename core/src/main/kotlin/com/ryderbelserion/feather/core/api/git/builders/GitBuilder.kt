package com.ryderbelserion.feather.core.api.git.builders

import com.ryderbelserion.feather.core.api.git.objects.GitOrigin
import com.ryderbelserion.feather.core.api.git.Git
import com.ryderbelserion.feather.core.utils.error
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.gradle.api.provider.ProviderFactory
import java.nio.file.Path

class GitBuilder(providers: ProviderFactory, private val parent: Path) {

    val utils: Git = Git(providers, this.parent)

    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(Json {
                prettyPrint = true
                ignoreUnknownKeys = true
            })
        }
    }

    fun getNewestCommit(organization: String, repository: String, hash: String): GitOrigin? {
        val response = getGitResponse(organization, repository, hash) ?: return null

        val status = response.status

        if (status == HttpStatusCode.BadGateway) {
            return null
        }

        if (status == HttpStatusCode.TooManyRequests) {
            return null
        }

        if (status == HttpStatusCode.UnprocessableEntity) {
            return null
        }

        var origin = GitOrigin()

        runCatching {
            runBlocking(Dispatchers.IO) {
                origin = response.body<GitOrigin>()
            }
        }.onFailure {
            "Failed to serialize data from $repository!, Error: ${it.message}".error()

            origin = GitOrigin()
        }

        return origin
    }

    fun getGitResponse(organization: String, repository: String, hash: String): HttpResponse? {
        var response: HttpResponse? = null

        runCatching {
            response = runBlocking(Dispatchers.IO) {
                client.get("https://api.github.com/repos/$organization/$repository/commits/$hash")
            }
        }.onFailure {
            "Failed to retrieve data from $repository using $hash, Error: ${it.message}".error()

            response = null
        }

        return response
    }

    fun getGitUser(user: String): HttpResponse? {
        var response: HttpResponse? = null

        runCatching {
            response = runBlocking {
                client.get("https://api.github.com/user/$user")
            }
        }.onFailure {
            "Failed to retrieve data for the user $user, Error: ${it.message}".error()
        }

        return response
    }
}