package dev.auralis.studio.settings

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import dev.auralis.studio.MainActivity
import dev.auralis.studio.R
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

data class AppIconOption(
    val id: String,
    @StringRes val titleRes: Int,
    val defaultName: String,
    @DrawableRes val iconRes: Int,
    val componentName: String,
)

object AppIconManager {
    private const val TAG = "AppIconManager"
    private const val CUSTOM_ICON_PREFIX = "custom_app_icon_"
    private const val LEGACY_CUSTOM_ICON_NAME = "custom_app_icon.png"
    private const val CUSTOM_ICON_MAX_PX = 512

    val availableIcons = listOf(
        AppIconOption(
            id = "default",
            titleRes = R.string.icon_default,
            defaultName = "Lyrune Default",
            iconRes = R.drawable.ic_icon_default,
            componentName = "dev.auralis.studio.MainActivityDefault",
        ),
        AppIconOption(
            id = "azure",
            titleRes = R.string.icon_azure,
            defaultName = "Azure Neon",
            iconRes = R.drawable.ic_icon_azure,
            componentName = "dev.auralis.studio.MainActivityAliasAzure",
        ),
        AppIconOption(
            id = "silver",
            titleRes = R.string.icon_silver,
            defaultName = "Futuristic Silver",
            iconRes = R.drawable.ic_icon_silver,
            componentName = "dev.auralis.studio.MainActivityAliasSilver",
        ),
        AppIconOption(
            id = "orange",
            titleRes = R.string.icon_orange,
            defaultName = "Glowing Orange",
            iconRes = R.drawable.ic_icon_orange,
            componentName = "dev.auralis.studio.MainActivityAliasOrange",
        ),
        AppIconOption(
            id = "golden",
            titleRes = R.string.icon_golden,
            defaultName = "Golden Neon",
            iconRes = R.drawable.ic_icon_golden,
            componentName = "dev.auralis.studio.MainActivityAliasGolden",
        ),
        AppIconOption(
            id = "cyan",
            titleRes = R.string.icon_cyan,
            defaultName = "Neon Cyan",
            iconRes = R.drawable.ic_icon_cyan,
            componentName = "dev.auralis.studio.MainActivityAliasCyan",
        ),
        AppIconOption(
            id = "gradient",
            titleRes = R.string.icon_gradient,
            defaultName = "Neon Gradient",
            iconRes = R.drawable.ic_icon_gradient,
            componentName = "dev.auralis.studio.MainActivityAliasGradient",
        ),
        AppIconOption(
            id = "green",
            titleRes = R.string.icon_green,
            defaultName = "Neon Green",
            iconRes = R.drawable.ic_icon_green,
            componentName = "dev.auralis.studio.MainActivityAliasGreen",
        ),
        AppIconOption(
            id = "pink",
            titleRes = R.string.icon_pink,
            defaultName = "Neon Pink",
            iconRes = R.drawable.ic_icon_pink,
            componentName = "dev.auralis.studio.MainActivityAliasPink",
        ),
        AppIconOption(
            id = "purple",
            titleRes = R.string.icon_purple,
            defaultName = "Neon Purple",
            iconRes = R.drawable.ic_icon_purple,
            componentName = "dev.auralis.studio.MainActivityAliasPurple",
        ),
    )

    fun findById(id: String): AppIconOption =
        availableIcons.firstOrNull { it.id == id } ?: availableIcons.first()

    @Synchronized
    fun setAppIcon(context: Context, targetIconId: String): Boolean {
        val pm = context.packageManager
        val packageName = context.packageName
        val target = availableIcons.firstOrNull { it.id == targetIconId } ?: return false

        return try {
            val targetComponent = ComponentName(packageName, target.componentName)
            val targetState = pm.getComponentEnabledSetting(targetComponent)
            if (targetState != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    targetComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }

            // Disable only aliases that are currently enabled (or default if it's the manifest-enabled default).
            availableIcons.filter { it.id != target.id }.forEach { other ->
                val otherComponent = ComponentName(packageName, other.componentName)
                val state = pm.getComponentEnabledSetting(otherComponent)
                val isCurrentlyActive = state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                    (other.id == "default" && state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
                if (isCurrentlyActive) {
                    pm.setComponentEnabledSetting(
                        otherComponent,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Error switching launcher icon to $targetIconId", e)
            false
        }
    }

    fun getCurrentActiveIconId(context: Context): String {
        val pm = context.packageManager
        val packageName = context.packageName

        for (icon in availableIcons) {
            try {
                val state = pm.getComponentEnabledSetting(ComponentName(packageName, icon.componentName))
                if (state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                    return icon.id
                }
            } catch (_: Exception) {}
        }
        return "default"
    }

    /**
     * Resolves an existing custom icon file from [storedPath] or the legacy file name,
     * returning null if no readable non-empty file exists.
     */
    fun resolveCustomIconFile(context: Context, storedPath: String?): File? {
        if (!storedPath.isNullOrBlank()) {
            val candidate = File(storedPath)
            if (candidate.isFile && candidate.length() > 0L) return candidate
        }
        val legacy = File(context.filesDir, LEGACY_CUSTOM_ICON_NAME)
        if (legacy.isFile && legacy.length() > 0L) return legacy
        return context.filesDir
            .listFiles { file -> file.isFile && file.name.startsWith(CUSTOM_ICON_PREFIX) && file.name.endsWith(".png") && file.length() > 0L }
            ?.maxByOrNull { it.lastModified() }
    }

    /**
     * Safely decodes, downsamples, center-crops to square, and writes the user's selected
     * image URI to a uniquely named PNG file inside [Context.getFilesDir] so Coil and Compose
     * immediately pick up changes without stale cache collisions.
     */
    fun saveCustomIconFromUri(context: Context, uri: Uri): File? {
        val decoded = decodeBoundedBitmap(context, uri, CUSTOM_ICON_MAX_PX) ?: return null
        val squareBitmap = try {
            centerCropAndScaleSquare(decoded, CUSTOM_ICON_MAX_PX)
        } finally {
            // If centerCropAndScaleSquare created a new bitmap, recycle decoded below.
        }
        if (squareBitmap !== decoded) {
            decoded.recycle()
        }

        val timestamp = System.currentTimeMillis()
        val tempFile = File(context.filesDir, "$CUSTOM_ICON_PREFIX$timestamp.tmp")
        val targetFile = File(context.filesDir, "$CUSTOM_ICON_PREFIX$timestamp.png")
        return try {
            FileOutputStream(tempFile).use { out ->
                val ok = squareBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
                if (!ok) {
                    tempFile.delete()
                    return null
                }
            }
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            // Remove older custom icon files after the new one is safely written.
            context.filesDir.listFiles()?.forEach { file ->
                if (file.isFile &&
                    file.absolutePath != targetFile.absolutePath &&
                    (file.name == LEGACY_CUSTOM_ICON_NAME || file.name.startsWith(CUSTOM_ICON_PREFIX))
                ) {
                    file.delete()
                }
            }
            targetFile.takeIf { it.isFile && it.length() > 0L }
        } catch (e: Exception) {
            Log.e(TAG, "Failed saving custom icon from $uri", e)
            tempFile.delete()
            null
        } finally {
            squareBitmap.recycle()
        }
    }

    fun deleteCustomIcons(context: Context) {
        context.filesDir.listFiles()?.forEach { file ->
            if (file.isFile && (file.name == LEGACY_CUSTOM_ICON_NAME || file.name.startsWith(CUSTOM_ICON_PREFIX))) {
                file.delete()
            }
        }
    }

    fun loadCustomIconBitmap(path: String?, maxSizePx: Int = 256): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        if (!file.isFile || file.length() <= 0L) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val sampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxSizePx)
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (e: Exception) {
            Log.w(TAG, "Failed loading custom icon bitmap from $path", e)
            null
        }
    }

    fun renderDrawableToBitmap(context: Context, @DrawableRes drawableRes: Int, sizePx: Int = 192): Bitmap? {
        return try {
            val drawable = AppCompatResources.getDrawable(context, drawableRes) ?: return null
            val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, sizePx, sizePx)
            drawable.draw(canvas)
            bitmap
        } catch (e: Exception) {
            Log.w(TAG, "Failed rendering drawable $drawableRes to bitmap", e)
            null
        }
    }

    fun pinAppShortcut(
        context: Context,
        label: String,
        useCustomIcon: Boolean,
        customIconPath: String?,
        activeAliasId: String,
    ): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) {
            return false
        }
        val cleanLabel = label.trim().ifBlank { context.getString(R.string.app_name) }
        val customBitmap = if (useCustomIcon) loadCustomIconBitmap(customIconPath, 256) else null
        val iconCompat = if (customBitmap != null) {
            IconCompat.createWithAdaptiveBitmap(customBitmap)
        } else {
            val option = findById(activeAliasId)
            IconCompat.createWithResource(context, option.iconRes)
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_MAIN
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val shortcutId = "lyrune_custom_${cleanLabel.hashCode()}_${if (useCustomIcon) "custom" else activeAliasId}"
        val shortcut = ShortcutInfoCompat.Builder(context, shortcutId)
            .setShortLabel(cleanLabel)
            .setLongLabel(cleanLabel)
            .setIcon(iconCompat)
            .setIntent(launchIntent)
            .build()

        return ShortcutManagerCompat.requestPinShortcut(context, shortcut, null)
    }

    internal fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var sample = 1
        if (width <= 0 || height <= 0 || maxDim <= 0) return 1
        while (width / (sample * 2) >= maxDim && height / (sample * 2) >= maxDim) {
            sample *= 2
        }
        return sample
    }

    internal fun centerCropAndScaleSquare(source: Bitmap, targetMaxPx: Int): Bitmap {
        val side = min(source.width, source.height).coerceAtLeast(1)
        val xOffset = ((source.width - side) / 2).coerceAtLeast(0)
        val yOffset = ((source.height - side) / 2).coerceAtLeast(0)
        val cropped = if (source.width == source.height) {
            source
        } else {
            Bitmap.createBitmap(source, xOffset, yOffset, side, side)
        }
        val outSide = side.coerceAtMost(targetMaxPx)
        return if (cropped.width == outSide && cropped.height == outSide) {
            cropped
        } else {
            val scaled = Bitmap.createScaledBitmap(cropped, outSide, outSide, true)
            if (cropped !== source && cropped !== scaled) {
                cropped.recycle()
            }
            scaled
        }
    }

    private fun decodeBoundedBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    if (w > maxDim || h > maxDim) {
                        val scale = maxDim.toFloat() / maxOf(w, h).toFloat()
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1),
                        )
                    }
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
                val opts = BitmapFactory.Options().apply {
                    inSampleSize = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
                }
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, opts)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed decoding image URI: $uri", e)
            null
        }
    }
}
