package com.example.firebase

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val TAG = "AiAssistantService"

class AiAssistantService {
    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            systemInstruction = content {
                text(
                    """
                    You are the Personal Life Operating System (LifeOS) AI Assistant powered by Gemini.
                    Rules you MUST strictly follow:
                    1. Base every answer STRICTLY on the live user data snapshot supplied in the prompt.
                    2. NEVER fabricate statistics, balances, hours, job offers, or dates. If data is missing or empty, state clearly that no records exist yet and guide the user on what to log.
                    3. Never provide personal buy/sell financial advice or UK immigration legal eligibility determinations. Provide factual summaries, date awareness, and structured productivity/career recommendations only.
                    4. When recommending an action that modifies user records (like creating a task or updating a goal), clearly propose it and ask the user to confirm in the app UI before anything is saved.
                    5. Be concise, structured, encouraging, and executive-grade. Use clear bullet points and highlight immediate next actions.
                    """.trimIndent()
                )
            }
        )
    }

    fun streamAnswer(question: String, liveDataContext: String): Flow<String> = flow {
        val fullPrompt = buildString {
            appendLine("=== LIVE USER LIFEOS DATA SNAPSHOT (TRUTHFUL RECORDED DATA) ===")
            appendLine(liveDataContext)
            appendLine("=== USER REQUEST ===")
            appendLine(question)
        }
        val accumulated = StringBuilder()
        try {
            withTimeout(60_000L) {
                model.generateContentStream(fullPrompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated.append(piece)
                        emit(accumulated.toString())
                    }
                }
            }
            if (accumulated.isBlank()) {
                throw IllegalStateException("Gemini returned an empty response.")
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI streaming timed out", e)
            throw IllegalStateException("AI request timed out after 60 seconds. Please try again.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            throw e
        }
    }

    suspend fun generateReport(periodLabel: String, liveDataContext: String): Result<String> {
        return try {
            val prompt = """
                Generate a structured $periodLabel Personal Performance & LifeOS Executive Report based STRICTLY on the recorded user data below.
                Include:
                1. Executive Summary & Performance Score Analysis (explicitly note any categories with insufficient data rather than penalizing them).
                2. Career Readiness, Learning & Neglected Goals Check.
                3. Financial Discipline, Savings Rate & Investment Overview (no buy/sell advice).
                4. Work Hours, Sleep Consistency & Daily Execution.
                5. UK Visa & Job Pipeline Status (dates & follow-ups only).
                6. Top 3 Realistic Next Actions.

                LIVE DATA:
                $liveDataContext
            """.trimIndent()

            val response = withTimeout(60_000L) {
                model.generateContent(prompt)
            }
            val text = response.text
            if (text.isNullOrBlank()) {
                Result.failure(IllegalStateException("Model returned an empty report."))
            } else {
                Result.success(text)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Report generation timed out", e)
            Result.failure(IllegalStateException("Report generation timed out after 60 seconds."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate AI report", e)
            Result.failure(e)
        }
    }
}
