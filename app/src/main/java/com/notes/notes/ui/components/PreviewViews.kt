package com.notes.notes.ui.components

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.notes.notes.core.HtmlPreviewStyle
import com.notes.notes.core.PreviewContent
import com.notes.notes.core.ThemePalette
import com.notes.notes.data.renderHtml
import com.notes.notes.ui.theme.LocalNotesExtraColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.math.abs

// A theme-only update reloads the local HTML, never the preview endpoint. Restore the
// previous scroll offset only for the same document and the most recent completed load.
private class ReaderClient : WebViewClient() {
    private var source: String? = null
    private var restore: android.graphics.Point? = null

    fun display(view: WebView, template: String, html: String) {
        if (view.tag == html) return
        restore = if (source === template) restore ?: android.graphics.Point(view.scrollX, view.scrollY) else null
        source = template
        view.tag = html
        view.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
    }

    override fun onPageFinished(view: WebView, url: String?) {
        val position = restore ?: return
        val page = view.tag
        view.post {
            if (view.tag === page && page != null && restore === position) {
                view.scrollTo(position.x, position.y)
                restore = null
            }
        }
    }
}

@Composable
fun HtmlPreviewView(
    document: PreviewContent.Html,
    dark: Boolean,
    palette: ThemePalette,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val darkPaper = dark && document.style == HtmlPreviewStyle.MARKDOWN
    val html = remember(document, darkPaper, palette) { document.renderHtml(darkPaper, palette) }
    AndroidView(
        modifier = modifier,

        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled =
                    false

                settings.loadsImagesAutomatically =
                    true

                settings.allowFileAccess =
                    false

                settings.domStorageEnabled =
                    false

                settings.cacheMode =
                    WebSettings.LOAD_NO_CACHE

                settings.builtInZoomControls =
                    true

                settings.displayZoomControls =
                    false

                setBackgroundColor(
                    android.graphics.Color.TRANSPARENT
                )

                webChromeClient =
                    WebChromeClient()

                webViewClient = ReaderClient()
            }
        },

        onReset = { webView ->
            webView.onPause()
        },

        update = { webView ->
            if (active) {
                webView.onResume()
            } else {
                webView.onPause()
            }

            (webView.webViewClient as ReaderClient).display(webView, document.html, html)
        },

        onRelease = { webView ->
            webView.tag =
                null

            webView.stopLoading()
            webView.onPause()
            webView.clearHistory()
            webView.removeAllViews()
            webView.destroy()
        },
    )
}

@Composable
fun PdfPreviewView(
    filePath: String,
    pageCount: Int,
    modifier: Modifier = Modifier,
) {
    // A different document must never reuse the previous renderer or its scroll anchor.
    key(filePath) { PdfPages(filePath, pageCount, modifier) }
}

// The measured document and its temporary transform travel together. A layer belonging to
// the old width keeps its last pinch transform until the new width and offsets are placed.
private class PdfLayout(
    val zoom: Float = MIN_PDF_ZOOM,
    scrollX: Int = 0,
    var pendingPage: Int? = null,
    val pageOffset: Int = 0,
) {
    val horizontal = ScrollState(scrollX)
    var scale by mutableFloatStateOf(1f)
    var dx by mutableFloatStateOf(0f)
    var dy by mutableFloatStateOf(0f)

    fun resetPreview() {
        scale = 1f
        dx = 0f
        dy = 0f
    }
}

@Composable
private fun PdfPages(filePath: String, pageCount: Int, modifier: Modifier) {
    val holder =
        produceState<PdfRendererHolder?>(
            initialValue = null,
            key1 = filePath,
        ) {
            var openedHolder: PdfRendererHolder? =
                null

            try {
                val createdHolder =
                    withContext(
                        Dispatchers.IO
                    ) {
                        PdfRendererHolder(
                            File(filePath)
                        ).also { holder ->
                            /*
                             * Keep a reference before returning from IO so the
                             * renderer can still be closed if cancellation
                             * happens during dispatcher hand-off.
                             */
                            openedHolder =
                                holder
                        }
                    }

                value =
                    createdHolder

                awaitCancellation()
            } finally {
                val holderToClose =
                    openedHolder

                if (
                    holderToClose != null
                ) {
                    withContext(
                        NonCancellable
                    ) {
                        withContext(
                            Dispatchers.IO
                        ) {
                            holderToClose.close()
                        }
                    }
                }
            }
        }.value

    if (
        holder == null
    ) {
        Box(
            modifier =
                modifier.fillMaxSize(),
            contentAlignment =
                Alignment.Center,
        ) {
            CircularProgressIndicator()
        }

        return
    }

    val density =
        LocalDensity.current

    val borderColor =
        LocalNotesExtraColors
            .current
            .borderStrong

    val listState =
        rememberLazyListState()

    var layout by remember { mutableStateOf(PdfLayout()) }
    val frame = layout
    // A pointer event can trigger a remeasure before the new width is composed. Apply the
    // anchor only after that width has been committed, before the new tree is measured.
    if (frame.pendingPage != null) {
        SideEffect {
            frame.pendingPage?.let { page ->
                listState.requestScrollToItem(page, frame.pageOffset)
                frame.pendingPage = null
            }
        }
    }
    var viewportWidthPx by remember { mutableIntStateOf(0) }
    var renderScale by remember { mutableFloatStateOf(MIN_PDF_ZOOM) }
    var isPinching by remember { mutableStateOf(false) }

    // Only raster quality is delayed. Keep the previous bitmap visible in the meantime.
    LaunchedEffect(frame.zoom, isPinching) {
        if (!isPinching) {
            delay(PDF_RENDER_SETTLE_MILLIS)
            renderScale = quantizePdfRenderScale(frame.zoom)
        }
    }

    Box(
        modifier =
            modifier
                .clipToBounds()
                .onSizeChanged { size ->
                    viewportWidthPx =
                        size.width
                }
                .pointerInput(
                    filePath
                ) {
                    try {
                        awaitEachGesture {
                            awaitFirstDown(
                                requireUnconsumed =
                                    false,
                                pass =
                                    PointerEventPass
                                        .Initial,
                            )

                            var multiTouchStarted =
                                false

                            var gestureBaseReady =
                                false

                            /*
                             * One gesture uses one immutable real-layout base.
                             *
                             * None of these values are rebuilt from an
                             * intermediate LazyColumn remeasure because there
                             * are no intermediate remeasures anymore.
                             */
                            val base = layout
                            val gestureBaseZoom = base.zoom
                            var gestureBaseHorizontalScroll = base.horizontal.value.toFloat()

                            var gestureBaseCentroidX =
                                0f

                            var gestureBaseCentroidY =
                                0f

                            var gestureAnchorIndex =
                                -1

                            var gestureAnchorLocalY =
                                0f

                            /*
                             * If the fingers begin inside the fixed 8dp
                             * inter-page gap, keep that out-of-page component
                             * unscaled for the eventual layout commit.
                             */
                            var gestureAnchorFixedYOffset =
                                0f

                            var gestureScaleValue =
                                1f

                            /*
                             * Once a third pointer participates, freeze this
                             * gesture until all pointers are released.
                             *
                             * Re-basing a draw-only transform while the real
                             * layout remains unchanged introduces more edge
                             * cases than it solves. Standard two-finger PDF
                             * interaction remains deterministic.
                             */
                            var pointerMembershipInvalid =
                                false

                            while (true) {
                                val event =
                                    awaitPointerEvent(
                                        PointerEventPass
                                            .Initial
                                    )

                                val pressedPointers =
                                    event.changes
                                        .count {
                                            it.pressed
                                        }

                                if (
                                    pressedPointers >=
                                    2
                                ) {
                                    if (
                                        !multiTouchStarted
                                    ) {
                                        multiTouchStarted =
                                            true

                                        isPinching =
                                            true

                                        gestureBaseReady =
                                            false

                                        pointerMembershipInvalid =
                                            pressedPointers !=
                                                    2

                                        event.changes
                                            .forEach {
                                                it.consume()
                                            }

                                        continue
                                    }

                                    if (
                                        pressedPointers !=
                                        2
                                    ) {
                                        pointerMembershipInvalid =
                                            true
                                    }

                                    val stablePointerCount =
                                        event.changes
                                            .count {
                                                it.pressed &&
                                                        it.previousPressed
                                            }

                                    if (
                                        !pointerMembershipInvalid &&
                                        pressedPointers ==
                                        2 &&
                                        stablePointerCount ==
                                        2
                                    ) {
                                        val previousCentroid =
                                            event.calculateCentroid(
                                                useCurrent =
                                                    false
                                            )

                                        val currentCentroid =
                                            event.calculateCentroid(
                                                useCurrent =
                                                    true
                                            )

                                        val zoomChange =
                                            event.calculateZoom()

                                        if (
                                            previousCentroid.x.isFinite() &&
                                            previousCentroid.y.isFinite() &&
                                            currentCentroid.x.isFinite() &&
                                            currentCentroid.y.isFinite() &&
                                            zoomChange.isFinite() &&
                                            zoomChange >
                                            0f
                                        ) {
                                            /*
                                             * Establish the immutable anchor
                                             * exactly once for this pinch.
                                             */
                                            if (
                                                !gestureBaseReady
                                            ) {
                                                val visibleItems =
                                                    listState
                                                        .layoutInfo
                                                        .visibleItemsInfo

                                                val anchorItem =
                                                    visibleItems
                                                        .firstOrNull { item ->
                                                            val top =
                                                                item.offset
                                                                    .toFloat()

                                                            val bottom =
                                                                (
                                                                        item.offset +
                                                                                item.size
                                                                        )
                                                                    .toFloat()

                                                            previousCentroid.y >=
                                                                    top &&
                                                                    previousCentroid.y <=
                                                                    bottom
                                                        }
                                                        ?: visibleItems
                                                            .minByOrNull { item ->
                                                                val top =
                                                                    item.offset
                                                                        .toFloat()

                                                                val bottom =
                                                                    (
                                                                            item.offset +
                                                                                    item.size
                                                                            )
                                                                        .toFloat()

                                                                when {
                                                                    previousCentroid.y <
                                                                            top ->
                                                                        top -
                                                                                previousCentroid.y

                                                                    previousCentroid.y >
                                                                            bottom ->
                                                                        previousCentroid.y -
                                                                                bottom

                                                                    else ->
                                                                        0f
                                                                }
                                                            }

                                                if (
                                                    anchorItem != null &&
                                                    anchorItem.size >
                                                    0
                                                ) {
                                                    gestureBaseReady =
                                                        true

                                                    gestureBaseHorizontalScroll = base.horizontal.value.toFloat()

                                                    gestureBaseCentroidX =
                                                        previousCentroid.x

                                                    gestureBaseCentroidY =
                                                        previousCentroid.y

                                                    gestureAnchorIndex =
                                                        anchorItem.index

                                                    val rawAnchorLocalY =
                                                        previousCentroid.y -
                                                                anchorItem
                                                                    .offset
                                                                    .toFloat()

                                                    gestureAnchorLocalY =
                                                        rawAnchorLocalY
                                                            .coerceIn(
                                                                0f,
                                                                anchorItem
                                                                    .size
                                                                    .toFloat(),
                                                            )

                                                    gestureAnchorFixedYOffset =
                                                        rawAnchorLocalY -
                                                                gestureAnchorLocalY

                                                    gestureScaleValue =
                                                        1f
                                                }
                                            }

                                            if (
                                                gestureBaseReady
                                            ) {
                                                /*
                                                 * Accumulate zoom only as a
                                                 * visual transform.
                                                 *
                                                 * Clamp using the final logical
                                                 * PDF zoom range, not an
                                                 * arbitrary graphics-layer range.
                                                 */
                                                val minGestureScale =
                                                    MIN_PDF_ZOOM /
                                                            gestureBaseZoom

                                                val maxGestureScale =
                                                    MAX_PDF_ZOOM /
                                                            gestureBaseZoom

                                                gestureScaleValue =
                                                    (
                                                            gestureScaleValue *
                                                                    zoomChange
                                                            )
                                                        .coerceIn(
                                                            minGestureScale,
                                                            maxGestureScale,
                                                        )

                                                // Clamp during the gesture using the same bounds as the final
                                                // measurement, so lifting the fingers cannot expose an empty strip.
                                                val maxX = (viewportWidthPx * (gestureBaseZoom * gestureScaleValue - 1f))
                                                    .coerceAtLeast(0f)
                                                val x = ((gestureBaseHorizontalScroll + gestureBaseCentroidX) *
                                                        gestureScaleValue - currentCentroid.x).coerceIn(0f, maxX)
                                                base.dx = gestureBaseHorizontalScroll - x
                                                var dy = currentCentroid.y - gestureBaseCentroidY * gestureScaleValue
                                                val info = listState.layoutInfo
                                                val first = info.visibleItemsInfo.firstOrNull()
                                                val last = info.visibleItemsInfo.lastOrNull()
                                                if (last != null && last.index == pageCount - 1) {
                                                    dy = maxOf(dy, info.viewportEndOffset -
                                                            (last.offset + last.size) * gestureScaleValue)
                                                }
                                                if (first != null && first.index == 0) {
                                                    dy = minOf(dy, -first.offset * gestureScaleValue)
                                                }
                                                base.dy = dy
                                                base.scale = gestureScaleValue
                                            }
                                        }
                                    }

                                    /*
                                     * Multi-touch transformation is owned
                                     * entirely by this pointer handler.
                                     */
                                    event.changes
                                        .forEach {
                                            it.consume()
                                        }
                                } else if (
                                    multiTouchStarted
                                ) {
                                    /*
                                     * Once a gesture became multi-touch,
                                     * consume its remainder so the final
                                     * finger cannot suddenly become a normal
                                     * LazyColumn drag.
                                     */
                                    event.changes
                                        .forEach {
                                            it.consume()
                                        }
                                }

                                if (
                                    event.changes
                                        .none {
                                            it.pressed
                                        }
                                ) {
                                    break
                                }
                            }

                            /*
                             * ------------------------------------------------
                             * One-time real layout commit
                             * ------------------------------------------------
                             *
                             * The entire pinch above changed only draw
                             * properties. Now convert the final visual
                             * transform into one real LazyColumn layout.
                             */
                            if (
                                multiTouchStarted &&
                                gestureBaseReady
                            ) {
                                val finalZoom =
                                    (
                                            gestureBaseZoom *
                                                    gestureScaleValue
                                            )
                                        .coerceIn(
                                            MIN_PDF_ZOOM,
                                            MAX_PDF_ZOOM,
                                        )

                                val finalScaleFromBase =
                                    finalZoom /
                                            gestureBaseZoom

                                val scaledAnchorLocalY =
                                    gestureAnchorLocalY *
                                            finalScaleFromBase +
                                            gestureAnchorFixedYOffset

                                val requestedVerticalOffset =
                                    (
                                            scaledAnchorLocalY -
                                                    (gestureBaseCentroidY * finalScaleFromBase + base.dy)
                                            )
                                        .roundToInt()

                                // A new ScrollState starts at the correct pixel even when the previous
                                // document width could not scroll that far. Its first measure sets the
                                // new bounds. Do not reset the old layer or correct either axis next frame.
                                val scrollX = (gestureBaseHorizontalScroll - base.dx).roundToInt().coerceAtLeast(0)
                                layout = PdfLayout(
                                    finalZoom, scrollX, gestureAnchorIndex, requestedVerticalOffset,
                                )
                            }
                            isPinching = false
                        }
                    } finally {
                        layout.resetPreview()
                        isPinching = false
                    }
                },
    ) {
        if (
            viewportWidthPx <=
            0
        ) {
            CircularProgressIndicator(
                modifier =
                    Modifier.align(
                        Alignment.Center
                    )
            )

            return@Box
        }

        val contentWidth = with(density) { (viewportWidthPx * frame.zoom).toDp() }

        val targetWidthPx =
            (
                    viewportWidthPx
                        .toFloat() *
                            renderScale
                    )
                .roundToInt()
                .coerceAtLeast(
                    1
                )

        Box(
            modifier = Modifier.fillMaxSize()
                .horizontalScroll(
                    state = frame.horizontal,
                    enabled = frame.zoom > MIN_PDF_ZOOM + PDF_ZOOM_EPSILON,
                ),
        ) {
            Box(
                Modifier.width(contentWidth).fillMaxHeight().graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = frame.scale
                    scaleY = frame.scale
                    translationX = frame.dx
                    translationY = frame.dy
                },
            ) {
                LazyColumn(
                    state =
                        listState,
                    modifier =
                        Modifier.fillMaxSize(),
                    contentPadding =
                        PaddingValues(
                            0.dp
                        ),
                    verticalArrangement =
                        Arrangement.spacedBy(
                            8.dp
                        ),
                ) {
                    items(
                        count =
                            pageCount,
                        key = { pageIndex ->
                            "$filePath:$pageIndex"
                        },
                    ) { pageIndex ->
                        /*
                         * Reuse an already rendered page immediately when
                         * possible.
                         *
                         * If the exact target width is unavailable, the closest
                         * cached resolution is used temporarily while a sharper
                         * page is produced in the background.
                         */
                        val bitmap = produceState<Bitmap?>(
                            holder.findCachedBitmap(pageIndex, targetWidthPx), holder, pageIndex, targetWidthPx,
                        ) {
                            val next = withContext(Dispatchers.Default) {
                                holder.render(pageIndex, targetWidthPx)
                            }
                            if (next != null) value = next
                        }.value

                        /*
                         * The page container itself always reserves a PDF-like
                         * aspect ratio.
                         *
                         * Page 0's real ratio is available as the document
                         * default immediately. Once a particular page has been
                         * rendered, its own exact ratio replaces that default.
                         *
                         * Consequently a cache miss no longer collapses the
                         * item to a fixed 200dp spinner and then expands it when
                         * the Bitmap arrives.
                         */
                        val pageAspectRatio =
                            holder.pageAspectRatio(
                                pageIndex
                            )

                        Surface(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(
                                        pageAspectRatio
                                    ),
                            shape =
                                RoundedCornerShape(
                                    14.dp
                                ),
                            color =
                                Color.White,
                            border =
                                BorderStroke(
                                    1.dp,
                                    borderColor,
                                ),
                        ) {
                            if (
                                bitmap == null
                            ) {
                                Box(
                                    modifier =
                                        Modifier.fillMaxSize(),
                                    contentAlignment =
                                        Alignment.Center,
                                ) {
                                    CircularProgressIndicator()
                                }
                            } else {
                                Image(
                                    bitmap =
                                        bitmap
                                            .asImageBitmap(),
                                    contentDescription =
                                        null,
                                    modifier =
                                        Modifier.fillMaxSize(),
                                    contentScale =
                                        ContentScale.Fit,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private class PdfRendererHolder(
    file: File,
) {
    /*
     * PdfRenderer owns this ParcelFileDescriptor once construction succeeds.
     */
    private val renderer:
            PdfRenderer =
        ParcelFileDescriptor
            .open(
                file,
                ParcelFileDescriptor
                    .MODE_READ_ONLY,
            )
            .let { descriptor ->
                try {
                    PdfRenderer(
                        descriptor
                    )
                } catch (
                    throwable: Throwable
                ) {
                    descriptor.close()
                    throw throwable
                }
            }

    private var closed =
        false

    /*
     * Read the first page ratio once while the holder is created on IO.
     *
     * Most PDFs use a consistent page size, so this gives unseen lazy pages a
     * far better placeholder geometry than an arbitrary fixed 200dp height.
     * Mixed-size PDFs are corrected to their exact ratio after each page is
     * first rendered.
     */
    private val defaultPageAspectRatio:
            Float =
        if (
            renderer.pageCount >
            0
        ) {
            renderer
                .openPage(
                    0
                )
                .use { page ->
                    page.width
                        .toFloat() /
                            page.height
                                .toFloat()
                }
        } else {
            1f
        }

    /*
     * Tiny metadata cache; unlike Bitmap caching this has negligible memory
     * cost even for a large document.
     */
    private val pageAspectRatios =
        java.util.concurrent.ConcurrentHashMap<Int, Float>()
            .apply {
                if (
                    renderer.pageCount >
                    0
                ) {
                    put(
                        0,
                        defaultPageAspectRatio,
                    )
                }
            }

    private val renderedPages =
        object :
            LruCache<
                    PdfRenderKey,
                    Bitmap,
                    >(
                PDF_BITMAP_CACHE_KIB
            ) {

            override fun sizeOf(
                key: PdfRenderKey,
                value: Bitmap,
            ): Int {
                val kib =
                    (
                            value
                                .allocationByteCount
                                .toLong() +
                                    1023L
                            ) /
                            1024L

                return kib
                    .coerceAtMost(
                        Int.MAX_VALUE
                            .toLong()
                    )
                    .toInt()
            }
        }

    /*
     * Returns the exact page ratio once known, otherwise the first page's real
     * ratio as a stable placeholder.
     */
    fun pageAspectRatio(
        pageIndex: Int,
    ): Float {
        return pageAspectRatios[
            pageIndex
        ] ?: defaultPageAspectRatio
    }

    /*
     * Prefer an exact cached raster.
     *
     * When the requested zoom resolution is new, keep showing the closest
     * existing raster instead of replacing the page with a spinner while
     * PdfRenderer catches up.
     *
     * snapshot() does not keep extra cache ownership: it is only used to find
     * an already-LRU-managed Bitmap.
     */
    fun findCachedBitmap(
        pageIndex: Int,
        targetWidthPx: Int,
    ): Bitmap? {
        val exactKey =
            PdfRenderKey(
                pageIndex =
                    pageIndex,
                targetWidthPx =
                    targetWidthPx,
            )

        renderedPages
            .get(
                exactKey
            )
            ?.let {
                return it
            }

        return renderedPages
            .snapshot()
            .entries
            .asSequence()
            .filter { entry ->
                entry.key.pageIndex ==
                        pageIndex &&
                        !entry.value.isRecycled
            }
            .minByOrNull { entry ->
                abs(
                    entry.key.targetWidthPx -
                            targetWidthPx
                )
            }
            ?.value
    }

    @Synchronized
    fun render(
        pageIndex: Int,
        targetWidthPx: Int,
    ): Bitmap? {
        /*
         * A queued render may acquire this monitor after close() has already
         * closed PdfRenderer.
         */
        if (
            closed
        ) {
            return null
        }

        val cacheKey =
            PdfRenderKey(
                pageIndex =
                    pageIndex,
                targetWidthPx =
                    targetWidthPx,
            )

        renderedPages
            .get(
                cacheKey
            )
            ?.let {
                return it
            }

        renderer
            .openPage(
                pageIndex
            )
            .use { page ->
                /*
                 * Record the real geometry before allocating the Bitmap.
                 */
                pageAspectRatios[
                    pageIndex
                ] =
                    page.width
                        .toFloat() /
                            page.height
                                .toFloat()

                val requestedScale =
                    targetWidthPx
                        .toDouble() /
                            page.width
                                .toDouble()

                /*
                 * ARGB_8888 uses four bytes per pixel.
                 *
                 * Keep the existing hard single-page memory boundary.
                 */
                val pagePixels =
                    page.width
                        .toDouble() *
                            page.height
                                .toDouble()

                val maxScaleByMemory =
                    sqrt(
                        PDF_MAX_BITMAP_PIXELS
                            .toDouble() /
                                pagePixels
                    )

                val actualScale =
                    minOf(
                        requestedScale,
                        maxScaleByMemory,
                    )

                val bitmapWidth =
                    (
                            page.width *
                                    actualScale
                            )
                        .roundToInt()
                        .coerceAtLeast(
                            1
                        )

                val bitmapHeight =
                    (
                            page.height *
                                    actualScale
                            )
                        .roundToInt()
                        .coerceAtLeast(
                            1
                        )

                val bitmap =
                    Bitmap.createBitmap(
                        bitmapWidth,
                        bitmapHeight,
                        Bitmap.Config
                            .ARGB_8888,
                    )

                bitmap.eraseColor(
                    android.graphics.Color
                        .WHITE
                )

                page.render(
                    bitmap,
                    null,
                    null,
                    PdfRenderer.Page
                        .RENDER_MODE_FOR_DISPLAY,
                )

                /*
                 * render() and close() share the same monitor, so the renderer
                 * cannot be closed while this Bitmap is being produced.
                 */
                renderedPages.put(
                    cacheKey,
                    bitmap,
                )

                return bitmap
            }
    }

    @Synchronized
    fun close() {
        if (
            closed
        ) {
            return
        }

        closed =
            true

        /*
         * Do not recycle manually. Compose may still hold a short-lived
         * reference to an evicted Bitmap.
         */
        renderedPages.evictAll()

        pageAspectRatios.clear()

        renderer.close()
    }
}

private data class PdfRenderKey(
    val pageIndex: Int,
    val targetWidthPx: Int,
)

private fun quantizePdfRenderScale(
    zoom: Float,
): Float {
    val capped =
        zoom.coerceIn(
            MIN_PDF_ZOOM,
            MAX_PDF_RASTER_SCALE,
        )

    val steps =
        (
                capped /
                        PDF_RENDER_SCALE_STEP
                )
            .roundToInt()

    return (
            steps *
                    PDF_RENDER_SCALE_STEP
            )
        .coerceIn(
            MIN_PDF_ZOOM,
            MAX_PDF_RASTER_SCALE,
        )
}

private const val MIN_PDF_ZOOM =
    1f

/*
 * 3x is plenty for this lightweight preview. Only the first 2x is actually
 * rerasterized; the final 2x -> 3x range is GPU interpolation so bitmap
 * memory cannot grow without bound.
 */
private const val MAX_PDF_ZOOM =
    3f

private const val MAX_PDF_RASTER_SCALE =
    2f

private const val PDF_RENDER_SCALE_STEP =
    0.25f

private const val PDF_RENDER_SETTLE_MILLIS =
    150L

private const val PDF_ZOOM_EPSILON =
    0.001f

/*
 * Cache remains deliberately modest. LazyColumn normally keeps only one or
 * a few page images alive near the viewport.
 */
private const val PDF_BITMAP_CACHE_KIB =
    24 * 1024

/*
 * Hard limit for a single rendered PDF page.
 *
 * ARGB_8888 = 4 bytes/pixel.
 */
private const val PDF_MAX_BITMAP_BYTES =
    24L * 1024L * 1024L

private const val PDF_ARGB_BYTES_PER_PIXEL =
    4L

private const val PDF_MAX_BITMAP_PIXELS =
    PDF_MAX_BITMAP_BYTES /
            PDF_ARGB_BYTES_PER_PIXEL