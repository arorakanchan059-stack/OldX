package com.example.ai

import android.graphics.Bitmap
import com.example.data.AdCategory
import com.example.data.AdCondition
import com.example.data.AiAbuseCheckResult
import com.example.data.AiListingSuggestion
import com.example.data.AiPhotoFeedback
import com.example.data.ChatMessage
import com.example.data.InrFormatter
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class OldXAiService {

    companion object {
        private const val PRIMARY_MODEL = "gemini-4-hydrogen"
        private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val MAX_OUTPUT_TOKENS = 4096
    }

    private val listingSchema by lazy {
        Schema.obj(
            mapOf(
                "title" to Schema.string("Short, clear classifieds listing title (5-80 characters)"),
                "description" to Schema.string("Honest, detailed second-hand item description (40-400 characters) suitable for Indian buyers"),
                "suggestedPriceInr" to Schema.integer("Realistic resale asking price in Indian Rupees (INR), positive integer"),
                "category" to Schema.enumeration(AdCategory.entries.map { it.name }, "Best matching marketplace category"),
                "condition" to Schema.enumeration(AdCondition.entries.map { it.name }, "Best matching item condition"),
                "tip" to Schema.string("One concise selling tip to get faster genuine buyers")
            )
        )
    }

    private val photoCoachSchema by lazy {
        Schema.obj(
            mapOf(
                "scoreOutOf10" to Schema.integer("Photo clarity and buyer-appeal score from 1 to 10"),
                "verdict" to Schema.string("Short 2-5 word summary such as 'Great Listing Photo' or 'Improve Lighting'"),
                "lightingTip" to Schema.string("One specific lighting suggestion"),
                "framingTip" to Schema.string("One specific angle, background, or framing suggestion"),
                "detectedItem" to Schema.string("Brief name of the main item seen in the photo")
            )
        )
    }

    private val chatRepliesSchema by lazy {
        Schema.obj(
            mapOf(
                "replies" to Schema.array(
                    Schema.string("Concise, polite, natural Indian second-hand marketplace reply under 90 characters")
                )
            )
        )
    }

    private val abuseCheckSchema by lazy {
        Schema.obj(
            mapOf(
                "isAbusive" to Schema.boolean("True if the text contains abusive language, profanity, slurs, harassment, threats, hate speech, or intimidation in English, Hindi, or any Indian language"),
                "reason" to Schema.string("Short explanation if abusive, or empty string if clean")
            )
        )
    }

    private val listingPrimaryModel: GenerativeModel by lazy {
        buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, listingSchema)
    }

    private val listingFallbackModel: GenerativeModel by lazy {
        buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, listingSchema)
    }

    private val photoPrimaryModel: GenerativeModel by lazy {
        buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, photoCoachSchema)
    }

    private val photoFallbackModel: GenerativeModel by lazy {
        buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, photoCoachSchema)
    }

    private val chatPrimaryModel: GenerativeModel by lazy {
        buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, chatRepliesSchema)
    }

    private val chatFallbackModel: GenerativeModel by lazy {
        buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, chatRepliesSchema)
    }

    private val abusePrimaryModel: GenerativeModel by lazy {
        buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, abuseCheckSchema)
    }

    private val abuseFallbackModel: GenerativeModel by lazy {
        buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, abuseCheckSchema)
    }

    private fun buildJsonModel(
        modelName: String,
        thinkingLevel: ThinkingLevel,
        schema: Schema
    ): GenerativeModel {
        return Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.5f
                maxOutputTokens = MAX_OUTPUT_TOKENS
                responseMimeType = "application/json"
                responseSchema = schema
                thinkingConfig = thinkingConfig {
                    this.thinkingLevel = thinkingLevel
                }
            }
        )
    }

    suspend fun generateAdListing(
        briefNotes: String,
        city: String,
        photo: Bitmap?
    ): AiListingSuggestion {
        val cleanNotes = briefNotes.trim().ifBlank { "Second-hand item shown in the attached photo" }
        val input = content {
            if (photo != null) {
                image(photo)
            }
            text(
                """
                You are an expert listing assistant for OldX, an Indian local second-hand marketplace.
                Draft an attractive, honest classifieds listing based on the seller's notes${if (photo != null) " and attached item photo" else ""}.
                Seller city: $city, India.
                Seller notes: $cleanNotes

                Rules:
                - Title: 5 to 80 characters, clear brand/model/key spec.
                - Description: 60 to 450 characters, transparent about used condition, accessories, and local pickup in $city.
                - suggestedPriceInr: realistic Indian used-market asking price in INR (integer >= 100).
                - Choose exact enum values for category and condition.
                - tip: 1 practical sentence to help sell faster and safely.
                """.trimIndent()
            )
        }

        val rawJson = streamWithFailover(listingPrimaryModel, listingFallbackModel, input)
        val obj = JSONObject(rawJson)
        val title = obj.optString("title", "").trim().take(100)
        val description = obj.optString("description", "").trim().take(1500)
        val suggestedPrice = obj.optLong("suggestedPriceInr", 1500L).coerceIn(50L, 100_000_000L)
        val category = AdCategory.fromRaw(obj.optString("category", AdCategory.ELECTRONICS.name))
        val condition = AdCondition.fromRaw(obj.optString("condition", AdCondition.GENTLY_USED.name))
        val tip = obj.optString("tip", "Add clear photos from multiple angles and mention original bill/accessories.").trim()

        if (title.length < 3 || description.length < 10) {
            throw IllegalStateException("AI returned an incomplete listing draft. Please add a few more item details and try again.")
        }

        return AiListingSuggestion(
            title = title,
            description = description,
            suggestedPriceInr = suggestedPrice,
            category = category,
            condition = condition,
            tip = tip
        )
    }

    suspend fun analyzePhotoQuality(photo: Bitmap): AiPhotoFeedback {
        val input = content {
            image(photo)
            text(
                """
                You are a product photography coach for OldX, an Indian second-hand marketplace.
                Evaluate this item photo for a classifieds listing.
                Provide:
                - scoreOutOf10 (integer 1 to 10)
                - verdict (short 2-5 words, e.g. 'Crisp Listing Photo' or 'Needs Better Lighting')
                - lightingTip (1 clear sentence on lighting/glare/shadows)
                - framingTip (1 clear sentence on background/angle/focus)
                - detectedItem (short name of the item visible in the photo)
                """.trimIndent()
            )
        }

        val rawJson = streamWithFailover(photoPrimaryModel, photoFallbackModel, input)
        val obj = JSONObject(rawJson)
        return AiPhotoFeedback(
            scoreOutOf10 = obj.optInt("scoreOutOf10", 7).coerceIn(1, 10),
            verdict = obj.optString("verdict", "Good Listing Photo").trim().ifBlank { "Good Listing Photo" },
            lightingTip = obj.optString("lightingTip", "Natural daylight near a window makes item details clearer.").trim(),
            framingTip = obj.optString("framingTip", "Center the item against a clean, uncluttered background.").trim(),
            detectedItem = obj.optString("detectedItem", "Second-hand item").trim()
        )
    }

    suspend fun suggestChatReplies(
        adTitle: String,
        adPriceInr: Long,
        adCity: String,
        isBuyer: Boolean,
        recentMessages: List<ChatMessage>,
        currentUserId: String
    ): List<String> {
        val roleLabel = if (isBuyer) "Buyer" else "Verified Seller"
        val transcript = recentMessages.takeLast(6).joinToString("\n") { msg ->
            val speaker = if (msg.senderId == currentUserId) "Me ($roleLabel)" else "Other party"
            val offerPart = msg.offerAmountInr?.let { " [Offer: ${InrFormatter.format(it)}]" } ?: ""
            "$speaker: ${msg.text}$offerPart"
        }.ifBlank { "No messages yet." }

        val input = content {
            text(
                """
                You are helping a $roleLabel write a quick, polite reply on OldX (an Indian local second-hand marketplace).
                Listing: "$adTitle"
                Asking price: ${InrFormatter.format(adPriceInr)}
                Location: $adCity
                Recent conversation:
                $transcript

                Generate exactly 3 distinct, natural, helpful reply suggestions for Me ($roleLabel).
                Keep each reply concise (under 85 characters), polite, and relevant to buying/selling safely in person (no advance UPI payment scams).
                """.trimIndent()
            )
        }

        val rawJson = streamWithFailover(chatPrimaryModel, chatFallbackModel, input)
        val obj = JSONObject(rawJson)
        val array = obj.optJSONArray("replies")
        val parsed = buildList {
            if (array != null) {
                for (i in 0 until array.length()) {
                    val text = array.optString(i, "").trim()
                    if (text.isNotBlank()) add(text.take(140))
                }
            }
        }.distinct().take(3)

        if (parsed.isEmpty()) {
            throw IllegalStateException("Could not generate reply suggestions right now.")
        }
        return parsed
    }

    suspend fun detectAbusiveLanguage(text: String): AiAbuseCheckResult {
        if (text.trim().length < 3) return AiAbuseCheckResult(isAbusive = false, reason = "")
        val input = content {
            text(
                """
                You are a safety moderator for OldX, an Indian local second-hand marketplace.
                Determine if the following user text contains abusive language, profanity, slurs, harassment, threats, sexual harassment, or intimidation (in English, Hindi, Hinglish, or any Indian regional language).
                Normal price negotiation or polite disagreement is NOT abusive.
                Text: "$text"
                """.trimIndent()
            )
        }
        val rawJson = streamWithFailover(abusePrimaryModel, abuseFallbackModel, input)
        val obj = JSONObject(rawJson)
        return AiAbuseCheckResult(
            isAbusive = obj.optBoolean("isAbusive", false),
            reason = obj.optString("reason", "").trim().take(240)
        )
    }

    private suspend fun streamWithFailover(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        input: Content
    ): String {
        return try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                collectStreamText(primary, input)
            }
        } catch (timeout: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectStreamText(fallback, input)
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (error: Throwable) {
            if (!isTransientFailure(error)) throw error
            currentCoroutineContext().ensureActive()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                collectStreamText(fallback, input)
            }
        }
    }

    private suspend fun collectStreamText(model: GenerativeModel, input: Content): String {
        val sb = StringBuilder()
        model.generateContentStream(input).collect { chunk ->
            chunk.text?.let(sb::append)
        }
        val result = sb.toString().trim()
        if (result.isBlank()) {
            throw IllegalStateException("AI returned an empty response.")
        }
        return result
    }

    private fun isTransientFailure(error: Throwable): Boolean {
        if (error is TimeoutCancellationException ||
            error is RequestTimeoutException ||
            error is QuotaExceededException
        ) {
            return true
        }
        val msg = error.message?.lowercase() ?: ""
        if (msg.contains("app check") ||
            msg.contains("400") ||
            msg.contains("401") ||
            msg.contains("403") ||
            msg.contains("permission") ||
            msg.contains("invalid argument")
        ) {
            return false
        }
        if (error is ServerException) {
            return msg.contains("429") ||
                msg.contains("503") ||
                msg.contains("504") ||
                msg.contains("overload") ||
                msg.contains("unavailable") ||
                msg.contains("resource exhausted")
        }
        return false
    }
}
