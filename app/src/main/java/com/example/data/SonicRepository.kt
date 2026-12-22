package com.example.data

import kotlinx.coroutines.flow.Flow

class SonicRepository(
    private val dao: SonicDao,
    val preferences: PreferencesRepository
) {
    val sessions: Flow<List<SessionEntity>> = dao.observeSessions()
    val projects: Flow<List<CodeProjectEntity>> = dao.observeProjects()
    val actionLogs: Flow<List<ActionLogEntity>> = dao.observeActionLogs()

    fun observeMessages(sessionId: Long): Flow<List<MessageEntity>> = dao.observeMessages(sessionId)

    suspend fun getMessagesOnce(sessionId: Long): List<MessageEntity> = dao.getMessagesOnce(sessionId)

    suspend fun createSession(title: String, mode: SonicMode, language: SonicLanguage): Long {
        return dao.insertSession(
            SessionEntity(
                title = title.take(48),
                modeId = mode.id,
                languageCode = language.code
            )
        )
    }

    suspend fun addMessage(
        sessionId: Long,
        role: String,
        content: String,
        mode: SonicMode,
        language: SonicLanguage,
        actionStatus: String? = null
    ): Long {
        dao.touchSession(sessionId)
        return dao.insertMessage(
            MessageEntity(
                sessionId = sessionId,
                role = role,
                content = content,
                modeId = mode.id,
                languageCode = language.code,
                actionStatus = actionStatus
            )
        )
    }

    suspend fun updateSessionTitle(sessionId: Long, title: String) {
        dao.updateSessionTitle(sessionId, title.take(48))
    }

    suspend fun deleteSession(sessionId: Long) {
        dao.deleteMessagesForSession(sessionId)
        dao.deleteSession(sessionId)
    }

    suspend fun clearAllHistory() {
        dao.deleteAllMessages()
        dao.deleteAllSessions()
    }

    fun observeFiles(projectId: Long): Flow<List<CodeFileEntity>> = dao.observeFiles(projectId)

    suspend fun createProject(name: String, templateType: String): Long {
        val projectId = dao.insertProject(
            CodeProjectEntity(name = name.trim(), templateType = templateType)
        )
        when (templateType) {
            "Kotlin Android" -> {
                dao.upsertCodeFile(
                    CodeFileEntity(
                        projectId = projectId,
                        path = "MainActivity.kt",
                        language = "kotlin",
                        content = """
package com.example.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface {
                    Text("Hello from ${name.trim()}!")
                }
            }
        }
    }
}
                        """.trimIndent()
                    )
                )
                dao.upsertCodeFile(
                    CodeFileEntity(
                        projectId = projectId,
                        path = "build.gradle.kts",
                        language = "kotlin",
                        content = """
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.example.app"
    compileSdk = 35
    defaultConfig {
        applicationId = "com.example.app"
        minSdk = 26
        targetSdk = 35
    }
}
                        """.trimIndent()
                    )
                )
            }
            "Python Script" -> {
                dao.upsertCodeFile(
                    CodeFileEntity(
                        projectId = projectId,
                        path = "main.py",
                        language = "python",
                        content = "# ${name.trim()}\n\ndef main():\n    print(\"SONIC AI workspace ready\")\n\nif __name__ == \"__main__\":\n    main()\n"
                    )
                )
            }
            "Web App" -> {
                dao.upsertCodeFile(
                    CodeFileEntity(
                        projectId = projectId,
                        path = "index.html",
                        language = "html",
                        content = "<!doctype html>\n<html lang=\"en\">\n<head>\n  <meta charset=\"utf-8\" />\n  <title>${name.trim()}</title>\n</head>\n<body>\n  <h1>${name.trim()}</h1>\n  <script src=\"app.js\"></script>\n</body>\n</html>\n"
                    )
                )
                dao.upsertCodeFile(
                    CodeFileEntity(
                        projectId = projectId,
                        path = "app.js",
                        language = "javascript",
                        content = "console.log('${name.trim()} initialized');\n"
                    )
                )
            }
            else -> {
                dao.upsertCodeFile(
                    CodeFileEntity(
                        projectId = projectId,
                        path = "README.md",
                        language = "markdown",
                        content = "# ${name.trim()}\n\nCreated inside SONIC AI Coding Engine.\n"
                    )
                )
            }
        }
        return projectId
    }

    suspend fun deleteProject(projectId: Long) {
        dao.deleteFilesForProject(projectId)
        dao.deleteProject(projectId)
    }

    suspend fun createOrReplaceFile(projectId: Long, path: String, language: String, content: String): Long {
        return dao.upsertCodeFile(
            CodeFileEntity(
                projectId = projectId,
                path = path.trim(),
                language = language,
                content = content
            )
        )
    }

    suspend fun updateFileContent(fileId: Long, content: String) {
        dao.updateFileContent(fileId, content)
    }

    suspend fun deleteCodeFile(fileId: Long) {
        dao.deleteCodeFile(fileId)
    }

    suspend fun logAction(command: String, result: String, success: Boolean) {
        dao.insertActionLog(
            ActionLogEntity(
                command = command,
                resultSummary = result,
                success = success
            )
        )
    }

    suspend fun clearActionLogs() = dao.clearActionLogs()
}
