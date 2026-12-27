package com.tradietakeoff.ui.planviewer

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import com.tradietakeoff.R
import com.tradietakeoff.data.ProjectFileEntity
import com.tradietakeoff.data.TakeoffRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class LoadedPlanPage(
    val bitmap: Bitmap,
    val totalPages: Int
)

object PlanBitmapLoader {

    suspend fun loadPage(
        context: Context,
        file: ProjectFileEntity,
        pageNumber: Int
    ): LoadedPlanPage? = withContext(Dispatchers.IO) {
        runCatching {
            when {
                file.localPath == TakeoffRepository.SAMPLE_DRAWABLE_KEY -> {
                    val bmp = BitmapFactory.decodeResource(
                        context.resources,
                        R.drawable.img_sample_plumbing_plan
                    ) ?: return@runCatching null
                    LoadedPlanPage(bitmap = bmp, totalPages = 1)
                }

                file.contentType == "application/pdf" -> {
                    val target = if (file.localPath.startsWith(ASSET_PREFIX)) {
                        ensureAssetPdfExtracted(context, file) ?: return@runCatching null
                    } else {
                        File(file.localPath)
                    }
                    if (!target.exists()) return@runCatching null
                    ParcelFileDescriptor.open(target, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                        PdfRenderer(fd).use { renderer ->
                            val count = renderer.pageCount.coerceAtLeast(1)
                            val safeIndex = (pageNumber - 1).coerceIn(0, count - 1)
                            renderer.openPage(safeIndex).use { page ->
                                val targetWidth = 1800
                                val scale = targetWidth.toFloat() / page.width.coerceAtLeast(1)
                                val width = targetWidth
                                val height = (page.height * scale).toInt().coerceAtLeast(1)
                                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                                bitmap.eraseColor(Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                LoadedPlanPage(bitmap = bitmap, totalPages = count)
                            }
                        }
                    }
                }

                else -> {
                    val target = File(file.localPath)
                    if (!target.exists()) return@runCatching null
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(target.absolutePath, opts)
                    val maxDim = maxOf(opts.outWidth, opts.outHeight)
                    var sampleSize = 1
                    while (maxDim / sampleSize > 2200) {
                        sampleSize *= 2
                    }
                    val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                    val bmp = BitmapFactory.decodeFile(target.absolutePath, decodeOpts)
                        ?: return@runCatching null
                    LoadedPlanPage(bitmap = bmp, totalPages = 1)
                }
            }
        }.getOrNull()
    }

    private const val ASSET_PREFIX = "asset://"
    private val extractLock = Any()

    private fun ensureAssetPdfExtracted(context: Context, file: ProjectFileEntity): File? {
        val assetPath = file.localPath.removePrefix(ASSET_PREFIX).trimStart('/')
        val plansDir = File(context.filesDir, "plans").apply { mkdirs() }
        val dest = File(plansDir, "${file.id}.pdf")
        if (dest.exists() && dest.length() > 0L) return dest

        synchronized(extractLock) {
            if (dest.exists() && dest.length() > 0L) return dest
            val tmp = File(plansDir, "${file.id}.pdf.tmp")
            return runCatching {
                context.assets.open(assetPath).use { input ->
                    tmp.outputStream().use { output ->
                        input.copyTo(output)
                    }
                }
                if (tmp.exists() && tmp.length() > 0L) {
                    if (dest.exists()) dest.delete()
                    tmp.renameTo(dest)
                    dest
                } else {
                    tmp.delete()
                    null
                }
            }.onFailure {
                tmp.delete()
            }.getOrNull()
        }
    }
}
