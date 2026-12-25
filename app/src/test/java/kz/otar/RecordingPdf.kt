package kz.otar

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import java.io.OutputStream

// Robolectric не рисует PDF. Вместо страницы запоминаем по порядку тексты, которые на ней пишут.
@Implements(PdfDocument::class)
class RecordingPdf {
    @Implementation
    fun startPage(pageInfo: PdfDocument.PageInfo): PdfDocument.Page =
        PdfDocument.Page::class.java
            .getDeclaredConstructor(Canvas::class.java, PdfDocument.PageInfo::class.java)
            .apply { isAccessible = true }
            .newInstance(TextCanvas(), pageInfo)

    @Implementation
    fun finishPage(page: PdfDocument.Page) {}

    @Implementation
    fun writeTo(out: OutputStream) {}

    @Implementation
    fun close() {}

    private class TextCanvas : Canvas() {
        override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
            texts += text
        }

        override fun drawLine(startX: Float, startY: Float, stopX: Float, stopY: Float, paint: Paint) {}
    }

    companion object {
        val texts = mutableListOf<String>()
    }
}
