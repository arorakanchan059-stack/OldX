package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class IndianCity(
    val name: String,
    val state: String,
    val latitude: Double,
    val longitude: Double
)

object IndiaLocationCatalog {
    val cities: List<IndianCity> = listOf(
        // Andhra Pradesh
        IndianCity("Visakhapatnam", "Andhra Pradesh", 17.6868, 83.2185),
        IndianCity("Vijayawada", "Andhra Pradesh", 16.5062, 80.6480),
        IndianCity("Guntur", "Andhra Pradesh", 16.3067, 80.4365),
        IndianCity("Tirupati", "Andhra Pradesh", 13.6288, 79.4192),
        IndianCity("Kakinada", "Andhra Pradesh", 16.9891, 82.2475),
        // Arunachal Pradesh
        IndianCity("Itanagar", "Arunachal Pradesh", 27.0844, 93.6053),
        IndianCity("Naharlagun", "Arunachal Pradesh", 27.1045, 93.6952),
        // Assam
        IndianCity("Guwahati", "Assam", 26.1445, 91.7362),
        IndianCity("Silchar", "Assam", 24.8333, 92.7789),
        IndianCity("Dibrugarh", "Assam", 27.4728, 94.9120),
        IndianCity("Jorhat", "Assam", 26.7509, 94.2037),
        // Bihar
        IndianCity("Patna", "Bihar", 25.5941, 85.1376),
        IndianCity("Gaya", "Bihar", 24.7914, 85.0002),
        IndianCity("Muzaffarpur", "Bihar", 26.1197, 85.3910),
        IndianCity("Bhagalpur", "Bihar", 25.2425, 86.9842),
        // Chandigarh
        IndianCity("Chandigarh", "Chandigarh", 30.7333, 76.7794),
        // Chhattisgarh
        IndianCity("Raipur", "Chhattisgarh", 21.2514, 81.6296),
        IndianCity("Bilaspur", "Chhattisgarh", 22.0797, 82.1409),
        IndianCity("Bhilai", "Chhattisgarh", 21.1938, 81.3509),
        // Dadra and Nagar Haveli and Daman and Diu
        IndianCity("Silvassa", "Dadra & Nagar Haveli and Daman & Diu", 20.2766, 73.0083),
        IndianCity("Daman", "Dadra & Nagar Haveli and Daman & Diu", 20.3974, 72.8328),
        // Delhi
        IndianCity("New Delhi", "Delhi", 28.6139, 77.2090),
        IndianCity("Delhi NCR", "Delhi", 28.6139, 77.2090),
        IndianCity("Dwarka", "Delhi", 28.5921, 77.0460),
        IndianCity("Rohini", "Delhi", 28.7495, 77.0565),
        // Goa
        IndianCity("Panaji", "Goa", 15.4909, 73.8278),
        IndianCity("Margao", "Goa", 15.2832, 73.9862),
        IndianCity("Vasco da Gama", "Goa", 15.3982, 73.8113),
        // Gujarat
        IndianCity("Ahmedabad", "Gujarat", 23.0225, 72.5714),
        IndianCity("Surat", "Gujarat", 21.1702, 72.8311),
        IndianCity("Vadodara", "Gujarat", 22.3072, 73.1812),
        IndianCity("Rajkot", "Gujarat", 22.3039, 70.8022),
        IndianCity("Gandhinagar", "Gujarat", 23.2156, 72.6369),
        // Haryana
        IndianCity("Gurugram", "Haryana", 28.4595, 77.0266),
        IndianCity("Faridabad", "Haryana", 28.4089, 77.3178),
        IndianCity("Panipat", "Haryana", 29.3909, 76.9635),
        IndianCity("Ambala", "Haryana", 30.3782, 76.7767),
        IndianCity("Karnal", "Haryana", 29.6857, 76.9905),
        // Himachal Pradesh
        IndianCity("Shimla", "Himachal Pradesh", 31.1048, 77.1734),
        IndianCity("Dharamshala", "Himachal Pradesh", 32.2190, 76.3234),
        IndianCity("Solan", "Himachal Pradesh", 30.9045, 77.0967),
        IndianCity("Mandi", "Himachal Pradesh", 31.7087, 76.9320),
        // Jammu & Kashmir
        IndianCity("Srinagar", "Jammu & Kashmir", 34.0837, 74.7973),
        IndianCity("Jammu", "Jammu & Kashmir", 32.7266, 74.8570),
        // Jharkhand
        IndianCity("Ranchi", "Jharkhand", 23.3441, 85.3096),
        IndianCity("Jamshedpur", "Jharkhand", 22.8046, 86.2029),
        IndianCity("Dhanbad", "Jharkhand", 23.7957, 86.4304),
        IndianCity("Bokaro", "Jharkhand", 23.6693, 86.1511),
        // Karnataka
        IndianCity("Bengaluru", "Karnataka", 12.9716, 77.5946),
        IndianCity("Mysuru", "Karnataka", 12.2958, 76.6394),
        IndianCity("Mangaluru", "Karnataka", 12.9141, 74.8560),
        IndianCity("Hubballi", "Karnataka", 15.3647, 75.1240),
        IndianCity("Belagavi", "Karnataka", 15.8497, 74.4977),
        // Kerala
        IndianCity("Kochi", "Kerala", 9.9312, 76.2673),
        IndianCity("Thiruvananthapuram", "Kerala", 8.5241, 76.9366),
        IndianCity("Kozhikode", "Kerala", 11.2588, 75.7804),
        IndianCity("Thrissur", "Kerala", 10.5276, 76.2144),
        // Ladakh
        IndianCity("Leh", "Ladakh", 34.1526, 77.5771),
        IndianCity("Kargil", "Ladakh", 34.5539, 76.1349),
        // Lakshadweep
        IndianCity("Kavaratti", "Lakshadweep", 10.5667, 72.6417),
        // Madhya Pradesh
        IndianCity("Indore", "Madhya Pradesh", 22.7196, 75.8577),
        IndianCity("Bhopal", "Madhya Pradesh", 23.2599, 77.4126),
        IndianCity("Gwalior", "Madhya Pradesh", 26.2183, 78.1828),
        IndianCity("Jabalpur", "Madhya Pradesh", 23.1815, 79.9864),
        IndianCity("Ujjain", "Madhya Pradesh", 23.1765, 75.7885),
        // Maharashtra
        IndianCity("Mumbai", "Maharashtra", 19.0760, 72.8777),
        IndianCity("Pune", "Maharashtra", 18.5204, 73.8567),
        IndianCity("Nagpur", "Maharashtra", 21.1458, 79.0882),
        IndianCity("Nashik", "Maharashtra", 19.9975, 73.7898),
        IndianCity("Thane", "Maharashtra", 19.2183, 72.9781),
        IndianCity("Navi Mumbai", "Maharashtra", 19.0330, 73.0297),
        IndianCity("Chhatrapati Sambhajinagar", "Maharashtra", 19.8762, 75.3433),
        // Manipur
        IndianCity("Imphal", "Manipur", 24.8170, 93.9368),
        // Meghalaya
        IndianCity("Shillong", "Meghalaya", 25.5788, 91.8933),
        // Mizoram
        IndianCity("Aizawl", "Mizoram", 23.7271, 92.7176),
        // Nagaland
        IndianCity("Kohima", "Nagaland", 25.6751, 94.1086),
        IndianCity("Dimapur", "Nagaland", 25.9091, 93.7266),
        // Odisha
        IndianCity("Bhubaneswar", "Odisha", 20.2961, 85.8245),
        IndianCity("Cuttack", "Odisha", 20.4625, 85.8830),
        IndianCity("Rourkela", "Odisha", 22.2604, 84.8536),
        IndianCity("Puri", "Odisha", 19.8135, 85.8312),
        // Puducherry
        IndianCity("Puducherry", "Puducherry", 11.9416, 79.8083),
        // Punjab
        IndianCity("Ludhiana", "Punjab", 30.9010, 75.8573),
        IndianCity("Amritsar", "Punjab", 31.6340, 74.8723),
        IndianCity("Jalandhar", "Punjab", 31.3260, 75.5762),
        IndianCity("Mohali", "Punjab", 30.7046, 76.7179),
        IndianCity("Patiala", "Punjab", 30.3398, 76.3869),
        // Rajasthan
        IndianCity("Jaipur", "Rajasthan", 26.9124, 75.7873),
        IndianCity("Jodhpur", "Rajasthan", 26.2389, 73.0243),
        IndianCity("Udaipur", "Rajasthan", 24.5854, 73.7125),
        IndianCity("Kota", "Rajasthan", 25.2138, 75.8648),
        IndianCity("Ajmer", "Rajasthan", 26.4499, 74.6399),
        // Sikkim
        IndianCity("Gangtok", "Sikkim", 27.3389, 88.6065),
        // Tamil Nadu
        IndianCity("Chennai", "Tamil Nadu", 13.0827, 80.2707),
        IndianCity("Coimbatore", "Tamil Nadu", 11.0168, 76.9558),
        IndianCity("Madurai", "Tamil Nadu", 9.9252, 78.1198),
        IndianCity("Tiruchirappalli", "Tamil Nadu", 10.7905, 78.7047),
        IndianCity("Salem", "Tamil Nadu", 11.6643, 78.1460),
        // Telangana
        IndianCity("Hyderabad", "Telangana", 17.3850, 78.4867),
        IndianCity("Warangal", "Telangana", 17.9689, 79.5941),
        IndianCity("Nizamabad", "Telangana", 18.6725, 78.0941),
        IndianCity("Karimnagar", "Telangana", 18.4386, 79.1288),
        // Tripura
        IndianCity("Agartala", "Tripura", 23.8315, 91.2868),
        // Uttar Pradesh
        IndianCity("Lucknow", "Uttar Pradesh", 26.8467, 80.9462),
        IndianCity("Noida", "Uttar Pradesh", 28.5355, 77.3910),
        IndianCity("Ghaziabad", "Uttar Pradesh", 28.6692, 77.4538),
        IndianCity("Kanpur", "Uttar Pradesh", 26.4499, 80.3319),
        IndianCity("Varanasi", "Uttar Pradesh", 25.3176, 82.9739),
        IndianCity("Agra", "Uttar Pradesh", 27.1767, 78.0081),
        IndianCity("Prayagraj", "Uttar Pradesh", 25.4358, 81.8463),
        IndianCity("Meerut", "Uttar Pradesh", 28.9845, 77.7064),
        // Uttarakhand
        IndianCity("Dehradun", "Uttarakhand", 30.3165, 78.0322),
        IndianCity("Haridwar", "Uttarakhand", 29.9457, 78.1642),
        IndianCity("Haldwani", "Uttarakhand", 29.2183, 79.5130),
        IndianCity("Rishikesh", "Uttarakhand", 30.0869, 78.2676),
        // West Bengal
        IndianCity("Kolkata", "West Bengal", 22.5726, 88.3639),
        IndianCity("Siliguri", "West Bengal", 26.7271, 88.3953),
        IndianCity("Durgapur", "West Bengal", 23.5204, 87.3119),
        IndianCity("Asansol", "West Bengal", 23.6739, 86.9524),
        IndianCity("Howrah", "West Bengal", 22.5958, 88.2636),
        // Andaman & Nicobar Islands
        IndianCity("Port Blair", "Andaman & Nicobar Islands", 11.6234, 92.7265)
    )

    val states: List<String> = cities.map { it.state }.distinct().sorted()

    private val citiesByStateMap: Map<String, List<IndianCity>> =
        cities.groupBy { it.state }.mapValues { (_, list) -> list.sortedBy { it.name } }

    fun citiesForState(state: String): List<IndianCity> =
        citiesByStateMap[normalizeStateName(state)] ?: emptyList()

    fun findByName(name: String): IndianCity? =
        cities.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }

    fun findStateForCity(cityName: String): String? =
        findByName(cityName)?.state

    fun normalizeStateName(rawState: String): String {
        val clean = rawState.trim()
        if (clean.isBlank()) return "Karnataka"
        val exact = states.firstOrNull { it.equals(clean, ignoreCase = true) }
        if (exact != null) return exact
        return when {
            clean.contains("Delhi", ignoreCase = true) -> "Delhi"
            clean.contains("Orissa", ignoreCase = true) -> "Odisha"
            clean.contains("Pondicherry", ignoreCase = true) -> "Puducherry"
            clean.contains("Jammu", ignoreCase = true) -> "Jammu & Kashmir"
            clean.contains("Andaman", ignoreCase = true) -> "Andaman & Nicobar Islands"
            clean.contains("Dadra", ignoreCase = true) || clean.contains("Daman", ignoreCase = true) ->
                "Dadra & Nagar Haveli and Daman & Diu"
            clean.contains("Uttaranchal", ignoreCase = true) -> "Uttarakhand"
            else -> states.firstOrNull { it.contains(clean, ignoreCase = true) || clean.contains(it, ignoreCase = true) }
                ?: clean
        }
    }

    fun haversineDistanceKm(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val earthRadiusKm = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return earthRadiusKm * c
    }

    fun formatDistance(distanceKm: Double): String {
        return when {
            distanceKm < 1.0 -> "< 1 km"
            distanceKm < 10.0 -> String.format(Locale.US, "%.1f km", distanceKm)
            else -> "${distanceKm.roundToInt()} km"
        }
    }
}

object InrFormatter {
    /** Formats numbers using the Indian numbering system: e.g. 125000 -> ₹1,25,000 */
    fun format(amount: Long): String {
        val raw = amount.coerceAtLeast(0L).toString()
        if (raw.length <= 3) return "₹$raw"
        val lastThree = raw.takeLast(3)
        val remaining = raw.dropLast(3)
        val grouped = remaining.reversed().chunked(2).joinToString(",").reversed()
        return "₹$grouped,$lastThree"
    }

    fun formatRelativeDate(date: Date?): String {
        if (date == null) return "Just now"
        val diffMs = (System.currentTimeMillis() - date.time).coerceAtLeast(0L)
        val mins = diffMs / 60_000L
        val hours = mins / 60L
        val days = hours / 24L
        return when {
            mins < 1L -> "Just now"
            mins < 60L -> "${mins}m ago"
            hours < 24L -> "${hours}h ago"
            days < 7L -> "${days}d ago"
            else -> SimpleDateFormat("dd MMM", Locale.US).format(date)
        }
    }
}

object AadhaarValidator {
    fun sanitizeDigits(input: String): String = input.filter { it.isDigit() }.take(12)

    fun isValidFormat(rawDigits: String): Boolean {
        val digits = sanitizeDigits(rawDigits)
        if (digits.length != 12) return false
        if (digits[0] == '0' || digits[0] == '1') return false
        if (digits.toSet().size == 1) return false
        return true
    }

    fun formatDisplayGroups(rawDigits: String): String {
        val digits = sanitizeDigits(rawDigits)
        return digits.chunked(4).joinToString(" ")
    }

    /** Computes a one-way salted SHA-256 hex digest (64 chars) so raw Aadhaar is never stored. */
    fun computeSaltedSha256(rawDigits: String, userId: String): String {
        val digits = sanitizeDigits(rawDigits)
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("OLDX_UIDAI_KYC_V1:$userId:$digits".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}

object ImageUtils {
    private const val MAX_DIMENSION = 480
    private const val MAX_BASE64_LENGTH = 145_000

    fun createCameraPhotoUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
        val photoFile = File(dir, "oldx_capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile
        )
    }

    fun compressUriToBase64(context: Context, uri: Uri): String? {
        return try {
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }
            val srcWidth = boundsOptions.outWidth
            val srcHeight = boundsOptions.outHeight
            if (srcWidth <= 0 || srcHeight <= 0) return null

            var sampleSize = 1
            while (srcWidth / sampleSize > MAX_DIMENSION * 2 || srcHeight / sampleSize > MAX_DIMENSION * 2) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val sampled = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return null

            val rotated = applyExifOrientation(context, uri, sampled)

            val scale = minOf(
                MAX_DIMENSION.toFloat() / rotated.width.toFloat(),
                MAX_DIMENSION.toFloat() / rotated.height.toFloat(),
                1f
            )
            val scaledBitmap = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    rotated,
                    (rotated.width * scale).toInt().coerceAtLeast(1),
                    (rotated.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else {
                rotated
            }

            var quality = 78
            var encoded: String
            do {
                val out = ByteArrayOutputStream()
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                quality -= 12
            } while (encoded.length > MAX_BASE64_LENGTH && quality >= 30)

            if (rotated !== sampled && rotated !== scaledBitmap) rotated.recycle()
            if (scaledBitmap !== sampled) sampled.recycle()
            if (encoded.length <= MAX_BASE64_LENGTH) encoded else null
        } catch (_: Exception) {
            null
        }
    }

    private fun applyExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        return try {
            val orientation = context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL

            val degrees = when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
            if (degrees == 0f) {
                bitmap
            } else {
                val matrix = Matrix().apply { postRotate(degrees) }
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            }
        } catch (_: Exception) {
            bitmap
        }
    }

    private val bitmapCache = LruCache<String, Bitmap>(32)

    fun getCachedBitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return bitmapCache.get(cacheKey(base64))
    }

    fun decodeBase64Bitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        val key = cacheKey(base64)
        bitmapCache.get(key)?.let { return it }
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.also { bmp ->
                bitmapCache.put(key, bmp)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun cacheKey(base64: String): String = "${base64.length}:${base64.hashCode()}"
}
