package com.chataven.android.data.remote

import com.chataven.android.BuildConfig
import com.chataven.android.data.local.CloudBuildEntity
import com.chataven.android.data.local.EncryptedTokenStore
import com.chataven.android.domain.DeviceFlowCode
import com.chataven.android.domain.GitHubRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GitHubApiClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val tokenStore: EncryptedTokenStore
) {
    private fun authHeader(): String {
        val token = tokenStore.githubToken
            ?: throw IllegalStateException("GitHub plugin is not connected.")
        return "Bearer $token"
    }

    suspend fun startDeviceFlow(clientId: String = BuildConfig.GITHUB_OAUTH_CLIENT_ID): Result<DeviceFlowCode> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(clientId.isNotBlank()) { "Configure GitHub OAuth Client ID or use Fine-Grained PAT." }
                val form = FormBody.Builder()
                    .add("client_id", clientId)
                    .add("scope", "repo workflow read:user")
                    .build()
                val req = Request.Builder()
                    .url("https://github.com/login/device/code")
                    .header("Accept", "application/json")
                    .post(form)
                    .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    val j = JSONObject(resp.body?.string().orEmpty())
                    if (!resp.isSuccessful || j.has("error")) {
                        throw IllegalStateException(j.optString("error_description", "Device flow failed."))
                    }
                    DeviceFlowCode(
                        deviceCode = j.getString("device_code"),
                        userCode = j.getString("user_code"),
                        verificationUri = j.getString("verification_uri"),
                        intervalSec = j.optInt("interval", 5)
                    )
                }
            }
        }

    suspend fun verifyPatAndFetchUser(pat: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://api.github.com/user")
                .header("Authorization", "Bearer ${pat.trim()}")
                .header("Accept", "application/vnd.github+json")
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("GitHub token rejected (${resp.code}).")
                val login = JSONObject(resp.body?.string().orEmpty()).getString("login")
                tokenStore.githubToken = pat.trim()
                tokenStore.githubUsername = login
                login
            }
        }
    }

    suspend fun listRepositories(): Result<List<GitHubRepo>> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://api.github.com/user/repos?sort=updated&per_page=100&affiliation=owner,collaborator")
                .header("Authorization", authHeader())
                .header("Accept", "application/vnd.github+json")
                .get()
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Failed to load repositories (${resp.code}).")
                val arr = JSONArray(resp.body?.string().orEmpty())
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val owner = o.getJSONObject("owner")
                        add(
                            GitHubRepo(
                                id = o.getLong("id"),
                                name = o.getString("name"),
                                fullName = o.getString("full_name"),
                                ownerLogin = owner.getString("login"),
                                isPrivate = o.optBoolean("private", false),
                                defaultBranch = o.optString("default_branch", "main"),
                                htmlUrl = o.optString("html_url", ""),
                                updatedAt = o.optString("updated_at", "")
                            )
                        )
                    }
                }
            }
        }
    }

    suspend fun createRepository(
        name: String,
        isPrivate: Boolean,
        autoInitReadme: Boolean,
        gitignoreTemplate: String = "",
        licenseTemplate: String = ""
    ): Result<GitHubRepo> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().apply {
                put("name", name.trim())
                put("private", isPrivate)
                put("auto_init", autoInitReadme)
                if (gitignoreTemplate.isNotBlank()) put("gitignore_template", gitignoreTemplate)
                if (licenseTemplate.isNotBlank()) put("license_template", licenseTemplate)
            }
            val req = Request.Builder()
                .url("https://api.github.com/user/repos")
                .header("Authorization", authHeader())
                .header("Accept", "application/vnd.github+json")
                .post(payload.toString().toRequestBody("application/json".toMediaType()))
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val o = JSONObject(body)
                if (!resp.isSuccessful) {
                    throw IllegalStateException(o.optString("message", "Could not create repository."))
                }
                val owner = o.getJSONObject("owner")
                GitHubRepo(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    fullName = o.getString("full_name"),
                    ownerLogin = owner.getString("login"),
                    isPrivate = o.optBoolean("private", false),
                    defaultBranch = o.optString("default_branch", "main"),
                    htmlUrl = o.optString("html_url", ""),
                    updatedAt = o.optString("updated_at", "")
                )
            }
        }
    }

    suspend fun triggerAndroidDebugWorkflow(
        repoFullName: String,
        branch: String,
        workflowFile: String = "android-debug.yml"
    ): Result<CloudBuildEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val payload = JSONObject().put("ref", branch).toString()
            val req = Request.Builder()
                .url("https://api.github.com/repos/$repoFullName/actions/workflows/$workflowFile/dispatches")
                .header("Authorization", authHeader())
                .header("Accept", "application/vnd.github+json")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Workflow dispatch failed (${resp.code}).")
            }
            // Fetch latest run created on this branch
            val latest = fetchLatestRun(repoFullName, branch).getOrThrow()
            latest
        }
    }

    suspend fun fetchLatestRun(repoFullName: String, branch: String): Result<CloudBuildEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("https://api.github.com/repos/$repoFullName/actions/runs?branch=$branch&per_page=1")
                    .header("Authorization", authHeader())
                    .header("Accept", "application/vnd.github+json")
                    .get()
                    .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("Could not query workflow runs (${resp.code}).")
                    val runs = JSONObject(resp.body?.string().orEmpty()).getJSONArray("workflow_runs")
                    if (runs.length() == 0) throw IllegalStateException("No workflow runs found on $branch.")
                    val run = runs.getJSONObject(0)
                    CloudBuildEntity(
                        runId = run.getLong("id"),
                        repoFullName = repoFullName,
                        branch = branch,
                        workflowName = run.optString("name", "Android Debug APK"),
                        status = run.optString("status", "queued"),
                        conclusion = run.optString("conclusion").takeIf { it.isNotBlank() && it != "null" },
                        currentStep = run.optString("status", "queued"),
                        updatedAt = System.currentTimeMillis()
                    )
                }
            }
        }

    suspend fun fetchRunStatus(repoFullName: String, runId: Long): Result<CloudBuildEntity> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("https://api.github.com/repos/$repoFullName/actions/runs/$runId")
                    .header("Authorization", authHeader())
                    .header("Accept", "application/vnd.github+json")
                    .get()
                    .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("GitHub API error (${resp.code}).")
                    val run = JSONObject(resp.body?.string().orEmpty())
                    val status = run.optString("status", "in_progress")
                    val conclusion = run.optString("conclusion").takeIf { it.isNotBlank() && it != "null" }
                    val artifactId = if (status == "completed" && conclusion == "success") {
                        fetchFirstApkArtifactId(repoFullName, runId)
                    } else null
                    CloudBuildEntity(
                        runId = runId,
                        repoFullName = repoFullName,
                        branch = run.optString("head_branch", "main"),
                        workflowName = run.optString("name", "Android Debug APK"),
                        status = status,
                        conclusion = conclusion,
                        currentStep = conclusion ?: status,
                        artifactId = artifactId,
                        updatedAt = System.currentTimeMillis()
                    )
                }
            }
        }

    private fun fetchFirstApkArtifactId(repoFullName: String, runId: Long): Long? {
        val req = Request.Builder()
            .url("https://api.github.com/repos/$repoFullName/actions/runs/$runId/artifacts")
            .header("Authorization", authHeader())
            .header("Accept", "application/vnd.github+json")
            .get()
            .build()
        return runCatching {
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val arr = JSONObject(resp.body?.string().orEmpty()).optJSONArray("artifacts") ?: return@use null
                if (arr.length() > 0) arr.getJSONObject(0).getLong("id") else null
            }
        }.getOrNull()
    }

    suspend fun downloadArtifactZip(repoFullName: String, artifactId: Long, destFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                // Step 1: Resolve signed redirect without leaking Authorization header to Azure blob
                val noRedirectClient = okHttpClient.newBuilder().followRedirects(false).build()
                val req = Request.Builder()
                    .url("https://api.github.com/repos/$repoFullName/actions/artifacts/$artifactId/zip")
                    .header("Authorization", authHeader())
                    .header("Accept", "application/vnd.github+json")
                    .get()
                    .build()
                val signedUrl = noRedirectClient.newCall(req).execute().use { resp ->
                    resp.header("Location") ?: throw IllegalStateException("Artifact download redirect missing (${resp.code}).")
                }
                // Step 2: Stream signed URL directly to file
                okHttpClient.newCall(Request.Builder().url(signedUrl).get().build()).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("Artifact download failed (${resp.code}).")
                    destFile.parentFile?.mkdirs()
                    resp.body?.byteStream()?.use { input ->
                        destFile.outputStream().use { output -> input.copyTo(output) }
                    }
                }
                destFile
            }
        }
}
