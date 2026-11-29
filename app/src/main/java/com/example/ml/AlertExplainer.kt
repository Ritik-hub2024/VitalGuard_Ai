package com.example.ml

import android.util.Log
import com.example.model.ClinicalAlert
import com.google.firebase.Firebase
import com.google.firebase.ai.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import java.util.Locale

object AlertExplainer {
  private const val TAG = "AlertExplainer"

  private val model by lazy {
    Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
  }

  suspend fun explainAlert(alert: ClinicalAlert): String {
    return try {
      withTimeout(45_000L) {
        val prompt = """
          You are an expert clinical AI decision-support assistant. Analyze the following physiological alert details and write a clear, 3-sentence professional clinical summary explaining the medical reasoning and contributing risk factors.

          Patient: ${alert.patientName}
          Risk Category: ${alert.riskCategory} (Probability: ${String.format(Locale.US, "%.1f", alert.riskProbability * 100)}%)
          Episode Number: ${alert.episodeNumber} (Occurrence count: ${alert.occurrenceCount})
          Abnormal Flags Count: ${alert.abnormalFlags}
          Contributing Physiological Signals: ${alert.contributingSignals.joinToString(", ")}

          Provide a concise clinical explanation suitable for attending physicians and nurses.
        """.trimIndent()

        val response = model.generateContent(prompt)
        response.text?.takeIf { it.isNotBlank() }
          ?: "Clinical reasoning summary unavailable from AI model."
      }
    } catch (e: TimeoutCancellationException) {
      Log.e(TAG, "AI explanation generation timed out", e)
      "Explanation generation timed out after 45 seconds."
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Failed to generate AI clinical explanation", e)
      "AI explanation currently unavailable (${e.localizedMessage ?: "Network error"})."
    }
  }
}
