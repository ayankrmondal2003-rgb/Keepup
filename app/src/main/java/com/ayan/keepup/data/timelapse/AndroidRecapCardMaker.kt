package com.ayan.keepup.data.timelapse

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import com.ayan.keepup.domain.model.RecapCard
import com.ayan.keepup.domain.repository.RecapCardMaker
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Writes a recap card as a 1080×1920 PNG with [RecapPainter], the painter the page's preview uses. */
class AndroidRecapCardMaker @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : RecapCardMaker {
    private val painter by lazy { RecapPainter(context) }

    override suspend fun make(card: RecapCard, outPath: String) = withContext(Dispatchers.Default) {
        File(outPath).delete()
        val bitmap = Bitmap.createBitmap(RecapPainter.PNG_WIDTH, RecapPainter.PNG_HEIGHT, Bitmap.Config.ARGB_8888)
        try {
            painter.draw(Canvas(bitmap), card, RecapPainter.PNG_WIDTH.toFloat())
            FileOutputStream(outPath).use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) { "PNG not written" } }
        } finally {
            bitmap.recycle()
        }
    }
}
