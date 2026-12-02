package top.netgozar.app.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * نمایش متن حقوقی که مدیر در پنل با HTML ساده می‌نویسد.
 *
 * پشتیبانی: b/strong، i/em، u، h1..h4، p، br، ul/ol/li، blockquote و a.
 * تگ‌های ناشناخته بی‌صدا حذف می‌شوند تا متن خام HTML دیده نشود.
 */
@Composable
fun HtmlText(
    html: String,
    modifier: Modifier = Modifier,
    fontSize: TextUnit = 12.5.sp,
    lineHeight: TextUnit = 21.sp,
    color: Color = NG.Text
) {
    val styled = remember(html, fontSize, color) {
        buildHtml(html, fontSize, color, NG.Cyan)
    }
    Text(
        text = styled,
        modifier = modifier.fillMaxWidth(),
        fontSize = fontSize,
        lineHeight = lineHeight,
        color = color
    )
}

private fun buildHtml(src: String, fontSize: TextUnit, color: Color, accent: Color): AnnotatedString {
    if (!src.contains('<')) return AnnotatedString(src)

    val b = AnnotatedString.Builder()
    val open = ArrayDeque<String>()
    var i = 0
    var emitted = 0
    var afterBlock = true

    fun decode(t: String): String = t
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&apos;", "'")

    fun emit(s: String) {
        if (s.isEmpty()) return
        b.append(s)
        emitted += s.length
        if (s.any { it != '\n' }) afterBlock = false
    }

    fun appendText(raw: String) = emit(decode(raw))

    /** یک خط خالی بین بلوک‌ها؛ اگر همین حالا بلوک تمام شده، کاری نمی‌کند */
    fun blockBreak() {
        if (emitted == 0 || afterBlock) return
        emit("\n\n")
        afterBlock = true
    }

    while (i < src.length) {
        val lt = src.indexOf('<', i)
        if (lt < 0) {
            appendText(src.substring(i))
            break
        }
        if (lt > i) appendText(src.substring(i, lt))

        val gt = src.indexOf('>', lt)
        if (gt < 0) break
        val tag = src.substring(lt + 1, gt).trim()
        i = gt + 1
        if (tag.isEmpty()) continue

        val closing = tag.startsWith("/")
        val selfClose = tag.endsWith("/")
        val name = tag.removePrefix("/").removeSuffix("/").trim()
            .substringBefore(' ')
            .lowercase()

        when (name) {
            "br" -> emit("\n")
            "b", "strong" -> {
                if (closing) popTag(b, open, "b")
                else { b.pushStyle(SpanStyle(fontWeight = FontWeight.Bold)); open.addLast("b") }
            }
            "i", "em" -> {
                if (closing) popTag(b, open, "i")
                else { b.pushStyle(SpanStyle(fontStyle = FontStyle.Italic)); open.addLast("i") }
            }
            "u" -> {
                if (closing) popTag(b, open, "u")
                else {
                    b.pushStyle(SpanStyle(textDecoration = TextDecoration.Underline))
                    open.addLast("u")
                }
            }
            "a" -> {
                if (closing) popTag(b, open, "a")
                else {
                    b.pushStyle(SpanStyle(color = accent, textDecoration = TextDecoration.Underline))
                    open.addLast("a")
                }
            }
            "h1", "h2", "h3", "h4" -> {
                if (closing) {
                    popTag(b, open, "h")
                    blockBreak()
                } else {
                    blockBreak()
                    b.pushStyle(
                        SpanStyle(
                            fontWeight = FontWeight.Bold,
                            fontSize = when (name) {
                                "h1" -> fontSize * 1.45f
                                "h2" -> fontSize * 1.30f
                                "h3" -> fontSize * 1.15f
                                else -> fontSize
                            },
                            color = color
                        )
                    )
                    open.addLast("h")
                }
            }
            "p", "div" -> {
                if (closing) blockBreak() else blockBreak()
            }
            "blockquote" -> {
                if (closing) { popTag(b, open, "q"); blockBreak() }
                else {
                    blockBreak()
                    b.pushStyle(SpanStyle(fontStyle = FontStyle.Italic, color = NG.Muted))
                    open.addLast("q")
                }
            }
            "ul", "ol" -> {
                if (closing) blockBreak() else blockBreak()
            }
            "li" -> {
                if (closing) emit("\n")
                else {
                    if (emitted > 0 && !afterBlock) emit("\n")
                    emit("•  ")
                }
            }
            "script", "style" -> {
                // محتوای این تگ‌ها نمایش داده نمی‌شود
                if (!closing) {
                    val endTag = src.indexOf("</$name", i, ignoreCase = true)
                    if (endTag > 0) {
                        val close = src.indexOf('>', endTag)
                        i = if (close > 0) close + 1 else src.length
                    }
                }
            }
            else -> {
                // تگ ناشناخته نادیده گرفته می‌شود
            }
        }
        if (selfClose && (name == "p" || name == "div")) blockBreak()
    }

    while (open.isNotEmpty()) {
        b.popStyle()
        open.removeLast()
    }
    return b.toAnnotatedString()
}

private fun popTag(b: AnnotatedString.Builder, open: ArrayDeque<String>, tag: String) {
    val idx = open.indexOfLast { it == tag }
    if (idx < 0) return
    // تگ‌های باز مانده تا این تگ هم بسته می‌شوند
    while (open.size > idx) {
        b.popStyle()
        open.removeLast()
    }
}
