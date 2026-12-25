package com.chataven.android.domain

import kotlinx.serialization.Serializable

enum class EffortLevel(val label: String, val cliFlag: String) {
    LOW("Low", "low"),
    MEDIUM("Medium", "medium"),
    HIGH("High", "high"),
    XHIGH("XHigh", "xhigh")
}

enum class PermissionMode(val label: String, val description: String) {
    ASK("Ask", "Confirm before shell, file write, or GitHub actions"),
    AUTO_EDIT("Auto-Edit", "Allow file edits automatically; confirm destructive actions"),
    FULL_ACCESS("Full Access", "Run agent tools automatically; always confirm destructive actions")
}

enum class AppThemeMode { DARK, LIGHT }

@Serializable
data class AgyModel(
    val id: String,
    val displayName: String,
    val supportsEffort: Boolean = true
)

@Serializable
data class AgyUsage(
    val usedPercent: Int,
    val resetWindowLabel: String,
    val tasksToday: Int,
    val planName: String
)

@Serializable
data class GitHubRepo(
    val id: Long,
    val name: String,
    val fullName: String,
    val ownerLogin: String,
    val isPrivate: Boolean,
    val defaultBranch: String,
    val htmlUrl: String,
    val updatedAt: String = ""
)

@Serializable
data class DeviceFlowCode(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val intervalSec: Int
)

data class DiffFileChange(
    val filePath: String,
    val additions: Int,
    val deletions: Int,
    val lines: List<DiffLine>
)

data class DiffLine(
    val lineNumber: Int,
    val prefix: Char,
    val text: String
)

data class ApprovalRequest(
    val id: String,
    val title: String,
    val command: String,
    val workspaceName: String,
    val isDestructive: Boolean
)
